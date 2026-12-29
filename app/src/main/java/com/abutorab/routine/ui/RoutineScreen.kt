package com.abutorab.routine

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.UpdateChecker
import com.abutorab.routine.ui.RoutineUiState
import com.abutorab.routine.ui.RoutineViewModel
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.UpdateUiState
import com.abutorab.routine.ui.UpdateViewModel
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoutineApp(
    viewModel: RoutineViewModel,
    isDarkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onLanguageToggle: () -> Unit,
    modifier: Modifier = Modifier,
    updateViewModel: UpdateViewModel? = null,
    openTodayTrigger: Int = 0
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val reduceMotion = rememberReduceMotion()
    val bnLineHeight = if (language == Language.BN) 1.45.em else 1.3.em

    val uiState by viewModel.uiState.collectAsState()
    val searchMode by viewModel.searchMode.collectAsState()
    val selectedQuery by viewModel.selectedQuery.collectAsState()
    val refreshStatus by viewModel.refreshStatus.collectAsState()
    val updateState by (updateViewModel?.uiState?.collectAsState()
        ?: remember { mutableStateOf<UpdateUiState>(UpdateUiState.Hidden) })
    val context = LocalContext.current

    var previousMode by rememberSaveable { mutableStateOf<String?>(null) }
    var previousQuery by rememberSaveable { mutableStateOf<String?>(null) }

    val activity = LocalContext.current as? Activity
    BackHandler(enabled = true) {
        val modeStr = previousMode
        if (modeStr != null) {
            viewModel.setMode(SearchMode.valueOf(modeStr as String))
            val q = previousQuery as? String
            if (q != null) {
                viewModel.setQuery(q)
            }
            previousMode = null
            previousQuery = null
        } else {
            activity?.finish()
        }
    }

    var teacherSubTab by remember { mutableStateOf(TeacherSubTab.WEEK) }
    var classSubTab by remember { mutableStateOf(TeacherSubTab.WEEK) }
    var handledTodayTrigger by remember { mutableIntStateOf(0) }
    LaunchedEffect(openTodayTrigger, searchMode) {
        if (openTodayTrigger > handledTodayTrigger && searchMode == SearchMode.BY_TEACHER) {
            teacherSubTab = TeacherSubTab.TODAY
            handledTodayTrigger = openTodayTrigger
        }
    }

    val scrollState = rememberScrollState()
    var scrollAreaTopInRoot by remember { mutableFloatStateOf(0f) }
    var tableFrameTopInRoot by remember { mutableFloatStateOf(0f) }
    var zoomAlignTrigger by remember { mutableIntStateOf(0) }
    var isTableZoomed by remember { mutableStateOf(false) }
    val isScrolled by remember { derivedStateOf { scrollState.value > 0 } }
    val showWelcome = !isScrolled && !isTableZoomed

    LaunchedEffect(searchMode) {
        scrollState.scrollTo(0)
        zoomAlignTrigger = 0
        isTableZoomed = false
    }

    LaunchedEffect(zoomAlignTrigger) {
        if (zoomAlignTrigger == 0) return@LaunchedEffect
        val initialDelta = (tableFrameTopInRoot - scrollAreaTopInRoot).roundToInt()
        if (initialDelta <= 1) return@LaunchedEffect

        if (scrollState.maxValue < scrollState.value + initialDelta) {
            withTimeoutOrNull(320L) {
                snapshotFlow {
                    val d = (tableFrameTopInRoot - scrollAreaTopInRoot).roundToInt()
                    scrollState.maxValue >= scrollState.value + d
                }.first { it }
            }
        }

        val delta = (tableFrameTopInRoot - scrollAreaTopInRoot).roundToInt()
        if (delta > 1 && scrollState.maxValue > scrollState.value) {
            val target = (scrollState.value + delta).coerceIn(0, scrollState.maxValue)
            if (reduceMotion) {
                scrollState.scrollTo(target)
            } else {
                scrollState.animateScrollTo(target, tween(200))
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HeaderComponent(
            isDarkTheme = isDarkTheme,
            onThemeToggle = onThemeToggle,
            onLanguageToggle = onLanguageToggle,
            showWelcome = showWelcome
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(start = Spacing.lg, end = Spacing.lg, top = Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RoutineStatusLine(
                refreshStatus = refreshStatus
            )

            UpdateBanner(
                updateState = updateState,
                onDownloadClick = { url ->
                    if (UpdateChecker.isHttpsUrl(url)) {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(Spacing.sm))

            ModeTabBar(
                selectedMode = searchMode,
                onModeSelected = { viewModel.setMode(it) }
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onGloballyPositioned { scrollAreaTopInRoot = it.positionInRoot().y }
        ) {
            val viewportHeight = maxHeight
            val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val tableMaxAvailableHeight = (viewportHeight - navBottomPadding - Spacing.md).coerceAtLeast(0.dp)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(
                        start = Spacing.lg,
                        end = Spacing.lg,
                        top = Spacing.lg,
                        bottom = navBottomPadding + Spacing.xxl
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            when (val state = uiState) {
                is RoutineUiState.Loading -> {
                    RoutineTableSkeleton(
                        reduceMotion = reduceMotion,
                        modifier = Modifier.padding(top = Spacing.sm)
                    )
                    Spacer(modifier = Modifier.height(Spacing.lg))
                    val waitingHeadline = formatWaitingHeadline(
                        lastRefreshFailed = refreshStatus.lastRefreshFailed,
                        failure = refreshStatus.failure,
                        isOffline = refreshStatus.isOffline,
                        language = language
                    )
                    val serverReason = if (refreshStatus.lastRefreshFailed && !refreshStatus.isOffline) {
                        formatShortReason(refreshStatus.lastErrorReason)
                    } else {
                        ""
                    }
                    val isDataOrVerificationError = refreshStatus.lastRefreshFailed &&
                        (refreshStatus.failure is FetchFailure.BadData || refreshStatus.failure is FetchFailure.Rejected)

                    if (isDataOrVerificationError) {
                        MessageStateBox(
                            icon = Icons.Outlined.ErrorOutline,
                            headline = waitingHeadline,
                            nextStep = serverReason.ifEmpty { strings.errorNextStep },
                            lineHeight = bnLineHeight,
                            isError = true
                        )
                    } else {
                        Text(
                            text = waitingHeadline,
                            color = appColors.textSecondary,
                            style = typeScale.body,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = Spacing.lg)
                        )
                        if (serverReason.isNotEmpty()) {
                            Text(
                                text = serverReason,
                                style = typeScale.label,
                                color = appColors.textSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(top = Spacing.sm, start = Spacing.lg, end = Spacing.lg)
                            )
                        }
                    }
                }
            is RoutineUiState.Success -> {
                val saveableStateHolder = rememberSaveableStateHolder()
                saveableStateHolder.SaveableStateProvider(searchMode) {
                    if (searchMode == SearchMode.BY_PERIOD) {
                        var selectedDay by rememberSaveable {
                            mutableStateOf(SchoolClock.dayNumber() ?: 2)
                        }
                        var selectedPeriod by rememberSaveable {
                            mutableStateOf(getInitialPeriodNum())
                        }
                        val validPeriods = periodsConfig.filter { it.num != -1 }
                        val inputMode = LocalInputModeManager.current.inputMode

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Spacing.md)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.Start,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = strings.dayFieldLabel,
                                    style = typeScale.label,
                                    color = appColors.textSecondary,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.padding(bottom = Spacing.xs)
                                )
                                var dayExpanded by remember { mutableStateOf(false) }
                                val dayInteractionSource = remember { MutableInteractionSource() }
                                val isDayFocused by dayInteractionSource.collectIsFocusedAsState()
                                val isDayBorderFocused = dayExpanded || (isDayFocused && inputMode == InputMode.Keyboard)

                                val dayDisplayText = if (daysConfig.any { it.first == selectedDay }) displayDay(selectedDay, language) else strings.dayFallback
                                ExposedDropdownMenuBox(
                                    expanded = dayExpanded,
                                    onExpandedChange = { dayExpanded = !dayExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .focusable(interactionSource = dayInteractionSource)
                                            .semantics(mergeDescendants = true) {
                                                role = Role.DropdownList
                                                contentDescription = "${strings.dayFieldLabel}: $dayDisplayText"
                                                stateDescription = if (dayExpanded) strings.expandedState else strings.collapsedState
                                            },
                                        shape = RoundedCornerShape(Radii.control),
                                        color = appColors.surface,
                                        border = BorderStroke(
                                            width = if (isDayBorderFocused) 2.dp else 1.dp,
                                            color = if (isDayBorderFocused) appColors.focus else appColors.borderStrong
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = dayDisplayText,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clearAndSetSemantics {},
                                                color = appColors.textPrimary,
                                                style = typeScale.section.copy(
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Normal
                                                ),
                                                maxLines = Int.MAX_VALUE,
                                                softWrap = true,
                                                overflow = TextOverflow.Clip
                                            )
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayExpanded)
                                        }
                                    }
                                    ExposedDropdownMenu(
                                        expanded = dayExpanded,
                                        onDismissRequest = { dayExpanded = false },
                                        modifier = Modifier.background(appColors.surface)
                                    ) {
                                        daysConfig.forEach { (dVal, _) ->
                                            val isSelected = dVal == selectedDay
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = displayDay(dVal, language),
                                                        style = typeScale.section.copy(
                                                            fontSize = 16.sp,
                                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                        ),
                                                        color = if (isSelected) appColors.primary else appColors.textPrimary
                                                    )
                                                },
                                                onClick = { selectedDay = dVal; dayExpanded = false },
                                                modifier = Modifier.background(
                                                    if (isSelected) appColors.raised else appColors.surface
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.Start,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = strings.periodFieldLabel,
                                    style = typeScale.label,
                                    color = appColors.textSecondary,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.padding(bottom = Spacing.xs)
                                )
                                var periodExpanded by remember { mutableStateOf(false) }
                                val periodInteractionSource = remember { MutableInteractionSource() }
                                val isPeriodFocused by periodInteractionSource.collectIsFocusedAsState()
                                val isPeriodBorderFocused = periodExpanded || (isPeriodFocused && inputMode == InputMode.Keyboard)

                                val periodDisplayText = if (validPeriods.any { it.num == selectedPeriod }) displayPeriodName(selectedPeriod, language) else strings.periodFallback
                                ExposedDropdownMenuBox(
                                    expanded = periodExpanded,
                                    onExpandedChange = { periodExpanded = !periodExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .focusable(interactionSource = periodInteractionSource)
                                            .semantics(mergeDescendants = true) {
                                                role = Role.DropdownList
                                                contentDescription = "${strings.periodFieldLabel}: $periodDisplayText"
                                                stateDescription = if (periodExpanded) strings.expandedState else strings.collapsedState
                                            },
                                        shape = RoundedCornerShape(Radii.control),
                                        color = appColors.surface,
                                        border = BorderStroke(
                                            width = if (isPeriodBorderFocused) 2.dp else 1.dp,
                                            color = if (isPeriodBorderFocused) appColors.focus else appColors.borderStrong
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = periodDisplayText,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clearAndSetSemantics {},
                                                color = appColors.textPrimary,
                                                style = typeScale.section.copy(
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Normal
                                                ),
                                                maxLines = Int.MAX_VALUE,
                                                softWrap = true,
                                                overflow = TextOverflow.Clip
                                            )
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = periodExpanded)
                                        }
                                    }
                                    ExposedDropdownMenu(
                                        expanded = periodExpanded,
                                        onDismissRequest = { periodExpanded = false },
                                        modifier = Modifier.background(appColors.surface)
                                    ) {
                                        validPeriods.forEach { p ->
                                            val isSelected = p.num == selectedPeriod
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = displayPeriodName(p.num, language),
                                                        style = typeScale.section.copy(
                                                            fontSize = 16.sp,
                                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                        ),
                                                        color = if (isSelected) appColors.primary else appColors.textPrimary
                                                    )
                                                },
                                                onClick = { selectedPeriod = p.num; periodExpanded = false },
                                                modifier = Modifier.background(
                                                    if (isSelected) appColors.raised else appColors.surface
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = Spacing.xl, bottom = Spacing.sm),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.School,
                                contentDescription = null,
                                tint = appColors.textSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(Spacing.sm))
                            Text(
                                text = "${displayDay(selectedDay, language)} • ${displayPeriodName(selectedPeriod, language)}",
                                style = typeScale.section,
                                color = appColors.textPrimary
                            )
                        }

                        val periodEntries = state.entries.filter { it.day == selectedDay && it.period == selectedPeriod }.sortedBy { it.className }
                        val allTeachers = viewModel.teachers
                        val busyTeachers = periodEntries.map { it.teacher }.toSet()
                        val freeTeachers = allTeachers.filter { it !in busyTeachers }.sorted()

                        if (periodEntries.isEmpty() && freeTeachers.isEmpty()) {
                            MessageStateBox(
                                icon = Icons.Outlined.EventBusy,
                                headline = strings.noClassesScheduled,
                                nextStep = strings.noClassesNextStep,
                                lineHeight = bnLineHeight,
                                modifier = Modifier.padding(top = Spacing.md)
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (periodEntries.isNotEmpty()) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(Radii.table),
                                        color = appColors.surface,
                                        border = BorderStroke(1.dp, appColors.border)
                                    ) {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            periodEntries.forEachIndexed { index, entry ->
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = displayClass(entry.className, language),
                                                            style = typeScale.section,
                                                            color = appColors.textPrimary
                                                        )
                                                        Spacer(modifier = Modifier.height(Spacing.xs))
                                                        Text(
                                                            text = displaySubject(entry.subject, language),
                                                            style = typeScale.label,
                                                            color = appColors.textSecondary
                                                        )
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                            .clip(RoundedCornerShape(Radii.control))
                                                            .clickable {
                                                                previousMode = searchMode.name
                                                                previousQuery = selectedQuery
                                                                viewModel.setMode(SearchMode.BY_TEACHER)
                                                                viewModel.setQuery(entry.teacher)
                                                            }
                                                            .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                                                        contentAlignment = Alignment.CenterEnd
                                                    ) {
                                                        Text(
                                                            text = entry.teacher,
                                                            style = typeScale.body.copy(fontWeight = FontWeight.SemiBold),
                                                            color = appColors.primary
                                                        )
                                                    }
                                                }
                                                if (index < periodEntries.lastIndex) {
                                                    HorizontalDivider(thickness = 1.dp, color = appColors.border)
                                                }
                                            }
                                        }
                                    }
                                }
                                if (freeTeachers.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = if (periodEntries.isNotEmpty()) Spacing.lg else 0.dp)
                                    ) {
                                        val headingAnnotated = remember(strings.freeTeachersHeading, appColors) {
                                            val raw = strings.freeTeachersHeading
                                            val openIdx = raw.indexOf('(')
                                            val closeIdx = raw.indexOf(')', startIndex = (openIdx + 1).coerceAtLeast(0))
                                            if (openIdx >= 0 && closeIdx > openIdx) {
                                                buildAnnotatedString {
                                                    append(raw.substring(0, openIdx))
                                                    withStyle(SpanStyle(color = appColors.accentText, fontWeight = FontWeight.Bold)) {
                                                        append("(")
                                                    }
                                                    append(raw.substring(openIdx + 1, closeIdx))
                                                    withStyle(SpanStyle(color = appColors.accentText, fontWeight = FontWeight.Bold)) {
                                                        append(")")
                                                    }
                                                    append(raw.substring(closeIdx + 1))
                                                }
                                            } else {
                                                buildAnnotatedString { append(raw) }
                                            }
                                        }
                                        Text(
                                            text = headingAnnotated,
                                            style = typeScale.label,
                                            color = appColors.textSecondary,
                                            modifier = Modifier.padding(bottom = Spacing.sm)
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                                            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                                        ) {
                                            freeTeachers.forEach { teacher ->
                                                Surface(
                                                    onClick = {
                                                        previousMode = searchMode.name
                                                        previousQuery = selectedQuery
                                                        viewModel.setMode(SearchMode.BY_TEACHER)
                                                        viewModel.setQuery(teacher)
                                                    },
                                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                                    shape = RoundedCornerShape(999.dp),
                                                    color = Color.Transparent,
                                                    border = BorderStroke(1.dp, appColors.borderStrong)
                                                ) {
                                                    Box(
                                                        modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Text(
                                                            text = teacher,
                                                            style = typeScale.tableMain,
                                                            color = appColors.textPrimary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    val options = if (searchMode == SearchMode.BY_CLASS) viewModel.classes else viewModel.teachers
                    val fieldLabel = if (searchMode == SearchMode.BY_TEACHER) strings.teacherFieldLabel else strings.classFieldLabel
                    val density = LocalDensity.current
                    var pickerHeightPx by remember { mutableIntStateOf(0) }
                    val pickerHeightDp = with(density) { pickerHeightPx.toDp() }.coerceAtLeast(48.dp)

                    val renderPicker: @Composable (Modifier) -> Unit = { pickerModifier ->
                        var expanded by remember { mutableStateOf(false) }
                        val fieldInteractionSource = remember { MutableInteractionSource() }
                        val isFieldFocused by fieldInteractionSource.collectIsFocusedAsState()
                        val inputMode = LocalInputModeManager.current.inputMode
                        val isBorderFocused = expanded || (isFieldFocused && inputMode == InputMode.Keyboard)

                        val anchorText = selectedQuery?.let {
                            if (searchMode == SearchMode.BY_CLASS) displayClass(it, language) else it
                        } ?: if (searchMode == SearchMode.BY_TEACHER) strings.selectTeacherHint else strings.selectClassHint

                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                            modifier = pickerModifier
                        ) {
                            Surface(
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .onSizeChanged { pickerHeightPx = it.height }
                                    .focusable(interactionSource = fieldInteractionSource)
                                    .semantics(mergeDescendants = true) {
                                        role = Role.DropdownList
                                        contentDescription = "$fieldLabel: $anchorText"
                                        stateDescription = if (expanded) strings.expandedState else strings.collapsedState
                                    },
                                shape = RoundedCornerShape(Radii.control),
                                color = appColors.surface,
                                border = BorderStroke(
                                    width = if (isBorderFocused) 2.dp else 1.dp,
                                    color = if (isBorderFocused) appColors.focus else appColors.borderStrong
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = anchorText,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clearAndSetSemantics {},
                                        color = if (selectedQuery != null) appColors.textPrimary else appColors.textSecondary,
                                        style = typeScale.section.copy(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Normal
                                        ),
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true,
                                        overflow = TextOverflow.Clip
                                    )
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                                }
                            }
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                                modifier = Modifier.background(appColors.surface)
                            ) {
                                options.forEach { option ->
                                    val label = if (searchMode == SearchMode.BY_CLASS) displayClass(option, language) else option
                                    val isSelected = option == selectedQuery
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                style = typeScale.section.copy(
                                                    fontSize = 16.sp,
                                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                                ),
                                                color = if (isSelected) appColors.primary else appColors.textPrimary
                                            )
                                        },
                                        onClick = {
                                            viewModel.setQuery(option)
                                            expanded = false
                                        },
                                        modifier = Modifier.background(
                                            if (isSelected) appColors.raised else appColors.surface
                                        )
                                    )
                                }
                            }
                        }
                    }

                    if (searchMode == SearchMode.BY_TEACHER || searchMode == SearchMode.BY_CLASS) {
                        val activeSubTab = if (searchMode == SearchMode.BY_CLASS) classSubTab else teacherSubTab
                        val onActiveSubTabSelected: (TeacherSubTab) -> Unit = { newTab ->
                            if (searchMode == SearchMode.BY_CLASS) {
                                classSubTab = newTab
                            } else {
                                teacherSubTab = newTab
                            }
                        }
                        val switchNaturalWidth = measureTeacherSubTabWidth(
                            typeScale = typeScale,
                            strings = strings
                        )
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val showSwitchInline = (maxWidth - switchNaturalWidth - Spacing.sm) >= 140.dp
                            Column(
                                horizontalAlignment = Alignment.Start,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = fieldLabel,
                                    style = typeScale.label,
                                    color = appColors.textSecondary,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.padding(bottom = Spacing.xs)
                                )

                                if (showSwitchInline) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Bottom
                                    ) {
                                        renderPicker(Modifier.weight(1f))
                                        Spacer(modifier = Modifier.width(Spacing.sm))
                                        TeacherSubTabBar(
                                            selectedSubTab = activeSubTab,
                                            onSubTabSelected = onActiveSubTabSelected,
                                            fixedWidth = switchNaturalWidth,
                                            minHeight = pickerHeightDp,
                                            modifier = Modifier.height(pickerHeightDp)
                                        )
                                    }
                                } else {
                                    renderPicker(Modifier.fillMaxWidth())
                                    Spacer(modifier = Modifier.height(Spacing.sm))
                                    TeacherSubTabBar(
                                        selectedSubTab = activeSubTab,
                                        onSubTabSelected = onActiveSubTabSelected
                                    )
                                }
                            }
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.Start,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = fieldLabel,
                                style = typeScale.label,
                                color = appColors.textSecondary,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.padding(bottom = Spacing.xs)
                            )
                            renderPicker(Modifier.fillMaxWidth())
                        }
                    }

                    val currentQuery = selectedQuery
                    val isQuerySelected = currentQuery != null

                    AnimatedContent(
                        targetState = isQuerySelected,
                        transitionSpec = {
                            if (reduceMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (fadeIn(animationSpec = tween(500, delayMillis = 90)) +
                                 scaleIn(initialScale = 0.92f, animationSpec = tween(500)))
                                .togetherWith(
                                     fadeOut(animationSpec = tween(90)) +
                                     scaleOut(targetScale = 0.92f, animationSpec = tween(90))
                                )
                            }
                        },
                        label = "TableFormationAnimation",
                        modifier = Modifier.fillMaxWidth()
                    ) { hasQuery ->
                        if (hasQuery && currentQuery != null) {
                            val relevantEntries = state.entries.filter {
                                if (searchMode == SearchMode.BY_CLASS) {
                                    lessonAppliesToClass(it.className, currentQuery)
                                }
                                else it.teacher == currentQuery
                            }

                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start
                            ) {
                                val titleText = if (searchMode == SearchMode.BY_CLASS) {
                                    strings.classScheduleTitle(displayClass(currentQuery, language))
                                } else {
                                    strings.teacherRoutineTitle(currentQuery)
                                }

                                Spacer(modifier = Modifier.height(Spacing.xl))

                                val shareScope = rememberCoroutineScope()
                                var shareMenuExpanded by remember { mutableStateOf(false) }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = titleText,
                                        style = typeScale.pageTitle.copy(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = appColors.textPrimary,
                                        textAlign = TextAlign.Start,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (relevantEntries.isNotEmpty()) {
                                        Spacer(modifier = Modifier.width(Spacing.sm))
                                        Box {
                                            Surface(
                                                onClick = { shareMenuExpanded = true },
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("share_routine_button")
                                                    .semantics {
                                                        role = Role.Button
                                                        contentDescription = strings.shareRoutineDesc
                                                    },
                                                shape = RoundedCornerShape(Radii.control),
                                                color = appColors.surface,
                                                border = BorderStroke(1.dp, appColors.borderStrong)
                                            ) {
                                                Box(
                                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Share,
                                                        contentDescription = null,
                                                        tint = appColors.primary,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }

                                            DropdownMenu(
                                                expanded = shareMenuExpanded,
                                                onDismissRequest = { shareMenuExpanded = false },
                                                modifier = Modifier.background(appColors.surface)
                                            ) {
                                                DropdownMenuItem(
                                                    text = {
                                                        Text(
                                                            text = strings.shareOption,
                                                            style = typeScale.body,
                                                            color = appColors.textPrimary
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Share,
                                                            contentDescription = null,
                                                            tint = appColors.primary
                                                        )
                                                    },
                                                    onClick = {
                                                        shareMenuExpanded = false
                                                        shareScope.launch {
                                                            shareRoutineImage(
                                                                context = context,
                                                                entries = relevantEntries,
                                                                mode = searchMode,
                                                                query = currentQuery,
                                                                language = language
                                                            )
                                                        }
                                                    }
                                                )
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = strings.saveToGalleryOption,
                                                                style = typeScale.body,
                                                                color = appColors.textPrimary
                                                            )
                                                        },
                                                        leadingIcon = {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Download,
                                                                contentDescription = null,
                                                                tint = appColors.primary
                                                            )
                                                        },
                                                        onClick = {
                                                            shareMenuExpanded = false
                                                            shareScope.launch {
                                                                saveRoutineImageToGallery(
                                                                    context = context,
                                                                    entries = relevantEntries,
                                                                    mode = searchMode,
                                                                    query = currentQuery,
                                                                    language = language
                                                                )
                                                            }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(Spacing.sm))

                                if (relevantEntries.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        MessageStateBox(
                                            icon = Icons.Outlined.EventBusy,
                                            headline = strings.noScheduleFound,
                                            nextStep = strings.noScheduleNextStep,
                                            lineHeight = bnLineHeight,
                                            modifier = Modifier.padding(top = Spacing.sm)
                                        )
                                    }
                                } else {
                                    if (searchMode == SearchMode.BY_TEACHER && teacherSubTab == TeacherSubTab.TODAY) {
                                        TodayTimelineView(
                                            relevantEntries = relevantEntries,
                                            teacher = currentQuery,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Spacer(modifier = Modifier.height(Spacing.lg))
                                        TeacherStatistics(entries = relevantEntries)
                                    } else if (searchMode == SearchMode.BY_CLASS && classSubTab == TeacherSubTab.TODAY) {
                                        TodayTimelineView(
                                            relevantEntries = relevantEntries,
                                            teacher = currentQuery,
                                            modifier = Modifier.fillMaxWidth(),
                                            isClassMode = true
                                        )
                                    } else {
                                        RoutineTableWrapper(
                                            entries = relevantEntries,
                                            allEntries = state.entries,
                                            mode = searchMode,
                                            query = currentQuery,
                                            maxAvailableHeight = tableMaxAvailableHeight,
                                            onZoomStarted = { zoomAlignTrigger++ },
                                            onZoomChanged = { isTableZoomed = it },
                                            modifier = Modifier.onGloballyPositioned {
                                                tableFrameTopInRoot = it.positionInRoot().y
                                            }
                                        )
                                        if (searchMode == SearchMode.BY_TEACHER) {
                                            Spacer(modifier = Modifier.height(Spacing.lg))
                                            TeacherStatistics(entries = relevantEntries)
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                MessageStateBox(
                                    icon = Icons.Outlined.Info,
                                    headline = if (searchMode == SearchMode.BY_CLASS) strings.pleaseSelectClass else strings.pleaseSelectTeacher,
                                    nextStep = if (searchMode == SearchMode.BY_CLASS) strings.selectClassNextStep else strings.selectTeacherNextStep,
                                    lineHeight = bnLineHeight,
                                    modifier = Modifier.padding(top = Spacing.xxl)
                                )
                            }
                        }
                    }
                }
                }
            }
        }
        }
        }
    }
}
