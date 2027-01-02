package com.siam38.livesubpro.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.settings.TranslationBackend
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore by preferencesDataStore(name = "caption_settings")

class SettingsDataStore(private val context: Context) : SettingsRepository {

    override val settingsFlow: Flow<CaptionSettings> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { p -> p.toCaptionSettings() }

    override suspend fun update(transform: (CaptionSettings) -> CaptionSettings) {
        context.dataStore.edit { p ->
            val curr = p.toCaptionSettings()
            val next = transform(curr)
            p[SOURCE] = next.sourceLanguageCode
            p[TARGET] = next.targetLanguageCode
            p[TRANSLATION_ENABLED] = next.translationEnabled
            p[AUTO_DETECT] = next.autoDetectSource
            p[TEXT_SIZE] = next.textSizeSp.coerceIn(12f, 40f)
            p[OPACITY] = next.overlayOpacity.coerceIn(0f, 1f)
            p[SHOW_ORIGINAL] = next.showOriginal
            p[BASE_URL] = next.serverBaseUrl.trim()
            p[LIBRE_API_KEY] = next.libreTranslateApiKey.trim()
            p[OVERLAY_X] = next.overlayX
            p[OVERLAY_Y] = next.overlayY
            p[OVERLAY_MIN] = next.overlayMinimized
            p[AUDIO_SOURCE] = next.audioSource.name
            p[STT_BACKEND] = next.sttBackend.name
            p[TRANSLATION_BACKEND] = next.translationBackend.name
            p[STT_URL] = next.sttBaseUrl.trim()
            p[OVERLAY_W] = next.overlayWidthDp
            p[OVERLAY_H] = next.overlayHeightDp
            p[OVERLAY_THEME] = next.overlayThemeId
            p[OVERLAY_FONT] = next.overlayFontId
            p[OVERLAY_WIDTH_PCT] = next.overlayWidthPercent.coerceIn(60, 100)
            p[OVERLAY_MAX_LINES] = next.overlayMaxLines.coerceIn(1, 4)
            p[OVERLAY_ALIGNMENT] = next.overlayTextAlignment
            p[OVERLAY_BOLD] = next.overlayBoldText
            p[OVERLAY_OUTLINE] = next.overlayTextOutline
            p[OVERLAY_RADIUS] = next.overlayCornerRadiusDp.coerceIn(0, 28)
            p[OVERLAY_ORIGINAL_ABOVE] = next.overlayOriginalAbove
            p[CAPTION_CLEAR_TIMEOUT] = next.captionClearTimeoutSec.coerceIn(0, 30)
            p[OVERLAY_AUTO_HIDE_CONTROLS] = next.overlayAutoHideControls
            p[OVERLAY_LOCKED] = next.overlayLocked
            p[OVERLAY_POS_PRESET] = next.overlayPositionPreset
            p[ENDPOINT_SENSITIVITY] = next.endpointSensitivity
            p[ENABLE_AUDIO_AGC] = next.enableAudioAgc
            p[ENABLE_DC_FILTER] = next.enableDcFilter
            p[TINYASR_LOW_CPU] = next.tinyAsrLowCpu
            p[TINYASR_BEAM_WIDTH] = next.tinyAsrBeamWidth.coerceIn(1, 4)
            p[APP_THEME_MODE] = next.appThemeMode
            p[APP_ACCENT_THEME] = next.appAccentTheme
            p[AMOLED_DARK] = next.amoledDark
            p[UI_LANG] = next.uiLanguageCode.ifBlank { "system" }
            p[ONBOARDING_COMPLETE] = next.onboardingComplete
            p[SAVE_HISTORY] = next.saveHistory
            p[HISTORY_MAX_ENTRIES] = next.historyMaxEntries.coerceIn(50, 5000)
            p[INCLUDE_PRERELEASE] = next.includePrereleaseUpdates
            p[DISMISSED_UPDATE_TAG] = next.dismissedUpdateTag
            p[BORDERLINE_WARNING_DISMISSED] = next.borderlineWarningDismissed
            p[COMPAT_GATE_DONE] = next.compatibilityGateDone
            p[COMPAT_OVERRIDE] = next.compatibilityOverride
            if (next.simulatedCompatibilityTier != null) {
                p[SIMULATED_TIER] = next.simulatedCompatibilityTier
            } else {
                p.remove(SIMULATED_TIER)
            }
            p[SETTINGS_SCHEMA_VERSION] = next.settingsSchemaVersion
            p[TINYASR_UPGRADE_NOTICE_ACTIVE] = next.tinyAsrUpgradeNoticeActive
        }
    }

