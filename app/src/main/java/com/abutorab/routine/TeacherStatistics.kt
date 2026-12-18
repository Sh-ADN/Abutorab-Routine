package com.abutorab.routine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.theme.AppTypeScale
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion
import java.util.Locale

data class DayStats(val day: Int, val classCount: Int, val gaps: Int)

data class TeacherStats(
    val totalClasses: Int,
    val teachingHours: Int,
    val teachingMinutes: Int,
    val subjectClassCombos: Int,
    val uniqueClasses: Int,
    val averageClassesFormatted: String,
    val busiestDays: List<DayStats>,
    val leastBusyDays: List<DayStats>
)

fun computeTeacherStats(
    entries: List<RoutineEntry>,
    dayValues: List<Int> = daysConfig.map { it.first }
): TeacherStats {
    val totalClasses = entries.size
    var totalMinutes = 0
    entries.forEach { entry ->
        totalMinutes += if (entry.period == 1) 45 else 40
    }
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    val uniqueClasses = entries.map { it.className.split("-")[0].trim() }.distinct().size
    val subjectClassCombos = entries.flatMap { entry ->
        val subjectStr = entry.subject
        val subjects = if (subjectStr.endsWith("-1 & 2")) {
            val base = subjectStr.removeSuffix("-1 & 2")
            listOf("$base-1", "$base-2")
        } else {
            listOf(subjectStr)
        }
        subjects.map { "${it}-${entry.className.trim()}" }
    }.distinct().size

    val daysCount = dayValues.size
    val averageClassesFormatted = if (daysCount > 0) {
        String.format(Locale.US, "%.1f", totalClasses.toFloat() / daysCount)
    } else {
        "0"
    }

    val dayStatsList = dayValues.map { dayValue ->
        val dayEntries = entries.filter { it.day == dayValue }
        val classCount = dayEntries.size
        val periods = dayEntries.map { it.period }.sorted()
        val gaps = if (periods.size > 1) {
            val span = periods.last() - periods.first() + 1
            span - periods.size
        } else {
            0
        }
        DayStats(dayValue, classCount, gaps)
    }

    val maxCount = dayStatsList.maxOfOrNull { it.classCount }
    val minCount = dayStatsList.minOfOrNull { it.classCount }

    val busiestDays = if (maxCount != null) {
        dayStatsList.filter { it.classCount == maxCount }
    } else {
        emptyList()
    }
    val leastBusyDays = if (minCount != null) {
        dayStatsList.filter { it.classCount == minCount }
    } else {
        emptyList()
    }

    return TeacherStats(
        totalClasses = totalClasses,
        teachingHours = hours,
        teachingMinutes = minutes,
        subjectClassCombos = subjectClassCombos,
        uniqueClasses = uniqueClasses,
        averageClassesFormatted = averageClassesFormatted,
        busiestDays = busiestDays,
        leastBusyDays = leastBusyDays
    )
}

fun formatWeekdaySummary(
    days: List<DayStats>,
    language: Language,
    strings: AppStrings = appStrings(language)
): String {
    if (days.isEmpty()) return strings.notAvailable
    val joinedNames = days.joinToString(" · ") { displayDay(it.day, language) }
    return strings.weekdayClassesValue(joinedNames, days.first().classCount)
}

