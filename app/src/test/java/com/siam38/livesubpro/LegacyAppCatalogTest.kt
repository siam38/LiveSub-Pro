package com.siam38.livesubpro

import com.siam38.livesubpro.settings.LegacyAppCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyAppCatalogTest {

    @Test
    fun detectsLiveSubProAndLiveCaptionNWhenBothInstalled() {
        val installedSet = setOf("com.siam38.livesubpro", "com.charles.livecaptionn")
        val detected = LegacyAppCatalog.filterInstalled(
            selfPackageName = "com.siam38.kitsusub",
            isPackageInstalled = { it in installedSet }
        )

        assertEquals(2, detected.size)
        assertEquals("com.siam38.livesubpro", detected[0].packageName)
        assertEquals("LiveSub Pro", detected[0].displayName)
        assertEquals("com.charles.livecaptionn", detected[1].packageName)
        assertEquals("LiveCaptionN", detected[1].displayName)
        assertTrue(LegacyAppCatalog.hasMultipleLegacyApps(detected))
    }

    @Test
    fun detectsSinglePreviousLiveSubProInstall() {
        val detected = LegacyAppCatalog.filterInstalled(
            selfPackageName = "com.siam38.kitsusub",
            isPackageInstalled = { it == "com.siam38.livesubpro" }
        )

        assertEquals(1, detected.size)
        assertEquals("LiveSub Pro", detected.first().displayName)
        assertFalse(LegacyAppCatalog.hasMultipleLegacyApps(detected))
    }

    @Test
    fun excludesSelfPackageAndReturnsEmptyOnCleanInstall() {
        val detectedClean = LegacyAppCatalog.filterInstalled(
            selfPackageName = "com.siam38.kitsusub",
            isPackageInstalled = { false }
        )
        assertTrue(detectedClean.isEmpty())

        val detectedSelfOnly = LegacyAppCatalog.filterInstalled(
            selfPackageName = "com.siam38.livesubpro",
            isPackageInstalled = { it == "com.siam38.livesubpro" }
        )
        assertTrue(detectedSelfOnly.isEmpty())
    }
}
