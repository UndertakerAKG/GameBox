package com.watersort.game.games.starwatch

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.rememberAdaptiveWindowInfo
import com.watersort.game.ui.theme.GameThemePalette
import kotlinx.coroutines.delay
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private val SwBgDeep = Color(0xFF07171E)
private val SwPanelBg = Color(0xFF0D252E)
private val SwPanelLight = Color(0xFF143540)
private val SwGold = Color(0xFFEFCE83)
private val SwGoldBright = Color(0xFFFFE9A6)
private val SwTextMain = Color(0xFFF3ECE0)
private val SwTextMuted = Color(0xFF9FB8B5)
private val SwEmerald = Color(0xFF39C68E)
private val SwCyan = Color(0xFF5AD1FF)
private val SwDanger = Color(0xFFF06D68)

private val TUTORIAL_TEXTS = listOf(
    "1/7 点击「翡翠箭塔」",
    "2/7 点击战场任意空法阵建塔",
    "3/7 点击「开始第 1 波」召唤敌袭",
    "4/7 点击「寒霜禁锢」准备施法",
    "5/7 点击怪物附近释放寒霜禁锢",
    "6/7 点击地图上刚建好的箭塔",
    "7/7 点击「升级」完成新兵训练"
)

/**
 * 100% Pure Native 星界守望 (Astral Bastion — 100-Level Tower Defense + 50-Monster Bestiary + 12 BGM Jukebox).
 * Zero WebView / Zero HTML5 — runs natively via Jetpack Compose / Compose Multiplatform Canvas + native audio.
 */
