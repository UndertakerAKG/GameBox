package com.watersort.game.games.match3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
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
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

data class GemSpec(
    val emoji: String,
    val start: Color,
    val end: Color
)

val GEM_SPECS = listOf(
    GemSpec("💎", Color(0xFF38BDF8), Color(0xFF0284C7)),
    GemSpec("❤️", Color(0xFFFB7185), Color(0xFFE11D48)),
    GemSpec("🍀", Color(0xFF4ADE80), Color(0xFF16A34A)),
    GemSpec("⭐", Color(0xFFFACC15), Color(0xFFD97706)),
    GemSpec("🔮", Color(0xFFC084FC), Color(0xFF7E22CE)),
    GemSpec("🔶", Color(0xFFFB923C), Color(0xFFEA580C)),
    GemSpec("🦋", Color(0xFF2DD4BF), Color(0xFF0F766E))
)

data class Match3StageSpec(
    val level: Int,
    val size: Int,
    val gemTypes: Int,
    val moves: Int,
    val targetScore: Int,
    val stonePositions: Set<Int>,
    val badge: String?
)

data class Match3SwapResult(
    val valid: Boolean,
    val board: List<Int>,
    val gainedScore: Int,
    val cascades: Int
)

/**
 * Single animated gravity-collapse step result, preserving exact per-cell drop distances
 * so gems smoothly fall from their previous rows (or from above the board for newly spawned gems).
 */
data class Match3CollapseStep(
    val nextBoard: List<Int>,
    val fallRowsByIndex: Map<Int, Float>
)

object Match3Engine {
    const val SIZE = 7
    const val STONE = -2
    const val EMPTY = -1

    fun stageSpecFor(level: Int): Match3StageSpec {
        val lvl = level.coerceAtLeast(1)
        return when {
            lvl <= 2 -> Match3StageSpec(lvl, 7, 5, 22, 480 + (lvl - 1) * 260, emptySet(), null)
            lvl <= 5 -> Match3StageSpec(lvl, 7, 6, 20, 950 + (lvl - 3) * 300, emptySet(), null)
            lvl <= 9 -> {
                val stones = if (lvl <= 7) setOf(2 * 8 + 2, 5 * 8 + 5)
                else setOf(2 * 8 + 2, 2 * 8 + 5, 5 * 8 + 2, 5 * 8 + 5)
                Match3StageSpec(lvl, 8, 6, 21, 1850 + (lvl - 6) * 350, stones, "石块")
            }
            lvl <= 15 -> {
                val stones = setOf(2 * 8 + 2, 2 * 8 + 5, 5 * 8 + 2, 5 * 8 + 5)
                Match3StageSpec(lvl, 8, 7, 20, 3000 + (lvl - 10) * 380, stones, "7色")
            }
            else -> {
                val stones = setOf(1 * 8 + 3, 1 * 8 + 4, 3 * 8 + 2, 3 * 8 + 5, 6 * 8 + 3, 6 * 8 + 4)
                Match3StageSpec(lvl, 8, 7, 19, 5100 + (lvl - 16) * 420, stones, "大师")
            }
        }
    }

    fun createBoard(
        size: Int = SIZE,
        gemTypes: Int = 6,
        stones: Set<Int> = emptySet(),
        random: Random = Random.Default
    ): List<Int> {
        val types = gemTypes.coerceIn(4, GEM_SPECS.size)
        val board = MutableList(size * size) { 0 }
        for (r in 0 until size) {
            for (c in 0 until size) {
                val idx = r * size + c
                if (idx in stones) {
                    board[idx] = STONE
                    continue
                }
                var gem: Int
                var guard = 0
                do {
                    gem = random.nextInt(types)
                    guard++
                } while (
                    guard < 30 && (
                        (c >= 2 && board[r * size + c - 1] == gem && board[r * size + c - 2] == gem) ||
                            (r >= 2 && board[(r - 1) * size + c] == gem && board[(r - 2) * size + c] == gem)
                        )
                )
                board[idx] = gem
            }
        }
        return if (findHintSwap(board, size) != null) board else createBoard(size, types, stones, Random(random.nextLong()))
    }

