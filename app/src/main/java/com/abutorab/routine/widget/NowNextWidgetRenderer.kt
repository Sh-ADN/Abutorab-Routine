package com.abutorab.routine.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.View
import android.widget.RemoteViews
import com.abutorab.routine.AppStrings
import com.abutorab.routine.Language
import com.abutorab.routine.MainActivity
import com.abutorab.routine.R
import com.abutorab.routine.SchoolClock
import com.abutorab.routine.appStrings
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.displayDay
import com.abutorab.routine.displayShortDay
import com.abutorab.routine.formatTimelineDate
import java.util.Calendar

data class NowNextRowData(
    val isHighlighted: Boolean = false,
    val startTime: String = "",
    val endTime: String = "",
    val classCode: String = "",
    val subject: String = "",
    val message: String = "",
    val pill: NowWidgetPill = NowWidgetPill.NONE,
    val pillText: String = ""
)

data class NowNextWidgetViewData(
    val teacherLabel: String,
    val dayDateLabel: String,
    val outdatedText: String?,
    val isBreakBackground: Boolean,
    val centerMessage: String?,
    val row1: NowNextRowData?,
    val row2: NowNextRowData?
)

object NowNextWidgetRenderer {

    internal fun formatHeaderDay(now: Calendar, language: Language): String {
        val schoolDay = SchoolClock.dayNumber(now)
        if (schoolDay != null) {
            return displayDay(schoolDay, language)
        }
        return when (now.get(Calendar.DAY_OF_WEEK)) {
            Calendar.FRIDAY -> if (language == Language.BN) "শুক্রবার" else "Friday"
            Calendar.SATURDAY -> if (language == Language.BN) "শনিবার" else "Saturday"
            else -> ""
        }
    }

    private fun splitRange(timeRange: String?): Pair<String, String> {
        if (timeRange.isNullOrBlank()) return "" to ""
        val parts = timeRange.split(" - ")
        return if (parts.size == 2) parts[0].trim() to parts[1].trim() else timeRange.trim() to ""
    }

