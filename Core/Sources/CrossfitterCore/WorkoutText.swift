import Foundation

/// One percentage found in a workout, e.g. "80% of 5RM back squat".
public struct LoadTarget: Hashable, Sendable {
    public let percentages: [Double]
    /// True for "75-80%", false for the list "70/75/80%".
    public let isRange: Bool
    public let liftID: String
    public let reps: Int
}

public struct WorkoutLine: Identifiable, Hashable, Sendable {
    public let id: Int
    public let text: String
    public let targets: [LoadTarget]
    public let sets: [SetTarget]
    /// Nil when the line is not for a specific group, or the user's experience is unknown.
    public let group: GroupMatch?

    public var isBlank: Bool { text.trimmingCharacters(in: .whitespaces).isEmpty }

    func with(text: String) -> WorkoutLine { WorkoutLine(id: id, text: text, targets: targets, sets: sets, group: group) }
    var withoutSets: WorkoutLine { WorkoutLine(id: id, text: text, targets: targets, sets: [], group: group) }
}

public enum WorkoutText {
    private static let percentRegex = try! NSRegularExpression(
        pattern: #"(?<![\d.])(\d{2,3}(?:\.\d+)?(?:\s*%?\s*[-–—/]\s*\d{2,3}(?:\.\d+)?)*)\s*%(?!\s*(?:of\s+)?(?:your\s+)?(?:max(?:imum|imal)?\s+)?(?:effort|intensity|pace|speed|hr|heart|capacity|ftp)\b)"#,
        options: .caseInsensitive)
    private static let rmRegex = try! NSRegularExpression(
        pattern: #"(?<![A-Za-z])(?:(\d{1,2})\s*-?\s*)?(?:RM|rep[\s-]?max)(?![A-Za-z])"#, options: .caseInsensitive)

    private static let setsRegex = try! NSRegularExpression(
        pattern: #"(?<![\d.])(?:\d{1,2}\s*[x×*]|\d{1,2}\s*sets?\s*(?:[x×*]|of))\s*(\d{1,2})(?![\d.]|\s*(?:kg|lbs?|m|km|min\w*|s|sec\w*|cal\w*)\b)"#,
        options: .caseInsensitive)

    private struct RepMax {
        let reps: Int
        let range: NSRange
    }

    public static func annotate(_ text: String, start: Day? = nil, on day: Day = .today) -> [WorkoutLine] {
        let lines = text.components(separatedBy: .newlines)
        let groups = GroupMatcher.matches(lines: lines, start: start, on: day)
        var context: [Lift] = []
        var contextReps: Int?
        return lines.enumerated().map { index, line in
            let mentions = Lift.mentions(in: line)
            let repMaxes = repMaxes(in: line)
            let ns = line as NSString
            let targets: [LoadTarget] = percentRegex.matches(in: line, range: NSRange(location: 0, length: ns.length)).flatMap { match -> [LoadTarget] in
                let raw = ns.substring(with: match.range(at: 1))
                let values = raw.split(whereSeparator: { "-–—/% ".contains($0) }).compactMap { Double($0) }
                guard !values.isEmpty, values.allSatisfy({ (20...130).contains($0) }) else { return [] }
                let tail = ns.substring(from: match.range.upperBound).trimmingCharacters(in: .whitespaces).lowercased()
                let readsForward = tail.hasPrefix("of ") || tail.first?.isNumber == true || tail.hasPrefix("rm")
                let named = nearest(mentions, to: match.range, preferAfter: readsForward, range: \.range)?.lift
                let isRange = values.count == 2 && !raw.contains("/")
                if named == nil, context.count > 1 {
                    let reps = repMaxes.last?.reps ?? contextReps ?? 1
                    return context.map { LoadTarget(percentages: values, isRange: isRange, liftID: $0.id, reps: reps) }
                }
                guard let lift = named ?? context.first ?? nextLift(after: index, in: lines) else { return [] }
                let sameLift = context.isEmpty || context.contains(lift)
                // A rep max on the far side of another lift belongs to that lift, not to this percentage.
                let ownRepMaxes = repMaxes.filter { repMax in
                    let between = NSUnionRange(repMax.range, match.range)
                    return !mentions.contains { $0.lift != lift && NSIntersectionRange($0.range, between).length > 0 }
                }
                let reps = nearest(ownRepMaxes, to: match.range, preferAfter: readsForward, range: \.range)?.reps
                    ?? (sameLift ? contextReps : nil) ?? 1
                return [LoadTarget(percentages: values, isRange: isRange, liftID: lift.id, reps: reps)]
            }
            let sets = groups[index] == .other ? [] : setTargets(in: line, context: context)
                .filter { set in !targets.contains { $0.liftID == set.liftID } }
            if !mentions.isEmpty {
                let lifts = contextLifts(mentions, in: line)
                if lifts != context { contextReps = nil }
                context = lifts
            }
            if let last = repMaxes.last { contextReps = last.reps }
            return WorkoutLine(id: index, text: line, targets: groups[index] == .other ? [] : targets, sets: sets, group: groups[index])
        }
    }

    /// Lifts that lines without a lift of their own refer to. "Back Squat + Press" means both, while in
    /// "Front Squat/Back Squat" everyone does one of them and the first is the main one.
    private static func contextLifts(_ mentions: [Lift.Mention], in line: String) -> [Lift] {
        let ns = line as NSString
        var lifts = [mentions[0].lift]
        for (previous, next) in zip(mentions, mentions.dropFirst()) {
            let gap = NSRange(location: previous.range.upperBound, length: next.range.location - previous.range.upperBound)
            switch ns.substring(with: gap).trimmingCharacters(in: .whitespaces) {
            case "/", "or": continue
            case "+", "&", ",", "and": if !lifts.contains(next.lift) { lifts.append(next.lift) }
            default: lifts = [next.lift]
            }
        }
        return lifts
    }

    /// In "BOR - 5 × 5 + 5 × 5 Dips" a scheme belongs to the lifts before it, in "5 × 5 BOR + 5 × 8 Bench" to those after.
    private static func setTargets(in line: String, context: [Lift]) -> [SetTarget] {
        let header = PartHeader(line)?.body ?? line
        let body = GroupLabel(header)?.body ?? header
        let mentions = Lift.mentions(in: body)
        let schemes = setsRegex.matches(in: body, range: NSRange(location: 0, length: (body as NSString).length))
        guard let first = schemes.first else { return [] }
        let liftsLead = mentions.first.map { $0.range.location < first.range.location } ?? false
        var found: [SetTarget] = []
        for (index, scheme) in schemes.enumerated() {
            let reps = Int((body as NSString).substring(with: scheme.range(at: 1)))!
            guard (1...12).contains(reps) else { continue }
            let previousEnd = index == 0 ? 0 : schemes[index - 1].range.upperBound
            let nextStart = index + 1 < schemes.count ? schemes[index + 1].range.location : Int.max
            let before = mentions.filter { $0.range.location >= previousEnd && $0.range.location < scheme.range.location }.map(\.lift)
            let after = mentions.filter { $0.range.location > scheme.range.location && $0.range.location < nextStart }.map(\.lift)
            var lifts = liftsLead ? (before.isEmpty ? after : before) : (after.isEmpty ? before : after)
            if mentions.isEmpty { lifts = context }
            for lift in lifts where !found.contains(SetTarget(liftID: lift.id, reps: reps)) {
                found.append(SetTarget(liftID: lift.id, reps: reps))
            }
        }
        return found
    }

    private static var testVerb: Regex<(Substring, Substring)> { /\b(find|build|establish|test|work(?:ing)? up|max out|hit|new|re-?test|attempt)\b/.ignoresCase() }

    /// Rep maxes and benchmarks this workout asks for, in reading order.
    static func tests(in text: String, start: Day? = nil, on day: Day = .today) -> [TestPrompt.Kind] {
        let allLines = text.components(separatedBy: .newlines)
        let lines = zip(allLines, GroupMatcher.matches(lines: allLines, start: start, on: day)).map { $1 == .other ? "" : $0 }
        var context: [Lift] = []
        var found: [TestPrompt.Kind] = []
        for (index, line) in lines.enumerated() {
            let mentions = Lift.mentions(in: line)
            if let benchmark = Benchmark.titled(in: line) { found.append(.benchmark(benchmark.id)) }
            let hasVerb = line.contains(testVerb)
            for repMax in repMaxes(in: line) where Lift.trackedReps.contains(repMax.reps) {
                let before = (line as NSString).substring(to: repMax.range.location).trimmingCharacters(in: .whitespaces).lowercased()
                let isReference = before.hasSuffix("%") || before.hasSuffix("@") || before.hasSuffix("of")
                    || (before.hasSuffix("your") && !hasVerb)
                if isReference || (line.contains("%") && !hasVerb) { continue }
                // "Chin Up 5RM & Incline Bench 8RM": a lift right in front of its rep max wins over the next one.
                let adjacent = mentions.last { mention in
                    guard mention.range.upperBound <= repMax.range.location else { return false }
                    let gap = NSRange(location: mention.range.upperBound, length: repMax.range.location - mention.range.upperBound)
                    return (line as NSString).substring(with: gap).allSatisfy { " -–:".contains($0) }
                }
                if let lift = (adjacent ?? nearest(mentions, to: repMax.range, preferAfter: true, range: \.range))?.lift
                    ?? context.first ?? nextLift(after: index, in: lines) {
                    found.append(.lift(lift.id, reps: repMax.reps))
                }
            }
            if !mentions.isEmpty { context = contextLifts(mentions, in: line) }
        }
        var seen = Set<TestPrompt.Kind>()
        return found.filter { seen.insert($0).inserted }
    }

    private static func nextLift(after index: Int, in lines: [String]) -> Lift? {
        lines.dropFirst(index + 1).lazy.compactMap { Lift.mentions(in: $0).first?.lift }.first
    }

    private static func repMaxes(in line: String) -> [RepMax] {
        let ns = line as NSString
        return rmRegex.matches(in: line, range: NSRange(location: 0, length: ns.length)).compactMap { match in
            let digits = match.range(at: 1)
            let reps = digits.location == NSNotFound ? 1 : Int(ns.substring(with: digits))!
            return (1...20).contains(reps) ? RepMax(reps: reps, range: match.range) : nil
        }
    }

    private static func nearest<T>(_ items: [T], to target: NSRange, preferAfter: Bool, range: (T) -> NSRange) -> T? {
        let before = items.last { range($0).location < target.location }
        let after = items.first { range($0).location > target.location }
        return preferAfter ? after ?? before : before ?? after
    }
}

public extension LoadTarget {
    struct Resolved: Hashable, Sendable {
        /// Rounded to loadable plates.
        public let kg: [Double]
        public let source: RecordBook.WorkingMax
        /// The parent lift, when the lift itself has no PR.
        public let standIn: Lift?
    }

