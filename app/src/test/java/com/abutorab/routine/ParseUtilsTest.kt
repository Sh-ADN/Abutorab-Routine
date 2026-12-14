package com.abutorab.routine

import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.data.parseCell
import com.abutorab.routine.data.parseDayRanges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParseUtilsTest {

    @Test
    fun multiLineLessonsSplitCorrectly() {
        val result = parseCell("H-Math X (2-3),\nH-Math IX (6)", period = 7, teacher = "M.A.")
        assertTrue(result.problems.isEmpty())
        assertEquals(
            listOf(
                RoutineEntry(2, "X", 7, "H-Math", "M.A."),
                RoutineEntry(3, "X", 7, "H-Math", "M.A."),
                RoutineEntry(6, "IX", 7, "H-Math", "M.A.")
            ),
            result.entries
        )
    }

    @Test
    fun sameLessonsOnOneLineGiveIdenticalResult() {
        val multiLine = parseCell("H-Math X (2-3),\nH-Math IX (6)", period = 7, teacher = "M.A.")
        val singleLine = parseCell("H-Math X (2-3), H-Math IX (6)", period = 7, teacher = "M.A.")
        assertTrue(singleLine.problems.isEmpty())
        assertEquals(multiLine.entries, singleLine.entries)
    }

    @Test
    fun slashSeparatorInheritsPreviousSubject() {
        val result = parseCell("Math VI-B (3-5),\nICT X-B (2) / X-A (6)", period = 5, teacher = "S.B.")
        assertTrue(result.problems.isEmpty())
        assertEquals(
            listOf(
                RoutineEntry(3, "VI-B", 5, "Math", "S.B."),
                RoutineEntry(4, "VI-B", 5, "Math", "S.B."),
                RoutineEntry(5, "VI-B", 5, "Math", "S.B."),
                RoutineEntry(2, "X-B", 5, "ICT", "S.B."),
                RoutineEntry(6, "X-A", 5, "ICT", "S.B.")
            ),
            result.entries
        )
    }

    @Test
    fun commaInsideBracketsDoesNotSplit() {
        val result = parseCell("G.Science VI-B (2,4),\nG.Science IX-A (5-6)", period = 4, teacher = "S.H.")
        assertTrue(result.problems.isEmpty())
        assertEquals(
            listOf(
                RoutineEntry(2, "VI-B", 4, "G.Science", "S.H."),
                RoutineEntry(4, "VI-B", 4, "G.Science", "S.H."),
                RoutineEntry(5, "IX-A", 4, "G.Science", "S.H."),
                RoutineEntry(6, "IX-A", 4, "G.Science", "S.H.")
            ),
            result.entries
        )
    }

    @Test
    fun mixedCommaAndRangeInsideBracketsDoesNotSplit() {
        val result = parseCell("BGS VIII-A (2, 5-6)", period = 3, teacher = "H.P.")
        assertTrue(result.problems.isEmpty())
        assertEquals(
            listOf(
                RoutineEntry(2, "VIII-A", 3, "BGS", "H.P."),
                RoutineEntry(5, "VIII-A", 3, "BGS", "H.P."),
                RoutineEntry(6, "VIII-A", 3, "BGS", "H.P.")
            ),
            result.entries
        )
    }

    @Test
    fun missingBracketsDefaultsToDaysTwoThroughSix() {
        val result = parseCell("Math X-B", period = 1, teacher = "M.A.")
        assertTrue(result.problems.isEmpty())
        assertEquals(
            listOf(2, 3, 4, 5, 6).map { day ->
                RoutineEntry(day, "X-B", 1, "Math", "M.A.")
            },
            result.entries
        )
    }

    @Test
    fun dashAndEmptyProduceNoEntriesAndNoProblems() {
        val dash = parseCell("-", period = 2, teacher = "M.A.")
        assertTrue(dash.entries.isEmpty())
        assertTrue(dash.problems.isEmpty())

        val empty = parseCell("", period = 2, teacher = "M.A.")
        assertTrue(empty.entries.isEmpty())
        assertTrue(empty.problems.isEmpty())
    }

    @Test
    fun reversedOutOfRangeAndUnknownClassReportProblems() {
        val reversed = parseCell("Math X-A (6-2)", period = 2, teacher = "T1")
        assertTrue(reversed.entries.isEmpty())
        assertEquals(1, reversed.problems.size)
        assertEquals("T1", reversed.problems.first().teacher)
        assertEquals(2, reversed.problems.first().period)

        val unknownClass = parseCell("Math Z-A (2-6)", period = 3, teacher = "T2")
        assertTrue(unknownClass.entries.isEmpty())
        assertEquals(1, unknownClass.problems.size)

        val partialOutOfRange = parseCell("Math X-A (2-7)", period = 4, teacher = "T3")
        assertEquals(1, partialOutOfRange.problems.size)
        assertEquals(listOf(2, 3, 4, 5, 6), partialOutOfRange.entries.map { it.day })
    }

    @Test
    fun hugeRangeReturnsInstantlyWithProblem() {
        val startMs = System.currentTimeMillis()
        val result = parseCell("Math X-A (1-5000000)", period = 1, teacher = "M.A.")
        val elapsedMs = System.currentTimeMillis() - startMs

        assertTrue("Expected instant return, took ${elapsedMs}ms", elapsedMs < 500)
        assertTrue(result.entries.isEmpty())
        assertEquals(1, result.problems.size)
        assertTrue(parseDayRanges("1-5000000").isEmpty())
    }

    @Test
    fun acceptsRegexClassesAndReportsEmptyDayRange() {
        val xiResult = parseCell("Physics XI-A (2-3)", period = 1, teacher = "T4")
        assertEquals(2, xiResult.entries.size)
        assertEquals(listOf("XI-A", "XI-A"), xiResult.entries.map { it.className })
        assertEquals(1, xiResult.problems.size)
        assertEquals("New class XI-A recognised", xiResult.problems.first().reason)

        val emptyRange = parseCell("Math X-A ()", period = 2, teacher = "T5")
        assertTrue(emptyRange.entries.isEmpty())
        assertEquals(1, emptyRange.problems.size)
    }

    @Test
    fun joinedLessonCharactersInSubjectAreRejected() {
        val joined = parseCell("Math X-A, Math X-B", period = 3, teacher = "T6")
        assertTrue(joined.entries.isEmpty())
        assertEquals(1, joined.problems.size)
        assertEquals("Subject looks like two lessons joined", joined.problems.first().reason)

        val slashInSubject = parseCell("Ben-1/2 X-A (2-3)", period = 3, teacher = "T6")
        assertTrue(slashInSubject.entries.isEmpty())
        assertEquals(1, slashInSubject.problems.size)
        assertEquals("Subject looks like two lessons joined", slashInSubject.problems.first().reason)

        val bracketInSubject = parseCell("Math (1) X-A (2-3)", period = 3, teacher = "T6")
        assertTrue(bracketInSubject.entries.isEmpty())
        assertEquals(1, bracketInSubject.problems.size)
        assertEquals("Subject looks like two lessons joined", bracketInSubject.problems.first().reason)
    }

    @Test
    fun missingSubjectWithNothingEarlierIsRejected() {
        val missing = parseCell("X-A (2-6)", period = 4, teacher = "T7")
        assertTrue(missing.entries.isEmpty())
        assertEquals(1, missing.problems.size)
        assertEquals("Missing subject", missing.problems.first().reason)
    }
}
