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
import java.util.Calendar

/** Shared intent extras/action kept under the original name so MainActivity remains unchanged. */
object NowWidget {
    const val EXTRA_OPEN_TEACHER = "open_teacher"
    const val EXTRA_OPEN_TODAY = "open_today"
    const val ACTION_OPEN_WIDGET_TEACHER = "com.abutorab.routine.ACTION_OPEN_WIDGET_TEACHER"
}

enum class NowWidgetPill {
    NOW,
    NEXT,
    FREE,
    BREAK,
    DONE,
    NO_CLASS,
    NONE
}

data class NowWidgetViewData(
    val teacherLabel: String,
    val pill: NowWidgetPill,
    val pillText: String,
    val isBreakBackground: Boolean,
    val usePrimaryTitle: Boolean,
    val title: String,
    val subtitle: String,
    val message: String,
    val usePrimaryTime: Boolean,
    val timeText: String,
    val outdatedText: String?
)

object NowWidgetRenderer {
    const val OUTDATED_THRESHOLD_MILLIS = 3L * 24L * 60L * 60L * 1000L

    fun isRoutineOutdated(lastSuccessMillis: Long, nowMillis: Long): Boolean =
        lastSuccessMillis > 0L && (nowMillis - lastSuccessMillis) > OUTDATED_THRESHOLD_MILLIS

