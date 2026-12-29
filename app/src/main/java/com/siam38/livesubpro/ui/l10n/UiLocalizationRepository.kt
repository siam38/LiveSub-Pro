package com.siam38.livesubpro.ui.l10n

import android.content.Context
import android.util.Log
import com.siam38.livesubpro.data.SettingsRepository
import com.siam38.livesubpro.translation.MlKitLanguages
import com.siam38.livesubpro.translation.MlKitTranslationRepository
import com.siam38.livesubpro.translation.TranslationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

/**
 * Localizes the whole app UI with:
 * 1. Automatic device language detection ("system" default, live-refreshed on resume),
 * 2. 12 instant built-in native language packs (zero download, works fully offline),
 * 3. On-device ML Kit translation + persistent disk cache (+ optional server fallback)
 *    for all remaining ~47 languages.
 */
class UiLocalizationRepository(
    context: Context,
    private val settingsRepository: SettingsRepository,
    private val scope: CoroutineScope,
    private val translator: TranslationRepository = MlKitTranslationRepository(),
    private val fallbackTranslator: TranslationRepository? = null
) {
    private val cache = UiTranslationCache(context)

    /** Which phase of UI localization is running, shown to the user. */
    enum class UiLocalizationStage { DOWNLOADING, TRANSLATING }

    data class State(
        val languageCode: String = SYSTEM_LANGUAGE_CODE,
        val resolvedLanguageCode: String = "en",
        val strings: UiStrings = UiStrings.EMPTY,
        val isBuiltIn: Boolean = true,
        val modelBusy: Boolean = false,
        val stage: UiLocalizationStage = UiLocalizationStage.DOWNLOADING,
        val translatedCount: Int = 0,
        val translatedTotal: Int = 0,
        val fromCache: Boolean = false,
        val error: String? = null
    ) {
        val isSystemAuto: Boolean get() = languageCode.equals(SYSTEM_LANGUAGE_CODE, ignoreCase = true)
        val isEnglish: Boolean get() = resolvedLanguageCode.equals("en", ignoreCase = true)
        val isRtl: Boolean get() = resolvedLanguageCode.lowercase(Locale.ROOT) in RTL_LANGUAGES
    }

    private val _state = MutableStateFlow(initialAutoState())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Bumped on every select so a stale slow translation can't overwrite a newer one. */
    private val generation = AtomicInteger(0)
    @Volatile private var activeSelectJob: Job? = null

    private fun initialAutoState(): State {
        val resolved = resolveDeviceLanguageCode()
        val builtIn = BuiltInUiTranslations.forLanguage(resolved)
        return when {
            resolved == "en" -> State(
                languageCode = SYSTEM_LANGUAGE_CODE,
                resolvedLanguageCode = "en",
                strings = UiStrings.EMPTY,
                isBuiltIn = true
            )
            builtIn != null -> State(
                languageCode = SYSTEM_LANGUAGE_CODE,
                resolvedLanguageCode = resolved,
                strings = UiStrings(builtIn),
                isBuiltIn = true
            )
            else -> State(
                languageCode = SYSTEM_LANGUAGE_CODE,
                resolvedLanguageCode = resolved,
                strings = UiStrings.EMPTY,
                isBuiltIn = false
            )
        }
    }

    suspend fun restore() {
        val saved = settingsRepository.settingsFlow.first().uiLanguageCode
            .ifBlank { SYSTEM_LANGUAGE_CODE }
        applyLanguage(saved, persist = false)
    }

    /**
     * Re-checks the Android system locale on Activity resume when in "system" auto-detect mode.
     * If the user changed their device language in Android Settings, the app updates immediately.
     */
    fun refreshSystemLanguageIfNeeded() {
        val current = _state.value
        if (!current.isSystemAuto) return
        val deviceCode = resolveDeviceLanguageCode()
        if (deviceCode.equals(current.resolvedLanguageCode, ignoreCase = true) &&
            (current.isBuiltIn || current.strings.isLocalized || current.modelBusy)
        ) {
            return
        }
        activeSelectJob?.cancel()
        activeSelectJob = scope.launch {
            selectInternal(SYSTEM_LANGUAGE_CODE)
        }
    }

    /** Switches (and persists) the interface language, cancelling any in-flight translation. */
    fun select(languageCode: String) {
        val lang = languageCode.ifBlank { SYSTEM_LANGUAGE_CODE }
        activeSelectJob?.cancel()
        activeSelectJob = scope.launch {
            applyLanguage(lang, persist = true)
        }
    }

    /** Synchronous lookup for non-Compose consumers (overlay, notifications). */
    fun latestStrings(): UiStrings = _state.value.strings

    private suspend fun applyLanguage(languageCode: String, persist: Boolean) {
        val pref = languageCode.ifBlank { SYSTEM_LANGUAGE_CODE }
        if (persist) {
            settingsRepository.update { it.copy(uiLanguageCode = pref) }
        }
        selectInternal(pref)
    }

    private suspend fun selectInternal(preferenceCode: String) {
        val pref = preferenceCode.ifBlank { SYSTEM_LANGUAGE_CODE }
        val isAuto = pref.equals(SYSTEM_LANGUAGE_CODE, ignoreCase = true)
        val target = resolveEffectiveCode(pref)
        val gen = generation.incrementAndGet()

        // 1. Canonical English — instant, zero overhead.
        if (target.equals("en", ignoreCase = true)) {
            _state.value = State(
                languageCode = pref,
                resolvedLanguageCode = "en",
                strings = UiStrings.EMPTY,
                isBuiltIn = true
            )
            return
        }

        // 2. Built-in native language packs (11 non-English languages) — instant & offline.
        val builtIn = BuiltInUiTranslations.forLanguage(target)
        if (builtIn != null) {
            _state.value = State(
                languageCode = pref,
                resolvedLanguageCode = target,
                strings = UiStrings(builtIn),
                isBuiltIn = true
            )
            return
        }

        // 3. Persistent disk cache for ML Kit translated languages.
        val cached = cache.read(target)
        if (cached != null && cached.isNotEmpty()) {
            _state.value = State(
                languageCode = pref,
                resolvedLanguageCode = target,
                strings = UiStrings(cached),
                isBuiltIn = false,
                fromCache = true,
                error = null
            )
            if (UiTranslationCache.isCurrent(cached)) return
            Log.i(TAG, "UI cache for $target predates this build's catalog; refreshing")
        }

        // 4. On-device ML Kit translation (+ optional server fallback).
        // In system auto-detect mode, keep any failure silent so an offline first launch
        // on a non-bundled device locale gracefully stays in English without an error banner.
        _state.value = State(
            languageCode = pref,
            resolvedLanguageCode = target,
            strings = _state.value.strings.takeIf { _state.value.resolvedLanguageCode == target } ?: UiStrings.EMPTY,
            isBuiltIn = false,
            modelBusy = !isAuto,
            stage = UiLocalizationStage.DOWNLOADING,
            error = null
        )
        try {
            val translated = withTimeout(DOWNLOAD_TIMEOUT_MS) { translateWithPrimary(target, gen) }
            if (translated.isEmpty()) {
                throw IllegalStateException("Primary translator produced no localized strings")
            }
            cache.write(target, translated)
            if (generation.get() == gen) {
                _state.value = State(
                    languageCode = pref,
                    resolvedLanguageCode = target,
                    strings = UiStrings(translated),
                    isBuiltIn = false,
                    modelBusy = false
                )
            }
            Log.i(TAG, "UI translated to $target via ML Kit (${translated.size} strings)")
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            handlePrimaryFailure(pref, target, gen, isAuto, "timed out", ce)
        } catch (t: Throwable) {
            handlePrimaryFailure(pref, target, gen, isAuto, t.message.orEmpty(), t)
        }
    }

    private suspend fun handlePrimaryFailure(
        pref: String,
        target: String,
        gen: Int,
        silentFailure: Boolean,
        cause: String,
        error: Throwable
    ) {
        Log.w(TAG, "ML Kit UI translation failed for $target: $cause; falling back to server", error)
        if (generation.get() != gen) return
        val fallback = fallbackTranslator
        if (fallback == null) {
            _state.value = _state.value.copy(
                modelBusy = false,
                error = if (silentFailure) null else "Translation failed: $cause"
            )
            return
        }
        if (!silentFailure) {
            _state.value = _state.value.copy(
                modelBusy = true,
                stage = UiLocalizationStage.TRANSLATING,
                translatedCount = 0,
                translatedTotal = UiStringCatalog.ALL.distinct().filter { it.isNotBlank() }.size,
                error = null
            )
        }
        try {
            val translated = withTimeout(DOWNLOAD_TIMEOUT_MS) { translateWithServer(fallback, target, gen) }
            if (translated.isEmpty()) {
                throw IllegalStateException("Fallback translation server unreachable")
            }
            cache.write(target, translated)
            if (generation.get() == gen) {
                _state.value = State(
                    languageCode = pref,
                    resolvedLanguageCode = target,
                    strings = UiStrings(translated),
                    isBuiltIn = false,
                    modelBusy = false
                )
            }
            Log.i(TAG, "UI translated to $target via server fallback (${translated.size} strings)")
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            if (generation.get() == gen) {
                _state.value = _state.value.copy(
                    modelBusy = false,
                    error = if (silentFailure) null else "Translation failed: timed out"
                )
            }
        } catch (t2: Throwable) {
            val cause2 = t2.message.orEmpty().ifBlank { t2::class.java.simpleName }
            Log.w(TAG, "Server UI translation failed for $target: $cause2", t2)
            if (generation.get() == gen) {
                _state.value = _state.value.copy(
                    modelBusy = false,
                    error = if (silentFailure) null else "Translation failed: $cause2"
                )
            }
        }
    }

    private suspend fun translateWithPrimary(targetCode: String, gen: Int): Map<String, String> {
        val catalog = UiStringCatalog.ALL.distinct().filter { it.isNotBlank() }
        Log.i(TAG, "Downloading en -> $targetCode translation model…")
        if (generation.get() == gen) {
            _state.value = _state.value.copy(stage = UiLocalizationStage.DOWNLOADING)
        }
        val mlKit = translator as? MlKitTranslationRepository
        if (mlKit != null) {
            withTimeout(DOWNLOAD_PROBE_MS) { mlKit.requireModel("en", targetCode) }
        } else {
            translator.prewarm("en", targetCode)
        }
        Log.i(TAG, "Model ready; translating ${catalog.size} strings to $targetCode")
        if (generation.get() == gen) {
            _state.value = _state.value.copy(stage = UiLocalizationStage.TRANSLATING, translatedCount = 0)
        }
        return translateCatalog(catalog, targetCode, translator, gen, failFastAfterBlank = false)
    }

    private suspend fun translateWithServer(
        engine: TranslationRepository,
        targetCode: String,
        gen: Int
    ): Map<String, String> {
        val catalog = UiStringCatalog.ALL.distinct().filter { it.isNotBlank() }
        Log.i(TAG, "Translating ${catalog.size} strings to $targetCode via server")
        if (generation.get() == gen) {
            _state.value = _state.value.copy(
                stage = UiLocalizationStage.TRANSLATING,
                translatedCount = 0,
                translatedTotal = catalog.size
            )
        }
        return translateCatalog(catalog, targetCode, engine, gen, failFastAfterBlank = true)
    }

    private suspend fun translateCatalog(
        catalog: List<String>,
        targetCode: String,
        engine: TranslationRepository,
        gen: Int,
        failFastAfterBlank: Boolean
    ): Map<String, String> {
        val result = HashMap<String, String>()
        var consecutiveBlank = 0
        catalog.forEachIndexed { index, english ->
            if (generation.get() != gen) throw CancellationException("Superseded by newer UI language")
            val raw = translateRaw(english, targetCode, engine)
            if (raw.isEmpty()) {
                consecutiveBlank++
                if (failFastAfterBlank && consecutiveBlank >= MAX_CONSECUTIVE_SERVER_FAILURES) {
                    throw IllegalStateException("Translation server did not respond")
                }
            } else {
                consecutiveBlank = 0
                val validated = validateTemplate(english.trim(), raw)
                if (validated.isNotBlank() && validated != english) {
                    result[english] = validated
                }
            }
            if (((index + 1) % 5 == 0 || index + 1 == catalog.size) && generation.get() == gen) {
                _state.value = _state.value.copy(
                    translatedCount = index + 1,
                    translatedTotal = catalog.size
                )
            }
        }
        return result
    }

    private suspend fun translateRaw(
        english: String,
        targetCode: String,
        engine: TranslationRepository
    ): String {
        val original = english.trim()
        if (!UiStringCatalog.isSegmentTranslatable(original)) return original
        return engine.translate(original, "en", targetCode, autoDetect = false).trim()
    }

    private fun validateTemplate(original: String, translated: String): String {
        if (translated.isEmpty()) return original
        if (UiStringCatalog.placeholderCount(translated) != UiStringCatalog.placeholderCount(original)) {
            return original
        }
        return translated
    }

    companion object {
        const val SYSTEM_LANGUAGE_CODE = "system"
        val RTL_LANGUAGES: Set<String> = setOf("ar", "he", "fa", "ur")

        private const val TAG = "UiLocalization"
        private const val DOWNLOAD_TIMEOUT_MS = 6 * 60_000L
        private const val DOWNLOAD_PROBE_MS = 60_000L
        private const val MAX_CONSECUTIVE_SERVER_FAILURES = 3

        private val ML_KIT_LANGUAGE_CODES: Set<String> =
            MlKitLanguages.LIST.map { it.code.lowercase(Locale.ROOT) }.toSet()

        /**
         * Normalizes BCP-47 tags and legacy JVM ISO-639 codes to canonical app language codes.
         */
        fun normalizeLanguageCode(raw: String): String {
            val cleaned = raw.trim().lowercase(Locale.ROOT).replace('_', '-')
            if (cleaned.isEmpty()) return ""
            val primary = cleaned.substringBefore('-')
            return when (primary) {
                "in" -> "id"
                "iw" -> "he"
                "ji" -> "yi"
                "yue" -> "zh"
                "fil" -> "tl"
                "nb", "nn" -> "no"
                else -> primary
            }
        }

        /**
         * Detects the device's OS locale and maps it to a supported built-in or ML Kit language code.
         * Unsupported locales safely fall back to English ("en").
         */
        fun resolveDeviceLanguageCode(locale: Locale = Locale.getDefault()): String {
            val raw = locale.language.ifBlank { locale.toLanguageTag() }
            val norm = normalizeLanguageCode(raw)
            return if (norm in BuiltInUiTranslations.SUPPORTED_CODES || norm in ML_KIT_LANGUAGE_CODES) {
                norm
            } else {
                "en"
            }
        }

        /** Resolves either "system" or an explicit language code to a concrete language code. */
        fun resolveEffectiveCode(
            preferenceCode: String,
            deviceLocale: Locale = Locale.getDefault()
        ): String {
            val pref = preferenceCode.ifBlank { SYSTEM_LANGUAGE_CODE }
            return if (pref.equals(SYSTEM_LANGUAGE_CODE, ignoreCase = true)) {
                resolveDeviceLanguageCode(deviceLocale)
            } else {
                normalizeLanguageCode(pref).ifBlank { "en" }
            }
        }
    }
}