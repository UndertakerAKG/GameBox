package com.watersort.game.games.sudoku

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.height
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
import kotlin.random.Random

enum class SudokuDifficulty(val label: String, val holes: Int) {
    EASY("入门", 32),
    MEDIUM("标准", 42),
    HARD("高手", 50)
}

data class SudokuPuzzle(
    val initial: List<Int>,
    val solution: List<Int>
)

object SudokuEngine {
    fun generate(difficulty: SudokuDifficulty, random: Random = Random.Default): SudokuPuzzle {
        val sol = IntArray(81)
        fillBoard(sol, 0, random)
        val initial = sol.copyOf()
        val indices = (0 until 81).shuffled(random)
        for (i in 0 until difficulty.holes.coerceAtMost(60)) {
            initial[indices[i]] = 0
        }
        return SudokuPuzzle(initial.toList(), sol.toList())
    }

    fun generateTutorialPuzzle(): SudokuPuzzle {
        val sol = IntArray(81)
        fillBoard(sol, 0, Random(42))
        val initial = sol.copyOf()
        initial[4] = 0
        initial[40] = 0
        initial[76] = 0
        return SudokuPuzzle(initial.toList(), sol.toList())
    }

    private fun fillBoard(board: IntArray, pos: Int, random: Random): Boolean {
        if (pos == 81) return true
        val r = pos / 9
        val c = pos % 9
        val nums = (1..9).shuffled(random)
        for (n in nums) {
            if (isValidPlacement(board, r, c, n)) {
                board[pos] = n
                if (fillBoard(board, pos + 1, random)) return true
                board[pos] = 0
            }
        }
        return false
    }

    fun isValidPlacement(board: IntArray, row: Int, col: Int, num: Int): Boolean {
        for (i in 0 until 9) {
            if (board[row * 9 + i] == num) return false
            if (board[i * 9 + col] == num) return false
        }
        val br = (row / 3) * 3
        val bc = (col / 3) * 3
        for (r in br until br + 3) {
            for (c in bc until bc + 3) {
                if (board[r * 9 + c] == num) return false
            }
        }
        return true
    }

    fun hasConflict(board: List<Int>, index: Int): Boolean {
        val v = board[index]
        if (v == 0) return false
        val row = index / 9
        val col = index % 9
        for (i in 0 until 9) {
            val rIdx = row * 9 + i
            if (rIdx != index && board[rIdx] == v) return true
            val cIdx = i * 9 + col
            if (cIdx != index && board[cIdx] == v) return true
        }
        val br = (row / 3) * 3
        val bc = (col / 3) * 3
        for (r in br until br + 3) {
            for (c in bc until bc + 3) {
                val bIdx = r * 9 + c
                if (bIdx != index && board[bIdx] == v) return true
            }
        }
        return false
    }

    fun isSolved(board: List<Int>): Boolean {
        if (board.any { it == 0 }) return false
        for (i in 0 until 81) {
            if (hasConflict(board, i)) return false
        }
        return true
    }
}

