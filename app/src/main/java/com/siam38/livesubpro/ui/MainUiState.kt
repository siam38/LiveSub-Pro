package com.siam38.livesubpro.ui

import com.siam38.livesubpro.compatibility.DeviceSpecs
import com.siam38.livesubpro.service.CaptionRuntimeState
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.Language
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.settings.TranslationBackend
import com.siam38.livesubpro.speech.SherpaModel
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.SherpaModelState
import com.siam38.livesubpro.translation.MlKitLanguages
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository.UiLocalizationStage
import com.siam38.livesubpro.update.UpdateCheckState
import com.siam38.livesubpro.update.UpdateDownloadState
import com.siam38.livesubpro.update.UpdateInfo

data class MainUiState(
    val settings: CaptionSettings = CaptionSettings(),
    val runtime: CaptionRuntimeState = CaptionRuntimeState(),
    val micPermissionGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val libreLanguages: List<Language> = emptyList(),
    val libreLoading: Boolean = false,
    val libreError: String? = null,
    val sherpaModels: Map<String, SherpaModelState> = emptyMap(),
    val sherpaActiveModel: SherpaModel? = null,
    val sherpaNeededModel: SherpaModel? = null,
    val installedModelsBytes: Long = 0L,
    val availableUpdate: UpdateInfo? = null,
    val updateCheckState: UpdateCheckState = UpdateCheckState(),
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val installedFromPlayStore: Boolean = false,
    val uiLanguageCode: String = "system",
    val resolvedUiLanguageCode: String = "en",
    val uiLanguageIsBuiltIn: Boolean = true,
    val uiLocalizationBusy: Boolean = false,
    val uiLocalizationError: String? = null,
    val uiLocalizationStage: UiLocalizationStage = UiLocalizationStage.DOWNLOADING,
    val uiLocalizationTranslated: Int = 0,
    val uiLocalizationTotal: Int = 0,
    val onboardingComplete: Boolean = false,
    val deviceSpecs: DeviceSpecs? = null,
    val showUnsupportedModal: Boolean = false,
    val showTutorial: Boolean = false,
    val legacyPackageInstalled: String? = null,
    val legacyUninstallDismissed: Boolean = false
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

    /** Number of downloaded Sherpa models. */
    val installedModelCount: Int
        get() = sherpaModels.values.count { it.installed }

    /** Active non-skipped update ready to surface in banners/badges. */
    val visibleUpdate: UpdateInfo?
        get() = availableUpdate?.takeUnless {
            settings.dismissedUpdateTag.isNotBlank() && it.tagName == settings.dismissedUpdateTag
        }

    private fun translationLanguages(): List<Language> = when (settings.translationBackend) {
        TranslationBackend.ML_KIT -> MlKitLanguages.LIST
        TranslationBackend.LIBRE_TRANSLATE ->
            if (libreLanguages.isNotEmpty()) libreLanguages else Language.FALLBACK
    }
}