    private fun Preferences.toCaptionSettings(): CaptionSettings {
        val defaults = CaptionSettings()
        // Fresh installs have an empty DataStore (already on latest schema).
        // Existing <= v2.1.x installs have stored keys without SETTINGS_SCHEMA_VERSION -> schema v1.
        val resolvedSchemaVersion = this[SETTINGS_SCHEMA_VERSION]
            ?: if (this.asMap().isEmpty()) CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION else 1
        return CaptionSettings(
            sourceLanguageCode = this[SOURCE] ?: defaults.sourceLanguageCode,
            targetLanguageCode = this[TARGET] ?: defaults.targetLanguageCode,
            translationEnabled = this[TRANSLATION_ENABLED] ?: defaults.translationEnabled,
            autoDetectSource = this[AUTO_DETECT] ?: defaults.autoDetectSource,
            textSizeSp = (this[TEXT_SIZE] ?: defaults.textSizeSp).coerceIn(12f, 40f),
            overlayOpacity = (this[OPACITY] ?: defaults.overlayOpacity).coerceIn(0f, 1f),
            showOriginal = this[SHOW_ORIGINAL] ?: defaults.showOriginal,
            serverBaseUrl = this[BASE_URL] ?: CaptionSettings.DEFAULT_BASE_URL,
            libreTranslateApiKey = this[LIBRE_API_KEY] ?: defaults.libreTranslateApiKey,
            overlayX = this[OVERLAY_X] ?: defaults.overlayX,
            overlayY = this[OVERLAY_Y] ?: defaults.overlayY,
            overlayMinimized = this[OVERLAY_MIN] ?: defaults.overlayMinimized,
            audioSource = AudioSource.fromName(this[AUDIO_SOURCE] ?: defaults.audioSource.name),
            sttBackend = SttBackend.fromName(this[STT_BACKEND] ?: defaults.sttBackend.name),
            translationBackend = TranslationBackend.fromName(this[TRANSLATION_BACKEND]),
            sttBaseUrl = this[STT_URL] ?: CaptionSettings.DEFAULT_STT_URL,
            overlayWidthDp = this[OVERLAY_W] ?: CaptionSettings.DEFAULT_OVERLAY_WIDTH_DP,
            overlayHeightDp = this[OVERLAY_H] ?: CaptionSettings.DEFAULT_OVERLAY_HEIGHT_DP,
            overlayThemeId = this[OVERLAY_THEME] ?: defaults.overlayThemeId,
            overlayFontId = this[OVERLAY_FONT] ?: defaults.overlayFontId,
            overlayWidthPercent = (this[OVERLAY_WIDTH_PCT] ?: defaults.overlayWidthPercent).coerceIn(60, 100),
            overlayMaxLines = (this[OVERLAY_MAX_LINES] ?: defaults.overlayMaxLines).coerceIn(1, 4),
            overlayTextAlignment = this[OVERLAY_ALIGNMENT] ?: defaults.overlayTextAlignment,
            overlayBoldText = this[OVERLAY_BOLD] ?: defaults.overlayBoldText,
            overlayTextOutline = this[OVERLAY_OUTLINE] ?: defaults.overlayTextOutline,
            overlayCornerRadiusDp = (this[OVERLAY_RADIUS] ?: defaults.overlayCornerRadiusDp).coerceIn(0, 28),
            overlayOriginalAbove = this[OVERLAY_ORIGINAL_ABOVE] ?: defaults.overlayOriginalAbove,
            captionClearTimeoutSec = (this[CAPTION_CLEAR_TIMEOUT] ?: defaults.captionClearTimeoutSec).coerceIn(0, 30),
            overlayAutoHideControls = this[OVERLAY_AUTO_HIDE_CONTROLS] ?: defaults.overlayAutoHideControls,
            overlayLocked = this[OVERLAY_LOCKED] ?: defaults.overlayLocked,
            overlayPositionPreset = this[OVERLAY_POS_PRESET] ?: defaults.overlayPositionPreset,
            endpointSensitivity = this[ENDPOINT_SENSITIVITY] ?: defaults.endpointSensitivity,
            enableAudioAgc = this[ENABLE_AUDIO_AGC] ?: defaults.enableAudioAgc,
            enableDcFilter = this[ENABLE_DC_FILTER] ?: defaults.enableDcFilter,
            tinyAsrLowCpu = this[TINYASR_LOW_CPU] ?: defaults.tinyAsrLowCpu,
            tinyAsrBeamWidth = (this[TINYASR_BEAM_WIDTH] ?: defaults.tinyAsrBeamWidth).coerceIn(1, 4),
            appThemeMode = this[APP_THEME_MODE] ?: defaults.appThemeMode,
            appAccentTheme = this[APP_ACCENT_THEME] ?: defaults.appAccentTheme,
            amoledDark = this[AMOLED_DARK] ?: defaults.amoledDark,
            uiLanguageCode = this[UI_LANG] ?: defaults.uiLanguageCode,
            onboardingComplete = this[ONBOARDING_COMPLETE] ?: defaults.onboardingComplete,
            saveHistory = this[SAVE_HISTORY] ?: defaults.saveHistory,
            historyMaxEntries = (this[HISTORY_MAX_ENTRIES] ?: defaults.historyMaxEntries).coerceIn(50, 5000),
            includePrereleaseUpdates = this[INCLUDE_PRERELEASE] ?: defaults.includePrereleaseUpdates,
            dismissedUpdateTag = this[DISMISSED_UPDATE_TAG] ?: defaults.dismissedUpdateTag,
            borderlineWarningDismissed = this[BORDERLINE_WARNING_DISMISSED] ?: defaults.borderlineWarningDismissed,
            compatibilityGateDone = this[COMPAT_GATE_DONE] ?: defaults.compatibilityGateDone,
            compatibilityOverride = this[COMPAT_OVERRIDE] ?: defaults.compatibilityOverride,
            simulatedCompatibilityTier = this[SIMULATED_TIER],
            settingsSchemaVersion = resolvedSchemaVersion,
            tinyAsrUpgradeNoticeActive = this[TINYASR_UPGRADE_NOTICE_ACTIVE] ?: defaults.tinyAsrUpgradeNoticeActive
        )
    }

