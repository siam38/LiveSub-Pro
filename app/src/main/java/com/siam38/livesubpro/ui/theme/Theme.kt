package com.siam38.livesubpro.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Curated accent palettes inspired by FlClash (Studio Cobalt, Warm Amber Obsidian,
 * Broadcast Mint, Studio Iris, Cinema Coral, and Android 12+ Dynamic Material You).
 */
enum class AppAccentTheme(
    val id: String,
    val label: String,
    val swatchLight: Color,
    val swatchDark: Color
) {
    COBALT("cobalt", "Cobalt", Color(0xFF2563EB), Color(0xFF6BA6FF)),
    AMBER("amber", "Amber", Color(0xFFEA7600), Color(0xFFFF9E44)),
    EMERALD("emerald", "Mint", Color(0xFF059669), Color(0xFF34D399)),
    VIOLET("violet", "Iris", Color(0xFF7C3AED), Color(0xFFA78BFA)),
    ROSE("rose", "Coral", Color(0xFFE11D48), Color(0xFFFB7185)),
    DYNAMIC("dynamic", "Wallpaper", Color(0xFF4F46E5), Color(0xFF93C5FD));

    companion object {
        fun fromId(id: String): AppAccentTheme =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: COBALT
    }
}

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
    hairline = Color(0xFFE2E6EE),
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
    hairline = Color(0xFF242A36),
    surfaceSubtle = Color(0xFF1A202C),
    isDark = true
)

val LocalStudioPalette = staticCompositionLocalOf { LightStudioPalette }

// --- 29-role Curated Palettes ---

private val CobaltLight = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBE8FF),
    onPrimaryContainer = Color(0xFF0C235B),
    secondary = Color(0xFF475467),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F4),
    onSecondaryContainer = Color(0xFF161E2B),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD8F3FE),
    onTertiaryContainer = Color(0xFF062C42),
    background = Color(0xFFF3F5FA),
    onBackground = Color(0xFF0F131A),
    surface = Color(0xFFF3F5FA),
    onSurface = Color(0xFF0F131A),
    surfaceVariant = Color(0xFFE6EBF3),
    onSurfaceVariant = Color(0xFF525D6E),
    surfaceTint = Color(0xFF2563EB),
    inverseSurface = Color(0xFF1C2230),
    inverseOnSurface = Color(0xFFF1F4FA),
    inversePrimary = Color(0xFF93BCFF),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    outline = Color(0xFFB8C2D2),
    outlineVariant = Color(0xFFE0E5EE),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFDADFE9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFEEF2F8),
    surfaceContainerHigh = Color(0xFFE5EAF3),
    surfaceContainerHighest = Color(0xFFD9E1EE)
)

private val CobaltDark = darkColorScheme(
    primary = Color(0xFF6BA6FF),
    onPrimary = Color(0xFF061B42),
    primaryContainer = Color(0xFF173264),
    onPrimaryContainer = Color(0xFFDCEAFF),
    secondary = Color(0xFFA2B0C6),
    onSecondary = Color(0xFF121A28),
    secondaryContainer = Color(0xFF222D40),
    onSecondaryContainer = Color(0xFFDCE6F7),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF052436),
    tertiaryContainer = Color(0xFF0E354C),
    onTertiaryContainer = Color(0xFFCDEFFD),
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFF3F6FB),
    surface = Color(0xFF0E121A),
    onSurface = Color(0xFFF3F6FB),
    surfaceVariant = Color(0xFF1C2332),
    onSurfaceVariant = Color(0xFF98A5BA),
    surfaceTint = Color(0xFF6BA6FF),
    inverseSurface = Color(0xFFE7ECF6),
    inverseOnSurface = Color(0xFF141923),
    inversePrimary = Color(0xFF2563EB),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3D161C),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF3B475F),
    outlineVariant = Color(0xFF232B3B),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF2B3448),
    surfaceDim = Color(0xFF080A0F),
    surfaceContainerLowest = Color(0xFF070A0F),
    surfaceContainerLow = Color(0xFF141924),
    surfaceContainer = Color(0xFF19202E),
    surfaceContainerHigh = Color(0xFF212A3C),
    surfaceContainerHighest = Color(0xFF2A354B)
)

