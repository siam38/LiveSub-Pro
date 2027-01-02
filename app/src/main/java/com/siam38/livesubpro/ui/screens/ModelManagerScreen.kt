package com.siam38.livesubpro.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.speech.SherpaModel
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.SherpaModelState
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.speech.TinyAsrModelState
import com.siam38.livesubpro.speech.TinyAsrPack
import com.siam38.livesubpro.speech.TinyAsrRegion
import com.siam38.livesubpro.ui.MainUiState
import com.siam38.livesubpro.ui.MainViewModel
import com.siam38.livesubpro.ui.components.ConnectedToggleGroup
import com.siam38.livesubpro.ui.components.ExpressiveSectionHeading
import com.siam38.livesubpro.ui.components.ExpressiveSegmentedCard
import com.siam38.livesubpro.ui.components.ModelReadinessBadge
import com.siam38.livesubpro.ui.components.MultiThemePreviews
import com.siam38.livesubpro.ui.components.SegmentedCardPosition
import com.siam38.livesubpro.ui.components.TonalPill
import com.siam38.livesubpro.ui.components.WavyDownloadProgressBar
import com.siam38.livesubpro.ui.components.formatByteSize
import com.siam38.livesubpro.ui.components.segmentedPositionFor
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LiveSubProTheme
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import java.util.Locale

private enum class ModelCatalogTab { TINYASR, SHERPA }

private enum class TinyFilter {
    ALL, INSTALLED, RECOMMENDED, EAST_SE_ASIA, SOUTH_ASIA, EUROPE, MIDDLE_EAST_AFRICA, CENTRAL_ASIA
}

private enum class SherpaFilter { ALL, INSTALLED }

private sealed interface DeleteTarget {
    data class TinyPack(val pack: TinyAsrPack) : DeleteTarget
    data class Sherpa(val model: SherpaModel) : DeleteTarget
}

@Composable
fun ModelManagerScreen(
    uiState: MainUiState,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    ModelManagerContent(
        uiState = uiState,
        onBack = onBack,
        onActivateBackend = { backend, sourceCode ->
            viewModel.activateOnDeviceModel(backend, sourceCode)
        },
        onDownloadTiny = { viewModel.downloadTinyAsrPack(it) },
        onCancelTiny = { viewModel.cancelTinyAsrDownload(it) },
        onDeleteTiny = { viewModel.deleteTinyAsrPack(it) },
        onDownloadSherpa = { viewModel.downloadSherpaModel(it) },
        onCancelSherpa = { viewModel.cancelSherpaModelDownload(it) },
        onDeleteSherpa = { viewModel.deleteSherpaModel(it) }
    )
}

