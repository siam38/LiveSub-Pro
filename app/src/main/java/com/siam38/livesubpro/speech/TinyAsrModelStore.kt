package com.siam38.livesubpro.speech

import android.content.Context
import android.os.StatFs
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream
import kotlin.coroutines.coroutineContext

data class TinyAsrModelState(
    val installed: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val error: String? = null
)

/**
 * Manages offline TinyASR `.tzf` language packs and the shared `silero_vad.onnx` model
 * inside `noBackupFilesDir/tinyasr/`.
 *
 * Downloads `.gz` archives from Hugging Face and streams gunzip directly into `.part`
 * files before validating headers and atomically renaming them to `.tzf` / `.onnx`.
 */
class TinyAsrModelStore(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()
    private val vadMutex = Mutex()

    private val mutableVadInstalled = MutableStateFlow(isVadInstalled())
    val vadInstalled: StateFlow<Boolean> = mutableVadInstalled.asStateFlow()

    private val mutableState = MutableStateFlow(
        TinyAsrModelCatalog.ALL.associate { it.id to TinyAsrModelState(installed = isInstalled(it)) }
    )
    val state: StateFlow<Map<String, TinyAsrModelState>> = mutableState.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    fun rootDir(): File = File(appContext.noBackupFilesDir, "tinyasr")

    fun vadFile(): File = File(rootDir(), TinyAsrModelCatalog.SILERO_VAD_LOCAL_NAME)

    fun packFile(pack: TinyAsrPack): File = File(rootDir(), "${pack.id}/${pack.id}.tzf")

    fun isVadInstalled(): Boolean {
        val f = vadFile()
        return f.exists() && f.length() >= MIN_VALID_VAD_BYTES
    }

    fun isPackFileReady(pack: TinyAsrPack): Boolean {
        val f = packFile(pack)
        return f.exists() && f.length() >= MIN_VALID_TZF_BYTES && hasTzfMagic(f)
    }

    /** A TinyASR pack is ready for offline inference only when both `.tzf` and `silero_vad.onnx` exist. */
    fun isInstalled(pack: TinyAsrPack): Boolean = isVadInstalled() && isPackFileReady(pack)

    fun installedPackFor(languageCode: String): TinyAsrPack? =
        TinyAsrModelCatalog.packsFor(languageCode).firstOrNull { isInstalled(it) }

    fun installedBytes(pack: TinyAsrPack): Long {
        val f = packFile(pack)
        return if (f.exists()) f.length() else 0L
    }

    fun totalInstalledBytes(): Long {
        val packsTotal = TinyAsrModelCatalog.ALL.sumOf { installedBytes(it) }
        val vadTotal = if (isVadInstalled()) vadFile().length() else 0L
        return packsTotal + vadTotal
    }

    fun download(pack: TinyAsrPack) {
        if (isInstalled(pack)) return
        val placeholder = Job()
        if (activeJobs.putIfAbsent(pack.id, placeholder) != null) return
        cancelledIds.remove(pack.id)
        updateState(pack.id, TinyAsrModelState(downloading = true, progress = 0f, error = null))

        val job = scope.launch {
            val packDir = packFile(pack).parentFile?.apply { mkdirs() } ?: rootDir().apply { mkdirs() }
            try {
                val needVad = !isVadInstalled()
                val neededBytes = pack.estimatedUnpackedBytes +
                    (if (needVad) ESTIMATED_VAD_UNPACKED_BYTES else 0L) +
                    STORAGE_SAFETY_MARGIN_BYTES

                if (!hasEnoughDiskSpace(packDir, neededBytes)) {
                    val neededMb = (neededBytes / 1_000_000L).coerceAtLeast(1L)
                    updateState(
                        pack.id,
                        TinyAsrModelState(
                            error = "Not enough free storage space (~$neededMb MB free required)."
                        )
                    )
                    return@launch
                }

                val vadWeight = if (needVad) 0.08f else 0f
                val packWeight = 1f - vadWeight

                if (needVad) {
                    ensureVadDownloaded(pack.id) { vadFraction ->
                        updateState(
                            pack.id,
                            TinyAsrModelState(
                                downloading = true,
                                progress = (vadFraction * vadWeight).coerceIn(0f, 0.99f)
                            )
                        )
                    }
                }

                if (!isPackFileReady(pack)) {
                    val target = packFile(pack)
                    val part = File(packDir, "${pack.id}.tzf.part")
                    downloadAndGunzip(
                        trackingId = pack.id,
                        url = pack.downloadUrl,
                        expectedCompressedBytes = pack.downloadSizeBytes,
                        partFile = part
                    ) { frac ->
                        val overall = (vadWeight + frac * packWeight).coerceIn(0f, 0.99f)
                        updateState(pack.id, TinyAsrModelState(downloading = true, progress = overall))
                    }

                    if (part.length() < MIN_VALID_TZF_BYTES || !hasTzfMagic(part)) {
                        part.delete()
                        throw IllegalStateException("Downloaded TinyASR model failed header verification.")
                    }
                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                }

                if (isInstalled(pack)) {
                    mutableVadInstalled.value = isVadInstalled()
                    updateState(pack.id, TinyAsrModelState(installed = true))
                } else {
                    updateState(
                        pack.id,
                        TinyAsrModelState(error = "Download finished but files look incomplete. Try again.")
                    )
                }
            } catch (ce: CancellationException) {
                Log.i(TAG, "Download cancelled for TinyASR pack ${pack.id}")
                cleanupPartFiles(packDir)
                updateState(pack.id, TinyAsrModelState(installed = isInstalled(pack)))
                throw ce
            } catch (t: Throwable) {
                if (cancelledIds.contains(pack.id)) {
                    cleanupPartFiles(packDir)
                    updateState(pack.id, TinyAsrModelState(installed = isInstalled(pack)))
                } else {
                    Log.w(TAG, "Download failed for TinyASR pack ${pack.id}", t)
                    cleanupPartFiles(packDir)
                    updateState(
                        pack.id,
                        TinyAsrModelState(
                            error = "Download failed: ${t.message ?: t::class.java.simpleName}"
                        )
                    )
                }
            } finally {
                activeCalls.remove(pack.id)
                activeJobs.remove(pack.id)
                cancelledIds.remove(pack.id)
                placeholder.cancel()
            }
        }
        activeJobs[pack.id] = job
    }

    private suspend fun ensureVadDownloaded(
        trackingId: String,
        onProgress: (Float) -> Unit
    ) {
        vadMutex.withLock {
            if (isVadInstalled()) {
                mutableVadInstalled.value = true
                onProgress(1f)
                return
            }
            val dir = rootDir().apply { mkdirs() }
            val target = vadFile()
            val part = File(dir, "${TinyAsrModelCatalog.SILERO_VAD_LOCAL_NAME}.part")
            downloadAndGunzip(
                trackingId = trackingId,
                url = TinyAsrModelCatalog.SILERO_VAD_URL,
                expectedCompressedBytes = TinyAsrModelCatalog.SILERO_VAD_DOWNLOAD_BYTES,
                partFile = part,
                onProgress = onProgress
            )
            if (part.length() < MIN_VALID_VAD_BYTES) {
                part.delete()
                throw IllegalStateException("Downloaded Silero VAD model looks truncated.")
            }
            if (target.exists()) target.delete()
            if (!part.renameTo(target)) {
                part.copyTo(target, overwrite = true)
                part.delete()
            }
            mutableVadInstalled.value = isVadInstalled()
        }
    }

    private suspend fun downloadAndGunzip(
        trackingId: String,
        url: String,
        expectedCompressedBytes: Long,
        partFile: File,
        onProgress: (Float) -> Unit
    ) {
        coroutineContext.ensureActive()
        if (partFile.exists()) partFile.delete()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "LiveSubPro-Android/2.2")
            .build()
        val call = client.newCall(req)
        activeCalls[trackingId] = call

        call.execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} downloading ${partFile.name}")
            }
            val body = response.body ?: throw IllegalStateException("Empty body for ${partFile.name}")
            val totalCompressed = body.contentLength()
                .takeIf { it > 0L }
                ?: expectedCompressedBytes.coerceAtLeast(1L)

            val countingStream = CountingInputStream(BufferedInputStream(body.byteStream(), 64 * 1024))
            GZIPInputStream(countingStream, 64 * 1024).use { gzIn ->
                FileOutputStream(partFile, false).use { out ->
                    val buf = ByteArray(64 * 1024)
                    var lastPct = -1
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = gzIn.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        val fraction = (countingStream.bytesRead.toFloat() / totalCompressed).coerceIn(0f, 1f)
                        val pctInt = (fraction * 200).toInt()
                        if (pctInt != lastPct) {
                            lastPct = pctInt
                            onProgress(fraction)
                        }
                    }
                    out.flush()
                }
            }
            onProgress(1f)
        }
        activeCalls.remove(trackingId)
    }

    fun cancelDownload(pack: TinyAsrPack) {
        cancelledIds.add(pack.id)
        activeCalls.remove(pack.id)?.cancel()
        val job = activeJobs[pack.id]
        job?.cancel()
        if (job == null) {
            scope.launch {
                packFile(pack).parentFile?.let { cleanupPartFiles(it) }
                updateState(pack.id, TinyAsrModelState(installed = isInstalled(pack)))
            }
        }
    }

    fun delete(pack: TinyAsrPack) {
        cancelledIds.add(pack.id)
        activeCalls.remove(pack.id)?.cancel()
        val job = activeJobs.remove(pack.id)
        job?.cancel()
        scope.launch {
            try { job?.join() } catch (_: Throwable) {}
            try { packFile(pack).parentFile?.deleteRecursively() } catch (_: Throwable) {}
            updateState(pack.id, TinyAsrModelState(installed = false))
        }
    }

    private fun cleanupPartFiles(dir: File) {
        try {
            dir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        } catch (_: Throwable) {}
    }

    private fun hasEnoughDiskSpace(dir: File, requiredBytes: Long): Boolean = try {
        val target = if (dir.exists()) dir else appContext.noBackupFilesDir
        val stat = StatFs(target.absolutePath)
        stat.availableBytes >= requiredBytes
    } catch (_: Throwable) {
        true
    }

    private fun updateState(id: String, newState: TinyAsrModelState) {
        mutableState.update { it + (id to newState) }
    }

    private class CountingInputStream(private val delegate: InputStream) : InputStream() {
        @Volatile
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            val b = delegate.read()
            if (b >= 0) bytesRead += 1L
            return b
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            val n = delegate.read(b, off, len)
            if (n > 0) bytesRead += n.toLong()
            return n
        }

        override fun close() = delegate.close()
    }

    companion object {
        private const val TAG = "TinyAsrModelStore"
        private const val MIN_VALID_TZF_BYTES = 1_000_000L
        private const val MIN_VALID_VAD_BYTES = 500_000L
        private const val ESTIMATED_VAD_UNPACKED_BYTES = 3_000_000L
        private const val STORAGE_SAFETY_MARGIN_BYTES = 40L * 1024 * 1024

        /** Verifies the first 3 bytes of an unpacked TinyASR model file start with ASCII "TZF". */
        internal fun hasTzfMagic(file: File): Boolean = try {
            FileInputStream(file).use { fis ->
                val header = ByteArray(3)
                fis.read(header) == 3 &&
                    header[0] == 'T'.code.toByte() &&
                    header[1] == 'Z'.code.toByte() &&
                    header[2] == 'F'.code.toByte()
            }
        } catch (_: Throwable) {
            false
        }
    }
}
