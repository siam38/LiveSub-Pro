package com.siam38.livesubpro.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.BuildConfig
import com.siam38.livesubpro.data.feedback.DiagnosticsHelper
import com.siam38.livesubpro.data.feedback.GithubClient
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.settings.TranslationBackend
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.translation.MlKitLanguages
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.ConnectedToggleGroup
import com.siam38.livesubpro.ui.components.ExpressiveCookieShape
import com.siam38.livesubpro.ui.components.LanguagePickerDialog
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
import com.siam38.livesubpro.ui.components.elasticPress
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.l10n.BuiltInUiTranslations
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository.UiLocalizationStage
import com.siam38.livesubpro.ui.theme.AppAccentTheme
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenModels: () -> Unit,
    onOpenUpdater: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    val bottomDockPadding = LocalBottomDockPadding.current
    val settings = uiState.settings

    var showEnginePicker by remember { mutableStateOf(false) }
    var showUiLangPicker by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }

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

    val isSystemUiLang = uiState.uiLanguageCode.equals(UiLocalizationRepository.SYSTEM_LANGUAGE_CODE, ignoreCase = true)
    val resolvedUiLangName = remember(uiState.resolvedUiLanguageCode) {
        BuiltInUiTranslations.displayNameFor(uiState.resolvedUiLanguageCode)
    }
    val uiLangTrailing = if (isSystemUiLang) t["System default"] else resolvedUiLangName
    val uiLangSubtitle = when {
        isSystemUiLang -> t.format("Following device language (%s)", resolvedUiLangName)
        uiState.resolvedUiLanguageCode.equals("en", ignoreCase = true) -> t["English"]
        uiState.uiLanguageIsBuiltIn -> t["Built-in native translation"]
        else -> t["Machine-translated interface"]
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
            title = t["Settings"],
            subtitle = t["Speech recognition, audio tuning, translation & appearance"]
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
            // 1. Speech & Audio — Placed FIRST so users immediately see & understand ASR engine & audio controls
            Column {
                SectionLabel(t["Speech & Audio"])
                StudioGroup {
                    StudioRow(
                        title = t["Speech Engine"],
                        subtitle = engineSubtitle,
                        icon = if (settings.sttBackend == SttBackend.LOCAL_TINYASR) Icons.Default.AutoAwesome else Icons.Default.GraphicEq,
                        trailingText = engineLabel,
                        onClick = { showEnginePicker = true }
                    )
                    if (settings.sttBackend.isOnDevice) {
                        StudioDivider(indentStart = true)
                        StudioRow(
                            title = t["Speech Models"],
                            subtitle = t.format(
                                "%d installed · %s stored offline",
                                uiState.installedModelCount,
                                formatByteSize(uiState.installedModelsBytes)
                            ),
                            icon = Icons.Default.Download,
                            onClick = onOpenModels
                        )
                    }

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
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = t["Caption accuracy"],
                                style = MaterialTheme.typography.bodyLarge,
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
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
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
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(t["Save"])
                            }
                        }
                    }
                }
            }

            // 2. Translation Engine — Paired right after Speech Recognition
            Column {
                SectionLabel(t["Translation Engine"])
                StudioGroup {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        StudioSegmentedBar(
                            options = listOf(
                                TranslationBackend.ML_KIT to t["On-device (ML Kit)"],
                                TranslationBackend.LIBRE_TRANSLATE to t["LibreTranslate"]
                            ),
                            selected = settings.translationBackend,
                            onSelect = { viewModel.updateTranslationBackend(it) }
                        )
                        Spacer(Modifier.height(8.dp))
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
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.updateBaseUrl(translateUrlDraft)
                                        viewModel.updateLibreApiKey(apiKeyDraft)
                                        viewModel.refreshLibreCatalog()
                                        Toast.makeText(context, t["Translation server saved"], Toast.LENGTH_SHORT).show()
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(t["Save"])
                                }
                                OutlinedButton(
                                    onClick = { viewModel.refreshLibreCatalog() },
                                    shape = RoundedCornerShape(10.dp)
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

            // 3. Appearance & Interface Language
            Column {
                SectionLabel(t["Appearance"])
                StudioGroup {
                    Column(
                        modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        Text(
                            text = t["App theme"],
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        StudioSegmentedBar(
                            options = listOf(
                                "system" to t["System"],
                                "light" to t["Light"],
                                "dark" to t["Dark"]
                            ),
                            selected = settings.appThemeMode,
                            onSelect = { viewModel.updateAppThemeMode(it) }
                        )
                    }
                    StudioDivider()
                    // FlClash-inspired Accent Color Palette Swatches (incl. Warm Amber & Material You)
                    Column(
                        modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        Text(
                            text = t["Accent color"],
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val availableAccents = remember {
                            AppAccentTheme.entries.filter {
                                it != AppAccentTheme.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                            }
                        }
                        val activeAccent = AppAccentTheme.fromId(settings.appAccentTheme)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            availableAccents.forEach { preset ->
                                val selected = preset == activeAccent
                                val interaction = remember { MutableInteractionSource() }
                                val swatchColor = if (palette.isDark) preset.swatchDark else preset.swatchLight
                                val tileBg by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme.secondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainer
                                    },
                                    animationSpec = AppMotion.effectsSpring(),
                                    label = "accentTileBg"
                                )
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = tileBg,
                                    border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .elasticPress(interaction, 0.94f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable(
                                            interactionSource = interaction,
                                            indication = androidx.compose.material3.ripple(),
                                            role = Role.RadioButton
                                        ) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            viewModel.updateAppAccentTheme(preset.id)
                                        }
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(ExpressiveCookieShape(lobes = 8, morphProgress = if (selected) 1f else 0f, amplitude = 0.08f))
                                                .background(swatchColor),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = if (palette.isDark) Color(0xFF0A0D13) else Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = t[preset.label],
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (settings.appThemeMode != "light") {
                        StudioDivider()
                        StudioSwitchRow(
                            title = t["Pure black (AMOLED)"],
                            subtitle = t["Deep true-black dark canvas for OLED screens"],
                            checked = settings.amoledDark,
                            onCheckedChange = { viewModel.updateAmoledDark(it) }
                        )
                    }
                    StudioDivider()
                    StudioRow(
                        title = t["Interface language"],
                        subtitle = uiLangSubtitle,
                        icon = Icons.Default.Translate,
                        trailingText = uiLangTrailing,
                        onClick = { showUiLangPicker = true }
                    )
                    if (uiState.uiLocalizationBusy) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            val stageLabel = when (uiState.uiLocalizationStage) {
                                UiLocalizationStage.DOWNLOADING -> t["Downloading translation model…"]
                                UiLocalizationStage.TRANSLATING -> if (uiState.uiLocalizationTotal > 0) {
                                    t.format("Translating the interface… (%d/%d)", uiState.uiLocalizationTranslated, uiState.uiLocalizationTotal)
                                } else t["Translating the interface…"]
                            }
                            Text(stageLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            if (uiState.uiLocalizationStage == UiLocalizationStage.TRANSLATING && uiState.uiLocalizationTotal > 0) {
                                LinearProgressIndicator(
                                    progress = { (uiState.uiLocalizationTranslated.toFloat() / uiState.uiLocalizationTotal).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                            }
                        }
                    } else if (!uiState.uiLocalizationError.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.uiLocalizationError,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.liveRed,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { viewModel.updateUiLanguage(uiState.uiLanguageCode) }) {
                                Text(t["Retry"])
                            }
                        }
                    }
                }
            }

            // History & Privacy
            Column {
                SectionLabel(t["History & Privacy"])
                StudioGroup {
                    StudioSwitchRow(
                        title = t["Save transcript history"],
                        subtitle = t["Store finalized captions locally on this device only"],
                        checked = settings.saveHistory,
                        onCheckedChange = { viewModel.updateSaveHistory(it) }
                    )
                    if (settings.saveHistory) {
                        StudioDivider()
                        StudioChoiceRow(
                            title = t["History limit"],
                            options = listOf(100 to "100", 500 to "500", 2000 to "2,000"),
                            selected = settings.historyMaxEntries,
                            onSelect = { viewModel.updateHistoryMaxEntries(it) }
                        )
                    }
                    StudioDivider()
                    StudioRow(
                        title = t["Clear all history"],
                        subtitle = t["Permanently remove saved transcripts from device storage"],
                        icon = Icons.Default.DeleteSweep,
                        iconTint = palette.liveRed,
                        showChevron = false,
                        onClick = { showClearHistoryConfirm = true }
                    )
                }
            }

            // Support, Diagnostics & About
            Column {
                SectionLabel(t["Help & About"])
                StudioGroup {
                    StudioRow(
                        title = t["Setup Guide"],
                        subtitle = t["Quick walkthrough for system audio, models, and overlay controls"],
                        icon = Icons.AutoMirrored.Filled.HelpOutline,
                        onClick = onOpenTutorial
                    )
                    StudioDivider(indentStart = true)
                    StudioRow(
                        title = t["Device & Diagnostics"],
                        subtitle = uiState.deviceSpecs?.let {
                            "${it.tier.label} · ${String.format(Locale.US, "%.1f GB RAM", it.totalRamMb / 1024.0)}"
                        } ?: t["Inspect hardware compatibility & copy diagnostic report"],
                        icon = Icons.Default.Memory,
                        onClick = { showDiagnosticsDialog = true }
                    )
                    StudioDivider(indentStart = true)
                    StudioRow(
                        title = t["Report an Issue"],
                        subtitle = t.format(
                            "Open GitHub Issues (%s)",
                            "${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}"
                        ),
                        icon = Icons.Default.BugReport,
                        onClick = { viewModel.safeOpenUrl(context, GithubClient.issuesNewBaseUrl) }
                    )
                    StudioDivider(indentStart = true)
                    StudioRow(
                        title = t["About LiveSub Pro"],
                        subtitle = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · ${BuildConfig.APPLICATION_ID}",
                        icon = Icons.Default.Info,
                        showChevron = false
                    )
                }
            }

            // Software Updates (dedicated modern updater section at bottom of Settings)
            if (BuildConfig.GITHUB_SELF_UPDATE_ENABLED) {
                Column {
                    SectionLabel(t["Software Update"])
                    StudioGroup {
                        val update = uiState.availableUpdate
                        val checkState = uiState.updateCheckState
                        val statusSub = when {
                            checkState.isChecking -> t["Checking GitHub releases…"]
                            update != null -> t.format("%s is ready to download", update.releaseName)
                            checkState.error != null -> t.format("Check failed: %s", checkState.error)
                            checkState.upToDate -> "${t["Up to date"]} · v${BuildConfig.VERSION_NAME}"
                            else -> t.format("Installed: v%s", BuildConfig.VERSION_NAME)
                        }
                        StudioRow(
                            title = t["Software Update"],
                            subtitle = statusSub,
                            icon = Icons.Default.SystemUpdate,
                            iconTint = if (update != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            badgeText = if (update != null) update.tagName else null,
                            badgeColor = MaterialTheme.colorScheme.primary,
                            trailingText = if (update == null) "v${BuildConfig.VERSION_NAME}" else null,
                            onClick = onOpenUpdater
                        )
                        StudioDivider(indentStart = true)
                        StudioSwitchRow(
                            title = t["Include pre-releases"],
                            subtitle = t["Receive early preview builds published on GitHub Releases"],
                            checked = settings.includePrereleaseUpdates,
                            onCheckedChange = { viewModel.updateIncludePrereleases(it) }
                        )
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
                onOpenModels()
            },
            onDismiss = { showEnginePicker = false }
        )
    }

    if (showUiLangPicker) {
        val deviceCode = remember(uiState.resolvedUiLanguageCode) {
            UiLocalizationRepository.resolveDeviceLanguageCode()
        }
        val pickerLanguages = remember(t, deviceCode) {
            BuiltInUiTranslations.buildPickerLanguages(t, deviceCode)
        }
        LanguagePickerDialog(
            title = t["Choose interface language"],
            languages = pickerLanguages,
            selectedCode = uiState.uiLanguageCode,
            installedBadgeCodes = BuiltInUiTranslations.SUPPORTED_CODES,
            badgeLabel = t["Instant"],
            onSelect = { viewModel.updateUiLanguage(it) },
            onDismiss = { showUiLangPicker = false }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text(t["Clear all history"]) },
            text = { Text(t["Delete all saved transcript entries permanently? This cannot be undone."]) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearAllHistory()
                    showClearHistoryConfirm = false
                    Toast.makeText(context, t["History cleared"], Toast.LENGTH_SHORT).show()
                }) {
                    Text(t["Clear"], color = palette.liveRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text(t["Cancel"]) }
            }
        )
    }

    if (showDiagnosticsDialog) {
        val diagText = remember { DiagnosticsHelper.collect(context) }
        AlertDialog(
            onDismissRequest = { showDiagnosticsDialog = false },
            title = { Text(t["Device & Diagnostics"]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = diagText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FilledTonalButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("LiveSub Pro Diagnostics", diagText))
                            Toast.makeText(context, t["Copied"], Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(t["Copy diagnostics"])
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) { Text(t["Close"]) }
            }
        )
    }
}