    private companion object {
        val SOURCE = stringPreferencesKey("source")
        val TARGET = stringPreferencesKey("target")
        val TRANSLATION_ENABLED = booleanPreferencesKey("translation_enabled")
        val AUTO_DETECT = booleanPreferencesKey("auto_detect")
        val TEXT_SIZE = floatPreferencesKey("text_size")
        val OPACITY = floatPreferencesKey("opacity")
        val SHOW_ORIGINAL = booleanPreferencesKey("show_original")
        val BASE_URL = stringPreferencesKey("base_url")
        val LIBRE_API_KEY = stringPreferencesKey("libre_api_key")
        val OVERLAY_X = intPreferencesKey("overlay_x")
        val OVERLAY_Y = intPreferencesKey("overlay_y")
        val OVERLAY_MIN = booleanPreferencesKey("overlay_min")
        val AUDIO_SOURCE = stringPreferencesKey("audio_source")
        val STT_BACKEND = stringPreferencesKey("stt_backend")
        val TRANSLATION_BACKEND = stringPreferencesKey("translation_backend")
        val STT_URL = stringPreferencesKey("stt_url")
        val OVERLAY_W = intPreferencesKey("overlay_w")
        val OVERLAY_H = intPreferencesKey("overlay_h")
        val OVERLAY_THEME = stringPreferencesKey("overlay_theme")
        val OVERLAY_FONT = stringPreferencesKey("overlay_font")
        val OVERLAY_WIDTH_PCT = intPreferencesKey("overlay_width_pct")
        val OVERLAY_MAX_LINES = intPreferencesKey("overlay_max_lines")
        val OVERLAY_ALIGNMENT = stringPreferencesKey("overlay_alignment")
        val OVERLAY_BOLD = booleanPreferencesKey("overlay_bold")
        val OVERLAY_OUTLINE = booleanPreferencesKey("overlay_outline")
        val OVERLAY_RADIUS = intPreferencesKey("overlay_radius")
        val OVERLAY_ORIGINAL_ABOVE = booleanPreferencesKey("overlay_original_above")
        val CAPTION_CLEAR_TIMEOUT = intPreferencesKey("caption_clear_timeout_sec")
        val OVERLAY_AUTO_HIDE_CONTROLS = booleanPreferencesKey("overlay_auto_hide_controls")
        val OVERLAY_LOCKED = booleanPreferencesKey("overlay_locked")
        val OVERLAY_POS_PRESET = stringPreferencesKey("overlay_pos_preset")
        val ENDPOINT_SENSITIVITY = stringPreferencesKey("endpoint_sensitivity")
        val ENABLE_AUDIO_AGC = booleanPreferencesKey("enable_audio_agc")
        val ENABLE_DC_FILTER = booleanPreferencesKey("enable_dc_filter")
        val TINYASR_LOW_CPU = booleanPreferencesKey("tinyasr_low_cpu")
        val TINYASR_BEAM_WIDTH = intPreferencesKey("tinyasr_beam_width")
        val APP_THEME_MODE = stringPreferencesKey("app_theme_mode")
        val APP_ACCENT_THEME = stringPreferencesKey("app_accent_theme")
        val AMOLED_DARK = booleanPreferencesKey("amoled_dark")
        val UI_LANG = stringPreferencesKey("ui_language")
        val ONBOARDING_COMPLETE = booleanPreferencesKey("onboarding_complete")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val HISTORY_MAX_ENTRIES = intPreferencesKey("history_max_entries")
        val INCLUDE_PRERELEASE = booleanPreferencesKey("include_prerelease_updates")
        val DISMISSED_UPDATE_TAG = stringPreferencesKey("dismissed_update_tag")
        val BORDERLINE_WARNING_DISMISSED = booleanPreferencesKey("borderline_warning_dismissed")
        val COMPAT_GATE_DONE = booleanPreferencesKey("compat_gate_done")
        val COMPAT_OVERRIDE = booleanPreferencesKey("compat_override")
        val SIMULATED_TIER = stringPreferencesKey("simulated_tier")
        val SETTINGS_SCHEMA_VERSION = intPreferencesKey("settings_schema_version")
        val TINYASR_UPGRADE_NOTICE_ACTIVE = booleanPreferencesKey("tinyasr_upgrade_notice_active")
    }
}
