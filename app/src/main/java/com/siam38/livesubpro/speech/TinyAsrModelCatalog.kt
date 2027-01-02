package com.siam38.livesubpro.speech

import java.util.Locale

enum class TinyAsrRegion(val label: String) {
    POPULAR("Popular"),
    EAST_SE_ASIA("East & SE Asia"),
    SOUTH_ASIA("South Asia"),
    EUROPE("Europe"),
    MIDDLE_EAST_AFRICA("Middle East & Africa"),
    CENTRAL_ASIA("Central Asia")
}

data class TinyAsrPack(
    val id: String,
    val displayName: String,
    /** Exact language/dialect codes accepted by this `.tzf` model. */
    val languages: List<String>,
    /** Base ISO codes matched against LiveSub Pro language pickers (lowercase). */
    val baseCodes: Set<String>,
    /** File name inside `TelegramMessenger/TinyASR/resolve/main/models/`. */
    val fileName: String,
    /** Verified compressed `.tzf.gz` download size in bytes from Hugging Face. */
    val downloadSizeBytes: Long,
    /** Minimum TinyASR runtime version required (v10 or v11). */
    val minVersion: Int = 10,
    val region: TinyAsrRegion = TinyAsrRegion.POPULAR,
    val recommended: Boolean = false,
    val supportsEmbeddedPunctuation: Boolean = false,
    val description: String = ""
) {
    val downloadUrl: String
        get() = "${TinyAsrModelCatalog.HF_BASE_URL}/$fileName"

    val downloadSizeMb: Int
        get() = ((downloadSizeBytes + 500_000L) / 1_000_000L).toInt().coerceAtLeast(1)

    /** Unpacked INT4 `.tzf` files expand ~1.45x-1.65x over gzip; used for disk-space safety checks. */
    val estimatedUnpackedBytes: Long
        get() = (downloadSizeBytes * 17L) / 10L
}

/**
 * Verified TinyASR v11 model catalog matching official `TelegramMessenger/TinyASR/models.json`.
 *
 * Covers 39 regional quantized INT4 packs (~29–39 MB gzipped each) spanning 75+ languages &
 * dialect variants, plus the shared 1.9 MB `silero_vad.onnx.gz` voice activity detector.
 */
object TinyAsrModelCatalog {

    const val RUNTIME_VERSION = 11
    const val HF_BASE_URL = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models"

    const val SILERO_VAD_FILE = "silero_vad.onnx.gz"
    const val SILERO_VAD_LOCAL_NAME = "silero_vad.onnx"
    const val SILERO_VAD_DOWNLOAD_BYTES = 1_936_861L
    const val SILERO_VAD_URL = "$HF_BASE_URL/$SILERO_VAD_FILE"

    // --- Core & Popular Packs ---

    val EN_V11 = TinyAsrPack(
        id = "en",
        displayName = "English (Dedicated HD · US/UK/CA/AU)",
        languages = listOf("en-US", "en-CA", "en-GB", "en-AU"),
        baseCodes = setOf("en"),
        fileName = "en.tzf.gz",
        downloadSizeBytes = 35_370_459L,
        minVersion = 11,
        region = TinyAsrRegion.POPULAR,
        recommended = true,
        supportsEmbeddedPunctuation = true,
        description = "TinyASR v11 flagship English pack with embedded neural punctuation and US/UK/CA/AU dialect tuning."
    )

    val ZH = TinyAsrPack(
        id = "zh",
        displayName = "Chinese (Mandarin · Simplified & Traditional)",
        languages = listOf("zh-Hans", "zh-Hant"),
        baseCodes = setOf("zh"),
        fileName = "zh.tzf.gz",
        downloadSizeBytes = 37_248_428L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        recommended = true,
        description = "Dedicated Mandarin Chinese pack with per-character timing and native CJK punctuation."
    )

