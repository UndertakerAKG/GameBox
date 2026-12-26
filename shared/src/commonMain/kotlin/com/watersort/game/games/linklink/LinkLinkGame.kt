package com.watersort.game.games.linklink

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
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
import kotlin.random.Random

val LINK_ICONS = listOf(
    "🍓", "🍋", "🍇", "🍉", "🍑", "🍒", "🥝", "🍍", "🥑", "🍊",
    "🥥", "🍏", "🌽", "🥕", "🍄", "🍩", "🍪", "🧁", "🍬", "🥨"
)

data class LinkStageSpec(
    val level: Int,
    val rows: Int,
    val cols: Int,
    val distinctTypes: Int,
    val gravityDrop: Boolean,
    val timeLimitSec: Int, // 0 = no timer
    val badge: String?
)

data class LinkBoard(
    val rows: Int,
    val cols: Int,
    val cells: List<Int>
)

object LinkLinkEngine {

    /**
     * Progressive difficulty scaling across levels:
     * Board size (6x6 -> 8x6 -> 8x8 -> 9x8 -> 10x8), icon variety (6 -> 20),
     * gravity drop mechanic (Lv 5+), and countdown timer (Lv 12+).
     */
    fun stageSpecFor(level: Int): LinkStageSpec {
        val lvl = level.coerceAtLeast(1)
        return when {
            lvl == 1 -> LinkStageSpec(lvl, 6, 6, 6, gravityDrop = false, timeLimitSec = 0, badge = null)
            lvl == 2 -> LinkStageSpec(lvl, 6, 6, 9, gravityDrop = false, timeLimitSec = 0, badge = null)
            lvl <= 4 -> LinkStageSpec(lvl, 8, 6, 9 + (lvl - 2), gravityDrop = false, timeLimitSec = 0, badge = null)
            lvl <= 7 -> LinkStageSpec(lvl, 8, 6, 12 + (lvl - 5), gravityDrop = true, timeLimitSec = 0, badge = "下落")
            lvl <= 11 -> LinkStageSpec(lvl, 8, 8, 14 + ((lvl - 8) / 2), gravityDrop = true, timeLimitSec = 0, badge = "大盘")
            lvl <= 16 -> LinkStageSpec(lvl, 9, 8, 16 + ((lvl - 12) / 2), gravityDrop = true, timeLimitSec = 165 - (lvl - 12) * 5, badge = "限时")
            else -> LinkStageSpec(
                level = lvl,
                rows = 10,
                cols = 8,
                distinctTypes = (18 + (lvl - 17) / 3).coerceAtMost(LINK_ICONS.size),
                gravityDrop = true,
                timeLimitSec = (155 - (lvl - 17) * 3).coerceAtLeast(95),
                badge = "大师"
            )
        }
    }

    fun createBoard(rows: Int, cols: Int, distinctTypes: Int, random: Random = Random.Default): LinkBoard {
        val total = rows * cols
        val pairs = total / 2
        val types = distinctTypes.coerceIn(4, LINK_ICONS.size)
        val list = ArrayList<Int>(total)
        for (p in 0 until pairs) {
            val icon = p % types
            list.add(icon)
            list.add(icon)
        }
        list.shuffle(random)
        return LinkBoard(rows, cols, list)
    }

    fun createTutorialBoard(): LinkBoard {
        val cells = MutableList(16) { -1 }
        cells[0] = 0
        cells[6] = 0
        cells[9] = 1
        cells[10] = 1
        return LinkBoard(4, 4, cells)
    }

    /**
     * Applies downward gravity after a match in Lv 5+ stages so remaining tiles shift dynamically!
     */
    fun applyGravityDown(board: LinkBoard): LinkBoard {
        val next = MutableList(board.rows * board.cols) { -1 }
        for (c in 0 until board.cols) {
            var writeR = board.rows - 1
            for (r in board.rows - 1 downTo 0) {
                val v = board.cells[r * board.cols + c]
                if (v >= 0) {
                    next[writeR * board.cols + c] = v
                    writeR--
                }
            }
        }
        return board.copy(cells = next)
    }

