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
import com.abutorab.routine.TimelineSlotType
import com.abutorab.routine.appStrings
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.displayShortDay
import com.abutorab.routine.formatTimelineDate
import java.util.Calendar

fun <T> visibleTodayRows(rows: List<T>, currentIndex: Int, capacity: Int): List<T> {
    if (rows.isEmpty() || capacity <= 0) return emptyList()
    if (rows.size <= capacity) return rows
    if (capacity == 1) {
        val index = if (currentIndex in rows.indices) currentIndex else 0
        return listOf(rows[index])
    }
    val start = if (currentIndex in rows.indices) {
        (currentIndex - 1).coerceAtLeast(0).coerceAtMost(rows.size - capacity)
    } else {
        0
    }
    return rows.subList(start, start + capacity)
}

data class TodayWidgetViewData(
    val teacherLabel: String,
    val dayDateLabel: String,
    val outdatedText: String?,
    val centerMessage: String?,
    val subMessage: String?,
    val visibleRows: List<TodayWidgetRow>
)

object TodayWidgetRenderer {

    const val HEADER_HEIGHT_DP = 44
    const val ROW_HEIGHT_DP = 30
    const val DEFAULT_MAX_HEIGHT_DP = 250

    fun computeRowCapacity(
        maxHeightDp: Int,
        headerHeightDp: Int = HEADER_HEIGHT_DP,
        rowHeightDp: Int = ROW_HEIGHT_DP
    ): Int {
        val effectiveHeight = if (maxHeightDp > 0) maxHeightDp else DEFAULT_MAX_HEIGHT_DP
        return ((effectiveHeight - headerHeightDp) / rowHeightDp).coerceAtLeast(1)
    }

    fun buildViewData(
        teacher: String?,
        hasSavedData: Boolean,
        model: TodayWidgetModel?,
        capacity: Int,
        dayLabel: String,
        dateLabel: String,
        language: Language,
        strings: AppStrings,
        isOutdated: Boolean
    ): TodayWidgetViewData {
        val dayDateLabel = if (dayLabel.isNotBlank()) "$dayLabel, $dateLabel" else dateLabel
        val outdatedText = if (isOutdated && hasSavedData && !teacher.isNullOrBlank()) {
            strings.widgetOutdated
        } else {
            null
        }

        if (teacher.isNullOrBlank()) {
            return TodayWidgetViewData(
                teacherLabel = "",
                dayDateLabel = dayDateLabel,
                outdatedText = null,
                centerMessage = strings.widgetConfigurePrompt,
                subMessage = null,
                visibleRows = emptyList()
            )
        }

        if (!hasSavedData || model == null) {
            return TodayWidgetViewData(
                teacherLabel = teacher,
                dayDateLabel = dayDateLabel,
                outdatedText = null,
                centerMessage = strings.widgetNoSavedDataTitle,
                subMessage = null,
                visibleRows = emptyList()
            )
        }

        if (model.isWeekend || !model.hasAnyLesson || model.rows.isEmpty()) {
            val nextDay = model.nextSchoolDay
            val nextLesson = model.nextSchoolLesson
            val subMessage = if (nextDay != null && nextLesson != null) {
                val timePart = model.nextSchoolStartTime?.let { " · $it" }.orEmpty()
                "${displayShortDay(nextDay, language)} · ${nextLesson.classCode} ${nextLesson.subject}$timePart".trim()
            } else {
                null
            }
            return TodayWidgetViewData(
                teacherLabel = teacher,
                dayDateLabel = dayDateLabel,
                outdatedText = outdatedText,
                centerMessage = strings.widgetNoClassesToday,
                subMessage = subMessage,
                visibleRows = emptyList()
            )
        }

        val currentIndex = model.rows.indexOfFirst { it.isNow }.let { nowIdx ->
            if (nowIdx >= 0) nowIdx else model.rows.indexOfFirst { it.isNext }
        }
        val rowsToShow = visibleTodayRows(model.rows, currentIndex, capacity)

        return TodayWidgetViewData(
            teacherLabel = teacher,
            dayDateLabel = dayDateLabel,
            outdatedText = outdatedText,
            centerMessage = null,
            subMessage = null,
            visibleRows = rowsToShow
        )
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

        val maxHeightDp = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            runCatching {
                AppWidgetManager.getInstance(context)
                    .getAppWidgetOptions(appWidgetId)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            }.getOrDefault(0)
        } else {
            0
        }
        val capacity = computeRowCapacity(maxHeightDp)

