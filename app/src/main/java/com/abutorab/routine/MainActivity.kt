package com.abutorab.routine

import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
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
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.content.Context
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.RefreshOutcome
import com.abutorab.routine.ui.RefreshStatus
import com.abutorab.routine.ui.RoutineUiState
import com.abutorab.routine.ui.RoutineViewModel
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.MyApplicationTheme
import java.util.Calendar
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen

import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.animation.togetherWith
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Nightlight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Schedule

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

fun getCurrentPeriodNum(): Int {
    val currentTime = Calendar.getInstance()
    val currentMin = currentTime.get(Calendar.HOUR_OF_DAY) * 60 + currentTime.get(Calendar.MINUTE)
    
    for (p in periodsConfig) {
        if (p.num == -1) continue
        val range = p.time.split("-")
        if (range.size == 2) {
            val startMin = parseToMinutesHelper(range[0])
            val endMin = parseToMinutesHelper(range[1])
            if (currentMin in startMin..endMin) {
                return p.num
            }
        }
    }
    return 1
}

fun getInitialDayRowIndex(calendar: Calendar = Calendar.getInstance()): Int {
    val dayValue = calendar.get(Calendar.DAY_OF_WEEK) + 1
    val idx = daysConfig.indexOfFirst { it.first == dayValue }
    return if (idx >= 0) idx else 0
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
        lifecycleScope.launch {
            delay(2000)
            keepSplashScreen = false
        }
        installSplashScreen().setKeepOnScreenCondition { keepSplashScreen }
        super.onCreate(savedInstanceState)
        
        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                viewModel.pollDataUpdates()
            }
        }

        enableEdgeToEdge()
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
            var darkTheme by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Boolean?>(null) }
            val isDark = darkTheme ?: androidx.compose.foundation.isSystemInDarkTheme()
            CompositionLocalProvider(LocalLanguage provides language) {
                MyApplicationTheme(darkTheme = isDark) {
                    val snackbarHostState = remember { SnackbarHostState() }
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                    ) { innerPadding ->
                        RoutineApp(
                            viewModel = viewModel,
                            isDarkTheme = isDark,
                            onThemeToggle = { darkTheme = !isDark },
                            onLanguageToggle = onLanguageToggle,
                            snackbarHostState = snackbarHostState,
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
    snackbarHostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified
    val currentLanguage by rememberUpdatedState(language)

    val uiState by viewModel.uiState.collectAsState()
    val searchMode by viewModel.searchMode.collectAsState()
    val selectedQuery by viewModel.selectedQuery.collectAsState()
    val refreshStatus by viewModel.refreshStatus.collectAsState()

    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.refreshOutcomes.collect { outcome ->
            val activeStrings = appStrings(currentLanguage)
            val message = when (outcome) {
                is RefreshOutcome.Updated -> activeStrings.snackbarUpdated
                is RefreshOutcome.UpToDate -> activeStrings.snackbarUpToDate
                is RefreshOutcome.NoNetwork -> activeStrings.snackbarFailed(activeStrings.reasonNoNetwork)
                is RefreshOutcome.Failed -> activeStrings.snackbarFailed(formatShortReason(outcome.reason, activeStrings))
            }
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message)
        }
    }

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HeaderComponent(
            isDarkTheme = isDarkTheme,
            onThemeToggle = onThemeToggle,
            onLanguageToggle = onLanguageToggle,
            isRefreshing = refreshStatus.isRefreshing,
            onRefreshClick = { viewModel.refreshRoutine() },
            modifier = Modifier.padding(bottom = 6.dp)
        )

        RoutineStatusLine(
            refreshStatus = refreshStatus,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = searchMode == SearchMode.BY_TEACHER,
                onClick = { viewModel.setMode(SearchMode.BY_TEACHER) },
                label = { Text(strings.modeByTeacher, lineHeight = bnLineHeight) }
            )
            FilterChip(
                selected = searchMode == SearchMode.BY_CLASS,
                onClick = { viewModel.setMode(SearchMode.BY_CLASS) },
                label = { Text(strings.modeByClass, lineHeight = bnLineHeight) }
            )
            FilterChip(
                selected = searchMode == SearchMode.BY_PERIOD,
                onClick = { viewModel.setMode(SearchMode.BY_PERIOD) },
                label = { Text(strings.modeByPeriod, lineHeight = bnLineHeight) }
            )
        }

        when (val state = uiState) {
            is RoutineUiState.Loading -> {
                CircularProgressIndicator(modifier = Modifier.padding(top = 48.dp))
                Text(strings.loadingSchedule, lineHeight = bnLineHeight, modifier = Modifier.padding(top = 16.dp))
            }
            is RoutineUiState.Error -> {
                Text(
                    text = if (language == Language.BN) strings.loadScheduleError else state.message,
                    color = MaterialTheme.colorScheme.error,
                    lineHeight = bnLineHeight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 48.dp)
                )
                Button(onClick = { viewModel.loadData() }, modifier = Modifier.padding(top = 16.dp)) {
                    Text(strings.retry, lineHeight = bnLineHeight)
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
                            mutableStateOf(getCurrentPeriodNum().takeIf { it != -1 } ?: 1)
                        }
                        val periodListState = androidx.compose.foundation.lazy.rememberLazyListState()
                        
                        val validPeriods = periodsConfig.filter { it.num != -1 }
                        
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                    ) {
                        var dayExpanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = dayExpanded,
                            onExpandedChange = { dayExpanded = !dayExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                modifier = Modifier.menuAnchor().fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (daysConfig.any { it.first == selectedDay }) displayDay(selectedDay, language) else strings.dayFallback,
                                        modifier = Modifier.weight(1f),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyLarge,
                                        lineHeight = bnLineHeight
                                    )
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayExpanded)
                                }
                            }
                            ExposedDropdownMenu(
                                expanded = dayExpanded,
                                onDismissRequest = { dayExpanded = false }
                            ) {
                                daysConfig.forEach { (dVal, _) ->
                                    DropdownMenuItem(
                                        text = { Text(displayDay(dVal, language), lineHeight = bnLineHeight) },
                                        onClick = { selectedDay = dVal; dayExpanded = false }
                                    )
                                }
                            }
                        }
                        
                        var periodExpanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = periodExpanded,
                            onExpandedChange = { periodExpanded = !periodExpanded },
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                modifier = Modifier.menuAnchor().fillMaxWidth().height(56.dp),
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = if (validPeriods.any { it.num == selectedPeriod }) displayPeriodName(selectedPeriod, language) else strings.periodFallback,
                                        modifier = Modifier.weight(1f),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyLarge,
                                        lineHeight = bnLineHeight
                                    )
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = periodExpanded)
                                }
                            }
                            ExposedDropdownMenu(
                                expanded = periodExpanded,
                                onDismissRequest = { periodExpanded = false }
                            ) {
                                validPeriods.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(displayPeriodName(p.num, language), lineHeight = bnLineHeight) },
                                        onClick = { selectedPeriod = p.num; periodExpanded = false }
                                    )
                                }
                            }
                        }
                    }
                    val periodEntries = state.entries.filter { it.day == selectedDay && it.period == selectedPeriod }.sortedBy { it.className }
                    val allTeachers = viewModel.teachers
                    val busyTeachers = periodEntries.map { it.teacher }.toSet()
                    val freeTeachers = allTeachers.filter { it !in busyTeachers }.sorted()
                    
                    if (periodEntries.isEmpty() && freeTeachers.isEmpty()) {
                        Text(
                            text = strings.noClassesScheduled,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = bnLineHeight,
                            modifier = Modifier.padding(top = 48.dp)
                        )
                    } else {
                        androidx.compose.foundation.lazy.LazyColumn(
                            state = periodListState,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp)
                        ) {
                            items(periodEntries.size) { index ->
                                val entry = periodEntries[index]
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = displayClass(entry.className, language),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                lineHeight = bnLineHeight
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = displaySubject(entry.subject, language),
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                                lineHeight = bnLineHeight
                                            )
                                        }
                                        Text(
                                            text = entry.teacher,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.clickable {
                                                previousMode = searchMode.name
                                                previousQuery = selectedQuery
                                                viewModel.setMode(SearchMode.BY_TEACHER)
                                                viewModel.setQuery(entry.teacher)
                                            }.padding(4.dp)
                                        )
                                    }
                                }
                            }
                            if (freeTeachers.isNotEmpty()) {
                                item {
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp)
                                        ) {
                                            Text(
                                                text = strings.restHeading,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                lineHeight = bnLineHeight
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            androidx.compose.foundation.layout.FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                freeTeachers.forEach { teacher ->
                                                    androidx.compose.material3.Surface(
                                                        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        shadowElevation = 2.dp,
                                                        modifier = Modifier.clickable {
                                                            previousMode = searchMode.name
                                                            previousQuery = selectedQuery
                                                            viewModel.setMode(SearchMode.BY_TEACHER)
                                                            viewModel.setQuery(teacher)
                                                        }
                                                    ) {
                                                        Text(
                                                            text = teacher,
                                                            style = MaterialTheme.typography.titleMedium,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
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
                } else {
                    val options = if (searchMode == SearchMode.BY_CLASS) viewModel.classes else viewModel.teachers
                    
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { expanded = !expanded },
                        modifier = Modifier.padding(bottom = 24.dp)
                    ) {
                        Surface(
                            modifier = Modifier.menuAnchor().width(240.dp).height(56.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val anchorText = selectedQuery?.let {
                                    if (searchMode == SearchMode.BY_CLASS) displayClass(it, language) else it
                                } ?: if (searchMode == SearchMode.BY_TEACHER) strings.selectTeacherHint else strings.selectClassHint
                                Text(
                                    text = anchorText,
                                    modifier = Modifier.weight(1f),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodyLarge,
                                    lineHeight = bnLineHeight
                                )
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                            }
                        }
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false }
                        ) {
                            options.forEach { option ->
                                val label = if (searchMode == SearchMode.BY_CLASS) displayClass(option, language) else option
                                DropdownMenuItem(
                                    text = { Text(label, lineHeight = bnLineHeight) },
                                    onClick = {
                                        viewModel.setQuery(option)
                                        expanded = false
                                    }
                                )
                            }
                        }
                    }

                    val currentQuery = selectedQuery
                    val isQuerySelected = currentQuery != null
                    androidx.compose.animation.AnimatedContent(
                        targetState = isQuerySelected,
                        transitionSpec = {
                            (androidx.compose.animation.fadeIn(animationSpec = androidx.compose.animation.core.tween(500, delayMillis = 90)) +
                             androidx.compose.animation.scaleIn(initialScale = 0.92f, animationSpec = androidx.compose.animation.core.tween(500)))
                            .togetherWith(
                                 androidx.compose.animation.fadeOut(animationSpec = androidx.compose.animation.core.tween(90)) +
                                 androidx.compose.animation.scaleOut(targetScale = 0.92f, animationSpec = androidx.compose.animation.core.tween(90))
                            )
                        },
                        label = "TableFormationAnimation",
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) { hasQuery ->
                        if (hasQuery && currentQuery != null) {
                            val relevantEntries = state.entries.filter { 
                                if (searchMode == SearchMode.BY_CLASS) {
                                    it.className == currentQuery || currentQuery.startsWith(it.className + "-")
                                }
                                else it.teacher == currentQuery
                            }

                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                val titleText = if (searchMode == SearchMode.BY_CLASS) {
                                    strings.classScheduleTitle(displayClass(currentQuery, language))
                                } else {
                                    strings.teacherRoutineTitle(currentQuery)
                                }
                                
                                Text(
                                    text = titleText,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 16.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                    lineHeight = bnLineHeight
                                )

                                if (relevantEntries.isEmpty()) {
                                    Text(
                                        text = strings.noScheduleFound,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 48.dp),
                                        textAlign = TextAlign.Center,
                                        lineHeight = bnLineHeight
                                    )
                                } else {
                                    RoutineTableWrapper(
                                        entries = relevantEntries,
                                        allEntries = state.entries,
                                        mode = searchMode,
                                        query = currentQuery,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (searchMode == SearchMode.BY_TEACHER) {
                                        TeacherStatistics(entries = relevantEntries)
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                                Text(
                                    text = if (searchMode == SearchMode.BY_CLASS) strings.pleaseSelectClass else strings.pleaseSelectTeacher,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 48.dp),
                                    textAlign = TextAlign.Center,
                                    lineHeight = bnLineHeight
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

@Composable
fun RoutineTableWrapper(
    entries: List<RoutineEntry>,
    allEntries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    modifier: Modifier = Modifier
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var minScale by remember { mutableFloatStateOf(1f) }
    val offsetX = remember { androidx.compose.animation.core.Animatable(0f) }
    val offsetY = remember { androidx.compose.animation.core.Animatable(0f) }
    var initialSetupDone by remember { mutableStateOf(false) }
    var initialScaleApplied by remember { mutableStateOf(false) }
    var lastMode by remember { mutableStateOf(mode) }
    if (lastMode != mode) {
        lastMode = mode
        initialSetupDone = false
        initialScaleApplied = false
    }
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

    val language = LocalLanguage.current
    val strings = appStrings(language)
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified

    if (popupInfo != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { popupInfo = null },
            title = {
                val names = popupInfo!!.classNames
                Text(
                    text = if (names.size == 1) {
                        strings.popupSingleClassTitle(displayClass(names.first(), language))
                    } else {
                        strings.popupMultiClassTitle(names.joinToString(", ") { displayClass(it, language) })
                    },
                    lineHeight = bnLineHeight
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                    val info = popupInfo!!
                    info.classNames.forEach { className ->
                        val prevPeriod = if (info.period == 1 || info.period == 5) null else info.period - 1
                        val nextPeriod = if (info.period == 4 || info.period == 7) null else info.period + 1
                        
                        val prevEntries = prevPeriod?.let { p -> 
                            allEntries.filter { it.day == info.day && it.period == p && (it.className == className || it.className.startsWith("$className-") || className.startsWith("${it.className}-")) } 
                        } ?: emptyList()
                        val nextEntries = nextPeriod?.let { p -> 
                            allEntries.filter { it.day == info.day && it.period == p && (it.className == className || it.className.startsWith("$className-") || className.startsWith("${it.className}-")) } 
                        } ?: emptyList()
                        
                        if (info.classNames.size > 1) {
                            Text(
                                text = displayClass(className, language),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                lineHeight = bnLineHeight,
                                modifier = Modifier.padding(bottom = 8.dp, top = if (info.classNames.indexOf(className) > 0) 8.dp else 0.dp)
                            )
                        }
                        
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            if (prevPeriod != null) {
                                AdjacentClassCard(
                                    isNext = false,
                                    entries = prevEntries,
                                    mainClassName = className,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            if (nextPeriod != null) {
                                AdjacentClassCard(
                                    isNext = true,
                                    entries = nextEntries,
                                    mainClassName = className,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { popupInfo = null }) {
                    Text(strings.close, lineHeight = bnLineHeight)
                }
            }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clipToBounds()
    ) {
        val availableWidthScope = maxWidth
        val availableHeightScope = maxHeight
        val availableWidthPx = constraints.maxWidth.toFloat()
        val availableHeightPx = constraints.maxHeight.toFloat()
        val currentAvailableWidthPx by rememberUpdatedState(availableWidthPx)
        val currentAvailableHeightPx by rememberUpdatedState(availableHeightPx)
        
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = { centroid: Offset ->
                            coroutineScope.launch {
                                // Toggle between minScale and readableScale
                                val readableScale = maxOf(minScale, 0.85f).coerceAtMost(1f)
                                val midpoint = (minScale + readableScale) / 2f
                                val targetScale = if (scale < midpoint) readableScale else minScale
                                androidx.compose.animation.core.animate(
                                    initialValue = scale,
                                    targetValue = targetScale,
                                    animationSpec = androidx.compose.animation.core.tween(300)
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
                        },
                        onLongPress = { centroid: Offset ->
                            val activeMode = currentMode
                            val activeQuery = currentQuery
                            if (activeMode == SearchMode.BY_TEACHER && activeQuery.isNotBlank() && activeQuery != "-") {
                                val contentX = (centroid.x - offsetX.value) / scale
                                val contentY = (centroid.y - offsetY.value) / scale
                                val contentXDp = with(density) { contentX.toDp().value }

                                val effectiveHeaderPx = if (headerHeightPx > 0) headerHeightPx.toFloat() else with(density) { 56.dp.toPx() }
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
                                        var currentX = 100f
                                        var foundPeriod: Int? = null
                                        for (p in periodsConfig) {
                                            val pWidth = if (p.num == -1) 50f else 110f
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
            val desiredWidthDp = 900.dp

            if (!initialScaleApplied && availableWidthScope.value > 0) {
                val ratio = if (availableWidthScope < desiredWidthDp) {
                    (availableWidthScope.value / desiredWidthDp.value)
                } else {
                    1f
                }
                minScale = ratio
                scale = maxOf(ratio, 0.85f).coerceAtMost(1f)
                initialScaleApplied = true
            }

            val allRowsMeasured = rowHeightsPx.all { it > 0 }
            LaunchedEffect(
                initialSetupDone,
                mode,
                tableSize,
                headerHeightPx,
                allRowsMeasured,
                availableWidthPx,
                availableHeightPx
            ) {
                if (!initialSetupDone &&
                    availableWidthPx > 0f &&
                    availableHeightPx > 0f &&
                    tableSize.width > 0 &&
                    tableSize.height > 0 &&
                    headerHeightPx > 0 &&
                    allRowsMeasured
                ) {
                    val ratio = if (availableWidthScope < desiredWidthDp) {
                        (availableWidthScope.value / desiredWidthDp.value)
                    } else {
                        1f
                    }
                    val readableScale = maxOf(ratio, 0.85f).coerceAtMost(1f)
                    minScale = ratio
                    scale = readableScale

                    val targetDayIndex = getInitialDayRowIndex()
                    val targetPeriodNum = getInitialPeriodNum()

                    var colStartDp = 100f
                    var colWidthDp = 110f
                    for (p in periodsConfig) {
                        val pWidth = if (p.num == -1) 50f else 110f
                        if (p.num == targetPeriodNum) {
                            colWidthDp = pWidth
                            break
                        }
                        colStartDp += pWidth
                    }

                    val colCenterPx = with(density) { (colStartDp + colWidthDp / 2f).dp.toPx() }
                    val rowTopPx = headerHeightPx.toFloat() + (0 until targetDayIndex).sumOf { rowHeightsPx[it] }.toFloat()
                    val rowHeightPx = rowHeightsPx[targetDayIndex].toFloat()
                    val rowCenterPx = rowTopPx + rowHeightPx / 2f

                    val contentWidth = tableSize.width * readableScale
                    val contentHeight = tableSize.height * readableScale
                    val minX = minOf(0f, availableWidthPx - contentWidth)
                    val minY = minOf(0f, availableHeightPx - contentHeight)

                    val targetX = (availableWidthPx / 2f - colCenterPx * readableScale).coerceIn(minX, 0f)
                    val targetY = (availableHeightPx / 2f - rowCenterPx * readableScale).coerceIn(minY, 0f)

                    offsetX.snapTo(targetX)
                    offsetY.snapTo(targetY)
                    initialSetupDone = true
                }
            }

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
                    rowHeightsPx = rowHeightsPx,
                    onHeaderHeightMeasured = { headerHeightPx = it },
                    onRowHeightMeasured = { index, heightPx ->
                        if (index in rowHeightsPx.indices && rowHeightsPx[index] != heightPx) {
                            rowHeightsPx[index] = heightPx
                        }
                    },
                    modifier = Modifier
                        .requiredWidth(desiredWidthDp)
                        .onSizeChanged { tableSize = it }
                )
            }
        }
    }
}

data class PopupInfo(val day: Int, val period: Int, val classNames: List<String>)

@Composable
fun RoutineTable(
    entries: List<RoutineEntry>,
    allEntries: List<RoutineEntry>,
    mode: SearchMode,
    query: String,
    rowHeightsPx: List<Int> = emptyList(),
    onHeaderHeightMeasured: (Int) -> Unit = {},
    onRowHeightMeasured: (Int, Int) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var currentTime by remember { mutableStateOf(Calendar.getInstance()) }
    LaunchedEffect(Unit) {
        while(isActive) {
            delay(10000L) // 10 seconds
            currentTime = Calendar.getInstance()
        }
    }

    fun parseToMinutes(timeStr: String): Int {
        val parts = timeStr.split(":")
        if (parts.size != 2) return 0
        var h = parts[0].toInt()
        val m = parts[1].toInt()
        if (h in 1..8) h += 12 // Map 01:xx PM to 13:xx
        return h * 60 + m
    }

    fun isPeriodActive(timeStr: String): Boolean {
        val range = timeStr.split("-")
        if (range.size != 2) return false
        val startMin = parseToMinutes(range[0])
        val endMin = parseToMinutes(range[1])
        val currentMin = currentTime.get(Calendar.HOUR_OF_DAY) * 60 + currentTime.get(Calendar.MINUTE)
        return currentMin in startMin..endMin
    }

    fun getRemainingMins(timeStr: String): Int {
        val range = timeStr.split("-")
        if (range.size != 2) return 0
        val endMin = parseToMinutes(range[1])
        val currentMin = currentTime.get(Calendar.HOUR_OF_DAY) * 60 + currentTime.get(Calendar.MINUTE)
        return maxOf(0, endMin - currentMin)
    }

    fun isDayActive(dayValue: Int): Boolean {
        // Calendar.SUNDAY is 1, Calendar.MONDAY is 2. 
        // Our data uses 2 for Sunday, 3 for Monday
        return (currentTime.get(Calendar.DAY_OF_WEEK) + 1) == dayValue
    }

    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val density = androidx.compose.ui.platform.LocalDensity.current
    val language = LocalLanguage.current
    val strings = appStrings(language)

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF34495E))
                .onSizeChanged { onHeaderHeightMeasured(it.height) }
        ) {
            HeaderCell(strings.tableDayHeader, 100.dp)
            periodsConfig.forEach { p ->
                if (p.num == -1) {
                    HeaderCell(strings.tableBreakHeader, 50.dp, isTiffin = true, isActive = isPeriodActive(p.time)) 
                } else {
                    HeaderCell(
                        text = displayPeriodName(p.num, language),
                        width = 110.dp,
                        isActive = isPeriodActive(p.time),
                        time = displayPeriodTime(p.time, language)
                    )
                }
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.fillMaxWidth()) {
                daysConfig.forEachIndexed { rowIndex, (dayValue, _) ->
                    val activeDay = isDayActive(dayValue)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max)
                            .onSizeChanged { onRowHeightMeasured(rowIndex, it.height) }
                    ) {
                        Cell(displayDay(dayValue, language), 100.dp, isDark = true, height = 80.dp, isActive = activeDay)

                        periodsConfig.forEach { p ->
                            if (p.num == -1) {
                                Spacer(
                                    modifier = Modifier
                                        .width(50.dp)
                                        .fillMaxHeight()
                                )
                            } else {
                                val activePeriod = isPeriodActive(p.time)
                                val text = getCellText(entries, dayValue, p.num, mode, query, language)
                                val activeCell = activePeriod && activeDay
                                val remMins = if (activeCell) getRemainingMins(p.time) else null
                                Cell(text, 110.dp, isDark = false, height = 80.dp, isActive = activeCell, remainingMins = remMins)
                            }
                        }
                    }
                }
            }

            val tiffinPeriod = periodsConfig.first { it.num == -1 }
            val activeTiffin = isPeriodActive(tiffinPeriod.time)
            val tiffinRemMins = if (activeTiffin) getRemainingMins(tiffinPeriod.time) else null
            val totalRowsHeightPx = rowHeightsPx.sum()
            val totalRowsHeightDp = with(density) {
                if (totalRowsHeightPx > 0) totalRowsHeightPx.toDp() else 80.dp * daysConfig.size
            }
            Box(modifier = Modifier.padding(start = 540.dp)) {
                TiffinBreakCell(50.dp, totalRowsHeightDp, isActive = activeTiffin, remainingMins = tiffinRemMins)
            }
        }
    }
}

@Composable
fun HeaderCell(text: String, width: androidx.compose.ui.unit.Dp, isTiffin: Boolean = false, isActive: Boolean = false, time: String? = null) {
    val baseBackgroundColor = when {
        isActive && !isTiffin -> Color(0xFF3498DB) // Blue highlight for active period
        isTiffin -> Color(0xFFE74C3C) // Red for break
        else -> Color(0xFF34495E) // Dark blue default
    }
    
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    
    val targetBackgroundColor = if (isHovered) {
        if (isTiffin) Color(0xFFC0392B)
        else if (isActive && !isTiffin) Color(0xFF2980B9)
        else Color(0xFF2C3E50)
    } else {
        baseBackgroundColor
    }
    
    val animatedBackgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(durationMillis = 150),
        label = "headerBgColor"
    )

    val language = LocalLanguage.current
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified
    val textColor = Color.White
    
    Box(
        modifier = Modifier
            .width(width)
            .height(56.dp)
            .background(animatedBackgroundColor)
            .border(if (isActive && !isTiffin) 1.5.dp else 0.5.dp, if (isActive && !isTiffin) Color(0xFF2980B9) else Color(0xFFE0E0E0))
            .hoverable(interactionSource = interactionSource),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                fontWeight = FontWeight.Bold,
                color = textColor,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleMedium,
                lineHeight = bnLineHeight,
                maxLines = 1,
                softWrap = false
            )
            if (time != null) {
                Text(
                    text = time,
                    color = textColor.copy(alpha = 0.8f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    lineHeight = bnLineHeight,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun AdjacentClassCard(
    isNext: Boolean,
    entries: List<RoutineEntry>,
    mainClassName: String,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified

    androidx.compose.material3.Card(
        modifier = modifier.padding(4.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ),
        elevation = androidx.compose.material3.CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier.padding(8.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!isNext) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.ArrowBack,
                        contentDescription = strings.previous,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text(
                    text = if (isNext) strings.next else strings.previous,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    lineHeight = bnLineHeight
                )
                if (isNext) {
                    Spacer(modifier = Modifier.width(4.dp))
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Filled.ArrowForward,
                        contentDescription = strings.next,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            if (entries.isEmpty()) {
                Text(strings.free, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, lineHeight = bnLineHeight)
                Text("-", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                entries.forEachIndexed { index, entry ->
                    val tName = entry.teacher.takeIf { it.isNotBlank() } ?: strings.free
                    val sub = entry.subject.takeIf { it.isNotBlank() }?.let { displaySubject(it, language) } ?: strings.notAvailable
                    val displaySub = sub + if (entry.className != mainClassName) " (${displayClass(entry.className, language)})" else ""
                    Text(
                        text = tName,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = displaySub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        lineHeight = bnLineHeight
                    )
                    if (index < entries.size - 1) {
                        androidx.compose.material3.HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp).fillMaxWidth(0.5f), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                    }
                }
            }
        }
    }
}

@Composable
fun Cell(text: String, width: androidx.compose.ui.unit.Dp, isDark: Boolean, height: androidx.compose.ui.unit.Dp = 80.dp, isActive: Boolean = false, remainingMins: Int? = null) {
    val baseBackgroundColor = when {
        isDark && isActive -> Color(0xFFC6E0F5) // Highlight day
        isActive -> Color(0xFFEAF2F8) // Highlight cell
        isDark -> Color(0xFFDFE4E8) // Day column background from image
        else -> Color(0xFFFFFFFF) // Standard content background
    }

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    
    val targetBackgroundColor = if (isHovered) {
        if (isDark && isActive) Color(0xFFB5D5EF)
        else if (isActive) Color(0xFFDCEAF5)
        else if (isDark) Color(0xFFD2D8DF)
        else Color(0xFFF5F7F9)
    } else {
        baseBackgroundColor
    }
    
    val animatedBackgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(durationMillis = 150),
        label = "cellBgColor"
    )

    val language = LocalLanguage.current
    val strings = appStrings(language)
    val cellLineHeight = if (language == Language.BN) 1.45.em else 1.3.em

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .heightIn(min = height)
            .background(animatedBackgroundColor)
            .border(if (isActive) 1.5.dp else 0.5.dp, if (isActive) Color(0xFF3498DB) else Color(0xFFE0E0E0))
            .hoverable(interactionSource = interactionSource)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = text,
                transitionSpec = {
                    if (targetState.isNotBlank() && initialState.isBlank() || initialState == "-") {
                        (androidx.compose.animation.fadeIn(animationSpec = tween(400, delayMillis = 100)) + 
                         androidx.compose.animation.scaleIn(initialScale = 0.5f, animationSpec = tween(400, delayMillis = 100)))
                        .togetherWith(
                            androidx.compose.animation.fadeOut(animationSpec = tween(200)) + 
                            androidx.compose.animation.scaleOut(targetScale = 0.5f, animationSpec = tween(200))
                        )
                    } else if (targetState == "-" || targetState.isBlank()) {
                        androidx.compose.animation.fadeIn(animationSpec = tween(200))
                        .togetherWith(
                            androidx.compose.animation.fadeOut(animationSpec = tween(400)) + 
                            androidx.compose.animation.scaleOut(targetScale = 1.5f, animationSpec = tween(400))
                        )
                    } else {
                         (androidx.compose.animation.slideInVertically(animationSpec = tween(400)) { height -> height } + androidx.compose.animation.fadeIn(animationSpec = tween(400)))
                        .togetherWith(
                             androidx.compose.animation.slideOutVertically(animationSpec = tween(400)) { height -> -height } + androidx.compose.animation.fadeOut(animationSpec = tween(400))
                        )
                    }
                },
                label = "textAnimation"
            ) { currentText ->
                if (currentText.isNotBlank() && currentText != "-") {
                    Text(
                        text = currentText,
                        textAlign = TextAlign.Center,
                        style = if (isDark) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isDark || isActive) FontWeight.Bold else FontWeight.Medium,
                        color = if (isActive) Color(0xFF2980B9) else Color(0xFF333333),
                        lineHeight = cellLineHeight,
                        maxLines = Int.MAX_VALUE,
                        softWrap = true
                    )
                } else {
                    Text(
                        text = "-",
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF666666),
                        lineHeight = cellLineHeight
                    )
                }
            }
            if (remainingMins != null && !isDark) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = strings.minutesLeft(remainingMins),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE74C3C),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    lineHeight = cellLineHeight
                )
            }
        }
    }
}

@Composable
fun TiffinBreakCell(width: androidx.compose.ui.unit.Dp, totalHeight: androidx.compose.ui.unit.Dp, isActive: Boolean = false, remainingMins: Int? = null) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified
    val baseBackgroundColor = if (isActive) Color(0xFFFFD1AA) else Color(0xFFFFF0E6)

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    
    val targetBackgroundColor = if (isHovered) {
        if (isActive) Color(0xFFFFC08B)
        else Color(0xFFFFE0CA)
    } else {
        baseBackgroundColor
    }
    
    val animatedBackgroundColor by animateColorAsState(
        targetValue = targetBackgroundColor,
        animationSpec = tween(durationMillis = 150),
        label = "tiffinBgColor"
    )

    Box(
        modifier = Modifier
            .width(width)
            .height(totalHeight)
            .background(animatedBackgroundColor)
            .border(if (isActive) 1.5.dp else 0.5.dp, if (isActive) Color(0xFFE65100) else Color(0xFFE0E0E0))
            .hoverable(interactionSource = interactionSource),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isActive && remainingMins != null) {
                Text(
                    text = "${formatNumber(remainingMins, language)} ${strings.minuteShort}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFD84315),
                    fontWeight = FontWeight.Bold,
                    lineHeight = bnLineHeight,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Text(
                text = strings.tiffinVerticalLabel,
                color = Color(0xFFC06030),
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.titleMedium,
                letterSpacing = if (language == Language.BN) 0.sp else 2.sp,
                lineHeight = bnLineHeight,
                modifier = Modifier
                    .requiredWidth(totalHeight - if (isActive && remainingMins != null) 40.dp else 0.dp)
                    .rotate(-90f),
                maxLines = 1,
                softWrap = false,
                textAlign = TextAlign.Center
            )
        }
    }
}

