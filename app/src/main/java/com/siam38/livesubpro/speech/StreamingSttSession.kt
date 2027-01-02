package com.siam38.livesubpro.speech

data class SttFeedResult(
    val text: String,
    val accepted: Boolean
)

interface StreamingSttSession {
    /** Conditioned RMS energy from the most recent audio frame (used to detect silent system audio). */
    val lastConditionedRms: Float get() = 0f

    fun feed(pcm: ByteArray, length: Int = pcm.size): SttFeedResult

    fun feedShorts(pcm: ShortArray, count: Int = pcm.size): SttFeedResult {
        val n = count.coerceIn(0, pcm.size)
        val bytes = ByteArray(n * 2)
        var j = 0
        for (i in 0 until n) {
            val s = pcm[i].toInt()
            bytes[j] = (s and 0xFF).toByte()
            bytes[j + 1] = ((s shr 8) and 0xFF).toByte()
            j += 2
        }
        return feed(bytes, bytes.size)
    }

    /**
     * Multi-event variant of [feedShorts]. Backends such as TinyASR can emit both a committed
     * sentence and a new partial hypothesis from a single audio chunk; single-event backends
     * inherit the default one-element wrapper around [feedShorts].
     */
    fun feedEvents(pcm: ShortArray, count: Int = pcm.size): List<SttFeedResult> =
        listOf(feedShorts(pcm, count))

    fun resetStream() {}
    fun finish(): String

    /** Multi-event variant of [finish] for backends that may flush multiple finalized segments. */
    fun finishEvents(): List<String> = listOf(finish()).filter { it.isNotBlank() }

    fun close()
}

interface StreamingSttClient {
    suspend fun openSession(languageCode: String, sampleRate: Int): StreamingSttSession?
}
