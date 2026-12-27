import Foundation

public struct LiftEntry: Codable, Identifiable, Hashable, Sendable {
    public var id: UUID
    public var liftID: String
    public var reps: Int
    public var kg: Double
    /// Nil when the original note had no date.
    public var day: Day?
    public var note: String

    public init(id: UUID = UUID(), liftID: String, reps: Int, kg: Double, day: Day?, note: String = "") {
        self.id = id
        self.liftID = liftID
        self.reps = reps
        self.kg = kg
        self.day = day
        self.note = note
    }

    func sameResult(as other: LiftEntry) -> Bool {
        (liftID, reps, kg, day) == (other.liftID, other.reps, other.kg, other.day)
    }
}

public struct Score: Codable, Hashable, Sendable {
    public enum Kind: String, Codable, CaseIterable, Sendable {
        case time, rounds, reps
    }

    public var kind: Kind
    /// Seconds, full rounds, or reps.
    public var value: Int
    /// Reps beyond the last full round. Only used by `.rounds`.
    public var extraReps: Int

    public init(kind: Kind, value: Int, extraReps: Int = 0) {
        self.kind = kind
        self.value = value
        self.extraReps = extraReps
    }

    public static func time(_ seconds: Int) -> Score { Score(kind: .time, value: seconds) }
    public static func rounds(_ rounds: Int, _ reps: Int = 0) -> Score { Score(kind: .rounds, value: rounds, extraReps: reps) }
    public static func reps(_ reps: Int) -> Score { Score(kind: .reps, value: reps) }

    public var formatted: String {
        switch kind {
        case .time: Self.clock(value)
        case .rounds: extraReps > 0 ? "\(value)+\(extraReps)" : "\(value) rounds"
        case .reps: "\(value) reps"
        }
    }

    public static func clock(_ seconds: Int) -> String {
        let (h, m, s) = (seconds / 3600, seconds / 60 % 60, seconds % 60)
        return h > 0 ? String(format: "%d:%02d:%02d", h, m, s) : String(format: "%d:%02d", m, s)
    }

    /// Finishing always beats being time-capped; otherwise faster or more is better.
    public func isBetter(than other: Score) -> Bool {
        if kind != other.kind {
            if kind == .time { return true }
            if other.kind == .time { return false }
            return kind == .rounds
        }
        return kind == .time ? value < other.value : (value, extraReps) > (other.value, other.extraReps)
    }
}

public struct BenchmarkEntry: Codable, Identifiable, Hashable, Sendable {
    public var id: UUID
    public var benchmarkID: String
    public var score: Score
    public var day: Day?
    /// Load, RX/scaled and anything else worth remembering.
    public var note: String

    public init(id: UUID = UUID(), benchmarkID: String, score: Score, day: Day?, note: String = "") {
        self.id = id
        self.benchmarkID = benchmarkID
        self.score = score
        self.day = day
        self.note = note
    }

    func sameResult(as other: BenchmarkEntry) -> Bool {
        (benchmarkID, score, day) == (other.benchmarkID, other.score, other.day)
    }
}

public struct RecordBook: Codable, Hashable, Sendable {
    public var lifts: [LiftEntry]
    public var benchmarks: [BenchmarkEntry]

    public init(lifts: [LiftEntry] = [], benchmarks: [BenchmarkEntry] = []) {
        self.lifts = lifts
        self.benchmarks = benchmarks
    }

    public var isEmpty: Bool { lifts.isEmpty && benchmarks.isEmpty }

    /// Newest first, undated last.
    public func history(lift id: String, reps: Int? = nil) -> [LiftEntry] {
        lifts.filter { $0.liftID == id && (reps == nil || $0.reps == reps) }
            .sorted { Self.newer($0.day, $1.day) ?? ($0.kg > $1.kg) }
    }

    public func history(benchmark id: String) -> [BenchmarkEntry] {
        benchmarks.filter { $0.benchmarkID == id }
            .sorted { Self.newer($0.day, $1.day) ?? $0.score.isBetter(than: $1.score) }
    }

    private static func newer(_ a: Day?, _ b: Day?) -> Bool? {
        switch (a, b) {
        case let (a?, b?): a == b ? nil : a > b
        case (_?, nil): true
        case (nil, _?): false
        case (nil, nil): nil
        }
    }

    public func best(lift id: String, reps: Int) -> LiftEntry? {
        history(lift: id, reps: reps).max { $0.kg < $1.kg }
    }

    public func best(benchmark id: String) -> BenchmarkEntry? {
        history(benchmark: id).reduce(nil) { best, entry in
            guard let best else { return entry }
            return entry.score.isBetter(than: best.score) ? entry : best
        }
    }

    public struct WorkingMax: Hashable, Sendable {
        public let kg: Double
        /// The recorded PR this came from; differs from the requested reps when that PR is missing or outdated.
        public let sourceReps: Int
        public let isEstimate: Bool
    }

    /// The load to base an `reps`RM percentage on.
    ///
    /// A heavier weight already lifted for more reps overrides an older, lighter PR. With no
    /// usable PR the closest one is converted with the Epley formula and marked as an estimate.
    public func workingMax(lift id: String, reps: Int) -> WorkingMax? {
        let entries = lifts.filter { $0.liftID == id }
        let proven = entries.filter { $0.reps >= reps }.max { ($0.kg, -$0.reps) < ($1.kg, -$1.reps) }
        if entries.contains(where: { $0.reps == reps }), let proven {
            return WorkingMax(kg: proven.kg, sourceReps: proven.reps, isEstimate: false)
        }
        guard let nearestReps = entries.map(\.reps).min(by: { (abs($0 - reps), $0) < (abs($1 - reps), $1) }),
              let nearest = best(lift: id, reps: nearestReps) else { return nil }
        let estimate = nearest.kg * Self.epley(nearestReps) / Self.epley(reps)
        if let proven, proven.kg >= estimate {
            return WorkingMax(kg: proven.kg, sourceReps: proven.reps, isEstimate: true)
        }
        return WorkingMax(kg: estimate, sourceReps: nearestReps, isEstimate: true)
    }

    private static func epley(_ reps: Int) -> Double { reps == 1 ? 1 : 1 + Double(reps) / 30 }

    /// Adds only results that are not already recorded, so importing the same note twice is harmless.
    @discardableResult
    public mutating func merge(_ other: RecordBook) -> Int {
        let newLifts = other.lifts.filter { entry in !lifts.contains { $0.sameResult(as: entry) } }
        let newBenchmarks = other.benchmarks.filter { entry in !benchmarks.contains { $0.sameResult(as: entry) } }
        lifts += newLifts
        benchmarks += newBenchmarks
        return newLifts.count + newBenchmarks.count
    }
}

public enum Plates {
    /// Nearest load that can be built from 1.25 kg plates and up.
    public static func round(_ kg: Double) -> Double { (kg / 2.5).rounded() * 2.5 }
}

public extension Double {
    var kgText: String { formatted(.number.precision(.fractionLength(0...2)).grouping(.never)) + " kg" }
}
