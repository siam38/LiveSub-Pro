package com.siam38.livesubpro.ui

import com.siam38.livesubpro.compatibility.DeviceSpecs
import com.siam38.livesubpro.service.CaptionRuntimeState
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.Language
import com.siam38.livesubpro.settings.LegacyAppInfo
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.settings.TranslationBackend
import com.siam38.livesubpro.speech.SherpaModel
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.SherpaModelState
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.speech.TinyAsrModelState
import com.siam38.livesubpro.speech.TinyAsrPack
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
    val tinyAsrModels: Map<String, TinyAsrModelState> = emptyMap(),
    val tinyAsrActivePack: TinyAsrPack? = null,
    val tinyAsrNeededPack: TinyAsrPack? = null,
    val tinyAsrVadInstalled: Boolean = false,
    val installedModelsBytes: Long = 0L,
    val sherpaInstalledBytes: Long = 0L,
    val tinyAsrInstalledBytes: Long = 0L,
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
    val legacyAppsInstalled: List<LegacyAppInfo> = emptyList(),
    val legacyUninstallDismissed: Boolean = false
) {
    /** First detected legacy package ID, retained for convenience. */
    val legacyPackageInstalled: String?
        get() = legacyAppsInstalled.firstOrNull()?.packageName
    /** Languages the user is allowed to pick as the speech source, given the current STT backend. */
    val availableSourceLanguages: List<Language>
        get() = when (settings.sttBackend) {
            SttBackend.LOCAL_TINYASR ->
                TinyAsrModelCatalog.LANGUAGES.map { (code, name) -> Language(code, name) }
            SttBackend.LOCAL_SHERPA ->
                SherpaModelCatalog.LANGUAGES.map { (code, name) -> Language(code, name) }
            SttBackend.REMOTE_WHISPER,
            SttBackend.ANDROID_BUILT_IN ->
                translationLanguages()
        }

    /** Target language list is driven by whichever translation engine is active. */
    val availableTargetLanguages: List<Language>
        get() = translationLanguages()

    /** Number of downloaded TinyASR packs. */
    val installedTinyAsrCount: Int
        get() = tinyAsrModels.values.count { it.installed }

    /** Number of downloaded Sherpa models. */
    val installedSherpaCount: Int
        get() = sherpaModels.values.count { it.installed }

    /** Combined number of downloaded offline models across both TinyASR and Sherpa-ONNX. */
    val installedModelCount: Int
        get() = installedTinyAsrCount + installedSherpaCount

    /** Whether the currently selected on-device backend has an installed model for the source language. */
    val hasActiveOnDeviceModel: Boolean
        get() = when (settings.sttBackend) {
            SttBackend.LOCAL_TINYASR -> tinyAsrActivePack != null
            SttBackend.LOCAL_SHERPA -> sherpaActiveModel != null
            else -> true
        }

    /** Display name of the currently active offline model for the selected backend and source language. */
    val activeOnDeviceModelName: String?
        get() = when (settings.sttBackend) {
            SttBackend.LOCAL_TINYASR -> tinyAsrActivePack?.displayName
            SttBackend.LOCAL_SHERPA -> sherpaActiveModel?.displayName
            else -> null
        }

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
