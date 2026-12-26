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
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class SherpaModelState(
    val installed: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val error: String? = null
)

class SherpaModelStore(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeCalls = ConcurrentHashMap<String, Call>()
    private val cancelledIds = ConcurrentHashMap.newKeySet<String>()

    private val mutableState = MutableStateFlow(
        SherpaModelCatalog.ALL.associate { it.id to SherpaModelState(installed = isInstalled(it)) }
    )
    val state: StateFlow<Map<String, SherpaModelState>> = mutableState.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    fun modelDir(model: SherpaModel): File {
        val preferred = File(appContext.noBackupFilesDir, "sherpa/${model.id}")
        if (!preferred.exists()) {
            val legacy = File(appContext.filesDir, "sherpa/${model.id}")
            if (legacy.exists()) {
                preferred.parentFile?.mkdirs()
                if (!legacy.renameTo(preferred)) {
                    // Fallback to legacy directory if cross-mount rename fails.
                    return legacy
                }
            }
        }
        return preferred
    }

    fun isInstalled(model: SherpaModel): Boolean {
        val dir = modelDir(model)
        return model.files.all { spec ->
            val f = File(dir, spec.name)
            f.exists() && f.length() == spec.sizeBytes
        }
    }

    fun installedModelFor(languageCode: String): SherpaModel? =
        SherpaModelCatalog.modelsFor(languageCode).firstOrNull { isInstalled(it) }

    fun installedBytes(model: SherpaModel): Long {
        val dir = modelDir(model)
        if (!dir.exists()) return 0L
        return dir.listFiles()?.filter { !it.name.endsWith(".part") }?.sumOf { it.length() } ?: 0L
    }

    fun totalInstalledBytes(): Long =
        SherpaModelCatalog.ALL.sumOf { installedBytes(it) }

    fun download(model: SherpaModel) {
        if (isInstalled(model)) return
        // Atomically reserve this model ID before launching so double-taps can never
        // spawn two concurrent writers against the same .part file.
        val placeholder = Job()
        if (activeJobs.putIfAbsent(model.id, placeholder) != null) return
        cancelledIds.remove(model.id)
        updateState(model.id, SherpaModelState(downloading = true, progress = 0f, error = null))

        val job = scope.launch {
            val dir = modelDir(model).apply { mkdirs() }
            try {
                val missingBytes = model.files.sumOf { spec ->
                    val target = File(dir, spec.name)
                    if (target.exists() && target.length() == spec.sizeBytes) {
                        0L
                    } else {
                        val part = File(dir, "${spec.name}.part")
                        val existingPart = if (part.exists() && part.length() < spec.sizeBytes) part.length() else 0L
                        (spec.sizeBytes - existingPart).coerceAtLeast(0L)
                    }
                }

                if (!hasEnoughDiskSpace(dir, missingBytes + STORAGE_SAFETY_MARGIN_BYTES)) {
                    val neededMb = ((missingBytes + STORAGE_SAFETY_MARGIN_BYTES) / 1_000_000L).coerceAtLeast(1L)
                    updateState(
                        model.id,
                        SherpaModelState(
                            error = "Not enough free storage space (~$neededMb MB free required)."
                        )
                    )
                    return@launch
                }

                var doneBytes = 0L
                val totalBytes = model.totalSizeBytes.coerceAtLeast(1L)
                for (spec in model.files) {
                    coroutineContext.ensureActive()
                    val target = File(dir, spec.name)
                    if (target.exists() && target.length() == spec.sizeBytes) {
                        doneBytes += target.length()
                        updateState(
                            model.id,
                            SherpaModelState(
                                downloading = true,
                                progress = (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                            )
                        )
                        continue
                    } else if (target.exists()) {
                        // Oversized or truncated leftover file — remove before re-fetching.
                        target.delete()
                    }

                    val part = File(dir, "${spec.name}.part")
                    val beforeFileDoneBytes = doneBytes
                    doneBytes = downloadFileWithResume(model, spec, part, beforeFileDoneBytes, totalBytes)

                    if (part.length() != spec.sizeBytes) {
                        val actualKb = part.length() / 1024
                        val expectedKb = spec.sizeBytes / 1024
                        part.delete()
                        throw IllegalStateException(
                            "Size mismatch for ${spec.name} ($actualKb KB vs expected $expectedKb KB)"
                        )
                    }

                    if (target.exists()) target.delete()
                    if (!part.renameTo(target)) {
                        part.copyTo(target, overwrite = true)
                        part.delete()
                    }
                }
                if (isInstalled(model)) {
                    updateState(model.id, SherpaModelState(installed = true))
                } else {
                    updateState(
                        model.id,
                        SherpaModelState(error = "Download finished but files look incomplete. Try again.")
                    )
                }
            } catch (ce: CancellationException) {
                Log.i(TAG, "Download cancelled for ${model.id}")
                cleanupPartFiles(dir)
                updateState(model.id, SherpaModelState(installed = isInstalled(model)))
                throw ce
            } catch (t: Throwable) {
                if (cancelledIds.contains(model.id)) {
                    cleanupPartFiles(dir)
                    updateState(model.id, SherpaModelState(installed = isInstalled(model)))
                } else {
                    Log.w(TAG, "Download failed for ${model.id}", t)
                    updateState(
                        model.id,
                        SherpaModelState(
                            error = "Download failed: ${t.message ?: t::class.java.simpleName}"
                        )
                    )
                }
            } finally {
                activeCalls.remove(model.id)
                activeJobs.remove(model.id)
                cancelledIds.remove(model.id)
                placeholder.cancel()
            }
        }
        activeJobs[model.id] = job
    }

    private suspend fun downloadFileWithResume(
        model: SherpaModel,
        spec: SherpaFileSpec,
        part: File,
        baseDoneBytes: Long,
        totalBytes: Long
    ): Long {
        var retriedFull = false
        while (true) {
            coroutineContext.ensureActive()
            if (part.exists() && part.length() >= spec.sizeBytes) {
                part.delete()
            }
            val existingPartBytes = if (part.exists()) part.length() else 0L
            val reqBuilder = Request.Builder()
                .url(model.fileUrl(spec.name))
                .header("User-Agent", "LiveSubPro-Android/1.0")
            if (existingPartBytes in 1 until spec.sizeBytes) {
                reqBuilder.header("Range", "bytes=$existingPartBytes-")
            }

            val call = client.newCall(reqBuilder.build())
            activeCalls[model.id] = call

            var doneBytes = baseDoneBytes
            var needRetry = false
            call.execute().use { response ->
                if (response.code == 416 && existingPartBytes > 0L && !retriedFull) {
                    // Server rejected Range (e.g., stale partial file) — discard and retry full GET.
                    part.delete()
                    retriedFull = true
                    needRetry = true
                    return@use
                }
                if (!response.isSuccessful && response.code != 206) {
                    throw IllegalStateException("HTTP ${response.code} for ${spec.name}")
                }
                val isResuming = response.code == 206 && existingPartBytes > 0L
                if (isResuming) {
                    doneBytes += existingPartBytes
                } else if (part.exists()) {
                    part.delete()
                }

                val body = response.body
                    ?: throw IllegalStateException("Empty body for ${spec.name}")
                body.byteStream().use { input ->
                    FileOutputStream(part, isResuming).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var lastReportedPct = -1
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            doneBytes += read
                            val progress = (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                            val pctInt = (progress * 200).toInt()
                            if (pctInt != lastReportedPct) {
                                lastReportedPct = pctInt
                                updateState(
                                    model.id,
                                    SherpaModelState(
                                        downloading = true,
                                        progress = progress
                                    )
                                )
                            }
                        }
                    }
                }
            }
            activeCalls.remove(model.id)
            if (!needRetry) return doneBytes
        }
    }

    fun cancelDownload(model: SherpaModel) {
        cancelledIds.add(model.id)
        activeCalls.remove(model.id)?.cancel()
        val job = activeJobs[model.id]
        job?.cancel()
        if (job == null) {
            scope.launch {
                cleanupPartFiles(modelDir(model))
                updateState(model.id, SherpaModelState(installed = isInstalled(model)))
            }
        }
    }

    fun delete(model: SherpaModel) {
        cancelledIds.add(model.id)
        activeCalls.remove(model.id)?.cancel()
        val job = activeJobs.remove(model.id)
        job?.cancel()
        scope.launch {
            try { job?.join() } catch (_: Throwable) {}
            try { modelDir(model).deleteRecursively() } catch (_: Throwable) {}
            updateState(model.id, SherpaModelState(installed = false))
        }
    }

    private fun cleanupPartFiles(dir: File) {
        try {
            dir.listFiles()?.filter { it.name.endsWith(".part") }?.forEach { it.delete() }
        } catch (_: Throwable) {}
    }

    private fun hasEnoughDiskSpace(dir: File, requiredBytes: Long): Boolean {
        return try {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes >= requiredBytes
        } catch (_: Throwable) {
            true
        }
    }

    private fun updateState(id: String, state: SherpaModelState) {
        mutableState.update { it + (id to state) }
    }

    companion object {
        private const val TAG = "SherpaModelStore"
        private const val STORAGE_SAFETY_MARGIN_BYTES = 45L * 1024L * 1024L
    }
}
