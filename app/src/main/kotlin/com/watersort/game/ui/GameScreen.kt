package com.watersort.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.engine.Bottle
import com.watersort.game.engine.BottleSkin
import com.watersort.game.engine.LevelGenerator
import com.watersort.game.hub.AdaptiveWindowInfo
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.hub.SharedGameGuideSheet
import com.watersort.game.hub.rememberAdaptiveWindowInfo
import com.watersort.game.ui.components.BottleSparkleOverlay
import com.watersort.game.ui.components.InteractiveBottle
import com.watersort.game.ui.components.LevelSelectorSheet
import com.watersort.game.ui.components.PourAnimationOverlay
import com.watersort.game.ui.components.SettingsSheet
import com.watersort.game.ui.components.TutorialCompleteDialog
import com.watersort.game.ui.components.TutorialPointerOverlay
import com.watersort.game.ui.components.VictoryConfettiOverlay
import com.watersort.game.ui.components.VictoryDialog
import com.watersort.game.ui.theme.GameThemePalette
import com.watersort.game.ui.theme.paletteFor

@Composable
fun WaterSortGameScreen(
    viewModel: WaterSortViewModel,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    onBackToHub: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    BackHandler(onBack = onBackToHub)

    GameScreenContent(
        state = state,
        controlSizeTier = controlSizeTier,
        resumePolicy = resumePolicy,
        onChangeResumePolicy = onChangeResumePolicy,
        onConfirmResume = viewModel::confirmResumeSavedGame,
        onDiscardResume = viewModel::discardSavedGameAndStartFresh,
        onBackToHub = onBackToHub,
        onBottleClick = viewModel::onBottleClick,
        onPourFinished = viewModel::onPourAnimationFinished,
        onUndo = viewModel::undo,
        onHint = viewModel::requestHint,
        onAddBottle = viewModel::addExtraBottle,
        onRestart = viewModel::restartLevel,
        onNextLevel = viewModel::nextLevel,
        onSelectLevel = viewModel::loadLevel,
        onOpenLevels = { viewModel.setShowLevelSheet(true) },
        onCloseLevels = { viewModel.setShowLevelSheet(false) },
        onOpenSettings = { viewModel.setShowSettingsSheet(true) },
        onCloseSettings = { viewModel.setShowSettingsSheet(false) },
        onOpenRules = { viewModel.setShowRulesSheet(true) },
        onCloseRules = { viewModel.setShowRulesSheet(false) },
        onStartTutorial = viewModel::startTutorial,
        onSkipOrFinishTutorial = viewModel::skipOrFinishTutorial,
        onToggleSound = viewModel::toggleSound,
        onToggleHaptics = viewModel::toggleHaptics,
        onToggleColorblind = viewModel::toggleColorblindSymbols,
        onSelectSkin = viewModel::setBottleSkin,
        onSelectTheme = viewModel::setThemeStyle
    )
}

