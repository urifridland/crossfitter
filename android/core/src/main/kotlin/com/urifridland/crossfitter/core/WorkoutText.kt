package com.urifridland.crossfitter.core

/** One percentage found in a workout, e.g. "80% of 5RM back squat". */
data class LoadTarget(
    val percentages: List<Double>,
    /** True for "75-80%", false for the list "70/75/80%". */
    val isRange: Boolean,
    val liftId: String,
    val reps: Int,
) {
    data class Resolved(
        /** Rounded to loadable plates. */
        val kg: List<Double>,
        val source: RecordBook.WorkingMax,
        /** The parent lift, when the lift itself has no PR. */
        val standIn: Lift?,
    )

    fun resolve(book: RecordBook): Resolved? {
        fun resolved(id: String, standIn: Lift?) = book.workingMax(id, reps)?.let { max ->
            Resolved(percentages.map { roundToPlates(max.kg * it / 100) }, max, standIn)
        }
        return resolved(liftId, null) ?: Lift.parent(liftId)?.let { resolved(it, Lift.find(it)) }
    }

    /** e.g. "75-80% of 5RM Back Squat" */
    private val label
        get() = percentages.joinToString(if (isRange) "-" else "/") { it.short(1) } + "% of ${reps}RM ${Lift.nameOf(liftId)}"

    /** e.g. "60-65 kg", with "~" when no matching PR exists. Null when the lift has no PR at all. */
    fun loadText(book: RecordBook): String? = resolve(book)?.let { resolved ->
        (if (resolved.source.isEstimate || resolved.standIn != null) "~" else "") +
            resolved.kg.joinToString(if (isRange) "-" else " / ") { it.short() } + " kg"
    }

    fun basisText(book: RecordBook): String {
        val resolved = resolve(book) ?: return "$label: no PR yet"
        val max = resolved.source
        return when {
            resolved.standIn != null -> "$label: no PR yet, based on your ${max.sourceReps}RM ${resolved.standIn.name}"
            max.isEstimate -> "$label, estimated from your ${max.sourceReps}RM"
            else -> "$label (${max.kg.kgText}" + if (max.sourceReps == reps) ")" else ", your ${max.sourceReps}RM)"
        }
    }
}

data class WorkoutLine(
    val id: Int,
    val text: String,
    val targets: List<LoadTarget>,
    val sets: List<SetTarget>,
    /** Null when the line is not for a specific group, or the user's experience is unknown. */
    val group: GroupMatch?,
) {
    val isBlank get() = text.isBlank()
    internal val withoutSets get() = copy(sets = emptyList())
}

object WorkoutText {
    private val newline = Regex("[\\n\\r\\u000B\\u000C\\u0085\\u2028\\u2029]")
    private val percentRegex = Regex(
        """(?<![\d.])(\d{2,3}(?:\.\d+)?(?:\s*%?\s*[-–—/]\s*\d{2,3}(?:\.\d+)?)*)\s*%(?!\s*(?:of\s+)?(?:your\s+)?(?:max(?:imum|imal)?\s+)?(?:effort|intensity|pace|speed|hr|heart|capacity|ftp)\b)""",
        RegexOption.IGNORE_CASE)
    private val rmRegex = Regex("""(?<![A-Za-z])(?:(\d{1,2})\s*-?\s*)?(?:RM|rep[\s-]?max)(?![A-Za-z])""", RegexOption.IGNORE_CASE)
    private val setsRegex = Regex(
        """(?<![\d.])(?:\d{1,2}\s*[x×*]|\d{1,2}\s*sets?\s*(?:[x×*]|of))\s*(\d{1,2})(?![\d.]|\s*(?:kg|lbs?|m|km|min\w*|s|sec\w*|cal\w*)\b)""",
        RegexOption.IGNORE_CASE)
    private val testVerb = Regex("""\b(find|build|establish|test|work(?:ing)? up|max out|hit|new|re-?test|attempt)\b""", RegexOption.IGNORE_CASE)

    private class RepMax(val reps: Int, val range: IntRange)

    internal fun lines(text: String): List<String> = text.split(newline)

    fun annotate(text: String, start: Day? = null, day: Day = Day.now()): List<WorkoutLine> {
        val lines = lines(text)
        val groups = GroupMatcher.matches(lines, start, day)
        var context = emptyList<Lift>()
        var contextReps: Int? = null
        return lines.mapIndexed { index, line ->
            val mentions = Lift.mentions(line)
            val repMaxes = repMaxes(line)
            val targets = percentRegex.findAll(line).toList().flatMap { match ->
                val raw = match.groupValues[1]
                val values = raw.split(*"-–—/% ".toCharArray()).mapNotNull { it.toDoubleOrNull() }
                if (values.isEmpty() || values.any { it !in 20.0..130.0 }) return@flatMap emptyList()
                val tail = line.substring(match.range.last + 1).trim().lowercase()
                val readsForward = tail.startsWith("of ") || tail.firstOrNull()?.isDigit() == true || tail.startsWith("rm")
                val named = nearest(mentions, match.range, readsForward) { it.range }?.lift
                val isRange = values.size == 2 && '/' !in raw
                if (named == null && context.size > 1) {
                    val reps = repMaxes.lastOrNull()?.reps ?: contextReps ?: 1
                    return@flatMap context.map { LoadTarget(values, isRange, it.id, reps) }
                }
                val lift = named ?: context.firstOrNull() ?: nextLift(index, lines) ?: return@flatMap emptyList()
                val sameLift = context.isEmpty() || lift in context
                // A rep max on the far side of another lift belongs to that lift, not to this percentage.
                val ownRepMaxes = repMaxes.filter { repMax ->
                    val between = minOf(repMax.range.first, match.range.first)..maxOf(repMax.range.last, match.range.last)
                    mentions.none { it.lift != lift && it.range overlaps between }
                }
                val reps = nearest(ownRepMaxes, match.range, readsForward) { it.range }?.reps ?: contextReps.takeIf { sameLift } ?: 1
                listOf(LoadTarget(values, isRange, lift.id, reps))
            }
            val isOther = groups[index] == GroupMatch.OTHER
            val sets = if (isOther) emptyList() else setTargets(line, context).filter { set -> targets.none { it.liftId == set.liftId } }
            if (mentions.isNotEmpty()) {
                val lifts = contextLifts(mentions, line)
                if (lifts != context) contextReps = null
                context = lifts
            }
            repMaxes.lastOrNull()?.let { contextReps = it.reps }
            WorkoutLine(index, line, if (isOther) emptyList() else targets, sets, groups[index])
        }
    }

