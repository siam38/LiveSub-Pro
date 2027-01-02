package com.siam38.livesubpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.screens.LiveScreen
import com.siam38.livesubpro.ui.screens.ModelManagerScreen
import com.siam38.livesubpro.ui.screens.OverlayStudioScreen
import com.siam38.livesubpro.ui.screens.SettingsScreen
import com.siam38.livesubpro.ui.screens.ToolsScreen
import com.siam38.livesubpro.ui.screens.UpdateScreen
import com.siam38.livesubpro.ui.theme.LocalStudioPalette

private enum class SubRoute { NONE, MODELS, UPDATER, TUTORIAL }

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
    val palette = LocalStudioPalette.current
    val lifecycleOwner = LocalLifecycleOwner.current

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

    // Sub-screen full-bleed routes (with native BackHandler inside each screen)
    when (subRoute) {
        SubRoute.MODELS -> {
            ModelManagerScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { subRoute = SubRoute.NONE }
            )
            return
        }
        SubRoute.UPDATER -> {
            UpdateScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { subRoute = SubRoute.NONE }
            )
            return
        }
        SubRoute.TUTORIAL -> {
            val ctx = androidx.compose.ui.platform.LocalContext.current
            TutorialScreen(
                deviceSpecs = uiState.deviceSpecs,
                onBack = { subRoute = SubRoute.NONE },
                onOpenOverlaySettings = onOpenOverlaySettings,
                onOpenAppInfo = { viewModel.openAppInfoSettings(ctx) }
            )
            return
        }
        SubRoute.NONE -> Unit
    }

    val tabs: List<Pair<String, ImageVector>> = listOf(
        t["Live"] to Icons.Default.GraphicEq,
        t["Overlay"] to Icons.Default.Subtitles,
        t["Tools"] to Icons.Default.Build,
        t["Settings"] to Icons.Default.Settings
    )
    val hasUpdateBadge = uiState.visibleUpdate != null

    Column(modifier = modifier.fillMaxSize()) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeTab) {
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
                1 -> OverlayStudioScreen(
                    uiState = uiState,
                    viewModel = viewModel
                )
                2 -> ToolsScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onOpenModels = { subRoute = SubRoute.MODELS },
                    onOpenHistory = onHistory
                )
                else -> SettingsScreen(
                    uiState = uiState,
                    viewModel = viewModel,
                    onOpenModels = { subRoute = SubRoute.MODELS },
                    onOpenUpdater = { subRoute = SubRoute.UPDATER },
                    onOpenTutorial = { subRoute = SubRoute.TUTORIAL }
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = palette.hairline)
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp
        ) {
            tabs.forEachIndexed { index, (label, icon) ->
                val selected = activeTab == index
                NavigationBarItem(
                    selected = selected,
                    onClick = { setActiveTab(index) },
                    icon = {
                        Box {
                            Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(22.dp))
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
                    },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }

    // Unified compatibility gate for unsupported hardware (first launch only)
    val context = androidx.compose.ui.platform.LocalContext.current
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