@Composable
fun SudokuGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    startInTutorial: Boolean,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_SUDOKU
    var isTutorial by remember { mutableStateOf(startInTutorial || !storage.isTutorialDone(gameId)) }
    var difficulty by remember {
        val savedOrd = storage.getInt("sudoku_diff", 0).coerceIn(0, SudokuDifficulty.entries.lastIndex)
        mutableStateOf(SudokuDifficulty.entries[savedOrd])
    }

    fun parseSnap(payload: String): Triple<SudokuDifficulty, SudokuPuzzle, List<Int>>? {
        val parts = payload.split("|")
        if (parts.size < 4) return null
        val diffOrd = parts[0].toIntOrNull()?.coerceIn(0, SudokuDifficulty.entries.lastIndex) ?: 0
        if (parts[1].length != 81 || parts[2].length != 81 || parts[3].length != 81) return null
        val init = parts[1].map { it.digitToIntOrNull() ?: 0 }
        val sol = parts[2].map { it.digitToIntOrNull() ?: 0 }
        val cur = parts[3].map { it.digitToIntOrNull() ?: 0 }
        if (SudokuEngine.isSolved(cur)) return null
        return Triple(SudokuDifficulty.entries[diffOrd], SudokuPuzzle(init, sol), cur)
    }

    fun saveSnap(diff: SudokuDifficulty, p: SudokuPuzzle, cur: List<Int>) {
        val emptyLeft = cur.count { it == 0 }
        storage.saveSnapshot(
            gameId = gameId,
            summary = "${diff.label}数独 · 还剩 $emptyLeft 个空格",
            payload = "${diff.ordinal}|${p.initial.joinToString("")}|${p.solution.joinToString("")}|${cur.joinToString("")}"
        )
    }

    val savedSnap = remember { if (!isTutorial) storage.loadSnapshot(gameId) else null }
    var pendingResume by remember {
        mutableStateOf(if (!isTutorial && savedSnap != null && resumePolicy == ResumePolicy.ASK) savedSnap else null)
    }

    val initTriple = remember {
        when {
            isTutorial -> {
                val t = SudokuEngine.generateTutorialPuzzle()
                Triple(difficulty, t, t.initial)
            }
            savedSnap != null && resumePolicy == ResumePolicy.AUTO_RESUME -> {
                parseSnap(savedSnap.payload) ?: run {
                    val p = SudokuEngine.generate(difficulty)
                    Triple(difficulty, p, p.initial)
                }
            }
            else -> {
                if (resumePolicy == ResumePolicy.ALWAYS_NEW) storage.clearSnapshot(gameId)
                val p = SudokuEngine.generate(difficulty)
                Triple(difficulty, p, p.initial)
            }
        }
    }

    var puzzle by remember { mutableStateOf(initTriple.second) }
    var board by remember { mutableStateOf(initTriple.third) }
    var notes by remember { mutableStateOf<Map<Int, Set<Int>>>(emptyMap()) }
    var selectedIdx by remember { mutableIntStateOf(initTriple.third.indexOfFirst { it == 0 }.coerceAtLeast(0)) }
    var noteMode by remember { mutableStateOf(false) }
    var showWin by remember { mutableStateOf(false) }
    var showRules by remember { mutableStateOf(false) }
    var wins by remember { mutableIntStateOf(storage.getWins(gameId)) }
    var fxCounter by remember { mutableLongStateOf(0L) }
    var bursts by remember { mutableStateOf<List<JuiceBurstEvent>>(emptyList()) }
    var callout by remember { mutableStateOf<FloatingCallout?>(null) }

    fun startNewGame(diff: SudokuDifficulty = difficulty) {
        difficulty = diff
        storage.putInt("sudoku_diff", diff.ordinal)
        storage.clearSnapshot(gameId)
        isTutorial = false
        val p = SudokuEngine.generate(diff)
        puzzle = p
        board = p.initial
        notes = emptyMap()
        selectedIdx = p.initial.indexOfFirst { it == 0 }.coerceAtLeast(0)
        noteMode = false
        showWin = false
    }

    fun startTutorial() {
        isTutorial = true
        val p = SudokuEngine.generateTutorialPuzzle()
        puzzle = p
        board = p.initial
        notes = emptyMap()
        selectedIdx = p.initial.indexOfFirst { it == 0 }.coerceAtLeast(0)
        noteMode = false
        showWin = false
    }

    fun enterNumber(num: Int) {
        if (showWin || pendingResume != null) return
        if (puzzle.initial[selectedIdx] != 0) {
            audio.playInvalid()
            return
        }
        if (noteMode && !isTutorial && num in 1..9) {
            val cur = notes[selectedIdx].orEmpty()
            notes = notes + (selectedIdx to if (num in cur) cur - num else cur + num)
            audio.playSelect()
            return
        }
        val nextBoard = board.toMutableList()
        nextBoard[selectedIdx] = num
        board = nextBoard
        notes = notes - selectedIdx

        if (num == 0) {
            if (!isTutorial) saveSnap(difficulty, puzzle, nextBoard)
            audio.playUndo()
            return
        }
        if (SudokuEngine.hasConflict(nextBoard, selectedIdx)) {
            if (!isTutorial) saveSnap(difficulty, puzzle, nextBoard)
            audio.playInvalid()
        } else {
            // Check if a full row, col, or 3x3 box was just completed cleanly!
            val sr = selectedIdx / 9
            val sc = selectedIdx % 9
            val rowDone = (0 until 9).all { nextBoard[sr * 9 + it] != 0 && !SudokuEngine.hasConflict(nextBoard, sr * 9 + it) }
            val colDone = (0 until 9).all { nextBoard[it * 9 + sc] != 0 && !SudokuEngine.hasConflict(nextBoard, it * 9 + sc) }
            val br = (sr / 3) * 3; val bc = (sc / 3) * 3
            val boxDone = (br until br + 3).all { rr -> (bc until bc + 3).all { cc -> nextBoard[rr * 9 + cc] != 0 && !SudokuEngine.hasConflict(nextBoard, rr * 9 + cc) } }
            if (rowDone || colDone || boxDone) {
                audio.playMerge(4)
                bursts = listOf(JuiceBurstEvent(++fxCounter, (sc + 0.5f) / 9f, (sr + 0.5f) / 9f, Color(0xFF34D399), 14))
                callout = FloatingCallout(++fxCounter, if (boxDone) "✨ 九宫完成!" else if (rowDone) "✨ 整行完成!" else "✨ 整列完成!", Color(0xFF4ADE80))
            } else {
                audio.playSelect()
            }
            if (isTutorial) {
                val nextEmpty = nextBoard.indexOfFirst { it == 0 }
                if (nextEmpty >= 0) selectedIdx = nextEmpty
            }
            if (SudokuEngine.isSolved(nextBoard)) {
                audio.playVictory()
                if (isTutorial) {
                    storage.markTutorialDone(gameId)
                } else {
                    storage.clearSnapshot(gameId)
                    wins = storage.incrementWins(gameId)
                }
                showWin = true
            } else if (!isTutorial) {
                saveSnap(difficulty, puzzle, nextBoard)
            }
        }
    }

    val tutorialRemaining = if (isTutorial) board.count { it == 0 } else 0
    val tutorialHintNum = if (isTutorial && selectedIdx in 0..80 && board[selectedIdx] == 0) {
        puzzle.solution[selectedIdx]
    } else null

    val tutorialBanner = if (isTutorial && !showWin) {
        if (tutorialHintNum != null) {
            "还剩 $tutorialRemaining 格：高亮格缺少数字 $tutorialHintNum，点击大键盘【$tutorialHintNum】填入！"
        } else "点击空格，按 1~9 不重复规则填入缺失数字！"
    } else null

    MiniGameScaffold(
        game = MiniGameCatalog.sudokuGame,
        palette = palette,
        subtitle = if (isTutorial) "九宫格逻辑教学" else "${difficulty.label} · 已通关 $wins 局",
        isTutorialMode = isTutorial,
        tutorialBannerText = tutorialBanner,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onBackToHub = onBackToHub,
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = { startTutorial() },
        onSkipTutorial = {
            storage.markTutorialDone(gameId)
            startNewGame()
        },
        onRestart = { if (isTutorial) startTutorial() else startNewGame() }
    ) { windowInfo ->
        val selRow = selectedIdx / 9
        val selCol = selectedIdx % 9
        val selVal = board[selectedIdx]

        ResponsiveGameLayout(
            windowInfo = windowInfo,
            boardContent = {
                FitAspectBox(aspectRatio = 1f, modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (palette.isDark) Color(0xFF0F172A) else Color(0xFF94A3B8))
                            .border(2.dp, palette.accentPrimary, RoundedCornerShape(14.dp))
                            .padding(3.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            for (r in 0 until 9) {
                                val bottomThick = (r == 2 || r == 5)
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                        .padding(bottom = if (bottomThick) 2.5.dp else 0.dp)
                                ) {
                                    for (c in 0 until 9) {
                                        val idx = r * 9 + c
                                        val rightThick = (c == 2 || c == 5)
                                        val value = board[idx]
                                        val isFixed = puzzle.initial[idx] != 0
                                        val isSelected = idx == selectedIdx
                                        val isSamePeer = (r == selRow || c == selCol || (r / 3 == selRow / 3 && c / 3 == selCol / 3))
                                        val isSameNum = selVal != 0 && value == selVal
                                        val isConflict = SudokuEngine.hasConflict(board, idx)

                                        val cellBg = when {
                                            isSelected -> palette.accentPrimary.copy(alpha = 0.45f)
                                            isConflict -> Color(0x55EF4444)
                                            isSameNum -> palette.accentSecondary.copy(alpha = 0.28f)
                                            isSamePeer -> if (palette.isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)
                                            else -> if (palette.isDark) Color(0xFF131C31) else Color(0xFFFFFFFF)
                                        }

                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .padding(end = if (rightThick) 2.5.dp else 0.dp)
                                                .background(cellBg)
                                                .border(0.5.dp, palette.surfaceBorder.copy(alpha = 0.55f))
                                                .clickable {
                                                    selectedIdx = idx
                                                    audio.playSelect()
                                                },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (value != 0) {
                                                val popScale = remember(idx, value) { Animatable(if (isFixed) 1f else 0.55f) }
                                                LaunchedEffect(idx, value) {
                                                    if (!isFixed) {
                                                        popScale.animateTo(
                                                            1f,
                                                            spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium)
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = "$value",
                                                    fontSize = if (windowInfo.isTablet) 22.sp else if (windowInfo.seniorMode) 18.sp else 16.sp,
                                                    fontWeight = if (isFixed) FontWeight.ExtraBold else FontWeight.SemiBold,
                                                    color = when {
                                                        isConflict -> Color(0xFFFF6B6B)
                                                        isFixed -> palette.textPrimary
                                                        else -> palette.accentPrimary
                                                    },
                                                    modifier = Modifier.graphicsLayer {
                                                        scaleX = popScale.value
                                                        scaleY = popScale.value
                                                    }
                                                )
                                            } else {
                                                val cellNotes = notes[idx]
                                                if (!cellNotes.isNullOrEmpty()) {
                                                    Text(
                                                        text = cellNotes.sorted().joinToString(""),
                                                        fontSize = 8.sp,
                                                        lineHeight = 9.sp,
                                                        color = palette.textSecondary
                                                    )
                                                }
                                            }
                                        }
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SudokuDifficulty.entries.forEach { d ->
                            GlassChipButton(
                                text = d.label,
                                selected = d == difficulty,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                windowInfo = windowInfo,
                                onClick = { startNewGame(d) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ErgonomicActionButton(
                            text = if (noteMode) "✏️ 笔记:开" else "✏️ 笔记:关",
                            palette = palette,
                            windowInfo = windowInfo,
                            highlighted = noteMode,
                            modifier = Modifier.weight(1f),
                            onClick = { noteMode = !noteMode }
                        )
                        ErgonomicActionButton(
                            text = "💡 填一格",
                            palette = palette,
                            windowInfo = windowInfo,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val target = if (puzzle.initial[selectedIdx] == 0 && board[selectedIdx] != puzzle.solution[selectedIdx]) {
                                    selectedIdx
                                } else {
                                    board.indices.firstOrNull { board[it] != puzzle.solution[it] } ?: -1
                                }
                                if (target >= 0) {
                                    selectedIdx = target
                                    noteMode = false
                                    enterNumber(puzzle.solution[target])
                                }
                            }
                        )
                    }
                }

                // Senior-friendly WIDE 2-Row Number Pad scaling cleanly across all 4 size tiers!
                val padH = windowInfo.sudokuKeyHeight
                val padSp = windowInfo.sudokuKeyFontSize
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (n in 1..5) {
                            SudokuKeyButton(
                                label = "$n",
                                height = padH,
                                fontSize = padSp,
                                highlighted = isTutorial && tutorialHintNum == n,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { enterNumber(n) }
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (n in 6..9) {
                            SudokuKeyButton(
                                label = "$n",
                                height = padH,
                                fontSize = padSp,
                                highlighted = isTutorial && tutorialHintNum == n,
                                palette = palette,
                                modifier = Modifier.weight(1f),
                                onClick = { enterNumber(n) }
                            )
                        }
                        SudokuKeyButton(
                            label = "⌫",
                            height = padH,
                            fontSize = padSp,
                            highlighted = false,
                            palette = palette,
                            modifier = Modifier.weight(1f),
                            onClick = { enterNumber(0) }
                        )
                    }
                }
            }
        )
    }

    val snapPrompt = pendingResume
    if (snapPrompt != null) {
        ResumeGameDialog(
            gameTitle = "🧩 数独谜阵",
            summary = snapPrompt.summary,
            currentPolicy = resumePolicy,
            palette = palette,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                parseSnap(snapPrompt.payload)?.let { (d, p, c) ->
                    difficulty = d
                    puzzle = p
                    board = c
                    selectedIdx = c.indexOfFirst { it == 0 }.coerceAtLeast(0)
                }
                pendingResume = null
            },
            onStartNew = {
                pendingResume = null
                startNewGame()
            }
        )
    }

    if (showWin) {
        SharedGameResultDialog(
            emoji = if (isTutorial) "🎓" else "🎉",
            title = if (isTutorial) "数独教程通关！" else "数独破解成功！",
            message = if (isTutorial) "每行、每列、每宫都不重复填入 1~9，你已经学会啦！"
            else "恭喜完成【${difficulty.label}】难度数独！累计通关 $wins 局。",
            primaryLabel = if (isTutorial) "开始入门数独 →" else "再来一局",
            secondaryLabel = if (isTutorial) "再练一次" else null,
            palette = palette,
            onPrimary = { startNewGame() },
            onSecondary = if (isTutorial) { { startTutorial() } } else null
        )
    }
}

@Composable
private fun SudokuKeyButton(
    label: String,
    height: androidx.compose.ui.unit.Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    highlighted: Boolean,
    palette: GameThemePalette,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlighted) Color(0xFFFFD166) else palette.surfaceGlass)
            .border(
                width = if (highlighted) 2.dp else 1.2.dp,
                color = if (highlighted) Color.White else palette.surfaceBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = fontSize,
            fontWeight = FontWeight.ExtraBold,
            color = if (highlighted) Color(0xFF1E1B4B) else palette.textPrimary
        )
    }
}
