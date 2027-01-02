package com.siam38.livesubpro.ui

import android.Manifest
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.siam38.livesubpro.BuildConfig
import com.siam38.livesubpro.compatibility.CompatibilityTier
import com.siam38.livesubpro.compatibility.DeviceCompatibilityChecker
import com.siam38.livesubpro.compatibility.DeviceSpecs
import com.siam38.livesubpro.data.CaptionProfile
import com.siam38.livesubpro.data.HistoryPolicy
import com.siam38.livesubpro.di.AppContainer
import com.siam38.livesubpro.overlay.OverlayThemeCatalog
import com.siam38.livesubpro.service.CaptionForegroundService
import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.SettingsUpgradeMigration
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.settings.TranslationBackend
import com.siam38.livesubpro.speech.RecognitionStatus
import com.siam38.livesubpro.speech.SherpaModel
import com.siam38.livesubpro.speech.SherpaModelCatalog
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.speech.TinyAsrPack
import com.siam38.livesubpro.update.InstallLaunchResult
import com.siam38.livesubpro.update.UpdateDownloadState
import com.siam38.livesubpro.update.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    val container: AppContainer,
    application: Application
) : AndroidViewModel(application) {

    private val mutableState = MutableStateFlow(
        MainUiState(
            installedFromPlayStore = detectPlayStoreInstall(),
            legacyPackageInstalled = detectInstalledLegacyPackage()
        )
    )
    val state: StateFlow<MainUiState> = mutableState.asStateFlow()

    private var lastInspectedSimTier: String? = "__uninitialized__"
    private var cachedDeviceSpecs: DeviceSpecs? = null
    private var upgradeMigrationChecked: Boolean = false

    init {
        viewModelScope.launch {
            container.settingsRepository.settingsFlow.collectLatest { settings ->
                val specs = if (cachedDeviceSpecs != null && lastInspectedSimTier == settings.simulatedCompatibilityTier) {
                    cachedDeviceSpecs!!
                } else {
                    val simulatedTier = settings.simulatedCompatibilityTier?.let { name ->
                        runCatching { CompatibilityTier.valueOf(name) }.getOrNull()
                    }
                    withContext(Dispatchers.IO) {
                        DeviceCompatibilityChecker.inspect(getApplication(), simulatedTier)
                    }.also {
                        cachedDeviceSpecs = it
                        lastInspectedSimTier = settings.simulatedCompatibilityTier
                    }
                }

                // One-time migration for any pre-v2.2.0 version: switch on-device installs to TinyASR
                // and kick off an automatic download of the matching language pack (with "Use Sherpa anyway" rollback).
                if (!upgradeMigrationChecked) {
                    upgradeMigrationChecked = true
                    val hasTinyPack = withContext(Dispatchers.IO) {
                        container.tinyAsrModelStore.installedPackFor(settings.sourceLanguageCode) != null
                    }
                    val plan = SettingsUpgradeMigration.planMigration(
                        settings = settings,
                        compatibilityTier = specs.tier,
                        tinyAsrPackAlreadyInstalled = hasTinyPack
                    )
                    if (plan.shouldPersist) {
                        viewModelScope.launch {
                            container.settingsRepository.update { curr ->
                                SettingsUpgradeMigration.planMigration(
                                    settings = curr,
                                    compatibilityTier = specs.tier,
                                    tinyAsrPackAlreadyInstalled = hasTinyPack
                                ).updatedSettings
                            }
                            plan.autoDownloadTinyAsrPack?.let { pack ->
                                if (!container.tinyAsrModelStore.isInstalled(pack)) {
                                    container.tinyAsrModelStore.download(pack)
                                }
                            }
                        }
                    }
                }

                var shouldShowUnsupported = mutableState.value.showUnsupportedModal

                if (specs.tier == CompatibilityTier.UNSUPPORTED && !settings.compatibilityOverride) {
                    if (settings.sttBackend.isOnDevice || settings.translationBackend == TranslationBackend.ML_KIT) {
                        if (settings.compatibilityGateDone) {
                            shouldShowUnsupported = true
                        }
                        viewModelScope.launch {
                            container.settingsRepository.update { curr ->
                                curr.copy(
                                    sttBackend = SttBackend.REMOTE_WHISPER,
                                    translationBackend = TranslationBackend.LIBRE_TRANSLATE
                                )
                            }
                        }
                    }
                }

                mutableState.update { curr ->
                    curr.copy(
                        settings = settings,
                        uiLanguageCode = settings.uiLanguageCode,
                        onboardingComplete = settings.onboardingComplete,
                        micPermissionGranted = hasMicPermission(),
                        overlayPermissionGranted = hasOverlayPermission(),
                        deviceSpecs = specs,
                        showUnsupportedModal = shouldShowUnsupported
                    )
                }
                refreshOnDeviceModelsDerived()
                clearStaleSetupErrorIfReady()
            }
        }
        viewModelScope.launch {
            container.uiLocalization.state.collectLatest { l10n ->
                mutableState.update { curr ->
                    curr.copy(
                        uiLanguageCode = l10n.languageCode,
                        resolvedUiLanguageCode = l10n.resolvedLanguageCode,
                        uiLanguageIsBuiltIn = l10n.isBuiltIn,
                        uiLocalizationBusy = l10n.modelBusy,
                        uiLocalizationError = l10n.error,
                        uiLocalizationStage = l10n.stage,
                        uiLocalizationTranslated = l10n.translatedCount,
                        uiLocalizationTotal = l10n.translatedTotal
                    )
                }
            }
        }
        viewModelScope.launch { container.uiLocalization.restore() }
        viewModelScope.launch {
            container.runtimeStore.state.collectLatest { runtime ->
                mutableState.update { curr ->
                    curr.copy(
                        runtime = runtime,
                        micPermissionGranted = hasMicPermission(),
                        overlayPermissionGranted = hasOverlayPermission()
                    )
                }
            }
        }
        viewModelScope.launch {
            container.languageCatalogStore.state.collectLatest { catalog ->
                mutableState.update { curr ->
                    curr.copy(
                        libreLanguages = catalog.languages,
                        libreLoading = catalog.loading,
                        libreError = catalog.error
                    )
                }
            }
        }
        viewModelScope.launch {
            container.sherpaModelStore.state.collectLatest { sherpa ->
                val sherpaBytes = withContext(Dispatchers.IO) {
                    container.sherpaModelStore.totalInstalledBytes()
                }
                mutableState.update { curr ->
                    curr.copy(
                        sherpaModels = sherpa,
                        sherpaInstalledBytes = sherpaBytes,
                        installedModelsBytes = sherpaBytes + curr.tinyAsrInstalledBytes
                    )
                }
                refreshOnDeviceModelsDerived()
                clearStaleSetupErrorIfReady()
            }
        }
        viewModelScope.launch {
            container.tinyAsrModelStore.state.collectLatest { tiny ->
                val tinyBytes = withContext(Dispatchers.IO) {
                    container.tinyAsrModelStore.totalInstalledBytes()
                }
                val vadReady = container.tinyAsrModelStore.isVadInstalled()
                mutableState.update { curr ->
                    curr.copy(
                        tinyAsrModels = tiny,
                        tinyAsrVadInstalled = vadReady,
                        tinyAsrInstalledBytes = tinyBytes,
                        installedModelsBytes = curr.sherpaInstalledBytes + tinyBytes
                    )
                }
                refreshOnDeviceModelsDerived()
                clearStaleSetupErrorIfReady()
            }
        }
        viewModelScope.launch {
            container.tinyAsrModelStore.vadInstalled.collectLatest { vadReady ->
                mutableState.update { it.copy(tinyAsrVadInstalled = vadReady) }
            }
        }
        if (BuildConfig.GITHUB_SELF_UPDATE_ENABLED) {
            viewModelScope.launch {
                container.updateChecker.checkState.collectLatest { check ->
                    mutableState.update {
                        it.copy(
                            updateCheckState = check,
                            availableUpdate = check.available
                        )
                    }
                }
            }
            viewModelScope.launch {
                container.updateDownloader.state.collectLatest { dl ->
                    mutableState.update { it.copy(updateDownloadState = dl) }
                }
            }
            viewModelScope.launch {
                val settings = container.settingsRepository.settingsFlow.first()
                container.updateChecker.check(includePrereleases = settings.includePrereleaseUpdates)
            }
        }
    }

    // --- Software Updater ---

    fun checkForUpdatesNow() {
        if (!BuildConfig.GITHUB_SELF_UPDATE_ENABLED) return
        viewModelScope.launch {
            val includePre = mutableState.value.settings.includePrereleaseUpdates
            container.updateChecker.check(includePrereleases = includePre)
        }
    }

    fun updateIncludePrereleases(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.update {
                it.copy(includePrereleaseUpdates = enabled, dismissedUpdateTag = "")
            }
            if (BuildConfig.GITHUB_SELF_UPDATE_ENABLED) {
                container.updateChecker.check(includePrereleases = enabled)
            }
        }
    }

    fun skipUpdateVersion(tagName: String) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(dismissedUpdateTag = tagName) }
        }
    }

    fun dismissUpdate() {
        val tag = mutableState.value.availableUpdate?.tagName
        if (!tag.isNullOrBlank()) {
            skipUpdateVersion(tag)
        }
        container.updateChecker.dismiss()
    }

    fun startUpdateDownload(info: UpdateInfo) {
        container.updateDownloader.startDownload(info)
    }

    fun cancelUpdateDownload() {
        container.updateDownloader.cancel()
    }

    fun installDownloadedUpdate(context: Context): InstallLaunchResult {
        val ready = mutableState.value.updateDownloadState as? UpdateDownloadState.ReadyToInstall
            ?: return InstallLaunchResult.FAILED
        return container.updateDownloader.launchInstall(context, ready.apkFile)
    }

    fun openUpdateUrl(context: Context, info: UpdateInfo) {
        val target = info.releasePageUrl.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: info.apkDownloadUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: return
        safeOpenUrl(context, target)
    }

    fun safeOpenUrl(context: Context, url: String) {
        if (!url.startsWith("https://", ignoreCase = true) && !url.startsWith("http://", ignoreCase = true)) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w("MainViewModel", "No browser installed to open URL", e)
        } catch (e: RuntimeException) {
            Log.w("MainViewModel", "Unable to open URL", e)
        }
    }

    // --- Live Service Actions ---

    fun togglePauseResume(context: Context) {
        val intent = Intent(context, CaptionForegroundService::class.java).apply {
            action = CaptionForegroundService.ACTION_PAUSE_RESUME
        }
        runCatching { context.startService(intent) }
    }

    fun toggleOverlayLock() {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(overlayLocked = !it.overlayLocked) }
        }
    }

    // --- Permissions & Languages ---

    fun refreshPermissionState() {
        mutableState.update {
            it.copy(
                micPermissionGranted = hasMicPermission(),
                overlayPermissionGranted = hasOverlayPermission(),
                legacyPackageInstalled = detectInstalledLegacyPackage()
            )
        }
        container.uiLocalization.refreshSystemLanguageIfNeeded()
        clearStaleSetupErrorIfReady()
    }

    fun updateSource(code: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(sourceLanguageCode = code) } }
    }

    fun updateTarget(code: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(targetLanguageCode = code) } }
    }

    fun updateTranslationEnabled(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(translationEnabled = enabled) } }
    }

    fun swapLanguages() {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val newSource = current.targetLanguageCode
                val newTarget = current.sourceLanguageCode
                val supported = when (current.sttBackend) {
                    SttBackend.LOCAL_SHERPA -> SherpaModelCatalog.defaultFor(newSource) != null
                    SttBackend.LOCAL_TINYASR -> TinyAsrModelCatalog.defaultFor(newSource) != null
                    else -> true
                }
                if (!supported) {
                    current
                } else {
                    current.copy(
                        sourceLanguageCode = newSource,
                        targetLanguageCode = newTarget
                    )
                }
            }
        }
    }

    fun updateAutoDetect(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(autoDetectSource = enabled) } }
    }

    // --- Broadcast Overlay & Subtitle Controls ---

    fun updateTextSize(size: Float) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(textSizeSp = size) } }
    }

    fun updateOpacity(opacity: Float) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayOpacity = opacity) } }
    }

    fun updateShowOriginal(show: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(showOriginal = show) } }
    }

    fun updateOverlayTheme(themeId: String) {
        val preset = OverlayThemeCatalog.find(themeId)
        viewModelScope.launch {
            container.settingsRepository.update {
                it.copy(
                    overlayThemeId = preset.id,
                    overlayOpacity = preset.defaultOpacity,
                    overlayTextOutline = if (preset.id == "borderless") true else it.overlayTextOutline
                )
            }
        }
    }

    fun updateOverlayFont(fontId: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayFontId = fontId) } }
    }

    fun updateOverlayWidthPercent(percent: Int) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(overlayWidthPercent = percent.coerceIn(60, 100)) }
        }
    }

    fun updateOverlayMaxLines(lines: Int) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(overlayMaxLines = lines.coerceIn(1, 4)) }
        }
    }

    fun updateOverlayTextAlignment(alignment: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayTextAlignment = alignment) } }
    }

    fun updateOverlayBoldText(bold: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayBoldText = bold) } }
    }

    fun updateOverlayTextOutline(outline: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayTextOutline = outline) } }
    }

    fun updateOverlayCornerRadius(radiusDp: Int) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(overlayCornerRadiusDp = radiusDp.coerceIn(0, 28)) }
        }
    }

    fun updateOverlayOriginalAbove(above: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayOriginalAbove = above) } }
    }

    fun updateCaptionClearTimeout(seconds: Int) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(captionClearTimeoutSec = seconds.coerceIn(0, 30)) }
        }
    }

    fun updateOverlayAutoHideControls(autoHide: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayAutoHideControls = autoHide) } }
    }

    fun updateOverlayPositionPreset(preset: String) {
        viewModelScope.launch {
            container.settingsRepository.update {
                it.copy(
                    overlayPositionPreset = preset,
                    overlayX = CaptionSettings.UNSET_POSITION,
                    overlayY = CaptionSettings.UNSET_POSITION
                )
            }
        }
    }

    fun resetOverlayLayout() {
        viewModelScope.launch {
            container.settingsRepository.update {
                it.copy(
                    overlayPositionPreset = "bottom",
                    overlayX = CaptionSettings.UNSET_POSITION,
                    overlayY = CaptionSettings.UNSET_POSITION,
                    overlayWidthPercent = 92,
                    overlayLocked = false,
                    overlayMinimized = false
                )
            }
        }
    }

    // --- Speech, Audio, Translation & History Settings ---

    fun updateEndpointSensitivity(sensitivity: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(endpointSensitivity = sensitivity) } }
    }

    fun updateEnableAudioAgc(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(enableAudioAgc = enabled) } }
    }

    fun updateEnableDcFilter(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(enableDcFilter = enabled) } }
    }

    fun updateTinyAsrLowCpu(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(tinyAsrLowCpu = enabled) } }
    }

    fun updateTinyAsrBeamWidth(beamWidth: Int) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(tinyAsrBeamWidth = beamWidth.coerceIn(1, 4)) }
        }
    }

    fun updateAppThemeMode(mode: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(appThemeMode = mode) } }
    }

    fun updateAppAccentTheme(accent: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(appAccentTheme = accent) } }
    }

    fun updateAmoledDark(enabled: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(amoledDark = enabled) } }
    }

    fun updateSaveHistory(save: Boolean) {
        viewModelScope.launch {
            val max = mutableState.value.settings.historyMaxEntries
            container.settingsRepository.update { it.copy(saveHistory = save) }
            container.transcriptHistory.setPolicy(HistoryPolicy(maxEntries = max, retainHistory = save))
        }
    }

    fun updateHistoryMaxEntries(maxEntries: Int) {
        viewModelScope.launch {
            val retain = mutableState.value.settings.saveHistory
            container.settingsRepository.update { it.copy(historyMaxEntries = maxEntries) }
            container.transcriptHistory.setPolicy(HistoryPolicy(maxEntries = maxEntries, retainHistory = retain))
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch { container.transcriptHistory.clear() }
    }

    fun applyProfile(profile: CaptionProfile) {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val validSource = when (current.sttBackend) {
                    SttBackend.LOCAL_SHERPA ->
                        if (SherpaModelCatalog.defaultFor(profile.sourceLanguage) == null) current.sourceLanguageCode
                        else profile.sourceLanguage
                    SttBackend.LOCAL_TINYASR ->
                        if (TinyAsrModelCatalog.defaultFor(profile.sourceLanguage) == null) current.sourceLanguageCode
                        else profile.sourceLanguage
                    else -> profile.sourceLanguage
                }
                current.copy(
                    sourceLanguageCode = validSource,
                    targetLanguageCode = profile.targetLanguage,
                    translationEnabled = profile.translationEnabled,
                    textSizeSp = profile.textSizeSp,
                    showOriginal = profile.showOriginal
                )
            }
        }
    }

    fun updateBaseUrl(url: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(serverBaseUrl = url) } }
    }

    fun updateLibreApiKey(apiKey: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(libreTranslateApiKey = apiKey) } }
    }

    fun refreshLibreCatalog() {
        container.languageCatalogStore.refresh()
    }

    fun updateAudioSource(source: AudioSource) {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val adjustedBackend = if (source == AudioSource.SYSTEM && current.sttBackend == SttBackend.ANDROID_BUILT_IN) {
                    val hasSherpaOnly = container.sherpaModelStore.installedModelFor(current.sourceLanguageCode) != null &&
                        container.tinyAsrModelStore.installedPackFor(current.sourceLanguageCode) == null
                    if (hasSherpaOnly) SttBackend.LOCAL_SHERPA else SttBackend.LOCAL_TINYASR
                } else {
                    current.sttBackend
                }
                current.copy(audioSource = source, sttBackend = adjustedBackend)
            }
        }
    }

    fun downloadSherpaModel(model: SherpaModel) {
        container.sherpaModelStore.download(model)
    }

    fun cancelSherpaModelDownload(model: SherpaModel) {
        container.sherpaModelStore.cancelDownload(model)
    }

    fun deleteSherpaModel(model: SherpaModel) {
        container.sherpaModelStore.delete(model)
    }

    fun downloadTinyAsrPack(pack: TinyAsrPack) {
        container.tinyAsrModelStore.download(pack)
    }

    fun cancelTinyAsrDownload(pack: TinyAsrPack) {
        container.tinyAsrModelStore.cancelDownload(pack)
    }

    fun deleteTinyAsrPack(pack: TinyAsrPack) {
        container.tinyAsrModelStore.delete(pack)
    }

    /**
     * Dismisses the one-time v2.2.0 TinyASR upgrade card while staying on TinyASR.
     */
    fun dismissTinyAsrUpgradeNotice() {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(tinyAsrUpgradeNoticeActive = false) }
        }
    }

    /**
     * Cancels any in-flight automatic TinyASR upgrade download and restores Sherpa-ONNX permanently
     * (settingsSchemaVersion stays at v2 so the upgrade migration will never override this choice).
     */
    fun revertUpgradeToSherpa() {
        mutableState.value.tinyAsrNeededPack?.let { pack ->
            container.tinyAsrModelStore.cancelDownload(pack)
        }
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val adjustedSource =
                    if (SherpaModelCatalog.defaultFor(current.sourceLanguageCode) != null) current.sourceLanguageCode
                    else "en"
                current.copy(
                    sttBackend = SttBackend.LOCAL_SHERPA,
                    sourceLanguageCode = adjustedSource,
                    settingsSchemaVersion = CaptionSettings.CURRENT_SETTINGS_SCHEMA_VERSION,
                    tinyAsrUpgradeNoticeActive = false
                )
            }
        }
    }

    /**
     * Activates an on-device backend and optionally sets a matching source language in one atomic update
     * (used by the redesigned Model Manager when tapping "Use" on an installed model pack).
     */
    fun activateOnDeviceModel(backend: SttBackend, preferredSourceCode: String? = null) {
        val specs = mutableState.value.deviceSpecs
        if (specs?.tier == CompatibilityTier.UNSUPPORTED && !mutableState.value.settings.compatibilityOverride && backend.isOnDevice) {
            mutableState.update { it.copy(showUnsupportedModal = true) }
            return
        }
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val candidateSource = preferredSourceCode?.takeIf { it.isNotBlank() } ?: current.sourceLanguageCode
                val adjustedSource = when (backend) {
                    SttBackend.LOCAL_SHERPA ->
                        if (SherpaModelCatalog.defaultFor(candidateSource) != null) candidateSource else "en"
                    SttBackend.LOCAL_TINYASR ->
                        if (TinyAsrModelCatalog.defaultFor(candidateSource) != null) candidateSource else "en"
                    else -> candidateSource
                }
                current.copy(
                    sttBackend = backend,
                    sourceLanguageCode = adjustedSource,
                    tinyAsrUpgradeNoticeActive = false
                )
            }
        }
    }

    private fun refreshOnDeviceModelsDerived() {
        val source = mutableState.value.settings.sourceLanguageCode
        mutableState.update {
            it.copy(
                sherpaActiveModel = container.sherpaModelStore.installedModelFor(source),
                sherpaNeededModel = SherpaModelCatalog.defaultFor(source),
                tinyAsrActivePack = container.tinyAsrModelStore.installedPackFor(source),
                tinyAsrNeededPack = TinyAsrModelCatalog.defaultFor(source)
            )
        }
    }

    private fun clearStaleSetupErrorIfReady() {
        val ui = mutableState.value
        val err = ui.runtime.lastError ?: return
        if (ui.runtime.running) return
        val isSetupError =
            err.contains("Overlay permission", ignoreCase = true) ||
                err.contains("Microphone permission", ignoreCase = true) ||
                err.contains("No speech model", ignoreCase = true) ||
                err.contains("No on-device model", ignoreCase = true)
        if (!isSetupError) return

        val permissionsOk = hasOverlayPermission() && hasMicPermission()
        val modelOk = when (ui.settings.sttBackend) {
            SttBackend.LOCAL_SHERPA ->
                container.sherpaModelStore.installedModelFor(ui.settings.sourceLanguageCode) != null
            SttBackend.LOCAL_TINYASR ->
                container.tinyAsrModelStore.installedPackFor(ui.settings.sourceLanguageCode) != null
            else -> true
        }
        if (permissionsOk && modelOk) {
            container.runtimeStore.update {
                it.copy(lastError = null, status = RecognitionStatus.IDLE)
            }
        }
    }

    fun updateSttBackend(backend: SttBackend) {
        val specs = mutableState.value.deviceSpecs
        if (specs?.tier == CompatibilityTier.UNSUPPORTED && !mutableState.value.settings.compatibilityOverride && backend.isOnDevice) {
            mutableState.update { it.copy(showUnsupportedModal = true) }
            return
        }
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val adjustedSource = when (backend) {
                    SttBackend.LOCAL_SHERPA ->
                        if (SherpaModelCatalog.defaultFor(current.sourceLanguageCode) == null) "en"
                        else current.sourceLanguageCode
                    SttBackend.LOCAL_TINYASR ->
                        if (TinyAsrModelCatalog.defaultFor(current.sourceLanguageCode) == null) "en"
                        else current.sourceLanguageCode
                    else -> current.sourceLanguageCode
                }
                val adjustedAudio = if (
                    backend == SttBackend.ANDROID_BUILT_IN &&
                    current.audioSource == AudioSource.SYSTEM
                ) {
                    AudioSource.MIC
                } else {
                    current.audioSource
                }
                current.copy(
                    sttBackend = backend,
                    sourceLanguageCode = adjustedSource,
                    audioSource = adjustedAudio,
                    tinyAsrUpgradeNoticeActive = false
                )
            }
        }
    }

    fun updateTranslationBackend(backend: TranslationBackend) {
        val specs = mutableState.value.deviceSpecs
        if (specs?.tier == CompatibilityTier.UNSUPPORTED && !mutableState.value.settings.compatibilityOverride && backend == TranslationBackend.ML_KIT) {
            mutableState.update { it.copy(showUnsupportedModal = true) }
            return
        }
        viewModelScope.launch { container.settingsRepository.update { it.copy(translationBackend = backend) } }
    }

    fun dismissUnsupportedModal() {
        mutableState.update { it.copy(showUnsupportedModal = false) }
    }

    fun acknowledgeCompatibility(proceedAnyway: Boolean) {
        val specs = mutableState.value.deviceSpecs
        val overrideOnDevice = proceedAnyway && specs?.tier != CompatibilityTier.PASSED
        viewModelScope.launch {
            container.settingsRepository.update { curr ->
                val next = curr.copy(
                    compatibilityGateDone = true,
                    compatibilityOverride = overrideOnDevice
                )
                if (overrideOnDevice) {
                    next.copy(
                        sttBackend = if (curr.sttBackend.isOnDevice) curr.sttBackend else SttBackend.LOCAL_TINYASR,
                        translationBackend = TranslationBackend.ML_KIT
                    )
                } else {
                    next
                }
            }
        }
    }

    fun dismissBorderlineWarning() {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(borderlineWarningDismissed = true) }
        }
    }

    fun resetBorderlineWarning() {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(borderlineWarningDismissed = false) }
        }
    }

    fun setSimulatedTier(tier: CompatibilityTier?) {
        viewModelScope.launch {
            container.settingsRepository.update {
                it.copy(
                    simulatedCompatibilityTier = tier?.name,
                    borderlineWarningDismissed = false
                )
            }
        }
    }

    fun openTutorial() {
        mutableState.update { it.copy(showTutorial = true) }
    }

    fun closeTutorial() {
        mutableState.update { it.copy(showTutorial = false) }
    }

    fun updateSttUrl(url: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(sttBaseUrl = url) } }
    }

    fun updateUiLanguage(code: String) {
        container.uiLocalization.select(code)
    }

    fun completeOnboarding(languageCode: String) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(onboardingComplete = true) }
            container.uiLocalization.select(languageCode)
        }
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
        val fallbacks = listOf(
            intent,
            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION),
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:${context.packageName}")
            )
        )
        for (candidate in fallbacks) {
            try {
                context.startActivity(candidate)
                return
            } catch (_: ActivityNotFoundException) {
            } catch (e: RuntimeException) {
                Log.w("MainViewModel", "Overlay settings intent rejected: $candidate", e)
            }
        }
    }

    fun openAppInfoSettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
        } catch (e: RuntimeException) {
            Log.w("MainViewModel", "App info settings intent rejected", e)
        }
    }

    fun dismissLegacyUninstallPrompt() {
        mutableState.update { it.copy(legacyUninstallDismissed = true) }
    }

    fun requestUninstallLegacyApp(context: Context) {
        val legacyPkg = mutableState.value.legacyPackageInstalled ?: return
        val uninstallIntent = Intent(Intent.ACTION_DELETE, Uri.parse("package:$legacyPkg")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val detailsFallback = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$legacyPkg")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(uninstallIntent)
        } catch (_: ActivityNotFoundException) {
            runCatching { context.startActivity(detailsFallback) }
        } catch (e: RuntimeException) {
            Log.w("MainViewModel", "Legacy uninstall intent rejected for $legacyPkg", e)
            runCatching { context.startActivity(detailsFallback) }
        }
    }

    private fun detectInstalledLegacyPackage(): String? {
        val appContext: Context = getApplication()
        val pm = appContext.packageManager
        val selfPkg = appContext.packageName
        for (pkg in LEGACY_PACKAGES) {
            if (pkg == selfPkg) continue
            val installed = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            } catch (_: Throwable) {
                false
            }
            if (installed) return pkg
        }
        return null
    }

    private fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            getApplication(),
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun hasOverlayPermission(): Boolean = Settings.canDrawOverlays(getApplication())

    private fun detectPlayStoreInstall(): Boolean {
        val context: Context = getApplication()
        val pm = context.packageManager
        val pkg = context.packageName
        return try {
            val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                pm.getInstallSourceInfo(pkg).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                pm.getInstallerPackageName(pkg)
            }
            installer == PLAY_STORE_INSTALLER
        } catch (_: Throwable) {
            false
        }
    }

    private companion object {
        const val PLAY_STORE_INSTALLER = "com.android.vending"
        val LEGACY_PACKAGES = listOf(
            "com.charles.livecaptionn",
            "com.charles.livecaptionn.dev"
        )
    }
}
