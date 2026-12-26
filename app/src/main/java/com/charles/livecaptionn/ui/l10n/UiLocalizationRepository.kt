package com.charles.livecaptionn.ui.l10n

import android.content.Context
import android.util.Log
import com.charles.livecaptionn.data.SettingsRepository
import com.charles.livecaptionn.translation.MlKitTranslationRepository
import com.charles.livecaptionn.translation.TranslationRepository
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
import java.util.concurrent.atomic.AtomicInteger

/**
 * Localizes the whole app UI via Google ML Kit with a server fallback.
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
        val languageCode: String = "en",
        val strings: UiStrings = UiStrings.EMPTY,
        val modelBusy: Boolean = false,
        val stage: UiLocalizationStage = UiLocalizationStage.DOWNLOADING,
        val translatedCount: Int = 0,
        val translatedTotal: Int = 0,
        val fromCache: Boolean = false,
        val error: String? = null
    ) {
        val isEnglish: Boolean get() = languageCode.equals("en", true)
    }

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    /** Bumped on every select so a stale slow translation can't overwrite a newer one. */
    private val generation = AtomicInteger(0)
    @Volatile private var activeSelectJob: Job? = null

    suspend fun restore() {
        val saved = settingsRepository.settingsFlow.first().uiLanguageCode.ifBlank { "en" }
        if (saved.equals("en", true)) {
            _state.value = State(languageCode = "en")
            return
        }
        val cached = cache.read(saved)
        if (cached != null && cached.isNotEmpty() && UiTranslationCache.isCurrent(cached)) {
            _state.value = State(
                languageCode = saved,
                strings = UiStrings(cached),
                fromCache = true
            )
        } else {
            select(saved)
        }
    }

    /** Switches (and persists) the interface language, cancelling any in-flight translation. */
    fun select(languageCode: String) {
        val lang = languageCode.ifBlank { "en" }
        activeSelectJob?.cancel()
        activeSelectJob = scope.launch {
            settingsRepository.update { it.copy(uiLanguageCode = lang) }
            selectInternal(lang)
        }
    }

    /** Synchronous lookup for non-Compose consumers (overlay, notifications). */
    fun latestStrings(): UiStrings = _state.value.strings

    private suspend fun selectInternal(languageCode: String) {
        val lang = languageCode.ifBlank { "en" }
        val gen = generation.incrementAndGet()
        if (lang.equals("en", true)) {
            _state.value = State(languageCode = "en")
            return
        }
        val cached = cache.read(lang)
        if (cached != null && cached.isNotEmpty()) {
            _state.value = State(
                languageCode = lang,
                strings = UiStrings(cached),
                fromCache = true,
                error = null
            )
            if (UiTranslationCache.isCurrent(cached)) return
            Log.i(TAG, "UI cache for $lang predates this build's catalog; refreshing")
        }
        _state.value = State(
            languageCode = lang,
            strings = _state.value.strings.takeIf { _state.value.languageCode == lang } ?: UiStrings.EMPTY,
            modelBusy = true,
            stage = UiLocalizationStage.DOWNLOADING,
            error = null
        )
        try {
            val translated = withTimeout(DOWNLOAD_TIMEOUT_MS) { translateWithPrimary(lang, gen) }
            if (translated.isEmpty()) {
                throw IllegalStateException("Primary translator produced no localized strings")
            }
            cache.write(lang, translated)
            if (generation.get() == gen) {
                _state.value = State(
                    languageCode = lang,
                    strings = UiStrings(translated),
                    modelBusy = false
                )
            }
            Log.i(TAG, "UI translated to $lang via ML Kit (${translated.size} strings)")
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            handlePrimaryFailure(lang, gen, "timed out", ce)
        } catch (t: Throwable) {
            handlePrimaryFailure(lang, gen, t.message.orEmpty(), t)
        }
    }

    private suspend fun handlePrimaryFailure(lang: String, gen: Int, cause: String, error: Throwable) {
        Log.w(TAG, "ML Kit UI translation failed for $lang: $cause; falling back to server", error)
        if (generation.get() != gen) return
        val fallback = fallbackTranslator
        if (fallback == null) {
            _state.value = _state.value.copy(modelBusy = false, error = "Translation failed: $cause")
            return
        }
        _state.value = _state.value.copy(
            modelBusy = true,
            stage = UiLocalizationStage.TRANSLATING,
            translatedCount = 0,
            translatedTotal = UiStringCatalog.ALL.distinct().filter { it.isNotBlank() }.size,
            error = null
        )
        try {
            val translated = withTimeout(DOWNLOAD_TIMEOUT_MS) { translateWithServer(fallback, lang, gen) }
            if (translated.isEmpty()) {
                throw IllegalStateException("Fallback translation server unreachable")
            }
            cache.write(lang, translated)
            if (generation.get() == gen) {
                _state.value = State(
                    languageCode = lang,
                    strings = UiStrings(translated),
                    modelBusy = false
                )
            }
            Log.i(TAG, "UI translated to $lang via server fallback (${translated.size} strings)")
        } catch (ce: CancellationException) {
            if (ce !is TimeoutCancellationException) throw ce
            if (generation.get() == gen) {
                _state.value = _state.value.copy(modelBusy = false, error = "Translation failed: timed out")
            }
        } catch (t2: Throwable) {
            val cause2 = t2.message.orEmpty().ifBlank { t2::class.java.simpleName }
            Log.w(TAG, "Server UI translation failed for $lang: $cause2", t2)
            if (generation.get() == gen) {
                _state.value = _state.value.copy(modelBusy = false, error = "Translation failed: $cause2")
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
        private const val TAG = "UiLocalization"
        private const val DOWNLOAD_TIMEOUT_MS = 6 * 60_000L
        private const val DOWNLOAD_PROBE_MS = 60_000L
        private const val MAX_CONSECUTIVE_SERVER_FAILURES = 3
    }
}