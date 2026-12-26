package com.watersort.game.games.petlink

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.hub.BoardJuiceBurstOverlay
import com.watersort.game.hub.ErgonomicActionButton
import com.watersort.game.hub.FitAspectBox
import com.watersort.game.hub.FloatingCallout
import com.watersort.game.hub.FloatingCalloutOverlay
import com.watersort.game.hub.JuiceBurstEvent
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResponsiveGameLayout
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.hub.SharedGameResultDialog
import com.watersort.game.hub.SharedLevelPickerSheet
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Post-match board shift mechanics across all 50 stages:
 * - Stages 1..9: 100% authentic 4399 宠物连连看 2.5 classic progression
 * - Stages 10..50: Extended master shift variations + full 45-pet roster + progressive time challenge
 */
enum class PetShiftMode(val label: String, val shortBadge: String) {
    NONE("静止不动", "静止"),
    SPLIT_VERTICAL("上下分离", "上下分"),
    SPLIT_HORIZONTAL("左右分离", "左右分"),
    SHIFT_LEFT("整体左移", "左移"),
    SHIFT_DOWN("整体下落", "下落"),
    SHIFT_UP("整体上升", "上升"),
    SHIFT_RIGHT("整体右移", "右移"),
    GATHER_CENTER("向心聚拢", "聚中心"),
    GATHER_VERTICAL("上下聚中", "上下聚"),
    GATHER_HORIZONTAL("左右聚中", "左右聚"),
    SPLIT_OUTWARD("四角扩散", "四角散"),
    ALTERNATE_ROWS("交错横移", "交错横"),
    ALTERNATE_COLS("交错纵移", "交错纵"),
    CORNER_TOP_LEFT("左上收拢", "左上收"),
    CORNER_BOTTOM_RIGHT("右下收拢", "右下收")
}

data class PetLinkStageSpec(
    val level: Int,
    val rows: Int,
    val cols: Int,
    val distinctPets: Int,
    val shiftMode: PetShiftMode,
    val timeLimitTenths: Int,
    val badge: String
)

data class PetLinkBoard(
    val rows: Int,
    val cols: Int,
    val cells: List<Int> // -1 = empty, 0..44 = pet sprite index (pet_01.png..pet_45.png)
)

data class PetLinkSnapshot(
    val level: Int,
    val score: Int,
    val timeLeftTenths: Int,
    val lives: Int,
    val board: PetLinkBoard
)

/**
 * Pure Kotlin game engine faithfully replicating 4399 宠物连连看 2.5 (game.swf)
 * and expanding it to 50 rich, progressive stages:
 * - Stages 1..9: Exact original 4399 rules (30/35/40 pets, 200s, classic shift sequence)
 * - Stages 10..50: Full 42~45 original pet roster, 7 extended shift rules, progressive speed challenge (190s -> 110s)
 */
object PetLinkEngine {
    const val CLASSIC_ROWS = 10
    const val CLASSIC_COLS = 14
    const val TOTAL_LEVELS = 50
    const val TOTAL_SPRITES = 45
    const val MAX_TIME_TENTHS = 2000 // Classic 200.0 seconds (2400 frames @ 12 FPS)
    const val MATCH_TIME_BONUS_TENTHS = 30 // +3.0 seconds per match (-36 frames @ 12 FPS)
    const val MATCH_SCORE = 10
    const val INITIAL_LIVES = 6

    private val extendedCycle = listOf(
        PetShiftMode.GATHER_VERTICAL,
        PetShiftMode.GATHER_HORIZONTAL,
        PetShiftMode.SPLIT_OUTWARD,
        PetShiftMode.ALTERNATE_ROWS,
        PetShiftMode.ALTERNATE_COLS,
        PetShiftMode.CORNER_TOP_LEFT,
        PetShiftMode.CORNER_BOTTOM_RIGHT,
        PetShiftMode.SPLIT_VERTICAL,
        PetShiftMode.SPLIT_HORIZONTAL,
        PetShiftMode.GATHER_CENTER,
        PetShiftMode.SHIFT_DOWN,
        PetShiftMode.SHIFT_LEFT,
        PetShiftMode.SHIFT_UP,
        PetShiftMode.SHIFT_RIGHT
    )

