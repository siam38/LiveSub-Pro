package com.siam38.livesubpro.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.siam38.livesubpro.overlay.OverlayFontCatalog
import com.siam38.livesubpro.overlay.OverlayThemeCatalog
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioChoiceRow
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioRow
import com.siam38.livesubpro.ui.components.StudioSliderRow
import com.siam38.livesubpro.ui.components.StudioSwitchRow
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun OverlayStudioScreen(
    uiState: MainUiState,
    viewModel: MainViewModel
) {
    val t = LocalUiStrings.current
    val settings = uiState.settings
    val scrollState = rememberScrollState()
    var previewFaded by remember { mutableStateOf(false) }

    LaunchedEffect(previewFaded) {
        if (previewFaded) {
            delay(1800)
            previewFaded = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["Overlay Studio"],
            subtitle = t["Changes apply live to the floating subtitle dock"],
            actions = {
                TextButton(onClick = { previewFaded = true }) {
                    Text(if (previewFaded) t["Fading…"] else t["Test fade"])
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 16:9 Broadcast Cinema Viewport Preview
            CinemaSubtitlePreview(
                settings = settings,
                fadedOut = previewFaded
            )

            // Style Presets
            Column {
                SectionLabel(t["Style Presets"])
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OverlayThemeCatalog.THEMES.forEach { preset ->
                        val selected = OverlayThemeCatalog.find(settings.overlayThemeId).id == preset.id
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else LocalStudioPalette.current.hairline
                            ),
                            modifier = Modifier.clickable { viewModel.updateOverlayTheme(preset.id) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color(preset.backgroundRgb))
                                        .border(1.5.dp, Color(preset.textRgb), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "A",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(preset.textRgb)
                                    )
                                }
                                Text(
                                    text = t[preset.label],
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Typography Controls
            Column {
                SectionLabel(t["Typography"])
                StudioGroup {
                    StudioSliderRow(
                        title = t["Text size"],
                        valueLabel = "${settings.textSizeSp.roundToInt()} sp",
                        value = settings.textSizeSp,
                        valueRange = 12f..36f,
                        steps = 23,
                        onValueChange = { viewModel.updateTextSize(it.roundToInt().toFloat()) }
                    )
                    StudioDivider()
                    StudioChoiceRow(
                        title = t["Font"],
                        options = OverlayFontCatalog.FONTS.map { it.id to t[it.label] },
                        selected = OverlayFontCatalog.find(settings.overlayFontId).id,
                        onSelect = { viewModel.updateOverlayFont(it) }
                    )
                    StudioDivider()
                    StudioChoiceRow(
                        title = t["Alignment"],
                        options = listOf("left" to t["Left"], "center" to t["Center"], "right" to t["Right"]),
                        selected = settings.overlayTextAlignment,
                        onSelect = { viewModel.updateOverlayTextAlignment(it) }
                    )
                    StudioDivider()
                    StudioChoiceRow(
                        title = t["Max lines"],
                        options = listOf(
                            1 to t.format("%d line", 1),
                            2 to t.format("%d lines", 2),
                            3 to t.format("%d lines", 3),
                            4 to t.format("%d lines", 4)
                        ),
                        selected = settings.overlayMaxLines,
                        onSelect = { viewModel.updateOverlayMaxLines(it) }
                    )
                    StudioDivider()
                    StudioSwitchRow(
                        title = t["Bold text"],
                        checked = settings.overlayBoldText,
                        onCheckedChange = { viewModel.updateOverlayBoldText(it) }
                    )
                    StudioDivider()
                    StudioSwitchRow(
                        title = t["Text outline"],
                        subtitle = t["Crisp dark drop shadow for legibility over bright scenes"],
                        checked = settings.overlayTextOutline,
                        onCheckedChange = { viewModel.updateOverlayTextOutline(it) }
                    )
                }
            }

            // Box & Layout Controls
            Column {
                SectionLabel(t["Box & Position"])
                StudioGroup {
                    StudioSliderRow(
                        title = t["Background opacity"],
                        valueLabel = if (settings.overlayOpacity < 0.01f) t["0% (Clear)"] else "${(settings.overlayOpacity * 100).roundToInt()}%",
                        value = settings.overlayOpacity,
                        valueRange = 0f..1f,
                        onValueChange = { viewModel.updateOpacity(it) }
                    )
                    StudioDivider()
                    StudioSliderRow(
                        title = t["Overlay width"],
                        valueLabel = "${settings.overlayWidthPercent}%",
                        value = settings.overlayWidthPercent.toFloat(),
                        valueRange = 60f..100f,
                        steps = 7,
                        onValueChange = { viewModel.updateOverlayWidthPercent(it.roundToInt()) }
                    )
                    StudioDivider()
                    StudioSliderRow(
                        title = t["Corner radius"],
                        valueLabel = "${settings.overlayCornerRadiusDp} dp",
                        value = settings.overlayCornerRadiusDp.toFloat(),
                        valueRange = 0f..28f,
                        steps = 6,
                        onValueChange = { viewModel.updateOverlayCornerRadius(it.roundToInt()) }
                    )
                    StudioDivider()
                    StudioChoiceRow(
                        title = t["Position"],
                        options = listOf("top" to t["Top"], "middle" to t["Middle"], "bottom" to t["Bottom"]),
                        selected = settings.overlayPositionPreset.takeIf { it in listOf("top", "middle", "bottom") } ?: "bottom",
                        onSelect = { viewModel.updateOverlayPositionPreset(it) }
                    )
                    StudioDivider()
                    StudioRow(
                        title = t["Reset position"],
                        subtitle = t["Re-center overlay at default lower-third broadcast position"],
                        icon = Icons.Default.RestartAlt,
                        showChevron = false,
                        onClick = { viewModel.resetOverlayLayout() }
                    )
                }
            }

            // Playback & Behavior Controls (including Auto-Clear Idle Subtitles!)
            Column {
                SectionLabel(t["Behavior"])
                StudioGroup {
                    StudioChoiceRow(
                        title = t["Auto-clear idle subtitles"],
                        options = listOf(
                            0 to t["Never"],
                            2 to t.format("%d sec", 2),
                            3 to t.format("%d sec", 3),
                            5 to t.format("%d sec", 5),
                            8 to t.format("%d sec", 8),
                            12 to t.format("%d sec", 12)
                        ),
                        selected = settings.captionClearTimeoutSec,
                        onSelect = { viewModel.updateCaptionClearTimeout(it) }
                    )
                    Text(
                        text = t["Smoothly fades out the last subtitle after silence so quiet scenes stay clean."],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                    )
                    if (settings.translationEnabled) {
                        StudioDivider()
                        StudioSwitchRow(
                            title = t["Show original text"],
                            subtitle = t["Display spoken source language alongside translation"],
                            checked = settings.showOriginal,
                            onCheckedChange = { viewModel.updateShowOriginal(it) }
                        )
                        if (settings.showOriginal) {
                            StudioDivider()
                            StudioSwitchRow(
                                title = t["Original above translation"],
                                subtitle = t["Off places original text below the translated line"],
                                checked = settings.overlayOriginalAbove,
                                onCheckedChange = { viewModel.updateOverlayOriginalAbove(it) }
                            )
                        }
                    }
                    StudioDivider()
                    StudioSwitchRow(
                        title = t["Auto-hide overlay controls"],
                        subtitle = t["Tap subtitle box to reveal quick toolbar; hides automatically after 4.5s"],
                        checked = settings.overlayAutoHideControls,
                        onCheckedChange = { viewModel.updateOverlayAutoHideControls(it) }
                    )
                    StudioDivider()
                    StudioSwitchRow(
                        title = t["Touch pass-through lock"],
                        subtitle = t["Let taps pass through subtitles to video controls underneath (unlock via notification)"],
                        checked = settings.overlayLocked,
                        onCheckedChange = { viewModel.toggleOverlayLock() }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun CinemaSubtitlePreview(
    settings: CaptionSettings,
    fadedOut: Boolean
) {
    val t = LocalUiStrings.current
    val theme = OverlayThemeCatalog.find(settings.overlayThemeId)
    val subtitleAlpha by animateFloatAsState(
        targetValue = if (fadedOut) 0f else 1f,
        animationSpec = tween(durationMillis = if (fadedOut) 320 else 200),
        label = "subtitleFadePreview"
    )
    val fontFamily = when (OverlayFontCatalog.find(settings.overlayFontId).id) {
        "serif" -> FontFamily.Serif
        "monospace" -> FontFamily.Monospace
        else -> FontFamily.SansSerif
    }
    val textAlign = when (settings.overlayTextAlignment.lowercase()) {
        "left" -> TextAlign.Start
        "right" -> TextAlign.End
        else -> TextAlign.Center
    }
    val boxAlignment = when (settings.overlayPositionPreset.lowercase()) {
        "top" -> Alignment.TopCenter
        "middle" -> Alignment.Center
        else -> Alignment.BottomCenter
    }

    val effectiveOpacity = if (theme.id == "borderless") {
        settings.overlayOpacity.coerceIn(0f, 0.35f)
    } else {
        settings.overlayOpacity.coerceIn(0f, 1f)
    }
    val bgColor = Color(theme.backgroundRgb).copy(alpha = effectiveOpacity)
    val textColor = Color(theme.textRgb)
    val secondaryColor = Color(theme.secondaryTextRgb)
    val shadow = if (settings.overlayTextOutline && !theme.isLightSurface) {
        Shadow(
            color = Color.Black,
            offset = Offset(0f, 1.5f),
            blurRadius = if (effectiveOpacity < 0.25f) 8f else 4f
        )
    } else null

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF101622), Color(0xFF1B2638), Color(0xFF0C1018))
                )
            )
            .border(1.dp, LocalStudioPalette.current.hairline, RoundedCornerShape(16.dp))
    ) {
        // Subtle cinema timecode header inside preview
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopStart)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val previewRoute = if (settings.translationEnabled &&
                !settings.sourceLanguageCode.equals(settings.targetLanguageCode, ignoreCase = true)
            ) {
                "${settings.sourceLanguageCode.uppercase()} → ${settings.targetLanguageCode.uppercase()}"
            } else {
                "${settings.sourceLanguageCode.uppercase()} · ${t["DIRECT"]}"
            }
            Text(
                text = "${t["PREVIEW"]} · $previewRoute",
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = Color.White.copy(alpha = 0.62f)
            )
            Text(
                text = if (settings.captionClearTimeoutSec > 0) {
                    t.format("Auto-fade %ds", settings.captionClearTimeoutSec)
                } else {
                    t["Persistent"]
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = Color.White.copy(alpha = 0.62f)
            )
        }

        // Actual live styled subtitle box
        Box(
            modifier = Modifier
                .align(boxAlignment)
                .fillMaxWidth((settings.overlayWidthPercent / 100f).coerceIn(0.60f, 1f))
                .padding(12.dp)
                .alpha(subtitleAlpha)
                .clip(RoundedCornerShape(settings.overlayCornerRadiusDp.dp))
                .background(bgColor)
                .then(
                    if (effectiveOpacity > 0.08f) {
                        Modifier.border(
                            1.dp,
                            textColor.copy(alpha = if (theme.isLightSurface) 0.14f else 0.18f),
                            RoundedCornerShape(settings.overlayCornerRadiusDp.dp)
                        )
                    } else Modifier
                )
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                val showOrigPreview = settings.translationEnabled && settings.showOriginal
                val origBlock: @Composable () -> Unit = {
                    if (showOrigPreview) {
                        Text(
                            text = "今天下午三点在会议室见。",
                            color = secondaryColor,
                            fontFamily = fontFamily,
                            fontSize = (settings.textSizeSp * 0.72f).coerceIn(10f, 18f).sp,
                            textAlign = textAlign,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(shadow = shadow),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                val transBlock: @Composable () -> Unit = {
                    Text(
                        text = "Let's meet in the conference room at three this afternoon.",
                        color = textColor,
                        fontFamily = fontFamily,
                        fontWeight = if (settings.overlayBoldText) FontWeight.Bold else FontWeight.Normal,
                        fontSize = (settings.textSizeSp * 0.85f).coerceIn(11f, 24f).sp,
                        lineHeight = (settings.textSizeSp * 1.05f).coerceIn(15f, 30f).sp,
                        textAlign = textAlign,
                        maxLines = settings.overlayMaxLines.coerceIn(1, 4),
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyLarge.copy(shadow = shadow),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (settings.overlayOriginalAbove) {
                    origBlock()
                    transBlock()
                } else {
                    transBlock()
                    origBlock()
                }
            }
        }
    }
}
