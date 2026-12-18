package com.abutorab.routine

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.DarkAppColors
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion

sealed interface CellDisplay {
    data object Empty : CellDisplay
    data class TeacherEntries(val items: List<TeacherCellItem>) : CellDisplay
    data class ClassEntries(val items: List<ClassCellItem>) : CellDisplay
}

data class TeacherCellItem(val className: String, val subject: String)
data class ClassCellItem(val subject: String, val teachers: String)

@Composable
fun HeaderCell(
    text: String,
    width: Dp,
    isTiffin: Boolean = false,
    isActive: Boolean = false,
    time: String? = null,
    height: Dp = HEADER_HEIGHT,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val isDark = appColors == DarkAppColors
    val reduceMotion = rememberReduceMotion()
    val baseBackgroundColor = when {
        isTiffin && isActive -> lerp(
            appColors.breakSurface,
            appColors.primary,
            if (isDark) 0.16f else 0.08f
        )
        isTiffin -> appColors.breakSurface
        isActive -> appColors.tableHeaderActive
        else -> appColors.tableHeader
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetBackgroundColor = if (isHovered) {
        lerp(baseBackgroundColor, Color.Black, 0.14f)
    } else {
        baseBackgroundColor
    }

    val animatedBackgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
        label = "headerBgColor"
    )

    val language = LocalLanguage.current
    val strings = appStrings(language)
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val textColor = if (isTiffin) appColors.textPrimary else Color.White

    Box(
        modifier = modifier
            .width(width)
            .heightIn(min = height)
            .background(animatedBackgroundColor)
            .border(1.dp, appColors.border)
            .hoverable(interactionSource = interactionSource)
            .then(
                if (isTiffin) {
                    Modifier.clearAndSetSemantics {
                        heading()
                        contentDescription = strings.tableBreakHeader
                    }
                } else {
                    Modifier.semantics(mergeDescendants = true) { heading() }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                color = textColor,
                textAlign = TextAlign.Center,
                style = typeScale.tableMain,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Clip
            )
            if (time != null) {
                Text(
                    text = time,
                    color = textColor.copy(alpha = 0.80f),
                    textAlign = TextAlign.Center,
                    style = typeScale.tableMeta,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Clip
                )
            }
        }
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(appColors.accent)
            )
        }
    }
}

