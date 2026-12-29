package com.abutorab.routine

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.theme.AppTypeScale
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

enum class TeacherSubTab { TODAY, WEEK }

enum class TimelineSlotType { LESSON, FREE, BREAK }

enum class TimelineSlotStatus { NONE, DONE, NOW, NEXT, UPCOMING }

data class TimelineLesson(
    val className: String,
    val subject: String,
    val teacherCodes: List<String> = emptyList()
)

data class TimelineItem(
    val periodNum: Int,
    val periodName: String,
    val startTime: String,
    val endTime: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val slotType: TimelineSlotType,
    val lessons: List<TimelineLesson>,
    val status: TimelineSlotStatus,
    val remainingMinutes: Int? = null
)

fun buildDayTimeline(
    entries: List<RoutineEntry>,
    teacher: String,
    day: Int,
    nowMinutes: Int?
): List<TimelineItem> {
    if (day !in 2..6) return emptyList()

    val rawItems = periodsConfig.map { p ->
        val range = p.time.split("-")
        val startStr = range[0]
        val endStr = range[1]
        val startMin = parseToMinutesHelper(startStr)
        val endMin = parseToMinutesHelper(endStr)

        if (p.num == -1) {
            TimelineItem(
                periodNum = -1,
                periodName = p.name,
                startTime = startStr,
                endTime = endStr,
                startMinutes = startMin,
                endMinutes = endMin,
                slotType = TimelineSlotType.BREAK,
                lessons = emptyList(),
                status = TimelineSlotStatus.NONE,
                remainingMinutes = null
            )
        } else {
            val matching = entries.filter { it.day == day && it.period == p.num && it.teacher == teacher }
            if (matching.isEmpty()) {
                TimelineItem(
                    periodNum = p.num,
                    periodName = p.name,
                    startTime = startStr,
                    endTime = endStr,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    slotType = TimelineSlotType.FREE,
                    lessons = emptyList(),
                    status = TimelineSlotStatus.NONE,
                    remainingMinutes = null
                )
            } else {
                TimelineItem(
                    periodNum = p.num,
                    periodName = p.name,
                    startTime = startStr,
                    endTime = endStr,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    slotType = TimelineSlotType.LESSON,
                    lessons = matching.map { TimelineLesson(it.className, it.subject) },
                    status = TimelineSlotStatus.NONE,
                    remainingMinutes = null
                )
            }
        }
    }

    return applyTimelineStatuses(rawItems, nowMinutes)
}

fun buildClassDayTimeline(
    entries: List<RoutineEntry>,
    className: String,
    day: Int,
    nowMinutes: Int?
): List<TimelineItem> {
    if (day !in 2..6) return emptyList()

    val rawItems = periodsConfig.map { p ->
        val range = p.time.split("-")
        val startStr = range[0]
        val endStr = range[1]
        val startMin = parseToMinutesHelper(startStr)
        val endMin = parseToMinutesHelper(endStr)

        if (p.num == -1) {
            TimelineItem(
                periodNum = -1,
                periodName = p.name,
                startTime = startStr,
                endTime = endStr,
                startMinutes = startMin,
                endMinutes = endMin,
                slotType = TimelineSlotType.BREAK,
                lessons = emptyList(),
                status = TimelineSlotStatus.NONE,
                remainingMinutes = null
            )
        } else {
            val matching = entries.filter {
                it.day == day && it.period == p.num && lessonAppliesToClass(it.className, className)
            }
            if (matching.isEmpty()) {
                TimelineItem(
                    periodNum = p.num,
                    periodName = p.name,
                    startTime = startStr,
                    endTime = endStr,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    slotType = TimelineSlotType.FREE,
                    lessons = emptyList(),
                    status = TimelineSlotStatus.NONE,
                    remainingMinutes = null
                )
            } else {
                val mergedLessons = matching
                    .groupBy { it.subject.trim().lowercase() }
                    .values
                    .map { group ->
                        val subjectName = group.first().subject.trim()
                        val teachers = group
                            .map { it.teacher.trim() }
                            .filter { it.isNotEmpty() }
                            .distinct()
                        TimelineLesson(
                            className = className,
                            subject = subjectName,
                            teacherCodes = teachers
                        )
                    }
                TimelineItem(
                    periodNum = p.num,
                    periodName = p.name,
                    startTime = startStr,
                    endTime = endStr,
                    startMinutes = startMin,
                    endMinutes = endMin,
                    slotType = TimelineSlotType.LESSON,
                    lessons = mergedLessons,
                    status = TimelineSlotStatus.NONE,
                    remainingMinutes = null
                )
            }
        }
    }

    return applyTimelineStatuses(rawItems, nowMinutes)
}