    fun createTutorialBoard(): List<Int> {
        val b = createBoard(7, 6, emptySet(), Random(77)).toMutableList()
        b[2 * 7 + 2] = 0
        b[4 * 7 + 2] = 0
        b[3 * 7 + 2] = 3
        b[3 * 7 + 3] = 0
        b[1 * 7 + 2] = 1
        b[5 * 7 + 2] = 2
        b[3 * 7 + 1] = 4
        b[3 * 7 + 4] = 5
        b[2 * 7 + 3] = 2
        b[4 * 7 + 3] = 4
        return b
    }

    fun areAdjacent(a: Int, b: Int, size: Int = SIZE): Boolean {
        val r1 = a / size; val c1 = a % size
        val r2 = b / size; val c2 = b % size
        return abs(r1 - r2) + abs(c1 - c2) == 1
    }

    fun findMatches(board: List<Int>, size: Int = SIZE): Set<Int> {
        val matched = HashSet<Int>()
        for (r in 0 until size) {
            var run = 1
            for (c in 1 until size) {
                val cur = board[r * size + c]
                val prev = board[r * size + c - 1]
                if (cur >= 0 && cur == prev) run++
                else {
                    if (run >= 3) for (k in c - run until c) matched.add(r * size + k)
                    run = 1
                }
            }
            if (run >= 3) for (k in size - run until size) matched.add(r * size + k)
        }
        for (c in 0 until size) {
            var run = 1
            for (r in 1 until size) {
                val cur = board[r * size + c]
                val prev = board[(r - 1) * size + c]
                if (cur >= 0 && cur == prev) run++
                else {
                    if (run >= 3) for (k in r - run until r) matched.add(k * size + c)
                    run = 1
                }
            }
            if (run >= 3) for (k in size - run until size) matched.add(k * size + c)
        }
        return matched
    }

    /**
     * Performs ONE gravity collapse + top refill pass after removing [matches],
     * returning the updated board AND exact per-cell fall distances for smooth animation!
     */
    fun collapseStep(
        board: List<Int>,
        matches: Set<Int>,
        size: Int,
        gemTypes: Int,
        random: Random = Random.Default
    ): Match3CollapseStep {
        val next = board.toMutableList()
        val fallMap = HashMap<Int, Float>()
        val types = gemTypes.coerceIn(4, GEM_SPECS.size)

        for (m in matches) next[m] = EMPTY

        for (c in 0 until size) {
            val survivors = ArrayDeque<Pair<Int, Int>>() // (gemType, originalRow)
            for (r in size - 1 downTo 0) {
                val v = next[r * size + c]
                if (v >= 0) survivors.addLast(v to r)
            }
            var spawnOffset = 1
            for (r in size - 1 downTo 0) {
                val idx = r * size + c
                if (next[idx] == STONE) continue
                if (survivors.isNotEmpty()) {
                    val (gem, oldR) = survivors.removeFirst()
                    next[idx] = gem
                    val dist = (r - oldR).toFloat()
                    if (dist > 0f) fallMap[idx] = dist
                } else {
                    next[idx] = random.nextInt(types)
                    fallMap[idx] = (r + spawnOffset).toFloat()
                    spawnOffset++
                }
            }
        }
        return Match3CollapseStep(next, fallMap)
    }

