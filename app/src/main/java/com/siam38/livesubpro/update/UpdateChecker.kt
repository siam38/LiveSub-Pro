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
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

data class UpdateCheckState(
    val isChecking: Boolean = false,
    val available: UpdateInfo? = null,
    val latestRelease: UpdateInfo? = null,
    val latestKnownTag: String? = null,
    val lastCheckedAtMs: Long = 0L,
    val upToDate: Boolean = false,
    val error: String? = null
)

/**
 * Checks GitHub Releases for updates (stable-only or including pre-releases).
 *
 * Uses the GitHub REST API with `If-None-Match` ETag caching first, and automatically
 * falls back to GitHub's public web release endpoints (`releases/latest`, `releases.atom`,
 * and `releases/expanded_assets/<tag>`) whenever `api.github.com` returns HTTP 403/429
 * (common on mobile carrier CGNAT networks sharing the 60 req/hr unauthenticated IP quota).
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

    private val noRedirectClient = client.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private data class CachedApiResponse(
        val etag: String?,
        val info: UpdateInfo?
    )

    private val apiCache = ConcurrentHashMap<Boolean, CachedApiResponse>()

    private sealed class FetchResult {
        data class Success(val info: UpdateInfo?) : FetchResult()
        data class Failure(val reason: String, val httpCode: Int? = null) : FetchResult()
    }

    suspend fun check(includePrereleases: Boolean = false): UpdateInfo? = withContext(Dispatchers.IO) {
        if (!BuildConfig.GITHUB_SELF_UPDATE_ENABLED) return@withContext null

        mutableCheckState.update { it.copy(isChecking = true, error = null) }

        val owner = BuildConfig.UPDATE_REPO_OWNER
        val repo = BuildConfig.UPDATE_REPO_NAME
        val apiResult = fetchViaGitHubApi(owner, repo, includePrereleases)

        val finalResult = when (apiResult) {
            is FetchResult.Success -> apiResult
            is FetchResult.Failure -> {
                Log.w(TAG, "GitHub API check failed (${apiResult.reason}); trying web/Atom fallback")
                when (val webResult = fetchViaGitHubWeb(owner, repo, includePrereleases)) {
                    is FetchResult.Success -> webResult
                    is FetchResult.Failure -> {
                        val friendly = if (apiResult.httpCode == 403 || apiResult.httpCode == 429) {
                            "GitHub API rate limit reached on this network and web fallback failed (${webResult.reason}). Try again shortly or open Releases in your browser."
                        } else {
                            webResult.reason
                        }
                        FetchResult.Failure(friendly, webResult.httpCode)
                    }
                }
            }
        }

        val now = System.currentTimeMillis()
        when (finalResult) {
            is FetchResult.Failure -> {
                mutableCheckState.update {
                    it.copy(
                        isChecking = false,
                        lastCheckedAtMs = now,
                        error = finalResult.reason
                    )
                }
                null
            }
            is FetchResult.Success -> {
                val parsed = finalResult.info
                if (parsed == null) {
                    mutable.value = null
                    mutableCheckState.value = UpdateCheckState(
                        isChecking = false,
                        available = null,
                        latestRelease = null,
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
                        latestRelease = parsed,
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
                        latestRelease = parsed,
                        latestKnownTag = parsed.tagName,
                        lastCheckedAtMs = now,
                        upToDate = true
                    )
                    null
                }
            }
        }
    }

    private fun fetchViaGitHubApi(
        owner: String,
        repo: String,
        includePrereleases: Boolean
    ): FetchResult {
        val endpoint = if (includePrereleases) {
            "https://api.github.com/repos/$owner/$repo/releases?per_page=10"
        } else {
            "https://api.github.com/repos/$owner/$repo/releases/latest"
        }

        val cached = apiCache[includePrereleases]
        val requestBuilder = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", USER_AGENT)
        if (!cached?.etag.isNullOrBlank()) {
            requestBuilder.header("If-None-Match", cached!!.etag!!)
        }

        return try {
            client.newCall(requestBuilder.build()).execute().use { response ->
                if (response.code == 304 && cached != null) {
                    return FetchResult.Success(cached.info)
                }
                if (response.code == 404 && !includePrereleases) {
                    // Repo has only pre-releases so far; report up-to-date cleanly.
                    apiCache[includePrereleases] = CachedApiResponse(response.header("ETag"), null)
                    return FetchResult.Success(null)
                }
                if (!response.isSuccessful) {
                    return FetchResult.Failure("GitHub API returned HTTP ${response.code}", response.code)
                }

                val body = response.body?.string().orEmpty()
                val parsed = if (includePrereleases) {
                    parseNewestFromReleasesArray(body)
                } else {
                    parseReleaseObject(body)
                }
                apiCache[includePrereleases] = CachedApiResponse(response.header("ETag"), parsed)
                FetchResult.Success(parsed)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            FetchResult.Failure(t.message?.take(120) ?: "Unable to reach GitHub")
        }
    }

    /**
     * Public non-API fallback that bypasses `api.github.com`'s 60 req/hr per-IP limit:
     * - Stable channel resolves `/releases/latest` via a lightweight 302 `HEAD` request,
     *   enriches metadata/changelog from `releases.atom`, and loads asset links from
     *   `releases/expanded_assets/<tag>`.
     * - Pre-release channel picks the highest SemVer entry from `releases.atom` and loads
     *   its assets from `releases/expanded_assets/<tag>`.
     */
    private fun fetchViaGitHubWeb(
        owner: String,
        repo: String,
        includePrereleases: Boolean
    ): FetchResult {
        return try {
            val baseRepoUrl = "https://github.com/$owner/$repo"
            val atomXml = fetchText("$baseRepoUrl/releases.atom")
            val atomEntries = atomXml?.let { parseAtomFeedEntries(it) }.orEmpty()

            val targetTag: String?
            val matchedAtom: AtomReleaseEntry?
            val isPrerelease: Boolean

            if (!includePrereleases) {
                val latestRes = resolveLatestStableTag(baseRepoUrl)
                when (latestRes) {
                    is LatestTagLookup.Found -> {
                        targetTag = latestRes.tag
                        matchedAtom = atomEntries.firstOrNull { it.tagName.equals(targetTag, ignoreCase = true) }
                        isPrerelease = false
                    }
                    LatestTagLookup.NonePublished -> return FetchResult.Success(null)
                    is LatestTagLookup.Failed -> {
                        // Fall back to newest non-prerelease entry in Atom feed if HEAD failed
                        val stableFromAtom = atomEntries
                            .filter { parseSemVer(it.tagName)?.isPrerelease == false }
                            .maxWithOrNull(compareBy { parseSemVer(it.tagName) })
                            ?: return FetchResult.Failure(latestRes.reason, latestRes.httpCode)
                        targetTag = stableFromAtom.tagName
                        matchedAtom = stableFromAtom
                        isPrerelease = false
                    }
                }
            } else {
                val newest = atomEntries
                    .filter { parseSemVer(it.tagName) != null }
                    .maxWithOrNull(compareBy { parseSemVer(it.tagName) })
                    ?: return if (atomXml != null) {
                        FetchResult.Success(null)
                    } else {
                        FetchResult.Failure("Unable to reach GitHub Releases")
                    }
                targetTag = newest.tagName
                matchedAtom = newest
                isPrerelease = parseSemVer(newest.tagName)?.isPrerelease == true
            }

            val tag = targetTag ?: return FetchResult.Success(null)
            val buildNumber = parseBuildNumber(tag) ?: return FetchResult.Success(null)

            val assetsHtml = fetchText("$baseRepoUrl/releases/expanded_assets/$tag")
            var assets = assetsHtml?.let { parseExpandedAssetsHtml(it) } ?: ParsedReleaseAssets()

            // Deterministic asset fallback if GitHub changes expanded_assets markup
            if (assets.apkUrl == null) {
                val expectedName = "KitsuSub-$tag-release.apk"
                val candidateUrl = "$baseRepoUrl/releases/download/$tag/$expectedName"
                val headSize = probeContentLength(candidateUrl)
                if (headSize != null) {
                    val candidateShaUrl = "$candidateUrl.sha256"
                    val hasSha = probeContentLength(candidateShaUrl) != null
                    assets = ParsedReleaseAssets(
                        apkUrl = candidateUrl,
                        apkName = expectedName,
                        apkSizeBytes = headSize,
                        sha256Url = if (hasSha) candidateShaUrl else null
                    )
                }
            }

            val releaseName = matchedAtom?.title?.ifBlank { "KitsuSub $tag" } ?: "KitsuSub $tag"
            val notes = matchedAtom?.markdownNotes.orEmpty()
            val publishedAt = matchedAtom?.updatedAt.orEmpty()
            val pageUrl = matchedAtom?.pageUrl?.takeIf { it.startsWith("https://", ignoreCase = true) }
                ?: "$baseRepoUrl/releases/tag/$tag"

            FetchResult.Success(
                UpdateInfo(
                    tagName = tag,
                    releaseName = releaseName,
                    buildNumber = buildNumber,
                    apkDownloadUrl = assets.apkUrl,
                    releasePageUrl = pageUrl,
                    notes = notes,
                    apkFileName = assets.apkName,
                    apkSizeBytes = assets.apkSizeBytes,
                    sha256AssetUrl = assets.sha256Url,
                    publishedAt = publishedAt,
                    isPrerelease = isPrerelease
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            FetchResult.Failure(t.message?.take(120) ?: "Unable to reach GitHub Releases")
        }
    }

    private sealed class LatestTagLookup {
        data class Found(val tag: String) : LatestTagLookup()
        data object NonePublished : LatestTagLookup()
        data class Failed(val reason: String, val httpCode: Int? = null) : LatestTagLookup()
    }

    private fun resolveLatestStableTag(baseRepoUrl: String): LatestTagLookup {
        var currentUrl = "$baseRepoUrl/releases/latest"
        return try {
            for (hop in 0 until MAX_LATEST_REDIRECT_HOPS) {
                val req = Request.Builder()
                    .url(currentUrl)
                    .head()
                    .header("User-Agent", USER_AGENT)
                    .build()
                val nextUrl: String? = noRedirectClient.newCall(req).execute().use { resp ->
                    if (resp.code in 300..399) {
                        val loc = resp.header("Location").orEmpty()
                        when (val step = classifyLatestRedirect(currentUrl, loc)) {
                            is LatestRedirectStep.FoundTag -> return LatestTagLookup.Found(step.tag)
                            LatestRedirectStep.NoStableRelease -> return LatestTagLookup.NonePublished
                            is LatestRedirectStep.Follow -> step.nextUrl
                            LatestRedirectStep.Unexpected -> {
                                return LatestTagLookup.Failed(
                                    "Unexpected redirect from GitHub Releases",
                                    resp.code
                                )
                            }
                        }
                    } else if (resp.code == 404) {
                        return LatestTagLookup.NonePublished
                    } else if (resp.isSuccessful) {
                        val tag = extractTagFromReleaseUrl(resp.request.url.toString())
                        return if (tag != null) {
                            LatestTagLookup.Found(tag)
                        } else {
                            LatestTagLookup.NonePublished
                        }
                    } else {
                        return LatestTagLookup.Failed(
                            "GitHub Releases returned HTTP ${resp.code}",
                            resp.code
                        )
                    }
                }
                if (nextUrl == null || nextUrl == currentUrl) {
                    return LatestTagLookup.Failed("Redirect loop from GitHub Releases")
                }
                currentUrl = nextUrl
            }
            LatestTagLookup.Failed("Too many redirects from GitHub Releases")
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            LatestTagLookup.Failed(t.message?.take(120) ?: "Network error")
        }
    }

    private fun fetchText(url: String): String? {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        return try {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        }
    }

    private fun probeContentLength(url: String): Long? {
        val req = Request.Builder()
            .url(url)
            .head()
            .header("User-Agent", USER_AGENT)
            .build()
        return try {
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    resp.header("Content-Length")?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                } else {
                    null
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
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
        val isPrerelease: Boolean = false,
        val prereleaseTag: String = ""
    ) : Comparable<SemVer> {
        override fun compareTo(other: SemVer): Int {
            if (major != other.major) return major.compareTo(other.major)
            if (minor != other.minor) return minor.compareTo(other.minor)
            if (patch != other.patch) return patch.compareTo(other.patch)
            // Stable release (isPrerelease = false) ranks higher than prerelease of same version.
            if (isPrerelease != other.isPrerelease) {
                return other.isPrerelease.compareTo(isPrerelease)
            }
            if (!isPrerelease) return 0
            return comparePrereleaseIdentifiers(prereleaseTag, other.prereleaseTag)
        }
    }

    internal data class AtomReleaseEntry(
        val tagName: String,
        val title: String,
        val updatedAt: String,
        val pageUrl: String,
        val markdownNotes: String
    )

    internal data class ParsedReleaseAssets(
        val apkUrl: String? = null,
        val apkName: String? = null,
        val apkSizeBytes: Long = 0L,
        val sha256Url: String? = null
    )

    internal sealed class LatestRedirectStep {
        data class FoundTag(val tag: String) : LatestRedirectStep()
        data object NoStableRelease : LatestRedirectStep()
        data class Follow(val nextUrl: String) : LatestRedirectStep()
        data object Unexpected : LatestRedirectStep()
    }

    companion object {
        private const val TAG = "UpdateChecker"
        private const val MAX_LATEST_REDIRECT_HOPS = 5
        private const val USER_AGENT = "KitsuSub-Android/${BuildConfig.VERSION_NAME}"
        const val RELEASES_PAGE_URL =
            "https://github.com/${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}/releases"

        internal fun parseSemVer(tag: String): SemVer? {
            val match = TAG_REGEX.matchEntire(tag.trim()) ?: return null
            val major = match.groupValues[1].toIntOrNull() ?: return null
            val minor = match.groupValues[2].toIntOrNull() ?: return null
            val patch = match.groupValues[3].toIntOrNull() ?: return null
            val suffix = match.groupValues[4]
            val isPrerelease = suffix.startsWith("-")
            val prereleaseTag = if (isPrerelease) suffix.removePrefix("-").trim() else ""
            return SemVer(major, minor, patch, isPrerelease, prereleaseTag)
        }

        private fun comparePrereleaseIdentifiers(a: String, b: String): Int {
            if (a == b) return 0
            val aParts = a.split('.', '-')
            val bParts = b.split('.', '-')
            val len = minOf(aParts.size, bParts.size)
            for (i in 0 until len) {
                val ap = aParts[i]
                val bp = bParts[i]
                if (ap == bp) continue
                val an = ap.toIntOrNull()
                val bn = bp.toIntOrNull()
                if (an != null && bn != null) {
                    val cmp = an.compareTo(bn)
                    if (cmp != 0) return cmp
                } else {
                    val cmp = ap.compareTo(bp, ignoreCase = true)
                    if (cmp != 0) return cmp
                }
            }
            return aParts.size.compareTo(bParts.size)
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

        internal fun extractTagFromReleaseUrl(url: String): String? {
            val marker = "/releases/tag/"
            val idx = url.indexOf(marker, ignoreCase = true)
            if (idx < 0) return null
            val raw = url.substring(idx + marker.length)
                .substringBefore('?')
                .substringBefore('#')
                .trim('/')
            if (raw.isBlank()) return null
            return runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
        }

        internal fun isReleasesIndexUrl(url: String): Boolean {
            val cleaned = url.substringBefore('?').substringBefore('#').trimEnd('/')
            return cleaned.endsWith("/releases", ignoreCase = true)
        }

        internal fun classifyLatestRedirect(
            currentUrl: String,
            locationHeader: String
        ): LatestRedirectStep {
            val rawLocation = locationHeader.trim()
            if (rawLocation.isBlank()) return LatestRedirectStep.Unexpected
            val resolved = currentUrl.toHttpUrlOrNull()?.resolve(rawLocation)?.toString() ?: rawLocation
            extractTagFromReleaseUrl(resolved)?.let { return LatestRedirectStep.FoundTag(it) }
            if (isReleasesIndexUrl(resolved)) return LatestRedirectStep.NoStableRelease
            return if (resolved.startsWith("https://", ignoreCase = true)) {
                LatestRedirectStep.Follow(resolved)
            } else {
                LatestRedirectStep.Unexpected
            }
        }

        internal fun parseAtomFeedEntries(xml: String): List<AtomReleaseEntry> {
            val results = mutableListOf<AtomReleaseEntry>()
            for (match in ATOM_ENTRY_REGEX.findAll(xml)) {
                val entryBlock = match.groupValues[1]
                val href = ATOM_LINK_HREF_REGEX.find(entryBlock)?.groupValues?.get(1)?.trim().orEmpty()
                val tagFromLink = extractTagFromReleaseUrl(href)
                val tagFromId = ATOM_ID_REGEX.find(entryBlock)?.groupValues?.get(1)
                    ?.substringAfterLast('/')?.trim()
                val tag = tagFromLink ?: tagFromId?.takeIf { it.isNotBlank() } ?: continue

                val rawTitle = ATOM_TITLE_REGEX.find(entryBlock)?.groupValues?.get(1).orEmpty()
                val title = decodeXmlEntities(rawTitle).trim().ifBlank { "KitsuSub $tag" }
                val updated = ATOM_UPDATED_REGEX.find(entryBlock)?.groupValues?.get(1)?.trim().orEmpty()
                val rawContent = ATOM_CONTENT_REGEX.find(entryBlock)?.groupValues?.get(1).orEmpty()
                val notes = htmlChangelogToMarkdown(decodeXmlEntities(rawContent))

                val pageUrl = if (href.startsWith("https://", ignoreCase = true)) {
                    href
                } else {
                    "$RELEASES_PAGE_URL/tag/$tag"
                }

                results.add(
                    AtomReleaseEntry(
                        tagName = tag,
                        title = title,
                        updatedAt = updated,
                        pageUrl = pageUrl,
                        markdownNotes = notes
                    )
                )
            }
            return results
        }

        internal fun htmlChangelogToMarkdown(html: String): String {
            if (html.isBlank()) return ""
            var text = html.replace("\r\n", "\n")
            text = HTML_HEADING_REGEX.replace(text) { m -> "\n## ${m.groupValues[1].trim()}\n" }
            text = HTML_STRONG_REGEX.replace(text) { m -> "**${m.groupValues[1]}**" }
            text = HTML_CODE_REGEX.replace(text) { m -> "`${m.groupValues[1]}`" }
            text = HTML_LI_REGEX.replace(text) { m -> "\n- ${m.groupValues[1].trim()}" }
            text = HTML_BR_REGEX.replace(text, "\n")
            text = HTML_P_END_REGEX.replace(text, "\n\n")
            text = HTML_TAG_REGEX.replace(text, "")
            text = decodeHtmlEntities(text)
            return text.lines()
                .map { it.trim() }
                .joinToString("\n")
                .replace(MULTI_BLANK_LINE_REGEX, "\n\n")
                .trim()
        }

        internal fun parseExpandedAssetsHtml(
            html: String,
            baseUrl: String = "https://github.com"
        ): ParsedReleaseAssets {
            var apkUrl: String? = null
            var apkName: String? = null
            var apkSize = 0L
            val shaCandidates = mutableMapOf<String, String>()

            val blocks = HTML_LI_BLOCK_REGEX.findAll(html).map { it.groupValues[1] }.toList()
                .ifEmpty { listOf(html) }

            for (block in blocks) {
                for (linkMatch in ASSET_HREF_REGEX.findAll(block)) {
                    val rawHref = linkMatch.groupValues[1].trim()
                    val fullUrl = when {
                        rawHref.startsWith("https://", ignoreCase = true) -> rawHref
                        rawHref.startsWith("/") -> "${baseUrl.trimEnd('/')}$rawHref"
                        else -> continue
                    }
                    val rawName = rawHref.substringAfterLast('/').substringBefore('?')
                    val assetName = runCatching { URLDecoder.decode(rawName, "UTF-8") }.getOrDefault(rawName)
                    if (assetName.isBlank()) continue

                    if (assetName.endsWith(".sha256", ignoreCase = true) ||
                        assetName.endsWith(".sha256.txt", ignoreCase = true)
                    ) {
                        shaCandidates[assetName.lowercase(Locale.US)] = fullUrl
                    }
                    if (assetName.endsWith(".apk", ignoreCase = true)) {
                        val isPreferred = assetName.contains("release", ignoreCase = true)
                        if (apkUrl == null || isPreferred) {
                            apkUrl = fullUrl
                            apkName = assetName
                            apkSize = parseHumanSizeBytes(block) ?: 0L
                        }
                    }
                }
            }

            val targetShaKey = apkName?.lowercase(Locale.US)?.let { "$it.sha256" }
            val sha256Url = (targetShaKey?.let { shaCandidates[it] })
                ?: shaCandidates.values.firstOrNull()

            return ParsedReleaseAssets(
                apkUrl = apkUrl,
                apkName = apkName,
                apkSizeBytes = apkSize,
                sha256Url = sha256Url
            )
        }

        internal fun parseHumanSizeBytes(htmlSnippet: String): Long? {
            val match = HUMAN_SIZE_REGEX.find(htmlSnippet) ?: return null
            val number = match.groupValues[1].toDoubleOrNull() ?: return null
            val unit = match.groupValues[2].lowercase(Locale.US)
            val multiplier = when (unit) {
                "gb" -> 1024.0 * 1024.0 * 1024.0
                "mb" -> 1024.0 * 1024.0
                "kb" -> 1024.0
                else -> 1.0
            }
            return (number * multiplier).roundToLong().coerceAtLeast(0L)
        }

        private fun decodeXmlEntities(raw: String): String = raw
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&amp;", "&")

        private fun decodeHtmlEntities(raw: String): String = raw
            .replace("&nbsp;", " ")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&amp;", "&")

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
            val name = obj.optString("name").ifBlank { "KitsuSub $tag" }
            val notes = obj.optString("body").trim()
                .takeUnless { it.equals("null", ignoreCase = true) } ?: ""
            val publishedAt = obj.optString("published_at").trim()
                .takeUnless { it.equals("null", ignoreCase = true) } ?: ""
            val isPrerelease = obj.optBoolean("prerelease", false)
            val htmlUrl = obj.optString("html_url")
                .takeIf { it.startsWith("https://", ignoreCase = true) }
                ?: "$RELEASES_PAGE_URL/latest"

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
                        shaCandidates[assetName.lowercase(Locale.US)] = download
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
                val targetShaKey = apkName?.lowercase(Locale.US)?.let { "$it.sha256" }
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
        private val ATOM_ENTRY_REGEX = Regex("""<entry\b[^>]*>([\s\S]*?)</entry>""", RegexOption.IGNORE_CASE)
        private val ATOM_LINK_HREF_REGEX = Regex("""<link\b[^>]*\bhref="([^"]+)"[^>]*/?>""", RegexOption.IGNORE_CASE)
        private val ATOM_ID_REGEX = Regex("""<id>([\s\S]*?)</id>""", RegexOption.IGNORE_CASE)
        private val ATOM_TITLE_REGEX = Regex("""<title[^>]*>([\s\S]*?)</title>""", RegexOption.IGNORE_CASE)
        private val ATOM_UPDATED_REGEX = Regex("""<updated>([\s\S]*?)</updated>""", RegexOption.IGNORE_CASE)
        private val ATOM_CONTENT_REGEX = Regex("""<content\b[^>]*>([\s\S]*?)</content>""", RegexOption.IGNORE_CASE)

        private val HTML_HEADING_REGEX = Regex("""<h[1-4][^>]*>([\s\S]*?)</h[1-4]>""", RegexOption.IGNORE_CASE)
        private val HTML_STRONG_REGEX = Regex("""<(?:strong|b)\b[^>]*>([\s\S]*?)</(?:strong|b)>""", RegexOption.IGNORE_CASE)
        private val HTML_CODE_REGEX = Regex("""<code\b[^>]*>([\s\S]*?)</code>""", RegexOption.IGNORE_CASE)
        private val HTML_LI_REGEX = Regex("""<li\b[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        private val HTML_BR_REGEX = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
        private val HTML_P_END_REGEX = Regex("""</p>""", RegexOption.IGNORE_CASE)
        private val HTML_TAG_REGEX = Regex("""<[^>]+>""")
        private val MULTI_BLANK_LINE_REGEX = Regex("""\n{3,}""")

        private val HTML_LI_BLOCK_REGEX = Regex("""<li\b[^>]*>([\s\S]*?)</li>""", RegexOption.IGNORE_CASE)
        private val ASSET_HREF_REGEX = Regex("""href="([^"]*/releases/download/[^"]+)"""", RegexOption.IGNORE_CASE)
        private val HUMAN_SIZE_REGEX = Regex(""">(\d+(?:\.\d+)?)\s*(Bytes|KB|MB|GB)<""", RegexOption.IGNORE_CASE)
    }
}