    fun buildViewData(
        teacher: String?,
        hasSavedData: Boolean,
        state: NowNextWidgetState?,
        dayLabel: String,
        dateLabel: String,
        language: Language,
        strings: AppStrings,
        isOutdated: Boolean
    ): NowNextWidgetViewData {
        val dayDateLabel = if (dayLabel.isNotBlank()) "$dayLabel, $dateLabel" else dateLabel
        val outdatedText = if (isOutdated && hasSavedData && !teacher.isNullOrBlank()) {
            strings.widgetOutdated
        } else {
            null
        }

        if (teacher.isNullOrBlank()) {
            return NowNextWidgetViewData(
                teacherLabel = "",
                dayDateLabel = dayDateLabel,
                outdatedText = null,
                isBreakBackground = false,
                centerMessage = strings.widgetConfigurePrompt,
                row1 = null,
                row2 = null
            )
        }

        if (!hasSavedData || state == null) {
            return NowNextWidgetViewData(
                teacherLabel = teacher,
                dayDateLabel = dayDateLabel,
                outdatedText = null,
                isBreakBackground = false,
                centerMessage = strings.widgetNoSavedDataTitle,
                row1 = null,
                row2 = null
            )
        }

        return when (state) {
            is NowNextWidgetState.ActiveNow -> {
                val row1 = NowNextRowData(
                    isHighlighted = true,
                    startTime = state.current.startTime,
                    endTime = state.current.endTime,
                    classCode = state.current.lesson.classCode,
                    subject = state.current.lesson.subject,
                    pill = NowWidgetPill.NOW,
                    pillText = strings.widgetStateNow
                )
                val next = state.next
                val row2 = if (next != null) {
                    NowNextRowData(
                        isHighlighted = false,
                        startTime = next.startTime,
                        endTime = next.endTime,
                        classCode = next.lesson.classCode,
                        subject = next.lesson.subject,
                        pill = NowWidgetPill.NEXT,
                        pillText = strings.widgetStateNext
                    )
                } else {
                    NowNextRowData(
                        isHighlighted = false,
                        message = strings.widgetNoMoreClassesToday
                    )
                }
                NowNextWidgetViewData(
                    teacherLabel = teacher,
                    dayDateLabel = dayDateLabel,
                    outdatedText = outdatedText,
                    isBreakBackground = false,
                    centerMessage = null,
                    row1 = row1,
                    row2 = row2
                )
            }

            is NowNextWidgetState.UpcomingTwo -> {
                val isBreak = state.reason == UpcomingReason.BREAK
                val first = state.lessons.getOrNull(0)
                val second = state.lessons.getOrNull(1)
                val row1Pill = when (state.reason) {
                    UpcomingReason.BREAK -> NowWidgetPill.BREAK
                    UpcomingReason.FREE -> NowWidgetPill.FREE
                    UpcomingReason.BEFORE_SCHOOL -> NowWidgetPill.NEXT
                }
                val row1PillText = when (state.reason) {
                    UpcomingReason.BREAK -> state.untilTime?.let {
                        "${strings.widgetStateBreak} · ${strings.widgetUntil(it)}"
                    } ?: strings.widgetStateBreak
                    UpcomingReason.FREE -> strings.widgetStateFree
                    UpcomingReason.BEFORE_SCHOOL -> strings.widgetStateNext
                }
                val row1 = if (first != null) {
                    NowNextRowData(
                        isHighlighted = false,
                        startTime = first.startTime,
                        endTime = first.endTime,
                        classCode = first.lesson.classCode,
                        subject = first.lesson.subject,
                        pill = row1Pill,
                        pillText = row1PillText
                    )
                } else {
                    val emptyMsg = if (isBreak && state.untilTime != null) {
                        "${strings.tableBreakHeader} · ${strings.widgetUntil(state.untilTime)}"
                    } else {
                        strings.widgetNoMoreClassesToday
                    }
                    NowNextRowData(
                        isHighlighted = false,
                        message = emptyMsg,
                        pill = row1Pill,
                        pillText = if (isBreak) strings.widgetStateBreak else strings.widgetStateFree
                    )
                }
                val row2 = if (second != null) {
                    NowNextRowData(
                        isHighlighted = false,
                        startTime = second.startTime,
                        endTime = second.endTime,
                        classCode = second.lesson.classCode,
                        subject = second.lesson.subject,
                        pill = NowWidgetPill.NEXT,
                        pillText = strings.widgetStateNext
                    )
                } else {
                    NowNextRowData(
                        isHighlighted = false,
                        message = strings.widgetNoMoreClassesToday
                    )
                }
                NowNextWidgetViewData(
                    teacherLabel = teacher,
                    dayDateLabel = dayDateLabel,
                    outdatedText = outdatedText,
                    isBreakBackground = isBreak,
                    centerMessage = null,
                    row1 = row1,
                    row2 = row2
                )
            }

            is NowNextWidgetState.SchoolOver -> {
                val row1 = NowNextRowData(
                    isHighlighted = false,
                    message = strings.widgetSchoolIsOver,
                    pill = NowWidgetPill.DONE,
                    pillText = strings.widgetStateDone
                )
                val nextDay = state.nextDay
                val nextLesson = state.nextLesson
                val row2 = if (nextDay != null && nextLesson != null) {
                    val (start, end) = splitRange(state.nextTimeRange)
                    NowNextRowData(
                        isHighlighted = false,
                        startTime = start.ifEmpty { state.nextStartTime.orEmpty() },
                        endTime = end,
                        classCode = "${displayShortDay(nextDay, language)} · ${nextLesson.classCode}",
                        subject = nextLesson.subject,
                        pill = NowWidgetPill.NEXT,
                        pillText = strings.widgetStateNext
                    )
                } else {
                    NowNextRowData(
                        isHighlighted = false,
                        message = strings.widgetNoClassesToday
                    )
                }
                NowNextWidgetViewData(
                    teacherLabel = teacher,
                    dayDateLabel = dayDateLabel,
                    outdatedText = outdatedText,
                    isBreakBackground = false,
                    centerMessage = null,
                    row1 = row1,
                    row2 = row2
                )
            }

            is NowNextWidgetState.NoClassToday -> {
                val row1 = NowNextRowData(
                    isHighlighted = false,
                    message = strings.widgetNoClassesToday,
                    pill = NowWidgetPill.NO_CLASS,
                    pillText = strings.widgetStateNoClass
                )
                val nextDay = state.nextDay
                val nextLesson = state.nextLesson
                val row2 = if (nextDay != null && nextLesson != null) {
                    val (start, end) = splitRange(state.nextTimeRange)
                    NowNextRowData(
                        isHighlighted = false,
                        startTime = start.ifEmpty { state.nextStartTime.orEmpty() },
                        endTime = end,
                        classCode = "${displayShortDay(nextDay, language)} · ${nextLesson.classCode}",
                        subject = nextLesson.subject,
                        pill = NowWidgetPill.NEXT,
                        pillText = strings.widgetStateNext
                    )
                } else {
                    NowNextRowData(
                        isHighlighted = false,
                        message = strings.widgetStateNoClass
                    )
                }
                NowNextWidgetViewData(
                    teacherLabel = teacher,
                    dayDateLabel = dayDateLabel,
                    outdatedText = outdatedText,
                    isBreakBackground = false,
                    centerMessage = null,
                    row1 = row1,
                    row2 = row2
                )
            }
        }
    }

