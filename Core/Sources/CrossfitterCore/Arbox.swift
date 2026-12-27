import Foundation
import OSLog

private let log = Logger(subsystem: "com.urifridland.crossfitter", category: "arbox")

public enum ArboxError: LocalizedError, Equatable {
    case sessionExpired
    case rejected(status: Int, message: String)
    case unexpectedFormat(String)

    public var errorDescription: String? {
        switch self {
        case .sessionExpired: "Your Arbox session has expired. Sign in again."
        case let .rejected(status, message): "Arbox answered: \(message) (\(status))"
        case let .unexpectedFormat(detail): "Arbox sent something this app can't read (\(detail)). Its private API may have changed."
        }
    }
}

/// Talks to the private API behind the Arbox members app. It is undocumented and may change without notice.
public struct ArboxClient: Sendable {
    public struct Tokens: Codable, Equatable, Sendable {
        public let access: String
        public let refresh: String?
    }

    private static let base = URL(string: "https://apiappv2.arboxapp.com/api/v2/")!
    private let session: URLSession

    public init(session: URLSession = .shared) { self.session = session }

    public func login(email: String, password: String) async throws -> Tokens {
        do {
            let data = try await post("user/login", body: ["email": email, "password": password], tokens: nil)
            return try Self.parseLogin(data)
        } catch ArboxError.sessionExpired {
            throw ArboxError.rejected(status: 401, message: "Wrong email or password")
        }
    }

    public func workout(on day: Day, tokens: Tokens) async throws -> DayWorkout {
        let data = try await post("logbook/workouts", body: ["date": day.description], tokens: tokens)
        let tracks = try Self.parseWorkouts(data)
        log.info("Arbox workouts for \(day.description, privacy: .public): \(data.count) bytes, \(tracks.count) tracks")
        return DayWorkout(day: day, tracks: tracks)
    }

    /// The user's classes between two days, across every location of their gym.
    public func bookings(from first: Day, to last: Day, tokens: Tokens) async throws -> [Booking] {
        let locations = try Self.parseLocations(await send("GET", "boxes/locations", body: nil, tokens: tokens))
        var bookings: [Booking] = []
        for location in locations {
            let data = try await post("schedule/betweenDates", body: ScheduleQuery(
                from: "\(first)T00:00:00.000Z", to: "\(last)T23:59:59.000Z", locations_box_id: location.id, boxes_id: location.gym), tokens: tokens)
            bookings += try Self.parseBookings(data)
        }
        log.info("Arbox bookings \(first.description, privacy: .public) to \(last.description, privacy: .public): \(bookings.count) in \(locations.count) locations")
        return bookings.sorted { ($0.day, $0.start) < ($1.day, $1.start) }
    }

    private struct ScheduleQuery: Encodable {
        let from, to: String
        let locations_box_id, boxes_id: Int
    }

    private func post(_ path: String, body: some Encodable, tokens: Tokens?) async throws -> Data {
        try await send("POST", path, body: JSONEncoder().encode(body), tokens: tokens)
    }

    private func send(_ method: String, _ path: String, body: Data?, tokens: Tokens?) async throws -> Data {
        var request = URLRequest(url: Self.base.appending(path: path), timeoutInterval: 20)
        request.httpMethod = method
        request.httpBody = body
        request.setValue("application/json", forHTTPHeaderField: "content-type")
        request.setValue("application/json", forHTTPHeaderField: "accept")
        request.setValue("Arbox", forHTTPHeaderField: "whitelabel")
        request.setValue("13", forHTTPHeaderField: "version")
        request.setValue("app", forHTTPHeaderField: "referername")
        if let tokens {
            request.setValue(tokens.access, forHTTPHeaderField: "accesstoken")
            request.setValue(tokens.refresh, forHTTPHeaderField: "refreshtoken")
        }
        let (data, response) = try await session.data(for: request)
        let status = (response as! HTTPURLResponse).statusCode
        guard (200..<300).contains(status) else {
            let message = Self.errorMessage(data) ?? HTTPURLResponse.localizedString(forStatusCode: status)
            log.error("Arbox \(method, privacy: .public) \(path, privacy: .public) returned HTTP \(status), authenticated=\(tokens != nil), message=\(message, privacy: .public)")
            throw status == 401 ? ArboxError.sessionExpired : ArboxError.rejected(status: status, message: message)
        }
        return data
    }

