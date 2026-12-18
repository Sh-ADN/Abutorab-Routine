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
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.itemsIndexed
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
import com.abutorab.routine.TimelineSlotType
import com.abutorab.routine.appStrings
import com.abutorab.routine.data.RoutineRepository
import com.abutorab.routine.displayDay
import com.abutorab.routine.displayShortDay
import com.abutorab.routine.formatTimelineDate
import com.abutorab.routine.ui.theme.DarkAppColors
import com.abutorab.routine.ui.theme.LightAppColors
import java.util.Calendar

private const val TODAY_OUTDATED_THRESHOLD_MILLIS = 3L * 24L * 60L * 60L * 1000L

class TodayWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayWidget()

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

class TodayWidget : GlanceAppWidget() {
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
            (now.timeInMillis - lastSuccessMillis) > TODAY_OUTDATED_THRESHOLD_MILLIS

        val dayLabel = formatTodayHeaderDay(now, language)
        val dateLabel = formatTimelineDate(now, language)
        val model = teacher?.let { buildTodayWidgetModel(entries, it, now, language) }

        val tapIntent = if (teacher != null) {
            Intent(appContext, MainActivity::class.java).apply {
                action = NowWidget.ACTION_OPEN_WIDGET_TEACHER
                data = Uri.parse("abutorab://widget/today/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(NowWidget.EXTRA_OPEN_TEACHER, teacher)
                putExtra(NowWidget.EXTRA_OPEN_TODAY, true)
            }
        } else {
            Intent(appContext, WidgetConfigActivity::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_CONFIGURE
                data = Uri.parse("abutorab://widget/today_config/$appWidgetId")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
        }

        provideContent {
            TodayWidgetContent(
                teacher = teacher,
                dayLabel = dayLabel,
                dateLabel = dateLabel,
                model = model,
                language = language,
                strings = strings,
                isOutdated = isOutdated,
                tapIntent = tapIntent
            )
        }
    }
}

private fun formatTodayHeaderDay(now: Calendar, language: Language): String {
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
private fun TodayWidgetContent(
    teacher: String?,
    dayLabel: String,
    dateLabel: String,
    model: TodayWidgetModel?,
    language: Language,
    strings: AppStrings,
    isOutdated: Boolean,
    tapIntent: Intent
) {
    val surfaceBg = ColorProvider(day = LightAppColors.surface, night = DarkAppColors.surface)
    val breakBg = ColorProvider(day = LightAppColors.breakSurface, night = DarkAppColors.breakSurface)
    val highlightRowBg = ColorProvider(day = LightAppColors.dayColumn, night = DarkAppColors.raised)
    val rowBg = ColorProvider(day = LightAppColors.raised, night = DarkAppColors.primaryDeep)
    val freeRowBg = ColorProvider(day = LightAppColors.page, night = DarkAppColors.page)
    val primaryColor = ColorProvider(day = LightAppColors.primary, night = DarkAppColors.primary)
    val onPrimaryColor = ColorProvider(day = Color.White, night = DarkAppColors.primaryDeep)
    val textPrimaryColor = ColorProvider(day = LightAppColors.textPrimary, night = DarkAppColors.textPrimary)
    val textSecondaryColor = ColorProvider(day = LightAppColors.textSecondary, night = DarkAppColors.textSecondary)
    val accentTextColor = ColorProvider(day = LightAppColors.accentText, night = DarkAppColors.accentText)
    val dangerColor = ColorProvider(day = LightAppColors.danger, night = DarkAppColors.danger)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .background(surfaceBg)
            .cornerRadius(16.dp)
            .padding(12.dp)
    ) {
        // Header: teacher, day, date + optional Outdated note
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .clickable(actionStartActivity(tapIntent))
                .padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val headerTitle = if (!teacher.isNullOrBlank()) {
                "$teacher · $dayLabel, $dateLabel"
            } else {
                "$dayLabel, $dateLabel"
            }
            Text(
                text = headerTitle,
                style = TextStyle(
                    color = primaryColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            if (isOutdated) {
                Spacer(modifier = GlanceModifier.width(6.dp))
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

        when {
            model == null -> {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .clickable(actionStartActivity(tapIntent)),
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

            model.isWeekend || model.rows.isEmpty() -> {
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(freeRowBg)
                        .cornerRadius(12.dp)
                        .clickable(actionStartActivity(tapIntent))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = strings.widgetNoClassesToday,
                        style = TextStyle(
                            color = textPrimaryColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = dayLabel,
                        style = TextStyle(
                            color = textSecondaryColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                    val nextDay = model.nextSchoolDay
                    val nextLesson = model.nextSchoolLesson
                    if (nextDay != null && nextLesson != null) {
                        Spacer(modifier = GlanceModifier.height(8.dp))
                        val timeSuffix = model.nextSchoolStartTime?.let { " · $it" } ?: ""
                        Text(
                            text = "${strings.nextSchoolDay}: ${displayShortDay(nextDay, language)} · ${nextLesson.classCode} · ${nextLesson.subject}$timeSuffix",
                            style = TextStyle(
                                color = primaryColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            maxLines = 2
                        )
                    }
                }
            }

            else -> {
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .cornerRadius(12.dp)
                ) {
                    LazyColumn(
                        modifier = GlanceModifier.fillMaxSize()
                    ) {
                        itemsIndexed(
                            items = model.rows,
                            itemId = { _, row -> row.periodNum.toLong() }
                        ) { index, row ->
                            Column(modifier = GlanceModifier.fillMaxWidth()) {
                                TodayWidgetRowCard(
                                    row = row,
                                    strings = strings,
                                    highlightRowBg = highlightRowBg,
                                    rowBg = rowBg,
                                    freeRowBg = freeRowBg,
                                    breakBg = breakBg,
                                    primaryColor = primaryColor,
                                    onPrimaryColor = onPrimaryColor,
                                    textPrimaryColor = textPrimaryColor,
                                    textSecondaryColor = textSecondaryColor,
                                    accentTextColor = accentTextColor,
                                    tapIntent = tapIntent
                                )
                                if (index < model.rows.lastIndex) {
                                    Spacer(modifier = GlanceModifier.height(4.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodayWidgetRowCard(
    row: TodayWidgetRow,
    strings: AppStrings,
    highlightRowBg: ColorProvider,
    rowBg: ColorProvider,
    freeRowBg: ColorProvider,
    breakBg: ColorProvider,
    primaryColor: ColorProvider,
    onPrimaryColor: ColorProvider,
    textPrimaryColor: ColorProvider,
    textSecondaryColor: ColorProvider,
    accentTextColor: ColorProvider,
    tapIntent: Intent
) {
    val isFree = row.slotType == TimelineSlotType.FREE
    val isBreak = row.slotType == TimelineSlotType.BREAK
    val bg = when {
        row.isNow -> highlightRowBg
        isBreak -> breakBg
        isFree -> freeRowBg
        else -> rowBg
    }

    val timePrimaryColor = when {
        row.isNow -> primaryColor
        row.isDone || isFree -> textSecondaryColor
        else -> textPrimaryColor
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(bg)
            .cornerRadius(10.dp)
            .clickable(actionStartActivity(tapIntent))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (row.isNow) {
            Box(
                modifier = GlanceModifier
                    .width(4.dp)
                    .height(24.dp)
                    .background(primaryColor)
                    .cornerRadius(2.dp)
            ) {}
            Spacer(modifier = GlanceModifier.width(6.dp))
        }

        Column(
            modifier = GlanceModifier.width(44.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = row.startTime,
                style = TextStyle(
                    color = timePrimaryColor,
                    fontSize = 11.sp,
                    fontWeight = if (row.isNow || !isFree) FontWeight.Bold else FontWeight.Medium
                ),
                maxLines = 1
            )
            Text(
                text = row.endTime,
                style = TextStyle(
                    color = textSecondaryColor,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Normal
                ),
                maxLines = 1
            )
        }

        Spacer(modifier = GlanceModifier.width(8.dp))

        Column(
            modifier = GlanceModifier.defaultWeight(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (row.slotType) {
                TimelineSlotType.LESSON -> {
                    val mainText = listOfNotNull(row.classCode, row.subject)
                        .filter { it.isNotBlank() }
                        .joinToString(" · ")
                    Text(
                        text = mainText,
                        style = TextStyle(
                            color = if (row.isDone) textSecondaryColor else textPrimaryColor,
                            fontSize = 12.sp,
                            fontWeight = if (row.isNow) FontWeight.Bold else FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }

                TimelineSlotType.FREE -> {
                    Text(
                        text = strings.widgetStateFree,
                        style = TextStyle(
                            color = textSecondaryColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        maxLines = 1
                    )
                }

                TimelineSlotType.BREAK -> {
                    Text(
                        text = strings.tableBreakHeader,
                        style = TextStyle(
                            color = if (row.isDone) textSecondaryColor else accentTextColor,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1
                    )
                }
            }
        }

        if (row.isNow) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Box(
                modifier = GlanceModifier
                    .background(primaryColor)
                    .cornerRadius(6.dp)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = strings.widgetStateNow,
                    style = TextStyle(
                        color = onPrimaryColor,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        } else if (row.isNext) {
            Spacer(modifier = GlanceModifier.width(6.dp))
            Text(
                text = strings.widgetStateNext,
                style = TextStyle(
                    color = primaryColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1
            )
        }
    }
}
