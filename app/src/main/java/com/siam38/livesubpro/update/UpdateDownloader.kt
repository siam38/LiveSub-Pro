package com.siam38.livesubpro.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.siam38.livesubpro.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.coroutineContext

sealed class UpdateDownloadState {
    data object Idle : UpdateDownloadState()
    data class Downloading(
        val tagName: String,
        val bytesDownloaded: Long,
        val totalBytes: Long,
        val speedBytesPerSec: Long
    ) : UpdateDownloadState() {
        val progress: Float
            get() = if (totalBytes > 0L) (bytesDownloaded.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
    }

    data class Verifying(val tagName: String) : UpdateDownloadState()
    data class ReadyToInstall(
        val tagName: String,
        val apkFile: File,
        val sha256Verified: Boolean
    ) : UpdateDownloadState()

    data class Error(val tagName: String, val message: String) : UpdateDownloadState()
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

/**
 * Streams APK releases directly into `cacheDir/updates/`, verifies exact size and
 * optional SHA-256 digest from GitHub release assets, and triggers Android's native
 * Package Installer via [FileProvider].
 */
class UpdateDownloader(
    context: Context,
    private val scope: CoroutineScope
) {
    private val appContext = context.applicationContext
    private val updatesDir: File get() = File(appContext.cacheDir, "updates")

    private val mutableState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
    val state: StateFlow<UpdateDownloadState> = mutableState.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    @Volatile private var activeJob: Job? = null
    @Volatile private var activeCall: Call? = null
    private val cancelled = AtomicBoolean(false)

    fun cleanupStaleApks() {
        scope.launch(Dispatchers.IO) {
            runCatching {
                updatesDir.listFiles()?.forEach { file ->
                    if (file.isFile && (file.name.endsWith(".apk") || file.name.endsWith(".part"))) {
                        file.delete()
                    }
                }
            }
        }
    }

    fun startDownload(info: UpdateInfo) {
        val downloadUrl = info.apkDownloadUrl
        if (downloadUrl.isNullOrBlank() || !downloadUrl.startsWith("https://", ignoreCase = true)) {
            mutableState.value = UpdateDownloadState.Error(
                info.tagName,
                "This release has no HTTPS APK attachment."
            )
            return
        }
        if (activeJob?.isActive == true) return

        cancelled.set(false)
        val safeName = sanitizeFilename(info.apkFileName ?: "KitsuSub-${info.tagName}.apk")
        val targetFile = File(updatesDir, safeName)
        val partFile = File(updatesDir, "$safeName.part")

        mutableState.value = UpdateDownloadState.Downloading(
            tagName = info.tagName,
            bytesDownloaded = 0L,
            totalBytes = info.apkSizeBytes,
            speedBytesPerSec = 0L
        )

        activeJob = scope.launch(Dispatchers.IO) {
            try {
                updatesDir.mkdirs()
                // Clean previous release files before downloading the new one.
                updatesDir.listFiles()?.forEach { old ->
                    if (old.name != partFile.name && old.name != targetFile.name) old.delete()
                }
                if (partFile.exists()) partFile.delete()
                if (targetFile.exists()) targetFile.delete()

                val req = Request.Builder()
                    .url(downloadUrl)
                    .header("User-Agent", "KitsuSub-Android/${BuildConfig.VERSION_NAME}")
                    .build()

                val call = client.newCall(req)
                activeCall = call
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Download failed (HTTP ${response.code})")
                    }
                    val body = response.body ?: throw IllegalStateException("Empty download response")
                    val httpContentLength = body.contentLength()
                    val expectedTotal = resolveProgressTotalBytes(httpContentLength, info.apkSizeBytes)
                    var written = 0L
                    var lastReportMs = SystemClock.elapsedRealtime()
                    var lastReportBytes = 0L
                    var smoothedSpeed = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (true) {
                                coroutineContext.ensureActive()
                                val n = input.read(buf)
                                if (n == -1) break
                                output.write(buf, 0, n)
                                written += n
                                val now = SystemClock.elapsedRealtime()
                                val dt = now - lastReportMs
                                if (dt >= 150L) {
                                    val deltaBytes = written - lastReportBytes
                                    val instantSpeed = (deltaBytes * 1000L) / dt.coerceAtLeast(1L)
                                    smoothedSpeed = if (smoothedSpeed == 0L) {
                                        instantSpeed
                                    } else {
                                        ((smoothedSpeed * 7L) + (instantSpeed * 3L)) / 10L
                                    }
                                    lastReportMs = now
                                    lastReportBytes = written
                                    mutableState.value = UpdateDownloadState.Downloading(
                                        tagName = info.tagName,
                                        bytesDownloaded = written,
                                        totalBytes = expectedTotal,
                                        speedBytesPerSec = smoothedSpeed
                                    )
                                }
                            }
                            output.fd.sync()
                        }
                    }

                    if (shouldFailIncompleteDownload(written, httpContentLength)) {
                        partFile.delete()
                        throw IllegalStateException(
                            "Incomplete download ($written of $httpContentLength bytes). Please retry."
                        )
                    }
                }

                coroutineContext.ensureActive()
                mutableState.value = UpdateDownloadState.Verifying(info.tagName)

                var sha256Verified = false
                val shaUrl = info.sha256AssetUrl
                if (!shaUrl.isNullOrBlank() && shaUrl.startsWith("https://", ignoreCase = true)) {
                    val expectedHash = fetchExpectedSha256(shaUrl)
                    if (expectedHash != null) {
                        val actualHash = computeSha256(partFile)
                        if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                            partFile.delete()
                            throw IllegalStateException("APK integrity verification (SHA-256) failed.")
                        }
                        sha256Verified = true
                    }
                }

                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                mutableState.value = UpdateDownloadState.ReadyToInstall(
                    tagName = info.tagName,
                    apkFile = targetFile,
                    sha256Verified = sha256Verified
                )
            } catch (ce: CancellationException) {
                partFile.delete()
                if (cancelled.get()) mutableState.value = UpdateDownloadState.Idle
                throw ce
            } catch (t: Throwable) {
                partFile.delete()
                if (cancelled.get()) {
                    mutableState.value = UpdateDownloadState.Idle
                } else {
                    Log.w(TAG, "Update download failed", t)
                    mutableState.value = UpdateDownloadState.Error(
                        tagName = info.tagName,
                        message = t.message?.take(140) ?: "Download failed"
                    )
                }
            } finally {
                activeCall = null
                activeJob = null
            }
        }
    }

    fun cancel() {
        cancelled.set(true)
        activeCall?.cancel()
        activeJob?.cancel()
        activeCall = null
        activeJob = null
        mutableState.value = UpdateDownloadState.Idle
    }

    fun reset() {
        if (activeJob?.isActive != true) {
            mutableState.value = UpdateDownloadState.Idle
        }
    }

    fun launchInstall(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FAILED
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(settingsIntent)
                InstallLaunchResult.NEEDS_PERMISSION
            } catch (_: Throwable) {
                InstallLaunchResult.FAILED
            }
        }
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            InstallLaunchResult.LAUNCHED
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to launch APK installer", t)
            InstallLaunchResult.FAILED
        }
    }

    private fun fetchExpectedSha256(url: String): String? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "KitsuSub-Android/${BuildConfig.VERSION_NAME}")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val raw = resp.body?.string().orEmpty()
            extractSha256Hex(raw)
        }
    }.getOrNull()

    companion object {
        private const val TAG = "UpdateDownloader"
        private val SHA256_REGEX = Regex("""\b([0-9a-fA-F]{64})\b""")

        internal fun resolveProgressTotalBytes(
            httpContentLength: Long,
            metadataSizeBytes: Long
        ): Long = when {
            httpContentLength > 0L -> httpContentLength
            metadataSizeBytes > 0L -> metadataSizeBytes
            else -> -1L
        }

        internal fun shouldFailIncompleteDownload(
            writtenBytes: Long,
            httpContentLength: Long
        ): Boolean = httpContentLength > 0L && writtenBytes != httpContentLength

        internal fun extractSha256Hex(content: String): String? =
            SHA256_REGEX.find(content)?.groupValues?.getOrNull(1)?.lowercase()

        internal fun sanitizeFilename(raw: String): String {
            val clean = raw.substringAfterLast('/').replace(Regex("[^a-zA-Z0-9._-]"), "_")
            return if (clean.endsWith(".apk", ignoreCase = true)) clean else "$clean.apk"
        }

        internal fun computeSha256(file: File): String {
            val md = MessageDigest.getInstance("SHA-256")
            FileInputStream(file).use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n == -1) break
                    md.update(buf, 0, n)
                }
            }
            return md.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