@Composable
fun TeacherStatistics(entries: List<RoutineEntry>) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val reduceMotion = rememberReduceMotion()
    var expanded by remember { mutableStateOf(false) }

    val stats = remember(entries) { computeTeacherStats(entries) }
    val totalTeachingHoursStr = strings.teachingHoursValue(stats.teachingHours, stats.teachingMinutes)
    val busiestWeekdayStr = formatWeekdaySummary(stats.busiestDays, language, strings)
    val leastBusyWeekdayStr = formatWeekdaySummary(stats.leastBusyDays, language, strings)

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 200),
        label = "statsChevronRotation"
    )
    val stateLabel = if (expanded) strings.expandedState else strings.collapsedState
    val actionLabel = if (expanded) strings.collapseDesc else strings.expandDesc

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radii.table),
        color = appColors.surface,
        border = BorderStroke(1.dp, appColors.border)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(Radii.table))
                    .clickable(onClickLabel = actionLabel) { expanded = !expanded }
                    .semantics { stateDescription = stateLabel }
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BarChart,
                    contentDescription = null,
                    tint = appColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(Spacing.sm))
                Text(
                    text = strings.teacherStatisticsTitle,
                    style = typeScale.section,
                    color = appColors.textPrimary,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = appColors.textSecondary,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = if (reduceMotion) EnterTransition.None else expandVertically(),
                exit = if (reduceMotion) ExitTransition.None else shrinkVertically()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = appColors.border)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                    ) {
                        StatGridCell(
                            icon = Icons.Outlined.MenuBook,
                            label = strings.statTotalClassesLabel,
                            value = formatNumber(stats.totalClasses, language),
                            typeScale = typeScale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(appColors.border)
                        )
                        StatGridCell(
                            icon = Icons.Outlined.Schedule,
                            label = strings.statTotalTeachingHoursLabel,
                            value = totalTeachingHoursStr,
                            typeScale = typeScale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = appColors.border)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                    ) {
                        StatGridCell(
                            icon = Icons.Outlined.LibraryBooks,
                            label = strings.statSubjectClassCombosLabel,
                            value = formatNumber(stats.subjectClassCombos, language),
                            typeScale = typeScale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(appColors.border)
                        )
                        StatGridCell(
                            icon = Icons.Outlined.School,
                            label = strings.statUniqueClassesLabel,
                            value = formatNumber(stats.uniqueClasses, language),
                            typeScale = typeScale,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }

                    HorizontalDivider(thickness = 1.dp, color = appColors.border)

                    StatFullWidthRow(
                        icon = Icons.Outlined.TrendingUp,
                        label = strings.statAverageClassesLabel,
                        value = formatDecimal(stats.averageClassesFormatted, language),
                        typeScale = typeScale
                    )

                    HorizontalDivider(thickness = 1.dp, color = appColors.border)

                    StatFullWidthRow(
                        icon = Icons.Outlined.EventAvailable,
                        label = strings.statBusiestWeekdayLabel,
                        value = busiestWeekdayStr,
                        typeScale = typeScale
                    )

                    HorizontalDivider(thickness = 1.dp, color = appColors.border)

                    StatFullWidthRow(
                        icon = Icons.Outlined.EventNote,
                        label = strings.statLeastBusyWeekdayLabel,
                        value = leastBusyWeekdayStr,
                        typeScale = typeScale
                    )
                }
            }
        }
    }
}

@Composable
private fun StatGridCell(
    icon: ImageVector,
    label: String,
    value: String,
    typeScale: AppTypeScale,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val density = LocalDensity.current
    val twoLineMinHeight = remember(typeScale, density) {
        val lineHeightSp = if (typeScale.label.lineHeight.isEm) {
            typeScale.label.fontSize * typeScale.label.lineHeight.value
        } else {
            typeScale.label.lineHeight
        }
        with(density) { (lineHeightSp * 2f).toDp() }
    }
    Column(
        modifier = modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)
    ) {
        Box(
            modifier = Modifier.defaultMinSize(minHeight = twoLineMinHeight),
            contentAlignment = Alignment.TopStart
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = appColors.textSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = typeScale.label,
                    color = appColors.textSecondary
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(Spacing.xs))
        Text(
            text = value,
            style = typeScale.pageTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = appColors.textPrimary
        )
    }
}

@Composable
private fun StatFullWidthRow(
    icon: ImageVector,
    label: String,
    value: String,
    typeScale: AppTypeScale,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier.weight(0.45f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = appColors.textSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = typeScale.label,
                color = appColors.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(Spacing.md))
        Box(
            modifier = Modifier.weight(0.55f),
            contentAlignment = Alignment.CenterEnd
        ) {
            Text(
                text = value,
                style = typeScale.pageTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
                color = appColors.textPrimary,
                textAlign = TextAlign.End
            )
        }
    }
}
