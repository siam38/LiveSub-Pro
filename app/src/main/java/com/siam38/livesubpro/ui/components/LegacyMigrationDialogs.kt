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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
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
 *    rebranding to LiveCap (`com.siam38.livecap`), clearly listing all detected legacy apps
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
                    contentDescription = t["LiveCap"],
                    modifier = Modifier.size(36.dp)
                )
            }
        },
        title = {
            Text(
                text = if (hasMultiple) {
                    t["We're sorry for the extra step"]
                } else {
                    t["LiveSub Pro is now LiveCap"]
                },
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                Text(
                    text = if (hasMultiple) {
                        t["We're sorry for the inconvenience — multiple older versions of the app are still installed alongside LiveCap. Because LiveCap uses a clean new app identity (com.siam38.livecap), Android installed it separately instead of replacing them."]
                    } else {
                        t["We're sorry for the extra step — LiveSub Pro has been rebranded to LiveCap with a clean new package ID (com.siam38.livecap), TinyASR v11 by default, and a redesigned Cinema Studio interface."]
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = if (isPreOnboarding) {
                        t["Before we begin setup, we recommend uninstalling your previous app(s) below to avoid duplicate icons and free up storage used by old offline speech models."]
                    } else {
                        t["Uninstalling your previous app(s) below avoids duplicate icons and frees up storage used by old offline speech models."]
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
