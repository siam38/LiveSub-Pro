package com.siam38.livesubpro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siam38.livesubpro.R
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.ui.components.ConnectedToggleGroup
import com.siam38.livesubpro.ui.components.EngineChoiceCard
import com.siam38.livesubpro.ui.components.ExpressiveSectionHeading
import com.siam38.livesubpro.ui.components.ExpressiveSegmentedCard
import com.siam38.livesubpro.ui.components.LanguagePickerDialog
import com.siam38.livesubpro.ui.components.MultiThemePreviews
import com.siam38.livesubpro.ui.components.RestrictedSettingsGuideCard
import com.siam38.livesubpro.ui.components.SegmentedCardPosition
import com.siam38.livesubpro.ui.components.TonalPill
import com.siam38.livesubpro.ui.components.WavyDownloadProgressBar
import com.siam38.livesubpro.ui.l10n.BuiltInUiTranslations
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository.UiLocalizationStage
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing
import com.siam38.livesubpro.ui.theme.LiveSubProTheme
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import java.util.Locale

private const val TOTAL_ONBOARDING_STEPS = 4

@Composable
fun OnboardingScreen(
    viewModel: MainViewModel,
    onRequestAudioPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val ctx = LocalContext.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    OnboardingScreenContent(
        uiState = uiState,
        onSelectUiLanguage = { viewModel.updateUiLanguage(it) },
        onSelectTranslationEnabled = { viewModel.updateTranslationEnabled(it) },
        onSelectSource = { viewModel.updateSource(it) },
        onSelectTarget = { viewModel.updateTarget(it) },
        onSwapLanguages = { viewModel.swapLanguages() },
        onSelectBackend = { viewModel.updateSttBackend(it) },
        onRequestAudioPermission = onRequestAudioPermission,
        onOpenOverlaySettings = onOpenOverlaySettings,
        onOpenAppInfo = { viewModel.openAppInfoSettings(ctx) },
        onDownloadTinyAsr = { viewModel.downloadTinyAsrPack(it) },
        onCancelTinyAsr = { viewModel.cancelTinyAsrDownload(it) },
        onDownloadSherpa = { viewModel.downloadSherpaModel(it) },
        onCancelSherpa = { viewModel.cancelSherpaModelDownload(it) },
        onComplete = { viewModel.completeOnboarding(uiState.uiLanguageCode) },
        modifier = modifier
    )
}

