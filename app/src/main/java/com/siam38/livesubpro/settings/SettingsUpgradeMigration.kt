package com.siam38.livesubpro.settings

import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.speech.TinyAsrPack

/**
 * Result of inspecting persisted [CaptionSettings] for a one-time app upgrade migration.
 */
data class UpgradeMigrationPlan(
    val shouldPersist: Boolean,
    val updatedSettings: CaptionSettings,
    val autoDownloadTinyAsrPack: TinyAsrPack? = null
)

/**
 * Deterministic, one-time upgrade migrations keyed by [CaptionSettings.settingsSchemaVersion].
 *
 * Schema history:
 * - v1 (any release prior to v2.2.0: v1.x, v2.0.x, v2.1.x, betas): `settings_schema_version`
 *   did not exist yet, and the default on-device engine was [SttBackend.LOCAL_SHERPA].
 * - v2 (>= v2.2.0): Default on-device engine is [SttBackend.LOCAL_TINYASR]. Any existing pre-v2.2.0
 *   on-device install is migrated once to TinyASR and its matching language pack is queued for
 *   automatic download (unless already installed), with a 1-tap "Use Sherpa anyway" escape hatch
 *   that permanently keeps the user's choice because schemaVersion is now >= 2.
 */
object SettingsUpgradeMigration {

    fun planMigration(
        settings: CaptionSettings,
        compatibilityTier: CompatibilityTier?,
        tinyAsrPackAlreadyInstalled: Boolean = false
    ): UpgradeMigrationPlan {
        if (settings.settingsSchemaVersion >= CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION) {
            return UpgradeMigrationPlan(
                shouldPersist = false,
                updatedSettings = settings,
                autoDownloadTinyAsrPack = null
            )
        }

        val blockedByUnsupportedHardware =
            compatibilityTier == CompatibilityTier.UNSUPPORTED && !settings.compatibilityOverride

        // Preserve intentional non-on-device backends (Remote Whisper / Android Built-in) and unsupported devices.
        if (blockedByUnsupportedHardware || !settings.sttBackend.isOnDevice) {
            return UpgradeMigrationPlan(
                shouldPersist = true,
                updatedSettings = settings.copy(
                    settingsSchemaVersion = CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION,
                    tinyAsrUpgradeNoticeActive = false
                ),
                autoDownloadTinyAsrPack = null
            )
        }

        // If a pre-schema dev build was already using TinyASR with its pack installed, silently bump schema.
        if (settings.sttBackend == SttBackend.LOCAL_TINYASR && tinyAsrPackAlreadyInstalled) {
            return UpgradeMigrationPlan(
                shouldPersist = true,
                updatedSettings = settings.copy(
                    settingsSchemaVersion = CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION,
                    tinyAsrUpgradeNoticeActive = false
                ),
                autoDownloadTinyAsrPack = null
            )
        }

        val exactPack = TinyAsrModelCatalog.defaultFor(settings.sourceLanguageCode)
        val adjustedSource = if (exactPack != null) settings.sourceLanguageCode else "en"
        val resolvedPack = exactPack ?: TinyAsrModelCatalog.defaultFor("en")
        val showUpgradeFlow = settings.onboardingComplete

        return UpgradeMigrationPlan(
            shouldPersist = true,
            updatedSettings = settings.copy(
                sttBackend = SttBackend.LOCAL_TINYASR,
                sourceLanguageCode = adjustedSource,
                settingsSchemaVersion = CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION,
                tinyAsrUpgradeNoticeActive = showUpgradeFlow
            ),
            autoDownloadTinyAsrPack = if (showUpgradeFlow && !tinyAsrPackAlreadyInstalled) resolvedPack else null
        )
    }
}
