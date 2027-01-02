package com.siam38.livesubpro.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.ui.components.LocalBottomDockPadding
import com.siam38.livesubpro.ui.components.elasticPress
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.screens.LiveScreen
import com.siam38.livesubpro.ui.screens.ModelManagerScreen
import com.siam38.livesubpro.ui.screens.ModelsHubScreen
import com.siam38.livesubpro.ui.screens.OverlayStudioScreen
import com.siam38.livesubpro.ui.screens.SettingsScreen
import com.siam38.livesubpro.ui.screens.UpdateScreen
import com.siam38.livesubpro.ui.theme.AppMotion
import com.siam38.livesubpro.ui.theme.AppSpacing

private enum class SubRoute { NONE, MODELS, UPDATER, TUTORIAL }

private data class NavTabSpec(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onRequestAudioPermission: () -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onOpenOverlaySettings: () -> Unit,
    onHistory: () -> Unit,
    openUpdaterSignal: Int = 0,
    selectedTab: Int? = null,
    onSelectTab: ((Int) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.state.collectAsStateWithLifecycle()
    val t = LocalUiStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current

    var localSelectedTab by rememberSaveable { mutableIntStateOf(0) }
    val activeTab = selectedTab ?: localSelectedTab
    val setActiveTab: (Int) -> Unit = { index ->
        if (onSelectTab != null) {
            onSelectTab(index)
        } else {
            localSelectedTab = index
        }
    }
    var subRoute by rememberSaveable { mutableStateOf(SubRoute.NONE) }

    LaunchedEffect(openUpdaterSignal) {
        if (openUpdaterSignal > 0) {
            subRoute = SubRoute.UPDATER
            viewModel.checkForUpdatesNow()
        }
    }

    LaunchedEffect(uiState.showTutorial) {
        if (uiState.showTutorial) {
            subRoute = SubRoute.TUTORIAL
            viewModel.closeTutorial()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Reorganized 4-tab layout: Live -> Models -> Overlay -> Settings
    val tabs = listOf(
        NavTabSpec(t["Live"], Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
        NavTabSpec(t["Models"], Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
        NavTabSpec(t["Overlay"], Icons.Filled.Subtitles, Icons.Outlined.Subtitles),
        NavTabSpec(t["Settings"], Icons.Filled.Settings, Icons.Outlined.Settings)
    )
    val hasUpdateBadge = uiState.visibleUpdate != null

    // Smooth spring depth transition between Main tabs shell and full-bleed sub-routes
    AnimatedContent(
        targetState = subRoute,
        transitionSpec = {
            if (targetState != SubRoute.NONE) {
                (slideInHorizontally(AppMotion.spatialSpring()) { it / 5 } +
                    fadeIn(AppMotion.effectsSpring()) +
                    scaleIn(initialScale = 0.98f, animationSpec = AppMotion.spatialSpring())) togetherWith
                    (slideOutHorizontally(AppMotion.snappySpatial()) { -it / 10 } +
                        fadeOut(AppMotion.effectsSpring()))
            } else {
                (slideInHorizontally(AppMotion.spatialSpring()) { -it / 10 } +
                    fadeIn(AppMotion.effectsSpring())) togetherWith
                    (slideOutHorizontally(AppMotion.snappySpatial()) { it / 5 } +
                        fadeOut(AppMotion.effectsSpring()))
            }
        },
        label = "subRouteTransition",
        modifier = modifier.fillMaxSize()
    ) { route ->
        when (route) {
            SubRoute.MODELS -> {
                ModelManagerScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onBack = { subRoute = SubRoute.NONE }
                )
            }
            SubRoute.UPDATER -> {
                UpdateScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onBack = { subRoute = SubRoute.NONE }
                )
            }
            SubRoute.TUTORIAL -> {
                TutorialScreen(
                    deviceSpecs = uiState.deviceSpecs,
                    onBack = { subRoute = SubRoute.NONE },
                    onOpenOverlaySettings = onOpenOverlaySettings,
                    onOpenAppInfo = { viewModel.openAppInfoSettings(context) }
                )
            }
            SubRoute.NONE -> {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useSideRail = maxWidth >= 600.dp
                    val expandedRail = maxWidth >= 860.dp

                    val tabContent: @Composable (Modifier) -> Unit = { contentMod ->
                        AnimatedContent(
                            targetState = activeTab,
                            transitionSpec = {
                                val forward = targetState >= initialState
                                val shift = if (forward) 28 else -28
                                (slideInHorizontally(AppMotion.spatialSpring()) { shift } +
                                    fadeIn(AppMotion.effectsSpring())) togetherWith
                                    (slideOutHorizontally(AppMotion.snappySpatial()) { -shift / 2 } +
                                        fadeOut(AppMotion.effectsSpring()))
                            },
                            label = "mainTabCrossfade",
                            modifier = contentMod
                        ) { tabIndex ->
                            when (tabIndex) {
                                0 -> LiveScreen(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onRequestAudioPermission = onRequestAudioPermission,
                                    onOpenOverlaySettings = onOpenOverlaySettings,
                                    onStart = onStart,
                                    onStop = onStop,
                                    onOpenHistory = onHistory,
                                    onOpenModels = { subRoute = SubRoute.MODELS },
                                    onOpenUpdater = { subRoute = SubRoute.UPDATER }
                                )
                                1 -> ModelsHubScreen(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenModelCatalog = { subRoute = SubRoute.MODELS }
                                )
                                2 -> OverlayStudioScreen(
                                    uiState = uiState,
                                    viewModel = viewModel
                                )
                                else -> SettingsScreen(
                                    uiState = uiState,
                                    viewModel = viewModel,
                                    onOpenHistory = onHistory,
                                    onOpenUpdater = { subRoute = SubRoute.UPDATER },
                                    onOpenTutorial = { subRoute = SubRoute.TUTORIAL }
                                )
                            }
                        }
                    }

                    if (useSideRail) {
                        CompositionLocalProvider(LocalBottomDockPadding provides 24.dp) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                StudioSideRail(
                                    tabs = tabs,
                                    selectedIndex = activeTab,
                                    expanded = expandedRail,
                                    hasUpdateBadge = hasUpdateBadge,
                                    onSelect = setActiveTab
                                )
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    tabContent(Modifier.fillMaxSize())
                                }
                            }
                        }
                    } else {
                        CompositionLocalProvider(LocalBottomDockPadding provides 98.dp) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                tabContent(Modifier.fillMaxSize())

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(98.dp)
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color.Transparent,
                                                    MaterialTheme.colorScheme.background.copy(alpha = 0.85f),
                                                    MaterialTheme.colorScheme.background
                                                )
                                            )
                                        )
                                )

                                StudioFloatingDock(
                                    tabs = tabs,
                                    selectedIndex = activeTab,
                                    hasUpdateBadge = hasUpdateBadge,
                                    onSelect = setActiveTab,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .navigationBarsPadding()
                                        .padding(horizontal = AppSpacing.md, vertical = AppSpacing.sm)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Unified compatibility gate for unsupported hardware (first launch only)
    val specs = uiState.deviceSpecs
    if (specs != null && specs.tier == CompatibilityTier.UNSUPPORTED && !uiState.settings.compatibilityGateDone) {
        AlertDialog(
            onDismissRequest = { viewModel.acknowledgeCompatibility(proceedAnyway = false) },
            title = { Text(t["Limited Hardware Detected"]) },
            text = {
                Text(
                    buildString {
                        append(t["This device may not have enough memory or CPU headroom for on-device speech models:"])
                        append("\n\n")
                        specs.reasons.forEach { append("• $it\n") }
                        append("\n")
                        append(t["You can use Remote Whisper / Android Built-in, or proceed with on-device mode anyway."])
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.acknowledgeCompatibility(proceedAnyway = false) }) {
                    Text(t["Use Safe Defaults"])
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.acknowledgeCompatibility(proceedAnyway = true) }) {
                    Text(t["Proceed Anyway"])
                }
            }
        )
    } else if (uiState.showUnsupportedModal && specs != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissUnsupportedModal() },
            title = { Text(t["On-Device Mode Restricted"]) },
            text = {
                Text(
                    t.format(
                        "Your device was flagged below the recommended threshold for on-device models (%d MB RAM). You can override this if you still want to try on-device inference.",
                        specs.totalRamMb
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.dismissUnsupportedModal()
                    viewModel.acknowledgeCompatibility(proceedAnyway = true)
                }) {
                    Text(t["Enable Anyway"])
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissUnsupportedModal() }) {
                    Text(t["Cancel"])
                }
            }
        )
    } else if (uiState.legacyPackageInstalled != null && !uiState.legacyUninstallDismissed) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissLegacyUninstallPrompt() },
            title = { Text(t["Previous version detected"]) },
            text = {
                Text(
                    t.format(
                        "An older release (%s) is still installed. LiveSub Pro v2.0 uses a new package ID, so uninstalling the old app avoids duplicate icons and frees up storage from old offline models.",
                        uiState.legacyPackageInstalled
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.requestUninstallLegacyApp(context) }) {
                    Text(t["Uninstall old app"])
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissLegacyUninstallPrompt() }) {
                    Text(t["Later"])
                }
            }
        )
    }
}

