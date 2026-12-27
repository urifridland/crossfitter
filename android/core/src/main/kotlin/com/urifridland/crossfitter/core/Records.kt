@file:UseSerializers(DaySerializer::class)

package com.urifridland.crossfitter.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

/** Upper case like the iPhone app writes them, so an entry keeps one spelling in a shared backup. */
fun newId(): String = UUID.randomUUID().toString().uppercase(Locale.ROOT)

@Serializable
data class LiftEntry(
    val id: String = newId(),
    @SerialName("liftID") val liftId: String,
    val reps: Int,
    val kg: Double,
    /** Null when the original note had no date. */
    val day: Day? = null,
    val note: String = "",
) {
    internal fun sameResult(other: LiftEntry) =
        liftId == other.liftId && reps == other.reps && kg == other.kg && day == other.day
}

@Serializable
data class Score(
    val kind: Kind,
    /** Seconds, full rounds, or reps. */
    val value: Int,
    /** Reps beyond the last full round. Only used by [Kind.ROUNDS]. */
    val extraReps: Int = 0,
) {
    @Serializable
    enum class Kind {
        @SerialName("time") TIME,
        @SerialName("rounds") ROUNDS,
        @SerialName("reps") REPS,
    }

    val formatted: String
        get() = when (kind) {
            Kind.TIME -> clock(value)
            Kind.ROUNDS -> if (extraReps > 0) "$value+$extraReps" else "$value rounds"
            Kind.REPS -> "$value reps"
        }

    /** Finishing always beats being time-capped; otherwise faster or more is better. */
    fun isBetterThan(other: Score): Boolean = when {
        kind != other.kind -> kind == Kind.TIME || (other.kind != Kind.TIME && kind == Kind.ROUNDS)
        kind == Kind.TIME -> value < other.value
        else -> compareValuesBy(this, other, { it.value }, { it.extraReps }) > 0
    }

    companion object {
        fun time(seconds: Int) = Score(Kind.TIME, seconds)
        fun rounds(rounds: Int, reps: Int = 0) = Score(Kind.ROUNDS, rounds, reps)
        fun reps(reps: Int) = Score(Kind.REPS, reps)

        fun clock(seconds: Int): String {
            val (h, m, s) = Triple(seconds / 3600, seconds / 60 % 60, seconds % 60)
            return if (h > 0) "%d:%02d:%02d".format(Locale.ROOT, h, m, s) else "%d:%02d".format(Locale.ROOT, m, s)
        }
    }
}

@Serializable
data class BenchmarkEntry(
    val id: String = newId(),
    @SerialName("benchmarkID") val benchmarkId: String,
    val score: Score,
    val day: Day? = null,
    /** Load, RX/scaled and anything else worth remembering. */
    val note: String = "",
) {
    internal fun sameResult(other: BenchmarkEntry) =
        benchmarkId == other.benchmarkId && score == other.score && day == other.day
}

@Serializable
data class RecordBook(val lifts: List<LiftEntry> = emptyList(), val benchmarks: List<BenchmarkEntry> = emptyList()) {
    val isEmpty get() = lifts.isEmpty() && benchmarks.isEmpty()

    operator fun plus(other: RecordBook) = RecordBook(lifts + other.lifts, benchmarks + other.benchmarks)

    /** Newest first, undated last. */
    fun liftHistory(id: String, reps: Int? = null): List<LiftEntry> =
        lifts.filter { it.liftId == id && (reps == null || it.reps == reps) }
            .sortedWith(compareBy<LiftEntry, Day?>(newestFirst) { it.day }.thenByDescending { it.kg })

    fun benchmarkHistory(id: String): List<BenchmarkEntry> =
        benchmarks.filter { it.benchmarkId == id }
            .sortedWith(compareBy<BenchmarkEntry, Day?>(newestFirst) { it.day }.thenComparator { a, b ->
                if (a.score.isBetterThan(b.score)) -1 else if (b.score.isBetterThan(a.score)) 1 else 0
            })

    fun bestLift(id: String, reps: Int): LiftEntry? = liftHistory(id, reps).maxByOrNull { it.kg }

    fun bestBenchmark(id: String): BenchmarkEntry? =
        benchmarkHistory(id).reduceOrNull { best, entry -> if (entry.score.isBetterThan(best.score)) entry else best }

    /** [sourceReps] is the recorded PR this came from; it differs from the requested reps when that PR is missing or outdated. */
    data class WorkingMax(val kg: Double, val sourceReps: Int, val isEstimate: Boolean)

    /**
     * The load to base a [reps]RM percentage on.
     *
     * A heavier weight already lifted for more reps overrides an older, lighter PR. With no
     * usable PR the closest one is converted with the Epley formula and marked as an estimate.
     */
    fun workingMax(id: String, reps: Int): WorkingMax? {
        val entries = lifts.filter { it.liftId == id }
        val proven = entries.filter { it.reps >= reps }.maxWithOrNull(compareBy({ it.kg }, { -it.reps }))
        if (proven != null && entries.any { it.reps == reps }) return WorkingMax(proven.kg, proven.reps, isEstimate = false)
        val nearestReps = entries.map { it.reps }.closestTo(reps) ?: return null
        val estimate = bestLift(id, nearestReps)!!.kg * epley(nearestReps) / epley(reps)
        if (proven != null && proven.kg >= estimate) return WorkingMax(proven.kg, proven.reps, isEstimate = true)
        return WorkingMax(estimate, nearestReps, isEstimate = true)
    }

    /** Only results that are not already recorded, so importing the same note twice is harmless. */
    fun newIn(other: RecordBook) = RecordBook(
        other.lifts.filter { entry -> lifts.none { it.sameResult(entry) } },
        other.benchmarks.filter { entry -> benchmarks.none { it.sameResult(entry) } },
    )

    companion object {
        private val newestFirst: Comparator<Day?> = nullsLast(reverseOrder())
        private fun epley(reps: Int) = if (reps == 1) 1.0 else 1 + reps / 30.0
    }
}

internal fun Iterable<Int>.closestTo(reps: Int): Int? = minWithOrNull(compareBy({ abs(it - reps) }, { it }))

/** Nearest load that can be built from 1.25 kg plates and up. */
fun roundToPlates(kg: Double): Double = Math.round(kg / 2.5) * 2.5

fun Double.short(decimals: Int = 2): String = NumberFormat.getNumberInstance().apply {
    isGroupingUsed = false
    maximumFractionDigits = decimals
}.format(this)

val Double.kgText: String get() = "${short()} kg"