    fun render(
        context: Context,
        appWidgetId: Int,
        entries: List<RoutineEntry>?,
        lastSuccessMillis: Long,
        now: Calendar = SchoolClock.now()
    ): RemoteViews {
        val teacher = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetPrefs.getTeacher(context, appWidgetId)
        } else {
            null
        }
        val appPrefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val language = Language.fromPref(appPrefs.getString("language", Language.EN.prefValue))
        val strings = appStrings(language)

        val hasSavedData = !entries.isNullOrEmpty()
        val isOutdated = NowWidgetRenderer.isRoutineOutdated(lastSuccessMillis, now.timeInMillis)
        val state = if (!teacher.isNullOrBlank() && hasSavedData) {
            buildNowNextWidgetModel(entries!!, teacher, now, language)
        } else {
            null
        }
        val data = buildViewData(
            teacher = teacher,
            hasSavedData = hasSavedData,
            state = state,
            dayLabel = formatHeaderDay(now, language),
            dateLabel = formatTimelineDate(now, language),
            language = language,
            strings = strings,
            isOutdated = isOutdated
        )

        val views = RemoteViews(context.packageName, R.layout.widget_now_next)

        views.setInt(
            R.id.widget_nn_root,
            "setBackgroundResource",
            if (data.isBreakBackground) R.drawable.widget_bg_break else R.drawable.widget_bg
        )

        views.setTextViewText(R.id.widget_nn_teacher, data.teacherLabel)
        views.setTextViewText(R.id.widget_nn_day_date, data.dayDateLabel)

        if (!data.outdatedText.isNullOrEmpty()) {
            views.setTextViewText(R.id.widget_nn_outdated, data.outdatedText)
            views.setViewVisibility(R.id.widget_nn_outdated, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_nn_outdated, View.GONE)
        }

        if (!data.centerMessage.isNullOrEmpty()) {
            views.setTextViewText(R.id.widget_nn_message, data.centerMessage)
            views.setViewVisibility(R.id.widget_nn_message, View.VISIBLE)
            views.setViewVisibility(R.id.widget_nn_rows, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_nn_message, View.GONE)
            views.setViewVisibility(R.id.widget_nn_rows, View.VISIBLE)
            bindRow1(views, data.row1)
            bindRow2(views, data.row2)
        }

        val pendingIntent = buildTapPendingIntent(context, appWidgetId, teacher)
        views.setOnClickPendingIntent(R.id.widget_nn_root, pendingIntent)

