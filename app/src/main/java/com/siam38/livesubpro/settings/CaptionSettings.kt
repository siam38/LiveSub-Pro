package com.siam38.livesubpro.settings

import com.siam38.livesubpro.BuildConfig

data class CaptionSettings(
    val sourceLanguageCode: String = "zh",
    val targetLanguageCode: String = "en",
    val translationEnabled: Boolean = true,
    val autoDetectSource: Boolean = false,
    val textSizeSp: Float = 22f,
    val overlayOpacity: Float = 0.72f,
    val showOriginal: Boolean = false,
    val serverBaseUrl: String = DEFAULT_BASE_URL,
    val libreTranslateApiKey: String = "",
    val overlayX: Int = UNSET_POSITION,
    val overlayY: Int = UNSET_POSITION,
    val overlayMinimized: Boolean = false,

    val audioSource: AudioSource = AudioSource.SYSTEM,
    val sttBackend: SttBackend = SttBackend.LOCAL_TINYASR,
    val translationBackend: TranslationBackend = TranslationBackend.ML_KIT,
    val sttBaseUrl: String = DEFAULT_STT_URL,
    val overlayWidthDp: Int = DEFAULT_OVERLAY_WIDTH_DP,
    val overlayHeightDp: Int = DEFAULT_OVERLAY_HEIGHT_DP,

    // Broadcast subtitle & overlay controls
    val overlayThemeId: String = "cinema_dark",
    val overlayFontId: String = "sans",
    val overlayWidthPercent: Int = 92,
    val overlayMaxLines: Int = 3,
    val overlayTextAlignment: String = "center",
    val overlayBoldText: Boolean = true,
    val overlayTextOutline: Boolean = true,
    val overlayCornerRadiusDp: Int = 16,
    val overlayOriginalAbove: Boolean = true,
    val captionClearTimeoutSec: Int = 3,
    val overlayAutoHideControls: Boolean = true,
    val overlayLocked: Boolean = false,
    val overlayPositionPreset: String = "bottom",

    // Speech & audio tuning
    val endpointSensitivity: String = "accurate",
    val enableAudioAgc: Boolean = true,
    val enableDcFilter: Boolean = true,
    val tinyAsrLowCpu: Boolean = true,
    val tinyAsrBeamWidth: Int = 2,

    // App appearance, localization & history
    val appThemeMode: String = "system",
    val appAccentTheme: String = "rose",
    val amoledDark: Boolean = false,
    val uiLanguageCode: String = "system",
    val onboardingComplete: Boolean = false,
    val saveHistory: Boolean = true,
    val historyMaxEntries: Int = 500,

    // Software updates
    val includePrereleaseUpdates: Boolean = false,
    val dismissedUpdateTag: String = "",

    // Compatibility state
    val borderlineWarningDismissed: Boolean = false,
    val compatibilityGateDone: Boolean = false,
    val compatibilityOverride: Boolean = false,
    val simulatedCompatibilityTier: String? = null,

    // Versioned settings migration (v1 = v2.1.x Sherpa default, v2 = v2.2.0 TinyASR default)
    val settingsSchemaVersion: Int = CURRENT_SETTINGS_SCHEMA_VERSION,
    val tinyAsrUpgradeNoticeActive: Boolean = false
) {
    companion object {
        const val CURRENT_SETTINGS_SCHEMA_VERSION = 2
        val DEFAULT_BASE_URL: String = BuildConfig.DEFAULT_TRANSLATE_URL
        val DEFAULT_STT_URL: String = BuildConfig.DEFAULT_STT_URL
        const val UNSET_POSITION = -1
        const val DEFAULT_OVERLAY_WIDTH_DP = 360
        const val DEFAULT_OVERLAY_HEIGHT_DP = 120
        const val MIN_OVERLAY_WIDTH_DP = 180
        const val MIN_OVERLAY_HEIGHT_DP = 80
    }
}
