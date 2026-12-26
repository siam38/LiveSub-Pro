package com.charles.livecaptionn.speech

data class SttFeedResult(
    val text: String,
    val accepted: Boolean
)

interface StreamingSttSession {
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

    fun resetStream() {}
    fun finish(): String
    fun close()
}

interface StreamingSttClient {
    suspend fun openSession(languageCode: String, sampleRate: Int): StreamingSttSession?
}
