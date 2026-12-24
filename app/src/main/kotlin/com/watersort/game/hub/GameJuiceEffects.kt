package com.watersort.game.hub

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Reusable burst event in normalized board coordinates (0f..1f, 0f..1f).
 */
data class JuiceBurstEvent(
    val id: Long,
    val normX: Float,
    val normY: Float,
    val color: Color,
    val particleCount: Int = 14
)

/**
 * Reusable floating score / combo callout popup.
 */
data class FloatingCallout(
    val id: Long,
    val text: String,
    val color: Color = Color(0xFFFDE047),
    val normX: Float = 0.5f,
    val normY: Float = 0.45f
)

/**
 * Tactile spring press scale modifier for cards, tiles, and arcade buttons.
 */
fun Modifier.bouncyClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    onClick: () -> Unit
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessHigh
        ),
        label = "bouncyPress"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick
        )
}

/**
 * Renders one or more radial sparkle particle bursts cleanly over any game board.
 */
@Composable
fun BoardJuiceBurstOverlay(
    bursts: List<JuiceBurstEvent>,
    modifier: Modifier = Modifier
) {
    bursts.forEach { burst ->
        SingleJuiceBurst(burst = burst, modifier = modifier)
    }
}

@Composable
private fun SingleJuiceBurst(
    burst: JuiceBurstEvent,
    modifier: Modifier = Modifier
) {
    val anim = remember(burst.id) { Animatable(0f) }
    LaunchedEffect(burst.id) {
        anim.snapTo(0f)
        anim.animateTo(1f, animationSpec = tween(560, easing = FastOutSlowInEasing))
    }

    val particles = remember(burst.id) {
        val rng = Random(burst.id * 97L + 13L)
        List(burst.particleCount) { i ->
            val angle = (2.0 * PI * i / burst.particleCount).toFloat() + (rng.nextFloat() - 0.5f) * 0.35f
            val speed = 0.55f + rng.nextFloat() * 0.85f
            val radius = 3.5f + rng.nextFloat() * 5.5f
            Triple(angle, speed, radius)
        }
    }

    if (anim.value >= 0.99f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = anim.value
        val cx = burst.normX * size.width
        val cy = burst.normY * size.height
        val maxDist = minOf(size.width, size.height) * 0.19f
        val alpha = (1f - p).coerceIn(0f, 1f)

        // Subtle expanding shockwave ring
        drawCircle(
            color = burst.color.copy(alpha = alpha * 0.45f),
            radius = maxDist * 0.55f * p,
            center = Offset(cx, cy),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f * alpha)
        )

        particles.forEachIndexed { idx, (angle, speed, rad) ->
            val d = maxDist * speed * p
            val x = cx + cos(angle) * d
            val y = cy + sin(angle) * d + p * p * maxDist * 0.28f
            val c = when (idx % 3) {
                0 -> Color.White
                1 -> Color(0xFFFDE047)
                else -> burst.color
            }
            drawCircle(
                color = c.copy(alpha = alpha),
                radius = rad * (1f - p * 0.45f),
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Floating score / combo text banner that pops in and gently drifts upward before fading out.
 */
@Composable
fun FloatingCalloutOverlay(
    callout: FloatingCallout?,
    modifier: Modifier = Modifier
) {
    if (callout == null) return
    val progress = remember(callout.id) { Animatable(0f) }
    LaunchedEffect(callout.id) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(820, easing = LinearEasing))
    }
    if (progress.value >= 0.99f) return

    val p = progress.value
    val scale = when {
        p < 0.18f -> 0.55f + (p / 0.18f) * 0.62f
        p < 0.34f -> 1.17f - ((p - 0.18f) / 0.16f) * 0.17f
        else -> 1.0f
    }
    val alpha = when {
        p < 0.12f -> p / 0.12f
        p > 0.72f -> (1f - p) / 0.28f
        else -> 1f
    }.coerceIn(0f, 1f)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = callout.text,
            style = TextStyle(
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                color = callout.color.copy(alpha = alpha),
                shadow = Shadow(
                    color = Color(0xBB000000),
                    offset = Offset(0f, 3f),
                    blurRadius = 8f
                )
            ),
            modifier = Modifier
                .offset(y = (-p * 68f).dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        )
    }
}