/**
 * LiveSub Pro's signature low-profile floating Studio Squircle Dock (`22dp` corners)
 * with a sleek gliding Coral top rim beam (`28dp x 3dp`) + subtle tonal active backdrop.
 */
@Composable
private fun StudioFloatingDock(
    tabs: List<NavTabSpec>,
    selectedIndex: Int,
    hasUpdateBadge: Boolean,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(22.dp)
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .widthIn(max = 420.dp)
            .fillMaxWidth()
            .shadow(elevation = 10.dp, shape = shape, clip = false)
            .height(60.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp)
        ) {
            val itemWidth = maxWidth / tabs.size
            val slotOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex.coerceIn(0, tabs.lastIndex),
                animationSpec = AppMotion.spatialSpring(),
                label = "studioDockOffset"
            )

            // Soft tonal active tile + signature glowing top rim beam
            Box(
                modifier = Modifier
                    .offset(x = slotOffset)
                    .width(itemWidth)
                    .fillMaxHeight()
                    .padding(vertical = 5.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            )
            Box(
                modifier = Modifier
                    .offset(x = slotOffset + (itemWidth - 28.dp) / 2f)
                    .align(Alignment.TopStart)
                    .width(28.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(bottomStart = 3.dp, bottomEnd = 3.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )

            Row(modifier = Modifier.fillMaxSize()) {
                tabs.forEachIndexed { index, spec ->
                    val selected = index == selectedIndex
                    val interaction = remember { MutableInteractionSource() }
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = AppMotion.effectsSpring(),
                        label = "dockItemColor"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .elasticPress(interaction, pressedScale = 0.93f)
                            .clip(RoundedCornerShape(16.dp))
                            .selectable(
                                selected = selected,
                                interactionSource = interaction,
                                indication = null,
                                role = Role.Tab,
                                onClick = {
                                    if (!selected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelect(index)
                                    }
                                }
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box {
                            Icon(
                                imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                                contentDescription = spec.label,
                                tint = contentColor,
                                modifier = Modifier.size(21.dp)
                            )
                            if (index == 3 && hasUpdateBadge) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = spec.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = contentColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioSideRail(
    tabs: List<NavTabSpec>,
    selectedIndex: Int,
    expanded: Boolean,
    hasUpdateBadge: Boolean,
    onSelect: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .width(if (expanded) 196.dp else 84.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
    ) {
        tabs.forEachIndexed { index, spec ->
            val selected = index == selectedIndex
            val interaction = remember { MutableInteractionSource() }
            val bg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else Color.Transparent,
                animationSpec = AppMotion.effectsSpring(),
                label = "railItemBg"
            )
            val fg by animateColorAsState(
                targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = AppMotion.effectsSpring(),
                label = "railItemFg"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .elasticPress(interaction, pressedScale = 0.96f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(bg)
                    .selectable(
                        selected = selected,
                        interactionSource = interaction,
                        indication = null,
                        role = Role.Tab,
                        onClick = {
                            if (!selected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(index)
                            }
                        }
                    )
                    .padding(horizontal = AppSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
            ) {
                if (expanded) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(if (selected) 20.dp else 0.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                    Spacer(Modifier.width(AppSpacing.xs))
                }
                Box {
                    Icon(
                        imageVector = if (selected) spec.selectedIcon else spec.unselectedIcon,
                        contentDescription = spec.label,
                        tint = fg,
                        modifier = Modifier.size(22.dp)
                    )
                    if (index == 3 && hasUpdateBadge) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                if (expanded) {
                    Spacer(Modifier.width(AppSpacing.sm))
                    Text(
                        text = spec.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) MaterialTheme.colorScheme.onSurface else fg,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
