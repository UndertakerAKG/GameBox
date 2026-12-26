package com.watersort.game.ios

import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.ComposeUIViewController
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.GameStorage
import com.watersort.game.data.ResumePolicy
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.games.game2048.Game2048Screen
import com.watersort.game.games.gomoku.GomokuGameScreen
import com.watersort.game.games.klotski.KlotskiGameScreen
import com.watersort.game.games.linklink.LinkLinkGameScreen
import com.watersort.game.games.match3.Match3GameScreen
import com.watersort.game.games.memory.MemoryGameScreen
import com.watersort.game.games.minesweeper.MinesweeperGameScreen
import com.watersort.game.games.petlink.PetLink25GameScreen
import com.watersort.game.games.snake.SnakeGameScreen
import com.watersort.game.games.starwatch.StarwatchGameScreen
import com.watersort.game.games.sudoku.SudokuGameScreen
import com.watersort.game.games.tetris.TetrisGameScreen
import com.watersort.game.games.watermelon.WatermelonGameScreen
import com.watersort.game.hub.AdaptiveWindowInfo
import com.watersort.game.hub.GameCategory
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameDescriptor
import com.watersort.game.hub.SharedGameGuideSheet
import com.watersort.game.hub.rememberAdaptiveWindowInfo
import com.watersort.game.ui.WaterSortController
import com.watersort.game.ui.WaterSortGameScreen
import com.watersort.game.ui.theme.GameThemePalette
import com.watersort.game.ui.theme.WaterSortTheme
import com.watersort.game.ui.theme.paletteFor
import platform.UIKit.UIViewController

/**
 * Entry point invoked by SwiftUI (`iosApp/iosApp/ContentView.swift`).
 */
fun MainViewController(): UIViewController = ComposeUIViewController {
    WaterSortTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            GameBoxIosRootApp()
        }
    }
}