@Composable
fun AdjacentPeriodRow(
    isNext: Boolean,
    entries: List<RoutineEntry>,
    mainClassName: String,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.md),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            modifier = Modifier.widthIn(min = 84.dp)
        ) {
            if (!isNext) {
                Icon(
                    imageVector = Icons.Outlined.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = appColors.textSecondary
                )
            }
            Text(
                text = if (isNext) strings.next else strings.previous,
                style = typeScale.label,
                color = appColors.textSecondary
            )
            if (isNext) {
                Icon(
                    imageVector = Icons.Outlined.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = appColors.textSecondary
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
        ) {
            if (entries.isEmpty()) {
                Text(
                    text = strings.free,
                    style = typeScale.tableMain,
                    color = appColors.textPrimary,
                    textAlign = TextAlign.End
                )
            } else {
                entries.forEach { entry ->
                    val tName = entry.teacher.takeIf { it.isNotBlank() } ?: strings.free
                    val sub = entry.subject.takeIf { it.isNotBlank() }?.let { displaySubject(it, language) } ?: strings.notAvailable
                    val displaySub = sub + if (entry.className != mainClassName) " (${displayClass(entry.className, language)})" else ""
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = tName,
                            style = typeScale.tableMain,
                            color = appColors.textPrimary,
                            textAlign = TextAlign.End
                        )
                        Text(
                            text = displaySub,
                            style = typeScale.label,
                            color = appColors.textSecondary,
                            textAlign = TextAlign.End
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DayCell(
    text: String,
    width: Dp,
    isActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val reduceMotion = rememberReduceMotion()
    val baseOverlayColor = if (isActive) {
        lerp(appColors.dayColumn, appColors.primary, 0.12f)
    } else {
        appColors.dayColumn
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetOverlayColor = if (isHovered) {
        lerp(baseOverlayColor, appColors.textPrimary, 0.08f)
    } else {
        baseOverlayColor
    }

    val animatedOverlayColor by animateColorAsState(
        targetValue = targetOverlayColor,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
        label = "dayCellBgColor"
    )

    val language = LocalLanguage.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }

    Box(
        modifier = modifier
            .width(width)
            .background(animatedOverlayColor)
            .border(1.dp, appColors.border)
            .hoverable(interactionSource = interactionSource)
            .semantics(mergeDescendants = true) { heading() },
        contentAlignment = Alignment.Center
    ) {
        if (isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .width(3.dp)
                    .background(appColors.primary)
            )
        }
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = typeScale.tableMain,
            color = appColors.textPrimary,
            maxLines = Int.MAX_VALUE,
            softWrap = true,
            modifier = Modifier.padding(horizontal = Spacing.xs, vertical = 6.dp)
        )
    }
}

@Composable
fun PeriodCell(
    cellDisplay: CellDisplay,
    width: Dp,
    height: Dp = 80.dp,
    isActive: Boolean = false,
    remainingMins: Int? = null,
    dayName: String = "",
    periodName: String = "",
    timeRange: String = ""
) {
    val appColors = LocalAppColors.current
    val isDark = appColors == DarkAppColors
    val reduceMotion = rememberReduceMotion()
    val baseBackgroundColor = if (isActive) {
        lerp(
            appColors.surface,
            appColors.primary,
            if (isDark) 0.16f else 0.08f
        )
    } else {
        appColors.surface
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetBackgroundColor = if (isHovered) {
        lerp(baseBackgroundColor, appColors.textPrimary, 0.06f)
    } else {
        baseBackgroundColor
    }

    val animatedBackgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
        label = "cellBgColor"
    )

    val language = LocalLanguage.current
    val strings = appStrings(language)
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val cellDescription = remember(cellDisplay, dayName, periodName, timeRange, remainingMins, strings) {
        val minsSuffix = if (remainingMins != null) ", ${strings.minutesLeft(remainingMins)}" else ""
        when (cellDisplay) {
            CellDisplay.Empty ->
                strings.tableEmptyCellDescription(dayName, periodName) + minsSuffix
            is CellDisplay.TeacherEntries -> {
                val summary = cellDisplay.items.joinToString(", ") { "${it.className} ${it.subject}" }
                strings.tableCellDescription(dayName, periodName, timeRange, summary + minsSuffix)
            }
            is CellDisplay.ClassEntries -> {
                val summary = cellDisplay.items.joinToString("; ") { "${it.subject}, ${it.teachers}" }
                strings.tableCellDescription(dayName, periodName, timeRange, summary + minsSuffix)
            }
        }
    }

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .heightIn(min = height)
            .background(animatedBackgroundColor)
            .border(1.dp, appColors.border)
            .then(
                if (isActive) Modifier.padding(2.dp).border(2.dp, appColors.primary) else Modifier
            )
            .hoverable(interactionSource = interactionSource)
            .padding(horizontal = if (isActive) 4.dp else 6.dp, vertical = if (isActive) 4.dp else 6.dp)
            .clearAndSetSemantics {
                contentDescription = cellDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            AnimatedContent(
                targetState = cellDisplay,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val targetIsEmpty = targetState is CellDisplay.Empty
                        val initialIsEmpty = initialState is CellDisplay.Empty
                        if (!targetIsEmpty && initialIsEmpty) {
                            (fadeIn(animationSpec = tween(400, delayMillis = 100)) +
                             scaleIn(initialScale = 0.5f, animationSpec = tween(400, delayMillis = 100)))
                            .togetherWith(
                                fadeOut(animationSpec = tween(200)) +
                                scaleOut(targetScale = 0.5f, animationSpec = tween(200))
                            )
                        } else if (targetIsEmpty) {
                            fadeIn(animationSpec = tween(200))
                            .togetherWith(
                                fadeOut(animationSpec = tween(400)) +
                                scaleOut(targetScale = 1.5f, animationSpec = tween(400))
                            )
                        } else {
                            (slideInVertically(animationSpec = tween(400)) { h -> h } +
                             fadeIn(animationSpec = tween(400)))
                            .togetherWith(
                                slideOutVertically(animationSpec = tween(400)) { h -> -h } +
                                fadeOut(animationSpec = tween(400))
                            )
                        }
                    }
                },
                label = "textAnimation"
            ) { currentDisplay ->
                when (currentDisplay) {
                    CellDisplay.Empty -> {
                        Text(
                            text = "-",
                            textAlign = TextAlign.Center,
                            style = typeScale.tableMainSecondary,
                            color = appColors.textSecondary.copy(alpha = 0.60f)
                        )
                    }
                    is CellDisplay.TeacherEntries -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            currentDisplay.items.forEach { item ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = item.className,
                                        textAlign = TextAlign.Center,
                                        style = typeScale.tableMain.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = appColors.textPrimary,
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true
                                    )
                                    Text(
                                        text = item.subject,
                                        textAlign = TextAlign.Center,
                                        style = typeScale.label.copy(fontWeight = FontWeight.Normal),
                                        color = appColors.textPrimary,
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true
                                    )
                                }
                            }
                        }
                    }
                    is CellDisplay.ClassEntries -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(Spacing.xs)
                        ) {
                            currentDisplay.items.forEach { item ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = item.subject,
                                        textAlign = TextAlign.Center,
                                        style = typeScale.tableMain,
                                        color = appColors.textPrimary,
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true
                                    )
                                    Text(
                                        text = item.teachers,
                                        textAlign = TextAlign.Center,
                                        style = typeScale.label,
                                        color = appColors.primary,
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (remainingMins != null) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = appColors.primary,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = strings.minutesLeft(remainingMins),
                        style = typeScale.tableMeta.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = appColors.primary,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        softWrap = true
                    )
                }
            }
        }
    }
}

