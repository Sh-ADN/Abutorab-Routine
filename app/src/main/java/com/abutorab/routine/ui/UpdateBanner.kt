package com.abutorab.routine

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abutorab.routine.data.UpdateReleaseInfo
import com.abutorab.routine.ui.UpdateUiState
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale
import com.abutorab.routine.ui.theme.rememberReduceMotion

@Composable
fun UpdateBanner(
    updateState: UpdateUiState,
    onDownloadClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalLanguage.current
    val strings = appStrings(language)
    val appColors = LocalAppColors.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }
    val reduceMotion = rememberReduceMotion()

    var showWhatsNewDialog by rememberSaveable { mutableStateOf(false) }

    val activeRelease: UpdateReleaseInfo? = when (updateState) {
        is UpdateUiState.Available -> updateState.release
        is UpdateUiState.Hidden -> null
    }

    AnimatedVisibility(
        visible = updateState is UpdateUiState.Available,
        enter = if (reduceMotion) EnterTransition.None else fadeIn(tween(200)) + expandVertically(tween(200)),
        exit = if (reduceMotion) ExitTransition.None else fadeOut(tween(150)) + shrinkVertically(tween(200)),
        modifier = modifier.fillMaxWidth()
    ) {
        if (activeRelease != null) {
            val statusTitle = strings.updateNewVersionAvailable

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = Spacing.sm)
                    .testTag("update_banner"),
                shape = RoundedCornerShape(Radii.control),
                color = appColors.surface,
                border = BorderStroke(1.dp, appColors.primary.copy(alpha = 0.28f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Spacing.md, vertical = Spacing.sm)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics(mergeDescendants = true) {
                                contentDescription = statusTitle
                            },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = appColors.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Text(
                            text = statusTitle,
                            style = typeScale.tableMain,
                            color = appColors.textPrimary,
                            modifier = Modifier
                                .weight(1f)
                                .clearAndSetSemantics {}
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = Spacing.xs),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { showWhatsNewDialog = true },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("update_whats_new_button"),
                            contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs)
                        ) {
                            Text(
                                text = strings.updateWhatsNewButton,
                                style = typeScale.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                color = appColors.primary
                            )
                        }

                        Spacer(modifier = Modifier.width(Spacing.sm))
                        Button(
                            onClick = { onDownloadClick(activeRelease.downloadUrl) },
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("update_download_button"),
                            shape = RoundedCornerShape(Radii.control),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = appColors.primary,
                                contentColor = appColors.surface
                            ),
                            contentPadding = PaddingValues(horizontal = Spacing.lg, vertical = Spacing.xs)
                        ) {
                            Text(
                                text = strings.updateDownloadButton,
                                style = typeScale.label.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showWhatsNewDialog && activeRelease != null) {
        val tagSuffix = activeRelease.tagName.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        AlertDialog(
            onDismissRequest = { showWhatsNewDialog = false },
            containerColor = appColors.surface,
            titleContentColor = appColors.textPrimary,
            textContentColor = appColors.textPrimary,
            title = {
                Text(
                    text = "${strings.updateWhatsNewTitle}$tagSuffix",
                    style = typeScale.section,
                    color = appColors.textPrimary
                )
            },
            text = {
                Text(
                    text = activeRelease.notes.ifBlank { strings.updateDefaultNotes },
                    style = typeScale.body,
                    color = appColors.textSecondary,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showWhatsNewDialog = false },
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text(
                        text = strings.close,
                        style = typeScale.label.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                        color = appColors.primary
                    )
                }
            }
        )
    }
}
