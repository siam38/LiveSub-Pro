package com.siam38.livesubpro.update

enum class ChangelogSectionKind {
    NEW,
    FIXES,
    IMPROVEMENTS
}

data class ChangelogSection(
    val title: String,
    val kind: ChangelogSectionKind,
    val bullets: List<String>
)

data class PackageVerificationInfo(
    val packageId: String? = null,
    val apkSize: String? = null,
    val sha256: String? = null
) {
    val hasAny: Boolean
        get() = !packageId.isNullOrBlank() || !apkSize.isNullOrBlank() || !sha256.isNullOrBlank()
}

data class ParsedReleaseNotes(
    val sections: List<ChangelogSection>,
    val verification: PackageVerificationInfo?
)

data class BuiltInReleaseEntry(
    val tag: String,
    val title: String,
    val subtitle: String,
    val markdown: String
)

/**
 * Pure Markdown release-note parser and built-in fallback release history so the Software Update
 * screen always presents clean, scannable changelogs (even offline or when already up to date).
 */
object ReleaseChangelogCatalog {

    val BUILT_IN_RELEASES: List<BuiltInReleaseEntry> = listOf(
        BuiltInReleaseEntry(
            tag = "v2.2.0",
            title = "KitsuSub v2.2.0",
            subtitle = "TinyASR v11 default, Coral Cinema Studio & rebrand",
            markdown = """
                #### On-Device TinyASR v11 Engine (Default)
                - **75+ Offline Languages:** Integrated Telegram's 16 KB-aligned TinyASR v11 native engine with compact packs and shared Silero VAD.
                - **Seamless Engine Coexistence:** Switch anytime between **TinyASR**, **Sherpa-ONNX**, **Android Built-in**, and **Remote Whisper** from the new **Models** tab.

                #### Cinema Studio UI & Coral Default Theme
                - **Rebranded to KitsuSub:** Clean new app identity (`com.siam38.kitsusub`) with a guided pre-onboarding transition for legacy installs.
                - **Cinema Broadcast Stage:** Live 15-bar reactive audio equalizer, morphing Start/Stop pill, untruncated language routes, and Coral default palette.
                - **Reorganized Workspace:** Focused **Live · Models · Overlay · Settings** tabs with a gliding Coral floating dock.

                #### Fixes & Polish
                - Fixed a native teardown crash when stopping captions for the first time in a session.
                - Upgraded Onboarding Permissions, Issue Reporter, About sheet, and Software Updater changelog formatting.
            """.trimIndent()
        ),
        BuiltInReleaseEntry(
            tag = "v2.1.1",
            title = "LiveSub Pro v2.1.1",
            subtitle = "Previous release — navigation & overlay fixes",
            markdown = """
                #### Highlights & Fixes
                - **Navigation stability:** Fixed changing overlay presets or settings resetting back to the Live tab.
                - **Translate & Captions Only:** Added 1-tap direct captioning without translation overhead.
                - **12 Built-In UI Languages:** Instant offline localization with RTL support and auto-detection.
                - **Overlay HUD:** Frosted control bar, side resize grips, center snap guides, and ASR casing fix.
            """.trimIndent()
        )
    )

    fun parseReleaseNotes(rawMarkdown: String): ParsedReleaseNotes {
        if (rawMarkdown.isBlank()) {
            return ParsedReleaseNotes(emptyList(), null)
        }

        val sections = mutableListOf<ChangelogSection>()
        var currentHeading = "Highlights"
        var currentBullets = mutableListOf<String>()
        var inVerificationBlock = false

        var pkgId: String? = null
        var apkSize: String? = null
        var sha256: String? = null

        fun flushSection() {
            if (currentBullets.isNotEmpty()) {
                sections += ChangelogSection(
                    title = currentHeading,
                    kind = classifyHeading(currentHeading),
                    bullets = currentBullets.toList()
                )
                currentBullets = mutableListOf()
            }
        }

        rawMarkdown.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach

            if (trimmed.startsWith("#")) {
                val headingText = trimmed.trimStart('#').trim()
                if (headingText.isEmpty()) return@forEach

                if (headingText.contains("package verification", ignoreCase = true)) {
                    flushSection()
                    inVerificationBlock = true
                    return@forEach
                }

                // Skip redundant outer "What's New in vX.Y.Z" banner titles so we don't repeat headers
                if (headingText.startsWith("what's new", ignoreCase = true) && sections.isEmpty() && currentBullets.isEmpty()) {
                    inVerificationBlock = false
                    return@forEach
                }

                flushSection()
                inVerificationBlock = false
                currentHeading = headingText
                return@forEach
            }

            if (inVerificationBlock) {
                val cleaned = trimmed.removePrefix("- ").removePrefix("* ").trim()
                when {
                    cleaned.contains("Package ID", ignoreCase = true) ->
                        pkgId = extractMetaValue(cleaned)
                    cleaned.contains("APK Size", ignoreCase = true) ->
                        apkSize = extractMetaValue(cleaned)
                    cleaned.contains("SHA-256", ignoreCase = true) ->
                        sha256 = extractMetaValue(cleaned)
                }
                return@forEach
            }

            val bulletText = when {
                trimmed.startsWith("- ") -> trimmed.drop(2).trim()
                trimmed.startsWith("* ") -> trimmed.drop(2).trim()
                trimmed.startsWith("• ") -> trimmed.drop(2).trim()
                else -> trimmed
            }
            if (bulletText.isNotEmpty()) {
                currentBullets += bulletText
            }
        }

        flushSection()

        val verification = PackageVerificationInfo(pkgId, apkSize, sha256).takeIf { it.hasAny }
        return ParsedReleaseNotes(sections = sections, verification = verification)
    }

    private fun extractMetaValue(line: String): String? {
        val idx = line.indexOf(':')
        if (idx == -1) return null
        return line.substring(idx + 1)
            .replace("**", "")
            .replace("`", "")
            .trim()
            .takeIf { it.isNotEmpty() }
    }

    private fun classifyHeading(heading: String): ChangelogSectionKind {
        val lower = heading.lowercase()
        return when {
            lower.contains("fix") || lower.contains("bug") || lower.contains("hotfix") -> ChangelogSectionKind.FIXES
            lower.contains("new") || lower.contains("highlight") || lower.contains("tinyasr") || lower.contains("feature") -> ChangelogSectionKind.NEW
            else -> ChangelogSectionKind.IMPROVEMENTS
        }
    }
}
