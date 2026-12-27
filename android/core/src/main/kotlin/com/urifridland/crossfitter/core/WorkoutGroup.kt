package com.urifridland.crossfitter.core

import java.time.temporal.ChronoUnit

/** The experience groups a workout is written for, e.g. "Group C (1 year - 3 years): ...". */
internal class GroupLabel private constructor(match: MatchResult, line: String) {
    val isEveryone = match.groups[1] != null
    val letters: Set<Char> = match.groups[2]?.let { letters(it.value) } ?: emptySet()

    /** Months of training this line is meant for, when the coach wrote them. */
    val months: Months? = match.groups[3]?.let { months(it.value) }

    /** The line without its label. */
    val body = line.substring(match.range.last + 1)

    class Months(private val from: Double, private val until: Double) {
        operator fun contains(value: Double) = value >= from && value < until
    }

    companion object {
        private val regex = Regex(
            """^\s*(?:((?i:all\s+groups?))|(?i:groups?)\s+([A-Z](?:\s*(?:,|&|\+|/|-|(?i:and))?\s*[A-Z](?![A-Za-z]))*))(?![A-Za-z])\s*(?:\(([^)]*)\))?\s*[:)\-–]*\s*""")
        private val duration = Regex("""(\d+(?:\.\d+)?)\s*\+?\s*(month|mo|year|yr)?""", RegexOption.IGNORE_CASE)
        private val openEnded = Regex("""\+|above|more|over""", RegexOption.IGNORE_CASE)

        fun of(line: String): GroupLabel? = regex.find(line)?.let { GroupLabel(it, line) }

        private fun letters(text: String): Set<Char> {
            val compact = text.filter { !it.isWhitespace() }
            val named = compact.filter { it.isUpperCase() }
            return if (compact.length == 3 && '-' in compact && named.first() <= named.last()) (named.first()..named.last()).toSet() else named.toSet()
        }

        /** "0 - 3 months", "1 year - 3 years", "3 years +", "1+ Yrs" or "1 year and above". */
        private fun months(text: String): Months? {
            val parts = duration.findAll(text).toList()
            val lastUnit = parts.lastOrNull()?.groups?.get(2)?.value ?: return null
            fun value(part: MatchResult) =
                part.groupValues[1].toDouble() * if ((part.groups[2]?.value ?: lastUnit).startsWith("y", ignoreCase = true)) 12 else 1
            val lower = value(parts.first())
            if (parts.size == 1) return if (openEnded.containsMatchIn(text)) Months(lower, Double.POSITIVE_INFINITY) else null
            val upper = value(parts.last())
            return if (parts.size == 2 && lower < upper) Months(lower, upper) else null
        }
    }
}

enum class GroupMatch { MINE, OTHER }

/** Decides which lines of one workout text are for someone with a given amount of training. */
internal class GroupMatcher private constructor(lines: List<String>, start: Day, day: Day) {
    private val months = ChronoUnit.MONTHS.between(start, day).toDouble()
    private val myLetters: Set<Char> = lines.mapNotNull(GroupLabel::of)
        .filter { it.letters.size == 1 && it.months?.contains(months) == true }
        .flatMap { it.letters }.toSet()
        .ifEmpty { setOf(usual.last { months >= it.second }.first) }

    private fun match(label: GroupLabel): GroupMatch? = when {
        label.isEveryone -> GroupMatch.MINE
        label.months != null -> if (months in label.months) GroupMatch.MINE else GroupMatch.OTHER
        label.letters.any { it in myLetters } -> GroupMatch.MINE
        // "Group C pauses at the knee. Group D focuses on ..." is still worth reading for group D.
        myLetters.any { "Group $it" in label.body } -> null
        else -> GroupMatch.OTHER
    }

    companion object {
        /** The gym's usual groups and the months they start at, for workouts that name them without saying how much experience they mean. */
        private val usual = listOf('A' to 0.0, 'B' to 3.0, 'C' to 12.0, 'D' to 36.0)

        /**
         * One entry per line, all null when the start date is unknown. A label alone on its line also covers the
         * lines below it, up to a blank one.
         */
        fun matches(lines: List<String>, start: Day?, day: Day): List<GroupMatch?> {
            if (start == null || start > day) return lines.map { null }
            val matcher = GroupMatcher(lines, start, day)
            var inherited: GroupMatch? = null
            return lines.map { line ->
                val label = GroupLabel.of(line)
                if (label != null) {
                    matcher.match(label).also { inherited = if (label.body.isEmpty()) it else null }
                } else {
                    if (line.isBlank() || PartHeader.of(line) != null) inherited = null
                    inherited
                }
            }
        }
    }
}
