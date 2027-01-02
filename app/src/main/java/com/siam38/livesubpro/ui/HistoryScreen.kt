package com.siam38.livesubpro.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.siam38.livesubpro.BuildConfig
import com.siam38.livesubpro.data.TranscriptEntry
import com.siam38.livesubpro.data.TranscriptExport
import com.siam38.livesubpro.data.TranscriptHistoryStore
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    historyStore: TranscriptHistoryStore,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var entries by remember { mutableStateOf<List<TranscriptEntry>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var showExportMenu by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TranscriptEntry?>(null) }

    LaunchedEffect(Unit) {
        entries = historyStore.getAll()
    }

    val filtered = remember(entries, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        if (q.isEmpty()) entries
        else entries.filter {
            it.originalText.lowercase(Locale.getDefault()).contains(q) ||
                it.translatedText.lowercase(Locale.getDefault()).contains(q)
        }
    }

    val timeFormat = remember { SimpleDateFormat("MMM d · HH:mm", Locale.US) }

    Column(modifier = modifier.fillMaxSize().navigationBarsPadding()) {
        StudioTopBar(
            title = t["Transcript History"],
            subtitle = t.format("%d saved", entries.size),
            onBack = onBack,
            actions = {
                if (entries.isNotEmpty()) {
                    Box {
                        IconButton(onClick = { showExportMenu = true }) {
                            Icon(Icons.Default.Share, contentDescription = t["Export"])
                        }
                        DropdownMenu(
                            expanded = showExportMenu,
                            onDismissRequest = { showExportMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(t["Export SRT subtitles (.srt)"]) },
                                onClick = {
                                    showExportMenu = false
                                    scope.launch { shareExportFile(context, t, TranscriptExport(filtered).asSrt(), "livesub_subtitles.srt", "application/x-subrip") }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(t["Export plain text (.txt)"]) },
                                onClick = {
                                    showExportMenu = false
                                    scope.launch { shareExportFile(context, t, TranscriptExport(filtered).asText(), "livesub_transcript.txt", "text/plain") }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(t["Export structured JSON (.json)"]) },
                                onClick = {
                                    showExportMenu = false
                                    scope.launch { shareExportFile(context, t, TranscriptExport(filtered).asJson(), "livesub_transcript.json", "application/json") }
                                }
                            )
                        }
                    }
                    TextButton(onClick = { showClearConfirm = true }) {
                        Text(t["Clear"], color = palette.liveRed)
                    }
                }
            }
        )

        if (entries.isNotEmpty()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(t["Search transcripts…"]) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = t["Clear search"], modifier = Modifier.size(16.dp))
                        }
                    }
                } else null,
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            )
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (entries.isEmpty()) t["No transcripts yet"] else t["No matching transcripts"],
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (entries.isEmpty()) {
                            t["Finalized captions appear here while captioning is active."]
                        } else {
                            t["Try a different search keyword."]
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    StudioGroup {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val langLabel = if (entry.sourceLanguage.equals(entry.targetLanguage, ignoreCase = true)) {
                                    entry.sourceLanguage.uppercase(Locale.US)
                                } else {
                                    "${entry.sourceLanguage.uppercase(Locale.US)} → ${entry.targetLanguage.uppercase(Locale.US)}"
                                }
                                Text(
                                    text = "$langLabel  ·  ${timeFormat.format(Date(entry.timestamp))}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = {
                                        val copyText = if (entry.translatedText.isNotBlank() && entry.translatedText != entry.originalText) {
                                            "${entry.translatedText}\n${entry.originalText}"
                                        } else {
                                            entry.translatedText.ifBlank { entry.originalText }
                                        }
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cm?.setPrimaryClip(ClipData.newPlainText("LiveSub Pro", copyText))
                                        Toast.makeText(context, t["Copied"], Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        contentDescription = t["Copy"],
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Spacer(Modifier.width(2.dp))
                                IconButton(
                                    onClick = { pendingDelete = entry },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = t["Delete"],
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            if (entry.translatedText.isNotBlank()) {
                                Text(
                                    text = entry.translatedText,
                                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (entry.originalText.isNotBlank() && entry.originalText != entry.translatedText) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = entry.originalText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { entry ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(t["Delete entry"]) },
            text = { Text(entry.translatedText.ifBlank { entry.originalText }.take(140)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        historyStore.deleteById(entry.id)
                        entries = historyStore.getAll()
                    }
                    pendingDelete = null
                }) { Text(t["Delete"], color = palette.liveRed) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(t["Cancel"]) }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(t["Clear all history"]) },
            text = { Text(t.format("Delete all %d saved transcript entries?", entries.size)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        historyStore.clear()
                        entries = emptyList()
                    }
                    showClearConfirm = false
                }) { Text(t["Clear"], color = palette.liveRed) }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text(t["Cancel"]) }
            }
        )
    }
}

/**
 * Exports transcripts via FileProvider URI attachment so large histories (500+ lines)
 * never trigger Android's 1 MB Binder TransactionTooLargeException.
 */
private suspend fun shareExportFile(
    context: Context,
    strings: com.siam38.livesubpro.ui.l10n.UiStrings,
    content: String,
    filename: String,
    mimeType: String
) {
    if (content.isBlank()) {
        Toast.makeText(context, strings["Nothing to export"], Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            File(dir, filename).apply { writeText(content, Charsets.UTF_8) }
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            file
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "LiveSub Pro Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, strings["Export transcripts"]))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, strings["No app available to share file"], Toast.LENGTH_SHORT).show()
    } catch (e: Throwable) {
        Toast.makeText(context, strings.format("Export failed: %s", e.message ?: "error"), Toast.LENGTH_SHORT).show()
    }
}
