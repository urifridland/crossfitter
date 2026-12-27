import Foundation

public struct Benchmark: Identifiable, Hashable, Sendable {
    public enum Category: String, CaseIterable, Sendable {
        case girls = "Girls", heroes = "Heroes", classics = "Classics", open = "Open"
    }

    public let id: String
    public let name: String
    public let category: Category
    public let kind: Score.Kind
    /// Empty when the app only knows the name.
    public let details: String
    let aliases: [String]

    private init(_ name: String, _ category: Category, _ kind: Score.Kind, _ details: String = "", aliases: [String] = []) {
        id = name.lowercased().replacingOccurrences(of: " ", with: "-")
        self.name = name
        self.category = category
        self.kind = kind
        self.details = details
        self.aliases = [name] + aliases
    }

    public static let all: [Benchmark] = girls + heroes + classics + open

    private static let girls: [Benchmark] = [
        .init("Amanda", .girls, .time, "9-7-5 for time:\nRing muscle-ups\nSquat snatches (60/43 kg)"),
        .init("Angie", .girls, .time, "For time:\n100 pull-ups\n100 push-ups\n100 sit-ups\n100 air squats"),
        .init("Annie", .girls, .time, "50-40-30-20-10 for time:\nDouble-unders\nSit-ups"),
        .init("Barbara", .girls, .time, "5 rounds, 3 min rest between rounds:\n20 pull-ups\n30 push-ups\n40 sit-ups\n50 air squats"),
        .init("Barbara Ann", .girls, .time),
        .init("Candy", .girls, .time, "5 rounds for time:\n20 pull-ups\n40 push-ups\n60 air squats"),
        .init("Charlotte", .girls, .time, "21-15-9 for time:\nOverhead squats (43/30 kg)\nSumo deadlift high pulls (43/30 kg)"),
        .init("Chelsea", .girls, .rounds, "EMOM 30 min:\n5 pull-ups\n10 push-ups\n15 air squats"),
        .init("Cindy", .girls, .rounds, "AMRAP 20 min:\n5 pull-ups\n10 push-ups\n15 air squats"),
        .init("Diane", .girls, .time, "21-15-9 for time:\nDeadlifts (102/70 kg)\nHandstand push-ups"),
        .init("Elizabeth", .girls, .time, "21-15-9 for time:\nCleans (60/43 kg)\nRing dips"),
        .init("Eva", .girls, .time, "5 rounds for time:\n800 m run\n30 kettlebell swings (32/24 kg)\n30 pull-ups"),
        .init("Fran", .girls, .time, "21-15-9 for time:\nThrusters (43/30 kg)\nPull-ups"),
        .init("Grace", .girls, .time, "For time:\n30 clean and jerks (60/43 kg)"),
        .init("Grettel", .girls, .time, "10 rounds for time:\n3 clean and jerks (60/43 kg)\n3 bar-facing burpees", aliases: ["Gretel"]),
        .init("Gwen", .girls, .reps, "15-12-9 touch-and-go clean and jerks, unbroken, for load"),
        .init("Helen", .girls, .time, "3 rounds for time:\n400 m run\n21 kettlebell swings (24/16 kg)\n12 pull-ups"),
        .init("Isabel", .girls, .time, "For time:\n30 snatches (60/43 kg)"),
        .init("Jackie", .girls, .time, "For time:\n1000 m row\n50 thrusters (20/15 kg)\n30 pull-ups"),
        .init("Karen", .girls, .time, "For time:\n150 wall balls (20/14 lb)"),
        .init("Kelly", .girls, .time, "5 rounds for time:\n400 m run\n30 box jumps (24/20 in)\n30 wall balls (20/14 lb)"),
        .init("Linda", .girls, .time, "10-9-8-7-6-5-4-3-2-1 for time:\nDeadlift (1.5x bodyweight)\nBench press (bodyweight)\nClean (0.75x bodyweight)"),
        .init("Lynne", .girls, .reps, "5 rounds for max reps:\nBench press (bodyweight)\nPull-ups"),
        .init("Marguerita", .girls, .time, "50 rounds for time:\n1 burpee\n1 push-up\n1 jumping jack\n1 sit-up\n1 handstand"),
        .init("Mary", .girls, .rounds, "AMRAP 20 min:\n5 handstand push-ups\n10 alternating pistols\n15 pull-ups", aliases: ["Marry"]),
        .init("Nancy", .girls, .time, "5 rounds for time:\n400 m run\n15 overhead squats (43/30 kg)"),
        .init("Nicole", .girls, .reps, "AMRAP 20 min:\n400 m run\nMax rep pull-ups"),
    ]