@Composable
fun TiffinBreakCell(
    width: Dp,
    totalHeight: Dp,
    isActive: Boolean = false,
    remainingMins: Int? = null
) {
    val appColors = LocalAppColors.current
    val isDark = appColors == DarkAppColors
    val reduceMotion = rememberReduceMotion()
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val baseBackgroundColor = if (isActive) {
        lerp(
            appColors.breakSurface,
            appColors.primary,
            if (isDark) 0.16f else 0.08f
        )
    } else {
        appColors.breakSurface
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetBackgroundColor = if (isHovered) {
        lerp(baseBackgroundColor, appColors.accentText, 0.12f)
    } else {
        baseBackgroundColor
    }

    val animatedBackgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
        label = "tiffinBgColor"
    )

    val breakDescription = if (isActive && remainingMins != null) {
        "${strings.tableBreakHeader}, ${strings.minutesLeft(remainingMins)}"
    } else {
        strings.tableBreakHeader
    }

    Box(
        modifier = Modifier
            .width(width)
            .height(totalHeight)
            .background(animatedBackgroundColor)
            .border(1.dp, appColors.border)
            .then(
                if (isActive) Modifier.padding(2.dp).border(2.dp, appColors.primary) else Modifier
            )
            .hoverable(interactionSource = interactionSource)
            .padding(horizontal = 2.dp)
            .clearAndSetSemantics {
                contentDescription = breakDescription
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalCafe,
                contentDescription = null,
                tint = appColors.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(Spacing.xs))
            Text(
                text = strings.tableBreakHeader,
                color = appColors.textSecondary,
                style = typeScale.tableMeta,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center
            )
            if (isActive && remainingMins != null) {
                Spacer(modifier = Modifier.height(Spacing.xs))
                Text(
                    text = "${formatNumber(remainingMins, language)}${strings.minuteShort}",
                    style = typeScale.tableMeta.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = appColors.primary,
                    maxLines = 1,
                    softWrap = false,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

fun getCellDisplay(
    entries: List<RoutineEntry>,
    day: Int,
    period: Int,
    mode: SearchMode,
    query: String,
    language: Language = Language.EN
): CellDisplay {
    val filtered = entries.filter { it.day == day && it.period == period }
    if (filtered.isEmpty()) return CellDisplay.Empty

    return if (mode == SearchMode.BY_CLASS) {
        val relevant = filtered.filter { lessonAppliesToClass(it.className, query) }
        if (relevant.isEmpty()) return CellDisplay.Empty

        val groupedBySubject = relevant.groupBy { it.subject }
        val items = groupedBySubject.entries.map { (subject, refs) ->
            val teachers = refs.map { it.teacher }.distinct().joinToString("/")
            val shownSubject = displaySubject(subject, language)
            ClassCellItem(subject = shownSubject, teachers = teachers)
        }
        CellDisplay.ClassEntries(items)
    } else {
        val relevant = filtered.filter { it.teacher == query }
        if (relevant.isEmpty()) return CellDisplay.Empty

        val items = relevant.map {
            TeacherCellItem(
                className = displayClass(it.className, language),
                subject = displaySubject(it.subject, language)
            )
        }
        CellDisplay.TeacherEntries(items)
    }
}