fun getCellText(
    entries: List<RoutineEntry>,
    day: Int,
    period: Int,
    mode: SearchMode,
    query: String,
    language: Language = Language.EN
): String {
    val filtered = entries.filter { it.day == day && it.period == period }
    if (filtered.isEmpty()) return ""
    
    if (mode == SearchMode.BY_CLASS) {
        val relevant = filtered.filter { it.className == query || query.startsWith(it.className + "-") }
        if (relevant.isEmpty()) return ""

        val groupedBySubject = relevant.groupBy { it.subject }
        return groupedBySubject.entries.joinToString("\n") { (subject, refs) ->
            val teachers = refs.map { it.teacher }.distinct().joinToString("/")
            val shownSubject = displaySubject(subject, language)
            "$shownSubject ($teachers)"
        }
    } else {
        val relevant = filtered.filter { it.teacher == query }
        if (relevant.isEmpty()) return ""

        return relevant.joinToString("\n") {
            val shownClass = displayClass(it.className, language)
            val shownSubject = displaySubject(it.subject, language)
            "$shownClass\n$shownSubject"
        }
    }
}

private fun formatShortReason(reason: String?, strings: AppStrings): String {
    val clean = reason?.lineSequence()?.firstOrNull()?.trim().orEmpty()
    if (clean.isEmpty()) return strings.reasonUnknown
    return if (clean.length > 60) clean.take(57) + "..." else clean
}

