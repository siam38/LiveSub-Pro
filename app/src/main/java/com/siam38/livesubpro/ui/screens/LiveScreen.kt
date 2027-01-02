package com.siam38.livesubpro.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudQueue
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.speech.RecognitionStatus
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.EngineChoiceCard
import com.siam38.livesubpro.ui.components.LanguagePickerDialog
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.SegmentedCardPosition
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioRow
import com.siam38.livesubpro.ui.components.StudioSegmentedBar
import com.siam38.livesubpro.ui.components.StudioStatusPill
import com.siam38.livesubpro.ui.components.StudioSwitchRow
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.WavyDownloadProgressBar
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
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
    val scrollState = rememberScrollState()

    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showEnginePicker by remember { mutableStateOf(false) }
    var showRestrictedHelp by remember { mutableStateOf(false) }

    val settings = uiState.settings
    val runtime = uiState.runtime
    val isLive = runtime.running
    val isPaused = runtime.paused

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

    Column(modifier = Modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["LiveSub Pro"],
            leading = {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(id = com.siam38.livesubpro.R.drawable.ic_brand_mark),
                    contentDescription = null,
                    modifier = Modifier.size(30.dp)
                )
            },
            actions = {
                StudioStatusPill(
                    label = pillLabel,
                    dotColor = pillDot,
                    containerColor = pillBg,
                    contentColor = pillFg
                )
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onOpenHistory) {
                    Icon(
                        imageVector = Icons.Default.History,
                        contentDescription = t["History"],
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Subtle update strip when a new non-skipped release is available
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

            // Borderline hardware caution (dismissible)
            val specs = uiState.deviceSpecs
            if (specs != null && specs.tier == CompatibilityTier.BORDERLINE && !settings.borderlineWarningDismissed) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = palette.cautionAmberContainer,
                    border = BorderStroke(1.dp, palette.cautionAmber.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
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

            // Actionable runtime error strip
            runtime.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = palette.liveRedContainer,
                    border = BorderStroke(1.dp, palette.liveRed.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = palette.liveRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Hero Studio Control Console
            StudioGroup {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val activeModeSummary = buildString {
                        if (settings.translationEnabled) {
                            append("$sourceLangName → $targetLangName")
                        } else {
                            append("$sourceLangName · ${t["Captions Only"]}")
                        }
                        append("  ·  ")
                        append(if (settings.audioSource == AudioSource.SYSTEM) t["System Audio"] else t["Microphone"])
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeModeSummary,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = if (settings.captionClearTimeoutSec > 0) {
                                t.format("Auto-fade %ds", settings.captionClearTimeoutSec)
                            } else {
                                t["Persistent"]
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Button(
                        onClick = { if (isLive) onStop() else onStart() },
                        enabled = isLive || readyToStart,
                        shape = RoundedCornerShape(13.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLive) palette.liveRed else MaterialTheme.colorScheme.primary,
                            contentColor = if (isLive) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = if (isLive) Icons.Default.Stop else Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isLive) t["Stop"] else t["Start Captions"],
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (isLive) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalButton(
                                onClick = { viewModel.togglePauseResume(context) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (isPaused) t["Resume"] else t["Pause"])
                            }
                            FilledTonalButton(
                                onClick = { viewModel.toggleOverlayLock() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (settings.overlayLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (settings.overlayLocked) t["Unlock overlay"] else t["Lock overlay"])
                            }
                        }

                        // Compact live telemetry strip (tabular numerals, only visible when active)
                        val metrics = buildList {
                            runtime.lastLatencyMs?.let { add("${it} ms") }
                            if (runtime.appCpuPct >= 0) add("CPU ${runtime.appCpuPct}%")
                            if (runtime.appRamMb > 0) add("RAM ${runtime.appRamMb} MB")
                        }.joinToString("  ·  ")
                        if (metrics.isNotEmpty()) {
                            Text(
                                text = metrics,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Prerequisites block (ONLY rendered when something is missing)
            if (!permissionsReady || missingModel) {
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
                                    .padding(horizontal = 16.dp, vertical = 13.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(palette.surfaceSubtle),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Download,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${t["Download model"]} · $sourceLangName",
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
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
                                        Text(
                                            text = t["Download"],
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (isDownloading) {
                                    Spacer(Modifier.height(10.dp))
                                    WavyDownloadProgressBar(progress = dlProgress)
                                }
                                dlError?.let { errText ->
                                    Spacer(Modifier.height(6.dp))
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

            // Mode & Languages Card
            Column {
                SectionLabel(t["Mode & Languages"])
                StudioSegmentedBar(
                    options = listOf(
                        true to t["Translate"],
                        false to t["Captions Only"]
                    ),
                    selected = settings.translationEnabled,
                    onSelect = { viewModel.updateTranslationEnabled(it) }
                )
                Spacer(Modifier.height(10.dp))
                StudioGroup {
                    if (settings.translationEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showSourcePicker = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = t["Source (spoken)"],
                                    style = MaterialTheme.typography.labelMedium,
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

                            IconButton(
                                onClick = { viewModel.swapLanguages() },
                                enabled = canSwap,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(palette.surfaceSubtle)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = t["Swap"],
                                    tint = if (canSwap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showTargetPicker = true }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                Text(
                                    text = t["Target (translation)"],
                                    style = MaterialTheme.typography.labelMedium,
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

                    if (!settings.sttBackend.isOnDevice) {
                        StudioDivider()
                        StudioSwitchRow(
                            title = t["Auto-detect source"],
                            subtitle = t["Let the recognizer detect the spoken language"],
                            checked = settings.autoDetectSource,
                            onCheckedChange = { viewModel.updateAutoDetect(it) }
                        )
                    }
                }
            }

            // Capture Source & Speech Engine
            Column {
                SectionLabel(t["Audio Source"])
                StudioSegmentedBar(
                    options = listOf(
                        AudioSource.SYSTEM to t["System Audio"],
                        AudioSource.MIC to t["Microphone"]
                    ),
                    selected = settings.audioSource,
                    onSelect = { viewModel.updateAudioSource(it) }
                )
                Spacer(Modifier.height(10.dp))
                StudioGroup {
                    val engineLabel = when (settings.sttBackend) {
                        SttBackend.LOCAL_TINYASR -> t["On-Device TinyASR"]
                        SttBackend.LOCAL_SHERPA -> t["On-Device Sherpa"]
                        SttBackend.ANDROID_BUILT_IN -> t["Android Built-in"]
                        SttBackend.REMOTE_WHISPER -> t["Remote Whisper"]
                    }
                    val engineSub = when (settings.sttBackend) {
                        SttBackend.LOCAL_TINYASR -> uiState.tinyAsrActivePack?.displayName
                            ?: t.format("No model installed for %s", sourceLangName)
                        SttBackend.LOCAL_SHERPA -> uiState.sherpaActiveModel?.displayName
                            ?: t.format("No model installed for %s", sourceLangName)
                        SttBackend.ANDROID_BUILT_IN -> t["Device microphone recognizer"]
                        SttBackend.REMOTE_WHISPER -> settings.sttBaseUrl
                    }
                    StudioRow(
                        title = t["Speech Engine"],
                        subtitle = engineSub,
                        icon = if (settings.sttBackend == SttBackend.LOCAL_TINYASR) Icons.Default.AutoAwesome else Icons.Default.GraphicEq,
                        trailingText = engineLabel,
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

            // Live Transcript Monitor (shown only when actively capturing or lines exist)
            if (isLive || runtime.transcriptLines.isNotEmpty()) {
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
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(t["Copy"], style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    StudioGroup {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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

            Spacer(Modifier.height(12.dp))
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
        EnginePickerSheet(
            selected = settings.sttBackend,
            audioSource = settings.audioSource,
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EnginePickerSheet(
    selected: SttBackend,
    audioSource: AudioSource,
    onSelect: (SttBackend) -> Unit,
    onOpenModels: () -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalUiStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.md)
                .padding(bottom = AppSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t["Speech Engine"],
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t["Both offline engines coexist — switch anytime without losing downloaded packs."],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.segmentedGap)) {
                EngineChoiceCard(
                    title = t["On-Device TinyASR"],
                    subtitle = t["Telegram's ultra-compact neural ASR with native punctuation and smart glossary biasing."],
                    icon = Icons.Default.AutoAwesome,
                    highlights = listOf(t["75+ languages"], t["~30–39 MB / pack"], t["System Audio & Mic"]),
                    recommendedBadge = t["Recommended"],
                    selected = selected == SttBackend.LOCAL_TINYASR,
                    position = SegmentedCardPosition.TOP,
                    onSelect = { onSelect(SttBackend.LOCAL_TINYASR) }
                )
                EngineChoiceCard(
                    title = t["On-Device Sherpa"],
                    subtitle = t["Fast streaming neural ASR · Works fully offline with System Audio & Mic"],
                    icon = Icons.Default.GraphicEq,
                    highlights = listOf(t["11 core languages"], t["~73–339 MB / pack"], t["Bilingual ZH+EN"]),
                    selected = selected == SttBackend.LOCAL_SHERPA,
                    position = SegmentedCardPosition.MIDDLE,
                    onSelect = { onSelect(SttBackend.LOCAL_SHERPA) }
                )
                EngineChoiceCard(
                    title = t["Android Built-in"],
                    subtitle = t["Uses Android's built-in speech recognizer (switches audio source to Microphone)"],
                    icon = Icons.Default.Mic,
                    highlights = listOf(t["Zero model download"], t["Microphone"]),
                    statusNote = if (audioSource == AudioSource.SYSTEM) t["Switches capture mode to Microphone"] else null,
                    selected = selected == SttBackend.ANDROID_BUILT_IN,
                    position = SegmentedCardPosition.MIDDLE,
                    onSelect = { onSelect(SttBackend.ANDROID_BUILT_IN) }
                )
                EngineChoiceCard(
                    title = t["Remote Whisper"],
                    subtitle = t["Streams captured audio to your own self-hosted Whisper HTTP endpoint"],
                    icon = Icons.Default.CloudQueue,
                    highlights = listOf(t["Self-hosted server"], t["System Audio & Mic"]),
                    selected = selected == SttBackend.REMOTE_WHISPER,
                    position = SegmentedCardPosition.BOTTOM,
                    onSelect = { onSelect(SttBackend.REMOTE_WHISPER) }
                )
            }

            FilledTonalButton(
                onClick = onOpenModels,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(AppSpacing.xs))
                Text(t["Manage Speech Models"], style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
