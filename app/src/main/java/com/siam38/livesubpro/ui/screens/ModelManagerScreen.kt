package com.siam38.livesubpro.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.speech.SherpaModel
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.SherpaModelState
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.LocalStudioPalette

@Composable
fun ModelManagerScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val scrollState = rememberScrollState()
    var confirmDelete by remember { mutableStateOf<SherpaModel?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["Speech Models"],
            subtitle = t.format(
                "%d installed · %s stored offline",
                uiState.installedModelCount,
                formatByteSize(uiState.installedModelsBytes)
            ),
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = t["Models run completely offline via Sherpa-ONNX and are excluded from cloud backup. Download only the languages you listen to."],
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            SectionLabel(t["Available Models"])
            StudioGroup {
                SherpaModelCatalog.ALL.forEachIndexed { idx, model ->
                    if (idx > 0) StudioDivider()
                    val state = uiState.sherpaModels[model.id] ?: SherpaModelState()
                    ModelRow(
                        model = model,
                        state = state,
                        onDownload = { viewModel.downloadSherpaModel(model) },
                        onCancel = { viewModel.cancelSherpaModelDownload(model) },
                        onDelete = { confirmDelete = model }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    confirmDelete?.let { model ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(t["Uninstall model?"]) },
            text = {
                Text(
                    t.format(
                        "Remove %s (~%d MB)? You can re-download it anytime.",
                        model.displayName,
                        model.totalSizeMb
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSherpaModel(model)
                    confirmDelete = null
                }) {
                    Text(t["Delete"], color = palette.liveRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text(t["Cancel"]) }
            }
        )
    }
}

@Composable
private fun ModelRow(
    model: SherpaModel,
    state: SherpaModelState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = model.displayName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface
                )
                val langs = model.languages.joinToString(", ") { it.uppercase() }
                Text(
                    text = "$langs · ~${model.totalSizeMb} MB",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(10.dp))
            when {
                state.downloading -> {
                    Text(
                        text = "${(state.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Default.Close, contentDescription = t["Cancel"], modifier = Modifier.size(18.dp))
                    }
                }
                state.installed -> {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = t["Installed"],
                        tint = palette.readyGreen,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = t["Delete"],
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                else -> {
                    FilledTonalButton(
                        onClick = onDownload,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.error != null) t["Retry"] else t["Download"])
                    }
                }
            }
        }
        if (state.downloading) {
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { state.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
            )
        }
        if (!state.error.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.error,
                style = MaterialTheme.typography.bodySmall,
                color = palette.liveRed
            )
        }
    }
}
