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
    val classesChipText: String?,
    val outdatedText: String?,
    val centerMessage: String?,
    val subMessage: String?,
    val visibleRows: List<TodayWidgetRow>
)

object TodayWidgetRenderer {

    const val HEADER_HEIGHT_DP = 50
    const val ROW_HEIGHT_DP = 33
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
        val dayDateLabel = if (dayLabel.isNotBlank()) "$dayLabel · $dateLabel" else dateLabel
        val outdatedText = if (isOutdated && hasSavedData && !teacher.isNullOrBlank()) {
            strings.widgetOutdated
        } else {
            null
        }

        if (teacher.isNullOrBlank()) {
            return TodayWidgetViewData(
                teacherLabel = "",
                dayDateLabel = dayDateLabel,
                classesChipText = null,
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
                classesChipText = null,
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
                classesChipText = null,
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
        val classCount = model.rows.count { it.slotType == TimelineSlotType.LESSON }

        return TodayWidgetViewData(
            teacherLabel = teacher,
            dayDateLabel = dayDateLabel,
            classesChipText = strings.widgetTodayClassesChip(classCount),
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

        if (!data.classesChipText.isNullOrEmpty()) {
            views.setTextViewText(R.id.widget_today_chip, data.classesChipText)
            views.setViewVisibility(R.id.widget_today_chip, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_today_chip, View.GONE)
        }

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
            val lastIndex = data.visibleRows.lastIndex
            data.visibleRows.forEachIndexed { index, row ->
                val rowViews = buildRowViews(
                    context = context,
                    row = row,
                    strings = strings,
                    pendingIntent = pendingIntent,
                    showDivider = index < lastIndex
                )
                views.addView(R.id.widget_today_rows, rowViews)
            }
        }

        return views
    }

    private fun buildRowViews(
        context: Context,
        row: TodayWidgetRow,
        strings: AppStrings,
        pendingIntent: PendingIntent,
        showDivider: Boolean
    ): RemoteViews {
        val rowViews = RemoteViews(context.packageName, R.layout.widget_today_row)
        rowViews.setOnClickPendingIntent(R.id.widget_today_row_root, pendingIntent)

        // Row background (XML colour resources only)
        val bgRes = when {
            row.isNow -> R.color.widget_now_bg
            row.slotType == TimelineSlotType.BREAK -> R.color.widget_break
            else -> 0
        }
        rowViews.setInt(R.id.widget_today_row_root, "setBackgroundResource", bgRes)

        // Left 4dp rounded status bar per state
        val barRes = when {
            row.isNow -> R.drawable.widget_today_bar_now
            row.slotType == TimelineSlotType.BREAK -> R.drawable.widget_today_bar_break
            row.slotType == TimelineSlotType.FREE || row.isDone -> R.drawable.widget_today_bar_done
            else -> R.drawable.widget_today_bar_next
        }
        rowViews.setInt(R.id.widget_today_row_bar, "setBackgroundResource", barRes)

        // Start time (12sp bold) with XML-only colour variants
        val isDimRow = row.isDone || row.slotType == TimelineSlotType.FREE || row.slotType == TimelineSlotType.BREAK
        rowViews.setViewVisibility(R.id.widget_today_row_time_now, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_time_next, View.GONE)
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
                rowViews.setTextViewText(R.id.widget_today_row_time_next, row.startTime)
                rowViews.setViewVisibility(R.id.widget_today_row_time_next, View.VISIBLE)
            }
        }

        // Center content (13sp: lessons bold class + medium subject; break & free normal weight secondary)
        rowViews.setViewVisibility(R.id.widget_today_row_lesson_now, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_lesson_next, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_lesson_done, View.GONE)
        rowViews.setViewVisibility(R.id.widget_today_row_plain_text, View.GONE)
        when (row.slotType) {
            TimelineSlotType.BREAK -> {
                rowViews.setTextViewText(R.id.widget_today_row_plain_text, strings.tableBreakHeader)
                rowViews.setViewVisibility(R.id.widget_today_row_plain_text, View.VISIBLE)
            }
            TimelineSlotType.FREE -> {
                rowViews.setTextViewText(R.id.widget_today_row_plain_text, strings.widgetTodayFreePeriod)
                rowViews.setViewVisibility(R.id.widget_today_row_plain_text, View.VISIBLE)
            }
            TimelineSlotType.LESSON -> {
                val classCode = row.classCode.orEmpty()
                val subject = row.subject.orEmpty()
                val subjectVis = if (subject.isNotEmpty()) View.VISIBLE else View.GONE
                when {
                    row.isNow -> {
                        rowViews.setTextViewText(R.id.widget_today_row_class_now, classCode)
                        rowViews.setTextViewText(R.id.widget_today_row_subject_now, subject)
                        rowViews.setViewVisibility(R.id.widget_today_row_subject_now, subjectVis)
                        rowViews.setViewVisibility(R.id.widget_today_row_lesson_now, View.VISIBLE)
                    }
                    row.isDone -> {
                        rowViews.setTextViewText(R.id.widget_today_row_class_done, classCode)
                        rowViews.setTextViewText(R.id.widget_today_row_subject_done, subject)
                        rowViews.setViewVisibility(R.id.widget_today_row_subject_done, subjectVis)
                        rowViews.setViewVisibility(R.id.widget_today_row_lesson_done, View.VISIBLE)
                    }
                    else -> {
                        rowViews.setTextViewText(R.id.widget_today_row_class_next, classCode)
                        rowViews.setTextViewText(R.id.widget_today_row_subject_next, subject)
                        rowViews.setViewVisibility(R.id.widget_today_row_subject_next, subjectVis)
                        rowViews.setViewVisibility(R.id.widget_today_row_lesson_next, View.VISIBLE)
                    }
                }
            }
        }

        // Right-aligned end time (11sp secondary, or bold primary "now · HH:MM")
        if (row.isNow) {
            rowViews.setViewVisibility(R.id.widget_today_row_end, View.GONE)
            rowViews.setTextViewText(R.id.widget_today_row_end_now, strings.widgetTodayNowUntil(row.endTime))
            rowViews.setViewVisibility(R.id.widget_today_row_end_now, View.VISIBLE)
        } else {
            rowViews.setViewVisibility(R.id.widget_today_row_end_now, View.GONE)
            rowViews.setTextViewText(R.id.widget_today_row_end, row.endTime)
            rowViews.setViewVisibility(R.id.widget_today_row_end, View.VISIBLE)
        }

        rowViews.setViewVisibility(
            R.id.widget_today_row_divider,
            if (showDivider) View.VISIBLE else View.GONE
        )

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
