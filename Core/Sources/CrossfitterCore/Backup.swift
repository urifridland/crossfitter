import Foundation

/// The file kept outside the app, readable by any text editor.
public struct Backup: Codable, Hashable, Sendable {
    public var crossfitStart: Day?
    public var lifts: [LiftEntry]
    public var benchmarks: [BenchmarkEntry]

    public init(book: RecordBook, crossfitStart: Day?) {
        lifts = book.lifts
        benchmarks = book.benchmarks
        self.crossfitStart = crossfitStart
    }

    public var book: RecordBook { RecordBook(lifts: lifts, benchmarks: benchmarks) }

    public func encoded() throws -> Data {
        let encoder = JSONEncoder()
        encoder.outputFormatting = [.prettyPrinted, .sortedKeys]
        return try encoder.encode(self)
    }

    public init(encoded data: Data) throws { self = try JSONDecoder().decode(Self.self, from: data) }
}
