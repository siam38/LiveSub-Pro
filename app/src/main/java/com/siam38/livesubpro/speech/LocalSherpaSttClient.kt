package com.siam38.livesubpro.speech

import android.util.Log
import com.k2fsa.sherpa.onnx.EndpointConfig
import com.k2fsa.sherpa.onnx.EndpointRule
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineParaformerModelConfig
import com.k2fsa.sherpa.onnx.OnlineRecognizer
import com.k2fsa.sherpa.onnx.OnlineRecognizerConfig
import com.k2fsa.sherpa.onnx.OnlineStream
import com.k2fsa.sherpa.onnx.OnlineToneCtcModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

// How fast a spoken segment is finalized into a subtitle cue. A cue is only
// translated once its segment ends (aside from early clause previews), so
// these two values control subtitle latency: PAUSE_SECONDS of trailing silence
// ends a segment at a natural phrase pause, and MAX_SEGMENT_SECONDS caps
// continuous speech (sherpa's own default is 20s).
internal object SherpaEndpointTuning {
    const val PAUSE_SECONDS = 0.85f
    const val MAX_SEGMENT_SECONDS = 9.5f

    fun pauseSecondsFor(sensitivity: String): Float = when (sensitivity.lowercase()) {
        "fast" -> 0.35f
        "balanced" -> 0.50f
        "accurate" -> 0.85f
        "relaxed" -> 1.00f
        "patient" -> 1.25f
        else -> PAUSE_SECONDS
    }

    fun maxSegmentSecondsFor(sensitivity: String): Float = when (sensitivity.lowercase()) {
        "fast" -> 5.5f
        "balanced" -> 7.0f
        "accurate" -> 9.5f
        "relaxed" -> 11.0f
        "patient" -> 13.0f
        else -> MAX_SEGMENT_SECONDS
    }
}

// Streaming recognition via sherpa-onnx. Picks the best installed model for
// the requested language from SherpaModelCatalog.
class LocalSherpaSttClient(private val store: SherpaModelStore) : StreamingSttClient {

    @Volatile private var recognizer: OnlineRecognizer? = null
    @Volatile private var recognizerModelId: String? = null
    @Volatile private var recognizerSampleRate: Int = 16_000
    @Volatile private var recognizerSensitivity: String = "accurate"
    @Volatile var endpointSensitivity: String = "accurate"
    @Volatile var enableAudioAgc: Boolean = true
    @Volatile var enableDcFilter: Boolean = true
    private val recognizerMutex = Mutex()

    override suspend fun openSession(languageCode: String, sampleRate: Int): StreamingSttSession? {
        val model = store.installedModelFor(languageCode) ?: return null
        val effectiveRate = sampleRate.coerceAtLeast(8_000)
        val sensitivity = endpointSensitivity
        return recognizerMutex.withLock {
            val rec = recognizerForLocked(model, effectiveRate, sensitivity) ?: return@withLock null
            try {
                SherpaStreamingSession(
                    recognizer = rec,
                    sampleRate = effectiveRate,
                    enableDcBlocker = enableDcFilter,
                    enableAgc = enableAudioAgc
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "openSession failed", t)
                null
            }
        }
    }

