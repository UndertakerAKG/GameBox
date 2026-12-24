package com.watersort.game.games.game2048

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.hub.BoardJuiceBurstOverlay
import com.watersort.game.hub.ErgonomicActionButton
import com.watersort.game.hub.ErgonomicCrossDPad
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
import kotlin.math.abs
import kotlin.random.Random

enum class Dir2048 { UP, DOWN, LEFT, RIGHT }

data class MoveResult2048(
    val board: List<Int>,
    val gainedScore: Int,
    val moved: Boolean,
    val merged: Boolean
)

object Engine2048 {
    const val SIZE = 4

    fun createNewBoard(random: Random = Random.Default): List<Int> {
        val board = MutableList(SIZE * SIZE) { 0 }
        spawnTileInPlace(board, random)
        spawnTileInPlace(board, random)
        return board
    }

    fun createTutorialBoard(): List<Int> {
        val b = MutableList(SIZE * SIZE) { 0 }
        b[0] = 2
        b[1] = 2
        b[15] = 4
        return b
    }

    fun move(board: List<Int>, dir: Dir2048): MoveResult2048 {
        val next = board.toMutableList()
        var score = 0
        var moved = false
        var merged = false

        for (line in 0 until SIZE) {
            val indices = when (dir) {
                Dir2048.LEFT -> List(SIZE) { c -> line * SIZE + c }
                Dir2048.RIGHT -> List(SIZE) { c -> line * SIZE + (SIZE - 1 - c) }
                Dir2048.UP -> List(SIZE) { r -> r * SIZE + line }
                Dir2048.DOWN -> List(SIZE) { r -> (SIZE - 1 - r) * SIZE + line }
            }
            val orig = indices.map { board[it] }
            val nonZero = orig.filter { it != 0 }
            val result = ArrayList<Int>(SIZE)
            var i = 0
            while (i < nonZero.size) {
                if (i + 1 < nonZero.size && nonZero[i] == nonZero[i + 1]) {
                    val v = nonZero[i] * 2
                    result.add(v)
                    score += v
                    merged = true
                    i += 2
                } else {
                    result.add(nonZero[i])
                    i += 1
                }
            }
            while (result.size < SIZE) result.add(0)
            for (k in 0 until SIZE) {
                if (result[k] != orig[k]) moved = true
                next[indices[k]] = result[k]
            }
        }
        return MoveResult2048(next, score, moved, merged)
    }

    fun spawnTile(board: List<Int>, random: Random = Random.Default): List<Int> {
        val next = board.toMutableList()
        spawnTileInPlace(next, random)
        return next
    }

    private fun spawnTileInPlace(board: MutableList<Int>, random: Random) {
        val empty = board.indices.filter { board[it] == 0 }
        if (empty.isEmpty()) return
        val idx = empty[random.nextInt(empty.size)]
        board[idx] = if (random.nextFloat() < 0.9f) 2 else 4
    }

    fun canMove(board: List<Int>): Boolean {
        if (board.any { it == 0 }) return true
        for (r in 0 until SIZE) {
            for (c in 0 until SIZE) {
                val v = board[r * SIZE + c]
                if (c + 1 < SIZE && board[r * SIZE + c + 1] == v) return true
                if (r + 1 < SIZE && board[(r + 1) * SIZE + c] == v) return true
            }
        }
        return false
    }

    fun maxTile(board: List<Int>): Int = board.maxOrNull() ?: 0
}

