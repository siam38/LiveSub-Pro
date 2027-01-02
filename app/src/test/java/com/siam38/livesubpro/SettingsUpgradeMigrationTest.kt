package com.siam38.livesubpro

import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.SettingsUpgradeMigration
import com.siam38.livesubpro.settings.SttBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsUpgradeMigrationTest {

    @Test
    fun freshInstallAtCurrentSchemaIsNoOp() {
        val fresh = CaptionSettings()
        assertEquals(CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION, fresh.settingsSchemaVersion)
        assertEquals(SttBackend.LOCAL_TINYASR, fresh.sttBackend)

        val plan = SettingsUpgradeMigration.planMigration(
            settings = fresh,
            compatibilityTier = CompatibilityTier.PASSED,
            tinyAsrPackAlreadyInstalled = false
        )

        assertFalse(plan.shouldPersist)
        assertNull(plan.autoDownloadTinyAsrPack)
        assertFalse(plan.updatedSettings.tinyAsrUpgradeNoticeActive)
    }

    @Test
    fun legacySherpaUserFromAnyOlderVersionAutoSwitchesAndAutoDownloadsAllSherpaLanguages() {
        val allSherpaLanguages = listOf("zh", "en", "ja", "ko", "fr", "ru", "ar", "id", "th", "vi", "yue")
        for (lang in allSherpaLanguages) {
            val legacy = CaptionSettings(
                sourceLanguageCode = lang,
                sttBackend = SttBackend.LOCAL_SHERPA,
                onboardingComplete = true,
                settingsSchemaVersion = 1,
                tinyAsrUpgradeNoticeActive = false
            )

            val plan = SettingsUpgradeMigration.planMigration(
                settings = legacy,
                compatibilityTier = CompatibilityTier.PASSED,
                tinyAsrPackAlreadyInstalled = false
            )

            assertTrue("Expected persistence for $lang", plan.shouldPersist)
            assertEquals("Expected TinyASR backend for $lang", SttBackend.LOCAL_TINYASR, plan.updatedSettings.sttBackend)
            assertEquals(lang, plan.updatedSettings.sourceLanguageCode)
            assertEquals(CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION, plan.updatedSettings.settingsSchemaVersion)
            assertTrue("Expected upgrade notice active for $lang", plan.updatedSettings.tinyAsrUpgradeNoticeActive)
            assertNotNull("Expected matching TinyASR auto-download pack for $lang", plan.autoDownloadTinyAsrPack)
        }
    }

    @Test
    fun legacyInstallWithOmittedBackendStillTriggersAutoDownloadWhenPackMissing() {
        val legacyOmitted = CaptionSettings(
            sourceLanguageCode = "zh",
            sttBackend = SttBackend.LOCAL_TINYASR, // resolved from null key via new default
            onboardingComplete = true,
            settingsSchemaVersion = 1
        )

        val plan = SettingsUpgradeMigration.planMigration(
            settings = legacyOmitted,
            compatibilityTier = CompatibilityTier.PASSED,
            tinyAsrPackAlreadyInstalled = false
        )

        assertTrue(plan.shouldPersist)
        assertEquals(SttBackend.LOCAL_TINYASR, plan.updatedSettings.sttBackend)
        assertTrue(plan.updatedSettings.tinyAsrUpgradeNoticeActive)
        assertEquals("zh", plan.autoDownloadTinyAsrPack?.id)
    }

    @Test
    fun preSchemaDevInstallAlreadyUsingTinyAsrWithPackInstalledSilentlyBumpsSchema() {
        val devInstall = CaptionSettings(
            sourceLanguageCode = "en",
            sttBackend = SttBackend.LOCAL_TINYASR,
            onboardingComplete = true,
            settingsSchemaVersion = 1
        )

        val plan = SettingsUpgradeMigration.planMigration(
            settings = devInstall,
            compatibilityTier = CompatibilityTier.PASSED,
            tinyAsrPackAlreadyInstalled = true
        )

        assertTrue(plan.shouldPersist)
        assertEquals(CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION, plan.updatedSettings.settingsSchemaVersion)
        assertFalse(plan.updatedSettings.tinyAsrUpgradeNoticeActive)
        assertNull(plan.autoDownloadTinyAsrPack)
    }

    @Test
    fun legacyUserMidOnboardingSwitchesToTinyAsrWithoutPrematureLiveBannerOrDownload() {
        val legacyMidOnboarding = CaptionSettings(
            sourceLanguageCode = "zh",
            sttBackend = SttBackend.LOCAL_SHERPA,
            onboardingComplete = false,
            settingsSchemaVersion = 1
        )

        val plan = SettingsUpgradeMigration.planMigration(
            settings = legacyMidOnboarding,
            compatibilityTier = CompatibilityTier.PASSED,
            tinyAsrPackAlreadyInstalled = false
        )

        assertTrue(plan.shouldPersist)
        assertEquals(SttBackend.LOCAL_TINYASR, plan.updatedSettings.sttBackend)
        assertEquals(CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION, plan.updatedSettings.settingsSchemaVersion)
        assertFalse(plan.updatedSettings.tinyAsrUpgradeNoticeActive)
        assertNull(plan.autoDownloadTinyAsrPack)
    }

    @Test
    fun legacyRemoteWhisperAndAndroidBuiltInArePreserved() {
        for (backend in listOf(SttBackend.REMOTE_WHISPER, SttBackend.ANDROID_BUILT_IN)) {
            val legacy = CaptionSettings(
                sttBackend = backend,
                onboardingComplete = true,
                settingsSchemaVersion = 1
            )

            val plan = SettingsUpgradeMigration.planMigration(
                settings = legacy,
                compatibilityTier = CompatibilityTier.PASSED,
                tinyAsrPackAlreadyInstalled = false
            )

            assertTrue(plan.shouldPersist)
            assertEquals(backend, plan.updatedSettings.sttBackend)
            assertEquals(CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION, plan.updatedSettings.settingsSchemaVersion)
            assertFalse(plan.updatedSettings.tinyAsrUpgradeNoticeActive)
            assertNull(plan.autoDownloadTinyAsrPack)
        }
    }

    @Test
    fun unsupportedHardwareDoesNotMigrateToOnDeviceTinyAsr() {
        val legacy = CaptionSettings(
            sttBackend = SttBackend.LOCAL_SHERPA,
            onboardingComplete = true,
            compatibilityOverride = false,
            settingsSchemaVersion = 1
        )

        val plan = SettingsUpgradeMigration.planMigration(
            settings = legacy,
            compatibilityTier = CompatibilityTier.UNSUPPORTED,
            tinyAsrPackAlreadyInstalled = false
        )

        assertTrue(plan.shouldPersist)
        assertEquals(SttBackend.LOCAL_SHERPA, plan.updatedSettings.sttBackend)
        assertEquals(CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION, plan.updatedSettings.settingsSchemaVersion)
        assertFalse(plan.updatedSettings.tinyAsrUpgradeNoticeActive)
        assertNull(plan.autoDownloadTinyAsrPack)
    }

    @Test
    fun userWhoChoseUseSherpaAnywayIsNeverMigratedAgain() {
        val reverted = CaptionSettings(
            sourceLanguageCode = "zh",
            sttBackend = SttBackend.LOCAL_SHERPA,
            onboardingComplete = true,
            settingsSchemaVersion = CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION,
            tinyAsrUpgradeNoticeActive = false
        )

        val plan = SettingsUpgradeMigration.planMigration(
            settings = reverted,
            compatibilityTier = CompatibilityTier.PASSED,
            tinyAsrPackAlreadyInstalled = false
        )

        assertFalse(plan.shouldPersist)
        assertEquals(SttBackend.LOCAL_SHERPA, plan.updatedSettings.sttBackend)
        assertNull(plan.autoDownloadTinyAsrPack)
        assertFalse(plan.updatedSettings.tinyAsrUpgradeNoticeActive)
    }
}
