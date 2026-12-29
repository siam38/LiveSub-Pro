package com.siam38.livesubpro

import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.CaptionSettings
import org.junit.Assert.assertEquals
import org.junit.Test

class AppRootStageTest {

    @Test
    fun `null settings resolves to LOADING`() {
        assertEquals(AppRootStage.LOADING, resolveAppRootStage(null))
    }

    @Test
    fun `incomplete onboarding resolves to ONBOARDING regardless of other settings`() {
        val base = CaptionSettings(onboardingComplete = false)
        val mutated = base.copy(
            overlayThemeId = "cinema_gold",
            textSizeSp = 24f,
            appThemeMode = "dark",
            uiLanguageCode = "bn",
            translationEnabled = false,
            audioSource = AudioSource.MIC
        )
        assertEquals(AppRootStage.ONBOARDING, resolveAppRootStage(base))
        assertEquals(AppRootStage.ONBOARDING, resolveAppRootStage(mutated))
    }

    @Test
    fun `completed onboarding stays MAIN across arbitrary settings changes`() {
        val base = CaptionSettings(onboardingComplete = true)
        val presetChanged = base.copy(overlayThemeId = "broadcast_classic", overlayOpacity = 0.85f)
        val languageChanged = presetChanged.copy(uiLanguageCode = "ja", targetLanguageCode = "en")
        val themeChanged = languageChanged.copy(appThemeMode = "light", translationEnabled = false)

        assertEquals(AppRootStage.MAIN, resolveAppRootStage(base))
        assertEquals(AppRootStage.MAIN, resolveAppRootStage(presetChanged))
        assertEquals(AppRootStage.MAIN, resolveAppRootStage(languageChanged))
        assertEquals(AppRootStage.MAIN, resolveAppRootStage(themeChanged))
    }
}
