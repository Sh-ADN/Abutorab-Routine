package com.abutorab.routine

import com.abutorab.routine.widget.NowNextWidgetRenderer
import com.abutorab.routine.widget.NowNextWidgetState
import com.abutorab.routine.widget.NowWidgetPill
import com.abutorab.routine.widget.UpcomingReason
import com.abutorab.routine.widget.WidgetLesson
import com.abutorab.routine.widget.WidgetSlotLesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NowNextWidgetRendererTest {

    private fun slot(
        classCode: String,
        subject: String,
        periodNum: Int,
        start: String,
        end: String,
        isNow: Boolean
    ) = WidgetSlotLesson(
        lesson = WidgetLesson(classCode, subject),
        periodNum = periodNum,
        startTime = start,
        endTime = end,
        timeRange = "$start - $end",
        isNow = isNow
    )

    @Test
    fun activeNow_highlightsRow1AndShowsNextInRow2() {
        val en = appStrings(Language.EN)
        val data = NowNextWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = NowNextWidgetState.ActiveNow(
                current = slot("IX-B", "Math", 1, "10:26", "11:10", true),
                next = slot("VI-A", "Math", 3, "11:51", "12:30", false)
            ),
            dayLabel = "Sunday",
            dateLabel = "13 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = true
        )

        assertEquals("A.D.N.", data.teacherLabel)
        assertEquals("Sunday, 13 Dec", data.dayDateLabel)
        assertEquals(en.widgetOutdated, data.outdatedText)
        assertFalse(data.isBreakBackground)
        assertNull(data.centerMessage)

        val row1 = data.row1!!
        assertTrue(row1.isHighlighted)
        assertEquals("10:26", row1.startTime)
        assertEquals("11:10", row1.endTime)
        assertEquals("IX-B", row1.classCode)
        assertEquals("Math", row1.subject)
        assertEquals(NowWidgetPill.NOW, row1.pill)

        val row2 = data.row2!!
        assertFalse(row2.isHighlighted)
        assertEquals("11:51", row2.startTime)
        assertEquals("12:30", row2.endTime)
        assertEquals("VI-A", row2.classCode)
        assertEquals("Math", row2.subject)
        assertEquals(NowWidgetPill.NEXT, row2.pill)
    }

    @Test
    fun breakWithUpcomingTwo_usesBreakBackgroundAndShowsTwoLessons() {
        val bn = appStrings(Language.BN)
        val data = NowNextWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = NowNextWidgetState.UpcomingTwo(
                reason = UpcomingReason.BREAK,
                untilTime = "০২:০০",
                lessons = listOf(
                    slot("৬ষ্ঠ-খ", "সাধারণ বিজ্ঞান", 5, "০২:০১", "০২:৪০", false),
                    slot("৯ম", "পদার্থবিজ্ঞান", 6, "০২:৪১", "০৩:২০", false)
                )
            ),
            dayLabel = "সোমবার",
            dateLabel = "১৪ ডিসে",
            language = Language.BN,
            strings = bn,
            isOutdated = false
        )

        assertTrue(data.isBreakBackground)
        assertFalse(data.row1!!.isHighlighted)
        assertEquals("৬ষ্ঠ-খ", data.row1!!.classCode)
        assertEquals(NowWidgetPill.BREAK, data.row1!!.pill)
        assertEquals("৯ম", data.row2!!.classCode)
        assertEquals(NowWidgetPill.NEXT, data.row2!!.pill)
    }

    @Test
    fun schoolOverAndNoClassToday_showNextSchoolDayFirstLesson() {
        val en = appStrings(Language.EN)
        val over = NowNextWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = NowNextWidgetState.SchoolOver(
                nextDay = 2,
                nextLesson = WidgetLesson("IX-B", "Math"),
                nextStartTime = "10:26",
                nextTimeRange = "10:26 - 11:10"
            ),
            dayLabel = "Thursday",
            dateLabel = "17 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = false
        )

        assertEquals(en.widgetSchoolIsOver, over.row1!!.message)
        assertEquals(NowWidgetPill.DONE, over.row1!!.pill)
        assertEquals("10:26", over.row2!!.startTime)
        assertEquals("11:10", over.row2!!.endTime)
        assertEquals("Sun · IX-B", over.row2!!.classCode)
        assertEquals("Math", over.row2!!.subject)

        val friday = NowNextWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            state = NowNextWidgetState.NoClassToday(
                dayOfWeek = Calendar.FRIDAY,
                nextDay = 2,
                nextLesson = WidgetLesson("IX-B", "Math"),
                nextStartTime = "10:26",
                nextTimeRange = "10:26 - 11:10"
            ),
            dayLabel = "Friday",
            dateLabel = "18 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = false
        )

        assertEquals(en.widgetNoClassesToday, friday.row1!!.message)
        assertEquals(NowWidgetPill.NO_CLASS, friday.row1!!.pill)
        assertEquals("Sun · IX-B", friday.row2!!.classCode)
    }

    @Test
    fun noTeacherAndNoData_showCenterPrompt() {
        val en = appStrings(Language.EN)
        val noTeacher = NowNextWidgetRenderer.buildViewData(
            teacher = null,
            hasSavedData = true,
            state = null,
            dayLabel = "Sunday",
            dateLabel = "13 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = true
        )
        assertEquals(en.widgetConfigurePrompt, noTeacher.centerMessage)
        assertNull(noTeacher.row1)
        assertNull(noTeacher.outdatedText)

        val noData = NowNextWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = false,
            state = null,
            dayLabel = "Sunday",
            dateLabel = "13 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = true
        )
        assertEquals(en.widgetNoSavedDataTitle, noData.centerMessage)
        assertNull(noData.row1)
        assertNull(noData.outdatedText)
    }
}
