import Foundation
import Testing
@testable import CrossfitterCore

struct WorkoutTests {
    private let book = RecordBook(lifts: [
        LiftEntry(liftID: "back-squat", reps: 5, kg: 80, day: nil),
        LiftEntry(liftID: "back-squat", reps: 1, kg: 100, day: nil),
        LiftEntry(liftID: "front-squat", reps: 3, kg: 75, day: nil),
        LiftEntry(liftID: "overhead-squat", reps: 1, kg: 55, day: nil),
        LiftEntry(liftID: "overhead-squat", reps: 2, kg: 62.5, day: nil),
    ])

    private func loads(_ text: String) -> [String] {
        WorkoutText.annotate(text).flatMap(\.targets).map { "\($0.liftID) \($0.reps): \($0.loadText(with: book) ?? "none")" }
    }

    @Test(arguments: [
        ("Back squat 5x5 @ 80% of 5RM", ["back-squat 5: 65 kg"]),
        ("80% of 5RM back squat", ["back-squat 5: 65 kg"]),
        ("Back Squats 3x3 @75-80%", ["back-squat 1: 75-80 kg"]),
        ("Back squat 70/75/80% 1RM", ["back-squat 1: 70 / 75 / 80 kg"]),
        ("Back squat: 70%, 75%, 80%", ["back-squat 1: 70 kg", "back-squat 1: 75 kg", "back-squat 1: 80 kg"]),
        ("Back Squat\n5 @ 70%\n3 @ 80%", ["back-squat 1: 70 kg", "back-squat 1: 80 kg"]),
        ("Back Squat - build to 5RM\nthen 2x5 @ 90%", ["back-squat 5: 72.5 kg"]),
        ("Back squat @80% + Front squat @ 60% of 3RM", ["back-squat 1: 80 kg", "front-squat 3: 45 kg"]),
        ("80% of 5RM back squat, 60% of 3RM front squat", ["back-squat 5: 65 kg", "front-squat 3: 45 kg"]),
        ("@80%:\nBack squat x5", ["back-squat 1: 80 kg"]),
        ("OHS 80% 1RM", ["overhead-squat 1: 50 kg"]),
        ("Deadlift 80%", ["deadlift 1: none"]),
        ("Back squat then row 500m at 80% effort", []),
        ("Run 5k @ 80%", []),
    ])
    func percentages(text: String, expected: [String]) {
        #expect(loads(text) == expected)
    }

    @Test func missingRepMaxIsMarkedAsEstimate() {
        #expect(loads("Front squat 80% of 5RM") == ["front-squat 5: ~57.5 kg"])
        #expect(book.workingMax(lift: "overhead-squat", reps: 1) == .init(kg: 62.5, sourceReps: 2, isEstimate: false))
    }

    @Test(arguments: [
        ("Find your 5RM Back Squat", [TestPrompt.Kind.lift("back-squat", reps: 5)]),
        ("Back Squat\nBuild to a 3 RM in 15 min", [.lift("back-squat", reps: 3)]),
        ("1RM:\nClean & Jerk", [.lift("clean-and-jerk", reps: 1)]),
        ("Strength - Deadlift 1 rep max", [.lift("deadlift", reps: 1)]),
        ("Build to 5RM Back squat, then 3x5 @ 80%", [.lift("back-squat", reps: 5)]),
        ("Back squat 5x5 @ 80% of 5RM", []),
        ("Bench press 80% 1RM", []),
        ("\"Fran\"\n21-15-9\nThrusters\nPull ups", [.benchmark("fran")]),
        ("Benchmark: Grace", [.benchmark("grace")]),
        ("Barbara Ann", [.benchmark("barbara-ann")]),
        ("CrossFit Open 24.3", [.benchmark("24.3")]),
        ("Partner up with Grace and row", []),
        ("1/2 Cindy", []),
    ])
    func testDetection(text: String, expected: [TestPrompt.Kind]) {
        #expect(WorkoutText.tests(in: text) == expected)
    }

