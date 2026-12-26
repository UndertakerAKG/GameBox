package com.gamebox.plugin.petlink

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.plugin.NativeGamePlugin
import com.watersort.game.plugin.PluginControlSize
import com.watersort.game.plugin.PluginHostBridge
import com.watersort.game.plugin.PluginRuleStep
import com.watersort.game.plugin.PluginSound
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Pure Native Kotlin + Jetpack Compose Dynamic Plugin: 🐾 宠物连连看 2.5 (50-Level Edition).
 */
class PetLink25Plugin : NativeGamePlugin {

    override val pluginId: String = "pet_link_25_native"
    override val title: String = "宠物连连看 2.5"
    override val subtitle: String = "原生插件 · 4399全原版素材 · 50关可存档"
    override val version: String = "1.1.0"
    override val iconEmoji: String = "🐾"
    override val category: String = "puzzle"
    override val accentStartColor: Long = 0xFF4ADE80
    override val accentEndColor: Long = 0xFF16A34A

    override val rules: List<PluginRuleStep> = listOf(
        PluginRuleStep("🐾", "100% 原版宠物与音效", "内置 4399 原版全部 45 张无损卡通宠物图块与原声点击、消除、通关音效，纯原生零 WebView！"),
        PluginRuleStep("⚡", "10×14 经典两折连消", "每局 140 只宠物（70 对），两折以内连线消除，+10 分并恢复 +3 秒倒计时！"),
        PluginRuleStep("🧭", "50 关超丰富花样移位", "第 1~9 关 100% 还原原版经典移位；第 10~50 关解锁全 45 只宠物 + 上下/左右聚中、四角扩散、交错横/纵移、左上/右下收拢与极速挑战！"),
        PluginRuleStep("💾", "自动存档与自由选关", "每步自动保存残局进度（关卡、剩余宠物、倒计时、生命与得分），支持弹窗续玩与 50 关自由选关。")
    )

    override val tips: List<String> = listOf(
        "初始 6 次生命/重排机会，过第 2~4 关 +1 次，过第 5~50 关 +2 次；提示和死局自动重排消耗 1 次生命。",
        "手机竖屏自动切换 10×14 竖排大格更易单手点按，平板 7:5 屏幕 1:1 还原原版 14×10 棋盘！"
    )

    @Composable
    override fun Content(host: PluginHostBridge) {
        PetLink25PluginView(host = host)
    }
}

private enum class ShiftRule(val label: String, val badge: String) {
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

private data class StageInfo(
    val level: Int,
    val distinctPets: Int,
    val shift: ShiftRule,
    val timeLimitTenths: Int,
    val badge: String
)

private data class BoardState(
    val rows: Int,
    val cols: Int,
    val cells: List<Int>
)

private data class SavedState(
    val level: Int,
    val score: Int,
    val timeLeftTenths: Int,
    val lives: Int,
    val board: BoardState
)

private object PluginPetEngine {
    const val ROWS = 10
    const val COLS = 14
    const val TOTAL_LEVELS = 50
    const val TOTAL_SPRITES = 45
    const val MAX_TIME_TENTHS = 2000
    const val MATCH_BONUS_TENTHS = 30
    const val MATCH_SCORE = 10
    const val INITIAL_LIVES = 6

    private val extendedCycle = listOf(
        ShiftRule.GATHER_VERTICAL,
        ShiftRule.GATHER_HORIZONTAL,
        ShiftRule.SPLIT_OUTWARD,
        ShiftRule.ALTERNATE_ROWS,
        ShiftRule.ALTERNATE_COLS,
        ShiftRule.CORNER_TOP_LEFT,
        ShiftRule.CORNER_BOTTOM_RIGHT,
        ShiftRule.SPLIT_VERTICAL,
        ShiftRule.SPLIT_HORIZONTAL,
        ShiftRule.GATHER_CENTER,
        ShiftRule.SHIFT_DOWN,
        ShiftRule.SHIFT_LEFT,
        ShiftRule.SHIFT_UP,
        ShiftRule.SHIFT_RIGHT
    )