    val JA = TinyAsrPack(
        id = "ja",
        displayName = "Japanese",
        languages = listOf("ja", "ja-Hira", "ja-Kana"),
        baseCodes = setOf("ja"),
        fileName = "ja.tzf.gz",
        downloadSizeBytes = 38_764_152L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        recommended = true,
        description = "Dedicated Japanese streaming model ideal for anime, broadcasts, and live talks."
    )

    val KO = TinyAsrPack(
        id = "ko",
        displayName = "Korean",
        languages = listOf("ko"),
        baseCodes = setOf("ko"),
        fileName = "ko.tzf.gz",
        downloadSizeBytes = 37_771_646L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        recommended = true,
        description = "High-accuracy Korean pack (~5.1% WER) tuned for dramas, podcasts, and speech."
    )

    val BN = TinyAsrPack(
        id = "bn",
        displayName = "Bengali (বাংলা)",
        languages = listOf("bn"),
        baseCodes = setOf("bn"),
        fileName = "bn.tzf.gz",
        downloadSizeBytes = 35_834_382L,
        region = TinyAsrRegion.SOUTH_ASIA,
        recommended = true,
        description = "Dedicated Bengali neural pack with strong accuracy and natural punctuation."
    )

    val HI_MR_UR = TinyAsrPack(
        id = "hi-mr-ur",
        displayName = "Hindi · Marathi · Urdu",
        languages = listOf("hi", "hi-Deva", "mr", "mr-Deva", "ur"),
        baseCodes = setOf("hi", "mr", "ur"),
        fileName = "hi-mr-ur.tzf.gz",
        downloadSizeBytes = 31_845_582L,
        region = TinyAsrRegion.SOUTH_ASIA,
        recommended = true,
        description = "South Asian trio covering Hindi, Marathi (Devanagari), and Urdu in one compact pack."
    )

    val AR = TinyAsrPack(
        id = "ar",
        displayName = "Arabic (MSA + 11 Regional Dialects)",
        languages = listOf(
            "ar", "ar-EG", "ar-Levantine", "ar-Gulf", "ar-IQ",
            "ar-MA", "ar-DZ", "ar-TN", "ar-LY", "ar-SD", "ar-YE", "ar-MR"
        ),
        baseCodes = setOf("ar"),
        fileName = "ar.tzf.gz",
        downloadSizeBytes = 31_288_180L,
        region = TinyAsrRegion.MIDDLE_EAST_AFRICA,
        recommended = true,
        description = "Covers Modern Standard Arabic plus Egyptian, Levantine, Gulf, Maghrebi, and Iraqi dialects."
    )

    val ES_IT_PT = TinyAsrPack(
        id = "en-es-it-pt",
        displayName = "Spanish · Italian · Portuguese",
        languages = listOf("es", "it", "pt"),
        baseCodes = setOf("es", "it", "pt"),
        fileName = "en-es-it-pt.tzf.gz",
        downloadSizeBytes = 32_201_841L,
        region = TinyAsrRegion.EUROPE,
        recommended = true,
        description = "Romance language bundle covering Spanish, Italian, and Portuguese in 32 MB."
    )

    val FR_DE = TinyAsrPack(
        id = "fr-de",
        displayName = "French · German",
        languages = listOf("fr", "de"),
        baseCodes = setOf("fr", "de"),
        fileName = "fr-de.tzf.gz",
        downloadSizeBytes = 32_274_593L,
        region = TinyAsrRegion.EUROPE,
        recommended = true,
        description = "Western European bundle for French and German with strict script separation."
    )

    val EN_RU_UK = TinyAsrPack(
        id = "en-ru-uk",
        displayName = "Russian · Ukrainian · English",
        languages = listOf("en", "ru", "uk"),
        baseCodes = setOf("en", "ru", "uk"),
        fileName = "en-ru-uk.tzf.gz",
        downloadSizeBytes = 33_400_935L,
        region = TinyAsrRegion.EUROPE,
        recommended = true,
        description = "Compact Slavic + English pack covering Russian, Ukrainian, and English."
    )

