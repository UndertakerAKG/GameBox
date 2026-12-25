package com.watersort.game.games.watermelon

import android.content.Context
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.hub.ErgonomicActionButton
import com.watersort.game.hub.FitAspectBox
import com.watersort.game.hub.GlassChipButton
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResponsiveGameLayout
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.hub.SharedGameResultDialog
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class FruitTier(
    val tier: Int,
    val name: String,
    val emoji: String,
    val radiusNorm: Float,
    val color: Color,
    val rimColor: Color,
    val points: Int
)

val WATERMELON_TIERS = listOf(
    FruitTier(0, "葡萄", "🍇", 0.052f, Color(0xFF9333EA), Color(0xFFC084FC), 2),
    FruitTier(1, "樱桃", "🍒", 0.068f, Color(0xFFEF4444), Color(0xFFFCA5A5), 4),
    FruitTier(2, "橘子", "🍊", 0.086f, Color(0xFFF97316), Color(0xFFFDBA74), 8),
    FruitTier(3, "柠檬", "🍋", 0.104f, Color(0xFFEAB308), Color(0xFFFEF08A), 14),
    FruitTier(4, "猕猴桃", "🥝", 0.122f, Color(0xFF84CC16), Color(0xFFBEF264), 22),
    FruitTier(5, "番茄", "🍅", 0.142f, Color(0xFFDC2626), Color(0xFFF87171), 32),
    FruitTier(6, "水蜜桃", "🍑", 0.162f, Color(0xFFF472B6), Color(0xFFFBCFE8), 44),
    FruitTier(7, "菠萝", "🍍", 0.184f, Color(0xFFFACC15), Color(0xFFFEF9C3), 60),
    FruitTier(8, "椰子", "🥥", 0.208f, Color(0xFF78350F), Color(0xFFD6B89C), 80),
    FruitTier(9, "半瓜", "🍈", 0.232f, Color(0xFF22C55E), Color(0xFF86EFAC), 110),
    FruitTier(10, "大西瓜", "🍉", 0.262f, Color(0xFF15803D), Color(0xFF4ADE80), 200)
)

data class FruitBody(
    val id: Int,
    val tier: Int,
    var x: Float,
    var y: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var ageSec: Float = 0f,
    var popScale: Float = 1f
)

data class MergePop(
    val x: Float,
    val y: Float,
    val color: Color,
    val points: Int = 0,
    var life: Float = 1f
)

class WatermelonPhysicsEngine {
    companion object {
        const val WORLD_W = 1.0f
        const val WORLD_H = 1.32f
        const val DANGER_Y = 0.22f
        const val GRAVITY = 2.6f
    }

    val bodies = ArrayList<FruitBody>()
    val pops = ArrayList<MergePop>()
    var score = 0
        private set
    var nextId = 1
        private set
    var overflowTimer = 0f
        private set
    var isGameOver = false
        private set
    var mergedMaxTierThisStep = -1
        private set
    var mergesCount = 0
        private set

    /** Dynamic gravity vector driven by device tilt sensor (defaults to straight downward). */
    var gravityX = 0f
        private set
    var gravityY = GRAVITY
        private set

    /** Brief protection window after shaking so tumbling fruits don't trigger unfair Game Over. */
    var shakeGraceTimer = 0f
        private set

    /** Visual rattle timer (seconds) for animating the container on shake. */
    var jarShakeTimer = 0f
        private set

    fun setTiltGravity(tiltXNorm: Float, tiltYNorm: Float = 1f) {
        val clampedX = tiltXNorm.coerceIn(-1f, 1f)
        val effectiveX = if (abs(clampedX) < 0.08f) 0f else clampedX
        gravityX = effectiveX * GRAVITY * 0.72f
        gravityY = (tiltYNorm.coerceIn(0.65f, 1.15f)) * GRAVITY
    }

    fun resetGravity() {
        gravityX = 0f
        gravityY = GRAVITY
    }

