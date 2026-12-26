package com.siam38.livesubpro.update

import android.util.Log
import com.siam38.livesubpro.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class UpdateCheckState(
    val isChecking: Boolean = false,
    val available: UpdateInfo? = null,
    val latestKnownTag: String? = null,
    val lastCheckedAtMs: Long = 0L,
    val upToDate: Boolean = false,
    val error: String? = null
)

/**
 * Queries GitHub Releases API (stable-only or including pre-releases) and exposes
 * both a legacy [available] flow and rich [checkState] for the in-app updater screen.
 */
class UpdateChecker {

    private val mutable = MutableStateFlow<UpdateInfo?>(null)
    val available: StateFlow<UpdateInfo?> = mutable.asStateFlow()

    private val mutableCheckState = MutableStateFlow(UpdateCheckState())
    val checkState: StateFlow<UpdateCheckState> = mutableCheckState.asStateFlow()

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun check(includePrereleases: Boolean = false): UpdateInfo? = withContext(Dispatchers.IO) {
        if (!BuildConfig.GITHUB_SELF_UPDATE_ENABLED) return@withContext null

        mutableCheckState.update { it.copy(isChecking = true, error = null) }

        val endpoint = if (includePrereleases) {
            "https://api.github.com/repos/${BuildConfig.UPDATE_REPO_OWNER}/" +
                "${BuildConfig.UPDATE_REPO_NAME}/releases?per_page=10"
        } else {
            "https://api.github.com/repos/${BuildConfig.UPDATE_REPO_OWNER}/" +
                "${BuildConfig.UPDATE_REPO_NAME}/releases/latest"
        }

        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "LiveSubPro-Android/${BuildConfig.VERSION_NAME}")
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val now = System.currentTimeMillis()
                if (response.code == 404 && !includePrereleases) {
                    // Repo has only pre-releases so far; report up-to-date cleanly.
                    mutable.value = null
                    mutableCheckState.value = UpdateCheckState(
                        isChecking = false,
                        available = null,
                        lastCheckedAtMs = now,
                        upToDate = true,
                        error = null
                    )
                    return@withContext null
                }
                if (!response.isSuccessful) {
                    Log.w(TAG, "Update check HTTP ${response.code}")
                    mutableCheckState.update {
                        it.copy(
                            isChecking = false,
                            lastCheckedAtMs = now,
                            error = "GitHub returned HTTP ${response.code}"
                        )
                    }
                    return@withContext null
                }

                val body = response.body?.string().orEmpty()
                val parsed = if (includePrereleases) {
                    parseNewestFromReleasesArray(body)
                } else {
                    parseReleaseObject(body)
                }

                if (parsed == null) {
                    mutable.value = null
                    mutableCheckState.value = UpdateCheckState(
                        isChecking = false,
                        available = null,
                        lastCheckedAtMs = now,
                        upToDate = true
                    )
                    return@withContext null
                }

                val isNewer = isNewerVersion(
                    remoteTag = parsed.tagName,
                    localVersionName = BuildConfig.VERSION_NAME
                )
                if (isNewer) {
                    mutable.value = parsed
                    mutableCheckState.value = UpdateCheckState(
                        isChecking = false,
                        available = parsed,
                        latestKnownTag = parsed.tagName,
                        lastCheckedAtMs = now,
                        upToDate = false
                    )
                    parsed
                } else {
                    mutable.value = null
                    mutableCheckState.value = UpdateCheckState(
                        isChecking = false,
                        available = null,
                        latestKnownTag = parsed.tagName,
                        lastCheckedAtMs = now,
                        upToDate = true
                    )
                    null
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Update check failed", t)
            mutableCheckState.update {
                it.copy(
                    isChecking = false,
                    lastCheckedAtMs = System.currentTimeMillis(),
                    error = t.message?.take(120) ?: "Unable to reach GitHub"
                )
            }
            null
        }
    }

    /** Clears any currently-surfaced banner update. */
    fun dismiss() {
        mutable.value = null
        mutableCheckState.update { it.copy(available = null) }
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

        internal fun parseReleaseObject(json: String): UpdateInfo? = try {
            parseReleaseJson(JSONObject(json))
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to parse release json", t)
            null
        }

        internal fun parseNewestFromReleasesArray(json: String): UpdateInfo? = try {
            val arr = JSONArray(json)
            var bestInfo: UpdateInfo? = null
            var bestVer: SemVer? = null
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optBoolean("draft", false)) continue
                val info = parseReleaseJson(obj) ?: continue
                val ver = parseSemVer(info.tagName) ?: continue
                if (bestVer == null || ver > bestVer) {
                    bestVer = ver
                    bestInfo = info
                }
            }
            bestInfo
        } catch (t: Throwable) {
            Log.w(TAG, "Failed to parse releases array", t)
            null
        }

        private fun parseReleaseJson(obj: JSONObject): UpdateInfo? {
            val tag = obj.optString("tag_name").takeIf { it.isNotBlank() } ?: return null
            val buildNumber = parseBuildNumber(tag) ?: return null
            val name = obj.optString("name").ifBlank { "LiveSub Pro $tag" }
            val notes = obj.optString("body").trim()
                .takeUnless { it.equals("null", ignoreCase = true) } ?: ""
            val publishedAt = obj.optString("published_at").trim()
                .takeUnless { it.equals("null", ignoreCase = true) } ?: ""
            val isPrerelease = obj.optBoolean("prerelease", false)
            val htmlUrl = obj.optString("html_url")
                .takeIf { it.startsWith("https://", ignoreCase = true) }
                ?: "https://github.com/${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}/releases/latest"

            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L
            var sha256Url: String? = null
            val shaCandidates = mutableMapOf<String, String>()

            val assets = obj.optJSONArray("assets")
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val assetName = asset.optString("name")
                    val download = asset.optString("browser_download_url")
                    if (!download.startsWith("https://", ignoreCase = true)) continue
                    if (assetName.endsWith(".sha256", ignoreCase = true) ||
                        assetName.endsWith(".sha256.txt", ignoreCase = true)
                    ) {
                        shaCandidates[assetName.lowercase()] = download
                    }
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        val isPreferred = assetName.contains("release", ignoreCase = true)
                        if (apkUrl == null || isPreferred) {
                            apkUrl = download
                            apkName = assetName
                            apkSize = asset.optLong("size", 0L).coerceAtLeast(0L)
                            if (isPreferred) break
                        }
                    }
                }
                // Match exact `<apkName>.sha256` first, otherwise fall back to any `.sha256` asset.
                val targetShaKey = apkName?.lowercase()?.let { "$it.sha256" }
                sha256Url = (targetShaKey?.let { shaCandidates[it] })
                    ?: shaCandidates.values.firstOrNull()
            }

            return UpdateInfo(
                tagName = tag,
                releaseName = name,
                buildNumber = buildNumber,
                apkDownloadUrl = apkUrl,
                releasePageUrl = htmlUrl,
                notes = notes,
                apkFileName = apkName,
                apkSizeBytes = apkSize,
                sha256AssetUrl = sha256Url,
                publishedAt = publishedAt,
                isPrerelease = isPrerelease
            )
        }

        private val TAG_REGEX = Regex("""v?(\d+)\.(\d+)\.(\d+)([.\-].*)?""")
    }
}