@Composable
fun StarwatchGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_STARWATCH
    val windowInfo = rememberAdaptiveWindowInfo(controlSizeTier)
    val assets = rememberStarwatchAssetCache()
    val bgm = rememberStarwatchBgmPlayer()

    var progress by remember { mutableStateOf(StarwatchPersistence.loadProgress(storage)) }
    var musicSettings by remember { mutableStateOf(StarwatchPersistence.loadMusicSettings(storage)) }

    // Menu state
    var showRules by remember { mutableStateOf(false) }
    var showBestiary by remember { mutableStateOf(false) }
    var showSpecialModes by remember { mutableStateOf(false) }
    var selectedChapter by remember {
        val nextIdx = StarwatchCatalog.CAMPAIGN_LEVELS.indexOfFirst { lv ->
            val i = lv.number - 1
            (progress.stars[lv.id] ?: 0) == 0 && (i == 0 || (progress.stars[StarwatchCatalog.CAMPAIGN_LEVELS[i - 1].id] ?: 0) > 0)
        }.coerceAtLeast(0)
        mutableIntStateOf((nextIdx / 10).coerceIn(0, 9))
    }

    // Active battle state
    var engine by remember { mutableStateOf<StarwatchGameEngine?>(null) }
    var levelIndex by remember { mutableIntStateOf(0) }
    var currentMode by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    var armedBuild by remember { mutableStateOf("") }
    var armedSkill by remember { mutableStateOf("") }
    var frameTick by remember { mutableLongStateOf(0L) }
    var noticeText by remember { mutableStateOf<String?>(null) }
    var noticeNonce by remember { mutableIntStateOf(0) }

    // Tutorial state
    var tutorialActive by remember { mutableStateOf(false) }
    var tutorialStep by remember { mutableIntStateOf(0) }
    var pendingStart by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var showTutorialCompleteModal by remember { mutableStateOf(false) }

    // Battle overlays
    var showJukebox by remember { mutableStateOf(false) }
    var jukeboxWasPaused by remember { mutableStateOf(false) }
    var showStageInfo by remember { mutableStateOf(false) }
    var stageInfoWasPaused by remember { mutableStateOf(false) }
    var introQueue by remember { mutableStateOf<List<String>>(emptyList()) }
    var introPausedBattle by remember { mutableStateOf(false) }
    var battleEnded by remember { mutableStateOf(false) }
    var lastWinStars by remember { mutableIntStateOf(0) }

    // BGM Jukebox state
    var playlist by remember { mutableStateOf<List<Int>>(listOf(0)) }
    var playlistCursor by remember { mutableIntStateOf(0) }
    var currentSongIdx by remember { mutableIntStateOf(-1) }
    var lockedSong by remember { mutableStateOf(false) }
    var bossSongIdx by remember { mutableIntStateOf(-1) }

    fun persistProgress(updated: StarwatchProgress) {
        progress = updated
        StarwatchPersistence.saveProgress(storage, gameId, updated)
    }

    fun persistMusic(updated: StarwatchMusicSettings) {
        musicSettings = updated
        StarwatchPersistence.saveMusicSettings(storage, updated)
        if (!updated.enabled || updated.volume <= 0.001f) {
            bgm.pause()
        } else {
            bgm.setVolume(updated.volume)
            if (currentSongIdx >= 0 && engine != null) {
                bgm.play(StarwatchCatalog.SONGS[currentSongIdx].assetPath, updated.volume, lockedSong)
            }
        }
    }

    fun showNotice(msg: String) {
        noticeText = msg
        noticeNonce++
    }

    fun playSong(index: Int, restart: Boolean = false) {
        val idx = index.coerceIn(0, StarwatchCatalog.SONGS.lastIndex)
        currentSongIdx = idx
        if (musicSettings.enabled && musicSettings.volume > 0.001f) {
            bgm.play(
                assetPath = StarwatchCatalog.SONGS[idx].assetPath,
                volume = musicSettings.volume,
                loop = lockedSong,
                restart = restart
            )
        } else {
            bgm.pause()
        }
    }

    fun activeAutoSong(): Int = if (bossSongIdx >= 0) bossSongIdx else playlist.getOrElse(playlistCursor) { 0 }

    fun startMusicForLevel(lv: StarwatchLevelDef) {
        lockedSong = false
        bossSongIdx = -1
        playlist = StarwatchCatalog.playlistFor(lv)
        playlistCursor = 0
        playSong(activeAutoSong(), restart = true)
    }

    fun stopMusic() {
        bgm.stop()
        currentSongIdx = -1
        bossSongIdx = -1
        lockedSong = false
        showJukebox = false
    }

    fun exitToMenu() {
        stopMusic()
        engine = null
        paused = false
        armedBuild = ""
        armedSkill = ""
        tutorialActive = false
        pendingStart = null
        showTutorialCompleteModal = false
        introQueue = emptyList()
        showStageInfo = false
        battleEnded = false
    }

    fun launchBattle(idx: Int, modeId: String = "", forceTraining: Boolean = false) {
        if (!forceTraining && !progress.tutorialComplete) {
            pendingStart = idx to modeId
            launchBattle(0, "", forceTraining = true)
            return
        }
        if (modeId.isEmpty() && !forceTraining) {
            selectedChapter = (idx / 10).coerceIn(0, 9)
        }
        val lv = when {
            forceTraining -> StarwatchCatalog.makeTutorialLevel()
            modeId.isNotEmpty() -> StarwatchCatalog.makeModeLevel(modeId)
            else -> StarwatchCatalog.CAMPAIGN_LEVELS[idx.coerceIn(0, StarwatchCatalog.CAMPAIGN_LEVELS.lastIndex)]
        }
        val eng = StarwatchGameEngine(lv)
        eng.onEvent = { ev ->
            when (ev) {
                StarwatchEvent.BUILD, StarwatchEvent.UPGRADE, StarwatchEvent.TUNE -> audio.playSelect()
                StarwatchEvent.SELL -> audio.playUndo()
                StarwatchEvent.CANNON, StarwatchEvent.METEOR, StarwatchEvent.BOOM -> audio.playMerge(3)
                StarwatchEvent.FREEZE -> audio.playMerge(2)
                StarwatchEvent.LEAK -> audio.playInvalid()
                StarwatchEvent.WAVE_START -> {
                    audio.playSelect()
                    val danger = eng.isCurrentWaveBoss()
                    val nextBoss = if (danger) {
                        if (lv.number >= 81 || (lv.mode == "endless" && (eng.waveIndex + 1) % 10 == 0)) 11 else 10
                    } else -1
                    if (bossSongIdx != nextBoss) {
                        bossSongIdx = nextBoss
                        if (!lockedSong) playSong(activeAutoSong())
                    }
                }
                StarwatchEvent.BOSS_WAVE -> audio.playMerge(4)
                StarwatchEvent.WAVE_CLEARED -> {
                    audio.playBottleComplete()
                    if (lv.mode == "endless") {
                        val best = max(progress.endlessBest, eng.waveIndex + 1)
                        if (best != progress.endlessBest) {
                            persistProgress(progress.copy(endlessBest = best))
                        }
                    }
                }
                StarwatchEvent.VICTORY -> audio.playVictory()
                StarwatchEvent.DEFEAT -> audio.playGameOver()
            }
        }
        tutorialActive = forceTraining
        tutorialStep = 0
        showTutorialCompleteModal = false
        levelIndex = idx
        currentMode = modeId
        paused = false
        armedBuild = ""
        armedSkill = ""
        introQueue = emptyList()
        showStageInfo = false
        battleEnded = false
        lastWinStars = 0
        engine = eng
        startMusicForLevel(lv)
        if (!forceTraining) {
            showNotice(lv.rule?.let { "${it.name} · ${it.desc}" } ?: "选择守护塔，点击空法阵建造")
        }
    }

    fun triggerNextWaveWithIntro(eng: StarwatchGameEngine) {
        if (eng.waveActive || eng.state != StarwatchState.PLAYING) return
        if (tutorialActive && tutorialStep != 2) return
        val unseen = eng.nextWaveEnemyTypes().filter { t ->
            StarwatchCatalog.ENEMIES.containsKey(t) && t !in progress.seenEnemies
        }
        if (unseen.isNotEmpty()) {
            introPausedBattle = paused
            paused = true
            introQueue = unseen
            return
        }
        val bonus = eng.callNextWave()
        if (bonus >= 0) {
            if (tutorialActive && tutorialStep == 2) tutorialStep = 3
            if (bonus > 0) showNotice("提前召唤奖励 ✦ +$bonus")
            frameTick++
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            bgm.release()
            assets.clear()
        }
    }

    // Auto-dismiss toast banner
    LaunchedEffect(noticeNonce) {
        if (noticeText != null) {
            delay(2200)
            noticeText = null
        }
    }

    // 60/120fps native game loop + BGM playlist auto-advance
    LaunchedEffect(engine, paused, battleEnded, showTutorialCompleteModal) {
        val eng = engine ?: return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                } else {
                    val dt = ((now - lastNanos) / 1_000_000_000.0).toFloat().coerceIn(0f, 0.08f)
                    lastNanos = now
                    if (!paused && !showTutorialCompleteModal) {
                        eng.update(dt)
                    }
                    // Auto-advance BGM playlist
                    if (musicSettings.enabled && !lockedSong && bgm.consumeFinished()) {
                        if (bossSongIdx < 0 && playlist.isNotEmpty()) {
                            playlistCursor = (playlistCursor + 1) % playlist.size
                        }
                        playSong(activeAutoSong(), restart = true)
                    }
                    // Check battle end
                    if (!tutorialActive && !battleEnded &&
                        (eng.state == StarwatchState.VICTORY || eng.state == StarwatchState.DEFEAT)
                    ) {
                        battleEnded = true
                        if (eng.state == StarwatchState.VICTORY) {
                            val st = eng.stars()
                            lastWinStars = st
                            if (currentMode.isNotEmpty()) {
                                persistProgress(progress.copy(modeWins = progress.modeWins + currentMode))
                            } else {
                                val prev = progress.stars[eng.level.id] ?: 0
                                if (st > prev) {
                                    persistProgress(progress.copy(stars = progress.stars + (eng.level.id to st)))
                                }
                            }
                        }
                    }
                    frameTick++
                }
            }
        }
    }

    val subtitleText = when {
        engine != null -> {
            val lv = engine!!.level
            if (lv.number > 0) "第 ${lv.number} 关 · ${lv.name}" else lv.name
        }
        progress.clearedLevels > 0 -> "已通 ${progress.clearedLevels}/100 关 · ★${progress.totalStars} · 纯原生"
        else -> "100关原生塔防 · 50种怪物图鉴 · 12首原声"
    }

    MiniGameScaffold(
        game = MiniGameCatalog.starwatchGame,
        palette = palette,
        subtitle = subtitleText,
        isTutorialMode = false,
        tutorialBannerText = null,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        immersiveFullBleed = true,
        onOpenLevels = null,
        onBackToHub = {
            if (engine != null) exitToMenu() else onBackToHub()
        },
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = {
            showRules = false
            launchBattle(0, "", forceTraining = true)
        },
        onSkipTutorial = {},
        onRestart = {
            audio.playSelect()
            val cur = engine
            if (cur != null) {
                launchBattle(levelIndex, currentMode, forceTraining = tutorialActive)
            }
        }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(SwBgDeep)
        ) {
            val activeEngine = engine
            if (activeEngine == null) {
                StarwatchCampaignMenu(
                    progress = progress,
                    musicSettings = musicSettings,
                    selectedChapter = selectedChapter,
                    showSpecialModes = showSpecialModes,
                    assets = assets,
                    isWide = windowInfo.isLandscape || windowInfo.isTablet,
                    isTablet = windowInfo.isTablet,
                    onSelectChapter = { selectedChapter = it; showSpecialModes = false },
                    onToggleSpecial = { showSpecialModes = !showSpecialModes },
                    onToggleMusic = {
                        val nextOn = !musicSettings.enabled
                        val nextVol = if (nextOn && musicSettings.volume <= 0.01f) 0.35f else musicSettings.volume
                        persistMusic(StarwatchMusicSettings(nextOn, nextVol))
                    },
                    onOpenBestiary = { showBestiary = true },
                    onQuickContinue = {
                        val nextIdx = StarwatchCatalog.CAMPAIGN_LEVELS.indexOfFirst { lv ->
                            val i = lv.number - 1
                            (progress.stars[lv.id] ?: 0) == 0 &&
                                (i == 0 || (progress.stars[StarwatchCatalog.CAMPAIGN_LEVELS[i - 1].id] ?: 0) > 0)
                        }.coerceAtLeast(0)
                        launchBattle(nextIdx)
                    },
                    onStartLevel = { idx -> launchBattle(idx) },
                    onStartMode = { modeId -> launchBattle(0, modeId) },
                    onStartBootcamp = { launchBattle(0, "", forceTraining = true) }
                )
            } else {
                StarwatchBattleView(
                    engine = activeEngine,
                    frameTick = frameTick,
                    assets = assets,
                    armedBuild = armedBuild,
                    armedSkill = armedSkill,
                    paused = paused,
                    musicEnabled = musicSettings.enabled,
                    currentSongTitle = if (currentSongIdx in StarwatchCatalog.SONGS.indices) StarwatchCatalog.SONGS[currentSongIdx].title else "战场音乐",
                    tutorialActive = tutorialActive,
                    tutorialStep = tutorialStep,
                    currentMode = currentMode,
                    levelIndex = levelIndex,
                    controlSizeTier = controlSizeTier,
                    isLandscape = windowInfo.isLandscape,
                    isTablet = windowInfo.isTablet,
                    noticeText = noticeText,
                    onTapField = { vx, vy ->
                        if (paused || activeEngine.state != StarwatchState.PLAYING) return@StarwatchBattleView
                        if (tutorialActive && tutorialStep !in listOf(1, 4, 5)) return@StarwatchBattleView
                        if (armedSkill.isNotEmpty()) {
                            var tx = vx
                            var ty = vy
                            if (tutorialActive && tutorialStep == 4) {
                                val nearest = activeEngine.enemies.minByOrNull { hypot((vx - it.x).toDouble(), (vy - it.y).toDouble()) }
                                if (nearest != null) {
                                    tx = nearest.x; ty = nearest.y
                                } else {
                                    tx = activeEngine.spawnPt.x; ty = activeEngine.spawnPt.y
                                }
                            }
                            val ok = if (armedSkill == "meteor") activeEngine.castMeteor(tx, ty) else activeEngine.castFreeze(tx, ty)
                            if (!ok) showNotice("魔法正在冷却")
                            armedSkill = ""
                            if (tutorialActive && tutorialStep == 4 && ok) tutorialStep = 5
                            frameTick++
                            return@StarwatchBattleView
                        }
                        val hitPlot = activeEngine.plots
                            .map { p ->
                                val dyAdj = if (p.tower != null) max(0f, min(56f, p.y - vy)) else 0f
                                p to hypot((vx - p.x).toDouble(), (vy - p.y + dyAdj).toDouble()).toFloat()
                            }
                            .filter { it.second < 42f * activeEngine.scale }
                            .minByOrNull { it.second }?.first

                        if (hitPlot == null) {
                            if (!tutorialActive) {
                                armedBuild = ""
                                activeEngine.selectedTowerId = 0
                                frameTick++
                            }
                            return@StarwatchBattleView
                        }
                        val existingTower = hitPlot.tower
                        if (existingTower != null) {
                            armedBuild = ""
                            activeEngine.selectedTowerId = existingTower.id
                            if (tutorialActive && tutorialStep == 5) tutorialStep = 6
                            frameTick++
                            return@StarwatchBattleView
                        }
                        if (tutorialActive && tutorialStep == 5) return@StarwatchBattleView
                        if (armedBuild.isEmpty()) {
                            showNotice("请先选择一座防御塔")
                            return@StarwatchBattleView
                        }
                        val err = activeEngine.buildTower(hitPlot.id, armedBuild)
                        if (err != null) {
                            showNotice(err)
                        } else {
                            if (tutorialActive || (currentMode.isEmpty() && levelIndex == 0 && activeEngine.waveIndex < 0)) {
                                armedBuild = ""
                            }
                            showNotice("守护塔已部署")
                            if (tutorialActive && tutorialStep == 1) tutorialStep = 2
                            frameTick++
                        }
                    },
                    onSelectBuild = { key ->
                        if (tutorialActive && (tutorialStep != 0 || key != "arrow")) return@StarwatchBattleView
                        armedBuild = if (armedBuild == key) "" else key
                        armedSkill = ""
                        activeEngine.selectedTowerId = 0
                        if (tutorialActive && tutorialStep == 0 && armedBuild == "arrow") tutorialStep = 1
                        if (armedBuild.isNotEmpty()) {
                            showNotice("点击空法阵建造${StarwatchCatalog.TOWERS[key]?.name ?: ""}")
                        }
                        frameTick++
                    },
                    onSelectSkill = { key ->
                        if (paused) return@StarwatchBattleView
                        if (tutorialActive && (tutorialStep != 3 || key != "freeze")) return@StarwatchBattleView
                        val cd = if (key == "meteor") activeEngine.meteorCd else activeEngine.freezeCd
                        if (cd > 0f) {
                            showNotice("魔法正在冷却")
                            return@StarwatchBattleView
                        }
                        armedSkill = if (armedSkill == key) "" else key
                        armedBuild = ""
                        activeEngine.selectedTowerId = 0
                        if (tutorialActive && tutorialStep == 3 && armedSkill == "freeze") tutorialStep = 4
                        showNotice(if (armedSkill.isNotEmpty()) "点击战场施放魔法" else "已取消施法")
                        frameTick++
                    },
                    onCallNextWave = { triggerNextWaveWithIntro(activeEngine) },
                    onToggleSpeed = {
                        if (!tutorialActive) {
                            activeEngine.speed = if (activeEngine.speed == 1) 2 else 1
                            frameTick++
                        }
                    },
                    onTogglePause = {
                        if (!tutorialActive) {
                            paused = !paused
                            showNotice(if (paused) "游戏已暂停" else "继续守护")
                        }
                    },
                    onOpenStageInfo = {
                        stageInfoWasPaused = paused
                        paused = true
                        showStageInfo = true
                    },
                    onOpenJukebox = {
                        jukeboxWasPaused = paused
                        paused = true
                        showJukebox = true
                    },
                    onExitBattle = { exitToMenu() },
                    onSkipTutorial = {
                        tutorialActive = false
                        persistProgress(progress.copy(tutorialComplete = true))
                        val next = pendingStart ?: (0 to "")
                        pendingStart = null
                        launchBattle(next.first, next.second)
                    },
                    onUpgradeSelected = { tid ->
                        if (activeEngine.upgradeTower(tid)) {
                            showNotice("守护塔升级成功")
                            if (tutorialActive && tutorialStep == 6) {
                                tutorialActive = false
                                persistProgress(progress.copy(tutorialComplete = true))
                                paused = true
                                showTutorialCompleteModal = true
                            }
                            frameTick++
                        }
                    },
                    onTuneSelected = { tid ->
                        if (!tutorialActive && activeEngine.tuneTower(tid)) {
                            val tunePct = (activeEngine.getTower(tid)?.tune ?: 0) * 8
                            showNotice("本塔攻击 +$tunePct%")
                            frameTick++
                        }
                    },
                    onSellSelected = { tid ->
                        if (!tutorialActive) {
                            val v = activeEngine.sellTower(tid)
                            if (v > 0) showNotice("已出售守护塔 ✦ +$v")
                            frameTick++
                        }
                    },
                    onDeselectTower = {
                        if (!tutorialActive) {
                            activeEngine.selectedTowerId = 0
                            frameTick++
                        }
                    }
                )
            }
        }
    }

    // ---- MODALS & DIALOGS ----

    if (showBestiary) {
        StarwatchBestiaryDialog(
            progress = progress,
            assets = assets,
            onDismiss = { showBestiary = false }
        )
    }

    if (showJukebox && engine != null) {
        StarwatchJukeboxDialog(
            musicSettings = musicSettings,
            currentSongIdx = currentSongIdx,
            locked = lockedSong,
            bossActive = bossSongIdx >= 0,
            onPickSong = { idx ->
                lockedSong = true
                val vol = if (musicSettings.volume <= 0.01f) 0.35f else musicSettings.volume
                persistMusic(StarwatchMusicSettings(true, vol))
                playSong(idx, restart = true)
            },
            onPrev = {
                lockedSong = true
                val next = ((if (currentSongIdx < 0) 0 else currentSongIdx) + StarwatchCatalog.SONGS.size - 1) % StarwatchCatalog.SONGS.size
                playSong(next, restart = true)
            },
            onNext = {
                lockedSong = true
                val next = ((if (currentSongIdx < 0) -1 else currentSongIdx) + 1) % StarwatchCatalog.SONGS.size
                playSong(next, restart = true)
            },
            onFollowBattle = {
                lockedSong = false
                bgm.setLooping(false)
                playSong(activeAutoSong())
            },
            onToggleMute = {
                val nextOn = !musicSettings.enabled
                val vol = if (nextOn && musicSettings.volume <= 0.01f) 0.35f else musicSettings.volume
                persistMusic(StarwatchMusicSettings(nextOn, vol))
            },
            onVolumeChange = { v ->
                persistMusic(StarwatchMusicSettings(v > 0.01f, v))
            },
            onDismiss = {
                showJukebox = false
                paused = jukeboxWasPaused
            }
        )
    }

    if (showStageInfo && engine != null) {
        val eng = engine!!
        StarwatchStageInfoDialog(
            engine = eng,
            progress = progress,
            onDismiss = {
                showStageInfo = false
                paused = stageInfoWasPaused
            }
        )
    }

    if (introQueue.isNotEmpty() && engine != null) {
        val curType = introQueue.first()
        val def = StarwatchCatalog.ENEMIES[curType]
        if (def != null) {
            StarwatchEnemyIntroDialog(
                def = def,
                remainingCount = introQueue.size - 1,
                assets = assets,
                onAcknowledge = {
                    persistProgress(progress.copy(seenEnemies = progress.seenEnemies + curType))
                    val rest = introQueue.drop(1)
                    introQueue = rest
                    if (rest.isEmpty()) {
                        paused = introPausedBattle
                        val eng = engine
                        if (eng != null && !eng.waveActive) {
                            val bonus = eng.callNextWave()
                            if (bonus >= 0 && tutorialActive && tutorialStep == 2) tutorialStep = 3
                            if (bonus > 0) showNotice("提前召唤奖励 ✦ +$bonus")
                            frameTick++
                        }
                    }
                }
            )
        }
    }

    if (showTutorialCompleteModal) {
        StarwatchSimpleResultDialog(
            icon = "✦",
            title = "训练完成",
            message = "你已经掌握建塔、召唤敌袭、施放魔法与升级防御塔。现在，开启百关星界守护之旅！",
            primaryLabel = "开始冒险",
            secondaryLabel = "返回地图",
            onPrimary = {
                showTutorialCompleteModal = false
                val next = pendingStart ?: (0 to "")
                pendingStart = null
                launchBattle(next.first, next.second)
            },
            onSecondary = {
                showTutorialCompleteModal = false
                exitToMenu()
            }
        )
    }

    if (battleEnded && engine != null) {
        val eng = engine!!
        val win = eng.state == StarwatchState.VICTORY
        val canGoNext = win && currentMode.isEmpty() && levelIndex < StarwatchCatalog.CAMPAIGN_LEVELS.lastIndex
        StarwatchSimpleResultDialog(
            icon = if (win) "★".repeat(lastWinStars.coerceIn(1, 3)) else "✧",
            title = when {
                win -> "守护成功"
                currentMode == "endless" -> "守望结束"
                else -> "结界破碎"
            },
            message = when {
                currentMode == "endless" -> "本次守住 ${eng.waveIndex} 波 · 历史最高 ${progress.endlessBest} 波"
                win -> "成功守住 ${eng.level.name}！剩余结界生命 ${eng.lives}/${eng.maxLives}。"
                else -> "暗影暂时突破了防线，调整防御塔搭配再试一次吧！"
            },
            primaryLabel = if (canGoNext) "前往下一战场" else "再次挑战",
            secondaryLabel = "返回地图",
            onPrimary = {
                if (canGoNext) launchBattle(levelIndex + 1)
                else launchBattle(levelIndex, currentMode)
            },
            onSecondary = { exitToMenu() }
        )
    }
}

