package com.abutorab.routine

import android.content.SharedPreferences
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.widget.WidgetLesson
import com.abutorab.routine.widget.WidgetPrefs
import com.abutorab.routine.widget.WidgetState
import com.abutorab.routine.widget.WidgetUpdater
import com.abutorab.routine.widget.buildWidgetModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class WidgetModelTest {

    // Teacher A.D.N.:
    // Sun (2): P1 IX-B Math, P3 VI-A Math, P6 IX Physics (Free P2, P4, P5, P7)
    // Mon (3): P1 IX-B Math, P3 VI-A Math, P5 VI-B G.Science, P6 IX Physics
    // Thu (6): P1 IX-B Math, P4 X Geography, P5 VI-B G.Science
    // Wed (5): P2 VIII-A Math (starts at P2, P1 is free)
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
        // Another teacher only on Monday so Tuesday is NoClassToday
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

    // Dec 2026:
    // Dec 13 = Sunday (day 2)
    // Dec 14 = Monday (day 3)
    // Dec 15 = Tuesday (day 4)
    // Dec 16 = Wednesday (day 5)
    // Dec 17 = Thursday (day 6)
    // Dec 18 = Friday
    // Dec 19 = Saturday

    @Test
    fun nowState_duringActiveLesson_returnsLessonAndEndTime() {
        // Sunday 10:40 (inside P1 10:26-11:10)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 40)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is WidgetState.Now)
        val nowState = state as WidgetState.Now
        assertEquals(WidgetLesson("IX-B", "Math"), nowState.lesson)
        assertEquals("11:10", nowState.endTime)
        assertEquals("10:26 - 11:10", nowState.timeRange)
    }

    @Test
    fun nowState_bengaliFormatsClassSubjectAndDigits() {
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 40)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.BN) as WidgetState.Now

        assertEquals(WidgetLesson("৯ম-খ", "গণিত"), state.lesson)
        assertEquals("১১:১০", state.endTime)
        assertEquals("১০:২৬ - ১১:১০", state.timeRange)
    }

    @Test
    fun nextState_beforeSchool_returnsFirstLessonTodayAndStartTime() {
        // Wednesday 09:00 AM (P1 is free, P2 11:11-11:50 is VIII-A Math)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 16, 9, 0)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is WidgetState.Next)
        val nextState = state as WidgetState.Next
        assertEquals(WidgetLesson("VIII-A", "Math"), nextState.lesson)
        assertEquals("11:11", nextState.startTime)
        assertEquals("11:11 - 11:50", nextState.timeRange)
    }

    @Test
    fun nextState_atExactGapBetweenP2AndP3_returnsNextLesson() {
        // Sunday 11:50 (gap before P3 11:51-12:30 VI-A Math)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 11, 50)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is WidgetState.Next)
        val nextState = state as WidgetState.Next
        assertEquals(WidgetLesson("VI-A", "Math"), nextState.lesson)
        assertEquals("11:51", nextState.startTime)
    }

    @Test
    fun freeState_duringFreePeriodWithLaterLesson_returnsUntilNextLesson() {
        // Sunday 11:25 (inside P2 11:11-11:50 which is free; next lesson is P3 at 11:51)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 11, 25)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is WidgetState.Free)
        val freeState = state as WidgetState.Free
        assertEquals("11:51", freeState.untilTime)
        assertEquals(WidgetLesson("VI-A", "Math"), freeState.nextLesson)
        assertEquals("11:51 - 12:30", freeState.timeRange)
    }

    @Test
    fun freeState_skipsConsecutiveFreeAndBreakToRealNextLesson() {
        // Sunday 12:45 (P4 12:31-01:10 is free, Break 01:11-02:00, P5 is free, next lesson is P6 at 02:41)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 12, 45)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is WidgetState.Free)
        val freeState = state as WidgetState.Free
        assertEquals("02:41", freeState.untilTime)
        assertEquals(WidgetLesson("IX", "Physics"), freeState.nextLesson)
    }

    @Test
    fun breakState_duringTiffinBreak_returnsUntil0200() {
        // Sunday 13:25 (01:25 PM, inside Break 01:11-02:00)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 13, 25)
        val stateEn = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)
        assertTrue(stateEn is WidgetState.Break)
        assertEquals("02:00", (stateEn as WidgetState.Break).untilTime)
        assertEquals("01:11 - 02:00", stateEn.timeRange)

        val stateBn = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.BN)
        assertTrue(stateBn is WidgetState.Break)
        assertEquals("০২:০০", (stateBn as WidgetState.Break).untilTime)
    }

    @Test
    fun schoolOverState_afterLastPeriod_wrapsToNextSchoolDayFirstLesson() {
        // Thursday 16:30 -> wraps over Friday & Saturday to Sunday's first lesson (P1 IX-B Math)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 17, 16, 30)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is WidgetState.SchoolOver)
        val over = state as WidgetState.SchoolOver
        assertEquals(2, over.nextDay) // Sunday
        assertEquals(WidgetLesson("IX-B", "Math"), over.nextLesson)
        assertEquals("10:26", over.nextStartTime)
        assertEquals("10:26 - 11:10", over.nextTimeRange)
    }

    @Test
    fun schoolOverState_inFreePeriodWithNoMoreLessonsToday_returnsSchoolOverWithNextDay() {
        // Sunday 15:30 (P7 03:21-04:00 is free and A.D.N. had their last lesson in P6 -> SchoolOver -> Monday P1)
        val now = dhakaCalendar(2026, Calendar.DECEMBER, 13, 15, 30)
        val state = buildWidgetModel(sampleEntries, "A.D.N.", now, Language.EN)

        assertTrue(state is WidgetState.SchoolOver)
        val over = state as WidgetState.SchoolOver
        assertEquals(3, over.nextDay) // Monday
        assertEquals(WidgetLesson("IX-B", "Math"), over.nextLesson)
    }

    @Test
    fun noClassToday_onFridayAndSaturdayAndEmptyWeekday() {
        val friday = dhakaCalendar(2026, Calendar.DECEMBER, 18, 10, 40)
        val fridayState = buildWidgetModel(sampleEntries, "A.D.N.", friday, Language.EN)
        assertTrue(fridayState is WidgetState.NoClassToday)
        assertEquals(Calendar.FRIDAY, (fridayState as WidgetState.NoClassToday).dayOfWeek)

        val saturday = dhakaCalendar(2026, Calendar.DECEMBER, 19, 10, 40)
        val saturdayState = buildWidgetModel(sampleEntries, "A.D.N.", saturday, Language.EN)
        assertTrue(saturdayState is WidgetState.NoClassToday)
        assertEquals(Calendar.SATURDAY, (saturdayState as WidgetState.NoClassToday).dayOfWeek)

        // Tuesday (Dec 15): S.B. only teaches on Monday
        val tuesday = dhakaCalendar(2026, Calendar.DECEMBER, 15, 11, 0)
        val tuesdayState = buildWidgetModel(sampleEntries, "S.B.", tuesday, Language.EN)
        assertTrue(tuesdayState is WidgetState.NoClassToday)
        assertEquals(Calendar.TUESDAY, (tuesdayState as WidgetState.NoClassToday).dayOfWeek)
    }

    @Test
    fun nextPeriodBoundaryMillis_followsDhakaPeriodBoundaries() {
        // Sunday 10:15 -> 10:26 same day
        val beforeP1 = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 15)
        val expectedP1Start = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 26).timeInMillis
        assertEquals(expectedP1Start, WidgetUpdater.nextPeriodBoundaryMillis(beforeP1))

        // Sunday 10:40 -> 11:10 same day
        val inP1 = dhakaCalendar(2026, Calendar.DECEMBER, 13, 10, 40)
        val expectedP1End = dhakaCalendar(2026, Calendar.DECEMBER, 13, 11, 10).timeInMillis
        assertEquals(expectedP1End, WidgetUpdater.nextPeriodBoundaryMillis(inP1))

        // Sunday 16:00 -> Monday 00:00
        val afterSchool = dhakaCalendar(2026, Calendar.DECEMBER, 13, 16, 0)
        val expectedMidnight = dhakaCalendar(2026, Calendar.DECEMBER, 14, 0, 0).timeInMillis
        assertEquals(expectedMidnight, WidgetUpdater.nextPeriodBoundaryMillis(afterSchool))

        // Friday 11:00 -> Saturday 00:00
        val friday = dhakaCalendar(2026, Calendar.DECEMBER, 18, 11, 0)
        val expectedSaturdayMidnight = dhakaCalendar(2026, Calendar.DECEMBER, 19, 0, 0).timeInMillis
        assertEquals(expectedSaturdayMidnight, WidgetUpdater.nextPeriodBoundaryMillis(friday))
    }

    @Test
    fun widgetPrefs_storesPerWidgetTeacherAndDeletesCleanly() {
        val prefs = InMemoryPrefs()
        assertNull(WidgetPrefs.getTeacher(prefs, 101))

        WidgetPrefs.setTeacher(prefs, 101, "A.D.N.")
        WidgetPrefs.setTeacher(prefs, 102, "S.B.")
        assertEquals("A.D.N.", WidgetPrefs.getTeacher(prefs, 101))
        assertEquals("S.B.", WidgetPrefs.getTeacher(prefs, 102))

        WidgetPrefs.removeTeachers(prefs, intArrayOf(101))
        assertNull(WidgetPrefs.getTeacher(prefs, 101))
        assertEquals("S.B.", WidgetPrefs.getTeacher(prefs, 102))
    }

    private class InMemoryPrefs : SharedPreferences {
        private val map = linkedMapOf<String, Any?>()
        override fun getAll(): MutableMap<String, *> = map.toMutableMap()
        override fun getString(key: String?, defValue: String?): String? = (map[key] as? String) ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = (map[key] as? Int) ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = (map[key] as? Float) ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
        override fun contains(key: String?): Boolean = map.containsKey(key)
        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val updates = linkedMapOf<String, Any?>()
            private val removes = linkedSetOf<String>()
            private var clear = false
            override fun putString(key: String?, value: String?) = apply { if (key != null) updates[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply { if (key != null) updates[key] = values }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) updates[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) updates[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) updates[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) updates[key] = value }
            override fun remove(key: String?) = apply { if (key != null) removes.add(key) }
            override fun clear() = apply { clear = true }
            override fun commit(): Boolean { apply(); return true }
            override fun apply() {
                if (clear) map.clear()
                removes.forEach { map.remove(it) }
                updates.forEach { (k, v) -> if (v == null) map.remove(k) else map.put(k, v) }
            }
        }
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }
}
