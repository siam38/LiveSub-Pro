package com.siam38.livesubpro.speech

/**
 * Cleans and stabilizes streaming transducer hypotheses:
 * - Suppresses acoustic repetition loops (consecutive 1..3 word n-grams, repeated CJK chars,
 *   and repeated 2..4 char CJK phrases).
 * - Suppresses single-frame 1..2 char trailing-drop jitter by holding the prior hypothesis
 *   for one confirmation frame before accepting a retraction.
 * - Detects natural clause boundaries, growth milestones, or substantial revisions during
 *   long utterances so early preview translations can be dispatched promptly.
 */
class PartialHypothesisStabilizer(
    private val earlyTranslateIntervalMs: Long = 950L,
    private val minCharsForEarlyTranslate: Int = 14,
    private val minDeltaCharsForNextPreview: Int = 10
) {
    private var lastStablePartial: String = ""
    private var pendingDropCandidate: String? = null
    private var lastPreviewTranslatedText: String = ""
    private var lastPreviewTranslateTimeMs: Long = 0L

    @Synchronized
    fun resetUtterance() {
        lastStablePartial = ""
        pendingDropCandidate = null
        lastPreviewTranslatedText = ""
        lastPreviewTranslateTimeMs = 0L
    }

    /**
     * Cleans a final transcript segment (collapses repetition loops, whitespace, and ALL-CAPS ASR).
     */
    @Synchronized
    fun cleanFinal(rawText: String): String {
        val cleaned = AsrTextNormalizer.normalizeAllCapsAsr(
            collapseRepetitionLoops(normalizeWhitespace(rawText))
        )
        resetUtterance()
        return cleaned
    }

    /**
     * Stabilizes an incremental partial hypothesis.
     */
    @Synchronized
    fun stabilizePartial(rawText: String): String {
        val normalized = AsrTextNormalizer.normalizeAllCapsAsr(
            collapseRepetitionLoops(normalizeWhitespace(rawText))
        )
        if (normalized.isEmpty()) return ""

        val prev = lastStablePartial
        if (prev.isNotEmpty() && normalized != prev) {
            val lcp = longestCommonPrefix(prev, normalized)
            val isSmallTrailingDrop =
                normalized.length < prev.length &&
                    prev.length - normalized.length <= 2 &&
                    lcp.length >= 6 &&
                    prev.startsWith(normalized)

            if (isSmallTrailingDrop) {
                // Hold the slightly longer previous hypothesis for 1 frame so transient
                // 1-2 char frame-edge drops don't visibly flicker backwards.
                if (pendingDropCandidate == normalized) {
                    pendingDropCandidate = null
                    lastStablePartial = normalized
                    return normalized
                }
                pendingDropCandidate = normalized
                return prev
            }
        }

        pendingDropCandidate = null
        lastStablePartial = normalized
        return normalized
    }

    /**
     * Determines whether an in-progress partial utterance has reached a meaningful clause,
     * length milestone, or substantial revision that merits a debounced preview translation.
     */
    @Synchronized
    fun shouldDispatchEarlyTranslation(stabilizedPartial: String, nowMs: Long): Boolean {
        val text = stabilizedPartial.trim()
        if (text.isEmpty() || text == lastPreviewTranslatedText) return false

        val elapsed = nowMs - lastPreviewTranslateTimeMs
        if (lastPreviewTranslateTimeMs > 0L && elapsed < earlyTranslateIntervalMs) {
            return false
        }

        val wordCount = countSemanticUnits(text)
        val endsAtClause = CLAUSE_DELIMITERS.any { text.endsWith(it) }
        val deltaChars = text.length - lastPreviewTranslatedText.length
        val revisedSubstantially = if (lastPreviewTranslatedText.isNotEmpty()) {
            val lcpLen = longestCommonPrefix(lastPreviewTranslatedText, text).length
            lcpLen < (lastPreviewTranslatedText.length * 0.65f) && wordCount >= 3
        } else {
            false
        }

        val meetsInitialThreshold = lastPreviewTranslatedText.isEmpty() &&
            (wordCount >= 4 || text.length >= minCharsForEarlyTranslate || (endsAtClause && wordCount >= 2))

        val meetsIncrementalThreshold = lastPreviewTranslatedText.isNotEmpty() &&
            (deltaChars >= minDeltaCharsForNextPreview || (endsAtClause && deltaChars >= 4) || revisedSubstantially)

        if (meetsInitialThreshold || meetsIncrementalThreshold) {
            lastPreviewTranslatedText = text
            lastPreviewTranslateTimeMs = nowMs
            return true
        }
        return false
    }

    companion object {
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        // Collapses 3+ identical consecutive words: "the the the" -> "the"
        private val REPEATED_WORD_REGEX = Regex(
            pattern = "(?<!\\p{L})(\\p{L}+)(?:\\s+\\1){2,}(?!\\p{L})",
            options = setOf(RegexOption.IGNORE_CASE)
        )
        // Collapses 3+ identical consecutive 2-word phrases: "thank you thank you thank you" -> "thank you"
        private val REPEATED_BIGRAM_REGEX = Regex(
            pattern = "(?<!\\p{L})(\\p{L}+\\s+\\p{L}+)(?:\\s+\\1){2,}(?!\\p{L})",
            options = setOf(RegexOption.IGNORE_CASE)
        )
        // Collapses 3+ identical consecutive 3-word phrases: "going to the going to the going to the" -> "going to the"
        private val REPEATED_TRIGRAM_REGEX = Regex(
            pattern = "(?<!\\p{L})(\\p{L}+\\s+\\p{L}+\\s+\\p{L}+)(?:\\s+\\1){2,}(?!\\p{L})",
            options = setOf(RegexOption.IGNORE_CASE)
        )
        // Collapses 4+ identical consecutive CJK characters: "啊啊啊啊" -> "啊"
        private val REPEATED_CHAR_REGEX = Regex("([\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsHangul}])\\1{3,}")
        // Collapses 3+ identical consecutive 2..4 char CJK phrases: "我觉得我觉得我觉得" -> "我觉得"
        private val REPEATED_CJK_PHRASE_REGEX = Regex("([\\p{IsHan}\\p{IsHiragana}\\p{IsKatakana}\\p{IsHangul}]{2,4})\\1{2,}")

        private val CLAUSE_DELIMITERS = charArrayOf(
            ',', ';', ':', '.', '?', '!', '，', '。', '？', '！', '、', '；'
        )

        fun normalizeWhitespace(input: String): String {
            return input.replace(MULTI_SPACE_REGEX, " ").trim()
        }

        fun collapseRepetitionLoops(input: String): String {
            if (input.length < 4) return input
            var out = input
            out = REPEATED_CHAR_REGEX.replace(out, "$1")
            out = REPEATED_CJK_PHRASE_REGEX.replace(out, "$1")
            out = REPEATED_TRIGRAM_REGEX.replace(out, "$1")
            out = REPEATED_BIGRAM_REGEX.replace(out, "$1")
            out = REPEATED_WORD_REGEX.replace(out, "$1")
            return out.trim()
        }

        fun countSemanticUnits(text: String): Int {
            var cjkCount = 0
            for (ch in text) {
                if (Character.UnicodeScript.of(ch.code) in CJK_SCRIPTS) {
                    cjkCount++
                }
            }
            val spaceSeparatedWords = text.split(' ').count { it.isNotBlank() }
            // Every ~2 CJK characters approximates 1 spoken word
            return maxOf(spaceSeparatedWords, (cjkCount + 1) / 2)
        }

        private fun longestCommonPrefix(a: String, b: String): String {
            val minLen = minOf(a.length, b.length)
            var i = 0
            while (i < minLen && a[i] == b[i]) {
                i++
            }
            return a.substring(0, i)
        }

        private val CJK_SCRIPTS = setOf(
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            Character.UnicodeScript.HANGUL
        )
    }
}
