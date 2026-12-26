package com.siam38.livesubpro.update

data class UpdateInfo(
    val tagName: String,
    val releaseName: String,
    val buildNumber: Int,
    val apkDownloadUrl: String?,
    val releasePageUrl: String,
    val notes: String,
    val apkFileName: String? = null,
    val apkSizeBytes: Long = 0L,
    val sha256AssetUrl: String? = null,
    val publishedAt: String = "",
    val isPrerelease: Boolean = false
)