    private static let heroes: [Benchmark] = [
        .init("Badger", .heroes, .time, "3 rounds for time:\n30 squat cleans (43/30 kg)\n30 pull-ups\n800 m run"),
        .init("Chad", .heroes, .time, "For time:\n1000 box step-ups (20 in) with a 20/15 kg pack"),
        .init("Daniel", .heroes, .time, "For time:\n50 pull-ups\n400 m run\n21 thrusters (43/30 kg)\n800 m run\n21 thrusters\n400 m run\n50 pull-ups"),
        .init("Danny", .heroes, .rounds),
        .init("DT", .heroes, .time, "5 rounds for time (70/47 kg):\n12 deadlifts\n9 hang power cleans\n6 push jerks"),
        .init("Griff", .heroes, .time, "2 rounds for time:\n800 m run\n400 m run backwards"),
        .init("Hansen", .heroes, .time),
        .init("Holleyman", .heroes, .time),
        .init("Jason", .heroes, .time),
        .init("Josh", .heroes, .time),
        .init("JT", .heroes, .time, "21-15-9 for time:\nHandstand push-ups\nRing dips\nPush-ups"),
        .init("Kalsu", .heroes, .time, "For time:\n100 thrusters (60/43 kg)\n5 burpees at the start of every minute"),
        .init("Loredo", .heroes, .time, "6 rounds for time:\n24 air squats\n24 push-ups\n24 walking lunge steps\n400 m run"),
        .init("Lumberjack 20", .heroes, .time),
        .init("McGhee", .heroes, .rounds),
        .init("Michael", .heroes, .time, "3 rounds for time:\n800 m run\n50 back extensions\n50 sit-ups"),
        .init("Murph", .heroes, .time, "For time, with a 20/14 lb vest:\n1 mile run\n100 pull-ups\n200 push-ups\n300 air squats\n1 mile run"),
        .init("Nate", .heroes, .rounds, "AMRAP 20 min:\n2 muscle-ups\n4 handstand push-ups\n8 kettlebell swings (32/24 kg)"),
        .init("Randy", .heroes, .time, "For time:\n75 power snatches (34/25 kg)"),
        .init("Ryan", .heroes, .time, "5 rounds for time:\n7 muscle-ups\n21 burpees"),
        .init("The Seven", .heroes, .time),
        .init("Tommy V", .heroes, .time),
        .init("Wittman", .heroes, .time),
        .init("Zachary Tellier", .heroes, .time),
    ]

    private static let classics: [Benchmark] = [
        .init("Cindy XXX", .classics, .rounds),
        .init("Fight Gone Bad", .classics, .reps, "3 rounds, 1 min per station, 1 min rest between rounds:\nWall balls (20/14 lb)\nSumo deadlift high pulls (35/25 kg)\nBox jumps (20 in)\nPush press (35/25 kg)\nRow (calories)", aliases: ["FGB"]),
        .init("Filthy Fifty", .classics, .time, "For time, 50 reps each:\nBox jumps\nJumping pull-ups\nKettlebell swings (16/12 kg)\nWalking lunges\nKnees-to-elbows\nPush press (20/15 kg)\nBack extensions\nWall balls\nBurpees\nDouble-unders", aliases: ["Filthy 50"]),
        .init("Jennifer", .classics, .rounds, "AMRAP 26 min:\n10 pull-ups\n15 kettlebell swings (24/16 kg)\n20 box jumps (24/20 in)"),
    ]

    private static let timedOpen: Set<String> = [
        "14.5", "15.5", "16.5", "17.1", "17.5", "18.2", "18.3", "18.4", "19.3", "19.4", "19.5", "20.1", "20.3", "20.4", "20.5",
        "21.1", "21.2", "21.3", "22.2", "22.3", "24.1", "24.3", "25.2", "25.3", "26.1", "26.2", "26.3",
    ]

    private static let open: [Benchmark] = {
        let counts = [11: 6, 12: 5, 13: 5, 14: 5, 15: 5, 16: 5, 17: 5, 18: 5, 19: 5, 20: 5, 21: 3, 22: 3, 23: 3, 24: 3, 25: 3, 26: 3]
        return counts.keys.sorted(by: >).flatMap { year in
            (1...counts[year]!).map { number in
                let name = "\(year).\(number)"
                return .init(name, .open, timedOpen.contains(name) ? .time : .reps, OpenWorkouts.details(name), aliases: ["Open \(name)"])
            }
        }
    }()

    private static let byID = Dictionary(uniqueKeysWithValues: all.map { ($0.id, $0) })
    private static let byName: [String: Benchmark] = {
        var map: [String: Benchmark] = [:]
        for benchmark in all { for alias in benchmark.aliases { map[alias.lowercased()] = benchmark } }
        return map
    }()

    public static func find(_ id: String) -> Benchmark? { byID[id] }

    /// The benchmark a note line starts with, and the rest of the line.
    static func prefix(of line: String) -> (Benchmark, String)? {
        let lower = line.lowercased()
        for name in byName.keys.sorted(by: { $0.count > $1.count }) where lower.hasPrefix(name) {
            let rest = line.dropFirst(name.count)
            if let next = rest.first, next.isLetter || next.isNumber { continue }
            return (byName[name]!, String(rest))
        }
        return nil
    }

    /// Finds a benchmark only when it is quoted or heads its line, because many share names with people.
    static func titled(in line: String) -> Benchmark? {
        for match in line.matches(of: /["“”'‘’״]([^"“”'‘’״]+)["“”'‘’״]/) {
            if let hit = byName[match.1.trimmingCharacters(in: .whitespaces).lowercased()] { return hit }
        }
        let label = /^\W*(?:(?:benchmark|hero|girl|wod|metcon|workout|crossfit|test|open|part [a-z]|[a-z][.)])\W+)*/.ignoresCase()
        let title = line.replacing(label, with: "", maxReplacements: 1)
        let head = title.split(maxSplits: 1, omittingEmptySubsequences: false, whereSeparator: { "-–—:(,".contains($0) }).first ?? ""
        return byName[head.trimmingCharacters(in: CharacterSet.alphanumerics.inverted).lowercased()]
    }
}
