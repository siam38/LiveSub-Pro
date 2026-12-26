package com.charles.livecaptionn.speech

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import com.charles.livecaptionn.settings.AudioSource
import com.charles.livecaptionn.settings.SttBackend
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.abs

/**
 * Batch-chunk speech capture engine for Remote Whisper HTTP endpoints.
 * Supports both System Audio (`AudioPlaybackCapture`, API 29+) and Microphone.
 *
 * Decouples continuous audio capture from network uploads via a bounded [Channel]
 * so live audio is never dropped while waiting for Whisper HTTP responses, and
 * applies [AudioPreprocessor] DC-blocking + AGC before WAV encoding.
 */
class SystemAudioEngine(
    private val context: Context,
    private val audioSource: AudioSource,
    private val projection: MediaProjection?,
    private val sttUrl: String,
    private val languageCode: String?,
    private val sttBackend: SttBackend = SttBackend.REMOTE_WHISPER,
    private val scope: CoroutineScope,
    private val onResult: (SpeechResult) -> Unit,
    private val onSttError: (String?) -> Unit = {},
    private val ownsProjection: Boolean = true
) : SpeechEngine {

    private val statusMutable = MutableStateFlow(RecognitionStatus.IDLE)
    val status: StateFlow<RecognitionStatus> = statusMutable

    private val sttClient = WhisperSttClient()
    private val audioPreprocessor = AudioPreprocessor(sampleRate = SAMPLE_RATE)

    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var captureJob: Job? = null
    @Volatile private var uploadJob: Job? = null
    @Volatile private var uploadChannel: Channel<AudioChunk>? = null
    @Volatile private var projectionCallback: MediaProjection.Callback? = null
    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var terminalStatus = RecognitionStatus.IDLE

    private data class AudioChunk(val pcmData: ByteArray, val segmentEndMs: Long)

    override fun start() {
        if (running) return
        running = true
        paused = false
        terminalStatus = RecognitionStatus.IDLE
        startCapture()
    }

    override fun stop() {
        stopInternal(RecognitionStatus.IDLE)
    }

    override suspend fun stopAndJoin() {
        stopInternal(RecognitionStatus.IDLE)
        val cJob = captureJob
        val uJob = uploadJob
        captureJob = null
        uploadJob = null
        try { cJob?.join() } catch (_: Throwable) {}
        try { uJob?.join() } catch (_: Throwable) {}
    }

    private fun stopInternal(finalStatus: RecognitionStatus) {
        terminalStatus = finalStatus
        running = false
        paused = false
        try { audioRecord?.stop() } catch (_: Throwable) {}
        captureJob?.cancel()
        uploadChannel?.close()
        uploadChannel = null
        uploadJob?.cancel()
        if (ownsProjection && audioSource == AudioSource.SYSTEM) {
            releaseProjection()
        }
        statusMutable.value = finalStatus
    }

    override fun pause() {
        if (!running || paused) return
        paused = true
        try { audioRecord?.stop() } catch (_: Throwable) {}
        statusMutable.value = RecognitionStatus.PAUSED
    }

    override fun resume() {
        if (!running || !paused) return
        paused = false
        try {
            val rec = audioRecord
            if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED &&
                rec.recordingState != AudioRecord.RECORDSTATE_RECORDING
            ) {
                rec.startRecording()
            }
        } catch (_: Throwable) {}
        statusMutable.value = RecognitionStatus.LISTENING
    }

    private fun releaseProjection() {
        val cb = projectionCallback
        projectionCallback = null
        if (cb != null) {
            try { projection?.unregisterCallback(cb) } catch (_: Throwable) {}
        }
        try { projection?.stop() } catch (_: Throwable) {}
    }

    private fun startCapture() {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            onSttError("Microphone permission is required for audio capture. Allow it and try again.")
            stopInternal(RecognitionStatus.ERROR)
            return
        }

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val bufferSize = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(SAMPLE_RATE * 2)

        val record = try {
            when (audioSource) {
                AudioSource.SYSTEM -> {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                        onSttError("System audio capture requires Android 10 (API 29) or newer.")
                        stopInternal(RecognitionStatus.ERROR)
                        return
                    }
                    val mp = projection ?: run {
                        onSttError("MediaProjection not available for system audio")
                        stopInternal(RecognitionStatus.ERROR)
                        return
                    }
                    if (ownsProjection) {
                        val cb = object : MediaProjection.Callback() {
                            override fun onStop() {
                                if (running) {
                                    onSttError("System audio capture ended. Tap Start to resume.")
                                    stopInternal(RecognitionStatus.ERROR)
                                }
                            }
                        }
                        projectionCallback = cb
                        try {
                            mp.registerCallback(cb, Handler(Looper.getMainLooper()))
                        } catch (_: Throwable) {}
                    }
                    val config = AudioPlaybackCaptureConfiguration.Builder(mp)
                        .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                        .addMatchingUsage(AudioAttributes.USAGE_GAME)
                        .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                        .build()
                    AudioRecord.Builder()
                        .setAudioPlaybackCaptureConfig(config)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(bufferSize)
                        .build()
                }
                AudioSource.MIC -> {
                    AudioRecord.Builder()
                        .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                        .setAudioFormat(format)
                        .setBufferSizeInBytes(bufferSize)
                        .build()
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "AudioRecord build failed", t)
            onSttError("Audio capture failed: ${t.message ?: t::class.java.simpleName}")
            stopInternal(RecognitionStatus.ERROR)
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            Log.e(TAG, "AudioRecord failed to initialize")
            try { record.release() } catch (_: Throwable) {}
            onSttError("Audio capture failed to initialize")
            stopInternal(RecognitionStatus.ERROR)
            return
        }
        audioRecord = record

        try {
            record.startRecording()
        } catch (t: Throwable) {
            Log.e(TAG, "AudioRecord failed to start", t)
            try { record.release() } catch (_: Throwable) {}
            audioRecord = null
            onSttError("Audio capture failed to start")
            stopInternal(RecognitionStatus.ERROR)
            return
        }

        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            Log.e(TAG, "AudioRecord did not enter recording state")
            try { record.release() } catch (_: Throwable) {}
            audioRecord = null
            onSttError("Audio capture did not start")
            stopInternal(RecognitionStatus.ERROR)
            return
        }

        statusMutable.value = RecognitionStatus.LISTENING
        audioPreprocessor.reset()

        val channel = Channel<AudioChunk>(capacity = MAX_QUEUED_CHUNKS)
        uploadChannel = channel

        // Consumer coroutine: uploads queued chunks to Whisper without stalling capture.
        uploadJob = scope.launch(Dispatchers.IO) {
            for (chunk in channel) {
                if (!running) break
                statusMutable.value = RecognitionStatus.PROCESSING
                val conditionedPcm = audioPreprocessor.processPcm16Bytes(chunk.pcmData)
                val wavData = WavEncoder.encode(conditionedPcm, SAMPLE_RATE)
                val outcome = sttClient.transcribe(wavData, sttUrl, languageCode)
                if (!running) break
                val err = outcome.errorMessage
                if (err != null) {
                    onSttError(err)
                    statusMutable.value = RecognitionStatus.ERROR
                } else {
                    onSttError(null)
                    val transcript = outcome.text.trim()
                    if (transcript.isNotBlank()) {
                        val shouldSuppress = sttBackend == SttBackend.REMOTE_WHISPER &&
                            isLikelyHallucinatedTranscript(transcript)
                        if (shouldSuppress) {
                            Log.w(TAG, "Ignoring likely hallucinated transcript (len=${transcript.length})")
                        } else {
                            onResult(
                                SpeechResult(
                                    text = transcript,
                                    isFinal = true,
                                    segmentEndMs = chunk.segmentEndMs
                                )
                            )
                        }
                    }
                    if (!paused && running) {
                        statusMutable.value = RecognitionStatus.LISTENING
                    }
                }
            }
        }

        // Producer coroutine: continuously captures audio into chunks and sends to channel.
        captureJob = scope.launch(Dispatchers.Default) {
            val chunkSeconds = REMOTE_CHUNK_SECONDS
            val chunkBytes = SAMPLE_RATE * 2 * chunkSeconds
            val readBuffer = ByteArray(4096)
            var consecutiveSilentChunks = 0

            try {
                while (isActive && running) {
                    if (paused) {
                        delay(150)
                        continue
                    }

                    val pcmBuffer = ByteArrayOutputStream(chunkBytes)
                    val startTime = SystemClock.elapsedRealtime()
                    var readError: Int? = null

                    while (pcmBuffer.size() < chunkBytes && isActive && running && !paused) {
                        val read = record.read(readBuffer, 0, readBuffer.size)
                        when {
                            read > 0 -> pcmBuffer.write(readBuffer, 0, read)
                            read == 0 -> delay(20)
                            else -> {
                                readError = read
                                break
                            }
                        }
                        if (SystemClock.elapsedRealtime() - startTime > chunkSeconds * 1100L) break
                    }

                    if (!running) break

                    if (readError != null) {
                        Log.e(TAG, "AudioRecord read failed: $readError")
                        onSttError("Audio capture failed (AudioRecord $readError)")
                        statusMutable.value = RecognitionStatus.ERROR
                        delay(800)
                        continue
                    }

                    if (pcmBuffer.size() < SAMPLE_RATE) continue

                    val pcmData = pcmBuffer.toByteArray()
                    val averageAmplitude = averageAbsAmplitude(pcmData)
                    if (averageAmplitude < SILENCE_AVERAGE_ABS_THRESHOLD) {
                        consecutiveSilentChunks += 1
                        if (audioSource == AudioSource.SYSTEM && consecutiveSilentChunks >= SILENT_CHUNKS_BEFORE_HINT) {
                            onSttError(NO_CAPTURABLE_AUDIO_MESSAGE)
                        }
                        if (!paused && running) statusMutable.value = RecognitionStatus.LISTENING
                        continue
                    }

                    consecutiveSilentChunks = 0
                    val endMs = SystemClock.elapsedRealtime()
                    // Non-blocking enqueue; if network is severely backed up, drop oldest to stay live.
                    val offered = channel.trySend(AudioChunk(pcmData, endMs))
                    if (offered.isFailure) {
                        channel.tryReceive()
                        channel.trySend(AudioChunk(pcmData, endMs))
                    }
                }
            } finally {
                channel.close()
                try { record.stop() } catch (_: Throwable) {}
                try { record.release() } catch (_: Throwable) {}
                if (audioRecord === record) audioRecord = null
                statusMutable.value = terminalStatus
            }
        }
    }

    companion object {
        private const val TAG = "SystemAudioEngine"
        private const val SAMPLE_RATE = 16_000
        private const val REMOTE_CHUNK_SECONDS = 4
        private const val MAX_QUEUED_CHUNKS = 3
        private const val SILENCE_AVERAGE_ABS_THRESHOLD = 100
        private const val SILENT_CHUNKS_BEFORE_HINT = 2
        private const val NO_CAPTURABLE_AUDIO_MESSAGE =
            "No capturable system audio yet. Play unmuted media in an app that allows audio capture."

        internal fun averageAbsAmplitude(pcmData: ByteArray): Int {
            var sum = 0L
            var samples = 0
            var i = 0
            while (i + 1 < pcmData.size) {
                val low = pcmData[i].toInt() and 0xFF
                val high = pcmData[i + 1].toInt()
                val sample = (high shl 8) or low
                sum += abs(sample)
                samples += 1
                i += 2
            }
            return if (samples == 0) 0 else (sum / samples).toInt()
        }

        internal fun isLikelyHallucinatedTranscript(text: String): Boolean {
            val normalized = text.lowercase().filter { it.isLetterOrDigit() }
            if (normalized.isEmpty()) return true
            val hasCjk = normalized.any { ch ->
                Character.UnicodeScript.of(ch.code) in CJK_SCRIPTS
            }
            // Valid 1-2 character CJK phrases ("好的", "谢谢", "はい", "네") must not be suppressed.
            if (!hasCjk && normalized.length <= 2) return true
            if (isRepeatedPattern(normalized)) return true

            val words = text.lowercase()
                .split(Regex("\\s+"))
                .map { it.trim { ch -> !ch.isLetterOrDigit() } }
                .filter { it.isNotEmpty() }
            return words.size >= 4 && words.distinct().size == 1
        }

        internal fun isRepeatedPattern(value: String): Boolean {
            val maxUnit = (value.length / 3).coerceAtMost(12)
            for (unitSize in 1..maxUnit) {
                if (value.length % unitSize != 0) continue
                val unit = value.substring(0, unitSize)
                if (unit.repeat(value.length / unitSize) == value) return true
            }
            return false
        }

        private val CJK_SCRIPTS = setOf(
            Character.UnicodeScript.HAN,
            Character.UnicodeScript.HIRAGANA,
            Character.UnicodeScript.KATAKANA,
            Character.UnicodeScript.HANGUL
        )
    }
}
