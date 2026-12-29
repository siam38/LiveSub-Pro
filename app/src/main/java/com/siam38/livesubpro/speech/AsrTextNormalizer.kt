package com.siam38.livesubpro.speech

import java.util.Locale

/**
 * Normalizes ALL-CAPS Latin ASR output (produced by uppercase-vocabulary Sherpa-ONNX
 * Zipformer/Paraformer models such as `en-2023`, `bilingual-zh-en`, and `fr-2023`)
 * into natural sentence case.
 *
 * Design invariants:
 * - Only activates when the input contains at least 2 uppercase Latin letters and
 *   ZERO lowercase Latin letters — mixed-case engines (Whisper, Android Built-in)
 *   and pure CJK/non-Latin scripts pass through completely untouched.
 * - Deterministic word-by-word conversion keeps streaming partial prefixes stable
 *   so [PartialHypothesisStabilizer] never flickers backwards.
 * - Preserves standalone English pronoun `I` and its contractions (`I'm`, `I've`,
 *   `I'll`, `I'd`) as well as unambiguous acronyms (`AI`, `API`, `TV`, `OK`, `USA`,
 *   `UK`, etc.), while deliberately NOT capitalizing ambiguous common words (`us`,
 *   `it`, `am`, `or`, `in`, `no`, `id`).
 */
object AsrTextNormalizer {

    private val UNAMBIGUOUS_ACRONYMS: Set<String> = setOf(
        "AI", "API", "APK", "AR", "ATM", "BBC", "CEO", "CFO", "CNN", "CPU",
        "CSS", "CTO", "DIY", "DNA", "EU", "FAQ", "FBI", "FPS", "GB", "GIF", "GPS",
        "GPU", "HD", "HDMI", "HTML", "HTTP", "HTTPS", "IP", "JSON", "KB",
        "LED", "MB", "MP3", "MP4", "NASA", "NBA", "NFC", "NFL", "OK", "OLED", "OS",
        "PC", "PDF", "QR", "RAM", "RGB", "RPG", "SDK", "SEO", "SMS",
        "SQL", "SRT", "SSD", "TB", "TV", "UFC", "UHD", "UI", "UK", "UN", "URL",
        "USA", "USB", "UX", "VIP", "VPN", "VR", "WIFI", "XML", "4K", "8K", "3D",
        "2D", "5G", "4G"
    )

    private val SENTENCE_ENDERS: Set<Char> = setOf('.', '?', '!', '。', '？', '！', '\n')

    private val I_CONTRACTION_PREFIXES: Set<String> = setOf(
        "I", "I'M", "I'VE", "I'LL", "I'D"
    )

    /**
     * Converts ALL-CAPS Latin ASR text into clean sentence case; returns [input]
     * unchanged if it already contains lowercase Latin letters or has no Latin runs.
     */
    fun normalizeAllCapsAsr(input: String): String {
        if (input.length < 2) return input

        var upperLatin = 0
        for (ch in input) {
            if (isLatinLetter(ch)) {
                if (ch.isLowerCase()) {
                    // Fast exit: already has natural casing.
                    return input
                } else if (ch.isUpperCase()) {
                    upperLatin++
                }
            }
        }
        if (upperLatin < 2) return input

        // Purely uppercase Latin (possibly interleaved with CJK/digits/punctuation).
        // Walk token-by-token so punctuation, spacing, and CJK segments stay exact.
        val out = StringBuilder(input.length)
        var capitalizeNextWord = true
        var i = 0
        val n = input.length

        while (i < n) {
            val ch = input[i]
            if (isLatinWordStart(ch)) {
                val start = i
                i++
                while (i < n && isLatinWordPart(input[i], input, i)) {
                    i++
                }
                val rawToken = input.substring(start, i)
                val formatted = formatUpperToken(rawToken, capitalizeNextWord)
                out.append(formatted)
                capitalizeNextWord = false
            } else {
                out.append(ch)
                if (ch in SENTENCE_ENDERS) {
                    capitalizeNextWord = true
                }
                i++
            }
        }

        return out.toString()
    }

    private fun formatUpperToken(token: String, sentenceStart: Boolean): String {
        val upper = token.uppercase(Locale.US).replace('’', '\'')
        if (upper in UNAMBIGUOUS_ACRONYMS) return upper
        if (upper in I_CONTRACTION_PREFIXES) {
            return if (upper.length == 1) "I" else "I" + upper.substring(1).lowercase(Locale.US)
        }
        // Handle hyphenated words like "ON-DEVICE" or "REAL-TIME" cleanly.
        if ('-' in token) {
            val parts = token.split('-')
            return parts.mapIndexed { idx, part ->
                if (part.isEmpty()) ""
                else formatSinglePart(part, sentenceStart && idx == 0)
            }.joinToString("-")
        }
        return formatSinglePart(token, sentenceStart)
    }

    private fun formatSinglePart(part: String, capitalizeFirst: Boolean): String {
        val upper = part.uppercase(Locale.US).replace('’', '\'')
        if (upper in UNAMBIGUOUS_ACRONYMS) return upper
        if (upper in I_CONTRACTION_PREFIXES) {
            return if (upper.length == 1) "I" else "I" + upper.substring(1).lowercase(Locale.US)
        }
        val lower = part.lowercase(Locale.US)
        if (!capitalizeFirst) return lower
        val firstLetterIdx = lower.indexOfFirst { it.isLetter() }
        if (firstLetterIdx < 0) return lower
        return buildString(lower.length) {
            append(lower, 0, firstLetterIdx)
            append(lower[firstLetterIdx].uppercaseChar())
            if (firstLetterIdx + 1 < lower.length) {
                append(lower, firstLetterIdx + 1, lower.length)
            }
        }
    }

    private fun isLatinLetter(ch: Char): Boolean {
        return ch in 'A'..'Z' || ch in 'a'..'z' ||
            (ch.isLetter() && Character.UnicodeScript.of(ch.code) == Character.UnicodeScript.LATIN)
    }

    private fun isLatinWordStart(ch: Char): Boolean = isLatinLetter(ch) || ch.isDigit()

    private fun isLatinWordPart(ch: Char, full: String, idx: Int): Boolean {
        if (isLatinLetter(ch) || ch.isDigit()) return true
        // Keep internal apostrophes ("I'M", "DON'T") and hyphens ("REAL-TIME") attached to the word.
        if ((ch == '\'' || ch == '’' || ch == '-') && idx + 1 < full.length && isLatinLetter(full[idx + 1])) {
            return true
        }
        return false
    }
}
