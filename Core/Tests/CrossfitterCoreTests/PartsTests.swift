import Foundation
import Testing
@testable import CrossfitterCore

struct PartsTests {
    private let day = Day(iso: "2026-12-27")!
    private let squats = """
        Strength: Front Squat/Back Squat
        Group A (0 - 3 months): Back Squat  - 5 sets x 5 reps at Elements Weight
        Group B (3 - 12 months): Back Squat - 5 × 5, increase by 2.5 - 5kg from last week.
        Group C (1 year - 3 years):  Front Squat - 5 × 3, increase by 2.5 - 5kg from last week.
        Group D (3 years +): Front Squat - 5 × 3, increase by 2.5 - 5kg from last week.

        Metcon: 3 RFT
        30 KB Snatches > Clean & Press  24/16kg > 20/12kg > 16/10kg (15/s)
        30 Push Ups
        """

    private func parts(_ text: String, start: String? = nil) -> [WorkoutPart] {
        WorkoutPart.parts(of: .init(category: "CrossFit", section: "Metcon", text: text), start: start.flatMap(Day.init(iso:)), on: day)
    }

    private func mine(_ text: String, start: String) -> [String] {
        parts(text, start: start).flatMap(\.lines).filter { $0.group == .mine }.map { String($0.text.prefix(7)) }
    }

    private func sets(_ text: String, start: String? = nil) -> [String] {
        parts("Strength:\n" + text, start: start).flatMap(\.lines).flatMap(\.sets).map { "\($0.liftID) \($0.reps)" }
    }

    @Test func splitsAtHeadings() {
        let result = parts(squats)
        #expect(result.map(\.kind) == [.strength, .metcon])
        #expect(result.map { $0.headline?.text } == ["Front Squat/Back Squat", "3 RFT"])
        #expect(result.map(\.lines.count) == [4, 2])
    }

    @Test func numberedMetconsAndNotes() {
        let result = parts("Skill: Cleans\nStart position\n\nStrength: Cleans\nGroup D (3 years +): Squat Clean - 5 × 3\n\nMetcon #1: 6min AMRAP\n12 Box Step Overs\n\n1min rest\n\nMetCon #2: 6min AMRAP\n2 Wall Walks\n\nStrength note:\nAll Groups) 5 × 5 BOR")
        #expect(result.map(\.title) == ["Skill", "Strength", "Metcon 1", "Metcon 2"])
        #expect(result[1].notes.map(\.text) == ["All Groups) 5 × 5 BOR"])
        #expect(result[1].notes.flatMap(\.sets).isEmpty)
        #expect(result[3].lines.map(\.text) == ["2 Wall Walks"])
    }

    @Test func textWithoutHeadingsUsesTheArboxSection() {
        #expect(parts("Fran\n21-15-9").map(\.title) == ["Metcon"])
    }

    @Test(arguments: [
        ("2026-12-01", ["Group A"]), ("2026-09-28", ["Group A"]), ("2026-09-27", ["Group B"]), ("2025-12-28", ["Group B"]),
        ("2025-12-27", ["Group C"]), ("2023-12-28", ["Group C"]), ("2023-12-27", ["Group D"]), ("2016-01-01", ["Group D"]),
        ("2027-02-01", []),
    ])
    func groupFollowsExperience(start: String, expected: [String]) {
        #expect(mine(squats, start: start) == expected)
    }

    @Test func sharedAndUnrangedLabels() {
        let text = "Strength:\nAll Groups: establish new Chin Up 5RM & Incline Bench 8RM\nGroup A (0 - 3 months): 5 × 5 Chin up\nGroup B, C, D (3 months + ): 5 × 5 Chin ups + 5 × 8 Incline Bench"
        #expect(mine(text, start: "2020-01-01") == ["All Gro", "Group B"])
        #expect(mine(text, start: "2026-12-01") == ["All Gro", "Group A"])
        let notes = "Strength:\nGroup C (1 year - 3 years): Power Clean\nGroup D (3 years +): Power Clean\nGroup D -  performs power cleans"
        #expect(mine(notes, start: "2020-01-01") == ["Group D", "Group D"])
        #expect(mine("Strength:\nGroup A (0 - 3 months):\nBench 5x5\nGroup B-D (3 months +):\nFront squat 3x3", start: "2020-01-01") == ["Group B", "Front s"])
    }

    @Test(arguments: [
        ("Groups C &D  (1 year and above) - Establish new 3RM", GroupMatch.mine),
        ("Group C&D (1+ Yrs):  Clean Pull - 6x3", .mine),
        ("Group C&D (3+ Yrs):  Clean Pull - 6x3", .mine),
        ("Group B C D: BOR & Dip", .mine),
        ("Groups C&D - ask coach", .mine),
        ("Group C, pause for two seconds", .other),
        ("Group C pauses at the knee. Group D focuses on speed.", nil),
        ("Group 1) Deload", nil),
    ])
    func labelsFromTheRealGym(line: String, expected: GroupMatch?) {
        #expect(parts("Strength:\n" + line, start: "2015-01-01").flatMap(\.lines).map(\.group) == [expected])
    }