    fun stageSpecFor(level: Int): PetLinkStageSpec {
        val lvl = level.coerceIn(1, TOTAL_LEVELS)
        return when (lvl) {
            // Classic 4399 宠物连连看 2.5 — 100% authentic stages 1..9
            1 -> PetLinkStageSpec(1, CLASSIC_ROWS, CLASSIC_COLS, 30, PetShiftMode.NONE, 2000, "30宠·静止")
            2 -> PetLinkStageSpec(2, CLASSIC_ROWS, CLASSIC_COLS, 35, PetShiftMode.NONE, 2000, "35宠·静止")
            3 -> PetLinkStageSpec(3, CLASSIC_ROWS, CLASSIC_COLS, 40, PetShiftMode.SPLIT_VERTICAL, 2000, "上下分")
            4 -> PetLinkStageSpec(4, CLASSIC_ROWS, CLASSIC_COLS, 40, PetShiftMode.SPLIT_HORIZONTAL, 2000, "左右分")
            5 -> PetLinkStageSpec(5, CLASSIC_ROWS, CLASSIC_COLS, 40, PetShiftMode.SHIFT_LEFT, 2000, "左移")
            6 -> PetLinkStageSpec(6, CLASSIC_ROWS, CLASSIC_COLS, 40, PetShiftMode.SHIFT_DOWN, 2000, "下落")
            7 -> PetLinkStageSpec(7, CLASSIC_ROWS, CLASSIC_COLS, 40, PetShiftMode.SHIFT_UP, 2000, "上升")
            8 -> PetLinkStageSpec(8, CLASSIC_ROWS, CLASSIC_COLS, 40, PetShiftMode.SHIFT_RIGHT, 2000, "右移")
            9 -> PetLinkStageSpec(9, CLASSIC_ROWS, CLASSIC_COLS, 40, PetShiftMode.GATHER_CENTER, 2000, "聚中心")
            // Stage 50 — Grand Finale
            TOTAL_LEVELS -> PetLinkStageSpec(
                level = TOTAL_LEVELS,
                rows = CLASSIC_ROWS,
                cols = CLASSIC_COLS,
                distinctPets = TOTAL_SPRITES,
                shiftMode = PetShiftMode.GATHER_CENTER,
                timeLimitTenths = 1100,
                badge = "终极👑"
            )
            // Stages 10..49 — Progressive extended chapters with all 42..45 original pets & 14 rotating shift patterns
            else -> {
                val pets = when {
                    lvl <= 19 -> 42
                    else -> TOTAL_SPRITES // All 45 original pets!
                }
                val shift = extendedCycle[(lvl - 10) % extendedCycle.size]
                // Smoothly tighten timer from 190s (Lv 10) down to 115s (Lv 49)
                val sec = (190 - ((lvl - 10) * 75) / 39).coerceIn(115, 190)
                val badge = if (lvl >= 35) "${shift.shortBadge}⚡" else shift.shortBadge
                PetLinkStageSpec(
                    level = lvl,
                    rows = CLASSIC_ROWS,
                    cols = CLASSIC_COLS,
                    distinctPets = pets,
                    shiftMode = shift,
                    timeLimitTenths = sec * 10,
                    badge = badge
                )
            }
        }
    }

    /**
     * Clear life reward: +1 entering Lv 2..4, +2 entering Lv 5..50.
     */
    fun lifeRewardForAdvancingTo(nextLevel: Int): Int = if (nextLevel > 4) 2 else 1

    /**
     * Speed clear bonus: replicates original Math.round((1800 - currentFrame) / 3) scaled to stage timer.
     */
    fun levelClearBonus(timeLeftTenths: Int, maxTimeTenths: Int = MAX_TIME_TENTHS): Int {
        val elapsedTenths = (maxTimeTenths - timeLeftTenths).coerceAtLeast(0)
        val scaledFrame = elapsedTenths * 1.2 * (MAX_TIME_TENTHS.toDouble() / maxTimeTenths.coerceAtLeast(100))
        val raw = ((1800.0 - scaledFrame) / 3.0).roundToInt()
        return raw.coerceAtLeast(0)
    }

    fun createBoard(level: Int, random: Random = Random.Default): PetLinkBoard {
        val spec = stageSpecFor(level)
        val total = spec.rows * spec.cols
        val pairs = total / 2
        val types = spec.distinctPets.coerceIn(4, TOTAL_SPRITES)
        val firstHalf = ArrayList<Int>(pairs)
        for (i in 0 until minOf(types, pairs)) {
            firstHalf.add(i)
        }
        while (firstHalf.size < pairs) {
            firstHalf.add(random.nextInt(types))
        }
        val cells = ArrayList<Int>(total)
        cells.addAll(firstHalf)
        cells.addAll(firstHalf)
        cells.shuffle(random)
        var board = PetLinkBoard(spec.rows, spec.cols, cells)
        if (findHintPair(board) == null) {
            board = shuffleRemaining(board, random)
        }
        return board
    }

    fun createTutorialBoard(): PetLinkBoard {
        val cells = MutableList(16) { -1 }
        cells[0] = 13  // Panda
        cells[3] = 13
        cells[5] = 11  // Pink elephant
        cells[10] = 11
        cells[12] = 39 // Octopus
        cells[15] = 39
        return PetLinkBoard(4, 4, cells)
    }

    fun findPath(board: PetLinkBoard, idxA: Int, idxB: Int): List<Pair<Int, Int>>? {
        if (idxA == idxB) return null
        if (idxA !in board.cells.indices || idxB !in board.cells.indices) return null
        val petA = board.cells[idxA]
        if (petA < 0 || petA != board.cells[idxB]) return null

        val pRows = board.rows + 2
        val pCols = board.cols + 2
        val sr = idxA / board.cols + 1
        val sc = idxA % board.cols + 1
        val tr = idxB / board.cols + 1
        val tc = idxB % board.cols + 1

        fun isPassable(r: Int, c: Int): Boolean {
            if (r == tr && c == tc) return true
            if (r == 0 || r == pRows - 1 || c == 0 || c == pCols - 1) return true
            return board.cells[(r - 1) * board.cols + (c - 1)] < 0
        }

        data class Node(val r: Int, val c: Int, val dir: Int, val turns: Int, val parent: Node?)
        val dirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        val bestTurns = Array(pRows) { Array(pCols) { IntArray(4) { Int.MAX_VALUE } } }
        val queue = ArrayDeque<Node>()

        for (d in 0..3) {
            val nr = sr + dirs[d].first
            val nc = sc + dirs[d].second
            if (nr in 0 until pRows && nc in 0 until pCols && isPassable(nr, nc)) {
                bestTurns[nr][nc][d] = 0
                queue.add(Node(nr, nc, d, 0, Node(sr, sc, -1, 0, null)))
            }
        }

        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cur.r == tr && cur.c == tc) {
                val full = ArrayList<Pair<Int, Int>>()
                var n: Node? = cur
                while (n != null) {
                    full.add(n.r to n.c)
                    n = n.parent
                }
                full.reverse()
                return compressPath(full)
            }