        val hasSavedData = !entries.isNullOrEmpty()
        val isOutdated = NowWidgetRenderer.isRoutineOutdated(lastSuccessMillis, now.timeInMillis)
        val model = if (!teacher.isNullOrBlank() && hasSavedData) {
            buildTodayWidgetModel(entries!!, teacher, now, language)
        } else {
            null
        }

        val data = buildViewData(
            teacher = teacher,
            hasSavedData = hasSavedData,
            model = model,
            capacity = capacity,
            dayLabel = NowNextWidgetRenderer.formatHeaderDay(now, language),
            dateLabel = formatTimelineDate(now, language),
            language = language,
            strings = strings,
            isOutdated = isOutdated
        )

        val views = RemoteViews(context.packageName, R.layout.widget_today)
        views.setTextViewText(R.id.widget_today_teacher, data.teacherLabel)
        views.setTextViewText(R.id.widget_today_day_date, data.dayDateLabel)

        if (!data.outdatedText.isNullOrEmpty()) {
            views.setTextViewText(R.id.widget_today_outdated, data.outdatedText)
            views.setViewVisibility(R.id.widget_today_outdated, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_today_outdated, View.GONE)
        }

        val pendingIntent = buildTapPendingIntent(context, appWidgetId, teacher)
        views.setOnClickPendingIntent(R.id.widget_today_root, pendingIntent)

        views.removeAllViews(R.id.widget_today_rows)

        if (!data.centerMessage.isNullOrEmpty()) {
            views.setTextViewText(R.id.widget_today_message, data.centerMessage)
            if (!data.subMessage.isNullOrEmpty()) {
                views.setTextViewText(R.id.widget_today_sub_message, data.subMessage)
                views.setViewVisibility(R.id.widget_today_sub_message, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_today_sub_message, View.GONE)
            }
            views.setViewVisibility(R.id.widget_today_message_group, View.VISIBLE)
            views.setViewVisibility(R.id.widget_today_rows, View.GONE)
        } else {
            views.setViewVisibility(R.id.widget_today_message_group, View.GONE)
            views.setViewVisibility(R.id.widget_today_rows, View.VISIBLE)
            for (row in data.visibleRows) {
                val rowViews = buildRowViews(context, row, strings, pendingIntent)
                views.addView(R.id.widget_today_rows, rowViews)
            }
        }