/** FlClash signature warm obsidian + amber palette */
private val AmberLight = lightColorScheme(
    primary = Color(0xFFDF6C00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE5CC),
    onPrimaryContainer = Color(0xFF4A2000),
    secondary = Color(0xFF6B5B4D),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF2E6DA),
    onSecondaryContainer = Color(0xFF2B2118),
    tertiary = Color(0xFF15803D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDCFCE7),
    onTertiaryContainer = Color(0xFF0B3B1E),
    background = Color(0xFFF8F6F3),
    onBackground = Color(0xFF171411),
    surface = Color(0xFFF8F6F3),
    onSurface = Color(0xFF171411),
    surfaceVariant = Color(0xFFEDE8E2),
    onSurfaceVariant = Color(0xFF665D54),
    surfaceTint = Color(0xFFDF6C00),
    inverseSurface = Color(0xFF24201C),
    inverseOnSurface = Color(0xFFF8F4F0),
    inversePrimary = Color(0xFFFFB469),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    outline = Color(0xFFCBBFB2),
    outlineVariant = Color(0xFFE6DFD7),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE3DDD6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF2EEE9),
    surfaceContainerHigh = Color(0xFFEAE4DD),
    surfaceContainerHighest = Color(0xFFE0D8CF)
)

private val AmberDark = darkColorScheme(
    primary = Color(0xFFFFA043),
    onPrimary = Color(0xFF291300),
    primaryContainer = Color(0xFF47280B),
    onPrimaryContainer = Color(0xFFFFE2C4),
    secondary = Color(0xFFC9B6A3),
    onSecondary = Color(0xFF241B12),
    secondaryContainer = Color(0xFF2E2720),
    onSecondaryContainer = Color(0xFFF2E6DA),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF082E17),
    tertiaryContainer = Color(0xFF113520),
    onTertiaryContainer = Color(0xFFBBF7D0),
    background = Color(0xFF100F0D),
    onBackground = Color(0xFFF7F4F0),
    surface = Color(0xFF13110F),
    onSurface = Color(0xFFF7F4F0),
    surfaceVariant = Color(0xFF25211D),
    onSurfaceVariant = Color(0xFFA89E94),
    surfaceTint = Color(0xFFFFA043),
    inverseSurface = Color(0xFFF2ECE6),
    inverseOnSurface = Color(0xFF1B1815),
    inversePrimary = Color(0xFFDF6C00),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3D161C),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF4D443B),
    outlineVariant = Color(0xFF2D2823),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF38322C),
    surfaceDim = Color(0xFF0B0A09),
    surfaceContainerLowest = Color(0xFF0A0908),
    surfaceContainerLow = Color(0xFF1A1815),
    surfaceContainer = Color(0xFF211E1A),
    surfaceContainerHigh = Color(0xFF2B2722),
    surfaceContainerHighest = Color(0xFF35302A)
)

private val EmeraldLight = CobaltLight.copy(
    primary = Color(0xFF059669),
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondaryContainer = Color(0xFFDDEEE8),
    onSecondaryContainer = Color(0xFF102A22),
    surfaceTint = Color(0xFF059669),
    inversePrimary = Color(0xFF6EE7B7)
)

