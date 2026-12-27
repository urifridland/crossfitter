import Foundation

public struct WorkoutTrack: Codable, Hashable, Sendable {
    /// The class type in Arbox, e.g. "WOD" or "Weightlifting".
    public let category: String
    /// e.g. "Strength" or "Metcon".
    public let section: String
    public let text: String

    public init(category: String, section: String, text: String) {
        self.category = category
        self.section = section
        self.text = text
    }
}

public struct DayWorkout: Codable, Hashable, Sendable {
    public let day: Day
    public let tracks: [WorkoutTrack]

    public init(day: Day, tracks: [WorkoutTrack]) {
        self.day = day
        self.tracks = tracks
    }
}

/// A result the user should record because the day's workout was a test.
public struct TestPrompt: Identifiable, Hashable, Sendable {
    public enum Kind: Hashable, Sendable {
        case lift(String, reps: Int)
        case benchmark(String)
    }

    public let day: Day
    public let kind: Kind

    public var id: String {
        switch kind {
        case let .lift(lift, reps): "\(day)|lift|\(lift)|\(reps)"
        case let .benchmark(benchmark): "\(day)|benchmark|\(benchmark)"
        }
    }

    public var title: String {
        switch kind {
        case let .lift(lift, reps): "\(Lift.find(lift)?.name ?? lift) \(reps)RM"
        case let .benchmark(benchmark): Benchmark.find(benchmark)?.name ?? benchmark
        }
    }

    /// Nil bookings mean they are unknown, so every test counts.
    public static func pending(in workouts: [DayWorkout], book: RecordBook, dismissed: Set<String>, start: Day? = nil, bookings: [Booking]? = nil) -> [TestPrompt] {
        workouts.filter { workout in bookings?.contains { $0.day == workout.day } ?? true }
            .sorted { $0.day < $1.day }.flatMap { workout in
            var seen = Set<Kind>()
            return workout.tracks.flatMap { WorkoutText.tests(in: $0.text, start: start, on: workout.day) }
                .filter { seen.insert($0).inserted }
                .map { TestPrompt(day: workout.day, kind: $0) }
        }
        .filter { prompt in
            if dismissed.contains(prompt.id) { return false }
            switch prompt.kind {
            case let .lift(lift, reps): return !book.lifts.contains { $0.liftID == lift && $0.reps == reps && $0.day == prompt.day }
            case let .benchmark(benchmark): return !book.benchmarks.contains { $0.benchmarkID == benchmark && $0.day == prompt.day }
            }
        }
    }
}
