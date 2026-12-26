package com.watersort.game.games.minesweeper

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.watersort.game.hub.GlassChipButton
import com.watersort.game.hub.JuiceBurstEvent
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResponsiveGameLayout
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.hub.SharedGameResultDialog
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.delay
import kotlin.random.Random

enum class MineDifficulty(val label: String, val rows: Int, val cols: Int, val mines: Int) {
    EASY("初级 9×9", 9, 9, 10),
    MEDIUM("中级 11×9", 11, 9, 18),
    HARD("高手 13×10", 13, 10, 28)
}

data class MineCell(
    val isMine: Boolean = false,
    val isRevealed: Boolean = false,
    val isFlagged: Boolean = false,
    val adjacentMines: Int = 0
)

data class MineBoardState(
    val rows: Int,
    val cols: Int,
    val totalMines: Int,
    val cells: List<MineCell>,
    val minesPlaced: Boolean,
    val isWon: Boolean = false,
    val isLost: Boolean = false
)

object MinesweeperEngine {
    fun createEmpty(rows: Int, cols: Int, mines: Int): MineBoardState {
        return MineBoardState(
            rows = rows,
            cols = cols,
            totalMines = mines,
            cells = List(rows * cols) { MineCell() },
            minesPlaced = false
        )
    }

    fun createTutorialBoard(): MineBoardState {
        val rows = 5
        val cols = 5
        val mines = setOf(rows * cols - 1)
        val cells = MutableList(rows * cols) { idx -> MineCell(isMine = idx in mines) }
        computeAdjacency(cells, rows, cols)
        return MineBoardState(rows, cols, mines.size, cells, minesPlaced = true)
    }

    private fun placeMinesSafe(
        state: MineBoardState,
        safeIndex: Int,
        random: Random = Random.Default
    ): MineBoardState {
        val sr = safeIndex / state.cols
        val sc = safeIndex % state.cols
        val forbidden = HashSet<Int>()
        for (dr in -1..1) {
            for (dc in -1..1) {
                val nr = sr + dr
                val nc = sc + dc
                if (nr in 0 until state.rows && nc in 0 until state.cols) {
                    forbidden.add(nr * state.cols + nc)
                }
            }
        }
        val candidates = (0 until state.rows * state.cols).filter { it !in forbidden }.shuffled(random)
        val mineSet = candidates.take(state.totalMines).toSet()
        val cells = state.cells.mapIndexed { idx, c -> c.copy(isMine = idx in mineSet) }.toMutableList()
        computeAdjacency(cells, state.rows, state.cols)
        return state.copy(cells = cells, minesPlaced = true)
    }

