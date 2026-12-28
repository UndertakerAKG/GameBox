package com.watersort.game.games.starwatch

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

enum class StarwatchState { PLAYING, CLEARING, VICTORY, DEFEAT }

data class StarwatchPlot(
    val id: Int,
    val x: Float,
    val y: Float,
    var tower: StarwatchTower? = null
)

class StarwatchTower(
    val id: Int,
    val key: String,
    val levels: MutableList<StarwatchTowerLevel>,
    var level: Int,
    val plotIndex: Int,
    val x: Float,
    val y: Float,
    var invested: Int
) {
    var cd: Float = 0f
    var angle: Float = -(PI / 2.0).toFloat()
    var recoil: Float = 0f
    var flash: Float = 0f
    var kills: Int = 0
    var tune: Int = 0

    val currentLevel: StarwatchTowerLevel get() = levels[level]
    val nextLevel: StarwatchTowerLevel? get() = levels.getOrNull(level + 1)
}

class StarwatchEnemy(
    val id: Int,
    val type: String,
    val def: StarwatchEnemyDef,
    var armor: Float,
    var hp: Float,
    val maxHp: Float,
    var x: Float,
    var y: Float,
    val baseSpeed: Float,
    var speed: Float,
    var d: Float = 0f,
    var barrier: Float = 0f,
    var mini: Boolean = false
) {
    val fly: Boolean get() = def.fly
    val boss: Boolean get() = def.boss
    var slowUntil: Float = 0f
    var slowFactor: Float = 0f
    var freezeUntil: Float = 0f
    var burnUntil: Float = 0f
    var burnDps: Float = 0f
    var burnTick: Float = 0.2f
    var hitFlash: Float = 0f
    var age: Float = 0f
    var nextCast: Float = if (def.trait == "blink" || def.trait == "siphon") 5f else 4f
    var boostUntil: Float = 0f
    var phase: Boolean = false
    var revived: Boolean = false
    var dead: Boolean = false
    var leaked: Boolean = false
}

class StarwatchProjectile(
    val kind: String, // "arrow" | "magic" | "cannon"
    var x: Float,
    var y: Float,
    val dmg: Float,
    val tower: StarwatchTower?,
    var target: StarwatchEnemy? = null,
    var tx: Float = x,
    var ty: Float = y,
    val speed: Float = 0f,
    var angle: Float = 0f,
    var life: Float = 1.6f,
    val chain: Int = 0,
    val x0: Float = x,
    val y0: Float = y,
    val x1: Float = x,
    val y1: Float = y,
    var t: Float = 0f,
    val dur: Float = 0.2f,
    val arc: Float = 0f,
    val splash: Float = 0f,
    var h: Float = 0f,
    var dead: Boolean = false
)

class StarwatchParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var t: Float,
    val dur: Float,
    val size: Float,
    val colorArgb: Long
)

class StarwatchFloater(
    val text: String,
    var x: Float,
    var y: Float,
    var t: Float,
    val dur: Float,
    val colorArgb: Long,
    val size: Float
)

class StarwatchEffect(
    val kind: String, // "build" | "upgrade" | "meteor" | "boom" | "freeze-ring" | "frost" | "lightning" | "pulse"
    val x: Float,
    val y: Float,
    val r: Float = 0f,
    var t: Float = 0f,
    val dur: Float = 0.4f,
    val x2: Float = 0f,
    val y2: Float = 0f,
    val colorRgb: Long = 0L,
    var done: Boolean = false
)

data class StarwatchSpawnItem(
    val atTime: Float,
    val type: String,
    val hpScale: Float
)

data class StarwatchWaveBanner(
    val text: String,
    val sub: String,
    var t: Float = 0f
)

enum class StarwatchEvent {
    WAVE_START, BOSS_WAVE, WAVE_CLEARED, BUILD, UPGRADE, TUNE, SELL,
    CANNON, METEOR, BOOM, FREEZE, LEAK, VICTORY, DEFEAT
}

/**
 * 100% pure Kotlin Tower Defense simulation engine for 星界守望 (Starwatch).
 * Faithfully ports all 100 levels, 50 enemies, 16 Legion traits, 10 battle rules,
 * 4 towers (+ 3 levels + 3 tunes), 2 spells, and 3 special modes with zero WebView/HTML5.
 */
