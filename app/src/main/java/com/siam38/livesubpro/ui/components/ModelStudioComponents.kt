package com.siam38.livesubpro.ui.components

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import kotlin.math.PI
import kotlin.math.sin

/**
 * 4-mode preview matrix required by the Android Lead UI Excellence Checklist:
 * Light, Dark, Large Font Scale (1.5x), and Arabic RTL.
 */
@Preview(name = "1. Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Preview(name = "2. Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "3. Large Font (1.5x)", showBackground = true, fontScale = 1.5f, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "4. Arabic RTL", showBackground = true, locale = "ar", uiMode = Configuration.UI_MODE_NIGHT_YES)
annotation class MultiThemePreviews

enum class SegmentedCardPosition { SINGLE, TOP, MIDDLE, BOTTOM }

fun segmentedPositionFor(index: Int, totalCount: Int): SegmentedCardPosition = when {
    totalCount <= 1 -> SegmentedCardPosition.SINGLE
    index == 0 -> SegmentedCardPosition.TOP
    index == totalCount - 1 -> SegmentedCardPosition.BOTTOM
    else -> SegmentedCardPosition.MIDDLE
}

fun segmentedShapeFor(position: SegmentedCardPosition): RoundedCornerShape = when (position) {
    SegmentedCardPosition.SINGLE -> RoundedCornerShape(20.dp)
    SegmentedCardPosition.TOP -> RoundedCornerShape(
        topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp
    )
    SegmentedCardPosition.MIDDLE -> RoundedCornerShape(4.dp)
    SegmentedCardPosition.BOTTOM -> RoundedCornerShape(
        topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp
    )
}

/**
 * Sentence-case section heading with TalkBack heading semantics (never iOS ALL-CAPS).
 */
@Composable
fun ExpressiveSectionHeading(
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.xxs, vertical = AppSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.semantics { heading() }
        )
        trailing?.invoke()
    }
}

/**
 * Material 3 Expressive segmented card surface using tonal elevation (`surfaceContainerLow` /
 * `surfaceContainerHigh`) spaced by `AppSpacing.segmentedGap` (2dp) instead of iOS borders/dividers.
 */
@Composable
fun ExpressiveSegmentedCard(
    position: SegmentedCardPosition,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    border: BorderStroke? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = segmentedShapeFor(position)
    Surface(
        shape = shape,
        color = containerColor,
        border = border,
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/**
 * Material 3 Expressive connected button group for switching engines or mutually exclusive modes.
 * Uses `secondaryContainer` / `onSecondaryContainer` for selected state to preserve the 1-accent budget.
 */
@Composable
fun <T> ConnectedToggleGroup(
    options: List<Triple<T, String, String?>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.segmentedGap)
    ) {
        options.forEachIndexed { index, (value, title, subtitle) ->
            val isSelected = value == selected
            val outerCorner = 16.dp
            val innerCorner by animateDpAsState(
                targetValue = if (isSelected) 16.dp else 4.dp,
                animationSpec = AppMotion.spatialSpring(),
                label = "toggleCorner"
            )
            val shape = when {
                options.size == 1 -> RoundedCornerShape(outerCorner)
                index == 0 -> RoundedCornerShape(
                    topStart = outerCorner,
                    bottomStart = outerCorner,
                    topEnd = innerCorner,
                    bottomEnd = innerCorner
                )
                index == options.lastIndex -> RoundedCornerShape(
                    topStart = innerCorner,
                    bottomStart = innerCorner,
                    topEnd = outerCorner,
                    bottomEnd = outerCorner
                )
                else -> RoundedCornerShape(innerCorner)
            }
            val bg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow
                },
                animationSpec = AppMotion.effectsSpring(),
                label = "toggleBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = AppMotion.effectsSpring(),
                label = "toggleFg"
            )

            Surface(
                shape = shape,
                color = bg,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                    .clip(shape)
                    .selectable(
                        selected = isSelected,
                        role = Role.Tab,
                        onClick = {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(value)
                            }
                        }
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = if (isSelected) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Friendly comparison card for selecting a speech recognition engine (used in both Onboarding
 * and the in-app Engine Picker sheet). Lifts radio selection semantics onto the full row.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EngineChoiceCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    highlights: List<String>,
    selected: Boolean,
    recommendedBadge: String? = null,
    statusNote: String? = null,
    position: SegmentedCardPosition = SegmentedCardPosition.SINGLE,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = segmentedShapeFor(position)
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "engineCardBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "engineCardBorder"
    )
    val iconContainer by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "engineIconBg"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "engineIconFg"
    )

    Surface(
        shape = shape,
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = {
                    if (!selected) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onSelect()
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(iconContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(Modifier.width(AppSpacing.sm))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!recommendedBadge.isNullOrBlank()) {
                            TonalPill(
                                text = recommendedBadge,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(AppSpacing.xs))
                Icon(
                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(24.dp)
                )
            }

            if (highlights.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    highlights.forEach { tag ->
                        TonalPill(
                            text = tag,
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            contentColor = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            if (!statusNote.isNullOrBlank()) {
                Text(
                    text = statusNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun TonalPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(containerColor)
            .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xxs)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Custom Canvas Material 3 Expressive wavy download progress indicator with spring progress
 * interpolation and full accessibility description.
 */
@Composable
fun WavyDownloadProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    val clamped = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = clamped,
        animationSpec = AppMotion.effectsSpring(),
        label = "wavyProgress"
    )
    val infinite = rememberInfiniteTransition(label = "wavePhase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhaseFloat"
    )
    val pct = (clamped * 100).toInt()

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(12.dp)
            .semantics { contentDescription = "Download progress $pct percent" }
    ) {
        val midY = size.height / 2f
        val strokePx = 3.5.dp.toPx()
        val activeEndX = (size.width * animatedProgress).coerceIn(0f, size.width)
        val gapPx = 4.dp.toPx()

        // Remaining calm straight track
        val trackStartX = (activeEndX + gapPx).coerceAtMost(size.width)
        if (trackStartX < size.width) {
            drawLine(
                color = trackColor,
                start = Offset(trackStartX, midY),
                end = Offset(size.width, midY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Animated wavy active progress stroke
        if (activeEndX > 2f) {
            val amplitude = 2.6.dp.toPx()
            val wavelength = 20.dp.toPx()
            val path = Path()
            val step = 3f
            var x = 0f
            var started = false
            while (x <= activeEndX) {
                val y = midY + sin((x / wavelength) * (2.0 * PI) - phase).toFloat() * amplitude
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
                x += step
            }
            val endY = midY + sin((activeEndX / wavelength) * (2.0 * PI) - phase).toFloat() * amplitude
            path.lineTo(activeEndX, endY)
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * Compact live status badge using semantic ready/caution/primary roles.
 */
@Composable
fun ModelReadinessBadge(
    installed: Boolean,
    installedLabel: String,
    needsDownloadLabel: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalStudioPalette.current
    TonalPill(
        text = if (installed) installedLabel else needsDownloadLabel,
        containerColor = if (installed) palette.readyGreenContainer else palette.cautionAmberContainer,
        contentColor = if (installed) palette.readyGreen else palette.cautionAmber,
        modifier = modifier
    )
}
