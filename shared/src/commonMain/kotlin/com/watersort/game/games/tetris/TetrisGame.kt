package com.watersort.game.games.tetris

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.hub.BoardJuiceBurstOverlay
import com.watersort.game.hub.ErgonomicActionButton
import com.watersort.game.hub.ErgonomicTetrisPad
import com.watersort.game.hub.FitAspectBox
import com.watersort.game.hub.FloatingCallout
import com.watersort.game.hub.FloatingCalloutOverlay
import com.watersort.game.hub.JuiceBurstEvent
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResponsiveGameLayout
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.hub.SharedGameResultDialog
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class TetrominoType(val color: Color, val cells: List<Pair<Int, Int>>) {
    I(Color(0xFF22D3EE), listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1)),
    O(Color(0xFFFACC15), listOf(1 to 0, 2 to 0, 1 to 1, 2 to 1)),
    T(Color(0xFFA855F7), listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1)),
    S(Color(0xFF4ADE80), listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1)),
    Z(Color(0xFFF87171), listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1)),
    J(Color(0xFF3B82F6), listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1)),
    L(Color(0xFFFB923C), listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1))
}

data class ActivePiece(
    val type: TetrominoType,
    val cells: List<Pair<Int, Int>>,
    val x: Int,
    val y: Int
)

data class TetrisState(
    val board: List<Int>,
    val current: ActivePiece,
    val nextType: TetrominoType,
    val score: Int = 0,
    val lines: Int = 0,
    val level: Int = 1,
    val isGameOver: Boolean = false
)

object TetrisEngine {
    const val COLS = 10
    const val ROWS = 20

    fun createNew(random: Random = Random.Default): TetrisState {
        val types = TetrominoType.entries
        return TetrisState(
            board = List(COLS * ROWS) { 0 },
            current = spawnPiece(types[random.nextInt(types.size)]),
            nextType = types[random.nextInt(types.size)]
        )
    }

    fun createTutorialState(): TetrisState {
        val b = MutableList(COLS * ROWS) { 0 }
        val bottomRow = ROWS - 1
        for (c in 0..5) b[bottomRow * COLS + c] = (c % 5) + 2
        return TetrisState(
            board = b,
            current = ActivePiece(TetrominoType.I, TetrominoType.I.cells, x = 3, y = 2),
            nextType = TetrominoType.O
        )
    }

    fun spawnPiece(type: TetrominoType): ActivePiece = ActivePiece(type, type.cells, x = 3, y = 0)

    fun isValid(board: List<Int>, cells: List<Pair<Int, Int>>, x: Int, y: Int): Boolean {
        for ((cx, cy) in cells) {
            val gx = x + cx
            val gy = y + cy
            if (gx < 0 || gx >= COLS || gy >= ROWS) return false
            if (gy >= 0 && board[gy * COLS + gx] != 0) return false
        }
        return true
    }

    fun move(state: TetrisState, dx: Int, dy: Int): TetrisState? {
        if (state.isGameOver) return null
        val cur = state.current
        if (!isValid(state.board, cur.cells, cur.x + dx, cur.y + dy)) return null
        return state.copy(current = cur.copy(x = cur.x + dx, y = cur.y + dy))
    }

    fun rotate(state: TetrisState): TetrisState? {
        if (state.isGameOver) return null
        val cur = state.current
        if (cur.type == TetrominoType.O) return state
        val boxSize = if (cur.type == TetrominoType.I) 4 else 3
        val rotated = cur.cells.map { (cx, cy) -> (boxSize - 1 - cy) to cx }
        for (dx in listOf(0, -1, 1, -2, 2)) {
            if (isValid(state.board, rotated, cur.x + dx, cur.y)) {
                return state.copy(current = cur.copy(cells = rotated, x = cur.x + dx))
            }
        }
        return null
    }

    fun ghostY(state: TetrisState): Int {
        var y = state.current.y
        while (isValid(state.board, state.current.cells, state.current.x, y + 1)) y++
        return y
    }

