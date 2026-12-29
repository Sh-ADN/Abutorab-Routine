package com.abutorab.routine

import com.abutorab.routine.data.RoutineEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ClassDayTimelineTest {

    private val sampleEntries = listOf(
        // Whole-class lesson for X (should appear in both X-A and X-B)
        RoutineEntry(day = 2, className = "X", period = 1, subject = "Physics", teacher = "A.D.N."),
        // Section-specific lessons
        RoutineEntry(day = 2, className = "X-A", period = 2, subject = "Math", teacher = "M.R."),
        RoutineEntry(day = 2, className = "X-B", period = 2, subject = "English", teacher = "K.A."),
        // Same-subject multiple teachers (should merge into one TimelineLesson)
        RoutineEntry(day = 2, className = "X-A", period = 3, subject = "Religion", teacher = "S.B."),
        RoutineEntry(day = 2, className = "X", period = 3, subject = "Religion", teacher = "M.C."),
        RoutineEntry(day = 2, className = "X-A", period = 3, subject = "Religion", teacher = "Z.H.C"),
        // Period 4 intentionally left free for X-A and X-B
        // Three different group subjects in Period 5
        RoutineEntry(day = 2, className = "X-A", period = 5, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 2, className = "X-A", period = 5, subject = "Accounting", teacher = "R.H."),
        RoutineEntry(day = 2, className = "X-A", period = 5, subject = "Geography", teacher = "N.S."),
        // Another day entry for multi-day consistency check
        RoutineEntry(day = 3, className = "X", period = 6, subject = "Bangla", teacher = "T.I."),
        RoutineEntry(day = 3, className = "X-A", period = 7, subject = "ICT", teacher = "S.K.")
    )

    @Test
    fun wholeClassLesson_appearsInBothSections() {
        val timelineA = buildClassDayTimeline(sampleEntries, "X-A", day = 2, nowMinutes = null)
        val timelineB = buildClassDayTimeline(sampleEntries, "X-B", day = 2, nowMinutes = null)

        val p1A = timelineA.first { it.periodNum == 1 }
        val p1B = timelineB.first { it.periodNum == 1 }

        assertEquals(TimelineSlotType.LESSON, p1A.slotType)
        assertEquals(1, p1A.lessons.size)
        assertEquals("Physics", p1A.lessons[0].subject)
        assertEquals(listOf("A.D.N."), p1A.lessons[0].teacherCodes)

        assertEquals(TimelineSlotType.LESSON, p1B.slotType)
        assertEquals(1, p1B.lessons.size)
        assertEquals("Physics", p1B.lessons[0].subject)
        assertEquals(listOf("A.D.N."), p1B.lessons[0].teacherCodes)
    }

    @Test
    fun otherSectionLesson_isExcluded() {
        val timelineA = buildClassDayTimeline(sampleEntries, "X-A", day = 2, nowMinutes = null)
        val p2A = timelineA.first { it.periodNum == 2 }

        assertEquals(TimelineSlotType.LESSON, p2A.slotType)
        assertEquals(1, p2A.lessons.size)
        assertEquals("Math", p2A.lessons[0].subject)
        assertEquals(listOf("M.R."), p2A.lessons[0].teacherCodes)
    }

    @Test
    fun sameSubjectTeachers_areMerged() {
        val timelineA = buildClassDayTimeline(sampleEntries, "X-A", day = 2, nowMinutes = null)
        val p3A = timelineA.first { it.periodNum == 3 }

        assertEquals(TimelineSlotType.LESSON, p3A.slotType)
        assertEquals(1, p3A.lessons.size)
        assertEquals("Religion", p3A.lessons[0].subject)
        assertEquals(listOf("S.B.", "M.C.", "Z.H.C"), p3A.lessons[0].teacherCodes)
    }

    @Test
    fun threeGroupSubjectsInOnePeriod_eachHasOwnEntry() {
        val timelineA = buildClassDayTimeline(sampleEntries, "X-A", day = 2, nowMinutes = null)
        val p5A = timelineA.first { it.periodNum == 5 }

        assertEquals(TimelineSlotType.LESSON, p5A.slotType)
        assertEquals(3, p5A.lessons.size)
        assertEquals("Physics", p5A.lessons[0].subject)
        assertEquals(listOf("A.D.N."), p5A.lessons[0].teacherCodes)
        assertEquals("Accounting", p5A.lessons[1].subject)
        assertEquals(listOf("R.H."), p5A.lessons[1].teacherCodes)
        assertEquals("Geography", p5A.lessons[2].subject)
        assertEquals(listOf("N.S."), p5A.lessons[2].teacherCodes)
    }

    @Test
    fun freePeriod_isMarkedFree() {
        val timelineA = buildClassDayTimeline(sampleEntries, "X-A", day = 2, nowMinutes = null)
        val p4A = timelineA.first { it.periodNum == 4 }

        assertEquals(TimelineSlotType.FREE, p4A.slotType)
        assertTrue(p4A.lessons.isEmpty())
    }

    @Test
    fun duringBreak_breakRowIsNowNotDone() {
        // 01:20 PM (800 mins) is inside Tiffin Break (01:11 - 02:00, 791 - 840 mins)
        val timeline = buildClassDayTimeline(sampleEntries, "X-A", day = 2, nowMinutes = 800)
        assertEquals(8, timeline.size)

        for (i in 0..3) {
            assertEquals("Slot $i should be DONE", TimelineSlotStatus.DONE, timeline[i].status)
        }

        val breakSlot = timeline[4]
        assertEquals(TimelineSlotType.BREAK, breakSlot.slotType)
        assertEquals(TimelineSlotStatus.NOW, breakSlot.status)
        assertEquals(40, breakSlot.remainingMinutes)

        assertEquals(TimelineSlotStatus.NEXT, timeline[5].status)
        assertEquals(TimelineSlotStatus.UPCOMING, timeline[6].status)
        assertEquals(TimelineSlotStatus.UPCOMING, timeline[7].status)
    }

    @Test
    fun duplicateSameSubjectTeacher_isDeduplicated() {
        val entriesWithDup = listOf(
            RoutineEntry(day = 2, className = "X-A", period = 1, subject = "Religion", teacher = "S.B."),
            RoutineEntry(day = 2, className = "X", period = 1, subject = "Religion ", teacher = "S.B."),
            RoutineEntry(day = 2, className = "X-A", period = 1, subject = "religion", teacher = "M.C.")
        )
        val timeline = buildClassDayTimeline(entriesWithDup, "X-A", day = 2, nowMinutes = null)
        val p1 = timeline.first { it.periodNum == 1 }

        assertEquals(1, p1.lessons.size)
        assertEquals("Religion", p1.lessons[0].subject)
        assertEquals(listOf("S.B.", "M.C."), p1.lessons[0].teacherCodes)
    }

    @Test
    fun friday_returnsEmptyList() {
        val timeline = buildClassDayTimeline(sampleEntries, "X-A", day = 7, nowMinutes = 600)
        assertTrue(timeline.isEmpty())
    }

    @Test
    fun allDaysMatchWeekWiseEntriesForClass() {
        for (dayVal in 2..6) {
            val expectedForDay = sampleEntries.filter {
                it.day == dayVal && lessonAppliesToClass(it.className, "X-A")
            }
            val timeline = buildClassDayTimeline(sampleEntries, "X-A", day = dayVal, nowMinutes = null)
            assertEquals(8, timeline.size)
            assertEquals(TimelineSlotType.BREAK, timeline[4].slotType)

            for (p in periodsConfig) {
                if (p.num == -1) continue
                val slot = timeline.first { it.periodNum == p.num }
                val expectedPeriod = expectedForDay.filter { it.period == p.num }
                if (expectedPeriod.isEmpty()) {
                    assertEquals(TimelineSlotType.FREE, slot.slotType)
                    assertTrue(slot.lessons.isEmpty())
                } else {
                    assertEquals(TimelineSlotType.LESSON, slot.slotType)
                    val expectedBySubject = expectedPeriod.groupBy { it.subject.trim().lowercase() }
                    assertEquals(expectedBySubject.size, slot.lessons.size)
                    slot.lessons.forEach { lesson ->
                        val group = expectedBySubject.getValue(lesson.subject.trim().lowercase())
                        assertEquals(group.map { it.teacher.trim() }.filter { it.isNotEmpty() }.distinct(), lesson.teacherCodes)
                    }
                }
                assertEquals(TimelineSlotStatus.NONE, slot.status)
                assertNull(slot.remainingMinutes)
            }
        }
    }
}
