package com.siam38.livesubpro.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.data.CaptionProfile
import com.siam38.livesubpro.data.GlossaryEntry
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.ExpressiveCookieShape
import com.siam38.livesubpro.ui.components.LocalBottomDockPadding
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.elasticPress
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.components.staggeredEntrance
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppSpacing
import kotlinx.coroutines.launch

@Composable
fun ToolsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenModels: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val t = LocalUiStrings.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val bottomDockPadding = LocalBottomDockPadding.current

    var profiles by remember { mutableStateOf<List<CaptionProfile>>(emptyList()) }
    var glossary by remember { mutableStateOf<List<GlossaryEntry>>(emptyList()) }
    var showAddPreset by remember { mutableStateOf(false) }
    var showAddGlossary by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        profiles = viewModel.container.captionProfiles.list()
        glossary = viewModel.container.glossary.list()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["Tools"],
            subtitle = t["Speech models, presets, custom glossary & transcripts"]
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
                // FlClash-inspired 2-column Bento Quick Workspaces
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .staggeredEntrance(0),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                ) {
                    ToolsBentoTile(
                        title = t["Speech Models"],
                        metric = t.format("%d installed", uiState.installedModelCount),
                        subtitle = formatByteSize(uiState.installedModelsBytes),
                        icon = Icons.Default.Download,
                        accentBadge = true,
                        onClick = onOpenModels,
                        modifier = Modifier.weight(1f)
                    )
                    ToolsBentoTile(
                        title = t["Transcript History"],
                        metric = "SRT · TXT",
                        subtitle = t["Search & export"],
                        icon = Icons.Default.History,
                        accentBadge = false,
                        onClick = onOpenHistory,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Saved Presets
                Column(modifier = Modifier.staggeredEntrance(1)) {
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
                            ToolsExpressiveEmptyState(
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
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .elasticPress(interaction, 0.96f)
                                            .clip(RoundedCornerShape(18.dp))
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

                // Custom Glossary (also powers TinyASR neural context biasing!)
                Column(modifier = Modifier.staggeredEntrance(2)) {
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
                            ToolsExpressiveEmptyState(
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
}

@Composable
private fun ToolsBentoTile(
    title: String,
    metric: String,
    subtitle: String,
    icon: ImageVector,
    accentBadge: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
            .elasticPress(interaction, 0.96f)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interaction,
                indication = androidx.compose.material3.ripple(),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(ExpressiveCookieShape(lobes = 8, morphProgress = 1f, amplitude = 0.07f))
                    .background(
                        if (accentBadge) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (accentBadge) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = metric,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ToolsExpressiveEmptyState(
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
                .size(48.dp)
                .clip(ExpressiveCookieShape(lobes = 7, morphProgress = 1f, amplitude = 0.075f))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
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
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
