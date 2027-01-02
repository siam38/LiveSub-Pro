package com.siam38.livesubpro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.compatibility.DeviceSpecs
import com.siam38.livesubpro.ui.components.SectionLabel
import com.siam38.livesubpro.ui.components.StudioDivider
import com.siam38.livesubpro.ui.components.StudioGroup
import com.siam38.livesubpro.ui.components.StudioTopBar
import com.siam38.livesubpro.ui.l10n.LocalUiStrings
import com.siam38.livesubpro.ui.theme.LocalStudioPalette
import java.util.Locale

@Composable
fun TutorialScreen(
    deviceSpecs: DeviceSpecs?,
    onBack: () -> Unit,
    onOpenOverlaySettings: (() -> Unit)? = null,
    onOpenAppInfo: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val t = LocalUiStrings.current
    val palette = LocalStudioPalette.current
    val scrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxSize()) {
        StudioTopBar(
            title = t["Setup Guide"],
            subtitle = t["Getting crisp real-time subtitles on Android"],
            onBack = onBack
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (deviceSpecs != null) {
                SectionLabel(t["Device Readiness"])
                StudioGroup {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val tierColor = when (deviceSpecs.tier) {
                            CompatibilityTier.PASSED -> palette.readyGreen
                            CompatibilityTier.BORDERLINE -> palette.cautionAmber
                            CompatibilityTier.UNSUPPORTED -> palette.liveRed
                        }
                        Text(
                            text = deviceSpecs.tier.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = tierColor
                        )
                        Text(
                            text = "${deviceSpecs.deviceModel} · ${deviceSpecs.androidVersion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = String.format(
                                Locale.US,
                                "%.1f GB RAM · %d CPU cores · %.1f GB free",
                                deviceSpecs.totalRamMb / 1024.0,
                                deviceSpecs.cpuCores,
                                deviceSpecs.freeStorageMb / 1024.0
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (onOpenOverlaySettings != null && onOpenAppInfo != null) {
                SectionLabel(t["Android 13+ Sideloaded APK Fix"])
                com.siam38.livesubpro.ui.components.RestrictedSettingsGuideCard(
                    onOpenOverlaySettings = onOpenOverlaySettings,
                    onOpenAppInfo = onOpenAppInfo
                )
            }

            SectionLabel(t["Quick Walkthrough"])
            StudioGroup {
                GuideStep(
                    number = "01",
                    title = t["Download a Speech Model"],
                    body = t["Open Models → Speech Models and download the language you listen to. Models run fully offline via TinyASR (75+ languages) or Sherpa-ONNX."]
                )
                StudioDivider()
                GuideStep(
                    number = "02",
                    title = t["Start System Audio or Microphone Capture"],
                    body = t["Tap Start Captions on the Live tab. When Android asks to record screen/audio for System Audio mode, choose Entire Screen so playback audio flows smoothly."]
                )
                StudioDivider()
                GuideStep(
                    number = "03",
                    title = t["Control the Floating Subtitle Dock"],
                    body = t["Tap the floating subtitle box to reveal quick A-/A+ text sizing, bilingual CC toggle, Recent cue scroll-back (tap any cue to copy), and Touch Lock (pass-through)."]
                )
                StudioDivider()
                GuideStep(
                    number = "04",
                    title = t["Auto-Fade Silence & Quick Settings Tile"],
                    body = t["Configure Auto-clear idle subtitles in Overlay Studio so captions fade out cleanly during quiet scenes. Add the LiveSub Pro Quick Settings tile to start or stop captions from any app."]
                )
            }

            Spacer(Modifier.height(24.dp).navigationBarsPadding())
        }
    }
}

@Composable
private fun GuideStep(
    number: String,
    title: String,
    body: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "$number  ·  $title",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