    fun stageFor(level: Int): StageInfo = when (val lvl = level.coerceIn(1, TOTAL_LEVELS)) {
        1 -> StageInfo(1, 30, ShiftRule.NONE, 2000, "30宠")
        2 -> StageInfo(2, 35, ShiftRule.NONE, 2000, "35宠")
        3 -> StageInfo(3, 40, ShiftRule.SPLIT_VERTICAL, 2000, "上下分")
        4 -> StageInfo(4, 40, ShiftRule.SPLIT_HORIZONTAL, 2000, "左右分")
        5 -> StageInfo(5, 40, ShiftRule.SHIFT_LEFT, 2000, "左移")
        6 -> StageInfo(6, 40, ShiftRule.SHIFT_DOWN, 2000, "下落")
        7 -> StageInfo(7, 40, ShiftRule.SHIFT_UP, 2000, "上升")
        8 -> StageInfo(8, 40, ShiftRule.SHIFT_RIGHT, 2000, "右移")
        9 -> StageInfo(9, 40, ShiftRule.GATHER_CENTER, 2000, "聚中心")
        TOTAL_LEVELS -> StageInfo(TOTAL_LEVELS, TOTAL_SPRITES, ShiftRule.GATHER_CENTER, 1100, "终极👑")
        else -> {
            val pets = if (lvl <= 19) 42 else TOTAL_SPRITES
            val shift = extendedCycle[(lvl - 10) % extendedCycle.size]
            val sec = (190 - ((lvl - 10) * 75) / 39).coerceIn(115, 190)
            val badge = if (lvl >= 35) "${shift.badge}⚡" else shift.badge
            StageInfo(lvl, pets, shift, sec * 10, badge)
        }
    }

    fun lifeReward(nextLevel: Int): Int = if (nextLevel > 4) 2 else 1

    fun clearBonus(timeLeftTenths: Int, maxTimeTenths: Int): Int {
        val elapsedTenths = (maxTimeTenths - timeLeftTenths).coerceAtLeast(0)
        val scaledFrame = elapsedTenths * 1.2 * (MAX_TIME_TENTHS.toDouble() / maxTimeTenths.coerceAtLeast(100))
        return ((1800.0 - scaledFrame) / 3.0).roundToInt().coerceAtLeast(0)
    }

    fun createBoard(level: Int, random: Random = Random.Default): BoardState {
        val spec = stageFor(level)
        val pairs = (ROWS * COLS) / 2
        val types = spec.distinctPets.coerceIn(4, TOTAL_SPRITES)
        val half = ArrayList<Int>(pairs)
        for (i in 0 until minOf(types, pairs)) half.add(i)
        while (half.size < pairs) half.add(random.nextInt(types))
        val cells = ArrayList<Int>(ROWS * COLS)
        cells.addAll(half)
        cells.addAll(half)
        cells.shuffle(random)
        var b = BoardState(ROWS, COLS, cells)
        if (findHint(b) == null) b = shuffle(b, random)
        return b
    }

    fun findPath(board: BoardState, idxA: Int, idxB: Int): List<Pair<Int, Int>>? {
        if (idxA == idxB || idxA !in board.cells.indices || idxB !in board.cells.indices) return null
        val pA = board.cells[idxA]
        if (pA < 0 || pA != board.cells[idxB]) return null
        val pRows = board.rows + 2
        val pCols = board.cols + 2
        val sr = idxA / board.cols + 1
        val sc = idxA % board.cols + 1
        val tr = idxB / board.cols + 1
        val tc = idxB % board.cols + 1

        fun passable(r: Int, c: Int): Boolean {
            if (r == tr && c == tc) return true
            if (r == 0 || r == pRows - 1 || c == 0 || c == pCols - 1) return true
            return board.cells[(r - 1) * board.cols + (c - 1)] < 0
        }

        data class Node(val r: Int, val c: Int, val dir: Int, val turns: Int, val parent: Node?)
        val dirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        val best = Array(pRows) { Array(pCols) { IntArray(4) { Int.MAX_VALUE } } }
        val q = ArrayDeque<Node>()

        for (d in 0..3) {
            val nr = sr + dirs[d].first
            val nc = sc + dirs[d].second
            if (nr in 0 until pRows && nc in 0 until pCols && passable(nr, nc)) {
                best[nr][nc][d] = 0
                q.add(Node(nr, nc, d, 0, Node(sr, sc, -1, 0, null)))
            }
        }
        while (q.isNotEmpty()) {
            val cur = q.removeFirst()
            if (cur.r == tr && cur.c == tc) {
                val pts = ArrayList<Pair<Int, Int>>()
                var n: Node? = cur
                while (n != null) {
                    pts.add(n.r to n.c)
                    n = n.parent
                }
                pts.reverse()
                return compress(pts)
            }
            for (d in 0..3) {
                val nt = cur.turns + if (d == cur.dir) 0 else 1
                if (nt > 2) continue
                val nr = cur.r + dirs[d].first
                val nc = cur.c + dirs[d].second
                if (nr in 0 until pRows && nc in 0 until pCols && passable(nr, nc) && nt < best[nr][nc][d]) {
                    best[nr][nc][d] = nt
                    val node = Node(nr, nc, d, nt, cur)
                    if (d == cur.dir) q.addFirst(node) else q.addLast(node)
                }
            }
        }
        return null
    }

    private fun compress(pts: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        if (pts.size <= 2) return pts
        val out = ArrayList<Pair<Int, Int>>(4)
        out.add(pts.first())
        for (i in 1 until pts.size - 1) {
            val a = pts[i - 1]; val b = pts[i]; val c = pts[i + 1]
            if (!(a.first == b.first && b.first == c.first) && !(a.second == b.second && b.second == c.second)) {
                out.add(b)
            }
        }
        out.add(pts.last())
        return out
    }

