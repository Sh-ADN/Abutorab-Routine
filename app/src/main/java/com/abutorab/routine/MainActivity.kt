package com.abutorab.routine

import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.Lifecycle
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import android.content.Context
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.data.RoutineEntry
import com.abutorab.routine.ui.RefreshStatus
import com.abutorab.routine.ui.RoutineUiState
import com.abutorab.routine.ui.RoutineViewModel
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.MyApplicationTheme
import java.util.Calendar
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withTimeoutOrNull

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
                    Scaffold(
                        modifier = Modifier.fillMaxSize()
                    ) { innerPadding ->
                        RoutineApp(
                            viewModel = viewModel,
                            isDarkTheme = isDark,
                            onThemeToggle = { darkTheme = !isDark },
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
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified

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
            showWelcome = selectedQuery == null && searchMode != SearchMode.BY_PERIOD,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        RoutineStatusLine(
            refreshStatus = refreshStatus,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModePillButton(
                selected = searchMode == SearchMode.BY_TEACHER,
                onClick = { viewModel.setMode(SearchMode.BY_TEACHER) },
                icon = Icons.Filled.Person,
                label = strings.modeByTeacherLabel,
                lineHeight = bnLineHeight
            )
            ModePillButton(
                selected = searchMode == SearchMode.BY_CLASS,
                onClick = { viewModel.setMode(SearchMode.BY_CLASS) },
                icon = Icons.Filled.School,
                label = strings.modeByClassLabel,
                lineHeight = bnLineHeight
            )
            ModePillButton(
                selected = searchMode == SearchMode.BY_PERIOD,
                onClick = { viewModel.setMode(SearchMode.BY_PERIOD) },
                icon = Icons.Filled.Schedule,
                label = strings.modeByPeriodLabel,
                lineHeight = bnLineHeight
            )
        }

        when (val state = uiState) {
            is RoutineUiState.Loading -> {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 48.dp)
                )
                Text(
                    text = formatWaitingHeadline(
                        lastRefreshFailed = refreshStatus.lastRefreshFailed,
                        failure = refreshStatus.failure,
                        isOffline = refreshStatus.isOffline,
                        language = language
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    lineHeight = bnLineHeight,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp)
                )
                val serverReason = if (refreshStatus.lastRefreshFailed && !refreshStatus.isOffline) {
                    formatShortReason(refreshStatus.lastErrorReason)
                } else {
                    ""
                }
                if (serverReason.isNotEmpty()) {
                    Text(
                        text = serverReason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp)
                    )
                }
            }
            is RoutineUiState.Success -> {
                val appColors = LocalAppColors.current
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
                        val periodListState = androidx.compose.foundation.lazy.rememberLazyListState()

                        val validPeriods = periodsConfig.filter { it.num != -1 }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = strings.selectDayLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = if (language == Language.BN) 0.sp else 0.8.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    lineHeight = bnLineHeight,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                var dayExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = dayExpanded,
                                    onExpandedChange = { dayExpanded = !dayExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .height(52.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (daysConfig.any { it.first == selectedDay }) displayDay(selectedDay, language) else strings.dayFallback,
                                                modifier = Modifier.weight(1f),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = bnLineHeight
                                            )
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayExpanded)
                                        }
                                    }
                                    ExposedDropdownMenu(
                                        expanded = dayExpanded,
                                        onDismissRequest = { dayExpanded = false },
                                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                    ) {
                                        daysConfig.forEach { (dVal, _) ->
                                            val isSelected = dVal == selectedDay
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = displayDay(dVal, language),
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                        lineHeight = bnLineHeight
                                                    )
                                                },
                                                onClick = { selectedDay = dVal; dayExpanded = false },
                                                modifier = Modifier.background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                                    else MaterialTheme.colorScheme.surface
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = strings.selectPeriodLabel,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = if (language == Language.BN) 0.sp else 0.8.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    lineHeight = bnLineHeight,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                                var periodExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = periodExpanded,
                                    onExpandedChange = { periodExpanded = !periodExpanded },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .menuAnchor()
                                            .fillMaxWidth()
                                            .height(52.dp),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (validPeriods.any { it.num == selectedPeriod }) displayPeriodName(selectedPeriod, language) else strings.periodFallback,
                                                modifier = Modifier.weight(1f),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                lineHeight = bnLineHeight
                                            )
                                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = periodExpanded)
                                        }
                                    }
                                    ExposedDropdownMenu(
                                        expanded = periodExpanded,
                                        onDismissRequest = { periodExpanded = false },
                                        modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                                    ) {
                                        validPeriods.forEach { p ->
                                            val isSelected = p.num == selectedPeriod
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        text = displayPeriodName(p.num, language),
                                                        fontSize = 16.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                        lineHeight = bnLineHeight
                                                    )
                                                },
                                                onClick = { selectedPeriod = p.num; periodExpanded = false },
                                                modifier = Modifier.background(
                                                    if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                                    else MaterialTheme.colorScheme.surface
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
                                .padding(vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.School,
                                contentDescription = null,
                                tint = appColors.headingAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${displayDay(selectedDay, language)} • ${displayPeriodName(selectedPeriod, language)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = appColors.headingAccent,
                                lineHeight = if (language == Language.BN) 1.45.em else 24.sp
                            )
                        }

                        val periodEntries = state.entries.filter { it.day == selectedDay && it.period == selectedPeriod }.sortedBy { it.className }
                        val allTeachers = viewModel.teachers
                        val busyTeachers = periodEntries.map { it.teacher }.toSet()
                        val freeTeachers = allTeachers.filter { it !in busyTeachers }.sorted()

                        if (periodEntries.isEmpty() && freeTeachers.isEmpty()) {
                            DashedMessageBox(
                                text = strings.noClassesScheduled,
                                lineHeight = bnLineHeight,
                                modifier = Modifier.padding(top = 12.dp)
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
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = displayClass(entry.className, language),
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    lineHeight = bnLineHeight
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = displaySubject(entry.subject, language),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    lineHeight = bnLineHeight
                                                )
                                            }
                                            Text(
                                                text = entry.teacher,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = appColors.teacherText,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable {
                                                        previousMode = searchMode.name
                                                        previousQuery = selectedQuery
                                                        viewModel.setMode(SearchMode.BY_TEACHER)
                                                        viewModel.setQuery(entry.teacher)
                                                    }
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                                if (freeTeachers.isNotEmpty()) {
                                    item {
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(16.dp)
                                            ) {
                                                Text(
                                                    text = strings.restHeading,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = appColors.headingAccent,
                                                    lineHeight = bnLineHeight
                                                )
                                                Spacer(modifier = Modifier.height(10.dp))
                                                androidx.compose.foundation.layout.FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    freeTeachers.forEach { teacher ->
                                                        Surface(
                                                            onClick = {
                                                                previousMode = searchMode.name
                                                                previousQuery = selectedQuery
                                                                viewModel.setMode(SearchMode.BY_TEACHER)
                                                                viewModel.setQuery(teacher)
                                                            },
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                                        ) {
                                                            Text(
                                                                text = teacher,
                                                                fontSize = 14.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = appColors.headingAccent,
                                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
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
                    val fieldLabel = if (searchMode == SearchMode.BY_TEACHER) strings.selectTeacherLabel else strings.selectClassLabel

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = fieldLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = if (language == Language.BN) 0.sp else 0.8.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            lineHeight = bnLineHeight,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )

                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = !expanded },
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .fillMaxWidth()
                        ) {
                            Surface(
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                                    .height(52.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val anchorText = selectedQuery?.let {
                                        if (searchMode == SearchMode.BY_CLASS) displayClass(it, language) else it
                                    } ?: if (searchMode == SearchMode.BY_TEACHER) strings.selectTeacherHint else strings.selectClassHint
                                    Text(
                                        text = anchorText,
                                        modifier = Modifier.weight(1f),
                                        color = if (selectedQuery != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = bnLineHeight
                                    )
                                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                                }
                            }
                            ExposedDropdownMenu(
                                expanded = expanded,
                                onDismissRequest = { expanded = false },
                                modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                            ) {
                                options.forEach { option ->
                                    val label = if (searchMode == SearchMode.BY_CLASS) displayClass(option, language) else option
                                    val isSelected = option == selectedQuery
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                lineHeight = bnLineHeight
                                            )
                                        },
                                        onClick = {
                                            viewModel.setQuery(option)
                                            expanded = false
                                        },
                                        modifier = Modifier.background(
                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                            else MaterialTheme.colorScheme.surface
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
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(vertical = 12.dp),
                                    color = LocalAppColors.current.headingAccent,
                                    textAlign = TextAlign.Center,
                                    lineHeight = if (language == Language.BN) 1.45.em else 26.sp
                                )

                                if (relevantEntries.isEmpty()) {
                                    DashedMessageBox(
                                        text = strings.noScheduleFound,
                                        lineHeight = bnLineHeight,
                                        modifier = Modifier.padding(top = 12.dp)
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
                            DashedMessageBox(
                                text = if (searchMode == SearchMode.BY_CLASS) strings.pleaseSelectClass else strings.pleaseSelectTeacher,
                                lineHeight = bnLineHeight,
                                modifier = Modifier.padding(top = 24.dp)
                            )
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
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified

    popupInfo?.let { info ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { popupInfo = null },
            shape = RoundedCornerShape(20.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                val names = info.classNames
                Text(
                    text = if (names.size == 1) {
                        strings.popupSingleClassTitle(displayClass(names.first(), language))
                    } else {
                        strings.popupMultiClassTitle(names.joinToString(", ") { displayClass(it, language) })
                    },
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = bnLineHeight
                )
            },
            text = {
                Column(modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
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
                androidx.compose.material3.TextButton(
                    onClick = { popupInfo = null },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(
                        text = strings.close,
                        fontWeight = FontWeight.Bold,
                        lineHeight = bnLineHeight
                    )
                }
            }
        )
    }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val availableWidthScope = maxWidth
        val availableHeightScope = maxHeight
        val availableWidthPx = constraints.maxWidth.toFloat()
        val availableHeightPx = constraints.maxHeight.toFloat()
        val currentAvailableWidthPx by rememberUpdatedState(availableWidthPx)
        val currentAvailableHeightPx by rememberUpdatedState(availableHeightPx)

        if (!initialScaleApplied && availableWidthScope.value > 0) {
            val ratio = if (availableWidthScope < TABLE_WIDTH) {
                availableWidthScope.value / TABLE_WIDTH.value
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
                val ratio = if (availableWidthScope < TABLE_WIDTH) {
                    availableWidthScope.value / TABLE_WIDTH.value
                } else {
                    1f
                }
                val readableScale = maxOf(ratio, 0.85f).coerceAtMost(1f)
                minScale = ratio
                scale = readableScale

                val targetDayIndex = getInitialDayRowIndex()
                val targetPeriodNum = getInitialPeriodNum()

                var colStartDp = DAY_COLUMN_WIDTH.value
                var colWidthDp = PERIOD_COLUMN_WIDTH.value
                for (p in periodsConfig) {
                    val pWidth = if (p.num == -1) TIFFIN_COLUMN_WIDTH.value else PERIOD_COLUMN_WIDTH.value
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

                val dayColScaledWidth = with(density) { DAY_COLUMN_WIDTH.toPx() } * readableScale
                val headerScaledHeight = headerHeightPx.toFloat() * readableScale
                val periodViewportCenterX = (dayColScaledWidth + availableWidthPx) / 2f
                val bodyViewportCenterY = (headerScaledHeight + availableHeightPx) / 2f

                val targetX = (periodViewportCenterX - colCenterPx * readableScale).coerceIn(minX, 0f)
                val targetY = (bodyViewportCenterY - rowCenterPx * readableScale).coerceIn(minY, 0f)

                offsetX.snapTo(targetX)
                offsetY.snapTo(targetY)
                initialSetupDone = true
            }
        }

        LaunchedEffect(tableSize, availableWidthPx, availableHeightPx, scale) {
            if (initialSetupDone && tableSize.width > 0 && tableSize.height > 0) {
                val minX = minOf(0f, availableWidthPx - tableSize.width * scale)
                val minY = minOf(0f, availableHeightPx - tableSize.height * scale)
                val clampedX = offsetX.value.coerceIn(minX, 0f)
                val clampedY = offsetY.value.coerceIn(minY, 0f)
                if (clampedX != offsetX.value) offsetX.snapTo(clampedX)
                if (clampedY != offsetY.value) offsetY.snapTo(clampedY)
            }
        }

        val frameWidthDp = if (tableSize.width > 0) {
            with(density) { (tableSize.width * scale).toDp() }.coerceAtMost(availableWidthScope)
        } else {
            availableWidthScope
        }
        val frameHeightDp = if (tableSize.height > 0) {
            with(density) { (tableSize.height * scale).toDp() }.coerceAtMost(availableHeightScope)
        } else {
            availableHeightScope
        }

        Surface(
            modifier = Modifier
                .width(frameWidthDp)
                .height(frameHeightDp),
            shape = RoundedCornerShape(12.dp),
            color = appColors.tableCellBg,
            border = BorderStroke(1.dp, appColors.tableBorder),
            shadowElevation = 2.dp
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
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
                                    val effectiveHeaderPx = if (headerHeightPx > 0) headerHeightPx.toFloat() else with(density) { HEADER_HEIGHT.toPx() }
                                    val screenUnscaledX = centroid.x / scale
                                    val screenUnscaledY = centroid.y / scale
                                    val screenUnscaledXDp = with(density) { screenUnscaledX.toDp().value }

                                    if (screenUnscaledY >= effectiveHeaderPx && screenUnscaledXDp >= DAY_COLUMN_WIDTH.value) {
                                        val contentX = (centroid.x - offsetX.value) / scale
                                        val contentY = (centroid.y - offsetY.value) / scale
                                        val contentXDp = with(density) { contentX.toDp().value }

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
                // Layer 1: Full table (scrolls X and Y, scales with zoom)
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

                // Layer 2: Pinned period header row (follows horizontal movement only, scales with zoom)
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offsetX.value
                            translationY = 0f
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        }
                        .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                ) {
                    RoutineHeaderRow(
                        currentTime = currentTime,
                        modifier = Modifier.requiredWidth(TABLE_WIDTH)
                    )
                }

                val measuredHeaderHeightDp = with(density) {
                    if (headerHeightPx > 0) headerHeightPx.toDp() else HEADER_HEIGHT
                }

                // Layer 3: Pinned day column (follows vertical movement only, scales with zoom)
                Column(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = 0f
                            translationY = offsetY.value
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        }
                        .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                        .width(DAY_COLUMN_WIDTH)
                ) {
                    Spacer(modifier = Modifier.height(measuredHeaderHeightDp))
                    daysConfig.forEachIndexed { rowIndex, (dayValue, _) ->
                        val activeDay = isRoutineDayActive(dayValue, currentTime)
                        val rowHeightDp = with(density) {
                            val h = rowHeightsPx.getOrElse(rowIndex) { 0 }
                            if (h > 0) h.toDp() else 80.dp
                        }
                        DayCell(
                            text = displayDay(dayValue, language),
                            width = DAY_COLUMN_WIDTH,
                            isActive = activeDay,
                            modifier = Modifier.height(rowHeightDp)
                        )
                    }
                }

                // Layer 4: Fixed top-left "Day"/"বার" corner cell (scales with zoom, no translation)
                Box(
                    modifier = Modifier
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = 0f
                            translationY = 0f
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                        }
                        .wrapContentSize(unbounded = true, align = Alignment.TopStart)
                ) {
                    HeaderCell(
                        text = strings.tableDayHeader,
                        width = DAY_COLUMN_WIDTH,
                        height = measuredHeaderHeightDp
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
fun RoutineHeaderRow(
    currentTime: Calendar,
    modifier: Modifier = Modifier,
    onMeasured: ((Int) -> Unit)? = null
) {
    val appColors = LocalAppColors.current
    val language = LocalLanguage.current
    val strings = appStrings(language)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(appColors.tableHeaderBg)
            .let { base ->
                if (onMeasured != null) base.onSizeChanged { onMeasured(it.height) } else base
            }
    ) {
        HeaderCell(strings.tableDayHeader, DAY_COLUMN_WIDTH)
        periodsConfig.forEach { p ->
            if (p.num == -1) {
                HeaderCell(
                    text = strings.tableBreakHeader,
                    width = TIFFIN_COLUMN_WIDTH,
                    isTiffin = true,
                    isActive = isRoutinePeriodActive(p.time, currentTime)
                )
            } else {
                HeaderCell(
                    text = displayPeriodName(p.num, language),
                    width = PERIOD_COLUMN_WIDTH,
                    isActive = isRoutinePeriodActive(p.time, currentTime),
                    time = displayPeriodTime(p.time, language)
                )
            }
        }
    }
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
    val density = androidx.compose.ui.platform.LocalDensity.current
    val language = LocalLanguage.current

    Column(
        modifier = modifier.background(appColors.tableCellBg)
    ) {
        RoutineHeaderRow(
            currentTime = currentTime,
            onMeasured = onHeaderHeightMeasured
        )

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
                                    remainingMins = remMins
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
    height: androidx.compose.ui.unit.Dp = HEADER_HEIGHT
) {
    val appColors = LocalAppColors.current
    val baseBackgroundColor = when {
        isActive && !isTiffin -> appColors.tableActiveHeaderBg
        isTiffin -> appColors.tableBreakHeaderBg
        else -> appColors.tableHeaderBg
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
        animationSpec = tween(durationMillis = 150),
        label = "headerBgColor"
    )

    val language = LocalLanguage.current
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified
    val textColor = Color.White

    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(animatedBackgroundColor)
            .border(1.dp, appColors.tableBorder)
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
                    color = textColor.copy(alpha = 0.85f),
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

    androidx.compose.material3.Surface(
        modifier = modifier.padding(4.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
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
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = displaySub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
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
fun DayCell(
    text: String,
    width: androidx.compose.ui.unit.Dp,
    isActive: Boolean = false,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val baseOverlayColor = if (isActive) appColors.tableActiveDayBg else appColors.tableDayCellBg

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetOverlayColor = if (isHovered) {
        androidx.compose.ui.graphics.lerp(baseOverlayColor, appColors.tableDayCellText, 0.08f)
    } else {
        baseOverlayColor
    }

    val animatedOverlayColor by animateColorAsState(
        targetValue = targetOverlayColor,
        animationSpec = tween(durationMillis = 150),
        label = "dayCellBgColor"
    )

    val language = LocalLanguage.current
    val cellLineHeight = if (language == Language.BN) 1.45.em else 1.3.em

    Box(
        modifier = modifier
            .width(width)
            .background(appColors.tableCellBg)
            .background(animatedOverlayColor)
            .border(1.dp, appColors.tableBorder)
            .hoverable(interactionSource = interactionSource)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = appColors.tableDayCellText,
            lineHeight = cellLineHeight,
            maxLines = Int.MAX_VALUE,
            softWrap = true
        )
    }
}

@Composable
fun PeriodCell(
    cellDisplay: CellDisplay,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp = 80.dp,
    isActive: Boolean = false,
    remainingMins: Int? = null
) {
    val appColors = LocalAppColors.current
    val baseBackgroundColor = if (isActive) appColors.tableActiveCellBg else appColors.tableCellBg

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetBackgroundColor = if (isHovered) {
        androidx.compose.ui.graphics.lerp(baseBackgroundColor, MaterialTheme.colorScheme.onSurface, 0.06f)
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
    val primaryTextColor = if (isActive) appColors.tableActiveCellText else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (isActive) appColors.tableActiveCellText else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .heightIn(min = height)
            .background(animatedBackgroundColor)
            .border(1.dp, appColors.tableBorder)
            .then(
                if (isActive) Modifier.border(2.dp, appColors.tableActiveCellRing) else Modifier
            )
            .hoverable(interactionSource = interactionSource)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            androidx.compose.animation.AnimatedContent(
                targetState = cellDisplay,
                transitionSpec = {
                    val targetIsEmpty = targetState is CellDisplay.Empty
                    val initialIsEmpty = initialState is CellDisplay.Empty
                    if (!targetIsEmpty && initialIsEmpty) {
                        (androidx.compose.animation.fadeIn(animationSpec = tween(400, delayMillis = 100)) +
                         androidx.compose.animation.scaleIn(initialScale = 0.5f, animationSpec = tween(400, delayMillis = 100)))
                        .togetherWith(
                            androidx.compose.animation.fadeOut(animationSpec = tween(200)) +
                            androidx.compose.animation.scaleOut(targetScale = 0.5f, animationSpec = tween(200))
                        )
                    } else if (targetIsEmpty) {
                        androidx.compose.animation.fadeIn(animationSpec = tween(200))
                        .togetherWith(
                            androidx.compose.animation.fadeOut(animationSpec = tween(400)) +
                            androidx.compose.animation.scaleOut(targetScale = 1.5f, animationSpec = tween(400))
                        )
                    } else {
                        (androidx.compose.animation.slideInVertically(animationSpec = tween(400)) { h -> h } +
                         androidx.compose.animation.fadeIn(animationSpec = tween(400)))
                        .togetherWith(
                            androidx.compose.animation.slideOutVertically(animationSpec = tween(400)) { h -> -h } +
                            androidx.compose.animation.fadeOut(animationSpec = tween(400))
                        )
                    }
                },
                label = "textAnimation"
            ) { currentDisplay ->
                when (currentDisplay) {
                    CellDisplay.Empty -> {
                        Text(
                            text = "-",
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = appColors.tableEmptyDash,
                            lineHeight = cellLineHeight
                        )
                    }
                    is CellDisplay.TeacherEntries -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            currentDisplay.items.forEach { item ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = item.className,
                                        textAlign = TextAlign.Center,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Black,
                                        color = primaryTextColor,
                                        lineHeight = cellLineHeight,
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true
                                    )
                                    Text(
                                        text = item.subject,
                                        textAlign = TextAlign.Center,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = secondaryTextColor,
                                        lineHeight = cellLineHeight,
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
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            currentDisplay.items.forEach { item ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = item.subject,
                                        textAlign = TextAlign.Center,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = primaryTextColor,
                                        lineHeight = cellLineHeight,
                                        maxLines = Int.MAX_VALUE,
                                        softWrap = true
                                    )
                                    Text(
                                        text = item.teachers,
                                        textAlign = TextAlign.Center,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = appColors.teacherText,
                                        lineHeight = cellLineHeight,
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
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = appColors.minLeftPillBg
                ) {
                    Text(
                        text = strings.minutesLeft(remainingMins),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = appColors.minLeftPillText,
                        textAlign = TextAlign.Center,
                        lineHeight = if (language == Language.BN) 1.35.em else 12.sp,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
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
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified
    val baseBackgroundColor = if (isActive) appColors.tiffinActiveBg else appColors.tiffinBg

    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()

    val targetBackgroundColor = if (isHovered) {
        androidx.compose.ui.graphics.lerp(baseBackgroundColor, appColors.tiffinText, 0.12f)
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
            .background(appColors.tableCellBg)
            .background(animatedBackgroundColor)
            .border(1.dp, appColors.tableBorder)
            .then(
                if (isActive) Modifier.border(2.dp, appColors.tiffinText) else Modifier
            )
            .hoverable(interactionSource = interactionSource),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (isActive && remainingMins != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = appColors.minLeftPillBg,
                    modifier = Modifier.padding(bottom = 8.dp)
                ) {
                    Text(
                        text = "${formatNumber(remainingMins, language)} ${strings.minuteShort}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = appColors.minLeftPillText,
                        lineHeight = bnLineHeight,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = strings.tiffinVerticalLabel,
                color = appColors.tiffinText,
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
        fontSize = 12.sp,
        lineHeight = if (language == Language.BN) (12 * 1.45f).sp else 16.sp,
        maxLines = if (language == Language.BN) Int.MAX_VALUE else 2,
        overflow = TextOverflow.Clip,
        textAlign = TextAlign.Center,
        color = if (isDataOrVerificationError) {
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
    contentDescriptionText: String,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current

    Box(
        modifier = modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onToggle)
            .semantics {
                contentDescription = contentDescriptionText
                role = Role.Button
            }
            .testTag("language_toggle"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(appColors.headerChipBg)
                .padding(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (language == Language.EN) appColors.pillActiveBg else Color.Transparent)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "EN",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (language == Language.EN) appColors.pillActiveText else appColors.pillInactiveText
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(17.dp))
                    .background(if (language == Language.BN) appColors.pillActiveBg else Color.Transparent)
                    .padding(horizontal = 7.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "বাং",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = (11 * 1.45f).sp,
                    color = if (language == Language.BN) appColors.pillActiveText else appColors.pillInactiveText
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
    showWelcome: Boolean = true,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val bnLineHeight = if (language == Language.BN) 1.45.em else TextUnit.Unspecified

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, appColors.headerBorder),
        colors = CardDefaults.cardColors(
            containerColor = Color.Transparent,
            contentColor = appColors.headerTitle
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.horizontalGradient(appColors.headerGradient))
                .padding(horizontal = 12.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val rotation by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (isDarkTheme) 360f else 0f,
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                label = "ThemeRotation"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(appColors.headerLogoBg)
                        .padding(4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = R.drawable.school_logo),
                        contentDescription = strings.schoolLogoDesc,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.schoolName,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = if (language == Language.BN) 1.45.em else 24.sp,
                        maxLines = 2,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis,
                        color = appColors.headerTitle
                    )
                    Text(
                        text = strings.schoolLocation,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = bnLineHeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = appColors.headerSubtitle
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    LanguageTogglePill(
                        language = language,
                        onToggle = onLanguageToggle,
                        contentDescriptionText = strings.languageToggleDesc
                    )

                    androidx.compose.material3.IconButton(
                        onClick = onThemeToggle,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(appColors.headerChipBg),
                            contentAlignment = Alignment.Center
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
                                            tint = appColors.headerSunTint
                                        )
                                    } else {
                                        androidx.compose.material3.Icon(
                                            imageVector = Icons.Filled.Nightlight,
                                            contentDescription = strings.switchToDarkThemeDesc,
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            androidx.compose.animation.AnimatedVisibility(visible = showWelcome) {
                Text(
                    text = strings.welcomeSubtitle,
                    fontSize = 12.sp,
                    lineHeight = bnLineHeight,
                    textAlign = TextAlign.Center,
                    color = appColors.headerBody,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                )
            }
        }
    }
}

@Composable
fun ModePillButton(
    selected: Boolean,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        shadowElevation = if (selected) 4.dp else 0.dp,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier.height(40.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = lineHeight,
                maxLines = 1
            )
        }
    }
}

@Composable
fun DashedMessageBox(
    text: String,
    lineHeight: TextUnit,
    modifier: Modifier = Modifier
) {
    val outlineColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .drawBehind {
                val strokeWidthPx = 1.5.dp.toPx()
                val radiusPx = 16.dp.toPx()
                drawRoundRect(
                    color = outlineColor,
                    cornerRadius = CornerRadius(radiusPx, radiusPx),
                    style = Stroke(
                        width = strokeWidthPx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 12f), 0f)
                    )
                )
            }
            .padding(horizontal = 24.dp, vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            lineHeight = lineHeight
        )
    }
}
