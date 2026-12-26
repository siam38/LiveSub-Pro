package com.charles.livecaptionn

import com.charles.livecaptionn.speech.PartialHypothesisStabilizer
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
}
