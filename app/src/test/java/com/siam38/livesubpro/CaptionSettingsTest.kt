package com.siam38.livesubpro

import com.siam38.livesubpro.settings.AudioSource
import com.siam38.livesubpro.settings.CaptionSettings
import com.siam38.livesubpro.settings.SttBackend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptionSettingsTest {

    @Test
    fun defaults_sourceLanguage_isChinese() {
        assertEquals("zh", CaptionSettings().sourceLanguageCode)
    }

    @Test
    fun defaults_targetLanguage_isEnglish() {
        assertEquals("en", CaptionSettings().targetLanguageCode)
    }

    @Test
    fun defaults_audioSource_isSystem() {
        assertEquals(AudioSource.SYSTEM, CaptionSettings().audioSource)
    }

    @Test
    fun defaults_autoDetect_isFalse() {
        assertFalse(CaptionSettings().autoDetectSource)
    }

    @Test
    fun defaults_showOriginal_isFalse() {
        assertFalse(CaptionSettings().showOriginal)
    }

    @Test
    fun defaults_textSize_is22() {
        assertEquals(22f, CaptionSettings().textSizeSp)
    }

    @Test
    fun defaults_opacity_is072() {
        assertEquals(0.72f, CaptionSettings().overlayOpacity)
    }

    @Test
    fun defaults_broadcastOverlayAndTimeoutSettings() {
        val s = CaptionSettings()
        assertEquals(3, s.captionClearTimeoutSec)
        assertEquals(CaptionSettings.UNSET_POSITION, s.overlayX)
        assertEquals(CaptionSettings.UNSET_POSITION, s.overlayY)
        assertEquals("bottom", s.overlayPositionPreset)
        assertEquals("accurate", s.endpointSensitivity)
        assertEquals("system", s.appThemeMode)
        assertEquals("system", s.uiLanguageCode)
        assertTrue(s.translationEnabled)
        assertTrue(s.overlayAutoHideControls)
        assertFalse(s.overlayLocked)
    }

    @Test
    fun defaults_serverBaseUrl_isNotEmpty() {
        assertTrue(CaptionSettings().serverBaseUrl.isNotBlank())
    }

    @Test
    fun defaults_sttBaseUrl_isNotEmpty() {
        assertTrue(CaptionSettings().sttBaseUrl.isNotBlank())
    }

    @Test
    fun defaults_sttBackend_isLocalTinyAsr() {
        assertEquals(SttBackend.LOCAL_TINYASR, CaptionSettings().sttBackend)
    }

    @Test
    fun copy_preservesOtherFields() {
        val original = CaptionSettings()
        val modified = original.copy(sourceLanguageCode = "vi")
        assertEquals("vi", modified.sourceLanguageCode)
        assertEquals(original.targetLanguageCode, modified.targetLanguageCode)
        assertEquals(original.textSizeSp, modified.textSizeSp)
        assertEquals(original.audioSource, modified.audioSource)
    }
}