@Composable
internal fun OnboardingScreenContent(
    uiState: MainUiState,
    onSelectUiLanguage: (String) -> Unit,
    onSelectTranslationEnabled: (Boolean) -> Unit,
    onSelectSource: (String) -> Unit,
    onSelectTarget: (String) -> Unit,
    onSwapLanguages: () -> Unit,
    onSelectBackend: (SttBackend) -> Unit,
    onRequestAudioPermission: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onOpenAppInfo: () -> Unit,
    onDownloadTinyAsr: (com.siam38.livesubpro.speech.TinyAsrPack) -> Unit,
    onCancelTinyAsr: (com.siam38.livesubpro.speech.TinyAsrPack) -> Unit,
    onDownloadSherpa: (com.siam38.livesubpro.speech.SherpaModel) -> Unit,
    onCancelSherpa: (com.siam38.livesubpro.speech.SherpaModel) -> Unit,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val haptic = LocalHapticFeedback.current

    var step by rememberSaveable { mutableIntStateOf(0) }
    var showUiLangPicker by remember { mutableStateOf(false) }
    var showSourcePicker by remember { mutableStateOf(false) }
    var showTargetPicker by remember { mutableStateOf(false) }
    var showOtherEngines by rememberSaveable { mutableStateOf(false) }
    var swapRotationTarget by remember { mutableFloatStateOf(0f) }
    val swapRotation by animateFloatAsState(
        targetValue = swapRotationTarget,
        animationSpec = AppMotion.spatialSpring(),
        label = "swapRotation"
    )

    val settings = uiState.settings
    val sourceName = uiState.availableSourceLanguages
        .firstOrNull { it.code.equals(settings.sourceLanguageCode, ignoreCase = true) }?.name
        ?: TinyAsrModelCatalog.displayNameForCode(settings.sourceLanguageCode)
    val targetName = uiState.availableTargetLanguages
        .firstOrNull { it.code.equals(settings.targetLanguageCode, ignoreCase = true) }?.name
        ?: settings.targetLanguageCode.uppercase(Locale.US)

    val canSwap = when (settings.sttBackend) {
        SttBackend.LOCAL_TINYASR -> TinyAsrModelCatalog.defaultFor(settings.targetLanguageCode) != null
        SttBackend.LOCAL_SHERPA -> SherpaModelCatalog.defaultFor(settings.targetLanguageCode) != null
        else -> true
    }

    val isSystemLang = uiState.uiLanguageCode.equals(UiLocalizationRepository.SYSTEM_LANGUAGE_CODE, ignoreCase = true)
    val resolvedUiLangName = BuiltInUiTranslations.displayNameFor(uiState.resolvedUiLanguageCode)
    val uiLangTrailing = if (isSystemLang) t["System default"] else resolvedUiLangName
    val uiLangSub = when {
        isSystemLang -> t.format("Following device language (%s)", resolvedUiLangName)
        uiState.uiLanguageIsBuiltIn -> t["Built-in native translation"]
        else -> t["Machine-translated interface"]
    }

    val tinyPackForSource = TinyAsrModelCatalog.defaultFor(settings.sourceLanguageCode)
    val sherpaModelForSource = SherpaModelCatalog.defaultFor(settings.sourceLanguageCode)

    val modelInstalled = uiState.hasActiveOnDeviceModel

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = AppSpacing.maxSinglePaneWidth)
                .fillMaxSize()
                .padding(horizontal = AppSpacing.lg, vertical = AppSpacing.md)
        ) {
            // Expressive 4-step segmented progress indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(TOTAL_ONBOARDING_STEPS) { idx ->
                    val segColor by animateColorAsState(
                        targetValue = when {
                            idx < step -> MaterialTheme.colorScheme.primary
                            idx == step -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                        animationSpec = AppMotion.effectsSpring(),
                        label = "stepSegColor"
                    )
                    Box(
                        modifier = Modifier
                            .weight(if (idx == step) 1.5f else 1f)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(segColor)
                    )
                }
            }

            Spacer(Modifier.height(AppSpacing.lg))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    val forward = targetState >= initialState
                    val slideIn = slideInHorizontally(animationSpec = AppMotion.spatialSpring()) { full ->
                        if (forward) full / 4 else -full / 4
                    } + fadeIn(animationSpec = AppMotion.effectsSpring())
                    val slideOut = slideOutHorizontally(animationSpec = AppMotion.snappySpatial()) { full ->
                        if (forward) -full / 4 else full / 4
                    } + fadeOut(animationSpec = AppMotion.effectsSpring())
                    slideIn togetherWith slideOut
                },
                label = "onboardingStepContent",
                modifier = Modifier.weight(1f)
            ) { activeStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
                ) {
                    when (activeStep) {
                        0 -> {
                            // Sculptural brand hero halo (non-flat studio surface treatment)
                            val haloColors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.background
                            )
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.radialGradient(haloColors)),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_brand_mark),
                                    contentDescription = t["LiveSub Pro"],
                                    modifier = Modifier.size(56.dp)
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                                Text(
                                    text = t["LiveSub Pro"],
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = t["Real-time on-device live captions and translation over any video, stream, or call — fully private with zero analytics."],
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Interface language card
                            ExpressiveSegmentedCard(
                                position = SegmentedCardPosition.SINGLE,
                                onClick = { showUiLangPicker = true }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                        .padding(AppSpacing.md),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(MaterialTheme.colorScheme.secondaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Translate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(AppSpacing.sm))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = t["App language"],
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = uiLangSub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(Modifier.width(AppSpacing.xs))
                                    TonalPill(
                                        text = uiLangTrailing,
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        contentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (uiState.uiLocalizationBusy) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = AppSpacing.md,
                                                end = AppSpacing.md,
                                                bottom = AppSpacing.md
                                            ),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                                    ) {
                                        val stageLabel = when (uiState.uiLocalizationStage) {
                                            UiLocalizationStage.DOWNLOADING -> t["Downloading translation model…"]
                                            UiLocalizationStage.TRANSLATING -> if (uiState.uiLocalizationTotal > 0) {
                                                t.format(
                                                    "Translating the interface… (%d/%d)",
                                                    uiState.uiLocalizationTranslated,
                                                    uiState.uiLocalizationTotal
                                                )
                                            } else t["Translating the interface…"]
                                        }
                                        Text(
                                            text = stageLabel,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                                ExpressiveSectionHeading(title = t["Mode & Languages"])
                                ConnectedToggleGroup(
                                    options = listOf(
                                        Triple(true, t["Translate"], null),
                                        Triple(false, t["Captions Only"], null)
                                    ),
                                    selected = settings.translationEnabled,
                                    onSelect = onSelectTranslationEnabled
                                )
                                ExpressiveSegmentedCard(position = SegmentedCardPosition.SINGLE) {
                                    if (settings.translationEnabled) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(AppSpacing.sm),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(role = Role.Button) { showSourcePicker = true }
                                                    .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = t["Source (spoken)"],
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = sourceName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    swapRotationTarget += 180f
                                                    onSwapLanguages()
                                                },
                                                enabled = canSwap,
                                                modifier = Modifier
                                                    .size(AppSpacing.minTouchTarget)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.SwapHoriz,
                                                    contentDescription = t["Swap"],
                                                    tint = if (canSwap) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                                    modifier = Modifier
                                                        .size(20.dp)
                                                        .rotate(swapRotation)
                                                )
                                            }
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(role = Role.Button) { showTargetPicker = true }
                                                    .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                                                horizontalAlignment = Alignment.End,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = t["Target (translation)"],
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = targetName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                                .clickable(role = Role.Button) { showSourcePicker = true }
                                                .padding(AppSpacing.md),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = t["Spoken language"],
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = t["Direct live captions · no translation"],
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            TonalPill(
                                                text = sourceName,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            // Dedicated friendly first-launch Speech Engine selector
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                                Text(
                                    text = t["Choose Speech Engine"],
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = t["Both offline engines coexist on your phone — pick your favorite now and switch anytime in Speech Models."],
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            // Smart language match hint
                            val smartMatchNote = when {
                                tinyPackForSource != null && sherpaModelForSource == null ->
                                    t.format(
                                        "TinyASR supports %s offline (~%d MB). Sherpa-ONNX does not have an offline pack for %s.",
                                        sourceName,
                                        tinyPackForSource.downloadSizeMb,
                                        sourceName
                                    )
                                settings.sourceLanguageCode.equals("zh", ignoreCase = true) ->
                                    t["Tip: TinyASR gives a lightweight 37 MB Mandarin pack; Sherpa-ONNX also offers a bilingual Chinese+English code-switching model."]
                                else -> null
                            }
                            if (smartMatchNote != null) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = smartMatchNote,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(AppSpacing.md)
                                    )
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.segmentedGap)) {
                                EngineChoiceCard(
                                    title = t["On-Device TinyASR"],
                                    subtitle = t["Telegram's ultra-compact neural ASR with native punctuation and smart glossary biasing."],
                                    icon = Icons.Default.AutoAwesome,
                                    highlights = listOf(
                                        t["75+ languages"],
                                        t["~30–39 MB / pack"],
                                        t["System Audio & Mic"]
                                    ),
                                    recommendedBadge = t["Recommended"],
                                    statusNote = tinyPackForSource?.let {
                                        t.format("Match for %s: %s (~%d MB)", sourceName, it.displayName, it.downloadSizeMb)
                                    },
                                    selected = settings.sttBackend == SttBackend.LOCAL_TINYASR,
                                    position = SegmentedCardPosition.TOP,
                                    onSelect = { onSelectBackend(SttBackend.LOCAL_TINYASR) }
                                )

                                EngineChoiceCard(
                                    title = t["On-Device Sherpa"],
                                    subtitle = t["Classic Zipformer & Paraformer streaming engine with bilingual Chinese + English code-switching."],
                                    icon = Icons.Default.GraphicEq,
                                    highlights = listOf(
                                        t["11 core languages"],
                                        t["~73–339 MB / pack"],
                                        t["Bilingual ZH+EN"]
                                    ),
                                    statusNote = sherpaModelForSource?.let {
                                        t.format("Match for %s: %s (~%d MB)", sourceName, it.displayName, it.totalSizeMb)
                                    },
                                    selected = settings.sttBackend == SttBackend.LOCAL_SHERPA,
                                    position = SegmentedCardPosition.BOTTOM,
                                    onSelect = { onSelectBackend(SttBackend.LOCAL_SHERPA) }
                                )
                            }

                            // Collapsible zero-download / remote options
                            ExpressiveSegmentedCard(
                                position = SegmentedCardPosition.SINGLE,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                onClick = { showOtherEngines = !showOtherEngines }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                        .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudQueue,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(Modifier.width(AppSpacing.sm))
                                    Text(
                                        text = t["Other options (Android Built-in / Remote Whisper)"],
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Icon(
                                        imageVector = if (showOtherEngines) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                AnimatedVisibility(visible = showOtherEngines) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(
                                                start = AppSpacing.sm,
                                                end = AppSpacing.sm,
                                                bottom = AppSpacing.sm
                                            ),
                                        verticalArrangement = Arrangement.spacedBy(AppSpacing.segmentedGap)
                                    ) {
                                        EngineChoiceCard(
                                            title = t["Android Built-in"],
                                            subtitle = t["Uses Android's built-in speech recognizer (switches audio source to Microphone)"],
                                            icon = Icons.Default.Mic,
                                            highlights = listOf(t["Zero model download"], t["Microphone"]),
                                            selected = settings.sttBackend == SttBackend.ANDROID_BUILT_IN,
                                            position = SegmentedCardPosition.TOP,
                                            onSelect = { onSelectBackend(SttBackend.ANDROID_BUILT_IN) }
                                        )
                                        EngineChoiceCard(
                                            title = t["Remote Whisper"],
                                            subtitle = t["Streams captured audio to your own self-hosted Whisper HTTP endpoint"],
                                            icon = Icons.Default.CloudQueue,
                                            highlights = listOf(t["Self-hosted server"], t["System Audio & Mic"]),
                                            selected = settings.sttBackend == SttBackend.REMOTE_WHISPER,
                                            position = SegmentedCardPosition.BOTTOM,
                                            onSelect = { onSelectBackend(SttBackend.REMOTE_WHISPER) }
                                        )
                                    }
                                }
                            }
                        }

                        2 -> {
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                                Text(
                                    text = t["Permissions"],
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = t["Android requires two permissions to capture audio and float broadcast subtitles over other apps."],
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.segmentedGap)) {
                                OnboardingPermissionRow(
                                    title = t["Display over other apps"],
                                    subtitle = if (uiState.overlayPermissionGranted) t["Granted"] else t["Allows floating captions above video players"],
                                    icon = Icons.Default.Layers,
                                    granted = uiState.overlayPermissionGranted,
                                    grantLabel = t["Grant"],
                                    grantedLabel = t["Granted"],
                                    position = SegmentedCardPosition.TOP,
                                    onClick = if (uiState.overlayPermissionGranted) null else onOpenOverlaySettings
                                )
                                OnboardingPermissionRow(
                                    title = t["Microphone"],
                                    subtitle = if (uiState.micPermissionGranted) t["Granted"] else t["Required by Android for both System Audio and Mic capture"],
                                    icon = Icons.Default.Mic,
                                    granted = uiState.micPermissionGranted,
                                    grantLabel = t["Grant"],
                                    grantedLabel = t["Granted"],
                                    position = SegmentedCardPosition.BOTTOM,
                                    onClick = if (uiState.micPermissionGranted) null else onRequestAudioPermission
                                )
                            }

                            if (!uiState.overlayPermissionGranted) {
                                RestrictedSettingsGuideCard(
                                    onOpenOverlaySettings = onOpenOverlaySettings,
                                    onOpenAppInfo = onOpenAppInfo
                                )
                            }
                        }

                        else -> {
                            // Step 3: Download the recommended offline model pack for the chosen engine + language
                            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                                Text(
                                    text = t["Offline Speech Model"],
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.semantics { heading() }
                                )
                                Text(
                                    text = t.format(
                                        "Download the %s neural model once to transcribe completely offline, or skip and download later from Tools.",
                                        sourceName
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            when (settings.sttBackend) {
                                SttBackend.LOCAL_TINYASR -> {
                                    val pack = uiState.tinyAsrNeededPack
                                    val packState = pack?.let { uiState.tinyAsrModels[it.id] }
                                    val isInstalled = uiState.tinyAsrActivePack != null
                                    if (pack != null) {
                                        OnboardingPackDownloadCard(
                                            engineBadge = t["On-Device TinyASR"],
                                            packName = pack.displayName,
                                            packDescription = pack.description,
                                            sizeText = if (uiState.tinyAsrVadInstalled) {
                                                t.format("Size: ~%d MB · Fully offline after download", pack.downloadSizeMb)
                                            } else {
                                                t.format("Size: ~%d MB (+ 1.9 MB Silero VAD once) · Offline", pack.downloadSizeMb)
                                            },
                                            downloadButtonText = t.format("Download %s (~%d MB)", sourceName, pack.downloadSizeMb),
                                            installed = isInstalled,
                                            downloading = packState?.downloading == true,
                                            progress = packState?.progress ?: 0f,
                                            error = packState?.error,
                                            onDownload = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onDownloadTinyAsr(pack)
                                            },
                                            onCancel = { onCancelTinyAsr(pack) },
                                            cancelLabel = t["Cancel"],
                                            readyLabel = t["Installed"]
                                        )
                                    } else {
                                        OnboardingNoModelNeededCard(
                                            message = t["No on-device model is required for your current configuration. You can download models anytime from Tools → Speech Models."]
                                        )
                                    }
                                    if (sherpaModelForSource != null) {
                                        TextButton(
                                            onClick = { onSelectBackend(SttBackend.LOCAL_SHERPA) },
                                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                        ) {
                                            Text(t.format("Prefer Sherpa-ONNX instead (~%d MB)?", sherpaModelForSource.totalSizeMb))
                                        }
                                    }
                                }

                                SttBackend.LOCAL_SHERPA -> {
                                    val model = uiState.sherpaNeededModel
                                    val modelState = model?.let { uiState.sherpaModels[it.id] }
                                    val isInstalled = uiState.sherpaActiveModel != null
                                    if (model != null) {
                                        OnboardingPackDownloadCard(
                                            engineBadge = t["On-Device Sherpa"],
                                            packName = model.displayName,
                                            packDescription = model.description,
                                            sizeText = t.format(
                                                "Size: ~%d MB · Fully offline after download",
                                                model.totalSizeMb
                                            ),
                                            downloadButtonText = t.format("Download %s (~%d MB)", sourceName, model.totalSizeMb),
                                            installed = isInstalled,
                                            downloading = modelState?.downloading == true,
                                            progress = modelState?.progress ?: 0f,
                                            error = modelState?.error,
                                            onDownload = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onDownloadSherpa(model)
                                            },
                                            onCancel = { onCancelSherpa(model) },
                                            cancelLabel = t["Cancel"],
                                            readyLabel = t["Installed"]
                                        )
                                    } else {
                                        OnboardingNoModelNeededCard(
                                            message = t["No on-device model is required for your current configuration. You can download models anytime from Tools → Speech Models."]
                                        )
                                    }
                                    if (tinyPackForSource != null) {
                                        TextButton(
                                            onClick = { onSelectBackend(SttBackend.LOCAL_TINYASR) },
                                            modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                        ) {
                                            Text(t.format("Want a smaller download? Try TinyASR (~%d MB)", tinyPackForSource.downloadSizeMb))
                                        }
                                    }
                                }

                                else -> {
                                    OnboardingNoModelNeededCard(
                                        message = t["No on-device model is required for your current configuration. You can download models anytime from Tools → Speech Models."]
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(AppSpacing.md))
                }
            }

            Spacer(Modifier.height(AppSpacing.sm))

            // Ergonomic bottom action bar (48dp+ touch targets)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    TextButton(
                        onClick = { step -= 1 },
                        modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                    ) {
                        Text(t["Back"])
                    }
                } else {
                    TextButton(
                        onClick = onComplete,
                        modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                    ) {
                        Text(t["Skip"])
                    }
                }

                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (step < TOTAL_ONBOARDING_STEPS - 1) {
                            step += 1
                        } else {
                            onComplete()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = AppSpacing.lg, vertical = AppSpacing.sm),
                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Text(
                        text = when {
                            step < TOTAL_ONBOARDING_STEPS - 1 -> t["Continue"]
                            modelInstalled || !settings.sttBackend.isOnDevice -> t["Get started"]
                            else -> t["Download later"]
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }

    if (showUiLangPicker) {
        val pickerLanguages = remember(t, uiState.resolvedUiLanguageCode) {
            BuiltInUiTranslations.buildPickerLanguages(t, uiState.resolvedUiLanguageCode)
        }
        LanguagePickerDialog(
            title = t["App language"],
            languages = pickerLanguages,
            selectedCode = uiState.uiLanguageCode,
            installedBadgeCodes = BuiltInUiTranslations.SUPPORTED_CODES,
            badgeLabel = t["Instant"],
            onSelect = { onSelectUiLanguage(it) },
            onDismiss = { showUiLangPicker = false }
        )
    }

    if (showSourcePicker) {
        LanguagePickerDialog(
            title = t["Source (spoken)"],
            languages = uiState.availableSourceLanguages,
            selectedCode = settings.sourceLanguageCode,
            onSelect = { onSelectSource(it) },
            onDismiss = { showSourcePicker = false }
        )
    }

    if (showTargetPicker) {
        LanguagePickerDialog(
            title = t["Target (translation)"],
            languages = uiState.availableTargetLanguages,
            selectedCode = settings.targetLanguageCode,
            onSelect = { onSelectTarget(it) },
            onDismiss = { showTargetPicker = false }
        )
    }
}