    /**
     * Lifts that lines without a lift of their own refer to. "Back Squat + Press" means both, while in
     * "Front Squat/Back Squat" everyone does one of them and the first is the main one.
     */
    private fun contextLifts(mentions: List<Lift.Mention>, line: String): List<Lift> {
        var lifts = listOf(mentions[0].lift)
        for ((previous, next) in mentions.zipWithNext()) {
            when (line.substring(previous.range.last + 1, next.range.first).trim()) {
                "/", "or" -> {}
                "+", "&", ",", "and" -> if (next.lift !in lifts) lifts = lifts + next.lift
                else -> lifts = listOf(next.lift)
            }
        }
        return lifts
    }

    /** In "BOR - 5 × 5 + 5 × 5 Dips" a scheme belongs to the lifts before it, in "5 × 5 BOR + 5 × 8 Bench" to those after. */
    private fun setTargets(line: String, context: List<Lift>): List<SetTarget> {
        val header = PartHeader.of(line)?.body ?: line
        val body = GroupLabel.of(header)?.body ?: header
        val mentions = Lift.mentions(body)
        val schemes = setsRegex.findAll(body).toList()
        if (schemes.isEmpty()) return emptyList()
        val liftsLead = mentions.isNotEmpty() && mentions[0].range.first < schemes[0].range.first
        return schemes.flatMapIndexed { index, scheme ->
            val reps = scheme.groupValues[1].toInt()
            if (reps !in 1..12) return@flatMapIndexed emptyList()
            val at = scheme.range.first
            val previousEnd = if (index == 0) 0 else schemes[index - 1].range.last + 1
            val nextStart = schemes.getOrNull(index + 1)?.range?.first ?: Int.MAX_VALUE
            val before = mentions.filter { it.range.first in previousEnd until at }.map { it.lift }
            val after = mentions.filter { it.range.first in at + 1 until nextStart }.map { it.lift }
            val lifts = when {
                mentions.isEmpty() -> context
                liftsLead -> before.ifEmpty { after }
                else -> after.ifEmpty { before }
            }
            lifts.map { SetTarget(it.id, reps) }
        }.distinct()
    }

    /** Rep maxes and benchmarks this workout asks for, in reading order. */
    fun tests(text: String, start: Day? = null, day: Day = Day.now()): List<TestPrompt.Kind> {
        val allLines = lines(text)
        val lines = allLines.zip(GroupMatcher.matches(allLines, start, day)) { line, group -> if (group == GroupMatch.OTHER) "" else line }
        var context = emptyList<Lift>()
        val found = mutableListOf<TestPrompt.Kind>()
        lines.forEachIndexed { index, line ->
            val mentions = Lift.mentions(line)
            Benchmark.titled(line)?.let { found += TestPrompt.Kind.BenchmarkTest(it.id) }
            val hasVerb = testVerb.containsMatchIn(line)
            for (repMax in repMaxes(line)) {
                if (repMax.reps !in Lift.trackedReps) continue
                val before = line.substring(0, repMax.range.first).trim().lowercase()
                val isReference = before.endsWith("%") || before.endsWith("@") || before.endsWith("of") || (before.endsWith("your") && !hasVerb)
                if (isReference || ('%' in line && !hasVerb)) continue
                // "Chin Up 5RM & Incline Bench 8RM": a lift right in front of its rep max wins over the next one.
                val adjacent = mentions.lastOrNull { mention ->
                    mention.range.last < repMax.range.first &&
                        line.substring(mention.range.last + 1, repMax.range.first).all { it in " -–:" }
                }
                val lift = (adjacent ?: nearest(mentions, repMax.range, preferAfter = true) { it.range })?.lift
                    ?: context.firstOrNull() ?: nextLift(index, lines)
                if (lift != null) found += TestPrompt.Kind.LiftTest(lift.id, repMax.reps)
            }
            if (mentions.isNotEmpty()) context = contextLifts(mentions, line)
        }
        return found.distinct()
    }

    private fun nextLift(index: Int, lines: List<String>): Lift? =
        lines.asSequence().drop(index + 1).firstNotNullOfOrNull { Lift.mentions(it).firstOrNull()?.lift }

    private fun repMaxes(line: String): List<RepMax> = rmRegex.findAll(line)
        .map { RepMax(it.groups[1]?.value?.toInt() ?: 1, it.range) }
        .filter { it.reps in 1..20 }.toList()

    private fun <T> nearest(items: List<T>, target: IntRange, preferAfter: Boolean, range: (T) -> IntRange): T? {
        val before = items.lastOrNull { range(it).first < target.first }
        val after = items.firstOrNull { range(it).first > target.first }
        return if (preferAfter) after ?: before else before ?: after
    }
}
