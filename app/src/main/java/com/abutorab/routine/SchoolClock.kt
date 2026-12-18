package com.abutorab.routine

import java.util.Calendar
import java.util.TimeZone

object SchoolClock {
    val DHAKA_TIME_ZONE: TimeZone = TimeZone.getTimeZone("Asia/Dhaka")

    @Volatile
    private var nowMillisProvider: () -> Long = System::currentTimeMillis

    fun now(): Calendar = Calendar.getInstance(DHAKA_TIME_ZONE).apply {
        timeInMillis = nowMillisProvider()
    }

    fun calendarAt(millis: Long): Calendar = Calendar.getInstance(DHAKA_TIME_ZONE).apply {
        timeInMillis = millis
    }

    /**
     * Maps Calendar.DAY_OF_WEEK to the routine day number:
     * Sunday (1) -> 2 .. Thursday (5) -> 6; Friday (6) and Saturday (7) -> null.
     */
    fun dayNumber(calendar: Calendar = now()): Int? {
        val dayNum = calendar.get(Calendar.DAY_OF_WEEK) + 1
        return if (dayNum in 2..6) dayNum else null
    }

    fun minutesSinceMidnight(calendar: Calendar = now()): Int =
        calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)

    internal fun setClockForTesting(provider: () -> Long) {
        nowMillisProvider = provider
    }

    internal fun resetClockForTesting() {
        nowMillisProvider = System::currentTimeMillis
    }
}
