package com.abutorab.routine

import android.app.Activity
import android.content.Context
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
import com.abutorab.routine.ui.UpdateViewModel
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.MyApplicationTheme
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

        updateViewModel.ensureSyncBaseline(viewModel.refreshStatus.value.lastUpdatedMillis)

        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.refreshStatus.collect { status ->
                        updateViewModel.onRefreshStatus(status)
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
