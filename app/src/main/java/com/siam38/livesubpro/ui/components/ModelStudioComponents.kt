package com.siam38.livesubpro.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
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
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                animationSpec = AppMotion.effectsSpring(),
                label = "toggleBg"
            )
            val fg by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = AppMotion.effectsSpring(),
                label = "toggleFg"
            )

            Surface(
                shape = shape,
                color = bg,
                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)) else null,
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
                        .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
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
 * Clean, spacious hero card promoting TinyASR as the flagship default on-device engine.
 * Places the Recommended badge in its own dedicated top header row so it never collides
 * with the title or clips to "R..." on narrow screens or large font scales.
 */
@Composable
fun TinyAsrHeroEngineCard(
    selected: Boolean,
    recommendedLabel: String,
    subtitle: String,
    matchSummary: String?,
    matchInstalled: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(24.dp)

    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = AppMotion.effectsSpring(),
        label = "tinyHeroBorder"
    )
    val heroGradient = Brush.verticalGradient(
        colors = if (selected) {
            listOf(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.surfaceContainer
            )
        } else {
            listOf(
                MaterialTheme.colorScheme.surfaceContainerLow,
                MaterialTheme.colorScheme.surfaceContainerLow
            )
        }
    )

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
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
                .background(heroGradient)
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            // Dedicated top row: icon badge + Recommended pill + radio indicator (zero truncation!)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHighest
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    TonalPill(
                        text = recommendedLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }

                Icon(
                    imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Crisp title & 1-2 line plain-English pitch
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)) {
                Text(
                    text = t["TinyASR"],
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Clean 3-column studio spec bar (replaces noisy floating chip walls)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    HeroSpecMetric(value = "75+", label = t["Languages"], modifier = Modifier.weight(1f))
                    HeroSpecMetric(value = "~34 MB", label = t["Per pack"], modifier = Modifier.weight(1f))
                    HeroSpecMetric(value = t["Offline"], label = t["System & Mic"], modifier = Modifier.weight(1f))
                }
            }

            // Calm single-line language readiness note
            if (!matchSummary.isNullOrBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (matchInstalled) palette.readyGreen else MaterialTheme.colorScheme.primary)
                    )
                    Text(
                        text = matchSummary,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (matchInstalled) palette.readyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSpecMetric(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Compact 2-line radio row for secondary speech engines (Sherpa-ONNX, Android Built-in, Remote Whisper).
 * Zero chip soup, zero truncation, 48dp+ touch target.
 */
@Composable
fun CompactEngineOptionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    position: SegmentedCardPosition,
    helperNote: String? = null,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = segmentedShapeFor(position)
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = AppMotion.effectsSpring(),
        label = "compactEngineBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = AppMotion.effectsSpring(),
        label = "compactEngineBorder"
    )

    Surface(
        shape = shape,
        color = bg,
        border = if (selected) BorderStroke(1.5.dp, borderColor) else null,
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
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 60.dp)
                .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(AppSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!helperNote.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = helperNote,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.width(AppSpacing.xs))
            Icon(
                imageVector = if (selected) Icons.Filled.CheckCircle else Icons.Outlined.Circle,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Reusable TinyASR-first Engine Selector block used by both First-Launch Onboarding and
 * the in-app Engine Picker bottom sheet (TinyASR promoted as Hero, Sherpa / Built-in / Whisper
 * tucked cleanly inside "More engines").
 */
@Composable
fun SpeechEngineSelectorSection(
    selected: SttBackend,
    audioSource: AudioSource,
    tinyMatchSummary: String?,
    tinyMatchInstalled: Boolean,
    sherpaMatchSummary: String?,
    onSelect: (SttBackend) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalUiStrings.current
    var showMoreEngines by rememberSaveable(selected) {
        mutableStateOf(selected != SttBackend.LOCAL_TINYASR)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        TinyAsrHeroEngineCard(
            selected = selected == SttBackend.LOCAL_TINYASR,
            recommendedLabel = t["Recommended"],
            subtitle = t["Compact offline neural speech with built-in punctuation and custom glossary boost."],
            matchSummary = tinyMatchSummary,
            matchInstalled = tinyMatchInstalled,
            onSelect = { onSelect(SttBackend.LOCAL_TINYASR) }
        )

        // Secondary collapsible drawer for Sherpa-ONNX, Android Built-in, and Remote Whisper
        ExpressiveSegmentedCard(
            position = SegmentedCardPosition.SINGLE,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onClick = { showMoreEngines = !showMoreEngines }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t["More engines"],
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t["Sherpa-ONNX · Android Built-in · Remote Whisper"],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (showMoreEngines) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = showMoreEngines) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = AppSpacing.xs,
                            end = AppSpacing.xs,
                            bottom = AppSpacing.xs
                        ),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.segmentedGap)
                ) {
                    CompactEngineOptionRow(
                        title = t["On-Device Sherpa"],
                        subtitle = sherpaMatchSummary
                            ?: t["11 languages · Bilingual Chinese + English (~73–339 MB)"],
                        icon = Icons.Default.GraphicEq,
                        selected = selected == SttBackend.LOCAL_SHERPA,
                        position = SegmentedCardPosition.TOP,
                        onSelect = { onSelect(SttBackend.LOCAL_SHERPA) }
                    )
                    CompactEngineOptionRow(
                        title = t["Android Built-in"],
                        subtitle = t["Zero model download · Uses device microphone recognizer"],
                        icon = Icons.Default.Mic,
                        selected = selected == SttBackend.ANDROID_BUILT_IN,
                        position = SegmentedCardPosition.MIDDLE,
                        helperNote = if (audioSource == AudioSource.SYSTEM) t["Switches capture mode to Microphone"] else null,
                        onSelect = { onSelect(SttBackend.ANDROID_BUILT_IN) }
                    )
                    CompactEngineOptionRow(
                        title = t["Remote Whisper"],
                        subtitle = t["Streams audio to your own self-hosted Whisper server"],
                        icon = Icons.Default.CloudQueue,
                        selected = selected == SttBackend.REMOTE_WHISPER,
                        position = SegmentedCardPosition.BOTTOM,
                        onSelect = { onSelect(SttBackend.REMOTE_WHISPER) }
                    )
                }
            }
        }
    }
}

/**
 * Shared Material 3 ModalBottomSheet for switching Speech Engine from Live or Settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedEnginePickerSheet(
    selected: SttBackend,
    audioSource: AudioSource,
    tinyMatchSummary: String?,
    tinyMatchInstalled: Boolean,
    sherpaMatchSummary: String?,
    onSelect: (SttBackend) -> Unit,
    onOpenModels: () -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalUiStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.md)
                .padding(bottom = AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)) {
                Text(
                    text = t["Speech Engine"],
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = t["Switch engines anytime without losing downloaded language packs."],
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            SpeechEngineSelectorSection(
                selected = selected,
                audioSource = audioSource,
                tinyMatchSummary = tinyMatchSummary,
                tinyMatchInstalled = tinyMatchInstalled,
                sherpaMatchSummary = sherpaMatchSummary,
                onSelect = onSelect
            )

            FilledTonalButton(
                onClick = onOpenModels,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(AppSpacing.xs))
                Text(t["Manage Speech Models"], style = MaterialTheme.typography.labelLarge)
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