            for (d in 0..3) {
                val nextTurns = cur.turns + if (d == cur.dir) 0 else 1
                if (nextTurns > 2) continue
                val nr = cur.r + dirs[d].first
                val nc = cur.c + dirs[d].second
                if (nr in 0 until pRows && nc in 0 until pCols && isPassable(nr, nc)) {
                    if (nextTurns < bestTurns[nr][nc][d]) {
                        bestTurns[nr][nc][d] = nextTurns
                        val node = Node(nr, nc, d, nextTurns, cur)
                        if (d == cur.dir) queue.addFirst(node) else queue.addLast(node)
                    }
                }
            }
        }
        return null
    }

    private fun compressPath(pts: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        if (pts.size <= 2) return pts
        val out = ArrayList<Pair<Int, Int>>(4)
        out.add(pts.first())
        for (i in 1 until pts.size - 1) {
            val prev = pts[i - 1]
            val cur = pts[i]
            val next = pts[i + 1]
            val sameRow = prev.first == cur.first && cur.first == next.first
            val sameCol = prev.second == cur.second && cur.second == next.second
            if (!sameRow && !sameCol) out.add(cur)
        }
        out.add(pts.last())
        return out
    }

    fun findHintPair(board: PetLinkBoard): Pair<Int, Int>? {
        val active = board.cells.indices.filter { board.cells[it] >= 0 }
        for (i in active.indices) {
            val a = active[i]
            val petA = board.cells[a]
            for (j in i + 1 until active.size) {
                val b = active[j]
                if (board.cells[b] == petA && findPath(board, a, b) != null) {
                    return a to b
                }
            }
        }
        return null
    }

    /**
     * Applies the exact post-match shift rule for all 15 supported modes across stages 1..50.
     */
    fun applyShift(board: PetLinkBoard, mode: PetShiftMode): PetLinkBoard {
        if (mode == PetShiftMode.NONE) return board
        val rows = board.rows
        val cols = board.cols
        val grid = Array(rows) { r -> IntArray(cols) { c -> board.cells[r * cols + c] } }

        fun compactRowLeft(r: Int, fromC: Int = 0, toCExclusive: Int = cols) {
            var write = fromC
            for (c in fromC until toCExclusive) {
                val v = grid[r][c]
                if (v >= 0) {
                    grid[r][c] = -1
                    grid[r][write++] = v
                }
            }
        }

        fun compactRowRight(r: Int, fromC: Int = 0, toCExclusive: Int = cols) {
            var write = toCExclusive - 1
            for (c in toCExclusive - 1 downTo fromC) {
                val v = grid[r][c]
                if (v >= 0) {
                    grid[r][c] = -1
                    grid[r][write--] = v
                }
            }
        }

        fun compactColUp(c: Int, fromR: Int = 0, toRExclusive: Int = rows) {
            var write = fromR
            for (r in fromR until toRExclusive) {
                val v = grid[r][c]
                if (v >= 0) {
                    grid[r][c] = -1
                    grid[write++][c] = v
                }
            }
        }

        fun compactColDown(c: Int, fromR: Int = 0, toRExclusive: Int = rows) {
            var write = toRExclusive - 1
            for (r in toRExclusive - 1 downTo fromR) {
                val v = grid[r][c]
                if (v >= 0) {
                    grid[r][c] = -1
                    grid[write--][c] = v
                }
            }
        }

        val midR = rows / 2
        val midC = cols / 2

        when (mode) {
            PetShiftMode.NONE -> Unit

            PetShiftMode.SHIFT_LEFT -> for (r in 0 until rows) compactRowLeft(r)

            PetShiftMode.SHIFT_RIGHT -> for (r in 0 until rows) compactRowRight(r)

            PetShiftMode.SHIFT_DOWN -> for (c in 0 until cols) compactColDown(c)

            PetShiftMode.SHIFT_UP -> for (c in 0 until cols) compactColUp(c)

            PetShiftMode.SPLIT_VERTICAL -> for (c in 0 until cols) {
                compactColUp(c, 0, midR)
                compactColDown(c, midR, rows)
            }

            PetShiftMode.SPLIT_HORIZONTAL -> for (r in 0 until rows) {
                compactRowLeft(r, 0, midC)
                compactRowRight(r, midC, cols)
            }

            PetShiftMode.GATHER_VERTICAL -> for (c in 0 until cols) {
                compactColDown(c, 0, midR)
                compactColUp(c, midR, rows)
            }

            PetShiftMode.GATHER_HORIZONTAL -> for (r in 0 until rows) {
                compactRowRight(r, 0, midC)
                compactRowLeft(r, midC, cols)
            }

            PetShiftMode.SPLIT_OUTWARD -> {
                for (c in 0 until cols) {
                    compactColUp(c, 0, midR)
                    compactColDown(c, midR, rows)
                }
                for (r in 0 until rows) {
                    compactRowLeft(r, 0, midC)
                    compactRowRight(r, midC, cols)
                }
            }

            PetShiftMode.ALTERNATE_ROWS -> for (r in 0 until rows) {
                if (r % 2 == 0) compactRowLeft(r) else compactRowRight(r)
            }

            PetShiftMode.ALTERNATE_COLS -> for (c in 0 until cols) {
                if (c % 2 == 0) compactColDown(c) else compactColUp(c)
            }

            PetShiftMode.CORNER_TOP_LEFT -> {
                for (r in 0 until rows) compactRowLeft(r)
                for (c in 0 until cols) compactColUp(c)
            }

            PetShiftMode.CORNER_BOTTOM_RIGHT -> {
                for (r in 0 until rows) compactRowRight(r)
                for (c in 0 until cols) compactColDown(c)
            }

            PetShiftMode.GATHER_CENTER -> {
                val midRowTop = rows / 2 - 1
                val midRowBot = rows / 2
                val midColLeft = cols / 2 - 1
                val midColRight = cols / 2
                var changed = true
                var guard = 0
                while (changed && guard < 32) {
                    changed = false
                    guard++
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            if (grid[r][c] < 0) {
                                if (r in 1..midRowTop && grid[r - 1][c] >= 0) {
                                    grid[r][c] = grid[r - 1][c]
                                    grid[r - 1][c] = -1
                                    changed = true
                                } else if (r in midRowBot until rows - 1 && grid[r + 1][c] >= 0) {
                                    grid[r][c] = grid[r + 1][c]
                                    grid[r + 1][c] = -1
                                    changed = true
                                }
                            }
                            if (grid[r][c] < 0) {
                                if (c in 1..midColLeft && grid[r][c - 1] >= 0) {
                                    grid[r][c] = grid[r][c - 1]
                                    grid[r][c - 1] = -1
                                    changed = true
                                } else if (c in midColRight until cols - 1 && grid[r][c + 1] >= 0) {
                                    grid[r][c] = grid[r][c + 1]
                                    grid[r][c + 1] = -1
                                    changed = true
                                }
                            }
                        }
                    }
                }
            }
        }

        val out = ArrayList<Int>(rows * cols)
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                out.add(grid[r][c])
            }
        }
        return board.copy(cells = out)
    }

    fun shuffleRemaining(board: PetLinkBoard, random: Random = Random.Default): PetLinkBoard {
        val activeIndices = board.cells.indices.filter { board.cells[it] >= 0 }
        if (activeIndices.size <= 2) return board
        repeat(16) {
            val shuffledPets = activeIndices.map { board.cells[it] }.shuffled(random)
            val next = board.cells.toMutableList()
            activeIndices.forEachIndexed { i, idx -> next[idx] = shuffledPets[i] }
            val candidate = board.copy(cells = next)
            if (findHintPair(candidate) != null) return candidate
        }
        val shuffledPets = activeIndices.map { board.cells[it] }.shuffled(random)
        val next = board.cells.toMutableList()
        activeIndices.forEachIndexed { i, idx -> next[idx] = shuffledPets[i] }
        return board.copy(cells = next)
    }

    fun isCleared(board: PetLinkBoard): Boolean = board.cells.all { it < 0 }

    fun remainingPairs(board: PetLinkBoard): Int = board.cells.count { it >= 0 } / 2

    fun serializeSnapshot(snap: PetLinkSnapshot): String {
        return "v1|${snap.level}|${snap.score}|${snap.timeLeftTenths}|${snap.lives}|${snap.board.rows}|${snap.board.cols}|${snap.board.cells.joinToString(",")}"
    }

    fun parseSnapshot(payload: String): PetLinkSnapshot? {
        return try {
            val parts = payload.split("|")
            if (parts.size < 8 || parts[0] != "v1") return null
            val level = parts[1].toInt().coerceIn(1, TOTAL_LEVELS)
            val maxT = stageSpecFor(level).timeLimitTenths
            val score = parts[2].toInt().coerceAtLeast(0)
            val timeLeftTenths = parts[3].toInt().coerceIn(1, maxT)
            val lives = parts[4].toInt().coerceAtLeast(0)
            val rows = parts[5].toInt()
            val cols = parts[6].toInt()
            val cells = parts[7].split(",").map { it.toInt() }
            if (rows <= 0 || cols <= 0 || cells.size != rows * cols) return null
            val board = PetLinkBoard(rows, cols, cells)
            if (isCleared(board)) return null
            PetLinkSnapshot(level, score, timeLeftTenths, lives, board)
        } catch (_: Throwable) {
            null
        }
    }
}