    private static func errorMessage(_ data: Data) -> String? {
        let error = (try? JSONSerialization.jsonObject(with: data) as? [String: Any])?["error"] as? [String: Any]
        return (error?["messageToUser"] ?? error?["message"]) as? String
    }

    static func parseLogin(_ data: Data) throws -> Tokens {
        let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any]
        guard let user = root?["data"] as? [String: Any], let token = user["token"] as? String else {
            throw ArboxError.unexpectedFormat("login response without a token")
        }
        return Tokens(access: token, refresh: user["refreshToken"] as? String)
    }

    /// Workouts arrive as arrays nested to varying depth; every object with a `comment` is one block of coach text.
    static func parseWorkouts(_ data: Data) throws -> [WorkoutTrack] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any], let content = root["data"] else {
            throw ArboxError.unexpectedFormat("workout response without data")
        }
        var tracks: [WorkoutTrack] = []
        var objectCount = 0
        var sawComment = false
        func collect(_ node: Any) {
            if let list = node as? [Any] {
                list.forEach(collect)
            } else if let object = node as? [String: Any] {
                objectCount += 1
                sawComment = sawComment || object.keys.contains("comment")
                if let comment = object["comment"] as? String {
                    let text = plainText(comment)
                    if text.isEmpty { return }
                    let track = WorkoutTrack(category: name(object["box_categories"]) ?? "Workout", section: name(object["box_sections"]) ?? "", text: text)
                    if !tracks.contains(track) { tracks.append(track) }
                } else {
                    // Key order is random in a dictionary; sort numerically where Arbox keys groups by index.
                    object.sorted { $0.key.localizedStandardCompare($1.key) == .orderedAscending }.forEach { collect($0.value) }
                }
            }
        }
        collect(content)
        if objectCount > 0 && !sawComment {
            log.error("Arbox workout payload had \(objectCount) objects but no comment field, \(data.count) bytes")
            throw ArboxError.unexpectedFormat("workouts without coach text")
        }
        return tracks
    }

    static func parseLocations(_ data: Data) throws -> [(gym: Int, id: Int)] {
        let gyms = (try? JSONSerialization.jsonObject(with: data) as? [String: Any])?["data"] as? [[String: Any]] ?? []
        let locations = gyms.flatMap { gym -> [(gym: Int, id: Int)] in
            guard let gymID = gym["id"] as? Int else { return [] }
            return (gym["locations_box"] as? [[String: Any]] ?? []).compactMap { $0["id"] as? Int }.map { (gymID, $0) }
        }
        if locations.isEmpty { throw ArboxError.unexpectedFormat("no gym locations") }
        return locations
    }

    static func parseBookings(_ data: Data) throws -> [Booking] {
        guard let classes = (try? JSONSerialization.jsonObject(with: data) as? [String: Any])?["data"] as? [[String: Any]] else {
            throw ArboxError.unexpectedFormat("schedule without classes")
        }
        if !classes.isEmpty && !classes.contains(where: { $0.keys.contains("user_booked") }) {
            throw ArboxError.unexpectedFormat("classes without booking status")
        }
        return try classes.filter { ($0["user_booked"] as? Int ?? 0) != 0 }.map { item in
            guard let day = (item["date"] as? String).flatMap({ Day(iso: String($0.prefix(10))) }),
                  let start = minutes(item["time"]), let end = minutes(item["end_time"]) else {
                throw ArboxError.unexpectedFormat("a booked class without a date or time")
            }
            return Booking(day: day, name: name(item["box_categories"]) ?? "Class", start: start, end: end)
        }
    }

    private static func minutes(_ clock: Any?) -> Int? {
        let parts = (clock as? String)?.split(separator: ":").compactMap { Int($0) } ?? []
        return parts.count >= 2 ? parts[0] * 60 + parts[1] : nil
    }

    private static func name(_ value: Any?) -> String? {
        ((value as? [String: Any])?["name"] as? String)?.trimmingCharacters(in: .whitespaces)
    }

    private static func plainText(_ html: String) -> String {
        html.replacing(/<br\s*\/?>|<\/(?:p|div|li)>/.ignoresCase(), with: "\n")
            .replacing(/<\/?[a-zA-Z][^>]*>/, with: "")
            .replacingOccurrences(of: "&nbsp;", with: " ")
            .replacingOccurrences(of: "&lt;", with: "<")
            .replacingOccurrences(of: "&gt;", with: ">")
            .replacingOccurrences(of: "&amp;", with: "&")
            .replacingOccurrences(of: "\r\n", with: "\n")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
