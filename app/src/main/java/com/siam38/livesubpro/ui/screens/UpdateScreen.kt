package com.siam38.livesubpro.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.siam38.livesubpro.ui.components.TonalPill
import com.siam38.livesubpro.ui.components.WavyDownloadProgressBar
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.components.formatSpeed
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import com.siam38.livesubpro.update.ChangelogSection
import com.siam38.livesubpro.update.ChangelogSectionKind
import com.siam38.livesubpro.update.InstallLaunchResult
import com.siam38.livesubpro.update.PackageVerificationInfo
import com.siam38.livesubpro.update.ReleaseChangelogCatalog
import com.siam38.livesubpro.update.UpdateChecker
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

        Box(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
            ) {
                if (uiState.installedFromPlayStore) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = palette.cautionAmberContainer,
                        border = BorderStroke(1.dp, palette.cautionAmber.copy(alpha = 0.35f))
                    ) {
                        Text(
                            text = t["Installed via Google Play Store. Sideloading a GitHub APK may disable Play Store auto-updates."],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(AppSpacing.md)
                        )
                    }
                }

                when {
                    checkState.isChecking && update == null -> {
                        StudioGroup {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(AppSpacing.lg),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(AppSpacing.md)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                                modifier = Modifier.fillMaxWidth().padding(AppSpacing.md),
                                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(palette.liveRedContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = palette.liveRed)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(t["Unable to check for updates"], style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = checkState.error,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                                ) {
                                    Button(
                                        onClick = { viewModel.checkForUpdatesNow() },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                    ) {
                                        Text(t["Retry"], maxLines = 1, softWrap = false)
                                    }
                                    FilledTonalButton(
                                        onClick = { viewModel.safeOpenUrl(context, UpdateChecker.RELEASES_PAGE_URL) },
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                    ) {
                                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(t["GitHub"], maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }

                    else -> {
                        UpToDateHeroCard(
                            lastCheckedAtMs = checkState.lastCheckedAtMs,
                            includePrereleases = uiState.settings.includePrereleaseUpdates,
                            onCheckNow = { viewModel.checkForUpdatesNow() },
                            onOpenReleases = { viewModel.safeOpenUrl(context, UpdateChecker.RELEASES_PAGE_URL) }
                        )
                    }
                }

                // Clean collapsible Release Notes / Changelog History (especially helpful when up to date!)
                if (update == null) {
                    CurrentAndRecentChangelogSection(
                        latestFetchedRelease = checkState.latestRelease,
                        onOpenReleases = { viewModel.safeOpenUrl(context, UpdateChecker.RELEASES_PAGE_URL) }
                    )
                }

                // Channel preference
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

                Spacer(Modifier.height(AppSpacing.lg))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpToDateHeroCard(
    lastCheckedAtMs: Long,
    includePrereleases: Boolean,
    onCheckNow: () -> Unit,
    onOpenReleases: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val heroTint = Brush.verticalGradient(
        colors = listOf(
            palette.readyGreen.copy(alpha = if (palette.isDark) 0.14f else 0.10f),
            MaterialTheme.colorScheme.surfaceContainerLow
        )
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroTint)
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(palette.readyGreenContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = palette.readyGreen,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t["Up to date"],
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = t.format(
                            "KitsuSub v%s is the latest version on this channel.",
                            BuildConfig.VERSION_NAME
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                TonalPill(
                    text = "v${BuildConfig.VERSION_NAME}",
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
                TonalPill(
                    text = if (includePrereleases) t["Pre-release"] else t["Stable"],
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (lastCheckedAtMs > 0L) {
                    val ts = remember(lastCheckedAtMs) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(lastCheckedAtMs))
                    }
                    TonalPill(
                        text = t.format("Checked %s", ts),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                Button(
                    onClick = onCheckNow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.1f)
                        .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t["Check now"], maxLines = 1, softWrap = false)
                }
                FilledTonalButton(
                    onClick = onOpenReleases,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.9f)
                        .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(t["Releases"], maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun CurrentAndRecentChangelogSection(
    latestFetchedRelease: UpdateInfo?,
    onOpenReleases: () -> Unit
) {
    val t = LocalUiStrings.current
    val primaryEntry = ReleaseChangelogCatalog.BUILT_IN_RELEASES.first()
    val previousEntry = ReleaseChangelogCatalog.BUILT_IN_RELEASES.getOrNull(1)

    val liveNotes = latestFetchedRelease?.notes?.takeIf { it.isNotBlank() }
    val activeTitle = if (liveNotes != null) latestFetchedRelease.releaseName else primaryEntry.title
    val activeTag = if (liveNotes != null) latestFetchedRelease.tagName else primaryEntry.tag
    val activeMarkdown = liveNotes ?: primaryEntry.markdown
    val parsedActive = remember(activeMarkdown) { ReleaseChangelogCatalog.parseReleaseNotes(activeMarkdown) }

    var showPrevious by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SectionLabel(t["What's New"])
            TextButton(onClick = onOpenReleases) {
                Text(t["Full history"], style = MaterialTheme.typography.labelLarge)
            }
        }

        StudioGroup {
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
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = activeTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TonalPill(
                        text = activeTag,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }

                StructuredChangelogView(sections = parsedActive.sections)

                parsedActive.verification?.let { ver ->
                    PackageVerificationCard(info = ver)
                }
            }

            if (previousEntry != null) {
                val parsedPrev = remember(previousEntry.markdown) {
                    ReleaseChangelogCatalog.parseReleaseNotes(previousEntry.markdown)
                }
                StudioDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(animationSpec = AppMotion.spatialSpring())
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { showPrevious = !showPrevious }
                            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${t["Previous version"]} · ${previousEntry.tag}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = previousEntry.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (showPrevious) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (showPrevious) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = AppSpacing.md, end = AppSpacing.md, bottom = AppSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                        ) {
                            StructuredChangelogView(sections = parsedPrev.sections)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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
    val parsed = remember(info.notes) { ReleaseChangelogCatalog.parseReleaseNotes(info.notes) }

    val heroTint = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = if (palette.isDark) 0.16f else 0.10f),
            MaterialTheme.colorScheme.surfaceContainerLow
        )
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroTint)
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
        ) {
            // Release header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(15.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = info.releaseName,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TonalPill(
                            text = info.tagName,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (info.isPrerelease) {
                            TonalPill(
                                text = t["Pre-release"],
                                containerColor = palette.cautionAmberContainer,
                                contentColor = palette.cautionAmber
                            )
                        }
                        if (info.apkSizeBytes > 0L) {
                            TonalPill(
                                text = formatByteSize(info.apkSizeBytes),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (info.publishedAt.length >= 10) {
                            TonalPill(
                                text = info.publishedAt.substring(0, 10),
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            StudioDivider()

            // Clean Structured Changelog
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text(
                    text = t["What's New"],
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (parsed.sections.isEmpty()) {
                    Text(
                        text = t["Bug fixes, stability improvements, and performance enhancements."],
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    StructuredChangelogView(sections = parsed.sections)
                }
                parsed.verification?.let { ver ->
                    PackageVerificationCard(info = ver)
                }
            }

            StudioDivider()

            // Download / Verify / Install area
            when (downloadState) {
                is UpdateDownloadState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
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
                        WavyDownloadProgressBar(progress = downloadState.progress)
                        OutlinedButton(
                            onClick = onCancelDownload,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(t["Cancel"])
                        }
                    }
                }

                is UpdateDownloadState.Verifying -> {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                        Text(
                            text = t["Verifying APK package integrity (SHA-256)…"],
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                        )
                    }
                }

                is UpdateDownloadState.ReadyToInstall -> {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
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
                                text = t["Allow \"Install unknown apps\" for KitsuSub in Android Settings, then return here and tap Install Update."],
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.cautionAmber
                            )
                        }
                        Button(
                            onClick = onInstall,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(t["Install Update"], style = MaterialTheme.typography.titleSmall)
                        }
                    }
                }

                is UpdateDownloadState.Error -> {
                    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                        Text(
                            text = downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.liveRed
                        )
                        Button(
                            onClick = onDownload,
                            shape = RoundedCornerShape(16.dp),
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
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("${t["Download & Install"]}$sizeSuffix", style = MaterialTheme.typography.titleSmall)
                        }
                    } else {
                        Button(
                            onClick = onOpenGitHub,
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(vertical = 14.dp),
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
 * Clean, modern section-grouped changelog view with colored category accents,
 * bold emphasis, and subtle inline monospace code styling.
 */
@Composable
private fun StructuredChangelogView(sections: List<ChangelogSection>) {
    val palette = LocalStudioPalette.current
    val codeBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val codeFg = MaterialTheme.colorScheme.onSurface
    val boldColor = MaterialTheme.colorScheme.onSurface

    Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
        sections.forEach { section ->
            val accentColor = when (section.kind) {
                ChangelogSectionKind.NEW -> MaterialTheme.colorScheme.primary
                ChangelogSectionKind.FIXES -> palette.readyGreen
                ChangelogSectionKind.IMPROVEMENTS -> MaterialTheme.colorScheme.secondary
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(accentColor)
                        )
                        Text(
                            text = section.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    section.bullets.forEach { bullet ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyMedium,
                                color = accentColor
                            )
                            Text(
                                text = remember(bullet, codeBg, codeFg, boldColor) {
                                    formatRichInlineText(
                                        text = bullet,
                                        boldColor = boldColor,
                                        codeBg = codeBg,
                                        codeFg = codeFg
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackageVerificationCard(info: PackageVerificationInfo) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val context = LocalContext.current

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = null,
                tint = palette.readyGreen,
                modifier = Modifier.size(16.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                val meta = listOfNotNull(info.packageId, info.apkSize).joinToString(" · ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                info.sha256?.let { hash ->
                    Text(
                        text = "SHA-256: ${hash.take(16)}…${hash.takeLast(8)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            info.sha256?.let { hash ->
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("KitsuSub SHA-256", hash))
                        Toast.makeText(context, t["Copied"], Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = t["Copy"],
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

private fun formatRichInlineText(
    text: String,
    boldColor: Color,
    codeBg: Color,
    codeFg: Color
): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        val nextBold = text.indexOf("**", i).takeIf { it >= 0 }
        val nextCode = text.indexOf('`', i).takeIf { it >= 0 }
        val next = listOfNotNull(nextBold, nextCode).minOrNull()
        if (next == null) {
            append(text.substring(i))
            break
        }
        if (next > i) {
            append(text.substring(i, next))
        }
        if (next == nextBold) {
            val end = text.indexOf("**", next + 2)
            if (end == -1) {
                append(text.substring(next))
                break
            }
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = boldColor)) {
                append(text.substring(next + 2, end).replace("`", ""))
            }
            i = end + 2
        } else {
            val end = text.indexOf('`', next + 1)
            if (end == -1) {
                append(text.substring(next))
                break
            }
            withStyle(
                SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    background = codeBg,
                    color = codeFg
                )
            ) {
                append(" ${text.substring(next + 1, end)} ")
            }
            i = end + 1
        }
    }
}
