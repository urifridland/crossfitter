package com.urifridland.crossfitter.core

class Lift private constructor(
    val name: String,
    aliases: List<String> = emptyList(),
    /** Abbreviations only trusted in the imported note, where every line is a lift. */
    note: List<String> = emptyList(),
) {
    val id = name.lowercase().replace(" ", "-")
    private val aliases = listOf(name) + aliases
    private val noteAliases = note

    internal class Mention(val lift: Lift, val range: IntRange)

    companion object {
        val trackedReps = listOf(1, 2, 3, 5, 8, 10)

        val all = listOf(
            Lift("Back Squat", listOf("BS")),
            Lift("Front Squat", listOf("FS")),
            Lift("Overhead Squat", listOf("OHS", "Over Head Squat")),
            Lift("Deadlift", listOf("DL", "Dead Lift")),
            Lift("Sumo Deadlift"),
            Lift("Snatch Grip Deadlift"),
            Lift("Romanian Deadlift", listOf("RDL")),
            Lift("Shoulder Press", listOf("Strict Press", "Overhead Press", "OHP", "Military Press")),
            Lift("Push Press"),
            Lift("Push Jerk"),
            Lift("Split Jerk"),
            Lift("Bench Press"),
            Lift("Incline Bench Press", listOf("Inclined Bench Press", "Incline Bench")),
            Lift("Floor Press"),
            Lift("Clean"),
            Lift("Squat Clean"),
            Lift("Power Clean"),
            Lift("Hang Clean"),
            Lift("Hang Squat Clean"),
            Lift("Hang Power Clean", listOf("HPC")),
            Lift("Clean Pull"),
            Lift("Clean and Jerk", listOf("Clean & Jerk", "C&J", "CJ")),
            Lift("Snatch"),
            Lift("Squat Snatch"),
            Lift("Power Snatch"),
            Lift("Hang Snatch"),
            Lift("Hang Squat Snatch"),
            Lift("Hang Power Snatch"),
            Lift("Thruster"),
            Lift("Lunge"),
            Lift("Bent Over Row", listOf("Barbell Bent Over Row", "Barbell Row", "BOR", "Bentover Row")),
            Lift("Pendlay Row"),
            Lift("Weighted Pull Up", listOf("Strict Pull Up"), note = listOf("Weighted PU", "Pull Up")),
            Lift("Weighted Chin Up", listOf("Chin Up")),
            Lift("Weighted Ring Dip", note = listOf("Ring Dip")),
        )

        private val byId = all.associateBy { it.id }
        private val byNoteName = all.flatMap { lift -> (lift.aliases + lift.noteAliases).map { noteKey(it) to lift } }.toMap()

        fun find(id: String): Lift? = byId[id]

        fun nameOf(id: String): String = find(id)?.name ?: id

        /** The lift whose PR is a useful stand-in, e.g. Clean for Hang Power Clean. */
        internal fun parent(id: String): String? = when {
            id == "clean-pull" || id.endsWith("-clean") -> "clean"
            id.endsWith("-snatch") -> "snatch"
            else -> null
        }

        internal fun named(text: String): Lift? = byNoteName[noteKey(text)]

        private fun noteKey(text: String): String {
            val key = text.lowercase().filter { it.isLetter() || it == '&' }
            return if (key.endsWith("s") && key.length > 3 && !key.endsWith("press")) key.dropLast(1) else key
        }

        private val mentionPatterns = all
            .flatMap { lift -> lift.aliases.map { it to lift } }
            .sortedByDescending { it.first.length }
            .map { (alias, lift) ->
                val words = alias.split(" ").joinToString("[\\s-]*") { Regex.escape(it) }
                // Two- and three-letter abbreviations must be upper case, or ordinary words would match.
                val isAbbreviation = alias.length <= 3
                val pattern = "(?<![A-Za-z])" + words + (if (isAbbreviation) "" else "(?:s|es)?") + "(?![A-Za-z])"
                Regex(pattern, if (isAbbreviation) emptySet() else setOf(RegexOption.IGNORE_CASE)) to lift
            }

        /** Lifts mentioned in free text, in reading order. Longer names win, so "hang squat clean" is not also "clean". */
        internal fun mentions(text: String): List<Mention> {
            val found = mutableListOf<Mention>()
            for ((regex, lift) in mentionPatterns) {
                for (match in regex.findAll(text)) {
                    if (found.none { it.range overlaps match.range }) found += Mention(lift, match.range)
                }
            }
            return found.sortedBy { it.range.first }
        }
    }
}

internal infix fun IntRange.overlaps(other: IntRange) = first <= other.last && other.first <= last