@Composable
fun RoutineStatusLine(
    refreshStatus: RefreshStatus,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val statusText = remember(refreshStatus.lastUpdatedMillis, refreshStatus.lastRefreshFailed, language) {
        if (refreshStatus.lastUpdatedMillis == 0L) {
            if (refreshStatus.lastRefreshFailed) {
                strings.statusNeverUpdatedOffline
            } else {
                strings.statusNeverUpdated
            }
        } else {
            val formattedTime = formatStatusTimestamp(refreshStatus.lastUpdatedMillis, language)
            if (refreshStatus.lastRefreshFailed) {
                strings.statusUpdatedOffline(formattedTime)
            } else {
                strings.statusUpdated(formattedTime)
            }
        }
    }

    Text(
        text = statusText,
        fontSize = 12.sp,
        lineHeight = if (language == Language.BN) (12 * 1.45f).sp else TextUnit.Unspecified,
        maxLines = if (language == Language.BN) Int.MAX_VALUE else 1,
        overflow = if (language == Language.BN) TextOverflow.Clip else TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        color = if (refreshStatus.lastRefreshFailed) {
            MaterialTheme.colorScheme.error
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("routine_status_text")
    )
}

@Composable
fun LanguageTogglePill(
    language: Language,
    onToggle: () -> Unit,
    isDarkTheme: Boolean,
    contentDescriptionText: String,
    modifier: Modifier = Modifier
) {
    val activeBg = MaterialTheme.colorScheme.primary
    val activeText = MaterialTheme.colorScheme.onPrimary
    val inactiveText = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF2C3E50)
    val borderColor = inactiveText.copy(alpha = 0.4f)

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onToggle)
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .testTag("language_toggle")
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(30.dp)
                .clip(RoundedCornerShape(15.dp))
                .border(1.dp, borderColor, RoundedCornerShape(15.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(if (language == Language.EN) activeBg else Color.Transparent)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "EN",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (language == Language.EN) activeText else inactiveText
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .background(if (language == Language.BN) activeBg else Color.Transparent)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "বাং",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = (11 * 1.45f).sp,
                    color = if (language == Language.BN) activeText else inactiveText
                )
            }
        }
    }
}

