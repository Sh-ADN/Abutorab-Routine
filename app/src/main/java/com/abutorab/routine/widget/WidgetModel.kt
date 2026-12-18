package com.abutorab.routine.widget

import com.abutorab.routine.Language
import com.abutorab.routine.SchoolClock
import com.abutorab.routine.TimelineItem
import com.abutorab.routine.TimelineLesson
import com.abutorab.routine.TimelineSlotStatus
import com.abutorab.routine.TimelineSlotType
import com.abutorab.routine.buildDayTimeline
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.displayClass
import com.abutorab.routine.displayPeriodTime
import com.abutorab.routine.displaySubject
import java.util.Calendar

data class WidgetLesson(
    val classCode: String,
    val subject: String
)

sealed interface WidgetState {
    data class Now(
        val lesson: WidgetLesson,
        val endTime: String,
        val timeRange: String
    ) : WidgetState

    data class Next(
        val lesson: WidgetLesson,
        val startTime: String,
        val timeRange: String
    ) : WidgetState

    data class Free(
        val untilTime: String,
        val nextLesson: WidgetLesson,
        val timeRange: String
    ) : WidgetState

    data class Break(
        val untilTime: String,
        val timeRange: String
    ) : WidgetState

    data class SchoolOver(
        val nextDay: Int?,
        val nextLesson: WidgetLesson?,
        val nextStartTime: String?,
        val nextTimeRange: String?
    ) : WidgetState

    data class NoClassToday(
        val dayOfWeek: Int
    ) : WidgetState
}

private fun formatWidgetLesson(
    lessons: List<TimelineLesson>,
    language: Language
): WidgetLesson {
    val classes = lessons.map { displayClass(it.className, language) }.distinct().joinToString("/")
    val subjects = lessons.map { displaySubject(it.subject, language) }.distinct().joinToString(" / ")
    return WidgetLesson(classCode = classes, subject = subjects)
}

private fun formatTimeRange(item: TimelineItem, language: Language): String {
    val start = displayPeriodTime(item.startTime, language)
    val end = displayPeriodTime(item.endTime, language)
    return "$start - $end"
}

private data class NextSchoolLesson(
    val day: Int,
    val slot: TimelineItem,
    val lesson: WidgetLesson
)

private fun findNextSchoolDayFirstLesson(
    entries: List<RoutineEntry>,
    teacher: String,
    currentDay: Int,
    language: Language
): NextSchoolLesson? {
    val searchOrder = (1..5).map { offset -> ((currentDay - 2 + offset) % 5) + 2 }
    for (candidateDay in searchOrder) {
        val candidateTimeline = buildDayTimeline(entries, teacher, candidateDay, nowMinutes = null)
        val firstLessonSlot = candidateTimeline.firstOrNull { it.slotType == TimelineSlotType.LESSON }
        if (firstLessonSlot != null) {
            return NextSchoolLesson(
                day = candidateDay,
                slot = firstLessonSlot,
                lesson = formatWidgetLesson(firstLessonSlot.lessons, language)
            )
        }
    }
    return null
}

private fun buildSchoolOverState(
    entries: List<RoutineEntry>,
    teacher: String,
    currentDay: Int,
    language: Language
): WidgetState.SchoolOver {
    val next = findNextSchoolDayFirstLesson(entries, teacher, currentDay, language)
    return WidgetState.SchoolOver(
        nextDay = next?.day,
        nextLesson = next?.lesson,
        nextStartTime = next?.let { displayPeriodTime(it.slot.startTime, language) },
        nextTimeRange = next?.let { formatTimeRange(it.slot, language) }
    )
}

