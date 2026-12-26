package com.watersort.game.games.memory

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Brush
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
import kotlin.random.Random

enum class MemoryGridSize(val label: String, val rows: Int, val cols: Int) {
    SMALL("入门 4×3", 4, 3),
    MEDIUM("经典 4×4", 4, 4),
    LARGE("高手 6×4", 6, 4)
}

data class MemoryCard(
    val id: Int,
    val emoji: String,
    val isFaceUp: Boolean = false,
    val isMatched: Boolean = false
)

object MemoryEngine {
    val EMOJIS = listOf(
        "🦊", "🐼", "🦁", "🐸", "🐙", "🦄",
        "🦋", "🐝", "🦖", "🐳", "🦩", "🦚"
    )

    fun createDeck(rows: Int, cols: Int, random: Random = Random.Default): List<MemoryCard> {
        val pairs = (rows * cols) / 2
        val chosen = EMOJIS.take(pairs)
        val raw = (chosen + chosen).shuffled(random)
        return raw.mapIndexed { idx, e -> MemoryCard(id = idx, emoji = e) }
    }

    fun createTutorialDeck(): List<MemoryCard> {
        return listOf(
            MemoryCard(0, "🦊", isFaceUp = true),
            MemoryCard(1, "🐼", isFaceUp = true),
            MemoryCard(2, "🐼", isFaceUp = true),
            MemoryCard(3, "🦊", isFaceUp = true)
        )
    }

    fun isAllMatched(cards: List<MemoryCard>): Boolean = cards.isNotEmpty() && cards.all { it.isMatched }
}

