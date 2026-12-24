package com.watersort.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.GameStorage
import com.watersort.game.data.ResumePolicy
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.engine.Bottle
import com.watersort.game.engine.BottleSkin
import com.watersort.game.engine.LevelConfig
import com.watersort.game.engine.LevelGenerator
import com.watersort.game.engine.MAX_EXTRA_BOTTLES
import com.watersort.game.engine.Move
import com.watersort.game.engine.MoveRecord
import com.watersort.game.engine.WaterColor
import com.watersort.game.engine.WaterSortEngine
import com.watersort.game.engine.WaterSortSolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ActivePour(
    val id: Long,
    val fromIndex: Int,
    val toIndex: Int,
    val color: WaterColor,
    val amount: Int,
    val sourceBefore: Bottle,
    val targetBefore: Bottle,
    val resultingBottles: List<Bottle>,
    val targetBecomesComplete: Boolean
)

data class ShakeEvent(
    val bottleIndex: Int,
    val id: Long
)

data class CelebrationBurst(
    val bottleIndex: Int,
    val color: WaterColor,
    val id: Long
)

data class GameUiState(
    val levelNumber: Int = 1,
    val maxUnlockedLevel: Int = 1,
    val totalStars: Int = 0,
    val isTutorialMode: Boolean = false,
    val tutorialStep: Int = 0,
    val tutorialCompletedOnce: Boolean = false,
    val isMysteryLevel: Boolean = false,
    val parMoves: Int = 8,
    val bottles: List<Bottle> = emptyList(),
    val selectedBottleIndex: Int? = null,
    val activePour: ActivePour? = null,
    val moveCount: Int = 0,
    val canUndo: Boolean = false,
    val extraBottlesAdded: Int = 0,
    val maxExtraBottles: Int = MAX_EXTRA_BOTTLES,
    val isWon: Boolean = false,
    val earnedStars: Int = 0,
    val isStuck: Boolean = false,
    val hintMove: Move? = null,
    val isComputingHint: Boolean = false,
    val statusBanner: String? = null,
    val shakeEvent: ShakeEvent? = null,
    val celebrationBurst: CelebrationBurst? = null,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val colorblindSymbols: Boolean = false,
    val bottleSkin: BottleSkin = BottleSkin.CLASSIC_TUBE,
    val themeStyle: AppThemeStyle = AppThemeStyle.STARRY_NIGHT,
    val levelStars: Map<Int, Int> = emptyMap(),
    val showLevelSheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val showRulesSheet: Boolean = false,
    val pendingResumeSummary: String? = null
) {
    /**
     * Returns the exact bottle index the tutorial is prompting the player to tap next.
     */
    val tutorialTargetBottleIndex: Int?
        get() {
            if (!isTutorialMode || isWon || activePour != null) return null
            return when (tutorialStep) {
                0 -> 0 // Select bottle 1
                1 -> 1 // Pour blue into bottle 2
                2 -> 0 // Select bottle 1 again
                3 -> 2 // Pour red into bottle 3
                else -> null
            }
        }

    val tutorialInstruction: String?
        get() {
            if (!isTutorialMode || isWon) return null
            return when (tutorialStep) {
                0 -> "第 1/4 步：点击 1 号瓶，把它拿起来"
                1 -> "第 2/4 步：点击 2 号瓶，顶层同为蓝色即可倒入"
                2 -> "第 3/4 步：装满同色会自动封口！再点 1 号瓶"
                3 -> "第 4/4 步：点击 3 号瓶，把红色液体也装满！"
                else -> null
            }
        }
}

class WaterSortViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = GameStorage(application)
    private val audio = SoundEffectsManager(application)

    private val _uiState = MutableStateFlow(
        GameUiState(
            levelNumber = storage.currentLevel,
            maxUnlockedLevel = storage.maxUnlockedLevel,
            totalStars = storage.getTotalStars(),
            tutorialCompletedOnce = storage.waterSortTutorialCompleted,
            soundEnabled = storage.soundEnabled,
            hapticsEnabled = storage.hapticsEnabled,
            colorblindSymbols = storage.colorblindSymbols,
            bottleSkin = storage.bottleSkin,
            themeStyle = storage.themeStyle,
            levelStars = storage.getAllStars(storage.maxUnlockedLevel)
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var currentLevelConfig: LevelConfig? = null
    private val undoStack = ArrayDeque<MoveRecord>()
    private var eventCounter = 0L
    private var pendingResumePayload: String? = null

    init {
        audio.soundEnabled = storage.soundEnabled
        audio.hapticsEnabled = storage.hapticsEnabled
    }

    fun hasSavedSnapshot(): Boolean = storage.loadInProgressSnapshot() != null

    /**
     * Called when entering Water Sort from the Mini-Game Hub.
     * Respects [resumePolicy] if an unfinished match snapshot exists.
     */
    fun enterWaterSort(forceTutorial: Boolean = false, resumePolicy: ResumePolicy = ResumePolicy.ASK) {
        if (forceTutorial || !storage.waterSortTutorialCompleted) {
            pendingResumePayload = null
            startTutorial()
            return
        }
        val snap = storage.loadInProgressSnapshot()
        if (snap != null) {
            when (resumePolicy) {
                ResumePolicy.AUTO_RESUME -> {
                    if (restoreSnapshot(snap.second)) return
                }
                ResumePolicy.ASK -> {
                    pendingResumePayload = snap.second
                    loadLevel(storage.maxUnlockedLevel, showResumePromptSummary = snap.first)
                    return
                }
                ResumePolicy.ALWAYS_NEW -> {
                    storage.clearInProgressSnapshot()
                }
            }
        }
        pendingResumePayload = null
        loadLevel(storage.maxUnlockedLevel)
    }

    fun confirmResumeSavedGame() {
        val pay = pendingResumePayload ?: storage.loadInProgressSnapshot()?.second
        pendingResumePayload = null
        if (pay == null || !restoreSnapshot(pay)) {
            _uiState.update { it.copy(pendingResumeSummary = null) }
        }
    }

    fun discardSavedGameAndStartFresh() {
        pendingResumePayload = null
        storage.clearInProgressSnapshot()
        _uiState.update { it.copy(pendingResumeSummary = null) }
        loadLevel(storage.maxUnlockedLevel)
    }

    private fun serializeSnapshot(level: Int, moves: Int, extra: Int, bottles: List<Bottle>): String {
        val bottlesEncoded = bottles.joinToString(";") { b ->
            val layers = b.layers.joinToString(",") { it.id.toString() }
            "${b.id}:${b.revealedFromIndex}:$layers"
        }
        return "$level|$moves|$extra|$bottlesEncoded"
    }

    private fun restoreSnapshot(payload: String): Boolean {
        return try {
            val parts = payload.split("|")
            if (parts.size < 4) return false
            val lvl = parts[0].toInt()
            val moves = parts[1].toInt()
            val extra = parts[2].toInt()
            val bottleSpecs = parts[3].split(";").filter { it.isNotBlank() }
            val restored = bottleSpecs.map { spec ->
                val seg = spec.split(":")
                val id = seg[0].toInt()
                val rev = seg[1].toInt()
                val layers = if (seg.size > 2 && seg[2].isNotBlank()) {
                    seg[2].split(",").map { WaterColor.fromId(it.toInt()) }
                } else emptyList()
                Bottle(id = id, layers = layers, revealedFromIndex = rev)
            }
            if (restored.isEmpty()) return false
            val config = LevelGenerator.generateLevel(lvl)
            currentLevelConfig = config
            undoStack.clear()
            val maxUnlocked = storage.maxUnlockedLevel
            val allStars = storage.getAllStars(maxOf(maxUnlocked, 100))
            _uiState.value = GameUiState(
                levelNumber = lvl,
                maxUnlockedLevel = maxUnlocked,
                totalStars = allStars.values.sum(),
                isTutorialMode = false,
                tutorialStep = 0,
                tutorialCompletedOnce = storage.waterSortTutorialCompleted,
                isMysteryLevel = config.isMystery,
                parMoves = config.parMoves,
                bottles = restored,
                moveCount = moves,
                canUndo = false,
                extraBottlesAdded = extra,
                isWon = false,
                isStuck = !WaterSortEngine.hasAnyUsefulMove(restored),
                statusBanner = "已恢复第 $lvl 关残局（已走 $moves 步）",
                soundEnabled = storage.soundEnabled,
                hapticsEnabled = storage.hapticsEnabled,
                colorblindSymbols = storage.colorblindSymbols,
                bottleSkin = storage.bottleSkin,
                themeStyle = storage.themeStyle,
                levelStars = allStars,
                pendingResumeSummary = null
            )
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun startTutorial() {
        undoStack.clear()
        val tutorialConfig = LevelGenerator.generateTutorialLevel()
        currentLevelConfig = tutorialConfig
        _uiState.update {
            it.copy(
                isTutorialMode = true,
                tutorialStep = 0,
                isMysteryLevel = false,
                parMoves = tutorialConfig.parMoves,
                bottles = tutorialConfig.initialBottles,
                selectedBottleIndex = null,
                activePour = null,
                moveCount = 0,
                canUndo = false,
                extraBottlesAdded = 0,
                isWon = false,
                earnedStars = 3,
                isStuck = false,
                hintMove = null,
                isComputingHint = false,
                statusBanner = "欢迎体验新手教程！跟着手指点一点就能学会",
                showLevelSheet = false,
                showSettingsSheet = false,
                showRulesSheet = false
            )
        }
    }

    fun skipOrFinishTutorial() {
        storage.waterSortTutorialCompleted = true
        loadLevel(storage.maxUnlockedLevel)
    }

    /**
     * Loads any chosen level freely WITHOUT overwriting or losing the player's latest frontier progress!
     */
    fun loadLevel(levelNumber: Int, showResumePromptSummary: String? = null) {
        val safeLevel = levelNumber.coerceAtLeast(1)
        undoStack.clear()
        viewModelScope.launch {
            val config = withContext(Dispatchers.Default) {
                LevelGenerator.generateLevel(safeLevel)
            }
            currentLevelConfig = config
            val latestProgress = storage.maxUnlockedLevel
            val allStars = storage.getAllStars(maxOf(latestProgress, safeLevel, 100))

            _uiState.value = GameUiState(
                levelNumber = config.levelNumber,
                maxUnlockedLevel = latestProgress,
                totalStars = allStars.values.sum(),
                isTutorialMode = false,
                tutorialStep = 0,
                tutorialCompletedOnce = storage.waterSortTutorialCompleted,
                isMysteryLevel = config.isMystery,
                parMoves = config.parMoves,
                bottles = config.initialBottles,
                selectedBottleIndex = null,
                activePour = null,
                moveCount = 0,
                canUndo = false,
                extraBottlesAdded = 0,
                isWon = false,
                earnedStars = 0,
                isStuck = false,
                hintMove = null,
                isComputingHint = false,
                statusBanner = if (config.isMystery) "盲盒挑战：倾倒表层解锁隐藏水色！" else null,
                soundEnabled = storage.soundEnabled,
                hapticsEnabled = storage.hapticsEnabled,
                colorblindSymbols = storage.colorblindSymbols,
                bottleSkin = storage.bottleSkin,
                themeStyle = storage.themeStyle,
                levelStars = allStars,
                pendingResumeSummary = showResumePromptSummary
            )
        }
    }

    fun onBottleClick(index: Int) {
        val state = _uiState.value
        if (state.isWon || state.activePour != null) return
        if (index !in state.bottles.indices) return

        // Guided tutorial step enforcement so new players never get confused
        if (state.isTutorialMode) {
            val expected = state.tutorialTargetBottleIndex
            if (expected != null && index != expected) {
                triggerShake(index)
                audio.playInvalid()
                _uiState.update {
                    it.copy(statusBanner = "先跟着手指点击 ${expected + 1} 号瓶试试看 👆")
                }
                return
            }
        }

        val clicked = state.bottles[index]
        val selected = state.selectedBottleIndex

        if (selected == null) {
            if (clicked.isEmpty || clicked.isComplete) {
                if (clicked.isComplete) {
                    triggerShake(index)
                    audio.playInvalid()
                }
                return
            }
            audio.playSelect()
            _uiState.update {
                it.copy(
                    selectedBottleIndex = index,
                    tutorialStep = if (it.isTutorialMode) it.tutorialStep + 1 else it.tutorialStep,
                    statusBanner = null
                )
            }
            return
        }

        if (selected == index) {
            audio.playSelect()
            _uiState.update { it.copy(selectedBottleIndex = null) }
            return
        }

        val source = state.bottles[selected]
        val pourResult = WaterSortEngine.applyPour(state.bottles, selected, index)
        if (pourResult == null) {
            triggerShake(index)
            audio.playInvalid()
            _uiState.update {
                it.copy(
                    selectedBottleIndex = if (!clicked.isEmpty && !clicked.isComplete) index else null
                )
            }
            return
        }

        val (nextBottles, amount) = pourResult
        val color = source.topColor ?: return
        val targetBefore = state.bottles[index]
        val targetAfter = nextBottles[index]

        if (!state.isTutorialMode) {
            undoStack.addLast(
                MoveRecord(
                    bottlesBefore = state.bottles,
                    move = Move(selected, index),
                    pouredCount = amount
                )
            )
        }

        val pourDurationMs = 260 + amount * 95
        audio.playPour(pourDurationMs)

        val pour = ActivePour(
            id = ++eventCounter,
            fromIndex = selected,
            toIndex = index,
            color = color,
            amount = amount,
            sourceBefore = source,
            targetBefore = targetBefore,
            resultingBottles = nextBottles,
            targetBecomesComplete = !targetBefore.isComplete && targetAfter.isComplete
        )

        _uiState.update {
            it.copy(
                selectedBottleIndex = null,
                activePour = pour,
                hintMove = null,
                statusBanner = null
            )
        }
    }

    fun onPourAnimationFinished(pourId: Long) {
        val state = _uiState.value
        val pour = state.activePour ?: return
        if (pour.id != pourId) return

        val nextBottles = pour.resultingBottles
        val nextMoveCount = state.moveCount + 1
        val solved = WaterSortEngine.isSolved(nextBottles)
        val stuck = !state.isTutorialMode && !solved && !WaterSortEngine.hasAnyUsefulMove(nextBottles)

        val burst = if (pour.targetBecomesComplete) {
            if (!solved) audio.playBottleComplete()
            CelebrationBurst(
                bottleIndex = pour.toIndex,
                color = pour.color,
                id = ++eventCounter
            )
        } else {
            state.celebrationBurst
        }

        if (state.isTutorialMode) {
            if (solved) {
                audio.playVictory()
                storage.waterSortTutorialCompleted = true
            }
            _uiState.update {
                it.copy(
                    bottles = nextBottles,
                    activePour = null,
                    moveCount = nextMoveCount,
                    tutorialStep = it.tutorialStep + 1,
                    tutorialCompletedOnce = if (solved) true else it.tutorialCompletedOnce,
                    isWon = solved,
                    celebrationBurst = burst
                )
            }
            return
        }

        var earnedStars = 0
        var maxUnlocked = state.maxUnlockedLevel
        var updatedStars = state.levelStars
        if (solved) {
            audio.playVictory()
            storage.clearInProgressSnapshot()
            earnedStars = WaterSortEngine.calculateStars(
                moves = nextMoveCount,
                parMoves = state.parMoves,
                extraBottlesUsed = state.extraBottlesAdded
            )
            storage.saveStars(state.levelNumber, earnedStars)
            if (state.levelNumber + 1 > maxUnlocked) {
                maxUnlocked = state.levelNumber + 1
                storage.maxUnlockedLevel = maxUnlocked
                storage.currentLevel = maxUnlocked
            }
            updatedStars = storage.getAllStars(maxOf(maxUnlocked, state.levelNumber, 100))
        } else {
            val pay = serializeSnapshot(state.levelNumber, nextMoveCount, state.extraBottlesAdded, nextBottles)
            storage.saveInProgressSnapshot("第 ${state.levelNumber} 关 · 已走 $nextMoveCount 步", pay)
        }

        _uiState.update {
            it.copy(
                bottles = nextBottles,
                activePour = null,
                moveCount = nextMoveCount,
                canUndo = undoStack.isNotEmpty(),
                isWon = solved,
                earnedStars = earnedStars,
                maxUnlockedLevel = maxUnlocked,
                totalStars = updatedStars.values.sum(),
                levelStars = updatedStars,
                isStuck = stuck,
                celebrationBurst = burst,
                statusBanner = if (stuck) "没有可倒的组合啦，试试撤销或加个空瓶吧！" else it.statusBanner
            )
        }
    }

    fun undo() {
        val state = _uiState.value
        if (state.activePour != null || state.isWon || state.isTutorialMode) return
        val record = undoStack.removeLastOrNull() ?: return
        audio.playUndo()
        val stuck = !WaterSortEngine.hasAnyUsefulMove(record.bottlesBefore)
        val nextMoves = (state.moveCount - 1).coerceAtLeast(0)
        if (nextMoves == 0 && state.extraBottlesAdded == 0) {
            storage.clearInProgressSnapshot()
        } else {
            val pay = serializeSnapshot(state.levelNumber, nextMoves, state.extraBottlesAdded, record.bottlesBefore)
            storage.saveInProgressSnapshot("第 ${state.levelNumber} 关 · 已走 $nextMoves 步", pay)
        }
        _uiState.update {
            it.copy(
                bottles = record.bottlesBefore,
                selectedBottleIndex = null,
                moveCount = nextMoves,
                canUndo = undoStack.isNotEmpty(),
                isStuck = stuck,
                hintMove = null,
                statusBanner = null
            )
        }
    }

    fun restartLevel() {
        val state = _uiState.value
        if (state.activePour != null) return
        if (state.isTutorialMode) {
            startTutorial()
            return
        }
        val config = currentLevelConfig ?: return
        undoStack.clear()
        storage.clearInProgressSnapshot()
        audio.playUndo()
        _uiState.update {
            it.copy(
                bottles = config.initialBottles,
                selectedBottleIndex = null,
                moveCount = 0,
                canUndo = false,
                extraBottlesAdded = 0,
                isWon = false,
                earnedStars = 0,
                isStuck = false,
                hintMove = null,
                statusBanner = if (config.isMystery) "盲盒挑战：倾倒表层解锁隐藏水色！" else null
            )
        }
    }

    fun addExtraBottle() {
        val state = _uiState.value
        if (state.activePour != null || state.isWon || state.isTutorialMode) return
        if (state.extraBottlesAdded >= state.maxExtraBottles) {
            audio.playInvalid()
            _uiState.update { it.copy(statusBanner = "本关最多可额外增加 ${state.maxExtraBottles} 个空瓶") }
            return
        }
        audio.playBottleComplete()
        val nextId = (state.bottles.maxOfOrNull { it.id } ?: 0) + 1
        val newBottles = state.bottles + Bottle(id = nextId, layers = emptyList())
        _uiState.update {
            it.copy(
                bottles = newBottles,
                extraBottlesAdded = it.extraBottlesAdded + 1,
                isStuck = false,
                hintMove = null,
                statusBanner = "已添加 1 个新空瓶！"
            )
        }
    }

    fun requestHint() {
        val state = _uiState.value
        if (state.activePour != null || state.isWon || state.isComputingHint || state.isTutorialMode) return

        _uiState.update { it.copy(isComputingHint = true, statusBanner = "AI 正在推演最优步骤...") }
        val snapshot = state.bottles

        viewModelScope.launch {
            val move = withContext(Dispatchers.Default) {
                WaterSortSolver.findNextHint(snapshot)
            }
            if (move != null) {
                audio.playSelect()
                _uiState.update {
                    it.copy(
                        isComputingHint = false,
                        hintMove = move,
                        selectedBottleIndex = move.fromIndex,
                        statusBanner = "提示：将 ${move.fromIndex + 1} 号瓶倒入 ${move.toIndex + 1} 号瓶"
                    )
                }
            } else {
                audio.playInvalid()
                _uiState.update {
                    it.copy(
                        isComputingHint = false,
                        hintMove = null,
                        statusBanner = "当前局面无解，建议撤销几步或点「加空瓶」！"
                    )
                }
            }
        }
    }

    fun nextLevel() {
        loadLevel(_uiState.value.levelNumber + 1)
    }

    fun setShowLevelSheet(show: Boolean) {
        _uiState.update { it.copy(showLevelSheet = show) }
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.update { it.copy(showSettingsSheet = show) }
    }

    fun setShowRulesSheet(show: Boolean) {
        _uiState.update { it.copy(showRulesSheet = show) }
    }

    fun toggleSound(enabled: Boolean) {
        storage.soundEnabled = enabled
        audio.soundEnabled = enabled
        _uiState.update { it.copy(soundEnabled = enabled) }
        if (enabled) audio.playSelect()
    }

    fun toggleHaptics(enabled: Boolean) {
        storage.hapticsEnabled = enabled
        audio.hapticsEnabled = enabled
        _uiState.update { it.copy(hapticsEnabled = enabled) }
    }

    fun toggleColorblindSymbols(enabled: Boolean) {
        storage.colorblindSymbols = enabled
        _uiState.update { it.copy(colorblindSymbols = enabled) }
    }

    fun setBottleSkin(skin: BottleSkin) {
        storage.bottleSkin = skin
        audio.playSelect()
        _uiState.update { it.copy(bottleSkin = skin) }
    }

    fun setThemeStyle(style: AppThemeStyle) {
        storage.themeStyle = style
        audio.playSelect()
        _uiState.update { it.copy(themeStyle = style) }
    }

    private fun triggerShake(bottleIndex: Int) {
        _uiState.update {
            it.copy(shakeEvent = ShakeEvent(bottleIndex = bottleIndex, id = ++eventCounter))
        }
    }

    override fun onCleared() {
        super.onCleared()
        audio.release()
    }
}
