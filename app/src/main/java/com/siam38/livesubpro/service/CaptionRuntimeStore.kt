package com.siam38.livesubpro.service

import com.siam38.livesubpro.speech.RecognitionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CaptionRuntimeLine(
    val id: Long,
    val originalText: String,
    val translatedText: String = "",
    val isFinal: Boolean = false
)

data class CaptionRuntimeState(
    val originalText: String = "",
    val translatedText: String = "",
    val previewTranslatedText: String = "",
    val transcriptLines: List<CaptionRuntimeLine> = emptyList(),
    val status: RecognitionStatus = RecognitionStatus.IDLE,
    // Overall latency of the last final cue: from the end of the spoken
    // segment to the translated subtitle being ready to show (endpoint
    // wait + final transcription + translation + hand-off).
    val lastLatencyMs: Long? = null,
    val appRamMb: Long = 0,
    val deviceFreeMb: Long = 0,
    val appCpuPct: Int = -1,
    val running: Boolean = false,
    val paused: Boolean = false,
    val startedAtMs: Long = 0L,
    val lastError: String? = null
)

class CaptionRuntimeStore {
    private val mutable = MutableStateFlow(CaptionRuntimeState())
    val state: StateFlow<CaptionRuntimeState> = mutable.asStateFlow()

    // Kept separate from CaptionRuntimeState so ~10Hz live waveform meters never
    // trigger overlay redraws or unrelated MainUiState recompositions.
    private val audioLevelMutable = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = audioLevelMutable.asStateFlow()

    fun update(transform: (CaptionRuntimeState) -> CaptionRuntimeState) {
        mutable.update(transform)
    }

    fun updateAudioLevel(level: Float) {
        audioLevelMutable.value = level.coerceIn(0f, 1f)
    }
}
