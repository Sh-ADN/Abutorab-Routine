package com.abutorab.routine

import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.widget.NowNextWidgetState
import com.abutorab.routine.widget.UpcomingReason
import com.abutorab.routine.widget.WidgetLesson
import com.abutorab.routine.widget.buildNowNextWidgetModel
import com.abutorab.routine.widget.nextTwoLessonsToday
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NowNextWidgetModelTest {

    // Teacher A.D.N.:
    // Sun (2): P1 IX-B Math, P3 VI-A Math, P6 IX Physics (Free P2, P4, P5, P7)
    // Mon (3): P1 IX-B Math, P3 VI-A Math, P5 VI-B G.Science, P6 IX Physics
    // Thu (6): P1 IX-B Math, P4 X Geography, P5 VI-B G.Science
    // Wed (5): P2 VIII-A Math
    private val sampleEntries = listOf(
        RoutineEntry(day = 2, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 2, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 2, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "VIII-A", period = 2, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "X", period = 4, subject = "Geography", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "VII-A", period = 2, subject = "Eng-1", teacher = "S.B.")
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
    fun activeNow_returnsCurrentLessonWithEndTimeAndNextLessonWithStartTime() {
        // Sunday 10:40 -> inside P1 (10:26-11:10), next lesson is P3 (11:51)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 40)
        val state = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is NowNextWidgetState.ActiveNow)
        val active = state as NowNextWidgetState.ActiveNow
        assertEquals(WidgetLesson("IX-B", "Math"), active.current.lesson)
        assertEquals("11:10", active.current.endTime)
        assertTrue(active.current.isNow)

        val next = active.next!!
        assertEquals(WidgetLesson("VI-A", "Math"), next.lesson)
        assertEquals("11:51", next.startTime)
        assertFalse(next.isNow)
    }

    @Test
    fun activeNow_onLastLessonOfDay_hasNullNext() {
        // Sunday 14:50 -> inside P6 (02:41-03:20), no P7 for A.D.N.
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 14, 50)
        val state = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is NowNextWidgetState.ActiveNow)
        val active = state as NowNextWidgetState.ActiveNow
        assertEquals(WidgetLesson("IX", "Physics"), active.current.lesson)
        assertEquals("03:20", active.current.endTime)
        assertNull(active.next)
    }

    @Test
    fun upcomingTwo_duringFreePeriod_returnsNextTwoLessonsSkippingBreak() {
        // Sunday 11:25 (inside P2 Free) -> next two lessons are P3 (11:51) and P6 (02:41)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 11, 25)
        val state = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is NowNextWidgetState.UpcomingTwo)
        val upcoming = state as NowNextWidgetState.UpcomingTwo
        assertEquals(UpcomingReason.FREE, upcoming.reason)
        assertEquals("11:51", upcoming.untilTime)
        assertEquals(2, upcoming.lessons.size)
        assertEquals(WidgetLesson("VI-A", "Math"), upcoming.lessons[0].lesson)
        assertEquals("11:51", upcoming.lessons[0].startTime)
        assertEquals(WidgetLesson("IX", "Physics"), upcoming.lessons[1].lesson)
        assertEquals("02:41", upcoming.lessons[1].startTime)
    }

    @Test
    fun upcomingTwo_duringBreak_returnsNextTwoAfternoonLessons() {
        // Monday 13:25 (inside Break 01:11-02:00) -> next two lessons are P5 (02:01) and P6 (02:41)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 14, 13, 25)
        val state = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is NowNextWidgetState.UpcomingTwo)
        val upcoming = state as NowNextWidgetState.UpcomingTwo
        assertEquals(UpcomingReason.BREAK, upcoming.reason)
        assertEquals("02:00", upcoming.untilTime)
        assertEquals(2, upcoming.lessons.size)
        assertEquals(WidgetLesson("VI-B", "G.Science"), upcoming.lessons[0].lesson)
        assertEquals("02:01", upcoming.lessons[0].startTime)
        assertEquals(WidgetLesson("IX", "Physics"), upcoming.lessons[1].lesson)
        assertEquals("02:41", upcoming.lessons[1].startTime)
    }

    @Test
    fun upcomingTwo_beforeSchool_returnsFirstTwoLessonsOfDay() {
        // Sunday 09:30 -> P1 (10:26) and P3 (11:51)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 9, 30)
        val state = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is NowNextWidgetState.UpcomingTwo)
        val upcoming = state as NowNextWidgetState.UpcomingTwo
        assertEquals(UpcomingReason.BEFORE_SCHOOL, upcoming.reason)
        assertEquals("10:26", upcoming.untilTime)
        assertEquals(2, upcoming.lessons.size)
        assertEquals(WidgetLesson("IX-B", "Math"), upcoming.lessons[0].lesson)
        assertEquals(WidgetLesson("VI-A", "Math"), upcoming.lessons[1].lesson)
    }

    @Test
    fun upcomingTwo_whenOnlyOneLessonRemains_returnsSingleItemList() {
        // Sunday 12:45 (P4 Free) -> only P6 remains today
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 12, 45)
        val state = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is NowNextWidgetState.UpcomingTwo)
        val upcoming = state as NowNextWidgetState.UpcomingTwo
        assertEquals(UpcomingReason.FREE, upcoming.reason)
        assertEquals(1, upcoming.lessons.size)
        assertEquals(WidgetLesson("IX", "Physics"), upcoming.lessons[0].lesson)
    }

    @Test
    fun schoolOver_returnsNextSchoolDayFirstLessonInEnglishAndBengali() {
        // Thursday 16:30 -> wraps over Friday & Saturday to Sunday P1
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 17, 16, 30)

        val enState = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)
        assertTrue(enState is NowNextWidgetState.SchoolOver)
        val overEn = enState as NowNextWidgetState.SchoolOver
        assertEquals(2, overEn.nextDay)
        assertEquals(WidgetLesson("IX-B", "Math"), overEn.nextLesson)
        assertEquals("10:26", overEn.nextStartTime)

        val bnState = buildNowNextWidgetModel(sampleEntries, "A.D.N.", now, Language.BN)
        assertTrue(bnState is NowNextWidgetState.SchoolOver)
        val overBn = bnState as NowNextWidgetState.SchoolOver
        assertEquals(2, overBn.nextDay)
        assertEquals(WidgetLesson("৯ম-খ", "গণিত"), overBn.nextLesson)
        assertEquals("১০:২৬", overBn.nextStartTime)
    }

    @Test
    fun noClassToday_onWeekendAndFreeWeekday_pointsToNextSchoolDayFirstLesson() {
        val friday = dhakaCalendar(2026, Calendar.DECEMBER, 18, 10, 40)
        val fridayState = buildNowNextWidgetModel(sampleEntries, "A.D.N.", friday, Language.EN)
        assertTrue(fridayState is NowNextWidgetState.NoClassToday)
        val noClassFri = fridayState as NowNextWidgetState.NoClassToday
        assertEquals(Calendar.FRIDAY, noClassFri.dayOfWeek)
        assertEquals(2, noClassFri.nextDay) // Sunday
        assertEquals(WidgetLesson("IX-B", "Math"), noClassFri.nextLesson)
        assertEquals("10:26", noClassFri.nextStartTime)

        // S.B. only teaches on Monday -> on Sunday, next class is Monday P2
        val sunday = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 40)
        val sbSunday = buildNowNextWidgetModel(sampleEntries, "S.B.", sunday, Language.EN)
        assertTrue(sbSunday is NowNextWidgetState.NoClassToday)
        val noClassSb = sbSunday as NowNextWidgetState.NoClassToday
        assertEquals(3, noClassSb.nextDay) // Monday
        assertEquals(WidgetLesson("VII-A", "Eng-1"), noClassSb.nextLesson)
        assertEquals("11:11", noClassSb.nextStartTime)
    }

    @Test
    fun nextTwoLessonsToday_returnsEmptyOnWeekendOrAfterSchool() {
        val friday = dhakaCalendar(2026, Calendar.DECEMBER, 18, 10, 40)
        assertTrue(nextTwoLessonsToday(sampleEntries, "A.D.N.", friday, Language.EN).isEmpty())

        val afterSchool = dhakaCalendar(2026, Calendar.DECEMBER, 13, 16, 30)
        assertTrue(nextTwoLessonsToday(sampleEntries, "A.D.N.", afterSchool, Language.EN).isEmpty())
    }
}
