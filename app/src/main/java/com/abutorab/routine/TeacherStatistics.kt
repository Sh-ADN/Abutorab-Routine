package com.abutorab.routine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.theme.LocalAppColors
import java.util.Locale

private data class DayStats(val day: Int, val classCount: Int, val gaps: Int)
private data class StatTileItem(val icon: ImageVector, val label: String, val value: String)

@Composable
fun TeacherStatistics(entries: List<RoutineEntry>) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified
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

    val tiles = listOf(
        StatTileItem(Icons.Filled.MenuBook, strings.statTotalClassesLabel, formatNumber(totalClasses, language)),
        StatTileItem(Icons.Filled.Schedule, strings.statTotalTeachingHoursLabel, totalTeachingHoursStr),
        StatTileItem(Icons.Filled.LibraryBooks, strings.statUniqueSubjectsLabel, formatNumber(uniqueSubjects, language)),
        StatTileItem(Icons.Filled.School, strings.statUniqueClassesLabel, formatNumber(uniqueClasses, language)),
        StatTileItem(Icons.Filled.TrendingUp, strings.statAverageClassesLabel, formatDecimal(averageClasses, language)),
        StatTileItem(Icons.Filled.EventAvailable, strings.statBusiestWeekdayLabel, busiestWeekdayStr),
        StatTileItem(Icons.Filled.EventNote, strings.statLeastBusyWeekdayLabel, leastBusyWeekdayStr)
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.BarChart,
                    contentDescription = null,
                    tint = appColors.headingAccent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.teacherStatisticsTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = appColors.headingAccent,
                    lineHeight = bnLineHeight,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) strings.collapseDesc else strings.expandDesc,
                    tint = appColors.headingAccent
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(),
                exit = shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    tiles.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { item ->
                                StatTile(
                                    item = item,
                                    bnLineHeight = bnLineHeight,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    item: StatTileItem,
    bnLineHeight: TextUnit,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val appColors = LocalAppColors.current

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = appColors.teacherText,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = bnLineHeight
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = item.value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = if (language == Language.BN) 1.4.em else 24.sp
            )
        }
    }
}
