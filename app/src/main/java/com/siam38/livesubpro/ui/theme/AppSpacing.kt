package com.siam38.livesubpro.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Strict 4dp spacing grid contract used across redesigned Material 3 Expressive screens.
 * Every padding, gap, and structural dimension is a multiple of 4dp (with 2dp reserved
 * exclusively for Material 3 Expressive segmented-list gaps).
 */
object AppSpacing {
    val segmentedGap: Dp = 2.dp
    val xxs: Dp = 4.dp
    val xs: Dp = 8.dp
    val sm: Dp = 12.dp
    val md: Dp = 16.dp
    val lg: Dp = 24.dp
    val xl: Dp = 32.dp
    val xxl: Dp = 48.dp

    /** Minimum WCAG / Android touch target dimension. */
    val minTouchTarget: Dp = 48.dp

    /** Maximum comfortable single-pane reading width on medium+ windows ("Reveal, not stretch"). */
    val maxSinglePaneWidth: Dp = 520.dp
}

/**
 * Physics-first spring motion tokens aligned with Material 3 Expressive spatial vs. effects motion.
 */
object AppMotion {
    fun <T> spatialSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> snappySpatial(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> effectsSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    /** Stagger delay per item capped at 300ms total so long lists stay responsive. */
    fun staggerDelayMs(index: Int, stepMs: Int = 28): Int =
        (index.coerceAtLeast(0) * stepMs).coerceAtMost(300)
}
