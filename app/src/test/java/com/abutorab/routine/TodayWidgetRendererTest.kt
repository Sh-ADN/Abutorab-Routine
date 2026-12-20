package com.abutorab.routine

import com.abutorab.routine.widget.TodayWidgetModel
import com.abutorab.routine.widget.TodayWidgetRenderer
import com.abutorab.routine.widget.TodayWidgetRow
import com.abutorab.routine.widget.WidgetLesson
import com.abutorab.routine.widget.visibleTodayRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar

class TodayWidgetRendererTest {

    private val allEightRows = listOf("P1", "P2", "P3", "P4", "BRK", "P5", "P6", "P7")

    @Test
    fun visibleTodayRows_everythingFits_returnsAllRows() {
        assertEquals(allEightRows, visibleTodayRows(allEightRows, currentIndex = 3, capacity = 8))
        assertEquals(allEightRows, visibleTodayRows(allEightRows, currentIndex = 0, capacity = 12))
    }

    @Test
    fun visibleTodayRows_currentAtStart_startsAtZero() {
        val result = visibleTodayRows(allEightRows, currentIndex = 0, capacity = 4)
        assertEquals(listOf("P1", "P2", "P3", "P4"), result)
    }

    @Test
    fun visibleTodayRows_currentInMiddle_startsOneRowBeforeCurrent() {
        val result = visibleTodayRows(allEightRows, currentIndex = 3, capacity = 4)
        assertEquals(listOf("P3", "P4", "BRK", "P5"), result)
    }

    @Test
    fun visibleTodayRows_currentAtEnd_clampsToFullWindowAtEnd() {
        val result = visibleTodayRows(allEightRows, currentIndex = 7, capacity = 4)
        assertEquals(listOf("BRK", "P5", "P6", "P7"), result)

        val nearEnd = visibleTodayRows(allEightRows, currentIndex = 6, capacity = 4)
        assertEquals(listOf("BRK", "P5", "P6", "P7"), nearEnd)
    }

    @Test
    fun visibleTodayRows_capacityOne_alwaysShowsCurrentRow() {
        assertEquals(listOf("P1"), visibleTodayRows(allEightRows, currentIndex = 0, capacity = 1))
        assertEquals(listOf("P4"), visibleTodayRows(allEightRows, currentIndex = 3, capacity = 1))
        assertEquals(listOf("P7"), visibleTodayRows(allEightRows, currentIndex = 7, capacity = 1))
        assertEquals(listOf("P1"), visibleTodayRows(allEightRows, currentIndex = -1, capacity = 1))
    }

    @Test
    fun visibleTodayRows_edgeCases() {
        assertEquals(emptyList<String>(), visibleTodayRows(emptyList<String>(), currentIndex = 0, capacity = 4))
        assertEquals(emptyList<String>(), visibleTodayRows(allEightRows, currentIndex = 2, capacity = 0))
        assertEquals(
            listOf("P1", "P2", "P3"),
            visibleTodayRows(allEightRows, currentIndex = -1, capacity = 3)
        )
    }

    @Test
    fun computeRowCapacity_usesHeader50AndRow33WithFallback() {
        assertEquals(6, TodayWidgetRenderer.computeRowCapacity(0))
        assertEquals(6, TodayWidgetRenderer.computeRowCapacity(250))
        assertEquals(8, TodayWidgetRenderer.computeRowCapacity(314))
        assertEquals(1, TodayWidgetRenderer.computeRowCapacity(50))
        assertEquals(1, TodayWidgetRenderer.computeRowCapacity(10))
    }

    @Test
    fun buildViewData_handlesPromptsWeekendAndActiveWindow() {
        val en = appStrings(Language.EN)

        val noTeacher = TodayWidgetRenderer.buildViewData(
            teacher = null,
            hasSavedData = true,
            model = null,
            capacity = 6,
            dayLabel = "Sunday",
            dateLabel = "13 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = true
        )
        assertEquals(en.widgetConfigurePrompt, noTeacher.centerMessage)
        assertNull(noTeacher.classesChipText)
        assertNull(noTeacher.outdatedText)
        assertEquals(emptyList<TodayWidgetRow>(), noTeacher.visibleRows)

        val noData = TodayWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = false,
            model = null,
            capacity = 6,
            dayLabel = "Sunday",
            dateLabel = "13 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = true
        )
        assertEquals(en.widgetNoSavedDataTitle, noData.centerMessage)
        assertNull(noData.classesChipText)
        assertNull(noData.outdatedText)

        val weekend = TodayWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            model = TodayWidgetModel(
                dayOfWeek = Calendar.FRIDAY,
                schoolDay = null,
                isWeekend = true,
                hasAnyLesson = false,
                rows = emptyList(),
                nextSchoolDay = 2,
                nextSchoolLesson = WidgetLesson("IX-B", "Math"),
                nextSchoolStartTime = "10:26"
            ),
            capacity = 6,
            dayLabel = "Friday",
            dateLabel = "18 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = false
        )
        assertEquals(en.widgetNoClassesToday, weekend.centerMessage)
        assertNull(weekend.classesChipText)
        assertEquals("Sun · IX-B Math · 10:26", weekend.subMessage)

        val sampleRows = (1..8).map { index ->
            val isBreak = index == 5
            TodayWidgetRow(
                periodNum = if (isBreak) -1 else if (index < 5) index else index - 1,
                periodLabel = if (isBreak) "Break" else "P$index",
                startTime = "10:0$index",
                endTime = "10:4$index",
                timeRange = "10:0$index - 10:4$index",
                slotType = if (isBreak) TimelineSlotType.BREAK else TimelineSlotType.LESSON,
                classCode = if (isBreak) null else "IX-$index",
                subject = if (isBreak) null else "Math",
                isNow = index == 4,
                isDone = index < 4,
                isNext = index == 5
            )
        }
        val active = TodayWidgetRenderer.buildViewData(
            teacher = "A.D.N.",
            hasSavedData = true,
            model = TodayWidgetModel(
                dayOfWeek = Calendar.SUNDAY,
                schoolDay = 2,
                isWeekend = false,
                hasAnyLesson = true,
                rows = sampleRows
            ),
            capacity = 4,
            dayLabel = "Sunday",
            dateLabel = "13 Dec",
            language = Language.EN,
            strings = en,
            isOutdated = true
        )
        assertNull(active.centerMessage)
        assertEquals(en.widgetOutdated, active.outdatedText)
        assertEquals("Sunday · 13 Dec", active.dayDateLabel)
        assertEquals("7 classes", active.classesChipText)
        assertEquals(listOf("P3", "P4", "Break", "P6"), active.visibleRows.map { it.periodLabel })

        val bn = appStrings(Language.BN)
        assertEquals("৫টি ক্লাস", bn.widgetTodayClassesChip(5))
        assertEquals("খালি পিরিয়ড", bn.widgetTodayFreePeriod)
        assertEquals("চলছে · ০৩:২০", bn.widgetTodayNowUntil("০৩:২০"))
        assertEquals("5 classes", en.widgetTodayClassesChip(5))
        assertEquals("1 class", en.widgetTodayClassesChip(1))
        assertEquals("Free period", en.widgetTodayFreePeriod)
        assertEquals("now · 03:20", en.widgetTodayNowUntil("03:20"))
    }
}
