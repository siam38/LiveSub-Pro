package com.siam38.livesubpro.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.BuildConfig
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioSwitchRow
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.components.formatSpeed
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import com.siam38.livesubpro.update.InstallLaunchResult
import com.siam38.livesubpro.update.UpdateDownloadState
import com.siam38.livesubpro.update.UpdateInfo
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UpdateScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    val checkState = uiState.updateCheckState
    val downloadState = uiState.updateDownloadState
    val update = uiState.availableUpdate
    var installPermissionHint by remember { mutableStateOf(false) }

    // Auto-launch installer right after verification succeeds once per download
    var autoLaunchedTag by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(downloadState) {
        if (downloadState is UpdateDownloadState.ReadyToInstall && autoLaunchedTag != downloadState.tagName) {
            autoLaunchedTag = downloadState.tagName
            when (viewModel.installDownloadedUpdate(context)) {
                InstallLaunchResult.NEEDS_PERMISSION -> installPermissionHint = true
                InstallLaunchResult.LAUNCHED -> installPermissionHint = false
                InstallLaunchResult.FAILED -> {
                    Toast.makeText(context, t["Could not launch installer"], Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
        StudioTopBar(
            title = t["Software Update"],
            subtitle = "v${BuildConfig.VERSION_NAME} · ${if (uiState.settings.includePrereleaseUpdates) t["Pre-release channel"] else t["Stable channel"]}",
            onBack = onBack,
            actions = {
                IconButton(
                    enabled = !checkState.isChecking,
                    onClick = { viewModel.checkForUpdatesNow() }
                ) {
                    if (checkState.isChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.Refresh, contentDescription = t["Check for updates"])
                    }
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
            if (uiState.installedFromPlayStore) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = palette.cautionAmberContainer,
                    border = BorderStroke(1.dp, palette.cautionAmber.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = t["Installed via Google Play Store. Sideloading a GitHub APK may disable Play Store auto-updates."],
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }

            when {
                checkState.isChecking && update == null -> {
                    StudioGroup {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Column {
                                Text(t["Checking for updates…"], style = MaterialTheme.typography.titleMedium)
                                Text(
                                    t.format(
                                        "Querying %s",
                                        "github.com/${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}"
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                update != null -> {
                    UpdateReleaseCard(
                        info = update,
                        downloadState = downloadState,
                        installPermissionHint = installPermissionHint,
                        onDownload = {
                            installPermissionHint = false
                            autoLaunchedTag = null
                            viewModel.startUpdateDownload(update)
                        },
                        onCancelDownload = { viewModel.cancelUpdateDownload() },
                        onInstall = {
                            when (viewModel.installDownloadedUpdate(context)) {
                                InstallLaunchResult.NEEDS_PERMISSION -> installPermissionHint = true
                                InstallLaunchResult.LAUNCHED -> installPermissionHint = false
                                InstallLaunchResult.FAILED -> {
                                    Toast.makeText(context, t["Could not launch installer"], Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onSkip = {
                            viewModel.skipUpdateVersion(update.tagName)
                            Toast.makeText(context, t.format("Skipped %s", update.tagName), Toast.LENGTH_SHORT).show()
                            onBack()
                        },
                        onOpenGitHub = { viewModel.openUpdateUrl(context, update) }
                    )
                }

                checkState.error != null -> {
                    StudioGroup {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = palette.liveRed)
                                Text(t["Unable to check for updates"], style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = checkState.error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = { viewModel.checkForUpdatesNow() },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(t["Retry"])
                                }
                                OutlinedButton(
                                    onClick = {
                                        viewModel.safeOpenUrl(
                                            context,
                                            com.siam38.livesubpro.update.UpdateChecker.RELEASES_PAGE_URL
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(t["View on GitHub"])
                                }
                            }
                        }
                    }
                }

                else -> {
                    StudioGroup {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(palette.readyGreenContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = palette.readyGreen)
                                }
                                Column {
                                    Text(t["Up to date"], style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = t.format(
                                            "LiveSub Pro v%s is the latest version on this channel.",
                                            BuildConfig.VERSION_NAME
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (checkState.lastCheckedAtMs > 0L) {
                                val ts = remember(checkState.lastCheckedAtMs) {
                                    SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(checkState.lastCheckedAtMs))
                                }
                                Text(
                                    text = t.format("Last checked: %s", ts),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { viewModel.checkForUpdatesNow() },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(t["Check for updates"])
                            }
                        }
                    }
                }
            }

            // Channel preference right inside updater screen
            Column {
                SectionLabel(t["Release Channel"])
                StudioGroup {
                    StudioSwitchRow(
                        title = t["Include pre-releases"],
                        subtitle = t["Test upcoming pre-release builds published via GitHub Actions"],
                        checked = uiState.settings.includePrereleaseUpdates,
                        onCheckedChange = { viewModel.updateIncludePrereleases(it) }
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun UpdateReleaseCard(
    info: UpdateInfo,
    downloadState: UpdateDownloadState,
    installPermissionHint: Boolean,
    onDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onInstall: () -> Unit,
    onSkip: () -> Unit,
    onOpenGitHub: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current

    StudioGroup {
        Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Release header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = info.releaseName,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    val metaParts = buildList {
                        add(info.tagName)
                        if (info.isPrerelease) add(t["Pre-release"])
                        if (info.apkSizeBytes > 0L) add(formatByteSize(info.apkSizeBytes))
                        if (info.publishedAt.length >= 10) add(info.publishedAt.substring(0, 10))
                    }.joinToString("  ·  ")
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            StudioDivider()

            // Formatted Markdown Changelog
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = t["What's New"],
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (info.notes.isBlank()) {
                    Text(
                        text = t["Bug fixes, stability improvements, and performance enhancements."],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    MarkdownChangelogView(markdown = info.notes)
                }
            }

            StudioDivider()

            // Download / Verify / Install area
            when (downloadState) {
                is UpdateDownloadState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val pct = (downloadState.progress * 100).toInt()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val progressStr = if (downloadState.totalBytes > 0L) {
                                "${formatByteSize(downloadState.bytesDownloaded)} / ${formatByteSize(downloadState.totalBytes)}"
                            } else {
                                formatByteSize(downloadState.bytesDownloaded)
                            }
                            Text(
                                text = progressStr,
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val speed = formatSpeed(downloadState.speedBytesPerSec)
                            Text(
                                text = if (speed.isNotEmpty()) "$pct% · $speed" else "$pct%",
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                        OutlinedButton(
                            onClick = onCancelDownload,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t["Cancel"])
                        }
                    }
                }

                is UpdateDownloadState.Verifying -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = t["Verifying APK package integrity (SHA-256)…"],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                        )
                    }
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.VerifiedUser,
                                contentDescription = null,
                                tint = palette.readyGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (downloadState.sha256Verified) {
                                    t["Downloaded and SHA-256 verified"]
                                } else {
                                    t["APK downloaded and ready to install"]
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.readyGreen
                            )
                        }
                        if (installPermissionHint) {
                            Text(
                                text = t["Allow \"Install unknown apps\" for LiveSub Pro in Android Settings, then return here and tap Install Update."],
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.cautionAmber
                            )
                        }
                        Button(
                            onClick = onInstall,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t["Install Update"], style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }

                is UpdateDownloadState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.liveRed
                        )
                        Button(
                            onClick = onDownload,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t["Retry"])
                        }
                    }
                }

                UpdateDownloadState.Idle -> {
                    if (!info.apkDownloadUrl.isNullOrBlank()) {
                        val sizeSuffix = if (info.apkSizeBytes > 0L) " (${formatByteSize(info.apkSizeBytes)})" else ""
                        Button(
                            onClick = onDownload,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("${t["Download & Install"]}$sizeSuffix", style = MaterialTheme.typography.titleSmall)
                        }
                    } else {
                        Button(
                            onClick = onOpenGitHub,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(vertical = 13.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(t["View on GitHub"])
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onSkip) {
                    Text(t["Skip this version"], color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onOpenGitHub) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(t["View on GitHub"])
                }
            }
        }
    }
}

/**
 * Clean, lightweight Markdown changelog renderer supporting headings, bullet items,
 * and inline **bold** emphasis without external WebView/HTML overhead.
 */
@Composable
private fun MarkdownChangelogView(markdown: String) {
    val lines = remember(markdown) {
        markdown.lines().map { it.trimEnd() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        lines.forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                Spacer(Modifier.height(2.dp))
            } else if (trimmed.startsWith("### ") || trimmed.startsWith("## ") || trimmed.startsWith("# ")) {
                val heading = trimmed.trimStart('#').trim()
                Text(
                    text = heading,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp)
                )
            } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")) {
                val content = trimmed.drop(2).trim()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = renderInlineBold(content),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text(
                    text = renderInlineBold(trimmed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

private fun renderInlineBold(text: String) = buildAnnotatedString {
    var idx = 0
    while (idx < text.length) {
        val start = text.indexOf("**", idx)
        if (start == -1) {
            append(text.substring(idx).replace("`", ""))
            break
        }
        val end = text.indexOf("**", start + 2)
        if (end == -1) {
            append(text.substring(idx).replace("`", ""))
            break
        }
        if (start > idx) {
            append(text.substring(idx, start).replace("`", ""))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) {
            append(text.substring(start + 2, end).replace("`", ""))
        }
        idx = end + 2
    }
}
