package com.siam38.livesubpro.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.ui.theme.AppMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Tactile spring press scale modifier so buttons and studio cards respond smoothly
 * without interfering with scrolling or touch ripples.
 */
fun Modifier.elasticPress(
    interactionSource: InteractionSource,
    pressedScale: Float = 0.965f
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "elasticPressScale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Subtle one-shot staggered entrance for studio cards, capped under 180ms total
 * so transitions glide cleanly without feeling sluggish.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    stepMs: Int = 30
): Modifier = composed {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val wait = AppMotion.staggerDelayMs(index, stepMs).coerceAtMost(180)
        if (wait > 0) delay(wait.toLong())
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = AppMotion.effectsSpring(),
        label = "staggerAlpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 14f,
        animationSpec = AppMotion.spatialSpring(),
        label = "staggerOffset"
    )
    this.graphicsLayer {
        this.alpha = alpha
        translationY = offsetY
    }
}

/**
 * LiveSub Pro's signature vertical Cinema Audio Equalizer ribbon.
 * Draws symmetric vertical rounded pill bars tailored specifically for real-time speech
 * & cinema sound monitoring:
 * - On standby: calm, low-amplitude breathing studio bars.
 * - While live: responsive multi-band bars dancing smoothly to real captured audio RMS.
 */
@Composable
fun CinemaEqualizerCanvas(
    audioLevel: Float,
    active: Boolean,
    barColor: Color,
    idleColor: Color,
    modifier: Modifier = Modifier,
    barCount: Int = 15
) {
    val smoothedLevel by animateFloatAsState(
        targetValue = if (active) audioLevel.coerceIn(0.08f, 1f) else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "eqAudioLevel"
    )
    val infinite = rememberInfiniteTransition(label = "eqRibbon")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 1300 else 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eqPhase"
    )

    val activeBrush = remember(barColor) {
        Brush.verticalGradient(
            colors = listOf(barColor, barColor.copy(alpha = 0.55f))
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 8f || h <= 8f || barCount <= 0) return@Canvas

        val gap = 5.dp.toPx()
        val barWidth = ((w - gap * (barCount - 1)) / barCount).coerceIn(3.dp.toPx(), 7.dp.toPx())
        val totalSpan = barWidth * barCount + gap * (barCount - 1)
        val startX = (w - totalSpan) / 2f
        val midY = h / 2f
        val centerIdx = (barCount - 1) / 2f

        for (i in 0 until barCount) {
            val distNorm = abs(i - centerIdx) / centerIdx.coerceAtLeast(1f)
            // Symmetric bell-curve envelope peaking toward center bars
            val envelope = (1f - distNorm * 0.62f).coerceIn(0.28f, 1f)
            val harmonic = (0.5f + 0.5f * sin(phase + i * 0.72f)).toFloat()
            val harmonic2 = (0.5f + 0.5f * sin(phase * 1.6f - i * 0.45f)).toFloat()

            val frac = if (active) {
                val base = 0.16f + smoothedLevel * 0.76f * envelope
                val dance = (0.35f + 0.65f * (harmonic * 0.65f + harmonic2 * 0.35f))
                (base * dance).coerceIn(0.14f, 0.96f)
            } else {
                val breath = 0.16f + 0.24f * envelope * (0.45f + 0.55f * harmonic)
                breath.coerceIn(0.12f, 0.48f)
            }

            val barH = (h * frac).coerceAtLeast(barWidth)
            val x = startX + i * (barWidth + gap)
            val y = midY - barH / 2f
            val r = barWidth / 2f

            if (active) {
                drawRoundRect(
                    brush = activeBrush,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(r, r)
                )
            } else {
                drawRoundRect(
                    color = idleColor.copy(alpha = 0.55f + 0.35f * envelope),
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barH),
                    cornerRadius = CornerRadius(r, r)
                )
            }
        }
    }
}
