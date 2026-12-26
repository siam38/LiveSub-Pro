package com.siam38.livesubpro.overlay

import android.graphics.Color
import android.graphics.Typeface

data class OverlayTheme(
    val id: String,
    val label: String,
    val backgroundRgb: Int,
    val textRgb: Int,
    val secondaryTextRgb: Int,
    val isLightSurface: Boolean = false,
    val defaultOpacity: Float = 0.72f
)

object OverlayThemeCatalog {
    const val FREE_THEME_ID = "cinema_dark"

    val THEMES: List<OverlayTheme> = listOf(
        OverlayTheme(
            id = "cinema_dark",
            label = "Cinema Dark",
            backgroundRgb = Color.rgb(13, 15, 20),
            textRgb = Color.WHITE,
            secondaryTextRgb = Color.rgb(203, 213, 225),
            defaultOpacity = 0.76f
        ),
        OverlayTheme(
            id = "borderless",
            label = "Outline Only",
            backgroundRgb = Color.BLACK,
            textRgb = Color.WHITE,
            secondaryTextRgb = Color.rgb(226, 232, 240),
            defaultOpacity = 0.0f
        ),
        OverlayTheme(
            id = "highContrast",
            label = "Broadcast Yellow",
            backgroundRgb = Color.BLACK,
            textRgb = Color.rgb(255, 224, 71),
            secondaryTextRgb = Color.rgb(255, 243, 176),
            defaultOpacity = 0.88f
        ),
        OverlayTheme(
            id = "midnight",
            label = "Midnight Slate",
            backgroundRgb = Color.rgb(15, 23, 42),
            textRgb = Color.rgb(241, 245, 249),
            secondaryTextRgb = Color.rgb(148, 163, 184),
            defaultOpacity = 0.82f
        ),
        OverlayTheme(
            id = "frosted_light",
            label = "Frosted Light",
            backgroundRgb = Color.rgb(248, 250, 252),
            textRgb = Color.rgb(15, 23, 42),
            secondaryTextRgb = Color.rgb(71, 85, 105),
            isLightSurface = true,
            defaultOpacity = 0.90f
        )
    )

    fun find(id: String): OverlayTheme {
        val normalized = when (id) {
            "default", "sunset" -> "cinema_dark"
            else -> id
        }
        return THEMES.firstOrNull { it.id == normalized } ?: THEMES.first()
    }
}

data class OverlayFont(val id: String, val label: String, val typeface: Typeface)

object OverlayFontCatalog {
    const val FREE_FONT_ID = "sans"

    val FONTS: List<OverlayFont> = listOf(
        OverlayFont("sans", "Clean Sans", Typeface.SANS_SERIF),
        OverlayFont("condensed", "Broadcast Condensed", Typeface.create("sans-serif-condensed", Typeface.NORMAL)),
        OverlayFont("serif", "Editorial Serif", Typeface.SERIF),
        OverlayFont("monospace", "Monospace", Typeface.MONOSPACE)
    )

    fun find(id: String): OverlayFont {
        val normalized = when (id) {
            "default" -> "sans"
            "rounded" -> "condensed"
            else -> id
        }
        return FONTS.firstOrNull { it.id == normalized } ?: FONTS.first()
    }
}
