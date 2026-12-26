package com.charles.livecaptionn.update

import android.util.Log
import com.charles.livecaptionn.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Polls the GitHub Releases API for a new version of LiveSub Pro and exposes the
 * result as a [StateFlow]. Thread-safe: [check] can be called from any scope.
 */
class UpdateChecker {

    private val mutable = MutableStateFlow<UpdateInfo?>(null)
    val available: StateFlow<UpdateInfo?> = mutable.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun check(): UpdateInfo? = withContext(Dispatchers.IO) {
        if (!BuildConfig.GITHUB_SELF_UPDATE_ENABLED) return@withContext null
        val url = "https://api.github.com/repos/${BuildConfig.UPDATE_REPO_OWNER}/" +
            "${BuildConfig.UPDATE_REPO_NAME}/releases/latest"
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LiveSubPro-Android/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "Update check HTTP ${response.code}")
                    return@withContext null
                }
                val body = response.body?.string().orEmpty()
                val parsed = parseRelease(body) ?: return@withContext null
                if (isNewerVersion(remoteTag = parsed.tagName, localVersionName = BuildConfig.VERSION_NAME)) {
                    mutable.value = parsed
                    parsed
                } else {
                    mutable.value = null
                    null
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Update check failed", t)
            null
        }
    }

    /** Clears any currently-surfaced update (used when the user dismisses the banner). */
    fun dismiss() {
        mutable.value = null
    }

    private fun parseRelease(json: String): UpdateInfo? {
        return try {
            val obj = JSONObject(json)
            val tag = obj.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
            val buildNumber = parseBuildNumber(tag) ?: return null
            val name = obj.optString("name").ifBlank { "LiveSub Pro $tag" }
            val notes = obj.optString("body").trim()
                .takeUnless { it.equals("null", ignoreCase = true) } ?: ""
            val htmlUrl = obj.optString("html_url")
                .ifBlank { "https://github.com/${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}/releases/latest" }

            val apkUrl = obj.optJSONArray("assets")?.let { assets ->
                var best: String? = null
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name")
                    val download = asset.optString("browser_download_url")
                    if (download.isBlank() || !assetName.endsWith(".apk", ignoreCase = true)) continue
                    if (assetName.contains("release", ignoreCase = true)) return@let download
                    if (best == null) best = download
                }
                best
            }

            UpdateInfo(
                tagName = tag,
                releaseName = name,
                buildNumber = buildNumber,
                apkDownloadUrl = apkUrl,
                releasePageUrl = htmlUrl,
                notes = notes
            )
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to parse release json", t)
            null
        }
    }

    internal data class SemVer(
        val major: Int,
        val minor: Int,
        val patch: Int,
        val isPrerelease: Boolean = false
    ) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)
            // Stable release (isPrerelease = false) ranks higher than prerelease of same version.
            return other.isPrerelease.compareTo(isPrerelease)
        }
    }

    companion object {
        private const val TAG = "UpdateChecker"

        internal fun parseSemVer(tag: String): SemVer? {
            val match = TAG_REGEX.matchEntire(tag.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            val suffix = match.groupValues[4]
            val isPrerelease = suffix.startsWith("-")
            return SemVer(major, minor, patch, isPrerelease)
        }

        internal fun isNewerVersion(remoteTag: String, localVersionName: String): Boolean {
            val remote = parseSemVer(remoteTag) ?: return false
            val local = parseSemVer(localVersionName) ?: return false
            return remote > local
        }

        internal fun parseBuildNumber(tag: String): Int? {
            val v = parseSemVer(tag) ?: return null
            return v.major * 1_000_000 + v.minor * 1_000 + v.patch
        }

        private val TAG_REGEX = Regex("""v?(\d+)\.(\d+)\.(\d+)([.\-].*)?""")
    }
}