    /**
     * Shakes and rearranges all fruits inside the container cleanly:
     * - Shuffles horizontal positions and gently cascades larger fruits toward the lower layers
     * - Imparts lively upward & sideways bounce impulses so fruits tumble & re-settle naturally
     * - Starts a 2.2s overflow grace window so shaking never unfairly ends the run
     */
    fun rearrangeByShake(rng: Random = Random.Default): Boolean {
        if (isGameOver || bodies.size < 2) return false

        // Shuffle order within loose tier buckets so larger fruits tend to settle lower while layout refreshes
        val ordered = bodies.sortedWith(
            compareByDescending<FruitBody> { it.tier }
                .thenBy { rng.nextFloat() }
        )

        val count = ordered.size
        ordered.forEachIndexed { index, b ->
            val r = WATERMELON_TIERS[b.tier].radiusNorm
            val minX = r + 0.02f
            val maxX = (WORLD_W - r - 0.02f).coerceAtLeast(minX)
            val spanX = (maxX - minX).coerceAtLeast(0.01f)

            // Spread horizontally across lanes with random jitter to break up wedged clusters
            val lane = ((index % 4) + rng.nextFloat()) / 4f
            val targetX = (minX + lane * spanX).coerceIn(minX, maxX)

            // Distribute vertically safely below DANGER_Y so fruits bounce & cascade smoothly
            val layerRatio = if (count <= 1) 0f else index.toFloat() / (count - 1).toFloat()
            val lowestY = WORLD_H - r - 0.02f
            val safeTopY = (DANGER_Y + r + 0.08f).coerceAtMost(lowestY)
            val targetY = (lowestY - layerRatio * (lowestY - safeTopY) * 0.78f)
                .coerceIn(safeTopY, lowestY)

            b.x = targetX
            b.y = targetY
            b.vx = (rng.nextFloat() * 2f - 1f) * 1.15f
            b.vy = -(0.45f + rng.nextFloat() * 0.65f)
            b.popScale = 1.16f
        }

        // Run a few quick separation passes so rearranged fruits don't severely overlap on frame 0
        repeat(4) {
            for (i in 0 until bodies.size) {
                val a = bodies[i]
                val ra = WATERMELON_TIERS[a.tier].radiusNorm
                for (j in i + 1 until bodies.size) {
                    val b = bodies[j]
                    val rb = WATERMELON_TIERS[b.tier].radiusNorm
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val distSq = dx * dx + dy * dy
                    val minDist = ra + rb
                    if (distSq < minDist * minDist) {
                        val dist = sqrt(distSq).coerceAtLeast(0.001f)
                        val nx = dx / dist
                        val ny = dy / dist
                        val overlap = (minDist - dist) * 0.5f
                        a.x = (a.x - nx * overlap).coerceIn(ra, WORLD_W - ra)
                        a.y = (a.y - ny * overlap).coerceIn(DANGER_Y + ra + 0.04f, WORLD_H - ra)
                        b.x = (b.x + nx * overlap).coerceIn(rb, WORLD_W - rb)
                        b.y = (b.y + ny * overlap).coerceIn(DANGER_Y + rb + 0.04f, WORLD_H - rb)
                    }
                }
            }
        }

        overflowTimer = 0f
        shakeGraceTimer = 2.2f
        jarShakeTimer = 0.45f
        return true
    }

    fun reset(tutorial: Boolean) {
        bodies.clear()
        pops.clear()
        score = 0
        overflowTimer = 0f
        shakeGraceTimer = 0f
        jarShakeTimer = 0f
        isGameOver = false
        mergesCount = 0
        if (tutorial) {
            val r = WATERMELON_TIERS[0].radiusNorm
            bodies.add(FruitBody(nextId++, tier = 0, x = 0.5f, y = WORLD_H - r, ageSec = 2f))
        }
    }

    fun restore(savedScore: Int, savedBodies: List<Triple<Int, Float, Float>>) {
        bodies.clear()
        pops.clear()
        score = savedScore
        overflowTimer = 0f
        shakeGraceTimer = 0f
        jarShakeTimer = 0f
        isGameOver = false
        mergesCount = 0
        for ((t, x, y) in savedBodies) {
            val tier = t.coerceIn(0, WATERMELON_TIERS.lastIndex)
            bodies.add(FruitBody(nextId++, tier = tier, x = x, y = y, ageSec = 1.5f))
        }
    }

