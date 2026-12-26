package com.watersort.game.games.klotski

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.watersort.game.hub.SharedLevelPickerSheet
import com.watersort.game.ui.theme.GameThemePalette
import kotlin.math.abs

data class KlotskiPiece(
    val id: Int,
    val name: String,
    val col: Int,
    val row: Int,
    val w: Int,
    val h: Int,
    val isCaoCao: Boolean = false
)

data class KlotskiStage(
    val title: String,
    val difficultyBadge: String,
    val pieces: List<KlotskiPiece>
)

object KlotskiEngine {
    const val COLS = 4
    const val ROWS = 5

    val tutorialStage = KlotskiStage(
        title = "新手脱险",
        difficultyBadge = "教学",
        pieces = listOf(
            KlotskiPiece(0, "曹操", 1, 2, 2, 2, isCaoCao = true),
            KlotskiPiece(1, "挡路卒", 2, 4, 1, 1),
            KlotskiPiece(2, "关羽", 1, 1, 2, 1),
            KlotskiPiece(3, "张飞", 0, 0, 1, 2),
            KlotskiPiece(4, "赵云", 3, 0, 1, 2),
            KlotskiPiece(5, "马超", 0, 3, 1, 2)
        )
    )

    /**
     * 8 authentic Klotski stages ordered progressively from beginner (★) to legendary master (★★★★★)!
     */
    val classicStages = listOf(
        KlotskiStage(
            title = "初出茅庐",
            difficultyBadge = "★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 1, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "关羽", 1, 3, 2, 1),
                KlotskiPiece(2, "张飞", 0, 0, 1, 2),
                KlotskiPiece(3, "赵云", 3, 0, 1, 2),
                KlotskiPiece(4, "卒", 0, 2, 1, 1),
                KlotskiPiece(5, "卒", 3, 2, 1, 1),
                KlotskiPiece(6, "卒", 1, 4, 1, 1),
                KlotskiPiece(7, "卒", 2, 4, 1, 1)
            )
        ),
        KlotskiStage(
            title = "小试牛刀",
            difficultyBadge = "★★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 0, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "张飞", 0, 0, 1, 2),
                KlotskiPiece(2, "赵云", 3, 0, 1, 2),
                KlotskiPiece(3, "关羽", 1, 2, 2, 1),
                KlotskiPiece(4, "卒", 0, 2, 1, 1),
                KlotskiPiece(5, "卒", 3, 2, 1, 1),
                KlotskiPiece(6, "马超", 0, 3, 1, 2),
                KlotskiPiece(7, "黄忠", 3, 3, 1, 2),
                KlotskiPiece(8, "卒", 1, 3, 1, 1)
            )
        ),
        KlotskiStage(
            title = "齐头并进",
            difficultyBadge = "★★★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 0, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "张飞", 0, 0, 1, 2),
                KlotskiPiece(2, "赵云", 3, 0, 1, 2),
                KlotskiPiece(3, "卒", 0, 2, 1, 1),
                KlotskiPiece(4, "卒", 1, 2, 1, 1),
                KlotskiPiece(5, "卒", 2, 2, 1, 1),
                KlotskiPiece(6, "卒", 3, 2, 1, 1),
                KlotskiPiece(7, "马超", 0, 3, 1, 2),
                KlotskiPiece(8, "黄忠", 3, 3, 1, 2),
                KlotskiPiece(9, "关羽", 1, 3, 2, 1)
            )
        ),
        KlotskiStage(
            title = "指挥若定",
            difficultyBadge = "★★★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 0, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "张飞", 0, 0, 1, 2),
                KlotskiPiece(2, "赵云", 3, 0, 1, 2),
                KlotskiPiece(3, "卒", 0, 2, 1, 1),
                KlotskiPiece(4, "关羽", 1, 2, 2, 1),
                KlotskiPiece(5, "卒", 3, 2, 1, 1),
                KlotskiPiece(6, "马超", 0, 3, 1, 2),
                KlotskiPiece(7, "黄忠", 3, 3, 1, 2),
                KlotskiPiece(8, "卒", 1, 3, 1, 1),
                KlotskiPiece(9, "卒", 2, 3, 1, 1)
            )
        ),
        KlotskiStage(
            title = "兵分三路",
            difficultyBadge = "★★★★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 0, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "卒", 0, 0, 1, 1),
                KlotskiPiece(2, "卒", 3, 0, 1, 1),
                KlotskiPiece(3, "张飞", 0, 1, 1, 2),
                KlotskiPiece(4, "赵云", 3, 1, 1, 2),
                KlotskiPiece(5, "关羽", 1, 2, 2, 1),
                KlotskiPiece(6, "马超", 0, 3, 1, 2),
                KlotskiPiece(7, "黄忠", 3, 3, 1, 2),
                KlotskiPiece(8, "卒", 1, 3, 1, 1),
                KlotskiPiece(9, "卒", 2, 3, 1, 1)
            )
        ),
        KlotskiStage(
            title = "层层设防",
            difficultyBadge = "★★★★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 0, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "张飞", 0, 0, 1, 2),
                KlotskiPiece(2, "赵云", 3, 0, 1, 2),
                KlotskiPiece(3, "马超", 0, 2, 1, 2),
                KlotskiPiece(4, "黄忠", 3, 2, 1, 2),
                KlotskiPiece(5, "卒", 1, 2, 1, 1),
                KlotskiPiece(6, "卒", 2, 2, 1, 1),
                KlotskiPiece(7, "关羽", 1, 3, 2, 1),
                KlotskiPiece(8, "卒", 0, 4, 1, 1),
                KlotskiPiece(9, "卒", 3, 4, 1, 1)
            )
        ),
        KlotskiStage(
            title = "横刀立马",
            difficultyBadge = "★★★★★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 0, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "张飞", 0, 0, 1, 2),
                KlotskiPiece(2, "赵云", 3, 0, 1, 2),
                KlotskiPiece(3, "马超", 0, 2, 1, 2),
                KlotskiPiece(4, "黄忠", 3, 2, 1, 2),
                KlotskiPiece(5, "关羽", 1, 2, 2, 1),
                KlotskiPiece(6, "卒", 1, 3, 1, 1),
                KlotskiPiece(7, "卒", 2, 3, 1, 1),
                KlotskiPiece(8, "卒", 0, 4, 1, 1),
                KlotskiPiece(9, "卒", 3, 4, 1, 1)
            )
        ),
        KlotskiStage(
            title = "近在咫尺",
            difficultyBadge = "★★★★★",
            pieces = listOf(
                KlotskiPiece(0, "曹操", 1, 0, 2, 2, isCaoCao = true),
                KlotskiPiece(1, "张飞", 0, 0, 1, 2),
                KlotskiPiece(2, "赵云", 3, 0, 1, 2),
                KlotskiPiece(3, "关羽", 0, 2, 2, 1),
                KlotskiPiece(4, "卒", 2, 2, 1, 1),
                KlotskiPiece(5, "卒", 3, 2, 1, 1),
                KlotskiPiece(6, "马超", 0, 3, 1, 2),
                KlotskiPiece(7, "黄忠", 1, 3, 1, 2),
                KlotskiPiece(8, "卒", 2, 3, 1, 1),
                KlotskiPiece(9, "卒", 3, 3, 1, 1)
            )
        )
    )

    fun canMove(pieces: List<KlotskiPiece>, pieceId: Int, dc: Int, dr: Int): Boolean {
        val p = pieces.find { it.id == pieceId } ?: return false
        val nc = p.col + dc
        val nr = p.row + dr
        if (nc < 0 || nr < 0 || nc + p.w > COLS || nr + p.h > ROWS) return false

        val grid = Array(ROWS) { BooleanArray(COLS) }
        for (other in pieces) {
            if (other.id == pieceId) continue
            for (r in other.row until other.row + other.h) {
                for (c in other.col until other.col + other.w) {
                    grid[r][c] = true
                }
            }
        }
        for (r in nr until nr + p.h) {
            for (c in nc until nc + p.w) {
                if (grid[r][c]) return false
            }
        }
        return true
    }

    fun move(pieces: List<KlotskiPiece>, pieceId: Int, dc: Int, dr: Int): List<KlotskiPiece>? {
        if (!canMove(pieces, pieceId, dc, dr)) return null
        return pieces.map {
            if (it.id == pieceId) it.copy(col = it.col + dc, row = it.row + dr) else it
        }
    }

    fun isWon(pieces: List<KlotskiPiece>): Boolean {
        val cao = pieces.find { it.isCaoCao } ?: return false
        return cao.col == 1 && cao.row == 3
    }
}

