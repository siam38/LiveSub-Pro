package com.charles.livecaptionn.ui

import com.charles.livecaptionn.compatibility.DeviceSpecs
import com.charles.livecaptionn.service.CaptionRuntimeState
import com.charles.livecaptionn.settings.CaptionSettings
import com.charles.livecaptionn.settings.Language
import com.charles.livecaptionn.settings.SttBackend
import com.charles.livecaptionn.settings.TranslationBackend
import com.charles.livecaptionn.speech.SherpaModel
import com.charles.livecaptionn.speech.SherpaModelCatalog
import com.charles.livecaptionn.speech.SherpaModelState
import com.charles.livecaptionn.translation.MlKitLanguages
import com.charles.livecaptionn.ui.l10n.UiLocalizationRepository.UiLocalizationStage
import com.charles.livecaptionn.update.UpdateInfo

data class MainUiState(
    val settings: CaptionSettings = CaptionSettings(),
    val runtime: CaptionRuntimeState = CaptionRuntimeState(),
    val micPermissionGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val libreLanguages: List<Language> = emptyList(),
    val libreLoading: Boolean = false,
    val libreError: String? = null,
    /** Download state per Sherpa model id, for the model sheet. */
    val sherpaModels: Map<String, SherpaModelState> = emptyMap(),
    /** Installed Sherpa model currently serving the source language (null = none yet). */
    val sherpaActiveModel: SherpaModel? = null,
    /** Recommended Sherpa model for the source language (what setup offers to download). */
    val sherpaNeededModel: SherpaModel? = null,
    val availableUpdate: UpdateInfo? = null,
    /** True when the running APK was installed from the Google Play Store. */
    val installedFromPlayStore: Boolean = false,
    /** Interface language (e.g. "es", "zh") for the app's own menus/text. */
    val uiLanguageCode: String = "en",
    /** True while an ML Kit UI-translation model downloads / strings translate. */
    val uiLocalizationBusy: Boolean = false,
    val uiLocalizationError: String? = null,
    /** Which phase of UI localization is running (download vs. translate). */
    val uiLocalizationStage: UiLocalizationStage = UiLocalizationStage.DOWNLOADING,
    /** Translation progress while the catalog is being localized. */
    val uiLocalizationTranslated: Int = 0,
    val uiLocalizationTotal: Int = 0,
    /** True once the first-launch onboarding has been completed. */
    val onboardingComplete: Boolean = false,
    /** Hardware inspection results for running on-device AI models. */
    val deviceSpecs: DeviceSpecs? = null,
    /** Dismissible alert when device is unsupported for on-device AI. */
    val showUnsupportedModal: Boolean = false,
    /** Whether the in-app tutorial screen is open. */
    val showTutorial: Boolean = false
) {
    /** Languages the user is allowed to pick as the speech source, given the current STT backend. */
    val availableSourceLanguages: List<Language>
        get() = when (settings.sttBackend) {
            SttBackend.LOCAL_SHERPA ->
                SherpaModelCatalog.LANGUAGES.map { (code, name) -> Language(code, name) }
            SttBackend.REMOTE_WHISPER,
            SttBackend.ANDROID_BUILT_IN ->
                translationLanguages()
        }

    /** Target language list is driven by whichever translation engine is active. */
    val availableTargetLanguages: List<Language>
        get() = translationLanguages()

    private fun translationLanguages(): List<Language> = when (settings.translationBackend) {
        TranslationBackend.ML_KIT -> MlKitLanguages.LIST
        TranslationBackend.LIBRE_TRANSLATE ->
            if (libreLanguages.isNotEmpty()) libreLanguages else Language.FALLBACK
    }
}
