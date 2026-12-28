package com.watersort.game.games.starwatch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class RoadSample(val x: Float, val y: Float, val nx: Float, val ny: Float, val d: Float)

private data class RoadPebble(val x: Float, val y: Float, val rx: Float, val ry: Float, val alpha: Float, val dark: Boolean)

private data class CachedRoadGeometry(
    val outerPath: Path,
    val midPath: Path,
    val innerPath: Path,
    val pebbles: List<RoadPebble>,
    val colors: Triple<Color, Color, Color>
)

private val CHAPTER_ROAD_COLORS = mapOf(
    4 to Triple(Color(0xFF30233C), Color(0xFF624D67), Color(0xFF8F7A89)),
    5 to Triple(Color(0xFF73583B), Color(0xFFB4894E), Color(0xFFDEB678)),
    6 to Triple(Color(0xFF251F22), Color(0xFF735338), Color(0xFFAC7951)),
    7 to Triple(Color(0xFF59617C), Color(0xFFAF9362), Color(0xFFDBCBAC)),
    8 to Triple(Color(0xFF3C2228), Color(0xFF7E433D), Color(0xFFB87755)),
    9 to Triple(Color(0xFF292754), Color(0xFF554887), Color(0xFF8071BB))
)

private val THEME_ROAD_COLORS = mapOf(
    "grass" to Triple(Color(0xFF39412C), Color(0xFF715A40), Color(0xFF957858)),
    "desert" to Triple(Color(0xFF62452D), Color(0xFF98704A), Color(0xFFB78C60)),
    "snow" to Triple(Color(0xFF536B75), Color(0xFF82929B), Color(0xFFA8B4B8)),
    "lava" to Triple(Color(0xFF3C302C), Color(0xFF69504A), Color(0xFF886A5D))
)

private val TIME_TINT_COLORS = listOf(
    Color(0x3EFFCB66), Color(0x4AC5FFF5), Color(0x485046CC), Color(0x2E4DFFFF),
    Color(0x3CED6940), Color(0x30CA63CD), Color(0x287087FF), Color(0x661A3E60),
    Color(0x36FFCE90), Color(0x2BE9AF41)
)

private fun buildRoadGeometry(engine: StarwatchGameEngine): CachedRoadGeometry {
    val s = engine.scale
    val samples = mutableListOf<RoadSample>()
    var d = 0f
    while (d <= engine.pathLen) {
        val p = engine.posAt(d)
        val a = engine.posAt(max(0f, d - 3f))
        val b = engine.posAt(min(engine.pathLen, d + 3f))
        val len = max(1f, hypot((b.x - a.x).toDouble(), (b.y - a.y).toDouble()).toFloat())
        samples.add(RoadSample(p.x, p.y, -(b.y - a.y) / len, (b.x - a.x) / len, d))
        d += 8f
    }
    val end = engine.posAt(engine.pathLen)
    if (samples.isNotEmpty()) {
        val last = samples.last()
        samples.add(last.copy(x = end.x, y = end.y, d = engine.pathLen))
    }

    fun makeBoundary(mult: Float): Path {
        val path = Path()
        if (samples.size < 2) return path
        var first = true
        for (side in intArrayOf(1, -1)) {
            val iter = if (side == 1) samples else samples.asReversed()
            for (p in iter) {
                val n = (sin(p.d * 0.025) * 2.4 + sin(p.d * 0.081 + side) * 1.2 + cos(p.d * 0.16) * 0.8).toFloat() * s
                val width = (18.5f * s + n) * mult
                val x = p.x + p.nx * width * side
                val y = p.y + p.ny * width * side
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
            }
        }
        path.close()
        return path
    }

    var seed = (82631L + engine.level.number * 101L) and 0xFFFFFFFFL
    fun nextRand(): Float {
        seed = (seed * 1664525L + 1013904223L) and 0xFFFFFFFFL
        return (seed.toDouble() / 4294967296.0).toFloat()
    }

    val pebbles = mutableListOf<RoadPebble>()
    val pebbleCount = min(320, (engine.pathLen * 0.18f).toInt())
    if (samples.isNotEmpty()) {
        for (i in 0 until pebbleCount) {
            val sp = samples[(nextRand() * samples.size).toInt().coerceIn(0, samples.lastIndex)]
            val off = (nextRand() - 0.5f) * 26f * s
            val r = (0.8f + nextRand() * 2.0f) * s
            pebbles.add(
                RoadPebble(
                    x = sp.x + sp.nx * off,
                    y = sp.y + sp.ny * off,
                    rx = r * (1f + nextRand() * 0.6f),
                    ry = r * 0.58f,
                    alpha = 0.06f + nextRand() * 0.14f,
                    dark = nextRand() > 0.48f
                )
            )
        }
    }

    val colors = CHAPTER_ROAD_COLORS[engine.level.chapter]
        ?: THEME_ROAD_COLORS[engine.level.theme]
        ?: THEME_ROAD_COLORS["grass"]!!

    return CachedRoadGeometry(
        outerPath = makeBoundary(1.22f),
        midPath = makeBoundary(1.06f),
        innerPath = makeBoundary(0.90f),
        pebbles = pebbles,
        colors = colors
    )
}

