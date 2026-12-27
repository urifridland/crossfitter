import Foundation

/// The experience groups a workout is written for, e.g. "Group C (1 year - 3 years): ...".
struct GroupLabel {
    let letters: Set<Character>
    /// Months of training this line is meant for, when the coach wrote them.
    let months: Range<Double>?
    let isEveryone: Bool
    /// The line without its label.
    let body: String

    private static let regex = try! NSRegularExpression(
        pattern: #"^\s*(?:((?i:all\s+groups?))|(?i:groups?)\s+([A-Z](?:\s*(?:,|&|\+|/|-|(?i:and))?\s*[A-Z](?![A-Za-z]))*))(?![A-Za-z])\s*(?:\(([^)]*)\))?\s*[:)\-–]*\s*"#)

    init?(_ line: String) {
        let ns = line as NSString
        guard let match = Self.regex.firstMatch(in: line, range: NSRange(location: 0, length: ns.length)) else { return nil }
        func group(_ index: Int) -> String? {
            match.range(at: index).location == NSNotFound ? nil : ns.substring(with: match.range(at: index))
        }
        isEveryone = group(1) != nil
        letters = group(2).map(Self.letters) ?? []
        months = group(3).flatMap(Self.months)
        body = ns.substring(from: match.range.upperBound)
    }

    private static func letters(_ text: String) -> Set<Character> {
        let compact = text.filter { !$0.isWhitespace }
        let named = compact.filter { $0.isUppercase }
        guard compact.count == 3, compact.contains("-"),
              let first = named.unicodeScalars.first?.value, let last = named.unicodeScalars.last?.value, first <= last else { return Set(named) }
        return Set((first...last).compactMap { UnicodeScalar($0).map(Character.init) })
    }

    /// "0 - 3 months", "1 year - 3 years", "3 years +", "1+ Yrs" or "1 year and above".
    private static func months(_ text: String) -> Range<Double>? {
        let parts = text.matches(of: /(\d+(?:\.\d+)?)\s*\+?\s*(month|mo|year|yr)?/.ignoresCase())
        guard let first = parts.first, let last = parts.last, let lastUnit = last.2 else { return nil }
        func value(_ number: Substring, _ unit: Substring) -> Double { Double(number)! * (unit.lowercased().hasPrefix("y") ? 12 : 1) }
        let lower = value(first.1, first.2 ?? lastUnit)
        if parts.count == 1 { return text.contains(/\+|above|more|over/.ignoresCase()) ? lower..<Double.infinity : nil }
        let upper = value(last.1, lastUnit)
        return parts.count == 2 && lower < upper ? lower..<upper : nil
    }
}

public enum GroupMatch: Hashable, Sendable {
    case mine, other
}

/// Decides which lines of one workout text are for someone with a given amount of training.
struct GroupMatcher {
    private let months: Double
    private let myLetters: Set<Character>

    /// The gym's usual groups, for workouts that name them without saying how much experience they mean.
    private static let usual: [(Character, Range<Double>)] = [("A", 0..<3), ("B", 3..<12), ("C", 12..<36), ("D", 36..<Double.infinity)]

    /// Nil when the start date is unknown, so nothing gets highlighted or hidden.
    init?(lines: [String], start: Day?, on day: Day) {
        guard let start, start <= day else { return nil }
        let months = Double(Calendar(identifier: .gregorian).dateComponents([.month], from: start.date, to: day.date).month!)
        self.months = months
        let stated = lines.compactMap(GroupLabel.init).filter { $0.letters.count == 1 && $0.months?.contains(months) == true }
        myLetters = stated.isEmpty ? Set(Self.usual.filter { $0.1.contains(months) }.map(\.0)) : Set(stated.flatMap(\.letters))
    }

    func match(_ label: GroupLabel) -> GroupMatch? {
        if label.isEveryone { return .mine }
        if let range = label.months { return range.contains(months) ? .mine : .other }
        if !label.letters.isDisjoint(with: myLetters) { return .mine }
        // "Group C pauses at the knee. Group D focuses on ..." is still worth reading for group D.
        let mentionsMe = myLetters.contains { label.body.contains("Group \($0)") }
        return mentionsMe ? nil : .other
    }

    /// One entry per line. A label alone on its line also covers the lines below it, up to a blank one.
    static func matches(lines: [String], start: Day?, on day: Day) -> [GroupMatch?] {
        guard let matcher = GroupMatcher(lines: lines, start: start, on: day) else { return lines.map { _ in nil } }
        var inherited: GroupMatch?
        return lines.map { line in
            if let label = GroupLabel(line) {
                let match = matcher.match(label)
                inherited = label.body.isEmpty ? match : nil
                return match
            }
            if line.trimmingCharacters(in: .whitespaces).isEmpty || PartHeader(line) != nil { inherited = nil }
            return inherited
        }
    }
}
