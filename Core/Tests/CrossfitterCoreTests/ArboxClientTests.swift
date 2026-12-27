import Foundation
import Testing
@testable import CrossfitterCore

/// Runs the client against canned responses; nothing here reaches Arbox.
@Suite(.serialized)
struct ArboxClientTests {
    private final class Stub: URLProtocol {
        nonisolated(unsafe) static var status = 200
        nonisolated(unsafe) static var body = ""
        nonisolated(unsafe) static var last: URLRequest?

        override class func canInit(with request: URLRequest) -> Bool { true }
        override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
        override func startLoading() {
            Self.last = request
            client?.urlProtocol(self, didReceive: HTTPURLResponse(url: request.url!, statusCode: Self.status, httpVersion: nil, headerFields: nil)!, cacheStoragePolicy: .notAllowed)
            client?.urlProtocol(self, didLoad: Data(Self.body.utf8))
            client?.urlProtocolDidFinishLoading(self)
        }
        override func stopLoading() {}
    }

    private let client: ArboxClient = {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.protocolClasses = [Stub.self]
        return ArboxClient(session: URLSession(configuration: configuration))
    }()
    private let tokens = ArboxClient.Tokens(access: "test-access", refresh: "test-refresh")

    @Test func fetchesWorkoutWithSession() async throws {
        Stub.status = 200
        Stub.body = #"{"data":[[[{"comment":"Fran","box_categories":{"name":"WOD"}}]]]}"#
        let workout = try await client.workout(on: Day(iso: "2026-12-27")!, tokens: tokens)
        #expect(workout.tracks.map(\.text) == ["Fran"])
        #expect(Stub.last?.url?.absoluteString == "https://apiappv2.arboxapp.com/api/v2/logbook/workouts")
        #expect(Stub.last?.value(forHTTPHeaderField: "accesstoken") == "test-access")
    }

    @Test func unauthorizedMeansExpiredSessionButWrongPasswordAtLogin() async {
        Stub.status = 401
        Stub.body = #"{"statusCode":401,"error":{"message":"Unauthorized","messageToUser":"Forbidden","code":401},"data":null}"#
        await #expect(throws: ArboxError.sessionExpired) { try await client.workout(on: .today, tokens: tokens) }
        await #expect(throws: ArboxError.rejected(status: 401, message: "Wrong email or password")) {
            try await client.login(email: "a@example.com", password: "x")
        }
    }
}
