package com.charles.livecaptionn.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DataPersistenceTest {
    @Test fun generatedIds_areUniqueAndNotTimestamps() {
        val first = TranscriptEntry(timestamp = 7L, originalText = "a", translatedText = "b", sourceLanguage = "en", targetLanguage = "vi")
        val second = TranscriptEntry(timestamp = 7L, originalText = "a", translatedText = "b", sourceLanguage = "en", targetLanguage = "vi")
        assertNotEquals(first.id, second.id)
        assertTrue(first.id.isNotBlank())
    }

    @Test fun historyPolicy_rejectsInvalidRetention() {
        try { HistoryPolicy(0); throw AssertionError("Expected invalid policy") } catch (_: IllegalArgumentException) { }
        assertTrue(HistoryPolicy(10, retainHistory = false).maxEntries == 10)
    }

    @Test fun glossary_replacementHonorsCaseSetting() {
        val entry = GlossaryEntry(phrase = "API", replacement = "application programming interface")
        assertEquals("Use application programming interface", applyGlossary("Use api", listOf(entry)))
        assertEquals("Use api", applyGlossary("Use api", listOf(entry.copy(caseSensitive = true))))
    }

    @Test fun glossary_replacementWithDollarAndBackslashDoesNotCrash() {
        val dollar = GlossaryEntry(phrase = "price", replacement = "$100 \\ USD", caseSensitive = false)
        assertEquals("The $100 \\ USD is fair", applyGlossary("The PRICE is fair", listOf(dollar)))
    }

    @Test fun export_containsStableIdentityAndText() {
        val entry = TranscriptEntry(id = "entry-1", timestamp = 1_000L, originalText = "Hello", translatedText = "Xin chao", sourceLanguage = "en", targetLanguage = "vi")
        val export = TranscriptExport(listOf(entry))
        assertTrue(export.asText().contains("Hello"))
        val srt = export.asSrt()
        assertTrue(srt.contains("00:00:00,000 --> 00:00:03,000"))
        assertTrue(srt.contains("Xin chao"))
    }

    @Test fun export_srtPreventsOverlappingTimestampsForRapidCues() {
        val first = TranscriptEntry(id = "e1", timestamp = 10_000L, originalText = "First", translatedText = "Mot", sourceLanguage = "en", targetLanguage = "vi")
        val second = TranscriptEntry(id = "e2", timestamp = 10_500L, originalText = "Second", translatedText = "Hai", sourceLanguage = "en", targetLanguage = "vi")
        // Pass newest-first (as stored in history) to also verify chronological ordering.
        val srt = TranscriptExport(listOf(second, first)).asSrt()
        assertTrue(srt.contains("00:00:00,000 --> 00:00:00,450"))
        assertTrue(srt.contains("00:00:00,500 --> 00:00:03,500"))
        assertTrue(srt.indexOf("Mot") < srt.indexOf("Hai"))

        // Sub-250ms burst: second cue shifts forward instead of overlapping cue 1.
        val rapidSecond = second.copy(timestamp = 10_100L)
        val rapidSrt = TranscriptExport(listOf(rapidSecond, first)).asSrt()
        assertTrue(rapidSrt.contains("00:00:00,000 --> 00:00:00,800"))
        assertTrue(rapidSrt.contains("00:00:00,800 --> 00:00:03,800"))
    }
}