@Composable
fun GameBoxIosRootApp() {
    val scope = rememberCoroutineScope()
    val collectionStorage = remember { CollectionStorage() }
    val waterSortStorage = remember { GameStorage() }
    val sharedAudio = remember { SoundEffectsManager() }
    val waterSortController = remember {
        WaterSortController(scope = scope, storage = waterSortStorage, audio = sharedAudio)
    }

    DisposableEffect(Unit) {
        onDispose {
            waterSortController.release()
            sharedAudio.release()
        }
    }

    var activeGameId by remember { mutableStateOf<String?>(null) }
    var launchWithTutorial by remember { mutableStateOf(false) }
    var controlSizeTier by remember { mutableStateOf(collectionStorage.controlSizeTier) }
    var resumePolicy by remember { mutableStateOf(collectionStorage.resumePolicy) }

    val waterSortState by waterSortController.uiState.collectAsState()
    val palette = remember(waterSortState.themeStyle) { paletteFor(waterSortState.themeStyle) }

    LaunchedEffect(waterSortState.soundEnabled, waterSortState.hapticsEnabled) {
        sharedAudio.soundEnabled = waterSortState.soundEnabled
        sharedAudio.hapticsEnabled = waterSortState.hapticsEnabled
    }

    val backToHub: () -> Unit = {
        activeGameId = null
        launchWithTutorial = false
    }

    Crossfade(targetState = activeGameId, label = "iosRoute") { currentId ->
        when (currentId) {
            MiniGameCatalog.ID_WATER_SORT -> WaterSortGameScreen(
                controller = waterSortController,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_PET_LINK -> PetLink25GameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_2048 -> Game2048Screen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_SUDOKU -> SudokuGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_MINESWEEPER -> MinesweeperGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_KLOTSKI -> KlotskiGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_WATERMELON -> WatermelonGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_TETRIS -> TetrisGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_LINKLINK -> LinkLinkGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_GOMOKU -> GomokuGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_SNAKE -> SnakeGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_MEMORY -> MemoryGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_MATCH3 -> Match3GameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                startInTutorial = launchWithTutorial,
                onBackToHub = backToHub
            )
            MiniGameCatalog.ID_STARWATCH -> StarwatchGameScreen(
                palette = palette,
                storage = collectionStorage,
                audio = sharedAudio,
                controlSizeTier = controlSizeTier,
                onBackToHub = backToHub
            )
            else -> IosGameHubScreen(
                waterSortLatestLevel = waterSortState.maxUnlockedLevel,
                waterSortTotalStars = waterSortState.totalStars,
                waterSortTutorialDone = waterSortState.tutorialCompletedOnce,
                waterSortHasSnapshot = waterSortController.hasSavedSnapshot(),
                collectionStorage = collectionStorage,
                themeStyle = waterSortState.themeStyle,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                soundEnabled = waterSortState.soundEnabled,
                hapticsEnabled = waterSortState.hapticsEnabled,
                onSelectTheme = waterSortController::setThemeStyle,
                onSelectControlSize = { tier -> controlSizeTier = tier; collectionStorage.controlSizeTier = tier },
                onSelectResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                onToggleSound = waterSortController::toggleSound,
                onToggleHaptics = waterSortController::toggleHaptics,
                onLaunchGame = { gameId, forceTut ->
                    if (gameId == MiniGameCatalog.ID_WATER_SORT) {
                        waterSortController.enterWaterSort(forceTutorial = forceTut, resumePolicy = resumePolicy)
                    }
                    launchWithTutorial = forceTut
                    activeGameId = gameId
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IosGameHubScreen(
    waterSortLatestLevel: Int,
    waterSortTotalStars: Int,
    waterSortTutorialDone: Boolean,
    waterSortHasSnapshot: Boolean,
    collectionStorage: CollectionStorage,
    themeStyle: AppThemeStyle,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onSelectControlSize: (ControlSizeTier) -> Unit,
    onSelectResumePolicy: (ResumePolicy) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onLaunchGame: (String, Boolean) -> Unit
) {
    val palette = remember(themeStyle) { paletteFor(themeStyle) }
    val windowInfo = rememberAdaptiveWindowInfo(controlSizeTier)
    val categories = remember { listOf(GameCategory.ALL, GameCategory.PUZZLE, GameCategory.ARCADE, GameCategory.BOARD) }
    var selectedCategory by remember { mutableStateOf(GameCategory.ALL) }
    var previewRulesGame by remember { mutableStateOf<MiniGameDescriptor?>(null) }
    var showSettings by remember { mutableStateOf(false) }

    val games = remember(selectedCategory) {
        if (selectedCategory == GameCategory.ALL) MiniGameCatalog.allGames
        else MiniGameCatalog.allGames.filter { it.category == selectedCategory }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(palette.backgroundTop, palette.backgroundMid, palette.backgroundBottom)))
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = windowInfo.horizontalPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "🎮 游戏盒子 · iOS",
                        fontSize = if (windowInfo.isTablet) 26.sp else 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "14 款离线原生小游戏 · iPhone / iPad 原生畅玩",
                        fontSize = 12.sp,
                        color = palette.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceGlass)
                        .border(1.dp, palette.surfaceBorder, CircleShape)
                        .clickable { showSettings = true },
                    contentAlignment = Alignment.Center
                ) {
                    Text("⚙️", fontSize = 20.sp)
                }
            }

            // Category chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    val selected = cat == selectedCategory
                    val label = if (cat == GameCategory.ALL) "全部 (${MiniGameCatalog.allGames.size})" else cat.label
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(if (selected) palette.accentPrimary else palette.surfaceGlass)
                            .border(1.dp, if (selected) palette.accentPrimary else palette.surfaceBorder, RoundedCornerShape(99.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (selected && palette.isDark) Color(0xFF0A1228) else if (selected) Color.White else palette.textPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            // Responsive Game Grid (2 cols iPhone Portrait, 3-4 cols iPhone Landscape / iPad)
            LazyVerticalGrid(
                columns = GridCells.Fixed(windowInfo.hubGridColumns),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(windowInfo.hubGridSpacing),
                horizontalArrangement = Arrangement.spacedBy(windowInfo.hubGridSpacing)
            ) {
                items(games, key = { it.id }) { game ->
                    val (statusText, hasSnap) = iosGameStatus(
                        game = game,
                        waterSortLatestLevel = waterSortLatestLevel,
                        waterSortTotalStars = waterSortTotalStars,
                        waterSortTutorialDone = waterSortTutorialDone,
                        waterSortHasSnapshot = waterSortHasSnapshot,
                        storage = collectionStorage
                    )
                    IosGameCard(
                        game = game,
                        statusText = statusText,
                        hasSnapshot = hasSnap,
                        palette = palette,
                        windowInfo = windowInfo,
                        onPlay = { onLaunchGame(game.id, false) },
                        onRules = { previewRulesGame = game }
                    )
                }
            }
        }
    }

    previewRulesGame?.let { g ->
        SharedGameGuideSheet(
            game = g,
            palette = palette,
            onStartTutorial = {
                previewRulesGame = null
                onLaunchGame(g.id, true)
            },
            onDismiss = { previewRulesGame = null }
        )
    }

    if (showSettings) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = sheetState,
            containerColor = palette.backgroundMid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("⚙️ 游戏盒子设置（iOS）", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = palette.textPrimary)

                // Theme selector
                Text("主题皮肤", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppThemeStyle.entries.forEach { style ->
                        val active = style == themeStyle
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.accentPrimary else palette.surfaceGlass)
                                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                                .clickable { onSelectTheme(style) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = style.displayName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active && palette.isDark) Color(0xFF0A1228) else if (active) Color.White else palette.textPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Control size tier
                Text("适老化按键大小挡位", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ControlSizeTier.entries.forEach { tier ->
                        val active = tier == controlSizeTier
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.accentPrimary else palette.surfaceGlass)
                                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                                .clickable { onSelectControlSize(tier) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tier.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active && palette.isDark) Color(0xFF0A1228) else if (active) Color.White else palette.textPrimary
                            )
                        }
                    }
                }

                // Resume policy
                Text("退出重进残局策略", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ResumePolicy.entries.forEach { p ->
                        val active = p == resumePolicy
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.accentPrimary else palette.surfaceGlass)
                                .border(1.dp, palette.surfaceBorder, RoundedCornerShape(10.dp))
                                .clickable { onSelectResumePolicy(p) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = p.label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active && palette.isDark) Color(0xFF0A1228) else if (active) Color.White else palette.textPrimary
                            )
                        }
                    }
                }

                // Sound & Haptics
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔊 游戏音效", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = soundEnabled,
                        onCheckedChange = onToggleSound,
                        colors = SwitchDefaults.colors(checkedThumbColor = palette.accentPrimary)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📳 触觉震动反馈", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = onToggleHaptics,
                        colors = SwitchDefaults.colors(checkedThumbColor = palette.accentPrimary)
                    )
                }

                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

