package com.siam38.livesubpro.overlay

import com.siam38.livesubpro.speech.RecognitionStatus

data class OverlayUiState(
    val originalText: String = "",
    val translatedText: String = "",
    val transcriptText: String = "",
    val livePartialText: String = "",
    val status: RecognitionStatus = RecognitionStatus.IDLE,
    val statusDetail: String? = null,
    val textSizeSp: Float = 22f,
    val opacity: Float = 0.72f,
    val showOriginal: Boolean = false,
    val minimized: Boolean = false,
    val sourceCode: String = "zh",
    val targetCode: String = "en",
    val translationEnabled: Boolean = true,
    val statsText: String = "",
    val themeId: String = OverlayThemeCatalog.FREE_THEME_ID,
    val fontId: String = OverlayFontCatalog.FREE_FONT_ID,
    val widthPercent: Int = 92,
    val maxLines: Int = 3,
    val textAlignment: String = "center",
    val boldText: Boolean = true,
    val textOutline: Boolean = true,
    val cornerRadiusDp: Int = 16,
    val originalAbove: Boolean = true,
    val captionClearTimeoutSec: Int = 3,
    val autoHideControls: Boolean = true,
    val locked: Boolean = false,
    val positionPreset: String = "bottom",
    val recentCues: List<String> = emptyList(),
    val lastActivityAtMs: Long = 0L,
    val uiLanguageCode: String = "en"
)
