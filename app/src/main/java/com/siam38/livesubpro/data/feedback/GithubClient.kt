package com.siam38.livesubpro.data.feedback

import com.siam38.livesubpro.BuildConfig
import java.net.URLEncoder

enum class IssueCategory(
    val id: String,
    val displayLabel: String,
    val githubLabel: String,
    val titlePrefix: String,
    val placeholderHint: String
) {
    BUG(
        id = "bug",
        displayLabel = "Bug",
        githubLabel = "bug",
        titlePrefix = "[Bug] ",
        placeholderHint = "What went wrong, and what were you watching or doing?"
    ),
    FEATURE(
        id = "feature",
        displayLabel = "Feature",
        githubLabel = "enhancement",
        titlePrefix = "[Feature] ",
        placeholderHint = "Describe the feature or improvement you'd like to see."
    ),
    MODEL(
        id = "model",
        displayLabel = "Models",
        githubLabel = "models",
        titlePrefix = "[Model] ",
        placeholderHint = "Which language or engine (TinyASR / Sherpa / ML Kit) had an issue?"
    )
}

/**
 * Builds direct GitHub URLs for KitsuSub (`siam38/KitsuSub`) so bug reports,
 * feature requests, and repository links go straight to GitHub with zero third-party relays.
 */
object GithubClient {

    val repoUrl: String
        get() = "https://github.com/${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}"

    val releasesUrl: String
        get() = "$repoUrl/releases"

    val securityPolicyUrl: String
        get() = "$repoUrl/blob/main/SECURITY.md"

    val issuesNewBaseUrl: String
        get() = "$repoUrl/issues/new"

    val issuesListUrl: String
        get() = "$repoUrl/issues"

    fun buildStructuredTitle(category: IssueCategory, rawTitle: String): String {
        val trimmed = rawTitle.trim()
        if (trimmed.isEmpty()) return ""
        return if (trimmed.startsWith("[")) trimmed else "${category.titlePrefix}$trimmed"
    }

    fun buildStructuredBody(
        category: IssueCategory,
        userDetails: String,
        appContextLines: List<String> = emptyList(),
        diagnosticsMarkdown: String? = null
    ): String = buildString {
        when (category) {
            IssueCategory.BUG -> {
                appendLine("### Summary")
                appendLine(userDetails.trim().ifBlank { "_Describe what happened and how to reproduce it._" })
                appendLine()
                appendLine("### Expected Behavior")
                appendLine("_What did you expect KitsuSub to do?_")
            }
            IssueCategory.FEATURE -> {
                appendLine("### Feature Request")
                appendLine(userDetails.trim().ifBlank { "_Describe the feature you'd like to see in KitsuSub._" })
                appendLine()
                appendLine("### Why It Helps")
                appendLine("_How would this improve your daily captioning workflow?_")
            }
            IssueCategory.MODEL -> {
                appendLine("### Language / Speech Model Issue")
                appendLine(userDetails.trim().ifBlank { "_Describe the recognition, download, or translation issue._" })
            }
        }

        if (appContextLines.isNotEmpty()) {
            appendLine()
            appendLine("### KitsuSub Configuration")
            appContextLines.forEach { appendLine("- $it") }
        }

        if (!diagnosticsMarkdown.isNullOrBlank()) {
            appendLine()
            append(diagnosticsMarkdown.trim())
            appendLine()
        }
    }.trim()

    fun buildNewIssueUrl(
        title: String = "",
        body: String = "",
        labels: String = ""
    ): String {
        val params = buildList {
            if (title.isNotBlank()) add("title=${encodeQuery(title)}")
            if (labels.isNotBlank()) add("labels=${encodeQuery(labels)}")
            if (body.isNotBlank()) add("body=${encodeQuery(body.take(MAX_BODY_URL_CHARS))}")
        }
        return if (params.isEmpty()) issuesNewBaseUrl else "$issuesNewBaseUrl?${params.joinToString("&")}"
    }

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private const val MAX_BODY_URL_CHARS = 3500
}