@Composable
fun KlotskiGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_KLOTSKI
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    var latestStageIdx by remember {
        mutableIntStateOf(storage.getLatestProgressStage(gameId, 0).coerceIn(0, KlotskiEngine.classicStages.lastIndex))
    }

    fun serializeKlotski(sIdx: Int, pcs: List<KlotskiPiece>, mv: Int): String {
        val posStr = pcs.joinToString(";") { "${it.id}:${it.col}:${it.row}" }
        return "$sIdx|$mv|$posStr"
    }

    fun parseKlotski(payload: String): Triple<Int, List<KlotskiPiece>, Int>? {
        return try {
            val parts = payload.split("|")
            if (parts.size < 3) return null
            val sIdx = parts[0].toInt().coerceIn(0, KlotskiEngine.classicStages.lastIndex)
            val mv = parts[1].toInt()
            val posMap = parts[2].split(";").associate { item ->
                val seg = item.split(":")
                seg[0].toInt() to (seg[1].toInt() to seg[2].toInt())
            }
            val restored = KlotskiEngine.classicStages[sIdx].pieces.map { p ->
                val pos = posMap[p.id]
                if (pos != null) p.copy(col = pos.first, row = pos.second) else p
            }
            if (KlotskiEngine.isWon(restored)) null else Triple(sIdx, restored, mv)
        } catch (_: Throwable) { null }
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initTriple = remember {
        when {
            isTutorial -> Triple(0, KlotskiEngine.tutorialStage.pieces, 0)
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME ->
                parseKlotski(savedSnap.payload) ?: Triple(latestStageIdx, KlotskiEngine.classicStages[latestStageIdx].pieces, 0)
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                Triple(latestStageIdx, KlotskiEngine.classicStages[latestStageIdx].pieces, 0)
            }
        }
    }

    var stageIdx by remember { mutableIntStateOf(initTriple.first) }
    var clearedStages by remember { mutableStateOf(storage.getClearedStages(gameId)) }
    var pieces by remember { mutableStateOf(initTriple.second) }
    var history by remember { mutableStateOf<List<List<KlotskiPiece>>>(emptyList()) }
    var moves by remember { mutableIntStateOf(initTriple.third) }
    var showWin by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var showLevelPicker by remember { mutableStateOf(false) }

    fun loadStage(idx: Int) {
        val safe = idx.coerceIn(0, KlotskiEngine.classicStages.lastIndex)
        stageIdx = safe
        // Note: Selecting any stage freely does NOT overwrite latestStageIdx!
        isTutorial = false
        pieces = KlotskiEngine.classicStages[safe].pieces
        history = emptyList()
        moves = 0
        showWin = false
    }

    fun startTutorial() {
        isTutorial = true
        pieces = KlotskiEngine.tutorialStage.pieces
        history = emptyList()
        moves = 0
        showWin = false
    }

    fun tryMove(pieceId: Int, dc: Int, dr: Int) {
        if (showWin || pendingResume != null) return
        val next = KlotskiEngine.move(pieces, pieceId, dc, dr)
        if (next == null) {
            audio.playInvalid()
            return
        }
        history = history + listOf(pieces)
        pieces = next
        moves++
        audio.playSelect()
        if (KlotskiEngine.isWon(next)) {
            audio.playVictory()
            if (isTutorial) {
                storage.markTutorialDone(gameId)
            } else {
                storage.clearSnapshot(gameId)
                storage.incrementWins(gameId)
                clearedStages = storage.markStageCleared(gameId, stageIdx)
                if (stageIdx + 1 < KlotskiEngine.classicStages.size) {
                    latestStageIdx = storage.advanceLatestProgress(gameId, stageIdx + 1)
                }
            }
            showWin = true
        } else if (!isTutorial) {
            storage.saveSnapshot(
                gameId = gameId,
                summary = "${KlotskiEngine.classicStages[stageIdx].title} · 已走 $moves 步",
                payload = serializeKlotski(stageIdx, next, moves)
            )
        }
    }

    val blockerInWay = isTutorial && (pieces.find { it.id == 1 }?.let { it.col == 1 || it.col == 2 } == true)
    val tutBanner = if (isTutorial && !showWin) {
        if (blockerInWay) "第 1/2 步：按住底部的橙色【挡路卒】向右滑到角落，腾出出口！"
        else "第 2/2 步：太棒了！现在把红色大块【曹操】向下拖到底部出口即可通关！"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.klotskiGame,
        palette = palette,
        subtitle = if (isTutorial) "曹操脱险教学" else "第${stageIdx + 1}局·${KlotskiEngine.classicStages[stageIdx].title}(${KlotskiEngine.classicStages[stageIdx].difficultyBadge}) · ${moves}步",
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
            loadStage(latestStageIdx)
        },
        onRestart = {
            if (isTutorial) startTutorial()
            else {
                storage.clearSnapshot(gameId)
                loadStage(stageIdx)
            }
        }
    ) { windowInfo ->
        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(aspectRatio = 4f / 5.35f, modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(20.dp))
                            .background(Color(0xFF3E2723))
                            .border(3.dp, Color(0xFFD4A373), RoundedCornerShape(20.dp))
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        BoxWithConstraints(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF241612))
                        ) {
                            val cellW = maxWidth / 4f
                            val cellH = maxHeight / 5f

                            pieces.forEach { piece ->
                                val animX by animateDpAsState(
                                    targetValue = cellW * piece.col,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "klotskiX_${piece.id}"
                                )
                                val animY by animateDpAsState(
                                    targetValue = cellH * piece.row,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    ),
                                    label = "klotskiY_${piece.id}"
                                )
                                val isTutGlow = isTutorial && (
                                    (blockerInWay && piece.id == 1) ||
                                        (!blockerInWay && piece.isCaoCao)
                                    )
                                var dragX by remember(piece.id) { mutableIntStateOf(0) }
                                var dragY by remember(piece.id) { mutableIntStateOf(0) }
                                var movedDuringDrag by remember(piece.id) { mutableStateOf(false) }

                                val colors = when {
                                    piece.isCaoCao -> listOf(Color(0xFFEF4444), Color(0xFF991B1B))
                                    piece.w == 2 && piece.h == 1 -> listOf(Color(0xFF10B981), Color(0xFF065F46))
                                    piece.h == 2 -> listOf(Color(0xFF3B82F6), Color(0xFF1E40AF))
                                    else -> listOf(Color(0xFFF59E0B), Color(0xFFB45309))
                                }

                                Box(
                                    modifier = Modifier
                                        .offset(x = animX, y = animY)
                                        .size(width = cellW * piece.w, height = cellH * piece.h)
                                        .padding(3.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Brush.verticalGradient(colors))
                                        .border(
                                            width = if (isTutGlow) 2.5.dp else 1.2.dp,
                                            color = if (isTutGlow) Color(0xFFFFE066) else Color.White.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .pointerInput(piece.id, pieces) {
                                            detectDragGestures(
                                                onDragStart = { dragX = 0; dragY = 0; movedDuringDrag = false },
                                                onDrag = { _, d ->
                                                    if (movedDuringDrag) return@detectDragGestures
                                                    dragX += d.x.toInt()
                                                    dragY += d.y.toInt()
                                                    if (abs(dragX) > 28 || abs(dragY) > 28) {
                                                        movedDuringDrag = true
                                                        if (abs(dragX) > abs(dragY)) {
                                                            tryMove(piece.id, if (dragX > 0) 1 else -1, 0)
                                                        } else {
                                                            tryMove(piece.id, 0, if (dragY > 0) 1 else -1)
                                                        }
                                                    }
                                                }
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = piece.name,
                                        fontSize = if (piece.isCaoCao) 23.sp else if (piece.name.length >= 3) 13.sp else 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFFBBF24))
                                .padding(horizontal = 24.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "⬇ 华容道出口 ⬇",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF3E2723),
                                maxLines = 1
                            )
                        }
                    }
                }
            },
            controlsContent = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ErgonomicActionButton(
                        text = "↩ 悔棋",
                        palette = palette,
                        windowInfo = windowInfo,
                        highlighted = history.isNotEmpty(),
                        enabled = history.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val prev = history.lastOrNull() ?: return@ErgonomicActionButton
                            audio.playUndo()
                            pieces = prev
                            history = history.dropLast(1)
                            moves = (moves - 1).coerceAtLeast(0)
                            if (!isTutorial && moves > 0) {
                                storage.saveSnapshot(gameId, "${KlotskiEngine.classicStages[stageIdx].title} · 已走 $moves 步", serializeKlotski(stageIdx, prev, moves))
                            }
                        }
                    )
                    if (!isTutorial) {
                        ErgonomicActionButton(
                            text = "☰ 选名局",
                            palette = palette,
                            windowInfo = windowInfo,
                            modifier = Modifier.weight(1f),
                            onClick = { showLevelPicker = true }
                        )
                    }
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🏯 三国华容道",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseKlotski(snapPrompt.payload)?.let { (sIdx, pcs, mv) ->
                    stageIdx = sIdx
                    pieces = pcs
                    moves = mv
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                storage.clearSnapshot(gameId)
                loadStage(latestStageIdx)
            }
        )
    }

    if (showLevelPicker) {
        SharedLevelPickerSheet(
            title = "三国华容道",
            currentPlayingLevel = stageIdx + 1,
            latestProgressLevel = latestStageIdx + 1,
            clearedLevels = clearedStages.map { it + 1 }.toSet(),
            totalSelectableLevels = KlotskiEngine.classicStages.size,
            palette = palette,
            levelLabel = { lvl -> KlotskiEngine.classicStages.getOrNull(lvl - 1)?.title?.take(2) ?: "$lvl" },
            badgeForLevel = { lvl -> KlotskiEngine.classicStages.getOrNull(lvl - 1)?.difficultyBadge },
            onSelectLevel = { lvl -> loadStage((lvl - 1).coerceIn(0, KlotskiEngine.classicStages.lastIndex)) },
            onDismiss = { showLevelPicker = false }
        )
    }

    if (showWin) {
        SharedGameResultDialog(
            emoji = if (isTutorial) "🎓" else "🏆",
            title = if (isTutorial) "华容道教程通关！" else "曹操成功脱险！",
            message = if (isTutorial) "你已学会滑动武将腾出空间，准备好挑战经典名局「横刀立马」了吗？"
            else "共走 $moves 步攻克【${KlotskiEngine.classicStages[stageIdx].title}】！",
            primaryLabel = if (isTutorial) "挑战横刀立马 →" else {
                if (stageIdx + 1 < KlotskiEngine.classicStages.size) "下一名局 →" else "重玩本局"
            },
            palette = palette,
            onPrimary = {
                if (isTutorial) loadStage(latestStageIdx)
                else if (stageIdx + 1 < KlotskiEngine.classicStages.size) loadStage(stageIdx + 1)
                else loadStage(stageIdx)
            }
        )
    }
}
