package com.abutorab.routine

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.abutorab.routine.ui.theme.LocalAppColors
import com.abutorab.routine.ui.theme.Radii
import com.abutorab.routine.ui.theme.Spacing
import com.abutorab.routine.ui.theme.appTypeScale

@Composable
fun RoutineTableSkeleton(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val pulseAlpha = if (reduceMotion) {
        0.12f
    } else {
        val transition = rememberInfiniteTransition(label = "routineSkeletonPulse")
        val animatedAlpha by transition.animateFloat(
            initialValue = 0.05f,
            targetValue = 0.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "routineSkeletonAlpha"
        )
        animatedAlpha
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radii.table),
        color = appColors.surface,
        border = BorderStroke(1.dp, appColors.border),
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(appColors.tableHeader)
                    .padding(horizontal = Spacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .width(48.dp)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color.White.copy(alpha = 0.25f))
                )
                repeat(4) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.White.copy(alpha = 0.20f))
                    )
                }
            }

            repeat(5) {
                HorizontalDivider(thickness = 1.dp, color = appColors.border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(72.dp)
                            .fillMaxHeight()
                            .background(appColors.dayColumn)
                            .padding(horizontal = Spacing.md),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(appColors.textPrimary.copy(alpha = pulseAlpha))
                        )
                    }
                    repeat(4) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(appColors.border)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(horizontal = Spacing.sm),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.75f)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(appColors.textPrimary.copy(alpha = pulseAlpha))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MessageStateBox(
    icon: ImageVector,
    headline: String,
    nextStep: String,
    lineHeight: TextUnit,
    isError: Boolean = false,
    modifier: Modifier = Modifier
) {
    val appColors = LocalAppColors.current
    val language = LocalLanguage.current
    val typeScale = remember(language) { appTypeScale(isBengali = language == Language.BN) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp),
        shape = RoundedCornerShape(Radii.table),
        color = appColors.surface,
        border = BorderStroke(1.dp, if (isError) appColors.danger else appColors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl, vertical = Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isError) appColors.danger else appColors.textSecondary,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = headline,
                style = typeScale.body.copy(fontWeight = FontWeight.Medium),
                color = appColors.textPrimary,
                textAlign = TextAlign.Center,
                lineHeight = lineHeight
            )
            Text(
                text = nextStep,
                style = typeScale.label,
                color = appColors.textSecondary,
                textAlign = TextAlign.Center,
                lineHeight = lineHeight
            )
        }
    }
}
