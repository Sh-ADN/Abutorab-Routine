package com.abutorab.routine

import java.util.Calendar
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SchoolClockTest {

    @After
    fun tearDown() {
        SchoolClock.resetClockForTesting()
    }

    private fun dhakaMillis(
        year: Int,
        month: Int,
        dayOfMonth: Int,
        hourOfDay: Int,
        minute: Int
    ): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Dhaka")).apply {
            clear()
            set(year, month, dayOfMonth, hourOfDay, minute, 0)
        }
        return cal.timeInMillis
    }

    @Test
    fun nowUsesAsiaDhakaTimeZoneAndInjectableProvider() {
        // Sunday, Nov 16, 2025 at 11:25 Dhaka time
        val fixedMillis = dhakaMillis(2025, Calendar.NOVEMBER, 16, 11, 25)
        SchoolClock.setClockForTesting { fixedMillis }

        val now = SchoolClock.now()
        assertEquals("Asia/Dhaka", now.timeZone.id)
        assertEquals(2, SchoolClock.dayNumber(now))
        assertEquals(11 * 60 + 25, SchoolClock.minutesSinceMidnight(now))
    }

    @Test
    fun dayNumberMapsSundayThroughThursdayAndReturnsNullForWeekend() {
        // Nov 16..22, 2025: Sun(16), Mon(17), Tue(18), Wed(19), Thu(20), Fri(21), Sat(22)
        val expected = listOf(
            16 to 2, // Sunday
            17 to 3, // Monday
            18 to 4, // Tuesday
            19 to 5, // Wednesday
            20 to 6, // Thursday
            21 to null, // Friday
            22 to null  // Saturday
        )

        for ((dayOfMonth, expectedDayNum) in expected) {
            SchoolClock.setClockForTesting { dhakaMillis(2025, Calendar.NOVEMBER, dayOfMonth, 10, 30) }
            assertEquals(expectedDayNum, SchoolClock.dayNumber())
        }
    }

    @Test
    fun minutesSinceMidnightAndInitialPeriodUseDhakaTime() {
        // 13:15 (01:15 PM) in Dhaka -> Tiffin Break (01:11-02:00), next period is 5th
        val tiffinMillis = dhakaMillis(2025, Calendar.NOVEMBER, 17, 13, 15)
        SchoolClock.setClockForTesting { tiffinMillis }
        assertEquals(13 * 60 + 15, SchoolClock.minutesSinceMidnight())
        assertEquals(5, getInitialPeriodNum())

        // 14:45 (02:45 PM) in Dhaka -> inside 6th Period (02:41-03:20)
        val sixthPeriodMillis = dhakaMillis(2025, Calendar.NOVEMBER, 17, 14, 45)
        SchoolClock.setClockForTesting { sixthPeriodMillis }
        assertEquals(14 * 60 + 45, SchoolClock.minutesSinceMidnight())
        assertEquals(6, getInitialPeriodNum())

        // 16:30 -> after last period, defaults to 1st
        val afterSchoolMillis = dhakaMillis(2025, Calendar.NOVEMBER, 17, 16, 30)
        SchoolClock.setClockForTesting { afterSchoolMillis }
        assertEquals(1, getInitialPeriodNum())
    }

    @Test
    fun calendarAtFormatsTimestampInDhakaTimeRegardlessOfDefaultTimezone() {
        val prevDefault = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
            // 09:30 UTC == 15:30 Asia/Dhaka (+06:00)
            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(2025, Calendar.NOVEMBER, 17, 9, 30, 0)
            }
            val dhakaCal = SchoolClock.calendarAt(utcCal.timeInMillis)
            assertEquals(15, dhakaCal.get(Calendar.HOUR_OF_DAY))
            assertEquals(30, dhakaCal.get(Calendar.MINUTE))
            assertNull(
                SchoolClock.dayNumber(
                    SchoolClock.calendarAt(dhakaMillis(2025, Calendar.NOVEMBER, 21, 9, 0))
                )
            )
        } finally {
            TimeZone.setDefault(prevDefault)
        }
    }
}