@Composable
fun Game2048Screen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_2048
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    var tutorialStep by remember { mutableIntStateOf(0) }

    fun parseSnapshot(payload: String): Pair<List<Int>, Int>? {
        val parts = payload.split("|")
        if (parts.size < 2) return null
        val s = parts[0].toIntOrNull() ?: return null
        val nums = parts[1].split(",").mapNotNull { it.toIntOrNull() }
        if (nums.size != 16 || !Engine2048.canMove(nums)) return null
        return nums to s
    }

    fun persistSnapshot(b: List<Int>, s: Int) {
        storage.saveSnapshot(
            gameId = gameId,
            summary = "当前得分 $s · 最大方块 ${Engine2048.maxTile(b)}",
            payload = "$s|${b.joinToString(",")}"
        )
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(
            if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null
        )
    }
    val initPair = remember {
        when {
            isTutorial -> Engine2048.createTutorialBoard() to 0
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                parseSnapshot(savedSnap.payload) ?: (Engine2048.createNewBoard() to 0)
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                Engine2048.createNewBoard() to 0
            }
        }
    }

    var board by remember { mutableStateOf(initPair.first) }
    var score by remember { mutableIntStateOf(initPair.second) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }
    var prevState by remember { mutableStateOf<Pair<List<Int>, Int>?>(null) }
    var won2048Shown by remember { mutableStateOf(Engine2048.maxTile(initPair.first) >= 2048) }
    var showWinDialog by remember { mutableStateOf(false) }
    var showGameOver by remember { mutableStateOf(false) }
    var showTutorialComplete by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }
    val animScore by animateIntAsState(targetValue = score, animationSpec = tween(260), label = "s2048")

    fun startNewRealGame() {
        isTutorial = false
        storage.clearSnapshot(gameId)
        board = Engine2048.createNewBoard()
        score = 0
        prevState = null
        won2048Shown = false
        showWinDialog = false
        showGameOver = false
        showTutorialComplete = false
    }

    fun startTutorial() {
        isTutorial = true
        tutorialStep = 0
        board = Engine2048.createTutorialBoard()
        score = 0
        prevState = null
        showTutorialComplete = false
        showWinDialog = false
        showGameOver = false
    }

    fun performMove(dir: Dir2048) {
        if (showGameOver || showTutorialComplete || showWinDialog || pendingResume != null) return
        if (isTutorial) {
            val expected = if (tutorialStep == 0) Dir2048.RIGHT else Dir2048.DOWN
            if (dir != expected) {
                audio.playInvalid()
                return
            }
            val res = Engine2048.move(board, dir)
            board = res.board
            score += res.gainedScore
            audio.playMerge(tutorialStep + 2)
            tutorialStep++
            if (tutorialStep >= 2) {
                storage.markTutorialDone(gameId)
                audio.playVictory()
                showTutorialComplete = true
            }
            return
        }

        val res = Engine2048.move(board, dir)
        if (!res.moved) {
            audio.playInvalid()
            return
        }
        prevState = board to score
        val spawned = Engine2048.spawnTile(res.board)
        val nextScore = score + res.gainedScore
        board = spawned
        score = nextScore
        if (nextScore > bestScore) {
            bestScore = nextScore
            storage.saveBestScore(gameId, nextScore)
        }
        if (res.merged) {
            audio.playMerge(2)
            if (res.gainedScore > 0) {
                callout = FloatingCallout(++fxCounter, "+${res.gainedScore}", Color(0xFFFDE047))
                val mergedIdx = spawned.indices.maxByOrNull { spawned[it] } ?: 5
                bursts = listOf(
                    JuiceBurstEvent(
                        id = ++fxCounter,
                        normX = (mergedIdx % 4 + 0.5f) / 4f,
                        normY = (mergedIdx / 4 + 0.5f) / 4f,
                        color = Color(0xFFF59E0B),
                        particleCount = 12
                    )
                )
            }
        } else audio.playSelect()

        if (!won2048Shown && Engine2048.maxTile(spawned) >= 2048) {
            won2048Shown = true
            storage.incrementWins(gameId)
            persistSnapshot(spawned, nextScore)
            audio.playVictory()
            showWinDialog = true
        } else if (!Engine2048.canMove(spawned)) {
            storage.clearSnapshot(gameId)
            audio.playGameOver()
            showGameOver = true
        } else {
            persistSnapshot(spawned, nextScore)
        }
    }

    val tutBanner = if (isTutorial) {
        when (tutorialStep) {
            0 -> "第 1/2 步：向右滑动（或点 ▶ 右），把两个 2 合并成 4！"
            1 -> "第 2/2 步：向下滑动（或点 ▼ 下），把两个 4 合并成 8！"
            else -> null
        }
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.game2048,
        palette = palette,
        subtitle = if (isTutorial) "滑动合成教学" else "分数 $score · 最高 $bestScore",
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
            startNewRealGame()
        },
        onRestart = { if (isTutorial) startTutorial() else startNewRealGame() }
    ) { windowInfo ->
        var dragX by remember { mutableIntStateOf(0) }
        var dragY by remember { mutableIntStateOf(0) }

        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(aspectRatio = 1f, modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(22.dp))
                            .background(if (palette.isDark) Color(0xFF1E293B) else Color(0xFFBBADA0))
                            .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
                            .pointerInput(isTutorial, tutorialStep, showGameOver, showTutorialComplete, showWinDialog) {
                                detectDragGestures(
                                    onDragStart = { dragX = 0; dragY = 0 },
                                    onDragEnd = {
                                        val threshold = 40
                                        if (abs(dragX) > abs(dragY)) {
                                            if (dragX > threshold) performMove(Dir2048.RIGHT)
                                            else if (dragX < -threshold) performMove(Dir2048.LEFT)
                                        } else {
                                            if (dragY > threshold) performMove(Dir2048.DOWN)
                                            else if (dragY < -threshold) performMove(Dir2048.UP)
                                        }
                                    },
                                    onDrag = { _, d -> dragX += d.x.toInt(); dragY += d.y.toInt() }
                                )
                            }
                            .padding(10.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            for (r in 0 until 4) {
                                Row(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (c in 0 until 4) {
                                        Tile2048Cell(
                                            value = board[r * 4 + c],
                                            isDark = palette.isDark,
                                            isTablet = windowInfo.isTablet,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                        BoardJuiceBurstOverlay(bursts = bursts)
                        FloatingCalloutOverlay(callout = callout)
                    }
                }
            },
            controlsContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScorePill("当前分数", "$animScore", palette, Modifier.weight(1f))
                    ScorePill("最高纪录", "$bestScore", palette, Modifier.weight(1f))
                    ScorePill("最大方块", "${Engine2048.maxTile(board)}", palette, Modifier.weight(1f))
                }

                ErgonomicCrossDPad(
                    palette = palette,
                    windowInfo = windowInfo,
                    highlightDir = when {
                        isTutorial && tutorialStep == 0 -> "RIGHT"
                        isTutorial && tutorialStep == 1 -> "DOWN"
                        else -> null
                    },
                    onUp = { performMove(Dir2048.UP) },
                    onDown = { performMove(Dir2048.DOWN) },
                    onLeft = { performMove(Dir2048.LEFT) },
                    onRight = { performMove(Dir2048.RIGHT) }
                )

                if (!isTutorial) {
                    ErgonomicActionButton(
                        text = "↩ 撤销上一步",
                        palette = palette,
                        windowInfo = windowInfo,
                        highlighted = prevState != null,
                        enabled = prevState != null,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val prev = prevState ?: return@ErgonomicActionButton
                            audio.playUndo()
                            board = prev.first
                            score = prev.second
                            persistSnapshot(prev.first, prev.second)
                            prevState = null
                        }
                    )
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🔢 经典 2048",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseSnapshot(snapPrompt.payload)?.let { (b, s) ->
                    board = b
                    score = s
                    won2048Shown = Engine2048.maxTile(b) >= 2048
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                startNewRealGame()
            }
        )
    }

    if (showTutorialComplete) {
        SharedGameResultDialog(
            emoji = "🎓",
            title = "2048 教程完成！",
            message = "你已经掌握了滑动与方向盘合并技巧！现在开始挑战合成 2048 吧！",
            primaryLabel = "开始正式游戏 →",
            secondaryLabel = "再练一次",
            palette = palette,
            onPrimary = { startNewRealGame() },
            onSecondary = { startTutorial() }
        )
    }

    if (showWinDialog) {
        SharedGameResultDialog(
            emoji = "🏆",
            title = "成功合成 2048！",
            message = "当前得分：$score\n你可以继续冲击 4096，也可以重新开局。",
            primaryLabel = "继续无尽挑战",
            secondaryLabel = "新开一局",
            palette = palette,
            onPrimary = { showWinDialog = false },
            onSecondary = { startNewRealGame() }
        )
    }

    if (showGameOver) {
        SharedGameResultDialog(
            emoji = "💫",
            title = "棋盘已满！",
            message = "本局得分：$score\n最高纪录：$bestScore",
            primaryLabel = "再来一局",
            secondaryLabel = if (prevState != null) "撤销最后一步" else null,
            palette = palette,
            onPrimary = { startNewRealGame() },
            onSecondary = {
                val prev = prevState
                if (prev != null) {
                    board = prev.first
                    score = prev.second
                    persistSnapshot(prev.first, prev.second)
                    prevState = null
                    showGameOver = false
                }
            }
        )
    }
}

