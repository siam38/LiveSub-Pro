package com.siam38.livesubpro

import com.siam38.livesubpro.overlay.OverlayUiState
import com.siam38.livesubpro.overlay.computeOverlayTextDisplay
import com.siam38.livesubpro.overlay.shouldClearIdleSubtitle
import com.siam38.livesubpro.speech.RecognitionStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayTextDisplayTest {

    @Test
    fun computeOverlayTextDisplay_transcribingAndTranslating_showsBothDistinctly() {
        val ui = OverlayUiState(
            originalText = "Good morning everyone",
            transcriptText = "Chào buổi sáng mọi người",
            showOriginal = true,
            textSizeSp = 20f
        )
        val display = computeOverlayTextDisplay(ui)

        assertTrue(display.showOriginal)
        assertEquals("Good morning everyone", display.originalText)
        assertEquals("Chào buổi sáng mọi người", display.translatedText)
        assertEquals(20f, display.translatedTextSizeSp, 0.01f)
        assertEquals(15.6f, display.originalTextSizeSp, 0.01f)
    }

    @Test
    fun computeOverlayTextDisplay_showOriginalDisabled_hidesOriginal() {
        val ui = OverlayUiState(
            originalText = "Good morning",
            transcriptText = "Chào buổi sáng",
            showOriginal = false
        )
        val display = computeOverlayTextDisplay(ui)

        assertFalse(display.showOriginal)
        assertEquals("Chào buổi sáng", display.translatedText)
    }

    @Test
    fun computeOverlayTextDisplay_blankOriginal_hidesOriginal() {
        val ui = OverlayUiState(
            originalText = "",
            transcriptText = "Chào buổi sáng",
            showOriginal = true
        )
        val display = computeOverlayTextDisplay(ui)

        assertFalse(display.showOriginal)
    }

    @Test
    fun computeOverlayTextDisplay_pendingTranslation_showsEllipsisForTranslated() {
        val ui = OverlayUiState(
            originalText = "Listening to audio...",
            transcriptText = "",
            showOriginal = true
        )
        val display = computeOverlayTextDisplay(ui)

        assertTrue(display.showOriginal)
        assertEquals("Listening to audio...", display.originalText)
        assertEquals("…", display.translatedText)
    }

    @Test
    fun computeOverlayTextDisplay_identicalText_avoidsDuplication() {
        val ui = OverlayUiState(
            originalText = "Hello world",
            transcriptText = "Hello world",
            showOriginal = true
        )
        val display = computeOverlayTextDisplay(ui)

        assertFalse("Identical text should not be duplicated on the overlay", display.showOriginal)
        assertEquals("Hello world", display.translatedText)
    }

    @Test
    fun computeOverlayTextDisplay_identicalTextCaseInsensitive_avoidsDuplication() {
        val ui = OverlayUiState(
            originalText = "Hello World  ",
            transcriptText = "hello world",
            showOriginal = true
        )
        val display = computeOverlayTextDisplay(ui)

        assertFalse(display.showOriginal)
    }

    @Test
    fun computeOverlayTextDisplay_textSizeScaling_clampsProperly() {
        val largeUi = OverlayUiState(textSizeSp = 36f)
        assertEquals(20f, computeOverlayTextDisplay(largeUi).originalTextSizeSp, 0.01f)

        val smallUi = OverlayUiState(textSizeSp = 10f)
        assertEquals(12f, computeOverlayTextDisplay(smallUi).originalTextSizeSp, 0.01f)
    }

    @Test
    fun shouldClearIdleSubtitle_clearsAfterSilenceTimeout() {
        assertFalse(
            shouldClearIdleSubtitle(
                nowElapsedMs = 13_000L,
                lastCaptionActivityElapsedMs = 10_000L,
                timeoutSec = 5,
                status = RecognitionStatus.LISTENING
            )
        )
        assertTrue(
            shouldClearIdleSubtitle(
                nowElapsedMs = 15_000L,
                lastCaptionActivityElapsedMs = 10_000L,
                timeoutSec = 5,
                status = RecognitionStatus.LISTENING
            )
        )
    }

    @Test
    fun shouldClearIdleSubtitle_neverClearsWhenTimeoutDisabledUnlessPaused() {
        assertFalse(
            shouldClearIdleSubtitle(
                nowElapsedMs = 999_000L,
                lastCaptionActivityElapsedMs = 1_000L,
                timeoutSec = 0,
                status = RecognitionStatus.LISTENING
            )
        )
        assertTrue(
            shouldClearIdleSubtitle(
                nowElapsedMs = 2_000L,
                lastCaptionActivityElapsedMs = 1_500L,
                timeoutSec = 0,
                status = RecognitionStatus.PAUSED
            )
        )
    }
}