    @Test func introductionsAndOddHeadings() {
        let result = parts("TESTING WEEK: \nToday is hard.\n\nSkill / Strength: Cleans\nWork up\n\nStrength note:\nHPC --> PC\n\nMetcon: 4 RFT\n8 Burpees\nNotes: \n- go fast")
        #expect(result.map(\.title) == ["Overview", "Skill / strength", "Metcon"])
        #expect(result[1].notes.map(\.text) == ["HPC --> PC"])
        #expect(result[2].notes.map(\.text) == ["- go fast"])
        #expect(parts("Strenth: Press").map(\.title) == ["Strength"])
    }

    @Test func triSetsShowEveryLift() {
        let text = "Exercises: Deadlift + Bench Press + Bent Over Row\nAll Groups) 3 sets x 5 reps"
        #expect(sets(text) == ["deadlift 5", "bench-press 5", "bent-over-row 5"])
        let deload = WorkoutText.annotate("Exercises: Deadlift + Bench Press\nDeload 65%").flatMap(\.targets)
        #expect(deload.map(\.liftID) == ["deadlift", "bench-press"])
        #expect(WorkoutText.tests(in: "Front Squat/Back Squat\nEstablish new 3RM") == [.lift("front-squat", reps: 3)])
        #expect(WorkoutText.tests(in: "establish a new 5RM for Strict Pull Ups.\nSun - Strict Press") == [.lift("weighted-pull-up", reps: 5)])
    }

    @Test func percentageFallsBackToTheParentLift() {
        let book = RecordBook(lifts: [LiftEntry(liftID: "clean", reps: 3, kg: 67.5, day: nil)])
        let target = WorkoutText.annotate("Power Clean 80% of 3RM")[0].targets[0]
        #expect(target.loadText(with: book) == "~55 kg")
        #expect(target.basisText(with: book) == "80% of 3RM Power Clean: no PR yet, based on your 3RM Clean")
    }

    @Test func withoutAStartDateNothingIsHighlightedOrHidden() {
        let lines = parts(squats).flatMap(\.lines)
        #expect(lines.allSatisfy { $0.group == nil })
        #expect(lines.flatMap(\.sets).count == 4)
    }

    @Test(arguments: [
        ("Front Squat - 5 × 3, increase by 2.5 - 5kg", ["front-squat 3"]),
        ("5x5 Back squat", ["back-squat 5"]),
        ("Back Squat\n5x3", ["back-squat 3"]),
        ("Deadlift 3 sets of 8", ["deadlift 8"]),
        ("BOR & Dip - 5 × 5, increase by 1.25 - 2.5 kg from last week + 5 × 5 Dips", ["bent-over-row 5"]),
        ("5 × 5 Chin ups + 5 × 8 Incline Bench", ["weighted-chin-up 5", "incline-bench-press 8"]),
        ("Back squat 5x5, front squat 3x3", ["back-squat 5", "front-squat 3"]),
        ("Power Clean - 5 × 3 @ 75 - 80% of established 3RM", []),
        ("Row 5 x 400m", []),
        ("Deadlift 2 x 24kg", []),
    ])
    func setsMatchTheirLift(text: String, expected: [String]) {
        #expect(sets(text) == expected)
    }

    @Test func setsComeOnlyFromMyGroupAndNotTheMetcon() {
        #expect(parts(squats, start: "2020-01-01").flatMap(\.lines).flatMap(\.sets) == [SetTarget(liftID: "front-squat", reps: 3)])
        #expect(parts("Metcon:\nFront squat 5x3").flatMap(\.lines).flatMap(\.sets).isEmpty)
        #expect(parts("Skill work of cleans, 3 sets of 5\n\nStrength: Press").flatMap(\.lines).flatMap(\.sets).isEmpty)
    }

    @Test func referenceFallsBackAndSaysSo() {
        let book = RecordBook(lifts: [
            LiftEntry(liftID: "front-squat", reps: 3, kg: 75, day: nil),
            LiftEntry(liftID: "clean", reps: 3, kg: 67.5, day: nil),
        ])
        let exact = SetTarget(liftID: "front-squat", reps: 3).reference(in: book)
        #expect(exact?.label == "3RM Front Squat" && exact?.missing == nil && exact?.entry.kg == 75)
        let closest = SetTarget(liftID: "front-squat", reps: 5).reference(in: book)
        #expect(closest?.label == "3RM Front Squat" && closest?.missing == "5RM Front Squat")
        let parent = SetTarget(liftID: "hang-power-clean", reps: 3).reference(in: book)
        #expect(parent?.label == "3RM Clean" && parent?.missing == "3RM Hang Power Clean")
        #expect(SetTarget(liftID: "deadlift", reps: 5).reference(in: book) == nil)
    }

    @Test func testsRespectTheGroup() {
        let text = "All Groups: establish new Chin Up 5RM & Incline Bench 8RM"
        #expect(WorkoutText.tests(in: text) == [.lift("weighted-chin-up", reps: 5), .lift("incline-bench-press", reps: 8)])
        let split = "Group A (0 - 3 months): find 5RM back squat\nGroup D (3 years +): find 3RM front squat"
        #expect(WorkoutText.tests(in: split, start: Day(iso: "2020-01-01"), on: day) == [.lift("front-squat", reps: 3)])
    }

    @Test func backupRoundTrip() throws {
        let book = RecordBook(lifts: [LiftEntry(liftID: "clean", reps: 1, kg: 75, day: day)], benchmarks: [BenchmarkEntry(benchmarkID: "fran", score: .time(300), day: day)])
        let copy = try Backup(encoded: Backup(book: book, crossfitStart: day).encoded())
        #expect(copy.book == book && copy.crossfitStart == day)
    }
}