    fun dropFruit(xNorm: Float, tier: Int) {
        val r = WATERMELON_TIERS[tier].radiusNorm
        val clampedX = xNorm.coerceIn(r + 0.01f, WORLD_W - r - 0.01f)
        bodies.add(FruitBody(nextId++, tier = tier, x = clampedX, y = 0.11f, vx = 0f, vy = 0.15f, ageSec = 0f))
    }

    fun step(dtSec: Float) {
        if (isGameOver) return
        val dt = dtSec.coerceIn(0.001f, 0.035f)
        mergedMaxTierThisStep = -1

        if (shakeGraceTimer > 0f) shakeGraceTimer = (shakeGraceTimer - dt).coerceAtLeast(0f)
        if (jarShakeTimer > 0f) jarShakeTimer = (jarShakeTimer - dt).coerceAtLeast(0f)

        val popIter = pops.iterator()
        while (popIter.hasNext()) {
            val p = popIter.next()
            p.life -= dt * 3.0f
            if (p.life <= 0f) popIter.remove()
        }

        for (b in bodies) {
            if (b.popScale > 1.005f) {
                b.popScale = (b.popScale - dt * 2.4f).coerceAtLeast(1f)
            }
        }

        // Sub-step physics 4 times per frame for rock-solid stacking
        val subSteps = 4
        val subDt = dt / subSteps
        repeat(subSteps) {
            for (b in bodies) {
                b.vx += gravityX * subDt
                b.vy += gravityY * subDt
                b.x += b.vx * subDt
                b.y += b.vy * subDt
                b.vx *= 0.994f
                b.ageSec += subDt

                val r = WATERMELON_TIERS[b.tier].radiusNorm
                if (b.x - r < 0f) {
                    b.x = r
                    b.vx = -b.vx * 0.3f
                } else if (b.x + r > WORLD_W) {
                    b.x = WORLD_W - r
                    b.vx = -b.vx * 0.3f
                }
                if (b.y - r < 0.02f && b.vy < 0f) {
                    b.y = r + 0.02f
                    b.vy = -b.vy * 0.25f
                }
                if (b.y + r > WORLD_H) {
                    b.y = WORLD_H - r
                    b.vy = -b.vy * 0.22f
                    b.vx *= 0.92f
                }
            }

            val toRemove = HashSet<Int>()
            val toAdd = ArrayList<FruitBody>()

            for (i in 0 until bodies.size) {
                val a = bodies[i]
                if (a.id in toRemove) continue
                val ra = WATERMELON_TIERS[a.tier].radiusNorm
                for (j in i + 1 until bodies.size) {
                    val b = bodies[j]
                    if (b.id in toRemove) continue
                    val rb = WATERMELON_TIERS[b.tier].radiusNorm
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val distSq = dx * dx + dy * dy
                    val minDist = ra + rb
                    if (distSq < minDist * minDist) {
                        if (a.tier == b.tier && a.tier < WATERMELON_TIERS.lastIndex) {
                            toRemove.add(a.id)
                            toRemove.add(b.id)
                            val newTier = a.tier + 1
                            val newR = WATERMELON_TIERS[newTier].radiusNorm
                            val mx = ((a.x + b.x) * 0.5f).coerceIn(newR, WORLD_W - newR)
                            val my = ((a.y + b.y) * 0.5f).coerceAtMost(WORLD_H - newR)
                            toAdd.add(FruitBody(nextId++, newTier, mx, my, vx = (a.vx + b.vx) * 0.25f, vy = -0.35f, ageSec = 0.4f, popScale = 1.32f))
                            val gainedPts = WATERMELON_TIERS[newTier].points
                            score += gainedPts
                            mergesCount++
                            if (newTier > mergedMaxTierThisStep) mergedMaxTierThisStep = newTier
                            pops.add(MergePop(mx, my, WATERMELON_TIERS[newTier].color, points = gainedPts))
                            break
                        } else {
                            val dist = sqrt(distSq).coerceAtLeast(0.0001f)
                            val nx = dx / dist
                            val ny = dy / dist
                            val overlap = (minDist - dist) * 0.52f
                            a.x -= nx * overlap
                            a.y -= ny * overlap
                            b.x += nx * overlap
                            b.y += ny * overlap

                            val rvx = b.vx - a.vx
                            val rvy = b.vy - a.vy
                            val velAlongNormal = rvx * nx + rvy * ny
                            if (velAlongNormal < 0f) {
                                val impulse = -1.18f * velAlongNormal * 0.5f
                                a.vx -= impulse * nx
                                a.vy -= impulse * ny
                                b.vx += impulse * nx
                                b.vy += impulse * ny
                            }
                        }
                    }
                }
            }
            if (toRemove.isNotEmpty()) {
                bodies.removeAll { it.id in toRemove }
                bodies.addAll(toAdd)
            }
        }

        if (shakeGraceTimer > 0f) {
            overflowTimer = 0f
        } else {
            val overflowing = bodies.any { b ->
                val r = WATERMELON_TIERS[b.tier].radiusNorm
                b.ageSec > 1.2f && (b.y - r) < DANGER_Y
            }
            if (overflowing) {
                overflowTimer += dt
                if (overflowTimer >= 2.0f) isGameOver = true
            } else {
                overflowTimer = (overflowTimer - dt * 2f).coerceAtLeast(0f)
            }
        }
    }
}

