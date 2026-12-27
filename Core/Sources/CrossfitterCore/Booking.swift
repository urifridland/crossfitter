import Foundation

/// A class the user is signed up for. Waiting lists do not count.
public struct Booking: Codable, Hashable, Sendable {
    public let day: Day
    /// Class type, e.g. "CrossFit".
    public let name: String
    /// Minutes after midnight, gym time.
    public let start: Int
    public let end: Int

    public init(day: Day, name: String, start: Int, end: Int) {
        self.day = day
        self.name = name
        self.start = start
        self.end = end
    }

    public var timeText: String { "\(Self.clock(start))–\(Self.clock(end))" }

    private static func clock(_ minutes: Int) -> String { String(format: "%02d:%02d", minutes / 60, minutes % 60) }
}

public extension [Booking] {
    /// When to ask for a result: at the chosen time, or shortly after the day's last class if that ends later.
    func reminderMinutes(on day: Day, preferred: Int) -> Int {
        filter { $0.day == day }.map { Swift.min($0.end + 15, 24 * 60 - 1) }.reduce(preferred, Swift.max)
    }
}
