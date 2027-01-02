package com.siam38.livesubpro

import com.siam38.livesubpro.update.UpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {

    @Test
    fun parseBuildNumber_v1dot0dotX_returnsNumber() {
        assertEquals(1_000_042, UpdateChecker.parseBuildNumber("v1.0.42"))
    }

    @Test
    fun parseBuildNumber_withoutV_returnsNumber() {
        assertEquals(1_000_005, UpdateChecker.parseBuildNumber("1.0.5"))
    }

    @Test
    fun parseBuildNumber_largePatch_returnsNumber() {
        assertEquals(1_009_999, UpdateChecker.parseBuildNumber("v1.9.999"))
    }

    @Test
    fun parseBuildNumber_semver_majorMinor() {
        assertEquals(2_003_000, UpdateChecker.parseBuildNumber("v2.3.0"))
    }

    @Test
    fun parseBuildNumber_semverLarge() {
        assertEquals(12_034_056, UpdateChecker.parseBuildNumber("v12.34.56"))
    }

    @Test
    fun parseBuildNumber_oneComponent_returnsNull() {
        assertNull(UpdateChecker.parseBuildNumber("v1"))
    }

    @Test
    fun parseBuildNumber_twoComponents_returnsNull() {
        assertNull(UpdateChecker.parseBuildNumber("v1.0"))
    }

    @Test
    fun parseBuildNumber_nonNumeric_returnsNull() {
        assertNull(UpdateChecker.parseBuildNumber("v1.0.alpha"))
    }

    @Test
    fun parseBuildNumber_empty_returnsNull() {
        assertNull(UpdateChecker.parseBuildNumber(""))
    }

    @Test
    fun parseBuildNumber_garbage_returnsNull() {
        assertNull(UpdateChecker.parseBuildNumber("not-a-tag"))
    }

    @Test
    fun parseBuildNumber_suffix_parsesBaseVersion() {
        assertEquals(1_000_042, UpdateChecker.parseBuildNumber("v1.0.42-beta"))
    }

    @Test
    fun parseBuildNumber_dotSuffix_parsesBaseVersion() {
        assertEquals(1_000_042, UpdateChecker.parseBuildNumber("v1.0.42.hotfix"))
    }

    @Test
    fun isNewerVersion_handlesPatchAbove1000WithoutOverflow() {
        assertTrue(UpdateChecker.isNewerVersion(remoteTag = "v1.1.0", localVersionName = "1.0.1000"))
        assertFalse(UpdateChecker.isNewerVersion(remoteTag = "v1.0.1000", localVersionName = "1.1.0"))
        assertTrue(UpdateChecker.isNewerVersion(remoteTag = "v1.0.1001", localVersionName = "1.0.1000"))
    }

    @Test
    fun isNewerVersion_stableAndPrereleaseOrdering() {
        assertTrue(UpdateChecker.isNewerVersion(remoteTag = "v1.0.5", localVersionName = "1.0.5-dev"))
        assertTrue(UpdateChecker.isNewerVersion(remoteTag = "v2.0.0", localVersionName = "2.0.0-beta.1"))
        assertTrue(UpdateChecker.isNewerVersion(remoteTag = "v2.0.0-beta.2", localVersionName = "2.0.0-beta.1"))
        assertTrue(UpdateChecker.isNewerVersion(remoteTag = "v2.0.0-beta.10", localVersionName = "2.0.0-beta.2"))
        assertFalse(UpdateChecker.isNewerVersion(remoteTag = "v1.0.5-beta", localVersionName = "1.0.5"))
        assertFalse(UpdateChecker.isNewerVersion(remoteTag = "v2.0.0-beta.1", localVersionName = "2.0.0"))
        assertFalse(UpdateChecker.isNewerVersion(remoteTag = "v1.0.5", localVersionName = "1.0.5"))
    }

    @Test
    fun extractTagFromReleaseUrl_extractsTagsAndRejectsIndexRedirect() {
        assertEquals(
            "v2.0.0",
            UpdateChecker.extractTagFromReleaseUrl("https://github.com/siam38/LiveSub-Pro/releases/tag/v2.0.0")
        )
        assertEquals(
            "v2.0.0-beta.1",
            UpdateChecker.extractTagFromReleaseUrl("https://github.com/siam38/LiveSub-Pro/releases/tag/v2.0.0-beta.1?foo=1")
        )
        assertNull(
            UpdateChecker.extractTagFromReleaseUrl("https://github.com/siam38/LiveSub-Pro/releases")
        )
    }

    @Test
    fun parseAtomFeedEntries_parsesTagTitleDateAndMarkdownNotes() {
        val sampleAtom = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <entry>
                <id>tag:github.com,2008:Repository/1453174709/v2.0.0</id>
                <updated>2026-12-27T08:15:00Z</updated>
                <link rel="alternate" type="text/html" href="https://github.com/siam38/LiveSub-Pro/releases/tag/v2.0.0"/>
                <title>LiveSub Pro v2.0.0</title>
                <content type="html">&lt;h3&gt;Highlights &amp;amp; Fixes&lt;/h3&gt;&lt;ul&gt;&lt;li&gt;&lt;strong&gt;Auto-clear:&lt;/strong&gt; fixed &lt;code&gt;3s&lt;/code&gt; fade.&lt;/li&gt;&lt;/ul&gt;</content>
              </entry>
            </feed>
        """.trimIndent()

        val entries = UpdateChecker.parseAtomFeedEntries(sampleAtom)
        assertEquals(1, entries.size)
        val e = entries[0]
        assertEquals("v2.0.0", e.tagName)
        assertEquals("LiveSub Pro v2.0.0", e.title)
        assertEquals("2026-12-27T08:15:00Z", e.updatedAt)
        assertEquals("https://github.com/siam38/LiveSub-Pro/releases/tag/v2.0.0", e.pageUrl)
        assertTrue(e.markdownNotes.contains("## Highlights & Fixes"))
        assertTrue(e.markdownNotes.contains("- **Auto-clear:** fixed `3s` fade."))
    }

    @Test
    fun parseExpandedAssetsHtml_extractsReleaseApkSizeAndMatchingSha256() {
        val html = """
            <ul>
              <li class="Box-row">
                <a href="/siam38/LiveSub-Pro/releases/download/v2.0.0/LiveSub-Pro-v2.0.0-release.apk">
                  <span class="text-bold">LiveSub-Pro-v2.0.0-release.apk</span>
                </a>
                <span class="color-fg-muted">52.3 MB</span>
              </li>
              <li class="Box-row">
                <a href="/siam38/LiveSub-Pro/releases/download/v2.0.0/LiveSub-Pro-v2.0.0-release.apk.sha256">
                  <span class="text-bold">LiveSub-Pro-v2.0.0-release.apk.sha256</span>
                </a>
                <span class="color-fg-muted">104 Bytes</span>
              </li>
            </ul>
        """.trimIndent()

        val assets = UpdateChecker.parseExpandedAssetsHtml(html)
        assertEquals(
            "https://github.com/siam38/LiveSub-Pro/releases/download/v2.0.0/LiveSub-Pro-v2.0.0-release.apk",
            assets.apkUrl
        )
        assertEquals("LiveSub-Pro-v2.0.0-release.apk", assets.apkName)
        assertEquals(
            "https://github.com/siam38/LiveSub-Pro/releases/download/v2.0.0/LiveSub-Pro-v2.0.0-release.apk.sha256",
            assets.sha256Url
        )
        assertTrue(assets.apkSizeBytes in 54_000_000L..55_500_000L)
    }

    @Test
    fun updateDownloader_extractsSha256HexAndSanitizesFilenames() {
        val digest = "a8d09d1d32f3eb8520482c6d3d43fae674681c5b050385967c70a3c2c9bf0ee7"
        assertEquals(
            digest,
            com.siam38.livesubpro.update.UpdateDownloader.extractSha256Hex("$digest  LiveSub-Pro-v1.0.50-release.apk\n")
        )
        assertNull(com.siam38.livesubpro.update.UpdateDownloader.extractSha256Hex("not-a-hash"))
        assertEquals(
            "LiveSub-Pro-v1.0.50.apk",
            com.siam38.livesubpro.update.UpdateDownloader.sanitizeFilename("../LiveSub-Pro-v1.0.50.apk")
        )
    }

    @Test
    fun classifyLatestRedirect_followsRepoRenameHopsAndDetectsTagOrEmptyIndex() {
        val renamedHop = UpdateChecker.classifyLatestRedirect(
            currentUrl = "https://github.com/siam38/LiveSub-Pro/releases/latest",
            locationHeader = "https://github.com/siam38/KitsuSub/releases/latest"
        )
        assertEquals(
            UpdateChecker.LatestRedirectStep.Follow("https://github.com/siam38/KitsuSub/releases/latest"),
            renamedHop
        )

        val tagHop = UpdateChecker.classifyLatestRedirect(
            currentUrl = "https://github.com/siam38/KitsuSub/releases/latest",
            locationHeader = "https://github.com/siam38/KitsuSub/releases/tag/v2.2.0"
        )
        assertEquals(UpdateChecker.LatestRedirectStep.FoundTag("v2.2.0"), tagHop)

        val relativeTagHop = UpdateChecker.classifyLatestRedirect(
            currentUrl = "https://github.com/siam38/KitsuSub/releases/latest",
            locationHeader = "/siam38/KitsuSub/releases/tag/v2.2.1"
        )
        assertEquals(UpdateChecker.LatestRedirectStep.FoundTag("v2.2.1"), relativeTagHop)

        val emptyIndexHop = UpdateChecker.classifyLatestRedirect(
            currentUrl = "https://github.com/siam38/KitsuSub/releases/latest",
            locationHeader = "https://github.com/siam38/KitsuSub/releases"
        )
        assertEquals(UpdateChecker.LatestRedirectStep.NoStableRelease, emptyIndexHop)
    }

    @Test
    fun updateDownloader_prefersExactHttpContentLengthOverRoundedHtmlEstimate() {
        val exactBytes = 56_831_698L
        val roundedHtmlEstimate = 56_832_819L // "54.2 MB" from expanded_assets HTML

        assertEquals(
            exactBytes,
            com.siam38.livesubpro.update.UpdateDownloader.resolveProgressTotalBytes(
                httpContentLength = exactBytes,
                metadataSizeBytes = roundedHtmlEstimate
            )
        )
        assertEquals(
            roundedHtmlEstimate,
            com.siam38.livesubpro.update.UpdateDownloader.resolveProgressTotalBytes(
                httpContentLength = -1L,
                metadataSizeBytes = roundedHtmlEstimate
            )
        )
        assertFalse(
            com.siam38.livesubpro.update.UpdateDownloader.shouldFailIncompleteDownload(
                writtenBytes = exactBytes,
                httpContentLength = exactBytes
            )
        )
        assertFalse(
            com.siam38.livesubpro.update.UpdateDownloader.shouldFailIncompleteDownload(
                writtenBytes = exactBytes,
                httpContentLength = -1L
            )
        )
        assertTrue(
            com.siam38.livesubpro.update.UpdateDownloader.shouldFailIncompleteDownload(
                writtenBytes = exactBytes - 1024L,
                httpContentLength = exactBytes
            )
        )
    }
}