private class PetLinkAudioPlayer(private val context: Context) {
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val clickId: Int = loadAssetSound("games/petlink/sounds/click.wav", "petlink_click.wav")
    private val matchId: Int = loadAssetSound("games/petlink/sounds/match.mp3", "petlink_match.mp3")
    private val clearId: Int = loadAssetSound("games/petlink/sounds/clear.mp3", "petlink_clear.mp3")

    private fun loadAssetSound(assetPath: String, cacheName: String): Int {
        return runCatching {
            context.assets.openFd(assetPath).use { afd -> soundPool.load(afd, 1) }
        }.getOrElse {
            runCatching {
                val outFile = File(context.cacheDir, cacheName)
                if (!outFile.exists() || outFile.length() == 0L) {
                    context.assets.open(assetPath).use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                soundPool.load(outFile.absolutePath, 1)
            }.getOrDefault(0)
        }
    }

    fun playClick(enabled: Boolean) {
        if (enabled && clickId != 0) soundPool.play(clickId, 0.95f, 0.95f, 1, 0, 1.0f)
    }

    fun playMatch(enabled: Boolean) {
        if (enabled && matchId != 0) soundPool.play(matchId, 1.0f, 1.0f, 1, 0, 1.0f)
    }

    fun playClear(enabled: Boolean) {
        if (enabled && clearId != 0) soundPool.play(clearId, 1.0f, 1.0f, 2, 0, 1.0f)
    }

    fun release() {
        runCatching { soundPool.release() }
    }
}

private fun loadPetSpriteBitmaps(context: Context): List<ImageBitmap?> {
    return List(PetLinkEngine.TOTAL_SPRITES) { idx ->
        val fileName = "games/petlink/pets/pet_%02d.png".format(idx + 1)
        runCatching {
            context.assets.open(fileName).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
    }
}

@Composable
fun PetLink25GameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    val gameId = MiniGameCatalog.ID_PET_LINK

    val petBitmaps = remember { loadPetSpriteBitmaps(context) }
    val petAudio = remember { PetLinkAudioPlayer(context) }

    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    var latestStage by remember {
        mutableIntStateOf(storage.getLatestProgressStage(gameId, 1).coerceIn(1, PetLinkEngine.TOTAL_LEVELS))
    }
    var clearedStages by remember { mutableStateOf(storage.getClearedStages(gameId)) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initSnap = remember {
        val initMaxT = PetLinkEngine.stageSpecFor(latestStage).timeLimitTenths
        when {
            isTutorial -> PetLinkSnapshot(1, 0, PetLinkEngine.MAX_TIME_TENTHS, PetLinkEngine.INITIAL_LIVES, PetLinkEngine.createTutorialBoard())
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                PetLinkEngine.parseSnapshot(savedSnap.payload)
                    ?: PetLinkSnapshot(latestStage, 0, initMaxT, PetLinkEngine.INITIAL_LIVES, PetLinkEngine.createBoard(latestStage))
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                PetLinkSnapshot(latestStage, 0, initMaxT, PetLinkEngine.INITIAL_LIVES, PetLinkEngine.createBoard(latestStage))
            }
        }
    }

    var stage by remember { mutableIntStateOf(initSnap.level) }
    var score by remember { mutableIntStateOf(initSnap.score) }
    var timeLeftTenths by remember { mutableIntStateOf(initSnap.timeLeftTenths) }
    var lives by remember { mutableIntStateOf(initSnap.lives) }
    var board by remember { mutableStateOf(initSnap.board) }

    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    var hintPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var activeBeam by remember { mutableStateOf<List<Pair<Int, Int>>?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var showWin by remember { mutableStateOf(false) }
    var showAllClear by remember { mutableStateOf(false) }
    var showGameOver by remember { mutableStateOf(false) }
    var gameOverReason by remember { mutableStateOf("") }
    var lastClearBonus by remember { mutableIntStateOf(0) }
    var showRules by remember { mutableStateOf(false) }
    var showLevelPicker by remember { mutableStateOf(false) }
    var forceClassicOrientation by remember { mutableStateOf(false) }

    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }

    val stageSpec = remember(stage) { PetLinkEngine.stageSpecFor(stage) }

    fun persistProgressSnapshot(
        lvl: Int = stage,
        sc: Int = score,
        tTenths: Int = timeLeftTenths,
        lv: Int = lives,
        b: PetLinkBoard = board
    ) {
        if (isTutorial || PetLinkEngine.isCleared(b) || showGameOver) return
        val leftPairs = PetLinkEngine.remainingPairs(b)
        val sec = (tTenths + 9) / 10
        val summary = "第 $lvl/${PetLinkEngine.TOTAL_LEVELS} 关(${PetLinkEngine.stageSpecFor(lvl).shiftMode.shortBadge}) · 剩 $leftPairs 对 · ${sec}s · ${sc}分"
        storage.saveSnapshot(
            gameId = gameId,
            summary = summary,
            payload = PetLinkEngine.serializeSnapshot(PetLinkSnapshot(lvl, sc, tTenths, lv, b))
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            persistProgressSnapshot()
            petAudio.release()
        }
    }

    val pulseAnim = rememberInfiniteTransition(label = "petLinkSel")
    val selScale by pulseAnim.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(tween(360, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "petLinkSelScale"
    )

    LaunchedEffect(activeBeam) {
        if (activeBeam != null) {
            delay(240)
            activeBeam = null
        }
    }

    LaunchedEffect(stage, isTutorial, isPaused, showWin, showAllClear, showGameOver, pendingResume, showRules, showLevelPicker) {
        val running = !isTutorial && !isPaused && !showWin && !showAllClear && !showGameOver &&
            pendingResume == null && !showRules && !showLevelPicker
        if (running) {
            while (timeLeftTenths > 0) {
                delay(100)
                timeLeftTenths = (timeLeftTenths - 1).coerceAtLeast(0)
            }
            if (!PetLinkEngine.isCleared(board)) {
                storage.clearSnapshot(gameId)
                audio.playGameOver()
                gameOverReason = "第 $stage 关时间耗尽！每消除一对宠物可恢复 +3 秒时间哦。"
                showGameOver = true
            }
        }
    }

    fun startStage(lvl: Int, keepScore: Boolean = false, keepLives: Boolean = false) {
        val safeLvl = lvl.coerceIn(1, PetLinkEngine.TOTAL_LEVELS)
        val spec = PetLinkEngine.stageSpecFor(safeLvl)
        isTutorial = false
        stage = safeLvl
        if (!keepScore) score = 0
        if (!keepLives) lives = PetLinkEngine.INITIAL_LIVES
        timeLeftTenths = spec.timeLimitTenths
        board = PetLinkEngine.createBoard(safeLvl)
        selectedIdx = null
        hintPair = null
        activeBeam = null
        isPaused = false
        showWin = false
        showAllClear = false
        showGameOver = false
        persistProgressSnapshot(safeLvl, score, timeLeftTenths, lives, board)
    }

    fun startTutorial() {
        isTutorial = true
        board = PetLinkEngine.createTutorialBoard()
        selectedIdx = null
        hintPair = null
        activeBeam = null
        isPaused = false
        score = 0
        timeLeftTenths = PetLinkEngine.MAX_TIME_TENTHS
        lives = PetLinkEngine.INITIAL_LIVES
        showWin = false
        showAllClear = false
        showGameOver = false
    }

    fun triggerHint() {
        if (isTutorial || isPaused || showWin || showAllClear || showGameOver) return
        if (lives <= 0) {
            audio.playInvalid()
            callout = FloatingCallout(++fxCounter, "生命/提示次数不足", Color(0xFFF87171))
            return
        }
        val pair = PetLinkEngine.findHintPair(board)
        if (pair != null) {
            lives--
            hintPair = pair
            petAudio.playClick(audio.soundEnabled)
            callout = FloatingCallout(++fxCounter, "💡 已标出可消对 (-1)", Color(0xFFFDE047))
            persistProgressSnapshot()
        }
    }

    fun triggerManualShuffle() {
        if (isTutorial || isPaused || showWin || showAllClear || showGameOver) return
        if (lives <= 0) {
            audio.playInvalid()
            callout = FloatingCallout(++fxCounter, "重排次数已用尽", Color(0xFFF87171))
            return
        }
        lives--
        board = PetLinkEngine.shuffleRemaining(board)
        selectedIdx = null
        hintPair = null
        petAudio.playClick(audio.soundEnabled)
        callout = FloatingCallout(++fxCounter, "🔀 已重排宠物 (-1)", Color(0xFF38BDF8))
        persistProgressSnapshot()
    }

    fun onTileClick(idx: Int, displayTransposed: Boolean) {
        if (isPaused || showWin || showAllClear || showGameOver || pendingResume != null) return
        if (idx !in board.cells.indices || board.cells[idx] < 0) return

        val prev = selectedIdx
        if (prev == null) {
            selectedIdx = idx
            petAudio.playClick(audio.soundEnabled)
            return
        }
        if (prev == idx) {
            selectedIdx = null
            petAudio.playClick(audio.soundEnabled)
            return
        }

        val path = PetLinkEngine.findPath(board, prev, idx)
        if (path == null) {
            petAudio.playClick(audio.soundEnabled)
            selectedIdx = idx
            return
        }

        activeBeam = path
        hintPair = null
        selectedIdx = null

        val nextCells = board.cells.toMutableList()
        nextCells[prev] = -1
        nextCells[idx] = -1
        var nextBoard = board.copy(cells = nextCells)
        if (!isTutorial) {
            nextBoard = PetLinkEngine.applyShift(nextBoard, stageSpec.shiftMode)
        }

        score += PetLinkEngine.MATCH_SCORE
        if (!isTutorial) {
            timeLeftTenths = (timeLeftTenths + PetLinkEngine.MATCH_TIME_BONUS_TENTHS)
                .coerceAtMost(stageSpec.timeLimitTenths)
        }

        fun normalizedCoord(cellIdx: Int): Pair<Float, Float> {
            val lr = cellIdx / board.cols
            val lc = cellIdx % board.cols
            return if (displayTransposed) {
                val dc = board.rows - 1 - lr
                val dr = lc
                (dc + 0.5f) / board.rows to (dr + 0.5f) / board.cols
            } else {
                (lc + 0.5f) / board.cols to (lr + 0.5f) / board.rows
            }
        }
        val (ax, ay) = normalizedCoord(prev)
        val (bx, by) = normalizedCoord(idx)
        bursts = listOf(
            JuiceBurstEvent(++fxCounter, ax, ay, Color(0xFFFDE047), 10),
            JuiceBurstEvent(++fxCounter, bx, by, Color(0xFF4ADE80), 10)
        )
        callout = FloatingCallout(
            ++fxCounter,
            if (isTutorial) "✨ 配对成功!" else "+10 · +3s",
            Color(0xFFBEF264)
        )

        if (!isTutorial && score > bestScore) {
            bestScore = score
            storage.saveBestScore(gameId, bestScore)
        }

        if (PetLinkEngine.isCleared(nextBoard)) {
            board = nextBoard
            petAudio.playClear(audio.soundEnabled)
            if (isTutorial) {
                storage.markTutorialDone(gameId)
                showWin = true
            } else {
                val bonus = PetLinkEngine.levelClearBonus(timeLeftTenths, stageSpec.timeLimitTenths)
                lastClearBonus = bonus
                score += bonus
                if (score > bestScore) {
                    bestScore = score
                    storage.saveBestScore(gameId, bestScore)
                }
                storage.clearSnapshot(gameId)
                storage.incrementWins(gameId)
                clearedStages = storage.markStageCleared(gameId, stage)
                if (stage >= PetLinkEngine.TOTAL_LEVELS) {
                    latestStage = storage.advanceLatestProgress(gameId, PetLinkEngine.TOTAL_LEVELS)
                    showAllClear = true
                } else {
                    latestStage = storage.advanceLatestProgress(gameId, stage + 1)
                    showWin = true
                }
            }
            return
        }

        petAudio.playMatch(audio.soundEnabled)

        if (!isTutorial && PetLinkEngine.findHintPair(nextBoard) == null) {
            if (lives > 0) {
                lives--
                nextBoard = PetLinkEngine.shuffleRemaining(nextBoard)
                callout = FloatingCallout(++fxCounter, "🔀 无路可走·自动重排 (-1)", Color(0xFF38BDF8))
            } else {
                board = nextBoard
                storage.clearSnapshot(gameId)
                audio.playGameOver()
                gameOverReason = "棋盘已无可用配对，且重排生命次数已归零！"
                showGameOver = true
                return
            }
        }

        board = nextBoard
        persistProgressSnapshot(stage, score, timeLeftTenths, lives, nextBoard)
    }

    val statusSubtitle = if (isTutorial) {
        "原版素材互动教学"
    } else {
        "第 $stage/${PetLinkEngine.TOTAL_LEVELS} 关·${stageSpec.shiftMode.shortBadge} · ❤️$lives · ${score}分"
    }

    val tutBanner = if (isTutorial && !showWin) {
        "点击两只相同的小宠物（如熊猫、粉象或章鱼），两折以内即可连线消除！"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.petLink25Game,
        palette = palette,
        subtitle = statusSubtitle,
        isTutorialMode = isTutorial,
        tutorialBannerText = tutBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onOpenLevels = if (!isTutorial) { { showLevelPicker = true } } else null,
        onBackToHub = {
            persistProgressSnapshot()
            onBackToHub()
        },
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = { startTutorial() },
        onSkipTutorial = {
            storage.markTutorialDone(gameId)
            startStage(latestStage)
        },
        onRestart = {
            if (isTutorial) startTutorial()
            else {
                storage.clearSnapshot(gameId)
                startStage(stage)
            }
        }
    ) { windowInfo ->
        val usePortraitTransposed = !isTutorial && !windowInfo.isLandscape && !windowInfo.isTablet && !forceClassicOrientation
        val dispCols = if (usePortraitTransposed) board.rows else board.cols
        val dispRows = if (usePortraitTransposed) board.cols else board.rows

        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (!isTutorial) {
                        PetLinkTimerHudBar(
                            stage = stage,
                            totalLevels = PetLinkEngine.TOTAL_LEVELS,
                            shiftLabel = stageSpec.shiftMode.label,
                            remainingPairs = PetLinkEngine.remainingPairs(board),
                            timeLeftTenths = timeLeftTenths,
                            maxTimeTenths = stageSpec.timeLimitTenths,
                            lives = lives,
                            score = score,
                            isPaused = isPaused
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        val boardAspect = (dispCols + 0.64f) / (dispRows + 0.64f)
                        FitAspectBox(
                            aspectRatio = boardAspect,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFF0A0D14))
                                    .border(1.5.dp, Color(0xFF334155), RoundedCornerShape(12.dp))
                            ) {
                                if (isPaused) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { isPaused = false },
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("⏸", fontSize = 44.sp)
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "游戏已暂停（进度已自动存档）",
                                            color = Color(0xFFFDE047),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = "点击任意处继续倒计时",
                                            color = Color(0xFF94A3B8),
                                            fontSize = 13.sp
                                        )
                                    }
                                } else {
                                    PetLinkBoardGrid(
                                        board = board,
                                        dispRows = dispRows,
                                        dispCols = dispCols,
                                        transposed = usePortraitTransposed,
                                        petBitmaps = petBitmaps,
                                        selectedIdx = selectedIdx,
                                        hintPair = hintPair,
                                        selScale = selScale,
                                        activeBeam = activeBeam,
                                        onTileClick = { idx -> onTileClick(idx, usePortraitTransposed) }
                                    )
                                    BoardJuiceBurstOverlay(bursts = bursts)
                                    FloatingCalloutOverlay(callout = callout)
                                }
                            }
                        }
                    }
                }
            },
            controlsContent = {
                if (!isTutorial) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ErgonomicActionButton(
                            text = "💡 提示($lives)",
                            palette = palette,
                            windowInfo = windowInfo,
                            modifier = Modifier.weight(1f),
                            onClick = { triggerHint() }
                        )
                        ErgonomicActionButton(
                            text = "🔀 重排",
                            palette = palette,
                            windowInfo = windowInfo,
                            modifier = Modifier.weight(1f),
                            onClick = { triggerManualShuffle() }
                        )
                        ErgonomicActionButton(
                            text = if (isPaused) "▶ 继续" else "⏸ 暂停",
                            palette = palette,
                            windowInfo = windowInfo,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                isPaused = !isPaused
                                persistProgressSnapshot()
                                petAudio.playClick(audio.soundEnabled)
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ErgonomicActionButton(
                            text = "☰ 选关(第${stage}/${PetLinkEngine.TOTAL_LEVELS}关·最高${bestScore}分)",
                            palette = palette,
                            windowInfo = windowInfo,
                            modifier = Modifier.weight(1f),
                            onClick = { showLevelPicker = true }
                        )
                        if (!windowInfo.isLandscape && !windowInfo.isTablet) {
                            ErgonomicActionButton(
                                text = if (forceClassicOrientation) "竖排大格" else "原版14×10",
                                palette = palette,
                                windowInfo = windowInfo,
                                onClick = {
                                    forceClassicOrientation = !forceClassicOrientation
                                    petAudio.playClick(audio.soundEnabled)
                                }
                            )
                        }
                    }
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🐾 宠物连连看 2.5",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                PetLinkEngine.parseSnapshot(snapPrompt.payload)?.let { s ->
                    stage = s.level
                    score = s.score
                    timeLeftTenths = s.timeLeftTenths
                    lives = s.lives
                    board = s.board
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                storage.clearSnapshot(gameId)
                startStage(latestStage)
            }
        )
    }

    if (showLevelPicker) {
        SharedLevelPickerSheet(
            title = "宠物连连看 2.5（精选 50 关）",
            currentPlayingLevel = stage,
            latestProgressLevel = latestStage,
            clearedLevels = clearedStages,
            totalSelectableLevels = PetLinkEngine.TOTAL_LEVELS,
            palette = palette,
            badgeForLevel = { lvl -> PetLinkEngine.stageSpecFor(lvl).badge },
            onSelectLevel = { lvl -> startStage(lvl) },
            onDismiss = { showLevelPicker = false }
        )
    }

    if (showWin) {
        val nextLevel = (stage + 1).coerceAtMost(PetLinkEngine.TOTAL_LEVELS)
        val nextSpec = PetLinkEngine.stageSpecFor(nextLevel)
        val lifeReward = PetLinkEngine.lifeRewardForAdvancingTo(nextLevel)
        SharedGameResultDialog(
            emoji = if (isTutorial) "🎓" else "🎉",
            title = if (isTutorial) "宠物连连看教学通关！" else "第 $stage 关完美过关！",
            message = if (isTutorial) {
                "原版画风与音效就位！即将进入 50 关超长挑战（前 9 关经典复刻 + 41 关花样大师）！"
            } else {
                "速度时间奖：+$lastClearBonus 分\n当前累计总分：$score 分\n下一关奖励：❤️ +$lifeReward 次生命\n第 $nextLevel 关：${nextSpec.distinctPets}种宠物 · ${nextSpec.shiftMode.label} · ${nextSpec.timeLimitTenths / 10}秒"
            },
            primaryLabel = if (isTutorial) "开始第 $latestStage 关 →" else "进入第 $nextLevel 关 →",
            palette = palette,
            onPrimary = {
                if (isTutorial) {
                    startStage(latestStage)
                } else {
                    lives += lifeReward
                    startStage(nextLevel, keepScore = true, keepLives = true)
                }
            }
        )
    }

    if (showAllClear) {
        SharedGameResultDialog(
            emoji = "🏆",
            title = "全部 50 关大满贯通关！",
            message = "传奇诞生！你已征服《宠物连连看 2.5》全部 50 关！\n本关速度奖：+$lastClearBonus 分\n最终总分：$score 分（历史最高：$bestScore 分）",
            primaryLabel = "从第 1 关再战一轮",
            secondaryLabel = "自由选关",
            palette = palette,
            onPrimary = { startStage(1) },
            onSecondary = {
                showAllClear = false
                showLevelPicker = true
            }
        )
    }

    if (showGameOver) {
        SharedGameResultDialog(
            emoji = "⏱️",
            title = "挑战失败",
            message = "$gameOverReason\n本次得分：$score 分（最高：$bestScore 分）",
            primaryLabel = "重新挑战第 $stage 关",
            secondaryLabel = "选择其他关卡",
            palette = palette,
            onPrimary = { startStage(stage) },
            onSecondary = {
                showGameOver = false
                showLevelPicker = true
            }
        )
    }
}

