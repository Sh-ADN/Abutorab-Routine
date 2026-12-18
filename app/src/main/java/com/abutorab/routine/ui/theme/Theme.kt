package com.abutorab.routine.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import com.abutorab.routine.Language
import com.abutorab.routine.LocalLanguage

private val DarkColorScheme = darkColorScheme(
    primary = DarkAppColors.primary,
    onPrimary = DarkAppColors.primaryDeep,
    primaryContainer = DarkAppColors.tableHeader,
    onPrimaryContainer = DarkAppColors.textPrimary,
    secondary = DarkAppColors.accent,
    onSecondary = DarkAppColors.primaryDeep,
    secondaryContainer = DarkAppColors.breakSurface,
    onSecondaryContainer = DarkAppColors.accentText,
    tertiary = DarkAppColors.focus,
    onTertiary = DarkAppColors.primaryDeep,
    background = DarkAppColors.page,
    onBackground = DarkAppColors.textPrimary,
    surface = DarkAppColors.surface,
    onSurface = DarkAppColors.textPrimary,
    surfaceVariant = DarkAppColors.raised,
    onSurfaceVariant = DarkAppColors.textSecondary,
    outline = DarkAppColors.border,
    outlineVariant = DarkAppColors.borderStrong,
    error = DarkAppColors.danger,
    onError = DarkAppColors.primaryDeep
)

private val LightColorScheme = lightColorScheme(
    primary = LightAppColors.primary,
    onPrimary = LightAppColors.surface,
    primaryContainer = LightAppColors.dayColumn,
    onPrimaryContainer = LightAppColors.primaryDeep,
    secondary = LightAppColors.accent,
    onSecondary = LightAppColors.surface,
    secondaryContainer = LightAppColors.breakSurface,
    onSecondaryContainer = LightAppColors.accentText,
    tertiary = LightAppColors.focus,
    onTertiary = LightAppColors.surface,
    background = LightAppColors.page,
    onBackground = LightAppColors.textPrimary,
    surface = LightAppColors.surface,
    onSurface = LightAppColors.textPrimary,
    surfaceVariant = LightAppColors.raised,
    onSurfaceVariant = LightAppColors.textSecondary,
    outline = LightAppColors.border,
    outlineVariant = LightAppColors.borderStrong,
    error = LightAppColors.danger,
    onError = LightAppColors.surface
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    @Suppress("UNUSED_PARAMETER") dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val appColors = if (darkTheme) DarkAppColors else LightAppColors

    val language = LocalLanguage.current
    val typography = remember(language) { appTypography(isBengali = language == Language.BN) }

    CompositionLocalProvider(LocalAppColors provides appColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