    fun hardDrop(state: TetrisState, random: Random = Random.Default): Pair<TetrisState, Int> {
        val gy = ghostY(state)
        return lockAndClear(state.copy(current = state.current.copy(y = gy)), random)
    }

    fun tickDown(state: TetrisState, random: Random = Random.Default): Pair<TetrisState, Int> {
        val moved = move(state, 0, 1)
        if (moved != null) return moved to 0
        return lockAndClear(state, random)
    }

    private fun lockAndClear(state: TetrisState, random: Random): Pair<TetrisState, Int> {
        val nextBoard = state.board.toMutableList()
        val colorCode = state.current.type.ordinal + 1
        for ((cx, cy) in state.current.cells) {
            val gx = state.current.x + cx
            val gy = state.current.y + cy
            if (gy in 0 until ROWS && gx in 0 until COLS) nextBoard[gy * COLS + gx] = colorCode
        }

        val remainingRows = ArrayList<List<Int>>(ROWS)
        var cleared = 0
        for (r in 0 until ROWS) {
            val row = nextBoard.subList(r * COLS, (r + 1) * COLS)
            if (row.all { it != 0 }) cleared++ else remainingRows.add(row.toList())
        }
        val rebuilt = ArrayList<Int>(COLS * ROWS)
        repeat(cleared) { repeat(COLS) { rebuilt.add(0) } }
        for (row in remainingRows) rebuilt.addAll(row)

        val bonus = when (cleared) {
            1 -> 100; 2 -> 300; 3 -> 500; 4 -> 800; else -> 0
        } * state.level
        val newLines = state.lines + cleared
        val newLevel = 1 + newLines / 10
        val spawned = spawnPiece(state.nextType)
        val over = !isValid(rebuilt, spawned.cells, spawned.x, spawned.y)
        val types = TetrominoType.entries

        return TetrisState(
            board = rebuilt,
            current = spawned,
            nextType = types[random.nextInt(types.size)],
            score = state.score + bonus,
            lines = newLines,
            level = newLevel,
            isGameOver = over
        ) to cleared
    }
}

