package com.abutorab.routine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.LocalAppColors
import java.util.Calendar

data class PeriodHeader(val num: Int, val name: String, val time: String)

val daysConfig = listOf(2 to "Sunday", 3 to "Monday", 4 to "Tuesday", 5 to "Wednesday", 6 to "Thursday")
val periodsConfig = listOf(
    PeriodHeader(1, "1st Period", "10:26-11:10"),
    PeriodHeader(2, "2nd Period", "11:11-11:50"),
    PeriodHeader(3, "3rd Period", "11:51-12:30"),
    PeriodHeader(4, "4th Period", "12:31-01:10"),
    PeriodHeader(-1, "Tiffin Break", "01:11-02:00"),
    PeriodHeader(5, "5th Period", "02:01-02:40"),
    PeriodHeader(6, "6th Period", "02:41-03:20"),
    PeriodHeader(7, "7th Period", "03:21-04:00")
)

fun parseToMinutesHelper(timeStr: String): Int {
    val parts = timeStr.split(":")
    if (parts.size != 2) return 0
    var h = parts[0].toInt()
    val m = parts[1].toInt()
    if (h in 1..8) h += 12 // Map 01:xx PM to 13:xx
    return h * 60 + m
}

fun getInitialPeriodNum(calendar: Calendar = Calendar.getInstance()): Int {
    val currentMin = calendar.get(Calendar.HOUR_OF_DAY) * 60 + calendar.get(Calendar.MINUTE)
    for (p in periodsConfig) {
        if (p.num == -1) continue
        val range = p.time.split("-")
        if (range.size == 2) {
            val startMin = parseToMinutesHelper(range[0])
            val endMin = parseToMinutesHelper(range[1])
            if (currentMin in startMin..endMin || currentMin < startMin) {
                return p.num
            }
        }
    }
    return 1
}

internal val DAY_COLUMN_WIDTH = 100.dp
internal val PERIOD_COLUMN_WIDTH = 110.dp
internal val TIFFIN_COLUMN_WIDTH = 50.dp
internal val HEADER_HEIGHT = 56.dp
internal val TABLE_WIDTH = 920.dp

internal fun parseRoutineMinutes(timeStr: String): Int {
    val parts = timeStr.split(":")
    if (parts.size != 2) return 0
    var h = parts[0].toInt()
    val m = parts[1].toInt()
    if (h in 1..8) h += 12 // Map 01:xx PM to 13:xx
    return h * 60 + m
}

internal fun isRoutinePeriodActive(timeStr: String, currentTime: Calendar): Boolean {
    val range = timeStr.split("-")
    if (range.size != 2) return false
    val startMin = parseRoutineMinutes(range[0])
    val endMin = parseRoutineMinutes(range[1])
    val currentMin = currentTime.get(Calendar.HOUR_OF_DAY) * 60 + currentTime.get(Calendar.MINUTE)
    return currentMin in startMin..endMin
}

internal fun getRoutineRemainingMins(timeStr: String, currentTime: Calendar): Int {
    val range = timeStr.split("-")
    if (range.size != 2) return 0
    val endMin = parseRoutineMinutes(range[1])
    val currentMin = currentTime.get(Calendar.HOUR_OF_DAY) * 60 + currentTime.get(Calendar.MINUTE)
    return maxOf(0, endMin - currentMin)
}

internal fun isRoutineDayActive(dayValue: Int, currentTime: Calendar): Boolean {
    return (currentTime.get(Calendar.DAY_OF_WEEK) + 1) == dayValue
}

@Composable
fun RoutineTable(
    entries: List<RoutineEntry>,
    allEntries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    currentTime: Calendar = Calendar.getInstance(),
    rowHeightsPx: List<Int> = emptyList(),
    onHeaderHeightMeasured: (Int) -> Unit = {},
    onRowHeightMeasured: (Int, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val density = LocalDensity.current
    val language = LocalLanguage.current
    val strings = appStrings(language)

    Column(
        modifier = modifier.background(appColors.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
                .background(appColors.tableHeader)
                .onSizeChanged { onHeaderHeightMeasured(it.height) }
        ) {
            HeaderCell(
                text = strings.tableDayHeader,
                width = DAY_COLUMN_WIDTH,
                modifier = Modifier.fillMaxHeight()
            )
            periodsConfig.forEach { p ->
                if (p.num == -1) {
                    HeaderCell(
                        text = strings.tableBreakHeader,
                        width = TIFFIN_COLUMN_WIDTH,
                        isTiffin = true,
                        isActive = isRoutinePeriodActive(p.time, currentTime),
                        modifier = Modifier.fillMaxHeight()
                    )
                } else {
                    HeaderCell(
                        text = displayPeriodName(p.num, language),
                        width = PERIOD_COLUMN_WIDTH,
                        isActive = isRoutinePeriodActive(p.time, currentTime),
                        time = displayPeriodTime(p.time, language),
                        modifier = Modifier.fillMaxHeight()
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                daysConfig.forEachIndexed { rowIndex, (dayValue, _) ->
                    val activeDay = isRoutineDayActive(dayValue, currentTime)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                            .onSizeChanged { onRowHeightMeasured(rowIndex, it.height) }
                    ) {
                        DayCell(
                            text = displayDay(dayValue, language),
                            width = DAY_COLUMN_WIDTH,
                            isActive = activeDay,
                            modifier = Modifier
                                .fillMaxHeight()
                                .heightIn(min = 80.dp)
                        )

                        periodsConfig.forEach { p ->
                            if (p.num == -1) {
                                Spacer(
                                    modifier = Modifier
                                        .width(TIFFIN_COLUMN_WIDTH)
                                        .fillMaxHeight()
                                )
                            } else {
                                val activePeriod = isRoutinePeriodActive(p.time, currentTime)
                                val cellDisplay = getCellDisplay(entries, dayValue, p.num, mode, query, language)
                                val activeCell = activePeriod && activeDay
                                val remMins = if (activeCell) getRoutineRemainingMins(p.time, currentTime) else null
                                PeriodCell(
                                    cellDisplay = cellDisplay,
                                    width = PERIOD_COLUMN_WIDTH,
                                    height = 80.dp,
                                    isActive = activeCell,
                                    remainingMins = remMins,
                                    dayName = displayDay(dayValue, language),
                                    periodName = displayPeriodName(p.num, language),
                                    timeRange = displayPeriodTime(p.time, language)
                                )
                            }
                        }
                    }
                }
            }

            val tiffinPeriod = periodsConfig.first { it.num == -1 }
            val activeTiffin = isRoutinePeriodActive(tiffinPeriod.time, currentTime)
            val tiffinRemMins = if (activeTiffin) getRoutineRemainingMins(tiffinPeriod.time, currentTime) else null
            val totalRowsHeightPx = rowHeightsPx.sum()
            val totalRowsHeightDp = with(density) {
                if (totalRowsHeightPx > 0) totalRowsHeightPx.toDp() else 80.dp * daysConfig.size
            }
            Box(modifier = Modifier.padding(start = 540.dp)) {
                TiffinBreakCell(
                    width = TIFFIN_COLUMN_WIDTH,
                    totalHeight = totalRowsHeightDp,
                    isActive = activeTiffin,
                    remainingMins = tiffinRemMins
                )
            }
        }
    }
}
