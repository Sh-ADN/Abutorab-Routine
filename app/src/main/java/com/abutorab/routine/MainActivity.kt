package com.abutorab.routine

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.abutorab.routine.ui.RoutineUiState
import com.abutorab.routine.ui.RoutineViewModel
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.UpdateViewModel
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.MyApplicationTheme
import com.abutorab.routine.widget.NowWidget
import com.abutorab.routine.widget.WidgetUpdater
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class MainActivity : ComponentActivity() {
    private val viewModel: RoutineViewModel by viewModels {
        RoutineViewModel.Factory(applicationContext)
    }
    private val updateViewModel: UpdateViewModel by viewModels {
        UpdateViewModel.Factory(applicationContext)
    }

    private var openTodayTrigger by mutableStateOf(0)

    private fun handleWidgetIntent(intent: Intent?) {
        runCatching {
            if (intent == null) return@runCatching
            val teacher = intent.getStringExtra(NowWidget.EXTRA_OPEN_TEACHER)?.takeIf { it.isNotBlank() }
            val openToday = intent.getBooleanExtra(NowWidget.EXTRA_OPEN_TODAY, false)
            if (teacher != null) {
                viewModel.setMode(SearchMode.BY_TEACHER)
                viewModel.setQuery(teacher)
                intent.removeExtra(NowWidget.EXTRA_OPEN_TEACHER)
            }
            if (openToday) {
                openTodayTrigger++
                intent.removeExtra(NowWidget.EXTRA_OPEN_TODAY)
            }
        }.onFailure { throwable ->
            CrashReporter.recordNonFatal(applicationContext, "MainActivity.handleWidgetIntent", throwable)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { handleWidgetIntent(intent) }.onFailure { throwable ->
            CrashReporter.recordNonFatal(applicationContext, "MainActivity.onNewIntent", throwable)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        if (CrashReporter.hasPendingReport(this)) {
            super.onCreate(savedInstanceState)
            startActivity(Intent(this, CrashReportActivity::class.java))
            finish()
            return
        }
        var keepSplashScreen = true
        installSplashScreen().setKeepOnScreenCondition { keepSplashScreen }
        lifecycleScope.launch {
            withTimeoutOrNull(1200L) {
                viewModel.uiState.first { it !is RoutineUiState.Loading }
            }
            keepSplashScreen = false
        }
        super.onCreate(savedInstanceState)

        runCatching { handleWidgetIntent(intent) }.onFailure { throwable ->
            CrashReporter.recordNonFatal(applicationContext, "MainActivity.onCreate.handleWidgetIntent", throwable)
        }

        val initialSyncMillis = viewModel.refreshStatus.value.lastUpdatedMillis
        updateViewModel.ensureSyncBaseline(initialSyncMillis)
        var lastWidgetSyncMillis = initialSyncMillis

        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.refreshStatus.collect { status ->
                        updateViewModel.onRefreshStatus(status)
                        if (!status.lastRefreshFailed &&
                            status.lastUpdatedMillis > 0L &&
                            status.lastUpdatedMillis != lastWidgetSyncMillis
                        ) {
                            lastWidgetSyncMillis = status.lastUpdatedMillis
                            runCatching { WidgetUpdater.launchUpdateAll(applicationContext) }
                                .onFailure { throwable ->
                                    CrashReporter.recordNonFatal(applicationContext, "MainActivity.sync.launchUpdateAll", throwable)
                                }
                        }
                    }
                }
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
            val onLanguageToggle: () -> Unit = {
                val next = if (language == Language.EN) Language.BN else Language.EN
                language = next
                appPrefs.edit().putString("language", next.prefValue).apply()
                runCatching { WidgetUpdater.launchUpdateAll(applicationContext) }
                    .onFailure { throwable ->
                        CrashReporter.recordNonFatal(applicationContext, "MainActivity.language.launchUpdateAll", throwable)
                    }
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
            val isDark = darkTheme ?: isSystemInDarkTheme()
            val onThemeToggle = {
                val nextDark = !isDark
                darkTheme = nextDark
                appPrefs.edit().putString("theme_mode", if (nextDark) "dark" else "light").apply()
            }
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
                    val appColors = LocalAppColors.current
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = appColors.page,
                        contentColor = appColors.textPrimary,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0)
                    ) { innerPadding ->
                        RoutineApp(
                            viewModel = viewModel,
                            updateViewModel = updateViewModel,
                            openTodayTrigger = openTodayTrigger,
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
