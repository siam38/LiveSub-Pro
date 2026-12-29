package com.siam38.livesubpro

import com.siam38.livesubpro.speech.PartialHypothesisStabilizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PartialHypothesisStabilizerTest {

    @Test
    fun collapseRepetitionLoops_collapsesRepeatedWords() {
        val input = "we are going to the the the the store"
        assertEquals(
            "we are going to the store",
            PartialHypothesisStabilizer.collapseRepetitionLoops(input)
        )
    }

    @Test
    fun collapseRepetitionLoops_collapsesRepeatedBigrams() {
        val input = "thank you thank you thank you thank you everyone"
        assertEquals(
            "thank you everyone",
            PartialHypothesisStabilizer.collapseRepetitionLoops(input)
        )
    }

    @Test
    fun collapseRepetitionLoops_collapsesRepeatedTrigrams() {
        val input = "going to the going to the going to the market"
        assertEquals(
            "going to the market",
            PartialHypothesisStabilizer.collapseRepetitionLoops(input)
        )
    }

    @Test
    fun collapseRepetitionLoops_collapsesRepeatedCjkRuns() {
        val input = "今天天气啊啊啊啊啊很好"
        assertEquals(
            "今天天气啊很好",
            PartialHypothesisStabilizer.collapseRepetitionLoops(input)
        )
    }

    @Test
    fun collapseRepetitionLoops_collapsesRepeatedCjkPhrases() {
        val input = "我觉得我觉得我觉得是对的"
        assertEquals(
            "我觉得是对的",
            PartialHypothesisStabilizer.collapseRepetitionLoops(input)
        )
    }

    @Test
    fun stabilizePartial_holdsSingleFrameTrailingDropThenAcceptsConfirmation() {
        val stabilizer = PartialHypothesisStabilizer()
        val first = stabilizer.stabilizePartial("Good morning everyon")
        assertEquals("Good morning everyon", first)

        // Single-frame 1-char trailing drop is held to avoid flicker.
        val transientDrop = stabilizer.stabilizePartial("Good morning everyo")
        assertEquals("Good morning everyon", transientDrop)

        // If the same shorter hypothesis repeats on the next frame, accept the retraction.
        val confirmedDrop = stabilizer.stabilizePartial("Good morning everyo")
        assertEquals("Good morning everyo", confirmedDrop)

        val third = stabilizer.stabilizePartial("Good morning everyone today")
        assertEquals("Good morning everyone today", third)
    }

    @Test
    fun shouldDispatchEarlyTranslation_triggersOnClauseAndRespectsDebounce() {
        val stabilizer = PartialHypothesisStabilizer(
            earlyTranslateIntervalMs = 900L,
            minCharsForEarlyTranslate = 14,
            minDeltaCharsForNextPreview = 10
        )

        assertFalse(stabilizer.shouldDispatchEarlyTranslation("Hello", nowMs = 1000L))

        assertTrue(
            stabilizer.shouldDispatchEarlyTranslation(
                "Hello everyone welcome to",
                nowMs = 1200L
            )
        )

        assertFalse(
            stabilizer.shouldDispatchEarlyTranslation(
                "Hello everyone welcome to the live stream today",
                nowMs = 1600L
            )
        )

        assertTrue(
            stabilizer.shouldDispatchEarlyTranslation(
                "Hello everyone welcome to the live stream today",
                nowMs = 2300L
            )
        )
    }

    @Test
    fun shouldDispatchEarlyTranslation_triggersOnSubstantialRevisionWithoutGrowth() {
        val stabilizer = PartialHypothesisStabilizer(
            earlyTranslateIntervalMs = 500L,
            minCharsForEarlyTranslate = 14,
            minDeltaCharsForNextPreview = 12
        )

        assertTrue(
            stabilizer.shouldDispatchEarlyTranslation(
                "we should wait for the train",
                nowMs = 1000L
            )
        )

        // Same length, but hypothesis revised substantially (< 65% shared prefix).
        assertTrue(
            stabilizer.shouldDispatchEarlyTranslation(
                "they already took the plane",
                nowMs = 1600L
            )
        )
    }

    @Test
    fun normalizeAllCapsAsr_convertsSherpaAllCapsToNaturalSentenceCase() {
        val stabilizer = PartialHypothesisStabilizer()
        assertEquals(
            "Hello everyone I'm watching TV with my AI assistant in the USA",
            stabilizer.cleanFinal("HELLO EVERYONE I'M WATCHING TV WITH MY AI ASSISTANT IN THE USA")
        )
    }

    @Test
    fun normalizeAllCapsAsr_doesNotFalselyCapitalizeAmbiguousCommonWords() {
        val stabilizer = PartialHypothesisStabilizer()
        assertEquals(
            "Tell us about it or I am not in on it",
            stabilizer.cleanFinal("TELL US ABOUT IT OR I AM NOT IN ON IT")
        )
    }

    @Test
    fun normalizeAllCapsAsr_capitalizesAfterSentenceEndersAndHandlesMixedCjk() {
        assertEquals(
            "Wait a second. Is that OK? Yes I'll check the API!",
            com.siam38.livesubpro.speech.AsrTextNormalizer.normalizeAllCapsAsr(
                "WAIT A SECOND. IS THAT OK? YES I'LL CHECK THE API!"
            )
        )
        assertEquals(
            "我今天用了 API 测试了这个 video",
            com.siam38.livesubpro.speech.AsrTextNormalizer.normalizeAllCapsAsr(
                "我今天用了 API 测试了这个 VIDEO"
            )
        )
    }

    @Test
    fun normalizeAllCapsAsr_leavesMixedCaseAndPureCjkUntouched() {
        assertEquals(
            "LiveSub Pro uses Sherpa-ONNX for iOS and Android",
            com.siam38.livesubpro.speech.AsrTextNormalizer.normalizeAllCapsAsr(
                "LiveSub Pro uses Sherpa-ONNX for iOS and Android"
            )
        )
        assertEquals(
            "今天下午三点在会议室见。",
            com.siam38.livesubpro.speech.AsrTextNormalizer.normalizeAllCapsAsr(
                "今天下午三点在会议室见。"
            )
        )
    }

    @Test
    fun stabilizePartial_maintainsStablePrefixesAcrossAllCapsStreamingFrames() {
        val stabilizer = PartialHypothesisStabilizer()
        assertEquals("Hello", stabilizer.stabilizePartial("HELLO"))
        assertEquals("Hello everyone", stabilizer.stabilizePartial("HELLO EVERYONE"))
        assertEquals("Hello everyone I think", stabilizer.stabilizePartial("HELLO EVERYONE I THINK"))
    }
}