    @Test func promptDisappearsOnceLoggedOrDismissed() {
        let day = Day(iso: "2026-12-27")!
        let workouts = [DayWorkout(day: day, tracks: [.init(category: "WOD", section: "", text: "Find 5RM back squat")])]
        let prompts = TestPrompt.pending(in: workouts, book: book, dismissed: [])
        #expect(prompts.map(\.title) == ["Back Squat 5RM"])
        #expect(TestPrompt.pending(in: workouts, book: book, dismissed: [prompts[0].id]).isEmpty)
        var logged = book
        logged.lifts.append(LiftEntry(liftID: "back-squat", reps: 5, kg: 82.5, day: day))
        #expect(TestPrompt.pending(in: workouts, book: logged, dismissed: []).isEmpty)
    }

    @Test func everyOpenWorkoutIsDescribedAndScoredToMatch() {
        for benchmark in Benchmark.all where benchmark.category == .open {
            #expect(!benchmark.details.isEmpty, "\(benchmark.name)")
            #expect(benchmark.details.contains("or time") == (benchmark.kind == .time), "\(benchmark.name)")
        }
        #expect(Benchmark.find("25.2")!.details.hasSuffix("Repeat of 22.3"))
    }

    @Test func promptsFollowBookings() {
        let day = Day(iso: "2026-12-27")!
        let workouts = [DayWorkout(day: day, tracks: [.init(category: "WOD", section: "", text: "Find 5RM back squat")])]
        func count(_ bookings: [Booking]?) -> Int { TestPrompt.pending(in: workouts, book: book, dismissed: [], bookings: bookings).count }
        let evening = Booking(day: day, name: "WOD", start: 1200, end: 1260)
        #expect(count(nil) == 1)
        #expect(count([]) == 0)
        #expect(count([evening]) == 1)
        #expect(count([Booking(day: day.adding(days: 1), name: "WOD", start: 1200, end: 1260)]) == 0)
        #expect([evening].reminderMinutes(on: day, preferred: 1200) == 1275)
        #expect([evening].reminderMinutes(on: day, preferred: 1300) == 1300)
        #expect([evening].reminderMinutes(on: day.adding(days: 1), preferred: 1200) == 1200)
    }

    @Test func parsesNestedArboxWorkouts() throws {
        let json = #"{"data":[[[{"comment":"Back squat<br>5x5 @ 80%","box_categories":{"name":"WOD "},"box_sections":{"name":"Strength"}}],[{"comment":"","box_categories":{"name":"WOD"}}]],[[{"comment":"Fran","box_categories":{"name":"Lifting"},"box_sections":null}]]]}"#
        let tracks = try ArboxClient.parseWorkouts(Data(json.utf8))
        #expect(tracks == [
            .init(category: "WOD", section: "Strength", text: "Back squat\n5x5 @ 80%"),
            .init(category: "Lifting", section: "", text: "Fran"),
        ])
        #expect(try ArboxClient.parseWorkouts(Data(#"{"data":[]}"#.utf8)).isEmpty)
        #expect(throws: ArboxError.self) { try ArboxClient.parseWorkouts(Data(#"{"data":[{"body":"Fran"}]}"#.utf8)) }
        #expect(throws: ArboxError.self) { try ArboxClient.parseWorkouts(Data("<html>".utf8)) }
    }

    @Test func parsesLogin() throws {
        let tokens = try ArboxClient.parseLogin(Data(#"{"data":{"token":"abc","refreshToken":"def"}}"#.utf8))
        #expect(tokens == .init(access: "abc", refresh: "def"))
    }

    @Test func rankingPrefersFinishingThenFaster() {
        #expect(Score.time(900).isBetter(than: .reps(95)))
        #expect(Score.time(400).isBetter(than: .time(500)))
        #expect(Score.rounds(17, 2).isBetter(than: .rounds(16, 9)))
    }

    @Test func watchSnapshotRoundTrip() throws {
        let copy = try WatchSnapshot(encoded: WatchSnapshot(book: book).encoded())
        #expect(copy.book == book)
    }
}
