package com.gamebox.plugin.spaceshooter

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.plugin.NativeGamePlugin
import com.watersort.game.plugin.PluginControlSize
import com.watersort.game.plugin.PluginHostBridge
import com.watersort.game.plugin.PluginRuleStep
import com.watersort.game.plugin.PluginSound
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pure Native Kotlin + Jetpack Compose Game Plugin: 🚀 星际战机 (Space Shooter).
 *
 * Compiled independently into a tiny `classes.dex` (~25 KB) and dynamically loaded
 * by GameBox at runtime using `InMemoryDexClassLoader` — ZERO WebView, 100% native Compose!
 */
class SpaceShooterPlugin : NativeGamePlugin {

    override val pluginId: String = "space_shooter_native"
    override val title: String = "星际战机"
    override val subtitle: String = "纯原生 Kotlin 插件 · 弹幕空战"
    override val version: String = "1.0.0"
    override val iconEmoji: String = "🚀"
    override val category: String = "arcade"
    override val accentStartColor: Long = 0xFF6366F1
    override val accentEndColor: Long = 0xFFEC4899

    override val rules: List<PluginRuleStep> = listOf(
        PluginRuleStep("👆", "滑动或大按键驾机", "手指在战场左右滑动，或按住底部适老化大按键移动战机，主炮全自动发射激光！"),
        PluginRuleStep("⚡", "收集能量强化火力", "击毁敌机会掉落「三发散射」「护盾回血」「全屏电磁脉冲」三种能量球。"),
        PluginRuleStep("👾", "迎战星际 Boss", "每 3 波会出现巨型星际母舰，击破即可获得高额加分并晋级下一星域！")
    )

    override val tips: List<String> = listOf(
        "连续吃到火力道具可升级至三发宽幅散射激光，清怪效率翻倍！",
        "退出时自动保存当前波次与分数，下次可弹窗续玩。"
    )

    @Composable
    override fun Content(host: PluginHostBridge) {
        SpaceShooterGameView(host = host)
    }
}

private data class StarDot(var x: Float, var y: Float, val speed: Float, val size: Float, val alpha: Float)
private data class LaserBolt(var x: Float, var y: Float, val vx: Float, val vy: Float, val isEnemy: Boolean, val color: Color)
private data class EnemyShip(
    var x: Float,
    var y: Float,
    val vx: Float,
    val vy: Float,
    val radius: Float,
    var hp: Int,
    val maxHp: Int,
    val kind: Int, // 0=scout, 1=cruiser, 2=boss
    var shootCooldown: Int
)
private data class PowerOrb(var x: Float, var y: Float, val kind: Int) // 0=spread, 1=shield, 2=emp
private data class SparkParticle(var x: Float, var y: Float, val vx: Float, val vy: Float, var life: Float, val color: Color, val r: Float)

