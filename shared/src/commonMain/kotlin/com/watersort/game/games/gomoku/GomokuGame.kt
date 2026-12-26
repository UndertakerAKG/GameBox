package com.watersort.game.games.gomoku

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.hub.ErgonomicActionButton
import com.watersort.game.hub.FitAspectBox
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResponsiveGameLayout
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.hub.SharedGameResultDialog
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

object GomokuEngine {
    const val SIZE = 15
    const val EMPTY = 0
    const val BLACK = 1
    const val WHITE = 2

    private val DIRS = arrayOf(1 to 0, 0 to 1, 1 to 1, 1 to -1)

    fun emptyBoard(): List<Int> = List(SIZE * SIZE) { EMPTY }

    fun createTutorialBoard(): List<Int> {
        val b = MutableList(SIZE * SIZE) { EMPTY }
        for (c in 5..8) b[7 * SIZE + c] = BLACK
        b[6 * SIZE + 6] = WHITE
        b[6 * SIZE + 7] = WHITE
        b[8 * SIZE + 7] = WHITE
        return b
    }

    fun findWinningLine(board: List<Int>, lastIdx: Int): List<Int> {
        val player = board.getOrNull(lastIdx) ?: return emptyList()
        if (player == EMPTY) return emptyList()
        val r0 = lastIdx / SIZE
        val c0 = lastIdx % SIZE

        for ((dr, dc) in DIRS) {
            val line = ArrayList<Int>()
            line.add(lastIdx)
            var r = r0 + dr
            var c = c0 + dc
            while (r in 0 until SIZE && c in 0 until SIZE && board[r * SIZE + c] == player) {
                line.add(r * SIZE + c)
                r += dr
                c += dc
            }
            r = r0 - dr
            c = c0 - dc
            while (r in 0 until SIZE && c in 0 until SIZE && board[r * SIZE + c] == player) {
                line.add(0, r * SIZE + c)
                r -= dr
                c -= dc
            }
            if (line.size >= 5) return line
        }
        return emptyList()
    }

    fun chooseAiMove(board: List<Int>, aiPlayer: Int = WHITE): Int {
        val human = if (aiPlayer == WHITE) BLACK else WHITE
        val occupied = board.indices.filter { board[it] != EMPTY }
        if (occupied.isEmpty()) return 7 * SIZE + 7

        val candidates = HashSet<Int>()
        for (idx in occupied) {
            val r = idx / SIZE
            val c = idx % SIZE
            for (dr in -2..2) {
                for (dc in -2..2) {
                    val nr = r + dr
                    val nc = c + dc
                    if (nr in 0 until SIZE && nc in 0 until SIZE) {
                        val nIdx = nr * SIZE + nc
                        if (board[nIdx] == EMPTY) candidates.add(nIdx)
                    }
                }
            }
        }

        var bestIdx = candidates.firstOrNull() ?: (7 * SIZE + 7)
        var bestScore = Long.MIN_VALUE

        for (idx in candidates) {
            val r = idx / SIZE
            val c = idx % SIZE
            val attack = evaluatePoint(board, r, c, aiPlayer)
            val defend = evaluatePoint(board, r, c, human)
            val centerBonus = (14 - abs(r - 7) - abs(c - 7)) * 4L
            val total = attack * 11L / 10L + defend + centerBonus
            if (total > bestScore) {
                bestScore = total
                bestIdx = idx
            }
        }
        return bestIdx
    }

    private fun evaluatePoint(board: List<Int>, r0: Int, c0: Int, player: Int): Long {
        var score = 0L
        for ((dr, dc) in DIRS) {
            var count = 1
            var openEnds = 0
            var r = r0 + dr
            var c = c0 + dc
            while (r in 0 until SIZE && c in 0 until SIZE && board[r * SIZE + c] == player) {
                count++; r += dr; c += dc
            }
            if (r in 0 until SIZE && c in 0 until SIZE && board[r * SIZE + c] == EMPTY) openEnds++
            r = r0 - dr; c = c0 - dc
            while (r in 0 until SIZE && c in 0 until SIZE && board[r * SIZE + c] == player) {
                count++; r -= dr; c -= dc
            }
            if (r in 0 until SIZE && c in 0 until SIZE && board[r * SIZE + c] == EMPTY) openEnds++

            score += when {
                count >= 5 -> 1_000_000L
                count == 4 && openEnds == 2 -> 120_000L
                count == 4 && openEnds == 1 -> 14_000L
                count == 3 && openEnds == 2 -> 12_000L
                count == 3 && openEnds == 1 -> 1_200L
                count == 2 && openEnds == 2 -> 900L
                count == 2 && openEnds == 1 -> 120L
                else -> 15L
            }
        }
        return score
    }
}