    fun trySwap(
        board: List<Int>,
        a: Int,
        b: Int,
        size: Int = SIZE,
        gemTypes: Int = 6,
        random: Random = Random.Default
    ): Match3SwapResult {
        if (board[a] == STONE || board[b] == STONE) return Match3SwapResult(false, board, 0, 0)
        if (!areAdjacent(a, b, size)) return Match3SwapResult(false, board, 0, 0)
        var cur = board.toMutableList()
        val tmp = cur[a]; cur[a] = cur[b]; cur[b] = tmp

        var matches = findMatches(cur, size)
        if (matches.isEmpty()) return Match3SwapResult(false, board, 0, 0)

        var totalScore = 0
        var cascades = 0
        val types = gemTypes.coerceIn(4, GEM_SPECS.size)

        while (matches.isNotEmpty()) {
            cascades++
            totalScore += matches.size * 25 * cascades
            cur = collapseStep(cur, matches, size, types, random).nextBoard.toMutableList()
            matches = findMatches(cur, size)
        }

        val stones = cur.indices.filter { cur[it] == STONE }.toSet()
        val finalBoard = if (findHintSwap(cur, size) != null) cur else createBoard(size, types, stones, random)
        return Match3SwapResult(true, finalBoard, totalScore, cascades)
    }

    fun findHintSwap(board: List<Int>, size: Int = SIZE): Pair<Int, Int>? {
        val temp = board.toMutableList()
        for (r in 0 until size) {
            for (c in 0 until size) {
                val i = r * size + c
                if (temp[i] == STONE) continue
                val right = if (c + 1 < size) r * size + c + 1 else -1
                if (right >= 0 && temp[right] != STONE) {
                    val t = temp[i]; temp[i] = temp[right]; temp[right] = t
                    val ok = findMatches(temp, size).isNotEmpty()
                    temp[right] = temp[i]; temp[i] = t
                    if (ok) return i to right
                }
                val down = if (r + 1 < size) (r + 1) * size + c else -1
                if (down >= 0 && temp[down] != STONE) {
                    val t = temp[i]; temp[i] = temp[down]; temp[down] = t
                    val ok = findMatches(temp, size).isNotEmpty()
                    temp[down] = temp[i]; temp[i] = t
                    if (ok) return i to down
                }
            }
        }
        return null
    }
}