private fun applyTimelineStatuses(
    rawItems: List<TimelineItem>,
    nowMinutes: Int?
): List<TimelineItem> {
    if (nowMinutes == null) {
        return rawItems
    }

    val activeIdx = rawItems.indexOfFirst { nowMinutes in it.startMinutes until it.endMinutes }
    return if (activeIdx != -1) {
        rawItems.mapIndexed { idx, item ->
            when {
                idx < activeIdx -> item.copy(status = TimelineSlotStatus.DONE)
                idx == activeIdx -> item.copy(
                    status = TimelineSlotStatus.NOW,
                    remainingMinutes = item.endMinutes - nowMinutes
                )
                idx == activeIdx + 1 -> item.copy(status = TimelineSlotStatus.NEXT)
                else -> item.copy(status = TimelineSlotStatus.UPCOMING)
            }
        }
    } else {
        val nextIdx = rawItems.indexOfFirst { nowMinutes < it.startMinutes }
        if (nextIdx != -1) {
            rawItems.mapIndexed { idx, item ->
                when {
                    idx < nextIdx -> item.copy(status = TimelineSlotStatus.DONE)
                    idx == nextIdx -> item.copy(status = TimelineSlotStatus.NEXT)
                    else -> item.copy(status = TimelineSlotStatus.UPCOMING)
                }
            }
        } else {
            rawItems.map { it.copy(status = TimelineSlotStatus.DONE) }
        }
    }
}

fun getCalendarForDay(selectedDay: Int, nowCal: Calendar): Calendar {
    val dayCal = nowCal.clone() as Calendar
    val todayDow = nowCal.get(Calendar.DAY_OF_WEEK)
    val diffDays = when (todayDow) {
        Calendar.FRIDAY -> 2 + (selectedDay - 2)
        Calendar.SATURDAY -> 1 + (selectedDay - 2)
        else -> {
            val todayRoutineDay = todayDow + 1
            selectedDay - todayRoutineDay
        }
    }
    dayCal.add(Calendar.DAY_OF_MONTH, diffDays)
    return dayCal
}

private fun Modifier.dashedBorder(
    width: Dp,
    color: Color,
    cornerRadius: Dp,
    dashLength: Dp = 8.dp,
    gapLength: Dp = 6.dp
) = drawBehind {
    val strokeWidth = width.toPx()
    val stroke = Stroke(
        width = strokeWidth,
        pathEffect = PathEffect.dashPathEffect(
            floatArrayOf(dashLength.toPx(), gapLength.toPx()),
            0f
        )
    )
    drawRoundRect(
        color = color,
        topLeft = Offset(strokeWidth / 2, strokeWidth / 2),
        size = Size(size.width - strokeWidth, size.height - strokeWidth),
        cornerRadius = CornerRadius(cornerRadius.toPx()),
        style = stroke
    )
}

private val SUBTAB_TEXT_SIZE = 13.sp
private val SUBTAB_SEGMENT_HORIZONTAL_PADDING = 10.dp
private val SUBTAB_OUTER_BORDER = 1.dp

