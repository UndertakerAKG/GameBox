package com.watersort.game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import com.watersort.game.engine.BOTTLE_CAPACITY
import com.watersort.game.engine.BottleSkin
import com.watersort.game.engine.WaterColor
import com.watersort.game.ui.ActivePour
import com.watersort.game.ui.CelebrationBurst
import com.watersort.game.ui.theme.GameThemePalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-arena overlay that renders:
 * 1) The flying & tilting source bottle during a pour
 * 2) The glossy curved pouring liquid stream & splash droplets into the target bottle
 */
@Composable
fun PourAnimationOverlay(
    activePour: ActivePour?,
    pourProgress: Float,
    bottleRects: Map<Int, Rect>,
    arenaOrigin: Offset,
    skin: BottleSkin,
    palette: GameThemePalette,
    showSymbols: Boolean,
    modifier: Modifier = Modifier
) {
    if (activePour == null) return
    val srcRectRoot = bottleRects[activePour.fromIndex] ?: return
    val dstRectRoot = bottleRects[activePour.toIndex] ?: return

    val srcRect = srcRectRoot.translate(-arenaOrigin.x, -arenaOrigin.y)
    val dstRect = dstRectRoot.translate(-arenaOrigin.x, -arenaOrigin.y)

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = pourProgress.coerceIn(0f, 1f)
        val moveEnd = 0.24f
        val pourEnd = 0.78f

        // Decide which side of the target bottle to tilt from (avoid screen edge clipping)
        val preferLeftSide = when {
            dstRect.center.x < size.width * 0.28f -> false
            dstRect.center.x > size.width * 0.72f -> true
            else -> srcRect.center.x <= dstRect.center.x
        }
        // If positioned on left of target, tilt clockwise (+angle); if on right, tilt counter-clockwise (-angle)
        val sign = if (preferLeftSide) 1f else -1f

        val pourCenterX = dstRect.center.x - sign * (dstRect.width * 0.72f)
        val pourCenterY = (dstRect.top - srcRect.height * 0.20f).coerceAtLeast(srcRect.height * 0.42f)

        val baseTiltDeg = (54f + (BOTTLE_CAPACITY - activePour.sourceBefore.layers.size) * 4f).coerceAtMost(72f)

        val (curCenterX, curCenterY, curAngleDeg, drainFrac) = when {
            p < moveEnd -> {
                val t = smoothStep(p / moveEnd)
                val arcLift = sin(t * PI.toFloat()) * (-dstRect.height * 0.22f)
                Quad(
                    lerp(srcRect.center.x, pourCenterX, t),
                    lerp(srcRect.center.y, pourCenterY, t) + arcLift,
                    lerp(0f, sign * baseTiltDeg, t),
                    0f
                )
            }

            p <= pourEnd -> {
                val t = ((p - moveEnd) / (pourEnd - moveEnd)).coerceIn(0f, 1f)
                val deeperTilt = baseTiltDeg + t * 12f
                Quad(
                    pourCenterX,
                    pourCenterY,
                    sign * deeperTilt,
                    t
                )
            }

            else -> {
                val t = smoothStep((p - pourEnd) / (1f - pourEnd))
                val arcLift = sin(t * PI.toFloat()) * (-dstRect.height * 0.14f)
                Quad(
                    lerp(pourCenterX, srcRect.center.x, t),
                    lerp(pourCenterY, srcRect.center.y, t) + arcLift,
                    lerp(sign * (baseTiltDeg + 12f), 0f, t),
                    1f
                )
            }
        }

        // Draw pouring stream BEFORE bottle so stream emerges seamlessly from lip
        if (p in moveEnd..pourEnd) {
            val streamT = ((p - moveEnd) / (pourEnd - moveEnd)).coerceIn(0f, 1f)
            val streamFade = when {
                streamT < 0.08f -> streamT / 0.08f
                streamT > 0.90f -> (1f - streamT) / 0.10f
                else -> 1f
            }.coerceIn(0f, 1f)

            // Compute world coordinates of the tilted bottle's mouth lip
            val angleRad = curAngleDeg * PI.toFloat() / 180f
            val localMouthX = sign * (srcRect.width * 0.16f)
            val localMouthY = -srcRect.height * 0.36f
            val rotMouthX = curCenterX + localMouthX * cos(angleRad) - localMouthY * sin(angleRad)
            val rotMouthY = curCenterY + localMouthX * sin(angleRad) + localMouthY * cos(angleRad)

            // Target liquid surface Y rises continuously with streamT
            val dstBottom = dstRect.bottom - dstRect.height * 0.04f - dstRect.width * 0.05f
            val dstUsableH = (dstRect.height * 0.82f) * 0.80f
            val unitH = dstUsableH / activePour.targetBefore.capacity.coerceAtLeast(1)
            val filledUnits = activePour.targetBefore.layers.size + activePour.amount * streamT
            val surfaceY = (dstBottom - filledUnits * unitH).coerceIn(dstRect.top + dstRect.height * 0.16f, dstBottom)
            val targetX = dstRect.center.x

            val streamWidth = (dstRect.width * 0.135f * (0.75f + 0.25f * sin(streamT * 24f))).coerceIn(5f, 14f)
            val streamPath = Path().apply {
                moveTo(rotMouthX, rotMouthY)
                cubicTo(
                    targetX, rotMouthY + (surfaceY - rotMouthY) * 0.18f,
                    targetX, rotMouthY + (surfaceY - rotMouthY) * 0.55f,
                    targetX, surfaceY + 4f
                )
            }

            // Outer liquid stream
            drawPath(
                path = streamPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        activePour.color.lightColor.copy(alpha = 0.95f * streamFade),
                        activePour.color.mainColor.copy(alpha = 0.98f * streamFade)
                    ),
                    startY = rotMouthY,
                    endY = surfaceY
                ),
                style = Stroke(width = streamWidth, cap = StrokeCap.Round)
            )
            // Specular highlight ribbon inside the stream
            drawPath(
                path = streamPath,
                color = Color.White.copy(alpha = 0.42f * streamFade),
                style = Stroke(width = streamWidth * 0.30f, cap = StrokeCap.Round)
            )

            // Splash droplets dancing at impact point!
            for (d in 0 until 5) {
                val dp = (streamT * 4.5f + d * 0.21f) % 1f
                val spread = (d - 2) * dstRect.width * 0.095f
                val dx = targetX + spread * dp
                val dy = surfaceY - sin(dp * PI.toFloat()) * (dstRect.width * 0.26f)
                val radius = (dstRect.width * 0.045f) * (1f - dp) * streamFade
                if (radius > 0.8f) {
                    drawCircle(
                        color = activePour.color.lightColor.copy(alpha = (1f - dp) * 0.9f),
                        radius = radius,
                        center = Offset(dx, dy)
                    )
                }
            }
        }

        // Draw the flying & tilted source bottle
        val topLeftX = curCenterX - srcRect.width / 2f
        val topLeftY = curCenterY - srcRect.height / 2f
        translate(left = topLeftX, top = topLeftY) {
            rotate(
                degrees = curAngleDeg,
                pivot = Offset(srcRect.width / 2f, srcRect.height / 2f)
            ) {
                // Draw at exact source bottle size
                val scaleX = srcRect.width
                val scaleY = srcRect.height
                drawBottleAtSize(
                    size = Size(scaleX, scaleY),
                    bottle = activePour.sourceBefore,
                    skin = skin,
                    palette = palette,
                    showSymbols = showSymbols,
                    wavePhase = p * 18f,
                    drainTopUnits = activePour.amount * drainFrac
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawBottleAtSize(
    size: Size,
    bottle: com.watersort.game.engine.Bottle,
    skin: BottleSkin,
    palette: GameThemePalette,
    showSymbols: Boolean,
    wavePhase: Float,
    drainTopUnits: Float
) {
    // Delegate directly to a custom nested DrawScope sized to the bottle
    val w = size.width
    val h = size.height
    drawContext.transform.inset(
        left = 0f,
        top = 0f,
        right = this.size.width - w,
        bottom = this.size.height - h
    )
    drawBottleArtwork(
        bottle = bottle,
        skin = skin,
        palette = palette,
        showSymbols = showSymbols,
        wavePhase = wavePhase,
        isSelected = false,
        hintHighlightColor = null,
        corkProgress = 0f,
        drainTopUnits = drainTopUnits,
        extraFillColor = null,
        extraFillUnits = 0f,
        isActivelyFilling = false
    )
    drawContext.transform.inset(
        left = 0f,
        top = 0f,
        right = -(this.size.width - w),
        bottom = -(this.size.height - h)
    )
}

/**
 * Sparkle particle burst over a bottle when it completes!
 */
@Composable
fun BottleSparkleOverlay(
    burst: CelebrationBurst?,
    bottleRects: Map<Int, Rect>,
    arenaOrigin: Offset,
    modifier: Modifier = Modifier
) {
    if (burst == null) return
    val rectRoot = bottleRects[burst.bottleIndex] ?: return
    val rect = rectRoot.translate(-arenaOrigin.x, -arenaOrigin.y)

    val progress = remember(burst.id) { Animatable(0f) }
    LaunchedEffect(burst.id) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(720, easing = LinearEasing))
    }

    val particles = remember(burst.id) {
        val rng = Random(burst.id * 31L)
        List(18) {
            val angle = rng.nextFloat() * (2f * PI.toFloat())
            val speed = 0.55f + rng.nextFloat() * 0.95f
            val r = 4f + rng.nextFloat() * 5.5f
            Triple(angle, speed, r)
        }
    }

    if (progress.value >= 0.99f) return

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value
        val origin = Offset(rect.center.x, rect.top + rect.height * 0.22f)
        val maxDist = rect.width * 1.45f
        val alpha = (1f - p).coerceIn(0f, 1f)

        particles.forEachIndexed { idx, (angle, speed, radius) ->
            val dist = maxDist * speed * (1f - (1f - p) * (1f - p))
            val x = origin.x + cos(angle) * dist
            val y = origin.y + sin(angle) * dist + p * p * rect.height * 0.28f
            val color = when (idx % 3) {
                0 -> Color(0xFFFFE066)
                1 -> burst.color.lightColor
                else -> Color.White
            }
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = radius * (1f - p * 0.45f),
                center = Offset(x, y)
            )
        }
    }
}

