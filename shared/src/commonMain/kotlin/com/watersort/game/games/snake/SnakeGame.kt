package com.watersort.game.games.snake

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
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
import com.watersort.game.hub.GlassChipButton
import com.watersort.game.hub.JuiceBurstEvent
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResponsiveGameLayout
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.hub.SharedGameResultDialog
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.random.Random

enum class SnakeDir(val dx: Int, val dy: Int) {
    UP(0, -1), DOWN(0, 1), LEFT(-1, 0), RIGHT(1, 0);

    fun isOpposite(other: SnakeDir): Boolean = dx + other.dx == 0 && dy + other.dy == 0
}

data class SnakeState(
    val body: List<Pair<Int, Int>>,
    val dir: SnakeDir,
    val food: Pair<Int, Int>,
    val isGoldenFood: Boolean = false,
    val score: Int = 0,
    val applesEaten: Int = 0,
    val isGameOver: Boolean = false
)

object SnakeEngine {
    const val COLS = 16
    const val ROWS = 18

    fun createNew(tutorial: Boolean, random: Random = Random.Default): SnakeState {
        val startBody = listOf(6 to 9, 5 to 9, 4 to 9)
        val food = if (tutorial) 10 to 9 else spawnFood(startBody, random)
        return SnakeState(body = startBody, dir = SnakeDir.RIGHT, food = food)
    }

    fun step(
        state: SnakeState,
        nextDir: SnakeDir,
        wrapWalls: Boolean,
        random: Random = Random.Default
    ): Pair<SnakeState, Boolean> {
        if (state.isGameOver) return state to false
        val actualDir = if (nextDir.isOpposite(state.dir)) state.dir else nextDir
        val head = state.body.first()
        var nx = head.first + actualDir.dx
        var ny = head.second + actualDir.dy

        if (wrapWalls) {
            nx = (nx + COLS) % COLS
            ny = (ny + ROWS) % ROWS
        } else {
            if (nx !in 0 until COLS || ny !in 0 until ROWS) {
                return state.copy(isGameOver = true) to false
            }
        }

        val newHead = nx to ny
        val ate = newHead == state.food
        val checkBody = if (ate) state.body else state.body.dropLast(1)
        if (newHead in checkBody) return state.copy(isGameOver = true) to false

        val newBody = listOf(newHead) + checkBody
        return if (ate) {
            val pts = if (state.isGoldenFood) 30 else 10
            state.copy(
                body = newBody,
                dir = actualDir,
                food = spawnFood(newBody, random),
                isGoldenFood = random.nextFloat() < 0.2f,
                score = state.score + pts,
                applesEaten = state.applesEaten + 1
            ) to true
        } else {
            state.copy(body = newBody, dir = actualDir) to false
        }
    }

    private fun spawnFood(occupied: List<Pair<Int, Int>>, random: Random): Pair<Int, Int> {
        val occSet = occupied.toSet()
        val free = ArrayList<Pair<Int, Int>>()
        for (x in 0 until COLS) {
            for (y in 0 until ROWS) {
                val p = x to y
                if (p !in occSet) free.add(p)
            }
        }
        return if (free.isEmpty()) 0 to 0 else free[random.nextInt(free.size)]
    }
}

