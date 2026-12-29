package com.siam38.livesubpro.overlay

import com.siam38.livesubpro.speech.RecognitionStatus

data class OverlayTextDisplay(
    val showOriginal: Boolean,
    val originalText: String,
    val originalTextSizeSp: Float,
    val translatedText: String,
    val translatedTextSizeSp: Float,
    val livePartialText: String = ""
)

private val WHITESPACE_REGEX = Regex("\\s+")

fun computeOverlayTextDisplay(ui: OverlayUiState): OverlayTextDisplay {
    val cleanOriginal = ui.originalText.trim().replace(WHITESPACE_REGEX, " ")
    val cleanTranslated = ui.transcriptText.trim().replace(WHITESPACE_REGEX, " ")
    val cleanPartial = ui.livePartialText.trim().replace(WHITESPACE_REGEX, " ")

    val isIdentical = cleanOriginal.isNotBlank() &&
        cleanOriginal.equals(cleanTranslated, ignoreCase = true)
    val showOriginal = ui.translationEnabled && ui.showOriginal && cleanOriginal.isNotBlank() && !isIdentical
    val scaledOriginalSize = (ui.textSizeSp * 0.78f).coerceIn(12f, 20f)
    return OverlayTextDisplay(
        showOriginal = showOriginal,
        originalText = cleanOriginal,
        originalTextSizeSp = scaledOriginalSize,
        translatedText = cleanTranslated.ifBlank { "…" },
        translatedTextSizeSp = ui.textSizeSp,
        livePartialText = cleanPartial
    )
}

/**
 * Cleanly trims a long live subtitle from the front along whole-word boundaries (or
 * character boundaries for space-less CJK runs) so the newest spoken words fit cleanly
 * inside [maxLines] without Android's broken multi-line `TruncateAt.START` `...` glitch.
 */
internal fun fitSubtitleTailToLineLimit(
    text: String,
    maxLines: Int,
    measureLineCount: (String) -> Int
): String {
    val clean = text.trim()
    if (clean.isEmpty() || maxLines <= 0) return clean
    if (measureLineCount(clean) <= maxLines) return clean

    val words = clean.split(' ').filter { it.isNotEmpty() }
    if (words.size > 1) {
        // Binary search for the smallest starting word index whose trailing slice fits in maxLines.
        var lo = 1
        var hi = words.lastIndex
        var bestStart = words.lastIndex
        while (lo <= hi) {
            val mid = (lo + hi) ushr 1
            val candidate = words.subList(mid, words.size).joinToString(" ")
            if (measureLineCount(candidate) <= maxLines) {
                bestStart = mid
                hi = mid - 1
            } else {
                lo = mid + 1
            }
        }
        return words.subList(bestStart, words.size).joinToString(" ")
    }

    // Space-less script (e.g. continuous Chinese/Japanese): binary search character start.
    var lo = 1
    var hi = clean.lastIndex
    var bestStart = clean.lastIndex
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        val candidate = clean.substring(mid)
        if (measureLineCount(candidate) <= maxLines) {
            bestStart = mid
            hi = mid - 1
        } else {
            lo = mid + 1
        }
    }
    return clean.substring(bestStart)
}

/**
 * Determines whether the currently displayed subtitle should automatically fade/clear
 * because speech has been silent longer than [timeoutSec] seconds (or captioning is paused).
 */
fun shouldClearIdleSubtitle(
    nowElapsedMs: Long,
    lastCaptionActivityElapsedMs: Long,
    timeoutSec: Int,
    status: RecognitionStatus
): Boolean {
    if (status == RecognitionStatus.PAUSED || status == RecognitionStatus.IDLE) return true
    if (timeoutSec <= 0) return false
    if (lastCaptionActivityElapsedMs <= 0L) return false
    return (nowElapsedMs - lastCaptionActivityElapsedMs) >= timeoutSec * 1000L
}

internal enum class IdleTimerAction {
    /** Leave any currently scheduled fade-out countdown running untouched. */
    KEEP,
    /** Cancel any pending fade-out countdown. */
    CANCEL,
    /** Schedule (or reschedule) fade-out after [IdleSubtitleDecision.scheduleDelayMs]. */
    SCHEDULE,
    /** Trigger fade-out immediately (timeout already elapsed). */
    FADE_NOW
}