@Composable
fun TetrisGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_TETRIS
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }

    fun serializeTetris(st: TetrisState): String {
        val bStr = st.board.joinToString("")
        return "${st.score}|${st.lines}|${st.level}|${st.current.type.ordinal}|${st.nextType.ordinal}|$bStr"
    }

    fun parseTetris(payload: String): TetrisState? {
        return try {
            val parts = payload.split("|")
            if (parts.size < 6 || parts[5].length != TetrisEngine.COLS * TetrisEngine.ROWS) return null
            val sc = parts[0].toInt()
            val ln = parts[1].toInt()
            val lv = parts[2].toInt()
            val curT = TetrominoType.entries[parts[3].toInt().coerceIn(0, 6)]
            val nxtT = TetrominoType.entries[parts[4].toInt().coerceIn(0, 6)]
            val b = parts[5].map { it.digitToIntOrNull() ?: 0 }
            TetrisState(b, TetrisEngine.spawnPiece(curT), nxtT, sc, ln, lv, isGameOver = false)
        } catch (_: Throwable) { null }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    var state by remember {
        mutableStateOf(
            when {
                isTutorial -> TetrisEngine.createTutorialState()
                savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                    parseTetris(savedSnap.payload) ?: TetrisEngine.createNew()
                else -> {
                    if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                    TetrisEngine.createNew()
                }
            }
        )
    }
    var paused by remember { mutableStateOf(false) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }
    var showTutorialWin by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val impactY = remember { Animatable(0f) }
    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }

    fun saveTetrisIfActive() {
        if (!isTutorial && !state.isGameOver && (state.score > 0 || state.board.any { it != 0 })) {
            storage.saveSnapshot(
                gameId = gameId,
                summary = "Lv.${state.level} · 得分 ${state.score} · 已消 ${state.lines} 行",
                payload = serializeTetris(state)
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { saveTetrisIfActive() }
    }

    fun reset(tutorial: Boolean) {
        isTutorial = tutorial
        if (!tutorial) storage.clearSnapshot(gameId)
        state = if (tutorial) TetrisEngine.createTutorialState() else TetrisEngine.createNew()
        paused = false
        showTutorialWin = false
    }

    fun applyClearedFeedback(next: TetrisState, cleared: Int) {
        state = next
        if (cleared > 0) {
            audio.playMerge(cleared + 2)
            bursts = listOf(
                JuiceBurstEvent(++fxCounter, 0.25f, 0.85f, Color(0xFF22D3EE), 12),
                JuiceBurstEvent(++fxCounter, 0.50f, 0.85f, Color(0xFFFACC15), 14),
                JuiceBurstEvent(++fxCounter, 0.75f, 0.85f, Color(0xFFA855F7), 12)
            )
            val txt = when (cleared) {
                4 -> "🌟 TETRIS! +${800 * next.level}"
                3 -> "💥 三连消! +${500 * next.level}"
                2 -> "🔥 双行消! +${300 * next.level}"
                else -> "✨ 消除 +${100 * next.level}"
            }
            callout = FloatingCallout(++fxCounter, txt, if (cleared >= 3) Color(0xFFFDE047) else Color(0xFF38BDF8))
            if (isTutorial) {
                storage.markTutorialDone(gameId)
                audio.playVictory()
                showTutorialWin = true
                return
            }
        }
        if (next.score > bestScore && !isTutorial) {
            bestScore = next.score
            storage.saveBestScore(gameId, bestScore)
        }
        if (next.isGameOver) {
            storage.clearSnapshot(gameId)
            audio.playGameOver()
        }
    }

    LaunchedEffect(isTutorial, paused, state.isGameOver, state.level, showTutorialWin, pendingResume) {
        while (!paused && !state.isGameOver && !showTutorialWin && pendingResume == null) {
            val intervalMs = if (isTutorial) 1600L else (650L - (state.level - 1) * 55L).coerceAtLeast(140L)
            delay(intervalMs)
            val (next, cleared) = TetrisEngine.tickDown(state)
            applyClearedFeedback(next, cleared)
        }
    }

    val tutBanner = if (isTutorial && !showTutorialWin) {
        if (state.current.x < 6) "第 1/2 步：点击【▶ 右移】把长条方块对齐最右侧缺口！"
        else "第 2/2 步：对齐啦！点击橙色大按键【⬇ 瞬间落下】填满底行消除！"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.tetrisGame,
        palette = palette,
        subtitle = if (isTutorial) "消行基础教学" else "Lv.${state.level} · 分数 ${state.score} · 消行 ${state.lines}",
        isTutorialMode = isTutorial,
        tutorialBannerText = tutBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onBackToHub = {
            saveTetrisIfActive()
            onBackToHub()
        },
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
                FitAspectBox(aspectRatio = 0.5f, modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(y = impactY.value.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF0B1120))
                            .border(2.dp, palette.accentPrimary.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                            .padding(3.dp)
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cellW = size.width / TetrisEngine.COLS
                            val cellH = size.height / TetrisEngine.ROWS
                            for (c in 1 until TetrisEngine.COLS) {
                                drawLine(Color(0x16FFFFFF), Offset(c * cellW, 0f), Offset(c * cellW, size.height), 1f)
                            }
                            for (r in 1 until TetrisEngine.ROWS) {
                                drawLine(Color(0x16FFFFFF), Offset(0f, r * cellH), Offset(size.width, r * cellH), 1f)
                            }
                            for (r in 0 until TetrisEngine.ROWS) {
                                for (c in 0 until TetrisEngine.COLS) {
                                    val v = state.board[r * TetrisEngine.COLS + c]
                                    if (v > 0) drawTetrisBlock(c * cellW, r * cellH, cellW, cellH, TetrominoType.entries[v - 1].color)
                                }
                            }
                            val gy = TetrisEngine.ghostY(state)
                            for ((cx, cy) in state.current.cells) {
                                if (gy + cy >= 0) {
                                    drawRoundRect(
                                        color = state.current.type.color.copy(alpha = 0.25f),
                                        topLeft = Offset((state.current.x + cx) * cellW + 2f, (gy + cy) * cellH + 2f),
                                        size = Size(cellW - 4f, cellH - 4f),
                                        cornerRadius = CornerRadius(4f, 4f),
                                        style = Stroke(width = 2f)
                                    )
                                }
                            }
                            for ((cx, cy) in state.current.cells) {
                                if (state.current.y + cy >= 0) {
                                    drawTetrisBlock(
                                        (state.current.x + cx) * cellW,
                                        (state.current.y + cy) * cellH,
                                        cellW,
                                        cellH,
                                        state.current.type.color
                                    )
                                }
                            }
                        }
                        BoardJuiceBurstOverlay(bursts = bursts)
                        FloatingCalloutOverlay(callout = callout)
                    }
                }
            },
            controlsContent = {
                // Info Strip: Next Piece + Best Score + Pause
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.surfaceGlass)
                            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("下一个", fontSize = 11.sp, color = palette.textSecondary)
                            Text("最高 $bestScore", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                        }
                        Canvas(modifier = Modifier.width(56.dp).height(32.dp)) {
                            val s = minOf(size.width / 4f, size.height / 2.2f)
                            for ((cx, cy) in state.nextType.cells) {
                                drawTetrisBlock(cx * s, cy * s, s, s, state.nextType.color)
                            }
                        }
                    }
                    if (!isTutorial) {
                        ErgonomicActionButton(
                            text = if (paused) "▶ 继续" else "⏸ 暂停",
                            palette = palette,
                            windowInfo = windowInfo,
                            highlighted = paused,
                            onClick = { paused = !paused }
                        )
                    }
                }

                // Senior-friendly Split Ergonomic Tetris Controller!
                ErgonomicTetrisPad(
                    palette = palette,
                    windowInfo = windowInfo,
                    highlightRight = isTutorial && state.current.x < 6,
                    highlightDrop = isTutorial && state.current.x >= 6,
                    onLeft = { TetrisEngine.move(state, -1, 0)?.let { state = it; audio.playSelect() } },
                    onRight = { TetrisEngine.move(state, 1, 0)?.let { state = it; audio.playSelect() } },
                    onDown = {
                        val (next, cleared) = TetrisEngine.tickDown(state)
                        applyClearedFeedback(next, cleared)
                    },
                    onRotate = { TetrisEngine.rotate(state)?.let { state = it; audio.playSelect() } },
                    onHardDrop = {
                        val (next, cleared) = TetrisEngine.hardDrop(state)
                        if (cleared == 0) audio.playSelect()
                        scope.launch {
                            impactY.snapTo(6f)
                            impactY.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessHigh))
                        }
                        applyClearedFeedback(next, cleared)
                    }
                )
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🧱 俄罗斯方块",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseTetris(snapPrompt.payload)?.let { state = it }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                reset(false)
            }
        )
    }

    if (showTutorialWin) {
        SharedGameResultDialog(
            emoji = "🎓",
            title = "俄罗斯方块教程完成！",
            message = "整行填满就会立刻消除加分！现在开始正式挑战吧！",
            primaryLabel = "开始正式游戏 →",
            palette = palette,
            onPrimary = { reset(false) }
        )
    }

    if (state.isGameOver && !isTutorial) {
        SharedGameResultDialog(
            emoji = "🧱",
            title = "方块堆到顶啦！",
            message = "本局得分：${state.score} · 消行：${state.lines}\n最高纪录：$bestScore",
            primaryLabel = "再来一局",
            palette = palette,
            onPrimary = { reset(false) }
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTetrisBlock(
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    color: Color
) {
    drawRoundRect(
        color = color,
        topLeft = Offset(x + 1.5f, y + 1.5f),
        size = Size(w - 3f, h - 3f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.35f),
        topLeft = Offset(x + 3f, y + 3f),
        size = Size(w - 6f, (h - 6f) * 0.35f),
        cornerRadius = CornerRadius(3f, 3f)
    )
}