@Composable
fun GameScreenContent(
    state: GameUiState,
    controlSizeTier: ControlSizeTier = ControlSizeTier.LARGE,
    resumePolicy: ResumePolicy = ResumePolicy.ASK,
    onChangeResumePolicy: (ResumePolicy) -> Unit = {},
    onConfirmResume: () -> Unit = {},
    onDiscardResume: () -> Unit = {},
    onBackToHub: () -> Unit,
    onBottleClick: (Int) -> Unit,
    onPourFinished: (Long) -> Unit,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onAddBottle: () -> Unit,
    onRestart: () -> Unit,
    onNextLevel: () -> Unit,
    onSelectLevel: (Int) -> Unit,
    onOpenLevels: () -> Unit,
    onCloseLevels: () -> Unit,
    onOpenSettings: () -> Unit,
    onCloseSettings: () -> Unit,
    onOpenRules: () -> Unit,
    onCloseRules: () -> Unit,
    onStartTutorial: () -> Unit,
    onSkipOrFinishTutorial: () -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleColorblind: (Boolean) -> Unit,
    onSelectSkin: (BottleSkin) -> Unit,
    onSelectTheme: (AppThemeStyle) -> Unit
) {
    val palette = remember(state.themeStyle) { paletteFor(state.themeStyle) }
    val windowInfo = rememberAdaptiveWindowInfo(controlSizeTier)

    // Frame-synced pour animation driver
    val pourAnim = remember { Animatable(0f) }
    LaunchedEffect(state.activePour?.id) {
        val pour = state.activePour ?: return@LaunchedEffect
        pourAnim.snapTo(0f)
        val totalMs = 460 + pour.amount * 95
        pourAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = totalMs, easing = LinearEasing)
        )
        onPourFinished(pour.id)
    }

    val bottleRects = remember { mutableStateMapOf<Int, Rect>() }
    var arenaOrigin by remember { mutableStateOf(Offset.Zero) }

    LaunchedEffect(state.levelNumber, state.isTutorialMode, state.bottles.size) {
        val validKeys = state.bottles.indices.toSet()
        bottleRects.keys.retainAll(validKeys)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        palette.backgroundTop,
                        palette.backgroundMid,
                        palette.backgroundBottom
                    )
                )
            )
    ) {
        // Ambient dreamy background glow orbs
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientOrb1, Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.18f),
                    radius = size.width * 0.65f
                ),
                center = Offset(size.width * 0.15f, size.height * 0.18f),
                radius = size.width * 0.65f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientOrb2, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.72f),
                    radius = size.width * 0.7f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.72f),
                radius = size.width * 0.7f
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .displayCutoutPadding()
                .padding(
                    horizontal = windowInfo.horizontalPadding,
                    vertical = if (windowInfo.isCompactPhoneLandscape) 4.dp else 10.dp
                ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top HUD Header
            TopGameHeader(
                levelNumber = state.levelNumber,
                isTutorialMode = state.isTutorialMode,
                isMystery = state.isMysteryLevel,
                moveCount = state.moveCount,
                palette = palette,
                onBackToHub = onBackToHub,
                onOpenLevels = onOpenLevels,
                onOpenRules = onOpenRules,
                onOpenSettings = onOpenSettings,
                onSkipTutorial = onSkipOrFinishTutorial
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Tutorial Step Card or Status Banner
            val bannerText = state.tutorialInstruction ?: state.statusBanner
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (windowInfo.isCompactPhoneLandscape) 34.dp else 46.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = bannerText != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    val isTutorialHighlight = state.isTutorialMode && state.tutorialInstruction != null
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                if (isTutorialHighlight) Color(0x33FFD166) else palette.surfaceGlass
                            )
                            .border(
                                width = if (isTutorialHighlight) 1.5.dp else 1.dp,
                                color = if (isTutorialHighlight) Color(0xCCFFD166) else palette.surfaceBorder,
                                shape = RoundedCornerShape(20.dp)
                            )
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = bannerText ?: "",
                            fontSize = if (isTutorialHighlight) 14.sp else 13.sp,
                            fontWeight = if (isTutorialHighlight) FontWeight.Bold else FontWeight.Medium,
                            color = palette.textPrimary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Adaptive Portrait / Landscape Bottle Arena + Tool Dock
            if (windowInfo.useTwoPaneGameLayout) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .onGloballyPositioned { coords ->
                                arenaOrigin = coords.positionInRoot()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        BottleGridArena(
                            bottles = state.bottles,
                            selectedIndex = state.selectedBottleIndex,
                            activePour = state.activePour,
                            pourProgress = pourAnim.value,
                            hintMove = state.hintMove,
                            tutorialTargetIndex = state.tutorialTargetBottleIndex,
                            shakeEvent = state.shakeEvent,
                            skin = state.bottleSkin,
                            palette = palette,
                            showSymbols = state.colorblindSymbols,
                            isLandscape = true,
                            onBottlePositioned = { idx, rect -> bottleRects[idx] = rect },
                            onBottleClick = onBottleClick
                        )
                        PourAnimationOverlay(
                            activePour = state.activePour,
                            pourProgress = pourAnim.value,
                            bottleRects = bottleRects,
                            arenaOrigin = arenaOrigin,
                            skin = state.bottleSkin,
                            palette = palette,
                            showSymbols = state.colorblindSymbols
                        )
                        BottleSparkleOverlay(
                            burst = state.celebrationBurst,
                            bottleRects = bottleRects,
                            arenaOrigin = arenaOrigin
                        )
                        if (state.isTutorialMode) {
                            TutorialPointerOverlay(
                                targetBottleIndex = state.tutorialTargetBottleIndex,
                                bottleRects = bottleRects,
                                arenaOrigin = arenaOrigin
                            )
                        }
                    }

                    if (!state.isTutorialMode) {
                        SideToolDock(
                            canUndo = state.canUndo && state.activePour == null,
                            isComputingHint = state.isComputingHint,
                            extraRemaining = (state.maxExtraBottles - state.extraBottlesAdded).coerceAtLeast(0),
                            isBusy = state.activePour != null,
                            palette = palette,
                            onUndo = onUndo,
                            onHint = onHint,
                            onAddBottle = onAddBottle,
                            onRestart = onRestart
                        )
                    }
                }
            } else {
                // Portrait Mode (Phone & PAD)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .onGloballyPositioned { coords ->
                            arenaOrigin = coords.positionInRoot()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    BottleGridArena(
                        bottles = state.bottles,
                        selectedIndex = state.selectedBottleIndex,
                        activePour = state.activePour,
                        pourProgress = pourAnim.value,
                        hintMove = state.hintMove,
                        tutorialTargetIndex = state.tutorialTargetBottleIndex,
                        shakeEvent = state.shakeEvent,
                        skin = state.bottleSkin,
                        palette = palette,
                        showSymbols = state.colorblindSymbols,
                        isLandscape = false,
                        onBottlePositioned = { idx, rect -> bottleRects[idx] = rect },
                        onBottleClick = onBottleClick
                    )

                    PourAnimationOverlay(
                        activePour = state.activePour,
                        pourProgress = pourAnim.value,
                        bottleRects = bottleRects,
                        arenaOrigin = arenaOrigin,
                        skin = state.bottleSkin,
                        palette = palette,
                        showSymbols = state.colorblindSymbols
                    )

                    BottleSparkleOverlay(
                        burst = state.celebrationBurst,
                        bottleRects = bottleRects,
                        arenaOrigin = arenaOrigin
                    )

                    if (state.isTutorialMode) {
                        TutorialPointerOverlay(
                            targetBottleIndex = state.tutorialTargetBottleIndex,
                            bottleRects = bottleRects,
                            arenaOrigin = arenaOrigin
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (state.isTutorialMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(palette.surfaceGlass)
                            .border(1.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "💡 规则：只有【相同颜色】或【空瓶】才能倒入，装满 4 层同色即封口！",
                            fontSize = if (windowInfo.seniorMode) 15.sp else 13.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = windowInfo.maxControlsWidth)
                            .padding(bottom = windowInfo.bottomErgonomicPadding),
                        contentAlignment = Alignment.Center
                    ) {
                        BottomToolDock(
                            canUndo = state.canUndo && state.activePour == null,
                            isComputingHint = state.isComputingHint,
                            extraRemaining = (state.maxExtraBottles - state.extraBottlesAdded).coerceAtLeast(0),
                            isBusy = state.activePour != null,
                            windowInfo = windowInfo,
                            palette = palette,
                            onUndo = onUndo,
                            onHint = onHint,
                            onAddBottle = onAddBottle,
                            onRestart = onRestart
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }

        // Resume unfinished match dialog
        if (state.pendingResumeSummary != null) {
            ResumeGameDialog(
                gameTitle = "🧪 彩虹倒水瓶",
                summary = state.pendingResumeSummary,
                currentPolicy = resumePolicy,
                palette = palette,
                onPolicyChange = onChangeResumePolicy,
                onResume = onConfirmResume,
                onStartNew = onDiscardResume
            )
        }

        // Victory confetti & dialog
        VictoryConfettiOverlay(visible = state.isWon)
        if (state.isWon) {
            if (state.isTutorialMode) {
                TutorialCompleteDialog(
                    palette = palette,
                    onStartRealGame = onSkipOrFinishTutorial,
                    onReplayTutorial = onStartTutorial
                )
            } else {
                VictoryDialog(
                    levelNumber = state.levelNumber,
                    moves = state.moveCount,
                    parMoves = state.parMoves,
                    stars = state.earnedStars,
                    palette = palette,
                    onReplay = onRestart,
                    onNextLevel = onNextLevel
                )
            }
        }

        if (state.showLevelSheet) {
            LevelSelectorSheet(
                currentLevel = state.levelNumber,
                maxUnlockedLevel = state.maxUnlockedLevel,
                levelStars = state.levelStars,
                palette = palette,
                onSelectLevel = onSelectLevel,
                onDismiss = onCloseLevels
            )
        }

        if (state.showRulesSheet) {
            SharedGameGuideSheet(
                game = MiniGameCatalog.waterSortGame,
                palette = palette,
                onStartTutorial = onStartTutorial,
                onDismiss = onCloseRules
            )
        }

        if (state.showSettingsSheet) {
            SettingsSheet(
                soundEnabled = state.soundEnabled,
                hapticsEnabled = state.hapticsEnabled,
                colorblindSymbols = state.colorblindSymbols,
                bottleSkin = state.bottleSkin,
                themeStyle = state.themeStyle,
                palette = palette,
                onToggleSound = onToggleSound,
                onToggleHaptics = onToggleHaptics,
                onToggleColorblind = onToggleColorblind,
                onSelectSkin = onSelectSkin,
                onSelectTheme = onSelectTheme,
                onDismiss = onCloseSettings
            )
        }
    }
}

@Composable
private fun TopGameHeader(
    levelNumber: Int,
    isTutorialMode: Boolean,
    isMystery: Boolean,
    moveCount: Int,
    palette: GameThemePalette,
    onBackToHub: () -> Unit,
    onOpenLevels: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenSettings: () -> Unit,
    onSkipTutorial: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Back to Hub button
        GlassIconButton(
            label = "←",
            palette = palette,
            onClick = onBackToHub
        )

        // Center Pill (Tutorial badge OR Level selector pill)
        if (isTutorialMode) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surfaceGlass)
                    .border(1.2.dp, Color(0xAAFFD166), RoundedCornerShape(20.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "🎓 新手教程",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(palette.surfaceGlass)
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(20.dp))
                    .clickable(onClick = onOpenLevels)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "第 $levelNumber 关 ▾",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary,
                        maxLines = 1
                    )
                    if (isMystery) {
                        Text(
                            text = "盲盒?",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1E1B4B),
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(Color(0xFFFDE047))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Text(
                    text = "已走 $moveCount 步",
                    fontSize = 11.5.sp,
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
        }

        // Right controls
        if (isTutorialMode) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(palette.surfaceGlass)
                    .border(1.dp, palette.surfaceBorder, RoundedCornerShape(18.dp))
                    .clickable(onClick = onSkipTutorial)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "跳过",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary
                )
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(
                    label = "?",
                    palette = palette,
                    onClick = onOpenRules
                )
                GlassIconButton(
                    label = "⚙",
                    palette = palette,
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun GlassIconButton(
    label: String,
    palette: GameThemePalette,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(palette.surfaceGlass)
            .border(1.dp, palette.surfaceBorder, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary
        )
    }
}

@Composable
private fun BottleGridArena(
    bottles: List<Bottle>,
    selectedIndex: Int?,
    activePour: ActivePour?,
    pourProgress: Float,
    hintMove: com.watersort.game.engine.Move?,
    tutorialTargetIndex: Int?,
    shakeEvent: ShakeEvent?,
    skin: BottleSkin,
    palette: GameThemePalette,
    showSymbols: Boolean,
    isLandscape: Boolean,
    onBottlePositioned: (Int, Rect) -> Unit,
    onBottleClick: (Int) -> Unit
) {
    if (bottles.isEmpty()) return

    val rows: List<List<Int>> = remember(bottles.size, isLandscape) {
        val count = bottles.size
        val indices = (0 until count).toList()
        if (isLandscape) {
            if (count <= 8) listOf(indices)
            else {
                val topCount = (count + 1) / 2
                listOf(indices.take(topCount), indices.drop(topCount))
            }
        } else {
            when {
                count <= 5 -> listOf(indices)
                count <= 10 -> {
                    val topCount = (count + 1) / 2
                    listOf(indices.take(topCount), indices.drop(topCount))
                }
                else -> {
                    val r1 = (count + 2) / 3
                    val r2 = (count - r1 + 1) / 2
                    listOf(
                        indices.take(r1),
                        indices.drop(r1).take(r2),
                        indices.drop(r1 + r2)
                    )
                }
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        val maxPerRow = rows.maxOf { it.size }.coerceAtLeast(1)
        val rowCount = rows.size

        val hSpacing: Dp = if (maxPerRow >= 6) 8.dp else 16.dp
        val vSpacing: Dp = if (rowCount >= 3) 18.dp else 30.dp

        val availW = (maxWidth - hSpacing * (maxPerRow - 1) - 12.dp).coerceAtLeast(120.dp)
        val availH = (maxHeight - vSpacing * (rowCount - 1) - 32.dp).coerceAtLeast(160.dp)

        val maxBottleW = (availW / maxPerRow).coerceIn(44.dp, 74.dp)
        val maxBottleH = (availH / rowCount).coerceIn(112.dp, 200.dp)

        val idealHFromW = maxBottleW * 2.72f
        val bottleHeight = minOf(maxBottleH, idealHFromW)
        val bottleWidth = (bottleHeight / 2.72f).coerceAtMost(maxBottleW)

        val pourFillFraction = if (activePour != null) {
            ((pourProgress - 0.24f) / (0.78f - 0.24f)).coerceIn(0f, 1f)
        } else {
            0f
        }

        Column(
            verticalArrangement = Arrangement.spacedBy(vSpacing, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            rows.forEach { rowIndices ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(hSpacing, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rowIndices.forEach { idx ->
                        val bottle = bottles[idx]
                        val isPourSource = activePour?.fromIndex == idx
                        val isPourTarget = activePour?.toIndex == idx

                        InteractiveBottle(
                            bottle = bottle,
                            index = idx,
                            width = bottleWidth,
                            height = bottleHeight,
                            isSelected = selectedIndex == idx,
                            isHiddenForPour = isPourSource,
                            isHintSource = hintMove?.fromIndex == idx || tutorialTargetIndex == idx,
                            isHintTarget = hintMove?.toIndex == idx,
                            shakeTriggerId = if (shakeEvent?.bottleIndex == idx) shakeEvent.id else null,
                            extraFillColor = if (isPourTarget) activePour.color else null,
                            extraFillUnits = if (isPourTarget) {
                                activePour.amount * pourFillFraction
                            } else {
                                0f
                            },
                            skin = skin,
                            palette = palette,
                            showSymbols = showSymbols,
                            onPositioned = onBottlePositioned,
                            onClick = { onBottleClick(idx) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomToolDock(
    canUndo: Boolean,
    isComputingHint: Boolean,
    extraRemaining: Int,
    isBusy: Boolean,
    windowInfo: AdaptiveWindowInfo,
    palette: GameThemePalette,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onAddBottle: () -> Unit,
    onRestart: () -> Unit
) {
    val iconCircle = windowInfo.waterSortCircleSize
    val labelSp = when (windowInfo.sizeTier) {
        ControlSizeTier.SMALL -> 12.sp
        ControlSizeTier.MEDIUM -> 13.5.sp
        ControlSizeTier.LARGE -> 15.sp
        ControlSizeTier.EXTRA_LARGE -> 17.sp
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(palette.surfaceGlass)
            .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(24.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockActionButton("↩", "撤销", canUndo, null, palette, iconCircle, labelSp, onClick = onUndo)
        DockActionButton("💡", "提示", !isBusy && !isComputingHint, null, palette, iconCircle, labelSp, isLoading = isComputingHint, onClick = onHint)
        DockActionButton("🧪", "加空瓶", !isBusy && extraRemaining > 0, if (extraRemaining > 0) "+$extraRemaining" else null, palette, iconCircle, labelSp, onClick = onAddBottle)
        DockActionButton("↻", "重开", !isBusy, null, palette, iconCircle, labelSp, onClick = onRestart)
    }
}

@Composable
private fun SideToolDock(
    canUndo: Boolean,
    isComputingHint: Boolean,
    extraRemaining: Int,
    isBusy: Boolean,
    palette: GameThemePalette,
    onUndo: () -> Unit,
    onHint: () -> Unit,
    onAddBottle: () -> Unit,
    onRestart: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surfaceGlass)
            .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DockActionButton("↩", "撤销", canUndo, null, palette, 44.dp, 12.sp, onClick = onUndo)
        DockActionButton("💡", "提示", !isBusy && !isComputingHint, null, palette, 44.dp, 12.sp, isLoading = isComputingHint, onClick = onHint)
        DockActionButton("🧪", "加空瓶", !isBusy && extraRemaining > 0, if (extraRemaining > 0) "+$extraRemaining" else null, palette, 44.dp, 12.sp, onClick = onAddBottle)
        DockActionButton("↻", "重开", !isBusy, null, palette, 44.dp, 12.sp, onClick = onRestart)
    }
}

@Composable
private fun DockActionButton(
    iconText: String,
    label: String,
    enabled: Boolean,
    badge: String?,
    palette: GameThemePalette,
    circleSize: Dp = 48.dp,
    labelSp: androidx.compose.ui.unit.TextUnit = 13.sp,
    isLoading: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(78.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .alpha(if (enabled || isLoading) 1f else 0.42f)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                modifier = Modifier
                    .size(circleSize)
                    .clip(CircleShape)
                    .background(palette.accentPrimary.copy(alpha = if (palette.isDark) 0.22f else 0.16f))
                    .border(1.2.dp, palette.surfaceBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.4.dp,
                        color = palette.accentPrimary
                    )
                } else {
                    Text(
                        text = iconText,
                        fontSize = 22.sp,
                        color = palette.textPrimary
                    )
                }
            }
            if (badge != null) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.accentSecondary)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = badge,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            fontSize = labelSp,
            fontWeight = FontWeight.Bold,
            color = palette.textPrimary,
            maxLines = 1
        )
    }
}

@Preview(showBackground = true, widthDp = 390, heightDp = 844)
@Composable
fun WaterSortGamePreview() {
    val lvl = LevelGenerator.generateTutorialLevel()
    GameScreenContent(
        state = GameUiState(
            isTutorialMode = true,
            tutorialStep = 0,
            bottles = lvl.initialBottles,
            bottleSkin = BottleSkin.CLASSIC_TUBE,
            themeStyle = AppThemeStyle.STARRY_NIGHT
        ),
        onBackToHub = {},
        onBottleClick = {},
        onPourFinished = {},
        onUndo = {},
        onHint = {},
        onAddBottle = {},
        onRestart = {},
        onNextLevel = {},
        onSelectLevel = {},
        onOpenLevels = {},
        onCloseLevels = {},
        onOpenSettings = {},
        onCloseSettings = {},
        onOpenRules = {},
        onCloseRules = {},
        onStartTutorial = {},
        onSkipOrFinishTutorial = {},
        onToggleSound = {},
        onToggleHaptics = {},
        onToggleColorblind = {},
        onSelectSkin = {},
        onSelectTheme = {}
    )
}
