@file:UseSerializers(DaySerializer::class)

package com.urifridland.crossfitter.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers

@Serializable
data class WorkoutTrack(
    /** The class type in Arbox, e.g. "WOD" or "Weightlifting". */
    val category: String,
    /** e.g. "Strength" or "Metcon". */
    val section: String,
    val text: String,
)

@Serializable
data class DayWorkout(val day: Day, val tracks: List<WorkoutTrack>)

/** A result the user should record because the day's workout was a test. */
data class TestPrompt(val day: Day, val kind: Kind) {
    sealed interface Kind {
        data class LiftTest(val liftId: String, val reps: Int) : Kind
        data class BenchmarkTest(val benchmarkId: String) : Kind
    }

    val id: String
        get() = when (kind) {
            is Kind.LiftTest -> "$day|lift|${kind.liftId}|${kind.reps}"
            is Kind.BenchmarkTest -> "$day|benchmark|${kind.benchmarkId}"
        }

    val title: String
        get() = when (kind) {
            is Kind.LiftTest -> "${Lift.nameOf(kind.liftId)} ${kind.reps}RM"
            is Kind.BenchmarkTest -> Benchmark.find(kind.benchmarkId)?.name ?: kind.benchmarkId
        }

    private fun isLogged(book: RecordBook) = when (kind) {
        is Kind.LiftTest -> book.lifts.any { it.liftId == kind.liftId && it.reps == kind.reps && it.day == day }
        is Kind.BenchmarkTest -> book.benchmarks.any { it.benchmarkId == kind.benchmarkId && it.day == day }
    }

    companion object {
        /** Null bookings mean they are unknown, so every test counts. */
        fun pending(
            workouts: List<DayWorkout>, book: RecordBook, dismissed: Set<String>, start: Day? = null, bookings: List<Booking>? = null,
        ): List<TestPrompt> = workouts
            .filter { workout -> bookings?.any { it.day == workout.day } ?: true }
            .sortedBy { it.day }
            .flatMap { workout ->
                workout.tracks.flatMap { WorkoutText.tests(it.text, start, workout.day) }.distinct().map { TestPrompt(workout.day, it) }
            }
            .filter { it.id !in dismissed && !it.isLogged(book) }
    }
}