    fun buildViewData(
        teacher: String?,
        hasSavedData: Boolean,
        state: WidgetState?,
        language: Language,
        strings: AppStrings,
        isOutdated: Boolean
    ): NowWidgetViewData {
        val outdatedText = if (isOutdated && hasSavedData) strings.widgetOutdated else null

        if (teacher.isNullOrBlank()) {
            return NowWidgetViewData(
                teacherLabel = "",
                pill = NowWidgetPill.NONE,
                pillText = "",
                isBreakBackground = false,
                usePrimaryTitle = false,
                title = "",
                subtitle = "",
                message = strings.widgetConfigurePrompt,
                usePrimaryTime = false,
                timeText = "",
                outdatedText = null
            )
        }

        if (!hasSavedData) {
            return NowWidgetViewData(
                teacherLabel = teacher,
                pill = NowWidgetPill.NO_CLASS,
                pillText = strings.widgetStateNoClass,
                isBreakBackground = false,
                usePrimaryTitle = false,
                title = "",
                subtitle = "",
                message = strings.widgetNoSavedDataTitle,
                usePrimaryTime = false,
                timeText = "",
                outdatedText = null
            )
        }

        return when (state) {
            is WidgetState.Now -> NowWidgetViewData(
                teacherLabel = teacher,
                pill = NowWidgetPill.NOW,
                pillText = strings.widgetStateNow,
                isBreakBackground = false,
                usePrimaryTitle = true,
                title = state.lesson.classCode,
                subtitle = state.lesson.subject,
                message = "",
                usePrimaryTime = true,
                timeText = state.timeRange,
                outdatedText = outdatedText
            )

            is WidgetState.Next -> NowWidgetViewData(
                teacherLabel = teacher,
                pill = NowWidgetPill.NEXT,
                pillText = strings.widgetStateNext,
                isBreakBackground = false,
                usePrimaryTitle = false,
                title = state.lesson.classCode,
                subtitle = state.lesson.subject,
                message = "",
                usePrimaryTime = false,
                timeText = state.timeRange,
                outdatedText = outdatedText
            )

            is WidgetState.Free -> NowWidgetViewData(
                teacherLabel = teacher,
                pill = NowWidgetPill.FREE,
                pillText = strings.widgetStateFree,
                isBreakBackground = false,
                usePrimaryTitle = false,
                title = state.nextLesson.classCode,
                subtitle = "${strings.widgetStateNext}: ${state.nextLesson.subject}",
                message = "",
                usePrimaryTime = false,
                timeText = strings.widgetUntil(state.untilTime),
                outdatedText = outdatedText
            )

            is WidgetState.Break -> NowWidgetViewData(
                teacherLabel = teacher,
                pill = NowWidgetPill.BREAK,
                pillText = strings.widgetStateBreak,
                isBreakBackground = true,
                usePrimaryTitle = false,
                title = strings.tableBreakHeader,
                subtitle = state.timeRange,
                message = "",
                usePrimaryTime = false,
                timeText = strings.widgetUntil(state.untilTime),
                outdatedText = outdatedText
            )

            is WidgetState.SchoolOver -> {
                val nextDay = state.nextDay
                val nextLesson = state.nextLesson
                if (nextDay != null && nextLesson != null) {
                    NowWidgetViewData(
                        teacherLabel = teacher,
                        pill = NowWidgetPill.DONE,
                        pillText = strings.widgetStateDone,
                        isBreakBackground = false,
                        usePrimaryTitle = false,
                        title = "${displayShortDay(nextDay, language)} · ${nextLesson.classCode}",
                        subtitle = nextLesson.subject,
                        message = "",
                        usePrimaryTime = false,
                        timeText = state.nextTimeRange.orEmpty(),
                        outdatedText = outdatedText
                    )
                } else {
                    NowWidgetViewData(
                        teacherLabel = teacher,
                        pill = NowWidgetPill.DONE,
                        pillText = strings.widgetStateDone,
                        isBreakBackground = false,
                        usePrimaryTitle = false,
                        title = "",
                        subtitle = "",
                        message = strings.widgetNoUpcomingClass,
                        usePrimaryTime = false,
                        timeText = "",
                        outdatedText = outdatedText
                    )
                }
            }

            is WidgetState.NoClassToday -> {
                val dayLabel = when (state.dayOfWeek) {
                    Calendar.FRIDAY -> if (language == Language.BN) "শুক্রবার" else "Friday"
                    Calendar.SATURDAY -> if (language == Language.BN) "শনিবার" else "Saturday"
                    else -> {
                        val d = state.dayOfWeek + 1
                        if (d in 2..6) displayDay(d, language) else ""
                    }
                }
                NowWidgetViewData(
                    teacherLabel = teacher,
                    pill = NowWidgetPill.NO_CLASS,
                    pillText = strings.widgetStateNoClass,
                    isBreakBackground = false,
                    usePrimaryTitle = false,
                    title = "",
                    subtitle = dayLabel,
                    message = strings.widgetNoClassesToday,
                    usePrimaryTime = false,
                    timeText = "",
                    outdatedText = outdatedText
                )
            }

            null -> NowWidgetViewData(
                teacherLabel = teacher,
                pill = NowWidgetPill.NO_CLASS,
                pillText = strings.widgetStateNoClass,
                isBreakBackground = false,
                usePrimaryTitle = false,
                title = "",
                subtitle = "",
                message = strings.widgetNoSavedDataTitle,
                usePrimaryTime = false,
                timeText = "",
                outdatedText = null
            )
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
        val isOutdated = isRoutineOutdated(lastSuccessMillis, now.timeInMillis)
        val state = if (!teacher.isNullOrBlank() && hasSavedData) {
            buildWidgetModel(entries!!, teacher, now, language)
        } else {
            null
        }
        val data = buildViewData(
            teacher = teacher,
            hasSavedData = hasSavedData,
            state = state,
            language = language,
            strings = strings,
            isOutdated = isOutdated
        )

        val views = RemoteViews(context.packageName, R.layout.widget_now)

        views.setInt(
            R.id.widget_now_root,
            "setBackgroundResource",
            if (data.isBreakBackground) R.drawable.widget_bg_break else R.drawable.widget_bg
        )

        views.setTextViewText(R.id.widget_now_teacher, data.teacherLabel)

        val pillViews = listOf(
            NowWidgetPill.NOW to R.id.widget_now_pill_now,
            NowWidgetPill.NEXT to R.id.widget_now_pill_next,
            NowWidgetPill.FREE to R.id.widget_now_pill_free,
            NowWidgetPill.BREAK to R.id.widget_now_pill_break,
            NowWidgetPill.DONE to R.id.widget_now_pill_done,
            NowWidgetPill.NO_CLASS to R.id.widget_now_pill_no_class
        )
        pillViews.forEach { (pillType, viewId) ->
            if (data.pill == pillType && data.pillText.isNotEmpty()) {
                views.setTextViewText(viewId, data.pillText)
                views.setViewVisibility(viewId, View.VISIBLE)
            } else {
                views.setViewVisibility(viewId, View.GONE)
            }
        }

        if (data.title.isNotEmpty()) {
            if (data.usePrimaryTitle) {
                views.setTextViewText(R.id.widget_now_title_primary, data.title)
                views.setViewVisibility(R.id.widget_now_title_primary, View.VISIBLE)
                views.setViewVisibility(R.id.widget_now_title, View.GONE)
            } else {
                views.setTextViewText(R.id.widget_now_title, data.title)
                views.setViewVisibility(R.id.widget_now_title, View.VISIBLE)
                views.setViewVisibility(R.id.widget_now_title_primary, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_now_title_primary, View.GONE)
            views.setViewVisibility(R.id.widget_now_title, View.GONE)
        }

        if (data.message.isNotEmpty()) {
            views.setTextViewText(R.id.widget_now_message, data.message)
            views.setViewVisibility(R.id.widget_now_message, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_now_message, View.GONE)
        }

        if (data.subtitle.isNotEmpty()) {
            views.setTextViewText(R.id.widget_now_subtitle, data.subtitle)
            views.setViewVisibility(R.id.widget_now_subtitle, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_now_subtitle, View.GONE)
        }

        val hasTime = data.timeText.isNotEmpty()
        val hasOutdated = !data.outdatedText.isNullOrEmpty()
        if (hasTime || hasOutdated) {
            views.setViewVisibility(R.id.widget_now_footer, View.VISIBLE)
            if (hasTime) {
                if (data.usePrimaryTime) {
                    views.setTextViewText(R.id.widget_now_time_primary, data.timeText)
                    views.setViewVisibility(R.id.widget_now_time_primary, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_now_time, View.GONE)
                } else {
                    views.setTextViewText(R.id.widget_now_time, data.timeText)
                    views.setViewVisibility(R.id.widget_now_time, View.VISIBLE)
                    views.setViewVisibility(R.id.widget_now_time_primary, View.GONE)
                }
            } else {
                views.setViewVisibility(R.id.widget_now_time_primary, View.GONE)
                views.setViewVisibility(R.id.widget_now_time, View.GONE)
            }
            if (hasOutdated) {
                views.setTextViewText(R.id.widget_now_outdated, data.outdatedText)
                views.setViewVisibility(R.id.widget_now_outdated, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_now_outdated, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_now_footer, View.GONE)
        }

        val pendingIntent = buildTapPendingIntent(context, appWidgetId, teacher)
        views.setOnClickPendingIntent(R.id.widget_now_root, pendingIntent)

        return views
    }

    private fun buildTapPendingIntent(
        context: Context,
        appWidgetId: Int,
        teacher: String?
    ): PendingIntent {
        val intent = if (!teacher.isNullOrBlank()) {
            Intent(context, MainActivity::class.java).apply {
                action = NowWidget.ACTION_OPEN_WIDGET_TEACHER
                data = Uri.parse("abutorab://widget/teacher/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NowWidget.EXTRA_OPEN_TEACHER, teacher)
                putExtra(NowWidget.EXTRA_OPEN_TODAY, true)
            }
        } else {
            Intent(context, WidgetConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                data = Uri.parse("abutorab://widget/config/$appWidgetId")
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