private val EmeraldDark = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF04261A),
    primaryContainer = Color(0xFF0D3D2D),
    onPrimaryContainer = Color(0xFFCFFCEB),
    secondary = Color(0xFF9EBDB1),
    onSecondary = Color(0xFF11241D),
    secondaryContainer = Color(0xFF1B2E28),
    onSecondaryContainer = Color(0xFFD8EFE6),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF052436),
    tertiaryContainer = Color(0xFF0E354C),
    onTertiaryContainer = Color(0xFFCDEFFD),
    background = Color(0xFF0A0F0E),
    onBackground = Color(0xFFF1F7F5),
    surface = Color(0xFF0D1412),
    onSurface = Color(0xFFF1F7F5),
    surfaceVariant = Color(0xFF1A2522),
    onSurfaceVariant = Color(0xFF91A8A0),
    surfaceTint = Color(0xFF34D399),
    inverseSurface = Color(0xFFE5F2EE),
    inverseOnSurface = Color(0xFF111B18),
    inversePrimary = Color(0xFF059669),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3D161C),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF354A43),
    outlineVariant = Color(0xFF202E29),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF283A34),
    surfaceDim = Color(0xFF070B0A),
    surfaceContainerLowest = Color(0xFF060A09),
    surfaceContainerLow = Color(0xFF121B18),
    surfaceContainer = Color(0xFF17221F),
    surfaceContainerHigh = Color(0xFF1F2D29),
    surfaceContainerHighest = Color(0xFF283934)
)

private val VioletLight = CobaltLight.copy(
    primary = Color(0xFF7C3AED),
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondaryContainer = Color(0xFFE8E3F6),
    onSecondaryContainer = Color(0xFF1E1633),
    surfaceTint = Color(0xFF7C3AED),
    inversePrimary = Color(0xFFC4B5FD)
)

private val VioletDark = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF230B59),
    primaryContainer = Color(0xFF311F61),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFFB4AACB),
    onSecondary = Color(0xFF1D182B),
    secondaryContainer = Color(0xFF262138),
    onSecondaryContainer = Color(0xFFE7E1F6),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF052436),
    tertiaryContainer = Color(0xFF0E354C),
    onTertiaryContainer = Color(0xFFCDEFFD),
    background = Color(0xFF0D0C14),
    onBackground = Color(0xFFF4F2FA),
    surface = Color(0xFF110F19),
    onSurface = Color(0xFFF4F2FA),
    surfaceVariant = Color(0xFF201D2E),
    onSurfaceVariant = Color(0xFFA19AB5),
    surfaceTint = Color(0xFFA78BFA),
    inverseSurface = Color(0xFFEBE8F5),
    inverseOnSurface = Color(0xFF171422),
    inversePrimary = Color(0xFF7C3AED),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3D161C),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF423C59),
    outlineVariant = Color(0xFF272338),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF322D45),
    surfaceDim = Color(0xFF09080E),
    surfaceContainerLowest = Color(0xFF08070D),
    surfaceContainerLow = Color(0xFF161421),
    surfaceContainer = Color(0xFF1C1A2B),
    surfaceContainerHigh = Color(0xFF252236),
    surfaceContainerHighest = Color(0xFF2F2B45)
)

private val RoseLight = CobaltLight.copy(
    primary = Color(0xFFE11D48),
    primaryContainer = Color(0xFFFFE4E6),
    onPrimaryContainer = Color(0xFF4C0519),
    secondaryContainer = Color(0xFFF5E1E5),
    onSecondaryContainer = Color(0xFF2D151B),
    surfaceTint = Color(0xFFE11D48),
    inversePrimary = Color(0xFFFDA4AF)
)

private val RoseDark = darkColorScheme(
    primary = Color(0xFFFB7185),
    onPrimary = Color(0xFF420614),
    primaryContainer = Color(0xFF541827),
    onPrimaryContainer = Color(0xFFFFE4E6),
    secondary = Color(0xFFC9AAB0),
    onSecondary = Color(0xFF29171B),
    secondaryContainer = Color(0xFF322025),
    onSecondaryContainer = Color(0xFFF4E1E5),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF2E1E04),
    tertiaryContainer = Color(0xFF422C08),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF110D0F),
    onBackground = Color(0xFFFAF2F4),
    surface = Color(0xFF151013),
    onSurface = Color(0xFFFAF2F4),
    surfaceVariant = Color(0xFF261D21),
    onSurfaceVariant = Color(0xFFB39AA0),
    surfaceTint = Color(0xFFFB7185),
    inverseSurface = Color(0xFFF5EAEB),
    inverseOnSurface = Color(0xFF1F1618),
    inversePrimary = Color(0xFFE11D48),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF3D161C),
    onErrorContainer = Color(0xFFFECACA),
    outline = Color(0xFF523E44),
    outlineVariant = Color(0xFF302327),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF3E2E33),
    surfaceDim = Color(0xFF0B080A),
    surfaceContainerLowest = Color(0xFF0A0708),
    surfaceContainerLow = Color(0xFF1B1518),
    surfaceContainer = Color(0xFF221B1F),
    surfaceContainerHigh = Color(0xFF2C2328),
    surfaceContainerHighest = Color(0xFF372C32)
)

