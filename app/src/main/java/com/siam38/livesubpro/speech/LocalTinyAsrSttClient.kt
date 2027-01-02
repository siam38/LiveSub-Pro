package com.siam38.livesubpro.speech

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Reference-counted owner for a native `tinyasr_models*` pointer.
 *
 * Guarantees `tinyasr_free()` is NEVER invoked while any [TinyAsrStreamingSession] still
 * holds a native `tinyasr_session*` derived from this model — eliminating native use-after-free
 * crashes even if service teardown cancels coroutines mid-decode.
 */
internal class ManagedTinyAsrModel(
    val nativePtr: Long,
    private val freeFn: (Long) -> Unit = { ptr ->
        if (ptr != 0L && TinyAsrNative.isAvailable) {
            TinyAsrNative.nativeFreeModel(ptr)
        }
    }
) {
    private val activeSessions = AtomicInteger(0)
    private val freeRequested = AtomicBoolean(false)
    private val freed = AtomicBoolean(false)

    val isFreed: Boolean get() = freed.get()

    fun tryAcquireSession(): Boolean {
        if (freeRequested.get() || freed.get()) return false
        activeSessions.incrementAndGet()
        if (freeRequested.get() || freed.get()) {
            releaseSession()
            return false
        }
        return true
    }

    fun releaseSession() {
        if (activeSessions.decrementAndGet() <= 0 && freeRequested.get()) {
            freeNowIfUnreferenced()
        }
    }

    fun requestFree() {
        freeRequested.set(true)
        if (activeSessions.get() <= 0) {
            freeNowIfUnreferenced()
        }
    }

    private fun freeNowIfUnreferenced() {
        if (activeSessions.get() <= 0 && freed.compareAndSet(false, true)) {
            try {
                freeFn(nativePtr)
            } catch (t: Throwable) {
                Log.w("ManagedTinyAsrModel", "Failed to free TinyASR model handle", t)
            }
        }
    }
}

/**
 * Streaming on-device recognition client powered by Telegram's TinyASR v11 (`libtinyasr_jni.so`).
 *
 * Coexists cleanly with [LocalSherpaSttClient] behind the shared [StreamingSttClient] interface:
 * - Streams `.tzf` weights one tensor at a time via `tinyasr_load_file` (~100–120 MB RAM).
 * - Pins the audio capture thread to big CPU cores via `nativePinToBigCores()` to prevent
 *   big.LITTLE cluster stalls.
 * - Reference-counts active sessions against the native model handle so teardown can never
 *   trigger use-after-free crashes.
 * - Feeds optional user glossary phrases into TinyASR's Aho-Corasick beam-search context biasing.
 */
class LocalTinyAsrSttClient(private val store: TinyAsrModelStore) : StreamingSttClient {

    @Volatile private var managedModel: ManagedTinyAsrModel? = null
    @Volatile private var loadedPackId: String? = null
    @Volatile var lowCpuMode: Boolean = true
    @Volatile var beamWidth: Int = 2
    @Volatile var enableAudioAgc: Boolean = true
    @Volatile var enableDcFilter: Boolean = true
    @Volatile var contextPhrases: List<String> = emptyList()

    private val modelMutex = Mutex()

    override suspend fun openSession(languageCode: String, sampleRate: Int): StreamingSttSession? {
        if (!TinyAsrNative.isAvailable) {
            Log.e(TAG, "TinyASR native library unavailable: ${TinyAsrNative.loadError}")
            return null
        }
        val pack = store.installedPackFor(languageCode) ?: return null
        val sessionLang = TinyAsrModelCatalog.resolveSessionLanguage(pack, languageCode)
        val effectiveRate = sampleRate.coerceAtLeast(8_000)

        return modelMutex.withLock {
            val model = ensureModelLoadedLocked(pack) ?: return@withLock null
            if (!model.tryAcquireSession()) return@withLock null
            try {
                TinyAsrStreamingSession(
                    managedModel = model,
                    sessionLang = sessionLang,
                    sampleRate = effectiveRate,
                    beamWidth = beamWidth.coerceIn(1, 4),
                    lowCpu = lowCpuMode,
                    enableDcBlocker = enableDcFilter,
                    enableAgc = enableAudioAgc,
                    contextPhrases = contextPhrases
                )
            } catch (ce: CancellationException) {
                model.releaseSession()
                throw ce
            } catch (t: Throwable) {
                model.releaseSession()
                Log.w(TAG, "openSession failed for TinyASR pack=${pack.id} lang=$sessionLang", t)
                null
            }
        }
    }

