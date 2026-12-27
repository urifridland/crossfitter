import Foundation

/// Everything the watch shows, sent from the phone as one replaceable snapshot.
public struct WatchSnapshot: Codable, Sendable {
    public var book: RecordBook
    public var workouts: [DayWorkout]
    /// Entries the phone already received from the watch, including ones deleted since.
    public var receivedIDs: [UUID]
    public var crossfitStart: Day?

    public init(book: RecordBook = RecordBook(), workouts: [DayWorkout] = [], receivedIDs: [UUID] = [], crossfitStart: Day? = nil) {
        self.book = book
        self.workouts = workouts
        self.receivedIDs = receivedIDs
        self.crossfitStart = crossfitStart
    }

    /// Compressed, because WatchConnectivity rejects contexts above roughly 65 KB.
    public func encoded() throws -> Data {
        try (JSONEncoder().encode(self) as NSData).compressed(using: .zlib) as Data
    }

    public init(encoded data: Data) throws {
        self = try JSONDecoder().decode(Self.self, from: (data as NSData).decompressed(using: .zlib) as Data)
    }
}