    val YUE = TinyAsrPack(
        id = "yue",
        displayName = "Cantonese (粵語)",
        languages = listOf("yue"),
        baseCodes = setOf("yue"),
        fileName = "yue.tzf.gz",
        downloadSizeBytes = 39_728_127L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        description = "Dedicated Cantonese streaming model for Hong Kong media and conversation."
    )

    val ID_MS = TinyAsrPack(
        id = "id-ms",
        displayName = "Indonesian · Malay",
        languages = listOf("id", "ms"),
        baseCodes = setOf("id", "ms"),
        fileName = "id-ms.tzf.gz",
        downloadSizeBytes = 31_307_736L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        description = "Southeast Asian bundle covering Bahasa Indonesia and Bahasa Melayu."
    )

    val VI = TinyAsrPack(
        id = "vi",
        displayName = "Vietnamese",
        languages = listOf("vi"),
        baseCodes = setOf("vi"),
        fileName = "vi.tzf.gz",
        downloadSizeBytes = 36_794_068L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        description = "Dedicated Vietnamese model with full tonal diacritics."
    )

    val TH_LO = TinyAsrPack(
        id = "th-lo",
        displayName = "Thai · Lao",
        languages = listOf("th", "lo"),
        baseCodes = setOf("th", "lo"),
        fileName = "th-lo.tzf.gz",
        downloadSizeBytes = 36_804_870L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        description = "Dedicated Thai and Lao pack for videos and live dialogue."
    )

    val MY = TinyAsrPack(
        id = "my",
        displayName = "Burmese (Myanmar)",
        languages = listOf("my"),
        baseCodes = setOf("my"),
        fileName = "my.tzf.gz",
        downloadSizeBytes = 35_838_550L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        description = "Dedicated Myanmar / Burmese on-device ASR pack."
    )

    val KM = TinyAsrPack(
        id = "en-km",
        displayName = "Khmer (Cambodian)",
        languages = listOf("km"),
        baseCodes = setOf("km"),
        fileName = "en-km.tzf.gz",
        downloadSizeBytes = 30_127_841L,
        region = TinyAsrRegion.EAST_SE_ASIA,
        description = "Dedicated Khmer pack with native orthographic syllable segmentation."
    )

    val GU_PA_SI_OR_AS = TinyAsrPack(
        id = "gu-bn-pa-si-or-as",
        displayName = "Gujarati · Punjabi · Sinhala · Odia · Assamese",
        languages = listOf("gu", "pa", "si", "or", "as"),
        baseCodes = setOf("gu", "pa", "si", "or", "as"),
        fileName = "gu-bn-pa-si-or-as.tzf.gz",
        downloadSizeBytes = 38_290_793L,
        region = TinyAsrRegion.SOUTH_ASIA,
        description = "Regional South Asian pack covering 5 Indic languages in one download."
    )

    val TA_TE_KN_ML = TinyAsrPack(
        id = "ta-te-kn-ml",
        displayName = "Tamil · Telugu · Kannada · Malayalam",
        languages = listOf("ta", "te", "kn", "ml"),
        baseCodes = setOf("ta", "te", "kn", "ml"),
        fileName = "ta-te-kn-ml.tzf.gz",
        downloadSizeBytes = 38_749_394L,
        region = TinyAsrRegion.SOUTH_ASIA,
        description = "Dravidian language quartet for South Indian cinema, news, and speech."
    )

    val PL_CS_SK = TinyAsrPack(
        id = "pl-cs-sk",
        displayName = "Polish · Czech · Slovak",
        languages = listOf("pl", "cs", "sk"),
        baseCodes = setOf("pl", "cs", "sk"),
        fileName = "pl-cs-sk.tzf.gz",
        downloadSizeBytes = 31_813_763L,
        region = TinyAsrRegion.EUROPE,
        description = "West Slavic bundle covering Polish, Czech, and Slovak."
    )

