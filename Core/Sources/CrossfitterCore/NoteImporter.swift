import Foundation

/// Reads the free-form PR note: lifts under "5RM" style headers, benchmark results one workout per line.
public enum NoteImporter {
    public struct Skipped: Hashable, Sendable {
        public let line: String
        public let reason: String
    }

    public struct Result: Sendable {
        public var book = RecordBook()
        public var skipped: [Skipped] = []
    }

    public static func parse(_ text: String) -> Result {
        var result = Result()
        var reps: Int?
        for rawLine in text.components(separatedBy: .newlines) {
            let line = rawLine.trimmingCharacters(in: .whitespaces)
            if line.isEmpty || line.lowercased() == "open" { continue }
            if let header = line.wholeMatch(of: /(\d+)\s*RM:?/.ignoresCase()) {
                reps = Int(header.1)
                continue
            }
            let name = String(line.prefix { !$0.isNumber })
            if let lift = Lift.named(name) {
                guard let reps, Lift.trackedReps.contains(reps) else {
                    result.skipped.append(Skipped(line: line, reason: reps.map { "\($0)RM is not tracked" } ?? "No RM header above it"))
                    continue
                }
                let entries = lifts(in: String(line.dropFirst(name.count)), lift: lift, reps: reps)
                if entries.isEmpty { result.skipped.append(Skipped(line: line, reason: "No weight found")) }
                result.book.lifts += entries
            } else if let (benchmark, rest) = Benchmark.prefix(of: line) {
                let (entries, leftovers) = benchmarks(in: rest, benchmark: benchmark)
                result.book.benchmarks += entries
                result.skipped += leftovers.map { Skipped(line: "\(benchmark.name) \($0)", reason: "Couldn't read the score") }
            } else {
                result.skipped.append(Skipped(line: line, reason: "Not a standard lift or benchmark"))
            }
        }
        return result
    }

    private static func lifts(in text: String, lift: Lift, reps: Int) -> [LiftEntry] {
        text.matches(of: /(\d+(?:\.\d+)?)\s*(?:kg)?\s*(?:\(([^)]*)\))?/.ignoresCase()).compactMap { match in
            guard let kg = Double(match.1), kg > 0 else { return nil }
            let bracket = match.2.map(String.init) ?? ""
            let day = day(from: bracket)
            return LiftEntry(liftID: lift.id, reps: reps, kg: kg, day: day, note: day == nil ? bracket : "")
        }
    }

    private static func benchmarks(in text: String, benchmark: Benchmark) -> ([BenchmarkEntry], leftovers: [String]) {
        var entries: [BenchmarkEntry] = []
        var leftovers: [String] = []

        func add(_ segment: String, day: Day?) {
            let details = segment.trimmingCharacters(in: CharacterSet(charactersIn: " -\t"))
            if details.isEmpty { return }
            if let (score, note) = score(in: details, defaultKind: benchmark.kind) {
                entries.append(BenchmarkEntry(benchmarkID: benchmark.id, score: score, day: day, note: note))
            } else if day == nil, let last = entries.indices.last {
                entries[last].note = [entries[last].note, details].filter { !$0.isEmpty }.joined(separator: ", ")
            } else {
                leftovers.append(details)
            }
        }

        var start = text.startIndex
        for match in text.matches(of: /\(([^)]*)\)/) {
            guard let day = day(from: String(match.1)) else { continue }
            add(String(text[start..<match.range.lowerBound]), day: day)
            start = match.range.upperBound
        }
        add(String(text[start...]), day: nil)
        return (entries, leftovers)
    }

    /// Returns nil rather than guessing when the score is ambiguous.
    static func score(in text: String, defaultKind: Score.Kind) -> (Score, note: String)? {
        let outsideBrackets = text.replacing(/\([^)]*\)/, with: { String(repeating: " ", count: $0.output.count) })
        if outsideBrackets.contains(/\d\s*\+\s*\d+\s*\+\s*\d/) || outsideBrackets.contains(/\d,\d/) { return nil }

        func result(_ score: Score, _ range: Range<String.Index>, keepText: Bool = false) -> (Score, String) {
            var note = text
            if !keepText {
                let offset = outsideBrackets.distance(from: outsideBrackets.startIndex, to: range.lowerBound)
                let length = outsideBrackets.distance(from: range.lowerBound, to: range.upperBound)
                let lower = note.index(note.startIndex, offsetBy: offset)
                note.replaceSubrange(lower..<note.index(lower, offsetBy: length), with: "")
            }
            note = note.replacing(/\s+/, with: " ").replacing(/\s-(?=\s|$)|^\s*-\s/, with: "")
            return (score, note.trimmingCharacters(in: CharacterSet(charactersIn: " ,-")))
        }

        let counted = outsideBrackets.matches(of: /(\d+)\s*(reps?|pull\s?ups?|wall\s?balls?)\b/.ignoresCase())
        if counted.count > 1 { return nil }
        if let match = counted.first {
            return result(.reps(Int(match.1)!), match.range, keepText: !match.2.lowercased().hasPrefix("rep"))
        }
        if let match = outsideBrackets.firstMatch(of: /(\d+)\s*\+\s*(\d+)/) {
            return result(.rounds(Int(match.1)!, Int(match.2)!), match.range)
        }
        if let match = outsideBrackets.firstMatch(of: /(?:(\d+):)?(\d+):(\d{2})\b/) {
            let hours = match.1.flatMap { Int($0) } ?? 0
            return result(.time(hours * 3600 + Int(match.2)! * 60 + Int(match.3)!), match.range)
        }
        if defaultKind == .time, let match = outsideBrackets.firstMatch(of: /(\d+)\s*min\b/.ignoresCase()) {
            return result(.time(Int(match.1)! * 60), match.range)
        }
        if let match = outsideBrackets.firstMatch(of: /(?:^|\s)(\d+)(?=\s|$)/) {
            let number = Int(match.1)!
            return result(defaultKind == .rounds ? .rounds(number) : .reps(number), match.range)
        }
        return nil
    }

    static func day(from text: String) -> Day? {
        guard let match = text.trimmingCharacters(in: .whitespaces).wholeMatch(of: /(\d{1,2})[.\/](\d{1,2})[.\/](\d{4}|\d{2})/) else { return nil }
        let year = Int(match.3)!
        return Day(year: year < 100 ? 2000 + year : year, month: Int(match.2)!, day: Int(match.1)!)
    }
}
