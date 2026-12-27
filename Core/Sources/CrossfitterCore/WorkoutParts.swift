import Foundation

/// A heading a coach writes inside the workout text, e.g. "Strength: Front Squat" or "Metcon #1: 6min AMRAP".
struct PartHeader {
    let kind: WorkoutPart.Kind
    let title: String
    let isNote: Bool
    /// What follows the heading on the same line.
    let body: String

    private static let regex = try! NSRegularExpression(
        pattern: #"^\s*(skills?\s*/\s*strength|strength|strenth|weightlifting|skills?|gymnastics|met-?con|wod|conditioning|warm[\s-]?up|accessor(?:y|ies)|finisher|cool[\s-]?down|mobility|notes?)(\s+notes?)?(?:\s*#?\s*(\d))?\s*(?:[:–-]\s*|$)"#,
        options: .caseInsensitive)

    init?(_ line: String) {
        let ns = line as NSString
        guard let match = Self.regex.firstMatch(in: line, range: NSRange(location: 0, length: ns.length)) else { return nil }
        var word = ns.substring(with: match.range(at: 1)).lowercased()
        if word == "strenth" { word = "strength" }
        kind = WorkoutPart.Kind(heading: word)
        isNote = word.hasPrefix("note") || match.range(at: 2).location != NSNotFound
        let number = match.range(at: 3).location == NSNotFound ? "" : " " + ns.substring(with: match.range(at: 3))
        title = (word == "met-con" ? "Metcon" : word.prefix(1).uppercased() + word.dropFirst()) + number
        body = ns.substring(from: match.range.upperBound).trimmingCharacters(in: .whitespaces)
    }
}

public struct WorkoutPart: Identifiable, Hashable, Sendable {
    public enum Kind: Hashable, Sendable {
        case warmup, skill, strength, metcon, accessory, cooldown, other

        init(heading: String) {
            switch heading.lowercased().filter(\.isLetter) {
            case "strength", "weightlifting", "skillstrength", "skillsstrength": self = .strength
            case "skill", "skills", "gymnastics": self = .skill
            case "metcon", "wod", "conditioning", "finisher": self = .metcon
            case "warmup": self = .warmup
            case "accessory", "accessories": self = .accessory
            case "cooldown", "mobility": self = .cooldown
            default: self = .other
            }
        }
    }

    public let id: Int
    public let kind: Kind
    public let title: String
    /// The rest of the heading line, e.g. "3 RFT".
    public private(set) var headline: WorkoutLine?
    public private(set) var lines: [WorkoutLine]
    public private(set) var notes: [WorkoutLine]

    /// Splits one block of coach text at its headings. Notes join the part they are about, wherever they were written.
    public static func parts(of track: WorkoutTrack, start: Day?, on day: Day) -> [WorkoutPart] {
        var parts: [WorkoutPart] = []
        var current: Int?
        var inNotes = false
        let lines = WorkoutText.annotate(track.text, start: start, on: day)
        let hasHeadings = lines.contains { PartHeader($0.text).map { !$0.isNote } ?? false }
        for line in lines {
            if let header = PartHeader(line.text) {
                inNotes = header.isNote
                let headline = header.body.isEmpty ? nil : line.with(text: header.body)
                if header.isNote, let owner = header.kind == .other ? current : parts.lastIndex(where: { $0.kind == header.kind }) {
                    current = owner
                    if let headline { parts[owner].notes.append(headline.withoutSets) }
                } else {
                    parts.append(WorkoutPart(id: line.id, kind: header.kind, title: header.title,
                                             headline: header.kind == .metcon ? headline?.withoutSets : headline, lines: [], notes: []))
                    current = parts.count - 1
                }
                continue
            }
            if current == nil {
                if line.isBlank { continue }
                // Arbox files the whole text under one section, so text above the first heading is an introduction, not that section.
                let title = hasHeadings ? "Overview" : track.section.isEmpty ? "Workout" : track.section
                parts.append(WorkoutPart(id: line.id, kind: hasHeadings ? .other : Kind(heading: track.section), title: title,
                                         headline: nil, lines: [], notes: []))
                current = parts.count - 1
            }
            if inNotes {
                parts[current!].notes.append(line.withoutSets)
            } else {
                parts[current!].lines.append([.metcon, .other].contains(parts[current!].kind) ? line.withoutSets : line)
            }
        }
        return parts.map { part in
            var part = part
            part.lines = part.lines.trimmingBlanks
            part.notes = part.notes.trimmingBlanks
            return part
        }
    }
}

private extension [WorkoutLine] {
    var trimmingBlanks: [WorkoutLine] {
        Array(drop(while: \.isBlank).reversed().drop(while: \.isBlank).reversed())
    }
}

/// Working sets such as "Front Squat - 5 × 3", matched to the PR for the same number of reps.
public struct SetTarget: Hashable, Sendable {
    public let liftID: String
    public let reps: Int

    public struct Reference: Hashable, Sendable {
        public let entry: LiftEntry
        /// e.g. "3RM Front Squat"
        public let label: String
        /// Set when the exact PR is missing and another one is shown in its place.
        public let missing: String?
    }

    /// The PR for these reps, or else the closest recorded one for the lift or its parent lift.
    public func reference(in book: RecordBook) -> Reference? {
        let wanted = "\(reps)RM \(Lift.find(liftID)?.name ?? liftID)"
        for id in [liftID, Lift.parent(of: liftID)].compactMap({ $0 }) {
            let recorded = Set(book.lifts.filter { $0.liftID == id }.map(\.reps))
            guard let closest = recorded.min(by: { (abs($0 - reps), $0) < (abs($1 - reps), $1) }),
                  let entry = book.best(lift: id, reps: closest) else { continue }
            let label = "\(closest)RM \(Lift.find(id)?.name ?? id)"
            return Reference(entry: entry, label: label, missing: label == wanted ? nil : wanted)
        }
        return nil
    }

    public var missingText: String { "No \(Lift.find(liftID)?.name ?? liftID) PR yet" }
}
