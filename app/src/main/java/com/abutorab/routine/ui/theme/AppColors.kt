package com.abutorab.routine.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class AppColors(
    val page: Color,
    val surface: Color,
    val raised: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val borderStrong: Color,
    val primary: Color,
    val primaryDeep: Color,
    val accent: Color,
    val accentText: Color,
    val success: Color,
    val danger: Color,
    val focus: Color,
    val tableHeader: Color,
    val tableHeaderActive: Color,
    val breakSurface: Color,
    val dayColumn: Color
)

val LightAppColors = AppColors(
    page = Color(0xFFF5F7F9),
    surface = Color(0xFFFFFFFF),
    raised = Color(0xFFF0F3F6),
    textPrimary = Color(0xFF18212B),
    textSecondary = Color(0xFF5A6776),
    border = Color(0xFFDCE3E9),
    borderStrong = Color(0xFF758494),
    primary = Color(0xFF183650),
    primaryDeep = Color(0xFF10283D),
    accent = Color(0xFFA9854A),
    accentText = Color(0xFF7A5C1E),
    success = Color(0xFF276749),
    danger = Color(0xFFB44B43),
    focus = Color(0xFF2B6CB0),
    tableHeader = Color(0xFF183650),
    tableHeaderActive = Color(0xFF2B5278),
    breakSurface = Color(0xFFF6F0E7),
    dayColumn = Color(0xFFEAEFF3)
)

val DarkAppColors = AppColors(
    page = Color(0xFF0F172A),
    surface = Color(0xFF151E2E),
    raised = Color(0xFF1E293B),
    textPrimary = Color(0xFFF0F4F8),
    textSecondary = Color(0xFFA9B5C3),
    border = Color(0xFF304052),
    borderStrong = Color(0xFF62788F),
    primary = Color(0xFFA9C3DD),
    primaryDeep = Color(0xFF101B2B),
    accent = Color(0xFFD0AD72),
    accentText = Color(0xFFD0AD72),
    success = Color(0xFF68D391),
    danger = Color(0xFFE18A80),
    focus = Color(0xFF63B3ED),
    tableHeader = Color(0xFF20364D),
    tableHeaderActive = Color(0xFF2F4F72),
    breakSurface = Color(0xFF30271E),
    dayColumn = Color(0xFF1B2638)
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
