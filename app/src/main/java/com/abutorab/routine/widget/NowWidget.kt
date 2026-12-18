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
import com.abutorab.routine.ui.theme.DarkAppColors
import com.abutorab.routine.ui.theme.LightAppColors
import java.util.Calendar

private const val OUTDATED_THRESHOLD_MILLIS = 3L * 24L * 60L * 60L * 1000L

class NowWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NowWidget()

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
        WidgetUpdater.cancelScheduled(context)
    }
}

class NowWidget : GlanceAppWidget() {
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
        val isOutdated = lastSuccessMillis > 0L && (now.timeInMillis - lastSuccessMillis) > OUTDATED_THRESHOLD_MILLIS

        val state = teacher?.let { buildWidgetModel(entries, it, now, language) }

        val tapIntent = if (teacher != null) {
            Intent(appContext, MainActivity::class.java).apply {
                action = ACTION_OPEN_WIDGET_TEACHER
                data = Uri.parse("abutorab://widget/teacher/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_TEACHER, teacher)
                putExtra(EXTRA_OPEN_TODAY, true)
            }
        } else {
            Intent(appContext, WidgetConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                data = Uri.parse("abutorab://widget/config/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
        }

        provideContent {
            NowWidgetContent(
                teacher = teacher,
                state = state,
                language = language,
                strings = strings,
                isOutdated = isOutdated,
                tapIntent = tapIntent
            )
        }
    }

    companion object {
        const val EXTRA_OPEN_TEACHER = "open_teacher"
        const val EXTRA_OPEN_TODAY = "open_today"
        const val ACTION_OPEN_WIDGET_TEACHER = "com.abutorab.routine.ACTION_OPEN_WIDGET_TEACHER"
    }
}

@Composable
private fun NowWidgetContent(
    teacher: String?,
    state: WidgetState?,
    language: Language,
    strings: AppStrings,
    isOutdated: Boolean,
    tapIntent: Intent
) {
    val surfaceBg = ColorProvider(day = LightAppColors.surface, night = DarkAppColors.surface)
    val breakBg = ColorProvider(day = LightAppColors.breakSurface, night = DarkAppColors.breakSurface)
    val raisedBg = ColorProvider(day = LightAppColors.dayColumn, night = DarkAppColors.raised)
    val primaryColor = ColorProvider(day = LightAppColors.primary, night = DarkAppColors.primary)
    val onPrimaryColor = ColorProvider(day = Color.White, night = DarkAppColors.primaryDeep)
    val textPrimaryColor = ColorProvider(day = LightAppColors.textPrimary, night = DarkAppColors.textPrimary)
    val textSecondaryColor = ColorProvider(day = LightAppColors.textSecondary, night = DarkAppColors.textSecondary)
    val accentColor = ColorProvider(day = LightAppColors.accent, night = DarkAppColors.accent)
    val dangerColor = ColorProvider(day = LightAppColors.danger, night = DarkAppColors.danger)

    val cardBg = if (state is WidgetState.Break) breakBg else surfaceBg

    val stateLabel = when (state) {
        is WidgetState.Now -> strings.widgetStateNow
        is WidgetState.Next -> strings.widgetStateNext
        is WidgetState.Free -> strings.widgetStateFree
        is WidgetState.Break -> strings.widgetStateBreak
        is WidgetState.SchoolOver -> strings.widgetStateDone
        is WidgetState.NoClassToday -> strings.widgetStateNoClass
        null -> strings.widgetStateNoClass
    }

    val badgeBg: ColorProvider = when (state) {
        is WidgetState.Now -> primaryColor
        is WidgetState.Next -> raisedBg
        is WidgetState.Break -> accentColor
        else -> raisedBg
    }

    val badgeTextColor: ColorProvider = when (state) {
        is WidgetState.Now -> onPrimaryColor
        is WidgetState.Next -> primaryColor
        is WidgetState.Break -> onPrimaryColor
        else -> textSecondaryColor
    }

    val bottomTimeText: String = when (state) {
        is WidgetState.Now -> state.timeRange
        is WidgetState.Next -> state.timeRange
        is WidgetState.Free -> strings.widgetUntil(state.untilTime)
        is WidgetState.Break -> strings.widgetUntil(state.untilTime)
        is WidgetState.SchoolOver -> state.nextTimeRange.orEmpty()
        is WidgetState.NoClassToday -> ""
        null -> ""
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
        // Top bar: small teacher code + state label pill
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = teacher ?: "",
                style = TextStyle(
                    color = textSecondaryColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )

            Box(
                modifier = GlanceModifier
                    .background(badgeBg)
                    .cornerRadius(6.dp)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stateLabel,
                    style = TextStyle(
                        color = badgeTextColor,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }

        // Middle: main content
        Column(
            modifier = GlanceModifier
                .fillMaxWidth()
                .defaultWeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (state) {
                is WidgetState.Now -> {
                    Text(
                        text = state.lesson.classCode,
                        style = TextStyle(
                            color = primaryColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = state.lesson.subject,
                        style = TextStyle(
                            color = textPrimaryColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }

                is WidgetState.Next -> {
                    Text(
                        text = state.lesson.classCode,
                        style = TextStyle(
                            color = textPrimaryColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = state.lesson.subject,
                        style = TextStyle(
                            color = primaryColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2
                    )
                }

                is WidgetState.Free -> {
                    Text(
                        text = state.nextLesson.classCode,
                        style = TextStyle(
                            color = textPrimaryColor,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = "${strings.widgetStateNext}: ${state.nextLesson.subject}",
                        style = TextStyle(
                            color = textSecondaryColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        maxLines = 2
                    )
                }

                is WidgetState.Break -> {
                    Text(
                        text = strings.tableBreakHeader,
                        style = TextStyle(
                            color = textPrimaryColor,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(2.dp))
                    Text(
                        text = state.timeRange,
                        style = TextStyle(
                            color = textSecondaryColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        maxLines = 1
                    )
                }

                is WidgetState.SchoolOver -> {
                    val nextDay = state.nextDay
                    val nextLesson = state.nextLesson
                    if (nextDay != null && nextLesson != null) {
                        Text(
                            text = "${displayShortDay(nextDay, language)} · ${nextLesson.classCode}",
                            style = TextStyle(
                                color = textPrimaryColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = nextLesson.subject,
                            style = TextStyle(
                                color = textSecondaryColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 2
                        )
                    } else {
                        Text(
                            text = strings.widgetNoUpcomingClass,
                            style = TextStyle(
                                color = textPrimaryColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 2
                        )
                    }
                }

                is WidgetState.NoClassToday -> {
                    Text(
                        text = strings.widgetNoClassesToday,
                        style = TextStyle(
                            color = textPrimaryColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 2
                    )
                    val weekendLabel = when (state.dayOfWeek) {
                        Calendar.FRIDAY -> if (language == Language.BN) "শুক্রবার" else "Friday"
                        Calendar.SATURDAY -> if (language == Language.BN) "শনিবার" else "Saturday"
                        else -> {
                            val d = state.dayOfWeek + 1
                            if (d in 2..6) displayDay(d, language) else null
                        }
                    }
                    if (weekendLabel != null) {
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = weekendLabel,
                            style = TextStyle(
                                color = textSecondaryColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            maxLines = 1
                        )
                    }
                }

                null -> {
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

        // Bottom row: time range + optional Outdated label
        if (bottomTimeText.isNotEmpty() || isOutdated) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = bottomTimeText,
                    style = TextStyle(
                        color = if (state is WidgetState.Now) primaryColor else textSecondaryColor,
                        fontSize = 11.sp,
                        fontWeight = if (state is WidgetState.Now) FontWeight.Bold else FontWeight.Medium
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
                }
            }
        }
    }
}
