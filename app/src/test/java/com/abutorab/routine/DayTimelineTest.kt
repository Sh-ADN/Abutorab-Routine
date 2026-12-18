package com.abutorab.routine

import com.abutorab.routine.data.RoutineEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayTimelineTest {

    // 22-lesson baseline for teacher A.D.N. (Sun=2..Thu=6):
    private val adnEntries = listOf(
        // IX-B Math, period 1 on all 5 days
        RoutineEntry(day = 2, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 4, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        // VI-A Math, period 3 on all 5 days
        RoutineEntry(day = 2, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 4, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        // X Geography, period 4 on Tue-Thu
        RoutineEntry(day = 4, className = "X", period = 4, subject = "Geography", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "X", period = 4, subject = "Geography", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "X", period = 4, subject = "Geography", teacher = "A.D.N."),
        // IX Physics, period 6 on Sun-Tue
        RoutineEntry(day = 2, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 4, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        // X Physics, period 7 on Tue-Thu
        RoutineEntry(day = 4, className = "X", period = 7, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "X", period = 7, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "X", period = 7, subject = "Physics", teacher = "A.D.N."),
        // VI-B G.Science, period 5 on Mon, Wed, Thu
        RoutineEntry(day = 3, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N.")
    )

    @Test
    fun beforeSchool_firstPeriodIsNextAndRestUpcoming() {
        // 09:00 AM (540 mins) is before school starts (10:26 AM / 626 mins)
        val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = 2, nowMinutes = 540)
        assertEquals(8, timeline.size)

        assertEquals(TimelineSlotStatus.NEXT, timeline[0].status)
        assertNull(timeline[0].remainingMinutes)

        for (i in 1..7) {
            assertEquals("Item $i should be UPCOMING", TimelineSlotStatus.UPCOMING, timeline[i].status)
            assertNull(timeline[i].remainingMinutes)
        }
    }

    @Test
    fun duringLesson_activePeriodIsNowWithRemainingMinutesAndNextSlotIsNext() {
        // 10:40 AM (640 mins) is inside Period 1 (10:26 - 11:10, 626 - 670 mins)
        val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = 2, nowMinutes = 640)
        assertEquals(8, timeline.size)

        val period1 = timeline[0]
        assertEquals(TimelineSlotStatus.NOW, period1.status)
        assertEquals(30, period1.remainingMinutes) // 670 - 640
        assertEquals(TimelineSlotType.LESSON, period1.slotType)
        assertEquals("IX-B", period1.lessons[0].className)
        assertEquals("Math", period1.lessons[0].subject)

        assertEquals(TimelineSlotStatus.NEXT, timeline[1].status) // Period 2 is NEXT
        for (i in 2..7) {
            assertEquals("Item $i should be UPCOMING", TimelineSlotStatus.UPCOMING, timeline[i].status)
        }
    }

    @Test
    fun duringBreak_breakIsNowAndPreviousSlotsDoneAndPeriod5IsNext() {
        // 01:20 PM (800 mins) is inside Tiffin Break (01:11 - 02:00, 791 - 840 mins)
        val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = 2, nowMinutes = 800)
        assertEquals(8, timeline.size)

        // Periods 1..4 (indices 0..3) should be DONE
        for (i in 0..3) {
            assertEquals("Slot $i should be DONE", TimelineSlotStatus.DONE, timeline[i].status)
        }

        // Slot 4 is Break
        val breakSlot = timeline[4]
        assertEquals(TimelineSlotType.BREAK, breakSlot.slotType)
        assertEquals(TimelineSlotStatus.NOW, breakSlot.status)
        assertEquals(40, breakSlot.remainingMinutes) // 840 - 800

        // Slot 5 (Period 5) is NEXT
        assertEquals(TimelineSlotStatus.NEXT, timeline[5].status)

        // Slots 6, 7 are UPCOMING
        assertEquals(TimelineSlotStatus.UPCOMING, timeline[6].status)
        assertEquals(TimelineSlotStatus.UPCOMING, timeline[7].status)
    }

    @Test
    fun inFreePeriod_freeSlotIsNowAndMarkedFree() {
        // For A.D.N. on Sunday (day 2), Period 2 (11:11 - 11:50, 671 - 710 mins) is free
        val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = 2, nowMinutes = 690)
        assertEquals(8, timeline.size)

        assertEquals(TimelineSlotStatus.DONE, timeline[0].status) // Period 1 is DONE

        val period2 = timeline[1]
        assertEquals(TimelineSlotType.FREE, period2.slotType)
        assertEquals(TimelineSlotStatus.NOW, period2.status)
        assertEquals(20, period2.remainingMinutes) // 710 - 690

        assertEquals(TimelineSlotStatus.NEXT, timeline[2].status) // Period 3 (VI-A Math) is NEXT
    }

    @Test
    fun afterSchool_allSlotsAreDone() {
        // 05:00 PM (1020 mins) is after Period 7 ends at 04:00 PM (960 mins)
        val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = 2, nowMinutes = 1020)
        assertEquals(8, timeline.size)

        for (i in 0..7) {
            assertEquals("Slot $i should be DONE after school", TimelineSlotStatus.DONE, timeline[i].status)
            assertNull(timeline[i].remainingMinutes)
        }
    }

    @Test
    fun friday_returnsEmptyList() {
        val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = 7, nowMinutes = 600)
        assertTrue("Friday should have empty timeline", timeline.isEmpty())
    }

    @Test
    fun combinedLessons_stackedInOneCard() {
        val combinedEntries = listOf(
            RoutineEntry(day = 3, className = "IX-A", period = 2, subject = "Math", teacher = "A.D.N."),
            RoutineEntry(day = 3, className = "IX-B", period = 2, subject = "Math", teacher = "A.D.N.")
        )
        val timeline = buildDayTimeline(combinedEntries, "A.D.N.", day = 3, nowMinutes = null)
        assertEquals(8, timeline.size)

        val period2 = timeline[1] // Period 2
        assertEquals(TimelineSlotType.LESSON, period2.slotType)
        assertEquals(2, period2.lessons.size)
        assertEquals("IX-A", period2.lessons[0].className)
        assertEquals("IX-B", period2.lessons[1].className)
    }

    @Test
    fun otherDay_noStatesReportedWhenNowMinutesIsNull() {
        val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = 4, nowMinutes = null)
        assertEquals(8, timeline.size)

        for (item in timeline) {
            assertEquals(TimelineSlotStatus.NONE, item.status)
            assertNull(item.remainingMinutes)
        }
    }

    @Test
    fun timelineMatchesWeekTableForAdnOnAllDays() {
        // Verify every day Sun(2)..Thu(6) for teacher A.D.N.
        for (dayVal in 2..6) {
            val dayEntries = adnEntries.filter { it.day == dayVal }
            val timeline = buildDayTimeline(adnEntries, "A.D.N.", day = dayVal, nowMinutes = null)
            assertEquals(8, timeline.size)

            // Break is always slot 4
            assertEquals(TimelineSlotType.BREAK, timeline[4].slotType)

            for (p in periodsConfig) {
                if (p.num == -1) continue
                val slot = timeline.first { it.periodNum == p.num }
                val expectedEntries = dayEntries.filter { it.period == p.num }
                if (expectedEntries.isEmpty()) {
                    assertEquals("Day $dayVal period ${p.num} should be FREE", TimelineSlotType.FREE, slot.slotType)
                    assertTrue(slot.lessons.isEmpty())
                } else {
                    assertEquals("Day $dayVal period ${p.num} should be LESSON", TimelineSlotType.LESSON, slot.slotType)
                    assertEquals(expectedEntries.size, slot.lessons.size)
                    for (i in expectedEntries.indices) {
                        assertEquals(expectedEntries[i].className, slot.lessons[i].className)
                        assertEquals(expectedEntries[i].subject, slot.lessons[i].subject)
                    }
                }
            }
        }
    }
}
