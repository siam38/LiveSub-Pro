package com.siam38.livesubpro.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siam38.livesubpro.R
import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.speech.RecognitionStatus
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.ExpressiveCookieShape
import com.siam38.livesubpro.ui.components.LanguagePickerDialog
import com.siam38.livesubpro.ui.components.LocalBottomDockPadding
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.SharedEnginePickerSheet
import com.siam38.livesubpro.ui.components.SparklineAreaCanvas
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioRow
import com.siam38.livesubpro.ui.components.StudioSegmentedBar
import com.siam38.livesubpro.ui.components.StudioStatusPill
import com.siam38.livesubpro.ui.components.StudioSwitchRow
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.TonalPill
import com.siam38.livesubpro.ui.components.WavyDownloadProgressBar
import com.siam38.livesubpro.ui.components.elasticPress
import com.siam38.livesubpro.ui.components.staggeredEntrance
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun LiveScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onRequestAudioPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenModels: () -> Unit,
    onOpenUpdater: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val bottomDockPadding = LocalBottomDockPadding.current

    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showEnginePicker by remember { mutableStateOf(false) }
    var showRestrictedHelp by remember { mutableStateOf(false) }
    var swapRotationTarget by remember { mutableFloatStateOf(0f) }
    val swapRotation by animateFloatAsState(
        targetValue = swapRotationTarget,
        animationSpec = AppMotion.spatialSpring(),
        label = "liveSwapRotation"
    )

    val settings = uiState.settings
    val runtime = uiState.runtime
    val isLive = runtime.running
    val isPaused = runtime.paused

    // Live audio RMS ring buffer collected strictly on this visible screen (zero overlay churn)
    val liveAudioLevel by viewModel.container.runtimeStore.audioLevel.collectAsStateWithLifecycle()
    val audioWaveSamples = remember { mutableStateListOf<Float>().apply { repeat(18) { add(0.12f) } } }
    LaunchedEffect(liveAudioLevel, isLive, isPaused) {
        if (isLive && !isPaused) {
            audioWaveSamples.removeAt(0)
            audioWaveSamples.add(liveAudioLevel.coerceIn(0.08f, 0.96f))
        }
    }

    // Live session elapsed timer (1s cadence only while running)
    var elapsedSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isLive, runtime.startedAtMs) {
        if (!isLive || runtime.startedAtMs <= 0L) {
            elapsedSec = 0L
        } else {
            while (true) {
                elapsedSec = ((System.currentTimeMillis() - runtime.startedAtMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    val onDeviceRequired = settings.sttBackend.isOnDevice
    val missingModel = onDeviceRequired && !uiState.hasActiveOnDeviceModel

    val neededSherpaModel = uiState.sherpaNeededModel
    val neededSherpaState = neededSherpaModel?.let { uiState.sherpaModels[it.id] }
    val neededTinyPack = uiState.tinyAsrNeededPack
    val neededTinyState = neededTinyPack?.let { uiState.tinyAsrModels[it.id] }

    val installedOnDeviceLangs = remember(settings.sttBackend, uiState.sherpaModels, uiState.tinyAsrModels) {
        when (settings.sttBackend) {
            SttBackend.LOCAL_TINYASR -> TinyAsrModelCatalog.ALL
                .filter { uiState.tinyAsrModels[it.id]?.installed == true }
                .flatMap { it.baseCodes + it.languages.map { l -> l.lowercase(Locale.ROOT) } }
                .toSet()
            SttBackend.LOCAL_SHERPA -> SherpaModelCatalog.ALL
                .filter { uiState.sherpaModels[it.id]?.installed == true }
                .flatMap { it.languages }
                .map { it.lowercase(Locale.ROOT) }
                .toSet()
            else -> emptySet()
        }
    }

    val sourceLangName = uiState.availableSourceLanguages
        .firstOrNull { it.code.equals(settings.sourceLanguageCode, ignoreCase = true) }?.name
        ?: TinyAsrModelCatalog.displayNameForCode(settings.sourceLanguageCode)
    val targetLangName = uiState.availableTargetLanguages
        .firstOrNull { it.code.equals(settings.targetLanguageCode, ignoreCase = true) }?.name
        ?: settings.targetLanguageCode.uppercase(Locale.US)

    val canSwap = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> TinyAsrModelCatalog.defaultFor(settings.targetLanguageCode) != null
        SttBackend.LOCAL_SHERPA -> SherpaModelCatalog.defaultFor(settings.targetLanguageCode) != null
        else -> true
    }

    val permissionsReady = uiState.overlayPermissionGranted && uiState.micPermissionGranted
    val readyToStart = permissionsReady && !missingModel

    val (pillLabel, pillDot, pillBg, pillFg) = when {
        isLive && isPaused -> Quad(t["Paused"], palette.cautionAmber, palette.cautionAmberContainer, palette.cautionAmber)
        isLive -> Quad(t["Live"], palette.liveRed, palette.liveRedContainer, palette.liveRed)
        runtime.status == RecognitionStatus.ERROR -> Quad(t["Error"], palette.liveRed, palette.liveRedContainer, palette.liveRed)
        readyToStart -> Quad(t["Ready"], palette.readyGreen, palette.readyGreenContainer, palette.readyGreen)
        else -> Quad(t["Setup"], palette.cautionAmber, palette.cautionAmberContainer, palette.cautionAmber)
    }

    val engineShortLabel = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> t["TinyASR"]
        SttBackend.LOCAL_SHERPA -> t["On-Device Sherpa"]
        SttBackend.ANDROID_BUILT_IN -> t["Android Built-in"]
        SttBackend.REMOTE_WHISPER -> t["Remote Whisper"]
    }
    val activePackDisplay = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> uiState.tinyAsrActivePack?.displayName
            ?: t.format("No model installed for %s", sourceLangName)
        SttBackend.LOCAL_SHERPA -> uiState.sherpaActiveModel?.displayName
            ?: t.format("No model installed for %s", sourceLangName)
        SttBackend.ANDROID_BUILT_IN -> t["Device microphone recognizer"]
        SttBackend.REMOTE_WHISPER -> settings.sttBaseUrl
    }

    val heroCardBlock: @Composable () -> Unit = {
        FlClashHeroStatusCard(
            isLive = isLive,
            isPaused = isPaused,
            readyToStart = readyToStart,
            pillLabel = pillLabel,
            pillDot = pillDot,
            pillBg = pillBg,
            pillFg = pillFg,
            sourceCode = settings.sourceLanguageCode.uppercase(Locale.US),
            headline = if (settings.translationEnabled) "$sourceLangName → $targetLangName" else sourceLangName,
            engineLabel = engineShortLabel,
            autoFadeText = if (settings.captionClearTimeoutSec > 0) {
                t.format("Auto-fade %ds", settings.captionClearTimeoutSec)
            } else {
                t["Persistent"]
            },
            elapsedText = if (isLive) formatElapsedTime(elapsedSec) else t["Standby"],
            packSummary = activePackDisplay,
            overlayLocked = settings.overlayLocked,
            telemetryText = buildList {
                runtime.lastLatencyMs?.let { add("${it} ms") }
                if (runtime.appCpuPct >= 0) add("CPU ${runtime.appCpuPct}%")
                if (runtime.appRamMb > 0) add("RAM ${runtime.appRamMb} MB")
            }.joinToString("  ·  "),
            onToggleStartStop = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (isLive) onStop() else onStart()
            },
            onTogglePause = { viewModel.togglePauseResume(context) },
            onToggleLock = { viewModel.toggleOverlayLock() }
        )
    }

    val signalDeckBlock: @Composable () -> Unit = {
        LiveSignalBentoDeck(
            isLive = isLive && !isPaused,
            audioSource = settings.audioSource,
            agcEnabled = settings.enableAudioAgc,
            audioLevel = liveAudioLevel,
            audioSamples = audioWaveSamples.toList(),
            engineLabel = engineShortLabel,
            isTinyAsr = settings.sttBackend == SttBackend.LOCAL_TINYASR,
            latencyMs = runtime.lastLatencyMs,
            installedCount = uiState.installedModelCount,
            onToggleAudioSource = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val next = if (settings.audioSource == AudioSource.SYSTEM) AudioSource.MIC else AudioSource.SYSTEM
                viewModel.updateAudioSource(next)
            },
            onOpenEnginePicker = { showEnginePicker = true }
        )
    }

    val modeAndLangBlock: @Composable () -> Unit = {
        StudioGroup(modifier = Modifier.staggeredEntrance(2)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    Icon(
                        imageVector = Icons.Default.Translate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = t["Mode & Languages"],
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                StudioSegmentedBar(
                    options = listOf(
                        true to t["Translate"],
                        false to t["Captions Only"]
                    ),
                    selected = settings.translationEnabled,
                    onSelect = { viewModel.updateTranslationEnabled(it) }
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (settings.translationEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = AppSpacing.xs, vertical = AppSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val srcInt = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 56.dp)
                                    .elasticPress(srcInt, 0.97f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(
                                        interactionSource = srcInt,
                                        indication = androidx.compose.material3.ripple(),
                                        role = Role.Button
                                    ) { showSourcePicker = true }
                                    .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = t["Source (spoken)"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = sourceLangName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            val swapInt = remember { MutableInteractionSource() }
                            Box(
                                modifier = Modifier
                                    .size(AppSpacing.minTouchTarget)
                                    .elasticPress(swapInt, 0.90f)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    .clickable(
                                        enabled = canSwap,
                                        interactionSource = swapInt,
                                        indication = androidx.compose.material3.ripple(),
                                        role = Role.Button
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        swapRotationTarget += 180f
                                        viewModel.swapLanguages()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = t["Swap"],
                                    tint = if (canSwap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .rotate(swapRotation)
                                )
                            }

                            val tgtInt = remember { MutableInteractionSource() }
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 56.dp)
                                    .elasticPress(tgtInt, 0.97f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(
                                        interactionSource = tgtInt,
                                        indication = androidx.compose.material3.ripple(),
                                        role = Role.Button
                                    ) { showTargetPicker = true }
                                    .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = t["Target (translation)"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = targetLangName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        StudioRow(
                            title = t["Spoken language"],
                            subtitle = t["Direct live captions · no translation, lowest latency"],
                            trailingText = sourceLangName,
                            onClick = { showSourcePicker = true }
                        )
                    }
                }

                if (!settings.sttBackend.isOnDevice) {
                    StudioSwitchRow(
                        title = t["Auto-detect source"],
                        subtitle = t["Let the recognizer detect the spoken language"],
                        checked = settings.autoDetectSource,
                        onCheckedChange = { viewModel.updateAutoDetect(it) }
                    )
                }
            }
        }
    }

    val modelsAndAudioBlock: @Composable () -> Unit = {
        StudioGroup(modifier = Modifier.staggeredEntrance(3)) {
            StudioRow(
                title = t["Speech Engine"],
                subtitle = activePackDisplay,
                icon = if (settings.sttBackend == SttBackend.LOCAL_TINYASR) Icons.Default.AutoAwesome else Icons.Default.GraphicEq,
                trailingText = engineShortLabel,
                onClick = { showEnginePicker = true }
            )
            if (settings.sttBackend.isOnDevice) {
                StudioDivider(indentStart = true)
                StudioRow(
                    title = t["Speech Models"],
                    subtitle = t.format("%d installed on device", uiState.installedModelCount),
                    icon = Icons.Default.Download,
                    onClick = onOpenModels
                )
            }
        }
    }

    val prerequisitesAndAlertsBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            uiState.visibleUpdate?.let { update ->
                StudioGroup {
                    StudioRow(
                        title = "${t["Update available"]} · ${update.tagName}",
                        subtitle = if (update.isPrerelease) {
                            t["Pre-release · Tap to review changelog & install"]
                        } else {
                            t["Tap to review changelog & install"]
                        },
                        icon = Icons.Default.SystemUpdate,
                        iconTint = MaterialTheme.colorScheme.primary,
                        badgeText = t["New"],
                        onClick = onOpenUpdater
                    )
                }
            }

            val specs = uiState.deviceSpecs
            if (specs != null && specs.tier == CompatibilityTier.BORDERLINE && !settings.borderlineWarningDismissed) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.cautionAmberContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${t["Limited Hardware Detected"]} (${String.format(Locale.US, "%.1f", specs.totalRamMb / 1024.0)} GB RAM)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = specs.reasons.firstOrNull().orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { viewModel.dismissBorderlineWarning() }) {
                            Text(t["Dismiss"])
                        }
                    }
                }
            }

            runtime.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = palette.liveRedContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = palette.liveRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(AppSpacing.sm))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !permissionsReady || missingModel,
                enter = expandVertically(AppMotion.spatialSpring()) + fadeIn(AppMotion.effectsSpring()),
                exit = shrinkVertically(AppMotion.snappySpatial()) + fadeOut(AppMotion.effectsSpring())
            ) {
                Column {
                    SectionLabel(t["Required Before Starting"])
                    StudioGroup {
                        var hasPrev = false
                        if (!uiState.overlayPermissionGranted) {
                            StudioRow(
                                title = t["Display over other apps"],
                                subtitle = t["Needed to render floating subtitles over videos"],
                                icon = Icons.Default.Layers,
                                iconTint = palette.cautionAmber,
                                badgeText = t["Grant"],
                                badgeColor = palette.cautionAmber,
                                onClick = onOpenOverlaySettings
                            )
                            StudioDivider(indentStart = true)
                            StudioRow(
                                title = t["Toggle greyed out? Unlock Restricted Settings"],
                                subtitle = t["Android 13+ sideload walkthrough + 1-tap Open App Info"],
                                onClick = { showRestrictedHelp = true }
                            )
                            hasPrev = true
                        }
                        if (!uiState.micPermissionGranted) {
                            if (hasPrev) StudioDivider(indentStart = true)
                            StudioRow(
                                title = t["Microphone"],
                                subtitle = t["Required by Android for both System Audio and Mic capture"],
                                icon = Icons.Default.Mic,
                                iconTint = palette.cautionAmber,
                                badgeText = t["Grant"],
                                badgeColor = palette.cautionAmber,
                                onClick = onRequestAudioPermission
                            )
                            hasPrev = true
                        }
                        val hasNeededPack = when (settings.sttBackend) {
                            SttBackend.LOCAL_TINYASR -> neededTinyPack != null
                            SttBackend.LOCAL_SHERPA -> neededSherpaModel != null
                            else -> false
                        }
                        if (missingModel && hasNeededPack) {
                            val isDownloading = when (settings.sttBackend) {
                                SttBackend.LOCAL_TINYASR -> neededTinyState?.downloading == true
                                SttBackend.LOCAL_SHERPA -> neededSherpaState?.downloading == true
                                else -> false
                            }
                            val dlProgress = when (settings.sttBackend) {
                                SttBackend.LOCAL_TINYASR -> neededTinyState?.progress ?: 0f
                                SttBackend.LOCAL_SHERPA -> neededSherpaState?.progress ?: 0f
                                else -> 0f
                            }
                            val dlError = when (settings.sttBackend) {
                                SttBackend.LOCAL_TINYASR -> neededTinyState?.error
                                SttBackend.LOCAL_SHERPA -> neededSherpaState?.error
                                else -> null
                            }
                            val packDisplay = when (settings.sttBackend) {
                                SttBackend.LOCAL_TINYASR -> "${neededTinyPack!!.displayName} (~${neededTinyPack.downloadSizeMb} MB)"
                                SttBackend.LOCAL_SHERPA -> "${neededSherpaModel!!.displayName} (~${neededSherpaModel.totalSizeMb} MB)"
                                else -> ""
                            }
                            if (hasPrev) StudioDivider(indentStart = true)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isDownloading) {
                                        when (settings.sttBackend) {
                                            SttBackend.LOCAL_TINYASR -> neededTinyPack?.let { viewModel.downloadTinyAsrPack(it) }
                                            SttBackend.LOCAL_SHERPA -> neededSherpaModel?.let { viewModel.downloadSherpaModel(it) }
                                            else -> Unit
                                        }
                                    }
                                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(AppSpacing.sm))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${t["Download model"]} · $sourceLangName",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (isDownloading) {
                                                t.format("Downloading… %d%%", (dlProgress * 100).toInt())
                                            } else {
                                                packDisplay
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isDownloading) {
                                        TextButton(onClick = {
                                            when (settings.sttBackend) {
                                                SttBackend.LOCAL_TINYASR -> neededTinyPack?.let { viewModel.cancelTinyAsrDownload(it) }
                                                SttBackend.LOCAL_SHERPA -> neededSherpaModel?.let { viewModel.cancelSherpaModelDownload(it) }
                                                else -> Unit
                                            }
                                        }) {
                                            Text(t["Cancel"])
                                        }
                                    } else {
                                        TonalPill(
                                            text = t["Download"],
                                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                if (isDownloading) {
                                    Spacer(Modifier.height(AppSpacing.sm))
                                    WavyDownloadProgressBar(progress = dlProgress)
                                }
                                dlError?.let { errText ->
                                    Spacer(Modifier.height(AppSpacing.xs))
                                    Text(
                                        text = errText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.liveRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val liveMonitorBlock: @Composable () -> Unit = {
        AnimatedVisibility(
            visible = isLive || runtime.transcriptLines.isNotEmpty(),
            enter = expandVertically(AppMotion.spatialSpring()) + fadeIn(AppMotion.effectsSpring()),
            exit = shrinkVertically(AppMotion.snappySpatial()) + fadeOut(AppMotion.effectsSpring())
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel(t["Live Monitor"])
                    val latestText = runtime.transcriptLines.lastOrNull()?.translatedText
                        ?.ifBlank { runtime.translatedText }
                        .orEmpty()
                    if (latestText.isNotBlank()) {
                        TextButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("LiveSub Pro", latestText))
                                Toast.makeText(context, t["Copied"], Toast.LENGTH_SHORT).show()
                            },
                            contentPadding = PaddingValues(horizontal = AppSpacing.xs, vertical = 0.dp)
                        ) {
                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(AppSpacing.xxs))
                            Text(t["Copy"], style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
                StudioGroup {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(AppSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        val recent = runtime.transcriptLines.takeLast(4)
                        if (recent.isEmpty()) {
                            Text(
                                text = if (isPaused) t["Captioning is paused."] else t["Listening for speech…"],
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            recent.forEachIndexed { idx, line ->
                                if (idx > 0) StudioDivider()
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    val primary = line.translatedText.ifBlank {
                                        if (!line.isFinal) runtime.previewTranslatedText else ""
                                    }
                                    val showOrigLine = line.originalText.isNotBlank() &&
                                        !line.originalText.equals(primary, ignoreCase = true)
                                    if (showOrigLine) {
                                        Text(
                                            text = line.originalText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (primary.isNotBlank()) {
                                        Text(
                                            text = primary,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["LiveSub Pro"],
            leading = {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_mark),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
            },
            actions = {
                val histInt = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(AppSpacing.minTouchTarget)
                        .elasticPress(histInt, 0.90f)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .clickable(
                            interactionSource = histInt,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onOpenHistory
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = t["History"],
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        )

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val twoPane = maxWidth >= 760.dp
            if (twoPane) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.05f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        heroCardBlock()
                        signalDeckBlock()
                        prerequisitesAndAlertsBlock()
                        Spacer(Modifier.height(bottomDockPadding))
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        modeAndLangBlock()
                        modelsAndAudioBlock()
                        liveMonitorBlock()
                        Spacer(Modifier.height(bottomDockPadding))
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(scrollState)
                        .padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    prerequisitesAndAlertsBlock()
                    heroCardBlock()
                    signalDeckBlock()
                    modeAndLangBlock()
                    modelsAndAudioBlock()
                    liveMonitorBlock()
                    Spacer(Modifier.height(bottomDockPadding))
                }
            }
        }
    }

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = t["Source (spoken)"],
            languages = uiState.availableSourceLanguages,
            selectedCode = settings.sourceLanguageCode,
            installedBadgeCodes = if (settings.sttBackend.isOnDevice) installedOnDeviceLangs else emptySet(),
            onSelect = { viewModel.updateSource(it) },
            onDismiss = { showSourcePicker = false }
        )
    }

    if (showTargetPicker) {
        LanguagePickerDialog(
            title = t["Target (translation)"],
            languages = uiState.availableTargetLanguages,
            selectedCode = settings.targetLanguageCode,
            onSelect = { viewModel.updateTarget(it) },
            onDismiss = { showTargetPicker = false }
        )
    }

    if (showEnginePicker) {
        val tinySummary = neededTinyPack?.let {
            if (uiState.tinyAsrActivePack != null) {
                t.format("%s pack installed", sourceLangName)
            } else {
                t.format("%s pack ready to download · ~%d MB", sourceLangName, it.downloadSizeMb)
            }
        }
        val sherpaSummary = neededSherpaModel?.let {
            t.format("%s · ~%d MB (Bilingual & streaming)", it.displayName, it.totalSizeMb)
        }
        SharedEnginePickerSheet(
            selected = settings.sttBackend,
            audioSource = settings.audioSource,
            tinyMatchSummary = tinySummary,
            tinyMatchInstalled = uiState.tinyAsrActivePack != null,
            sherpaMatchSummary = sherpaSummary,
            onSelect = {
                viewModel.updateSttBackend(it)
                showEnginePicker = false
            },
            onOpenModels = {
                showEnginePicker = false
                onOpenModels()
            },
            onDismiss = { showEnginePicker = false }
        )
    }

    if (showRestrictedHelp) {
        com.siam38.livesubpro.ui.components.RestrictedSettingsHelpDialog(
            onOpenOverlaySettings = onOpenOverlaySettings,
            onOpenAppInfo = { viewModel.openAppInfoSettings(context) },
            onDismiss = { showRestrictedHelp = false }
        )
    }
}

/**
 * Signature FlClash-inspired Sculptural Hero Status Card:
 * - Asymmetric layout with a giant rotating 12-lobed Cookie tinted backdrop on the trailing edge
 * - Scalloped 9-lobed language badge + bold active route + crisp live tabular run time
 * - Tactile 76dp morphing `Circle ↔ 9-Lobed Cookie` Start/Stop toggle with ElasticPress spring
 */
@Composable
private fun FlClashHeroStatusCard(
    isLive: Boolean,
    isPaused: Boolean,
    readyToStart: Boolean,
    pillLabel: String,
    pillDot: Color,
    pillBg: Color,
    pillFg: Color,
    sourceCode: String,
    headline: String,
    engineLabel: String,
    autoFadeText: String,
    elapsedText: String,
    packSummary: String,
    overlayLocked: Boolean,
    telemetryText: String,
    onToggleStartStop: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleLock: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current

    // Morph Circle (0f) <-> 9-Lobed Cookie (1f) with smooth spring rotation
    val morphProgress by animateFloatAsState(
        targetValue = if (isLive) 1f else 0f,
        animationSpec = AppMotion.spatialSpring(),
        label = "cookieMorph"
    )
    val backdropColor by animateColorAsState(
        targetValue = when {
            isLive -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "cookieBackdropColor"
    )
    val ctaContainer by animateColorAsState(
        targetValue = when {
            isLive -> palette.liveRed
            readyToStart -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "heroCtaBg"
    )
    val ctaContent by animateColorAsState(
        targetValue = when {
            isLive -> MaterialTheme.colorScheme.onError
            readyToStart -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "heroCtaFg"
    )

    val infinite = rememberInfiniteTransition(label = "liveGlowPulse")
    val glowScale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isLive && !isPaused) 1.18f else 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveGlowScale"
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(0)
            .animateContentSize(AppMotion.spatialSpring())
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            // Giant sculptural 12-lobed Cookie backdrop peeking from trailing edge (FlClash CookieBackdrop)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 42.dp, y = (-26).dp)
                    .size(216.dp)
                    .graphicsLayer {
                        scaleX = 1f + 0.12f * morphProgress
                        scaleY = 1f + 0.12f * morphProgress
                        rotationZ = 30f * morphProgress
                        alpha = if (isLive) 0.72f else 0.55f
                    }
                    .clip(ExpressiveCookieShape(lobes = 12, morphProgress = 1f, amplitude = 0.065f))
                    .background(backdropColor)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                // Top Row: Status + Morphing Cookie Hero Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            Icon(
                                imageVector = Icons.Default.GraphicEq,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = t["Status"],
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StudioStatusPill(
                                label = pillLabel,
                                dotColor = pillDot,
                                containerColor = pillBg,
                                contentColor = pillFg
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            // Expressive scalloped language badge (FlClash US-badge motif)
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(ExpressiveCookieShape(lobes = 8, morphProgress = 1f, amplitude = 0.07f))
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = sourceCode.take(3),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = headline,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    TonalPill(
                                        text = engineLabel,
                                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = autoFadeText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.width(AppSpacing.sm))

                    // Signature 76dp Morphing Circle <-> 9-Lobed Cookie Start/Stop Hero Toggle
                    val ctaInteraction = remember { MutableInteractionSource() }
                    val ctaEnabled = isLive || readyToStart
                    val ctaCd = if (isLive) t["Stop"] else t["Start Captions"]
                    Box(
                        modifier = Modifier.size(84.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLive && !isPaused) {
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .scale(glowScale)
                                    .clip(ExpressiveCookieShape(lobes = 9, morphProgress = morphProgress, amplitude = 0.085f))
                                    .background(ctaContainer.copy(alpha = 0.24f))
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .elasticPress(ctaInteraction, pressedScale = 0.89f)
                                .graphicsLayer { rotationZ = 40f * morphProgress }
                                .clip(ExpressiveCookieShape(lobes = 9, morphProgress = morphProgress, amplitude = 0.085f))
                                .background(ctaContainer)
                                .semantics { contentDescription = ctaCd }
                                .clickable(
                                    enabled = ctaEnabled,
                                    interactionSource = ctaInteraction,
                                    indication = androidx.compose.material3.ripple(color = ctaContent),
                                    role = Role.Button,
                                    onClick = onToggleStartStop
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isLive) Icons.Default.Stop else Icons.Default.PlayArrow,
                                contentDescription = null,
                                tint = ctaContent,
                                modifier = Modifier
                                    .size(32.dp)
                                    .graphicsLayer { rotationZ = -40f * morphProgress }
                            )
                        }
                    }
                }

                // Bottom tabular metadata row (mirrors FlClash Run time | Organization)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    Column(modifier = Modifier.weight(0.42f)) {
                        Text(
                            text = t["Run time"],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = elapsedText,
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                    Column(modifier = Modifier.weight(0.58f)) {
                        Text(
                            text = t["Active pack"],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = packSummary,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Smoothly expanding live session quick controls (Pause + Lock + Telemetry)
                AnimatedVisibility(
                    visible = isLive,
                    enter = expandVertically(AppMotion.spatialSpring()) + fadeIn(AppMotion.effectsSpring()),
                    exit = shrinkVertically(AppMotion.snappySpatial()) + fadeOut(AppMotion.effectsSpring())
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            FilledTonalButton(
                                onClick = onTogglePause,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(AppSpacing.xs))
                                Text(if (isPaused) t["Resume"] else t["Pause"])
                            }
                            FilledTonalButton(
                                onClick = onToggleLock,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = if (overlayLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(AppSpacing.xs))
                                Text(if (overlayLocked) t["Unlock overlay"] else t["Lock overlay"])
                            }
                        }
                        if (telemetryText.isNotEmpty()) {
                            Text(
                                text = telemetryText,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * FlClash-inspired 2-column Live Signal & Engine Sparkline Bento Deck:
 * Two nested 20dp tiles inside a 28dp card with smooth Bézier area waveforms.
 */
@Composable
private fun LiveSignalBentoDeck(
    isLive: Boolean,
    audioSource: AudioSource,
    agcEnabled: Boolean,
    audioLevel: Float,
    audioSamples: List<Float>,
    engineLabel: String,
    isTinyAsr: Boolean,
    latencyMs: Long?,
    installedCount: Int,
    onToggleAudioSource: () -> Unit,
    onOpenEnginePicker: () -> Unit
) {
    val t = LocalUiStrings.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(1)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = t["Audio & Signal"],
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = t["Tap tiles to switch"],
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                // Tile 1: Audio Source + Live RMS Sparkline
                val audioInt = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .elasticPress(audioInt, 0.96f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = audioInt,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onToggleAudioSource
                        )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                start = AppSpacing.sm,
                                end = AppSpacing.sm,
                                top = AppSpacing.sm
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (audioSource == AudioSource.SYSTEM) Icons.AutoMirrored.Filled.VolumeUp else Icons.Default.Mic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = t["Audio Source"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (audioSource == AudioSource.SYSTEM) t["System Audio"] else t["Microphone"],
                                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isLive) {
                                    "RMS ${(audioLevel * 100).toInt()}%"
                                } else if (agcEnabled) {
                                    "16 kHz · AGC"
                                } else {
                                    "16 kHz PCM"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        SparklineAreaCanvas(
                            samples = audioSamples,
                            active = isLive,
                            lineColor = primaryColor,
                            phaseOffset = 0f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                    }
                }

                // Tile 2: Speech Engine + Latency / Pack Sparkline
                val engineInt = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .weight(1f)
                        .elasticPress(engineInt, 0.96f)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(
                            interactionSource = engineInt,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onOpenEnginePicker
                        )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                start = AppSpacing.sm,
                                end = AppSpacing.sm,
                                top = AppSpacing.sm
                            ),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isTinyAsr) Icons.Default.AutoAwesome else Icons.Default.GraphicEq,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = t["Speech Engine"],
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = engineLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (latencyMs != null && isLive) {
                                    "$latencyMs ms"
                                } else {
                                    t.format("%d installed", installedCount)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                        SparklineAreaCanvas(
                            samples = emptyList(),
                            active = isLive,
                            lineColor = tertiaryColor,
                            phaseOffset = 1.9f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatElapsedTime(totalSeconds: Long): String {
    val hrs = totalSeconds / 3600
    val mins = (totalSeconds % 3600) / 60
    val secs = totalSeconds % 60
    return String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