    func resolve(with book: RecordBook) -> Resolved? {
        func resolved(_ id: String, standIn: Lift?) -> Resolved? {
            book.workingMax(lift: id, reps: reps).map { max in
                Resolved(kg: percentages.map { Plates.round(max.kg * $0 / 100) }, source: max, standIn: standIn)
            }
        }
        return resolved(liftID, standIn: nil) ?? Lift.parent(of: liftID).flatMap { resolved($0, standIn: Lift.find($0)) }
    }

    var liftName: String { Lift.find(liftID)?.name ?? liftID }

    /// e.g. "75-80% of 5RM Back Squat"
    var label: String {
        percentages.map { $0.formatted(.number.precision(.fractionLength(0...1))) }.joined(separator: isRange ? "-" : "/")
            + "% of \(reps)RM \(liftName)"
    }

    /// e.g. "60-65 kg", with "~" when no matching PR exists. Nil when the lift has no PR at all.
    func loadText(with book: RecordBook) -> String? {
        resolve(with: book).map { resolved in
            (resolved.source.isEstimate || resolved.standIn != nil ? "~" : "")
                + resolved.kg.map { $0.kgText.replacingOccurrences(of: " kg", with: "") }.joined(separator: isRange ? "-" : " / ") + " kg"
        }
    }

    func basisText(with book: RecordBook) -> String {
        guard let resolved = resolve(with: book) else { return "\(label): no PR yet" }
        let max = resolved.source
        if let standIn = resolved.standIn { return "\(label): no PR yet, based on your \(max.sourceReps)RM \(standIn.name)" }
        if max.isEstimate { return "\(label), estimated from your \(max.sourceReps)RM" }
        return "\(label) (\(max.kg.kgText)" + (max.sourceReps == reps ? ")" : ", your \(max.sourceReps)RM)")
    }
}
