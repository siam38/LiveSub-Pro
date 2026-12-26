package com.charles.livecaptionn.speech

interface SpeechEngine {
    fun start()
    fun stop()
    suspend fun stopAndJoin() {
        stop()
    }
    fun pause()
    fun resume()
}