    fun findPath(board: LinkBoard, idxA: Int, idxB: Int): List<Pair<Int, Int>>? {
        if (idxA == idxB) return null
        if (idxA !in board.cells.indices || idxB !in board.cells.indices) return null
        val iconA = board.cells[idxA]
        if (iconA < 0 || iconA != board.cells[idxB]) return null

        val pRows = board.rows + 2
        val pCols = board.cols + 2
        val sr = idxA / board.cols + 1
        val sc = idxA % board.cols + 1
        val tr = idxB / board.cols + 1
        val tc = idxB % board.cols + 1

        fun isPassable(r: Int, c: Int): Boolean {
            if (r == tr && c == tc) return true
            if (r == 0 || r == pRows - 1 || c == 0 || c == pCols - 1) return true
            return board.cells[(r - 1) * board.cols + (c - 1)] == -1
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
                val path = ArrayList<Pair<Int, Int>>()
                var n: Node? = cur
                while (n != null) {
                    path.add(n.r to n.c)
                    n = n.parent
                }
                path.reverse()
                return path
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

    fun findHintPair(board: LinkBoard): Pair<Int, Int>? {
        val active = board.cells.indices.filter { board.cells[it] >= 0 }
        for (i in active.indices) {
            for (j in i + 1 until active.size) {
                val a = active[i]
                val b = active[j]
                if (board.cells[a] == board.cells[b] && findPath(board, a, b) != null) return a to b
            }
        }
        return null
    }

    fun shuffleRemaining(board: LinkBoard, random: Random = Random.Default): LinkBoard {
        val indices = board.cells.indices.filter { board.cells[it] >= 0 }
        val icons = indices.map { board.cells[it] }.shuffled(random)
        val next = board.cells.toMutableList()
        indices.forEachIndexed { i, cellIdx -> next[cellIdx] = icons[i] }
        return board.copy(cells = next)
    }

    fun isCleared(board: LinkBoard): Boolean = board.cells.all { it < 0 }
}

@Composable
fun LinkLinkGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_LINKLINK
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    var latestStage by remember { mutableIntStateOf(storage.getLatestProgressStage(gameId, 1)) }
    var clearedStages by remember { mutableStateOf(storage.getClearedStages(gameId)) }

    fun createBoardForStage(lvl: Int): LinkBoard {
        val spec = LinkLinkEngine.stageSpecFor(lvl)
        var b = LinkLinkEngine.createBoard(spec.rows, spec.cols, spec.distinctTypes)
        if (LinkLinkEngine.findHintPair(b) == null) b = LinkLinkEngine.shuffleRemaining(b)
        return b
    }

    data class LinkSnap(val lvl: Int, val score: Int, val timeLeft: Int, val board: LinkBoard)

    fun serializeLink(lvl: Int, sc: Int, tLeft: Int, b: LinkBoard): String {
        return "$lvl|$sc|$tLeft|${b.rows}|${b.cols}|${b.cells.joinToString(",")}"
    }

    fun parseLink(payload: String): LinkSnap? {
        return try {
            val parts = payload.split("|")
            if (parts.size == 5) {
                // Backward-compatible with v2.0.0 snapshot format
                val lvl = parts[0].toInt()
                val sc = parts[1].toInt()
                val r = parts[2].toInt()
                val c = parts[3].toInt()
                val cells = parts[4].split(",").map { it.toInt() }
                if (cells.size != r * c) return null
                val b = LinkBoard(r, c, cells)
                return if (LinkLinkEngine.isCleared(b)) null else LinkSnap(lvl, sc, LinkLinkEngine.stageSpecFor(lvl).timeLimitSec, b)
            }
            if (parts.size < 6) return null
            val lvl = parts[0].toInt()
            val sc = parts[1].toInt()
            val tLeft = parts[2].toInt()
            val r = parts[3].toInt()
            val c = parts[4].toInt()
            val cells = parts[5].split(",").map { it.toInt() }
            if (cells.size != r * c) return null
            val b = LinkBoard(r, c, cells)
            if (LinkLinkEngine.isCleared(b)) null else LinkSnap(lvl, sc, tLeft, b)
        } catch (_: Throwable) { null }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initSnap = remember {
        when {
            isTutorial -> LinkSnap(1, 0, 0, LinkLinkEngine.createTutorialBoard())
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                parseLink(savedSnap.payload) ?: LinkSnap(latestStage, 0, LinkLinkEngine.stageSpecFor(latestStage).timeLimitSec, createBoardForStage(latestStage))
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                LinkSnap(latestStage, 0, LinkLinkEngine.stageSpecFor(latestStage).timeLimitSec, createBoardForStage(latestStage))
            }
        }
    }

    var stage by remember { mutableIntStateOf(initSnap.lvl) }
    var score by remember { mutableIntStateOf(initSnap.score) }
    var timeLeftSec by remember { mutableIntStateOf(initSnap.timeLeft) }
    var board by remember { mutableStateOf(initSnap.board) }
    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    var hintPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var activeBeam by remember { mutableStateOf<List<Pair<Int, Int>>?>(null) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }
    var showWin by remember { mutableStateOf(false) }
    var showTimeout by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showLevelPicker by remember { mutableStateOf(false) }
    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }

