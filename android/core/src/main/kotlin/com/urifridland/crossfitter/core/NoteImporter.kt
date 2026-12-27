package com.urifridland.crossfitter.core

import java.time.DateTimeException

/** Reads the free-form PR note: lifts under "5RM" style headers, benchmark results one workout per line. */
object NoteImporter {
    data class Skipped(val line: String, val reason: String)
    class Result(val book: RecordBook, val skipped: List<Skipped>)

    private val header = Regex("""(\d+)\s*RM:?""", RegexOption.IGNORE_CASE)
    private val weight = Regex("""(\d+(?:\.\d+)?)\s*(?:kg)?\s*(?:\(([^)]*)\))?""", RegexOption.IGNORE_CASE)
    private val brackets = Regex("""\(([^)]*)\)""")
    private val threeParts = Regex("""\d\s*\+\s*\d+\s*\+\s*\d|\d,\d""")
    private val counted = Regex("""(\d+)\s*(reps?|pull\s?ups?|wall\s?balls?)\b""", RegexOption.IGNORE_CASE)
    private val roundsAndReps = Regex("""(\d+)\s*\+\s*(\d+)""")
    private val clock = Regex("""(?:(\d+):)?(\d+):(\d{2})\b""")
    private val minutes = Regex("""(\d+)\s*min\b""", RegexOption.IGNORE_CASE)
    private val bareNumber = Regex("""(?:^|\s)(\d+)(?=\s|$)""")
    private val spaces = Regex("""\s+""")
    private val strayDash = Regex("""\s-(?=\s|$)|^\s*-\s""")
    private val date = Regex("""(\d{1,2})[./](\d{1,2})[./](\d{4}|\d{2})""")

    fun parse(text: String): Result {
        val lifts = mutableListOf<LiftEntry>()
        val benchmarks = mutableListOf<BenchmarkEntry>()
        val skipped = mutableListOf<Skipped>()
        var reps: Int? = null
        for (rawLine in WorkoutText.lines(text)) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.lowercase() == "open") continue
            val headerMatch = header.matchEntire(line)
            if (headerMatch != null) {
                reps = headerMatch.groupValues[1].toIntOrNull()
                continue
            }
            val name = line.takeWhile { !it.isDigit() }
            val lift = Lift.named(name)
            val benchmark = Benchmark.prefix(line)
            if (lift != null) {
                if (reps == null || reps !in Lift.trackedReps) {
                    skipped += Skipped(line, reps?.let { "${it}RM is not tracked" } ?: "No RM header above it")
                    continue
                }
                val entries = lifts(line.drop(name.length), lift, reps)
                if (entries.isEmpty()) skipped += Skipped(line, "No weight found")
                lifts += entries
            } else if (benchmark != null) {
                val (entries, leftovers) = benchmarks(benchmark.second, benchmark.first)
                benchmarks += entries
                skipped += leftovers.map { Skipped("${benchmark.first.name} $it", "Couldn't read the score") }
            } else {
                skipped += Skipped(line, "Not a standard lift or benchmark")
            }
        }
        return Result(RecordBook(lifts, benchmarks), skipped)
    }

    private fun lifts(text: String, lift: Lift, reps: Int): List<LiftEntry> = weight.findAll(text).mapNotNull { match ->
        val kg = match.groupValues[1].toDouble()
        val bracket = match.groupValues[2]
        val day = day(bracket)
        if (kg > 0) LiftEntry(liftId = lift.id, reps = reps, kg = kg, day = day, note = if (day == null) bracket else "") else null
    }.toList()

    private fun benchmarks(text: String, benchmark: Benchmark): Pair<List<BenchmarkEntry>, List<String>> {
        val entries = mutableListOf<BenchmarkEntry>()
        val leftovers = mutableListOf<String>()

        fun add(segment: String, day: Day?) {
            val details = segment.trim(' ', '-', '\t')
            if (details.isEmpty()) return
            val scored = score(details, benchmark.kind)
            if (scored != null) {
                entries += BenchmarkEntry(benchmarkId = benchmark.id, score = scored.first, day = day, note = scored.second)
            } else if (day == null && entries.isNotEmpty()) {
                val last = entries.removeAt(entries.lastIndex)
                entries += last.copy(note = listOf(last.note, details).filter { it.isNotEmpty() }.joinToString(", "))
            } else {
                leftovers += details
            }
        }

        var start = 0
        for (match in brackets.findAll(text)) {
            val day = day(match.groupValues[1]) ?: continue
            add(text.substring(start, match.range.first), day)
            start = match.range.last + 1
        }
        add(text.substring(start), null)
        return entries to leftovers
    }

    /** The score and the rest of the text. Returns null rather than guessing when the score is ambiguous. */
    internal fun score(text: String, defaultKind: Score.Kind): Pair<Score, String>? {
        val outside = brackets.replace(text) { " ".repeat(it.value.length) }
        if (threeParts.containsMatchIn(outside)) return null

        fun result(score: Score, range: IntRange?): Pair<Score, String> {
            val note = if (range == null) text else text.removeRange(range)
            return score to note.replace(spaces, " ").replace(strayDash, "").trim(' ', ',', '-')
        }

        val counts = counted.findAll(outside).toList()
        if (counts.size > 1) return null
        counts.firstOrNull()?.let { match ->
            val isReps = match.groupValues[2].startsWith("rep", ignoreCase = true)
            return result(Score.reps(match.groupValues[1].toInt()), if (isReps) match.range else null)
        }
        roundsAndReps.find(outside)?.let { match ->
            return result(Score.rounds(match.groupValues[1].toInt(), match.groupValues[2].toInt()), match.range)
        }
        clock.find(outside)?.let { match ->
            val (h, m, s) = match.destructured
            return result(Score.time((h.toIntOrNull() ?: 0) * 3600 + m.toInt() * 60 + s.toInt()), match.range)
        }
        if (defaultKind == Score.Kind.TIME) {
            minutes.find(outside)?.let { return result(Score.time(it.groupValues[1].toInt() * 60), it.range) }
        }
        bareNumber.find(outside)?.let { match ->
            val number = match.groupValues[1].toInt()
            return result(if (defaultKind == Score.Kind.ROUNDS) Score.rounds(number) else Score.reps(number), match.range)
        }
        return null
    }

    internal fun day(text: String): Day? {
        val (day, month, year) = date.matchEntire(text.trim())?.destructured ?: return null
        return try {
            Day.of(year.toInt().let { if (it < 100) 2000 + it else it }, month.toInt(), day.toInt())
        } catch (_: DateTimeException) {
            null
        }
    }
}
