package com.abutorab.routine

import com.abutorab.routine.data.RoutineEntry
import org.junit.Assert.assertEquals
import org.junit.Test

class TeacherStatisticsTest {

    // 22-lesson baseline for teacher A.D.N. (Sun=2..Thu=6):
    // Sun 3 (p1, p3, p6), Mon 4 (p1, p3, p5, p6), Tue 5 (p1, p3, p4, p6, p7),
    // Wed 5 (p1, p3, p4, p5, p7), Thu 5 (p1, p3, p4, p5, p7)
    private val adnBaselineEntries = listOf(
        // IX-B Math, period 1 on all 5 days (5 x 45m = 225m)
        RoutineEntry(day = 2, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 4, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "IX-B", period = 1, subject = "Math", teacher = "A.D.N."),
        // VI-A Math, period 3 on all 5 days (5 x 40m = 200m)
        RoutineEntry(day = 2, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 4, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "VI-A", period = 3, subject = "Math", teacher = "A.D.N."),
        // X Geography, period 4 on Tue-Thu (3 x 40m = 120m)
        RoutineEntry(day = 4, className = "X", period = 4, subject = "Geography", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "X", period = 4, subject = "Geography", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "X", period = 4, subject = "Geography", teacher = "A.D.N."),
        // IX Physics, period 6 on Sun-Tue (3 x 40m = 120m)
        RoutineEntry(day = 2, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 3, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 4, className = "IX", period = 6, subject = "Physics", teacher = "A.D.N."),
        // X Physics, period 7 on Tue-Thu (3 x 40m = 120m)
        RoutineEntry(day = 4, className = "X", period = 7, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "X", period = 7, subject = "Physics", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "X", period = 7, subject = "Physics", teacher = "A.D.N."),
        // VI-B G.Science, period 5 on Mon, Wed, Thu (3 x 40m = 120m)
        RoutineEntry(day = 3, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N."),
        RoutineEntry(day = 5, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N."),
        RoutineEntry(day = 6, className = "VI-B", period = 5, subject = "G.Science", teacher = "A.D.N.")
    )

    @Test
    fun adnBaselineComputesAllSevenStatisticsAccurately() {
        val stats = computeTeacherStats(adnBaselineEntries)

        assertEquals(22, stats.totalClasses)
        assertEquals(15, stats.teachingHours)
        assertEquals(5, stats.teachingMinutes)
        assertEquals("15h 5m", appStrings(Language.EN).teachingHoursValue(stats.teachingHours, stats.teachingMinutes))
        assertEquals(6, stats.subjectClassCombos)
        assertEquals(3, stats.uniqueClasses)
        assertEquals("4.4", stats.averageClassesFormatted)

        assertEquals(listOf(2), stats.leastBusyDays.map { it.day })
        assertEquals(3, stats.leastBusyDays.first().classCount)
        assertEquals("Sunday (3 classes)", formatWeekdaySummary(stats.leastBusyDays, Language.EN))
        assertEquals("রবিবার (৩টি ক্লাস)", formatWeekdaySummary(stats.leastBusyDays, Language.BN))

        assertEquals(listOf(4, 5, 6), stats.busiestDays.map { it.day })
        assertEquals(5, stats.busiestDays.first().classCount)
        assertEquals(
            "Tuesday · Wednesday · Thursday (5 classes)",
            formatWeekdaySummary(stats.busiestDays, Language.EN)
        )
        assertEquals(
            "মঙ্গলবার · বুধবার · বৃহস্পতিবার (৫টি ক্লাস)",
            formatWeekdaySummary(stats.busiestDays, Language.BN)
        )
    }

    @Test
    fun combinedSubjectSplitsIntoTwoSubjectClassCombinationsAndDeduplicates() {
        val entries = listOf(
            RoutineEntry(day = 2, className = "VIII-A", period = 2, subject = "Ben-1 & 2", teacher = "T1"),
            RoutineEntry(day = 3, className = "VIII-A", period = 2, subject = "Ben-1", teacher = "T1"),
            RoutineEntry(day = 4, className = "VIII-B", period = 2, subject = "Ben-1 & 2", teacher = "T1")
        )

        val stats = computeTeacherStats(entries)

        assertEquals(3, stats.totalClasses)
        assertEquals(2, stats.teachingHours)
        assertEquals(0, stats.teachingMinutes)
        // Ben-1-VIII-A, Ben-2-VIII-A, Ben-1-VIII-B, Ben-2-VIII-B
        assertEquals(4, stats.subjectClassCombos)
        assertEquals(1, stats.uniqueClasses)
        assertEquals("0.6", stats.averageClassesFormatted)
    }

    @Test
    fun tiedLeastBusyDaysIncludeEveryTiedDay() {
        val entries = listOf(
            RoutineEntry(day = 2, className = "VI-A", period = 1, subject = "Math", teacher = "T2"),
            RoutineEntry(day = 3, className = "VI-A", period = 2, subject = "Math", teacher = "T2"),
            RoutineEntry(day = 3, className = "VII-A", period = 3, subject = "Math", teacher = "T2"),
            RoutineEntry(day = 4, className = "VI-A", period = 2, subject = "Math", teacher = "T2"),
            RoutineEntry(day = 4, className = "VII-A", period = 3, subject = "Math", teacher = "T2"),
            RoutineEntry(day = 5, className = "VI-A", period = 2, subject = "Math", teacher = "T2"),
            RoutineEntry(day = 5, className = "VII-A", period = 3, subject = "Math", teacher = "T2"),
            RoutineEntry(day = 6, className = "VI-A", period = 4, subject = "Math", teacher = "T2")
        )

        val stats = computeTeacherStats(entries)

        assertEquals(listOf(2, 6), stats.leastBusyDays.map { it.day })
        assertEquals("Sunday · Thursday (1 classes)", formatWeekdaySummary(stats.leastBusyDays, Language.EN))
        assertEquals(listOf(3, 4, 5), stats.busiestDays.map { it.day })
        assertEquals("Monday · Tuesday · Wednesday (2 classes)", formatWeekdaySummary(stats.busiestDays, Language.EN))
    }

    @Test
    fun emptyEntriesAndZeroDaysHandleSafely() {
        val emptyStats = computeTeacherStats(emptyList(), emptyList())

        assertEquals(0, emptyStats.totalClasses)
        assertEquals(0, emptyStats.teachingHours)
        assertEquals(0, emptyStats.teachingMinutes)
        assertEquals(0, emptyStats.subjectClassCombos)
        assertEquals(0, emptyStats.uniqueClasses)
        assertEquals("0", emptyStats.averageClassesFormatted)
        assertEquals(appStrings(Language.EN).notAvailable, formatWeekdaySummary(emptyStats.busiestDays, Language.EN))
    }
}