@Composable
private fun ScorePill(label: String, value: String, palette: GameThemePalette, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceGlass)
            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, fontSize = 11.sp, color = palette.textSecondary, maxLines = 1)
        Text(value, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary, maxLines = 1)
    }
}

@Composable
private fun Tile2048Cell(value: Int, isDark: Boolean, isTablet: Boolean, modifier: Modifier) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(value) {
        if (value > 0) {
            scale.snapTo(if (value <= 4) 0.55f else 1.18f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    val bg = when (value) {
        0 -> if (isDark) Color(0xFF334155) else Color(0xFFCDC1B4)
        2 -> Color(0xFFEEE4DA)
        4 -> Color(0xFFEDE0C8)
        8 -> Color(0xFFF2B179)
        16 -> Color(0xFFF59563)
        32 -> Color(0xFFF67C5F)
        64 -> Color(0xFFF65E3B)
        128 -> Color(0xFFEDCF72)
        256 -> Color(0xFFEDCC61)
        512 -> Color(0xFFEDC850)
        1024 -> Color(0xFFEDC53F)
        2048 -> Color(0xFFEDC22E)
        else -> Color(0xFF9333EA)
    }
    val fg = if (value <= 4) Color(0xFF5C5248) else Color.White
    val base = if (isTablet) 36 else 28
    val fontSize = when {
        value >= 1024 -> (base - 8).sp
        value >= 128 -> (base - 4).sp
        else -> base.sp
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                if (value > 0) {
                    scaleX = scale.value
                    scaleY = scale.value
                }
            }
            .clip(RoundedCornerShape(12.dp))
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (value > 0) {
            Text(text = "$value", fontSize = fontSize, fontWeight = FontWeight.ExtraBold, color = fg, maxLines = 1)
        }
    }
}
