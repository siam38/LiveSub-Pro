package com.siam38.livesubpro.settings

/**
 * Metadata for an older predecessor package that may still be installed alongside KitsuSub
 * (`com.siam38.kitsusub`) after the package ID migration.
 */
data class LegacyAppInfo(
    val packageName: String,
    val displayName: String,
    val eraLabel: String
)

/**
 * Registry and pure detection helpers for predecessor packages (`LiveSub Pro` and `LiveCaptionN`).
 */
object LegacyAppCatalog {

    val KNOWN_LEGACY_APPS: List<LegacyAppInfo> = listOf(
        LegacyAppInfo(
            packageName = "com.siam38.livesubpro",
            displayName = "LiveSub Pro",
            eraLabel = "Previous release"
        ),
        LegacyAppInfo(
            packageName = "com.siam38.livesubpro.dev",
            displayName = "LiveSub Pro Dev",
            eraLabel = "Previous dev build"
        ),
        LegacyAppInfo(
            packageName = "com.charles.livecaptionn",
            displayName = "LiveCaptionN",
            eraLabel = "Original v1 release"
        ),
        LegacyAppInfo(
            packageName = "com.charles.livecaptionn.dev",
            displayName = "LiveCaptionN Dev",
            eraLabel = "Original v1 dev build"
        )
    )

    fun filterInstalled(
        selfPackageName: String,
        isPackageInstalled: (String) -> Boolean
    ): List<LegacyAppInfo> = KNOWN_LEGACY_APPS.filter { info ->
        info.packageName != selfPackageName && isPackageInstalled(info.packageName)
    }

    fun hasMultipleLegacyApps(installed: List<LegacyAppInfo>): Boolean = installed.size >= 2
}