@Composable
fun GomokuGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_GOMOKU
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }

    data class GomokuSnap(val vsAi: Boolean, val turn: Int, val board: List<Int>, val history: List<Int>)

    fun serializeGomoku(ai: Boolean, turn: Int, b: List<Int>, hist: List<Int>): String {
        return "${if (ai) 1 else 0}|$turn|${b.joinToString("")}|${hist.joinToString(",")}"
    }

    fun parseGomoku(payload: String): GomokuSnap? {
        return try {
            val parts = payload.split("|")
            if (parts.size < 4 || parts[2].length != GomokuEngine.SIZE * GomokuEngine.SIZE) return null
            val ai = parts[0] == "1"
            val turn = parts[1].toInt()
            val b = parts[2].map { it.digitToIntOrNull() ?: 0 }
            val hist = if (parts[3].isBlank()) emptyList() else parts[3].split(",").map { it.toInt() }
            if (hist.isEmpty()) null else GomokuSnap(ai, turn, b, hist)
        } catch (_: Throwable) { null }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initSnap = remember {
        when {
            isTutorial -> GomokuSnap(true, GomokuEngine.BLACK, GomokuEngine.createTutorialBoard(), emptyList())
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                parseGomoku(savedSnap.payload) ?: GomokuSnap(storage.getBoolean("gomoku_vs_ai", true), GomokuEngine.BLACK, GomokuEngine.emptyBoard(), emptyList())
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                GomokuSnap(storage.getBoolean("gomoku_vs_ai", true), GomokuEngine.BLACK, GomokuEngine.emptyBoard(), emptyList())
            }
        }
    }

    var vsAi by remember { mutableStateOf(initSnap.vsAi) }
    var board by remember { mutableStateOf(initSnap.board) }
    var currentTurn by remember { mutableIntStateOf(initSnap.turn) }
    var moveHistory by remember { mutableStateOf(initSnap.history) }
    var winLine by remember { mutableStateOf<List<Int>>(emptyList()) }
    var winner by remember { mutableIntStateOf(0) }
    var aiThinking by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var wins by remember { mutableIntStateOf(storage.getWins(gameId)) }

    // Smooth stone drop-in & expanding ripple animation on every move!
    val lastMoveAnim = remember { Animatable(1f) }
    LaunchedEffect(moveHistory.size) {
        if (moveHistory.isNotEmpty()) {
            lastMoveAnim.snapTo(0f)
            lastMoveAnim.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
        }
    }
    val winGlow = rememberInfiniteTransition(label = "gomokuWin")
    val winGlowAlpha by winGlow.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "gomokuWinAlpha"
    )

    fun reset(tutorial: Boolean, aiMode: Boolean = vsAi) {
        isTutorial = tutorial
        vsAi = aiMode
        storage.putBoolean("gomoku_vs_ai", aiMode)
        if (!tutorial) storage.clearSnapshot(gameId)
        board = if (tutorial) GomokuEngine.createTutorialBoard() else GomokuEngine.emptyBoard()
        currentTurn = GomokuEngine.BLACK
        moveHistory = emptyList()
        winLine = emptyList()
        winner = 0
        aiThinking = false
    }

    fun placeStone(idx: Int) {
        if (winner != 0 || aiThinking || pendingResume != null || board[idx] != GomokuEngine.EMPTY) return
        val next = board.toMutableList()
        next[idx] = currentTurn
        val nextHist = moveHistory + idx
        board = next
        moveHistory = nextHist
        audio.playSelect()

        val line = GomokuEngine.findWinningLine(next, idx)
        if (line.isNotEmpty()) {
            winLine = line
            winner = currentTurn
            if (isTutorial) {
                storage.markTutorialDone(gameId)
                audio.playVictory()
            } else {
                storage.clearSnapshot(gameId)
                if (currentTurn == GomokuEngine.BLACK || !vsAi) {
                    wins = storage.incrementWins(gameId)
                    audio.playVictory()
                } else audio.playGameOver()
            }
            return
        }
        if (next.none { it == GomokuEngine.EMPTY }) {
            storage.clearSnapshot(gameId)
            winner = 3
            return
        }
        val nextTurn = if (currentTurn == GomokuEngine.BLACK) GomokuEngine.WHITE else GomokuEngine.BLACK
        currentTurn = nextTurn
        if (!isTutorial) {
            val modeText = if (vsAi) "人机对战" else "双人对弈"
            storage.saveSnapshot(gameId, "$modeText · 已落 ${nextHist.size} 子", serializeGomoku(vsAi, nextTurn, next, nextHist))
        }
    }

    LaunchedEffect(currentTurn, vsAi, isTutorial, winner, pendingResume) {
        if (!isTutorial && vsAi && currentTurn == GomokuEngine.WHITE && winner == 0 && pendingResume == null) {
            aiThinking = true
            delay(260)
            val snap = board
            val moveIdx = withContext(Dispatchers.Default) {
                GomokuEngine.chooseAiMove(snap, GomokuEngine.WHITE)
            }
            aiThinking = false
            placeStone(moveIdx)
        }
    }

    val tutHighlightIdx = if (isTutorial && winner == 0) 7 * GomokuEngine.SIZE + 9 else -1
    val tutBanner = if (isTutorial && winner == 0) {
        "已有 4 颗黑子连成一线！点击金色闪烁交叉点，完成【五子连珠】获胜！"
    } else null

    val statusText = when {
        isTutorial -> "五子连珠教学"
        winner == GomokuEngine.BLACK -> "黑方获胜！"
        winner == GomokuEngine.WHITE -> if (vsAi) "AI 白方获胜" else "白方获胜！"
        aiThinking -> "AI 思考中..."
        else -> (if (currentTurn == GomokuEngine.BLACK) "轮到 ⚫ 黑方" else "轮到 ⚪ 白方") + " · 胜场 $wins"
    }

    MiniGameScaffold(
        game = MiniGameCatalog.gomokuGame,
        palette = palette,
        subtitle = statusText,
        isTutorialMode = isTutorial,
        tutorialBannerText = tutBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onBackToHub = onBackToHub,
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = { reset(true) },
        onSkipTutorial = {
            storage.markTutorialDone(gameId)
            reset(false)
        },
        onRestart = { reset(isTutorial) }
    ) { windowInfo ->
        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(aspectRatio = 1f, modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Brush.verticalGradient(listOf(Color(0xFFE6BE8A), Color(0xFFD19A56))))
                            .border(2.5.dp, Color(0xFF784421), RoundedCornerShape(16.dp))
                            .pointerInput(board, winner, aiThinking, isTutorial, pendingResume) {
                                detectTapGestures { offset ->
                                    if (winner != 0 || aiThinking || pendingResume != null) return@detectTapGestures
                                    val pad = size.width * 0.045f
                                    val step = (size.width - pad * 2f) / (GomokuEngine.SIZE - 1)
                                    val c = ((offset.x - pad) / step).roundToInt().coerceIn(0, GomokuEngine.SIZE - 1)
                                    val r = ((offset.y - pad) / step).roundToInt().coerceIn(0, GomokuEngine.SIZE - 1)
                                    placeStone(r * GomokuEngine.SIZE + c)
                                }
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val pad = size.width * 0.045f
                            val step = (size.width - pad * 2f) / (GomokuEngine.SIZE - 1)

                            for (i in 0 until GomokuEngine.SIZE) {
                                val pos = pad + i * step
                                drawLine(Color(0xFF5C3415), Offset(pad, pos), Offset(size.width - pad, pos), 1.6f)
                                drawLine(Color(0xFF5C3415), Offset(pos, pad), Offset(pos, size.height - pad), 1.6f)
                            }
                            for ((sr, sc) in listOf(3 to 3, 3 to 11, 7 to 7, 11 to 3, 11 to 11)) {
                                drawCircle(Color(0xFF4A250C), step * 0.14f, Offset(pad + sc * step, pad + sr * step))
                            }
                            if (tutHighlightIdx >= 0) {
                                val tr = tutHighlightIdx / GomokuEngine.SIZE
                                val tc = tutHighlightIdx % GomokuEngine.SIZE
                                val center = Offset(pad + tc * step, pad + tr * step)
                                drawCircle(Color(0x66FDE047), step * 0.54f, center)
                                drawCircle(Color(0xFFF59E0B), step * 0.54f, center, style = Stroke(4f))
                            }

                            val lastMove = moveHistory.lastOrNull()
                            for (idx in board.indices) {
                                val v = board[idx]
                                if (v == GomokuEngine.EMPTY) continue
                                val cx = pad + (idx % GomokuEngine.SIZE) * step
                                val cy = pad + (idx / GomokuEngine.SIZE) * step
                                val isLast = idx == lastMove
                                val dropScale = if (isLast) (1.28f - 0.28f * lastMoveAnim.value) else 1f
                                val rad = step * 0.43f * dropScale
                                if (isLast && lastMoveAnim.value < 0.99f) {
                                    val rippleA = (1f - lastMoveAnim.value) * 0.7f
                                    drawCircle(
                                        color = Color(0xFFFDE047).copy(alpha = rippleA),
                                        radius = step * (0.45f + lastMoveAnim.value * 0.55f),
                                        center = Offset(cx, cy),
                                        style = Stroke(width = 3.5f * rippleA)
                                    )
                                }
                                drawCircle(Color(0x44000000), rad, Offset(cx + 2f, cy + 2.5f))
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colors = if (v == GomokuEngine.BLACK) listOf(Color(0xFF475569), Color(0xFF0F172A))
                                        else listOf(Color(0xFFFFFFFF), Color(0xFFCBD5E1)),
                                        center = Offset(cx - rad * 0.3f, cy - rad * 0.3f),
                                        radius = rad * 1.3f
                                    ),
                                    radius = rad,
                                    center = Offset(cx, cy)
                                )
                                if (isLast) drawCircle(Color(0xFFEF4444), rad * 0.25f, Offset(cx, cy))
                            }

                            if (winLine.size >= 5) {
                                val first = winLine.first()
                                val last = winLine.last()
                                val p1 = Offset(pad + (first % GomokuEngine.SIZE) * step, pad + (first / GomokuEngine.SIZE) * step)
                                val p2 = Offset(pad + (last % GomokuEngine.SIZE) * step, pad + (last / GomokuEngine.SIZE) * step)
                                drawLine(Color(0xFFFDE047).copy(alpha = winGlowAlpha * 0.45f), p1, p2, strokeWidth = 16f, cap = StrokeCap.Round)
                                drawLine(Color(0xFFFDE047).copy(alpha = winGlowAlpha), p1, p2, strokeWidth = 7f, cap = StrokeCap.Round)
                            }
                        }
                    }
                }
            },
            controlsContent = {
                if (!isTutorial) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ErgonomicActionButton("🤖 人机对战", palette, windowInfo, Modifier.weight(1f), highlighted = vsAi) {
                            reset(false, true)
                        }
                        ErgonomicActionButton("👥 双人对弈", palette, windowInfo, Modifier.weight(1f), highlighted = !vsAi) {
                            reset(false, false)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ErgonomicActionButton(
                            text = "↩ 悔棋",
                            palette = palette,
                            windowInfo = windowInfo,
                            highlighted = moveHistory.isNotEmpty(),
                            enabled = moveHistory.isNotEmpty() && !aiThinking && winner == 0,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val stepsToUndo = if (vsAi && moveHistory.size >= 2) 2 else 1
                                val next = board.toMutableList()
                                var hist = moveHistory
                                repeat(stepsToUndo) {
                                    val last = hist.lastOrNull() ?: return@repeat
                                    next[last] = GomokuEngine.EMPTY
                                    hist = hist.dropLast(1)
                                }
                                board = next
                                moveHistory = hist
                                if (!vsAi) currentTurn = if (currentTurn == GomokuEngine.BLACK) GomokuEngine.WHITE else GomokuEngine.BLACK
                                if (hist.isEmpty()) storage.clearSnapshot(gameId)
                                else storage.saveSnapshot(gameId, "${if (vsAi) "人机对战" else "双人对弈"} · 已落 ${hist.size} 子", serializeGomoku(vsAi, currentTurn, next, hist))
                                audio.playUndo()
                            }
                        )
                        ErgonomicActionButton("↻ 新开一局", palette, windowInfo, Modifier.weight(1f)) { reset(false) }
                    }
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "⚫ 五子棋大师",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseGomoku(snapPrompt.payload)?.let { s ->
                    vsAi = s.vsAi
                    board = s.board
                    currentTurn = s.turn
                    moveHistory = s.history
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                reset(false)
            }
        )
    }

    if (winner != 0) {
        val (emoji, title, msg) = when {
            isTutorial -> Triple("🎓", "五子棋教程通关！", "横、竖、斜任意连成 5 子即胜！准备和智能 AI 切磋一局吧！")
            winner == GomokuEngine.BLACK -> Triple("🏆", if (vsAi) "你战胜了 AI！" else "⚫ 黑方获胜！", "精彩的五子连珠！")
            winner == GomokuEngine.WHITE -> Triple(if (vsAi) "🤖" else "🏆", if (vsAi) "AI 棋高一着" else "⚪ 白方获胜！", "再开一局，注意拦截对方的活三哦！")
            else -> Triple("🤝", "平局！", "棋盘已满，势均力敌！")
        }
        SharedGameResultDialog(
            emoji = emoji,
            title = title,
            message = msg,
            primaryLabel = if (isTutorial) "开始人机对弈 →" else "再来一局",
            palette = palette,
            onPrimary = { reset(false) }
        )
    }
}
