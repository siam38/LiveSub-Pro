package com.siam38.livesubpro

import com.siam38.livesubpro.overlay.IdleSubtitleTracker
import com.siam38.livesubpro.overlay.IdleTimerAction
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
                nowElapsedMs = 12_000L,
                lastCaptionActivityElapsedMs = 10_000L,
                timeoutSec = 3,
                status = RecognitionStatus.LISTENING
            )
        )
        assertTrue(
            shouldClearIdleSubtitle(
                nowElapsedMs = 13_000L,
                lastCaptionActivityElapsedMs = 10_000L,
                timeoutSec = 3,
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

    @Test
    fun idleSubtitleTracker_periodicMetricsRefreshDoesNotResetCountdown() {
        val tracker = IdleSubtitleTracker()
        val first = tracker.onUpdate(
            hasRealSubtitle = true,
            contentKey = "1|Hello world|",
            timeoutSec = 3,
            status = RecognitionStatus.LISTENING,
            nowElapsedMs = 10_000L
        )
        assertEquals(IdleTimerAction.SCHEDULE, first.timerAction)
        assertEquals(3_000L, first.scheduleDelayMs)
        assertFalse(first.clearedForSilence)

        // 2 seconds later, RAM/CPU metrics refresh triggers update() with the same subtitle key
        val metricsTick = tracker.onUpdate(
            hasRealSubtitle = true,
            contentKey = "1|Hello world|",
            timeoutSec = 3,
            status = RecognitionStatus.LISTENING,
            nowElapsedMs = 12_000L
        )
        assertEquals(IdleTimerAction.KEEP, metricsTick.timerAction)
        assertEquals(10_000L, tracker.lastActivityElapsedMs)

        // Timer fires at t=13s and completes fade-out
        tracker.onFadeOutCompleted()
        val postClearMetricsTick = tracker.onUpdate(
            hasRealSubtitle = true,
            contentKey = "1|Hello world|",
            timeoutSec = 3,
            status = RecognitionStatus.LISTENING,
            nowElapsedMs = 14_000L
        )
        assertTrue(postClearMetricsTick.clearedForSilence)
        assertEquals(IdleTimerAction.KEEP, postClearMetricsTick.timerAction)
    }

    @Test
    fun idleSubtitleTracker_identicalWordOnNewUtteranceWakesSubtitle() {
        val tracker = IdleSubtitleTracker()
        tracker.onUpdate(true, "1|Yes|", 3, RecognitionStatus.LISTENING, 1_000L)
        tracker.onFadeOutCompleted()
        assertTrue(tracker.clearedForSilence)

        // Speaker says "Yes" again later with incremented utterance ID
        val repeated = tracker.onUpdate(true, "2|Yes|", 3, RecognitionStatus.LISTENING, 8_000L)
        assertTrue(repeated.shouldFadeIn)
        assertFalse(repeated.clearedForSilence)
        assertEquals(IdleTimerAction.SCHEDULE, repeated.timerAction)
        assertEquals(3_000L, repeated.scheduleDelayMs)
    }

    @Test
    fun idleSubtitleTracker_changingTimeoutAdjustsOrCancelsCleanly() {
        val tracker = IdleSubtitleTracker()
        tracker.onUpdate(true, "1|Testing|", 8, RecognitionStatus.LISTENING, 10_000L)

        // Shortening timeout from 8s to 2s after 3s elapsed triggers immediate fade-out
        val shortened = tracker.onUpdate(true, "1|Testing|", 2, RecognitionStatus.LISTENING, 13_000L)
        assertEquals(IdleTimerAction.FADE_NOW, shortened.timerAction)

        // Switching to "Never" (0s) after fade-out restores subtitle visibility
        tracker.onFadeOutCompleted()
        val disabled = tracker.onUpdate(true, "1|Testing|", 0, RecognitionStatus.LISTENING, 14_000L)
        assertEquals(IdleTimerAction.CANCEL, disabled.timerAction)
        assertFalse(disabled.clearedForSilence)
        assertTrue(disabled.shouldFadeIn)
    }

    @Test
    fun idleSubtitleTracker_pauseClearsAndResumeDoesNotResurrectStaleLine() {
        val tracker = IdleSubtitleTracker()
        tracker.onUpdate(true, "1|Old caption|", 3, RecognitionStatus.LISTENING, 1_000L)

        val paused = tracker.onUpdate(true, "1|Old caption|", 3, RecognitionStatus.PAUSED, 2_000L)
        assertTrue(paused.clearedForSilence)
        assertEquals(IdleTimerAction.CANCEL, paused.timerAction)

        val resumed = tracker.onUpdate(true, "1|Old caption|", 3, RecognitionStatus.LISTENING, 12_000L)
        assertTrue(resumed.clearedForSilence)
        assertEquals(IdleTimerAction.KEEP, resumed.timerAction)
    }

    @Test
    fun computeOverlayTextDisplay_captionsOnlyHidesSecondaryOriginalLine() {
        val ui = OverlayUiState(
            originalText = "Source line",
            transcriptText = "Displayed line",
            showOriginal = true,
            translationEnabled = false
        )
        val display = computeOverlayTextDisplay(ui)
        assertFalse(display.showOriginal)
    }

    @Test
    fun fitSubtitleTailToLineLimit_trimsWholeLeadingWordsWithoutEllipsisOrMidWordSlicing() {
        val longLine = "he was walking down the quiet street and he is sad for no reason at all today"
        // Simulate a narrow box that fits ~22 chars per line across 2 lines (<= 44 chars total)
        val fitted = com.siam38.livesubpro.overlay.fitSubtitleTailToLineLimit(
            text = longLine,
            maxLines = 2
        ) { candidate ->
            // Simple word-wrap line counter at 22-char line width
            var lines = 1
            var lineLen = 0
            for (word in candidate.split(' ')) {
                val add = if (lineLen == 0) word.length else word.length + 1
                if (lineLen + add > 22 && lineLen > 0) {
                    lines++
                    lineLen = word.length
                } else {
                    lineLen += add
                }
            }
            lines
        }
        assertFalse("Should never inject broken ellipsis", fitted.contains("..."))
        assertTrue("Should keep the newest trailing words intact", fitted.endsWith("reason at all today"))
        assertTrue("Should start on a whole word boundary", longLine.endsWith(fitted))
    }

    @Test
    fun fitSubtitleTailToLineLimit_handlesSpaceLessCjkTailCleanly() {
        val cjk = "今天下午三点我们在三楼大会议室讨论新版本上线计划"
        val fitted = com.siam38.livesubpro.overlay.fitSubtitleTailToLineLimit(
            text = cjk,
            maxLines = 2
        ) { candidate ->
            ((candidate.length + 7) / 8).coerceAtLeast(1)
        }
        assertEquals(16, fitted.length)
        assertTrue(cjk.endsWith(fitted))
    }
}
