package com.siam38.livesubpro

import com.siam38.livesubpro.ui.l10n.BuiltInUiTranslations
import com.siam38.livesubpro.ui.l10n.UiLocalizationRepository
import com.siam38.livesubpro.ui.l10n.UiStringCatalog
import com.siam38.livesubpro.ui.l10n.UiStrings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class UiStringCatalogTest {

    @Test
    fun appName_isIncludedInCatalog() {
        assertTrue(UiStringCatalog.ALL.contains(UiStringCatalog.appName))
        assertEquals("LiveSub Pro", UiStringCatalog.appName)
    }

    @Test
    fun allStrings_areDistinct() {
        assertEquals(UiStringCatalog.ALL.size, UiStringCatalog.ALL.toSet().size)
    }

    @Test
    fun allStrings_areNonBlank() {
        UiStringCatalog.ALL.forEach { assertFalse(it.isBlank()) }
    }

    @Test
    fun catalog_hasNoNaiveDuplicatesFromTemplating() {
        assertTrue(UiStringCatalog.ALL.contains("Example: %s"))
        assertTrue(UiStringCatalog.ALL.contains("%s is ready to install"))
    }

    @Test
    fun placeholderCount_countsPercentSpecifiers() {
        assertEquals(0, UiStringCatalog.placeholderCount("Hello world"))
        assertEquals(1, UiStringCatalog.placeholderCount("Example: %s"))
        assertEquals(2, UiStringCatalog.placeholderCount("Comments (%d) on %s"))
        assertEquals(2, UiStringCatalog.placeholderCount("Opacity: %d%%"))
        assertEquals(0, UiStringCatalog.placeholderCount("100% of something"))
    }

    @Test
    fun isSegmentTranslatable_rejectsNoise() {
        assertFalse(UiStringCatalog.isSegmentTranslatable(""))
        assertFalse(UiStringCatalog.isSegmentTranslatable("   "))
        assertFalse(UiStringCatalog.isSegmentTranslatable("…"))
        assertFalse(UiStringCatalog.isSegmentTranslatable("--"))
    }

    @Test
    fun isSegmentTranslatable_acceptsRealText() {
        assertTrue(UiStringCatalog.isSegmentTranslatable("Start"))
        assertTrue(UiStringCatalog.isSegmentTranslatable("Try a different search term."))
        assertTrue(UiStringCatalog.isSegmentTranslatable("Text size: %dsp"))
    }

    @Test
    fun builtInPacks_cover100PercentOfCatalogWithMatchingPlaceholders() {
        val nonEnglishCodes = BuiltInUiTranslations.SUPPORTED_CODES - "en"
        assertEquals(11, nonEnglishCodes.size)

        val catalogSet = UiStringCatalog.ALL.toSet()
        val specifierRegex = Regex("%(?:d|s)")

        for (code in nonEnglishCodes) {
            val pack = BuiltInUiTranslations.forLanguage(code)
            assertNotNull("Built-in pack missing for $code", pack)
            pack!!

            val missing = catalogSet - pack.keys
            val extra = pack.keys - catalogSet
            assertTrue("Pack $code missing keys: $missing", missing.isEmpty())
            assertTrue("Pack $code has unknown extra keys: $extra", extra.isEmpty())

            assertEquals("App brand name should stay LiveSub Pro in $code", UiStringCatalog.appName, pack[UiStringCatalog.appName])

            for ((key, value) in pack) {
                assertFalse("Blank translation in $code for '$key'", value.isBlank())
                assertEquals(
                    "Placeholder count mismatch in $code for '$key' -> '$value'",
                    UiStringCatalog.placeholderCount(key),
                    UiStringCatalog.placeholderCount(value)
                )
                // Also verify String.format succeeds with matching arg types in exact order
                val argTypes = specifierRegex.findAll(key).map { it.value }.toList()
                val transArgTypes = specifierRegex.findAll(value).map { it.value }.toList()
                assertEquals(
                    "Format specifier order mismatch in $code for '$key' -> '$value'",
                    argTypes,
                    transArgTypes
                )
                if (argTypes.isNotEmpty()) {
                    val sampleArgs: Array<Any> = argTypes.map { if (it == "%d") 42 else "Sample" }.toTypedArray()
                    val formatted = String.format(Locale.US, value, *sampleArgs)
                    assertFalse("Formatted string was blank in $code for '$key'", formatted.isBlank())
                }
            }
        }
    }

    @Test
    fun buildPickerLanguages_pinsSystemFirstThenAllBuiltInWithoutDuplicates() {
        val list = BuiltInUiTranslations.buildPickerLanguages(UiStrings.EMPTY, "bn")
        assertTrue(list.isNotEmpty())
        assertEquals(UiLocalizationRepository.SYSTEM_LANGUAGE_CODE, list.first().code)
        assertTrue(list.first().name.contains("বাংলা"))

        val codes = list.map { it.code.lowercase(Locale.ROOT) }
        assertEquals("Picker languages should have unique codes", codes.size, codes.toSet().size)

        // All 12 built-in languages immediately follow "system"
        val builtInSlice = codes.subList(1, 1 + BuiltInUiTranslations.SUPPORTED_CODES.size).toSet()
        assertEquals(BuiltInUiTranslations.SUPPORTED_CODES, builtInSlice)
    }
}