@Composable
fun MemoryGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_MEMORY
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }

    data class MemSnap(val sz: MemoryGridSize, val cards: List<MemoryCard>, val moves: Int, val score: Int)

    fun serializeMem(sz: MemoryGridSize, list: List<MemoryCard>, mv: Int, sc: Int): String {
        val enc = list.joinToString(",") { c ->
            val eIdx = MemoryEngine.EMOJIS.indexOf(c.emoji).coerceAtLeast(0)
            "$eIdx:${if (c.isMatched) 1 else 0}"
        }
        return "${sz.ordinal}|$mv|$sc|$enc"
    }

    fun parseMem(payload: String): MemSnap? {
        return try {
            val parts = payload.split("|")
            if (parts.size < 4) return null
            val sz = MemoryGridSize.entries[parts[0].toInt().coerceIn(0, MemoryGridSize.entries.lastIndex)]
            val mv = parts[1].toInt()
            val sc = parts[2].toInt()
            val items = parts[3].split(",")
            if (items.size != sz.rows * sz.cols) return null
            val list = items.mapIndexed { idx, s ->
                val seg = s.split(":")
                val eIdx = seg[0].toInt().coerceIn(0, MemoryEngine.EMOJIS.lastIndex)
                val matched = seg[1] == "1"
                MemoryCard(idx, MemoryEngine.EMOJIS[eIdx], isFaceUp = matched, isMatched = matched)
            }
            if (MemoryEngine.isAllMatched(list)) null else MemSnap(sz, list, mv, sc)
        } catch (_: Throwable) { null }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val defaultSz = remember {
        val saved = storage.getInt("memory_size", MemoryGridSize.MEDIUM.ordinal).coerceIn(0, MemoryGridSize.entries.lastIndex)
        MemoryGridSize.entries[saved]
    }
    val initSnap = remember {
        when {
            isTutorial -> MemSnap(MemoryGridSize.SMALL, MemoryEngine.createTutorialDeck(), 0, 0)
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                parseMem(savedSnap.payload) ?: MemSnap(defaultSz, MemoryEngine.createDeck(defaultSz.rows, defaultSz.cols), 0, 0)
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                MemSnap(defaultSz, MemoryEngine.createDeck(defaultSz.rows, defaultSz.cols), 0, 0)
            }
        }
    }

    var gridSize by remember { mutableStateOf(initSnap.sz) }
    var cards by remember { mutableStateOf(initSnap.cards) }
    var firstIdx by remember { mutableStateOf<Int?>(null) }
    var secondIdx by remember { mutableStateOf<Int?>(null) }
    var lockInput by remember { mutableStateOf(isTutorial) }
    var moves by remember { mutableIntStateOf(initSnap.moves) }
    var combo by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(initSnap.score) }
    var bestScore by remember { mutableIntStateOf(storage.getBestScore(gameId)) }
    var showWin by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }

    LaunchedEffect(isTutorial, cards.size) {
        if (isTutorial && cards.size == 4 && cards.all { it.isFaceUp && !it.isMatched }) {
            lockInput = true
            delay(1500)
            cards = cards.map { it.copy(isFaceUp = false) }
            lockInput = false
        }
    }

    LaunchedEffect(secondIdx) {
        val a = firstIdx
        val b = secondIdx
        if (a != null && b != null) {
            lockInput = true
            delay(650)
            cards = cards.mapIndexed { i, c -> if (i == a || i == b) c.copy(isFaceUp = false) else c }
            firstIdx = null
            secondIdx = null
            lockInput = false
        }
    }

    fun startNew(size: MemoryGridSize = gridSize) {
        gridSize = size
        storage.putInt("memory_size", size.ordinal)
        storage.clearSnapshot(gameId)
        isTutorial = false
        cards = MemoryEngine.createDeck(size.rows, size.cols)
        firstIdx = null
        secondIdx = null
        lockInput = false
        moves = 0
        combo = 0
        score = 0
        showWin = false
    }

    fun startTutorial() {
        isTutorial = true
        cards = MemoryEngine.createTutorialDeck()
        firstIdx = null
        secondIdx = null
        lockInput = true
        moves = 0
        combo = 0
        score = 0
        showWin = false
    }

    fun onCardTap(idx: Int) {
        if (lockInput || showWin || pendingResume != null) return
        val card = cards[idx]
        if (card.isFaceUp || card.isMatched) return

        val flipped = cards.toMutableList()
        flipped[idx] = card.copy(isFaceUp = true)
        cards = flipped
        audio.playSelect()

        val prev = firstIdx
        if (prev == null) {
            firstIdx = idx
            return
        }

        moves++
        if (flipped[prev].emoji == card.emoji) {
            combo++
            score += 50 * combo
            val matched = flipped.mapIndexed { i, c ->
                if (i == prev || i == idx) c.copy(isMatched = true) else c
            }
            cards = matched
            firstIdx = null
            audio.playMerge(combo + 1)
            val colsNow = if (isTutorial) 2 else gridSize.cols
            val rowsNow = if (isTutorial) 2 else gridSize.rows
            bursts = listOf(
                JuiceBurstEvent(++fxCounter, (prev % colsNow + 0.5f) / colsNow, (prev / colsNow + 0.5f) / rowsNow, Color(0xFF34D399), 12),
                JuiceBurstEvent(++fxCounter, (idx % colsNow + 0.5f) / colsNow, (idx / colsNow + 0.5f) / rowsNow, Color(0xFF34D399), 12)
            )
            callout = FloatingCallout(
                ++fxCounter,
                if (combo >= 2) "🔥 ${combo}连击! +${50 * combo}" else "✨ 配对成功 +50",
                if (combo >= 2) Color(0xFFFDE047) else Color(0xFF6EE7B7)
            )

            if (MemoryEngine.isAllMatched(matched)) {
                audio.playVictory()
                if (isTutorial) {
                    storage.markTutorialDone(gameId)
                } else {
                    storage.clearSnapshot(gameId)
                    storage.incrementWins(gameId)
                    if (score > bestScore) {
                        bestScore = score
                        storage.saveBestScore(gameId, bestScore)
                    }
                }
                showWin = true
            } else if (!isTutorial) {
                val matchedPairs = matched.count { it.isMatched } / 2
                storage.saveSnapshot(gameId, "${gridSize.label} · 已配对 $matchedPairs 组 · 步数 $moves", serializeMem(gridSize, matched, moves, score))
            }
        } else {
            combo = 0
            secondIdx = idx
            audio.playInvalid()
        }
    }

    val rows = if (isTutorial) 2 else gridSize.rows
    val cols = if (isTutorial) 2 else gridSize.cols

    val tutBanner = if (isTutorial && !showWin) {
        if (lockInput && moves == 0) "记住 🦊 和 🐼 的位置，马上翻回背面！"
        else "依次翻开两张相同图案的卡片即可配对消除！"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.memoryGame,
        palette = palette,
        subtitle = if (isTutorial) "翻牌记忆教学" else "步数 $moves · 分数 $score · 最高 $bestScore",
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
            startNew()
        },
        onRestart = { if (isTutorial) startTutorial() else startNew() }
    ) { windowInfo ->
        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(
                    aspectRatio = cols.toFloat() / rows.toFloat(),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (isTutorial) 28.dp else 4.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for (r in 0 until rows) {
                            Row(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                for (c in 0 until cols) {
                                    val idx = r * cols + c
                                    FlipMemoryCardView(
                                        card = cards[idx],
                                        isMismatching = (firstIdx == idx || secondIdx == idx) && secondIdx != null,
                                        largeEmoji = isTutorial || windowInfo.isTablet,
                                        onClick = { onCardTap(idx) },
                                        modifier = Modifier.weight(1f).fillMaxHeight()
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
                if (!isTutorial) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MemoryGridSize.entries.forEach { sz ->
                            ErgonomicActionButton(
                                text = sz.label,
                                palette = palette,
                                windowInfo = windowInfo,
                                highlighted = sz == gridSize,
                                modifier = Modifier.weight(1f),
                                onClick = { startNew(sz) }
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
            gameTitle = "🃏 记忆翻牌",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseMem(snapPrompt.payload)?.let { s ->
                    gridSize = s.sz
                    cards = s.cards
                    moves = s.moves
                    score = s.score
                    firstIdx = null
                    secondIdx = null
                    lockInput = false
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                startNew()
            }
        )
    }

    if (showWin) {
        SharedGameResultDialog(
            emoji = if (isTutorial) "🎓" else "🃏",
            title = if (isTutorial) "记忆翻牌教程完成！" else "全部配对成功！",
            message = if (isTutorial) "连续配对还能触发连击加倍得分！准备挑战经典 4×4 吧！"
            else "共用 $moves 步完成【${gridSize.label}】！本局得分：$score",
            primaryLabel = if (isTutorial) "开始经典 4×4 →" else "再来一局",
            palette = palette,
            onPrimary = { startNew() }
        )
    }
}

@Composable
private fun FlipMemoryCardView(
    card: MemoryCard,
    isMismatching: Boolean,
    largeEmoji: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(
        targetValue = if (card.isFaceUp || card.isMatched) 180f else 0f,
        animationSpec = tween(280),
        label = "cardFlip"
    )
    val matchBounce = remember { Animatable(1f) }
    LaunchedEffect(card.isMatched) {
        if (card.isMatched) {
            matchBounce.snapTo(1.16f)
            matchBounce.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }
    val shakeX = remember { Animatable(0f) }
    LaunchedEffect(isMismatching) {
        if (isMismatching) {
            for (dx in listOf(-10f, 10f, -6f, 6f, 0f)) {
                shakeX.animateTo(dx, tween(45))
            }
        }
    }
    val showingFront = rotation >= 90f

    Box(
        modifier = modifier
            .graphicsLayer {
                rotationY = rotation
                translationX = shakeX.value
                scaleX = matchBounce.value
                scaleY = matchBounce.value
                cameraDistance = 12f * density
            }
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (showingFront) {
                    if (card.isMatched) Brush.verticalGradient(listOf(Color(0xFF10B981), Color(0xFF059669)))
                    else Brush.verticalGradient(listOf(Color(0xFF334155), Color(0xFF1E293B)))
                } else {
                    Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF6366F1)))
                }
            )
            .border(
                width = if (card.isMatched) 2.dp else 1.2.dp,
                color = if (card.isMatched) Color(0xFF6EE7B7) else Color.White.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (showingFront) {
            Text(
                text = card.emoji,
                fontSize = if (largeEmoji) 40.sp else 30.sp,
                modifier = Modifier.graphicsLayer { rotationY = 180f }
            )
        } else {
            Text(text = "✦", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.75f))
        }
    }
}
