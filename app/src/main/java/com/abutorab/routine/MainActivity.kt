package com.abutorab.routine

import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.hoverable
import androidx.compose.ui.draw.clipToBounds
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.content.Context
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.RefreshStatus
import com.abutorab.routine.ui.RoutineUiState
import com.abutorab.routine.ui.RoutineViewModel
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.DarkAppColors
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.MyApplicationTheme
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion
import java.util.Calendar
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.animation.togetherWith
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.WbSunny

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

class MainActivity : ComponentActivity() {
    private val viewModel: RoutineViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        var keepSplashScreen = true
        installSplashScreen().setKeepOnScreenCondition { keepSplashScreen }
        lifecycleScope.launch {
            withTimeoutOrNull(1200L) {
                viewModel.uiState.first { it !is RoutineUiState.Loading }
            }
            keepSplashScreen = false
        }
        super.onCreate(savedInstanceState)
        
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.onAppEntered()
                try {
                    awaitCancellation()
                } finally {
                    viewModel.onAppLeft()
                }
            }
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        setContent {
            val appPrefs = remember { getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
            var language by remember {
                mutableStateOf(Language.fromPref(appPrefs.getString("language", Language.EN.prefValue)))
            }
            val onLanguageToggle = {
                val next = if (language == Language.EN) Language.BN else Language.EN
                language = next
                appPrefs.edit().putString("language", next.prefValue).apply()
            }
            var darkTheme by remember {
                mutableStateOf(
                    when (appPrefs.getString("theme_mode", null)) {
                        "dark" -> true
                        "light" -> false
                        else -> null
                    }
                )
            }
            val isDark = darkTheme ?: androidx.compose.foundation.isSystemInDarkTheme()
            val onThemeToggle = {
                val nextDark = !isDark
                darkTheme = nextDark
                appPrefs.edit().putString("theme_mode", if (nextDark) "dark" else "light").apply()
            }
            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? android.app.Activity)?.window
                    if (window != null) {
                        val controller = WindowCompat.getInsetsController(window, view)
                        controller.isAppearanceLightStatusBars = false
                        controller.isAppearanceLightNavigationBars = !isDark
                    }
                }
            }
            CompositionLocalProvider(LocalLanguage provides language) {
                MyApplicationTheme(darkTheme = isDark) {
                    val appColors = LocalAppColors.current
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = appColors.page,
                        contentColor = appColors.textPrimary,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { innerPadding ->
                        RoutineApp(
                            viewModel = viewModel,
                            isDarkTheme = isDark,
                            onThemeToggle = onThemeToggle,
                            onLanguageToggle = onLanguageToggle,
                            modifier = Modifier.padding(innerPadding)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun RoutineApp(
    viewModel: RoutineViewModel,
    isDarkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onLanguageToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)
    val reduceMotion = rememberReduceMotion()
    val bnLineHeight = if (language == Language.BN) 1.45.em else 1.3.em

    val uiState by viewModel.uiState.collectAsState()
    val searchMode by viewModel.searchMode.collectAsState()
    val selectedQuery by viewModel.selectedQuery.collectAsState()
    val refreshStatus by viewModel.refreshStatus.collectAsState()

    var previousMode by rememberSaveable { mutableStateOf<String?>(null) }
    var previousQuery by rememberSaveable { mutableStateOf<String?>(null) }

    val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
    androidx.activity.compose.BackHandler(enabled = true) {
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

    val scrollState = androidx.compose.foundation.rememberScrollState()
    LaunchedEffect(searchMode) {
        scrollState.scrollTo(0)
    }

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HeaderComponent(
            isDarkTheme = isDarkTheme,
            onThemeToggle = onThemeToggle,
            onLanguageToggle = onLanguageToggle
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val viewportHeight = maxHeight
            val navBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(
                        start = Spacing.lg,
                        end = Spacing.lg,
                        top = Spacing.md,
                        bottom = navBottomPadding + Spacing.xxl
                    ),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                RoutineStatusLine(
                    refreshStatus = refreshStatus
                )

            Spacer(modifier = Modifier.height(Spacing.sm))

            ModeTabBar(
                selectedMode = searchMode,
                onModeSelected = { viewModel.setMode(it) }
            )

            Spacer(modifier = Modifier.height(Spacing.lg))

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
                val saveableStateHolder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
                saveableStateHolder.SaveableStateProvider(searchMode) {
                    if (searchMode == SearchMode.BY_PERIOD) {
                        var selectedDay by rememberSaveable {
                            val currentDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) + 1
                            mutableStateOf(if (currentDay in 2..6) currentDay else 2)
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
                                        Text(
                                            text = strings.freeTeachersHeading,
                                            style = typeScale.label,
                                            color = appColors.textSecondary,
                                            modifier = Modifier.padding(bottom = Spacing.sm)
                                        )
                                        androidx.compose.foundation.layout.FlowRow(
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
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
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

                    val currentQuery = selectedQuery
                    val isQuerySelected = currentQuery != null
                    androidx.compose.animation.AnimatedContent(
                        targetState = isQuerySelected,
                        transitionSpec = {
                            if (reduceMotion) {
                                EnterTransition.None togetherWith ExitTransition.None
                            } else {
                                (androidx.compose.animation.fadeIn(animationSpec = tween(500, delayMillis = 90)) +
                                 androidx.compose.animation.scaleIn(initialScale = 0.92f, animationSpec = tween(500)))
                                .togetherWith(
                                     androidx.compose.animation.fadeOut(animationSpec = tween(90)) +
                                     androidx.compose.animation.scaleOut(targetScale = 0.92f, animationSpec = tween(90))
                                )
                            }
                        },
                        label = "TableFormationAnimation",
                        modifier = Modifier.fillMaxWidth()
                    ) { hasQuery ->
                        if (hasQuery && currentQuery != null) {
                            val relevantEntries = state.entries.filter { 
                                if (searchMode == SearchMode.BY_CLASS) {
                                    it.className == currentQuery || currentQuery.startsWith(it.className + "-")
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

                                Text(
                                    text = titleText,
                                    style = typeScale.pageTitle.copy(
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = appColors.textPrimary,
                                    textAlign = TextAlign.Start,
                                    modifier = Modifier.fillMaxWidth()
                                )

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
                                    RoutineTableWrapper(
                                        entries = relevantEntries,
                                        allEntries = state.entries,
                                        mode = searchMode,
                                        query = currentQuery,
                                        maxAvailableHeight = viewportHeight
                                    )
                                    if (searchMode == SearchMode.BY_TEACHER) {
                                        Spacer(modifier = Modifier.height(Spacing.lg))
                                        TeacherStatistics(entries = relevantEntries)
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

private val DAY_COLUMN_WIDTH = 100.dp
private val PERIOD_COLUMN_WIDTH = 110.dp
private val TIFFIN_COLUMN_WIDTH = 50.dp
private val HEADER_HEIGHT = 56.dp
private val TABLE_WIDTH = 920.dp

private fun parseRoutineMinutes(timeStr: String): Int {
    val parts = timeStr.split(":")
    if (parts.size != 2) return 0
    var h = parts[0].toInt()
    val m = parts[1].toInt()
    if (h in 1..8) h += 12 // Map 01:xx PM to 13:xx
    return h * 60 + m
}

private fun isRoutinePeriodActive(timeStr: String, currentTime: Calendar): Boolean {
    val range = timeStr.split("-")
    if (range.size != 2) return false
    val startMin = parseRoutineMinutes(range[0])
    val endMin = parseRoutineMinutes(range[1])
    val currentMin = currentTime.get(Calendar.HOUR_OF_DAY) * 60 + currentTime.get(Calendar.MINUTE)
    return currentMin in startMin..endMin
}

private fun getRoutineRemainingMins(timeStr: String, currentTime: Calendar): Int {
    val range = timeStr.split("-")
    if (range.size != 2) return 0
    val endMin = parseRoutineMinutes(range[1])
    val currentMin = currentTime.get(Calendar.HOUR_OF_DAY) * 60 + currentTime.get(Calendar.MINUTE)
    return maxOf(0, endMin - currentMin)
}

private fun isRoutineDayActive(dayValue: Int, currentTime: Calendar): Boolean {
    return (currentTime.get(Calendar.DAY_OF_WEEK) + 1) == dayValue
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineTableWrapper(
    entries: List<RoutineEntry>,
    allEntries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    maxAvailableHeight: Dp = Dp.Unspecified,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var minScale by remember { mutableFloatStateOf(1f) }
    val offsetX = remember { androidx.compose.animation.core.Animatable(0f) }
    val offsetY = remember { androidx.compose.animation.core.Animatable(0f) }
    var initialScaleApplied by remember { mutableStateOf(false) }
    var lastSelectionKey by remember { mutableStateOf(mode to query) }
    var tableSize by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val coroutineScope = rememberCoroutineScope()
    var popupInfo by remember { mutableStateOf<PopupInfo?>(null) }
    val density = androidx.compose.ui.platform.LocalDensity.current
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val rowHeightsPx = remember {
        mutableStateListOf<Int>().apply {
            repeat(daysConfig.size) { add(0) }
        }
    }
    val currentEntries by rememberUpdatedState(entries)
    val currentMode by rememberUpdatedState(mode)
    val currentQuery by rememberUpdatedState(query)

    var currentTime by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while (isActive) {
            delay(10000L) // 10 seconds
            currentTime = Calendar.getInstance()
        }
    }

    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)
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
                            .verticalScroll(androidx.compose.foundation.rememberScrollState())
                    ) {
                        info.classNames.forEachIndexed { classIndex, className ->
                            val prevPeriod = if (info.period == 1 || info.period == 5) null else info.period - 1
                            val nextPeriod = if (info.period == 4 || info.period == 7) null else info.period + 1

                            val prevEntries = prevPeriod?.let { p ->
                                allEntries.filter { it.day == info.day && it.period == p && (it.className == className || it.className.startsWith("$className-") || className.startsWith("${it.className}-")) }
                            } ?: emptyList()
                            val nextEntries = nextPeriod?.let { p ->
                                allEntries.filter { it.day == info.day && it.period == p && (it.className == className || it.className.startsWith("$className-") || className.startsWith("${it.className}-")) }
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
                                        androidx.compose.animation.core.animate(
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
                        val decay = androidx.compose.animation.splineBasedDecay<Float>(this)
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
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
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

data class PopupInfo(val day: Int, val period: Int, val classNames: List<String>)

sealed interface CellDisplay {
    data object Empty : CellDisplay
    data class TeacherEntries(val items: List<TeacherCellItem>) : CellDisplay
    data class ClassEntries(val items: List<ClassCellItem>) : CellDisplay
}

data class TeacherCellItem(val className: String, val subject: String)
data class ClassCellItem(val subject: String, val teachers: String)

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
    val density = androidx.compose.ui.platform.LocalDensity.current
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

@Composable
fun HeaderCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    isTiffin: Boolean = false,
    isActive: Boolean = false,
    time: String? = null,
    height: androidx.compose.ui.unit.Dp = HEADER_HEIGHT,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val isDark = appColors == DarkAppColors
    val reduceMotion = rememberReduceMotion()
    val baseBackgroundColor = when {
        isTiffin && isActive -> androidx.compose.ui.graphics.lerp(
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
        androidx.compose.ui.graphics.lerp(baseBackgroundColor, Color.Black, 0.14f)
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
    val typeScale = appTypeScale(isBengali = language == Language.BN)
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
    val typeScale = appTypeScale(isBengali = language == Language.BN)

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
    width: androidx.compose.ui.unit.Dp,
    isActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val reduceMotion = rememberReduceMotion()
    val baseOverlayColor = if (isActive) {
        androidx.compose.ui.graphics.lerp(appColors.dayColumn, appColors.primary, 0.12f)
    } else {
        appColors.dayColumn
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetOverlayColor = if (isHovered) {
        androidx.compose.ui.graphics.lerp(baseOverlayColor, appColors.textPrimary, 0.08f)
    } else {
        baseOverlayColor
    }

    val animatedOverlayColor by animateColorAsState(
        targetValue = targetOverlayColor,
        animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
        label = "dayCellBgColor"
    )

    val language = LocalLanguage.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)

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
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp = 80.dp,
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
        androidx.compose.ui.graphics.lerp(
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
        androidx.compose.ui.graphics.lerp(baseBackgroundColor, appColors.textPrimary, 0.06f)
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
    val typeScale = appTypeScale(isBengali = language == Language.BN)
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
            androidx.compose.animation.AnimatedContent(
                targetState = cellDisplay,
                transitionSpec = {
                    if (reduceMotion) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        val targetIsEmpty = targetState is CellDisplay.Empty
                        val initialIsEmpty = initialState is CellDisplay.Empty
                        if (!targetIsEmpty && initialIsEmpty) {
                            (fadeIn(animationSpec = tween(400, delayMillis = 100)) +
                             androidx.compose.animation.scaleIn(initialScale = 0.5f, animationSpec = tween(400, delayMillis = 100)))
                            .togetherWith(
                                fadeOut(animationSpec = tween(200)) +
                                androidx.compose.animation.scaleOut(targetScale = 0.5f, animationSpec = tween(200))
                            )
                        } else if (targetIsEmpty) {
                            fadeIn(animationSpec = tween(200))
                            .togetherWith(
                                fadeOut(animationSpec = tween(400)) +
                                androidx.compose.animation.scaleOut(targetScale = 1.5f, animationSpec = tween(400))
                            )
                        } else {
                            (androidx.compose.animation.slideInVertically(animationSpec = tween(400)) { h -> h } +
                             fadeIn(animationSpec = tween(400)))
                            .togetherWith(
                                androidx.compose.animation.slideOutVertically(animationSpec = tween(400)) { h -> -h } +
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
    width: androidx.compose.ui.unit.Dp,
    totalHeight: androidx.compose.ui.unit.Dp,
    isActive: Boolean = false,
    remainingMins: Int? = null
) {
    val appColors = LocalAppColors.current
    val isDark = appColors == DarkAppColors
    val reduceMotion = rememberReduceMotion()
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val typeScale = appTypeScale(isBengali = language == Language.BN)
    val baseBackgroundColor = if (isActive) {
        androidx.compose.ui.graphics.lerp(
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
        androidx.compose.ui.graphics.lerp(baseBackgroundColor, appColors.accentText, 0.12f)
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
        val relevant = filtered.filter { it.className == query || query.startsWith(it.className + "-") }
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

private fun formatShortReason(reason: String?): String {
    val clean = reason?.lineSequence()?.firstOrNull()?.trim().orEmpty()
    if (clean.isEmpty()) return ""
    return if (clean.length > 60) clean.take(57) + "..." else clean
}

@Composable
fun RoutineStatusLine(
    refreshStatus: RefreshStatus,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val appColors = LocalAppColors.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)
    val statusText = remember(
        refreshStatus.lastUpdatedMillis,
        refreshStatus.lastRefreshFailed,
        refreshStatus.failure,
        refreshStatus.isOffline,
        language
    ) {
        formatStatusLine(
            lastUpdatedMillis = refreshStatus.lastUpdatedMillis,
            lastRefreshFailed = refreshStatus.lastRefreshFailed,
            failure = refreshStatus.failure,
            isOffline = refreshStatus.isOffline,
            language = language
        )
    }

    val isDataOrVerificationError = refreshStatus.lastRefreshFailed &&
        (refreshStatus.failure is FetchFailure.BadData || refreshStatus.failure is FetchFailure.Rejected)

    Text(
        text = statusText,
        style = typeScale.label,
        maxLines = if (language == Language.BN) Int.MAX_VALUE else 2,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.Start,
        color = if (isDataOrVerificationError) appColors.danger else appColors.textSecondary,
        modifier = modifier
            .fillMaxWidth()
            .testTag("routine_status_text")
    )
}

@Composable
fun LanguageTogglePill(
    language: Language,
    onToggle: () -> Unit,
    contentDescriptionText: String,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val strings = appStrings(language)

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 48.dp)
            .semantics { contentDescription = contentDescriptionText },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(vertical = Spacing.sm)
                .clip(RoundedCornerShape(Radii.control))
                .background(Color.White.copy(alpha = 0.14f))
        )
        Row(
            modifier = Modifier
                .selectableGroup()
                .testTag("language_toggle"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val isEnglish = language == Language.EN
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(Radii.control))
                    .selectable(
                        selected = isEnglish,
                        role = Role.RadioButton,
                        onClick = { if (!isEnglish) onToggle() }
                    )
                    .semantics { contentDescription = strings.languageEnglishDesc },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = Spacing.xs)
                        .height(24.dp)
                        .clip(RoundedCornerShape(Spacing.xs))
                        .background(if (isEnglish) Color.White else Color.Transparent)
                        .padding(horizontal = Spacing.sm),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "EN",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isEnglish) appColors.primaryDeep else Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                }
            }
            val isBengali = language == Language.BN
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .clip(RoundedCornerShape(Radii.control))
                    .selectable(
                        selected = isBengali,
                        role = Role.RadioButton,
                        onClick = { if (!isBengali) onToggle() }
                    )
                    .semantics { contentDescription = strings.languageBengaliDesc },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .padding(horizontal = Spacing.xs)
                        .height(24.dp)
                        .clip(RoundedCornerShape(Spacing.xs))
                        .background(if (isBengali) Color.White else Color.Transparent)
                        .padding(horizontal = Spacing.sm),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "বাং",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 1.45.em,
                        color = if (isBengali) appColors.primaryDeep else Color.White.copy(alpha = 0.90f),
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                }
            }
        }
    }
}

@Composable
fun HeaderComponent(
    isDarkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onLanguageToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)
    val reduceMotion = rememberReduceMotion()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(appColors.primaryDeep)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = Spacing.lg, vertical = Spacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = R.drawable.school_logo),
                    contentDescription = strings.schoolLogoDesc,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.height(44.dp)
                )

                Spacer(modifier = Modifier.width(Spacing.sm))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.schoolName,
                        style = typeScale.pageTitle.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = Int.MAX_VALUE,
                        softWrap = true,
                        overflow = TextOverflow.Clip,
                        color = Color.White
                    )
                    Text(
                        text = strings.schoolLocation,
                        style = typeScale.label,
                        maxLines = Int.MAX_VALUE,
                        softWrap = true,
                        overflow = TextOverflow.Clip,
                        color = DarkAppColors.primary
                    )
                }

                Spacer(modifier = Modifier.width(Spacing.sm))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LanguageTogglePill(
                        language = language,
                        onToggle = onLanguageToggle,
                        contentDescriptionText = strings.languageToggleDesc
                    )

                    val rotation by androidx.compose.animation.core.animateFloatAsState(
                        targetValue = if (isDarkTheme) 360f else 0f,
                        animationSpec = if (reduceMotion) snap() else tween(
                            durationMillis = 500,
                            easing = androidx.compose.animation.core.FastOutSlowInEasing
                        ),
                        label = "ThemeRotation"
                    )

                    IconButton(
                        onClick = onThemeToggle,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier.rotate(rotation),
                            contentAlignment = Alignment.Center
                        ) {
                            androidx.compose.animation.Crossfade(
                                targetState = isDarkTheme,
                                animationSpec = if (reduceMotion) snap() else tween(durationMillis = 500),
                                label = "ThemeCrossfade"
                            ) { darkTheme ->
                                if (darkTheme) {
                                    Icon(
                                        imageVector = Icons.Outlined.WbSunny,
                                        contentDescription = strings.switchToLightModeDesc,
                                        tint = Color.White
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.Nightlight,
                                        contentDescription = strings.switchToDarkModeDesc,
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = strings.welcomeSubtitle,
                style = typeScale.label.copy(fontWeight = FontWeight.Normal),
                color = DarkAppColors.primary,
                maxLines = Int.MAX_VALUE,
                softWrap = true,
                overflow = TextOverflow.Clip,
                modifier = Modifier.padding(top = Spacing.sm)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(appColors.accent)
        )
    }
}

@Composable
fun ModeTabBar(
    selectedMode: SearchMode,
    onModeSelected: (SearchMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)
    val reduceMotion = rememberReduceMotion()

    val tabs = listOf(
        Triple(SearchMode.BY_TEACHER, Icons.Outlined.Person, strings.modeByTeacherLabel),
        Triple(SearchMode.BY_CLASS, Icons.Outlined.School, strings.modeByClassLabel),
        Triple(SearchMode.BY_PERIOD, Icons.Outlined.Schedule, strings.modeByPeriodLabel)
    )
    val selectedIndex = tabs.indexOfFirst { it.first == selectedMode }.coerceAtLeast(0)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val tabWidth = maxWidth / tabs.size
        val indicatorOffset by animateDpAsState(
            targetValue = tabWidth * selectedIndex,
            animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
            label = "TabIndicatorOffset"
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max)
                .selectableGroup()
        ) {
            tabs.forEach { (mode, icon, label) ->
                val isSelected = mode == selectedMode
                val tabBackground by animateColorAsState(
                    targetValue = if (isSelected) appColors.primary.copy(alpha = 0.08f) else Color.Transparent,
                    animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
                    label = "TabBackground"
                )
                val tabContentColor by animateColorAsState(
                    targetValue = if (isSelected) appColors.primary else appColors.textSecondary,
                    animationSpec = if (reduceMotion) snap() else tween(durationMillis = 150),
                    label = "TabContentColor"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .defaultMinSize(minHeight = 56.dp)
                        .background(tabBackground)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onModeSelected(mode) }
                        )
                        .padding(horizontal = Spacing.xs, vertical = Spacing.xs),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tabContentColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(Spacing.xs))
                    Text(
                        text = label,
                        style = typeScale.tableMain.copy(
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = tabContentColor,
                        textAlign = TextAlign.Center,
                        maxLines = Int.MAX_VALUE,
                        softWrap = true,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(1.dp)
                .background(appColors.border)
        )

        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .offset(x = indicatorOffset)
                .width(tabWidth)
                .height(2.dp)
                .background(appColors.primary)
        )
    }
}

@Composable
fun RoutineTableSkeleton(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val pulseAlpha = if (reduceMotion) {
        0.12f
    } else {
        val transition = rememberInfiniteTransition(label = "routineSkeletonPulse")
        val animatedAlpha by transition.animateFloat(
            initialValue = 0.05f,
            targetValue = 0.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "routineSkeletonAlpha"
        )
        animatedAlpha
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radii.table),
        color = appColors.surface,
        border = BorderStroke(1.dp, appColors.border),
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(appColors.tableHeader)
                    .padding(horizontal = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.25f))
                )
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.20f))
                    )
                }
            }

            repeat(5) {
                HorizontalDivider(thickness = 1.dp, color = appColors.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .fillMaxHeight()
                            .background(appColors.dayColumn)
                            .padding(horizontal = Spacing.md),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(appColors.textPrimary.copy(alpha = pulseAlpha))
                        )
                    }
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(appColors.border)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = Spacing.sm),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(appColors.textPrimary.copy(alpha = pulseAlpha))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageStateBox(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    headline: String,
    nextStep: String,
    lineHeight: TextUnit,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val language = LocalLanguage.current
    val typeScale = appTypeScale(isBengali = language == Language.BN)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
        shape = RoundedCornerShape(Radii.table),
        color = appColors.surface,
        border = BorderStroke(1.dp, if (isError) appColors.danger else appColors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isError) appColors.danger else appColors.textSecondary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = headline,
                style = typeScale.body.copy(fontWeight = FontWeight.Medium),
                color = appColors.textPrimary,
                textAlign = TextAlign.Center,
                lineHeight = lineHeight
            )
            Text(
                text = nextStep,
                style = typeScale.label,
                color = appColors.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = lineHeight
            )
        }
    }
}

