package com.siam38.livesubpro.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.settings.TranslationBackend
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.translation.MlKitLanguages
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.ConnectedToggleGroup
import com.siam38.livesubpro.ui.components.LocalBottomDockPadding
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.SharedEnginePickerSheet
import com.siam38.livesubpro.ui.components.StudioChoiceRow
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioRow
import com.siam38.livesubpro.ui.components.StudioSegmentedBar
import com.siam38.livesubpro.ui.components.StudioSwitchRow
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.TonalPill
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.components.staggeredEntrance
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette

/**
 * Dedicated Models tab (`Live · Models · Overlay · Settings`):
 * Central hub for on-device speech packs, Speech & Audio tuning, and Translation Engine.
 */
@Composable
fun ModelsHubScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenModelCatalog: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()
    val bottomDockPadding = LocalBottomDockPadding.current
    val settings = uiState.settings

    var showEnginePicker by remember { mutableStateOf(false) }
    var sttUrlDraft by remember { mutableStateOf(settings.sttBaseUrl) }
    var translateUrlDraft by remember { mutableStateOf(settings.serverBaseUrl) }
    var apiKeyDraft by remember { mutableStateOf(settings.libreTranslateApiKey) }

    LaunchedEffect(settings.sttBaseUrl) { sttUrlDraft = settings.sttBaseUrl }
    LaunchedEffect(settings.serverBaseUrl) { translateUrlDraft = settings.serverBaseUrl }
    LaunchedEffect(settings.libreTranslateApiKey) { apiKeyDraft = settings.libreTranslateApiKey }

    val sourceLangName = remember(settings.sourceLanguageCode, uiState.availableSourceLanguages) {
        uiState.availableSourceLanguages
            .firstOrNull { it.code.equals(settings.sourceLanguageCode, ignoreCase = true) }?.name
            ?: TinyAsrModelCatalog.displayNameForCode(settings.sourceLanguageCode)
    }

    val engineLabel = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> t["TinyASR"]
        SttBackend.LOCAL_SHERPA -> t["On-Device Sherpa"]
        SttBackend.ANDROID_BUILT_IN -> t["Android Built-in"]
        SttBackend.REMOTE_WHISPER -> t["Remote Whisper"]
    }
    val engineSubtitle = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> uiState.tinyAsrActivePack?.displayName
            ?: t.format("75+ offline languages · %s pack not installed yet", sourceLangName)
        SttBackend.LOCAL_SHERPA -> uiState.sherpaActiveModel?.displayName
            ?: t.format("11 offline languages · %s model not installed yet", sourceLangName)
        SttBackend.ANDROID_BUILT_IN -> t["Uses Android's built-in microphone recognizer"]
        SttBackend.REMOTE_WHISPER -> settings.sttBaseUrl
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["Models"],
            subtitle = t["Speech packs, audio tuning & translation engine"]
        )

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                // 1. Active Speech Models & Pack Manager Hero
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(0)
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
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (settings.sttBackend == SttBackend.LOCAL_TINYASR) {
                                            Icons.Default.AutoAwesome
                                        } else {
                                            Icons.Default.GraphicEq
                                        },
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = engineLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = t.format(
                                            "%d installed · %s stored offline",
                                            uiState.installedModelCount,
                                            formatByteSize(uiState.installedModelsBytes)
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (settings.sttBackend.isOnDevice) {
                                val ready = uiState.hasActiveOnDeviceModel
                                TonalPill(
                                    text = if (ready) t["Ready"] else t["Needs pack"],
                                    containerColor = if (ready) palette.readyGreenContainer else palette.cautionAmberContainer,
                                    contentColor = if (ready) palette.readyGreen else palette.cautionAmber
                                )
                            }
                        }

                        Text(
                            text = engineSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            Button(
                                onClick = onOpenModelCatalog,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(1.25f)
                                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = t["Speech Models"],
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            FilledTonalButton(
                                onClick = { showEnginePicker = true },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .weight(0.95f)
                                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = t["Engine"],
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // 2. Speech & Audio Tuning (moved here from Settings)
                Column(modifier = Modifier.staggeredEntrance(1)) {
                    SectionLabel(t["Speech & Audio"])
                    StudioGroup {
                        StudioRow(
                            title = t["Speech Engine"],
                            subtitle = engineSubtitle,
                            icon = if (settings.sttBackend == SttBackend.LOCAL_TINYASR) Icons.Default.AutoAwesome else Icons.Default.GraphicEq,
                            trailingText = engineLabel,
                            onClick = { showEnginePicker = true }
                        )

                        if (settings.sttBackend == SttBackend.LOCAL_TINYASR) {
                            StudioDivider()
                            StudioSwitchRow(
                                title = t["Battery & heat saver (Low-CPU)"],
                                subtitle = t["Recommended for long movies and streams — keeps phone cool while captions stay smooth"],
                                checked = settings.tinyAsrLowCpu,
                                onCheckedChange = { viewModel.updateTinyAsrLowCpu(it) }
                            )
                            StudioDivider()
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                            ) {
                                Text(
                                    text = t["Caption accuracy"],
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ConnectedToggleGroup(
                                    options = listOf(
                                        Triple(1, t["Fast"], "Beam 1"),
                                        Triple(2, t["Balanced"], "Beam 2"),
                                        Triple(4, t["Best"], "Beam 4")
                                    ),
                                    selected = settings.tinyAsrBeamWidth.let { if (it == 1 || it == 2 || it == 4) it else 2 },
                                    onSelect = { viewModel.updateTinyAsrBeamWidth(it) }
                                )
                                Text(
                                    text = t["Balanced fits most phones. Choose Best for tricky accents or noisy dialogue; Fast uses the least battery."],
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else if (settings.sttBackend == SttBackend.LOCAL_SHERPA) {
                            StudioDivider()
                            StudioChoiceRow(
                                title = t["Endpoint sensitivity"],
                                options = listOf(
                                    "fast" to "${t["Fast"]} (0.35s)",
                                    "balanced" to "${t["Balanced"]} (0.50s)",
                                    "accurate" to "${t["Accurate"]} (0.85s)",
                                    "relaxed" to "${t["Relaxed"]} (1.0s)",
                                    "patient" to "${t["Patient"]} (1.25s)"
                                ),
                                selected = settings.endpointSensitivity,
                                onSelect = { viewModel.updateEndpointSensitivity(it) }
                            )
                            Text(
                                text = t["Controls how quickly a pause finalizes a subtitle cue. Default is 0.85s; lower values suit rapid dialogue, higher values preserve longer pauses."],
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(
                                    start = AppSpacing.md,
                                    end = AppSpacing.md,
                                    bottom = AppSpacing.sm
                                )
                            )
                        }

                        StudioDivider()
                        StudioSwitchRow(
                            title = t["Adaptive gain (AGC)"],
                            subtitle = t["Automatically boosts quiet system audio without amplifying silence"],
                            checked = settings.enableAudioAgc,
                            onCheckedChange = { viewModel.updateEnableAudioAgc(it) }
                        )
                        StudioDivider()
                        StudioSwitchRow(
                            title = t["DC offset filter"],
                            subtitle = t["Removes low-frequency hum before neural speech recognition"],
                            checked = settings.enableDcFilter,
                            onCheckedChange = { viewModel.updateEnableDcFilter(it) }
                        )

                        if (settings.sttBackend == SttBackend.REMOTE_WHISPER) {
                            StudioDivider()
                            Column(
                                modifier = Modifier.padding(AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                            ) {
                                OutlinedTextField(
                                    value = sttUrlDraft,
                                    onValueChange = { sttUrlDraft = it },
                                    label = { Text(t["Whisper ASR URL"]) },
                                    placeholder = { Text("https://whisper.example.com/asr?output=json") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text(
                                    text = t["Use HTTPS for remote hosts, or http://localhost:9000 via adb reverse."],
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        viewModel.updateSttUrl(sttUrlDraft)
                                        Toast.makeText(context, t["Whisper endpoint saved"], Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text(t["Save"])
                                }
                            }
                        }
                    }
                }

                // 3. Translation Engine (moved here from Settings)
                Column(modifier = Modifier.staggeredEntrance(2)) {
                    SectionLabel(t["Translation Engine"])
                    StudioGroup {
                        Column(
                            modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            StudioSegmentedBar(
                                options = listOf(
                                    TranslationBackend.ML_KIT to t["On-device (ML Kit)"],
                                    TranslationBackend.LIBRE_TRANSLATE to t["LibreTranslate"]
                                ),
                                selected = settings.translationBackend,
                                onSelect = { viewModel.updateTranslationBackend(it) }
                            )
                            Text(
                                text = if (settings.translationBackend == TranslationBackend.ML_KIT) {
                                    t.format(
                                        "Fully offline via Google ML Kit (%d languages). Models download once per language pair (~30 MB).",
                                        MlKitLanguages.LIST.size
                                    )
                                } else {
                                    t["Connect to your own LibreTranslate server over HTTPS or localhost."]
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (settings.translationBackend == TranslationBackend.LIBRE_TRANSLATE) {
                            StudioDivider()
                            Column(
                                modifier = Modifier.padding(AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                            ) {
                                OutlinedTextField(
                                    value = translateUrlDraft,
                                    onValueChange = { translateUrlDraft = it },
                                    label = { Text(t["LibreTranslate URL"]) },
                                    placeholder = { Text("https://translate.example.com") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                OutlinedTextField(
                                    value = apiKeyDraft,
                                    onValueChange = { apiKeyDraft = it },
                                    label = { Text(t["API key (optional)"]) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                                    Button(
                                        onClick = {
                                            viewModel.updateBaseUrl(translateUrlDraft)
                                            viewModel.updateLibreApiKey(apiKeyDraft)
                                            viewModel.refreshLibreCatalog()
                                            Toast.makeText(context, t["Translation server saved"], Toast.LENGTH_SHORT).show()
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text(t["Save"])
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.refreshLibreCatalog() },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(t["Refresh"])
                                    }
                                }
                                if (uiState.libreLoading) {
                                    Text(t["Fetching /languages…"], style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                } else if (!uiState.libreError.isNullOrBlank()) {
                                    Text(uiState.libreError, style = MaterialTheme.typography.bodySmall, color = palette.liveRed)
                                } else if (uiState.libreLanguages.isNotEmpty()) {
                                    Text(
                                        t.format("%d languages loaded from server", uiState.libreLanguages.size),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.readyGreen
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(bottomDockPadding))
            }
        }
    }

    if (showEnginePicker) {
        val tinySummary = uiState.tinyAsrNeededPack?.let {
            if (uiState.tinyAsrActivePack != null) {
                t.format("%s pack installed", sourceLangName)
            } else {
                t.format("%s pack ready to download · ~%d MB", sourceLangName, it.downloadSizeMb)
            }
        }
        val sherpaSummary = uiState.sherpaNeededModel?.let {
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
                onOpenModelCatalog()
            },
            onDismiss = { showEnginePicker = false }
        )
    }
}