    val pulseAnim = rememberInfiniteTransition(label = "linkSel")
    val selScale by pulseAnim.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.10f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "linkSelScale"
    )

    val stageSpec = remember(stage) { LinkLinkEngine.stageSpecFor(stage) }

    LaunchedEffect(activeBeam) {
        if (activeBeam != null) {
            delay(260)
            activeBeam = null
        }
    }

    LaunchedEffect(stage, isTutorial, showWin, showTimeout, pendingResume) {
        if (!isTutorial && stageSpec.timeLimitSec > 0 && !showWin && !showTimeout && pendingResume == null) {
            while (timeLeftSec > 0) {
                delay(1000)
                timeLeftSec--
            }
            if (!LinkLinkEngine.isCleared(board)) {
                storage.clearSnapshot(gameId)
                audio.playGameOver()
                showTimeout = true
            }
        }
    }

    fun startStage(lvl: Int) {
        val safeLvl = lvl.coerceAtLeast(1)
        val spec = LinkLinkEngine.stageSpecFor(safeLvl)
        isTutorial = false
        stage = safeLvl
        timeLeftSec = spec.timeLimitSec
        board = createBoardForStage(safeLvl)
        selectedIdx = null
        hintPair = null
        activeBeam = null
        showWin = false
        showTimeout = false
    }

    fun startTutorial() {
        isTutorial = true
        board = LinkLinkEngine.createTutorialBoard()
        selectedIdx = null
        hintPair = null
        activeBeam = null
        score = 0
        timeLeftSec = 0
        showWin = false
        showTimeout = false
    }

    fun onTileClick(idx: Int) {
        if (showWin || showTimeout || pendingResume != null || board.cells[idx] < 0) return
        val prev = selectedIdx
        if (prev == null) {
            selectedIdx = idx
            audio.playSelect()
            return
        }
        if (prev == idx) {
            selectedIdx = null
            return
        }
        val path = LinkLinkEngine.findPath(board, prev, idx)
        if (path == null) {
            audio.playInvalid()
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
        if (!isTutorial && stageSpec.gravityDrop) {
            nextBoard = LinkLinkEngine.applyGravityDown(nextBoard)
        }
        val pts = 20 + stage * 2
        score += pts
        bursts = listOf(
            JuiceBurstEvent(++fxCounter, (prev % board.cols + 0.5f) / board.cols, (prev / board.cols + 0.5f) / board.rows, Color(0xFFFDE047), 12),
            JuiceBurstEvent(++fxCounter, (idx % board.cols + 0.5f) / board.cols, (idx / board.cols + 0.5f) / board.rows, Color(0xFF38BDF8), 12)
        )
        callout = FloatingCallout(++fxCounter, "⚡ +$pts", Color(0xFFFDE047))
        if (!isTutorial && score > bestScore) {
            bestScore = score
            storage.saveBestScore(gameId, bestScore)
        }
        audio.playMerge(3)

        if (LinkLinkEngine.isCleared(nextBoard)) {
            board = nextBoard
            audio.playVictory()
            if (isTutorial) {
                storage.markTutorialDone(gameId)
            } else {
                storage.clearSnapshot(gameId)
                storage.incrementWins(gameId)
                clearedStages = storage.markStageCleared(gameId, stage)
                latestStage = storage.advanceLatestProgress(gameId, stage + 1)
            }
            showWin = true
        } else {
            if (!isTutorial && LinkLinkEngine.findHintPair(nextBoard) == null) {
                nextBoard = LinkLinkEngine.shuffleRemaining(nextBoard)
            }
            board = nextBoard
            if (!isTutorial) {
                val leftPairs = nextBoard.cells.count { it >= 0 } / 2
                storage.saveSnapshot(gameId, "第 $stage 关 · 剩余 $leftPairs 对 · 得分 $score", serializeLink(stage, score, timeLeftSec, nextBoard))
            }
        }
    }

    val modeTag = buildString {
        append("第 $stage 关")
        if (stageSpec.gravityDrop) append("·下落")
        if (stageSpec.timeLimitSec > 0) append("·⏱${timeLeftSec}s")
        append(" · ${score}分")
    }

    val tutBanner = if (isTutorial && !showWin) {
        "依次点击两个相同的【🍓】或【🍋】，只要连线拐弯不超过 2 次就会闪电消除！"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.linkLinkGame,
        palette = palette,
        subtitle = if (isTutorial) "连线消除教学" else modeTag,
        isTutorialMode = isTutorial,
        tutorialBannerText = tutBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onOpenLevels = if (!isTutorial) { { showLevelPicker = true } } else null,
        onBackToHub = onBackToHub,
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = { startTutorial() },
        onSkipTutorial = {
            storage.markTutorialDone(gameId)
            score = 0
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
        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(
                    aspectRatio = board.cols.toFloat() / board.rows.toFloat(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (palette.isDark) Color(0xFF0F172A) else Color(0xFFF3E8FF))
                            .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
                            .padding(8.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (r in 0 until board.rows) {
                                Row(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    for (c in 0 until board.cols) {
                                        val idx = r * board.cols + c
                                        val iconIdx = board.cells[idx]
                                        val isSel = selectedIdx == idx
                                        val isHint = hintPair?.let { it.first == idx || it.second == idx } == true

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .graphicsLayer {
                                                    val s = if (isSel) selScale else 1f
                                                    scaleX = s
                                                    scaleY = s
                                                }
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    when {
                                                        iconIdx < 0 -> Color.Transparent
                                                        isSel -> palette.accentPrimary.copy(alpha = 0.55f)
                                                        isHint -> Color(0x66FBBF24)
                                                        else -> palette.surfaceGlass
                                                    }
                                                )
                                                .border(
                                                    width = if (isSel || isHint) 2.dp else if (iconIdx >= 0) 1.dp else 0.dp,
                                                    color = when {
                                                        isSel -> Color.White
                                                        isHint -> Color(0xFFFDE047)
                                                        iconIdx >= 0 -> palette.surfaceBorder
                                                        else -> Color.Transparent
                                                    },
                                                    shape = RoundedCornerShape(8.dp)
                                                )
                                                .clickable(enabled = iconIdx >= 0) { onTileClick(idx) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (iconIdx >= 0) {
                                                val iconSp = when {
                                                    windowInfo.isTablet -> if (board.cols >= 8) 24.sp else 30.sp
                                                    board.cols >= 8 -> 17.sp
                                                    board.cols <= 4 -> 28.sp
                                                    else -> 21.sp
                                                }
                                                Text(text = LINK_ICONS[iconIdx % LINK_ICONS.size], fontSize = iconSp)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        val beam = activeBeam
                        if (beam != null && beam.size >= 2) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val cellW = size.width / board.cols
                                val cellH = size.height / board.rows
                                fun toOffset(rc: Pair<Int, Int>): Offset {
                                    val cx = (rc.second - 1 + 0.5f) * cellW
                                    val cy = (rc.first - 1 + 0.5f) * cellH
                                    return Offset(cx.coerceIn(2f, size.width - 2f), cy.coerceIn(2f, size.height - 2f))
                                }
                                val path = Path().apply {
                                    val p0 = toOffset(beam.first())
                                    moveTo(p0.x, p0.y)
                                    for (k in 1 until beam.size) {
                                        val pk = toOffset(beam[k])
                                        lineTo(pk.x, pk.y)
                                    }
                                }
                                drawPath(path, Color(0x8838BDF8), style = Stroke(14f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                drawPath(path, Color(0xFFFDE047), style = Stroke(6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                        BoardJuiceBurstOverlay(bursts = bursts)
                        FloatingCalloutOverlay(callout = callout)
                    }
                }
            },
            controlsContent = {
                if (!isTutorial) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ErgonomicActionButton("💡 提示一对", palette, windowInfo, Modifier.weight(1f)) {
                            hintPair = LinkLinkEngine.findHintPair(board)
                            audio.playSelect()
                        }
                        ErgonomicActionButton("🔀 重排图案", palette, windowInfo, Modifier.weight(1f)) {
                            board = LinkLinkEngine.shuffleRemaining(board)
                            selectedIdx = null
                            hintPair = null
                            audio.playUndo()
                        }
                    }
                    ErgonomicActionButton(
                        text = "☰ 自由选关（最新：第 $latestStage 关）",
                        palette = palette,
                        windowInfo = windowInfo,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showLevelPicker = true }
                    )
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🍓 水果连连看",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseLink(snapPrompt.payload)?.let { s ->
                    stage = s.lvl
                    score = s.score
                    timeLeftSec = s.timeLeft
                    board = s.board
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                storage.clearSnapshot(gameId)
                score = 0
                startStage(latestStage)
            }
        )
    }

    if (showLevelPicker) {
        SharedLevelPickerSheet(
            title = "水果连连看",
            currentPlayingLevel = stage,
            latestProgressLevel = latestStage,
            clearedLevels = clearedStages,
            totalSelectableLevels = 50,
            palette = palette,
            badgeForLevel = { lvl -> LinkLinkEngine.stageSpecFor(lvl).badge },
            onSelectLevel = { lvl -> startStage(lvl) },
            onDismiss = { showLevelPicker = false }
        )
    }

    if (showWin) {
        val nextSpec = LinkLinkEngine.stageSpecFor(stage + 1)
        val previewNext = buildString {
            append("下一关：${nextSpec.rows}×${nextSpec.cols} · ${nextSpec.distinctTypes}种图案")
            if (nextSpec.gravityDrop) append(" · 重力下落")
            if (nextSpec.timeLimitSec > 0) append(" · 限时${nextSpec.timeLimitSec}秒")
        }
        SharedGameResultDialog(
            emoji = if (isTutorial) "🎓" else "⚡",
            title = if (isTutorial) "连连看教程通关！" else "第 $stage 关全部消除！",
            message = if (isTutorial) "掌握两折连线规则啦！随着关卡推进还会解锁重力下落与限时挑战！"
            else "当前总分：$score\n$previewNext",
            primaryLabel = if (isTutorial) "开始第 $latestStage 关 →" else "挑战第 ${stage + 1} 关 →",
            palette = palette,
            onPrimary = {
                if (isTutorial) { score = 0; startStage(latestStage) }
                else startStage(stage + 1)
            }
        )
    }

    if (showTimeout) {
        SharedGameResultDialog(
            emoji = "⏱️",
            title = "时间到啦！",
            message = "第 $stage 关限时挑战差一点就成功啦，再试一次！",
            primaryLabel = "重新挑战本关",
            palette = palette,
            onPrimary = { startStage(stage) }
        )
    }
}