    fun findHint(board: BoardState): Pair<Int, Int>? {
        val active = board.cells.indices.filter { board.cells[it] >= 0 }
        for (i in active.indices) {
            val a = active[i]; val pa = board.cells[a]
            for (j in i + 1 until active.size) {
                val b = active[j]
                if (board.cells[b] == pa && findPath(board, a, b) != null) return a to b
            }
        }
        return null
    }

    fun applyShift(board: BoardState, rule: ShiftRule): BoardState {
        if (rule == ShiftRule.NONE) return board
        val rows = board.rows; val cols = board.cols
        val g = Array(rows) { r -> IntArray(cols) { c -> board.cells[r * cols + c] } }

        fun rowL(r: Int, lo: Int = 0, hi: Int = cols) {
            var w = lo
            for (c in lo until hi) { val v = g[r][c]; if (v >= 0) { g[r][c] = -1; g[r][w++] = v } }
        }
        fun rowR(r: Int, lo: Int = 0, hi: Int = cols) {
            var w = hi - 1
            for (c in hi - 1 downTo lo) { val v = g[r][c]; if (v >= 0) { g[r][c] = -1; g[r][w--] = v } }
        }
        fun colU(c: Int, lo: Int = 0, hi: Int = rows) {
            var w = lo
            for (r in lo until hi) { val v = g[r][c]; if (v >= 0) { g[r][c] = -1; g[w++][c] = v } }
        }
        fun colD(c: Int, lo: Int = 0, hi: Int = rows) {
            var w = hi - 1
            for (r in hi - 1 downTo lo) { val v = g[r][c]; if (v >= 0) { g[r][c] = -1; g[w--][c] = v } }
        }

        val midR = rows / 2; val midC = cols / 2
        when (rule) {
            ShiftRule.NONE -> Unit
            ShiftRule.SHIFT_LEFT -> for (r in 0 until rows) rowL(r)
            ShiftRule.SHIFT_RIGHT -> for (r in 0 until rows) rowR(r)
            ShiftRule.SHIFT_DOWN -> for (c in 0 until cols) colD(c)
            ShiftRule.SHIFT_UP -> for (c in 0 until cols) colU(c)
            ShiftRule.SPLIT_VERTICAL -> for (c in 0 until cols) { colU(c, 0, midR); colD(c, midR, rows) }
            ShiftRule.SPLIT_HORIZONTAL -> for (r in 0 until rows) { rowL(r, 0, midC); rowR(r, midC, cols) }
            ShiftRule.GATHER_VERTICAL -> for (c in 0 until cols) { colD(c, 0, midR); colU(c, midR, rows) }
            ShiftRule.GATHER_HORIZONTAL -> for (r in 0 until rows) { rowR(r, 0, midC); rowL(r, midC, cols) }
            ShiftRule.SPLIT_OUTWARD -> {
                for (c in 0 until cols) { colU(c, 0, midR); colD(c, midR, rows) }
                for (r in 0 until rows) { rowL(r, 0, midC); rowR(r, midC, cols) }
            }
            ShiftRule.ALTERNATE_ROWS -> for (r in 0 until rows) { if (r % 2 == 0) rowL(r) else rowR(r) }
            ShiftRule.ALTERNATE_COLS -> for (c in 0 until cols) { if (c % 2 == 0) colD(c) else colU(c) }
            ShiftRule.CORNER_TOP_LEFT -> {
                for (r in 0 until rows) rowL(r)
                for (c in 0 until cols) colU(c)
            }
            ShiftRule.CORNER_BOTTOM_RIGHT -> {
                for (r in 0 until rows) rowR(r)
                for (c in 0 until cols) colD(c)
            }
            ShiftRule.GATHER_CENTER -> {
                val mrt = rows / 2 - 1; val mrb = rows / 2
                val mcl = cols / 2 - 1; val mcr = cols / 2
                var changed = true; var guard = 0
                while (changed && guard < 32) {
                    changed = false; guard++
                    for (r in 0 until rows) for (c in 0 until cols) {
                        if (g[r][c] < 0) {
                            if (r in 1..mrt && g[r - 1][c] >= 0) { g[r][c] = g[r - 1][c]; g[r - 1][c] = -1; changed = true }
                            else if (r in mrb until rows - 1 && g[r + 1][c] >= 0) { g[r][c] = g[r + 1][c]; g[r + 1][c] = -1; changed = true }
                        }
                        if (g[r][c] < 0) {
                            if (c in 1..mcl && g[r][c - 1] >= 0) { g[r][c] = g[r][c - 1]; g[r][c - 1] = -1; changed = true }
                            else if (c in mcr until cols - 1 && g[r][c + 1] >= 0) { g[r][c] = g[r][c + 1]; g[r][c + 1] = -1; changed = true }
                        }
                    }
                }
            }
        }
        val out = ArrayList<Int>(rows * cols)
        for (r in 0 until rows) for (c in 0 until cols) out.add(g[r][c])
        return board.copy(cells = out)
    }