@Composable
fun HeaderComponent(
    isDarkTheme: Boolean,
    onThemeToggle: () -> Unit,
    onLanguageToggle: () -> Unit,
    isRefreshing: Boolean,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            val rotation by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (isDarkTheme) 360f else 0f,
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                label = "ThemeRotation"
            )

            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.IconButton(
                    onClick = onRefreshClick,
                    enabled = !isRefreshing,
                    modifier = Modifier.testTag("refresh_button")
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF2C3E50)
                        )
                    } else {
                        androidx.compose.material3.Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = strings.refreshContentDesc,
                            tint = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF2C3E50)
                        )
                    }
                }

                LanguageTogglePill(
                    language = language,
                    onToggle = onLanguageToggle,
                    isDarkTheme = isDarkTheme,
                    contentDescriptionText = strings.languageToggleDesc
                )

                androidx.compose.material3.IconButton(
                    onClick = onThemeToggle
                ) {
                    Box(
                        modifier = Modifier.rotate(rotation),
                        contentAlignment = Alignment.Center
                    ) {
                        androidx.compose.animation.Crossfade(
                            targetState = isDarkTheme,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 500),
                            label = "ThemeCrossfade"
                        ) { darkTheme ->
                            if (darkTheme) {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Filled.WbSunny,
                                    contentDescription = strings.switchToLightThemeDesc,
                                    tint = Color(0xFFFFC107) // Amber/Gold for Sun
                                )
                            } else {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Filled.Nightlight,
                                    contentDescription = strings.switchToDarkThemeDesc,
                                    tint = Color(0xFF2C3E50) // Dark Blue for Moon
                                )
                            }
                        }
                    }
                }
            }
            
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 48.dp, start = 24.dp, end = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.school_logo),
                        contentDescription = strings.schoolLogoDesc,
                        modifier = Modifier
                            .size(48.dp)
                            .padding(end = 12.dp)
                    )
                    val textColor = if (isDarkTheme) Color(0xFFE2E8F0) else Color(0xFF34495E)
                    val defaultStyle = MaterialTheme.typography.headlineSmall
                    val textStyle = androidx.compose.runtime.remember(language, defaultStyle) {
                        androidx.compose.runtime.mutableStateOf(defaultStyle)
                    }
                    val readyToDraw = androidx.compose.runtime.remember(language) {
                        androidx.compose.runtime.mutableStateOf(false)
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = strings.schoolName,
                            style = textStyle.value,
                            fontWeight = FontWeight.Bold,
                            lineHeight = bnLineHeight,
                            maxLines = 1,
                            softWrap = false,
                            onTextLayout = { textLayoutResult ->
                                if (textLayoutResult.didOverflowWidth) {
                                    textStyle.value = textStyle.value.copy(fontSize = textStyle.value.fontSize * 0.9f)
                                } else {
                                    readyToDraw.value = true
                                }
                            },
                            modifier = Modifier.drawWithContent {
                                if (readyToDraw.value) drawContent()
                            },
                            textAlign = TextAlign.Center,
                            color = textColor
                        )
                        Text(
                            text = strings.schoolLocation,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            lineHeight = bnLineHeight,
                            textAlign = TextAlign.Center,
                            color = textColor
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = strings.welcomeSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = bnLineHeight,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                )
            }
        }
    }
}
