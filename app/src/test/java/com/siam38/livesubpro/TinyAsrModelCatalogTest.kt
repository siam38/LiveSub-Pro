package com.siam38.livesubpro

import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.SttBackend
import com.siam38.livesubpro.speech.SherpaModelState
import com.siam38.livesubpro.speech.TinyAsrModelCatalog
import com.siam38.livesubpro.speech.TinyAsrModelState
import com.siam38.livesubpro.ui.MainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TinyAsrModelCatalogTest {

    @Test
    fun allPacks_haveUniqueIdsValidUrlsAndPositiveSizes() {
        assertTrue("Expected 38+ TinyASR packs", TinyAsrModelCatalog.ALL.size >= 38)
        val ids = TinyAsrModelCatalog.ALL.map { it.id }
        assertEquals("Pack IDs must be unique", ids.size, ids.toSet().size)

        TinyAsrModelCatalog.ALL.forEach { pack ->
            assertTrue("Pack ${pack.id} must have languages", pack.languages.isNotEmpty())
            assertTrue("Pack ${pack.id} must have base codes", pack.baseCodes.isNotEmpty())
            assertTrue(pack.downloadUrl.startsWith("https://huggingface.co/TelegramMessenger/TinyASR/"))
            assertTrue(pack.downloadUrl.endsWith(".tzf.gz"))
            assertTrue(pack.downloadSizeBytes > 20_000_000L)
            assertTrue(pack.estimatedUnpackedBytes > pack.downloadSizeBytes)
        }
    }

    @Test
    fun defaultFor_english_prefersDedicatedV11Pack() {
        val pack = TinyAsrModelCatalog.defaultFor("en")
        assertNotNull(pack)
        assertEquals("en", pack?.id)
        assertEquals(11, pack?.minVersion)
        assertTrue(pack!!.supportsEmbeddedPunctuation)

        val allEn = TinyAsrModelCatalog.packsFor("en").map { it.id }
        assertEquals("en", allEn.first())
        assertTrue(allEn.contains("en-ru-uk"))
    }

    @Test
    fun defaultFor_coversKeyPreviouslyUnsupportedOfflineLanguages() {
        assertEquals("bn", TinyAsrModelCatalog.defaultFor("bn")?.id)
        assertEquals("hi-mr-ur", TinyAsrModelCatalog.defaultFor("hi")?.id)
        assertEquals("hi-mr-ur", TinyAsrModelCatalog.defaultFor("ur")?.id)
        assertEquals("en-es-it-pt", TinyAsrModelCatalog.defaultFor("es")?.id)
        assertEquals("fr-de", TinyAsrModelCatalog.defaultFor("de")?.id)
        assertEquals("tr-az", TinyAsrModelCatalog.defaultFor("tr")?.id)
        assertEquals("fa", TinyAsrModelCatalog.defaultFor("fa")?.id)
        assertEquals("zh", TinyAsrModelCatalog.defaultFor("zh")?.id)
        assertEquals("ar", TinyAsrModelCatalog.defaultFor("ar")?.id)
    }

    @Test
    fun resolveSessionLanguage_mapsBaseAndVariantCodesCleanly() {
        assertEquals("en-US", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.EN_V11, "en"))
        assertEquals("en-GB", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.EN_V11, "en_GB"))
        assertEquals("zh-Hans", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.ZH, "zh"))
        assertEquals("zh-Hant", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.ZH, "zh-Hant"))
        assertEquals("no-Bokmål", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.NL_SV_NO_DA_IS_AF, "nb"))
        assertEquals("he", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.HE, "iw"))
        assertEquals("id", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.ID_MS, "in"))
        assertEquals("ku-Sorani", TinyAsrModelCatalog.resolveSessionLanguage(TinyAsrModelCatalog.KU, "ku-Sorani"))
    }

    @Test
    fun mainUiState_tinyAsrCoexistsCleanlyWithSherpaCountsAndLanguages() {
        val state = MainUiState(
            settings = CaptionSettings(sttBackend = SttBackend.LOCAL_TINYASR, sourceLanguageCode = "bn"),
            tinyAsrModels = mapOf(
                "bn" to TinyAsrModelState(installed = true),
                "en" to TinyAsrModelState(installed = true)
            ),
            sherpaModels = mapOf(
                "zh-2025" to SherpaModelState(installed = true)
            ),
            tinyAsrActivePack = TinyAsrModelCatalog.BN
        )

        val sources = state.availableSourceLanguages
        assertTrue("TinyASR should expose 70+ spoken languages", sources.size >= 70)
        assertTrue(sources.any { it.code == "bn" })
        assertTrue(sources.any { it.code == "hi" })
        assertTrue(sources.any { it.code == "es" })
        assertTrue(sources.any { it.code == "de" })

        assertEquals(2, state.installedTinyAsrCount)
        assertEquals(1, state.installedSherpaCount)
        assertEquals(3, state.installedModelCount)
        assertTrue(state.hasActiveOnDeviceModel)
        assertEquals(TinyAsrModelCatalog.BN.displayName, state.activeOnDeviceModelName)
    }
}
