package com.siam38.livesubpro

import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository
import com.siam38.livesubpro.ui.l10n.UiStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class UiStringsTest {

    @Test
    fun emptyStrings_returnsKeyForMissingEntry() {
        val t = UiStrings.EMPTY
        assertEquals("Start", t["Start"])
        assertEquals("Start", t.get("Start"))
    }

    @Test
    fun emptyStrings_isNotLocalized() {
        assertFalse(UiStrings.EMPTY.isLocalized)
    }

    @Test
    fun mapStrings_returnsTranslationWhenPresent() {
        val t = UiStrings(mapOf("Start" to "Bắt đầu"))
        assertEquals("Bắt đầu", t["Start"])
        assertTrue(t.isLocalized)
    }

    @Test
    fun mapStrings_fallsBackToKeyWhenMissing() {
        val t = UiStrings(mapOf("Start" to "Bắt đầu"))
        assertEquals("Stop", t["Stop"])
    }

    @Test
    fun translated_returnsNullForUnknownKey() {
        val t = UiStrings(mapOf("Start" to "Bắt đầu"))
        assertNull(t.translated("Stop"))
        assertEquals("Bắt đầu", t.translated("Start"))
    }

    @Test
    fun format_substitutesArgs() {
        val t = UiStrings(mapOf("Example: %s" to "Ví dụ: %s"))
        assertEquals("Ví dụ: http://x", t.format("Example: %s", "http://x"))
    }

    @Test
    fun format_usesEnglishTemplateWhenTranslationDroppedPlaceholder() {
        val t = UiStrings(mapOf("Example: %s" to "Ví dụ:"))
        assertEquals("Example: http://x", t.format("Example: %s", "http://x"))
    }

    @Test
    fun format_handlesUnicodeArgs() {
        val t = UiStrings.EMPTY
        assertEquals("Hello, 世界", t.format("Hello, %s", "世界"))
    }

    @Test
    fun normalizeLanguageCode_handlesLegacyJvmAndRegionTags() {
        assertEquals("id", UiLocalizationRepository.normalizeLanguageCode("in"))
        assertEquals("id", UiLocalizationRepository.normalizeLanguageCode("in_ID"))
        assertEquals("he", UiLocalizationRepository.normalizeLanguageCode("iw"))
        assertEquals("yi", UiLocalizationRepository.normalizeLanguageCode("ji"))
        assertEquals("zh", UiLocalizationRepository.normalizeLanguageCode("zh-Hans-CN"))
        assertEquals("zh", UiLocalizationRepository.normalizeLanguageCode("yue-Hant-HK"))
        assertEquals("tl", UiLocalizationRepository.normalizeLanguageCode("fil-PH"))
        assertEquals("no", UiLocalizationRepository.normalizeLanguageCode("nb_NO"))
        assertEquals("bn", UiLocalizationRepository.normalizeLanguageCode("bn_BD"))
    }

    @Test
    fun resolveDeviceLanguageCode_detectsBuiltInAndMlKitAndFallsBackToEnglish() {
        assertEquals("bn", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.forLanguageTag("bn-BD")))
        assertEquals("zh", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.SIMPLIFIED_CHINESE))
        assertEquals("zh", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.TRADITIONAL_CHINESE))
        assertEquals("ja", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.JAPAN))
        assertEquals("ko", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.KOREA))
        assertEquals("ar", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.forLanguageTag("ar-SA")))
        assertEquals("id", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.forLanguageTag("in-ID")))
        assertEquals("he", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.forLanguageTag("iw-IL")))
        assertEquals("de", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.GERMANY))
        assertEquals("en", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.US))
        assertEquals("en", UiLocalizationRepository.resolveDeviceLanguageCode(Locale.forLanguageTag("xx-YY")))
    }

    @Test
    fun resolveEffectiveCode_respectsSystemAutoOrExplicitSelection() {
        val bnLocale = Locale.forLanguageTag("bn-BD")
        assertEquals("bn", UiLocalizationRepository.resolveEffectiveCode("system", bnLocale))
        assertEquals("bn", UiLocalizationRepository.resolveEffectiveCode("", bnLocale))
        assertEquals("ja", UiLocalizationRepository.resolveEffectiveCode("ja", bnLocale))
        assertEquals("en", UiLocalizationRepository.resolveEffectiveCode("en", bnLocale))
    }

    @Test
    fun state_detectsRtlLanguages() {
        assertTrue(UiLocalizationRepository.State(resolvedLanguageCode = "ar").isRtl)
        assertTrue(UiLocalizationRepository.State(resolvedLanguageCode = "he").isRtl)
        assertTrue(UiLocalizationRepository.State(resolvedLanguageCode = "ur").isRtl)
        assertFalse(UiLocalizationRepository.State(resolvedLanguageCode = "bn").isRtl)
        assertFalse(UiLocalizationRepository.State(resolvedLanguageCode = "en").isRtl)
    }
}
