package com.abutorab.routine.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.abutorab.routine.AppStrings
import com.abutorab.routine.Language
import com.abutorab.routine.MainActivity
import com.abutorab.routine.SchoolClock
import com.abutorab.routine.appStrings
import com.abutorab.routine.data.RoutineRepository
import com.abutorab.routine.displayDay
import com.abutorab.routine.displayShortDay
import com.abutorab.routine.formatTimelineDate
import com.abutorab.routine.ui.theme.DarkAppColors
import com.abutorab.routine.ui.theme.LightAppColors
import java.util.Calendar

private const val NOW_NEXT_OUTDATED_THRESHOLD_MILLIS = 3L * 24L * 60L * 60L * 1000L

class NowNextWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowNextWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetUpdater.scheduleNext(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        WidgetPrefs.removeTeachers(context, appWidgetIds)
        WidgetUpdater.scheduleNext(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        WidgetUpdater.scheduleNext(context)
    }
}

class NowNextWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Single

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appContext = context.applicationContext
        val manager = GlanceAppWidgetManager(appContext)
        val appWidgetId = runCatching { manager.getAppWidgetId(id) }
            .getOrDefault(AppWidgetManager.INVALID_APPWIDGET_ID)

        val teacher = if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetPrefs.getTeacher(appContext, appWidgetId)
        } else {
            null
        }

        val appPrefs = appContext.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val language = Language.fromPref(appPrefs.getString("language", Language.EN.prefValue))
        val strings = appStrings(language)

        val repo = RoutineRepository(appContext)
        val entries = runCatching { repo.readCache() }.getOrNull().orEmpty()
        val lastSuccessMillis = repo.lastSuccessMillis()
        val now = SchoolClock.now()
        val isOutdated = lastSuccessMillis > 0L &&
            (now.timeInMillis - lastSuccessMillis) > NOW_NEXT_OUTDATED_THRESHOLD_MILLIS

        val dayLabel = formatHeaderDay(now, language)
        val dateLabel = formatTimelineDate(now, language)
        val state = teacher?.let { buildNowNextWidgetModel(entries, it, now, language) }

        val tapIntent = if (teacher != null) {
            Intent(appContext, MainActivity::class.java).apply {
                action = NowWidget.ACTION_OPEN_WIDGET_TEACHER
                data = Uri.parse("abutorab://widget/now_next/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NowWidget.EXTRA_OPEN_TEACHER, teacher)
                putExtra(NowWidget.EXTRA_OPEN_TODAY, true)
            }
        } else {
            Intent(appContext, WidgetConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                data = Uri.parse("abutorab://widget/now_next_config/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
        }

        provideContent {
            NowNextWidgetContent(
                teacher = teacher,
                dayLabel = dayLabel,
                dateLabel = dateLabel,
                state = state,
                language = language,
                strings = strings,
                isOutdated = isOutdated,
                tapIntent = tapIntent
            )
        }
    }
}

private fun formatHeaderDay(now: Calendar, language: Language): String {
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

@Composable
private fun NowNextWidgetContent(
    teacher: String?,
    dayLabel: String,
    dateLabel: String,
    state: NowNextWidgetState?,
    language: Language,
    strings: AppStrings,
    isOutdated: Boolean,
    tapIntent: Intent
) {
    val surfaceBg = ColorProvider(day = LightAppColors.surface, night = DarkAppColors.surface)
    val breakBg = ColorProvider(day = LightAppColors.breakSurface, night = DarkAppColors.breakSurface)
    val highlightRowBg = ColorProvider(day = LightAppColors.dayColumn, night = DarkAppColors.raised)
    val secondaryRowBg = ColorProvider(day = LightAppColors.raised, night = DarkAppColors.primaryDeep)
    val primaryColor = ColorProvider(day = LightAppColors.primary, night = DarkAppColors.primary)
    val onPrimaryColor = ColorProvider(day = Color.White, night = DarkAppColors.primaryDeep)
    val textPrimaryColor = ColorProvider(day = LightAppColors.textPrimary, night = DarkAppColors.textPrimary)
    val textSecondaryColor = ColorProvider(day = LightAppColors.textSecondary, night = DarkAppColors.textSecondary)
    val accentColor = ColorProvider(day = LightAppColors.accent, night = DarkAppColors.accent)
    val dangerColor = ColorProvider(day = LightAppColors.danger, night = DarkAppColors.danger)

    val isBreak = state is NowNextWidgetState.UpcomingTwo && state.reason == UpcomingReason.BREAK
    val cardBg = if (isBreak) breakBg else surfaceBg

    val headerBadgeText: String? = when (state) {
        is NowNextWidgetState.ActiveNow -> strings.widgetStateNow
        is NowNextWidgetState.UpcomingTwo -> when (state.reason) {
            UpcomingReason.BREAK -> state.untilTime?.let { "${strings.widgetStateBreak} · ${strings.widgetUntil(it)}" }
                ?: strings.widgetStateBreak
            UpcomingReason.FREE -> strings.widgetStateFree
            UpcomingReason.BEFORE_SCHOOL -> strings.widgetStateNext
        }
        is NowNextWidgetState.SchoolOver -> strings.widgetStateDone
        is NowNextWidgetState.NoClassToday -> strings.widgetStateNoClass
        null -> null
    }

    val badgeBg: ColorProvider = when (state) {
        is NowNextWidgetState.ActiveNow -> primaryColor
        is NowNextWidgetState.UpcomingTwo -> if (state.reason == UpcomingReason.BREAK) accentColor else highlightRowBg
        else -> highlightRowBg
    }

    val badgeTextColor: ColorProvider = when (state) {
        is NowNextWidgetState.ActiveNow -> onPrimaryColor
        is NowNextWidgetState.UpcomingTwo -> when (state.reason) {
            UpcomingReason.BREAK -> onPrimaryColor
            UpcomingReason.BEFORE_SCHOOL -> primaryColor
            UpcomingReason.FREE -> textSecondaryColor
        }
        else -> textSecondaryColor
    }

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(cardBg)
            .cornerRadius(16.dp)
            .clickable(actionStartActivity(tapIntent))
            .padding(12.dp)
    ) {
        // Header line: teacher code, day, date (+ Outdated + state badge)
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val headerPrefix = if (!teacher.isNullOrBlank()) {
                "$teacher · $dayLabel, $dateLabel"
            } else {
                "$dayLabel, $dateLabel"
            }
            Text(
                text = headerPrefix,
                style = TextStyle(
                    color = textSecondaryColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )

            if (isOutdated) {
                Text(
                    text = strings.widgetOutdated,
                    style = TextStyle(
                        color = dangerColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
                if (headerBadgeText != null) {
                    Spacer(modifier = GlanceModifier.width(6.dp))
                }
            }

            if (headerBadgeText != null) {
                Box(
                    modifier = GlanceModifier
                        .background(badgeBg)
                        .cornerRadius(6.dp)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = headerBadgeText,
                        style = TextStyle(
                            color = badgeTextColor,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        // Body: two rows
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (state) {
                is NowNextWidgetState.ActiveNow -> {
                    // Row 1: current lesson highlighted with end time
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(highlightRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = GlanceModifier
                                .width(4.dp)
                                .height(24.dp)
                                .background(primaryColor)
                                .cornerRadius(2.dp)
                        ) {}
                        Spacer(modifier = GlanceModifier.width(8.dp))
                        Text(
                            text = "${state.current.lesson.classCode} · ${state.current.lesson.subject}",
                            style = TextStyle(
                                color = textPrimaryColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = strings.widgetUntil(state.current.endTime),
                            style = TextStyle(
                                color = primaryColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.height(6.dp))

                    // Row 2: next lesson with start time
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(secondaryRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val next = state.next
                        if (next != null) {
                            Text(
                                text = "${strings.widgetStateNext} · ",
                                style = TextStyle(
                                    color = textSecondaryColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = "${next.lesson.classCode} · ${next.lesson.subject}",
                                style = TextStyle(
                                    color = textPrimaryColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = next.startTime,
                                style = TextStyle(
                                    color = textSecondaryColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = strings.widgetNoMoreClassesToday,
                                style = TextStyle(
                                    color = textSecondaryColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                is NowNextWidgetState.UpcomingTwo -> {
                    val first = state.lessons.getOrNull(0)
                    val second = state.lessons.getOrNull(1)

                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(secondaryRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (first != null) {
                            Text(
                                text = "${first.lesson.classCode} · ${first.lesson.subject}",
                                style = TextStyle(
                                    color = textPrimaryColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = first.startTime,
                                style = TextStyle(
                                    color = primaryColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = if (isBreak && state.untilTime != null) {
                                    "${strings.tableBreakHeader} · ${strings.widgetUntil(state.untilTime)}"
                                } else {
                                    strings.widgetNoMoreClassesToday
                                },
                                style = TextStyle(
                                    color = textPrimaryColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = GlanceModifier.height(6.dp))

                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(secondaryRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (second != null) {
                            Text(
                                text = "${second.lesson.classCode} · ${second.lesson.subject}",
                                style = TextStyle(
                                    color = textPrimaryColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            Text(
                                text = second.startTime,
                                style = TextStyle(
                                    color = textSecondaryColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = strings.widgetNoMoreClassesToday,
                                style = TextStyle(
                                    color = textSecondaryColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                is NowNextWidgetState.SchoolOver -> {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(secondaryRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.widgetSchoolIsOver,
                            style = TextStyle(
                                color = textPrimaryColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.height(6.dp))

                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(secondaryRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val nextDay = state.nextDay
                        val nextLesson = state.nextLesson
                        if (nextDay != null && nextLesson != null) {
                            Text(
                                text = "${displayShortDay(nextDay, language)} · ${nextLesson.classCode} · ${nextLesson.subject}",
                                style = TextStyle(
                                    color = textPrimaryColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            if (!state.nextStartTime.isNullOrEmpty()) {
                                Spacer(modifier = GlanceModifier.width(6.dp))
                                Text(
                                    text = state.nextStartTime,
                                    style = TextStyle(
                                        color = primaryColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = strings.widgetNoClassesToday,
                                style = TextStyle(
                                    color = textSecondaryColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                is NowNextWidgetState.NoClassToday -> {
                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(secondaryRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.widgetNoClassesToday,
                            style = TextStyle(
                                color = textPrimaryColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }

                    Spacer(modifier = GlanceModifier.height(6.dp))

                    Row(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .background(secondaryRowBg)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val nextDay = state.nextDay
                        val nextLesson = state.nextLesson
                        if (nextDay != null && nextLesson != null) {
                            Text(
                                text = "${displayShortDay(nextDay, language)} · ${nextLesson.classCode} · ${nextLesson.subject}",
                                style = TextStyle(
                                    color = textPrimaryColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                modifier = GlanceModifier.defaultWeight()
                            )
                            if (!state.nextStartTime.isNullOrEmpty()) {
                                Spacer(modifier = GlanceModifier.width(6.dp))
                                Text(
                                    text = state.nextStartTime,
                                    style = TextStyle(
                                        color = primaryColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = strings.widgetStateNoClass,
                                style = TextStyle(
                                    color = textSecondaryColor,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                null -> {
                    Box(
                        modifier = GlanceModifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.widgetConfigurePrompt,
                            style = TextStyle(
                                color = textSecondaryColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}
