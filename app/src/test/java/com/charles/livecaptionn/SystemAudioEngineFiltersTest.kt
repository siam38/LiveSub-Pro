package com.charles.livecaptionn

import com.charles.livecaptionn.speech.SystemAudioEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemAudioEngineFiltersTest {

    @Test
    fun averageAmplitude_silence_returnsLowValue() {
        val silent = ByteArray(3200) { 0 }
        val amp = SystemAudioEngine.averageAbsAmplitude(silent)
        assertEquals(0, amp)
    }

    @Test
    fun averageAmplitude_maxSignal_returnsHighValue() {
        val loud = ByteArray(3200) { 0x7F }
        val amp = SystemAudioEngine.averageAbsAmplitude(loud)
        assertTrue(amp > 32000)
    }

    @Test
    fun isLikelyHallucinated_shortLatinText_returnsTrue() {
        assertTrue(SystemAudioEngine.isLikelyHallucinatedTranscript("a"))
        assertTrue(SystemAudioEngine.isLikelyHallucinatedTranscript("ok"))
    }

    @Test
    fun isLikelyHallucinated_validShortCjkPhrases_returnsFalse() {
        assertFalse(SystemAudioEngine.isLikelyHallucinatedTranscript("好的"))
        assertFalse(SystemAudioEngine.isLikelyHallucinatedTranscript("谢谢"))
        assertFalse(SystemAudioEngine.isLikelyHallucinatedTranscript("はい"))
        assertFalse(SystemAudioEngine.isLikelyHallucinatedTranscript("네"))
    }

    @Test
    fun isLikelyHallucinated_repeatedPattern_returnsTrue() {
        assertTrue(SystemAudioEngine.isLikelyHallucinatedTranscript("aaaaaa"))
    }

    @Test
    fun isLikelyHallucinated_singleWordRepeated_returnsTrue() {
        assertTrue(SystemAudioEngine.isLikelyHallucinatedTranscript("the the the the the"))
    }

    @Test
    fun isLikelyHallucinated_normalText_returnsFalse() {
        assertFalse(SystemAudioEngine.isLikelyHallucinatedTranscript("hello world"))
    }

    @Test
    fun isRepeatedPattern_repeatingUnit_returnsTrue() {
        assertTrue(SystemAudioEngine.isRepeatedPattern("abcabcabc"))
    }

    @Test
    fun isRepeatedPattern_nonRepeating_returnsFalse() {
        assertFalse(SystemAudioEngine.isRepeatedPattern("abcdef"))
    }
}