fun buildWidgetModel(
    entries: List<RoutineEntry>,
    teacher: String,
    now: Calendar = SchoolClock.now(),
    language: Language = Language.EN
): WidgetState {
    val day = SchoolClock.dayNumber(now)
        ?: return WidgetState.NoClassToday(dayOfWeek = now.get(Calendar.DAY_OF_WEEK))

    val nowMinutes = SchoolClock.minutesSinceMidnight(now)
    val timeline = buildDayTimeline(entries, teacher, day, nowMinutes)
    val firstLessonToday = timeline.firstOrNull { it.slotType == TimelineSlotType.LESSON }
        ?: return WidgetState.NoClassToday(dayOfWeek = now.get(Calendar.DAY_OF_WEEK))

    val activeSlot = timeline.firstOrNull { it.status == TimelineSlotStatus.NOW }
    if (activeSlot != null) {
        return when (activeSlot.slotType) {
            TimelineSlotType.LESSON -> WidgetState.Now(
                lesson = formatWidgetLesson(activeSlot.lessons, language),
                endTime = displayPeriodTime(activeSlot.endTime, language),
                timeRange = formatTimeRange(activeSlot, language)
            )
            TimelineSlotType.BREAK -> WidgetState.Break(
                untilTime = displayPeriodTime(activeSlot.endTime, language),
                timeRange = formatTimeRange(activeSlot, language)
            )
            TimelineSlotType.FREE -> {
                val activeIdx = timeline.indexOf(activeSlot)
                val nextLessonSlot = timeline.drop(activeIdx + 1)
                    .firstOrNull { it.slotType == TimelineSlotType.LESSON }
                if (nextLessonSlot != null) {
                    WidgetState.Free(
                        untilTime = displayPeriodTime(nextLessonSlot.startTime, language),
                        nextLesson = formatWidgetLesson(nextLessonSlot.lessons, language),
                        timeRange = formatTimeRange(nextLessonSlot, language)
                    )
                } else {
                    buildSchoolOverState(entries, teacher, day, language)
                }
            }
        }
    }

    val nextIdx = timeline.indexOfFirst { it.status == TimelineSlotStatus.NEXT }
    if (nextIdx == -1) {
        return buildSchoolOverState(entries, teacher, day, language)
    }

    if (nowMinutes < timeline.first().startMinutes) {
        return WidgetState.Next(
            lesson = formatWidgetLesson(firstLessonToday.lessons, language),
            startTime = displayPeriodTime(firstLessonToday.startTime, language),
            timeRange = formatTimeRange(firstLessonToday, language)
        )
    }

    val upcomingSlot = timeline[nextIdx]
    return when (upcomingSlot.slotType) {
        TimelineSlotType.LESSON -> WidgetState.Next(
            lesson = formatWidgetLesson(upcomingSlot.lessons, language),
            startTime = displayPeriodTime(upcomingSlot.startTime, language),
            timeRange = formatTimeRange(upcomingSlot, language)
        )
        TimelineSlotType.BREAK -> WidgetState.Break(
            untilTime = displayPeriodTime(upcomingSlot.endTime, language),
            timeRange = formatTimeRange(upcomingSlot, language)
        )
        TimelineSlotType.FREE -> {
            val nextLessonSlot = timeline.drop(nextIdx + 1)
                .firstOrNull { it.slotType == TimelineSlotType.LESSON }
            if (nextLessonSlot != null) {
                WidgetState.Free(
                    untilTime = displayPeriodTime(nextLessonSlot.startTime, language),
                    nextLesson = formatWidgetLesson(nextLessonSlot.lessons, language),
                    timeRange = formatTimeRange(nextLessonSlot, language)
                )
            } else {
                buildSchoolOverState(entries, teacher, day, language)
            }
        }
    }
}

data class WidgetSlotLesson(
    val lesson: WidgetLesson,
    val periodNum: Int,
    val startTime: String,
    val endTime: String,
    val timeRange: String,
    val isNow: Boolean
)

enum class UpcomingReason {
    BEFORE_SCHOOL,
    FREE,
    BREAK
}

sealed interface NowNextWidgetState {
    data class ActiveNow(
        val current: WidgetSlotLesson,
        val next: WidgetSlotLesson?
    ) : NowNextWidgetState

    data class UpcomingTwo(
        val reason: UpcomingReason,
        val untilTime: String?,
        val lessons: List<WidgetSlotLesson>
    ) : NowNextWidgetState

    data class SchoolOver(
        val nextDay: Int?,
        val nextLesson: WidgetLesson?,
        val nextStartTime: String?,
        val nextTimeRange: String?
    ) : NowNextWidgetState

    data class NoClassToday(
        val dayOfWeek: Int,
        val nextDay: Int? = null,
        val nextLesson: WidgetLesson? = null,
        val nextStartTime: String? = null,
        val nextTimeRange: String? = null
    ) : NowNextWidgetState
}