@Composable
fun Match3GameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_MATCH3
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    var latestStage by remember { mutableIntStateOf(storage.getLatestProgressStage(gameId, 1)) }
    var clearedStages by remember { mutableStateOf(storage.getClearedStages(gameId)) }

    data class M3Snap(val stage: Int, val size: Int, val score: Int, val movesLeft: Int, val target: Int, val board: List<Int>)

    fun serializeM3(st: Int, sz: Int, sc: Int, mv: Int, tgt: Int, b: List<Int>): String {
        return "$st|$sz|$sc|$mv|$tgt|${b.joinToString(",")}"
    }

    fun parseM3(payload: String): M3Snap? {
        return try {
            val p = payload.split("|")
            if (p.size == 5 && p[4].length == 49) {
                val b = p[4].map { it.digitToIntOrNull() ?: 0 }
                val mv = p[2].toInt(); val sc = p[1].toInt(); val tgt = p[3].toInt()
                return if (mv <= 0 || sc >= tgt) null else M3Snap(p[0].toInt(), 7, sc, mv, tgt, b)
            }
            if (p.size < 6) return null
            val st = p[0].toInt(); val sz = p[1].toInt(); val sc = p[2].toInt(); val mv = p[3].toInt(); val tgt = p[4].toInt()
            val b = p[5].split(",").map { it.toInt() }
            if (b.size != sz * sz || mv <= 0 || sc >= tgt) null else M3Snap(st, sz, sc, mv, tgt, b)
        } catch (_: Throwable) { null }
    }

    fun buildFreshSnap(lvl: Int): M3Snap {
        val spec = Match3Engine.stageSpecFor(lvl)
        return M3Snap(spec.level, spec.size, 0, spec.moves, spec.targetScore, Match3Engine.createBoard(spec.size, spec.gemTypes, spec.stonePositions))
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initSnap = remember {
        when {
            isTutorial -> M3Snap(1, 7, 0, 10, 50, Match3Engine.createTutorialBoard())
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME -> parseM3(savedSnap.payload) ?: buildFreshSnap(latestStage)
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                buildFreshSnap(latestStage)
            }
        }
    }

    var stage by remember { mutableIntStateOf(initSnap.stage) }
    var boardSize by remember { mutableIntStateOf(initSnap.size) }
    var board by remember { mutableStateOf(initSnap.board) }
    var selectedIdx by remember { mutableStateOf<Int?>(null) }
    var hintPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var score by remember { mutableIntStateOf(initSnap.score) }
    var movesLeft by remember { mutableIntStateOf(initSnap.movesLeft) }
    var targetScore by remember { mutableIntStateOf(initSnap.target) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }
    var showWin by remember { mutableStateOf(false) }
    var showFail by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showLevelPicker by remember { mutableStateOf(false) }

    // ---- Multi-Phase Fluid Animation States ----
    val scope = rememberCoroutineScope()
    var isAnimating by remember { mutableStateOf(false) }
    var swapPair by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    val swapProgress = remember { Animatable(0f) }

    var poppingCells by remember { mutableStateOf<Set<Int>>(emptySet()) }
    val popProgress = remember { Animatable(0f) }

    var fallDistances by remember { mutableStateOf<Map<Int, Float>>(emptyMap()) }
    val fallProgress = remember { Animatable(0f) }

    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }

    val stageSpec = remember(stage) { Match3Engine.stageSpecFor(stage) }
    val animatedScore by animateIntAsState(targetValue = score, animationSpec = tween(320), label = "m3Score")
    val animatedProgress by animateFloatAsState(
        targetValue = (score.toFloat() / targetScore.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(360),
        label = "m3Progress"
    )

    // Subtle idle breathing pulse for selected / hinted gem
    val idleTransition = rememberInfiniteTransition(label = "gemIdle")
    val selectPulse by idleTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(tween(420, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "selPulse"
    )
    val selectWobble by idleTransition.animateFloat(
        initialValue = -4.5f,
        targetValue = 4.5f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "selWobble"
    )

    fun startStage(lvl: Int) {
        val snap = buildFreshSnap(lvl.coerceAtLeast(1))
        isTutorial = false
        stage = snap.stage
        boardSize = snap.size
        board = snap.board
        selectedIdx = null
        hintPair = null
        score = 0
        movesLeft = snap.movesLeft
        targetScore = snap.target
        bursts = emptyList()
        callout = null
        isAnimating = false
        swapPair = null
        poppingCells = emptySet()
        fallDistances = emptyMap()
        showWin = false
        showFail = false
    }

    fun startTutorial() {
        isTutorial = true
        boardSize = 7
        board = Match3Engine.createTutorialBoard()
        selectedIdx = null
        hintPair = (3 * 7 + 2) to (3 * 7 + 3)
        score = 0
        movesLeft = 10
        targetScore = 50
        bursts = emptyList()
        callout = null
        isAnimating = false
        showWin = false
        showFail = false
    }

    /**
     * Multi-phase fluid coroutine pipeline:
     * 1) Smooth Swap Glide (or Bounce-Back if invalid)
     * 2) Pop & Sparkle Burst + Floating Combo Callout
     * 3) Gravity Drop & Top Refill with smooth easing
     * 4) Automatic Cascade Loop until board settles!
     */
    fun triggerAnimatedSwap(a: Int, b: Int) {
        if (isAnimating || showWin || showFail || pendingResume != null) return
        if (a !in board.indices || b !in board.indices) return
        if (board[a] == Match3Engine.STONE || board[b] == Match3Engine.STONE) {
            audio.playInvalid()
            return
        }
        if (!Match3Engine.areAdjacent(a, b, boardSize)) return

        isAnimating = true
        selectedIdx = null
        hintPair = null

        scope.launch {
            try {
                // Phase 1: Slide gems smoothly across each other
                swapPair = a to b
                swapProgress.snapTo(0f)
                swapProgress.animateTo(1f, animationSpec = tween(175, easing = FastOutSlowInEasing))

                // Apply logical swap
                val swapped = board.toMutableList()
                val tmp = swapped[a]; swapped[a] = swapped[b]; swapped[b] = tmp
                val firstMatches = Match3Engine.findMatches(swapped, boardSize)

                if (firstMatches.isEmpty()) {
                    // Invalid swap -> Elastic Bounce-Back!
                    audio.playInvalid()
                    swapProgress.animateTo(0f, animationSpec = tween(165, easing = FastOutSlowInEasing))
                    swapPair = null
                    return@launch
                }

                // Commit swapped positions seamlessly
                board = swapped
                swapPair = null
                swapProgress.snapTo(0f)

                var curBoard: List<Int> = swapped
                var matches = firstMatches
                var cascades = 0
                var runningScore = score
                val gemTypes = if (isTutorial) 6 else stageSpec.gemTypes

                // Phase 2 & 3: Sequential Cascade Loop!
                while (matches.isNotEmpty()) {
                    cascades++
                    val gained = matches.size * 25 * cascades
                    runningScore += gained
                    score = runningScore
                    audio.playMerge(cascades + 2)

                    // Trigger particle bursts at every matched cell!
                    val newBursts = matches.map { idx ->
                        val r = idx / boardSize
                        val c = idx % boardSize
                        val gIdx = curBoard[idx].coerceIn(0, GEM_SPECS.lastIndex)
                        JuiceBurstEvent(
                            id = ++fxCounter,
                            normX = (c + 0.5f) / boardSize,
                            normY = (r + 0.5f) / boardSize,
                            color = GEM_SPECS[gIdx].start,
                            particleCount = if (cascades >= 2) 14 else 10
                        )
                    }
                    bursts = newBursts

                    val calloutLabel = when {
                        cascades >= 4 -> "🌟 超级 ${cascades}连消! +$gained"
                        cascades == 3 -> "💥 3连消! +$gained"
                        cascades == 2 -> "🔥 2连消! +$gained"
                        matches.size >= 5 -> "✨ 5连绝杀! +$gained"
                        matches.size == 4 -> "⚡ 4连爆破! +$gained"
                        else -> "+$gained"
                    }
                    callout = FloatingCallout(
                        id = ++fxCounter,
                        text = calloutLabel,
                        color = if (cascades >= 2) Color(0xFFFFD166) else Color.White
                    )

                    // Phase 2: Pop-up and shrink-out matched gems
                    poppingCells = matches
                    popProgress.snapTo(0f)
                    popProgress.animateTo(1f, animationSpec = tween(210, easing = FastOutSlowInEasing))
                    poppingCells = emptySet()

                    // Phase 3: Compute gravity collapse & animate smooth vertical falling!
                    val step = Match3Engine.collapseStep(curBoard, matches, boardSize, gemTypes)
                    curBoard = step.nextBoard
                    board = curBoard
                    fallDistances = step.fallRowsByIndex
                    fallProgress.snapTo(1f)
                    fallProgress.animateTo(0f, animationSpec = tween(240, easing = FastOutSlowInEasing))
                    fallDistances = emptyMap()

                    matches = Match3Engine.findMatches(curBoard, boardSize)
                }

                // Ensure at least one valid move remains (auto-reshuffle if deadlocked)
                if (Match3Engine.findHintSwap(curBoard, boardSize) == null) {
                    val stones = curBoard.indices.filter { curBoard[it] == Match3Engine.STONE }.toSet()
                    curBoard = Match3Engine.createBoard(boardSize, gemTypes, stones)
                    board = curBoard
                    callout = FloatingCallout(++fxCounter, "🔀 自动重排棋盘", Color(0xFF38BDF8))
                }

                val nextMoves = (movesLeft - 1).coerceAtLeast(0)
                movesLeft = nextMoves

                if (isTutorial) {
                    storage.markTutorialDone(gameId)
                    audio.playVictory()
                    showWin = true
                } else {
                    if (runningScore > bestScore) {
                        bestScore = runningScore
                        storage.saveBestScore(gameId, bestScore)
                    }
                    if (runningScore >= targetScore) {
                        storage.clearSnapshot(gameId)
                        storage.incrementWins(gameId)
                        clearedStages = storage.markStageCleared(gameId, stage)
                        latestStage = storage.advanceLatestProgress(gameId, stage + 1)
                        audio.playVictory()
                        showWin = true
                    } else if (nextMoves <= 0) {
                        storage.clearSnapshot(gameId)
                        audio.playGameOver()
                        showFail = true
                    } else {
                        storage.saveSnapshot(
                            gameId = gameId,
                            summary = "第 $stage 关 · $runningScore/$targetScore 分 · 剩 $nextMoves 步",
                            payload = serializeM3(stage, boardSize, runningScore, nextMoves, targetScore, curBoard)
                        )
                    }
                }
            } finally {
                swapPair = null
                poppingCells = emptySet()
                fallDistances = emptyMap()
                isAnimating = false
            }
        }
    }

    fun onGemTap(idx: Int) {
        if (isAnimating || showWin || showFail || pendingResume != null) return
        if (board[idx] == Match3Engine.STONE) {
            audio.playInvalid()
            return
        }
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
        if (!Match3Engine.areAdjacent(prev, idx, boardSize)) {
            selectedIdx = idx
            audio.playSelect()
            return
        }
        triggerAnimatedSwap(prev, idx)
    }

    val tutHint = if (isTutorial) (3 * 7 + 2) to (3 * 7 + 3) else hintPair
    val tutBanner = if (isTutorial && !showWin) {
        "直接滑动或点击中央两颗【金色边框】相邻宝石，欣赏丝滑连消动画！"
    } else null

    val subText = if (isTutorial) "三消连击教学" else buildString {
        append("第 $stage 关")
        if (stageSpec.badge != null) append("·${stageSpec.badge}")
        append(" · 剩 $movesLeft 步")
    }

    MiniGameScaffold(
        game = MiniGameCatalog.match3Game,
        palette = palette,
        subtitle = subText,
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
                FitAspectBox(aspectRatio = 1f, modifier = Modifier.fillMaxSize()) {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (palette.isDark) Color(0xFF0F172A) else Color(0xFFE0F2FE))
                            .border(1.5.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
                            .padding(6.dp)
                            .clipToBounds()
                    ) {
                        val cellW = maxWidth / boardSize
                        val cellH = maxHeight / boardSize
                        val gemSp = if (windowInfo.isTablet) 26.sp else if (boardSize >= 8) 18.sp else 21.sp

                        // Gesture overlay supports BOTH direct finger swipe AND tap-tap!
                        var swipeStartIdx by remember { mutableIntStateOf(-1) }
                        var swipeDone by remember { mutableStateOf(false) }
                        var accumX by remember { mutableIntStateOf(0) }
                        var accumY by remember { mutableIntStateOf(0) }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(boardSize, isAnimating, showWin, showFail) {
                                    detectTapGestures { offset ->
                                        val c = ((offset.x / size.width) * boardSize).toInt().coerceIn(0, boardSize - 1)
                                        val r = ((offset.y / size.height) * boardSize).toInt().coerceIn(0, boardSize - 1)
                                        onGemTap(r * boardSize + c)
                                    }
                                }
                                .pointerInput(boardSize, isAnimating, showWin, showFail) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            val c = ((offset.x / size.width) * boardSize).toInt().coerceIn(0, boardSize - 1)
                                            val r = ((offset.y / size.height) * boardSize).toInt().coerceIn(0, boardSize - 1)
                                            swipeStartIdx = r * boardSize + c
                                            swipeDone = false
                                            accumX = 0
                                            accumY = 0
                                        },
                                        onDrag = { _, d ->
                                            if (swipeDone || swipeStartIdx < 0) return@detectDragGestures
                                            accumX += d.x.toInt()
                                            accumY += d.y.toInt()
                                            if (abs(accumX) > 26 || abs(accumY) > 26) {
                                                swipeDone = true
                                                val r = swipeStartIdx / boardSize
                                                val c = swipeStartIdx % boardSize
                                                val targetR = r + if (abs(accumY) > abs(accumX)) (if (accumY > 0) 1 else -1) else 0
                                                val targetC = c + if (abs(accumX) >= abs(accumY)) (if (accumX > 0) 1 else -1) else 0
                                                if (targetR in 0 until boardSize && targetC in 0 until boardSize) {
                                                    triggerAnimatedSwap(swipeStartIdx, targetR * boardSize + targetC)
                                                }
                                            }
                                        }
                                    )
                                }
                        ) {
                            // Subtle slot grid background
                            for (r in 0 until boardSize) {
                                for (c in 0 until boardSize) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = cellW * c, y = cellH * r)
                                            .size(width = cellW, height = cellH)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White.copy(alpha = if ((r + c) % 2 == 0) 0.05f else 0.02f))
                                    )
                                }
                            }

                            // Animated Gem Tiles
                            for (idx in board.indices) {
                                val r = idx / boardSize
                                val c = idx % boardSize
                                val v = board[idx]
                                if (v == Match3Engine.EMPTY) continue

                                // Compute smooth swap translation
                                val sp = swapPair
                                var extraOffsetX = 0f
                                var extraOffsetY = 0f
                                if (sp != null) {
                                    val (a, b) = sp
                                    val dr = (b / boardSize - a / boardSize).toFloat()
                                    val dc = (b % boardSize - a % boardSize).toFloat()
                                    if (idx == a) {
                                        extraOffsetX = dc * swapProgress.value
                                        extraOffsetY = dr * swapProgress.value
                                    } else if (idx == b) {
                                        extraOffsetX = -dc * swapProgress.value
                                        extraOffsetY = -dr * swapProgress.value
                                    }
                                }

                                // Compute smooth vertical gravity fall offset
                                val fallDist = fallDistances[idx] ?: 0f
                                val fallOffsetY = -fallDist * fallProgress.value

                                // Compute pop scale & alpha
                                val isPopping = idx in poppingCells
                                val isSel = selectedIdx == idx
                                val isHint = tutHint?.let { it.first == idx || it.second == idx } == true

                                val tileScale = when {
                                    isPopping -> {
                                        val p = popProgress.value
                                        if (p < 0.35f) 1f + (p / 0.35f) * 0.24f
                                        else (1.24f * (1f - (p - 0.35f) / 0.65f)).coerceAtLeast(0f)
                                    }
                                    isSel -> selectPulse
                                    isHint -> 1.04f
                                    else -> 1f
                                }
                                val tileAlpha = if (isPopping) (1f - popProgress.value * 0.9f).coerceIn(0f, 1f) else 1f
                                val tileRot = when {
                                    isPopping -> popProgress.value * 24f
                                    isSel -> selectWobble
                                    else -> 0f
                                }

                                Box(
                                    modifier = Modifier
                                        .offset {
                                            IntOffset(
                                                x = ((c + extraOffsetX) * cellW.toPx()).roundToInt(),
                                                y = ((r + extraOffsetY + fallOffsetY) * cellH.toPx()).roundToInt()
                                            )
                                        }
                                        .size(width = cellW, height = cellH)
                                        .padding(2.5.dp)
                                        .graphicsLayer {
                                            scaleX = tileScale
                                            scaleY = tileScale
                                            alpha = tileAlpha
                                            rotationZ = tileRot
                                        }
                                        .clip(RoundedCornerShape(11.dp))
                                        .then(
                                            if (v == Match3Engine.STONE) {
                                                Modifier
                                                    .background(Color(0xFF475569))
                                                    .border(1.5.dp, Color(0xFF94A3B8), RoundedCornerShape(11.dp))
                                            } else {
                                                val gem = GEM_SPECS[v.coerceIn(0, GEM_SPECS.lastIndex)]
                                                Modifier
                                                    .background(
                                                        if (isPopping && popProgress.value < 0.35f) {
                                                            Brush.linearGradient(listOf(Color.White, gem.start))
                                                        } else {
                                                            Brush.linearGradient(listOf(gem.start, gem.end))
                                                        }
                                                    )
                                                    .border(
                                                        width = if (isSel || isHint) 2.5.dp else 1.dp,
                                                        color = when {
                                                            isSel -> Color.White
                                                            isHint -> Color(0xFFFDE047)
                                                            else -> Color.White.copy(alpha = 0.28f)
                                                        },
                                                        shape = RoundedCornerShape(11.dp)
                                                    )
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (v == Match3Engine.STONE) "🪨" else GEM_SPECS[v.coerceIn(0, GEM_SPECS.lastIndex)].emoji,
                                        fontSize = gemSp
                                    )
                                }
                            }

                            // Particle Bursts + Floating Combo Callouts
                            BoardJuiceBurstOverlay(bursts = bursts)
                            FloatingCalloutOverlay(callout = callout)
                        }
                    }
                }
            },
            controlsContent = {
                if (!isTutorial) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "目标：$animatedScore / $targetScore",
                                fontSize = windowInfo.actionFontSize,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "最高 $bestScore",
                                fontSize = windowInfo.chipFontSize,
                                fontWeight = FontWeight.Bold,
                                color = palette.accentPrimary
                            )
                        }
                        // Smooth animated progress bar!
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.surfaceGlass)
                                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(6.dp))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(animatedProgress)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF4ADE80))))
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ErgonomicActionButton("💡 提示一步", palette, windowInfo, Modifier.weight(1f), enabled = !isAnimating) {
                            hintPair = Match3Engine.findHintSwap(board, boardSize)
                            audio.playSelect()
                        }
                        ErgonomicActionButton("☰ 自由选关", palette, windowInfo, Modifier.weight(1f), enabled = !isAnimating) {
                            showLevelPicker = true
                        }
                    }
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "💎 宝石消消乐",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseM3(snapPrompt.payload)?.let { s ->
                    stage = s.stage; boardSize = s.size; score = s.score
                    movesLeft = s.movesLeft; targetScore = s.target; board = s.board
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
            title = "宝石消消乐",
            currentPlayingLevel = stage,
            latestProgressLevel = latestStage,
            clearedLevels = clearedStages,
            totalSelectableLevels = 50,
            palette = palette,
            badgeForLevel = { lvl -> Match3Engine.stageSpecFor(lvl).badge },
            onSelectLevel = { lvl -> startStage(lvl) },
            onDismiss = { showLevelPicker = false }
        )
    }

    if (showWin) {
        val nextSpec = Match3Engine.stageSpecFor(stage + 1)
        val previewNext = buildString {
            append("下一关：${nextSpec.size}×${nextSpec.size} · ${nextSpec.gemTypes}色宝石 · 目标${nextSpec.targetScore}分")
            if (nextSpec.stonePositions.isNotEmpty()) append(" · ${nextSpec.stonePositions.size}块石障")
        }
        SharedGameResultDialog(
            emoji = if (isTutorial) "🎓" else "💎",
            title = if (isTutorial) "消消乐教程完成！" else "第 $stage 关目标达成！",
            message = if (isTutorial) "漂亮的三连消！后续关卡将解锁更大棋盘、石块障碍与 7 色宝石！"
            else "本关得分：$score（剩余 $movesLeft 步）\n$previewNext",
            primaryLabel = if (isTutorial) "开始第 $latestStage 关 →" else "挑战第 ${stage + 1} 关 →",
            palette = palette,
            onPrimary = { if (isTutorial) startStage(latestStage) else startStage(stage + 1) }
        )
    }

    if (showFail) {
        SharedGameResultDialog(
            emoji = "💫",
            title = "步数用完啦！",
            message = "本关得分 $score / $targetScore，差一点点就过关啦！",
            primaryLabel = "重新挑战本关",
            palette = palette,
            onPrimary = { startStage(stage) }
        )
    }
}
