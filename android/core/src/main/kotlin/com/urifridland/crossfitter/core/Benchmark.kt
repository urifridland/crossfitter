package com.urifridland.crossfitter.core

class Benchmark private constructor(
    val name: String,
    val category: Category,
    val kind: Score.Kind,
    /** Empty when the app only knows the name. */
    val details: String = "",
    aliases: List<String> = emptyList(),
) {
    enum class Category(val title: String) { GIRLS("Girls"), HEROES("Heroes"), CLASSICS("Classics"), OPEN("Open") }

    val id = name.lowercase().replace(" ", "-")
    private val aliases = listOf(name) + aliases

    companion object {
        private val girls = listOf(
            Benchmark("Amanda", Category.GIRLS, Score.Kind.TIME, "9-7-5 for time:\nRing muscle-ups\nSquat snatches (60/43 kg)"),
            Benchmark("Angie", Category.GIRLS, Score.Kind.TIME, "For time:\n100 pull-ups\n100 push-ups\n100 sit-ups\n100 air squats"),
            Benchmark("Annie", Category.GIRLS, Score.Kind.TIME, "50-40-30-20-10 for time:\nDouble-unders\nSit-ups"),
            Benchmark("Barbara", Category.GIRLS, Score.Kind.TIME, "5 rounds, 3 min rest between rounds:\n20 pull-ups\n30 push-ups\n40 sit-ups\n50 air squats"),
            Benchmark("Barbara Ann", Category.GIRLS, Score.Kind.TIME),
            Benchmark("Candy", Category.GIRLS, Score.Kind.TIME, "5 rounds for time:\n20 pull-ups\n40 push-ups\n60 air squats"),
            Benchmark("Charlotte", Category.GIRLS, Score.Kind.TIME, "21-15-9 for time:\nOverhead squats (43/30 kg)\nSumo deadlift high pulls (43/30 kg)"),
            Benchmark("Chelsea", Category.GIRLS, Score.Kind.ROUNDS, "EMOM 30 min:\n5 pull-ups\n10 push-ups\n15 air squats"),
            Benchmark("Cindy", Category.GIRLS, Score.Kind.ROUNDS, "AMRAP 20 min:\n5 pull-ups\n10 push-ups\n15 air squats"),
            Benchmark("Diane", Category.GIRLS, Score.Kind.TIME, "21-15-9 for time:\nDeadlifts (102/70 kg)\nHandstand push-ups"),
            Benchmark("Elizabeth", Category.GIRLS, Score.Kind.TIME, "21-15-9 for time:\nCleans (60/43 kg)\nRing dips"),
            Benchmark("Eva", Category.GIRLS, Score.Kind.TIME, "5 rounds for time:\n800 m run\n30 kettlebell swings (32/24 kg)\n30 pull-ups"),
            Benchmark("Fran", Category.GIRLS, Score.Kind.TIME, "21-15-9 for time:\nThrusters (43/30 kg)\nPull-ups"),
            Benchmark("Grace", Category.GIRLS, Score.Kind.TIME, "For time:\n30 clean and jerks (60/43 kg)"),
            Benchmark("Grettel", Category.GIRLS, Score.Kind.TIME, "10 rounds for time:\n3 clean and jerks (60/43 kg)\n3 bar-facing burpees", aliases = listOf("Gretel")),
            Benchmark("Gwen", Category.GIRLS, Score.Kind.REPS, "15-12-9 touch-and-go clean and jerks, unbroken, for load"),
            Benchmark("Helen", Category.GIRLS, Score.Kind.TIME, "3 rounds for time:\n400 m run\n21 kettlebell swings (24/16 kg)\n12 pull-ups"),
            Benchmark("Isabel", Category.GIRLS, Score.Kind.TIME, "For time:\n30 snatches (60/43 kg)"),
            Benchmark("Jackie", Category.GIRLS, Score.Kind.TIME, "For time:\n1000 m row\n50 thrusters (20/15 kg)\n30 pull-ups"),
            Benchmark("Karen", Category.GIRLS, Score.Kind.TIME, "For time:\n150 wall balls (20/14 lb)"),
            Benchmark("Kelly", Category.GIRLS, Score.Kind.TIME, "5 rounds for time:\n400 m run\n30 box jumps (24/20 in)\n30 wall balls (20/14 lb)"),
            Benchmark("Linda", Category.GIRLS, Score.Kind.TIME, "10-9-8-7-6-5-4-3-2-1 for time:\nDeadlift (1.5x bodyweight)\nBench press (bodyweight)\nClean (0.75x bodyweight)"),
            Benchmark("Lynne", Category.GIRLS, Score.Kind.REPS, "5 rounds for max reps:\nBench press (bodyweight)\nPull-ups"),
            Benchmark("Marguerita", Category.GIRLS, Score.Kind.TIME, "50 rounds for time:\n1 burpee\n1 push-up\n1 jumping jack\n1 sit-up\n1 handstand"),
            Benchmark("Mary", Category.GIRLS, Score.Kind.ROUNDS, "AMRAP 20 min:\n5 handstand push-ups\n10 alternating pistols\n15 pull-ups", aliases = listOf("Marry")),
            Benchmark("Nancy", Category.GIRLS, Score.Kind.TIME, "5 rounds for time:\n400 m run\n15 overhead squats (43/30 kg)"),
            Benchmark("Nicole", Category.GIRLS, Score.Kind.REPS, "AMRAP 20 min:\n400 m run\nMax rep pull-ups"),
        )

        private val heroes = listOf(
            Benchmark("Badger", Category.HEROES, Score.Kind.TIME, "3 rounds for time:\n30 squat cleans (43/30 kg)\n30 pull-ups\n800 m run"),
            Benchmark("Chad", Category.HEROES, Score.Kind.TIME, "For time:\n1000 box step-ups (20 in) with a 20/15 kg pack"),
            Benchmark("Daniel", Category.HEROES, Score.Kind.TIME, "For time:\n50 pull-ups\n400 m run\n21 thrusters (43/30 kg)\n800 m run\n21 thrusters\n400 m run\n50 pull-ups"),
            Benchmark("Danny", Category.HEROES, Score.Kind.ROUNDS),
            Benchmark("DT", Category.HEROES, Score.Kind.TIME, "5 rounds for time (70/47 kg):\n12 deadlifts\n9 hang power cleans\n6 push jerks"),
            Benchmark("Griff", Category.HEROES, Score.Kind.TIME, "2 rounds for time:\n800 m run\n400 m run backwards"),
            Benchmark("Hansen", Category.HEROES, Score.Kind.TIME),
            Benchmark("Holleyman", Category.HEROES, Score.Kind.TIME),
            Benchmark("Jason", Category.HEROES, Score.Kind.TIME),
            Benchmark("Josh", Category.HEROES, Score.Kind.TIME),
            Benchmark("JT", Category.HEROES, Score.Kind.TIME, "21-15-9 for time:\nHandstand push-ups\nRing dips\nPush-ups"),
            Benchmark("Kalsu", Category.HEROES, Score.Kind.TIME, "For time:\n100 thrusters (60/43 kg)\n5 burpees at the start of every minute"),
            Benchmark("Loredo", Category.HEROES, Score.Kind.TIME, "6 rounds for time:\n24 air squats\n24 push-ups\n24 walking lunge steps\n400 m run"),
            Benchmark("Lumberjack 20", Category.HEROES, Score.Kind.TIME),
            Benchmark("McGhee", Category.HEROES, Score.Kind.ROUNDS),
            Benchmark("Michael", Category.HEROES, Score.Kind.TIME, "3 rounds for time:\n800 m run\n50 back extensions\n50 sit-ups"),
            Benchmark("Murph", Category.HEROES, Score.Kind.TIME, "For time, with a 20/14 lb vest:\n1 mile run\n100 pull-ups\n200 push-ups\n300 air squats\n1 mile run"),
            Benchmark("Nate", Category.HEROES, Score.Kind.ROUNDS, "AMRAP 20 min:\n2 muscle-ups\n4 handstand push-ups\n8 kettlebell swings (32/24 kg)"),
            Benchmark("Randy", Category.HEROES, Score.Kind.TIME, "For time:\n75 power snatches (34/25 kg)"),
            Benchmark("Ryan", Category.HEROES, Score.Kind.TIME, "5 rounds for time:\n7 muscle-ups\n21 burpees"),
            Benchmark("The Seven", Category.HEROES, Score.Kind.TIME),
            Benchmark("Tommy V", Category.HEROES, Score.Kind.TIME),
            Benchmark("Wittman", Category.HEROES, Score.Kind.TIME),
            Benchmark("Zachary Tellier", Category.HEROES, Score.Kind.TIME),
        )

        private val classics = listOf(
            Benchmark("Cindy XXX", Category.CLASSICS, Score.Kind.ROUNDS),
            Benchmark("Fight Gone Bad", Category.CLASSICS, Score.Kind.REPS, "3 rounds, 1 min per station, 1 min rest between rounds:\nWall balls (20/14 lb)\nSumo deadlift high pulls (35/25 kg)\nBox jumps (20 in)\nPush press (35/25 kg)\nRow (calories)", aliases = listOf("FGB")),
            Benchmark("Filthy Fifty", Category.CLASSICS, Score.Kind.TIME, "For time, 50 reps each:\nBox jumps\nJumping pull-ups\nKettlebell swings (16/12 kg)\nWalking lunges\nKnees-to-elbows\nPush press (20/15 kg)\nBack extensions\nWall balls\nBurpees\nDouble-unders", aliases = listOf("Filthy 50")),
            Benchmark("Jennifer", Category.CLASSICS, Score.Kind.ROUNDS, "AMRAP 26 min:\n10 pull-ups\n15 kettlebell swings (24/16 kg)\n20 box jumps (24/20 in)"),
        )

        private val timedOpen = setOf(
            "14.5", "15.5", "16.5", "17.1", "17.5", "18.2", "18.3", "18.4", "19.3", "19.4", "19.5", "20.1", "20.3", "20.4", "20.5",
            "21.1", "21.2", "21.3", "22.2", "22.3", "24.1", "24.3", "25.2", "25.3", "26.1", "26.2", "26.3",
        )

        private val open = (26 downTo 11).flatMap { year ->
            val count = when { year == 11 -> 6; year <= 20 -> 5; else -> 3 }
            (1..count).map { number ->
                val name = "$year.$number"
                Benchmark(name, Category.OPEN, if (name in timedOpen) Score.Kind.TIME else Score.Kind.REPS, OpenWorkouts.details(name), listOf("Open $name"))
            }
        }

        val all: List<Benchmark> = girls + heroes + classics + open

        private val byId = all.associateBy { it.id }
        private val byName = all.flatMap { benchmark -> benchmark.aliases.map { it.lowercase() to benchmark } }.toMap()
        private val namesByLength = byName.keys.sortedByDescending { it.length }

        fun find(id: String): Benchmark? = byId[id]

        /** The benchmark a note line starts with, and the rest of the line. */
        internal fun prefix(line: String): Pair<Benchmark, String>? {
            val lower = line.lowercase()
            for (name in namesByLength) {
                if (!lower.startsWith(name)) continue
                val rest = line.drop(name.length)
                if (rest.firstOrNull()?.isLetterOrDigit() == true) continue
                return byName.getValue(name) to rest
            }
            return null
        }

        private val quoted = Regex("[\"“”'‘’״]([^\"“”'‘’״]+)[\"“”'‘’״]")
        private val label = Regex(
            """^\W*(?:(?:benchmark|hero|girl|wod|metcon|workout|crossfit|test|open|part [a-z]|[a-z][.)])\W+)*""", RegexOption.IGNORE_CASE)

        /** Finds a benchmark only when it is quoted or heads its line, because many share names with people. */
        internal fun titled(line: String): Benchmark? {
            for (match in quoted.findAll(line)) byName[match.groupValues[1].trim().lowercase()]?.let { return it }
            val head = line.replaceFirst(label, "").split(*"-–—:(,".toCharArray(), limit = 2).first()
            return byName[head.trim { !it.isLetterOrDigit() }.lowercase()]
        }
    }
}