    val NL_SV_NO_DA_IS_AF = TinyAsrPack(
        id = "nl-sv-no-da-is-af",
        displayName = "Dutch · Swedish · Norwegian · Danish · Icelandic · Afrikaans",
        languages = listOf("nl", "sv", "no-Bokmål", "no-Nynorsk", "da", "is", "af"),
        baseCodes = setOf("nl", "sv", "no", "nb", "nn", "da", "is", "af"),
        fileName = "nl-sv-no-da-is-af.tzf.gz",
        downloadSizeBytes = 38_278_216L,
        region = TinyAsrRegion.EUROPE,
        description = "Nordic & Germanic bundle covering 6 languages (including Bokmål & Nynorsk)."
    )

    val RO_SQ = TinyAsrPack(
        id = "ro-sq",
        displayName = "Romanian · Albanian",
        languages = listOf("ro", "sq"),
        baseCodes = setOf("ro", "sq"),
        fileName = "ro-sq.tzf.gz",
        downloadSizeBytes = 36_809_390L,
        region = TinyAsrRegion.EUROPE,
        description = "Southeastern European bundle covering Romanian and Albanian."
    )

    val HU_FI_ET = TinyAsrPack(
        id = "hu-fi-et",
        displayName = "Hungarian · Finnish · Estonian",
        languages = listOf("hu", "fi", "et"),
        baseCodes = setOf("hu", "fi", "et"),
        fileName = "hu-fi-et.tzf.gz",
        downloadSizeBytes = 37_774_766L,
        region = TinyAsrRegion.EUROPE,
        description = "Uralic language bundle covering Hungarian, Finnish, and Estonian."
    )

    val EL = TinyAsrPack(
        id = "el",
        displayName = "Greek",
        languages = listOf("el"),
        baseCodes = setOf("el"),
        fileName = "el.tzf.gz",
        downloadSizeBytes = 35_845_004L,
        region = TinyAsrRegion.EUROPE,
        description = "Dedicated Modern Greek on-device streaming pack."
    )

    val BG_SR_HR_BS_SL_MK = TinyAsrPack(
        id = "bg-sr-hr-bs-sl-mk",
        displayName = "Bulgarian · Serbian · Croatian · Bosnian · Slovenian · Macedonian",
        languages = listOf("bg", "sr", "sr-Latn", "hr", "bs", "sl", "mk"),
        baseCodes = setOf("bg", "sr", "hr", "bs", "sl", "mk"),
        fileName = "bg-sr-hr-bs-sl-mk.tzf.gz",
        downloadSizeBytes = 36_792_910L,
        region = TinyAsrRegion.EUROPE,
        description = "South Slavic bundle supporting both Cyrillic and Latin Serbian scripts."
    )

    val BE = TinyAsrPack(
        id = "be",
        displayName = "Belarusian",
        languages = listOf("be"),
        baseCodes = setOf("be"),
        fileName = "be.tzf.gz",
        downloadSizeBytes = 36_771_925L,
        region = TinyAsrRegion.EUROPE,
        description = "Dedicated Belarusian streaming ASR pack."
    )

    val LT_LV = TinyAsrPack(
        id = "lt-lv",
        displayName = "Lithuanian · Latvian",
        languages = listOf("lt", "lv"),
        baseCodes = setOf("lt", "lv"),
        fileName = "lt-lv.tzf.gz",
        downloadSizeBytes = 36_807_639L,
        region = TinyAsrRegion.EUROPE,
        description = "Baltic language bundle covering Lithuanian and Latvian."
    )

    val TR_AZ = TinyAsrPack(
        id = "tr-az",
        displayName = "Turkish · Azerbaijani",
        languages = listOf("tr", "az"),
        baseCodes = setOf("tr", "az"),
        fileName = "tr-az.tzf.gz",
        downloadSizeBytes = 31_313_496L,
        region = TinyAsrRegion.MIDDLE_EAST_AFRICA,
        description = "High-accuracy Turkish & Azerbaijani pack (~7.5% WER)."
    )

