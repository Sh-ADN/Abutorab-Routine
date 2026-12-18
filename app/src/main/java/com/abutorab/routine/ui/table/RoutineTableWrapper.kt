package com.abutorab.routine

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.splineBasedDecay
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PopupInfo(val day: Int, val period: Int, val classNames: List<String>)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineTableWrapper(
    entries: List<RoutineEntry>,
    allEntries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    maxAvailableHeight: Dp = Dp.Unspecified,
    onZoomStarted: () -> Unit = {},
    onZoomChanged: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var minScale by remember { mutableFloatStateOf(1f) }
    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var initialScaleApplied by remember { mutableStateOf(false) }
    var lastSelectionKey by remember { mutableStateOf(mode to query) }
    var tableSize by remember { mutableStateOf(IntSize.Zero) }
    val coroutineScope = rememberCoroutineScope()
    var popupInfo by remember { mutableStateOf<PopupInfo?>(null) }
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val rowHeightsPx = remember {
        mutableStateListOf<Int>().apply {
            repeat(daysConfig.size) { add(0) }
        }
    }
    val currentEntries by rememberUpdatedState(entries)
    val currentMode by rememberUpdatedState(mode)
    val currentQuery by rememberUpdatedState(query)

    var currentTime by remember { mutableStateOf(SchoolClock.now()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(10000L) // 10 seconds
            currentTime = SchoolClock.now()
        }
    }

    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val reduceMotion = rememberReduceMotion()
    val currentReduceMotion by rememberUpdatedState(reduceMotion)
    val bnLineHeight = if (language == Language.BN) 1.45.em else 1.3.em

    popupInfo?.let { info ->
        BasicAlertDialog(onDismissRequest = { popupInfo = null }) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = appColors.surface,
                border = BorderStroke(1.dp, appColors.border)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val names = info.classNames
                    Text(
                        text = if (names.size == 1) {
                            strings.popupSingleClassTitle(displayClass(names.first(), language))
                        } else {
                            strings.popupMultiClassTitle(names.joinToString(", ") { displayClass(it, language) })
                        },
                        style = typeScale.section,
                        color = appColors.textPrimary,
                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.md)
                    )
                    HorizontalDivider(thickness = 1.dp, color = appColors.border)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        info.classNames.forEachIndexed { classIndex, className ->
                            val prevPeriod = if (info.period == 1 || info.period == 5) null else info.period - 1
                            val nextPeriod = if (info.period == 4 || info.period == 7) null else info.period + 1

                            val prevEntries = prevPeriod?.let { p ->
                                allEntries.filter {
                                    it.day == info.day && it.period == p &&
                                        (lessonAppliesToClass(it.className, className) || lessonAppliesToClass(className, it.className))
                                }
                            } ?: emptyList()
                            val nextEntries = nextPeriod?.let { p ->
                                allEntries.filter {
                                    it.day == info.day && it.period == p &&
                                        (lessonAppliesToClass(it.className, className) || lessonAppliesToClass(className, it.className))
                                }
                            } ?: emptyList()

                            if (classIndex > 0) {
                                HorizontalDivider(thickness = 1.dp, color = appColors.border)
                            }
                            if (info.classNames.size > 1) {
                                Text(
                                    text = displayClass(className, language),
                                    style = typeScale.label.copy(fontWeight = FontWeight.SemiBold),
                                    color = appColors.primary,
                                    modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm)
                                )
                                HorizontalDivider(thickness = 1.dp, color = appColors.border)
                            }
                            if (prevPeriod != null) {
                                AdjacentPeriodRow(
                                    isNext = false,
                                    entries = prevEntries,
                                    mainClassName = className
                                )
                            }
                            if (prevPeriod != null && nextPeriod != null) {
                                HorizontalDivider(thickness = 1.dp, color = appColors.border)
                            }
                            if (nextPeriod != null) {
                                AdjacentPeriodRow(
                                    isNext = true,
                                    entries = nextEntries,
                                    mainClassName = className
                                )
                            }
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = appColors.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Spacing.md, vertical = Spacing.xs),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = { popupInfo = null },
                            colors = ButtonDefaults.textButtonColors(contentColor = appColors.primary),
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text(
                                text = strings.close,
                                style = typeScale.body.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val availableWidthScope = maxWidth
        val effectiveMaxHeightScope = when {
            maxAvailableHeight != Dp.Unspecified -> maxAvailableHeight
            maxHeight != Dp.Infinity -> maxHeight
            else -> 480.dp
        }
        val availableWidthPx = constraints.maxWidth.toFloat()
        val effectiveMaxHeightPx = with(density) { effectiveMaxHeightScope.toPx() }
        val currentAvailableWidthPx by rememberUpdatedState(availableWidthPx)
        val currentMaxHeightPx by rememberUpdatedState(effectiveMaxHeightPx)

        val ratio = if (availableWidthScope.value > 0f && availableWidthScope < TABLE_WIDTH) {
            availableWidthScope.value / TABLE_WIDTH.value
        } else {
            1f
        }
        if (availableWidthScope.value > 0f && minScale != ratio) {
            minScale = ratio
        }
        if (!initialScaleApplied && availableWidthScope.value > 0f) {
            scale = ratio
            initialScaleApplied = true
        }

        val isZoomed = scale > minScale + 0.01f
        var wasZoomed by remember { mutableStateOf(false) }
        val currentOnZoomStarted by rememberUpdatedState(onZoomStarted)
        val currentOnZoomChanged by rememberUpdatedState(onZoomChanged)
        LaunchedEffect(isZoomed) {
            currentOnZoomChanged(isZoomed)
            if (isZoomed && !wasZoomed) {
                currentOnZoomStarted()
            }
            wasZoomed = isZoomed
        }
        DisposableEffect(Unit) {
            onDispose { currentOnZoomChanged(false) }
        }

        val frameWidthDp = if (tableSize.width > 0) {
            with(density) { (tableSize.width * scale).toDp() }.coerceAtMost(availableWidthScope)
        } else {
            availableWidthScope
        }
        val frameHeightDp = if (tableSize.height > 0) {
            with(density) { (tableSize.height * scale).toDp() }.coerceAtMost(effectiveMaxHeightScope)
        } else {
            ((HEADER_HEIGHT + 80.dp * daysConfig.size) * scale).coerceAtMost(effectiveMaxHeightScope)
        }
        val frameHeightPx = with(density) { frameHeightDp.toPx() }
        val currentAvailableHeightPx by rememberUpdatedState(frameHeightPx)

        LaunchedEffect(mode, query) {
            val currentKey = mode to query
            if (lastSelectionKey != currentKey) {
                lastSelectionKey = currentKey
                scale = minScale
                offsetX.snapTo(0f)
                offsetY.snapTo(0f)
            }
        }

        LaunchedEffect(tableSize, availableWidthPx, frameHeightPx) {
            if (tableSize.width > 0 && tableSize.height > 0) {
                val minX = minOf(0f, availableWidthPx - tableSize.width * scale)
                val minY = minOf(0f, frameHeightPx - tableSize.height * scale)
                val clampedX = offsetX.value.coerceIn(minX, 0f)
                val clampedY = offsetY.value.coerceIn(minY, 0f)
                if (clampedX != offsetX.value) offsetX.snapTo(clampedX)
                if (clampedY != offsetY.value) offsetY.snapTo(clampedY)
            }
        }

        Surface(
            modifier = Modifier
                .width(frameWidthDp)
                .height(frameHeightDp),
            shape = RoundedCornerShape(Radii.table),
            color = appColors.surface,
            border = BorderStroke(1.dp, appColors.border),
            shadowElevation = 0.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(Radii.table))
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = { centroid: Offset ->
                                coroutineScope.launch {
                                    val zoomInScale = maxOf(minScale, 1f)
                                    val midpoint = (minScale + zoomInScale) / 2f
                                    val targetScale = if (scale < midpoint) zoomInScale else minScale
                                    if (currentReduceMotion) {
                                        val oldScale = scale
                                        scale = targetScale
                                        val fraction = (scale / oldScale) - 1
                                        val zoomOffsetX = (centroid.x - offsetX.value) * fraction
                                        val zoomOffsetY = (centroid.y - offsetY.value) * fraction
                                        val proposedX = offsetX.value - zoomOffsetX
                                        val proposedY = offsetY.value - zoomOffsetY

                                        val contentWidth = tableSize.width * scale
                                        val contentHeight = tableSize.height * scale
                                        val minX = minOf(0f, currentAvailableWidthPx - contentWidth)
                                        val minY = minOf(0f, currentAvailableHeightPx - contentHeight)

                                        offsetX.snapTo(proposedX.coerceIn(minX, 0f))
                                        offsetY.snapTo(proposedY.coerceIn(minY, 0f))
                                    } else {
                                        animate(
                                            initialValue = scale,
                                            targetValue = targetScale,
                                            animationSpec = tween(300)
                                        ) { value, _ ->
                                            val oldScale = scale
                                            scale = value
                                            val fraction = (scale / oldScale) - 1
                                            val zoomOffsetX = (centroid.x - offsetX.value) * fraction
                                            val zoomOffsetY = (centroid.y - offsetY.value) * fraction
                                            val proposedX = offsetX.value - zoomOffsetX
                                            val proposedY = offsetY.value - zoomOffsetY

                                            val contentWidth = tableSize.width * scale
                                            val contentHeight = tableSize.height * scale
                                            val minX = minOf(0f, currentAvailableWidthPx - contentWidth)
                                            val maxX = 0f
                                            val minY = minOf(0f, currentAvailableHeightPx - contentHeight)
                                            val maxY = 0f

                                            coroutineScope.launch {
                                                offsetX.snapTo(proposedX.coerceIn(minX, maxX))
                                                offsetY.snapTo(proposedY.coerceIn(minY, maxY))
                                            }
                                        }
                                    }
                                }
                            },
                            onLongPress = { centroid: Offset ->
                                val activeMode = currentMode
                                val activeQuery = currentQuery
                                if (activeMode == SearchMode.BY_TEACHER && activeQuery.isNotBlank() && activeQuery != "-") {
                                    val effectiveHeaderPx = if (headerHeightPx > 0) headerHeightPx.toFloat() else with(density) { HEADER_HEIGHT.toPx() }
                                    val contentX = (centroid.x - offsetX.value) / scale
                                    val contentY = (centroid.y - offsetY.value) / scale
                                    val contentXDp = with(density) { contentX.toDp().value }

                                    if (contentY >= effectiveHeaderPx) {
                                        var currentY = effectiveHeaderPx
                                        var dayIndex = -1
                                        val fallbackRowPx = with(density) { 80.dp.toPx() }
                                        for (i in daysConfig.indices) {
                                            val rowH = rowHeightsPx.getOrElse(i) { 0 }.let { if (it > 0) it.toFloat() else fallbackRowPx }
                                            if (contentY >= currentY && contentY < currentY + rowH) {
                                                dayIndex = i
                                                break
                                            }
                                            currentY += rowH
                                        }

                                        if (dayIndex in daysConfig.indices) {
                                            val dayValue = daysConfig[dayIndex].first
                                            var currentX = DAY_COLUMN_WIDTH.value
                                            var foundPeriod: Int? = null
                                            for (p in periodsConfig) {
                                                val pWidth = if (p.num == -1) TIFFIN_COLUMN_WIDTH.value else PERIOD_COLUMN_WIDTH.value
                                                if (contentXDp >= currentX && contentXDp < currentX + pWidth) {
                                                    foundPeriod = p.num
                                                    break
                                                }
                                                currentX += pWidth
                                            }

                                            if (foundPeriod != null && foundPeriod != -1) {
                                                val cellEntries = currentEntries.filter { it.day == dayValue && it.period == foundPeriod && it.teacher == activeQuery }
                                                val classNames = cellEntries.map { it.className }.distinct()
                                                if (classNames.isNotEmpty()) {
                                                    popupInfo = PopupInfo(dayValue, foundPeriod, classNames)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        val decay = splineBasedDecay<Float>(this)
                        detectZoomPanFling(
                            canPan = {
                                tableSize.width > 0 && tableSize.height > 0 && (
                                    scale > minScale + 0.01f ||
                                    tableSize.width * scale > currentAvailableWidthPx + 1f ||
                                    tableSize.height * scale > currentMaxHeightPx + 1f
                                )
                            },
                            onGesture = { centroid, pan, zoom ->
                                val oldScale = scale
                                scale = (scale * zoom).coerceIn(minScale, 4f)

                                val fraction = (scale / oldScale) - 1
                                val zoomOffsetX = (centroid.x - offsetX.value) * fraction
                                val zoomOffsetY = (centroid.y - offsetY.value) * fraction

                                val proposedX = offsetX.value + pan.x - zoomOffsetX
                                val proposedY = offsetY.value + pan.y - zoomOffsetY

                                val contentWidth = tableSize.width * scale
                                val contentHeight = tableSize.height * scale

                                val minX = minOf(0f, currentAvailableWidthPx - contentWidth)
                                val maxX = 0f
                                val minY = minOf(0f, currentAvailableHeightPx - contentHeight)
                                val maxY = 0f

                                coroutineScope.launch {
                                    offsetX.snapTo(proposedX.coerceIn(minX, maxX))
                                    offsetY.snapTo(proposedY.coerceIn(minY, maxY))
                                }
                            },
                            onFling = { velocity ->
                                val contentWidth = tableSize.width * scale
                                val contentHeight = tableSize.height * scale
                                val minX = minOf(0f, currentAvailableWidthPx - contentWidth)
                                val maxX = 0f
                                val minY = minOf(0f, currentAvailableHeightPx - contentHeight)
                                val maxY = 0f

                                offsetX.updateBounds(lowerBound = minX, upperBound = maxX)
                                offsetY.updateBounds(lowerBound = minY, upperBound = maxY)

                                coroutineScope.launch {
                                    offsetX.animateDecay(
                                        initialVelocity = velocity.x,
                                        animationSpec = decay
                                    )
                                }
                                coroutineScope.launch {
                                    offsetY.animateDecay(
                                        initialVelocity = velocity.y,
                                        animationSpec = decay
                                    )
                                }
                            }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX.value
                            translationY = offsetY.value
                            transformOrigin = TransformOrigin(0f, 0f)
                        }
                        .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                ) {
                    RoutineTable(
                        entries = entries,
                        allEntries = allEntries,
                        mode = mode,
                        query = query,
                        currentTime = currentTime,
                        rowHeightsPx = rowHeightsPx,
                        onHeaderHeightMeasured = { headerHeightPx = it },
                        onRowHeightMeasured = { index, heightPx ->
                            if (index in rowHeightsPx.indices && rowHeightsPx[index] != heightPx) {
                                rowHeightsPx[index] = heightPx
                            }
                        },
                        modifier = Modifier
                            .requiredWidth(TABLE_WIDTH)
                            .onSizeChanged { tableSize = it }
                    )
                }
            }
        }
    }
}
