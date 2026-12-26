package com.watersort.game

import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.AppUpgradeManager
import com.watersort.game.data.CollectionStorage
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
import com.watersort.game.hub.GameHubScreen
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.importer.GamePackageManager
import com.watersort.game.importer.GameRuntimeType
import com.watersort.game.importer.ImportedGamePlayerScreen
import com.watersort.game.importer.NativePluginPlayerScreen
import com.watersort.game.ui.WaterSortGameScreen
import com.watersort.game.ui.WaterSortViewModel
import com.watersort.game.ui.theme.WaterSortTheme
import com.watersort.game.ui.theme.paletteFor

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppUpgradeManager.runMigrationsIfNeeded(applicationContext)
        enableEdgeToEdge()
        configureHighRefreshAndWideColor()
        setContent {
            WaterSortTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    OfflineMiniGameCollectionApp()
                }
            }
        }
    }

    /**
     * Enables peak refresh rate (up to 120Hz on OPPO Find X8 Ultra OLED & OPPO Pad Air 6 LCD)
     * and DCI-P3 wide color gamut when supported by the panel.
     */
    private fun configureHighRefreshAndWideColor() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                window.colorMode = ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val activeDisplay = display ?: return
                val currentMode = activeDisplay.mode
                val highestRefreshMode = activeDisplay.supportedModes
                    .filter {
                        it.physicalWidth == currentMode.physicalWidth &&
                            it.physicalHeight == currentMode.physicalHeight
                    }
                    .maxByOrNull { it.refreshRate }
                if (highestRefreshMode != null && highestRefreshMode.modeId != currentMode.modeId) {
                    val lp = window.attributes
                    lp.preferredDisplayModeId = highestRefreshMode.modeId
                    window.attributes = lp
                }
            }
        }
    }
}

@Composable
private fun OfflineMiniGameCollectionApp(
    waterSortViewModel: WaterSortViewModel = viewModel()
) {
    val context = LocalContext.current.applicationContext
    val collectionStorage = remember { CollectionStorage(context) }
    val packageManager = remember { GamePackageManager(context) }
    val sharedAudio = remember { SoundEffectsManager(context) }

    DisposableEffect(Unit) {
        onDispose { sharedAudio.release() }
    }

    var activeGameId by rememberSaveable { mutableStateOf<String?>(null) }
    var launchWithTutorial by rememberSaveable { mutableStateOf(false) }

    var controlSizeTier by remember { mutableStateOf(collectionStorage.controlSizeTier) }
    var resumePolicy by remember { mutableStateOf(collectionStorage.resumePolicy) }
    var otaMirrorPrefix by remember { mutableStateOf(collectionStorage.otaMirrorPrefix) }
    var importedGames by remember { mutableStateOf(packageManager.listImportedGames()) }

    val waterSortState by waterSortViewModel.uiState.collectAsStateWithLifecycle()
    val palette = remember(waterSortState.themeStyle) { paletteFor(waterSortState.themeStyle) }

    LaunchedEffect(waterSortState.soundEnabled, waterSortState.hapticsEnabled) {
        sharedAudio.soundEnabled = waterSortState.soundEnabled
        sharedAudio.hapticsEnabled = waterSortState.hapticsEnabled
    }

    val backToHub: () -> Unit = {
        activeGameId = null
        launchWithTutorial = false
    }

    Crossfade(targetState = activeGameId, label = "collectionRoute") { currentId ->
        when (currentId) {
            MiniGameCatalog.ID_WATER_SORT -> WaterSortGameScreen(
                viewModel = waterSortViewModel,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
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

            else -> {
                val importedRecord = remember(currentId, importedGames) {
                    currentId?.let { id -> importedGames.find { it.id == id } ?: packageManager.getRecord(id) }
                }
                if (importedRecord != null) {
                    if (importedRecord.runtimeType == GameRuntimeType.NATIVE_DEX) {
                        NativePluginPlayerScreen(
                            record = importedRecord,
                            packageManager = packageManager,
                            palette = palette,
                            storage = collectionStorage,
                            audio = sharedAudio,
                            controlSizeTier = controlSizeTier,
                            resumePolicy = resumePolicy,
                            onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                            onBackToHub = backToHub
                        )
                    } else {
                        ImportedGamePlayerScreen(
                            record = importedRecord,
                            packageManager = packageManager,
                            palette = palette,
                            themeStyle = waterSortState.themeStyle,
                            storage = collectionStorage,
                            audio = sharedAudio,
                            controlSizeTier = controlSizeTier,
                            resumePolicy = resumePolicy,
                            onChangeResumePolicy = { p -> resumePolicy = p; collectionStorage.resumePolicy = p },
                            onBackToHub = backToHub
                        )
                    }
                } else {
                    GameHubScreen(
                        waterSortLatestLevel = waterSortState.maxUnlockedLevel,
                        waterSortTotalStars = waterSortState.totalStars,
                        waterSortTutorialDone = waterSortState.tutorialCompletedOnce,
                        waterSortHasSnapshot = waterSortViewModel.hasSavedSnapshot(),
                        collectionStorage = collectionStorage,
                        packageManager = packageManager,
                        importedGames = importedGames,
                        otaMirrorPrefix = otaMirrorPrefix,
                        themeStyle = waterSortState.themeStyle,
                        controlSizeTier = controlSizeTier,
                        resumePolicy = resumePolicy,
                        soundEnabled = waterSortState.soundEnabled,
                        hapticsEnabled = waterSortState.hapticsEnabled,
                        onSelectTheme = { waterSortViewModel.setThemeStyle(it) },
                        onSelectControlSize = { tier ->
                            controlSizeTier = tier
                            collectionStorage.controlSizeTier = tier
                        },
                        onSelectResumePolicy = { p ->
                            resumePolicy = p
                            collectionStorage.resumePolicy = p
                        },
                        onToggleSound = { waterSortViewModel.toggleSound(it) },
                        onToggleHaptics = { waterSortViewModel.toggleHaptics(it) },
                        onMirrorPrefixChange = { prefix ->
                            otaMirrorPrefix = prefix
                            collectionStorage.otaMirrorPrefix = prefix
                        },
                        onImportFromUri = { uri ->
                            val result = packageManager.importFromUri(context, uri)
                            importedGames = packageManager.listImportedGames()
                            result
                        },
                        onImportSampleGame = {
                            val result = packageManager.importFromAsset(
                                context = context,
                                assetPath = "sample_games/space_shooter.gbplugin",
                                displayName = "星际战机-SpaceShooter.gbplugin"
                            )
                            importedGames = packageManager.listImportedGames()
                            result
                        },
                        onRefreshImportedGames = {
                            importedGames = packageManager.listImportedGames()
                        },
                        onDeleteImportedGame = { id ->
                            packageManager.deleteGame(id)
                            importedGames = packageManager.listImportedGames()
                        },
                        onLaunchGame = { gameId, forceTutorial ->
                            if (gameId == MiniGameCatalog.ID_WATER_SORT) {
                                waterSortViewModel.enterWaterSort(forceTutorial = forceTutorial, resumePolicy = resumePolicy)
                            }
                            launchWithTutorial = forceTutorial
                            activeGameId = gameId
                        }
                    )
                }
            }
        }
    }
}