@Composable
private fun PetLinkTimerHudBar(
    stage: Int,
    totalLevels: Int,
    shiftLabel: String,
    remainingPairs: Int,
    timeLeftTenths: Int,
    maxTimeTenths: Int,
    lives: Int,
    score: Int,
    isPaused: Boolean
) {
    val fraction = (timeLeftTenths.toFloat() / maxTimeTenths.coerceAtLeast(10)).coerceIn(0f, 1f)
    val secLeft = (timeLeftTenths + 9) / 10
    val barColor = when {
        fraction > 0.45f -> Color(0xFF4ADE80)
        fraction > 0.20f -> Color(0xFFFACC15)
        else -> Color(0xFFEF4444)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xCC111827))
            .border(1.dp, Color(0x554ADE80), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "第$stage/${totalLevels}关 · $shiftLabel",
                color = Color(0xFFBEF264),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "剩${remainingPairs}对 · ❤️$lives · ${score}分",
                color = Color(0xFFE2E8F0),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isPaused) "⏸ ${secLeft}s" else "⏱ ${secLeft}s",
                color = barColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF1E293B))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Brush.horizontalGradient(listOf(barColor.copy(alpha = 0.85f), barColor)))
            )
        }
    }
}

@Composable
private fun PetLinkBoardGrid(
    board: PetLinkBoard,
    dispRows: Int,
    dispCols: Int,
    transposed: Boolean,
    petBitmaps: List<ImageBitmap?>,
    selectedIdx: Int?,
    hintPair: Pair<Int, Int>?,
    selScale: Float,
    activeBeam: List<Pair<Int, Int>>?,
    onTileClick: (Int) -> Unit
) {
    fun logicalIndex(dr: Int, dc: Int): Int {
        return if (transposed) {
            val lr = board.rows - 1 - dc
            val lc = dr
            lr * board.cols + lc
        } else {
            dr * board.cols + dc
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(1.5.dp)
        ) {
            for (dr in 0 until dispRows) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    for (dc in 0 until dispCols) {
                        val idx = logicalIndex(dr, dc)
                        val petId = board.cells[idx]
                        val isSel = selectedIdx == idx
                        val isHint = hintPair?.let { it.first == idx || it.second == idx } == true

                        if (petId < 0) {
                            Spacer(modifier = Modifier.weight(1f).fillMaxHeight())
                        } else {
                            val bmp = petBitmaps.getOrNull(petId)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        val s = if (isSel) selScale else 1f
                                        scaleX = s
                                        scaleY = s
                                    }
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFF8FAFC))
                                    .border(
                                        width = when {
                                            isSel -> 2.4.dp
                                            isHint -> 2.2.dp
                                            else -> 1.dp
                                        },
                                        color = when {
                                            isSel -> Color(0xFFFF2E63)
                                            isHint -> Color(0xFFFDE047)
                                            else -> Color(0xFF94A3B8)
                                        },
                                        shape = RoundedCornerShape(4.dp)
                                    )
                                    .clickable { onTileClick(idx) }
                                    .padding(1.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "宠物 #${petId + 1}",
                                        contentScale = ContentScale.Fit,
                                        filterQuality = FilterQuality.Medium,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                if (isSel) {
                                    Box(modifier = Modifier.fillMaxSize().background(Color(0x28FF2E63)))
                                } else if (isHint) {
                                    Box(modifier = Modifier.fillMaxSize().background(Color(0x38FDE047)))
                                }
                            }
                        }
                    }
                }
            }
        }

        val beam = activeBeam
        if (beam != null && beam.size >= 2) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cellW = size.width / dispCols
                val cellH = size.height / dispRows
                fun paddedToOffset(prPc: Pair<Int, Int>): Offset {
                    val lr = prPc.first - 1f
                    val lc = prPc.second - 1f
                    val (dr, dc) = if (transposed) {
                        lc to (board.rows - 1f - lr)
                    } else {
                        lr to lc
                    }
                    val cx = ((dc + 0.5f) * cellW).coerceIn(-4f, size.width + 4f)
                    val cy = ((dr + 0.5f) * cellH).coerceIn(-4f, size.height + 4f)
                    return Offset(cx, cy)
                }

                val path = Path().apply {
                    val p0 = paddedToOffset(beam.first())
                    moveTo(p0.x, p0.y)
                    for (k in 1 until beam.size) {
                        val pk = paddedToOffset(beam[k])
                        lineTo(pk.x, pk.y)
                    }
                }
                drawPath(path, Color(0xAA22D3EE), style = Stroke(width = 12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, Color(0xFFFEF08A), style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}