    fun shuffle(board: BoardState, random: Random = Random.Default): BoardState {
        val active = board.cells.indices.filter { board.cells[it] >= 0 }
        if (active.size <= 2) return board
        repeat(16) {
            val pets = active.map { board.cells[it] }.shuffled(random)
            val next = board.cells.toMutableList()
            active.forEachIndexed { i, idx -> next[idx] = pets[i] }
            val cand = board.copy(cells = next)
            if (findHint(cand) != null) return cand
        }
        val pets = active.map { board.cells[it] }.shuffled(random)
        val next = board.cells.toMutableList()
        active.forEachIndexed { i, idx -> next[idx] = pets[i] }
        return board.copy(cells = next)
    }

    fun isCleared(board: BoardState): Boolean = board.cells.all { it < 0 }
    fun remainingPairs(board: BoardState): Int = board.cells.count { it >= 0 } / 2

    fun serialize(s: SavedState): String =
        "v1|${s.level}|${s.score}|${s.timeLeftTenths}|${s.lives}|${s.board.rows}|${s.board.cols}|${s.board.cells.joinToString(",")}"

    fun parse(payload: String): SavedState? = runCatching {
        val p = payload.split("|")
        if (p.size < 8 || p[0] != "v1") return null
        val lvl = p[1].toInt().coerceIn(1, TOTAL_LEVELS)
        val maxT = stageFor(lvl).timeLimitTenths
        val sc = p[2].toInt().coerceAtLeast(0)
        val t = p[3].toInt().coerceIn(1, maxT)
        val lv = p[4].toInt().coerceAtLeast(0)
        val r = p[5].toInt(); val c = p[6].toInt()
        val cells = p[7].split(",").map { it.toInt() }
        if (cells.size != r * c) return null
        val b = BoardState(r, c, cells)
        if (isCleared(b)) null else SavedState(lvl, sc, t, lv, b)
    }.getOrNull()
}

private fun resolvePluginAssetRoot(context: Context): File? {
    val importedRoot = File(context.filesDir, "imported_games")
    val direct = File(importedRoot, "custom_pet_link_25_native")
    if (File(direct, "pets/pet_01.png").exists()) return direct
    return importedRoot.listFiles()?.firstOrNull { dir ->
        dir.isDirectory && File(dir, "pets/pet_01.png").exists() && File(dir, "sounds/click.wav").exists()
    }
}

private class PluginPetAudio(rootDir: File?) {
    private val pool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val clickId: Int = loadFile(rootDir, "sounds/click.wav")
    private val matchId: Int = loadFile(rootDir, "sounds/match.mp3")
    private val clearId: Int = loadFile(rootDir, "sounds/clear.mp3")

    private fun loadFile(rootDir: File?, rel: String): Int {
        val f = rootDir?.let { File(it, rel) } ?: return 0
        return if (f.exists()) runCatching { pool.load(f.absolutePath, 1) }.getOrDefault(0) else 0
    }

    fun playClick(fallback: () -> Unit) {
        if (clickId != 0) pool.play(clickId, 0.95f, 0.95f, 1, 0, 1.0f) else fallback()
    }

    fun playMatch(fallback: () -> Unit) {
        if (matchId != 0) pool.play(matchId, 1.0f, 1.0f, 1, 0, 1.0f) else fallback()
    }

    fun playClear(fallback: () -> Unit) {
        if (clearId != 0) pool.play(clearId, 1.0f, 1.0f, 2, 0, 1.0f) else fallback()
    }

