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
    val showOriginal = ui.showOriginal && cleanOriginal.isNotBlank() && !isIdentical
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
