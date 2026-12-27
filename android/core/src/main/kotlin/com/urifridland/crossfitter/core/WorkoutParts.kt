package com.urifridland.crossfitter.core

/** A heading a coach writes inside the workout text, e.g. "Strength: Front Squat" or "Metcon #1: 6min AMRAP". */
internal class PartHeader private constructor(match: MatchResult, line: String) {
    private val word = match.groupValues[1].lowercase().let { if (it == "strenth") "strength" else it }
    val kind = WorkoutPart.Kind.of(word)
    val isNote = word.startsWith("note") || match.groups[2] != null
    val title = (if (word == "met-con") "Metcon" else word.replaceFirstChar { it.uppercaseChar() }) + (match.groups[3]?.let { " ${it.value}" } ?: "")

    /** What follows the heading on the same line. */
    val body = line.substring(match.range.last + 1).trim()

    companion object {
        private val regex = Regex(
            """^\s*(skills?\s*/\s*strength|strength|strenth|weightlifting|skills?|gymnastics|met-?con|wod|conditioning|warm[\s-]?up|accessor(?:y|ies)|finisher|cool[\s-]?down|mobility|notes?)(\s+notes?)?(?:\s*#?\s*(\d))?\s*(?:[:–-]\s*|$)""",
            RegexOption.IGNORE_CASE)

        fun of(line: String): PartHeader? = regex.find(line)?.let { PartHeader(it, line) }
    }
}

data class WorkoutPart(
    val id: Int,
    val kind: Kind,
    val title: String,
    /** The rest of the heading line, e.g. "3 RFT". */
    val headline: WorkoutLine?,
    val lines: List<WorkoutLine> = emptyList(),
    val notes: List<WorkoutLine> = emptyList(),
) {
    enum class Kind {
        WARMUP, SKILL, STRENGTH, METCON, ACCESSORY, COOLDOWN, OTHER;

        companion object {
            fun of(heading: String) = when (heading.lowercase().filter { it.isLetter() }) {
                "strength", "weightlifting", "skillstrength", "skillsstrength" -> STRENGTH
                "skill", "skills", "gymnastics" -> SKILL
                "metcon", "wod", "conditioning", "finisher" -> METCON
                "warmup" -> WARMUP
                "accessory", "accessories" -> ACCESSORY
                "cooldown", "mobility" -> COOLDOWN
                else -> OTHER
            }
        }
    }

    companion object {
        /** Splits one block of coach text at its headings. Notes join the part they are about, wherever they were written. */
        fun of(track: WorkoutTrack, start: Day?, day: Day): List<WorkoutPart> {
            val parts = mutableListOf<WorkoutPart>()
            var current = -1
            var inNotes = false
            val lines = WorkoutText.annotate(track.text, start, day)
            val hasHeadings = lines.any { PartHeader.of(it.text)?.isNote == false }
            for (line in lines) {
                val header = PartHeader.of(line.text)
                if (header != null) {
                    inNotes = header.isNote
                    val headline = if (header.body.isEmpty()) null else line.copy(text = header.body)
                    val owner = when {
                        !header.isNote -> -1
                        header.kind == Kind.OTHER -> current
                        else -> parts.indexOfLast { it.kind == header.kind }
                    }
                    if (owner >= 0) {
                        current = owner
                        if (headline != null) parts[owner] = parts[owner].run { copy(notes = notes + headline.withoutSets) }
                    } else {
                        parts += WorkoutPart(line.id, header.kind, header.title, if (header.kind == Kind.METCON) headline?.withoutSets else headline)
                        current = parts.lastIndex
                    }
                    continue
                }
                if (current < 0) {
                    if (line.isBlank) continue
                    // Arbox files the whole text under one section, so text above the first heading is an introduction, not that section.
                    parts += WorkoutPart(
                        line.id, if (hasHeadings) Kind.OTHER else Kind.of(track.section),
                        if (hasHeadings) "Overview" else track.section.ifEmpty { "Workout" }, headline = null)
                    current = parts.lastIndex
                }
                parts[current] = parts[current].run {
                    when {
                        inNotes -> copy(notes = notes + line.withoutSets)
                        kind == Kind.METCON || kind == Kind.OTHER -> copy(lines = this.lines + line.withoutSets)
                        else -> copy(lines = this.lines + line)
                    }
                }
            }
            return parts.map { it.copy(lines = it.lines.trimmingBlanks(), notes = it.notes.trimmingBlanks()) }
        }

        private fun List<WorkoutLine>.trimmingBlanks() = dropWhile { it.isBlank }.dropLastWhile { it.isBlank }
    }
}

/** Working sets such as "Front Squat - 5 × 3", matched to the PR for the same number of reps. */
data class SetTarget(val liftId: String, val reps: Int) {
    data class Reference(
        val entry: LiftEntry,
        /** e.g. "3RM Front Squat" */
        val label: String,
        /** Set when the exact PR is missing and another one is shown in its place. */
        val missing: String?,
    )

    /** The PR for these reps, or else the closest recorded one for the lift or its parent lift. */
    fun reference(book: RecordBook): Reference? {
        val wanted = "${reps}RM ${Lift.nameOf(liftId)}"
        for (id in listOfNotNull(liftId, Lift.parent(liftId))) {
            val closest = book.lifts.filter { it.liftId == id }.map { it.reps }.closestTo(reps) ?: continue
            val label = "${closest}RM ${Lift.nameOf(id)}"
            return Reference(book.bestLift(id, closest)!!, label, if (label == wanted) null else wanted)
        }
        return null
    }

    val missingText get() = "No ${Lift.nameOf(liftId)} PR yet"
}
