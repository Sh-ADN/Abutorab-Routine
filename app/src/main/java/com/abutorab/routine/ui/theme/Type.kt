package com.abutorab.routine.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.abutorab.routine.R

val AnekBanglaFamily = FontFamily(
    Font(R.font.anek_bangla_regular, FontWeight.Normal),
    Font(R.font.anek_bangla_medium, FontWeight.Medium),
    Font(R.font.anek_bangla_semibold, FontWeight.SemiBold),
    Font(R.font.anek_bangla_bold, FontWeight.Bold),
    Font(R.font.anek_bangla_extrabold, FontWeight.ExtraBold)
)

private val appLineHeightStyle = LineHeightStyle(
    alignment = LineHeightStyle.Alignment.Center,
    trim = LineHeightStyle.Trim.None
)

object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
    val xxxl = 32.dp
    val huge = 40.dp
}

object Radii {
    val control = 8.dp
    val table = 10.dp
}

@Immutable
data class AppTypeScale(
    val pageTitle: TextStyle,
    val section: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val tableMain: TextStyle,
    val tableMainSecondary: TextStyle,
    val tableMeta: TextStyle
)

fun appTypeScale(isBengali: Boolean): AppTypeScale {
    val lineHeightMultiplier = if (isBengali) 1.45.em else 1.3.em
    val numerals = if (isBengali) null else "tnum"
    return AppTypeScale(
        pageTitle = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        section = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        body = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        label = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        tableMain = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        tableMainSecondary = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        tableMeta = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        )
    )
}

fun appTypography(isBengali: Boolean = false): Typography {
    val lineHeightMultiplier = if (isBengali) 1.45.em else 1.3.em
    val numerals = if (isBengali) null else "tnum"
    return Typography(
        displayLarge = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 57.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        displayMedium = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 45.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        displaySmall = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 36.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        headlineLarge = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 32.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        headlineMedium = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 28.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        headlineSmall = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 24.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        titleLarge = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 20.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        titleMedium = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        titleSmall = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        bodyLarge = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 15.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        bodyMedium = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 13.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        bodySmall = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        labelLarge = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        labelMedium = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        ),
        labelSmall = TextStyle(
            fontFamily = AnekBanglaFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 10.sp,
            lineHeight = lineHeightMultiplier,
            lineHeightStyle = appLineHeightStyle,
            fontFeatureSettings = numerals
        )
    )
}

val Typography = appTypography(isBengali = false)
