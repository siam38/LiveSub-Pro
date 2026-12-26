package com.charles.livecaptionn.ui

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
import com.charles.livecaptionn.BuildConfig
import com.charles.livecaptionn.compatibility.CompatibilityTier
import com.charles.livecaptionn.compatibility.DeviceCompatibilityChecker
import com.charles.livecaptionn.compatibility.DeviceSpecs
import com.charles.livecaptionn.data.CaptionProfile
import com.charles.livecaptionn.di.AppContainer
import com.charles.livecaptionn.settings.AudioSource
import com.charles.livecaptionn.settings.SttBackend
import com.charles.livecaptionn.settings.TranslationBackend
import com.charles.livecaptionn.speech.RecognitionStatus
import com.charles.livecaptionn.speech.SherpaModel
import com.charles.livecaptionn.speech.SherpaModelCatalog
import com.charles.livecaptionn.update.UpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(
    private val container: AppContainer,
    application: Application
) : AndroidViewModel(application) {

    private val mutableState = MutableStateFlow(
        MainUiState(installedFromPlayStore = detectPlayStoreInstall())
    )
    val state: StateFlow<MainUiState> = mutableState.asStateFlow()

    private var lastInspectedSimTier: String? = "__uninitialized__"
    private var cachedDeviceSpecs: DeviceSpecs? = null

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

                var shouldShowUnsupported = mutableState.value.showUnsupportedModal

                if (specs.tier == CompatibilityTier.UNSUPPORTED && !settings.compatibilityOverride) {
                    if (settings.sttBackend == SttBackend.LOCAL_SHERPA || settings.translationBackend == TranslationBackend.ML_KIT) {
                        // Avoid stacking UnsupportedDeviceDialog on top of the first-run CompatibilityGateDialog.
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
                refreshSherpaDerived()
                clearStaleSetupErrorIfReady()
            }
        }
        viewModelScope.launch {
            container.uiLocalization.state.collectLatest { l10n ->
                mutableState.update { curr ->
                    curr.copy(
                        uiLanguageCode = l10n.languageCode,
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
                // Never clear runtime errors here — MediaProjection denial or audio start
                // failures must remain visible to the user until they fix/retry.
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
                mutableState.update { it.copy(sherpaModels = sherpa) }
                refreshSherpaDerived()
                clearStaleSetupErrorIfReady()
            }
        }
        if (BuildConfig.GITHUB_SELF_UPDATE_ENABLED) {
            viewModelScope.launch {
                container.updateChecker.available.collectLatest { info ->
                    mutableState.update { it.copy(availableUpdate = info) }
                }
            }
            viewModelScope.launch { container.updateChecker.check() }
        }
    }

    fun dismissUpdate() {
        container.updateChecker.dismiss()
    }

    fun openUpdateUrl(context: Context, info: UpdateInfo) {
        val candidate = info.apkDownloadUrl ?: info.releasePageUrl
        val target = candidate.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: info.releasePageUrl.takeIf { it.startsWith("https://", ignoreCase = true) }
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

    fun refreshPermissionState() {
        mutableState.update {
            it.copy(
                micPermissionGranted = hasMicPermission(),
                overlayPermissionGranted = hasOverlayPermission()
            )
        }
        clearStaleSetupErrorIfReady()
    }

    fun updateSource(code: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(sourceLanguageCode = code) } }
    }

    fun updateTarget(code: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(targetLanguageCode = code) } }
    }

    fun swapLanguages() {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val newSource = current.targetLanguageCode
                val newTarget = current.sourceLanguageCode
                // Under on-device Sherpa, prevent swapping an unsupported target language
                // (e.g. Spanish) into the source slot where no Sherpa model exists.
                if (current.sttBackend == SttBackend.LOCAL_SHERPA &&
                    SherpaModelCatalog.defaultFor(newSource) == null
                ) {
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

    fun updateTextSize(size: Float) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(textSizeSp = size) } }
    }

    fun updateOpacity(opacity: Float) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayOpacity = opacity) } }
    }

    fun updateShowOriginal(show: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(showOriginal = show) } }
    }

    fun updateSaveHistory(save: Boolean) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(saveHistory = save) } }
    }

    fun applyProfile(profile: CaptionProfile) {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val validSource = if (
                    current.sttBackend == SttBackend.LOCAL_SHERPA &&
                    SherpaModelCatalog.defaultFor(profile.sourceLanguage) == null
                ) {
                    current.sourceLanguageCode
                } else {
                    profile.sourceLanguage
                }
                current.copy(
                    sourceLanguageCode = validSource,
                    targetLanguageCode = profile.targetLanguage,
                    textSizeSp = profile.textSizeSp,
                    showOriginal = profile.showOriginal
                )
            }
        }
    }

    fun updateOverlayTheme(themeId: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayThemeId = themeId) } }
    }

    fun updateOverlayFont(fontId: String) {
        viewModelScope.launch { container.settingsRepository.update { it.copy(overlayFontId = fontId) } }
    }

    fun updateBaseUrl(url: String) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(serverBaseUrl = url) }
        }
    }

    fun refreshLibreCatalog() {
        container.languageCatalogStore.refresh()
    }

    fun updateAudioSource(source: AudioSource) {
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val adjustedBackend = if (source == AudioSource.SYSTEM && current.sttBackend == SttBackend.ANDROID_BUILT_IN) {
                    SttBackend.LOCAL_SHERPA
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

    private fun refreshSherpaDerived() {
        val source = mutableState.value.settings.sourceLanguageCode
        mutableState.update {
            it.copy(
                sherpaActiveModel = container.sherpaModelStore.installedModelFor(source),
                sherpaNeededModel = SherpaModelCatalog.defaultFor(source)
            )
        }
    }

    /**
     * Clears only stale permission/model setup errors once the user fixes those prerequisites,
     * leaving genuine runtime errors (like denied screen capture or server failures) intact.
     */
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
        val modelOk = ui.settings.sttBackend != SttBackend.LOCAL_SHERPA ||
            container.sherpaModelStore.installedModelFor(ui.settings.sourceLanguageCode) != null
        if (permissionsOk && modelOk) {
            container.runtimeStore.update {
                it.copy(lastError = null, status = RecognitionStatus.IDLE)
            }
        }
    }

    fun updateSttBackend(backend: SttBackend) {
        val specs = mutableState.value.deviceSpecs
        if (specs?.tier == CompatibilityTier.UNSUPPORTED && !mutableState.value.settings.compatibilityOverride && backend == SttBackend.LOCAL_SHERPA) {
            mutableState.update { it.copy(showUnsupportedModal = true) }
            return
        }
        viewModelScope.launch {
            container.settingsRepository.update { current ->
                val adjustedSource = if (
                    backend == SttBackend.LOCAL_SHERPA &&
                    SherpaModelCatalog.defaultFor(current.sourceLanguageCode) == null
                ) {
                    "en"
                } else {
                    current.sourceLanguageCode
                }
                current.copy(sttBackend = backend, sourceLanguageCode = adjustedSource)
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
                        sttBackend = SttBackend.LOCAL_SHERPA,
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
    }
}