    /**
     * Requests release of the native `tinyasr_models*` handle when captioning stops so native
     * RAM is reclaimed while idle. Actual native deallocation waits safely until any open
     * [TinyAsrStreamingSession] finishes closing.
     */
    suspend fun release() {
        modelMutex.withLock {
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        val existing = managedModel
        managedModel = null
        loadedPackId = null
        existing?.requestFree()
    }

    private suspend fun ensureModelLoadedLocked(pack: TinyAsrPack): ManagedTinyAsrModel? {
        val existing = managedModel
        if (existing != null && !existing.isFreed && loadedPackId == pack.id) {
            return existing
        }
        return withContext(Dispatchers.IO) {
            try {
                val asrFile = store.packFile(pack)
                val vadFile = store.vadFile()
                if (!asrFile.exists() || !vadFile.exists()) {
                    Log.w(TAG, "Missing TinyASR model or VAD file for pack=${pack.id}")
                    return@withContext null
                }
                releaseLocked()
                val errOut = arrayOfNulls<String>(1)
                val ptr = TinyAsrNative.nativeLoadFile(asrFile.absolutePath, vadFile.absolutePath, errOut)
                if (ptr == 0L) {
                    Log.w(TAG, "nativeLoadFile failed for ${pack.id}: ${errOut[0]}")
                    return@withContext null
                }
                val bigCores = runCatching { TinyAsrNative.nativePinToBigCores() }.getOrDefault(0)
                val threads = (if (bigCores > 0) bigCores else fallbackThreadCount()).coerceIn(1, 4)
                TinyAsrNative.nativeSetThreads(ptr, threads)
                val created = ManagedTinyAsrModel(ptr)
                managedModel = created
                loadedPackId = pack.id
                Log.i(
                    TAG,
                    "Loaded TinyASR pack '${pack.id}' (v${TinyAsrNative.nativeVersion()}, threads=$threads, bigCores=$bigCores)"
                )
                created
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to load TinyASR pack ${pack.id}", t)
                null
            }
        }
    }

    companion object {
        private const val TAG = "LocalTinyAsrSttClient"

        private fun fallbackThreadCount(): Int {
            val cores = Runtime.getRuntime().availableProcessors()
            return (cores / 4).coerceIn(1, 2)
        }
    }
}

/**
 * Live streaming TinyASR session owned exclusively by [StreamingSttEngine]'s capture coroutine,
 * with explicit locking and model ref-counting so `close()` and `release()` can never race.
 */
class TinyAsrStreamingSession internal constructor(
    private val managedModel: ManagedTinyAsrModel,
    private val sessionLang: String,
    private val sampleRate: Int = 16_000,
    private val beamWidth: Int = 2,
    private val lowCpu: Boolean = true,
    enableDcBlocker: Boolean = true,
    enableAgc: Boolean = true,
    private val contextPhrases: List<String> = emptyList()
) : StreamingSttSession {

    private val sessionLock = Any()
    private var sessionPtr: Long = createNativeSession()
    private val audioPreprocessor = AudioPreprocessor(
        enableDcBlocker = enableDcBlocker,
        enableAgc = enableAgc,
        sampleRate = sampleRate
    )
    private var reusableShorts = ShortArray(DEFAULT_FRAME_SAMPLES)
    private var reusableFloats = FloatArray(DEFAULT_FRAME_SAMPLES)
    private var pinnedCaptureThread = false
    @Volatile private var closed = false

    override val lastConditionedRms: Float
        get() = audioPreprocessor.lastConditionedRms

    private fun createNativeSession(): Long {
        val errOut = arrayOfNulls<String>(1)
        val ptr = TinyAsrNative.nativeSessionNew(
            modelPtr = managedModel.nativePtr,
            lang = sessionLang,
            beam = beamWidth,
            lowCpu = lowCpu,
            errOut = errOut
        )
        if (ptr == 0L) {
            throw IllegalStateException("TinyASR session failed for '$sessionLang': ${errOut[0] ?: "unknown error"}")
        }
        val biasText = contextPhrases
            .asSequence()
            .map { it.trim() }
            .filter { it.length >= 2 }
            .distinct()
            .take(32)
            .joinToString(", ")
        if (biasText.isNotEmpty()) {
            runCatching {
                TinyAsrNative.nativeSessionSetContext(
                    sessionPtr = ptr,
                    title = biasText,
                    description = null,
                    caption = null,
                    score = DEFAULT_CONTEXT_BIAS_SCORE
                )
            }
        }
        return ptr
    }

    override fun feed(pcm: ByteArray, length: Int): SttFeedResult {
        val events = feedBytesEvents(pcm, length)
        return events.lastOrNull() ?: SttFeedResult("", accepted = false)
    }

    override fun feedShorts(pcm: ShortArray, count: Int): SttFeedResult {
        val events = feedEvents(pcm, count)
        return events.lastOrNull() ?: SttFeedResult("", accepted = false)
    }

    private fun feedBytesEvents(pcm: ByteArray, length: Int): List<SttFeedResult> {
        if (closed) return emptyList()
        val count = (length.coerceAtMost(pcm.size)) / 2
        if (count <= 0) return emptyList()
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
        return feedEvents(reusableShorts, count)
    }

    override fun feedEvents(pcm: ShortArray, count: Int): List<SttFeedResult> = synchronized(sessionLock) {
        if (closed || sessionPtr == 0L) return emptyList()
        val n = count.coerceIn(0, pcm.size)
        if (n <= 0) return emptyList()
        try {
            if (!pinnedCaptureThread) {
                pinnedCaptureThread = true
                runCatching { TinyAsrNative.nativePinToBigCores() }
            }
            if (reusableFloats.size < n) {
                reusableFloats = FloatArray(n)
            }
            audioPreprocessor.processPcm16Into(pcm, n, reusableFloats)
            val jsonBytes = TinyAsrNative.nativeSessionPush(sessionPtr, reusableFloats, n)
            val json = jsonBytes?.toString(Charsets.UTF_8)
            TinyAsrEventParser.parsePushEvents(json)
        } catch (t: Throwable) {
            Log.w(TAG, "TinyASR feedEvents failed", t)
            emptyList()
        }
    }

    override fun resetStream() {
        synchronized(sessionLock) {
            if (closed) return
            try {
                val old = sessionPtr
                sessionPtr = 0L
                if (old != 0L) {
                    TinyAsrNative.nativeSessionFree(old)
                }
                audioPreprocessor.reset()
                sessionPtr = createNativeSession()
            } catch (t: Throwable) {
                Log.w(TAG, "TinyASR resetStream failed", t)
            }
        }
    }

    override fun finish(): String = finishEvents().joinToString(" ").trim()

    override fun finishEvents(): List<String> = synchronized(sessionLock) {
        if (closed || sessionPtr == 0L) return emptyList()
        try {
            val jsonBytes = TinyAsrNative.nativeSessionFinish(sessionPtr)
            val json = jsonBytes?.toString(Charsets.UTF_8)
            TinyAsrEventParser.parseFinishEvents(json)
        } catch (t: Throwable) {
            Log.w(TAG, "TinyASR finishEvents failed", t)
            emptyList()
        }
    }

    override fun close() {
        synchronized(sessionLock) {
            if (closed) return
            closed = true
            val ptr = sessionPtr
            sessionPtr = 0L
            try {
                if (ptr != 0L) {
                    TinyAsrNative.nativeSessionFree(ptr)
                }
            } catch (_: Throwable) {
            } finally {
                managedModel.releaseSession()
            }
        }
    }

    companion object {
        private const val TAG = "TinyAsrStreamingSession"
        private const val DEFAULT_FRAME_SAMPLES = 1600
        private const val DEFAULT_CONTEXT_BIAS_SCORE = 1.3f
    }
}