/**
 * Joyful confetti rain rendered behind the Victory dialog!
 */
@Composable
fun VictoryConfettiOverlay(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val progress = remember { Animatable(0f) }
    LaunchedEffect(visible) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(3200, easing = LinearEasing))
    }

    data class Confetti(
        val startXFrac: Float,
        val speed: Float,
        val swayAmp: Float,
        val swayFreq: Float,
        val sizePx: Float,
        val color: Color,
        val startDelay: Float
    )

    val pieces = remember {
        val rng = Random(2026)
        val colors = WaterColor.entries.take(8).map { it.mainColor } + Color(0xFFFFE066)
        List(56) {
            Confetti(
                startXFrac = rng.nextFloat(),
                speed = 0.75f + rng.nextFloat() * 0.65f,
                swayAmp = 18f + rng.nextFloat() * 36f,
                swayFreq = 2f + rng.nextFloat() * 4f,
                sizePx = 10f + rng.nextFloat() * 10f,
                color = colors[it % colors.size],
                startDelay = rng.nextFloat() * 0.25f
            )
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = progress.value
        for (c in pieces) {
            val localT = ((t - c.startDelay) / (1f - c.startDelay)).coerceIn(0f, 1f)
            if (localT <= 0f) continue
            val y = -40f + localT * (size.height + 120f) * c.speed
            val x = c.startXFrac * size.width + sin(localT * c.swayFreq * PI.toFloat()) * c.swayAmp
            val alpha = ((1f - localT) * 1.4f).coerceIn(0f, 1f)
            rotate(degrees = localT * 360f * c.speed, pivot = Offset(x, y)) {
                drawRect(
                    color = c.color.copy(alpha = alpha),
                    topLeft = Offset(x - c.sizePx / 2f, y - c.sizePx * 0.3f),
                    size = Size(c.sizePx, c.sizePx * 0.6f)
                )
            }
        }
    }
}

private data class Quad(val a: Float, val b: Float, val c: Float, val d: Float)

private fun lerp(start: Float, end: Float, t: Float): Float = start + (end - start) * t

private fun smoothStep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}
