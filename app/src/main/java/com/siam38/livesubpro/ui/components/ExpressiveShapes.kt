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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.siam38.livesubpro.ui.theme.AppMotion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Material 3 Expressive scalloped Cookie shape (e.g., 9-lobed hero toggle, 12-lobed backdrop,
 * 7-lobed badge), inspired by FlClash / Prism UI's organic morphing status controls.
 *
 * When [morphProgress] == 0f, renders a pure circle; when == 1f, renders the full scalloped
 * cookie with [lobes] smooth sinusoidal petals of depth [amplitude].
 */
class ExpressiveCookieShape(
    private val lobes: Int = 9,
    private val morphProgress: Float = 1f,
    private val amplitude: Float = 0.085f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = min(cx, cy)
        val effectiveAmp = (amplitude * morphProgress.coerceIn(0f, 1.15f)).coerceIn(0f, 0.22f)
        val steps = (lobes * 14).coerceIn(72, 180)
        val path = Path()
        for (i in 0..steps) {
            val theta = (2.0 * PI * i) / steps
            val r = baseRadius * (1f - effectiveAmp + effectiveAmp * cos(lobes * theta).toFloat())
            val x = cx + r * cos(theta).toFloat()
            val y = cy + r * sin(theta).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ExpressiveCookieShape) return false
        return lobes == other.lobes &&
            morphProgress == other.morphProgress &&
            amplitude == other.amplitude
    }

    override fun hashCode(): Int {
        var result = lobes
        result = 31 * result + morphProgress.hashCode()
        result = 31 * result + amplitude.hashCode()
        return result
    }
}

/**
 * Tactile spring squish on press (mirroring FlClash's ElasticPress) without interfering
 * with scroll or click detection. Pass the clickable's [interactionSource] so press state
 * stays perfectly synchronized with ripple and click.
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
 * Subtle one-shot staggered entrance for bento dashboard cards, capped cleanly under 240ms
 * total stagger so screens glide in without delaying user interaction.
 */
fun Modifier.staggeredEntrance(
    index: Int,
    stepMs: Int = 35
): Modifier = composed {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val wait = AppMotion.staggerDelayMs(index, stepMs).coerceAtMost(210)
        if (wait > 0) delay(wait.toLong())
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = AppMotion.effectsSpring(),
        label = "staggerAlpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 18f,
        animationSpec = AppMotion.spatialSpring(),
        label = "staggerOffset"
    )
    this.graphicsLayer {
        this.alpha = alpha
        translationY = offsetY
    }
}

/**
 * FlClash-inspired smooth quadratic Bézier area sparkline with vertical gradient fade.
 * Renders a living signal curve inside Bento telemetry cards:
 * - When [active] is true and [samples] has live data, smoothly plots real audio RMS / telemetry history.
 * - When idle, draws a calm, subtly breathing organic studio wave so the card feels alive without noise.
 */
@Composable
fun SparklineAreaCanvas(
    samples: List<Float>,
    active: Boolean,
    lineColor: Color,
    modifier: Modifier = Modifier,
    phaseOffset: Float = 0f
) {
    val infinite = rememberInfiniteTransition(label = "sparklineBreath")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (active) 2400 else 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sparklinePhase"
    )

    val fillBrush = remember(lineColor, active) {
        Brush.verticalGradient(
            colors = listOf(
                lineColor.copy(alpha = if (active) 0.28f else 0.14f),
                lineColor.copy(alpha = 0.01f)
            )
        )
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 4f || h <= 4f) return@Canvas

        val count = 18
        val points = FloatArray(count)
        val hasLive = active && samples.isNotEmpty()
        for (i in 0 until count) {
            val t = i.toFloat() / (count - 1)
            val value = if (hasLive) {
                val sampleIdx = ((i.toFloat() / (count - 1)) * (samples.size - 1)).toInt()
                    .coerceIn(0, samples.lastIndex)
                val base = samples[sampleIdx].coerceIn(0.06f, 0.96f)
                val ripple = (sin(t * 2.5 * PI + phase + phaseOffset) * 0.04).toFloat()
                (base + ripple).coerceIn(0.08f, 0.95f)
            } else {
                // Calm organic dual-harmonic studio baseline
                val wave1 = sin(t * 2.1 * PI + phase + phaseOffset) * 0.16
                val wave2 = sin(t * 4.3 * PI - phase * 0.6 + phaseOffset) * 0.08
                (0.42 + wave1 + wave2).toFloat().coerceIn(0.14f, 0.78f)
            }
            points[i] = value
        }

        val topPad = 4.dp.toPx()
        val bottomPad = 2.dp.toPx()
        val usableH = (h - topPad - bottomPad).coerceAtLeast(4f)
        val stepX = w / (count - 1)

        val linePath = Path()
        val areaPath = Path()

        var prevX = 0f
        var prevY = topPad + usableH * (1f - points[0])
        linePath.moveTo(prevX, prevY)
        areaPath.moveTo(0f, h)
        areaPath.lineTo(prevX, prevY)

        for (i in 1 until count) {
            val curX = i * stepX
            val curY = topPad + usableH * (1f - points[i])
            val midX = (prevX + curX) / 2f
            val midY = (prevY + curY) / 2f
            linePath.quadraticTo(prevX, prevY, midX, midY)
            areaPath.quadraticTo(prevX, prevY, midX, midY)
            prevX = curX
            prevY = curY
        }
        linePath.lineTo(prevX, prevY)
        areaPath.lineTo(prevX, prevY)
        areaPath.lineTo(w, h)
        areaPath.close()

        drawPath(path = areaPath, brush = fillBrush)
        drawPath(
            path = linePath,
            color = lineColor.copy(alpha = if (active) 0.95f else 0.68f),
            style = Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}
