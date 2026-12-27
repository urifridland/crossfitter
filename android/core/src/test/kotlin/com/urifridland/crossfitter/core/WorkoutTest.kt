package com.urifridland.crossfitter.core

import com.urifridland.crossfitter.core.TestPrompt.Kind.BenchmarkTest
import com.urifridland.crossfitter.core.TestPrompt.Kind.LiftTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WorkoutTest {
    private val book = RecordBook(lifts = listOf(
        LiftEntry(liftId = "back-squat", reps = 5, kg = 80.0),
        LiftEntry(liftId = "back-squat", reps = 1, kg = 100.0),
        LiftEntry(liftId = "front-squat", reps = 3, kg = 75.0),
        LiftEntry(liftId = "overhead-squat", reps = 1, kg = 55.0),
        LiftEntry(liftId = "overhead-squat", reps = 2, kg = 62.5),
    ))
    private val day = Day.parse("2026-12-27")
    private val workouts = listOf(DayWorkout(day, listOf(WorkoutTrack("WOD", "", "Find 5RM back squat"))))

    private fun loads(text: String) =
        WorkoutText.annotate(text).flatMap { it.targets }.map { "${it.liftId} ${it.reps}: ${it.loadText(book) ?: "none"}" }

    @Test fun percentages() {
        for ((text, expected) in listOf(
            "Back squat 5x5 @ 80% of 5RM" to listOf("back-squat 5: 65 kg"),
            "80% of 5RM back squat" to listOf("back-squat 5: 65 kg"),
            "Back Squats 3x3 @75-80%" to listOf("back-squat 1: 75-80 kg"),
            "Back squat 70/75/80% 1RM" to listOf("back-squat 1: 70 / 75 / 80 kg"),
            "Back squat: 70%, 75%, 80%" to listOf("back-squat 1: 70 kg", "back-squat 1: 75 kg", "back-squat 1: 80 kg"),
            "Back Squat\n5 @ 70%\n3 @ 80%" to listOf("back-squat 1: 70 kg", "back-squat 1: 80 kg"),
            "Back Squat - build to 5RM\nthen 2x5 @ 90%" to listOf("back-squat 5: 72.5 kg"),
            "Back squat @80% + Front squat @ 60% of 3RM" to listOf("back-squat 1: 80 kg", "front-squat 3: 45 kg"),
            "80% of 5RM back squat, 60% of 3RM front squat" to listOf("back-squat 5: 65 kg", "front-squat 3: 45 kg"),
            "@80%:\nBack squat x5" to listOf("back-squat 1: 80 kg"),
            "OHS 80% 1RM" to listOf("overhead-squat 1: 50 kg"),
            "Deadlift 80%" to listOf("deadlift 1: none"),
            "Back squat then row 500m at 80% effort" to emptyList(),
            "Run 5k @ 80%" to emptyList(),
        )) assertEquals(expected, loads(text), text)
    }

    @Test fun missingRepMaxIsMarkedAsEstimate() {
        assertEquals(listOf("front-squat 5: ~57.5 kg"), loads("Front squat 80% of 5RM"))
        assertEquals(RecordBook.WorkingMax(62.5, 2, isEstimate = false), book.workingMax("overhead-squat", 1))
    }

    @Test fun testDetection() {
        for ((text, expected) in listOf(
            "Find your 5RM Back Squat" to listOf(LiftTest("back-squat", 5)),
            "Back Squat\nBuild to a 3 RM in 15 min" to listOf(LiftTest("back-squat", 3)),
            "1RM:\nClean & Jerk" to listOf(LiftTest("clean-and-jerk", 1)),
            "Strength - Deadlift 1 rep max" to listOf(LiftTest("deadlift", 1)),
            "Build to 5RM Back squat, then 3x5 @ 80%" to listOf(LiftTest("back-squat", 5)),
            "Back squat 5x5 @ 80% of 5RM" to emptyList(),
            "Bench press 80% 1RM" to emptyList(),
            "\"Fran\"\n21-15-9\nThrusters\nPull ups" to listOf(BenchmarkTest("fran")),
            "Benchmark: Grace" to listOf(BenchmarkTest("grace")),
            "Barbara Ann" to listOf(BenchmarkTest("barbara-ann")),
            "CrossFit Open 24.3" to listOf(BenchmarkTest("24.3")),
            "Partner up with Grace and row" to emptyList(),
            "1/2 Cindy" to emptyList(),
        )) assertEquals(expected, WorkoutText.tests(text), text)
    }

    @Test fun promptDisappearsOnceLoggedOrDismissed() {
        val prompts = TestPrompt.pending(workouts, book, emptySet())
        assertEquals(listOf("Back Squat 5RM"), prompts.map { it.title })
        assertTrue(TestPrompt.pending(workouts, book, setOf(prompts[0].id)).isEmpty())
        val logged = book + RecordBook(listOf(LiftEntry(liftId = "back-squat", reps = 5, kg = 82.5, day = day)))
        assertTrue(TestPrompt.pending(workouts, logged, emptySet()).isEmpty())
    }

    @Test fun everyOpenWorkoutIsDescribedAndScoredToMatch() {
        for (benchmark in Benchmark.all.filter { it.category == Benchmark.Category.OPEN }) {
            assertTrue(benchmark.details.isNotEmpty(), benchmark.name)
            assertEquals(benchmark.kind == Score.Kind.TIME, "or time" in benchmark.details, benchmark.name)
        }
        assertTrue(Benchmark.find("25.2")!!.details.endsWith("Repeat of 22.3"))
    }

    @Test fun promptsFollowBookings() {
        fun count(bookings: List<Booking>?) = TestPrompt.pending(workouts, book, emptySet(), bookings = bookings).size
        val evening = Booking(day, "WOD", 1200, 1260)
        assertEquals(1, count(null))
        assertEquals(0, count(emptyList()))
        assertEquals(1, count(listOf(evening)))
        assertEquals(0, count(listOf(evening.copy(day = day.plusDays(1)))))
        assertEquals(1275, listOf(evening).reminderMinutes(day, 1200))
        assertEquals(1300, listOf(evening).reminderMinutes(day, 1300))
        assertEquals(1200, listOf(evening).reminderMinutes(day.plusDays(1), 1200))
    }

    @Test fun rankingPrefersFinishingThenFaster() {
        assertTrue(Score.time(900).isBetterThan(Score.reps(95)))
        assertTrue(Score.time(400).isBetterThan(Score.time(500)))
        assertTrue(Score.rounds(17, 2).isBetterThan(Score.rounds(16, 9)))
    }

    @Test fun historyIsNewestFirstWithUndatedLast() {
        val history = RecordBook(listOf(
            LiftEntry(liftId = "clean", reps = 1, kg = 60.0),
            LiftEntry(liftId = "clean", reps = 1, kg = 70.0, day = day.minusDays(9)),
            LiftEntry(liftId = "clean", reps = 1, kg = 65.0, day = day),
            LiftEntry(liftId = "clean", reps = 1, kg = 62.5),
        )).liftHistory("clean")
        assertEquals(listOf(65.0, 70.0, 62.5, 60.0), history.map { it.kg })
    }

    @Test fun watchMessagesRoundTrip() {
        val snapshot = WatchSnapshot(book, workouts, listOf("A"), day)
        assertEquals(snapshot, WatchSnapshot.decode(snapshot.encoded()))
        val entry = WatchEntry(lift = book.lifts[0])
        assertEquals(entry, WatchEntry.decode(entry.encoded()))
        assertEquals("/entry/${book.lifts[0].id}", entry.path)
    }
}