internal data class IdleSubtitleDecision(
    val shouldFadeIn: Boolean = false,
    val clearedForSilence: Boolean = false,
    val timerAction: IdleTimerAction = IdleTimerAction.KEEP,
    val scheduleDelayMs: Long = 0L
)

/**
 * Pure, deterministic state machine for broadcast auto-clear idle subtitles.
 *
 * Keyed strictly on spoken/translated subtitle text + utterance revision (never on
 * background RAM/CPU metrics or transient status flickers) so periodic overlay refreshes
 * cannot postpone or prevent the silence fade-out timer from firing.
 */
internal class IdleSubtitleTracker {
    var clearedForSilence: Boolean = false
        private set
    var lastActivityElapsedMs: Long = 0L
        private set
    private var lastContentKey: String = ""
    private var lastTimeoutSec: Int = -1

    fun reset() {
        clearedForSilence = false
        lastActivityElapsedMs = 0L
        lastContentKey = ""
        lastTimeoutSec = -1
    }

    fun onFadeOutCompleted() {
        clearedForSilence = true
    }

    fun onUpdate(
        hasRealSubtitle: Boolean,
        contentKey: String,
        timeoutSec: Int,
        status: RecognitionStatus,
        nowElapsedMs: Long
    ): IdleSubtitleDecision {
        val isPausedOrIdle = status == RecognitionStatus.PAUSED || status == RecognitionStatus.IDLE
        if (isPausedOrIdle) {
            clearedForSilence = true
            return IdleSubtitleDecision(
                shouldFadeIn = false,
                clearedForSilence = true,
                timerAction = IdleTimerAction.CANCEL
            )
        }

        if (!hasRealSubtitle) {
            clearedForSilence = false
            lastContentKey = ""
            lastTimeoutSec = timeoutSec
            return IdleSubtitleDecision(
                shouldFadeIn = false,
                clearedForSilence = false,
                timerAction = IdleTimerAction.CANCEL
            )
        }

        val subtitleChanged = contentKey != lastContentKey
        val timeoutChanged = timeoutSec != lastTimeoutSec

        if (subtitleChanged) {
            val wasCleared = clearedForSilence
            lastContentKey = contentKey
            lastActivityElapsedMs = nowElapsedMs
            lastTimeoutSec = timeoutSec
            clearedForSilence = false
            return if (timeoutSec > 0) {
                IdleSubtitleDecision(
                    shouldFadeIn = wasCleared,
                    clearedForSilence = false,
                    timerAction = IdleTimerAction.SCHEDULE,
                    scheduleDelayMs = timeoutSec * 1000L
                )
            } else {
                IdleSubtitleDecision(
                    shouldFadeIn = wasCleared,
                    clearedForSilence = false,
                    timerAction = IdleTimerAction.CANCEL
                )
            }
        }

        if (timeoutChanged) {
            lastTimeoutSec = timeoutSec
            if (timeoutSec <= 0) {
                val wasCleared = clearedForSilence
                clearedForSilence = false
                return IdleSubtitleDecision(
                    shouldFadeIn = wasCleared,
                    clearedForSilence = false,
                    timerAction = IdleTimerAction.CANCEL
                )
            }
            if (!clearedForSilence) {
                val elapsed = (nowElapsedMs - lastActivityElapsedMs).coerceAtLeast(0L)
                val remaining = timeoutSec * 1000L - elapsed
                return if (remaining <= 0L) {
                    IdleSubtitleDecision(
                        shouldFadeIn = false,
                        clearedForSilence = false,
                        timerAction = IdleTimerAction.FADE_NOW
                    )
                } else {
                    IdleSubtitleDecision(
                        shouldFadeIn = false,
                        clearedForSilence = false,
                        timerAction = IdleTimerAction.SCHEDULE,
                        scheduleDelayMs = remaining
                    )
                }
            }
        }

        return IdleSubtitleDecision(
            shouldFadeIn = false,
            clearedForSilence = clearedForSilence,
            timerAction = IdleTimerAction.KEEP
        )
    }
}