@Composable
fun measureTeacherSubTabWidth(
    typeScale: AppTypeScale,
    strings: AppStrings
): Dp {
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = remember(typeScale) {
        typeScale.tableMain.copy(
            fontSize = SUBTAB_TEXT_SIZE,
            fontWeight = FontWeight.SemiBold
        )
    }
    return remember(textMeasurer, density, style, strings.subtabDayWise, strings.subtabWeekWise) {
        val dayWidthPx = textMeasurer.measure(
            text = strings.subtabDayWise,
            style = style,
            maxLines = 1,
            softWrap = false
        ).size.width
        val weekWidthPx = textMeasurer.measure(
            text = strings.subtabWeekWise,
            style = style,
            maxLines = 1,
            softWrap = false
        ).size.width
        val maxTextDp = with(density) { maxOf(dayWidthPx, weekWidthPx).toDp() }
        val segmentDp = (maxTextDp + SUBTAB_SEGMENT_HORIZONTAL_PADDING * 2).coerceAtLeast(48.dp)
        // Include 1dp outer border on each side and 2dp safety margin against subpixel rounding
        segmentDp * 2 + SUBTAB_OUTER_BORDER * 2 + 2.dp
    }
}

@Composable
fun TeacherSubTabBar(
    selectedSubTab: TeacherSubTab,
    onSubTabSelected: (TeacherSubTab) -> Unit,
    modifier: Modifier = Modifier,
    fixedWidth: Dp? = null,
    minHeight: Dp = 48.dp
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val reduceMotion = rememberReduceMotion()
    val density = LocalDensity.current

    val tabs = listOf(
        TeacherSubTab.TODAY to strings.subtabDayWise,
        TeacherSubTab.WEEK to strings.subtabWeekWise
    )
    val selectedIndex = if (selectedSubTab == TeacherSubTab.TODAY) 0 else 1
    var rowHeightPx by remember { mutableStateOf(0) }
    val indicatorHeight = with(density) { rowHeightPx.toDp() }.coerceAtLeast(minHeight)

    val widthModifier = if (fixedWidth != null) {
        Modifier.width(fixedWidth)
    } else {
        Modifier.fillMaxWidth()
    }

    BoxWithConstraints(
        modifier = modifier
            .then(widthModifier)
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(Radii.control))
            .background(appColors.surface)
            .border(BorderStroke(SUBTAB_OUTER_BORDER, appColors.border), RoundedCornerShape(Radii.control))
    ) {
        val segmentWidth = maxWidth / 2

        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * selectedIndex,
            animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
            label = "subtabIndicatorOffset"
        )

        Box(
            modifier = Modifier
                .offset(x = indicatorOffset)
                .width(segmentWidth)
                .height(indicatorHeight)
                .padding(3.dp)
                .clip(RoundedCornerShape(Radii.control - 2.dp))
                .background(appColors.primary)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .onSizeChanged { rowHeightPx = it.height }
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { (tab, title) ->
                val isSelected = tab == selectedSubTab
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else appColors.textSecondary,
                    animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
                    label = "subtabTextColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = minHeight)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSubTabSelected(tab) }
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = typeScale.tableMain.copy(
                            fontSize = SUBTAB_TEXT_SIZE,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = textColor,
                        textAlign = TextAlign.Center,
                        maxLines = if (fixedWidth != null) 1 else Int.MAX_VALUE,
                        softWrap = fixedWidth == null,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

@Composable
fun DayStrip(
    selectedDay: Int,
    onDaySelected: (Int) -> Unit,
    countsByDay: Map<Int, Int>,
    modifier: Modifier = Modifier,
    showCounts: Boolean = true
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val reduceMotion = rememberReduceMotion()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
    ) {
        daysConfig.forEach { (dayVal, _) ->
            val isSelected = dayVal == selectedDay
            val count = countsByDay[dayVal] ?: 0

            val animatedBorderColor by animateColorAsState(
                targetValue = if (isSelected) appColors.primary else appColors.border,
                animationSpec = if (reduceMotion) snap() else tween(150),
                label = "dayChipBorder"
            )
            val animatedBgColor by animateColorAsState(
                targetValue = if (isSelected) appColors.raised else appColors.surface,
                animationSpec = if (reduceMotion) snap() else tween(150),
                label = "dayChipBg"
            )

            val dayDescription = if (showCounts) {
                "${displayDay(dayVal, language)}: ${strings.classesCount(count)}"
            } else {
                displayDay(dayVal, language)
            }

            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = { onDaySelected(dayVal) }
                    )
                    .semantics {
                        contentDescription = dayDescription
                        selected = isSelected
                    },
                shape = RoundedCornerShape(Radii.control),
                color = animatedBgColor,
                border = BorderStroke(if (isSelected) 2.dp else 1.dp, animatedBorderColor)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = Spacing.sm, horizontal = 2.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = displayShortDay(dayVal, language),
                        style = typeScale.tableMain.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (isSelected) appColors.primary else appColors.textPrimary,
                        textAlign = TextAlign.Center
                    )
                    if (showCounts) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatNumber(count, language),
                            style = typeScale.label.copy(
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) appColors.primary else appColors.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TodayTimelineView(
    relevantEntries: List<RoutineEntry>,
    teacher: String,
    modifier: Modifier = Modifier,
    isClassMode: Boolean = false
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }

    var currentTime by remember { mutableStateOf(SchoolClock.now()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(10000L) // 10 seconds
            currentTime = SchoolClock.now()
        }
    }

    val defaultDay = remember { SchoolClock.dayNumber(currentTime) ?: 2 }
    var selectedDay by remember(teacher) { mutableStateOf(defaultDay) }

    val countsByDay = remember(relevantEntries) {
        daysConfig.associate { (dayVal, _) ->
            dayVal to relevantEntries.count { it.day == dayVal }
        }
    }

    val isWeekend = currentTime.get(Calendar.DAY_OF_WEEK) in listOf(Calendar.FRIDAY, Calendar.SATURDAY)
    val isNextSchoolDay = isWeekend && selectedDay == 2
    val dayCal = remember(selectedDay, currentTime) { getCalendarForDay(selectedDay, currentTime) }
    val dayCount = countsByDay[selectedDay] ?: 0

    val isToday = SchoolClock.dayNumber(currentTime) == selectedDay
    val nowMinutes = if (isToday) SchoolClock.minutesSinceMidnight(currentTime) else null

    val timelineItems = remember(relevantEntries, teacher, selectedDay, nowMinutes, isClassMode) {
        if (isClassMode) {
            buildClassDayTimeline(relevantEntries, teacher, selectedDay, nowMinutes)
        } else {
            buildDayTimeline(relevantEntries, teacher, selectedDay, nowMinutes)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        DayStrip(
            selectedDay = selectedDay,
            onDaySelected = { selectedDay = it },
            countsByDay = countsByDay,
            showCounts = !isClassMode
        )

        Spacer(modifier = Modifier.height(Spacing.sm))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            if (isNextSchoolDay) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = appColors.primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, appColors.primary.copy(alpha = 0.40f))
                ) {
                    Text(
                        text = strings.nextSchoolDay,
                        style = typeScale.tableMeta.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = appColors.primary,
                        modifier = Modifier.padding(horizontal = Spacing.sm, vertical = 2.dp)
                    )
                }
            }
            val captionText = if (isClassMode) {
                "${displayDay(selectedDay, language)}, ${formatTimelineDate(dayCal, language)}"
            } else {
                "${displayDay(selectedDay, language)}, ${formatTimelineDate(dayCal, language)} · ${strings.classesCount(dayCount)}"
            }
            Text(
                text = captionText,
                style = typeScale.label.copy(fontWeight = FontWeight.Medium),
                color = appColors.textSecondary
            )
        }

        Spacer(modifier = Modifier.height(Spacing.sm))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            timelineItems.forEach { item ->
                TimelineRowItem(
                    item = item,
                    language = language,
                    strings = strings,
                    isClassMode = isClassMode
                )
            }
        }
    }
}

