package com.siam38.livesubpro.speech

import com.squareup.moshi.JsonReader
import okio.Buffer

/**
 * Pure-Kotlin, reflection-free JSON event parser for TinyASR's `tinyasr_session_push` and
 * `tinyasr_session_finish` output arrays.
 *
 * Uses Moshi's streaming [JsonReader] so it runs identically on Android (including R8-minified
 * release builds) and JVM unit tests with zero Android `org.json` stub issues.
 *
 * Correctly honors TinyASR's `"join": true` flag on words (essential for Chinese characters,
 * Khmer syllables, and attached punctuation/newlines so text never receives spurious spaces).
 */
object TinyAsrEventParser {

    internal data class TinyAsrWord(
        val text: String,
        val join: Boolean = false
    )

    /**
     * Parses a TinyASR JSON event array into ordered [SttFeedResult] events:
     * - `"commit"` / `"replace"` -> `SttFeedResult(text, accepted = true)`
     * - `"partial"` (`open` + `tail`) -> `SttFeedResult(text, accepted = false)`
     * - `"eou"` and empty events -> skipped
     */
    fun parsePushEvents(json: String?): List<SttFeedResult> {
        if (json.isNullOrBlank()) return emptyList()
        val trimmed = json.trim()
        if (trimmed == "[]" || !trimmed.startsWith("[")) return emptyList()

        val results = mutableListOf<SttFeedResult>()
        val buffer = Buffer().writeUtf8(trimmed)
        val reader = JsonReader.of(buffer)
        reader.isLenient = true

        try {
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                    reader.skipValue()
                    continue
                }
                parseSingleEvent(reader)?.let { results.add(it) }
            }
            reader.endArray()
        } catch (_: Throwable) {
            // Defensive: malformed/truncated JSON never crashes the live audio thread.
        } finally {
            try { reader.close() } catch (_: Throwable) {}
        }
        return results
    }

    /**
     * Extracts finalized text segments from `tinyasr_session_finish`.
     * Prefers explicit `commit`/`replace` events; falls back to any trailing `partial`
     * if the session stopped before committing its final words.
     */
    fun parseFinishEvents(json: String?): List<String> {
        val events = parsePushEvents(json)
        if (events.isEmpty()) return emptyList()
        val committed = events.filter { it.accepted && it.text.isNotBlank() }.map { it.text }
        if (committed.isNotEmpty()) return committed
        return events.filter { !it.accepted && it.text.isNotBlank() }.map { it.text }
    }

    internal fun assembleWords(words: List<TinyAsrWord>): String {
        if (words.isEmpty()) return ""
        val sb = StringBuilder()
        for (word in words) {
            val token = word.text
            if (token.isEmpty()) continue
            if (token == "\n" || token == "\n\n") {
                if (sb.isNotEmpty() && !sb.endsWith("\n")) {
                    sb.append(' ')
                }
                continue
            }
            if (sb.isEmpty()) {
                sb.append(token)
            } else if (word.join || sb.endsWith(" ") || sb.endsWith("\n")) {
                sb.append(token)
            } else {
                sb.append(' ').append(token)
            }
        }
        return sb.toString().trim()
    }

    private fun parseSingleEvent(reader: JsonReader): SttFeedResult? {
        var type = ""
        var words: List<TinyAsrWord> = emptyList()
        var openWords: List<TinyAsrWord> = emptyList()
        var tailWords: List<TinyAsrWord> = emptyList()

        reader.beginObject()
        while (reader.hasNext()) {
            when (reader.nextName()) {
                "type" -> type = if (reader.peek() == JsonReader.Token.STRING) reader.nextString() else {
                    reader.skipValue(); ""
                }
                "words" -> words = readWordArray(reader)
                "open" -> openWords = readWordArray(reader)
                "tail" -> tailWords = readWordArray(reader)
                else -> reader.skipValue()
            }
        }
        reader.endObject()

        return when (type) {
            "commit", "replace" -> {
                val text = assembleWords(words)
                if (text.isNotEmpty()) SttFeedResult(text, accepted = true) else null
            }
            "partial" -> {
                val combined = if (tailWords.isEmpty()) {
                    openWords
                } else if (openWords.isEmpty()) {
                    tailWords
                } else {
                    ArrayList<TinyAsrWord>(openWords.size + tailWords.size).apply {
                        addAll(openWords)
                        addAll(tailWords)
                    }
                }
                val text = assembleWords(combined)
                if (text.isNotEmpty()) SttFeedResult(text, accepted = false) else null
            }
            else -> null
        }
    }

    private fun readWordArray(reader: JsonReader): List<TinyAsrWord> {
        if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
            reader.skipValue()
            return emptyList()
        }
        val list = mutableListOf<TinyAsrWord>()
        reader.beginArray()
        while (reader.hasNext()) {
            if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                reader.skipValue()
                continue
            }
            var text = ""
            var join = false
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "text" -> text = if (reader.peek() == JsonReader.Token.STRING) reader.nextString() else {
                        reader.skipValue(); ""
                    }
                    "join" -> join = if (reader.peek() == JsonReader.Token.BOOLEAN) reader.nextBoolean() else {
                        reader.skipValue(); false
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()
            if (text.isNotEmpty()) {
                list.add(TinyAsrWord(text = text, join = join))
            }
        }
        reader.endArray()
        return list
    }
}