    /**
     * Releases the native ONNX Runtime recognizer when captioning stops so ~200 MB
     * of native heap buffers are not retained while the app sits idle.
     * Callers MUST finish/close active [SherpaStreamingSession] instances first.
     */
    suspend fun release() {
        recognizerMutex.withLock {
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        val existing = recognizer
        recognizer = null
        recognizerModelId = null
        if (existing != null) {
            try {
                existing.release()
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to release Sherpa recognizer", t)
            }
        }
    }

    private suspend fun recognizerForLocked(
        model: SherpaModel,
        sampleRate: Int,
        sensitivity: String
    ): OnlineRecognizer? {
        val existing = recognizer
        if (existing != null &&
            recognizerModelId == model.id &&
            recognizerSampleRate == sampleRate &&
            recognizerSensitivity == sensitivity
        ) {
            return existing
        }
        return withContext(Dispatchers.IO) {
            try {
                val dir = store.modelDir(model)
                val threads = optimalThreadCount()
                fun path(prefix: String): String =
                    File(dir, model.files.first { it.name.startsWith(prefix) }.name).absolutePath
                val modelConfig = when (model.type) {
                    SherpaModelType.TRANSDUCER -> OnlineModelConfig(
                        transducer = OnlineTransducerModelConfig(
                            encoder = path("encoder"),
                            decoder = path("decoder"),
                            joiner = path("joiner")
                        ),
                        tokens = File(dir, "tokens.txt").absolutePath,
                        numThreads = threads,
                        modelType = model.modelType,
                        modelingUnit = if (model.bpeFile != null) "cjkchar+bpe" else "",
                        bpeVocab = model.bpeFile?.let { File(dir, it).absolutePath } ?: ""
                    )
                    SherpaModelType.PARAFORMER -> OnlineModelConfig(
                        paraformer = OnlineParaformerModelConfig(
                            encoder = path("encoder"),
                            decoder = path("decoder")
                        ),
                        tokens = File(dir, "tokens.txt").absolutePath,
                        numThreads = threads,
                        modelType = model.modelType
                    )
                    SherpaModelType.TONE_CTC -> OnlineModelConfig(
                        toneCtc = OnlineToneCtcModelConfig(
                            model = File(dir, "model.onnx").absolutePath
                        ),
                        tokens = File(dir, "tokens.txt").absolutePath,
                        numThreads = threads,
                        modelType = model.modelType
                    )
                }
                val pauseSec = SherpaEndpointTuning.pauseSecondsFor(sensitivity)
                val maxSegSec = SherpaEndpointTuning.maxSegmentSecondsFor(sensitivity)
                val config = OnlineRecognizerConfig(
                    featConfig = FeatureConfig(sampleRate = sampleRate, featureDim = 80),
                    modelConfig = modelConfig,
                    endpointConfig = EndpointConfig(
                        rule1 = EndpointRule(false, 2.4f, 0.0f),
                        rule2 = EndpointRule(true, pauseSec, 0.0f),
                        rule3 = EndpointRule(false, 0.0f, maxSegSec)
                    ),
                    enableEndpoint = true,
                    decodingMethod = "greedy_search"
                )
                // Always clear references before allocating the replacement so a
                // constructor failure can never leave a dangling freed pointer.
                releaseLocked()
                OnlineRecognizer(config = config).also {
                    recognizer = it
                    recognizerModelId = model.id
                    recognizerSampleRate = sampleRate
                    recognizerSensitivity = sensitivity
                    Log.i(TAG, "Loaded Sherpa model '${model.id}' ($threads threads, ${sampleRate}Hz, sensitivity=$sensitivity)")
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to create Sherpa recognizer for ${model.id}", t)
                null
            }
        }
    }

    companion object {
        private const val TAG = "LocalSherpaSttClient"

        fun optimalThreadCount(): Int {
            val cores = Runtime.getRuntime().availableProcessors()
            return (cores / 2).coerceIn(2, 4)
        }
    }
}

// Live Sherpa session. SttFeedResult.accepted=true means an endpoint finalized the segment.
// Owned and invoked exclusively by a single capture coroutine to prevent JNI races.
class SherpaStreamingSession internal constructor(
    private val recognizer: OnlineRecognizer,
    private val sampleRate: Int = 16_000,
    enableDcBlocker: Boolean = true,
    enableAgc: Boolean = true
) : StreamingSttSession {

    private val stream: OnlineStream = recognizer.createStream()
    private val audioPreprocessor = AudioPreprocessor(
        enableDcBlocker = enableDcBlocker,
        enableAgc = enableAgc,
        sampleRate = sampleRate
    )
    private val stabilizer = PartialHypothesisStabilizer()
    private var reusableShorts = ShortArray(DEFAULT_FRAME_SAMPLES)
    private var reusableFloats = FloatArray(DEFAULT_FRAME_SAMPLES)
    @Volatile private var closed = false

    override val lastConditionedRms: Float
        get() = audioPreprocessor.lastConditionedRms

    override fun feed(pcm: ByteArray, length: Int): SttFeedResult {
        if (closed) return SttFeedResult("", accepted = false)
        val count = (length.coerceAtMost(pcm.size)) / 2
        if (count <= 0) return SttFeedResult("", accepted = false)
        if (reusableShorts.size < count) {
            reusableShorts = ShortArray(count)
        }
        var j = 0
        for (i in 0 until count) {
            val low = pcm[j].toInt() and 0xFF
            val high = pcm[j + 1].toInt() shl 8
            reusableShorts[i] = (high or low).toShort()
            j += 2
        }
        return feedShorts(reusableShorts, count)
    }

    override fun feedShorts(pcm: ShortArray, count: Int): SttFeedResult {
        if (closed) return SttFeedResult("", accepted = false)
        val n = count.coerceIn(0, pcm.size)
        if (n <= 0) return SttFeedResult("", accepted = false)
        return try {
            if (reusableFloats.size < n) {
                reusableFloats = FloatArray(n)
            }
            audioPreprocessor.processPcm16Into(pcm, n, reusableFloats)
            val samples = if (n == reusableFloats.size) reusableFloats else reusableFloats.copyOf(n)
            stream.acceptWaveform(samples, sampleRate)
            while (recognizer.isReady(stream)) recognizer.decode(stream)
            val rawText = recognizer.getResult(stream).text.trim()
            if (recognizer.isEndpoint(stream)) {
                recognizer.reset(stream)
                val cleaned = stabilizer.cleanFinal(rawText)
                SttFeedResult(cleaned, accepted = true)
            } else {
                val stable = stabilizer.stabilizePartial(rawText)
                SttFeedResult(stable, accepted = false)
            }
        } catch (t: Throwable) {
            Log.w("SherpaStreamingSession", "feed failed", t)
            SttFeedResult("", accepted = false)
        }
    }

    override fun resetStream() {
        if (closed) return
        try {
            recognizer.reset(stream)
            audioPreprocessor.reset()
            stabilizer.resetUtterance()
        } catch (t: Throwable) {
            Log.w("SherpaStreamingSession", "resetStream failed", t)
        }
    }

    override fun finish(): String {
        if (closed) return ""
        return try {
            stream.inputFinished()
            while (recognizer.isReady(stream)) recognizer.decode(stream)
            stabilizer.cleanFinal(recognizer.getResult(stream).text.trim())
        } catch (t: Throwable) {
            Log.w("SherpaStreamingSession", "finish failed", t)
            ""
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        try { stream.release() } catch (_: Throwable) {}
    }

    companion object {
        private const val DEFAULT_FRAME_SAMPLES = 1600
    }
}