@Composable
internal fun ModelManagerContent(
    uiState: MainUiState,
    onBack: () -> Unit,
    onActivateBackend: (SttBackend, String?) -> Unit,
    onDownloadTiny: (TinyAsrPack) -> Unit,
    onCancelTiny: (TinyAsrPack) -> Unit,
    onDeleteTiny: (TinyAsrPack) -> Unit,
    onDownloadSherpa: (SherpaModel) -> Unit,
    onCancelSherpa: (SherpaModel) -> Unit,
    onDeleteSherpa: (SherpaModel) -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val haptic = LocalHapticFeedback.current

    val initialTab = if (uiState.settings.sttBackend == SttBackend.LOCAL_SHERPA) {
        ModelCatalogTab.SHERPA
    } else {
        ModelCatalogTab.TINYASR
    }
    var activeTab by rememberSaveable { mutableStateOf(initialTab) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var tinyFilter by rememberSaveable { mutableStateOf(TinyFilter.ALL) }
    var sherpaFilter by rememberSaveable { mutableStateOf(SherpaFilter.ALL) }
    var confirmDelete by remember { mutableStateOf<DeleteTarget?>(null) }

    val settings = uiState.settings
    val sourceBase = settings.sourceLanguageCode.trim().lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
    val sourceDisplayName = TinyAsrModelCatalog.displayNameForCode(settings.sourceLanguageCode)

    val filteredTinyPacks = remember(searchQuery, tinyFilter, uiState.tinyAsrModels, sourceBase) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        TinyAsrModelCatalog.ALL.filter { pack ->
            val st = uiState.tinyAsrModels[pack.id]
            val matchesFilter = when (tinyFilter) {
                TinyFilter.ALL -> true
                TinyFilter.INSTALLED -> st?.installed == true
                TinyFilter.RECOMMENDED -> pack.recommended
                TinyFilter.EAST_SE_ASIA -> pack.region == TinyAsrRegion.EAST_SE_ASIA
                TinyFilter.SOUTH_ASIA -> pack.region == TinyAsrRegion.SOUTH_ASIA
                TinyFilter.EUROPE -> pack.region == TinyAsrRegion.EUROPE
                TinyFilter.MIDDLE_EAST_AFRICA -> pack.region == TinyAsrRegion.MIDDLE_EAST_AFRICA
                TinyFilter.CENTRAL_ASIA -> pack.region == TinyAsrRegion.CENTRAL_ASIA
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            pack.displayName.lowercase(Locale.ROOT).contains(q) ||
                pack.description.lowercase(Locale.ROOT).contains(q) ||
                pack.id.lowercase(Locale.ROOT).contains(q) ||
                pack.languages.any { it.lowercase(Locale.ROOT).contains(q) } ||
                pack.baseCodes.any { code ->
                    code.contains(q) || TinyAsrModelCatalog.displayNameForCode(code).lowercase(Locale.ROOT).contains(q)
                }
        }.sortedWith(
            // Surface active source-language match and installed packs first
            compareByDescending<TinyAsrPack> { sourceBase in it.baseCodes }
                .thenByDescending { uiState.tinyAsrModels[it.id]?.installed == true }
                .thenByDescending { it.recommended }
        )
    }

    val filteredSherpaModels = remember(searchQuery, sherpaFilter, uiState.sherpaModels, sourceBase) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        SherpaModelCatalog.ALL.filter { model ->
            val st = uiState.sherpaModels[model.id]
            val matchesFilter = when (sherpaFilter) {
                SherpaFilter.ALL -> true
                SherpaFilter.INSTALLED -> st?.installed == true
            }
            if (!matchesFilter) return@filter false
            if (q.isEmpty()) return@filter true
            model.displayName.lowercase(Locale.ROOT).contains(q) ||
                model.description.lowercase(Locale.ROOT).contains(q) ||
                model.id.lowercase(Locale.ROOT).contains(q) ||
                model.languages.any { code ->
                    code.contains(q) || TinyAsrModelCatalog.displayNameForCode(code).lowercase(Locale.ROOT).contains(q)
                }
        }.sortedWith(
            compareByDescending<SherpaModel> { sourceBase in it.languages }
                .thenByDescending { uiState.sherpaModels[it.id]?.installed == true }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
    ) {
        // Expressive top bar with 48dp back touch target and tabular storage telemetry
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.xs, vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(AppSpacing.minTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = t["Back"],
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = t["Speech Models"],
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = t.format(
                            "%d installed · %s stored offline",
                            uiState.installedModelCount,
                            formatByteSize(uiState.installedModelsBytes)
                        ),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val isWide = maxWidth >= 640.dp

            if (isWide) {
                // "Reveal, not stretch": 2-pane adaptive Studio layout on landscape / foldable / tablet
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.lg)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(0.4f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                    ) {
                        ActiveEngineSummaryCard(
                            uiState = uiState,
                            sourceDisplayName = sourceDisplayName,
                            onDownloadRecommendedTiny = onDownloadTiny,
                            onDownloadRecommendedSherpa = onDownloadSherpa
                        )
                        ConnectedToggleGroup(
                            options = listOf(
                                Triple(
                                    ModelCatalogTab.TINYASR,
                                    "TinyASR",
                                    "${uiState.installedTinyAsrCount}/${TinyAsrModelCatalog.ALL.size}"
                                ),
                                Triple(
                                    ModelCatalogTab.SHERPA,
                                    "Sherpa-ONNX",
                                    "${uiState.installedSherpaCount}/${SherpaModelCatalog.ALL.size}"
                                )
                            ),
                            selected = activeTab,
                            onSelect = { activeTab = it }
                        )
                        EngineActivationStrip(
                            activeTab = activeTab,
                            currentBackend = settings.sttBackend,
                            onSwitchEngine = { target ->
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onActivateBackend(target, null)
                            }
                        )
                    }

                    ModelCatalogListPane(
                        activeTab = activeTab,
                        uiState = uiState,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        tinyFilter = tinyFilter,
                        onTinyFilterChange = { tinyFilter = it },
                        sherpaFilter = sherpaFilter,
                        onSherpaFilterChange = { sherpaFilter = it },
                        filteredTinyPacks = filteredTinyPacks,
                        filteredSherpaModels = filteredSherpaModels,
                        sourceBase = sourceBase,
                        onDownloadTiny = onDownloadTiny,
                        onCancelTiny = onCancelTiny,
                        onRequestDeleteTiny = { confirmDelete = DeleteTarget.TinyPack(it) },
                        onUseTiny = { pack ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val preferred = if (sourceBase in pack.baseCodes) settings.sourceLanguageCode else pack.languages.first()
                            onActivateBackend(SttBackend.LOCAL_TINYASR, preferred)
                        },
                        onDownloadSherpa = onDownloadSherpa,
                        onCancelSherpa = onCancelSherpa,
                        onRequestDeleteSherpa = { confirmDelete = DeleteTarget.Sherpa(it) },
                        onUseSherpa = { model ->
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val preferred = if (sourceBase in model.languages) settings.sourceLanguageCode else model.languages.first()
                            onActivateBackend(SttBackend.LOCAL_SHERPA, preferred)
                        },
                        headerContent = null,
                        modifier = Modifier.weight(0.6f).fillMaxHeight()
                    )
                }
            } else {
                // Compact single-column phone layout
                ModelCatalogListPane(
                    activeTab = activeTab,
                    uiState = uiState,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    tinyFilter = tinyFilter,
                    onTinyFilterChange = { tinyFilter = it },
                    sherpaFilter = sherpaFilter,
                    onSherpaFilterChange = { sherpaFilter = it },
                    filteredTinyPacks = filteredTinyPacks,
                    filteredSherpaModels = filteredSherpaModels,
                    sourceBase = sourceBase,
                    onDownloadTiny = onDownloadTiny,
                    onCancelTiny = onCancelTiny,
                    onRequestDeleteTiny = { confirmDelete = DeleteTarget.TinyPack(it) },
                    onUseTiny = { pack ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val preferred = if (sourceBase in pack.baseCodes) settings.sourceLanguageCode else pack.languages.first()
                        onActivateBackend(SttBackend.LOCAL_TINYASR, preferred)
                    },
                    onDownloadSherpa = onDownloadSherpa,
                    onCancelSherpa = onCancelSherpa,
                    onRequestDeleteSherpa = { confirmDelete = DeleteTarget.Sherpa(it) },
                    onUseSherpa = { model ->
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        val preferred = if (sourceBase in model.languages) settings.sourceLanguageCode else model.languages.first()
                        onActivateBackend(SttBackend.LOCAL_SHERPA, preferred)
                    },
                    headerContent = {
                        Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                            ActiveEngineSummaryCard(
                                uiState = uiState,
                                sourceDisplayName = sourceDisplayName,
                                onDownloadRecommendedTiny = onDownloadTiny,
                                onDownloadRecommendedSherpa = onDownloadSherpa
                            )
                            ConnectedToggleGroup(
                                options = listOf(
                                    Triple(
                                        ModelCatalogTab.TINYASR,
                                        "TinyASR",
                                        t.format("75+ langs · %d installed", uiState.installedTinyAsrCount)
                                    ),
                                    Triple(
                                        ModelCatalogTab.SHERPA,
                                        "Sherpa-ONNX",
                                        t.format("11 langs · %d installed", uiState.installedSherpaCount)
                                    )
                                ),
                                selected = activeTab,
                                onSelect = { activeTab = it }
                            )
                            EngineActivationStrip(
                                activeTab = activeTab,
                                currentBackend = settings.sttBackend,
                                onSwitchEngine = { target ->
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onActivateBackend(target, null)
                                }
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    confirmDelete?.let { target ->
        val (name, sizeMb) = when (target) {
            is DeleteTarget.TinyPack -> target.pack.displayName to target.pack.downloadSizeMb
            is DeleteTarget.Sherpa -> target.model.displayName to target.model.totalSizeMb
        }
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(t["Uninstall model?"]) },
            text = {
                Text(
                    t.format(
                        "Remove %s (~%d MB)? You can re-download it anytime.",
                        name,
                        sizeMb
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        when (target) {
                            is DeleteTarget.TinyPack -> onDeleteTiny(target.pack)
                            is DeleteTarget.Sherpa -> onDeleteSherpa(target.model)
                        }
                        confirmDelete = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(t["Delete"], color = palette.liveRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmDelete = null },
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(t["Cancel"])
                }
            }
        )
    }
}

@Composable
private fun ActiveEngineSummaryCard(
    uiState: MainUiState,
    sourceDisplayName: String,
    onDownloadRecommendedTiny: (TinyAsrPack) -> Unit,
    onDownloadRecommendedSherpa: (SherpaModel) -> Unit
) {
    val t = LocalUiStrings.current
    val haptic = LocalHapticFeedback.current
    val settings = uiState.settings

    val engineName = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> t["On-Device TinyASR"]
        SttBackend.LOCAL_SHERPA -> t["On-Device Sherpa"]
        SttBackend.ANDROID_BUILT_IN -> t["Android Built-in"]
        SttBackend.REMOTE_WHISPER -> t["Remote Whisper"]
    }

    val heroBrush = Brush.linearGradient(
        colors = listOf(
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.surfaceContainer
        )
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(heroBrush)
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    Icon(
                        imageVector = if (settings.sttBackend == SttBackend.LOCAL_TINYASR) {
                            Icons.Default.AutoAwesome
                        } else {
                            Icons.Default.GraphicEq
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = engineName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (settings.sttBackend.isOnDevice) {
                    ModelReadinessBadge(
                        installed = uiState.hasActiveOnDeviceModel,
                        installedLabel = t["Ready"],
                        needsDownloadLabel = t["Download"]
                    )
                }
            }

            Text(
                text = when {
                    !settings.sttBackend.isOnDevice ->
                        t["Using cloud or system recognition. Switch to TinyASR or Sherpa-ONNX below for 100% offline captions."]
                    uiState.hasActiveOnDeviceModel ->
                        t.format(
                            "Active for %s: %s",
                            sourceDisplayName,
                            uiState.activeOnDeviceModelName.orEmpty()
                        )
                    else ->
                        t.format(
                            "No offline pack installed yet for %s. Download it in one tap below.",
                            sourceDisplayName
                        )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Quick 1-tap CTA when active source language is missing its offline pack (spends the 1 primary accent!)
            if (settings.sttBackend == SttBackend.LOCAL_TINYASR && !uiState.hasActiveOnDeviceModel) {
                val needed = uiState.tinyAsrNeededPack
                val st = needed?.let { uiState.tinyAsrModels[it.id] }
                if (needed != null && st?.downloading != true) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDownloadRecommendedTiny(needed)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(AppSpacing.xs))
                        Text(
                            text = t.format("Download %s (~%d MB)", sourceDisplayName, needed.downloadSizeMb),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            } else if (settings.sttBackend == SttBackend.LOCAL_SHERPA && !uiState.hasActiveOnDeviceModel) {
                val needed = uiState.sherpaNeededModel
                val st = needed?.let { uiState.sherpaModels[it.id] }
                if (needed != null && st?.downloading != true) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onDownloadRecommendedSherpa(needed)
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(AppSpacing.xs))
                        Text(
                            text = t.format("Download %s (~%d MB)", sourceDisplayName, needed.totalSizeMb),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EngineActivationStrip(
    activeTab: ModelCatalogTab,
    currentBackend: SttBackend,
    onSwitchEngine: (SttBackend) -> Unit
) {
    val t = LocalUiStrings.current
    val tabBackend = if (activeTab == ModelCatalogTab.TINYASR) SttBackend.LOCAL_TINYASR else SttBackend.LOCAL_SHERPA
    val isCurrent = currentBackend == tabBackend

    AnimatedVisibility(visible = !isCurrent) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Text(
                    text = if (tabBackend == SttBackend.LOCAL_TINYASR) {
                        t["Browsing TinyASR packs (compact ~34 MB, 75+ languages)."]
                    } else {
                        t["Browsing Sherpa-ONNX packs (classic streaming & bilingual ZH+EN)."]
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { onSwitchEngine(tabBackend) },
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(t["Use engine"], style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun ModelCatalogListPane(
    activeTab: ModelCatalogTab,
    uiState: MainUiState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    tinyFilter: TinyFilter,
    onTinyFilterChange: (TinyFilter) -> Unit,
    sherpaFilter: SherpaFilter,
    onSherpaFilterChange: (SherpaFilter) -> Unit,
    filteredTinyPacks: List<TinyAsrPack>,
    filteredSherpaModels: List<SherpaModel>,
    sourceBase: String,
    onDownloadTiny: (TinyAsrPack) -> Unit,
    onCancelTiny: (TinyAsrPack) -> Unit,
    onRequestDeleteTiny: (TinyAsrPack) -> Unit,
    onUseTiny: (TinyAsrPack) -> Unit,
    onDownloadSherpa: (SherpaModel) -> Unit,
    onCancelSherpa: (SherpaModel) -> Unit,
    onRequestDeleteSherpa: (SherpaModel) -> Unit,
    onUseSherpa: (SherpaModel) -> Unit,
    headerContent: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier
) {
    val t = LocalUiStrings.current

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            horizontal = if (headerContent != null) AppSpacing.md else 0.dp,
            vertical = AppSpacing.sm
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.segmentedGap)
    ) {
        if (headerContent != null) {
            item(key = "compact_header") {
                headerContent()
                Spacer(Modifier.height(AppSpacing.sm))
            }
        }

        // Search bar + filter chips
        item(key = "search_and_filters") {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(t["Search language, code, or region…"]) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.size(AppSpacing.minTouchTarget)
                            ) {
                                Icon(Icons.Default.Close, contentDescription = t["Clear"])
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                ) {
                    if (activeTab == ModelCatalogTab.TINYASR) {
                        val filters = listOf(
                            TinyFilter.ALL to t["All"],
                            TinyFilter.RECOMMENDED to t["Popular"],
                            TinyFilter.INSTALLED to t["Installed"],
                            TinyFilter.EAST_SE_ASIA to t["East & SE Asia"],
                            TinyFilter.SOUTH_ASIA to t["South Asia"],
                            TinyFilter.EUROPE to t["Europe"],
                            TinyFilter.MIDDLE_EAST_AFRICA to t["Middle East & Africa"],
                            TinyFilter.CENTRAL_ASIA to t["Central Asia"]
                        )
                        filters.forEach { (filter, label) ->
                            val selected = tinyFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onTinyFilterChange(filter) },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    } else {
                        val filters = listOf(
                            SherpaFilter.ALL to t["All"],
                            SherpaFilter.INSTALLED to t["Installed"]
                        )
                        filters.forEach { (filter, label) ->
                            val selected = sherpaFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onSherpaFilterChange(filter) },
                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(AppSpacing.xs))
        }

        if (activeTab == ModelCatalogTab.TINYASR) {
            // Shared Silero VAD dependency status strip
            item(key = "tiny_vad_strip") {
                val palette = LocalStudioPalette.current
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = null,
                            tint = if (uiState.tinyAsrVadInstalled) palette.readyGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = t["Silero VAD voice detector (shared · 1.9 MB)"],
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (uiState.tinyAsrVadInstalled) {
                                    t["Installed once and shared across all TinyASR packs."]
                                } else {
                                    t["Downloads automatically with your first TinyASR language pack."]
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (uiState.tinyAsrVadInstalled) {
                            TonalPill(
                                text = t["Ready"],
                                containerColor = palette.readyGreenContainer,
                                contentColor = palette.readyGreen
                            )
                        }
                    }
                }
                Spacer(Modifier.height(AppSpacing.sm))
            }

            item(key = "tiny_heading") {
                ExpressiveSectionHeading(
                    title = t.format("TinyASR language packs (%d)", filteredTinyPacks.size)
                )
            }

            if (filteredTinyPacks.isEmpty()) {
                item(key = "tiny_empty") {
                    EmptyFilterCard(
                        message = t["No speech packs match this filter. Try clearing your search."],
                        resetLabel = t["Reset filters"],
                        onReset = {
                            onSearchQueryChange("")
                            onTinyFilterChange(TinyFilter.ALL)
                        }
                    )
                }
            } else {
                itemsIndexed(filteredTinyPacks, key = { _, p -> "tiny_${p.id}" }) { index, pack ->
                    val state = uiState.tinyAsrModels[pack.id] ?: TinyAsrModelState()
                    val isActivePack = uiState.settings.sttBackend == SttBackend.LOCAL_TINYASR &&
                        uiState.tinyAsrActivePack?.id == pack.id
                    val matchesSource = sourceBase in pack.baseCodes
                    TinyAsrPackItemCard(
                        pack = pack,
                        state = state,
                        isActivePack = isActivePack,
                        matchesSource = matchesSource,
                        position = segmentedPositionFor(index, filteredTinyPacks.size),
                        onDownload = { onDownloadTiny(pack) },
                        onCancel = { onCancelTiny(pack) },
                        onDelete = { onRequestDeleteTiny(pack) },
                        onUse = { onUseTiny(pack) }
                    )
                }
            }
        } else {
            item(key = "sherpa_heading") {
                ExpressiveSectionHeading(
                    title = t.format("Sherpa-ONNX streaming packs (%d)", filteredSherpaModels.size)
                )
            }

            if (filteredSherpaModels.isEmpty()) {
                item(key = "sherpa_empty") {
                    EmptyFilterCard(
                        message = t["No speech packs match this filter. Try clearing your search."],
                        resetLabel = t["Reset filters"],
                        onReset = {
                            onSearchQueryChange("")
                            onSherpaFilterChange(SherpaFilter.ALL)
                        }
                    )
                }
            } else {
                itemsIndexed(filteredSherpaModels, key = { _, m -> "sherpa_${m.id}" }) { index, model ->
                    val state = uiState.sherpaModels[model.id] ?: SherpaModelState()
                    val isActiveModel = uiState.settings.sttBackend == SttBackend.LOCAL_SHERPA &&
                        uiState.sherpaActiveModel?.id == model.id
                    val matchesSource = sourceBase in model.languages
                    SherpaModelItemCard(
                        model = model,
                        state = state,
                        isActiveModel = isActiveModel,
                        matchesSource = matchesSource,
                        position = segmentedPositionFor(index, filteredSherpaModels.size),
                        onDownload = { onDownloadSherpa(model) },
                        onCancel = { onCancelSherpa(model) },
                        onDelete = { onRequestDeleteSherpa(model) },
                        onUse = { onUseSherpa(model) }
                    )
                }
            }
        }

        item(key = "bottom_footer_space") {
            Spacer(Modifier.height(AppSpacing.xl))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TinyAsrPackItemCard(
    pack: TinyAsrPack,
    state: TinyAsrModelState,
    isActivePack: Boolean,
    matchesSource: Boolean,
    position: SegmentedCardPosition,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onUse: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val haptic = LocalHapticFeedback.current

    ExpressiveSegmentedCard(
        position = position,
        containerColor = if (isActivePack) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (isActivePack) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
                ) {
                    Text(
                        text = pack.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (pack.description.isNotBlank()) {
                        Text(
                            text = pack.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(AppSpacing.xs))
                TonalPill(
                    text = "~${pack.downloadSizeMb} MB",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }

            // Language & capability metadata pills
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
            ) {
                if (isActivePack) {
                    TonalPill(
                        text = t["Active"],
                        containerColor = palette.readyGreenContainer,
                        contentColor = palette.readyGreen
                    )
                } else if (matchesSource) {
                    TonalPill(
                        text = t["Matches current language"],
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                if (pack.supportsEmbeddedPunctuation) {
                    TonalPill(
                        text = t["HD punctuation"],
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                val previewCodes = pack.baseCodes.take(5)
                previewCodes.forEach { code ->
                    TonalPill(
                        text = code.uppercase(Locale.US),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (pack.languages.size > previewCodes.size) {
                    TonalPill(
                        text = "+${pack.languages.size - previewCodes.size}",
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Download progress or action controls (all >= 48dp touch targets)
            when {
                state.downloading -> {
                    Spacer(Modifier.height(AppSpacing.xxs))
                    WavyDownloadProgressBar(progress = state.progress)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = t.format("Downloading… %d%%", (state.progress.coerceIn(0f, 1f) * 100).toInt()),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(t["Cancel"])
                        }
                    }
                }
                state.installed -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = t["Installed"],
                                tint = palette.readyGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = t["Installed"],
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.readyGreen
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            if (!isActivePack) {
                                FilledTonalButton(
                                    onClick = onUse,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                ) {
                                    Text(t["Use"], style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(AppSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = t["Delete"],
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDownload()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(AppSpacing.xs))
                            Text(
                                text = if (state.error != null) t["Retry"] else t["Download"],
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            if (!state.error.isNullOrBlank()) {
                Text(
                    text = state.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.liveRed
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SherpaModelItemCard(
    model: SherpaModel,
    state: SherpaModelState,
    isActiveModel: Boolean,
    matchesSource: Boolean,
    position: SegmentedCardPosition,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onUse: () -> Unit
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val haptic = LocalHapticFeedback.current

    ExpressiveSegmentedCard(
        position = position,
        containerColor = if (isActiveModel) {
            MaterialTheme.colorScheme.surfaceContainerHigh
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (isActiveModel) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (model.description.isNotBlank()) {
                        Text(
                            text = model.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.width(AppSpacing.xs))
                TonalPill(
                    text = "~${model.totalSizeMb} MB",
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
            ) {
                if (isActiveModel) {
                    TonalPill(
                        text = t["Active"],
                        containerColor = palette.readyGreenContainer,
                        contentColor = palette.readyGreen
                    )
                } else if (matchesSource) {
                    TonalPill(
                        text = t["Matches current language"],
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                model.languages.forEach { code ->
                    TonalPill(
                        text = code.uppercase(Locale.US),
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when {
                state.downloading -> {
                    Spacer(Modifier.height(AppSpacing.xxs))
                    WavyDownloadProgressBar(progress = state.progress)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = t.format("Downloading… %d%%", (state.progress.coerceIn(0f, 1f) * 100).toInt()),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(
                            onClick = onCancel,
                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Text(t["Cancel"])
                        }
                    }
                }
                state.installed -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = t["Installed"],
                                tint = palette.readyGreen,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = t["Installed"],
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.readyGreen
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                        ) {
                            if (!isActiveModel) {
                                FilledTonalButton(
                                    onClick = onUse,
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                ) {
                                    Text(t["Use"], style = MaterialTheme.typography.labelLarge)
                                }
                            }
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.size(AppSpacing.minTouchTarget)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = t["Delete"],
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onDownload()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = AppSpacing.md, vertical = AppSpacing.xs),
                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(AppSpacing.xs))
                            Text(
                                text = if (state.error != null) t["Retry"] else t["Download"],
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            if (!state.error.isNullOrBlank()) {
                Text(
                    text = state.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.liveRed
                )
            }
        }
    }
}

@Composable
private fun EmptyFilterCard(
    message: String,
    resetLabel: String,
    onReset: () -> Unit
) {
    ExpressiveSegmentedCard(
        position = SegmentedCardPosition.SINGLE,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Icon(
                imageVector = Icons.Default.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onReset,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
            ) {
                Text(resetLabel)
            }
        }
    }
}

@MultiThemePreviews
@Composable
private fun ModelManagerScreenPreview() {
    LiveSubProTheme {
        ModelManagerContent(
            uiState = MainUiState(
                settings = CaptionSettings(
                    sttBackend = SttBackend.LOCAL_TINYASR,
                    sourceLanguageCode = "bn"
                ),
                tinyAsrModels = mapOf(
                    "en" to TinyAsrModelState(installed = true),
                    "bn" to TinyAsrModelState(downloading = true, progress = 0.64f)
                ),
                tinyAsrVadInstalled = true,
                tinyAsrNeededPack = TinyAsrModelCatalog.BN,
                installedModelsBytes = 60_000_000L
            ),
            onBack = {},
            onActivateBackend = { _, _ -> },
            onDownloadTiny = {},
            onCancelTiny = {},
            onDeleteTiny = {},
            onDownloadSherpa = {},
            onCancelSherpa = {},
            onDeleteSherpa = {}
        )
    }
}
