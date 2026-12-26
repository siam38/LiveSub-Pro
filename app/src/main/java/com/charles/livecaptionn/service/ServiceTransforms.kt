package com.charles.livecaptionn.service

/**
 * Pure functions extracted from [CaptionForegroundService] for testability.
 *
 * These transforms drive the core captioning pipeline: recording incoming
 * transcript lines, pairing them with translations, and rendering the
 * overlay subtitle cues.
 */

/** Maximum number of transcript lines kept in the scroll-back buffer. */
internal const val MAX_TRANSCRIPT_LINES = 30

private val MULTI_SPACE_REGEX = Regex("\\s+")

/**
 * Record a new STT result into the transcript line list.
 *
 * Open/closed state is driven solely by [isFinal] (the recognizer's own
 * segment boundary), never by whether a translation has landed yet — a
 * translation landing must not cause the next partial of the same
 * utterance to be appended as a duplicate line.
 */
internal fun recordTranscriptResult(
    lines: List<CaptionRuntimeLine>,
    originalText: String,
    isFinal: Boolean,
    newLineId: Long
): List<CaptionRuntimeLine> {
    if (originalText.isBlank()) return lines
    val last = lines.lastOrNull()
    val lastIsOpen = last != null && !last.isFinal

    if (lastIsOpen) {
        if (last!!.originalText == originalText && last.isFinal == isFinal) return lines
        val updatedLine = if (last.originalText == originalText) {
            last.copy(isFinal = isFinal)
        } else {
            CaptionRuntimeLine(id = newLineId, originalText = originalText, isFinal = isFinal)
        }
        return (lines.dropLast(1) + updatedLine).takeLast(MAX_TRANSCRIPT_LINES)
    }

    return (lines + CaptionRuntimeLine(id = newLineId, originalText = originalText, isFinal = isFinal))
        .takeLast(MAX_TRANSCRIPT_LINES)
}

/**
 * Pair a translated text with its matching transcript line by id. If the id
 * is no longer present (the line's text has since evolved past this
 * translation's snapshot), the result is considered stale and discarded.
 */
internal fun updateTranscriptTranslation(
    lines: List<CaptionRuntimeLine>,
    lineId: Long,
    translatedText: String
): List<CaptionRuntimeLine> {
    val existingIndex = lines.indexOfFirst { it.id == lineId }
    if (existingIndex < 0) return lines
    return lines.mapIndexed { index, line ->
        if (index == existingIndex) line.copy(translatedText = translatedText) else line
    }
}

/** The transcript line whose translation is currently on screen, if any. */
internal fun overlayCueLine(runtime: CaptionRuntimeState): CaptionRuntimeLine? =
    runtime.transcriptLines.lastOrNull { it.translatedText.isNotBlank() }

/**
 * Build the steady finalized subtitle cue for the overlay.
 */
internal fun overlayTranscriptText(runtime: CaptionRuntimeState): String {
    val translated = overlayCueLine(runtime)?.translatedText
        ?: runtime.translatedText.takeIf { runtime.transcriptLines.isEmpty() }
        ?: ""
    return translated.trim().replace(MULTI_SPACE_REGEX, " ")
}

/**
 * The original text paired with the on-screen finalized cue (bilingual mode).
 */
internal fun overlayOriginalText(runtime: CaptionRuntimeState): String =
    overlayCueLine(runtime)?.originalText?.trim()?.replace(MULTI_SPACE_REGEX, " ") ?: ""

/**
 * Returns the active in-progress partial utterance (not yet finalized/translated), if any.
 */
internal fun overlayActivePartialText(runtime: CaptionRuntimeState): String {
    val last = runtime.transcriptLines.lastOrNull() ?: return runtime.originalText.trim()
    if (!last.isFinal && last.translatedText.isBlank()) {
        return last.originalText.trim().replace(MULTI_SPACE_REGEX, " ")
    }
    return ""
}

/**
 * Effective subtitle cue for live overlay presentation:
 * - While a long utterance is still open (`!last.isFinal`) and has an early clause-boundary
 *   preview translation ([CaptionRuntimeState.previewTranslatedText]), surfaces that progressive
 *   preview on EVERY sentence (not just Sentence #1) so long continuous speech doesn't freeze.
 * - Otherwise holds the steady finalized cue from [overlayTranscriptText].
 */
internal fun overlayDisplayTranscriptText(runtime: CaptionRuntimeState): String {
    val preview = runtime.previewTranslatedText.trim().replace(MULTI_SPACE_REGEX, " ")
    val lastLine = runtime.transcriptLines.lastOrNull()
    val hasActiveOpenUtterance = lastLine == null || !lastLine.isFinal
    if (hasActiveOpenUtterance && preview.isNotBlank()) {
        return preview
    }
    val primary = overlayTranscriptText(runtime)
    if (primary.isNotBlank()) return primary
    return preview
}

/**
 * Effective original-language subtitle line for live overlay presentation:
 * - When an active clause preview is being displayed for an open utterance, pairs it with
 *   that utterance's live original text so bilingual lines stay synchronized.
 * - Otherwise returns the original text paired with the finalized cue, or the live partial
 *   before the first cue completes.
 */
internal fun overlayDisplayOriginalText(runtime: CaptionRuntimeState): String {
    val lastLine = runtime.transcriptLines.lastOrNull()
    if (lastLine != null && !lastLine.isFinal && runtime.previewTranslatedText.isNotBlank()) {
        return lastLine.originalText.trim().replace(MULTI_SPACE_REGEX, " ")
    }
    val paired = overlayOriginalText(runtime)
    if (paired.isNotBlank()) return paired
    return overlayActivePartialText(runtime)
}
