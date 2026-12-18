package com.abutorab.routine

import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.widget.WidgetLesson
import com.abutorab.routine.widget.buildTodayWidgetModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class TodayWidgetModelTest {

    // Teacher A.D.N.:
    // Sun (2):
    //   P1: IX-A Math + IX-B Math (combined lesson, same subject)
    //   P2: Free
    //   P3: VI-A Eng-1 + VI-B Eng-2 (combined lesson, two subjects)
    //   P4: Free
    //   Break: -1
    //   P5: Free
    //   P6: IX Physics
    //   P7: Free
    private val sampleEntries = listOf(
        RoutineEntry(day = 2, className = "IX-A", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 2, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 2, className = "VI-A", period = 3, subject = "Eng-1", teacher = "A.D.N."),
        RoutineEntry(day = 2, className = "VI-B", period = 3, subject = "Eng-2", teacher = "A.D.N."),
        RoutineEntry(day = 2, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N.")
    )

    private fun dhakaCalendar(
        year: Int,
        month: Int,
        dayOfMonth: Int,
        hourOfDay: Int,
        minute: Int
    ): Calendar = Calendar.getInstance(SchoolClock.DHAKA_TIME_ZONE).apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, dayOfMonth)
        set(Calendar.HOUR_OF_DAY, hourOfDay)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun schoolDayWithFreePeriods_returnsAllEightRowsAndHighlightsCurrentPeriod() {
        // Sunday Dec 13, 2026 at 11:25 Dhaka -> inside P2 (11:11-11:50, Free)
        // P1 is DONE, P2 is NOW (Free), P3 is NEXT
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 11, 25)
        val model = buildTodayWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertFalse(model.isWeekend)
        assertTrue(model.hasAnyLesson)
        assertEquals(2, model.schoolDay)
        assertEquals(8, model.rows.size)
        assertEquals(listOf(1, 2, 3, 4, -1, 5, 6, 7), model.rows.map { it.periodNum })

        val p1 = model.rows[0]
        assertEquals(TimelineSlotType.LESSON, p1.slotType)
        assertTrue(p1.isDone)
        assertFalse(p1.isNow)

        val p2 = model.rows[1]
        assertEquals(TimelineSlotType.FREE, p2.slotType)
        assertNull(p2.classCode)
        assertNull(p2.subject)
        assertEquals("11:11", p2.startTime)
        assertEquals("11:50", p2.endTime)
        assertTrue(p2.isNow)

        val p3 = model.rows[2]
        assertEquals(TimelineSlotType.LESSON, p3.slotType)
        assertTrue(p3.isNext)
        assertFalse(p3.isNow)

        val breakRow = model.rows[4]
        assertEquals(-1, breakRow.periodNum)
        assertEquals(TimelineSlotType.BREAK, breakRow.slotType)
        assertEquals("Break", breakRow.periodLabel)
        assertEquals("01:11", breakRow.startTime)
        assertEquals("02:00", breakRow.endTime)

        val p6 = model.rows[6]
        assertEquals(TimelineSlotType.LESSON, p6.slotType)
        assertEquals("IX", p6.classCode)
        assertEquals("Physics", p6.subject)

        val p7 = model.rows[7]
        assertEquals(TimelineSlotType.FREE, p7.slotType)
    }

    @Test
    fun combinedLessons_formatDistinctClassesAndSubjectsInEnglishAndBengali() {
        // Sunday 10:40 Dhaka -> P1 active
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 40)

        val enModel = buildTodayWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)
        val enP1 = enModel.rows[0]
        assertTrue(enP1.isNow)
        assertEquals("IX-A/IX-B", enP1.classCode)
        assertEquals("Math", enP1.subject)
        val enP3 = enModel.rows[2]
        assertEquals("VI-A/VI-B", enP3.classCode)
        assertEquals("Eng-1 / Eng-2", enP3.subject)

        val bnModel = buildTodayWidgetModel(sampleEntries, "A.D.N.", now, Language.BN)
        val bnP1 = bnModel.rows[0]
        assertEquals("৯ম-ক/৯ম-খ", bnP1.classCode)
        assertEquals("গণিত", bnP1.subject)
        assertEquals("১০:২৬", bnP1.startTime)
        assertEquals("১১:১০", bnP1.endTime)
        val bnP3 = bnModel.rows[2]
        assertEquals("৬ষ্ঠ-ক/৬ষ্ঠ-খ", bnP3.classCode)
        assertEquals("ইংরেজি ১ম / ইংরেজি ২য়", bnP3.subject)
    }

    @Test
    fun friday_returnsEmptyRowsWithNextSchoolDayInfo() {
        // Friday Dec 18, 2026 at 10:40 Dhaka -> Weekend, next school day is Sunday (2)
        val friday = dhakaCalendar(2026, Calendar.DECEMBER, 18, 10, 40)
        val model = buildTodayWidgetModel(sampleEntries, "A.D.N.", friday, Language.EN)

        assertTrue(model.isWeekend)
        assertFalse(model.hasAnyLesson)
        assertNull(model.schoolDay)
        assertEquals(Calendar.FRIDAY, model.dayOfWeek)
        assertTrue(model.rows.isEmpty())
        assertEquals(2, model.nextSchoolDay)
        assertEquals(WidgetLesson("IX-A/IX-B", "Math"), model.nextSchoolLesson)
        assertEquals("10:26", model.nextSchoolStartTime)
    }

    @Test
    fun nonDhakaCalendar_highlightsCurrentPeriodInBangladeshTime() {
        // 04:40 UTC on Sunday Dec 13, 2026 == 10:40 Asia/Dhaka (P1 10:26-11:10)
        val utcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, 2026)
            set(Calendar.MONTH, Calendar.DECEMBER)
            set(Calendar.DAY_OF_MONTH, 13)
            set(Calendar.HOUR_OF_DAY, 4)
            set(Calendar.MINUTE, 40)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val model = buildTodayWidgetModel(sampleEntries, "A.D.N.", utcCalendar, Language.EN)

        assertFalse(model.isWeekend)
        assertEquals(2, model.schoolDay)
        assertTrue(model.rows[0].isNow)
        assertEquals(1, model.rows[0].periodNum)
    }
}
