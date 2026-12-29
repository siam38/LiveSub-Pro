package com.siam38.livesubpro.ui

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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.ui.components.LanguagePickerDialog
import com.siam38.livesubpro.ui.components.RestrictedSettingsGuideCard
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioRow
import com.siam38.livesubpro.ui.components.StudioSegmentedBar
import com.siam38.livesubpro.ui.l10n.BuiltInUiTranslations
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository.UiLocalizationStage
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import java.util.Locale

@Composable
fun OnboardingScreen(
    viewModel: MainViewModel,
    onRequestAudioPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var step by rememberSaveable { mutableIntStateOf(0) }
    var showUiLangPicker by remember { mutableStateOf(false) }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val settings = uiState.settings
    val sourceName = uiState.availableSourceLanguages
        .firstOrNull { it.code.equals(settings.sourceLanguageCode, ignoreCase = true) }?.name
        ?: settings.sourceLanguageCode.uppercase(Locale.US)
    val targetName = uiState.availableTargetLanguages
        .firstOrNull { it.code.equals(settings.targetLanguageCode, ignoreCase = true) }?.name
        ?: settings.targetLanguageCode.uppercase(Locale.US)
    val canSwap = SherpaModelCatalog.defaultFor(settings.targetLanguageCode) != null

    val isSystemLang = uiState.uiLanguageCode.equals(UiLocalizationRepository.SYSTEM_LANGUAGE_CODE, ignoreCase = true)
    val resolvedUiLangName = BuiltInUiTranslations.displayNameFor(uiState.resolvedUiLanguageCode)
    val uiLangTrailing = if (isSystemLang) t["System default"] else resolvedUiLangName
    val uiLangSub = when {
        isSystemLang -> t.format("Following device language (%s)", resolvedUiLangName)
        uiState.uiLanguageIsBuiltIn -> t["Built-in native translation"]
        else -> t["Machine-translated interface"]
    }

    val neededModel = uiState.sherpaNeededModel
    val modelState = neededModel?.let { uiState.sherpaModels[it.id] }
    val modelInstalled = uiState.sherpaActiveModel != null

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        // Minimal architectural step bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            repeat(3) { idx ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (idx <= step) MaterialTheme.colorScheme.primary
                            else palette.hairline
                        )
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (step) {
                0 -> {
                    androidx.compose.foundation.Image(
                        painter = androidx.compose.ui.res.painterResource(id = com.siam38.livesubpro.R.drawable.ic_brand_mark),
                        contentDescription = t["LiveSub Pro"],
                        modifier = Modifier.size(64.dp)
                    )
                    Text(
                        text = t["LiveSub Pro"],
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = t["Real-time on-device live captions and translation over any video, stream, or call — fully private with zero analytics."],
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    StudioGroup {
                        StudioRow(
                            title = t["App language"],
                            subtitle = uiLangSub,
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
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)))
                            }
                        }
                    }

                    SectionLabel(t["Mode & Languages"])
                    StudioSegmentedBar(
                        options = listOf(
                            true to t["Translate"],
                            false to t["Captions Only"]
                        ),
                        selected = settings.translationEnabled,
                        onSelect = { viewModel.updateTranslationEnabled(it) }
                    )
                    StudioGroup {
                        if (settings.translationEnabled) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showSourcePicker = true }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text(t["Source (spoken)"], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(sourceName, style = MaterialTheme.typography.titleMedium)
                                }
                                IconButton(
                                    onClick = { viewModel.swapLanguages() },
                                    enabled = canSwap
                                ) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = t["Swap"])
                                }
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showTargetPicker = true }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(t["Target (translation)"], style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(targetName, style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        } else {
                            StudioRow(
                                title = t["Spoken language"],
                                subtitle = t["Direct live captions · no translation"],
                                trailingText = sourceName,
                                onClick = { showSourcePicker = true }
                            )
                        }
                    }
                }

                1 -> {
                    Text(
                        text = t["Permissions"],
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = t["Android requires two permissions to capture audio and float broadcast subtitles over other apps."],
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StudioGroup {
                        StudioRow(
                            title = t["Display over other apps"],
                            subtitle = if (uiState.overlayPermissionGranted) t["Granted"] else t["Allows floating captions above video players"],
                            icon = Icons.Default.Layers,
                            iconTint = if (uiState.overlayPermissionGranted) palette.readyGreen else MaterialTheme.colorScheme.primary,
                            badgeText = if (uiState.overlayPermissionGranted) t["Granted"] else t["Grant"],
                            badgeColor = if (uiState.overlayPermissionGranted) palette.readyGreen else MaterialTheme.colorScheme.primary,
                            showChevron = !uiState.overlayPermissionGranted,
                            onClick = if (uiState.overlayPermissionGranted) null else onOpenOverlaySettings
                        )
                        StudioDivider(indentStart = true)
                        StudioRow(
                            title = t["Microphone"],
                            subtitle = if (uiState.micPermissionGranted) t["Granted"] else t["Required by Android for both System Audio and Mic capture"],
                            icon = Icons.Default.Mic,
                            iconTint = if (uiState.micPermissionGranted) palette.readyGreen else MaterialTheme.colorScheme.primary,
                            badgeText = if (uiState.micPermissionGranted) t["Granted"] else t["Grant"],
                            badgeColor = if (uiState.micPermissionGranted) palette.readyGreen else MaterialTheme.colorScheme.primary,
                            showChevron = !uiState.micPermissionGranted,
                            onClick = if (uiState.micPermissionGranted) null else onRequestAudioPermission
                        )
                    }
                    if (!uiState.overlayPermissionGranted) {
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        RestrictedSettingsGuideCard(
                            onOpenOverlaySettings = onOpenOverlaySettings,
                            onOpenAppInfo = { viewModel.openAppInfoSettings(ctx) }
                        )
                    }
                }

                else -> {
                    Text(
                        text = t["Offline Speech Model"],
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = t.format(
                            "Download the %s neural model once to transcribe completely offline, or skip and download later from Tools.",
                            sourceName
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (neededModel != null) {
                        StudioGroup {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = neededModel.displayName,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = t.format(
                                                "Size: ~%d MB · Fully offline after download",
                                                neededModel.totalSizeMb
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (modelInstalled) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.readyGreen)
                                    }
                                }
                                if (modelState?.downloading == true) {
                                    LinearProgressIndicator(
                                        progress = { modelState.progress.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${(modelState.progress * 100).toInt()}%",
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        TextButton(onClick = { viewModel.cancelSherpaModelDownload(neededModel) }) {
                                            Text(t["Cancel"])
                                        }
                                    }
                                } else if (!modelInstalled) {
                                    OutlinedButton(
                                        onClick = { viewModel.downloadSherpaModel(neededModel) },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(t.format("Download %s (~%d MB)", sourceName, neededModel.totalSizeMb))
                                    }
                                }
                                modelState?.error?.let { err ->
                                    Text(err, style = MaterialTheme.typography.bodySmall, color = palette.liveRed)
                                }
                            }
                        }
                    } else {
                        StudioGroup {
                            Text(
                                text = t["No on-device model is required for your current configuration. You can download models anytime from Tools → Speech Models."],
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (step > 0) {
                TextButton(onClick = { step -= 1 }) {
                    Text(t["Back"])
                }
            } else {
                TextButton(onClick = { viewModel.completeOnboarding(uiState.uiLanguageCode) }) {
                    Text(t["Skip"])
                }
            }

            Button(
                onClick = {
                    if (step < 2) {
                        step += 1
                    } else {
                        viewModel.completeOnboarding(uiState.uiLanguageCode)
                    }
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
            ) {
                val label = when {
                    step < 2 -> t["Continue"]
                    modelInstalled || neededModel == null -> t["Get started"]
                    else -> t["Download later"]
                }
                Text(label, fontWeight = FontWeight.SemiBold)
            }
        }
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

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = t["Source (spoken)"],
            languages = uiState.availableSourceLanguages,
            selectedCode = settings.sourceLanguageCode,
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
}