private fun TimelineItem.toWidgetSlotLesson(language: Language, isNow: Boolean): WidgetSlotLesson =
    WidgetSlotLesson(
        lesson = formatWidgetLesson(lessons, language),
        periodNum = periodNum,
        startTime = displayPeriodTime(startTime, language),
        endTime = displayPeriodTime(endTime, language),
        timeRange = formatTimeRange(this, language),
        isNow = isNow
    )

private fun findNextSchoolDayFromAnyDay(
    entries: List<RoutineEntry>,
    teacher: String,
    now: Calendar,
    language: Language
): NextSchoolLesson? {
    val startSearchDay = when (val currentSchoolDay = SchoolClock.dayNumber(now)) {
        in 2..6 -> currentSchoolDay!!
        else -> 6 // Friday/Saturday search order starts at Sunday (6 -> next in cycle is 2)
    }
    return findNextSchoolDayFirstLesson(entries, teacher, startSearchDay, language)
}

fun nextTwoLessonsToday(
    entries: List<RoutineEntry>,
    teacher: String,
    now: Calendar = SchoolClock.now(),
    language: Language = Language.EN
): List<WidgetSlotLesson> {
    val day = SchoolClock.dayNumber(now) ?: return emptyList()
    val nowMinutes = SchoolClock.minutesSinceMidnight(now)
    val timeline = buildDayTimeline(entries, teacher, day, nowMinutes)
    val activeIdx = timeline.indexOfFirst { it.status == TimelineSlotStatus.NOW }
    val searchStartIdx = when {
        activeIdx >= 0 -> activeIdx + 1
        nowMinutes < (timeline.firstOrNull()?.startMinutes ?: 0) -> 0
        else -> timeline.indexOfFirst { it.status == TimelineSlotStatus.NEXT }.let { if (it >= 0) it else timeline.size }
    }
    return timeline.drop(searchStartIdx)
        .filter { it.slotType == TimelineSlotType.LESSON }
        .take(2)
        .map { it.toWidgetSlotLesson(language, isNow = false) }
}

fun buildNowNextWidgetModel(
    entries: List<RoutineEntry>,
    teacher: String,
    now: Calendar = SchoolClock.now(),
    language: Language = Language.EN
): NowNextWidgetState {
    return when (val base = buildWidgetModel(entries, teacher, now, language)) {
        is WidgetState.Now -> {
            val day = SchoolClock.dayNumber(now)
            val nowMinutes = SchoolClock.minutesSinceMidnight(now)
            val timeline = if (day != null) buildDayTimeline(entries, teacher, day, nowMinutes) else emptyList()
            val activeIdx = timeline.indexOfFirst { it.status == TimelineSlotStatus.NOW }
            val currentSlot = timeline.getOrNull(activeIdx)?.toWidgetSlotLesson(language, isNow = true)
                ?: WidgetSlotLesson(
                    lesson = base.lesson,
                    periodNum = 0,
                    startTime = base.timeRange.substringBefore(" - "),
                    endTime = base.endTime,
                    timeRange = base.timeRange,
                    isNow = true
                )
            val nextSlot = if (activeIdx >= 0) {
                timeline.drop(activeIdx + 1)
                    .firstOrNull { it.slotType == TimelineSlotType.LESSON }
                    ?.toWidgetSlotLesson(language, isNow = false)
            } else {
                null
            }
            NowNextWidgetState.ActiveNow(current = currentSlot, next = nextSlot)
        }

        is WidgetState.Next -> {
            val lessons = nextTwoLessonsToday(entries, teacher, now, language)
            NowNextWidgetState.UpcomingTwo(
                reason = UpcomingReason.BEFORE_SCHOOL,
                untilTime = base.startTime,
                lessons = lessons
            )
        }

        is WidgetState.Free -> {
            val lessons = nextTwoLessonsToday(entries, teacher, now, language)
            NowNextWidgetState.UpcomingTwo(
                reason = UpcomingReason.FREE,
                untilTime = base.untilTime,
                lessons = lessons
            )
        }

        is WidgetState.Break -> {
            val lessons = nextTwoLessonsToday(entries, teacher, now, language)
            NowNextWidgetState.UpcomingTwo(
                reason = UpcomingReason.BREAK,
                untilTime = base.untilTime,
                lessons = lessons
            )
        }

        is WidgetState.SchoolOver -> NowNextWidgetState.SchoolOver(
            nextDay = base.nextDay,
            nextLesson = base.nextLesson,
            nextStartTime = base.nextStartTime,
            nextTimeRange = base.nextTimeRange
        )

        is WidgetState.NoClassToday -> {
            val nextSchool = findNextSchoolDayFromAnyDay(entries, teacher, now, language)
            NowNextWidgetState.NoClassToday(
                dayOfWeek = base.dayOfWeek,
                nextDay = nextSchool?.day,
                nextLesson = nextSchool?.lesson,
                nextStartTime = nextSchool?.let { displayPeriodTime(it.slot.startTime, language) },
                nextTimeRange = nextSchool?.let { formatTimeRange(it.slot, language) }
            )
        }
    }
}