class StarwatchGameEngine(
    val level: StarwatchLevelDef,
    private val rng: Random = Random.Default
) {
    val w: Float = StarwatchCatalog.VIRTUAL_W
    val h: Float = StarwatchCatalog.VIRTUAL_H
    val scale: Float = sqrt((w * h) / (375f * 600f))

    val path: List<Vec2>
    val pathLen: Float
    private val segLen: FloatArray
    private val segCum: FloatArray
    val spawnPt: Vec2
    val castlePt: Vec2
    val plots: List<StarwatchPlot>
    val waves: MutableList<List<StarwatchWaveGroup>> = level.waves.toMutableList()

    var gold: Int = level.gold
    val maxLives: Int = level.lives
    var lives: Int = level.lives
    var state: StarwatchState = StarwatchState.PLAYING
    var speed: Int = 1
    var time: Float = 0f
    private var nextId: Int = 1

    var waveIndex: Int = -1
    val totalWaves: Int get() = waves.size
    var waveActive: Boolean = false
    var waveElapsed: Float = 0f
    var prepRemaining: Float = 0f
    val spawnQueue = mutableListOf<StarwatchSpawnItem>()

    val enemies = mutableListOf<StarwatchEnemy>()
    val towers = mutableListOf<StarwatchTower>()
    val projectiles = mutableListOf<StarwatchProjectile>()
    val particles = mutableListOf<StarwatchParticle>()
    val floaters = mutableListOf<StarwatchFloater>()
    val effects = mutableListOf<StarwatchEffect>()

    var meteorCd: Float = 0f
    var meteorCdMax: Float = StarwatchCatalog.SKILLS["meteor"]!!.cd
    var freezeCd: Float = 0f
    var freezeCdMax: Float = StarwatchCatalog.SKILLS["freeze"]!!.cd

    var kills: Int = 0
    var goldEarned: Int = 0
    var leakedCount: Int = 0
    var towersBuilt: Int = 0
    var shake: Float = 0f
    var banner: StarwatchWaveBanner? = null
    private var endTimer: Float = 0f
    var selectedTowerId: Int = 0

    var onEvent: ((StarwatchEvent) -> Unit)? = null

    private val ruleId: String? = level.rule?.id

    init {
        val pts = level.path.map { Vec2(it.x * w, it.y * h) }
        path = pts
        segLen = FloatArray(max(0, pts.size - 1))
        segCum = FloatArray(pts.size)
        var acc = 0f
        for (i in 1 until pts.size) {
            val len = hypot((pts[i].x - pts[i - 1].x).toDouble(), (pts[i].y - pts[i - 1].y).toDouble()).toFloat()
            segLen[i - 1] = len
            acc += len
            segCum[i] = acc
        }
        pathLen = max(1f, acc)
        spawnPt = pts.first()
        castlePt = pts.last()
        plots = level.plots.mapIndexed { idx, p -> StarwatchPlot(idx, p.x * w, p.y * h) }

        // Apply level rules & mode modifiers
        if (ruleId == "scarcity") {
            gold = (gold * 0.85f).roundToInt()
        }
        if (ruleId == "tide") {
            meteorCdMax *= 0.7f
            freezeCdMax *= 0.7f
        }
        if (level.mode == "arcane") {
            meteorCdMax *= 0.65f
            freezeCdMax *= 0.65f
        }
    }

    private fun emit(ev: StarwatchEvent) {
        onEvent?.invoke(ev)
    }

    private fun d2(ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = ax - bx
        val dy = ay - by
        return dx * dx + dy * dy
    }

    private fun rand(a: Float, b: Float): Float = a + rng.nextFloat() * (b - a)

    fun posAt(d: Float): Vec2 {
        if (d <= 0f) return path.first()
        if (d >= pathLen) return path.last()
        var lo = 0
        var hi = segLen.size - 1
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (segCum[mid + 1] < d) lo = mid + 1 else hi = mid
        }
        val a = path[lo]
        val b = path[lo + 1]
        val seg = max(0.0001f, segLen[lo])
        val t = (d - segCum[lo]) / seg
        return Vec2(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
    }

    fun progressOf(e: StarwatchEnemy): Float = e.d / pathLen

    private fun predictEnemyPos(e: StarwatchEnemy, dt: Float): Vec2 {
        var sp = e.speed
        if (e.freezeUntil > time) sp = 0f
        else if (e.slowUntil > time) sp *= (1f - e.slowFactor)
        return posAt(min(e.d + sp * scale * dt, pathLen))
    }

    fun waveReward(i: Int): Int {
        val base = ((24 + i * 5) * (0.85f + level.hpMul * 0.15f)).roundToInt()
        return if (ruleId == "scarcity") (base * 1.3f).roundToInt() else base
    }

    fun nextWaveEnemyTypes(): List<String> {
        val wave = waves.getOrNull(waveIndex + 1) ?: return emptyList()
        return wave.map { it.type }.distinct()
    }

    fun nextWaveForecastCounts(): Map<String, Int> {
        val wave = waves.getOrNull(waveIndex + 1) ?: return emptyMap()
        val out = linkedMapOf<String, Int>()
        for (g in wave) {
            out[g.type] = (out[g.type] ?: 0) + g.count
        }
        return out
    }

    fun isCurrentWaveBoss(): Boolean {
        val wave = waves.getOrNull(waveIndex) ?: return false
        return wave.any { g -> (StarwatchCatalog.ENEMIES[g.type]?.boss == true) || g.power >= 4f }
    }

    fun startWave() {
        waveIndex += 1
        val wave = waves.getOrNull(waveIndex) ?: return
        val hpScale = level.hpMul * (1f + waveIndex * level.hpGrowth)
        val queue = mutableListOf<StarwatchSpawnItem>()
        var hasBoss = false
        for (grp in wave) {
            if (StarwatchCatalog.ENEMIES[grp.type]?.boss == true) hasBoss = true
            for (k in 0 until grp.count) {
                queue.add(StarwatchSpawnItem(grp.at + k * grp.gap, grp.type, hpScale * grp.power))
            }
        }
        queue.sortBy { it.atTime }
        spawnQueue.clear()
        spawnQueue.addAll(queue)
        waveElapsed = -0.5f
        waveActive = true
        prepRemaining = 0f
        banner = StarwatchWaveBanner("第 ${waveIndex + 1} 波", if (hasBoss) "首领来袭！" else "")
        if (hasBoss) emit(StarwatchEvent.BOSS_WAVE)
        emit(StarwatchEvent.WAVE_START)
    }

    fun callNextWave(): Int {
        if (state != StarwatchState.PLAYING || waveActive) return -1
        if (waveIndex + 1 >= totalWaves) return -1
        var bonus = 0
        if (waveIndex >= 0 && prepRemaining > 0f) {
            bonus = floor(prepRemaining * StarwatchCatalog.EARLY_BONUS_PER_SEC).toInt()
            if (bonus > 0) {
                gold += bonus
                goldEarned += bonus
                floaters.add(
                    StarwatchFloater(
                        "提前召唤 +$bonus",
                        castlePt.x,
                        castlePt.y - 44f * scale,
                        0f, 1.3f, 0xFFFFD54F, 15f
                    )
                )
            }
        }
        startWave()
        return bonus
    }

    private fun spawnEnemy(type: String, hpScale: Float) {
        val def = StarwatchCatalog.ENEMIES[type] ?: return
        var hp = max(1f, (def.hp * hpScale).roundToInt().toFloat())
        if (ruleId == "reinforced" && (type == "brute" || def.boss)) {
            hp = (hp * 1.35f).roundToInt().toFloat()
        }
        var spd = def.speed * (1f + level.number * 0.0016f)
        if (ruleId == "swift") spd *= 1.2f
        if (level.mode == "rush") spd *= 1.35f
        var armor = def.armor
        if (ruleId == "armor") armor = min(0.8f, armor + 0.15f)
        val barrier = if (def.trait == "shield") hp * 0.30f else 0f
        val enemy = StarwatchEnemy(
            id = nextId++,
            type = type,
            def = def,
            armor = armor,
            hp = hp,
            maxHp = hp,
            x = spawnPt.x,
            y = spawnPt.y,
            baseSpeed = spd,
            speed = spd,
            barrier = barrier
        )
        enemies.add(enemy)
    }

    fun getTower(id: Int): StarwatchTower? = towers.find { it.id == id }

    fun canBuildTowerType(key: String): Boolean {
        if (level.mode == "arcane" && key != "mage" && key != "frost") return false
        if (level.mode.isEmpty() && ruleId == "no_cannon" && key == "cannon") return false
        return true
    }

    fun buildTower(plotIndex: Int, key: String): String? {
        if (state != StarwatchState.PLAYING) return "对局未在进行中"
        if (!canBuildTowerType(key)) return "本关禁止建造该防御塔"
        val base = StarwatchCatalog.TOWERS[key] ?: return "无效防御塔"
        val plot = plots.getOrNull(plotIndex) ?: return "无效法阵"
        if (plot.tower != null) return "该法阵已有防御塔"
        val cost = StarwatchCatalog.towerBuildCost(key, level.costMul)
        if (gold < cost) return "星币不足"

        gold -= cost
        val scaledLevels = base.levels.map { lv ->
            lv.copy(
                rate = lv.rate * (1f + 0.045f * level.chapter),
                dmg = ((lv.dmg * level.power) * 100f).roundToInt() / 100f
            )
        }.toMutableList()
        val tower = StarwatchTower(
            id = nextId++,
            key = key,
            levels = scaledLevels,
            level = 0,
            plotIndex = plotIndex,
            x = plot.x,
            y = plot.y,
            invested = cost
        )
        towers.add(tower)
        plot.tower = tower
        towersBuilt += 1
        spawnBurst(plot.x, plot.y, 0xFFFFF3C4, 10, 30f, 110f, 0.4f, 3f)
        effects.add(StarwatchEffect("build", plot.x, plot.y, 22f * scale, 0f, 0.35f))
        emit(StarwatchEvent.BUILD)
        return null
    }

    fun upgradeTower(id: Int): Boolean {
        if (state != StarwatchState.PLAYING) return false
        val t = getTower(id) ?: return false
        val next = t.nextLevel ?: return false
        if (gold < next.cost) return false
        gold -= next.cost
        t.level += 1
        t.invested += next.cost
        t.flash = 0.5f
        effects.add(StarwatchEffect("upgrade", t.x, t.y, 34f * scale, 0f, 0.55f))
        spawnBurst(t.x, t.y, 0xFFFFE082, 12, 40f, 130f, 0.5f, 3f)
        emit(StarwatchEvent.UPGRADE)
        return true
    }

    fun tuneTower(id: Int): Boolean {
        if (state != StarwatchState.PLAYING) return false
        val t = getTower(id) ?: return false
        if (t.tune >= 3) return false
        val cost = 30 + t.tune * 15
        if (gold < cost) return false
        gold -= cost
        t.invested += cost
        t.tune += 1
        t.flash = 0.45f
        val baseLevels = StarwatchCatalog.TOWERS[t.key]!!.levels
        for (i in t.levels.indices) {
            val newDmg = ((baseLevels[i].dmg * level.power * (1f + t.tune * 0.08f)) * 100f).roundToInt() / 100f
            t.levels[i] = t.levels[i].copy(dmg = newDmg)
        }
        spawnBurst(t.x, t.y, 0xFF73F6EE, 10, 30f, 110f, 0.45f, 2.8f)
        emit(StarwatchEvent.TUNE)
        return true
    }

    fun sellTower(id: Int): Int {
        if (state != StarwatchState.PLAYING) return 0
        val t = getTower(id) ?: return 0
        val value = floor(t.invested * StarwatchCatalog.SELL_RATIO).toInt()
        gold += value
        towers.removeAll { it.id == id }
        plots.getOrNull(t.plotIndex)?.tower = null
        if (selectedTowerId == id) selectedTowerId = 0
        floaters.add(StarwatchFloater("+$value", t.x, t.y - 20f * scale, 0f, 0.9f, 0xFFFFE082, 14f))
        spawnBurst(t.x, t.y, 0xFFFFE082, 8, 30f, 100f, 0.4f, 3f)
        emit(StarwatchEvent.SELL)
        return value
    }

    fun castMeteor(x: Float, y: Float): Boolean {
        if (state != StarwatchState.PLAYING || meteorCd > 0f) return false
        meteorCd = meteorCdMax
        val sk = StarwatchCatalog.SKILLS["meteor"]!!
        val r = sk.radius * scale
        val tx = x.coerceIn(14f, w - 14f)
        val ty = y.coerceIn(14f, h - 14f)
        effects.add(StarwatchEffect("meteor", tx, ty, r, 0f, 0.48f))
        emit(StarwatchEvent.METEOR)
        return true
    }

    private fun impactMeteor(eff: StarwatchEffect) {
        eff.done = true
        val sk = StarwatchCatalog.SKILLS["meteor"]!!
        val r2 = eff.r * eff.r
        val snapshot = enemies.toList()
        for (e in snapshot) {
            if (e.dead) continue
            if (d2(e.x, e.y, eff.x, eff.y) <= r2) {
                damage(e, sk.dmg, "magic", null)
                if (!e.dead) {
                    e.burnUntil = time + sk.dur
                    e.burnDps = sk.burnDps
                    e.burnTick = 0.2f
                }
            }
        }
        effects.add(StarwatchEffect("boom", eff.x, eff.y, eff.r, 0f, 0.55f))
        spawnBurst(eff.x, eff.y, 0xFFFF8A3D, 20, 60f, 230f, 0.55f, 4.5f)
        spawnBurst(eff.x, eff.y, 0xFFFFE082, 12, 40f, 160f, 0.5f, 3f)
        shake = max(shake, 0.42f)
        emit(StarwatchEvent.BOOM)
    }

    fun castFreeze(x: Float, y: Float): Boolean {
        if (state != StarwatchState.PLAYING || freezeCd > 0f) return false
        freezeCd = freezeCdMax
        val sk = StarwatchCatalog.SKILLS["freeze"]!!
        val r = sk.radius * scale
        val r2 = r * r
        val snapshot = enemies.toList()
        for (e in snapshot) {
            if (e.dead) continue
            if (d2(e.x, e.y, x, y) <= r2) {
                val durMul = if (e.def.trait == "frost") 0.3f else 1f
                e.freezeUntil = max(e.freezeUntil, time + sk.dur * durMul)
                damage(e, sk.dmg, "magic", null)
            }
        }
        effects.add(StarwatchEffect("freeze-ring", x, y, r, 0f, 0.6f))
        spawnBurst(x, y, 0xFFB3E5FC, 16, 40f, 160f, 0.7f, 3f)
        floaters.add(StarwatchFloater("冰封", x, y - 24f * scale, 0f, 0.9f, 0xFFB3E5FC, 15f))
        emit(StarwatchEvent.FREEZE)
        return true
    }

    private fun damage(e: StarwatchEnemy, amount: Float, kind: String, tower: StarwatchTower?) {
        if (e.dead) return
        var dmg = amount * if (tower != null) 1f else level.power
        if (kind == "physical") dmg *= (1f - e.armor)

        // Legion defensive traits
        val tr = e.def.trait
        if (tr == "bark" && kind == "physical" && e.hp > e.maxHp * 0.5f) dmg *= 0.5f
        if (tr == "ward" && kind == "magic") dmg *= 0.55f
        if (e.phase) dmg *= 0.3f
        val spent = min(e.barrier, dmg)
        e.barrier -= spent
        dmg -= spent
        if (dmg >= e.hp && tr == "revive" && !e.revived) {
            e.revived = true
            e.hp = e.maxHp * 0.3f
            effects.add(StarwatchEffect("pulse", e.x, e.y, 45f * scale, 0f, 0.5f, colorRgb = 0xFFFFD352))
            return
        }

        e.hp -= dmg
        e.hitFlash = 0.12f
        if (e.hp <= 0f) {
            e.hp = 0f
            e.dead = true
            onKill(e, tower)
            splitEnemyIfNeeded(e)
        }
    }

    private fun onKill(e: StarwatchEnemy, tower: StarwatchTower?) {
        if (level.training) {
            spawnBurst(e.x, e.y, e.def.colorArgb, 6, 20f, 70f, 0.32f, 2f)
            return
        }
        val baseR = if (e.mini) 0 else e.def.reward
        val extra = if (ruleId == "bounty") (baseR * 0.3f).roundToInt() else 0
        val total = baseR + extra
        if (total > 0) {
            gold += total
            goldEarned += total
            floaters.add(
                StarwatchFloater(
                    "+$total",
                    e.x + rand(-6f, 6f),
                    e.y - e.def.radius * scale - 6f,
                    0f, 0.8f, 0xFFFFE082, if (e.boss) 18f else 13f
                )
            )
        }
        kills += 1
        if (tower != null) tower.kills += 1
        val count = when {
            e.boss -> 26
            e.type == "brute" -> 14
            else -> 8
        }
        spawnBurst(
            e.x, e.y, e.def.colorArgb, count,
            40f, if (e.boss) 240f else 150f, 0.5f, if (e.boss) 4.5f else 3f
        )
        if (e.boss) shake = max(shake, 0.45f)
    }

    private fun splitEnemyIfNeeded(e: StarwatchEnemy) {
        if (e.def.trait != "split" || e.mini) return
        val offsets = floatArrayOf(-26f, 0f)
        for (off in offsets) {
            val nd = max(0f, e.d + off)
            val pos = posAt(nd)
            val child = StarwatchEnemy(
                id = nextId++,
                type = e.type,
                def = e.def,
                armor = e.armor,
                hp = e.maxHp * 0.2f,
                maxHp = e.maxHp * 0.2f,
                x = pos.x,
                y = pos.y,
                baseSpeed = e.baseSpeed,
                speed = e.baseSpeed,
                d = nd,
                barrier = 0f,
                mini = true
            )
            enemies.add(child)
        }
    }

    private fun leak(e: StarwatchEnemy) {
        e.dead = true
        e.leaked = true
        val leakAmt = if (e.mini) 1 else e.def.leak
        lives = max(0, lives - leakAmt)
        leakedCount += 1
        floaters.add(
            StarwatchFloater(
                "-$leakAmt",
                castlePt.x + rand(-12f, 12f) * scale,
                castlePt.y - 42f * scale,
                0f, 0.95f, 0xFFFF5252, 17f
            )
        )
        shake = max(shake, if (e.boss) 0.6f else 0.2f)
        spawnBurst(castlePt.x, castlePt.y, 0xFFFF5252, 8, 40f, 140f, 0.4f, 3f)
        emit(StarwatchEvent.LEAK)
        if (lives <= 0) {
            state = StarwatchState.DEFEAT
            emit(StarwatchEvent.DEFEAT)
        }
    }

    fun update(dtRaw: Float) {
        val dt = dtRaw.coerceIn(0f, 0.1f)
        if (dt <= 0f) return
        var remaining = dt * speed
        var guard = 0
        while (remaining > 0.0001f && guard < 40) {
            val stepLen = min(remaining, 0.04f)
            step(stepLen)
            remaining -= stepLen
            guard += 1
            if (state == StarwatchState.VICTORY || state == StarwatchState.DEFEAT) {
                if (remaining > 0.0001f) updateFx(remaining)
                break
            }
        }
    }

    private fun step(dt: Float) {
        time += dt
        updateFx(dt)

        if (state == StarwatchState.CLEARING) {
            endTimer -= dt
            if (endTimer <= 0f) {
                state = StarwatchState.VICTORY
                emit(StarwatchEvent.VICTORY)
            }
            return
        }
        if (state != StarwatchState.PLAYING) return

        meteorCd = max(0f, meteorCd - dt)
        freezeCd = max(0f, freezeCd - dt)

        if (!waveActive && waveIndex >= 0 && prepRemaining > 0f) {
            prepRemaining -= dt
            if (prepRemaining <= 0f) {
                prepRemaining = 0f
                startWave()
            }
        }

        if (waveActive) {
            waveElapsed += dt
            if (level.training && spawnQueue.isEmpty() && enemies.size < 6) {
                spawnQueue.add(StarwatchSpawnItem(waveElapsed + 1.1f, "slime", 1f))
            }
            while (spawnQueue.isNotEmpty() && spawnQueue[0].atTime <= waveElapsed) {
                val item = spawnQueue.removeAt(0)
                spawnEnemy(item.type, item.hpScale)
            }
        }

        updateEnemies(dt)
        if (state != StarwatchState.PLAYING) return
        updateTowers(dt)
        updateProjectiles(dt)
        if (state != StarwatchState.PLAYING) return

        if (!level.training && waveActive && spawnQueue.isEmpty() && enemies.isEmpty()) {
            onWaveCleared()
        }
    }

    private fun updateLegionTrait(e: StarwatchEnemy, dt: Float) {
        val tr = e.def.trait
        e.speed = e.baseSpeed * if (e.boostUntil > time) 1.25f else 1f
        if (tr == null || e.freezeUntil > time) return
        e.age += dt
        e.phase = tr == "phase" && (e.age % 5f) > 4f
        if (tr == "regen") e.hp = min(e.maxHp, e.hp + e.maxHp * 0.016f * dt)
        if (tr == "fury" && e.hp < e.maxHp * 0.5f) e.speed *= 1.55f
        if (tr == "vault") e.speed *= (1f + progressOf(e) * 0.9f)
        if (tr == "sprint" && (e.age % 4f) > 3f) e.speed *= 1.85f
        if (e.age < e.nextCast) return
        e.nextCast += if (tr == "blink" || tr == "siphon") 5f else 4f

        when (tr) {
            "blink" -> {
                effects.add(StarwatchEffect("pulse", e.x, e.y, 45f * scale, 0f, 0.5f, colorRgb = 0xFFBC8AFF))
                e.d += 58f * scale
            }
            "siphon" -> {
                val r = 150f * scale
                val targetTower = towers
                    .filter { d2(it.x, it.y, e.x, e.y) < r * r }
                    .minByOrNull { d2(it.x, it.y, e.x, e.y) }
                if (targetTower != null) {
                    targetTower.cd += 0.65f
                    effects.add(StarwatchEffect("pulse", targetTower.x, targetTower.y, 45f * scale, 0f, 0.5f, colorRgb = 0xFFF66BBA))
                }
            }
            "heal", "haste", "guard" -> {
                val col = when (tr) {
                    "heal" -> 0xFF6FFF7A
                    "haste" -> 0xFFFFBF4D
                    else -> 0xFF64C8FF
                }
                val r = 92f * scale
                val r2 = r * r
                effects.add(StarwatchEffect("pulse", e.x, e.y, r, 0f, 0.5f, colorRgb = col))
                for (f in enemies) {
                    if (f === e || f.dead) continue
                    if (d2(f.x, f.y, e.x, e.y) > r2) continue
                    when (tr) {
                        "heal" -> f.hp = min(f.maxHp, f.hp + 0.08f * f.maxHp)
                        "haste" -> f.boostUntil = time + 2f
                        "guard" -> f.barrier = max(f.barrier, 0.12f * f.maxHp)
                    }
                }
            }
        }
    }

    private fun updateEnemies(dt: Float) {
        val snapshot = enemies.toList()
        for (e in snapshot) {
            if (e.dead) continue
            updateLegionTrait(e, dt)
            if (e.hitFlash > 0f) e.hitFlash = max(0f, e.hitFlash - dt)
            if (e.slowUntil <= time) e.slowFactor = 0f

            if (e.burnUntil > time) {
                e.burnTick -= dt
                if (e.burnTick <= 0f) {
                    e.burnTick += 0.4f
                    damage(e, e.burnDps * 0.4f, "magic", null)
                    if (e.dead) continue
                }
            }

            var sp = e.speed
            if (e.freezeUntil > time) sp = 0f
            else if (e.slowUntil > time) sp *= (1f - e.slowFactor)
            e.d += sp * scale * dt

            if (e.d >= pathLen) {
                if (level.training) e.dead = true else leak(e)
                if (state != StarwatchState.PLAYING) break
                continue
            }
            val pos = posAt(e.d)
            e.x = pos.x
            e.y = pos.y
        }
        enemies.removeAll { it.dead }
    }

    private fun findTargets(t: StarwatchTower, lv: StarwatchTowerLevel, count: Int): List<StarwatchEnemy> {
        val r = lv.range * scale
        val r2 = r * r
        val cands = enemies.filter { e ->
            !e.dead && (!e.fly || lv.hitsAir) && d2(e.x, e.y, t.x, t.y) <= r2
        }
        if (cands.isEmpty()) return emptyList()
        val sorted = cands.sortedByDescending { progressOf(it) }
        return if (count <= 1) listOf(sorted[0]) else sorted.take(count)
    }

    private fun updateTowers(dt: Float) {
        for (t in towers) {
            val lv = t.currentLevel
            if (t.recoil > 0f) t.recoil = max(0f, t.recoil - dt)
            if (t.flash > 0f) t.flash = max(0f, t.flash - dt)
            if (t.cd > 0f) t.cd = max(0f, t.cd - dt)
            if (t.cd > 0f) continue

            if (t.key == "frost") {
                val r = lv.range * scale
                val r2 = r * r
                val any = enemies.any { !it.dead && d2(it.x, it.y, t.x, t.y) <= r2 }
                if (any) {
                    frostPulse(t, lv)
                    t.cd = 1f / lv.rate
                    t.recoil = 0.25f
                }
            } else {
                val targets = findTargets(t, lv, lv.multi)
                if (targets.isNotEmpty()) {
                    t.angle = atan2((targets[0].y - (t.y - 8f * scale)).toDouble(), (targets[0].x - t.x).toDouble()).toFloat()
                    for (tg in targets) fire(t, lv, tg)
                    t.cd = 1f / lv.rate
                    t.recoil = 0.2f
                }
            }
        }
    }

    private fun fire(t: StarwatchTower, lv: StarwatchTowerLevel, target: StarwatchEnemy) {
        val ang = atan2((target.y - t.y).toDouble(), (target.x - t.x).toDouble()).toFloat()
        val bx = t.x + cos(ang) * 16f * scale
        val by = t.y - 8f * scale + sin(ang) * 16f * scale

        when (t.key) {
            "arrow" -> {
                projectiles.add(
                    StarwatchProjectile(
                        kind = "arrow", x = bx, y = by, dmg = lv.dmg, tower = t,
                        target = target, tx = target.x, ty = target.y,
                        speed = 620f * scale, angle = ang, life = 1.6f
                    )
                )
                spawnBurst(bx, by, 0xFFFFF8E1, 2, 20f, 50f, 0.15f, 2f)
            }
            "cannon" -> {
                val projSpeed = 300f * scale
                val dist = hypot((target.x - bx).toDouble(), (target.y - by).toDouble()).toFloat()
                val dur = max(0.16f, dist / projSpeed)
                val ahead = predictEnemyPos(target, dur)
                projectiles.add(
                    StarwatchProjectile(
                        kind = "cannon", x = bx, y = by, dmg = lv.dmg, tower = t,
                        target = target, x0 = bx, y0 = by, x1 = ahead.x, y1 = ahead.y,
                        t = 0f, dur = dur, arc = min(70f, 34f + dist * 0.12f) * scale,
                        splash = lv.splash * scale
                    )
                )
                spawnBurst(bx, by, 0xFFFFCC80, 4, 30f, 80f, 0.25f, 2.5f)
                shake = max(shake, 0.05f)
                emit(StarwatchEvent.CANNON)
            }
            "mage" -> {
                projectiles.add(
                    StarwatchProjectile(
                        kind = "magic", x = bx, y = by, dmg = lv.dmg, tower = t,
                        target = target, tx = target.x, ty = target.y,
                        speed = 440f * scale, chain = lv.chain, life = 1.8f
                    )
                )
                spawnBurst(bx, by, 0xFFC39BFF, 4, 20f, 60f, 0.25f, 2.5f)
            }
        }
    }

    private fun frostPulse(t: StarwatchTower, lv: StarwatchTowerLevel) {
        val r = lv.range * scale
        val r2 = r * r
        val snapshot = enemies.toList()
        for (e in snapshot) {
            if (e.dead) continue
            if (d2(e.x, e.y, t.x, t.y) <= r2) {
                e.slowFactor = max(e.slowFactor, lv.slow)
                val mul = if (e.def.trait == "frost") 0.3f else 1f
                e.slowUntil = max(e.slowUntil, time + lv.slowDur * mul)
                damage(e, lv.dmg, "magic", t)
                if (!e.dead) spawnBurst(e.x, e.y, 0xFFB3E5FC, 2, 10f, 40f, 0.3f, 2f)
            }
        }
        effects.add(StarwatchEffect("frost", t.x, t.y, r, 0f, 0.45f))
    }

    private fun updateProjectiles(dt: Float) {
        for (p in projectiles) {
            if (p.dead) continue
            if (p.kind == "arrow" || p.kind == "magic") {
                val tg = p.target?.takeIf { !it.dead }
                if (tg != null) {
                    p.tx = tg.x
                    p.ty = tg.y
                }
                val dx = p.tx - p.x
                val dy = p.ty - p.y
                val dist = max(1f, hypot(dx.toDouble(), dy.toDouble()).toFloat())
                val stepLen = p.speed * dt
                p.angle = atan2(dy.toDouble(), dx.toDouble()).toFloat()
                if (dist <= stepLen + 3f * scale) {
                    p.x = p.tx
                    p.y = p.ty
                    p.dead = true
                    if (p.kind == "arrow") {
                        if (tg != null) {
                            damage(tg, p.dmg, "physical", p.tower)
                            spawnBurst(p.x, p.y, 0xFFFFE082, 3, 20f, 70f, 0.25f, 2f)
                        }
                    } else if (tg != null) {
                        damage(tg, p.dmg, "magic", p.tower)
                        spawnBurst(p.x, p.y, 0xFFC39BFF, 6, 30f, 110f, 0.35f, 3f)
                        if (p.chain > 0) chainLightning(tg, p.chain, p.dmg * 0.5f, p.tower)
                    }
                } else {
                    p.x += (dx / dist) * stepLen
                    p.y += (dy / dist) * stepLen
                    p.life -= dt
                    if (p.life <= 0f) p.dead = true
                }
            } else if (p.kind == "cannon") {
                p.t += dt
                val k = min(1f, p.t / p.dur)
                p.x = p.x0 + (p.x1 - p.x0) * k
                p.y = p.y0 + (p.y1 - p.y0) * k
                p.h = sin(k * PI).toFloat() * p.arc
                if (k >= 1f) {
                    p.dead = true
                    explode(p)
                }
            }
        }
        projectiles.removeAll { it.dead }
        enemies.removeAll { it.dead }
    }

    private fun chainLightning(from: StarwatchEnemy, count: Int, dmg: Float, tower: StarwatchTower?) {
        val r = 85f * scale
        val r2 = r * r
        val hit = mutableSetOf(from.id)
        var cur = from
        var remain = count
        while (remain > 0) {
            val best = enemies
                .filter { !it.dead && it.id !in hit && d2(it.x, it.y, cur.x, cur.y) <= r2 }
                .minByOrNull { d2(it.x, it.y, cur.x, cur.y) }
                ?: break
            hit.add(best.id)
            effects.add(StarwatchEffect("lightning", cur.x, cur.y, 0f, 0f, 0.22f, best.x, best.y))
            damage(best, dmg, "magic", tower)
            cur = best
            remain -= 1
        }
    }

    private fun explode(p: StarwatchProjectile) {
        val r2 = p.splash * p.splash
        val snapshot = enemies.toList()
        for (e in snapshot) {
            if (e.dead || e.fly) continue
            if (d2(e.x, e.y, p.x, p.y) <= r2) damage(e, p.dmg, "physical", p.tower)
        }
        effects.add(StarwatchEffect("boom", p.x, p.y, p.splash, 0f, 0.42f))
        spawnBurst(p.x, p.y, 0xFFFFB74D, 10, 50f, 170f, 0.4f, 3.5f)
        spawnBurst(p.x, p.y, 0xFF6D4C41, 5, 30f, 90f, 0.5f, 2.5f)
        shake = max(shake, 0.1f)
    }

    private fun onWaveCleared() {
        val reward = waveReward(waveIndex)
        gold += reward
        goldEarned += reward
        waveActive = false
        floaters.add(
            StarwatchFloater(
                "波次奖励 +$reward",
                castlePt.x,
                castlePt.y - 52f * scale,
                0f, 1.6f, 0xFFFFE082, 15f
            )
        )
        if (level.mode == "endless" && waveIndex >= totalWaves - 3) {
            val cur = waves.size
            for (i in 1..10) waves.add(StarwatchCatalog.generatedWave(cur + i))
        }
        if (waveIndex >= totalWaves - 1) {
            state = StarwatchState.CLEARING
            endTimer = 0.9f
        } else {
            prepRemaining = if (ruleId == "fast_prep") 6f else StarwatchCatalog.PREP_TIME
        }
        emit(StarwatchEvent.WAVE_CLEARED)
    }

    private fun spawnBurst(
        x: Float, y: Float, colorArgb: Long, count: Int,
        sMin: Float, sMax: Float, life: Float, size: Float
    ) {
        for (i in 0 until count) {
            val a = rng.nextFloat() * (PI * 2.0).toFloat()
            val sp = rand(sMin, sMax) * scale
            particles.add(
                StarwatchParticle(
                    x = x, y = y,
                    vx = cos(a) * sp,
                    vy = sin(a) * sp - 20f * scale,
                    t = 0f,
                    dur = rand(life * 0.55f, life),
                    size = rand(size * 0.5f, size) * scale,
                    colorArgb = colorArgb
                )
            )
        }
        if (particles.size > 380) {
            particles.subList(0, particles.size - 380).clear()
        }
    }

    private fun updateFx(dt: Float) {
        banner?.let { b ->
            b.t += dt
            if (b.t >= 1.6f) banner = null
        }
        if (shake > 0f) shake = max(0f, shake - dt * 1.6f)

        for (p in particles) {
            p.t += dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vx *= (1f - 2.2f * dt)
            p.vy *= (1f - 2.2f * dt)
        }
        particles.removeAll { it.t >= it.dur }

        for (f in floaters) {
            f.t += dt
            f.y -= 26f * dt * scale
        }
        floaters.removeAll { it.t >= it.dur }

        val effSnapshot = effects.toList()
        for (eff in effSnapshot) {
            eff.t += dt
            if (eff.kind == "meteor" && !eff.done && eff.t >= eff.dur) {
                impactMeteor(eff)
            }
        }
        effects.removeAll { it.t >= it.dur }
    }

    fun stars(): Int = when {
        lives >= maxLives -> 3
        lives >= ceil(maxLives * 0.6).toInt() -> 2
        else -> 1
    }
}