private fun getDisplayRotation(context: Context): Int {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.display?.rotation ?: Surface.ROTATION_0
        } else {
            @Suppress("DEPRECATION")
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            @Suppress("DEPRECATION")
            wm?.defaultDisplay?.rotation ?: Surface.ROTATION_0
        }
    }.getOrDefault(Surface.ROTATION_0)
}

@Composable
fun WatermelonGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val context = LocalContext.current
    val gameId = MiniGameCatalog.ID_WATERMELON
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    val engine = remember { WatermelonPhysicsEngine().apply { reset(isTutorial) } }
    var frameTick by remember { mutableIntStateOf(0) }
    var aimX by remember { mutableFloatStateOf(0.5f) }
    var currentTier by remember { mutableIntStateOf(0) }
    var nextTier by remember { mutableIntStateOf(if (isTutorial) 0 else Random.nextInt(0, 4)) }
    var cooldownSec by remember { mutableFloatStateOf(0f) }
    var shakeCooldownSec by remember { mutableFloatStateOf(0f) }
    var gravityEnabled by remember { mutableStateOf(storage.getBoolean("wm_gravity_sensor", true)) }
    var shakeNoticeText by remember { mutableStateOf<String?>(null) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }
    var showTutorialWin by remember { mutableStateOf(false) }
    var showGameOver by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }

    fun saveWatermelonSnapshot() {
        if (isTutorial || engine.isGameOver || engine.bodies.isEmpty()) return
        val enc = engine.bodies.joinToString(";") { "${it.tier}:${"%.3f".format(it.x)}:${"%.3f".format(it.y)}" }
        storage.saveSnapshot(
            gameId = gameId,
            summary = "当前得分 ${engine.score} · 罐内 ${engine.bodies.size} 个水果",
            payload = "${engine.score}|$currentTier|$nextTier|$enc"
        )
    }

    fun restoreWatermelon(payload: String): Boolean {
        return try {
            val parts = payload.split("|")
            if (parts.size < 4) return false
            val sc = parts[0].toInt()
            val ct = parts[1].toInt().coerceIn(0, 4)
            val nt = parts[2].toInt().coerceIn(0, 4)
            val list = parts[3].split(";").filter { it.isNotBlank() }.map { item ->
                val seg = item.split(":")
                Triple(seg[0].toInt(), seg[1].toFloat(), seg[2].toFloat())
            }
            if (list.isEmpty()) return false
            engine.restore(sc, list)
            currentTier = ct
            nextTier = nt
            true
        } catch (_: Throwable) { false }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    fun triggerShakeRearrange(fromSensor: Boolean) {
        if (isTutorial || showGameOver || showTutorialWin || pendingResume != null) return
        if (shakeCooldownSec > 0f) return
        if (engine.rearrangeByShake()) {
            shakeCooldownSec = 1.6f
            audio.playBottleComplete()
            shakeNoticeText = if (fromSensor) "📳 摇晃重排成功！" else "🔀 已重新摇匀水果！"
            saveWatermelonSnapshot()
        } else if (!fromSensor) {
            audio.playInvalid()
            shakeNoticeText = "罐内至少需要 2 个水果才能重排哦"
        }
    }

    LaunchedEffect(shakeNoticeText) {
        if (shakeNoticeText != null) {
            delay(1500L)
            shakeNoticeText = null
        }
    }

    // Real hardware Accelerometer: tilt gravity + shake-to-rearrange (auto-remaps for Portrait/Landscape!)
    DisposableEffect(gravityEnabled, isTutorial, showGameOver, showTutorialWin, pendingResume) {
        if (!gravityEnabled || isTutorial || showGameOver || showTutorialWin || pendingResume != null) {
            engine.resetGravity()
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accel == null) {
            engine.resetGravity()
            return@DisposableEffect onDispose {}
        }

        var lpX = 0f
        var lpY = 9.8f
        var lpZ = 0f
        var initialized = false
        var lastShakeElapsedMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val vals = event?.values ?: return
                if (vals.size < 3) return
                val rawX = vals[0]
                val rawY = vals[1]
                val rawZ = vals[2]

                // Remap device sensor axes into visual screen coordinates across all 4 display rotations
                val rotation = getDisplayRotation(context)
                val screenGx: Float
                val screenGy: Float
                when (rotation) {
                    Surface.ROTATION_90 -> {
                        screenGx = rawY
                        screenGy = rawX
                    }
                    Surface.ROTATION_180 -> {
                        screenGx = rawX
                        screenGy = -rawY
                    }
                    Surface.ROTATION_270 -> {
                        screenGx = -rawY
                        screenGy = -rawX
                    }
                    else -> {
                        screenGx = -rawX
                        screenGy = rawY
                    }
                }

                if (!initialized) {
                    lpX = screenGx
                    lpY = screenGy
                    lpZ = rawZ
                    initialized = true
                    return
                }

                // Low-pass filter isolates smooth gravity tilt; high-pass extracts deliberate shake impulse
                val alpha = 0.80f
                lpX = alpha * lpX + (1f - alpha) * screenGx
                lpY = alpha * lpY + (1f - alpha) * screenGy
                lpZ = alpha * lpZ + (1f - alpha) * rawZ

                val tiltXNorm = (lpX / 6.2f).coerceIn(-1f, 1f)
                val tiltYNorm = (lpY / 9.8f).coerceIn(0.68f, 1.12f)
                engine.setTiltGravity(tiltXNorm, tiltYNorm)

                val linX = screenGx - lpX
                val linY = screenGy - lpY
                val linZ = rawZ - lpZ
                val shakeMag = sqrt(linX * linX + linY * linY + linZ * linZ)
                val nowMs = SystemClock.elapsedRealtime()
                if (shakeMag > 11.8f && nowMs - lastShakeElapsedMs >= 1650L) {
                    lastShakeElapsedMs = nowMs
                    triggerShakeRearrange(fromSensor = true)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sensorManager.unregisterListener(listener)
            engine.resetGravity()
        }
    }

    LaunchedEffect(Unit) {
        if (!isTutorial && savedSnap != null) {
            when (resumePolicy) {
                ResumePolicy.AUTO_RESUME -> restoreWatermelon(savedSnap.payload)
                ResumePolicy.ALWAYS_NEW -> storage.clearSnapshot(gameId)
                ResumePolicy.ASK -> {}
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { saveWatermelonSnapshot() }
    }

    fun resetGame(tutorial: Boolean) {
        isTutorial = tutorial
        if (!tutorial) storage.clearSnapshot(gameId)
        engine.reset(tutorial)
        aimX = 0.5f
        currentTier = 0
        nextTier = if (tutorial) 0 else Random.nextInt(0, 4)
        cooldownSec = 0f
        shakeCooldownSec = 0f
        shakeNoticeText = null
        showTutorialWin = false
        showGameOver = false
    }

    LaunchedEffect(isTutorial, showGameOver, showTutorialWin, pendingResume) {
        var lastNs = 0L
        while (!showGameOver && !showTutorialWin && pendingResume == null) {
            withFrameNanos { now ->
                if (lastNs != 0L) {
                    val dt = (now - lastNs) / 1_000_000_000f
                    if (cooldownSec > 0f) cooldownSec = (cooldownSec - dt).coerceAtLeast(0f)
                    if (shakeCooldownSec > 0f) shakeCooldownSec = (shakeCooldownSec - dt).coerceAtLeast(0f)
                    engine.step(dt)
                    if (engine.mergedMaxTierThisStep >= 0) {
                        audio.playMerge(engine.mergedMaxTierThisStep)
                        if (engine.score > bestScore && !isTutorial) {
                            bestScore = engine.score
                            storage.saveBestScore(gameId, bestScore)
                        }
                        if (isTutorial && engine.mergesCount >= 1) {
                            storage.markTutorialDone(gameId)
                            audio.playVictory()
                            showTutorialWin = true
                        }
                    }
                    if (engine.isGameOver && !isTutorial) {
                        storage.clearSnapshot(gameId)
                        audio.playGameOver()
                        showGameOver = true
                    }
                    frameTick++
                }
                lastNs = now
            }
        }
    }

    fun releaseDrop() {
        if (cooldownSec > 0f || showGameOver || showTutorialWin || pendingResume != null) return
        engine.dropFruit(aimX, currentTier)
        audio.playSelect()
        currentTier = nextTier
        nextTier = if (isTutorial) 0 else Random.nextInt(0, 5)
        cooldownSec = 0.42f
        saveWatermelonSnapshot()
    }

    val tutBanner = if (isTutorial && !showTutorialWin) {
        "在框内拖动瞄准底部中央【🍇 葡萄】（或用下方左右按钮），丢下合成【🍒 樱桃】！"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.watermelonGame,
        palette = palette,
        subtitle = if (isTutorial) "物理合成教学" else "得分 ${engine.score} · 最高 $bestScore",
        isTutorialMode = isTutorial,
        tutorialBannerText = tutBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onBackToHub = {
            saveWatermelonSnapshot()
            onBackToHub()
        },
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = { resetGame(true) },
        onSkipTutorial = {
            storage.markTutorialDone(gameId)
            resetGame(false)
        },
        onRestart = { resetGame(isTutorial) }
    ) { windowInfo ->
        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(
                    aspectRatio = WatermelonPhysicsEngine.WORLD_W / WatermelonPhysicsEngine.WORLD_H,
                    modifier = Modifier.fillMaxSize()
                ) {
                    val rattlePhase = engine.jarShakeTimer
                    val rattleTx = if (rattlePhase > 0f) sin(rattlePhase * 52f) * rattlePhase * 28f else 0f
                    val rattleRot = if (rattlePhase > 0f) sin(rattlePhase * 42f) * rattlePhase * 4.5f else 0f

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = rattleTx
                                rotationZ = rattleRot
                            }
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (palette.isDark) Color(0xFF1A2238) else Color(0xFFFFF2DE))
                            .border(2.5.dp, Color(0xFFD97706).copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    aimX = (offset.x / size.width.toFloat()).coerceIn(0.06f, 0.94f)
                                    releaseDrop()
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { offset -> aimX = (offset.x / size.width.toFloat()).coerceIn(0.06f, 0.94f) },
                                    onDrag = { change, _ -> aimX = (change.position.x / size.width.toFloat()).coerceIn(0.06f, 0.94f) },
                                    onDragEnd = { releaseDrop() }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            @Suppress("UNUSED_VARIABLE")
                            val tick = frameTick

                            val scale = minOf(size.width / WatermelonPhysicsEngine.WORLD_W, size.height / WatermelonPhysicsEngine.WORLD_H)
                            val offsetX = (size.width - WatermelonPhysicsEngine.WORLD_W * scale) / 2f
                            val offsetY = size.height - WatermelonPhysicsEngine.WORLD_H * scale

                            val dangerPy = offsetY + WatermelonPhysicsEngine.DANGER_Y * scale
                            drawLine(
                                color = when {
                                    engine.shakeGraceTimer > 0f -> Color(0xAA38BDF8)
                                    engine.overflowTimer > 0.2f -> Color(0xFFEF4444)
                                    else -> Color(0x88F87171)
                                },
                                start = Offset(offsetX, dangerPy),
                                end = Offset(offsetX + scale, dangerPy),
                                strokeWidth = if (engine.overflowTimer > 0.2f) 5f else 3f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
                            )

                            // Subtle live gravity-tilt indicator bar along bottom rim when tilted
                            if (gravityEnabled && !isTutorial && abs(engine.gravityX) > 0.08f) {
                                val tiltFraction = (engine.gravityX / (WatermelonPhysicsEngine.GRAVITY * 0.72f)).coerceIn(-1f, 1f)
                                val indicatorX = offsetX + scale * (0.5f + tiltFraction * 0.36f)
                                val indicatorY = size.height - 8f
                                drawCircle(
                                    color = Color(0xCC38BDF8),
                                    radius = 6f,
                                    center = Offset(indicatorX, indicatorY)
                                )
                            }

                            if (cooldownSec <= 0.01f && !showGameOver && !showTutorialWin) {
                                val curSpec = WATERMELON_TIERS[currentTier]
                                val ax = offsetX + aimX.coerceIn(curSpec.radiusNorm, 1f - curSpec.radiusNorm) * scale
                                val ay = offsetY + 0.11f * scale
                                drawLine(
                                    color = Color.White.copy(alpha = 0.28f),
                                    start = Offset(ax, ay + curSpec.radiusNorm * scale),
                                    end = Offset(ax, size.height),
                                    strokeWidth = 3f,
                                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
                                )
                                drawFruitCircle(ax, ay, curSpec.radiusNorm * scale, curSpec)
                            }

                            for (b in engine.bodies) {
                                val spec = WATERMELON_TIERS[b.tier]
                                drawFruitCircle(offsetX + b.x * scale, offsetY + b.y * scale, spec.radiusNorm * scale * b.popScale, spec)
                            }

                            for (p in engine.pops) {
                                val px = offsetX + p.x * scale
                                val py = offsetY + p.y * scale
                                val a = p.life.coerceIn(0f, 1f)
                                val spread = (1.15f - a) * scale * 0.18f
                                drawCircle(
                                    color = p.color.copy(alpha = a * 0.75f),
                                    radius = spread,
                                    center = Offset(px, py),
                                    style = Stroke(width = 6f * a.coerceAtLeast(0.1f))
                                )
                                for (k in 0 until 8) {
                                    val ang = (2.0 * PI * k / 8.0).toFloat()
                                    val dx = cos(ang) * spread * 1.25f
                                    val dy = sin(ang) * spread * 1.25f
                                    drawCircle(
                                        color = if (k % 2 == 0) Color.White.copy(alpha = a) else p.color.copy(alpha = a),
                                        radius = 5.5f * a,
                                        center = Offset(px + dx, py + dy)
                                    )
                                }
                                if (p.points > 0) {
                                    drawContext.canvas.nativeCanvas.apply {
                                        val tp = Paint().apply {
                                            isAntiAlias = true
                                            textAlign = Paint.Align.CENTER
                                            textSize = scale * 0.068f
                                            isFakeBoldText = true
                                            color = android.graphics.Color.argb((a * 255).toInt(), 255, 232, 102)
                                        }
                                        drawText("+${p.points}", px, py - (1f - a) * scale * 0.14f, tp)
                                    }
                                }
                            }
                        }

                        // Floating feedback toast when shaking/rearranging fruits
                        androidx.compose.animation.AnimatedVisibility(
                            visible = shakeNoticeText != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xDD0F172A))
                                    .border(1.2.dp, Color(0xFF38BDF8), RoundedCornerShape(16.dp))
                                    .padding(horizontal = 14.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = shakeNoticeText.orEmpty(),
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFFFEF08A)
                                )
                            }
                        }
                    }
                }
            },
            controlsContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "当前：${WATERMELON_TIERS[currentTier].emoji}  下个：${WATERMELON_TIERS[nextTier].emoji}",
                        fontSize = windowInfo.actionFontSize,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "得分 ${engine.score}",
                        fontSize = windowInfo.actionFontSize,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.accentPrimary
                    )
                }

                // Senior-friendly precise aim & drop controls in addition to touch drag!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ErgonomicActionButton("◀ 左瞄", palette, windowInfo, Modifier.weight(1f)) {
                        aimX = (aimX - 0.1f).coerceIn(0.08f, 0.92f)
                    }
                    ErgonomicActionButton(
                        text = "⬇ 投下水果",
                        palette = palette,
                        windowInfo = windowInfo,
                        accentGradient = listOf(Color(0xFF22C55E), Color(0xFF15803D)),
                        modifier = Modifier.weight(1.4f),
                        onClick = { releaseDrop() }
                    )
                    ErgonomicActionButton("右瞄 ▶", palette, windowInfo, Modifier.weight(1f)) {
                        aimX = (aimX + 0.1f).coerceIn(0.08f, 0.92f)
                    }
                }

                if (!isTutorial) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GlassChipButton(
                            text = if (gravityEnabled) "🧭 重力感应：开" else "🧭 重力感应：关",
                            selected = gravityEnabled,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                            windowInfo = windowInfo,
                            onClick = {
                                gravityEnabled = !gravityEnabled
                                storage.putBoolean("wm_gravity_sensor", gravityEnabled)
                                if (!gravityEnabled) engine.resetGravity()
                                audio.playSelect()
                            }
                        )
                        GlassChipButton(
                            text = if (shakeCooldownSec > 0.1f) "📳 冷却中…" else "📳 摇一摇重排",
                            selected = false,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                            windowInfo = windowInfo,
                            onClick = { triggerShakeRearrange(fromSensor = false) }
                        )
                    }
                }

                Text(
                    text = "🍇→🍒→🍊→🍋→🥝→🍅→🍑→🍍→🥥→🍈→🍉",
                    fontSize = 11.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🍉 合成大西瓜",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                restoreWatermelon(snapPrompt.payload)
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                resetGame(false)
            }
        )
    }

    if (showTutorialWin) {
        SharedGameResultDialog(
            emoji = "🎓",
            title = "合成大西瓜教程完成！",
            message = "两个葡萄成功合体成了樱桃！正式对局还支持倾斜手机重力感应与摇晃重排水果哦 🍉！",
            primaryLabel = "开始正式挑战 →",
            palette = palette,
            onPrimary = { resetGame(false) }
        )
    }

    if (showGameOver) {
        SharedGameResultDialog(
            emoji = "🍉",
            title = "水果溢出来啦！",
            message = "本局得分：${engine.score}\n历史最高：$bestScore",
            primaryLabel = "再来一局",
            palette = palette,
            onPrimary = { resetGame(false) }
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFruitCircle(
    cx: Float,
    cy: Float,
    radius: Float,
    spec: FruitTier
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(spec.rimColor, spec.color),
            center = Offset(cx - radius * 0.25f, cy - radius * 0.25f),
            radius = radius * 1.2f
        ),
        radius = radius,
        center = Offset(cx, cy)
    )
    drawCircle(
        color = Color.White.copy(alpha = 0.45f),
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = 2.5f)
    )
    drawContext.canvas.nativeCanvas.apply {
        val paint = Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            textSize = radius * 1.15f
        }
        val textY = cy - (paint.descent() + paint.ascent()) / 2f
        drawText(spec.emoji, cx, textY, paint)
    }
}