    fun release() {
        runCatching { pool.release() }
    }
}

private fun loadPluginSprites(rootDir: File?): List<ImageBitmap?> {
    if (rootDir == null) return List(PluginPetEngine.TOTAL_SPRITES) { null }
    return List(PluginPetEngine.TOTAL_SPRITES) { i ->
        val f = File(rootDir, "pets/pet_%02d.png".format(i + 1))
        if (f.exists()) runCatching { BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() }.getOrNull() else null
    }
}

@Composable
private fun PetLink25PluginView(host: PluginHostBridge) {
    val context = LocalContext.current.applicationContext
    val assetRoot = remember { resolvePluginAssetRoot(context) }
    val sprites = remember(assetRoot) { loadPluginSprites(assetRoot) }
    val petAudio = remember(assetRoot) { PluginPetAudio(assetRoot) }

    val prefs = remember { context.getSharedPreferences("petlink25_plugin_progress", Context.MODE_PRIVATE) }
    var clearedLevels by remember {
        mutableStateOf(
            prefs.getStringSet("cleared", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
        )
    }
    var latestStage by remember { mutableIntStateOf(host.latestStage.coerceIn(1, PluginPetEngine.TOTAL_LEVELS)) }
    var stage by remember { mutableIntStateOf(latestStage) }
    var score by remember { mutableIntStateOf(0) }
    var timeLeftTenths by remember { mutableIntStateOf(PluginPetEngine.stageFor(latestStage).timeLimitTenths) }
    var lives by remember { mutableIntStateOf(PluginPetEngine.INITIAL_LIVES) }
    var board by remember { mutableStateOf(PluginPetEngine.createBoard(latestStage)) }

    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    var hintPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var activeBeam by remember { mutableStateOf<List<Pair<Int, Int>>?>(null) }
    var isPaused by remember { mutableStateOf(false) }
    var showWin by remember { mutableStateOf(false) }
    var showAllClear by remember { mutableStateOf(false) }
    var showGameOver by remember { mutableStateOf(false) }
    var showLevelPicker by remember { mutableStateOf(false) }
    var gameOverReason by remember { mutableStateOf("") }
    var lastBonus by remember { mutableIntStateOf(0) }
    var toastMsg by remember { mutableStateOf<String?>(null) }
    var forceClassic14x10 by remember { mutableStateOf(false) }

    val stageInfo = remember(stage) { PluginPetEngine.stageFor(stage) }

    val btnHeight = when (host.controlSize) {
        PluginControlSize.SMALL -> 38.dp
        PluginControlSize.MEDIUM -> 44.dp
        PluginControlSize.LARGE -> 50.dp
        PluginControlSize.EXTRA_LARGE -> 58.dp
    }
    val btnFontSp = when (host.controlSize) {
        PluginControlSize.SMALL -> 12.sp
        PluginControlSize.MEDIUM -> 13.sp
        PluginControlSize.LARGE -> 14.sp
        PluginControlSize.EXTRA_LARGE -> 16.sp
    }

    fun persist(
        lvl: Int = stage,
        sc: Int = score,
        t: Int = timeLeftTenths,
        lv: Int = lives,
        b: BoardState = board
    ) {
        if (PluginPetEngine.isCleared(b) || showGameOver) return
        val left = PluginPetEngine.remainingPairs(b)
        val sec = (t + 9) / 10
        val summary = "第 $lvl/${PluginPetEngine.TOTAL_LEVELS} 关(${PluginPetEngine.stageFor(lvl).shift.badge}) · 剩 $left 对 · ${sec}s · ${sc}分"
        host.saveSnapshot(summary, PluginPetEngine.serialize(SavedState(lvl, sc, t, lv, b)))
    }

    fun startStage(lvl: Int, keepScore: Boolean = false, keepLives: Boolean = false) {
        val safe = lvl.coerceIn(1, PluginPetEngine.TOTAL_LEVELS)
        val info = PluginPetEngine.stageFor(safe)
        stage = safe
        if (!keepScore) score = 0
        if (!keepLives) lives = PluginPetEngine.INITIAL_LIVES
        timeLeftTenths = info.timeLimitTenths
        board = PluginPetEngine.createBoard(safe)
        selectedIdx = null
        hintPair = null
        activeBeam = null
        isPaused = false
        showWin = false
        showAllClear = false
        showGameOver = false
        persist(safe, score, timeLeftTenths, lives, board)
    }

    LaunchedEffect(Unit) {
        host.registerRestartHandler {
            host.clearSnapshot()
            startStage(stage)
        }
        host.registerResumeHandler(
            onResume = { payload ->
                PluginPetEngine.parse(payload)?.let { s ->
                    stage = s.level
                    score = s.score
                    timeLeftTenths = s.timeLeftTenths
                    lives = s.lives
                    board = s.board
                    selectedIdx = null
                    hintPair = null
                    isPaused = false
                    showWin = false
                    showGameOver = false
                }
            },
            onNewGame = {
                host.clearSnapshot()
                startStage(latestStage)
            }
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            persist()
            petAudio.release()
        }
    }

    LaunchedEffect(activeBeam) {
        if (activeBeam != null) {
            delay(230)
            activeBeam = null
        }
    }

    LaunchedEffect(toastMsg) {
        if (toastMsg != null) {
            delay(1300)
            toastMsg = null
        }
    }

    LaunchedEffect(stage, isPaused, showWin, showAllClear, showGameOver, showLevelPicker) {
        val running = !isPaused && !showWin && !showAllClear && !showGameOver && !showLevelPicker
        if (running) {
            while (timeLeftTenths > 0) {
                delay(100)
                timeLeftTenths = (timeLeftTenths - 1).coerceAtLeast(0)
            }
            if (!PluginPetEngine.isCleared(board)) {
                host.clearSnapshot()
                host.playSound(PluginSound.LOSE)
                gameOverReason = "第 $stage 关时间耗尽！每消除一对宠物可恢复 +3 秒时间。"
                showGameOver = true
            }
        }
    }

    fun onTileClick(idx: Int) {
        if (isPaused || showWin || showAllClear || showGameOver || showLevelPicker) return
        if (idx !in board.cells.indices || board.cells[idx] < 0) return
        val prev = selectedIdx
        if (prev == null) {
            selectedIdx = idx
            petAudio.playClick { host.playSound(PluginSound.SELECT) }
            return
        }
        if (prev == idx) {
            selectedIdx = null
            petAudio.playClick { host.playSound(PluginSound.SELECT) }
            return
        }
        val path = PluginPetEngine.findPath(board, prev, idx)
        if (path == null) {
            petAudio.playClick { host.playSound(PluginSound.SELECT) }
            selectedIdx = idx
            return
        }

        activeBeam = path
        hintPair = null
        selectedIdx = null
        val nextCells = board.cells.toMutableList()
        nextCells[prev] = -1
        nextCells[idx] = -1
        var nextBoard = PluginPetEngine.applyShift(board.copy(cells = nextCells), stageInfo.shift)
        score += PluginPetEngine.MATCH_SCORE
        timeLeftTenths = (timeLeftTenths + PluginPetEngine.MATCH_BONUS_TENTHS)
            .coerceAtMost(stageInfo.timeLimitTenths)
        host.saveBestScore(score)
        toastMsg = "+10 · +3s"

        if (PluginPetEngine.isCleared(nextBoard)) {
            board = nextBoard
            petAudio.playClear { host.playSound(PluginSound.WIN) }
            val bonus = PluginPetEngine.clearBonus(timeLeftTenths, stageInfo.timeLimitTenths)
            lastBonus = bonus
            score += bonus
            host.saveBestScore(score)
            host.incrementWins()
            host.clearSnapshot()
            val updatedCleared = clearedLevels + stage
            clearedLevels = updatedCleared
            prefs.edit().putStringSet("cleared", updatedCleared.map { it.toString() }.toSet()).apply()
            if (stage >= PluginPetEngine.TOTAL_LEVELS) {
                latestStage = host.advanceStage(PluginPetEngine.TOTAL_LEVELS).coerceIn(1, PluginPetEngine.TOTAL_LEVELS)
                showAllClear = true
            } else {
                latestStage = host.advanceStage(stage + 1).coerceIn(1, PluginPetEngine.TOTAL_LEVELS)
                showWin = true
            }
            return
        }

        petAudio.playMatch { host.playSound(PluginSound.MERGE) }

        if (PluginPetEngine.findHint(nextBoard) == null) {
            if (lives > 0) {
                lives--
                nextBoard = PluginPetEngine.shuffle(nextBoard)
                toastMsg = "🔀 无路可走·自动重排 (-1)"
            } else {
                board = nextBoard
                host.clearSnapshot()
                host.playSound(PluginSound.LOSE)
                gameOverReason = "棋盘已无可用配对，且重排生命次数已归零！"
                showGameOver = true
                return
            }
        }
        board = nextBoard
        persist(stage, score, timeLeftTenths, lives, nextBoard)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060B12))
            .padding(horizontal = 4.dp, vertical = 2.dp)
    ) {
        val isPortraitPhone = maxHeight > maxWidth * 1.15f && maxWidth < 600.dp
        val isWideTwoPane = maxWidth > maxHeight * 1.12f
        val transposed = isPortraitPhone && !forceClassic14x10
        val dispCols = if (transposed) board.rows else board.cols
        val dispRows = if (transposed) board.cols else board.rows

        val boardArea: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val frac = (timeLeftTenths.toFloat() / stageInfo.timeLimitTenths.coerceAtLeast(10)).coerceIn(0f, 1f)
                val secLeft = (timeLeftTenths + 9) / 10
                val barColor = when {
                    frac > 0.45f -> Color(0xFF4ADE80)
                    frac > 0.20f -> Color(0xFFFACC15)
                    else -> Color(0xFFEF4444)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xDD111827))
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
                            text = "第$stage/${PluginPetEngine.TOTAL_LEVELS}关 · ${stageInfo.shift.label}",
                            color = Color(0xFFBEF264),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "剩${PluginPetEngine.remainingPairs(board)}对 · ❤️$lives · ${score}分",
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
                                .fillMaxWidth(frac)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Brush.horizontalGradient(listOf(barColor.copy(alpha = 0.8f), barColor)))
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val aspect = (dispCols + 0.6f) / (dispRows + 0.6f)
                    val boxW = if (maxWidth / maxHeight > aspect) maxHeight * aspect else maxWidth
                    val boxH = boxW / aspect
                    Box(
                        modifier = Modifier
                            .width(boxW)
                            .height(boxH)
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
                                Text("⏸", fontSize = 40.sp)
                                Spacer(Modifier.height(6.dp))
                                Text("游戏已暂停（已自动存档）", color = Color(0xFFFDE047), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Text("点击继续倒计时", color = Color(0xFF94A3B8), fontSize = 12.sp)
                            }
                        } else {
                            PluginBoardCanvas(
                                board = board,
                                dispRows = dispRows,
                                dispCols = dispCols,
                                transposed = transposed,
                                sprites = sprites,
                                selectedIdx = selectedIdx,
                                hintPair = hintPair,
                                activeBeam = activeBeam,
                                onTileClick = ::onTileClick
                            )
                            toastMsg?.let { msg ->
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 8.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(Color(0xCC0F172A))
                                        .border(1.dp, Color(0x88BEF264), RoundedCornerShape(99.dp))
                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                ) {
                                    Text(msg, color = Color(0xFFBEF264), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        val controlsArea: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PluginActionBtn("💡 提示($lives)", btnHeight, btnFontSp, Modifier.weight(1f)) {
                        if (!isPaused && lives > 0) {
                            PluginPetEngine.findHint(board)?.let { pair ->
                                lives--
                                hintPair = pair
                                petAudio.playClick { host.playSound(PluginSound.SELECT) }
                                toastMsg = "💡 已标出可消对 (-1)"
                                persist()
                            }
                        } else {
                            host.playSound(PluginSound.INVALID)
                            toastMsg = "生命/提示次数不足"
                        }
                    }
                    PluginActionBtn("🔀 重排", btnHeight, btnFontSp, Modifier.weight(1f)) {
                        if (!isPaused && lives > 0) {
                            lives--
                            board = PluginPetEngine.shuffle(board)
                            selectedIdx = null
                            hintPair = null
                            petAudio.playClick { host.playSound(PluginSound.SELECT) }
                            toastMsg = "🔀 已重排宠物 (-1)"
                            persist()
                        } else {
                            host.playSound(PluginSound.INVALID)
                            toastMsg = "重排次数已用尽"
                        }
                    }
                    PluginActionBtn(if (isPaused) "▶ 继续" else "⏸ 暂停", btnHeight, btnFontSp, Modifier.weight(1f)) {
                        isPaused = !isPaused
                        persist()
                        petAudio.playClick { host.playSound(PluginSound.SELECT) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PluginActionBtn("☰ 选关（第$stage/${PluginPetEngine.TOTAL_LEVELS}关）", btnHeight, btnFontSp, Modifier.weight(1f)) {
                        showLevelPicker = true
                    }
                    if (isPortraitPhone) {
                        PluginActionBtn(if (forceClassic14x10) "竖排大格" else "原版14×10", btnHeight, btnFontSp) {
                            forceClassic14x10 = !forceClassic14x10
                            petAudio.playClick { host.playSound(PluginSound.SELECT) }
                        }
                    }
                }
            }
        }

        if (isWideTwoPane) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                boardArea(Modifier.weight(1.85f).fillMaxHeight())
                controlsArea(Modifier.weight(1f))
            }
        } else {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                boardArea(Modifier.weight(1f).fillMaxWidth())
                controlsArea(Modifier.fillMaxWidth())
            }
        }

        // Scrollable 50-Level Picker Overlay (10 rows × 5 columns)
        if (showLevelPicker) {
            PluginModalOverlay(onDismiss = { showLevelPicker = false }) {
                Text("🐾 宠物连连看 2.5 · 精选 50 关", color = Color(0xFFBEF264), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Text(
                    "最新进度：第 $latestStage/50 关 · 已通关 ${clearedLevels.size}/50（任意选关不丢进度）",
                    color = Color(0xFF94A3B8),
                    fontSize = 11.5.sp,
                    textAlign = TextAlign.Center
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (row in 0 until 10) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (col in 0 until 5) {
                                val lvl = row * 5 + col + 1
                                val info = PluginPetEngine.stageFor(lvl)
                                val isCurrent = lvl == stage
                                val isCleared = lvl in clearedLevels
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            when {
                                                isCurrent -> Color(0xFF166534)
                                                isCleared -> Color(0xFF1E3A2F)
                                                else -> Color(0xFF1E293B)
                                            }
                                        )
                                        .border(
                                            width = if (isCurrent) 2.dp else 1.dp,
                                            color = when {
                                                isCurrent -> Color(0xFF4ADE80)
                                                isCleared -> Color(0x884ADE80)
                                                else -> Color(0xFF334155)
                                            },
                                            shape = RoundedCornerShape(8.dp)
                                        )
                                        .clickable {
                                            showLevelPicker = false
                                            startStage(lvl)
                                        }
                                        .padding(vertical = 6.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (isCleared) "${lvl}✓" else "$lvl",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                    Text(
                                        text = info.badge,
                                        color = Color(0xFF86EFAC),
                                        fontSize = 9.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
                OutlinedButton(
                    onClick = { showLevelPicker = false },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("关闭", color = Color(0xFFE2E8F0))
                }
            }
        }

        if (showWin) {
            val next = (stage + 1).coerceAtMost(PluginPetEngine.TOTAL_LEVELS)
            val nextInfo = PluginPetEngine.stageFor(next)
            val reward = PluginPetEngine.lifeReward(next)
            PluginModalOverlay(onDismiss = {}) {
                Text("🎉", fontSize = 38.sp)
                Text("第 $stage 关完美过关！", color = Color(0xFFBEF264), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                Text(
                    text = "速度时间奖：+$lastBonus 分\n当前总分：$score 分 · 奖励生命 +$reward\n下一关（第 $next 关）：${nextInfo.distinctPets}种宠物 · ${nextInfo.shift.label} · ${nextInfo.timeLimitTenths / 10}秒",
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = {
                        lives += reward
                        startStage(next, keepScore = true, keepLives = true)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("进入第 $next 关 →", color = Color(0xFF052E16), fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (showAllClear) {
            PluginModalOverlay(onDismiss = {}) {
                Text("🏆", fontSize = 42.sp)
                Text("全部 50 关大满贯通关！", color = Color(0xFFFDE047), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                Text(
                    text = "传奇诞生！你已征服《宠物连连看 2.5》全部 50 关！\n本关速度奖：+$lastBonus 分\n最终总分：$score 分",
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = { startStage(1) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("从第 1 关再战一轮", color = Color(0xFF052E16), fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = { showAllClear = false; showLevelPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("自由选关", color = Color(0xFFE2E8F0))
                }
            }
        }

        if (showGameOver) {
            PluginModalOverlay(onDismiss = {}) {
                Text("⏱️", fontSize = 38.sp)
                Text("挑战失败", color = Color(0xFFF87171), fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
                Text(
                    text = "$gameOverReason\n本次得分：$score 分",
                    color = Color(0xFFE2E8F0),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Button(
                    onClick = { startStage(stage) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("重新挑战第 $stage 关", color = Color(0xFF052E16), fontWeight = FontWeight.ExtraBold)
                }
                OutlinedButton(
                    onClick = { showGameOver = false; showLevelPicker = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("选择其他关卡", color = Color(0xFFE2E8F0))
                }
            }
        }
    }
}

@Composable
private fun PluginBoardCanvas(
    board: BoardState,
    dispRows: Int,
    dispCols: Int,
    transposed: Boolean,
    sprites: List<ImageBitmap?>,
    selectedIdx: Int?,
    hintPair: Pair<Int, Int>?,
    activeBeam: List<Pair<Int, Int>>?,
    onTileClick: (Int) -> Unit
) {
    fun logicalIdx(dr: Int, dc: Int): Int = if (transposed) {
        (board.rows - 1 - dc) * board.cols + dr
    } else {
        dr * board.cols + dc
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
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    for (dc in 0 until dispCols) {
                        val idx = logicalIdx(dr, dc)
                        val petId = board.cells[idx]
                        if (petId < 0) {
                            Spacer(modifier = Modifier.weight(1f).fillMaxHeight())
                        } else {
                            val isSel = selectedIdx == idx
                            val isHint = hintPair?.let { it.first == idx || it.second == idx } == true
                            val bmp = sprites.getOrNull(petId)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .graphicsLayer {
                                        val s = if (isSel) 1.06f else 1f
                                        scaleX = s; scaleY = s
                                    }
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFFF8FAFC))
                                    .border(
                                        width = if (isSel || isHint) 2.2.dp else 1.dp,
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
                                    Box(Modifier.fillMaxSize().background(Color(0x28FF2E63)))
                                } else if (isHint) {
                                    Box(Modifier.fillMaxSize().background(Color(0x38FDE047)))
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
                val cw = size.width / dispCols
                val ch = size.height / dispRows
                fun toOff(prPc: Pair<Int, Int>): Offset {
                    val lr = prPc.first - 1f
                    val lc = prPc.second - 1f
                    val (dr, dc) = if (transposed) lc to (board.rows - 1f - lr) else lr to lc
                    return Offset(
                        ((dc + 0.5f) * cw).coerceIn(-4f, size.width + 4f),
                        ((dr + 0.5f) * ch).coerceIn(-4f, size.height + 4f)
                    )
                }
                val path = Path().apply {
                    val p0 = toOff(beam.first())
                    moveTo(p0.x, p0.y)
                    for (k in 1 until beam.size) {
                        val pk = toOff(beam[k])
                        lineTo(pk.x, pk.y)
                    }
                }
                drawPath(path, Color(0xAA22D3EE), style = Stroke(12f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, Color(0xFFFEF08A), style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

@Composable
private fun PluginActionBtn(
    text: String,
    height: androidx.compose.ui.unit.Dp,
    fontSp: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF14532D))
            .border(1.dp, Color(0x884ADE80), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color(0xFFF0FDF4),
            fontSize = fontSp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun PluginModalOverlay(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xBB000000))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(0xFF0F172A))
                .border(1.5.dp, Color(0x884ADE80), RoundedCornerShape(18.dp))
                .clickable(enabled = false) {}
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}
