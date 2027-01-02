package com.siam38.livesubpro

import com.siam38.livesubpro.data.feedback.GithubClient
import com.siam38.livesubpro.data.feedback.IssueCategory
import com.siam38.livesubpro.update.ChangelogSectionKind
import com.siam38.livesubpro.update.ReleaseChangelogCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseChangelogAndFeedbackTest {

    @Test
    fun parsesFourHashHeadingsAndExtractsPackageVerificationCleanly() {
        val sample = """
            ### What's New in v2.2.0

            #### On-Device TinyASR v11 Engine (Default)
            - **75+ Offline Languages:** Compact `.tzf` packs with Silero VAD.

            #### Fixes
            - Fixed native teardown crash on first stop.

            ### Package Verification
            - **Package ID:** `com.siam38.kitsusub`
            - **APK Size:** 55M
            - **SHA-256:** `da9988c89d5c5b7247f52730981ec20654b3973d0747973ed3a89cb888edd20c`
        """.trimIndent()

        val parsed = ReleaseChangelogCatalog.parseReleaseNotes(sample)

        assertEquals(2, parsed.sections.size)
        assertEquals("On-Device TinyASR v11 Engine (Default)", parsed.sections[0].title)
        assertEquals(ChangelogSectionKind.NEW, parsed.sections[0].kind)
        assertEquals(1, parsed.sections[0].bullets.size)

        assertEquals("Fixes", parsed.sections[1].title)
        assertEquals(ChangelogSectionKind.FIXES, parsed.sections[1].kind)
        assertEquals("Fixed native teardown crash on first stop.", parsed.sections[1].bullets.first())

        assertNotNull(parsed.verification)
        assertEquals("com.siam38.kitsusub", parsed.verification?.packageId)
        assertEquals("55M", parsed.verification?.apkSize)
        assertEquals("da9988c89d5c5b7247f52730981ec20654b3973d0747973ed3a89cb888edd20c", parsed.verification?.sha256)
    }

    @Test
    fun builtInReleaseHistoryParsesIntoNonEmptySections() {
        assertTrue(ReleaseChangelogCatalog.BUILT_IN_RELEASES.size >= 2)
        for (entry in ReleaseChangelogCatalog.BUILT_IN_RELEASES) {
            val parsed = ReleaseChangelogCatalog.parseReleaseNotes(entry.markdown)
            assertTrue("Expected parsed sections for ${entry.tag}", parsed.sections.isNotEmpty())
        }
    }

    @Test
    fun githubClientBuildsPrefilledStructuredIssueUrl() {
        val title = GithubClient.buildStructuredTitle(IssueCategory.BUG, "Overlay freezes on rotate")
        assertEquals("[Bug] Overlay freezes on rotate", title)

        val body = GithubClient.buildStructuredBody(
            category = IssueCategory.BUG,
            userDetails = "Rotated phone during fullscreen video.",
            appContextLines = listOf("Speech Engine: TinyASR (zh)", "Audio Source: System Audio"),
            diagnosticsMarkdown = "## Diagnostics\n- App: KitsuSub"
        )
        assertTrue(body.contains("### Summary"))
        assertTrue(body.contains("Speech Engine: TinyASR (zh)"))
        assertTrue(body.contains("## Diagnostics"))

        val url = GithubClient.buildNewIssueUrl(title = title, body = body, labels = IssueCategory.BUG.githubLabel)
        assertTrue(url.startsWith("https://github.com/siam38/KitsuSub/issues/new?"))
        assertTrue(url.contains("labels=bug"))
        assertTrue(url.contains("title=%5BBug%5D%20Overlay%20freezes%20on%20rotate"))
        assertTrue(url.contains("body="))
    }
}
