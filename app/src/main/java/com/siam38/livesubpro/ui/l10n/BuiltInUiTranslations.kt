package com.siam38.livesubpro.ui.l10n

import com.siam38.livesubpro.settings.Language
import com.siam38.livesubpro.translation.MlKitLanguages

/**
 * Instant, zero-download native UI translation packs bundled directly in the app.
 *
 * Includes 12 major languages (English canonical + 11 full native packs covering 100%
 * of [UiStringCatalog.ALL]). Switching between any of these languages is synchronous
 * and works completely offline without downloading ML Kit translation models.
 *
 * Any other language in [MlKitLanguages.LIST] remains supported via on-device ML Kit
 * translation with persistent disk caching.
 */
object BuiltInUiTranslations {

    val SUPPORTED_CODES: Set<String> = setOf(
        "en", "bn", "zh", "ja", "ko", "es", "fr", "hi", "ar", "vi", "id", "ru"
    )

    val NATIVE_NAMES: Map<String, String> = linkedMapOf(
        "en" to "English",
        "bn" to "বাংলা (Bengali)",
        "zh" to "中文 (Chinese)",
        "ja" to "日本語 (Japanese)",
        "ko" to "한국어 (Korean)",
        "es" to "Español (Spanish)",
        "fr" to "Français (French)",
        "hi" to "हिन्दी (Hindi)",
        "ar" to "العربية (Arabic)",
        "vi" to "Tiếng Việt (Vietnamese)",
        "id" to "Bahasa Indonesia",
        "ru" to "Русский (Russian)"
    )

    fun isBuiltIn(code: String): Boolean = code.lowercase() in SUPPORTED_CODES

    /**
     * Returns the full native translation map for [code], or `null` if [code] is
     * English (uses canonical keys directly) or not bundled as a built-in pack.
     */
    fun forLanguage(code: String): Map<String, String>? = when (code.lowercase()) {
        "bn" -> PACK_BN
        "zh" -> PACK_ZH
        "ja" -> PACK_JA
        "ko" -> PACK_KO
        "es" -> PACK_ES
        "fr" -> PACK_FR
        "hi" -> PACK_HI
        "ar" -> PACK_AR
        "vi" -> PACK_VI
        "id" -> PACK_ID
        "ru" -> PACK_RU
        else -> null
    }

    /** Human-readable language label, preferring native name for bundled languages. */
    fun displayNameFor(code: String): String {
        val norm = code.lowercase()
        NATIVE_NAMES[norm]?.let { return it }
        return MlKitLanguages.LIST.firstOrNull { it.code.equals(norm, ignoreCase = true) }?.name
            ?: code.uppercase()
    }

    /**
     * Builds the ordered interface language list for pickers:
     * 1. "System default" pinned first (resolved to current device language)
     * 2. Instant built-in languages (English first, then remaining 11 native packs)
     * 3. All remaining ML Kit languages sorted alphabetically
     */
    fun buildPickerLanguages(
        strings: UiStrings,
        resolvedDeviceCode: String
    ): List<Language> {
        val deviceName = displayNameFor(resolvedDeviceCode)
        val systemEntry = Language(
            code = UiLocalizationRepository.SYSTEM_LANGUAGE_CODE,
            name = "${strings["System default"]} · $deviceName"
        )
        val builtInEntries = NATIVE_NAMES.entries.map { (code, name) ->
            Language(code = code, name = name)
        }
        val otherEntries = MlKitLanguages.LIST
            .filter { it.code.lowercase() !in SUPPORTED_CODES }
            .sortedBy { it.name.lowercase() }
        return buildList(1 + builtInEntries.size + otherEntries.size) {
            add(systemEntry)
            addAll(builtInEntries)
            addAll(otherEntries)
        }
    }
}
