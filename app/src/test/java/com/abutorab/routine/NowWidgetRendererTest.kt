package com.abutorab.routine

import com.abutorab.routine.widget.NowWidgetPill
import com.abutorab.routine.widget.NowWidgetRenderer
import com.abutorab.routine.widget.WidgetLesson
import com.abutorab.routine.widget.WidgetState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NowWidgetRendererTest {

    @Test
    fun isRoutineOutdated_triggersOnlyStrictlyAfterThreeDays() {
        val now = 10L * 24L * 60L * 60L * 1000L
        assertFalse(NowWidgetRenderer.isRoutineOutdated(0L, now))
        assertFalse(NowWidgetRenderer.isRoutineOutdated(now - NowWidgetRenderer.OUTDATED_THRESHOLD_MILLIS, now))
        assertTrue(NowWidgetRenderer.isRoutineOutdated(now - NowWidgetRenderer.OUTDATED_THRESHOLD_MILLIS - 1L, now))
    }

    @Test
    fun buildViewData_noTeacher_promptsToChooseTeacherAndHidesOutdated() {
        val data = NowWidgetRenderer.buildViewData(
            teacher = null,
            hasSavedData = true,
            state = null,
            language = Language.EN,
            strings = appStrings(Language.EN),
            isOutdated = true
        )

        assertEquals("", data.teacherLabel)
        assertEquals(NowWidgetPill.NONE, data.pill)
        assertEquals("Tap to choose a teacher", data.message)
        assertNull(data.outdatedText)
    }

    @Test
    fun buildViewData_noSavedData_showsOpenAppPrompt() {
        val dataEn = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = false,
            state = null,
            language = Language.EN,
            strings = appStrings(Language.EN),
            isOutdated = true
        )
        assertEquals("A.D.N.", dataEn.teacherLabel)
        assertEquals(NowWidgetPill.NO_CLASS, dataEn.pill)
        assertEquals("Open the app once to load the routine", dataEn.message)
        assertNull(dataEn.outdatedText)

        val dataBn = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = false,
            state = null,
            language = Language.BN,
            strings = appStrings(Language.BN),
            isOutdated = false
        )
        assertEquals("রুটিন লোড করতে একবার অ্যাপটি খুলুন", dataBn.message)
    }

    @Test
    fun buildViewData_nowNextFreeBreakDoneNoClass_mapPillsColorsAndTexts() {
        val en = appStrings(Language.EN)
        val bn = appStrings(Language.BN)

        val now = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = WidgetState.Now(WidgetLesson("IX-B", "Math"), "11:10", "10:26 - 11:10"),
            language = Language.EN,
            strings = en,
            isOutdated = true
        )
        assertEquals(NowWidgetPill.NOW, now.pill)
        assertEquals(en.widgetStateNow, now.pillText)
        assertTrue(now.usePrimaryTitle)
        assertTrue(now.usePrimaryTime)
        assertFalse(now.isBreakBackground)
        assertEquals("IX-B", now.title)
        assertEquals("Math", now.subtitle)
        assertEquals("10:26 - 11:10", now.timeText)
        assertEquals(en.widgetOutdated, now.outdatedText)

        val next = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = WidgetState.Next(WidgetLesson("VI-A", "Math"), "11:51", "11:51 - 12:30"),
            language = Language.EN,
            strings = en,
            isOutdated = false
        )
        assertEquals(NowWidgetPill.NEXT, next.pill)
        assertFalse(next.usePrimaryTitle)
        assertFalse(next.usePrimaryTime)
        assertNull(next.outdatedText)

        val free = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = WidgetState.Free("11:51", WidgetLesson("VI-A", "Math"), "11:51 - 12:30"),
            language = Language.EN,
            strings = en,
            isOutdated = false
        )
        assertEquals(NowWidgetPill.FREE, free.pill)
        assertEquals("VI-A", free.title)
        assertEquals("Next: Math", free.subtitle)
        assertEquals("Until 11:51", free.timeText)

        val brk = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = WidgetState.Break("02:00", "01:11 - 02:00"),
            language = Language.BN,
            strings = bn,
            isOutdated = false
        )
        assertEquals(NowWidgetPill.BREAK, brk.pill)
        assertTrue(brk.isBreakBackground)
        assertEquals(bn.tableBreakHeader, brk.title)
        assertEquals("01:11 - 02:00", brk.subtitle)
        assertEquals(bn.widgetUntil("02:00"), brk.timeText)

        val done = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = WidgetState.SchoolOver(2, WidgetLesson("IX-B", "Math"), "10:26", "10:26 - 11:10"),
            language = Language.EN,
            strings = en,
            isOutdated = false
        )
        assertEquals(NowWidgetPill.DONE, done.pill)
        assertEquals("Sun · IX-B", done.title)
        assertEquals("Math", done.subtitle)
        assertEquals("10:26 - 11:10", done.timeText)

        val doneEmpty = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = WidgetState.SchoolOver(null, null, null, null),
            language = Language.EN,
            strings = en,
            isOutdated = false
        )
        assertEquals(NowWidgetPill.DONE, doneEmpty.pill)
        assertEquals(en.widgetNoUpcomingClass, doneEmpty.message)

        val noClassFri = NowWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = WidgetState.NoClassToday(Calendar.FRIDAY),
            language = Language.BN,
            strings = bn,
            isOutdated = false
        )
        assertEquals(NowWidgetPill.NO_CLASS, noClassFri.pill)
        assertEquals(bn.widgetNoClassesToday, noClassFri.message)
        assertEquals("শুক্রবার", noClassFri.subtitle)
    }
}