@Composable
fun SnakeGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_SNAKE
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }

    fun serializeSnake(st: SnakeState, wrap: Boolean): String {
        val bodyStr = st.body.joinToString(";") { "${it.first},${it.second}" }
        return "${if (wrap) 1 else 0}|${st.dir.ordinal}|${st.food.first},${st.food.second}|${if (st.isGoldenFood) 1 else 0}|${st.score}|${st.applesEaten}|$bodyStr"
    }

    fun parseSnake(payload: String): Pair<SnakeState, Boolean>? {
        return try {
            val p = payload.split("|")
            if (p.size < 7) return null
            val wrap = p[0] == "1"
            val dir = SnakeDir.entries[p[1].toInt().coerceIn(0, 3)]
            val f = p[2].split(",")
            val gold = p[3] == "1"
            val sc = p[4].toInt()
            val eaten = p[5].toInt()
            val body = p[6].split(";").map { seg ->
                val xy = seg.split(",")
                xy[0].toInt() to xy[1].toInt()
            }
            if (body.size < 3) null
            else SnakeState(body, dir, f[0].toInt() to f[1].toInt(), gold, sc, eaten, false) to wrap
        } catch (_: Throwable) { null }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initPair = remember {
        val defWrap = storage.getBoolean("snake_wrap", false)
        when {
            isTutorial -> SnakeEngine.createNew(true) to defWrap
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                parseSnake(savedSnap.payload) ?: (SnakeEngine.createNew(false) to defWrap)
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                SnakeEngine.createNew(false) to defWrap
            }
        }
    }

    var wrapWalls by remember { mutableStateOf(initPair.second) }
    var state by remember { mutableStateOf(initPair.first) }
    var queuedDir by remember { mutableStateOf(initPair.first.dir) }
    var paused by remember { mutableStateOf(false) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }
    var showTutorialWin by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }

    val applePulseAnim = rememberInfiniteTransition(label = "applePulse")
    val appleScale by applePulseAnim.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(tween(460, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "appleScale"
    )

    fun saveSnakeIfActive() {
        if (!isTutorial && !state.isGameOver && state.applesEaten > 0) {
            storage.saveSnapshot(
                gameId = gameId,
                summary = "得分 ${state.score} · 蛇身长度 ${state.body.size}",
                payload = serializeSnake(state, wrapWalls)
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose { saveSnakeIfActive() }
    }

    fun reset(tutorial: Boolean, wrap: Boolean = wrapWalls) {
        isTutorial = tutorial
        wrapWalls = wrap
        storage.putBoolean("snake_wrap", wrap)
        if (!tutorial) storage.clearSnapshot(gameId)
        state = SnakeEngine.createNew(tutorial)
        queuedDir = SnakeDir.RIGHT
        paused = false
        showTutorialWin = false
    }

    fun changeDir(dir: SnakeDir) {
        if (!dir.isOpposite(state.dir)) queuedDir = dir
    }

    LaunchedEffect(isTutorial, wrapWalls, paused, state.isGameOver, showTutorialWin, pendingResume) {
        while (!paused && !state.isGameOver && !showTutorialWin && pendingResume == null) {
            val baseSpeed = when (controlSizeTier) {
                ControlSizeTier.EXTRA_LARGE -> 240L
                ControlSizeTier.LARGE -> 215L
                else -> 175L
            }
            val tickMs = if (isTutorial) 230L else (baseSpeed - state.applesEaten * 3L).coerceAtLeast(95L)
            delay(tickMs)
            val prevFood = state.food
            val wasGolden = state.isGoldenFood
            val (next, ate) = SnakeEngine.step(state, queuedDir, wrapWalls || isTutorial)
            state = next
            if (ate) {
                audio.playMerge(if (wasGolden) 5 else 2)
                bursts = listOf(
                    JuiceBurstEvent(
                        ++fxCounter,
                        (prevFood.first + 0.5f) / SnakeEngine.COLS,
                        (prevFood.second + 0.5f) / SnakeEngine.ROWS,
                        if (wasGolden) Color(0xFFFACC15) else Color(0xFFEF4444),
                        14
                    )
                )
                callout = FloatingCallout(
                    ++fxCounter,
                    if (wasGolden) "🌟 +30" else "+10",
                    if (wasGolden) Color(0xFFFACC15) else Color(0xFFA3E635)
                )
                if (!isTutorial && next.score > bestScore) {
                    bestScore = next.score
                    storage.saveBestScore(gameId, bestScore)
                }
                if (isTutorial && next.applesEaten >= 2) {
                    storage.markTutorialDone(gameId)
                    audio.playVictory()
                    showTutorialWin = true
                }
            }
            if (next.isGameOver) {
                storage.clearSnapshot(gameId)
                audio.playGameOver()
            }
        }
    }

    val tutBanner = if (isTutorial && !showTutorialWin) {
        "滑动屏幕或点击大方向盘控制小蛇，吃掉 2 个苹果通关！（已吃 ${state.applesEaten}/2）"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.snakeGame,
        palette = palette,
        subtitle = if (isTutorial) "极速吞食教学" else "得分 ${state.score} · 最高 $bestScore",
        isTutorialMode = isTutorial,
        tutorialBannerText = tutBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onBackToHub = {
            saveSnakeIfActive()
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
        var dragX by remember { mutableIntStateOf(0) }
        var dragY by remember { mutableIntStateOf(0) }

        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(
                    aspectRatio = SnakeEngine.COLS.toFloat() / SnakeEngine.ROWS.toFloat(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(0xFF0E1B1A))
                            .border(2.dp, if (wrapWalls) Color(0xFF38BDF8) else Color(0xFF84CC16), RoundedCornerShape(18.dp))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { dragX = 0; dragY = 0 },
                                    onDrag = { _, d ->
                                        dragX += d.x.toInt()
                                        dragY += d.y.toInt()
                                        if (abs(dragX) > 28 || abs(dragY) > 28) {
                                            if (abs(dragX) > abs(dragY)) changeDir(if (dragX > 0) SnakeDir.RIGHT else SnakeDir.LEFT)
                                            else changeDir(if (dragY > 0) SnakeDir.DOWN else SnakeDir.UP)
                                            dragX = 0; dragY = 0
                                        }
                                    }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val cw = size.width / SnakeEngine.COLS
                            val ch = size.height / SnakeEngine.ROWS
                            for (r in 0 until SnakeEngine.ROWS) {
                                for (c in 0 until SnakeEngine.COLS) {
                                    if ((r + c) % 2 == 0) drawRect(Color(0x0DFFFFFF), Offset(c * cw, r * ch), Size(cw, ch))
                                }
                            }
                            val fx = (state.food.first + 0.5f) * cw
                            val fy = (state.food.second + 0.5f) * ch
                            val foodRad = minOf(cw, ch) * 0.42f * appleScale
                            drawCircle(
                                color = (if (state.isGoldenFood) Color(0xFFFACC15) else Color(0xFFEF4444)).copy(alpha = 0.25f),
                                radius = foodRad * 1.35f,
                                center = Offset(fx, fy)
                            )
                            drawCircle(if (state.isGoldenFood) Color(0xFFFACC15) else Color(0xFFEF4444), foodRad, Offset(fx, fy))
                            drawCircle(Color.White.copy(alpha = 0.55f), foodRad * 0.34f, Offset(fx - cw * 0.12f, fy - ch * 0.12f))

                            state.body.forEachIndexed { idx, (x, y) ->
                                val isHead = idx == 0
                                val frac = 1f - (idx.toFloat() / state.body.size.coerceAtLeast(1)) * 0.45f
                                val segColor = if (isHead) Color(0xFFA3E635) else Color(0xFF4ADE80).copy(alpha = frac)
                                drawRoundRect(
                                    color = segColor,
                                    topLeft = Offset(x * cw + 2f, y * ch + 2f),
                                    size = Size(cw - 4f, ch - 4f),
                                    cornerRadius = CornerRadius(if (isHead) cw * 0.35f else cw * 0.25f)
                                )
                                if (isHead) {
                                    val ex = state.dir.dx * cw * 0.16f
                                    val ey = state.dir.dy * ch * 0.16f
                                    drawCircle(Color(0xFF0F172A), cw * 0.10f, Offset(x * cw + cw * 0.35f + ex, y * ch + ch * 0.38f + ey))
                                    drawCircle(Color(0xFF0F172A), cw * 0.10f, Offset(x * cw + cw * 0.65f + ex, y * ch + ch * 0.38f + ey))
                                }
                            }
                        }
                        BoardJuiceBurstOverlay(bursts = bursts)
                        FloatingCalloutOverlay(callout = callout)
                    }
                }
            },
            controlsContent = {
                if (!isTutorial) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlassChipButton("🚧 撞墙", selected = !wrapWalls, palette = palette, modifier = Modifier.weight(1f), windowInfo = windowInfo) { reset(false, false) }
                        GlassChipButton("🌀 穿墙", selected = wrapWalls, palette = palette, modifier = Modifier.weight(1f), windowInfo = windowInfo) { reset(false, true) }
                        GlassChipButton(if (paused) "▶ 继续" else "⏸ 暂停", selected = paused, palette = palette, modifier = Modifier.weight(1f), windowInfo = windowInfo) { paused = !paused }
                    }
                }

                // Senior-Friendly Chunky Cross D-Pad!
                ErgonomicCrossDPad(
                    palette = palette,
                    windowInfo = windowInfo,
                    onUp = { changeDir(SnakeDir.UP) },
                    onDown = { changeDir(SnakeDir.DOWN) },
                    onLeft = { changeDir(SnakeDir.LEFT) },
                    onRight = { changeDir(SnakeDir.RIGHT) }
                )
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🐍 贪吃蛇大作战",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseSnake(snapPrompt.payload)?.let { (st, wrap) ->
                    state = st
                    queuedDir = st.dir
                    wrapWalls = wrap
                }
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
            title = "贪吃蛇教程通关！",
            message = "滑屏和大方向盘都能轻松控制方向！金苹果可加 30 分，开始挑战高分吧！",
            primaryLabel = "开始正式游戏 →",
            palette = palette,
            onPrimary = { reset(false) }
        )
    }

    if (state.isGameOver && !isTutorial) {
        SharedGameResultDialog(
            emoji = "🐍",
            title = "撞到啦！",
            message = "本局得分：${state.score}（吃了 ${state.applesEaten} 个果子）\n最高纪录：$bestScore",
            primaryLabel = "再来一局",
            palette = palette,
            onPrimary = { reset(false) }
        )
    }
}
