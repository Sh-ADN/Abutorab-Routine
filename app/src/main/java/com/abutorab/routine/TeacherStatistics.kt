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

private data class DayStats(val day: Int, val classCount: Int, val gaps: Int)

@Composable
fun TeacherStatistics(entries: List<RoutineEntry>) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)
    val reduceMotion = rememberReduceMotion()
    var expanded by remember { mutableStateOf(false) }

    val totalClasses = entries.size
    var totalMinutes = 0
    entries.forEach { entry ->
        totalMinutes += if (entry.period == 1) 45 else 40
    }
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    val totalTeachingHoursStr = strings.teachingHoursValue(hours, minutes)
    val uniqueClasses = entries.map { it.className.split("-")[0].trim() }.distinct().size
    val uniqueSubjects = entries.flatMap { entry ->
        val subjectStr = entry.subject
        val subjects = if (subjectStr.endsWith("-1 & 2")) {
            val base = subjectStr.removeSuffix("-1 & 2")
            listOf("$base-1", "$base-2")
        } else {
            listOf(subjectStr)
        }
        subjects.map { "${it}-${entry.className.trim()}" }
    }.distinct().size

    val daysCount = daysConfig.size
    val averageClasses = if (daysCount > 0) String.format(Locale.US, "%.1f", totalClasses.toFloat() / daysCount) else "0"

    val dayStatsList = daysConfig.map { (dayValue, _) ->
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

    val busiestDayEntry = dayStatsList.maxWithOrNull(compareBy({ it.classCount }, { -it.gaps }))
    val leastBusyDayEntry = dayStatsList.minWithOrNull(compareBy({ it.classCount }, { -it.gaps }))

    val busiestWeekdayStr = busiestDayEntry?.let { stats ->
        strings.weekdayClassesValue(displayDay(stats.day, language), stats.classCount)
    } ?: strings.notAvailable
    val leastBusyWeekdayStr = leastBusyDayEntry?.let { stats ->
        strings.weekdayClassesValue(displayDay(stats.day, language), stats.classCount)
    } ?: strings.notAvailable

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 200),
        label = "statsChevronRotation"
    )
    val stateLabel = if (expanded) strings.expandedState else strings.collapsedState
    val actionLabel = if (expanded) strings.collapseDesc else strings.expandDesc

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Spacing.md),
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
                            value = formatNumber(totalClasses, language),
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
                            label = strings.statUniqueSubjectsLabel,
                            value = formatNumber(uniqueSubjects, language),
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
                            value = formatNumber(uniqueClasses, language),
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
                        value = formatDecimal(averageClasses, language),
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
    Column(
        modifier = modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs)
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
            modifier = Modifier.weight(1f),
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
        Text(
            text = value,
            style = typeScale.pageTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = appColors.textPrimary,
            textAlign = TextAlign.End
        )
    }
}