internal fun resolveColorScheme(
    accent: AppAccentTheme,
    darkTheme: Boolean,
    amoledDark: Boolean,
    dynamicScheme: ColorScheme? = null
): ColorScheme {
    val base = if (accent == AppAccentTheme.DYNAMIC && dynamicScheme != null) {
        dynamicScheme
    } else {
        when (accent) {
            AppAccentTheme.AMBER -> if (darkTheme) AmberDark else AmberLight
            AppAccentTheme.EMERALD -> if (darkTheme) EmeraldDark else EmeraldLight
            AppAccentTheme.VIOLET -> if (darkTheme) VioletDark else VioletLight
            AppAccentTheme.ROSE -> if (darkTheme) RoseDark else RoseLight
            AppAccentTheme.COBALT, AppAccentTheme.DYNAMIC -> if (darkTheme) CobaltDark else CobaltLight
        }
    }
    return if (darkTheme && amoledDark) {
        base.copy(
            background = Color(0xFF000000),
            surface = Color(0xFF050507),
            surfaceDim = Color(0xFF000000),
            surfaceContainerLowest = Color(0xFF000000),
            surfaceContainerLow = Color(0xFF0F1014),
            surfaceContainer = Color(0xFF15171D),
            surfaceContainerHigh = Color(0xFF1D2028),
            surfaceContainerHighest = Color(0xFF272B36),
            outlineVariant = Color(0xFF1E222B)
        )
    } else {
        base
    }
}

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
        letterSpacing = 0.2.sp
    )
)

private val LiveSubShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LiveSubProTheme(
    themeMode: String = "system",
    accentTheme: String = "cobalt",
    amoledDark: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode.lowercase()) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val accent = AppAccentTheme.fromId(accentTheme)
    val context = LocalContext.current
    val dynamicScheme = if (accent == AppAccentTheme.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

    val target = resolveColorScheme(
        accent = accent,
        darkTheme = darkTheme,
        amoledDark = amoledDark,
        dynamicScheme = dynamicScheme
    )

    // Smooth animated theme transitions across mode & accent changes
    val spec = AppMotion.effectsSpring<Color>()
    val animPrimary = animateColorAsState(target.primary, spec, label = "themePrimary").value
    val animPrimaryC = animateColorAsState(target.primaryContainer, spec, label = "themePrimaryC").value
    val animSecondaryC = animateColorAsState(target.secondaryContainer, spec, label = "themeSecondaryC").value
    val animBg = animateColorAsState(target.background, spec, label = "themeBg").value
    val animSurface = animateColorAsState(target.surface, spec, label = "themeSurface").value
    val animScLow = animateColorAsState(target.surfaceContainerLow, spec, label = "themeScLow").value
    val animSc = animateColorAsState(target.surfaceContainer, spec, label = "themeSc").value
    val animScHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "themeScHigh").value

    val animatedScheme = target.copy(
        primary = animPrimary,
        primaryContainer = animPrimaryC,
        secondaryContainer = animSecondaryC,
        background = animBg,
        surface = animSurface,
        surfaceContainerLow = animScLow,
        surfaceContainer = animSc,
        surfaceContainerHigh = animScHigh
    )

    val studioPalette = (if (darkTheme) DarkStudioPalette else LightStudioPalette).copy(
        hairline = target.outlineVariant,
        surfaceSubtle = target.surfaceContainerHigh
    )
    CompositionLocalProvider(LocalStudioPalette provides studioPalette) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = LiveSubTypography,
            shapes = LiveSubShapes,
            content = content
        )
    }
}