@Composable
private fun SpaceShooterGameView(host: PluginHostBridge) {
    val textPrimary = Color(host.themeColors.textPrimary)
    val textSecondary = Color(host.themeColors.textSecondary)
    val surfaceGlass = Color(host.themeColors.surfaceGlass)
    val surfaceBorder = Color(host.themeColors.surfaceBorder)
    val accentPrimary = Color(host.themeColors.accentPrimary)

    val btnHeight = when (host.controlSize) {
        PluginControlSize.SMALL -> 46.dp
        PluginControlSize.MEDIUM -> 56.dp
        PluginControlSize.LARGE -> 68.dp
        PluginControlSize.EXTRA_LARGE -> 82.dp
    }
    val btnFontSp = when (host.controlSize) {
        PluginControlSize.SMALL -> 14.sp
        PluginControlSize.MEDIUM -> 16.sp
        PluginControlSize.LARGE -> 19.sp
        PluginControlSize.EXTRA_LARGE -> 22.sp
    }

    // Normalized battlefield coordinates: x in [0f, 1f], y in [0f, 1f]
    var playerX by remember { mutableFloatStateOf(0.5f) }
    var score by remember { mutableIntStateOf(0) }
    var bestScore by remember { mutableIntStateOf(host.bestScore) }
    var wave by remember { mutableIntStateOf(1) }
    var lives by remember { mutableIntStateOf(3) }
    var weaponTier by remember { mutableIntStateOf(1) } // 1=single, 2=twin, 3=triple spread
    var empCharges by remember { mutableIntStateOf(1) }
    var gameOver by remember { mutableStateOf(false) }
    var hitFlash by remember { mutableFloatStateOf(0f) }
    var empFlash by remember { mutableFloatStateOf(0f) }
    var frameTick by remember { mutableIntStateOf(0) }

    var holdLeft by remember { mutableStateOf(false) }
    var holdRight by remember { mutableStateOf(false) }

    val stars = remember {
        MutableList(42) {
            StarDot(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                speed = 0.002f + Random.nextFloat() * 0.007f,
                size = 1.5f + Random.nextFloat() * 2.5f,
                alpha = 0.25f + Random.nextFloat() * 0.65f
            )
        }
    }
    val bolts = remember { mutableListOf<LaserBolt>() }
    val enemies = remember { mutableListOf<EnemyShip>() }
    val orbs = remember { mutableListOf<PowerOrb>() }
    val sparks = remember { mutableListOf<SparkParticle>() }

    var fireTimer by remember { mutableIntStateOf(0) }
    var spawnTimer by remember { mutableIntStateOf(0) }
    var killsInWave by remember { mutableIntStateOf(0) }
    var bossSpawnedForWave by remember { mutableIntStateOf(0) }

    fun spawnSparks(cx: Float, cy: Float, color: Color, count: Int) {
        repeat(count) {
            val a = Random.nextFloat() * (2f * PI.toFloat())
            val sp = 0.005f + Random.nextFloat() * 0.016f
            sparks.add(
                SparkParticle(
                    x = cx,
                    y = cy,
                    vx = cos(a) * sp,
                    vy = sin(a) * sp,
                    life = 1f,
                    color = color,
                    r = 3f + Random.nextFloat() * 5f
                )
            )
        }
    }

    fun resetGame() {
        playerX = 0.5f
        score = 0
        wave = 1
        lives = 3
        weaponTier = 1
        empCharges = 1
        gameOver = false
        hitFlash = 0f
        empFlash = 0f
        bolts.clear()
        enemies.clear()
        orbs.clear()
        sparks.clear()
        fireTimer = 0
        spawnTimer = 0
        killsInWave = 0
        bossSpawnedForWave = 0
        host.clearSnapshot()
    }

    fun triggerEmpBlast() {
        if (gameOver || empCharges <= 0) return
        empCharges--
        empFlash = 1f
        host.playSound(PluginSound.COMPLETE)
        bolts.removeAll { it.isEnemy }
        val iter = enemies.iterator()
        while (iter.hasNext()) {
            val e = iter.next()
            e.hp -= 5
            spawnSparks(e.x, e.y, Color(0xFF38BDF8), 12)
            if (e.hp <= 0) {
                score += if (e.kind == 2) 300 else if (e.kind == 1) 60 else 25
                killsInWave++
                iter.remove()
            }
        }
        if (score > bestScore) {
            bestScore = score
            host.saveBestScore(bestScore)
        }
    }

    fun persistProgressSnapshot() {
        if (!gameOver && score > 0) {
            host.saveSnapshot(
                summary = "第 $wave 波 · $score 分 · 剩余 $lives 护盾",
                payload = "$wave|$score|$lives|$weaponTier|$empCharges"
            )
        }
    }

    LaunchedEffect(Unit) {
        host.registerRestartHandler { resetGame() }
        host.registerResumeHandler(
            onResume = { payload ->
                val parts = payload.split("|")
                if (parts.size >= 5) {
                    wave = parts[0].toIntOrNull()?.coerceAtLeast(1) ?: 1
                    score = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
                    lives = parts[2].toIntOrNull()?.coerceIn(1, 5) ?: 3
                    weaponTier = parts[3].toIntOrNull()?.coerceIn(1, 3) ?: 1
                    empCharges = parts[4].toIntOrNull()?.coerceIn(0, 5) ?: 1
                    enemies.clear()
                    bolts.clear()
                    orbs.clear()
                    gameOver = false
                }
            },
            onNewGame = { resetGame() }
        )
    }

    DisposableEffect(Unit) {
        onDispose { persistProgressSnapshot() }
    }

    // 60 FPS Native Kotlin Game Simulation Loop
    LaunchedEffect(gameOver) {
        while (!gameOver) {
            delay(16L)
            frameTick++

            // Stars parallax
            for (s in stars) {
                s.y += s.speed
                if (s.y > 1.02f) {
                    s.y = -0.02f
                    s.x = Random.nextFloat()
                }
            }

            if (hitFlash > 0f) hitFlash = (hitFlash - 0.06f).coerceAtLeast(0f)
            if (empFlash > 0f) empFlash = (empFlash - 0.05f).coerceAtLeast(0f)

            // Player horizontal controls
            if (holdLeft) playerX = (playerX - 0.022f).coerceIn(0.08f, 0.92f)
            if (holdRight) playerX = (playerX + 0.022f).coerceIn(0.08f, 0.92f)

            // Auto-fire lasers
            fireTimer++
            val fireInterval = if (weaponTier >= 3) 9 else 11
            if (fireTimer >= fireInterval) {
                fireTimer = 0
                val py = 0.84f
                when (weaponTier) {
                    1 -> bolts.add(LaserBolt(playerX, py, 0f, -0.028f, false, Color(0xFF38BDF8)))
                    2 -> {
                        bolts.add(LaserBolt(playerX - 0.028f, py, 0f, -0.030f, false, Color(0xFF38BDF8)))
                        bolts.add(LaserBolt(playerX + 0.028f, py, 0f, -0.030f, false, Color(0xFF38BDF8)))
                    }
                    else -> {
                        bolts.add(LaserBolt(playerX, py - 0.01f, 0f, -0.032f, false, Color(0xFFFACC15)))
                        bolts.add(LaserBolt(playerX - 0.03f, py, -0.0055f, -0.029f, false, Color(0xFF38BDF8)))
                        bolts.add(LaserBolt(playerX + 0.03f, py, 0.0055f, -0.029f, false, Color(0xFF38BDF8)))
                    }
                }
            }

            // Spawn enemies & wave bosses
            spawnTimer++
            val needBoss = (wave % 3 == 0) && (bossSpawnedForWave != wave)
            if (needBoss && enemies.none { it.kind == 2 }) {
                bossSpawnedForWave = wave
                val bossHp = 18 + wave * 6
                enemies.add(
                    EnemyShip(
                        x = 0.5f,
                        y = -0.08f,
                        vx = 0.0055f + wave * 0.0005f,
                        vy = 0.0022f,
                        radius = 0.095f,
                        hp = bossHp,
                        maxHp = bossHp,
                        kind = 2,
                        shootCooldown = 45
                    )
                )
            } else {
                val spawnRate = (46 - wave * 3).coerceAtLeast(18)
                if (spawnTimer >= spawnRate && enemies.size < 9) {
                    spawnTimer = 0
                    val isCruiser = Random.nextFloat() < (0.2f + wave * 0.04f).coerceAtMost(0.5f)
                    val hp = if (isCruiser) 3 + wave / 2 else 1 + wave / 4
                    enemies.add(
                        EnemyShip(
                            x = 0.1f + Random.nextFloat() * 0.8f,
                            y = -0.05f,
                            vx = (Random.nextFloat() - 0.5f) * 0.006f,
                            vy = (if (isCruiser) 0.0038f else 0.0055f) + wave * 0.00045f,
                            radius = if (isCruiser) 0.055f else 0.042f,
                            hp = hp,
                            maxHp = hp,
                            kind = if (isCruiser) 1 else 0,
                            shootCooldown = 50 + Random.nextInt(40)
                        )
                    )
                }
            }

            // Update bolts
            val bIter = bolts.iterator()
            while (bIter.hasNext()) {
                val b = bIter.next()
                b.x += b.vx
                b.y += b.vy
                if (b.y < -0.05f || b.y > 1.05f || b.x < -0.05f || b.x > 1.05f) {
                    bIter.remove()
                    continue
                }
                if (b.isEnemy) {
                    // Check hit on player
                    if (abs(b.x - playerX) < 0.055f && abs(b.y - 0.88f) < 0.05f) {
                        bIter.remove()
                        lives--
                        hitFlash = 1f
                        weaponTier = (weaponTier - 1).coerceAtLeast(1)
                        spawnSparks(playerX, 0.88f, Color(0xFFFB7185), 14)
                        if (lives <= 0) {
                            gameOver = true
                            host.clearSnapshot()
                            host.playSound(PluginSound.LOSE)
                        } else {
                            host.playSound(PluginSound.INVALID)
                        }
                    }
                } else {
                    // Check hit on enemies
                    var hit = false
                    val eIter = enemies.iterator()
                    while (eIter.hasNext() && !hit) {
                        val e = eIter.next()
                        val dx = b.x - e.x
                        val dy = b.y - e.y
                        if (dx * dx + dy * dy <= (e.radius + 0.02f) * (e.radius + 0.02f)) {
                            hit = true
                            e.hp--
                            spawnSparks(b.x, b.y, Color(0xFFFACC15), 5)
                            if (e.hp <= 0) {
                                val pts = when (e.kind) {
                                    2 -> 300 + wave * 50
                                    1 -> 60
                                    else -> 25
                                }
                                score += pts
                                killsInWave++
                                if (score > bestScore) {
                                    bestScore = score
                                    host.saveBestScore(bestScore)
                                }
                                spawnSparks(
                                    e.x, e.y,
                                    if (e.kind == 2) Color(0xFFEC4899) else Color(0xFFF97316),
                                    if (e.kind == 2) 26 else 12
                                )
                                host.playSound(if (e.kind == 2) PluginSound.WIN else PluginSound.MERGE)
                                if (e.kind == 2) {
                                    host.incrementWins()
                                    orbs.add(PowerOrb(e.x, e.y, 0))
                                    orbs.add(PowerOrb((e.x + 0.07f).coerceAtMost(0.9f), e.y, 1))
                                } else if (Random.nextFloat() < 0.16f) {
                                    orbs.add(PowerOrb(e.x, e.y, Random.nextInt(3)))
                                }
                                eIter.remove()
                            }
                        }
                    }
                    if (hit) bIter.remove()
                }
            }

            // Update enemies
            var bouncingVx: Float
            val eIter2 = enemies.iterator()
            while (eIter2.hasNext()) {
                val e = eIter2.next()
                if (e.kind == 2) {
                    // Boss hovers near top and strafes left-right
                    if (e.y < 0.17f) e.y += e.vy
                    e.x += if (frameTick % 240 < 120) abs(e.vx) else -abs(e.vx)
                    e.x = e.x.coerceIn(0.14f, 0.86f)
                } else {
                    bouncingVx = e.vx
                    e.x = (e.x + bouncingVx).coerceIn(0.07f, 0.93f)
                    e.y += e.vy
                }

                e.shootCooldown--
                if (e.shootCooldown <= 0 && e.y > 0.05f && e.y < 0.72f) {
                    if (e.kind == 2) {
                        e.shootCooldown = (42 - wave * 2).coerceAtLeast(22)
                        bolts.add(LaserBolt(e.x, e.y + 0.06f, 0f, 0.014f, true, Color(0xFFFB7185)))
                        bolts.add(LaserBolt(e.x - 0.05f, e.y + 0.05f, -0.004f, 0.013f, true, Color(0xFFF43F5E)))
                        bolts.add(LaserBolt(e.x + 0.05f, e.y + 0.05f, 0.004f, 0.013f, true, Color(0xFFF43F5E)))
                    } else if (e.kind == 1) {
                        e.shootCooldown = 78
                        bolts.add(LaserBolt(e.x, e.y + 0.04f, 0f, 0.013f, true, Color(0xFFFB7185)))
                    } else {
                        e.shootCooldown = 999
                    }
                }

                // Collision with player ship
                val dx = e.x - playerX
                val dy = e.y - 0.88f
                if (dx * dx + dy * dy < (e.radius + 0.045f) * (e.radius + 0.045f)) {
                    lives--
                    hitFlash = 1f
                    spawnSparks(e.x, e.y, Color(0xFFFB7185), 14)
                    if (e.kind != 2) eIter2.remove()
                    if (lives <= 0) {
                        gameOver = true
                        host.clearSnapshot()
                        host.playSound(PluginSound.LOSE)
                    } else {
                        host.playSound(PluginSound.INVALID)
                    }
                } else if (e.y > 1.06f) {
                    eIter2.remove()
                }
            }

            // Advance wave progressively
            val waveGoal = 8 + wave * 3
            if (killsInWave >= waveGoal && enemies.none { it.kind == 2 }) {
                killsInWave = 0
                wave++
                host.advanceStage(wave)
                host.playSound(PluginSound.COMPLETE)
                persistProgressSnapshot()
            }

            // Powerup orbs
            val oIter = orbs.iterator()
            while (oIter.hasNext()) {
                val o = oIter.next()
                o.y += 0.0065f
                if (abs(o.x - playerX) < 0.075f && abs(o.y - 0.88f) < 0.065f) {
                    when (o.kind) {
                        0 -> weaponTier = (weaponTier + 1).coerceAtMost(3)
                        1 -> lives = (lives + 1).coerceAtMost(5)
                        else -> empCharges = (empCharges + 1).coerceAtMost(4)
                    }
                    score += 40
                    if (score > bestScore) {
                        bestScore = score
                        host.saveBestScore(bestScore)
                    }
                    spawnSparks(playerX, 0.88f, Color(0xFF22C55E), 10)
                    host.playSound(PluginSound.SELECT)
                    oIter.remove()
                } else if (o.y > 1.05f) {
                    oIter.remove()
                }
            }

            // Particles
            val pIter = sparks.iterator()
            while (pIter.hasNext()) {
                val pt = pIter.next()
                pt.x += pt.vx
                pt.y += pt.vy
                pt.life -= 0.045f
                if (pt.life <= 0f) pIter.remove()
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // HUD Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(surfaceGlass)
                .border(1.dp, surfaceBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("第 $wave 波", fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold, color = accentPrimary)
            Text("得分 $score", fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = textPrimary)
            Text("火力 Lv.$weaponTier", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFFFACC15))
            Text("❤️".repeat(lives.coerceAtLeast(0)).ifEmpty { "💔" }, fontSize = 13.sp)
        }

        // Pure Native Compose Canvas Battlefield
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF070B1E), Color(0xFF10193A), Color(0xFF1A103D))
                    )
                )
                .border(1.3.dp, surfaceBorder, RoundedCornerShape(22.dp))
                .pointerInput(gameOver) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        if (!gameOver && size.width > 0) {
                            playerX = (playerX + dragAmount.x / size.width.toFloat()).coerceIn(0.08f, 0.92f)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Force redraw every tick
                val tick = frameTick
                val w = size.width
                val h = size.height

                // Stars
                for (s in stars) {
                    drawCircle(
                        color = Color.White.copy(alpha = s.alpha),
                        radius = s.size,
                        center = Offset(s.x * w, s.y * h)
                    )
                }

                // EMP Shockwave flash
                if (empFlash > 0f) {
                    drawRect(color = Color(0xFF38BDF8).copy(alpha = empFlash * 0.35f))
                }

                // Powerup Orbs
                for (o in orbs) {
                    val col = when (o.kind) {
                        0 -> Color(0xFFFACC15)
                        1 -> Color(0xFF22C55E)
                        else -> Color(0xFF38BDF8)
                    }
                    val cx = o.x * w
                    val cy = o.y * h
                    drawCircle(color = col.copy(alpha = 0.28f), radius = 26f, center = Offset(cx, cy))
                    drawCircle(color = col, radius = 14f, center = Offset(cx, cy))
                }

                // Laser Bolts
                for (b in bolts) {
                    val bx = b.x * w
                    val by = b.y * h
                    drawRoundRect(
                        color = b.color,
                        topLeft = Offset(bx - 4f, by - 12f),
                        size = Size(8f, 24f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }

                // Enemies
                for (e in enemies) {
                    val ex = e.x * w
                    val ey = e.y * h
                    val r = e.radius * minOf(w, h)
                    val hullColor = when (e.kind) {
                        2 -> Color(0xFFEC4899)
                        1 -> Color(0xFFF97316)
                        else -> Color(0xFFA855F7)
                    }
                    // Glow halo
                    drawCircle(color = hullColor.copy(alpha = 0.24f), radius = r * 1.35f, center = Offset(ex, ey))
                    // Ship diamond/wing shape
                    val path = Path().apply {
                        moveTo(ex, ey + r)
                        lineTo(ex - r, ey - r * 0.55f)
                        lineTo(ex, ey - r * 0.95f)
                        lineTo(ex + r, ey - r * 0.55f)
                        close()
                    }
                    drawPath(path = path, color = hullColor)
                    drawCircle(color = Color.White.copy(alpha = 0.85f), radius = r * 0.28f, center = Offset(ex, ey - r * 0.1f))

                    // Health bar for multi-HP enemies
                    if (e.maxHp > 1) {
                        val barW = r * 2.1f
                        val ratio = (e.hp.toFloat() / e.maxHp).coerceIn(0f, 1f)
                        drawRoundRect(
                            color = Color(0x88000000),
                            topLeft = Offset(ex - barW / 2f, ey - r - 14f),
                            size = Size(barW, 7f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                        drawRoundRect(
                            color = Color(0xFF22C55E),
                            topLeft = Offset(ex - barW / 2f, ey - r - 14f),
                            size = Size(barW * ratio, 7f),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }

                // Player Starfighter
                val px = playerX * w
                val py = 0.88f * h
                val shipR = minOf(w, h) * 0.052f
                // Thruster flame
                val flameLen = shipR * (0.75f + (tick % 4) * 0.15f)
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.35f),
                    radius = shipR * 1.35f,
                    center = Offset(px, py)
                )
                drawOval(
                    color = Color(0xFFF97316),
                    topLeft = Offset(px - shipR * 0.28f, py + shipR * 0.45f),
                    size = Size(shipR * 0.56f, flameLen)
                )
                val shipPath = Path().apply {
                    moveTo(px, py - shipR * 1.15f)
                    lineTo(px - shipR * 1.05f, py + shipR * 0.8f)
                    lineTo(px, py + shipR * 0.35f)
                    lineTo(px + shipR * 1.05f, py + shipR * 0.8f)
                    close()
                }
                drawPath(path = shipPath, color = Color(0xFFF8FAFC))
                drawCircle(color = Color(0xFF38BDF8), radius = shipR * 0.32f, center = Offset(px, py - shipR * 0.1f))

                // Particles
                for (pt in sparks) {
                    drawCircle(
                        color = pt.color.copy(alpha = pt.life.coerceIn(0f, 1f)),
                        radius = pt.r * pt.life,
                        center = Offset(pt.x * w, pt.y * h)
                    )
                }

                // Hit flash overlay
                if (hitFlash > 0f) {
                    drawRect(color = Color(0xFFEF4444).copy(alpha = hitFlash * 0.35f))
                }
            }

            if (gameOver) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xBB090D1F)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .padding(24.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(Color(0xFF141D3D))
                            .border(1.4.dp, surfaceBorder, RoundedCornerShape(24.dp))
                            .padding(horizontal = 28.dp, vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("💥", fontSize = 44.sp)
                        Text(
                            text = "战机护盾耗尽",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = "坚持至第 $wave 波 · 本局 $score 分\n历史最高：$bestScore 分",
                            fontSize = 14.5.sp,
                            lineHeight = 22.sp,
                            color = textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                host.playSound(PluginSound.SELECT)
                                resetGame()
                            },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = accentPrimary)
                        ) {
                            Text(
                                text = "🚀 再次出击",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0A1228)
                            )
                        }
                    }
                }
            }
        }

        // Senior-Friendly Large Touch Controls Deck
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HoldableControlKey(
                label = "◀ 左移",
                modifier = Modifier.weight(1f).height(btnHeight),
                bgColor = surfaceGlass,
                borderColor = surfaceBorder,
                textColor = textPrimary,
                fontSize = btnFontSp,
                onPressChanged = { holdLeft = it }
            )
            Box(
                modifier = Modifier
                    .weight(1.05f)
                    .height(btnHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (empCharges > 0) Brush.horizontalGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899)))
                        else Brush.horizontalGradient(listOf(surfaceGlass, surfaceGlass))
                    )
                    .border(1.2.dp, surfaceBorder, RoundedCornerShape(16.dp))
                    .pointerInput(empCharges, gameOver) {
                        detectTapGestures { triggerEmpBlast() }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "💥 脉冲 ($empCharges)",
                    fontSize = btnFontSp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (empCharges > 0) Color.White else textSecondary,
                    maxLines = 1
                )
            }
            HoldableControlKey(
                label = "右移 ▶",
                modifier = Modifier.weight(1f).height(btnHeight),
                bgColor = surfaceGlass,
                borderColor = surfaceBorder,
                textColor = textPrimary,
                fontSize = btnFontSp,
                onPressChanged = { holdRight = it }
            )
        }
    }
}

@Composable
private fun HoldableControlKey(
    label: String,
    modifier: Modifier,
    bgColor: Color,
    borderColor: Color,
    textColor: Color,
    fontSize: androidx.compose.ui.unit.TextUnit,
    onPressChanged: (Boolean) -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(1.2.dp, borderColor, RoundedCornerShape(16.dp))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        onPressChanged(true)
                        try {
                            awaitRelease()
                        } finally {
                            onPressChanged(false)
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            color = textColor,
            maxLines = 1
        )
    }
}