private fun iosGameStatus(
    game: MiniGameDescriptor,
    waterSortLatestLevel: Int,
    waterSortTotalStars: Int,
    waterSortTutorialDone: Boolean,
    waterSortHasSnapshot: Boolean,
    storage: CollectionStorage
): Pair<String, Boolean> {
    if (game.id == MiniGameCatalog.ID_WATER_SORT) {
        val label = if (waterSortTutorialDone || waterSortLatestLevel > 1) "最新第 $waterSortLatestLevel 关 · ★$waterSortTotalStars" else "含互动新手教程"
        return label to waterSortHasSnapshot
    }
    val hasSnap = storage.loadSnapshot(game.id) != null
    val label = when (game.id) {
        MiniGameCatalog.ID_PET_LINK -> {
            val cleared = storage.getClearedStages(game.id).size
            val best = storage.getBestScore(game.id)
            if (cleared > 0) "已通 $cleared/50 关 · 最高 $best" else "原版50关 · 随时存档"
        }
        MiniGameCatalog.ID_STARWATCH -> {
            val cleared = storage.getInt("sw_cleared_levels", 0)
            val stars = storage.getInt("sw_total_stars", 0)
            if (cleared > 0) "已通 $cleared/100 关 · ★$stars" else "100关魔法塔防"
        }
        else -> {
            val best = storage.getBestScore(game.id)
            val wins = storage.getWins(game.id)
            when {
                best > 0 -> "最高 $best 分"
                wins > 0 -> "已通关 $wins 局"
                else -> "离线畅玩 · 可存档"
            }
        }
    }
    return label to hasSnap
}

@Composable
private fun IosGameCard(
    game: MiniGameDescriptor,
    statusText: String,
    hasSnapshot: Boolean,
    palette: GameThemePalette,
    windowInfo: AdaptiveWindowInfo,
    onPlay: () -> Unit,
    onRules: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(palette.surfaceGlass)
            .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(windowInfo.hubCardIconSize)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(game.accentStart, game.accentEnd))),
                contentAlignment = Alignment.Center
            ) {
                Text(game.iconEmoji, fontSize = 26.sp)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(palette.surfaceGlass)
                        .border(1.dp, palette.surfaceBorder, RoundedCornerShape(99.dp))
                        .clickable(onClick = onRules)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("规则", fontSize = 10.sp, color = palette.textSecondary, fontWeight = FontWeight.Bold)
                }
                if (hasSnapshot) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color(0x33FACC15))
                            .border(1.dp, Color(0xAAFACC15), RoundedCornerShape(99.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text("有残局", fontSize = 9.5.sp, color = Color(0xFFFDE047), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Text(
            text = game.title,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = game.subtitle,
            fontSize = 11.5.sp,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = statusText,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = game.accentStart,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
