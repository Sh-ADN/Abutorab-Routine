package com.abutorab.routine.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.abutorab.routine.CrashReporter
import com.abutorab.routine.Language
import com.abutorab.routine.LocalLanguage
import com.abutorab.routine.MessageStateBox
import com.abutorab.routine.appStrings
import com.abutorab.routine.data.RoutineRepository
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.MyApplicationTheme
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.launch

class WidgetConfigActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        val cancelResult = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        setResult(Activity.RESULT_CANCELED, cancelResult)

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val appPrefs = remember { getSharedPreferences("app_prefs", Context.MODE_PRIVATE) }
            val language = remember {
                Language.fromPref(appPrefs.getString("language", Language.EN.prefValue))
            }
            val darkThemePref = remember {
                when (appPrefs.getString("theme_mode", null)) {
                    "dark" -> true
                    "light" -> false
                    else -> null
                }
            }
            val isDark = darkThemePref ?: isSystemInDarkTheme()

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as? Activity)?.window
                    if (window != null) {
                        val controller = WindowCompat.getInsetsController(window, view)
                        controller.isAppearanceLightStatusBars = false
                        controller.isAppearanceLightNavigationBars = !isDark
                    }
                }
            }

            CompositionLocalProvider(LocalLanguage provides language) {
                MyApplicationTheme(darkTheme = isDark) {
                    WidgetConfigScreen(
                        initialTeacher = remember { WidgetPrefs.getTeacher(applicationContext, appWidgetId) },
                        onCancel = { finish() },
                        onSelectTeacher = { selectedTeacher ->
                            WidgetPrefs.setTeacher(applicationContext, appWidgetId, selectedTeacher)
                            WidgetUpdater.updateWidget(applicationContext, appWidgetId)
                            val okResult = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                            setResult(Activity.RESULT_OK, okResult)
                            finish()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(
    initialTeacher: String?,
    onCancel: () -> Unit,
    onSelectTeacher: suspend (String) -> Unit
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val lineHeight = if (language == Language.BN) 1.45.em else 1.3.em
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val configExceptionHandler = remember(context) {
        CoroutineExceptionHandler { _, throwable ->
            CrashReporter.recordNonFatal(context.applicationContext, "WidgetConfigActivity", throwable)
        }
    }

    var isLoading by remember { mutableStateOf(true) }
    var teachers by remember { mutableStateOf<List<String>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val repo = RoutineRepository(context.applicationContext)
        val cached = repo.readCache()
        teachers = if (!cached.isNullOrEmpty() && repo.allTeachers.isNotEmpty()) {
            repo.allTeachers
        } else {
            emptyList()
        }
        isLoading = false
    }

    val filteredTeachers = remember(teachers, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) teachers else teachers.filter { it.contains(q, ignoreCase = true) }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = appColors.page,
        contentColor = appColors.textPrimary,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(appColors.primaryDeep)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = Spacing.sm, vertical = Spacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onCancel) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = strings.close,
                            tint = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(Spacing.xs))
                    Text(
                        text = strings.widgetChooseTeacherTitle,
                        style = typeScale.pageTitle.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(appColors.accent)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .widthIn(max = 600.dp)
                    .padding(horizontal = Spacing.lg)
                    .navigationBarsPadding()
            ) {
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = appColors.primary)
                        }
                    }
                    teachers.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = Spacing.xxl),
                            contentAlignment = Alignment.TopCenter
                        ) {
                            MessageStateBox(
                                icon = Icons.Outlined.EventBusy,
                                headline = strings.widgetNoSavedDataTitle,
                                nextStep = strings.widgetNoSavedDataSubtitle,
                                lineHeight = lineHeight
                            )
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(top = Spacing.lg)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("widget_teacher_search"),
                                singleLine = true,
                                placeholder = {
                                    Text(
                                        text = strings.widgetSearchTeacherHint,
                                        style = typeScale.body,
                                        color = appColors.textSecondary
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Search,
                                        contentDescription = null,
                                        tint = appColors.textSecondary
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(
                                                imageVector = Icons.Outlined.Close,
                                                contentDescription = strings.close,
                                                tint = appColors.textSecondary
                                            )
                                        }
                                    }
                                },
                                textStyle = typeScale.body.copy(color = appColors.textPrimary),
                                shape = RoundedCornerShape(Radii.control),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = appColors.surface,
                                    unfocusedContainerColor = appColors.surface,
                                    focusedBorderColor = appColors.primary,
                                    unfocusedBorderColor = appColors.borderStrong,
                                    cursorColor = appColors.primary
                                )
                            )

                            Spacer(modifier = Modifier.height(Spacing.md))

                            if (filteredTeachers.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = Spacing.xl),
                                    contentAlignment = Alignment.TopCenter
                                ) {
                                    Text(
                                        text = strings.widgetNoTeacherMatch,
                                        style = typeScale.body,
                                        color = appColors.textSecondary
                                    )
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentPadding = PaddingValues(bottom = Spacing.xxl),
                                    verticalArrangement = Arrangement.spacedBy(Spacing.sm)
                                ) {
                                    items(filteredTeachers, key = { it }) { teacher ->
                                        val isCurrent = teacher == initialTeacher
                                        Surface(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clickable(enabled = !isSaving) {
                                                    if (!isSaving) {
                                                        isSaving = true
                                                        scope.launch(configExceptionHandler) {
                                                            onSelectTeacher(teacher)
                                                        }
                                                    }
                                                },
                                            shape = RoundedCornerShape(Radii.control),
                                            color = if (isCurrent) appColors.raised else appColors.surface,
                                            border = BorderStroke(
                                                width = if (isCurrent) 2.dp else 1.dp,
                                                color = if (isCurrent) appColors.primary else appColors.border
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Text(
                                                    text = teacher,
                                                    style = typeScale.section.copy(
                                                        fontSize = 16.sp,
                                                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                                                    ),
                                                    color = if (isCurrent) appColors.primary else appColors.textPrimary
                                                )
                                                if (isCurrent) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Check,
                                                        contentDescription = null,
                                                        tint = appColors.primary,
                                                        modifier = Modifier.size(20.dp)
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
    }
}