    val FA = TinyAsrPack(
        id = "fa",
        displayName = "Persian (Farsi)",
        languages = listOf("fa"),
        baseCodes = setOf("fa"),
        fileName = "fa.tzf.gz",
        downloadSizeBytes = 35_815_690L,
        region = TinyAsrRegion.MIDDLE_EAST_AFRICA,
        description = "Dedicated Persian / Farsi streaming model (~5.5% WER)."
    )

    val HE = TinyAsrPack(
        id = "he",
        displayName = "Hebrew",
        languages = listOf("he"),
        baseCodes = setOf("he", "iw"),
        fileName = "he.tzf.gz",
        downloadSizeBytes = 37_799_563L,
        region = TinyAsrRegion.MIDDLE_EAST_AFRICA,
        description = "Dedicated Hebrew on-device ASR pack."
    )

    val KU = TinyAsrPack(
        id = "ku",
        displayName = "Kurdish (Kurmanji & Sorani)",
        languages = listOf("ku-Kurmanji", "ku-Sorani"),
        baseCodes = setOf("ku"),
        fileName = "ku.tzf.gz",
        downloadSizeBytes = 36_787_158L,
        region = TinyAsrRegion.MIDDLE_EAST_AFRICA,
        description = "Supports both Kurmanji (Latin) and Sorani (Arabic script) Kurdish."
    )

    val AM = TinyAsrPack(
        id = "am",
        displayName = "Amharic",
        languages = listOf("am"),
        baseCodes = setOf("am"),
        fileName = "am.tzf.gz",
        downloadSizeBytes = 36_730_123L,
        region = TinyAsrRegion.MIDDLE_EAST_AFRICA,
        description = "Dedicated Amharic on-device streaming ASR pack."
    )

    val UZ = TinyAsrPack(
        id = "uz",
        displayName = "Uzbek (Latin & Cyrillic)",
        languages = listOf("uz-Latn", "uz-Latin-Russian", "uz-Cyrl"),
        baseCodes = setOf("uz"),
        fileName = "uz.tzf.gz",
        downloadSizeBytes = 34_192_838L,
        region = TinyAsrRegion.CENTRAL_ASIA,
        description = "Uzbek pack supporting Latin, Cyrillic, and Russian-loanword variants."
    )

    val KK_KY = TinyAsrPack(
        id = "kk-ky",
        displayName = "Kazakh · Kyrgyz",
        languages = listOf("kk", "ky"),
        baseCodes = setOf("kk", "ky"),
        fileName = "kk-ky.tzf.gz",
        downloadSizeBytes = 37_766_858L,
        region = TinyAsrRegion.CENTRAL_ASIA,
        description = "Central Asian bundle covering Kazakh and Kyrgyz."
    )

    val TG = TinyAsrPack(
        id = "tg",
        displayName = "Tajik",
        languages = listOf("tg"),
        baseCodes = setOf("tg"),
        fileName = "tg.tzf.gz",
        downloadSizeBytes = 36_742_394L,
        region = TinyAsrRegion.CENTRAL_ASIA,
        description = "Dedicated Tajik on-device ASR pack."
    )

    val TK = TinyAsrPack(
        id = "tk",
        displayName = "Turkmen",
        languages = listOf("tk"),
        baseCodes = setOf("tk"),
        fileName = "tk.tzf.gz",
        downloadSizeBytes = 36_778_359L,
        region = TinyAsrRegion.CENTRAL_ASIA,
        description = "Dedicated Turkmen on-device ASR pack."
    )

