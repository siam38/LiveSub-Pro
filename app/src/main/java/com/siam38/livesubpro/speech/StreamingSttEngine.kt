package com.siam38.livesubpro.speech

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
import com.siam38.livesubpro.settings.AudioSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Continuous, low-latency speech-to-text engine backed by a live
 * [StreamingSttSession]. Reads 16 kHz mono PCM16 directly into a reusable
 * [ShortArray] from either the mic or MediaProjection system-audio capture
 * and feeds ~100 ms chunks straight into the active on-device ASR engine, emitting partial results
 * as they evolve and final segments on silence/max-length boundaries.
 *
 * Threading invariant: [captureLoop] is the SOLE owner of native [StreamingSttSession]
 * calls (`feedEvents`, `resetStream`, `finishEvents`, `close`) and `AudioRecord.release()`,
 * guaranteeing zero JNI use-after-free races on stop.
 */
class StreamingSttEngine(
    private val context: Context,
    private val audioSource: AudioSource,
    private val mediaProjection: MediaProjection?,
    private val languageCode: String,
    private val sttClient: StreamingSttClient,
    private val scope: CoroutineScope,
    private val onResult: (SpeechResult) -> Unit,
    private val onError: (String?) -> Unit = {},
    private val ownsProjection: Boolean = true,
    private val onAudioLevel: (Float) -> Unit = {}
) : SpeechEngine {

    private val statusMutable = MutableStateFlow(RecognitionStatus.IDLE)
    val status: StateFlow<RecognitionStatus> = statusMutable

    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var startJob: Job? = null
    @Volatile private var captureJob: Job? = null
    @Volatile private var projectionCallback: MediaProjection.Callback? = null

    @Volatile private var running = false
    @Volatile private var paused = false
    @Volatile private var needsStreamReset = false
    @Volatile private var hasActiveError = false
    @Volatile private var terminalStatus: RecognitionStatus = RecognitionStatus.IDLE

    override fun start() {
        if (running) return
        running = true
        paused = false
        needsStreamReset = false
        terminalStatus = RecognitionStatus.IDLE
        startJob = scope.launch(Dispatchers.IO) { startInternal() }
    }

    override fun stop() {
        stopInternal(RecognitionStatus.IDLE)
    }

    override suspend fun stopAndJoin() {
        stopInternal(RecognitionStatus.IDLE)
        withContext(NonCancellable) {
            val sJob = startJob
            startJob = null
            try { sJob?.join() } catch (_: Throwable) {}
            // Read captureJob strictly AFTER startJob completes so a just-launched captureLoop is never missed.
            val cJob = captureJob
            captureJob = null
            try { cJob?.join() } catch (_: Throwable) {}
        }
    }

    private fun stopInternal(finalStatus: RecognitionStatus) {
        terminalStatus = finalStatus
        running = false
        paused = false
        // Unblock any blocking AudioRecord.read() first; captureLoop's finally block
        // will cleanly flush/close the native Sherpa session and release AudioRecord.
        try { audioRecord?.stop() } catch (_: Throwable) {}
        startJob?.cancel()
        captureJob?.cancel()
        if (ownsProjection && audioSource == AudioSource.SYSTEM) {
            releaseProjection()
        }
        statusMutable.value = finalStatus
    }

    override fun pause() {
        if (!running || paused) return
        paused = true
        needsStreamReset = true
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
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to restart AudioRecord on resume", t)
        }
        statusMutable.value = RecognitionStatus.LISTENING
    }

    private fun reportError(msg: String?) {
        if (msg == null) {
            if (hasActiveError) {
                hasActiveError = false
                onError(null)
            }
        } else {
            hasActiveError = true
            onError(msg)
        }
    }

    private fun releaseProjection() {
        val cb = projectionCallback
        projectionCallback = null
        if (cb != null) {
            try { mediaProjection?.unregisterCallback(cb) } catch (_: Throwable) {}
        }
        try { mediaProjection?.stop() } catch (_: Throwable) {}
    }

    private suspend fun startInternal() {
        val localSession = try {
            sttClient.openSession(languageCode, SAMPLE_RATE)
        } catch (ce: CancellationException) {
            running = false
            throw ce
        }

        // If stop() was called while Sherpa was loading (~1-3s), close immediately.
        if (!running) {
            localSession?.close()
            return
        }

        if (localSession == null) {
            reportError(
                "No on-device model installed for '$languageCode'. " +
                    "Open the Models tab to download one."
            )
            statusMutable.value = RecognitionStatus.ERROR
            running = false
            return
        }

        if (ownsProjection && audioSource == AudioSource.SYSTEM && mediaProjection != null) {
            val cb = object : MediaProjection.Callback() {
                override fun onStop() {
                    if (running) {
                        Log.w(TAG, "MediaProjection stopped externally")
                        reportError("System audio capture ended. Tap Start to resume.")
                        stopInternal(RecognitionStatus.ERROR)
                    }
                }
            }
            projectionCallback = cb
            try {
                mediaProjection.registerCallback(cb, Handler(Looper.getMainLooper()))
            } catch (_: Throwable) {}
        }

        val record = try {
            buildAudioRecord()
        } catch (t: Throwable) {
            Log.e(TAG, "buildAudioRecord failed", t)
            reportError("Audio capture failed: ${t.message ?: t::class.java.simpleName}")
            statusMutable.value = RecognitionStatus.ERROR
            localSession.close()
            if (ownsProjection && audioSource == AudioSource.SYSTEM) releaseProjection()
            running = false
            return
        }

        if (record == null || record.state != AudioRecord.STATE_INITIALIZED) {
            if (!hasActiveError) {
                reportError(
                    if (audioSource == AudioSource.SYSTEM)
                        "System audio capture failed to initialize"
                    else
                        "Microphone capture failed to initialize"
                )
            }
            statusMutable.value = RecognitionStatus.ERROR
            try { record?.release() } catch (_: Throwable) {}
            localSession.close()
            if (ownsProjection && audioSource == AudioSource.SYSTEM) releaseProjection()
            running = false
            return
        }

        if (!running) {
            try { record.release() } catch (_: Throwable) {}
            localSession.close()
            return
        }

        audioRecord = record

        try {
            record.startRecording()
        } catch (t: Throwable) {
            Log.e(TAG, "startRecording failed", t)
            reportError("Audio capture failed to start: ${t.message ?: t::class.java.simpleName}")
            statusMutable.value = RecognitionStatus.ERROR
            try { record.release() } catch (_: Throwable) {}
            audioRecord = null
            localSession.close()
            if (ownsProjection && audioSource == AudioSource.SYSTEM) releaseProjection()
            running = false
            return
        }

        if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
            reportError("Audio capture did not start")
            statusMutable.value = RecognitionStatus.ERROR
            try { record.release() } catch (_: Throwable) {}
            audioRecord = null
            localSession.close()
            if (ownsProjection && audioSource == AudioSource.SYSTEM) releaseProjection()
            running = false
            return
        }

        statusMutable.value = RecognitionStatus.LISTENING
        reportError(null)

        captureJob = scope.launch(Dispatchers.Default) { captureLoop(record, localSession) }
    }

    private suspend fun CoroutineScope.captureLoop(record: AudioRecord, localSession: StreamingSttSession) {
        val shortBuffer = ShortArray(CHUNK_SAMPLES)
        var silentChunkStreak = 0
        var lastEmittedPartial = ""
        var sawAnyAudioEver = false
        var lastSpeechAtMs = 0L

        try {
            while (isActive && running) {
                if (paused) {
                    delay(100)
                    continue
                }

                if (needsStreamReset) {
                    needsStreamReset = false
                    localSession.resetStream()
                    lastEmittedPartial = ""
                }

                val read = try {
                    record.read(shortBuffer, 0, shortBuffer.size)
                } catch (t: Throwable) {
                    if (!running) break
                    Log.w(TAG, "AudioRecord.read threw", t)
                    reportError("Audio capture read failed")
                    statusMutable.value = RecognitionStatus.ERROR
                    delay(400)
                    continue
                }

                if (!running) break
                if (paused) {
                    onAudioLevel(0f)
                    continue
                }

                if (read <= 0) {
                    if (read < 0) {
                        Log.w(TAG, "AudioRecord.read returned $read")
                        delay(100)
                    }
                    continue
                }

                val avgAbs = averageAbsAmplitude(shortBuffer, read)
                val isSilentRaw = avgAbs < SILENCE_AVERAGE_ABS_THRESHOLD

                val events = localSession.feedEvents(shortBuffer, read)
                val conditionedRms = localSession.lastConditionedRms
                val normalizedLevel = maxOf(conditionedRms / 0.16f, avgAbs / 2400f).coerceIn(0f, 1f)
                onAudioLevel(normalizedLevel)
                val hasAnyText = events.any { it.text.isNotBlank() }
                val isSilent = isSilentRaw && conditionedRms < CONDITIONED_SILENCE_RMS && !hasAnyText

                if (isSilent) {
                    silentChunkStreak += 1
                    if (audioSource == AudioSource.SYSTEM &&
                        !sawAnyAudioEver &&
                        silentChunkStreak >= SILENT_CHUNKS_BEFORE_SYSTEM_HINT
                    ) {
                        reportError(NO_CAPTURABLE_AUDIO_MESSAGE)
                    }
                } else {
                    silentChunkStreak = 0
                    sawAnyAudioEver = true
                    lastSpeechAtMs = SystemClock.elapsedRealtime()
                    reportError(null)
                }

                for (result in events) {
                    if (result.accepted) {
                        // Engine hit a silence/EOU/max-segment boundary and emitted a finalized cue.
                        if (result.text.isNotBlank()) {
                            onResult(
                                SpeechResult(
                                    result.text,
                                    isFinal = true,
                                    segmentEndMs = lastSpeechAtMs.takeIf { it > 0 }
                                )
                            )
                            lastEmittedPartial = ""
                        }
                    } else if (result.text.isNotBlank() && result.text != lastEmittedPartial) {
                        onResult(SpeechResult(result.text, isFinal = false))
                        lastEmittedPartial = result.text
                    }
                }

                if (!paused && running && statusMutable.value != RecognitionStatus.LISTENING) {
                    statusMutable.value = RecognitionStatus.LISTENING
                }
            }
        } finally {
            // Single-owner teardown: flush remainder, close native session, release AudioRecord.
            try {
                if (terminalStatus == RecognitionStatus.IDLE) {
                    for (remainder in localSession.finishEvents()) {
                        if (remainder.isNotBlank()) {
                            onResult(SpeechResult(remainder, isFinal = true))
                        }
                    }
                }
            } catch (_: Throwable) {}
            try { localSession.close() } catch (_: Throwable) {}
            try { record.stop() } catch (_: Throwable) {}
            try { record.release() } catch (_: Throwable) {}
            if (audioRecord === record) {
                audioRecord = null
            }
            statusMutable.value = terminalStatus
        }
    }

    private fun buildAudioRecord(): AudioRecord? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            reportError("Microphone permission is required for audio capture. Allow it and try again.")
            return null
        }

        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_BYTES * 8)

        return when (audioSource) {
            AudioSource.SYSTEM -> {
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    reportError("System audio capture requires Android 10 (API 29) or newer. Please switch to Microphone mode.")
                    return null
                }
                val projection = mediaProjection
                    ?: run {
                        reportError("MediaProjection not available for system audio")
                        return null
                    }
                val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                    .build()
                AudioRecord.Builder()
                    .setAudioPlaybackCaptureConfig(config)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            }
            AudioSource.MIC -> {
                AudioRecord.Builder()
                    .setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                    .setAudioFormat(format)
                    .setBufferSizeInBytes(minBuf)
                    .build()
            }
        }
    }

    companion object {
        private const val TAG = "StreamingSttEngine"
        private const val SAMPLE_RATE = 16_000
        /** ~100 ms at 16 kHz mono 16-bit = 1600 samples (3200 bytes). */
        private const val CHUNK_SAMPLES = 1600
        private const val CHUNK_BYTES = CHUNK_SAMPLES * 2
        private const val SILENCE_AVERAGE_ABS_THRESHOLD = 90
        private const val CONDITIONED_SILENCE_RMS = 0.008f
        private const val SILENT_CHUNKS_BEFORE_SYSTEM_HINT = 30 // ~3s of silence
        private const val NO_CAPTURABLE_AUDIO_MESSAGE =
            "No capturable system audio yet. Play unmuted media in an app that allows audio capture."

        internal fun averageAbsAmplitude(pcmSamples: ShortArray, count: Int): Int {
            val end = minOf(count, pcmSamples.size)
            if (end <= 0) return 0
            var sum = 0L
            for (i in 0 until end) {
                sum += abs(pcmSamples[i].toInt())
            }
            return (sum / end).toInt()
        }
    }
}
