import Foundation

public struct Lift: Identifiable, Hashable, Sendable {
    public let id: String
    public let name: String
    let aliases: [String]
    /// Abbreviations only trusted in the imported note, where every line is a lift.
    let noteAliases: [String]

    init(_ name: String, _ aliases: [String] = [], note: [String] = []) {
        id = name.lowercased().replacingOccurrences(of: " ", with: "-")
        self.name = name
        self.aliases = [name] + aliases
        noteAliases = note
    }

    public static let trackedReps = [1, 2, 3, 5, 8, 10]

    public static let all: [Lift] = [
        Lift("Back Squat", ["BS"]),
        Lift("Front Squat", ["FS"]),
        Lift("Overhead Squat", ["OHS", "Over Head Squat"]),
        Lift("Deadlift", ["DL", "Dead Lift"]),
        Lift("Sumo Deadlift"),
        Lift("Snatch Grip Deadlift"),
        Lift("Romanian Deadlift", ["RDL"]),
        Lift("Shoulder Press", ["Strict Press", "Overhead Press", "OHP", "Military Press"]),
        Lift("Push Press"),
        Lift("Push Jerk"),
        Lift("Split Jerk"),
        Lift("Bench Press"),
        Lift("Incline Bench Press", ["Inclined Bench Press", "Incline Bench"]),
        Lift("Floor Press"),
        Lift("Clean"),
        Lift("Squat Clean"),
        Lift("Power Clean"),
        Lift("Hang Clean"),
        Lift("Hang Squat Clean"),
        Lift("Hang Power Clean", ["HPC"]),
        Lift("Clean Pull"),
        Lift("Clean and Jerk", ["Clean & Jerk", "C&J", "CJ"]),
        Lift("Snatch"),
        Lift("Squat Snatch"),
        Lift("Power Snatch"),
        Lift("Hang Snatch"),
        Lift("Hang Squat Snatch"),
        Lift("Hang Power Snatch"),
        Lift("Thruster"),
        Lift("Lunge"),
        Lift("Bent Over Row", ["Barbell Bent Over Row", "Barbell Row", "BOR", "Bentover Row"]),
        Lift("Pendlay Row"),
        Lift("Weighted Pull Up", ["Strict Pull Up"], note: ["Weighted PU", "Pull Up"]),
        Lift("Weighted Chin Up", ["Chin Up"]),
        Lift("Weighted Ring Dip", note: ["Ring Dip"]),
    ]

    private static let byID = Dictionary(uniqueKeysWithValues: all.map { ($0.id, $0) })
    private static let byNoteName: [String: Lift] = {
        var map: [String: Lift] = [:]
        for lift in all {
            for alias in lift.aliases + lift.noteAliases { map[noteKey(alias)] = lift }
        }
        return map
    }()

    public static func find(_ id: String) -> Lift? { byID[id] }

    /// The lift whose PR is a useful stand-in, e.g. Clean for Hang Power Clean.
    static func parent(of id: String) -> String? {
        if id == "clean-pull" || id.hasSuffix("-clean") { return "clean" }
        return id.hasSuffix("-snatch") ? "snatch" : nil
    }

    static func named(_ text: String) -> Lift? { byNoteName[noteKey(text)] }

    private static func noteKey(_ text: String) -> String {
        let key = text.lowercased().filter { $0.isLetter || $0 == "&" }
        return key.hasSuffix("s") && key.count > 3 && !key.hasSuffix("press") && key != "ohs" ? String(key.dropLast()) : key
    }

    struct Mention {
        let lift: Lift
        let range: NSRange
    }

    private static let mentionPatterns: [(NSRegularExpression, Lift)] = all
        .flatMap { lift in lift.aliases.map { ($0, lift) } }
        .sorted { $0.0.count > $1.0.count }
        .map { alias, lift in
            let words = alias.split(separator: " ").map { NSRegularExpression.escapedPattern(for: String($0)) }
            // Two- and three-letter abbreviations must be upper case, or ordinary words would match.
            let isAbbreviation = alias.count <= 3
            let pattern = "(?<![A-Za-z])" + words.joined(separator: "[\\s-]*") + (isAbbreviation ? "" : "(?:s|es)?") + "(?![A-Za-z])"
            return (try! NSRegularExpression(pattern: pattern, options: isAbbreviation ? [] : .caseInsensitive), lift)
        }

    /// Lifts mentioned in free text, in reading order. Longer names win, so "hang squat clean" is not also "clean".
    static func mentions(in text: String) -> [Mention] {
        let whole = NSRange(text.startIndex..., in: text)
        var found: [Mention] = []
        for (regex, lift) in mentionPatterns {
            for match in regex.matches(in: text, range: whole)
            where !found.contains(where: { NSIntersectionRange($0.range, match.range).length > 0 }) {
                found.append(Mention(lift: lift, range: match.range))
            }
        }
        return found.sorted { $0.range.location < $1.range.location }
    }
}
