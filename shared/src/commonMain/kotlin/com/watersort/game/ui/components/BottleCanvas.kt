package com.watersort.game.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.watersort.game.engine.BOTTLE_CAPACITY
import com.watersort.game.engine.Bottle
import com.watersort.game.engine.BottleSkin
import com.watersort.game.engine.WaterColor
import com.watersort.game.ui.theme.GameThemePalette
import kotlin.math.PI
import kotlin.math.sin

/**
 * Interactive bottle composable with selection lift, invalid shake, hint glow,
 * live filling level during pour, and cork seal on completion.
 */
@Composable
fun InteractiveBottle(
    bottle: Bottle,
    index: Int,
    width: Dp,
    height: Dp,
    isSelected: Boolean,
    isHiddenForPour: Boolean,
    isHintSource: Boolean,
    isHintTarget: Boolean,
    shakeTriggerId: Long?,
    extraFillColor: WaterColor?,
    extraFillUnits: Float,
    skin: BottleSkin,
    palette: GameThemePalette,
    showSymbols: Boolean,
    onPositioned: (Int, Rect) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val liftY by animateDpAsState(
        targetValue = if (isSelected) (-18).dp else 0.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bottleLift"
    )

    val corkProgress by animateFloatAsState(
        targetValue = if (bottle.isComplete) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "corkSeal"
    )

    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(shakeTriggerId) {
        if (shakeTriggerId != null) {
            shakeOffset.snapTo(0f)
            val steps = listOf(-10f, 10f, -7f, 7f, -4f, 0f)
            for (target in steps) {
                shakeOffset.animateTo(target, animationSpec = tween(38, easing = LinearEasing))
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "bottleAmbient")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val hintPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hintPulse"
    )

    val interactionSource = remember { MutableInteractionSource() }
    val desc = buildString {
        append("第 ${index + 1} 号瓶，")
        if (bottle.isEmpty) append("空瓶")
        else if (bottle.isComplete) append("已完成，${bottle.topColor?.label ?: ""}")
        else append("装有 ${bottle.layers.size} 层液体，顶层 ${bottle.topColor?.label ?: ""}")
    }

    Box(
        modifier = modifier
            .size(width = width, height = height)
            .onGloballyPositioned { coords ->
                onPositioned(index, coords.boundsInRoot())
            }
            .offset(x = shakeOffset.value.dp, y = liftY)
            .semantics {
                contentDescription = desc
                role = Role.Button
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
    ) {
        if (!isHiddenForPour) {
            val textMeasurer = rememberTextMeasurer()
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawBottleArtwork(
                    bottle = bottle,
                    skin = skin,
                    palette = palette,
                    showSymbols = showSymbols,
                    wavePhase = wavePhase,
                    isSelected = isSelected,
                    hintHighlightColor = when {
                        isHintSource -> Color(0xFFFFD166).copy(alpha = hintPulse)
                        isHintTarget -> Color(0xFF4ADE80).copy(alpha = hintPulse)
                        else -> null
                    },
                    corkProgress = corkProgress,
                    drainTopUnits = 0f,
                    extraFillColor = extraFillColor,
                    extraFillUnits = extraFillUnits,
                    isActivelyFilling = extraFillUnits > 0.01f,
                    textMeasurer = textMeasurer
                )
            }
        }
    }
}

/**
 * Shared bottle renderer used by both the grid [InteractiveBottle] and the tilted [PourAnimationOverlay].
 */
fun DrawScope.drawBottleArtwork(
    bottle: Bottle,
    skin: BottleSkin,
    palette: GameThemePalette,
    showSymbols: Boolean,
    wavePhase: Float,
    isSelected: Boolean,
    hintHighlightColor: Color?,
    corkProgress: Float,
    drainTopUnits: Float = 0f,
    extraFillColor: WaterColor? = null,
    extraFillUnits: Float = 0f,
    isActivelyFilling: Boolean = false,
    textMeasurer: TextMeasurer? = null
) {
    val w = size.width
    val h = size.height

    // Reserve top 14% for cork / rim breathing room
    val topMargin = h * 0.14f
    val bottomMargin = h * 0.04f
    val bottleTop = topMargin
    val bottleBottom = h - bottomMargin
    val bottleHeight = bottleBottom - bottleTop

    val bodyPath = buildBottlePath(skin, w, bottleTop, bottleBottom)
    val innerPath = buildInnerLiquidClipPath(skin, w, bottleTop, bottleBottom)

    // Soft selection or hint halo behind bottle
    val glowColor = when {
        hintHighlightColor != null -> hintHighlightColor
        isSelected -> palette.accentPrimary.copy(alpha = 0.55f)
        bottle.isComplete -> Color(0x55FFD166)
        else -> null
    }
    if (glowColor != null) {
        drawPath(
            path = bodyPath,
            color = glowColor.copy(alpha = glowColor.alpha * 0.35f),
            style = Stroke(width = w * 0.14f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
        drawPath(
            path = bodyPath,
            color = glowColor.copy(alpha = glowColor.alpha * 0.7f),
            style = Stroke(width = w * 0.055f, join = StrokeJoin.Round, cap = StrokeCap.Round)
        )
    }

    // Subtle glass backdrop fill
    drawPath(
        path = bodyPath,
        brush = Brush.horizontalGradient(
            colors = listOf(
                palette.glassFill.copy(alpha = (palette.glassFill.alpha * 1.4f).coerceAtMost(0.45f)),
                palette.glassFill,
                Color(0x0A000000)
            )
        )
    )

    // Liquid region spans from bottom of cavity to ~84% up the bottle body
    val liquidBottom = bottleBottom - w * 0.05f
    val liquidUsableHeight = bottleHeight * 0.80f
    val unitHeight = liquidUsableHeight / bottle.capacity.coerceAtLeast(1)

    // Calculate visible layer segments including drain / rise transitions
    val baseCount = bottle.layers.size
    val effectiveBaseFloat = (baseCount.toFloat() - drainTopUnits).coerceAtLeast(0f)
    val totalFillFloat = (effectiveBaseFloat + extraFillUnits).coerceAtMost(bottle.capacity.toFloat())

    if (totalFillFloat > 0.005f) {
        clipPath(innerPath) {
            // Draw each base layer
            val fullBaseLayers = effectiveBaseFloat.toInt()
            val partialTopFraction = effectiveBaseFloat - fullBaseLayers

            for (i in 0 until baseCount) {
                val layerStartUnit = i.toFloat()
                val layerEndUnit = when {
                    i < fullBaseLayers -> (i + 1).toFloat()
                    i == fullBaseLayers && partialTopFraction > 0.005f -> i + partialTopFraction
                    else -> continue
                }
                val isHidden = bottle.isLayerHidden(i)
                val isVeryTop = (extraFillUnits <= 0.005f) && (layerEndUnit >= totalFillFloat - 0.01f)
                drawLiquidLayer(
                    waterColor = bottle.layers[i],
                    isHidden = isHidden,
                    startUnit = layerStartUnit,
                    endUnit = layerEndUnit,
                    liquidBottom = liquidBottom,
                    unitHeight = unitHeight,
                    bottleWidth = w,
                    isTopSurface = isVeryTop,
                    wavePhase = wavePhase,
                    waveAmp = if (isActivelyFilling) w * 0.045f else w * 0.018f,
                    showSymbol = showSymbols
                )
            }

            // Draw newly pouring liquid rising on top
            if (extraFillColor != null && extraFillUnits > 0.005f) {
                drawLiquidLayer(
                    waterColor = extraFillColor,
                    isHidden = false,
                    startUnit = effectiveBaseFloat,
                    endUnit = totalFillFloat,
                    liquidBottom = liquidBottom,
                    unitHeight = unitHeight,
                    bottleWidth = w,
                    isTopSurface = true,
                    wavePhase = wavePhase * 2.2f,
                    waveAmp = w * 0.055f,
                    showSymbol = showSymbols && extraFillUnits > 0.55f
                )
            }

            // Tiny sparkling bubbles inside liquid when filling or complete
            if (isActivelyFilling || bottle.isComplete) {
                val surfaceY = liquidBottom - totalFillFloat * unitHeight
                val bubbleCount = if (isActivelyFilling) 5 else 3
                for (b in 0 until bubbleCount) {
                    val phase = ((wavePhase / (2f * PI.toFloat())) + b * 0.23f) % 1f
                    val bx = w * (0.28f + ((b * 37) % 44) / 100f)
                    val by = liquidBottom - (liquidBottom - surfaceY) * phase
                    if (by > surfaceY + w * 0.05f && by < liquidBottom - w * 0.04f) {
                        drawCircle(
                            color = Color.White.copy(alpha = (1f - phase) * 0.55f),
                            radius = w * (0.022f + (b % 2) * 0.012f),
                            center = Offset(bx, by)
                        )
                    }
                }
            }
        }
    }

    // Specular curved glass shine on left side & soft rim shadow on right
    clipPath(bodyPath) {
        drawRect(
            brush = Brush.horizontalGradient(
                0.0f to Color.Transparent,
                0.14f to palette.glassHighlight,
                0.28f to Color.Transparent,
                0.85f to Color.Transparent,
                0.96f to palette.glassHighlight.copy(alpha = palette.glassHighlight.alpha * 0.45f),
                1.0f to Color.Transparent
            ),
            topLeft = Offset(0f, bottleTop),
            size = Size(w, bottleHeight)
        )
    }

    // Bottle glass outline
    drawPath(
        path = bodyPath,
        color = if (isSelected) palette.accentPrimary else palette.glassStroke,
        style = Stroke(
            width = (w * 0.042f).coerceIn(2.2f, 4.5f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )

    // Flared glass lip rim at the mouth
    val rimWidth = when (skin) {
        BottleSkin.CLASSIC_TUBE -> w * 0.86f
        BottleSkin.POTION_FLASK -> w * 0.56f
        BottleSkin.CRYSTAL_SQUARE -> w * 0.62f
    }
    val rimLeft = (w - rimWidth) / 2f
    val rimHeight = (bottleHeight * 0.055f).coerceAtLeast(6f)
    drawRoundRect(
        color = palette.glassFill.copy(alpha = 0.45f),
        topLeft = Offset(rimLeft, bottleTop - rimHeight * 0.35f),
        size = Size(rimWidth, rimHeight),
        cornerRadius = CornerRadius(rimHeight / 2f, rimHeight / 2f)
    )
    drawRoundRect(
        color = if (isSelected) palette.accentPrimary else palette.glassStroke,
        topLeft = Offset(rimLeft, bottleTop - rimHeight * 0.35f),
        size = Size(rimWidth, rimHeight),
        cornerRadius = CornerRadius(rimHeight / 2f, rimHeight / 2f),
        style = Stroke(width = (w * 0.038f).coerceIn(2f, 4f))
    )

    // Cork stopper drops into mouth when bottle is complete!
    if (corkProgress > 0.01f) {
        val corkW = rimWidth * 0.68f
        val corkH = bottleHeight * 0.115f
        val corkLeft = (w - corkW) / 2f
        val restTop = bottleTop - corkH * 0.55f
        val dropOffset = (1f - corkProgress) * (-bottleHeight * 0.16f)
        val corkTop = restTop + dropOffset

        val corkPath = Path().apply {
            moveTo(corkLeft, corkTop)
            lineTo(corkLeft + corkW, corkTop)
            lineTo(corkLeft + corkW * 0.90f, corkTop + corkH)
            lineTo(corkLeft + corkW * 0.10f, corkTop + corkH)
            close()
        }
        drawPath(
            path = corkPath,
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFFE5B887), Color(0xFFC48B56), Color(0xFF966235))
            ),
            alpha = corkProgress.coerceIn(0f, 1f)
        )
        drawPath(
            path = corkPath,
            color = Color(0xFF754720).copy(alpha = 0.8f * corkProgress.coerceIn(0f, 1f)),
            style = Stroke(width = 2f, join = StrokeJoin.Round)
        )
    }
}

private fun DrawScope.drawLiquidLayer(
    waterColor: WaterColor,
    isHidden: Boolean,
    startUnit: Float,
    endUnit: Float,
    liquidBottom: Float,
    unitHeight: Float,
    bottleWidth: Float,
    isTopSurface: Boolean,
    wavePhase: Float,
    waveAmp: Float,
    showSymbol: Boolean,
    textMeasurer: TextMeasurer? = null
) {
    val yBottom = liquidBottom - startUnit * unitHeight + 1.2f // tiny overlap removes hairline seams
    val yTop = liquidBottom - endUnit * unitHeight

    val mainCol = if (isHidden) Color(0xFF334155) else waterColor.mainColor
    val lightCol = if (isHidden) Color(0xFF475569) else waterColor.lightColor
    val darkCol = if (isHidden) Color(0xFF1E293B) else waterColor.darkColor

    val liquidBrush = Brush.horizontalGradient(
        0.0f to lightCol,
        0.25f to mainCol,
        0.75f to mainCol,
        1.0f to darkCol
    )

    if (isTopSurface) {
        val wavePath = Path().apply {
            moveTo(0f, yBottom)
            lineTo(0f, yTop)
            val steps = 14
            for (s in 0..steps) {
                val frac = s.toFloat() / steps
                val x = bottleWidth * frac
                val dy = sin(frac * PI.toFloat() * 2f + wavePhase) * waveAmp
                lineTo(x, yTop + dy)
            }
            lineTo(bottleWidth, yBottom)
            close()
        }
        drawPath(path = wavePath, brush = liquidBrush)

        // Bright curved meniscus highlight on the top surface
        val meniscusHeight = (bottleWidth * 0.09f).coerceAtLeast(4f)
        drawOval(
            color = lightCol.copy(alpha = 0.65f),
            topLeft = Offset(bottleWidth * 0.14f, yTop - meniscusHeight * 0.35f),
            size = Size(bottleWidth * 0.72f, meniscusHeight)
        )
    } else {
        drawRect(
            brush = liquidBrush,
            topLeft = Offset(0f, yTop),
            size = Size(bottleWidth, (yBottom - yTop).coerceAtLeast(1f))
        )
        // Subtle separator highlight between distinct stacked layers
        drawLine(
            color = Color.White.copy(alpha = 0.16f),
            start = Offset(bottleWidth * 0.12f, yTop + 1f),
            end = Offset(bottleWidth * 0.88f, yTop + 1f),
            strokeWidth = 1.5f
        )
    }

    // Draw '?' for hidden mystery layers or colorblind symbol if enabled
    val layerHeight = yBottom - yTop
    if (layerHeight > 14f && (isHidden || showSymbol) && textMeasurer != null) {
        val label = if (isHidden) "?" else waterColor.symbol
        val px = (layerHeight * 0.56f).coerceIn(14f, bottleWidth * 0.42f)
        val style = TextStyle(
            color = if (isHidden) Color(0xFFFDE047) else Color.White.copy(alpha = 0.92f),
            fontSize = px.toSp(),
            fontWeight = FontWeight.Bold,
            shadow = Shadow(color = Color(0x99000000), offset = Offset(0f, 1.5f), blurRadius = 4f)
        )
        val layout = textMeasurer.measure(label, style)
        drawText(
            textLayoutResult = layout,
            topLeft = Offset(
                (bottleWidth - layout.size.width) / 2f,
                (yTop + yBottom - layout.size.height) / 2f
            )
        )
    }
}

fun buildBottlePath(
    skin: BottleSkin,
    w: Float,
    top: Float,
    bottom: Float
): Path {
    val h = bottom - top
    return when (skin) {
        BottleSkin.CLASSIC_TUBE -> {
            val padX = w * 0.14f
            val bodyW = w - padX * 2f
            val r = bodyW * 0.48f
            Path().apply {
                moveTo(padX, top)
                lineTo(padX, bottom - r)
                arcTo(
                    rect = Rect(padX, bottom - r * 2f, padX + bodyW, bottom),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false
                )
                lineTo(padX + bodyW, top)
                close()
            }
        }

        BottleSkin.POTION_FLASK -> {
            val neckHalf = w * 0.21f
            val bodyPad = w * 0.08f
            val cx = w / 2f
            val neckBottomY = top + h * 0.24f
            val shoulderY = top + h * 0.38f
            val bottomCurveY = bottom - h * 0.18f
            Path().apply {
                moveTo(cx - neckHalf, top)
                lineTo(cx - neckHalf, neckBottomY)
                cubicTo(
                    cx - neckHalf, shoulderY * 0.96f,
                    bodyPad, neckBottomY + h * 0.06f,
                    bodyPad, shoulderY + h * 0.08f
                )
                lineTo(bodyPad, bottomCurveY)
                cubicTo(
                    bodyPad, bottom,
                    w - bodyPad, bottom,
                    w - bodyPad, bottomCurveY
                )
                lineTo(w - bodyPad, shoulderY + h * 0.08f)
                cubicTo(
                    w - bodyPad, neckBottomY + h * 0.06f,
                    cx + neckHalf, shoulderY * 0.96f,
                    cx + neckHalf, neckBottomY
                )
                lineTo(cx + neckHalf, top)
                close()
            }
        }

        BottleSkin.CRYSTAL_SQUARE -> {
            val neckHalf = w * 0.23f
            val bodyPad = w * 0.10f
            val cx = w / 2f
            val neckBottomY = top + h * 0.17f
            val shoulderY = top + h * 0.26f
            val cr = w * 0.16f
            Path().apply {
                moveTo(cx - neckHalf, top)
                lineTo(cx - neckHalf, neckBottomY)
                lineTo(bodyPad, shoulderY)
                lineTo(bodyPad, bottom - cr)
                quadraticTo(bodyPad, bottom, bodyPad + cr, bottom)
                lineTo(w - bodyPad - cr, bottom)
                quadraticTo(w - bodyPad, bottom, w - bodyPad, bottom - cr)
                lineTo(w - bodyPad, shoulderY)
                lineTo(cx + neckHalf, neckBottomY)
                lineTo(cx + neckHalf, top)
                close()
            }
        }
    }
}

private fun buildInnerLiquidClipPath(
    skin: BottleSkin,
    w: Float,
    top: Float,
    bottom: Float
): Path {
    val inset = (w * 0.055f).coerceAtLeast(3f)
    val h = bottom - top
    return when (skin) {
        BottleSkin.CLASSIC_TUBE -> {
            val padX = w * 0.14f + inset
            val bodyW = (w - padX * 2f).coerceAtLeast(4f)
            val r = bodyW * 0.48f
            val b = bottom - inset
            Path().apply {
                moveTo(padX, top + inset)
                lineTo(padX, b - r)
                arcTo(
                    rect = Rect(padX, b - r * 2f, padX + bodyW, b),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -180f,
                    forceMoveTo = false
                )
                lineTo(padX + bodyW, top + inset)
                close()
            }
        }

        BottleSkin.POTION_FLASK -> {
            val neckHalf = (w * 0.21f - inset * 0.7f).coerceAtLeast(4f)
            val bodyPad = w * 0.08f + inset
            val cx = w / 2f
            val b = bottom - inset
            val neckBottomY = top + h * 0.24f
            val shoulderY = top + h * 0.38f
            val bottomCurveY = b - h * 0.16f
            Path().apply {
                moveTo(cx - neckHalf, top + inset)
                lineTo(cx - neckHalf, neckBottomY)
                cubicTo(
                    cx - neckHalf, shoulderY * 0.96f,
                    bodyPad, neckBottomY + h * 0.06f,
                    bodyPad, shoulderY + h * 0.08f
                )
                lineTo(bodyPad, bottomCurveY)
                cubicTo(
                    bodyPad, b,
                    w - bodyPad, b,
                    w - bodyPad, bottomCurveY
                )
                lineTo(w - bodyPad, shoulderY + h * 0.08f)
                cubicTo(
                    w - bodyPad, neckBottomY + h * 0.06f,
                    cx + neckHalf, shoulderY * 0.96f,
                    cx + neckHalf, neckBottomY
                )
                lineTo(cx + neckHalf, top + inset)
                close()
            }
        }

        BottleSkin.CRYSTAL_SQUARE -> {
            val neckHalf = (w * 0.23f - inset * 0.7f).coerceAtLeast(4f)
            val bodyPad = w * 0.10f + inset
            val cx = w / 2f
            val b = bottom - inset
            val neckBottomY = top + h * 0.17f
            val shoulderY = top + h * 0.26f
            val cr = (w * 0.14f).coerceAtLeast(4f)
            Path().apply {
                moveTo(cx - neckHalf, top + inset)
                lineTo(cx - neckHalf, neckBottomY)
                lineTo(bodyPad, shoulderY)
                lineTo(bodyPad, b - cr)
                quadraticTo(bodyPad, b, bodyPad + cr, b)
                lineTo(w - bodyPad - cr, b)
                quadraticTo(w - bodyPad, b, w - bodyPad, b - cr)
                lineTo(w - bodyPad, shoulderY)
                lineTo(cx + neckHalf, neckBottomY)
                lineTo(cx + neckHalf, top + inset)
                close()
            }
        }
    }
}