    private fun computeAdjacency(cells: MutableList<MineCell>, rows: Int, cols: Int) {
        for (r in 0 until rows) {
            for (c in 0 until cols) {
                val idx = r * cols + c
                if (cells[idx].isMine) continue
                var count = 0
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        if (dr == 0 && dc == 0) continue
                        val nr = r + dr
                        val nc = c + dc
                        if (nr in 0 until rows && nc in 0 until cols && cells[nr * cols + nc].isMine) count++
                    }
                }
                cells[idx] = cells[idx].copy(adjacentMines = count)
            }
        }
    }

    fun reveal(state: MineBoardState, index: Int, random: Random = Random.Default): MineBoardState {
        if (state.isWon || state.isLost) return state
        val prepared = if (!state.minesPlaced) placeMinesSafe(state, index, random) else state
        val cell = prepared.cells[index]
        if (cell.isFlagged) return prepared

        if (cell.isRevealed) {
            if (cell.adjacentMines <= 0) return prepared
            val r = index / prepared.cols
            val c = index % prepared.cols
            val neighbors = neighborsOf(r, c, prepared.rows, prepared.cols)
            val flagCount = neighbors.count { prepared.cells[it].isFlagged }
            if (flagCount != cell.adjacentMines) return prepared
            var cur = prepared
            for (n in neighbors) {
                if (!cur.cells[n].isRevealed && !cur.cells[n].isFlagged) {
                    cur = revealSingle(cur, n)
                    if (cur.isLost) return cur
                }
            }
            return checkWin(cur)
        }
        return checkWin(revealSingle(prepared, index))
    }

    private fun revealSingle(state: MineBoardState, index: Int): MineBoardState {
        val cells = state.cells.toMutableList()
        if (cells[index].isMine) {
            for (i in cells.indices) {
                if (cells[i].isMine) cells[i] = cells[i].copy(isRevealed = true)
            }
            return state.copy(cells = cells, isLost = true)
        }
        val queue = ArrayDeque<Int>()
        queue.add(index)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (cells[cur].isRevealed || cells[cur].isFlagged) continue
            cells[cur] = cells[cur].copy(isRevealed = true)
            if (cells[cur].adjacentMines == 0) {
                val r = cur / state.cols
                val c = cur % state.cols
                for (n in neighborsOf(r, c, state.rows, state.cols)) {
                    if (!cells[n].isRevealed && !cells[n].isMine && !cells[n].isFlagged) queue.add(n)
                }
            }
        }
        return state.copy(cells = cells)
    }

    fun toggleFlag(state: MineBoardState, index: Int): MineBoardState {
        if (state.isWon || state.isLost) return state
        val cell = state.cells[index]
        if (cell.isRevealed) return state
        val next = state.cells.toMutableList()
        next[index] = cell.copy(isFlagged = !cell.isFlagged)
        return state.copy(cells = next)
    }

    private fun checkWin(state: MineBoardState): MineBoardState {
        if (state.isLost) return state
        val won = state.cells.all { it.isMine || it.isRevealed }
        return if (won) state.copy(isWon = true) else state
    }

    private fun neighborsOf(r: Int, c: Int, rows: Int, cols: Int): List<Int> {
        val res = ArrayList<Int>(8)
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until rows && nc in 0 until cols) res.add(nr * cols + nc)
            }
        }
        return res
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinesweeperGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_MINESWEEPER
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    var difficulty by remember {
        val savedOrd = storage.getInt("mine_diff", 0).coerceIn(0, MineDifficulty.entries.lastIndex)
        mutableStateOf(MineDifficulty.entries[savedOrd])
    }

    fun serializeMine(diff: MineDifficulty, b: MineBoardState, sec: Int): String {
        val encoded = b.cells.joinToString(",") { c ->
            "${if (c.isMine) 1 else 0}${if (c.isRevealed) 1 else 0}${if (c.isFlagged) 1 else 0}${c.adjacentMines}"
        }
        return "${diff.ordinal}|$sec|$encoded"
    }

    fun parseMine(payload: String): Triple<MineDifficulty, MineBoardState, Int>? {
        return try {
            val parts = payload.split("|")
            if (parts.size < 3) return null
            val diff = MineDifficulty.entries[parts[0].toInt().coerceIn(0, MineDifficulty.entries.lastIndex)]
            val sec = parts[1].toInt()
            val rawCells = parts[2].split(",")
            if (rawCells.size != diff.rows * diff.cols) return null
            val cells = rawCells.map { s ->
                MineCell(
                    isMine = s[0] == '1',
                    isRevealed = s[1] == '1',
                    isFlagged = s[2] == '1',
                    adjacentMines = s[3].digitToInt()
                )
            }
            val b = MineBoardState(diff.rows, diff.cols, diff.mines, cells, minesPlaced = true)
            if (b.cells.all { it.isMine || it.isRevealed }) null else Triple(diff, b, sec)
        } catch (_: Throwable) { null }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initTriple = remember {
        when {
            isTutorial -> Triple(difficulty, MinesweeperEngine.createTutorialBoard(), 0)
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                parseMine(savedSnap.payload) ?: Triple(difficulty, MinesweeperEngine.createEmpty(difficulty.rows, difficulty.cols, difficulty.mines), 0)
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                Triple(difficulty, MinesweeperEngine.createEmpty(difficulty.rows, difficulty.cols, difficulty.mines), 0)
            }
        }
    }

    var board by remember { mutableStateOf(initTriple.second) }
    var flagMode by remember { mutableStateOf(false) }
    var elapsedSec by remember { mutableIntStateOf(initTriple.third) }
    var showRules by remember { mutableStateOf(false) }
    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }

    LaunchedEffect(board.minesPlaced, board.isWon, board.isLost, isTutorial, pendingResume) {
        if (!isTutorial && pendingResume == null && board.minesPlaced && !board.isWon && !board.isLost) {
            while (true) {
                delay(1000)
                elapsedSec++
            }
        }
    }

    fun startNewReal(diff: MineDifficulty = difficulty) {
        difficulty = diff
        storage.putInt("mine_diff", diff.ordinal)
        storage.clearSnapshot(gameId)
        isTutorial = false
        board = MinesweeperEngine.createEmpty(diff.rows, diff.cols, diff.mines)
        flagMode = false
        elapsedSec = 0
    }

    fun startTutorial() {
        isTutorial = true
        board = MinesweeperEngine.createTutorialBoard()
        flagMode = false
        elapsedSec = 0
    }

    fun onCellTap(idx: Int, forceFlag: Boolean = false) {
        if (board.isWon || board.isLost || pendingResume != null) return
        val shouldFlag = forceFlag || flagMode
        if (isTutorial && idx == 24 && !shouldFlag) {
            audio.playInvalid()
            return
        }
        val next = if (shouldFlag) MinesweeperEngine.toggleFlag(board, idx) else MinesweeperEngine.reveal(board, idx)
        board = next
        when {
            next.isWon -> {
                audio.playVictory()
                if (isTutorial) {
                    storage.markTutorialDone(gameId)
                } else {
                    storage.clearSnapshot(gameId)
                    storage.incrementWins(gameId)
                    storage.saveBestTimeSec(gameId, elapsedSec.coerceAtLeast(1))
                }
            }
            next.isLost -> {
                storage.clearSnapshot(gameId)
                bursts = listOf(JuiceBurstEvent(++fxCounter, (idx % next.cols + 0.5f) / next.cols, (idx / next.cols + 0.5f) / next.rows, Color(0xFFEF4444), 20))
                audio.playGameOver()
            }
            else -> {
                val newlyOpened = next.cells.count { it.isRevealed } - board.cells.count { it.isRevealed }
                if (newlyOpened >= 5) {
                    bursts = listOf(JuiceBurstEvent(++fxCounter, (idx % next.cols + 0.5f) / next.cols, (idx / next.cols + 0.5f) / next.rows, Color(0xFF38BDF8), 12))
                }
                if (!isTutorial && next.minesPlaced) {
                    val left = next.totalMines - next.cells.count { it.isFlagged }
                    storage.saveSnapshot(gameId, "${difficulty.label} · 剩余雷 $left · 已用 ${elapsedSec}s", serializeMine(difficulty, next, elapsedSec))
                }
                audio.playSelect()
            }
        }
    }

    val tutTargetIdx = if (isTutorial && !board.isWon) {
        if (!board.cells[24].isFlagged) 24 else 0
    } else null
    val tutBanner = if (isTutorial && !board.isWon) {
        if (!board.cells[24].isFlagged) {
            "第 1/2 步：已知右下角有雷！点击【🚩 插旗】后轻点高亮格插上红旗！"
        } else {
            "第 2/2 步：漂亮！切换回【⛏️ 挖开】，点击左上角高亮格扫开安全区！"
        }
    } else null

    val remainingMines = board.totalMines - board.cells.count { it.isFlagged }

    MiniGameScaffold(
        game = MiniGameCatalog.minesweeperGame,
        palette = palette,
        subtitle = if (isTutorial) "排雷基础教学" else "剩余雷 $remainingMines · 用时 ${elapsedSec}s",
        isTutorialMode = isTutorial,
        tutorialBannerText = tutBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onBackToHub = onBackToHub,
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = { startTutorial() },
        onSkipTutorial = {
            storage.markTutorialDone(gameId)
            startNewReal()
        },
        onRestart = { if (isTutorial) startTutorial() else startNewReal() }
    ) { windowInfo ->
        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(
                    aspectRatio = board.cols.toFloat() / board.rows.toFloat(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    val numFontSize = if (windowInfo.isTablet) 18.sp else if (board.cols >= 10) 13.sp else 15.sp
                    Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (palette.isDark) Color(0xFF0F172A) else Color(0xFFD6CFC7))
                            .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(16.dp))
                            .padding(5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        for (r in 0 until board.rows) {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                for (c in 0 until board.cols) {
                                    val idx = r * board.cols + c
                                    val cell = board.cells[idx]
                                    val isTutHighlight = idx == tutTargetIdx
                                    val cellScale by animateFloatAsState(
                                        targetValue = if (cell.isRevealed) 0.96f else 1f,
                                        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                                        label = "mineCellScale"
                                    )
                                    val flagScale by animateFloatAsState(
                                        targetValue = if (cell.isFlagged) 1f else 0.1f,
                                        animationSpec = spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium),
                                        label = "flagPop"
                                    )
                                    val bg = when {
                                        cell.isRevealed && cell.isMine -> Color(0xFFEF4444)
                                        cell.isRevealed -> if (palette.isDark) Color(0xFF1E293B) else Color(0xFFF1EDE6)
                                        isTutHighlight -> Color(0xFFFFD166)
                                        else -> if (palette.isDark) Color(0xFF3B4E73) else Color(0xFFB5ABA0)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .graphicsLayer { scaleX = cellScale; scaleY = cellScale }
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(bg)
                                            .border(
                                                width = if (isTutHighlight) 2.dp else 0.5.dp,
                                                color = if (isTutHighlight) Color.White else palette.surfaceBorder.copy(alpha = 0.4f),
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .combinedClickable(
                                                onClick = { onCellTap(idx, forceFlag = false) },
                                                onLongClick = { onCellTap(idx, forceFlag = true) }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        when {
                                            cell.isRevealed && cell.isMine -> Text("💣", fontSize = numFontSize)
                                            cell.isRevealed && cell.adjacentMines > 0 -> {
                                                Text(
                                                    text = "${cell.adjacentMines}",
                                                    fontSize = numFontSize,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = mineNumberColor(cell.adjacentMines),
                                                    maxLines = 1
                                                )
                                            }
                                            !cell.isRevealed && cell.isFlagged -> Text(
                                                "🚩",
                                                fontSize = numFontSize,
                                                modifier = Modifier.graphicsLayer { scaleX = flagScale; scaleY = flagScale }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    BoardJuiceBurstOverlay(bursts = bursts)
                    }
                }
            },
            controlsContent = {
                if (!isTutorial) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MineDifficulty.entries.forEach { d ->
                            GlassChipButton(
                                text = d.label,
                                selected = d == difficulty,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                windowInfo = windowInfo,
                                onClick = { startNewReal(d) }
                            )
                        }
                    }
                }

                // Senior-friendly Large Dig / Flag Mode Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ErgonomicActionButton(
                        text = "⛏️ 挖开模式",
                        palette = palette,
                        windowInfo = windowInfo,
                        highlighted = !flagMode,
                        modifier = Modifier.weight(1f),
                        onClick = { flagMode = false }
                    )
                    ErgonomicActionButton(
                        text = "🚩 插旗排雷",
                        palette = palette,
                        windowInfo = windowInfo,
                        highlighted = flagMode,
                        modifier = Modifier.weight(1f),
                        onClick = { flagMode = true }
                    )
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "💣 经典扫雷",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseMine(snapPrompt.payload)?.let { (d, b, sec) ->
                    difficulty = d
                    board = b
                    elapsedSec = sec
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                startNewReal()
            }
        )
    }

    if (board.isWon) {
        SharedGameResultDialog(
            emoji = if (isTutorial) "🎓" else "🏆",
            title = if (isTutorial) "扫雷教程完成！" else "全部地雷清除！",
            message = if (isTutorial) "长按可快速插旗，点击已翻开数字还能一键快开安全格！"
            else "太强了！用时 ${elapsedSec} 秒攻克【${difficulty.label}】！",
            primaryLabel = if (isTutorial) "开始初级扫雷 →" else "再来一局",
            palette = palette,
            onPrimary = { startNewReal() }
        )
    } else if (board.isLost) {
        SharedGameResultDialog(
            emoji = "💥",
            title = "踩到地雷啦！",
            message = "别灰心，根据周围数字仔细推理，下一局一定通关！",
            primaryLabel = "重新挑战",
            palette = palette,
            onPrimary = { if (isTutorial) startTutorial() else startNewReal() }
        )
    }
}

private fun mineNumberColor(n: Int): Color = when (n) {
    1 -> Color(0xFF38BDF8)
    2 -> Color(0xFF4ADE80)
    3 -> Color(0xFFF87171)
    4 -> Color(0xFFA78BFA)
    5 -> Color(0xFFFBBF24)
    6 -> Color(0xFF2DD4BF)
    else -> Color(0xFFF472B6)
}
