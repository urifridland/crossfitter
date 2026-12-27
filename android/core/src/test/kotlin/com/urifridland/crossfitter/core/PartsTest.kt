package com.urifridland.crossfitter.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartsTest {
    private val day = Day.parse("2026-12-27")
    private val squats = """
        Strength: Front Squat/Back Squat
        Group A (0 - 3 months): Back Squat  - 5 sets x 5 reps at Elements Weight
        Group B (3 - 12 months): Back Squat - 5 × 5, increase by 2.5 - 5kg from last week.
        Group C (1 year - 3 years):  Front Squat - 5 × 3, increase by 2.5 - 5kg from last week.
        Group D (3 years +): Front Squat - 5 × 3, increase by 2.5 - 5kg from last week.

        Metcon: 3 RFT
        30 KB Snatches > Clean & Press  24/16kg > 20/12kg > 16/10kg (15/s)
        30 Push Ups
    """.trimIndent()

    private fun parts(text: String, start: String? = null) =
        WorkoutPart.of(WorkoutTrack("CrossFit", "Metcon", text), start?.let(Day::parse), day)

    private fun mine(text: String, start: String) =
        parts(text, start).flatMap { it.lines }.filter { it.group == GroupMatch.MINE }.map { it.text.take(7) }

    private fun sets(text: String) = parts("Strength:\n$text").flatMap { it.lines }.flatMap { it.sets }.map { "${it.liftId} ${it.reps}" }

    @Test fun splitsAtHeadings() {
        val result = parts(squats)
        assertEquals(listOf(WorkoutPart.Kind.STRENGTH, WorkoutPart.Kind.METCON), result.map { it.kind })
        assertEquals(listOf<String?>("Front Squat/Back Squat", "3 RFT"), result.map { it.headline?.text })
        assertEquals(listOf(4, 2), result.map { it.lines.size })
    }

    @Test fun numberedMetconsAndNotes() {
        val result = parts("Skill: Cleans\nStart position\n\nStrength: Cleans\nGroup D (3 years +): Squat Clean - 5 × 3\n\nMetcon #1: 6min AMRAP\n12 Box Step Overs\n\n1min rest\n\nMetCon #2: 6min AMRAP\n2 Wall Walks\n\nStrength note:\nAll Groups) 5 × 5 BOR")
        assertEquals(listOf("Skill", "Strength", "Metcon 1", "Metcon 2"), result.map { it.title })
        assertEquals(listOf("All Groups) 5 × 5 BOR"), result[1].notes.map { it.text })
        assertTrue(result[1].notes.flatMap { it.sets }.isEmpty())
        assertEquals(listOf("2 Wall Walks"), result[3].lines.map { it.text })
    }

    @Test fun textWithoutHeadingsUsesTheArboxSection() = assertEquals(listOf("Metcon"), parts("Fran\n21-15-9").map { it.title })

    @Test fun groupFollowsExperience() {
        for ((start, expected) in listOf(
            "2026-12-01" to listOf("Group A"), "2026-09-28" to listOf("Group A"), "2026-09-27" to listOf("Group B"),
            "2025-12-28" to listOf("Group B"), "2025-12-27" to listOf("Group C"), "2023-12-28" to listOf("Group C"),
            "2023-12-27" to listOf("Group D"), "2016-01-01" to listOf("Group D"), "2027-02-01" to emptyList(),
        )) assertEquals(expected, mine(squats, start), start)
    }

    @Test fun sharedAndUnrangedLabels() {
        val text = "Strength:\nAll Groups: establish new Chin Up 5RM & Incline Bench 8RM\nGroup A (0 - 3 months): 5 × 5 Chin up\nGroup B, C, D (3 months + ): 5 × 5 Chin ups + 5 × 8 Incline Bench"
        assertEquals(listOf("All Gro", "Group B"), mine(text, "2020-01-01"))
        assertEquals(listOf("All Gro", "Group A"), mine(text, "2026-12-01"))
        val notes = "Strength:\nGroup C (1 year - 3 years): Power Clean\nGroup D (3 years +): Power Clean\nGroup D -  performs power cleans"
        assertEquals(listOf("Group D", "Group D"), mine(notes, "2020-01-01"))
        assertEquals(listOf("Group B", "Front s"), mine("Strength:\nGroup A (0 - 3 months):\nBench 5x5\nGroup B-D (3 months +):\nFront squat 3x3", "2020-01-01"))
    }

    @Test fun labelsFromTheRealGym() {
        for ((line, expected) in listOf(
            "Groups C &D  (1 year and above) - Establish new 3RM" to GroupMatch.MINE,
            "Group C&D (1+ Yrs):  Clean Pull - 6x3" to GroupMatch.MINE,
            "Group C&D (3+ Yrs):  Clean Pull - 6x3" to GroupMatch.MINE,
            "Group B C D: BOR & Dip" to GroupMatch.MINE,
            "Groups C&D - ask coach" to GroupMatch.MINE,
            "Group C, pause for two seconds" to GroupMatch.OTHER,
            "Group C pauses at the knee. Group D focuses on speed." to null,
            "Group 1) Deload" to null,
        )) assertEquals(listOf(expected), parts("Strength:\n$line", "2015-01-01").flatMap { it.lines }.map { it.group }, line)
    }

    @Test fun introductionsAndOddHeadings() {
        val result = parts("TESTING WEEK: \nToday is hard.\n\nSkill / Strength: Cleans\nWork up\n\nStrength note:\nHPC --> PC\n\nMetcon: 4 RFT\n8 Burpees\nNotes: \n- go fast")
        assertEquals(listOf("Overview", "Skill / strength", "Metcon"), result.map { it.title })
        assertEquals(listOf("HPC --> PC"), result[1].notes.map { it.text })
        assertEquals(listOf("- go fast"), result[2].notes.map { it.text })
        assertEquals(listOf("Strength"), parts("Strenth: Press").map { it.title })
    }

    @Test fun triSetsShowEveryLift() {
        assertEquals(listOf("deadlift 5", "bench-press 5", "bent-over-row 5"), sets("Exercises: Deadlift + Bench Press + Bent Over Row\nAll Groups) 3 sets x 5 reps"))
        val deload = WorkoutText.annotate("Exercises: Deadlift + Bench Press\nDeload 65%").flatMap { it.targets }
        assertEquals(listOf("deadlift", "bench-press"), deload.map { it.liftId })
        assertEquals(listOf<TestPrompt.Kind>(TestPrompt.Kind.LiftTest("front-squat", 3)), WorkoutText.tests("Front Squat/Back Squat\nEstablish new 3RM"))
        assertEquals(listOf<TestPrompt.Kind>(TestPrompt.Kind.LiftTest("weighted-pull-up", 5)), WorkoutText.tests("establish a new 5RM for Strict Pull Ups.\nSun - Strict Press"))
    }

    @Test fun percentageFallsBackToTheParentLift() {
        val book = RecordBook(listOf(LiftEntry(liftId = "clean", reps = 3, kg = 67.5)))
        val target = WorkoutText.annotate("Power Clean 80% of 3RM")[0].targets[0]
        assertEquals("~55 kg", target.loadText(book))
        assertEquals("80% of 3RM Power Clean: no PR yet, based on your 3RM Clean", target.basisText(book))
    }

    @Test fun withoutAStartDateNothingIsHighlightedOrHidden() {
        val lines = parts(squats).flatMap { it.lines }
        assertTrue(lines.all { it.group == null })
        assertEquals(4, lines.flatMap { it.sets }.size)
    }

    @Test fun setsMatchTheirLift() {
        for ((text, expected) in listOf(
            "Front Squat - 5 × 3, increase by 2.5 - 5kg" to listOf("front-squat 3"),
            "5x5 Back squat" to listOf("back-squat 5"),
            "Back Squat\n5x3" to listOf("back-squat 3"),
            "Deadlift 3 sets of 8" to listOf("deadlift 8"),
            "BOR & Dip - 5 × 5, increase by 1.25 - 2.5 kg from last week + 5 × 5 Dips" to listOf("bent-over-row 5"),
            "5 × 5 Chin ups + 5 × 8 Incline Bench" to listOf("weighted-chin-up 5", "incline-bench-press 8"),
            "Back squat 5x5, front squat 3x3" to listOf("back-squat 5", "front-squat 3"),
            "Power Clean - 5 × 3 @ 75 - 80% of established 3RM" to emptyList(),
            "Row 5 x 400m" to emptyList(),
            "Deadlift 2 x 24kg" to emptyList(),
        )) assertEquals(expected, sets(text), text)
    }

    @Test fun setsComeOnlyFromMyGroupAndNotTheMetcon() {
        assertEquals(listOf(SetTarget("front-squat", 3)), parts(squats, "2020-01-01").flatMap { it.lines }.flatMap { it.sets })
        assertTrue(parts("Metcon:\nFront squat 5x3").flatMap { it.lines }.flatMap { it.sets }.isEmpty())
        assertTrue(parts("Skill work of cleans, 3 sets of 5\n\nStrength: Press").flatMap { it.lines }.flatMap { it.sets }.isEmpty())
    }

    @Test fun referenceFallsBackAndSaysSo() {
        val book = RecordBook(listOf(LiftEntry(liftId = "front-squat", reps = 3, kg = 75.0), LiftEntry(liftId = "clean", reps = 3, kg = 67.5)))
        fun check(target: SetTarget, label: String, missing: String?) {
            val reference = target.reference(book)!!
            assertEquals(label to missing, reference.label to reference.missing)
        }
        check(SetTarget("front-squat", 3), "3RM Front Squat", null)
        check(SetTarget("front-squat", 5), "3RM Front Squat", "5RM Front Squat")
        check(SetTarget("hang-power-clean", 3), "3RM Clean", "3RM Hang Power Clean")
        assertNull(SetTarget("deadlift", 5).reference(book))
    }

    @Test fun testsRespectTheGroup() {
        assertEquals(
            listOf<TestPrompt.Kind>(TestPrompt.Kind.LiftTest("weighted-chin-up", 5), TestPrompt.Kind.LiftTest("incline-bench-press", 8)),
            WorkoutText.tests("All Groups: establish new Chin Up 5RM & Incline Bench 8RM"))
        val split = "Group A (0 - 3 months): find 5RM back squat\nGroup D (3 years +): find 3RM front squat"
        assertEquals(listOf<TestPrompt.Kind>(TestPrompt.Kind.LiftTest("front-squat", 3)), WorkoutText.tests(split, Day.parse("2020-01-01"), day))
    }

    @Test fun backupRoundTrip() {
        val book = RecordBook(
            listOf(LiftEntry(liftId = "clean", reps = 1, kg = 75.0, day = day)),
            listOf(BenchmarkEntry(benchmarkId = "fran", score = Score.time(300))))
        assertEquals(Backup(book, day), Backup.decode(Backup(book, day).encoded()))
    }

    @Test fun readsTheIPhoneBackup() {
        val backup = Backup.decode("""{"benchmarks":[{"benchmarkID":"fran","day":"2020-02-01","id":"A8BBEB65-6B04-4B8F-9C67-3A5D0D0E3C11","note":"RX","score":{"extraReps":0,"kind":"time","value":310}}],"crossfitStart":"2019-05-01","lifts":[{"id":"0C1B9A0E-7E0C-4B52-8A2B-0F5B0E9B2D11","kg":62.5,"liftID":"clean","note":"","reps":3}]}""")
        assertEquals(Day.parse("2019-05-01"), backup.crossfitStart)
        assertEquals(LiftEntry("0C1B9A0E-7E0C-4B52-8A2B-0F5B0E9B2D11", "clean", 3, 62.5), backup.lifts.single())
        assertEquals(Score.time(310), backup.benchmarks.single().score)
        assertTrue("\"liftID\": \"clean\"" in backup.encoded() && "null" !in backup.encoded())
    }
}
