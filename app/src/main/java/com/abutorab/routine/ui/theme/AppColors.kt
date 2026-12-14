package com.abutorab.routine.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val BrandPrimary = Color(0xFF4F46E5)
val BrandOnPrimary = Color(0xFFFFFFFF)

val LightBackground = Color(0xFFF8FAFC)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF1F5F9)
val LightOutline = Color(0xFFE2E8F0)
val LightOnSurface = Color(0xFF0F172A)
val LightOnSurfaceVariant = Color(0xFF64748B)
val LightError = Color(0xFFDC2626)
val LightPrimaryContainer = Color(0xFFE0E7FF)
val LightOnPrimaryContainer = Color(0xFF1E1B4B)
val LightSecondaryContainer = Color(0xFFE0E7FF)
val LightOnSecondaryContainer = Color(0xFF312E81)

val DarkBackground = Color(0xFF020617)
val DarkSurface = Color(0xFF0F172A)
val DarkSurfaceVariant = Color(0xFF1E293B)
val DarkOutline = Color(0xFF334155)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkError = Color(0xFFF87171)
val DarkPrimaryContainer = Color(0xFF312E81)
val DarkOnPrimaryContainer = Color(0xFFE0E7FF)
val DarkSecondaryContainer = Color(0xFF312E81)
val DarkOnSecondaryContainer = Color(0xFFE0E7FF)

val HeaderGradientColors = listOf(
    Color(0xFF1E3A8A),
    Color(0xFF312E81),
    Color(0xFF0F172A)
)
val HeaderBorderColor = Color(0xFF334155).copy(alpha = 0.5f)
val HeaderSubtitleColor = Color(0xFFBFDBFE)
val HeaderBodyColor = Color(0xFFCBD5E1)

@Immutable
data class AppColors(
    val headerGradient: List<Color>,
    val headerBorder: Color,
    val headerTitle: Color,
    val headerSubtitle: Color,
    val headerBody: Color,
    val headerChipBg: Color,
    val headerLogoBg: Color,
    val pillActiveBg: Color,
    val pillActiveText: Color,
    val pillInactiveText: Color,
    val headingAccent: Color,
    val teacherText: Color,
    val tableHeaderBg: Color,
    val tableActiveHeaderBg: Color,
    val tableBreakHeaderBg: Color,
    val tableDayCellBg: Color,
    val tableDayCellText: Color,
    val tableActiveDayBg: Color,
    val tableCellBg: Color,
    val tableActiveCellBg: Color,
    val tableActiveCellRing: Color,
    val tableActiveCellText: Color,
    val tableEmptyDash: Color,
    val tableBorder: Color,
    val tiffinBg: Color,
    val tiffinActiveBg: Color,
    val tiffinText: Color,
    val minLeftPillBg: Color,
    val minLeftPillText: Color,
    val headerSunTint: Color
)

val LightAppColors = AppColors(
    headerGradient = HeaderGradientColors,
    headerBorder = HeaderBorderColor,
    headerTitle = Color.White,
    headerSubtitle = HeaderSubtitleColor,
    headerBody = HeaderBodyColor,
    headerChipBg = Color.White.copy(alpha = 0.12f),
    headerLogoBg = Color.White.copy(alpha = 0.10f),
    pillActiveBg = Color.White,
    pillActiveText = Color(0xFF1E3A8A),
    pillInactiveText = Color.White,
    headingAccent = Color(0xFF4338CA),
    teacherText = Color(0xFF2563EB),
    tableHeaderBg = Color(0xFF34495E),
    tableActiveHeaderBg = Color(0xFF2471A3),
    tableBreakHeaderBg = Color(0xFFC0392B),
    tableDayCellBg = Color(0xFFDFE4E8),
    tableDayCellText = Color(0xFF1E293B),
    tableActiveDayBg = Color(0xFFC6E0F5),
    tableCellBg = Color(0xFFFFFFFF),
    tableActiveCellBg = Color(0xFFEAF2F8),
    tableActiveCellRing = Color(0xFF2471A3),
    tableActiveCellText = Color(0xFF1A5F8F),
    tableEmptyDash = Color(0xFFCBD5E1),
    tableBorder = Color(0xFFCBD5E1),
    tiffinBg = Color(0xFFFFF0E6),
    tiffinActiveBg = Color(0xFFFFD1AA),
    tiffinText = Color(0xFFA0481A),
    minLeftPillBg = Color(0xFFFFE4E6),
    minLeftPillText = Color(0xFFBE123C),
    headerSunTint = Color(0xFFFFC107)
)

val DarkAppColors = AppColors(
    headerGradient = HeaderGradientColors,
    headerBorder = HeaderBorderColor,
    headerTitle = Color.White,
    headerSubtitle = HeaderSubtitleColor,
    headerBody = HeaderBodyColor,
    headerChipBg = Color.White.copy(alpha = 0.12f),
    headerLogoBg = Color.White.copy(alpha = 0.10f),
    pillActiveBg = Color.White,
    pillActiveText = Color(0xFF1E3A8A),
    pillInactiveText = Color.White,
    headingAccent = Color(0xFF818CF8),
    teacherText = Color(0xFF60A5FA),
    tableHeaderBg = Color(0xFF34495E),
    tableActiveHeaderBg = Color(0xFF2471A3),
    tableBreakHeaderBg = Color(0xFFC0392B),
    tableDayCellBg = Color(0xFF1E293B),
    tableDayCellText = Color(0xFFE2E8F0),
    tableActiveDayBg = Color(0xFF1E3A8A).copy(alpha = 0.60f),
    tableCellBg = Color(0xFF0F172A),
    tableActiveCellBg = Color(0xFF172554),
    tableActiveCellRing = Color(0xFF60A5FA),
    tableActiveCellText = Color(0xFF93C5FD),
    tableEmptyDash = Color(0xFF475569),
    tableBorder = Color(0xFF334155),
    tiffinBg = Color(0xFF431407).copy(alpha = 0.30f),
    tiffinActiveBg = Color(0xFF7C2D12).copy(alpha = 0.55f),
    tiffinText = Color(0xFFFFA07A),
    minLeftPillBg = Color(0xFF4C0519),
    minLeftPillText = Color(0xFFFECDD3),
    headerSunTint = Color(0xFFFFC107)
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }
