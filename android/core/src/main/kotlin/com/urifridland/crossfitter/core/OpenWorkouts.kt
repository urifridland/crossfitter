package com.urifridland.crossfitter.core

/// Rx versions, from games.crossfit.com. Weights are men/women.
internal object OpenWorkouts {
    fun details(name: String): String {
        val original = repeats[name] ?: return details[name] ?: ""
        return "${details[original] ?: ""}\n\nRepeat of $original"
    }

    private val repeats = mapOf(
        "12.5" to "11.6", "13.3" to "12.4", "14.1" to "11.1", "15.2" to "14.2", "16.5" to "14.5", "17.4" to "16.4",
        "18.5" to "11.6", "20.3" to "18.4", "21.2" to "17.1", "23.1" to "14.4", "25.2" to "22.3",
    )

    private val details = mapOf(
        "11.1" to "AMRAP 10 min:\n30 double-unders\n15 power snatches (35/25 kg)",
        "11.2" to "AMRAP 15 min:\n9 deadlifts (70/45 kg)\n12 push-ups\n15 box jumps (24/20 in)",
        "11.3" to "AMRAP 5 min (75/50 kg):\n1 squat clean\n1 jerk",
        "11.4" to "AMRAP 10 min:\n60 bar-facing burpees\n30 overhead squats (55/40 kg)\n10 muscle-ups",
        "11.5" to "AMRAP 20 min:\n5 power cleans (65/45 kg)\n10 toes-to-bar\n15 wall balls (20/14 lb)",
        "11.6" to "AMRAP 7 min, 3-6-9-12-15-18...\nThrusters (45/29 kg)\nChest-to-bar pull-ups\nAdd 3 reps each round",
        "12.1" to "Max reps in 7 min:\nBurpees to a target 6 in above reach",
        "12.2" to "Max reps in 10 min:\n30 snatches (34/20 kg)\n30 snatches (61/34 kg)\n30 snatches (75/45 kg)\nMax snatches (95/54 kg)",
        "12.3" to "AMRAP 18 min:\n15 box jumps (24/20 in)\n12 push presses (52/34 kg)\n9 toes-to-bar",
        "12.4" to "AMRAP 12 min:\n150 wall balls (20/14 lb)\n90 double-unders\n30 muscle-ups",
        "13.1" to "Max reps in 17 min:\n40 burpees\n30 snatches (34/20 kg)\n30 burpees\n30 snatches (61/34 kg)\n20 burpees\n30 snatches (75/45 kg)\n10 burpees\nMax snatches (95/54 kg)",
        "13.2" to "AMRAP 10 min (52/34 kg):\n5 shoulder-to-overheads\n10 deadlifts\n15 box jumps (24/20 in)",
        "13.4" to "AMRAP 7 min, 3-6-9-12-15-18...\nClean and jerks (61/43 kg)\nToes-to-bar\nAdd 3 reps each round",
        "13.5" to "AMRAP 4 min:\n15 thrusters (45/29 kg)\n15 chest-to-bar pull-ups\nEvery 3 rounds finished in time add 4 min",
        "14.2" to "Every 3 min, 2 rounds of:\n10 overhead squats (43/29 kg)\n10 chest-to-bar pull-ups\nAdd 2 reps to each movement every 3 min, until you can't finish both rounds",
        "14.3" to "Max reps in 8 min:\n10 deadlifts (61/43 kg)\n15 deadlifts (83/61 kg)\n20 deadlifts (102/70 kg)\n25 deadlifts (125/83 kg)\n30 deadlifts (143/93 kg)\n35 deadlifts (165/102 kg)\n15 box jumps (24/20 in) after each set",
        "14.4" to "AMRAP 14 min:\n60 cal row\n50 toes-to-bar\n40 wall balls (20/14 lb)\n30 cleans (61/43 kg)\n20 muscle-ups",
        "14.5" to "21-18-15-12-9-6-3 for time:\nThrusters (43/29 kg)\nBurpees",
        "15.1" to "AMRAP 9 min (52/34 kg):\n15 toes-to-bar\n10 deadlifts\n5 snatches\n\nThen 15.1a, in 6 min:\n1RM clean and jerk",
        "15.3" to "AMRAP 14 min:\n7 muscle-ups\n50 wall balls (20/14 lb)\n100 double-unders",
        "15.4" to "AMRAP 8 min:\nHandstand push-ups: 3-6-9-12-15-18-21...\nCleans (83/56 kg): 3-3-3-6-6-6-9...",
        "15.5" to "27-21-15-9 for time:\nRow (calories)\nThrusters (43/29 kg)",
        "16.1" to "AMRAP 20 min:\n25 ft overhead walking lunge (43/29 kg)\n8 burpees\n25 ft overhead walking lunge\n8 chest-to-bar pull-ups",
        "16.2" to "Max reps, 5 rounds of:\n25 toes-to-bar\n50 double-unders\nSquat cleans: 15-13-11-9-7\n(61/38, 83/52, 102/65, 125/79, 143/93 kg)\nStart with 4 min; each round finished in time adds 4 min, up to 20",
        "16.3" to "AMRAP 7 min:\n10 power snatches (34/25 kg)\n3 bar muscle-ups",
        "16.4" to "AMRAP 13 min:\n55 deadlifts (102/70 kg)\n55 wall balls (20/14 lb)\n55 cal row\n55 handstand push-ups",
        "17.1" to "For time, 20 min cap:\n10-20-30-40-50 dumbbell snatches (22.5/15 kg)\n15 burpee box jump-overs (24/20 in) after each set",
        "17.2" to "AMRAP 12 min (two 22.5/15 kg dumbbells):\n50 ft walking lunge\n16 toes-to-bar\n8 power cleans\nEvery 2 rounds, switch between toes-to-bar and bar muscle-ups",
        "17.3" to "3 rounds of each, chest-to-bar pull-ups + squat snatches:\n6 + 6 (43/29 kg)\n7 + 5 (61/43 kg)\n8 + 4 (83/61 kg)\n9 + 3 (102/70 kg)\n10 + 2 (111/79 kg)\n11 + 1 (120/83 kg)\n8 min for the first two; each later set finished in time adds 4 min, up to 24",
        "17.5" to "10 rounds for time:\n9 thrusters (43/29 kg)\n35 double-unders",
        "18.1" to "AMRAP 20 min:\n8 toes-to-bar\n10 dumbbell hang clean and jerks (22.5/15 kg)\n14/12 cal row",
        "18.2" to "1-2-3-4-5-6-7-8-9-10 for time:\nDumbbell squats (two 22.5/15 kg)\nBar-facing burpees\n\nThen 18.2a:\n1RM clean\n12 min cap for both",
        "18.3" to "2 rounds for time, 14 min cap:\n100 double-unders\n20 overhead squats (52/36 kg)\n100 double-unders\n12 ring muscle-ups\n100 double-unders\n20 dumbbell snatches (22.5/15 kg)\n100 double-unders\n12 bar muscle-ups",
        "18.4" to "For time, 9 min cap:\n21-15-9 of:\nDeadlifts (102/70 kg)\nHandstand push-ups\n\nThen 21-15-9 of:\nDeadlifts (143/93 kg)\n50 ft handstand walk after each set",
        "19.1" to "AMRAP 15 min:\n19 wall balls (20/14 lb)\n19 cal row",
        "19.2" to "Max reps, 5 rounds of:\n25 toes-to-bar\n50 double-unders\nSquat cleans: 15-13-11-9-7\n(61/38, 83/52, 102/65, 125/79, 143/93 kg)\n8 min for the first two rounds; finishing them and each later round in time adds 4 min, up to 20",
        "19.3" to "For time, 10 min cap:\n200 ft dumbbell overhead lunge (22.5/15 kg)\n50 dumbbell box step-ups (24/20 in)\n50 strict handstand push-ups\n200 ft handstand walk",
        "19.4" to "For time, 12 min cap:\n3 rounds of:\n10 snatches (43/29 kg)\n12 bar-facing burpees\n\nRest 3 min, then 3 rounds of:\n10 bar muscle-ups\n12 bar-facing burpees",
        "19.5" to "33-27-21-15-9 for time, 20 min cap:\nThrusters (43/29 kg)\nChest-to-bar pull-ups",
        "20.1" to "10 rounds for time, 15 min cap:\n8 ground-to-overheads (43/29 kg)\n10 bar-facing burpees",
        "20.2" to "AMRAP 20 min:\n4 dumbbell thrusters (two 22.5/15 kg)\n6 toes-to-bar\n24 double-unders",
        "20.4" to "For time, 20 min cap:\n30 box jumps (24/20 in)\n15 clean and jerks (43/29 kg)\n30 box jumps\n15 clean and jerks (61/38 kg)\n30 box jumps\n10 clean and jerks (83/52 kg)\n30 single-leg squats\n10 clean and jerks (102/65 kg)\n30 single-leg squats\n5 clean and jerks (125/79 kg)\n30 single-leg squats\n5 clean and jerks (143/93 kg)",
        "20.5" to "For time, in any order, 20 min cap:\n40 muscle-ups\n80 cal row\n120 wall balls (20/14 lb)",
        "21.1" to "For time, 15 min cap:\nWall walks: 1-3-6-9-15-21\nDouble-unders: 10-30-60-90-150-210",
        "21.3" to "For time, 15 min cap (43/29 kg):\n15 front squats, 30 toes-to-bar, 15 thrusters\nRest 1 min\n15 front squats, 30 chest-to-bar pull-ups, 15 thrusters\nRest 1 min\n15 front squats, 30 bar muscle-ups, 15 thrusters\n\nThen 21.4, in 7 min, for max load:\n1 deadlift, 1 clean, 1 hang clean, 1 jerk",
        "22.1" to "AMRAP 15 min:\n3 wall walks\n12 dumbbell snatches (22.5/15 kg)\n15 box jump-overs (24/20 in)",
        "22.2" to "1 up to 10 and back to 1, for time, 10 min cap:\nDeadlifts (102/70 kg)\nBar-facing burpees",
        "22.3" to "For time, 12 min cap:\n21 pull-ups\n42 double-unders\n21 thrusters (43/29 kg)\n18 chest-to-bar pull-ups\n36 double-unders\n18 thrusters (52/34 kg)\n15 bar muscle-ups\n30 double-unders\n15 thrusters (61/38 kg)",
        "23.2" to "23.2A, AMRAP 15 min:\n5 burpee pull-ups\n10 shuttle runs (25 ft out and back)\nAdd 5 burpee pull-ups each round\n\nThen 23.2B, in 5 min:\n1RM thruster from the floor",
        "23.3" to "Max reps, 6 min:\n5 wall walks\n50 double-unders\n15 snatches (43/29 kg)\n5 wall walks\n50 double-unders\n12 snatches (61/43 kg)\n\nIf finished in time, 3 more min:\n20 strict handstand push-ups\n50 double-unders\n9 snatches (83/56 kg)\n\nIf finished in time, 3 more min:\n20 strict handstand push-ups\n50 double-unders\n6 snatches (102/70 kg)",
        "24.1" to "21-15-9 for time, 15 min cap, one arm and then the other for each number:\nDumbbell snatches (22.5/15 kg)\nLateral burpees over the dumbbell",
        "24.2" to "AMRAP 20 min:\n300 m row\n10 deadlifts (83/56 kg)\n50 double-unders",
        "24.3" to "For time, 15 min cap:\n5 rounds of:\n10 thrusters (43/29 kg)\n10 chest-to-bar pull-ups\n\nRest 1 min, then 5 rounds of:\n7 thrusters (61/43 kg)\n7 bar muscle-ups",
        "25.1" to "AMRAP 15 min:\n3 lateral burpees over the dumbbell\n3 dumbbell hang clean-to-overheads (22.5/15 kg)\n30 ft walking lunge\nAdd 3 reps to the burpees and clean-to-overheads each round",
        "25.3" to "For time, 20 min cap:\n5 wall walks\n50 cal row\n5 wall walks\n25 deadlifts (102/70 kg)\n5 wall walks\n25 cleans (61/38 kg)\n5 wall walks\n25 snatches (43/29 kg)\n5 wall walks\n50 cal row",
        "26.1" to "For time, 12 min cap:\nWall balls (20/14 lb): 20-30-40-66-40-30-20\n18 box jump-overs (24/20 in) between sets\nBefore and after the 66, do 18 medicine-ball box step-overs instead",
        "26.2" to "For time, 15 min cap, 3 rounds of:\n80 ft dumbbell overhead walking lunge (22.5/15 kg)\n20 alternating dumbbell snatches\n20 pull-ups; chest-to-bar in round 2, muscle-ups in round 3",
        "26.3" to "For time, 16 min cap:\n12 burpees over the bar\n12 cleans\n12 burpees over the bar\n12 thrusters\n2 rounds at each weight: 43/29, 52/34, 61/38 kg",
    )
}
