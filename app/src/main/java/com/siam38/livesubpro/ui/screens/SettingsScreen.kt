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
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.BuildConfig
import com.siam38.livesubpro.data.CaptionProfile
import com.siam38.livesubpro.data.GlossaryEntry
import com.siam38.livesubpro.data.feedback.DiagnosticsHelper
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.AboutKitsuSubSheet
import com.siam38.livesubpro.ui.components.IssueReporterSheet
import com.siam38.livesubpro.ui.components.LanguagePickerDialog
import com.siam38.livesubpro.ui.components.LocalBottomDockPadding
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioChoiceRow
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioRow
import com.siam38.livesubpro.ui.components.StudioSegmentedBar
import com.siam38.livesubpro.ui.components.StudioSwitchRow
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.elasticPress
import com.siam38.livesubpro.ui.components.staggeredEntrance
import com.siam38.livesubpro.ui.l10n.BuiltInUiTranslations
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository.UiLocalizationStage
import com.siam38.livesubpro.ui.theme.AppAccentTheme
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenHistory: () -> Unit,
    onOpenUpdater: () -> Unit,
    onOpenTutorial: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val bottomDockPadding = LocalBottomDockPadding.current
    val settings = uiState.settings

    var showUiLangPicker by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }
    var showDiagnosticsDialog by remember { mutableStateOf(false) }
    var showIssueReporter by remember { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }
    var showAddPreset by remember { mutableStateOf(false) }
    var showAddGlossary by remember { mutableStateOf(false) }

    var profiles by remember { mutableStateOf<List<CaptionProfile>>(emptyList()) }
    var glossary by remember { mutableStateOf<List<GlossaryEntry>>(emptyList()) }

    LaunchedEffect(Unit) {
        profiles = viewModel.container.captionProfiles.list()
        glossary = viewModel.container.glossary.list()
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

    Column(modifier = Modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["Settings"],
            subtitle = t["Presets, glossary, appearance, history & updates"]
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
                // 1. Saved Presets (moved here from old Tools)
                Column(modifier = Modifier.staggeredEntrance(0)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel(t["Saved Presets"])
                        TextButton(
                            onClick = { showAddPreset = true },
                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(AppSpacing.xxs))
                            Text(t["Save current"])
                        }
                    }
                    StudioGroup {
                        if (profiles.isEmpty()) {
                            SettingsEmptyCardRow(
                                icon = Icons.Default.BookmarkBorder,
                                title = t["No saved presets yet"],
                                body = t["Save your favorite language pair and subtitle size as a 1-tap preset."],
                                actionLabel = t["Save current"],
                                onAction = { showAddPreset = true }
                            )
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                            ) {
                                profiles.forEach { profile ->
                                    val interaction = remember { MutableInteractionSource() }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .elasticPress(interaction, 0.96f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(
                                                interactionSource = interaction,
                                                indication = androidx.compose.material3.ripple(),
                                                role = Role.Button
                                            ) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                viewModel.applyProfile(profile)
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(
                                                start = AppSpacing.sm,
                                                end = AppSpacing.xxs,
                                                top = AppSpacing.xs,
                                                bottom = AppSpacing.xs
                                            ),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = profile.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = if (profile.translationEnabled && !profile.sourceLanguage.equals(profile.targetLanguage, ignoreCase = true)) {
                                                        "${profile.sourceLanguage.uppercase()} → ${profile.targetLanguage.uppercase()} · ${profile.textSizeSp.toInt()}sp"
                                                    } else {
                                                        "${profile.sourceLanguage.uppercase()} (${t["Direct"]}) · ${profile.textSizeSp.toInt()}sp"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    scope.launch {
                                                        viewModel.container.captionProfiles.delete(profile.id)
                                                        profiles = viewModel.container.captionProfiles.list()
                                                    }
                                                },
                                                modifier = Modifier.size(AppSpacing.minTouchTarget)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = t["Delete"],
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 2. Custom Glossary (moved here from old Tools)
                Column(modifier = Modifier.staggeredEntrance(1)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionLabel(t["Custom Glossary"])
                        TextButton(
                            onClick = { showAddGlossary = true },
                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(AppSpacing.xxs))
                            Text(t["Add term"])
                        }
                    }
                    StudioGroup {
                        if (glossary.isEmpty()) {
                            SettingsEmptyCardRow(
                                icon = Icons.Default.Spellcheck,
                                title = t["Boost names & terminology"],
                                body = t["Fix proper nouns, character names, or technical jargon automatically before and after translation."],
                                actionLabel = t["Add term"],
                                onAction = { showAddGlossary = true }
                            )
                        } else {
                            glossary.forEachIndexed { idx, entry ->
                                if (idx > 0) StudioDivider()
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 56.dp)
                                        .padding(start = AppSpacing.md, end = AppSpacing.xs, top = AppSpacing.xs, bottom = AppSpacing.xs),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${entry.phrase}  →  ${entry.replacement}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (entry.caseSensitive) {
                                            Text(
                                                text = t["Case-sensitive"],
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                viewModel.container.glossary.delete(entry.id)
                                                glossary = viewModel.container.glossary.list()
                                            }
                                        },
                                        modifier = Modifier.size(AppSpacing.minTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = t["Delete"],
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Appearance & Interface Language (Coral default first!)
                Column(modifier = Modifier.staggeredEntrance(2)) {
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
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                            ) {
                                availableAccents.forEach { preset ->
                                    val selected = preset == activeAccent
                                    val interaction = remember { MutableInteractionSource() }
                                    val swatchColor = if (palette.isDark) preset.swatchDark else preset.swatchLight
                                    val tileBg by animateColorAsState(
                                        targetValue = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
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
                                                    .size(32.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(swatchColor),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (selected) {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                        tint = if (palette.isDark) Color(0xFF0F0B0D) else Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = t[preset.label],
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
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
                            Column(modifier = Modifier.padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs)) {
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
                                modifier = Modifier.fillMaxWidth().padding(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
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

                // 4. History & Privacy
                Column(modifier = Modifier.staggeredEntrance(3)) {
                    SectionLabel(t["History & Privacy"])
                    StudioGroup {
                        StudioRow(
                            title = t["Transcript History"],
                            subtitle = t["Search, copy, or export transcripts as SRT, TXT, or JSON"],
                            icon = Icons.Default.History,
                            onClick = onOpenHistory
                        )
                        StudioDivider(indentStart = true)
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
                            onClick = { showClearHistoryConfirm = true }
                        )
                    }
                }

                // 5. Help & About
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
                            subtitle = t["Send a bug report, feature idea, or model issue to GitHub"],
                            icon = Icons.Default.BugReport,
                            onClick = { showIssueReporter = true }
                        )
                        StudioDivider(indentStart = true)
                        StudioRow(
                            title = t["About KitsuSub"],
                            subtitle = t.format("v%s · Engine stack, privacy & GitHub links", BuildConfig.VERSION_NAME),
                            icon = Icons.Default.Info,
                            onClick = { showAboutSheet = true }
                        )
                    }
                }

                // 6. Software Updates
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

    if (showAddPreset) {
        var name by remember { mutableStateOf("") }
        val sNow = uiState.settings
        val modeSummary = if (sNow.translationEnabled) {
            "${sNow.sourceLanguageCode.uppercase()} → ${sNow.targetLanguageCode.uppercase()}"
        } else {
            "${sNow.sourceLanguageCode.uppercase()} (${t["Captions Only"]})"
        }
        AlertDialog(
            onDismissRequest = { showAddPreset = false },
            title = { Text(t["Save Preset"]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    Text(
                        text = t.format("Saves %s, %dsp.", modeSummary, sNow.textSizeSp.toInt()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(t["Preset name"]) },
                        placeholder = { Text(t["e.g. English Talks or Anime JP→EN"]) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        val trimmed = name.trim()
                        val existing = profiles.firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
                        val s = uiState.settings
                        val next = CaptionProfile(
                            id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                            name = trimmed,
                            sourceLanguage = s.sourceLanguageCode,
                            targetLanguage = s.targetLanguageCode,
                            textSizeSp = s.textSizeSp,
                            showOriginal = s.showOriginal,
                            translationEnabled = s.translationEnabled
                        )
                        scope.launch {
                            viewModel.container.captionProfiles.save(next)
                            profiles = viewModel.container.captionProfiles.list()
                        }
                        showAddPreset = false
                    }
                ) { Text(t["Save"]) }
            },
            dismissButton = {
                TextButton(onClick = { showAddPreset = false }) { Text(t["Cancel"]) }
            }
        )
    }

    if (showAddGlossary) {
        var phrase by remember { mutableStateOf("") }
        var replacement by remember { mutableStateOf("") }
        var caseSensitive by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showAddGlossary = false },
            title = { Text(t["Add Glossary Term"]) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    OutlinedTextField(
                        value = phrase,
                        onValueChange = { phrase = it },
                        label = { Text(t["Match phrase"]) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = replacement,
                        onValueChange = { replacement = it },
                        label = { Text(t["Replace with"]) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(t["Case-sensitive"], style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = caseSensitive, onCheckedChange = { caseSensitive = it })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = phrase.isNotBlank() && replacement.isNotBlank(),
                    onClick = {
                        scope.launch {
                            viewModel.container.glossary.save(
                                GlossaryEntry(
                                    phrase = phrase.trim(),
                                    replacement = replacement.trim(),
                                    caseSensitive = caseSensitive
                                )
                            )
                            glossary = viewModel.container.glossary.list()
                        }
                        showAddGlossary = false
                    }
                ) { Text(t["Save"]) }
            },
            dismissButton = {
                TextButton(onClick = { showAddGlossary = false }) { Text(t["Cancel"]) }
            }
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
                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                    Text(
                        text = diagText,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FilledTonalButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("KitsuSub Diagnostics", diagText))
                            Toast.makeText(context, t["Copied"], Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(AppSpacing.xs))
                        Text(t["Copy diagnostics"])
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDiagnosticsDialog = false }) { Text(t["Close"]) }
            }
        )
    }

    if (showIssueReporter) {
        IssueReporterSheet(
            uiState = uiState,
            onOpenUrl = { url -> viewModel.safeOpenUrl(context, url) },
            onDismiss = { showIssueReporter = false }
        )
    }

    if (showAboutSheet) {
        AboutKitsuSubSheet(
            onOpenUrl = { url -> viewModel.safeOpenUrl(context, url) },
            onDismiss = { showAboutSheet = false }
        )
    }
}

@Composable
private fun SettingsEmptyCardRow(
    icon: ImageVector,
    title: String,
    body: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(AppSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FilledTonalButton(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.defaultMinSize(minHeight = 40.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