    val MN = TinyAsrPack(
        id = "mn",
        displayName = "Mongolian",
        languages = listOf("mn"),
        baseCodes = setOf("mn"),
        fileName = "mn.tzf.gz",
        downloadSizeBytes = 36_715_471L,
        region = TinyAsrRegion.CENTRAL_ASIA,
        description = "Dedicated Mongolian on-device ASR pack."
    )

    val TT_BA = TinyAsrPack(
        id = "tt-ba",
        displayName = "Tatar · Bashkir",
        languages = listOf("tt", "ba"),
        baseCodes = setOf("tt", "ba"),
        fileName = "tt-ba.tzf.gz",
        downloadSizeBytes = 37_754_681L,
        region = TinyAsrRegion.CENTRAL_ASIA,
        description = "Kipchak bundle covering Tatar and Bashkir."
    )

    val KA_HY = TinyAsrPack(
        id = "ka-hy",
        displayName = "Georgian · Armenian",
        languages = listOf("ka", "hy"),
        baseCodes = setOf("ka", "hy"),
        fileName = "ka-hy.tzf.gz",
        downloadSizeBytes = 36_813_389L,
        region = TinyAsrRegion.CENTRAL_ASIA,
        description = "Caucasus bundle covering Georgian and Armenian."
    )

    val ALL: List<TinyAsrPack> = listOf(
        EN_V11, ZH, JA, KO, BN, HI_MR_UR, AR, ES_IT_PT, FR_DE, EN_RU_UK,
        YUE, ID_MS, VI, TH_LO, MY, KM,
        GU_PA_SI_OR_AS, TA_TE_KN_ML,
        PL_CS_SK, NL_SV_NO_DA_IS_AF, RO_SQ, HU_FI_ET, EL, BG_SR_HR_BS_SL_MK, BE, LT_LV,
        TR_AZ, FA, HE, KU, AM,
        UZ, KK_KY, TG, TK, MN, TT_BA, KA_HY
    )

    fun byId(id: String): TinyAsrPack? = ALL.firstOrNull { it.id == id }

    /**
     * Returns all TinyASR packs that support [languageCode], ranked best-first:
     * 1) Dedicated v11/single-language pack before multilingual bundle
     * 2) Smaller language count before larger bundle
     */
    fun packsFor(languageCode: String): List<TinyAsrPack> {
        val raw = languageCode.trim().lowercase(Locale.ROOT).replace('_', '-')
        if (raw.isEmpty()) return emptyList()
        val hasExplicitSubtag = '-' in raw
        val base = when (val primary = raw.substringBefore('-')) {
            "iw" -> "he"
            "in" -> "id"
            "nb", "nn" -> "no"
            else -> primary
        }
        return ALL.filter { pack ->
            pack.languages.any { it.equals(raw, ignoreCase = true) } || base in pack.baseCodes
        }.sortedWith(
            compareByDescending<TinyAsrPack> { pack ->
                hasExplicitSubtag && pack.languages.any { it.equals(raw, ignoreCase = true) }
            }.thenByDescending { pack ->
                pack.baseCodes.size == 1 && base in pack.baseCodes
            }.thenByDescending { pack ->
                pack.minVersion
            }.thenBy { pack ->
                pack.baseCodes.size
            }
        )
    }

    fun defaultFor(languageCode: String): TinyAsrPack? = packsFor(languageCode).firstOrNull()

