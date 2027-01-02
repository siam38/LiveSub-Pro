package com.siam38.livesubpro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.R
import com.siam38.livesubpro.settings.LegacyAppCatalog
import com.siam38.livesubpro.settings.LegacyAppInfo
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.AppSpacing

/**
 * Two-step pre-onboarding (and post-onboarding fallback) legacy transition flow:
 *
 * 1. **Apology & Explanation Popup:** Sincerely apologizes for the side-by-side install caused by
 *    rebranding to KitsuSub (`com.siam38.kitsusub`), clearly listing all detected legacy apps
 *    (`LiveSub Pro`, `LiveCaptionN`, and `.dev` variants).
 * 2. **Uninstall Action Popup:** Lets the user remove each older app via Android's official system
 *    uninstall dialog. Automatically refreshes as packages are removed on `ON_RESUME` and closes
 *    once none remain.
 */
@Composable
fun LegacyMigrationDialogHost(
    legacyApps: List<LegacyAppInfo>,
    isPreOnboarding: Boolean,
    onUninstallPackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (legacyApps.isEmpty()) return

    var showUninstallStep by rememberSaveable { mutableStateOf(false) }

    if (!showUninstallStep) {
        LegacyRebrandApologyDialog(
            legacyApps = legacyApps,
            isPreOnboarding = isPreOnboarding,
            onProceedToUninstall = { showUninstallStep = true },
            onSkip = onDismiss
        )
    } else {
        LegacyUninstallDialog(
            legacyApps = legacyApps,
            isPreOnboarding = isPreOnboarding,
            onUninstallPackage = onUninstallPackage,
            onDismiss = onDismiss
        )
    }
}

@Composable
private fun LegacyRebrandApologyDialog(
    legacyApps: List<LegacyAppInfo>,
    isPreOnboarding: Boolean,
    onProceedToUninstall: () -> Unit,
    onSkip: () -> Unit
) {
    val t = LocalUiStrings.current
    val haptic = LocalHapticFeedback.current
    val hasMultiple = LegacyAppCatalog.hasMultipleLegacyApps(legacyApps)

    AlertDialog(
        onDismissRequest = onSkip,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_brand_mark),
                    contentDescription = t["KitsuSub"],
                    modifier = Modifier.size(36.dp)
                )
            }
        },
        title = {
            Text(
                text = if (hasMultiple) {
                    t["We're sorry for the extra step"]
                } else {
                    t["LiveSub Pro is now KitsuSub"]
                },
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                Text(
                    text = if (hasMultiple) {
                        t["We're sorry for the inconvenience — multiple older versions are still installed alongside KitsuSub. Because KitsuSub uses a clean new app identity (com.siam38.kitsusub), Android installed it separately rather than replacing them."]
                    } else {
                        t["We're sorry for the extra step — LiveSub Pro is now KitsuSub with a clean new app identity (com.siam38.kitsusub), TinyASR v11 by default, and our redesigned Cinema Studio interface."]
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Clear, honest heads-up about one-time setup expectations
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = AppSpacing.sm),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = t["Quick one-time setup required"],
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = t["Because Android treats KitsuSub as a fresh install, you'll need to re-grant overlay & microphone permissions and download your offline speech model once during setup. Future updates will stay seamless."],
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = if (isPreOnboarding) {
                        t["We recommend removing the older app(s) below first to avoid duplicate icons and free up storage from old offline models:"]
                    } else {
                        t["Removing the older app(s) below avoids duplicate icons and frees up storage from old offline models:"]
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
                    ) {
                        legacyApps.forEachIndexed { index, app ->
                            if (index > 0) StudioDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                TonalPill(
                                    text = t[app.eraLabel],
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onProceedToUninstall()
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
            ) {
                Text(
                    text = if (hasMultiple) t["Remove older apps"] else t["Uninstall old app"],
                    maxLines = 1,
                    softWrap = false
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onSkip,
                modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
            ) {
                Text(
                    text = if (isPreOnboarding) t["Continue to setup"] else t["Later"],
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    )
}

@Composable
private fun LegacyUninstallDialog(
    legacyApps: List<LegacyAppInfo>,
    isPreOnboarding: Boolean,
    onUninstallPackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val t = LocalUiStrings.current
    val haptic = LocalHapticFeedback.current
    val hasMultiple = LegacyAppCatalog.hasMultipleLegacyApps(legacyApps)
    val nextApp = legacyApps.first()

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (hasMultiple) t["Remove older versions"] else t["Uninstall previous app"],
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text(
                    text = if (hasMultiple) {
                        t["Tap Uninstall next to each older app below to remove it through Android's system dialog. This list updates automatically as each app is removed."]
                    } else {
                        t.format(
                            "Tap Uninstall below to remove %s (%s) through Android's system dialog and reclaim old model storage.",
                            nextApp.displayName,
                            nextApp.packageName
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                    legacyApps.forEach { app ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = AppSpacing.sm, vertical = AppSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = app.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = app.packageName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.width(AppSpacing.xs))
                                FilledTonalButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onUninstallPackage(app.packageName)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
                                ) {
                                    Text(
                                        text = t["Uninstall"],
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onUninstallPackage(nextApp.packageName)
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
            ) {
                Text(
                    text = t.format("Uninstall %s", nextApp.displayName),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = AppSpacing.minTouchTarget)
            ) {
                Text(
                    text = if (isPreOnboarding) t["Continue to setup"] else t["Done"],
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    )
}
