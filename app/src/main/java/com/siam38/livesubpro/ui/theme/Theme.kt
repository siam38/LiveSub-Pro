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

/** Full 29-role Material 3 Light ColorScheme with tonal surface container hierarchy. */
private val LightColors = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBE8FF),
    onPrimaryContainer = Color(0xFF0C235B),
    secondary = Color(0xFF475467),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDDE5F2),
    onSecondaryContainer = Color(0xFF161E2B),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD8F3FE),
    onTertiaryContainer = Color(0xFF062C42),
    background = Color(0xFFF4F6FA),
    onBackground = Color(0xFF0F131A),
    surface = Color(0xFFF4F6FA),
    onSurface = Color(0xFF0F131A),
    surfaceVariant = Color(0xFFE7ECF4),
    onSurfaceVariant = Color(0xFF4E5868),
    surfaceTint = Color(0xFF2563EB),
    inverseSurface = Color(0xFF1C2230),
    inverseOnSurface = Color(0xFFF1F4FA),
    inversePrimary = Color(0xFF93BCFF),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    outline = Color(0xFFB8C2D2),
    outlineVariant = Color(0xFFDCE2EC),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDADFE9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFD),
    surfaceContainer = Color(0xFFEEF2F8),
    surfaceContainerHigh = Color(0xFFE4E9F3),
    surfaceContainerHighest = Color(0xFFD9E1EE)
)

/** Full 29-role Material 3 Dark ColorScheme with calm Broadcast Studio tonal elevation ladder. */
private val DarkColors = darkColorScheme(
    primary = Color(0xFF6BA6FF),
    onPrimary = Color(0xFF061B42),
    primaryContainer = Color(0xFF153061),
    onPrimaryContainer = Color(0xFFDCEAFF),
    secondary = Color(0xFFA2B0C6),
    onSecondary = Color(0xFF121A28),
    secondaryContainer = Color(0xFF202B3E),
    onSecondaryContainer = Color(0xFFDCE6F7),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF052436),
    tertiaryContainer = Color(0xFF0E354C),
    onTertiaryContainer = Color(0xFFCDEFFD),
    background = Color(0xFF0A0D13),
    onBackground = Color(0xFFF2F5FA),
    surface = Color(0xFF0D1119),
    onSurface = Color(0xFFF2F5FA),
    surfaceVariant = Color(0xFF1B2231),
    onSurfaceVariant = Color(0xFF96A3B8),
    surfaceTint = Color(0xFF6BA6FF),
    inverseSurface = Color(0xFFE7ECF6),
    inverseOnSurface = Color(0xFF141923),
    inversePrimary = Color(0xFF2563EB),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3D161C),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF39455D),
    outlineVariant = Color(0xFF232B3C),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2A3347),
    surfaceDim = Color(0xFF080B10),
    surfaceContainerLowest = Color(0xFF070A0F),
    surfaceContainerLow = Color(0xFF111621),
    surfaceContainer = Color(0xFF161C29),
    surfaceContainerHigh = Color(0xFF1D2536),
    surfaceContainerHighest = Color(0xFF253045)
)

private val LiveSubTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.6).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.4).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.25).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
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
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp
    )
)

private val LiveSubShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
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
