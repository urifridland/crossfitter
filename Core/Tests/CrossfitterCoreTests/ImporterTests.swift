import Foundation
import Testing
@testable import CrossfitterCore

struct ImporterTests {
    private func lifts(_ text: String) -> [LiftEntry] { NoteImporter.parse(text).book.lifts }
    private func scores(_ text: String) -> [BenchmarkEntry] { NoteImporter.parse(text).book.benchmarks }

    @Test func liftHistoryOnOneLine() {
        let entries = lifts("3 RM\nDeadlift 90kg, 95kg (4.5.20) 97.5kg (6.7.21)")
        #expect(entries.map(\.kg) == [90, 95, 97.5])
        #expect(entries.map(\.day) == [nil, Day(iso: "2020-05-04"), Day(iso: "2021-07-06")])
        #expect(entries.allSatisfy { $0.reps == 3 && $0.liftID == "deadlift" })
    }

    @Test(arguments: [
        ("Backsquat 50kg", "back-squat"), ("Benchpress 60kg", "bench-press"), ("Over head squat - 50kg", "overhead-squat"),
        ("OHS 55kg", "overhead-squat"), ("Weighted PU 20kg", "weighted-pull-up"), ("Pull up 15kg", "weighted-pull-up"),
        ("Inclined bench press 55kg", "incline-bench-press"), ("Hang squat clean 52.5 (5.6.20)", "hang-squat-clean"),
        ("Ring dips 28kg", "weighted-ring-dip"), ("Barbell bent over row 60kg", "bent-over-row"),
    ])
    func liftSpellings(line: String, id: String) {
        #expect(lifts("5RM\n" + line).map(\.liftID) == [id])
    }

    @Test func nonDateBracketBecomesNote() {
        #expect(lifts("3RM\nBack squat 62.5kg (pre 2020)").first?.note == "pre 2020")
    }

    @Test func untrackedRepsAndOddLiftsAreSkipped() {
        let result = NoteImporter.parse("20RM\nBacksquat 50kg\n3RM\nBox jump - 108cm\nSnatch grip BTH Push Press 60kg")
        #expect(result.book.isEmpty)
        #expect(result.skipped.count == 3)
    }

    @Test(arguments: [
        ("Helen - 11:40 (3.2.2020)", Score.time(700), ""),
        ("Cindy - 18+4 (10.3.2020)", .rounds(18, 4), ""),
        ("Cindy -  16 (12.4.2020)", .rounds(16), ""),
        ("Grace - 40kg - 3:30 (14.5.2020)", .time(210), "40kg"),
        ("Murph 50 min (25.5.2020)", .time(3000), ""),
        ("Kalsu - 40kg/35kg 25 min - 80 reps (6.6.2020)", .reps(80), "40kg/35kg 25 min"),
        ("Barbara - 4+100 35 min tc (7.7.2020)", .rounds(4, 100), "35 min tc"),
        ("Fight gone bad 250 (8.8.2020)", .reps(250), ""),
        ("Nate - 11 (ring muscle up) (9.9.2020)", .rounds(11), "(ring muscle up)"),
        ("18.2 90 RX (1.3.20)", .reps(90), "RX"),
        ("14.3 80 (60,70,80kg) (2.3.20)", .reps(80), "(60,70,80kg)"),
        ("Barbara Ann - 40kg, 2 mets - 35 min (10.10.2020)", .time(2100), "40kg, 2 mets"),
    ])
    func benchmarkScores(line: String, score: Score, note: String) throws {
        let entry = try #require(scores(line).first)
        #expect(entry.score == score)
        #expect(entry.note == note)
        #expect(entry.day != nil)
    }

    @Test func severalResultsAndTrailingRemark() {
        let fran = scores("Fran 5:10 40kg (1.2.2020) 6:05 (3.4.2021)")
        #expect(fran.map(\.score) == [.time(310), .time(365)])
        #expect(scores("Filthy Fifty - 28:10 (5.6.2020) 26:45(2/7/2021)").last?.day == Day(iso: "2021-07-02"))
        #expect(scores("Angie 20:15 (8.9.2020) felt easy").first?.note == "felt easy")
    }

    @Test func ambiguousScoresAreSkippedNotGuessed() {
        let result = NoteImporter.parse("24.2 50kg - 6+20+15 (3.3.2020)\n21.1 1,3,6,9 + 20 (4.4.2020)\n1/2 Sindy -  8 reps (5.5.2020)")
        #expect(result.book.isEmpty)
        #expect(result.skipped.count == 3)
    }

    @Test func mergeIsIdempotent() {
        let imported = NoteImporter.parse("1RM\nClean - 55kg 60kg (1.6.20)\nKaren 8:30 20lbs (2.7.2020)").book
        var book = RecordBook()
        #expect(book.merge(imported) == 3)
        #expect(book.merge(NoteImporter.parse("1RM\nClean - 55kg 60kg (1.6.20)").book) == 0)
    }

    /// Prints what the real note becomes, for eyeballing: `NOTE=path swift test --filter realNote`.
    @Test(.enabled(if: ProcessInfo.processInfo.environment["NOTE"] != nil))
    func realNote() throws {
        let result = NoteImporter.parse(try String(contentsOfFile: ProcessInfo.processInfo.environment["NOTE"]!, encoding: .utf8))
        for e in result.book.lifts { print("LIFT", e.reps, e.liftID, e.kg, e.day?.description ?? "-", e.note) }
        for e in result.book.benchmarks { print("WOD", e.benchmarkID, e.score.formatted, e.day?.description ?? "-", "[\(e.note)]") }
        for s in result.skipped { print("SKIP", s.reason, "|", s.line) }
        print("TOTAL", result.book.lifts.count, result.book.benchmarks.count, result.skipped.count)
    }
}