        return views
    }

    private fun buildRowViews(
        context: Context,
        row: TodayWidgetRow,
        strings: AppStrings,
        pendingIntent: PendingIntent
    ): RemoteViews {
        val rowViews = RemoteViews(context.packageName, R.layout.widget_today_row)
        rowViews.setOnClickPendingIntent(R.id.widget_today_row_root, pendingIntent)

        val bgRes = when {
            row.isNow -> R.drawable.widget_row_now_bg
            row.slotType == TimelineSlotType.BREAK -> R.drawable.widget_row_break_bg
            else -> 0
        }
        rowViews.setInt(R.id.widget_today_row_root, "setBackgroundResource", bgRes)
        rowViews.setViewVisibility(
            R.id.widget_today_row_bar,
            if (row.isNow) View.VISIBLE else View.GONE
        )

        // Time column (11sp) with XML-only color variants
        val isDimRow = row.isDone || row.slotType == TimelineSlotType.FREE
        rowViews.setViewVisibility(R.id.widget_today_row_time_now, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_time_normal, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_time_dim, View.GONE)
        when {
            row.isNow -> {
                rowViews.setTextViewText(R.id.widget_today_row_time_now, row.startTime)
                rowViews.setViewVisibility(R.id.widget_today_row_time_now, View.VISIBLE)
            }
            isDimRow -> {
                rowViews.setTextViewText(R.id.widget_today_row_time_dim, row.startTime)
                rowViews.setViewVisibility(R.id.widget_today_row_time_dim, View.VISIBLE)
            }
            else -> {
                rowViews.setTextViewText(R.id.widget_today_row_time_normal, row.startTime)
                rowViews.setViewVisibility(R.id.widget_today_row_time_normal, View.VISIBLE)
            }
        }

        // Content column (14sp)
        rowViews.setViewVisibility(R.id.widget_today_row_lesson_group, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_dim_text, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_break_text, View.GONE)
        when (row.slotType) {
            TimelineSlotType.BREAK -> {
                rowViews.setTextViewText(R.id.widget_today_row_break_text, strings.tableBreakHeader)
                rowViews.setViewVisibility(R.id.widget_today_row_break_text, View.VISIBLE)
            }
            TimelineSlotType.FREE -> {
                rowViews.setTextViewText(R.id.widget_today_row_dim_text, strings.widgetStateFree)
                rowViews.setViewVisibility(R.id.widget_today_row_dim_text, View.VISIBLE)
            }
            TimelineSlotType.LESSON -> {
                val classCode = row.classCode.orEmpty()
                val subject = row.subject.orEmpty()
                if (row.isDone && !row.isNow) {
                    val summary = listOf(classCode, subject).filter { it.isNotEmpty() }.joinToString(" · ")
                    rowViews.setTextViewText(R.id.widget_today_row_dim_text, summary)
                    rowViews.setViewVisibility(R.id.widget_today_row_dim_text, View.VISIBLE)
                } else {
                    rowViews.setTextViewText(R.id.widget_today_row_class, classCode)
                    rowViews.setTextViewText(R.id.widget_today_row_subject, subject)
                    rowViews.setViewVisibility(
                        R.id.widget_today_row_subject,
                        if (subject.isNotEmpty()) View.VISIBLE else View.GONE
                    )
                    rowViews.setViewVisibility(R.id.widget_today_row_lesson_group, View.VISIBLE)
                }
            }
        }

        // Right state mark
        rowViews.setViewVisibility(R.id.widget_today_row_mark_now, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_mark_next, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_mark_break, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_mark_done, View.GONE)
        when {
            row.isNow && row.slotType == TimelineSlotType.BREAK -> {
                rowViews.setTextViewText(R.id.widget_today_row_mark_break, strings.widgetStateBreak)
                rowViews.setViewVisibility(R.id.widget_today_row_mark_break, View.VISIBLE)
            }
            row.isNow -> {
                rowViews.setTextViewText(R.id.widget_today_row_mark_now, strings.widgetStateNow)
                rowViews.setViewVisibility(R.id.widget_today_row_mark_now, View.VISIBLE)
            }
            row.isNext && row.slotType == TimelineSlotType.LESSON -> {
                rowViews.setTextViewText(R.id.widget_today_row_mark_next, strings.widgetStateNext)
                rowViews.setViewVisibility(R.id.widget_today_row_mark_next, View.VISIBLE)
            }
            row.isDone && row.slotType == TimelineSlotType.LESSON -> {
                rowViews.setViewVisibility(R.id.widget_today_row_mark_done, View.VISIBLE)
            }
        }

        return rowViews
    }

    private fun buildTapPendingIntent(
        context: Context,
        appWidgetId: Int,
        teacher: String?
    ): PendingIntent {
        val intent = if (!teacher.isNullOrBlank()) {
            Intent(context, MainActivity::class.java).apply {
                action = NowWidget.ACTION_OPEN_WIDGET_TEACHER
                data = Uri.parse("abutorab://widget/today/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NowWidget.EXTRA_OPEN_TEACHER, teacher)
                putExtra(NowWidget.EXTRA_OPEN_TODAY, true)
            }
        } else {
            Intent(context, WidgetConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                data = Uri.parse("abutorab://widget/today_config/$appWidgetId")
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
