package com.siam38.livesubpro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.BuildConfig
import com.siam38.livesubpro.data.feedback.DiagnosticsHelper
import com.siam38.livesubpro.data.feedback.GithubClient
import com.siam38.livesubpro.data.feedback.IssueCategory
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.settings.TranslationBackend
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import java.util.Locale

/**
 * Modern GitHub Issue composer bottom sheet that prepares a structured report
 * (category label, title, notes, and optional privacy-safe device/engine diagnostics)
 * and opens it directly on GitHub's native New Issue form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssueReporterSheet(
    uiState: MainUiState,
    onOpenUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var category by remember { mutableStateOf(IssueCategory.BUG) }
    var titleDraft by remember { mutableStateOf("") }
    var detailsDraft by remember { mutableStateOf("") }
    var includeDiagnostics by remember { mutableStateOf(true) }

    val settings = uiState.settings
    val engineSummary = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> "TinyASR (${uiState.tinyAsrActivePack?.id ?: "not installed"})"
        SttBackend.LOCAL_SHERPA -> "Sherpa-ONNX (${uiState.sherpaActiveModel?.id ?: "not installed"})"
        SttBackend.ANDROID_BUILT_IN -> "Android Built-in"
        SttBackend.REMOTE_WHISPER -> "Remote Whisper"
    }
    val translationSummary = if (!settings.translationEnabled) {
        "Captions Only"
    } else when (settings.translationBackend) {
        TranslationBackend.ML_KIT -> "On-Device ML Kit"
        TranslationBackend.LIBRE_TRANSLATE -> "LibreTranslate"
    }
    val audioSummary = if (settings.audioSource == AudioSource.SYSTEM) "System Audio" else "Microphone"
    val routeSummary = if (settings.translationEnabled) {
        "${settings.sourceLanguageCode.uppercase(Locale.US)} → ${settings.targetLanguageCode.uppercase(Locale.US)}"
    } else {
        "${settings.sourceLanguageCode.uppercase(Locale.US)} (Direct)"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.md)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.BugReport,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t["Report an Issue"],
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t.format(
                            "Pre-fills a clean report on GitHub (%s)",
                            "${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Category selector
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = t["Category"],
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StudioSegmentedBar(
                    options = IssueCategory.entries.map { it to t[it.displayLabel] },
                    selected = category,
                    onSelect = { category = it }
                )
            }

            // Optional title & details
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text(t["Short title (optional)"]) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = detailsDraft,
                    onValueChange = { detailsDraft = it },
                    label = { Text(t["Details (optional)"]) },
                    placeholder = { Text(t[category.placeholderHint]) },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Diagnostics toggle & preview pill
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(AppSpacing.md),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t["Attach device & engine diagnostics"],
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$engineSummary · $routeSummary · $audioSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(AppSpacing.sm))
                        Switch(
                            checked = includeDiagnostics,
                            onCheckedChange = { includeDiagnostics = it }
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.VerifiedUser,
                            contentDescription = null,
                            tint = palette.readyGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = t["Privacy safe — never includes transcripts, captions, or audio."],
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Primary CTA -> opens GitHub New Issue pre-filled
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val appContext = if (includeDiagnostics) {
                        listOf(
                            "Speech Engine: $engineSummary",
                            "Translation: $translationSummary ($routeSummary)",
                            "Audio Source: $audioSummary",
                            "Hardware Tier: ${uiState.deviceSpecs?.tier?.label ?: "Unknown"}"
                        )
                    } else {
                        emptyList()
                    }
                    val diag = if (includeDiagnostics) DiagnosticsHelper.collect(context) else null
                    val finalTitle = GithubClient.buildStructuredTitle(category, titleDraft)
                    val finalBody = GithubClient.buildStructuredBody(
                        category = category,
                        userDetails = detailsDraft,
                        appContextLines = appContext,
                        diagnosticsMarkdown = diag
                    )
                    val url = GithubClient.buildNewIssueUrl(
                        title = finalTitle,
                        body = finalBody,
                        labels = category.githubLabel
                    )
                    onDismiss()
                    onOpenUrl(url)
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 52.dp)
            ) {
                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = t["Continue on GitHub"],
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = {
                        onDismiss()
                        onOpenUrl(GithubClient.issuesListUrl)
                    },
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(t["Browse existing issues"])
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(t["Cancel"])
                }
            }

            Spacer(Modifier.height(AppSpacing.sm))
        }
    }
}