@Composable
private fun OnboardingPermissionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    granted: Boolean,
    grantLabel: String,
    grantedLabel: String,
    position: SegmentedCardPosition,
    onClick: (() -> Unit)?
) {
    val palette = LocalStudioPalette.current
    ExpressiveSegmentedCard(
        position = position,
        containerColor = if (granted) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 64.dp)
                .padding(AppSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (granted) palette.readyGreenContainer
                        else MaterialTheme.colorScheme.secondaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (granted) palette.readyGreen else MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(AppSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(AppSpacing.xs))
            TonalPill(
                text = if (granted) grantedLabel else grantLabel,
                containerColor = if (granted) palette.readyGreenContainer else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (granted) palette.readyGreen else MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun OnboardingPackDownloadCard(
    engineBadge: String,
    packName: String,
    packDescription: String,
    sizeText: String,
    downloadButtonText: String,
    installed: Boolean,
    downloading: Boolean,
    progress: Float,
    error: String?,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    cancelLabel: String,
    readyLabel: String
) {
    val palette = LocalStudioPalette.current
    ExpressiveSegmentedCard(
        position = SegmentedCardPosition.SINGLE,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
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
                TonalPill(
                    text = engineBadge,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (installed) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.xxs)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = readyLabel,
                            tint = palette.readyGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = readyLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.readyGreen
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xxs)) {
                Text(
                    text = packName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (packDescription.isNotBlank()) {
                    Text(
                        text = packDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = sizeText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (downloading) {
                WavyDownloadProgressBar(progress = progress)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${(progress.coerceIn(0f, 1f) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                    ) {
                        Text(cancelLabel)
                    }
                }
            } else if (!installed) {
                FilledTonalButton(
                    onClick = onDownload,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(AppSpacing.xs))
                    Text(downloadButtonText, style = MaterialTheme.typography.labelLarge)
                }
            }

            if (!error.isNullOrBlank()) {
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.liveRed
                )
            }
        }
    }
}

@Composable
private fun OnboardingNoModelNeededCard(message: String) {
    ExpressiveSegmentedCard(
        position = SegmentedCardPosition.SINGLE,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(AppSpacing.md)
        )
    }
}

@MultiThemePreviews
@Composable
private fun OnboardingScreenPreview() {
    LiveSubProTheme {
        OnboardingScreenContent(
            uiState = MainUiState(
                settings = com.siam38.livesubpro.settings.CaptionSettings(
                    sttBackend = SttBackend.LOCAL_TINYASR,
                    sourceLanguageCode = "bn",
                    targetLanguageCode = "en"
                ),
                tinyAsrNeededPack = TinyAsrModelCatalog.BN
            ),
            onSelectUiLanguage = {},
            onSelectTranslationEnabled = {},
            onSelectSource = {},
            onSelectTarget = {},
            onSwapLanguages = {},
            onSelectBackend = {},
            onRequestAudioPermission = {},
            onOpenOverlaySettings = {},
            onOpenAppInfo = {},
            onDownloadTinyAsr = {},
            onCancelTinyAsr = {},
            onDownloadSherpa = {},
            onCancelSherpa = {},
            onComplete = {}
        )
    }
}