@Composable
private fun StarwatchCampaignMenu(
    progress: StarwatchProgress,
    musicSettings: StarwatchMusicSettings,
    selectedChapter: Int,
    showSpecialModes: Boolean,
    assets: StarwatchAssetCache,
    isWide: Boolean,
    isTablet: Boolean,
    onSelectChapter: (Int) -> Unit,
    onToggleSpecial: () -> Unit,
    onToggleMusic: () -> Unit,
    onOpenBestiary: () -> Unit,
    onQuickContinue: () -> Unit,
    onStartLevel: (Int) -> Unit,
    onStartMode: (String) -> Unit,
    onStartBootcamp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A2029), SwBgDeep)))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top hero action bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SwPanelBg)
                .border(1.dp, SwGold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "✦ ${progress.totalStars} / 300 守护之星",
                    color = SwGoldBright,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
                Text(
                    text = "已通 ${progress.clearedLevels}/100 关 · 图鉴 ${progress.seenEnemies.size}/${StarwatchCatalog.ROSTER_ORDER.size} · 纯原生引擎",
                    color = SwTextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SwSmallPill("📖 图鉴", SwPanelLight, SwGold, onClick = onOpenBestiary)
            SwSmallPill(if (showSpecialModes) "🗺 战役" else "⚡ 玩法", SwPanelLight, SwCyan, onClick = onToggleSpecial)
            SwSmallPill(if (musicSettings.enabled) "♫" else "静", SwPanelLight, SwTextMain, onClick = onToggleMusic)
            SwSmallPill("▶ 继续", Color(0xFF2B8C67), Color.White, onClick = onQuickContinue)
        }

        if (!showSpecialModes) {
            // 10-Chapter selector strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StarwatchCatalog.CHAPTERS.forEachIndexed { idx, name ->
                    val selected = idx == selectedChapter
                    val chStars = (idx * 10 + 1..idx * 10 + 10).sumOf { progress.stars["lv$it"] ?: 0 }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) SwGold.copy(alpha = 0.22f) else SwPanelBg)
                            .border(
                                1.2.dp,
                                if (selected) SwGold else Color(0xFF234A56),
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectChapter(idx) }
                            .padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${idx + 1} · $name",
                                color = if (selected) SwGoldBright else SwTextMain,
                                fontSize = 12.5.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold
                            )
                            Text(
                                text = "★ $chStars/30",
                                color = if (selected) SwGold else SwTextMuted,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }

            // 10 Level cards in selected chapter
            val chapterLevels = remember(selectedChapter) {
                StarwatchCatalog.CAMPAIGN_LEVELS.subList(selectedChapter * 10, selectedChapter * 10 + 10)
            }
            val cols = when {
                isTablet -> 5
                isWide -> 4
                else -> 2
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chapterLevels, key = { it.id }) { lv ->
                    val idx = lv.number - 1
                    val stars = progress.stars[lv.id] ?: 0
                    val unlocked = idx == 0 || (progress.stars[StarwatchCatalog.CAMPAIGN_LEVELS[idx - 1].id] ?: 0) > 0
                    val thumb = remember(lv.id) { assets.get(StarwatchCatalog.mapThumbAssetFor(lv.id)) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(106.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                1.2.dp,
                                if (stars > 0) SwGold.copy(alpha = 0.7f) else if (unlocked) SwEmerald.copy(alpha = 0.7f) else Color(0xFF1F3B46),
                                RoundedCornerShape(14.dp)
                            )
                            .alpha(if (unlocked) 1f else 0.48f)
                            .clickable(enabled = unlocked) { onStartLevel(idx) }
                    ) {
                        if (thumb != null) {
                            Image(
                                bitmap = thumb,
                                contentDescription = lv.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color(0xE0030E15), Color(0x7A05131C))
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "第 ${lv.number.toString().padStart(2, '0')} 关 · ${lv.difficultyText}",
                                    color = SwGold,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "★".repeat(stars) + "☆".repeat(3 - stars),
                                    color = if (stars > 0) SwGoldBright else SwTextMuted,
                                    fontSize = 12.sp
                                )
                            }
                            Text(
                                text = lv.name.substringAfter(" · ", lv.name),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (unlocked) "${lv.rule?.name ?: ""} · ${lv.waves.size} 波" else "通过上一关解锁",
                                color = SwTextMuted,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else {
            // Special Modes + Bootcamp
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StarwatchCatalog.MODES.forEach { m ->
                    val statusText = if (m.id == "endless") {
                        "最高守住 ${progress.endlessBest} 波"
                    } else if (m.id in progress.modeWins) {
                        "✅ 已完成挑战"
                    } else {
                        "尚未完成"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SwPanelBg)
                            .border(1.2.dp, SwGold.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .clickable { onStartMode(m.id) }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${m.tag} · ${m.name}", color = SwGoldBright, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                            Text(m.desc, color = SwTextMuted, fontSize = 12.5.sp, lineHeight = 18.sp)
                            Text(statusText, color = SwEmerald, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("→", color = SwGold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SwPanelLight)
                        .border(1.dp, SwCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .clickable { onStartBootcamp() }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🎓 守望者训练营", color = SwCyan, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                        Text("7 步交互式教学：建塔、召唤波次、施放寒霜魔法与防御塔升级。", color = SwTextMuted, fontSize = 12.sp)
                    }
                    Text("重温 →", color = SwCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StarwatchBattleView(
    engine: StarwatchGameEngine,
    frameTick: Long,
    assets: StarwatchAssetCache,
    armedBuild: String,
    armedSkill: String,
    paused: Boolean,
    musicEnabled: Boolean,
    currentSongTitle: String,
    tutorialActive: Boolean,
    tutorialStep: Int,
    currentMode: String,
    levelIndex: Int,
    controlSizeTier: ControlSizeTier,
    isLandscape: Boolean,
    isTablet: Boolean,
    noticeText: String?,
    onTapField: (Float, Float) -> Unit,
    onSelectBuild: (String) -> Unit,
    onSelectSkill: (String) -> Unit,
    onCallNextWave: () -> Unit,
    onToggleSpeed: () -> Unit,
    onTogglePause: () -> Unit,
    onOpenStageInfo: () -> Unit,
    onOpenJukebox: () -> Unit,
    onExitBattle: () -> Unit,
    onSkipTutorial: () -> Unit,
    onUpgradeSelected: (Int) -> Unit,
    onTuneSelected: (Int) -> Unit,
    onSellSelected: (Int) -> Unit,
    onDeselectTower: () -> Unit
) {
    // Re-read frameTick to update live HUD numbers
    @Suppress("UNUSED_VARIABLE")
    val tick = frameTick
    val selectedTower = engine.getTower(engine.selectedTowerId)
    val btnHeight = when (controlSizeTier) {
        ControlSizeTier.SMALL -> 46.dp
        ControlSizeTier.MEDIUM -> 52.dp
        ControlSizeTier.LARGE -> 58.dp
        ControlSizeTier.EXTRA_LARGE -> 64.dp
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. Compact Top Battle HUD
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF0A1E26))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SwSmallPill("🗺 地图", SwPanelLight, SwTextMain, onClick = onExitBattle)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(SwPanelBg)
                    .border(1.dp, SwGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .clickable { onOpenStageInfo() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (engine.level.number > 0) "${engine.level.number}·情报" else "情报",
                    color = SwGoldBright,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text("✦ ${engine.gold}", color = SwGoldBright, fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
            Text("❤ ${engine.lives}", color = Color(0xFFFF8A80), fontSize = 13.5.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                text = "波 ${max(0, engine.waveIndex + 1)}/${if (currentMode == "endless") "∞" else engine.totalWaves}",
                color = SwCyan,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            SwSmallPill("${engine.speed}×", SwPanelLight, SwGold, enabled = !tutorialActive, onClick = onToggleSpeed)
            SwSmallPill(if (paused) "继续" else "暂停", SwPanelLight, SwTextMain, enabled = !tutorialActive, onClick = onTogglePause)
            SwSmallPill(if (musicEnabled) "♪" else "静", SwPanelLight, SwGold, onClick = onOpenJukebox)
        }

        // 2. Tutorial Banner or Level 1 First-Wave Guidance
        val showFirstHint = !tutorialActive && currentMode.isEmpty() && levelIndex == 0 && engine.waveIndex < 0
        if (tutorialActive || showFirstHint) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF183B35))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val hint = if (tutorialActive) {
                    TUTORIAL_TEXTS.getOrElse(tutorialStep) { "" }
                } else {
                    when {
                        armedSkill.isNotEmpty() -> "点击战场施放魔法"
                        armedBuild.isNotEmpty() -> "点击任意空法阵建塔"
                        engine.towers.isNotEmpty() -> "布好防线后点击「开始第 1 波」"
                        else -> "第 1 关：先选一座防御塔，再点空法阵建造"
                    }
                }
                Text(
                    text = "✦ $hint",
                    color = SwGoldBright,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (tutorialActive) {
                    SwSmallPill("跳过训练", Color(0xFF28554C), Color.White, onClick = onSkipTutorial)
                }
            }
        }

        // 3. Main Playfield + Tactical Controls (Landscape Side Panel vs Portrait Bottom Panel)
        if (isLandscape) {
            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    StarwatchBattleCanvas(
                        engine = engine,
                        frameTick = frameTick,
                        assets = assets,
                        armedBuildKey = armedBuild,
                        armedSkillKey = armedSkill,
                        tutorialStep = if (tutorialActive) tutorialStep else -1,
                        onTapField = onTapField,
                        modifier = Modifier.fillMaxSize()
                    )
                    BattleOverlays(
                        noticeText = noticeText,
                        selectedTower = selectedTower,
                        gold = engine.gold,
                        tutorialActive = tutorialActive,
                        tutorialStep = tutorialStep,
                        onUpgrade = onUpgradeSelected,
                        onTune = onTuneSelected,
                        onSell = onSellSelected,
                        onClose = onDeselectTower
                    )
                }
                // Compact right tactical sidebar in landscape
                Column(
                    modifier = Modifier
                        .width(if (isTablet) 210.dp else 172.dp)
                        .fillMaxHeight()
                        .background(SwPanelBg)
                        .padding(6.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    WaveCallButton(
                        engine = engine,
                        tutorialActive = tutorialActive,
                        tutorialStep = tutorialStep,
                        onClick = onCallNextWave
                    )
                    TowerButtonsGrid(
                        engine = engine,
                        assets = assets,
                        armedBuild = armedBuild,
                        tutorialActive = tutorialActive,
                        tutorialStep = tutorialStep,
                        compact = true,
                        onSelectBuild = onSelectBuild
                    )
                    SkillButtonsRow(
                        engine = engine,
                        armedSkill = armedSkill,
                        tutorialActive = tutorialActive,
                        tutorialStep = tutorialStep,
                        onSelectSkill = onSelectSkill
                    )
                    Text(
                        text = "♪ $currentSongTitle",
                        color = SwTextMuted,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenJukebox() }
                            .padding(top = 2.dp),
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            // Portrait layout: maximized Battlefield Canvas + Ergonomic Bottom Tactical Deck
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                StarwatchBattleCanvas(
                    engine = engine,
                    frameTick = frameTick,
                    assets = assets,
                    armedBuildKey = armedBuild,
                    armedSkillKey = armedSkill,
                    tutorialStep = if (tutorialActive) tutorialStep else -1,
                    onTapField = onTapField,
                    modifier = Modifier.fillMaxSize()
                )
                BattleOverlays(
                    noticeText = noticeText,
                    selectedTower = selectedTower,
                    gold = engine.gold,
                    tutorialActive = tutorialActive,
                    tutorialStep = tutorialStep,
                    onUpgrade = onUpgradeSelected,
                    onTune = onTuneSelected,
                    onSell = onSellSelected,
                    onClose = onDeselectTower
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SwPanelBg)
                    .border(1.dp, SwGold.copy(alpha = 0.25f))
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Row 1: 4 Towers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StarwatchCatalog.TOWER_ORDER.forEach { k ->
                        TowerChoiceButton(
                            towerKey = k,
                            engine = engine,
                            assets = assets,
                            selected = armedBuild == k,
                            tutorialActive = tutorialActive,
                            tutorialStep = tutorialStep,
                            modifier = Modifier.weight(1f).height(btnHeight),
                            onClick = { onSelectBuild(k) }
                        )
                    }
                }
                // Row 2: 2 Spells + Next Wave Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SkillButton(
                        skillKey = "meteor",
                        cd = engine.meteorCd,
                        selected = armedSkill == "meteor",
                        enabled = !tutorialActive,
                        modifier = Modifier.weight(0.95f).height(46.dp),
                        onClick = { onSelectSkill("meteor") }
                    )
                    SkillButton(
                        skillKey = "freeze",
                        cd = engine.freezeCd,
                        selected = armedSkill == "freeze",
                        enabled = !tutorialActive || tutorialStep == 3,
                        highlight = tutorialActive && tutorialStep == 3,
                        modifier = Modifier.weight(0.95f).height(46.dp),
                        onClick = { onSelectSkill("freeze") }
                    )
                    WaveCallButton(
                        engine = engine,
                        tutorialActive = tutorialActive,
                        tutorialStep = tutorialStep,
                        modifier = Modifier.weight(1.45f).height(46.dp),
                        onClick = onCallNextWave
                    )
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.BattleOverlays(
    noticeText: String?,
    selectedTower: StarwatchTower?,
    gold: Int,
    tutorialActive: Boolean,
    tutorialStep: Int,
    onUpgrade: (Int) -> Unit,
    onTune: (Int) -> Unit,
    onSell: (Int) -> Unit,
    onClose: () -> Unit
) {
    if (!noticeText.isNullOrBlank()) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 8.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0xDE0B252E))
                .border(1.dp, SwGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(noticeText, color = SwGoldBright, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }

    if (selectedTower != null) {
        val def = StarwatchCatalog.TOWERS[selectedTower.key]
        val lv = selectedTower.currentLevel
        val next = selectedTower.nextLevel
        val tuneCost = 30 + selectedTower.tune * 15
        val sellVal = floor(selectedTower.invested * StarwatchCatalog.SELL_RATIO).toInt()
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(8.dp)
                .fillMaxWidth(0.94f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xEC0C242D))
                .border(1.4.dp, SwGold, RoundedCornerShape(14.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${def?.name ?: selectedTower.key} · ${selectedTower.level + 1}级（攻 ${lv.dmg.roundToInt()} · 程 ${lv.range.roundToInt()} · 强化+${selectedTower.tune * 8}%）",
                    color = SwGoldBright,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f)
                )
                if (!tutorialActive) {
                    Text(
                        text = "✕",
                        color = SwTextMuted,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onClose() }.padding(horizontal = 6.dp)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val canUpgrade = next != null && gold >= next.cost
                val upgradeHighlight = tutorialActive && tutorialStep == 6
                Button(
                    onClick = { onUpgrade(selectedTower.id) },
                    enabled = canUpgrade,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (upgradeHighlight) Color(0xFFE6A72E) else Color(0xFF288B65)
                    ),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (next != null) "升级 ✦${next.cost}" else "已满级",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = { onTune(selectedTower.id) },
                    enabled = !tutorialActive && selectedTower.tune < 3 && gold >= tuneCost,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1A6D78)),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (selectedTower.tune >= 3) "强化已满" else "强化+8% ✦$tuneCost",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                OutlinedButton(
                    onClick = { onSell(selectedTower.id) },
                    enabled = !tutorialActive,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                    modifier = Modifier.weight(0.8f).height(38.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("售 ✦$sellVal", color = SwDanger, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun TowerButtonsGrid(
    engine: StarwatchGameEngine,
    assets: StarwatchAssetCache,
    armedBuild: String,
    tutorialActive: Boolean,
    tutorialStep: Int,
    compact: Boolean,
    onSelectBuild: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        StarwatchCatalog.TOWER_ORDER.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                pair.forEach { k ->
                    TowerChoiceButton(
                        towerKey = k,
                        engine = engine,
                        assets = assets,
                        selected = armedBuild == k,
                        tutorialActive = tutorialActive,
                        tutorialStep = tutorialStep,
                        modifier = Modifier.weight(1f).height(if (compact) 60.dp else 54.dp),
                        onClick = { onSelectBuild(k) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TowerChoiceButton(
    towerKey: String,
    engine: StarwatchGameEngine,
    assets: StarwatchAssetCache,
    selected: Boolean,
    tutorialActive: Boolean,
    tutorialStep: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val def = StarwatchCatalog.TOWERS[towerKey] ?: return
    val cost = StarwatchCatalog.towerBuildCost(towerKey, engine.level.costMul)
    val allowed = engine.canBuildTowerType(towerKey) && (!tutorialActive || (tutorialStep == 0 && towerKey == "arrow"))
    val poor = engine.gold < cost
    val highlight = tutorialActive && tutorialStep == 0 && towerKey == "arrow"
    val bmp = remember(towerKey) { assets.get(def.spriteAsset) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    selected -> Color(0xFF215D50)
                    highlight -> Color(0xFF423615)
                    else -> SwPanelLight
                }
            )
            .border(
                width = if (selected || highlight) 1.8.dp else 1.dp,
                color = when {
                    selected || highlight -> SwGoldBright
                    poor -> SwDanger.copy(alpha = 0.45f)
                    else -> Color(0xFF285560)
                },
                shape = RoundedCornerShape(11.dp)
            )
            .alpha(if (allowed) (if (poor) 0.65f else 1f) else 0.35f)
            .clickable(enabled = allowed) { onClick() }
            .padding(horizontal = 4.dp, vertical = 3.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = def.name,
                    modifier = Modifier.size(28.dp),
                    contentScale = ContentScale.Fit
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = def.name.take(2),
                    color = Color.White,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1
                )
                Text(
                    text = "✦$cost",
                    color = if (poor) SwDanger else SwGoldBright,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun SkillButtonsRow(
    engine: StarwatchGameEngine,
    armedSkill: String,
    tutorialActive: Boolean,
    tutorialStep: Int,
    onSelectSkill: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        SkillButton(
            skillKey = "meteor",
            cd = engine.meteorCd,
            selected = armedSkill == "meteor",
            enabled = !tutorialActive,
            modifier = Modifier.weight(1f).height(46.dp),
            onClick = { onSelectSkill("meteor") }
        )
        SkillButton(
            skillKey = "freeze",
            cd = engine.freezeCd,
            selected = armedSkill == "freeze",
            enabled = !tutorialActive || tutorialStep == 3,
            highlight = tutorialActive && tutorialStep == 3,
            modifier = Modifier.weight(1f).height(46.dp),
            onClick = { onSelectSkill("freeze") }
        )
    }
}

@Composable
private fun SkillButton(
    skillKey: String,
    cd: Float,
    selected: Boolean,
    enabled: Boolean,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val sk = StarwatchCatalog.SKILLS[skillKey] ?: return
    val ready = cd <= 0.01f
    val emoji = if (skillKey == "meteor") "☄" else "❄"
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    selected -> Color(skillKey.let { if (it == "meteor") 0xFF6B3219 else 0xFF144B63 })
                    highlight -> Color(0xFF423615)
                    else -> SwPanelLight
                }
            )
            .border(
                if (selected || highlight) 1.8.dp else 1.dp,
                if (selected || highlight) SwGoldBright else Color(sk.colorArgb).copy(alpha = if (ready) 0.7f else 0.25f),
                RoundedCornerShape(11.dp)
            )
            .alpha(if (enabled && ready) 1f else 0.55f)
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 6.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$emoji ${sk.shortName}", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                text = if (ready) "就绪" else "${ceil(cd).toInt()}s",
                color = if (ready) Color(sk.colorArgb) else SwTextMuted,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun WaveCallButton(
    engine: StarwatchGameEngine,
    tutorialActive: Boolean,
    tutorialStep: Int,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val canCall = !engine.waveActive && engine.state == StarwatchState.PLAYING && (!tutorialActive || tutorialStep == 2)
    val highlight = tutorialActive && tutorialStep == 2
    val mainText = when {
        tutorialActive && engine.waveActive -> "训练进行中"
        engine.waveActive -> "第 ${engine.waveIndex + 1} 波战斗中"
        else -> "开始第 ${engine.waveIndex + 2} 波"
    }
    val subText = when {
        tutorialActive && engine.waveActive -> "按上方指引操作"
        engine.waveActive -> "余敌 ${engine.enemies.size + engine.spawnQueue.size}"
        engine.waveIndex < 0 -> "布好防线开战"
        else -> "提前召唤 +✦ · ${ceil(engine.prepRemaining).toInt()}s"
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(
                when {
                    highlight -> Color(0xFFD99526)
                    canCall -> Color(0xFF288B65)
                    else -> Color(0xFF15323B)
                }
            )
            .border(1.2.dp, if (canCall || highlight) SwGoldBright else Color(0xFF294E59), RoundedCornerShape(11.dp))
            .clickable(enabled = canCall) { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(mainText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
            Text(subText, color = SwGoldBright, fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun SwSmallPill(
    text: String,
    bg: Color,
    fg: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, SwGold.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .alpha(if (enabled) 1f else 0.45f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun StarwatchBestiaryDialog(
    progress: StarwatchProgress,
    assets: StarwatchAssetCache,
    onDismiss: () -> Unit
) {
    val roster = StarwatchCatalog.ROSTER_ORDER
    val known = remember(progress) { roster.filter { it in progress.seenEnemies } }
    var selectedVol by remember {
        val lastIdx = known.lastOrNull()?.let { roster.indexOf(it) } ?: 0
        mutableIntStateOf((lastIdx / 5).coerceIn(0, 9))
    }
    var selectedType by remember(selectedVol) {
        val slice = roster.subList(selectedVol * 5, min(roster.size, selectedVol * 5 + 5))
        mutableStateOf(slice.lastOrNull { it in progress.seenEnemies })
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f).padding(vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = SwPanelBg
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("📖 怪物图鉴（50 种）", color = SwGoldBright, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text("已收录 ${known.size} / ${roster.size}", color = SwTextMuted, fontSize = 12.sp)
                    }
                    SwSmallPill("关闭", SwPanelLight, SwTextMain, onClick = onDismiss)
                }

                // 10 chapter volume tabs
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StarwatchCatalog.CHAPTERS.forEachIndexed { i, ch ->
                        val active = i == selectedVol
                        SwSmallPill(
                            text = "${i + 1}·$ch",
                            bg = if (active) SwGold.copy(alpha = 0.25f) else SwBgDeep,
                            fg = if (active) SwGoldBright else SwTextMuted,
                            onClick = { selectedVol = i }
                        )
                    }
                }

                // 5 monster slots in this volume
                val slice = roster.subList(selectedVol * 5, min(roster.size, selectedVol * 5 + 5))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    slice.forEach { type ->
                        val unlocked = type in progress.seenEnemies
                        val def = StarwatchCatalog.ENEMIES[type]
                        val bmp = remember(type) { if (unlocked && def != null) assets.get(def.spriteAsset) else null }
                        val isSel = selectedType == type
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSel) SwGold.copy(alpha = 0.2f) else SwBgDeep)
                                .border(1.2.dp, if (isSel) SwGold else Color(0xFF214550), RoundedCornerShape(12.dp))
                                .clickable(enabled = unlocked) { selectedType = type }
                                .padding(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (unlocked && bmp != null) {
                                Image(bitmap = bmp, contentDescription = def?.name, modifier = Modifier.size(40.dp))
                            } else {
                                Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                                    Text("?", color = SwTextMuted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = if (unlocked) (def?.name ?: type) else "未知",
                                color = if (unlocked) SwTextMain else SwTextMuted,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Selected entry details
                val selDef = selectedType?.let { StarwatchCatalog.ENEMIES[it] }
                if (selDef != null) {
                    val bmp = remember(selDef.key) { assets.get(selDef.spriteAsset) }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SwBgDeep)
                            .border(1.dp, SwGold.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (bmp != null) {
                                Image(bitmap = bmp, contentDescription = selDef.name, modifier = Modifier.size(64.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${if (selDef.fly) "飞行" else "地面"} · ${selDef.title}", color = SwCyan, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                Text(selDef.name, color = SwGoldBright, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                                Text(selDef.bio, color = SwTextMain, fontSize = 12.5.sp)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            StatChip("生命", "${selDef.hp.roundToInt()}")
                            StatChip("移速", "${selDef.speed.roundToInt()}")
                            StatChip("护甲", "${(selDef.armor * 100).roundToInt()}%")
                            StatChip("扣血", "${selDef.leak}")
                        }
                        Text("✦ 应对策略：${selDef.counterTip}", color = SwEmerald, fontSize = 12.5.sp, lineHeight = 18.sp)
                    }
                } else {
                    Text(
                        text = "本卷（第 ${selectedVol * 10 + 1}~${selectedVol * 10 + 10} 关）尚未遭遇新怪物，进入对应关卡确认遭遇即可点亮画像！",
                        color = SwTextMuted,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(SwPanelBg)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, color = SwTextMuted, fontSize = 10.sp)
        Text(value, color = SwGoldBright, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
    }
}

@Composable
private fun StarwatchJukeboxDialog(
    musicSettings: StarwatchMusicSettings,
    currentSongIdx: Int,
    locked: Boolean,
    bossActive: Boolean,
    onPickSong: (Int) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onFollowBattle: () -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.92f).padding(vertical = 24.dp),
            shape = RoundedCornerShape(20.dp),
            color = SwPanelBg
        ) {
            Column(
                modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("🎵 战场点唱机（12 首原声）", color = SwGoldBright, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        val title = StarwatchCatalog.SONGS.getOrNull(currentSongIdx)?.title ?: "未播放"
                        val mode = if (locked) "单曲循环" else if (bossActive) "首领战曲" else "章节轮播"
                        Text("当前：$title · $mode", color = SwCyan, fontSize = 12.sp)
                    }
                    SwSmallPill("完成", SwPanelLight, SwTextMain, onClick = onDismiss)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwSmallPill("⏮ 上一首", SwBgDeep, SwTextMain, onClick = onPrev)
                    SwSmallPill("⏭ 下一首", SwBgDeep, SwTextMain, onClick = onNext)
                    SwSmallPill(if (!locked) "✓ 跟随战场" else "跟随战场", if (!locked) Color(0xFF288B65) else SwBgDeep, Color.White, onClick = onFollowBattle)
                    SwSmallPill(if (musicSettings.enabled) "🔊 静音" else "🔇 开启", SwBgDeep, SwGold, onClick = onToggleMute)
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("音量 ${(musicSettings.volume * 100).roundToInt()}%", color = SwTextMuted, fontSize = 12.sp)
                    Slider(
                        value = musicSettings.volume,
                        onValueChange = onVolumeChange,
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(thumbColor = SwGoldBright, activeTrackColor = SwGold),
                        modifier = Modifier.weight(1f)
                    )
                }

                StarwatchCatalog.SONGS.chunked(3).forEachIndexed { rowIdx, rowSongs ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowSongs.forEachIndexed { colIdx, song ->
                            val idx = rowIdx * 3 + colIdx
                            val active = idx == currentSongIdx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) SwGold.copy(alpha = 0.25f) else SwBgDeep)
                                    .border(1.dp, if (active) SwGoldBright else Color(0xFF214550), RoundedCornerShape(10.dp))
                                    .clickable { onPickSong(idx) }
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${(idx + 1).toString().padStart(2, '0')} ${song.title}",
                                    color = if (active) SwGoldBright else SwTextMain,
                                    fontSize = 11.sp,
                                    fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StarwatchStageInfoDialog(
    engine: StarwatchGameEngine,
    progress: StarwatchProgress,
    onDismiss: () -> Unit
) {
    val forecast = engine.nextWaveForecastCounts()
    val forecastStr = if (forecast.isEmpty()) {
        "当前已是最后一波"
    } else {
        "下一波：" + forecast.entries.joinToString(" · ") { (k, cnt) ->
            val label = if (k in progress.seenEnemies) (StarwatchCatalog.ENEMIES[k]?.name ?: k) else "未知怪物"
            "$label ×$cnt"
        }
    }
    val atkPct = ((engine.level.power - 1f) * 1000f).roundToInt() / 10f
    val spdPct = (engine.level.chapter * 4.5f * 10f).roundToInt() / 10f

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(20.dp), color = SwPanelBg) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(engine.level.name, color = SwGoldBright, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(engine.level.desc, color = SwTextMain, fontSize = 13.sp, lineHeight = 19.sp)
                Text("战役成长：攻击 +$atkPct% · 攻速 +$spdPct%（局内每塔可额外强化 3 次，每次 +8%）", color = SwCyan, fontSize = 12.sp)
                Text(forecastStr, color = SwEmerald, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF288B65)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("继续战斗", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StarwatchEnemyIntroDialog(
    def: StarwatchEnemyDef,
    remainingCount: Int,
    assets: StarwatchAssetCache,
    onAcknowledge: () -> Unit
) {
    val bmp = remember(def.key) { assets.get(def.spriteAsset) }
    Dialog(onDismissRequest = onAcknowledge) {
        Surface(shape = RoundedCornerShape(20.dp), color = SwPanelBg) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("✦ 首次遭遇新敌人 ✦", color = SwCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (bmp != null) {
                    Image(bitmap = bmp, contentDescription = def.name, modifier = Modifier.size(86.dp))
                }
                Text(def.name, color = SwGoldBright, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text("${if (def.fly) "飞行单位" else "地面单位"} · ${def.title}", color = SwGold, fontSize = 12.5.sp)
                Text("${def.bio}\n\n✦ 应对建议：${def.counterTip}", color = SwTextMain, fontSize = 13.sp, lineHeight = 19.sp)
                Button(
                    onClick = onAcknowledge,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF288B65)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (remainingCount > 0) "下一个敌人（还剩 $remainingCount 种）" else "明白，准备迎战", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StarwatchSimpleResultDialog(
    icon: String,
    title: String,
    message: String,
    primaryLabel: String,
    secondaryLabel: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit
) {
    Dialog(onDismissRequest = onSecondary) {
        Surface(shape = RoundedCornerShape(20.dp), color = SwPanelBg) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(icon, color = SwGoldBright, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                Text(message, color = SwTextMuted, fontSize = 13.5.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onSecondary,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(secondaryLabel, color = SwTextMain)
                    }
                    Button(
                        onClick = onPrimary,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF288B65)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(primaryLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