@Composable
private fun TimelineRowItem(
    item: TimelineItem,
    language: Language,
    strings: AppStrings,
    isClassMode: Boolean = false
) {
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }

    val rowSemantics = remember(item, language, strings, isClassMode) {
        val periodText = if (item.periodNum == -1) strings.tableBreakHeader else displayPeriodName(item.periodNum, language)
        val timeText = "${displayPeriodTime(item.startTime, language)} - ${displayPeriodTime(item.endTime, language)}"
        when (item.slotType) {
            TimelineSlotType.LESSON -> {
                val lessonContent = item.lessons.joinToString(", ") {
                    if (isClassMode) {
                        val subjectText = displaySubject(it.subject, language)
                        if (it.teacherCodes.isNotEmpty()) {
                            "$subjectText, ${it.teacherCodes.joinToString("/")}"
                        } else {
                            subjectText
                        }
                    } else {
                        "${displayClass(it.className, language)} ${displaySubject(it.subject, language)}"
                    }
                }
                val stateText = when (item.status) {
                    TimelineSlotStatus.NOW -> ", ${item.remainingMinutes?.let { strings.timelineStateNow(it) } ?: ""}"
                    TimelineSlotStatus.DONE -> ", ${strings.timelineStateDone}"
                    TimelineSlotStatus.NEXT -> ", ${strings.timelineStateNext}"
                    else -> ""
                }
                "$periodText, $timeText: $lessonContent$stateText"
            }
            TimelineSlotType.FREE -> {
                val stateText = when (item.status) {
                    TimelineSlotStatus.NOW -> ", ${item.remainingMinutes?.let { strings.timelineStateNow(it) } ?: ""}"
                    TimelineSlotStatus.DONE -> ", ${strings.timelineStateDone}"
                    TimelineSlotStatus.NEXT -> ", ${strings.timelineStateNext}"
                    else -> ""
                }
                "$periodText, $timeText: ${strings.timelineFreePeriod}$stateText"
            }
            TimelineSlotType.BREAK -> {
                val breakUntilText = strings.timelineBreakUntil(displayPeriodTime(item.endTime, language))
                val nowSuffix = if (item.status == TimelineSlotStatus.NOW && item.remainingMinutes != null) {
                    ", ${strings.minutesLeft(item.remainingMinutes)}"
                } else ""
                "${strings.tableBreakHeader}, $timeText: $breakUntilText$nowSuffix"
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics { contentDescription = rowSemantics },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.width(62.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = displayPeriodTime(item.startTime, language),
                style = typeScale.tableMain.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = if (language == Language.BN) null else "tnum"
                ),
                color = if (item.status == TimelineSlotStatus.DONE) appColors.textSecondary else appColors.textPrimary
            )
            Text(
                text = displayPeriodTime(item.endTime, language),
                style = typeScale.tableMeta.copy(
                    fontFeatureSettings = if (language == Language.BN) null else "tnum"
                ),
                color = appColors.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(Spacing.sm))

        val isNow = item.status == TimelineSlotStatus.NOW
        val isDone = item.status == TimelineSlotStatus.DONE
        val isBreak = item.slotType == TimelineSlotType.BREAK
        val isFree = item.slotType == TimelineSlotType.FREE

        val cardBg = when {
            isNow -> appColors.primary.copy(alpha = 0.10f)
            isBreak -> appColors.breakSurface
            else -> appColors.surface
        }

        val borderModifier = when {
            isFree -> Modifier.dashedBorder(1.dp, appColors.borderStrong, Radii.table)
            isNow -> Modifier.border(1.dp, appColors.primary.copy(alpha = 0.40f), RoundedCornerShape(Radii.table))
            item.status == TimelineSlotStatus.NEXT -> Modifier.border(1.dp, appColors.primary.copy(alpha = 0.60f), RoundedCornerShape(Radii.table))
            else -> Modifier.border(1.dp, appColors.border, RoundedCornerShape(Radii.table))
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 56.dp)
                .clip(RoundedCornerShape(Radii.table))
                .background(cardBg)
                .then(borderModifier)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                if (isNow) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(4.dp)
                            .background(appColors.primary)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm),
                    verticalArrangement = Arrangement.Center
                ) {
                    val titleColor = if (isDone) appColors.textSecondary else appColors.textPrimary

                    when (item.slotType) {
                        TimelineSlotType.LESSON -> {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                item.lessons.forEach { lesson ->
                                    if (isClassMode) {
                                        val subjectText = displaySubject(lesson.subject, language)
                                        val line = buildAnnotatedString {
                                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                                append(subjectText)
                                            }
                                            if (lesson.teacherCodes.isNotEmpty()) {
                                                append(" · ")
                                                append(lesson.teacherCodes.joinToString("/"))
                                            }
                                        }
                                        Text(
                                            text = line,
                                            style = typeScale.tableMain,
                                            color = titleColor
                                        )
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
                                        ) {
                                            Text(
                                                text = displayClass(lesson.className, language),
                                                style = typeScale.tableMain.copy(fontWeight = FontWeight.SemiBold),
                                                color = titleColor
                                            )
                                            Text(
                                                text = displaySubject(lesson.subject, language),
                                                style = typeScale.tableMain,
                                                color = titleColor
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        TimelineSlotType.FREE -> {
                            Text(
                                text = strings.timelineFreePeriod,
                                style = typeScale.tableMain.copy(fontWeight = FontWeight.Medium),
                                color = appColors.textSecondary
                            )
                        }
                        TimelineSlotType.BREAK -> {
                            Text(
                                text = strings.tableBreakHeader,
                                style = typeScale.tableMain.copy(fontWeight = FontWeight.SemiBold),
                                color = titleColor
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
                    ) {
                        val periodLabel = if (item.periodNum == -1) strings.tableBreakHeader else displayPeriodName(item.periodNum, language)
                        Text(
                            text = periodLabel,
                            style = typeScale.tableMeta,
                            color = appColors.textSecondary
                        )

                        if (item.status != TimelineSlotStatus.NONE) {
                            Text(
                                text = "·",
                                style = typeScale.tableMeta,
                                color = if (isNow) appColors.primary else appColors.textSecondary
                            )

                            when (item.status) {
                                TimelineSlotStatus.DONE -> {
                                    Text(
                                        text = strings.timelineStateDone,
                                        style = typeScale.tableMeta,
                                        color = appColors.textSecondary
                                    )
                                }
                                TimelineSlotStatus.NOW -> {
                                    val nowLabel = item.remainingMinutes?.let { strings.timelineStateNow(it) } ?: "Now"
                                    Text(
                                        text = nowLabel,
                                        style = typeScale.tableMeta.copy(fontWeight = FontWeight.Bold),
                                        color = appColors.primary
                                    )
                                }
                                TimelineSlotStatus.NEXT -> {
                                    Text(
                                        text = strings.timelineStateNext,
                                        style = typeScale.tableMeta.copy(fontWeight = FontWeight.SemiBold),
                                        color = appColors.primary
                                    )
                                }
                                TimelineSlotStatus.UPCOMING -> {
                                    if (isBreak) {
                                        Text(
                                            text = strings.timelineBreakUntil(displayPeriodTime(item.endTime, language)),
                                            style = typeScale.tableMeta,
                                            color = appColors.textSecondary
                                        )
                                    }
                                }
                                TimelineSlotStatus.NONE -> {}
                            }
                        } else if (isBreak) {
                            Text(
                                text = "·",
                                style = typeScale.tableMeta,
                                color = appColors.textSecondary
                            )
                            Text(
                                text = strings.timelineBreakUntil(displayPeriodTime(item.endTime, language)),
                                style = typeScale.tableMeta,
                                color = appColors.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
