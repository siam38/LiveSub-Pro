package com.siam38.livesubpro.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Semantic studio tokens layered on top of Material 3 for disciplined,
 * zero-clutter broadcast media aesthetics.
 */
@Immutable
data class StudioPalette(
    val liveRed: Color,
    val liveRedContainer: Color,
    val readyGreen: Color,
    val readyGreenContainer: Color,
    val cautionAmber: Color,
    val cautionAmberContainer: Color,
    val hairline: Color,
    val surfaceSubtle: Color,
    val isDark: Boolean
)

private val LightStudioPalette = StudioPalette(
    liveRed = Color(0xFFDC2626),
    liveRedContainer = Color(0xFFFEE2E2),
    readyGreen = Color(0xFF15803D),
    readyGreenContainer = Color(0xFFDCFCE7),
    cautionAmber = Color(0xFFB45309),
    cautionAmberContainer = Color(0xFFFEF3C7),
    hairline = Color(0xFFE3E6EC),
    surfaceSubtle = Color(0xFFEEF1F6),
    isDark = false
)

private val DarkStudioPalette = StudioPalette(
    liveRed = Color(0xFFF87171),
    liveRedContainer = Color(0xFF3A151A),
    readyGreen = Color(0xFF4ADE80),
    readyGreenContainer = Color(0xFF0E2C1B),
    cautionAmber = Color(0xFFFBBF24),
    cautionAmberContainer = Color(0xFF31240C),
    hairline = Color(0xFF212838),
    surfaceSubtle = Color(0xFF171D2A),
    isDark = true
)

val LocalStudioPalette = staticCompositionLocalOf { LightStudioPalette }

private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0EAFF),
    onPrimaryContainer = Color(0xFF0C235B),
    secondary = Color(0xFF475467),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8ECF3),
    onSecondaryContainer = Color(0xFF161E2B),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD8F3FE),
    onTertiaryContainer = Color(0xFF062C42),
    background = Color(0xFFF5F6F8),
    onBackground = Color(0xFF0F131A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F131A),
    surfaceVariant = Color(0xFFEBEEF4),
    onSurfaceVariant = Color(0xFF566070),
    outline = Color(0xFFC7CEDB),
    outlineVariant = Color(0xFFE3E6EC),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5B9BFF),
    onPrimary = Color(0xFF06193B),
    primaryContainer = Color(0xFF162C56),
    onPrimaryContainer = Color(0xFFDBE8FF),
    secondary = Color(0xFF97A4B8),
    onSecondary = Color(0xFF121824),
    secondaryContainer = Color(0xFF1B2230),
    onSecondaryContainer = Color(0xFFDCE3F0),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF052436),
    tertiaryContainer = Color(0xFF0D3349),
    onTertiaryContainer = Color(0xFFCDEFFD),
    background = Color(0xFF0A0D12),
    onBackground = Color(0xFFF3F5FA),
    surface = Color(0xFF121620),
    onSurface = Color(0xFFF3F5FA),
    surfaceVariant = Color(0xFF1B2130),
    onSurfaceVariant = Color(0xFF929EB0),
    outline = Color(0xFF333D52),
    outlineVariant = Color(0xFF212838),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3A151A),
    onErrorContainer = Color(0xFFFECACA)
)

private val LiveSubTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.5.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.5.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.5.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.7.sp
    )
)

private val LiveSubShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun LiveSubProTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode.lowercase()) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val studioPalette = if (darkTheme) DarkStudioPalette else LightStudioPalette
    CompositionLocalProvider(LocalStudioPalette provides studioPalette) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = LiveSubTypography,
            shapes = LiveSubShapes,
            content = content
        )
    }
}