@Composable
fun StarwatchBattleCanvas(
    engine: StarwatchGameEngine,
    frameTick: Long,
    assets: StarwatchAssetCache,
    armedBuildKey: String,
    armedSkillKey: String,
    tutorialStep: Int, // -1 if not in tutorial
    onTapField: (vx: Float, vy: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val roadGeom = remember(engine) { buildRoadGeometry(engine) }
    val terrainPath = remember(engine) { StarwatchCatalog.terrainAssetFor(engine.level) }
    val relicPath = remember(engine) { StarwatchCatalog.relicAssetFor(engine.level.relic) }

    Box(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine, armedBuildKey, armedSkillKey, tutorialStep) {
                    detectTapGestures { offset ->
                        val cw = size.width.toFloat()
                        val ch = size.height.toFloat()
                        if (cw <= 1f || ch <= 1f) return@detectTapGestures
                        val fitScale = min(cw / StarwatchCatalog.VIRTUAL_W, ch / StarwatchCatalog.VIRTUAL_H)
                        val offX = (cw - StarwatchCatalog.VIRTUAL_W * fitScale) * 0.5f
                        val offY = (ch - StarwatchCatalog.VIRTUAL_H * fitScale) * 0.5f
                        val vx = (offset.x - offX) / fitScale
                        val vy = (offset.y - offY) / fitScale
                        if (vx in -20f..(StarwatchCatalog.VIRTUAL_W + 20f) && vy in -20f..(StarwatchCatalog.VIRTUAL_H + 20f)) {
                            onTapField(
                                vx.coerceIn(0f, StarwatchCatalog.VIRTUAL_W),
                                vy.coerceIn(0f, StarwatchCatalog.VIRTUAL_H)
                            )
                        }
                    }
                }
        ) {
            // Read frameTick so Compose redraws every animation frame
            val tick = frameTick
            val cw = size.width
            val ch = size.height
            if (cw <= 1f || ch <= 1f) return@Canvas

            val fitScale = min(cw / StarwatchCatalog.VIRTUAL_W, ch / StarwatchCatalog.VIRTUAL_H)
            val offX = (cw - StarwatchCatalog.VIRTUAL_W * fitScale) * 0.5f
            val offY = (ch - StarwatchCatalog.VIRTUAL_H * fitScale) * 0.5f
            val shakeAmp = engine.shake * 7f
            val shakeX = if (shakeAmp > 0.1f) sin((tick * 1.7f).toDouble()).toFloat() * shakeAmp else 0f
            val shakeY = if (shakeAmp > 0.1f) cos((tick * 2.3f).toDouble()).toFloat() * shakeAmp else 0f

            // Fill dark backdrop around letterbox if any
            drawRect(Color(0xFF07171E))

            withTransform({
                translate(left = offX + shakeX, top = offY + shakeY)
                scale(scaleX = fitScale, scaleY = fitScale, pivot = Offset.Zero)
                clipRect(0f, 0f, StarwatchCatalog.VIRTUAL_W, StarwatchCatalog.VIRTUAL_H)
            }) {
                val s = engine.scale
                val t = engine.time
                val slot = max(0, engine.level.number - 1)

                // 1. Terrain background artwork
                val bgBmp = assets.get(terrainPath)
                if (bgBmp != null) {
                    if (slot % 2 == 1) {
                        withTransform({
                            translate(left = StarwatchCatalog.VIRTUAL_W, top = 0f)
                            scale(scaleX = -1f, scaleY = 1f, pivot = Offset.Zero)
                        }) {
                            drawImage(
                                image = bgBmp,
                                dstOffset = IntOffset.Zero,
                                dstSize = IntSize(StarwatchCatalog.VIRTUAL_W.toInt(), StarwatchCatalog.VIRTUAL_H.toInt()),
                                filterQuality = FilterQuality.Medium
                            )
                        }
                    } else {
                        drawImage(
                            image = bgBmp,
                            dstOffset = IntOffset.Zero,
                            dstSize = IntSize(StarwatchCatalog.VIRTUAL_W.toInt(), StarwatchCatalog.VIRTUAL_H.toInt()),
                            filterQuality = FilterQuality.Medium
                        )
                    }
                } else {
                    drawRect(Color(0xFF183737), size = Size(StarwatchCatalog.VIRTUAL_W, StarwatchCatalog.VIRTUAL_H))
                }

                // Time-of-day lighting glaze
                val tintColor = TIME_TINT_COLORS[slot % 10]
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(tintColor, Color(0x27021826)),
                        start = Offset.Zero,
                        end = Offset(StarwatchCatalog.VIRTUAL_W, 430f)
                    ),
                    size = Size(StarwatchCatalog.VIRTUAL_W, StarwatchCatalog.VIRTUAL_H)
                )

                // Landmark relics
                val relicBmp = assets.get(relicPath)
                if (relicBmp != null) {
                    engine.level.landmarks.forEachIndexed { idx, lm ->
                        val near = (listOf(engine.castlePt, engine.spawnPt) + engine.plots.map { Vec2(it.x, it.y) })
                            .any { p -> abs(p.x - lm.x) < 114f && (p.y - lm.y) in 0f..164f }
                        val d = if (near) 52f else if (idx == 0) 115f else if (idx == 1) 77f else 48f
                        drawOval(
                            color = Color(0x55091620),
                            topLeft = Offset(lm.x - d * 0.42f, lm.y + d * 0.25f),
                            size = Size(d * 0.84f, d * 0.24f)
                        )
                        drawBitmapCentered(relicBmp, lm.x, lm.y + d * 0.5f, d, d)
                    }
                }

                // 2. Organic curved road layers + pebbles
                drawPath(roadGeom.outerPath, color = roadGeom.colors.first)
                drawPath(roadGeom.midPath, color = roadGeom.colors.second)
                drawPath(roadGeom.innerPath, color = roadGeom.colors.third)
                for (pb in roadGeom.pebbles) {
                    drawOval(
                        color = (if (pb.dark) Color(0xFF30251A) else Color(0xFFF9DDB0)).copy(alpha = pb.alpha),
                        topLeft = Offset(pb.x - pb.rx, pb.y - pb.ry),
                        size = Size(pb.rx * 2f, pb.ry * 2f)
                    )
                }

                // 3. Empty build plots
                val buildActive = armedBuildKey.isNotEmpty()
                val pulse = 1f + sin((t * 3f).toDouble()).toFloat() * 0.04f
                for (p in engine.plots) {
                    if (p.tower != null) continue
                    drawCircle(Color(0xD9102C29), 24f * s, Offset(p.x, p.y))
                    drawCircle(Color(0xFF7B927C), 24f * s, Offset(p.x, p.y), style = Stroke(2f))
                    drawCircle(Color(0xC9214C40), 18f * s * pulse, Offset(p.x, p.y))
                    drawCircle(
                        if (buildActive) Color(0xFFF7DF9D) else Color(0xFF80BFB0),
                        18f * s * pulse,
                        Offset(p.x, p.y),
                        style = Stroke(2f)
                    )
                    drawCircle(
                        if (buildActive) Color(0x88F0D58A) else Color(0x559DD8C1),
                        13f * s,
                        Offset(p.x, p.y),
                        style = Stroke(1.2f)
                    )
                    // Center diamond rune
                    val dr = 5.5f * s
                    val diamond = Path().apply {
                        moveTo(p.x, p.y - dr)
                        lineTo(p.x + dr, p.y)
                        lineTo(p.x, p.y + dr)
                        lineTo(p.x - dr, p.y)
                        close()
                    }
                    drawPath(
                        diamond,
                        color = if (buildActive) Color(0xFFFFF0BE) else Color(0xFFB4E0D1),
                        style = Stroke(2f)
                    )
                }

                // 4. Selected tower range preview
                if (engine.selectedTowerId != 0 && armedSkillKey.isEmpty()) {
                    engine.getTower(engine.selectedTowerId)?.let { tower ->
                        val r = tower.currentLevel.range * s
                        drawCircle(Color(0x1E8CDBBD), r, Offset(tower.x, tower.y))
                        drawCircle(Color(0x99B9EDC7), r, Offset(tower.x, tower.y), style = Stroke(2.2f))
                    }
                }

                // 5. Spawn Portal & Sanctuary Castle
                val sp = engine.spawnPt
                val cp = engine.castlePt
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xAA9E5CE6), Color(0x007D46B5)),
                        center = Offset(sp.x, sp.y),
                        radius = 30f * s
                    ),
                    radius = 30f * s,
                    center = Offset(sp.x, sp.y)
                )
                assets.get("games/starwatch/assets/portal.png")?.let {
                    drawBitmapCentered(it, sp.x, sp.y + 16f * s, 67f * s, 76f * s)
                }
                assets.get("games/starwatch/assets/castle.png")?.let {
                    drawBitmapCentered(it, cp.x, cp.y + 15f * s, 78f * s, 80f * s)
                }

                // 6. Y-sorted Towers & Enemies
                val drawItems = ArrayList<Pair<Float, Any>>(engine.towers.size + engine.enemies.size)
                for (tw in engine.towers) drawItems.add(tw.y to tw)
                for (en in engine.enemies) drawItems.add(en.y to en)
                drawItems.sortBy { it.first }

                for ((_, item) in drawItems) {
                    when (item) {
                        is StarwatchTower -> drawTower(item, s, assets, textMeasurer)
                        is StarwatchEnemy -> drawEnemy(item, s, t, assets)
                    }
                }

                // 7. Projectiles
                for (p in engine.projectiles) {
                    val col = when (p.kind) {
                        "magic" -> Color(0xFFD6A5FF)
                        "cannon" -> Color(0xFFFFC082)
                        else -> Color(0xFFFAEBAE)
                    }
                    val py = if (p.kind == "cannon") p.y - p.h else p.y
                    if (p.kind == "cannon") {
                        drawOval(
                            color = Color(0x55000000),
                            topLeft = Offset(p.x - 4f * s, p.y - 2f * s),
                            size = Size(8f * s, 4f * s)
                        )
                    }
                    drawCircle(col.copy(alpha = 0.35f), 7f * s, Offset(p.x, py))
                    drawCircle(col, if (p.kind == "cannon") 4.8f * s else 3.5f * s, Offset(p.x, py))
                }

                // 8. Visual effects (lightning, meteor, boom, freeze, frost, pulses)
                for (eff in engine.effects) {
                    val alpha = (1f - eff.t / max(0.01f, eff.dur)).coerceIn(0f, 1f)
                    if (eff.kind == "lightning") {
                        drawLine(
                            color = Color(0xFFDCC7FF).copy(alpha = alpha),
                            start = Offset(eff.x, eff.y),
                            end = Offset(eff.x2, eff.y2),
                            strokeWidth = 3.5f,
                            cap = StrokeCap.Round
                        )
                    } else {
                        val hot = eff.kind == "boom" || eff.kind == "meteor"
                        val baseColor = when {
                            eff.colorRgb != 0L -> Color(eff.colorRgb)
                            hot -> Color(0xFFFFA95B)
                            else -> Color(0xFF92DEFF)
                        }
                        val curR = max(1f, eff.r * (0.35f + 0.65f * (1f - alpha)))
                        drawCircle(baseColor.copy(alpha = alpha * 0.16f), curR, Offset(eff.x, eff.y))
                        drawCircle(baseColor.copy(alpha = alpha * 0.9f), curR, Offset(eff.x, eff.y), style = Stroke(3.2f))
                        if (eff.kind == "meteor") {
                            val pct = (eff.t / max(0.01f, eff.dur)).coerceIn(0f, 1f)
                            val mx = eff.x + (1f - pct) * 140f
                            val my = eff.y - (1f - pct) * 260f
                            drawLine(
                                color = Color(0xFFFFC168).copy(alpha = 0.85f),
                                start = Offset(mx + 22f, my - 40f),
                                end = Offset(mx, my),
                                strokeWidth = 8f,
                                cap = StrokeCap.Round
                            )
                            drawCircle(Color(0xFFFF6D2E), 11f * s, Offset(mx, my))
                            drawCircle(Color(0xFFFFF5B8), 6f * s, Offset(mx, my))
                        }
                    }
                }

                // 9. Particles
                for (pt in engine.particles) {
                    val alpha = (1f - pt.t / max(0.01f, pt.dur)).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color(pt.colorArgb).copy(alpha = alpha),
                        radius = max(1.2f, pt.size),
                        center = Offset(pt.x, pt.y)
                    )
                }

                // 10. Floating gold / leak / wave reward callouts
                for (fl in engine.floaters) {
                    val alpha = (1f - fl.t / max(0.01f, fl.dur)).coerceIn(0f, 1f)
                    val layout = textMeasurer.measure(
                        text = fl.text,
                        style = TextStyle(
                            color = Color(fl.colorArgb).copy(alpha = alpha),
                            fontSize = fl.size.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    val tx = (fl.x - layout.size.width * 0.5f).coerceIn(4f, StarwatchCatalog.VIRTUAL_W - layout.size.width - 4f)
                    val ty = (fl.y - fl.t * 24f).coerceIn(4f, StarwatchCatalog.VIRTUAL_H - layout.size.height - 4f)
                    drawText(layout, topLeft = Offset(tx, ty))
                }

                // 11. Wave Banner overlay
                engine.banner?.let { b ->
                    val alpha = when {
                        b.t < 0.25f -> b.t / 0.25f
                        b.t > 1.25f -> ((1.6f - b.t) / 0.35f).coerceIn(0f, 1f)
                        else -> 1f
                    }
                    val titleText = if (b.sub.isNotEmpty()) "${b.text} · ${b.sub}" else b.text
                    val layout = textMeasurer.measure(
                        text = titleText,
                        style = TextStyle(
                            color = if (b.sub.isNotEmpty()) Color(0xFFFFA585).copy(alpha = alpha) else Color(0xFFFFEAB5).copy(alpha = alpha),
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                    val bw = layout.size.width + 44f
                    val bh = layout.size.height + 18f
                    val bx = (StarwatchCatalog.VIRTUAL_W - bw) * 0.5f
                    val by = 36f
                    drawRoundRect(
                        color = Color(0xCC0A1F26).copy(alpha = alpha),
                        topLeft = Offset(bx, by),
                        size = Size(bw, bh),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(16f, 16f)
                    )
                    drawText(layout, topLeft = Offset(bx + 22f, by + 9f))
                }

                // 12. Bootcamp tutorial golden guidance ring
                if (tutorialStep == 1 || tutorialStep == 4 || tutorialStep == 5) {
                    val targetPos: Vec2? = when (tutorialStep) {
                        1 -> engine.plots.firstOrNull()?.let { Vec2(it.x, it.y) }
                        4 -> engine.enemies.firstOrNull()?.let { Vec2(it.x, it.y - 12f) } ?: engine.spawnPt
                        5 -> engine.towers.firstOrNull()?.let { Vec2(it.x, it.y - 33f) }
                        else -> null
                    }
                    if (targetPos != null) {
                        val baseR = when (tutorialStep) {
                            5 -> 54f
                            4 -> 38f
                            else -> 45f
                        }
                        val r = baseR + 4f * sin((t * 5f).toDouble()).toFloat()
                        drawCircle(Color(0xFFFFDF7F), r, Offset(targetPos.x, targetPos.y), style = Stroke(4f))
                        val arrow = Path().apply {
                            moveTo(targetPos.x, targetPos.y - r - 4f)
                            lineTo(targetPos.x - 12f, targetPos.y - r - 20f)
                            lineTo(targetPos.x + 12f, targetPos.y - r - 20f)
                            close()
                        }
                        drawPath(arrow, Color(0xFFFFE99D))
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBitmapCentered(
    bmp: ImageBitmap,
    cx: Float,
    bottomY: Float,
    maxW: Float,
    maxH: Float,
    alpha: Float = 1f
) {
    val bw = bmp.width.toFloat()
    val bh = bmp.height.toFloat()
    if (bw <= 0f || bh <= 0f) return
    val k = min(maxW / bw, maxH / bh)
    val dw = (bw * k).roundToInt().coerceAtLeast(1)
    val dh = (bh * k).roundToInt().coerceAtLeast(1)
    drawImage(
        image = bmp,
        dstOffset = IntOffset((cx - dw * 0.5f).roundToInt(), (bottomY - dh).roundToInt()),
        dstSize = IntSize(dw, dh),
        alpha = alpha,
        filterQuality = FilterQuality.Medium
    )
}

private fun DrawScope.drawTower(
    t: StarwatchTower,
    s: Float,
    assets: StarwatchAssetCache,
    textMeasurer: androidx.compose.ui.text.TextMeasurer
) {
    // Ground shadow
    drawOval(
        color = Color(0xAA061A19),
        topLeft = Offset(t.x - 26f * s, t.y - 2f * s),
        size = Size(52f * s, 22f * s)
    )
    val spritePath = StarwatchCatalog.TOWERS[t.key]?.spriteAsset
    val bmp = spritePath?.let { assets.get(it) }
    if (bmp != null) {
        drawBitmapCentered(bmp, t.x, t.y + 10f * s, 57f * s, 67f * s)
    } else {
        val col = Color(StarwatchCatalog.TOWERS[t.key]?.colorArgb ?: 0xFF9CCC65)
        drawCircle(col, 20f * s, Offset(t.x, t.y))
    }
    if (t.flash > 0f) {
        drawCircle(Color(0xFFFFF1AB), 25f * s, Offset(t.x, t.y), style = Stroke(3f))
    }
    val starsStr = "★".repeat(t.level + 1)
    val starLayout = textMeasurer.measure(
        text = starsStr,
        style = TextStyle(color = Color(0xFFFFDB81), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
    )
    drawText(starLayout, topLeft = Offset(t.x - starLayout.size.width * 0.5f, t.y + 10f * s))

    if (t.tune > 0) {
        val bx = t.x + 21f * s
        val by = t.y
        drawCircle(Color(0xFF127470), 9f * s, Offset(bx, by))
        drawCircle(Color(0xFF73F6EE), 9f * s, Offset(bx, by), style = Stroke(2f))
        val tuneLayout = textMeasurer.measure(
            text = "${t.tune}",
            style = TextStyle(color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        )
        drawText(tuneLayout, topLeft = Offset(bx - tuneLayout.size.width * 0.5f, by - tuneLayout.size.height * 0.5f))
    }
}

private fun DrawScope.drawEnemy(
    e: StarwatchEnemy,
    s: Float,
    time: Float,
    assets: StarwatchAssetCache
) {
    val sizePx = (if (e.mini) 23f else if (e.boss) 55f else if (e.type == "brute") 44f else 35f) * s
    val bob = sin((time * 9f + e.id).toDouble()).toFloat() * 2f

    // Shadow
    drawOval(
        color = Color(0x9907171A),
        topLeft = Offset(e.x - sizePx * 0.32f, e.y + 7f * s - sizePx * 0.12f),
        size = Size(sizePx * 0.64f, sizePx * 0.24f)
    )
    // Status aura (freeze / barrier / phase / haste)
    if (e.freezeUntil > time) {
        drawCircle(Color(0x446FE8FF), sizePx * 0.55f, Offset(e.x, e.y - sizePx * 0.22f))
        drawCircle(Color(0xFF6FE8FF), sizePx * 0.55f, Offset(e.x, e.y - sizePx * 0.22f), style = Stroke(2.4f))
    } else if (e.barrier > 0f || e.phase || e.boostUntil > time) {
        val ringCol = when {
            e.phase -> Color(0xFFE988FD)
            e.barrier > 0f -> Color(0xFF5FE2FF)
            else -> Color(0xFFFFC264)
        }
        drawCircle(Color(0x268ACBFF), sizePx * 0.56f, Offset(e.x, e.y - sizePx * 0.25f))
        drawCircle(ringCol, sizePx * 0.56f, Offset(e.x, e.y - sizePx * 0.25f), style = Stroke(2.5f))
    }

    val bmp = assets.get(e.def.spriteAsset)
    val alpha = if (e.phase) 0.55f else 1f
    if (bmp != null) {
        drawBitmapCentered(bmp, e.x, e.y + 10f * s + bob, sizePx, sizePx, alpha = alpha)
    } else {
        drawCircle(Color(e.def.colorArgb).copy(alpha = alpha), sizePx * 0.36f, Offset(e.x, e.y - sizePx * 0.2f + bob))
    }

    // HP bar
    if (e.hp < e.maxHp || e.boss) {
        val barW = (if (e.boss) 42f else 30f) * s
        val barH = 4.2f * s
        val bx = e.x - barW * 0.5f
        val by = e.y - sizePx * 0.78f
        val pct = (e.hp / max(1f, e.maxHp)).coerceIn(0f, 1f)
        drawRect(Color(0xFF0C171B), Offset(bx, by), Size(barW, barH))
        drawRect(
            color = if (pct > 0.4f) Color(0xFF8AE1A1) else Color(0xFFEC7C6E),
            topLeft = Offset(bx, by),
            size = Size(barW * pct, barH)
        )
        if (e.barrier > 0f) {
            val shieldPct = (e.barrier / max(1f, e.maxHp)).coerceIn(0f, 1f)
            drawRect(Color(0xFF5FE2FF), Offset(bx, by - 2.5f * s), Size(barW * shieldPct, 2f * s))
        }
    }
}
