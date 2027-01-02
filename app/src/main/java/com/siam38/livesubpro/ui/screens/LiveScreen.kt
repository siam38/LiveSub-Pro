package com.siam38.livesubpro.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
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
import com.siam38.livesubpro.ui.components.CinemaEqualizerCanvas
import com.siam38.livesubpro.ui.components.LanguagePickerDialog
import com.siam38.livesubpro.ui.components.LanguageRouteCard
import com.siam38.livesubpro.ui.components.LocalBottomDockPadding
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.SharedEnginePickerSheet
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
    var showConfirmSherpaRevert by remember { mutableStateOf(false) }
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

    // Live audio RMS level collected strictly on this visible screen
    val liveAudioLevel by viewModel.container.runtimeStore.audioLevel.collectAsStateWithLifecycle()

    // Live session elapsed timer (1s cadence while active)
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
        isLive -> Quad("${t["Live"]} · ${formatElapsedTime(elapsedSec)}", palette.liveRed, palette.liveRedContainer, palette.liveRed)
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

    val latestLiveLine = remember(runtime.transcriptLines, runtime.translatedText, runtime.previewTranslatedText) {
        val last = runtime.transcriptLines.lastOrNull()
        last?.translatedText?.ifBlank { if (!last.isFinal) runtime.previewTranslatedText else last.originalText }
            ?.takeIf { it.isNotBlank() }
            ?: runtime.translatedText.takeIf { it.isNotBlank() }
    }

    val heroStageBlock: @Composable () -> Unit = {
        CinemaBroadcastStageCard(
            isLive = isLive,
            isPaused = isPaused,
            readyToStart = readyToStart,
            audioLevel = liveAudioLevel,
            pillLabel = pillLabel,
            pillDot = pillDot,
            pillBg = pillBg,
            pillFg = pillFg,
            routeHeadline = if (settings.translationEnabled) "$sourceLangName → $targetLangName" else sourceLangName,
            activePackName = activePackDisplay,
            engineLabel = engineShortLabel,
            isTinyAsr = settings.sttBackend == SttBackend.LOCAL_TINYASR,
            liveCaptionPreview = latestLiveLine,
            overlayLocked = settings.overlayLocked,
            latencyMs = runtime.lastLatencyMs,
            cpuPct = runtime.appCpuPct,
            ramMb = runtime.appRamMb,
            onOpenEnginePicker = { showEnginePicker = true },
            onToggleStartStop = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                if (isLive) onStop() else onStart()
            },
            onTogglePause = { viewModel.togglePauseResume(context) },
            onToggleLock = { viewModel.toggleOverlayLock() }
        )
    }

    val modeAndLanguageBlock: @Composable () -> Unit = {
        StudioGroup(modifier = Modifier.staggeredEntrance(1)) {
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
                        tint = MaterialTheme.colorScheme.primary,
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

                LanguageRouteCard(
                    sourceName = sourceLangName,
                    targetName = targetLangName,
                    translationEnabled = settings.translationEnabled,
                    canSwap = canSwap,
                    swapRotation = swapRotation,
                    onSelectSource = { showSourcePicker = true },
                    onSelectTarget = { showTargetPicker = true },
                    onSwap = {
                        swapRotationTarget += 180f
                        viewModel.swapLanguages()
                    }
                )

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

    val audioSourceBlock: @Composable () -> Unit = {
        StudioGroup(modifier = Modifier.staggeredEntrance(2)) {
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
                            imageVector = if (settings.audioSource == AudioSource.SYSTEM) {
                                Icons.AutoMirrored.Filled.VolumeUp
                            } else {
                                Icons.Default.Mic
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = t["Audio Source"],
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (settings.captionClearTimeoutSec > 0) {
                            t.format("Auto-fade %ds", settings.captionClearTimeoutSec)
                        } else {
                            t["Persistent"]
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                StudioSegmentedBar(
                    options = listOf(
                        AudioSource.SYSTEM to t["System Audio"],
                        AudioSource.MIC to t["Microphone"]
                    ),
                    selected = settings.audioSource,
                    onSelect = { viewModel.updateAudioSource(it) }
                )
            }
        }
    }

    val prerequisitesAndAlertsBlock: @Composable () -> Unit = {
        val showTinyAsrUpgradeCard = settings.tinyAsrUpgradeNoticeActive &&
            settings.sttBackend == SttBackend.LOCAL_TINYASR &&
            neededTinyPack != null

        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
            AnimatedVisibility(
                visible = showTinyAsrUpgradeCard,
                enter = expandVertically(AppMotion.spatialSpring()) + fadeIn(AppMotion.effectsSpring()),
                exit = shrinkVertically(AppMotion.snappySpatial()) + fadeOut(AppMotion.effectsSpring())
            ) {
                neededTinyPack?.let { pack ->
                    TinyAsrUpgradeCard(
                        packDisplayName = pack.displayName,
                        downloadSizeMb = pack.downloadSizeMb,
                        installed = uiState.tinyAsrActivePack != null,
                        downloading = neededTinyState?.downloading == true,
                        progress = neededTinyState?.progress ?: 0f,
                        error = neededTinyState?.error,
                        onDownload = { viewModel.downloadTinyAsrPack(pack) },
                        onCancelDownload = { viewModel.cancelTinyAsrDownload(pack) },
                        onUseSherpaAnyway = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            showConfirmSherpaRevert = true
                        },
                        onDismiss = { viewModel.dismissTinyAsrUpgradeNotice() }
                    )
                }
            }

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

            val hasNeededPack = when (settings.sttBackend) {
                SttBackend.LOCAL_TINYASR -> neededTinyPack != null
                SttBackend.LOCAL_SHERPA -> neededSherpaModel != null
                else -> false
            }
            val showMissingModelRow = missingModel && hasNeededPack && !showTinyAsrUpgradeCard

            AnimatedVisibility(
                visible = !permissionsReady || showMissingModelRow,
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
                        if (showMissingModelRow) {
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
                        prerequisitesAndAlertsBlock()
                        heroStageBlock()
                        Spacer(Modifier.height(bottomDockPadding))
                    }
                    Column(
                        modifier = Modifier
                            .weight(0.95f)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        modeAndLanguageBlock()
                        audioSourceBlock()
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
                    heroStageBlock()
                    modeAndLanguageBlock()
                    audioSourceBlock()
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

    if (showConfirmSherpaRevert) {
        AlertDialog(
            onDismissRequest = { showConfirmSherpaRevert = false },
            icon = {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = t["Switch back to Sherpa-ONNX?"],
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    Text(
                        text = t["TinyASR v11 is recommended — it is faster, lighter on memory, and supports 75+ offline languages with built-in punctuation."],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t["Switching back will cancel any active TinyASR download and keep your previous Sherpa-ONNX engine. You can change engines anytime in Models."],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { showConfirmSherpaRevert = false },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(t["Keep TinyASR (Recommended)"])
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        showConfirmSherpaRevert = false
                        viewModel.revertUpgradeToSherpa()
                    }
                ) {
                    Text(t["Use Sherpa anyway"])
                }
            }
        )
    }
}

/**
 * LiveSub Pro's signature Cinema Broadcast Stage hero card:
 * - Subtle ambient studio spotlight rim + vertical 15-bar live Audio Equalizer ribbon
 * - Full-width untruncated language route & active model pack readout
 * - Morphing full-width pill CTA (CircleShape -> RoundedCornerShape(18.dp) while capturing)
 * - Clean single-line Pause / Lock secondary actions + tabular telemetry chips
 */
@Composable
private fun CinemaBroadcastStageCard(
    isLive: Boolean,
    isPaused: Boolean,
    readyToStart: Boolean,
    audioLevel: Float,
    pillLabel: String,
    pillDot: Color,
    pillBg: Color,
    pillFg: Color,
    routeHeadline: String,
    activePackName: String,
    engineLabel: String,
    isTinyAsr: Boolean,
    liveCaptionPreview: String?,
    overlayLocked: Boolean,
    latencyMs: Long?,
    cpuPct: Int,
    ramMb: Long,
    onOpenEnginePicker: () -> Unit,
    onToggleStartStop: () -> Unit,
    onTogglePause: () -> Unit,
    onToggleLock: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current

    val ctaCorner by animateDpAsState(
        targetValue = if (isLive) 18.dp else 28.dp,
        animationSpec = AppMotion.spatialSpring(),
        label = "ctaCornerMorph"
    )
    val ctaBg by animateColorAsState(
        targetValue = when {
            isLive -> palette.liveRed
            readyToStart -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "ctaBg"
    )
    val ctaFg by animateColorAsState(
        targetValue = when {
            isLive -> Color.White
            readyToStart -> MaterialTheme.colorScheme.onPrimary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = AppMotion.effectsSpring(),
        label = "ctaFg"
    )

    val spotlightGlow = Brush.verticalGradient(
        colors = listOf(
            if (isLive) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
            },
            Color.Transparent
        )
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = if (isLive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .staggeredEntrance(0)
            .animateContentSize(AppMotion.spatialSpring())
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(spotlightGlow)
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            // Top bar: Live status pill (includes elapsed timer while live) + Engine shortcut chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioStatusPill(
                    label = pillLabel,
                    dotColor = pillDot,
                    containerColor = pillBg,
                    contentColor = pillFg
                )

                val engInt = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .elasticPress(engInt, 0.94f)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = engInt,
                            indication = androidx.compose.material3.ripple(),
                            role = Role.Button,
                            onClick = onOpenEnginePicker
                        )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isTinyAsr) Icons.Default.AutoAwesome else Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = engineLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
            }

            // Signature LiveSub Cinema Equalizer & Route Viewport (full-width, zero truncation!)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    CinemaEqualizerCanvas(
                        audioLevel = audioLevel,
                        active = isLive && !isPaused,
                        barColor = MaterialTheme.colorScheme.primary,
                        idleColor = MaterialTheme.colorScheme.outline,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    )

                    Text(
                        text = routeHeadline,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isLive && !liveCaptionPreview.isNullOrBlank()) {
                        Text(
                            text = liveCaptionPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = activePackName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Morphing Full-Width Start / Stop Captions CTA
            val ctaInt = remember { MutableInteractionSource() }
            Button(
                onClick = onToggleStartStop,
                enabled = isLive || readyToStart,
                interactionSource = ctaInt,
                shape = RoundedCornerShape(ctaCorner),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ctaBg,
                    contentColor = ctaFg,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                contentPadding = PaddingValues(vertical = 15.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 54.dp)
                    .elasticPress(ctaInt, 0.96f)
            ) {
                Icon(
                    imageVector = if (isLive) Icons.Default.Stop else Icons.Default.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(AppSpacing.xs))
                Text(
                    text = if (isLive) t["Stop"] else t["Start Captions"],
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }

            // Clean single-line Pause / Lock secondary actions + tabular telemetry pills when Live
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
                        val pauseInt = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = onTogglePause,
                            interactionSource = pauseInt,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = AppSpacing.sm, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .elasticPress(pauseInt, 0.95f)
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (isPaused) t["Resume"] else t["Pause"],
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val lockInt = remember { MutableInteractionSource() }
                        FilledTonalButton(
                            onClick = onToggleLock,
                            interactionSource = lockInt,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = AppSpacing.sm, vertical = 0.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .elasticPress(lockInt, 0.95f)
                        ) {
                            Icon(
                                imageVector = if (overlayLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (overlayLocked) t["Unlock"] else t["Lock"],
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val pills = buildList {
                        latencyMs?.let { add("$it ms") }
                        if (cpuPct >= 0) add("CPU $cpuPct%")
                        if (ramMb > 0) add("RAM $ramMb MB")
                    }
                    if (pills.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pills.forEach { metric ->
                                TonalPill(
                                    text = metric,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TinyAsrUpgradeCard(
    packDisplayName: String,
    downloadSizeMb: Int,
    installed: Boolean,
    downloading: Boolean,
    progress: Float,
    error: String?,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onUseSherpaAnyway: () -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val pct = (progress * 100f).toInt().coerceIn(0, 100)

    val borderColor = if (installed) palette.readyGreen.copy(alpha = 0.55f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    val iconBg = if (installed) palette.readyGreenContainer else MaterialTheme.colorScheme.primaryContainer
    val iconTint = if (installed) palette.readyGreen else MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when {
                            installed -> t["TinyASR v11 is ready"]
                            downloading -> t.format("Upgrading to TinyASR · %d%%", pct)
                            else -> t["Upgraded to TinyASR v11"]
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            installed -> t.format("%s is installed and active.", packDisplayName)
                            downloading -> t.format("Downloading %s (~%d MB)…", packDisplayName, downloadSizeMb)
                            else -> t.format("%s (~%d MB) · Faster offline captions for 75+ languages.", packDisplayName, downloadSizeMb)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                TonalPill(
                    text = when {
                        installed -> t["Ready"]
                        downloading -> "$pct%"
                        else -> t["New"]
                    },
                    containerColor = if (installed) palette.readyGreenContainer else MaterialTheme.colorScheme.primaryContainer,
                    contentColor = if (installed) palette.readyGreen else MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            if (downloading) {
                WavyDownloadProgressBar(progress = progress)
            }

            error?.takeIf { it.isNotBlank() }?.let { errText ->
                Text(
                    text = errText,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.liveRed
                )
            }

            Text(
                text = t["Your previous Sherpa models are untouched — you can switch back anytime."],
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    installed -> {
                        Button(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(
                                text = t["Got it"],
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onUseSherpaAnyway,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(
                                text = t["Use Sherpa anyway"],
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    downloading -> {
                        FilledTonalButton(
                            onClick = onUseSherpaAnyway,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(
                                text = t["Use Sherpa anyway"],
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(
                                text = t["Cancel"],
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    else -> {
                        Button(
                            onClick = onDownload,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(
                                text = if (error != null) t["Retry"] else t["Download"],
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = onUseSherpaAnyway,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1.2f)
                                .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(
                                text = t["Use Sherpa anyway"],
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
