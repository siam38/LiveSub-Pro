package com.siam38.livesubpro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.data.CaptionProfile
import com.siam38.livesubpro.data.GlossaryEntry
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioRow
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import kotlinx.coroutines.launch

@Composable
fun ToolsScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onOpenModels: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val t = LocalUiStrings.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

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

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Core Workspaces
            Column {
                SectionLabel(t["Offline Assets & Archive"])
                StudioGroup {
                    StudioRow(
                        title = t["Speech Models"],
                        subtitle = t.format(
                            "%d installed · %s on device",
                            uiState.installedModelCount,
                            formatByteSize(uiState.installedModelsBytes)
                        ),
                        icon = Icons.Default.Download,
                        onClick = onOpenModels
                    )
                    StudioDivider(indentStart = true)
                    StudioRow(
                        title = t["Transcript History"],
                        subtitle = t["Search, copy, or export transcripts as SRT, TXT, or JSON"],
                        icon = Icons.Default.History,
                        onClick = onOpenHistory
                    )
                }
            }

            // Saved Presets
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel(t["Saved Presets"])
                    TextButton(onClick = { showAddPreset = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(t["Save current"])
                    }
                }
                StudioGroup {
                    if (profiles.isEmpty()) {
                        Text(
                            text = t["Save your favorite language pair and subtitle size as a 1-tap preset."],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            profiles.forEach { profile ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = LocalStudioPalette.current.surfaceSubtle,
                                    border = BorderStroke(1.dp, LocalStudioPalette.current.hairline),
                                    modifier = Modifier.clickable { viewModel.applyProfile(profile) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 7.dp, bottom = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = profile.name,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = if (profile.translationEnabled && !profile.sourceLanguage.equals(profile.targetLanguage, ignoreCase = true)) {
                                                    "${profile.sourceLanguage.uppercase()} → ${profile.targetLanguage.uppercase()} · ${profile.textSizeSp.toInt()}sp"
                                                } else {
                                                    "${profile.sourceLanguage.uppercase()} (${t["Direct"]}) · ${profile.textSizeSp.toInt()}sp"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(4.dp))
                                        IconButton(
                                            onClick = {
                                                scope.launch {
                                                    viewModel.container.captionProfiles.delete(profile.id)
                                                    profiles = viewModel.container.captionProfiles.list()
                                                }
                                            },
                                            modifier = Modifier.size(26.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = t["Delete"],
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Custom Glossary
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel(t["Custom Glossary"])
                    TextButton(onClick = { showAddGlossary = true }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(t["Add term"])
                    }
                }
                StudioGroup {
                    if (glossary.isEmpty()) {
                        Text(
                            text = t["Fix proper nouns, character names, or technical jargon automatically before and after translation."],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    } else {
                        glossary.forEachIndexed { idx, entry ->
                            if (idx > 0) StudioDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${entry.phrase}  →  ${entry.replacement}",
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (entry.caseSensitive) {
                                        Text(
                                            text = t["Case-sensitive"],
                                            style = MaterialTheme.typography.labelMedium,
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
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = t["Delete"],
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
