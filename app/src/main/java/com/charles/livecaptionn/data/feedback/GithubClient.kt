package com.charles.livecaptionn.data.feedback

import android.net.Uri
import com.charles.livecaptionn.BuildConfig

/**
 * Builds direct GitHub Issue URLs for LiveSub Pro (`siam38/LiveSub-Pro`) so bug
 * reports go directly to this project's issue tracker without routing user data
 * through any third-party relay server.
 */
object GithubClient {

    val issuesNewBaseUrl: String
        get() = "https://github.com/${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}/issues/new"

    val issuesListUrl: String
        get() = "https://github.com/${BuildConfig.UPDATE_REPO_OWNER}/${BuildConfig.UPDATE_REPO_NAME}/issues"

    fun buildNewIssueUrl(title: String = "", body: String = ""): String {
        val builder = Uri.parse(issuesNewBaseUrl).buildUpon()
        if (title.isNotBlank()) builder.appendQueryParameter("title", title)
        if (body.isNotBlank()) builder.appendQueryParameter("body", body)
        return builder.build().toString()
    }
}
