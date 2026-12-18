package com.abutorab.routine

import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.SearchMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ShareRoutineModelTest {

    private fun fixedCalendar(): Calendar = Calendar.getInstance(SchoolClock.DHAKA_TIME_ZONE).apply {
        set(Calendar.YEAR, 2026)
        set(Calendar.MONTH, Calendar.DECEMBER)
        set(Calendar.DAY_OF_MONTH, 18)
        set(Calendar.HOUR_OF_DAY, 10)
        set(Calendar.MINUTE, 30)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun teacherViewRowMapsClassesSubjectsBreakAndEmptyCells() {
        val entries = listOf(
            RoutineEntry(day = 2, className = "X-A", period = 1, subject = "Physics", teacher = "A.D.N."),
            RoutineEntry(day = 2, className = "IX-B", period = 5, subject = "Math", teacher = "A.D.N."),
            RoutineEntry(day = 3, className = "VIII-A", period = 2, subject = "ICT", teacher = "A.D.N.")
        )

        val model = buildShareModel(
            entries = entries,
            mode = SearchMode.BY_TEACHER,
            query = "A.D.N.",
            language = Language.EN,
            calendar = fixedCalendar()
        )

        assertEquals("Abutorab M.L. High School", model.schoolName)
        assertEquals("Mirsarai, Chattogram", model.schoolLocation)
        assertEquals("A.D.N.'s Class Routine", model.title)
        assertEquals("Day", model.dayHeader)
        assertEquals("Break", model.breakLabel)
        assertEquals("Abutorab Routine · 18 Dec 2026", model.footerText)

        // 8 columns: 1..4, Break (-1), 5..7
        assertEquals(8, model.columns.size)
        assertTrue(model.columns[4].isBreak)
        assertEquals("Break", model.columns[4].title)
        assertEquals("1st Period", model.columns[0].title)
        assertEquals("10:26-11:10", model.columns[0].timeRange)

        // Sunday row
        val sunday = model.rows[0]
        assertEquals("Sunday", sunday.dayLabel)
        assertEquals(
            ShareCellContent.Teacher(listOf(TeacherCellItem(className = "X-A", subject = "Physics"))),
            sunday.cells[0]
        )
        assertEquals(ShareCellContent.Empty, sunday.cells[1])
        assertEquals(ShareCellContent.Break, sunday.cells[4])
        assertEquals(
            ShareCellContent.Teacher(listOf(TeacherCellItem(className = "IX-B", subject = "Math"))),
            sunday.cells[5]
        )
    }

    @Test
    fun classViewMergesTeachersWithSlashAndAppliesBaseClassLessons() {
        val entries = listOf(
            RoutineEntry(day = 4, className = "X", period = 3, subject = "Eng-1", teacher = "S.B."),
            RoutineEntry(day = 4, className = "X-A", period = 3, subject = "Eng-1", teacher = "M.C."),
            RoutineEntry(day = 4, className = "X-B", period = 3, subject = "Eng-1", teacher = "R.K.")
        )

        val model = buildShareModel(
            entries = entries,
            mode = SearchMode.BY_CLASS,
            query = "X-A",
            language = Language.EN,
            calendar = fixedCalendar()
        )

        assertEquals("Class X-A's Schedule", model.title)
        val tuesday = model.rows.first { it.dayNum == 4 }
        assertEquals("Tuesday", tuesday.dayLabel)
        assertEquals(
            ShareCellContent.Class(listOf(ClassCellItem(subject = "Eng-1", teachers = "S.B./M.C."))),
            tuesday.cells[2]
        )
        assertEquals(ShareCellContent.Break, tuesday.cells[4])
    }

    @Test
    fun bengaliModeTranslatesHeadersDaysSubjectsClassesAndDigits() {
        val entries = listOf(
            RoutineEntry(day = 2, className = "X-A", period = 1, subject = "Physics", teacher = "A.D.N.")
        )

        val model = buildShareModel(
            entries = entries,
            mode = SearchMode.BY_TEACHER,
            query = "A.D.N.",
            language = Language.BN,
            calendar = fixedCalendar()
        )

        assertEquals("আবুতোরাব বহুমুখী উচ্চ বিদ্যালয়", model.schoolName)
        assertEquals("মিরসরাই, চট্টগ্রাম", model.schoolLocation)
        assertEquals("A.D.N.-এর ক্লাস রুটিন", model.title)
        assertEquals("দিন", model.dayHeader)
        assertEquals("বিরতি", model.breakLabel)
        assertEquals("১ম পিরিয়ড", model.columns[0].title)
        assertEquals("১০:২৬-১১:১০", model.columns[0].timeRange)
        assertTrue(model.columns[4].isBreak)
        assertEquals("বিরতি", model.columns[4].title)

        val sunday = model.rows[0]
        assertEquals("রবিবার", sunday.dayLabel)
        assertEquals(
            ShareCellContent.Teacher(listOf(TeacherCellItem(className = "১০ম-ক", subject = "পদার্থবিজ্ঞান"))),
            sunday.cells[0]
        )
        assertEquals(ShareCellContent.Break, sunday.cells[4])
        assertTrue(model.footerText.contains("১৮ ডিসে ২০২৬"))
        assertFalse(model.footerText.any { it in '0'..'9' })
    }

    @Test
    fun buildShareFileNameSanitizesUnsafeCharactersAndFormatsDhakaDate() {
        val fileName = buildShareFileName("A.D.N. / X-A?", fixedCalendar())
        assertEquals("Routine_A.D.N._X-A_2026-12-18.png", fileName)
        assertEquals("Routine", sanitizeShareName("///"))
    }
}