data class TodayWidgetRow(
    val periodNum: Int,
    val periodLabel: String,
    val startTime: String,
    val endTime: String,
    val timeRange: String,
    val slotType: TimelineSlotType,
    val classCode: String?,
    val subject: String?,
    val isNow: Boolean,
    val isDone: Boolean,
    val isNext: Boolean
)

data class TodayWidgetModel(
    val dayOfWeek: Int,
    val schoolDay: Int?,
    val isWeekend: Boolean,
    val hasAnyLesson: Boolean,
    val rows: List<TodayWidgetRow>,
    val nextSchoolDay: Int? = null,
    val nextSchoolLesson: WidgetLesson? = null,
    val nextSchoolStartTime: String? = null
)

fun buildTodayWidgetModel(
    entries: List<RoutineEntry>,
    teacher: String,
    now: Calendar = SchoolClock.now(),
    language: Language = Language.EN
): TodayWidgetModel {
    val dhakaNow = SchoolClock.calendarAt(now.timeInMillis)
    val dayOfWeek = dhakaNow.get(Calendar.DAY_OF_WEEK)
    val schoolDay = SchoolClock.dayNumber(dhakaNow)
        ?: run {
            val next = findNextSchoolDayFromAnyDay(entries, teacher, dhakaNow, language)
            return TodayWidgetModel(
                dayOfWeek = dayOfWeek,
                schoolDay = null,
                isWeekend = true,
                hasAnyLesson = false,
                rows = emptyList(),
                nextSchoolDay = next?.day,
                nextSchoolLesson = next?.lesson,
                nextSchoolStartTime = next?.let { displayPeriodTime(it.slot.startTime, language) }
            )
        }

    val nowMinutes = SchoolClock.minutesSinceMidnight(dhakaNow)
    val timeline = buildDayTimeline(entries, teacher, schoolDay, nowMinutes)
    val strings = com.abutorab.routine.appStrings(language)
    val rows = timeline.map { item ->
        val formattedLesson = if (item.slotType == TimelineSlotType.LESSON && item.lessons.isNotEmpty()) {
            formatWidgetLesson(item.lessons, language)
        } else {
            null
        }
        val periodLabel = if (item.periodNum == -1) {
            strings.tableBreakHeader
        } else {
            com.abutorab.routine.displayPeriodName(item.periodNum, language)
        }
        TodayWidgetRow(
            periodNum = item.periodNum,
            periodLabel = periodLabel,
            startTime = displayPeriodTime(item.startTime, language),
            endTime = displayPeriodTime(item.endTime, language),
            timeRange = formatTimeRange(item, language),
            slotType = item.slotType,
            classCode = formattedLesson?.classCode,
            subject = formattedLesson?.subject,
            isNow = item.status == TimelineSlotStatus.NOW,
            isDone = item.status == TimelineSlotStatus.DONE,
            isNext = item.status == TimelineSlotStatus.NEXT
        )
    }

    return TodayWidgetModel(
        dayOfWeek = dayOfWeek,
        schoolDay = schoolDay,
        isWeekend = false,
        hasAnyLesson = rows.any { it.slotType == TimelineSlotType.LESSON },
        rows = rows
    )
}
