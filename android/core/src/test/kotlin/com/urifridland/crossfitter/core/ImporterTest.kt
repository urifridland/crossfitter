package com.urifridland.crossfitter.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ImporterTest {
    private fun lifts(text: String) = NoteImporter.parse(text).book.lifts
    private fun scores(text: String) = NoteImporter.parse(text).book.benchmarks

    @Test fun liftHistoryOnOneLine() {
        val entries = lifts("3 RM\nDeadlift 90kg, 95kg (4.5.20) 97.5kg (6.7.21)")
        assertEquals(listOf(90.0, 95.0, 97.5), entries.map { it.kg })
        assertEquals(listOf(null, Day.parse("2020-05-04"), Day.parse("2021-07-06")), entries.map { it.day })
        assertTrue(entries.all { it.reps == 3 && it.liftId == "deadlift" })
    }

    @Test fun liftSpellings() {
        for ((line, id) in listOf(
            "Backsquat 50kg" to "back-squat", "Benchpress 60kg" to "bench-press", "Over head squat - 50kg" to "overhead-squat",
            "OHS 55kg" to "overhead-squat", "Weighted PU 20kg" to "weighted-pull-up", "Pull up 15kg" to "weighted-pull-up",
            "Inclined bench press 55kg" to "incline-bench-press", "Hang squat clean 52.5 (5.6.20)" to "hang-squat-clean",
            "Ring dips 28kg" to "weighted-ring-dip", "Barbell bent over row 60kg" to "bent-over-row",
        )) assertEquals(listOf(id), lifts("5RM\n$line").map { it.liftId }, line)
    }

    @Test fun nonDateBracketBecomesNote() = assertEquals("pre 2020", lifts("3RM\nBack squat 62.5kg (pre 2020)").first().note)

    @Test fun untrackedRepsAndOddLiftsAreSkipped() {
        val result = NoteImporter.parse("20RM\nBacksquat 50kg\n3RM\nBox jump - 108cm\nSnatch grip BTH Push Press 60kg")
        assertTrue(result.book.isEmpty)
        assertEquals(3, result.skipped.size)
    }

    @Test fun benchmarkScores() {
        for ((line, score, note) in listOf(
            Triple("Helen - 11:40 (3.2.2020)", Score.time(700), ""),
            Triple("Cindy - 18+4 (10.3.2020)", Score.rounds(18, 4), ""),
            Triple("Cindy -  16 (12.4.2020)", Score.rounds(16), ""),
            Triple("Grace - 40kg - 3:30 (14.5.2020)", Score.time(210), "40kg"),
            Triple("Murph 50 min (25.5.2020)", Score.time(3000), ""),
            Triple("Kalsu - 40kg/35kg 25 min - 80 reps (6.6.2020)", Score.reps(80), "40kg/35kg 25 min"),
            Triple("Barbara - 4+100 35 min tc (7.7.2020)", Score.rounds(4, 100), "35 min tc"),
            Triple("Fight gone bad 250 (8.8.2020)", Score.reps(250), ""),
            Triple("Nate - 11 (ring muscle up) (9.9.2020)", Score.rounds(11), "(ring muscle up)"),
            Triple("18.2 90 RX (1.3.20)", Score.reps(90), "RX"),
            Triple("14.3 80 (60,70,80kg) (2.3.20)", Score.reps(80), "(60,70,80kg)"),
            Triple("Barbara Ann - 40kg, 2 mets - 35 min (10.10.2020)", Score.time(2100), "40kg, 2 mets"),
        )) {
            val entry = scores(line).first()
            assertEquals(score to note, entry.score to entry.note, line)
            assertNotNull(entry.day, line)
        }
    }

    @Test fun severalResultsAndTrailingRemark() {
        assertEquals(listOf(Score.time(310), Score.time(365)), scores("Fran 5:10 40kg (1.2.2020) 6:05 (3.4.2021)").map { it.score })
        assertEquals(Day.parse("2021-07-02"), scores("Filthy Fifty - 28:10 (5.6.2020) 26:45(2/7/2021)").last().day)
        assertEquals("felt easy", scores("Angie 20:15 (8.9.2020) felt easy").first().note)
    }

    @Test fun ambiguousScoresAreSkippedNotGuessed() {
        val result = NoteImporter.parse("24.2 50kg - 6+20+15 (3.3.2020)\n21.1 1,3,6,9 + 20 (4.4.2020)\n1/2 Sindy -  8 reps (5.5.2020)")
        assertTrue(result.book.isEmpty)
        assertEquals(3, result.skipped.size)
    }

    @Test fun importingTwiceAddsNothing() {
        val imported = NoteImporter.parse("1RM\nClean - 55kg 60kg (1.6.20)\nKaren 8:30 20lbs (2.7.2020)").book
        assertEquals(3, RecordBook().newIn(imported).run { lifts.size + benchmarks.size })
        assertTrue(imported.newIn(NoteImporter.parse("1RM\nClean - 55kg 60kg (1.6.20)").book).isEmpty)
    }
}