    /**
     * Maps LiveSub Pro's language code (e.g., `"en"`, `"zh"`, `"ku"`, `"uz"`, `"no"`) to an
     * exact single language code accepted by `tinyasr_session_new` for [pack].
     */
    fun resolveSessionLanguage(pack: TinyAsrPack, requestedCode: String): String {
        val raw = requestedCode.trim().replace('_', '-')
        // 1. Exact case-insensitive match inside pack.languages
        pack.languages.firstOrNull { it.equals(raw, ignoreCase = true) }?.let { return it }

        val lower = raw.lowercase(Locale.ROOT)
        val base = when (val primary = lower.substringBefore('-')) {
            "iw" -> "he"
            "in" -> "id"
            "nb" -> "no-Bokmål"
            "nn" -> "no-Nynorsk"
            else -> primary
        }
        // 2. Alias exact match (e.g. nb -> no-Bokmål)
        pack.languages.firstOrNull { it.equals(base, ignoreCase = true) }?.let { return it }

        // 3. Variant prefix match (e.g. "en" -> "en-US", "zh" -> "zh-Hans", "uz" -> "uz-Latn", "ku" -> "ku-Kurmanji")
        pack.languages.firstOrNull { lang ->
            lang.substringBefore('-').equals(base, ignoreCase = true)
        }?.let { return it }

        return pack.languages.first()
    }

    /** Human-readable display names for TinyASR base & notable script/dialect language codes. */
    val LANGUAGES: List<Pair<String, String>> = listOf(
        "en" to "English",
        "zh" to "Chinese (Mandarin)",
        "bn" to "Bengali (বাংলা)",
        "hi" to "Hindi",
        "ja" to "Japanese",
        "ko" to "Korean",
        "ar" to "Arabic",
        "es" to "Spanish",
        "fr" to "French",
        "de" to "German",
        "ru" to "Russian",
        "pt" to "Portuguese",
        "it" to "Italian",
        "id" to "Indonesian",
        "vi" to "Vietnamese",
        "th" to "Thai",
        "tr" to "Turkish",
        "ur" to "Urdu",
        "yue" to "Cantonese",
        "uk" to "Ukrainian",
        "pl" to "Polish",
        "nl" to "Dutch",
        "fa" to "Persian (Farsi)",
        "ta" to "Tamil",
        "te" to "Telugu",
        "mr" to "Marathi",
        "gu" to "Gujarati",
        "pa" to "Punjabi",
        "kn" to "Kannada",
        "ml" to "Malayalam",
        "ms" to "Malay",
        "he" to "Hebrew",
        "el" to "Greek",
        "sv" to "Swedish",
        "no" to "Norwegian",
        "da" to "Danish",
        "fi" to "Finnish",
        "hu" to "Hungarian",
        "cs" to "Czech",
        "sk" to "Slovak",
        "ro" to "Romanian",
        "bg" to "Bulgarian",
        "sr" to "Serbian",
        "hr" to "Croatian",
        "bs" to "Bosnian",
        "sl" to "Slovenian",
        "mk" to "Macedonian",
        "sq" to "Albanian",
        "et" to "Estonian",
        "lt" to "Lithuanian",
        "lv" to "Latvian",
        "is" to "Icelandic",
        "af" to "Afrikaans",
        "be" to "Belarusian",
        "my" to "Burmese (Myanmar)",
        "km" to "Khmer",
        "lo" to "Lao",
        "si" to "Sinhala",
        "or" to "Odia",
        "as" to "Assamese",
        "az" to "Azerbaijani",
        "uz" to "Uzbek",
        "kk" to "Kazakh",
        "ky" to "Kyrgyz",
        "tg" to "Tajik",
        "tk" to "Turkmen",
        "mn" to "Mongolian",
        "tt" to "Tatar",
        "ba" to "Bashkir",
        "ka" to "Georgian",
        "hy" to "Armenian",
        "ku-Sorani" to "Kurdish (Sorani)",
        "ku-Kurmanji" to "Kurdish (Kurmanji)",
        "am" to "Amharic",
        "zh-Hant" to "Chinese (Traditional)"
    )

    fun displayNameForCode(code: String): String {
        val norm = code.trim().replace('_', '-')
        LANGUAGES.firstOrNull { it.first.equals(norm, ignoreCase = true) }?.let { return it.second }
        val base = norm.substringBefore('-')
        LANGUAGES.firstOrNull { it.first.equals(base, ignoreCase = true) }?.let { return it.second }
        return norm.uppercase(Locale.US)
    }
}
