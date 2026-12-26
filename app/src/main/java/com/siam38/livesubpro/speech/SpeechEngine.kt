package com.siam38.livesubpro.speech

interface SpeechEngine {
    fun start()
    fun stop()
    suspend fun stopAndJoin() {
        stop()
    }
    fun pause()
    fun resume()
}
