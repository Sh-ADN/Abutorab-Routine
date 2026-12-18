package com.abutorab.routine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Nightlight
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.routine.data.FetchFailure
import com.abutorab.routine.ui.RefreshStatus
import com.abutorab.routine.ui.SearchMode
import com.abutorab.routine.ui.theme.DarkAppColors
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion

internal fun formatShortReason(reason: String?): String {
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
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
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
                    val enLabelStyle = remember {
                        appTypeScale(isBengali = false).label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "EN",
                        style = enLabelStyle,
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
                    val bnLabelStyle = remember {
                        appTypeScale(isBengali = true).label.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = "বাং",
                        style = bnLabelStyle,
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
    showWelcome: Boolean = true,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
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
                Image(
                    painter = painterResource(id = R.drawable.school_logo),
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

                Spacer(modifier = Modifier.width(Spacing.md))

                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LanguageTogglePill(
                        language = language,
                        onToggle = onLanguageToggle,
                        contentDescriptionText = strings.languageToggleDesc
                    )

                    val rotation by animateFloatAsState(
                        targetValue = if (isDarkTheme) 360f else 0f,
                        animationSpec = if (reduceMotion) snap() else tween(
                            durationMillis = 500,
                            easing = FastOutSlowInEasing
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

            AnimatedVisibility(
                visible = showWelcome,
                enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(200)) + expandVertically(tween(200)),
                exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(150)) + shrinkVertically(tween(200))
            ) {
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
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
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