        return views
    }

    private fun bindRow1(views: RemoteViews, row: NowNextRowData?) {
        if (row == null) {
            views.setViewVisibility(R.id.widget_nn_row1, View.GONE)
            return
        }
        views.setViewVisibility(R.id.widget_nn_row1, View.VISIBLE)
        views.setInt(
            R.id.widget_nn_row1,
            "setBackgroundResource",
            if (row.isHighlighted) R.drawable.widget_row_now_bg else R.drawable.widget_row_normal_bg
        )
        views.setViewVisibility(
            R.id.widget_nn_row1_bar,
            if (row.isHighlighted) View.VISIBLE else View.GONE
        )

        val hasTime = row.startTime.isNotEmpty() || row.endTime.isNotEmpty()
        if (hasTime) {
            views.setViewVisibility(R.id.widget_nn_row1_time_col, View.VISIBLE)
            if (row.isHighlighted) {
                views.setTextViewText(R.id.widget_nn_row1_start_primary, row.startTime)
                views.setViewVisibility(R.id.widget_nn_row1_start_primary, View.VISIBLE)
                views.setViewVisibility(R.id.widget_nn_row1_start, View.GONE)
            } else {
                views.setTextViewText(R.id.widget_nn_row1_start, row.startTime)
                views.setViewVisibility(R.id.widget_nn_row1_start, View.VISIBLE)
                views.setViewVisibility(R.id.widget_nn_row1_start_primary, View.GONE)
            }
            if (row.endTime.isNotEmpty()) {
                views.setTextViewText(R.id.widget_nn_row1_end, row.endTime)
                views.setViewVisibility(R.id.widget_nn_row1_end, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_nn_row1_end, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_nn_row1_time_col, View.GONE)
        }

        if (row.classCode.isNotEmpty()) {
            views.setViewVisibility(R.id.widget_nn_row1_lesson_col, View.VISIBLE)
            views.setViewVisibility(R.id.widget_nn_row1_msg, View.GONE)
            views.setTextViewText(R.id.widget_nn_row1_class, row.classCode)
            views.setTextViewText(R.id.widget_nn_row1_subject, row.subject)
            views.setViewVisibility(
                R.id.widget_nn_row1_subject,
                if (row.subject.isNotEmpty()) View.VISIBLE else View.GONE
            )
        } else {
            views.setViewVisibility(R.id.widget_nn_row1_lesson_col, View.GONE)
            views.setTextViewText(R.id.widget_nn_row1_msg, row.message)
            views.setViewVisibility(
                R.id.widget_nn_row1_msg,
                if (row.message.isNotEmpty()) View.VISIBLE else View.GONE
            )
        }

        val pillViews = listOf(
            NowWidgetPill.NOW to R.id.widget_nn_row1_pill_now,
            NowWidgetPill.NEXT to R.id.widget_nn_row1_pill_next,
            NowWidgetPill.FREE to R.id.widget_nn_row1_pill_free,
            NowWidgetPill.BREAK to R.id.widget_nn_row1_pill_break,
            NowWidgetPill.DONE to R.id.widget_nn_row1_pill_done,
            NowWidgetPill.NO_CLASS to R.id.widget_nn_row1_pill_no_class
        )
        pillViews.forEach { (pillType, viewId) ->
            if (row.pill == pillType && row.pillText.isNotEmpty()) {
                views.setTextViewText(viewId, row.pillText)
                views.setViewVisibility(viewId, View.VISIBLE)
            } else {
                views.setViewVisibility(viewId, View.GONE)
            }
        }
    }

    private fun bindRow2(views: RemoteViews, row: NowNextRowData?) {
        if (row == null) {
            views.setViewVisibility(R.id.widget_nn_row2, View.GONE)
            return
        }
        views.setViewVisibility(R.id.widget_nn_row2, View.VISIBLE)

        val hasTime = row.startTime.isNotEmpty() || row.endTime.isNotEmpty()
        if (hasTime) {
            views.setViewVisibility(R.id.widget_nn_row2_time_col, View.VISIBLE)
            views.setTextViewText(R.id.widget_nn_row2_start, row.startTime)
            if (row.endTime.isNotEmpty()) {
                views.setTextViewText(R.id.widget_nn_row2_end, row.endTime)
                views.setViewVisibility(R.id.widget_nn_row2_end, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_nn_row2_end, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_nn_row2_time_col, View.GONE)
        }

        if (row.classCode.isNotEmpty()) {
            views.setViewVisibility(R.id.widget_nn_row2_lesson_col, View.VISIBLE)
            views.setViewVisibility(R.id.widget_nn_row2_msg, View.GONE)
            views.setTextViewText(R.id.widget_nn_row2_class, row.classCode)
            views.setTextViewText(R.id.widget_nn_row2_subject, row.subject)
            views.setViewVisibility(
                R.id.widget_nn_row2_subject,
                if (row.subject.isNotEmpty()) View.VISIBLE else View.GONE
            )
        } else {
            views.setViewVisibility(R.id.widget_nn_row2_lesson_col, View.GONE)
            views.setTextViewText(R.id.widget_nn_row2_msg, row.message)
            views.setViewVisibility(
                R.id.widget_nn_row2_msg,
                if (row.message.isNotEmpty()) View.VISIBLE else View.GONE
            )
        }

        if (row.pill == NowWidgetPill.NEXT && row.pillText.isNotEmpty()) {
            views.setTextViewText(R.id.widget_nn_row2_pill_next, row.pillText)
            views.setViewVisibility(R.id.widget_nn_row2_pill_next, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_nn_row2_pill_next, View.GONE)
        }
    }

    private fun buildTapPendingIntent(
        context: Context,
        appWidgetId: Int,
        teacher: String?
    ): PendingIntent {
        val intent = if (!teacher.isNullOrBlank()) {
            Intent(context, MainActivity::class.java).apply {
                action = NowWidget.ACTION_OPEN_WIDGET_TEACHER
                data = Uri.parse("abutorab://widget/now_next/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NowWidget.EXTRA_OPEN_TEACHER, teacher)
                putExtra(NowWidget.EXTRA_OPEN_TODAY, true)
            }
        } else {
            Intent(context, WidgetConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                data = Uri.parse("abutorab://widget/now_next_config/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
        }
        return PendingIntent.getActivity(
            context,
            appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
