package com.watersort.game.hub

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.BuildConfig
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.importer.GameImportResult
import com.watersort.game.importer.GamePackageManager
import com.watersort.game.importer.ImportGameSheet
import com.watersort.game.importer.ImportedGameRecord
import com.watersort.game.ota.AppOtaUpdateSection
import com.watersort.game.ui.theme.GameThemePalette
import com.watersort.game.ui.theme.paletteFor

/**
 * Adaptive Offline Mini-Game Collection Hub:
 * - Phone Portrait: 2-column compact grid
 * - Phone Landscape: 3-column wide grid
 * - Tablet (PAD) Portrait: 3-column spacious cards with larger icons & typography
 * - Tablet (PAD) Landscape: Split Navigation Rail (left) + 3-column Gallery (right)
 */
@Composable
fun GameHubScreen(
    waterSortLatestLevel: Int,
    waterSortTotalStars: Int,
    waterSortTutorialDone: Boolean,
    waterSortHasSnapshot: Boolean,
    collectionStorage: CollectionStorage,
    packageManager: GamePackageManager,
    importedGames: List<ImportedGameRecord>,
    otaMirrorPrefix: String,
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
    onMirrorPrefixChange: (String) -> Unit,
    onImportFromUri: (Uri) -> GameImportResult,
    onImportSampleGame: () -> GameImportResult,
    onRefreshImportedGames: () -> Unit,
    onDeleteImportedGame: (String) -> Unit,
    onLaunchGame: (gameId: String, forceTutorial: Boolean) -> Unit
) {
    val palette = remember(themeStyle) { paletteFor(themeStyle) }
    val windowInfo = rememberAdaptiveWindowInfo(controlSizeTier)
    var selectedCategory by remember { mutableStateOf(GameCategory.ALL) }
    var previewRulesGame by remember { mutableStateOf<MiniGameDescriptor?>(null) }
    var showHubSettings by remember { mutableStateOf(false) }
    var showImportSheet by remember { mutableStateOf(false) }
    var importStatusMsg by remember { mutableStateOf<String?>(null) }
    var importStatusIsError by remember { mutableStateOf(false) }

    val handleImportResult: (GameImportResult) -> Unit = { res ->
        when (res) {
            is GameImportResult.Success -> {
                importStatusIsError = false
                importStatusMsg = if (res.isUpdate) {
                    "🔄 已更新「${res.record.title}」(v${res.record.version})，原有最高分与进度已保留！"
                } else {
                    "✅ 成功导入「${res.record.title}」(v${res.record.version})，点击「开玩」或回到大厅即可游玩！"
                }
            }
            is GameImportResult.Failure -> {
                importStatusIsError = true
                importStatusMsg = "⚠️ ${res.reason}"
            }
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            handleImportResult(onImportFromUri(uri))
        }
    }

    val importedDescriptors = remember(importedGames) {
        importedGames.map { it.toDescriptor() }
    }
    val allDescriptors = remember(importedDescriptors) {
        MiniGameCatalog.allGames + importedDescriptors
    }

    val filteredGames = remember(selectedCategory, allDescriptors, importedDescriptors) {
        when (selectedCategory) {
            GameCategory.ALL -> allDescriptors
            GameCategory.IMPORTED -> importedDescriptors
            else -> allDescriptors.filter { it.category == selectedCategory }
        }
    }

    fun categoryChipLabel(cat: GameCategory): String = when (cat) {
        GameCategory.ALL -> "全部 (${allDescriptors.size})"
        GameCategory.IMPORTED -> if (importedDescriptors.isNotEmpty()) "已导入 (${importedDescriptors.size})" else "已导入"
        else -> cat.label
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.backgroundTop, palette.backgroundMid, palette.backgroundBottom)
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientOrb1, Color.Transparent),
                    center = Offset(size.width * 0.16f, size.height * 0.12f),
                    radius = size.width * 0.72f
                ),
                center = Offset(size.width * 0.16f, size.height * 0.12f),
                radius = size.width * 0.72f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.ambientOrb2, Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.76f),
                    radius = size.width * 0.72f
                ),
                center = Offset(size.width * 0.88f, size.height * 0.76f),
                radius = size.width * 0.72f
            )
        }

        if (windowInfo.useTabletNavRail) {
            // ---- TABLET (PAD) LANDSCAPE SPLIT RAIL LAYOUT (Tuned for 12.1" 7:5 OPPO Pad Air 6) ----
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding()
                    .padding(if (windowInfo.isLargeTablet) 24.dp else 18.dp),
                horizontalArrangement = Arrangement.spacedBy(if (windowInfo.isLargeTablet) 22.dp else 18.dp)
            ) {
                // Left Navigation Rail
                Column(
                    modifier = Modifier
                        .width(windowInfo.tabletNavRailWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(26.dp))
                        .background(palette.surfaceGlass)
                        .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(26.dp))
                        .verticalScroll(rememberScrollState())
                        .padding(if (windowInfo.isLargeTablet) 20.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "🎮 游戏盒子",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "PAD 宽屏版 · v${BuildConfig.VERSION_NAME}",
                        fontSize = 12.sp,
                        color = palette.accentPrimary,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    Text("游戏分类", fontSize = 13.sp, color = palette.textSecondary, fontWeight = FontWeight.SemiBold)
                    GameCategory.entries.forEach { cat ->
                        ErgonomicActionButton(
                            text = categoryChipLabel(cat),
                            palette = palette,
                            windowInfo = windowInfo,
                            highlighted = selectedCategory == cat,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { selectedCategory = cat }
                        )
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    ErgonomicActionButton(
                        text = "📦 导入新游戏",
                        palette = palette,
                        windowInfo = windowInfo,
                        highlighted = true,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            importStatusMsg = null
                            showImportSheet = true
                        }
                    )
                    ErgonomicActionButton(
                        text = "🔘 按键：${controlSizeTier.label}",
                        palette = palette,
                        windowInfo = windowInfo,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onSelectControlSize(controlSizeTier.next()) }
                    )
                    ErgonomicActionButton(
                        text = "⚙ 全局设置",
                        palette = palette,
                        windowInfo = windowInfo,
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showHubSettings = true }
                    )
                }

                // Right Wide Gallery
                LazyVerticalGrid(
                    columns = GridCells.Fixed(windowInfo.hubGridColumns),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(windowInfo.hubGridSpacing),
                    verticalArrangement = Arrangement.spacedBy(windowInfo.hubGridSpacing)
                ) {
                    if (selectedCategory == GameCategory.IMPORTED && filteredGames.isEmpty()) {
                        item(span = { GridItemSpan(windowInfo.hubGridColumns) }) {
                            EmptyImportedGamesCard(
                                palette = palette,
                                windowInfo = windowInfo,
                                onOpenImportSheet = {
                                    importStatusMsg = null
                                    showImportSheet = true
                                }
                            )
                        }
                    }
                    items(filteredGames, key = { it.id }) { game ->
                        val (progressLabel, hasSnap) = resolveCardBadge(
                            game = game,
                            waterSortLatestLevel = waterSortLatestLevel,
                            waterSortTotalStars = waterSortTotalStars,
                            waterSortTutorialDone = waterSortTutorialDone,
                            waterSortHasSnapshot = waterSortHasSnapshot,
                            collectionStorage = collectionStorage
                        )
                        ArcadeGameGridCard(
                            game = game,
                            progressLabel = progressLabel,
                            hasSavedSnapshot = hasSnap,
                            windowInfo = windowInfo,
                            palette = palette,
                            onPlay = { onLaunchGame(game.id, false) },
                            onOpenRules = { previewRulesGame = game }
                        )
                    }
                }
            }
        } else {
            // ---- PHONE (PORTRAIT/LANDSCAPE) & TABLET PORTRAIT LAYOUT ----
            val cols = windowInfo.hubGridColumns
            LazyVerticalGrid(
                columns = GridCells.Fixed(cols),
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .displayCutoutPadding(),
                contentPadding = PaddingValues(
                    horizontal = windowInfo.horizontalPadding,
                    vertical = when {
                        windowInfo.isCompactPhoneLandscape -> 8.dp
                        windowInfo.isLargeTablet -> 20.dp
                        windowInfo.isLandscape -> 10.dp
                        else -> 16.dp
                    }
                ),
                horizontalArrangement = Arrangement.spacedBy(windowInfo.hubGridSpacing),
                verticalArrangement = Arrangement.spacedBy(windowInfo.hubGridSpacing)
            ) {
                item(span = { GridItemSpan(cols) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "🎮 游戏盒子",
                                    fontSize = if (windowInfo.isTablet) 26.sp else 22.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "v${BuildConfig.VERSION_NAME}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(palette.accentPrimary.copy(alpha = 0.85f))
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${allDescriptors.size} 款离线游戏 · 支持自行导入 · 残局续玩",
                                fontSize = if (windowInfo.isTablet) 13.5.sp else 11.5.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(windowInfo.headerIconSize)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.accentPrimary)
                                    .clickable {
                                        importStatusMsg = null
                                        showImportSheet = true
                                    }
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "➕ 导入",
                                    fontSize = if (windowInfo.seniorMode) 14.5.sp else 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            SmallGlassCircleButton(
                                label = "⚙",
                                palette = palette,
                                sizeDp = windowInfo.headerIconSize,
                                onClick = { showHubSettings = true }
                            )
                        }
                    }
                }

                item(span = { GridItemSpan(cols) }) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GameCategory.entries.forEach { cat ->
                            GlassChipButton(
                                text = categoryChipLabel(cat),
                                selected = selectedCategory == cat,
                                palette = palette,
                                onClick = { selectedCategory = cat }
                            )
                        }
                    }
                }

                if (selectedCategory == GameCategory.IMPORTED && filteredGames.isEmpty()) {
                    item(span = { GridItemSpan(cols) }) {
                        EmptyImportedGamesCard(
                            palette = palette,
                            windowInfo = windowInfo,
                            onOpenImportSheet = {
                                importStatusMsg = null
                                showImportSheet = true
                            }
                        )
                    }
                }

                items(filteredGames, key = { it.id }) { game ->
                    val (progressLabel, hasSnap) = resolveCardBadge(
                        game = game,
                        waterSortLatestLevel = waterSortLatestLevel,
                        waterSortTotalStars = waterSortTotalStars,
                        waterSortTutorialDone = waterSortTutorialDone,
                        waterSortHasSnapshot = waterSortHasSnapshot,
                        collectionStorage = collectionStorage
                    )
                    ArcadeGameGridCard(
                        game = game,
                        progressLabel = progressLabel,
                        hasSavedSnapshot = hasSnap,
                        windowInfo = windowInfo,
                        palette = palette,
                        onPlay = { onLaunchGame(game.id, false) },
                        onOpenRules = { previewRulesGame = game }
                    )
                }
            }
        }

        val rulesTarget = previewRulesGame
        if (rulesTarget != null) {
            SharedGameGuideSheet(
                game = rulesTarget,
                palette = palette,
                onStartTutorial = if (rulesTarget.hasInteractiveTutorial) {
                    { onLaunchGame(rulesTarget.id, true) }
                } else null,
                onDeleteImported = if (rulesTarget.isImported) {
                    { onDeleteImportedGame(rulesTarget.id) }
                } else null,
                onDismiss = { previewRulesGame = null }
            )
        }

        if (showImportSheet) {
            ImportGameSheet(
                importedGames = importedGames,
                packageManager = packageManager,
                otaMirrorPrefix = otaMirrorPrefix,
                statusMessage = importStatusMsg,
                statusIsError = importStatusIsError,
                palette = palette,
                windowInfo = windowInfo,
                onPickFileToImport = {
                    openDocumentLauncher.launch(arrayOf("*/*"))
                },
                onImportBuiltInSample = {
                    handleImportResult(onImportSampleGame())
                },
                onOnlinePluginInstalled = { res ->
                    onRefreshImportedGames()
                    handleImportResult(res)
                },
                onPlayImported = { id ->
                    onLaunchGame(id, false)
                },
                onDeleteImported = { id ->
                    onDeleteImportedGame(id)
                    importStatusIsError = false
                    importStatusMsg = "🗑 已移除该导入游戏包。"
                },
                onDismiss = { showImportSheet = false }
            )
        }

        if (showHubSettings) {
            HubGlobalSettingsSheet(
                palette = palette,
                themeStyle = themeStyle,
                controlSizeTier = controlSizeTier,
                resumePolicy = resumePolicy,
                soundEnabled = soundEnabled,
                hapticsEnabled = hapticsEnabled,
                otaMirrorPrefix = otaMirrorPrefix,
                onSelectTheme = onSelectTheme,
                onSelectControlSize = onSelectControlSize,
                onSelectResumePolicy = onSelectResumePolicy,
                onToggleSound = onToggleSound,
                onToggleHaptics = onToggleHaptics,
                onMirrorPrefixChange = onMirrorPrefixChange,
                onDismiss = { showHubSettings = false }
            )
        }
    }
}

private fun resolveCardBadge(
    game: MiniGameDescriptor,
    waterSortLatestLevel: Int,
    waterSortTotalStars: Int,
    waterSortTutorialDone: Boolean,
    waterSortHasSnapshot: Boolean,
    collectionStorage: CollectionStorage
): Pair<String, Boolean> {
    if (game.id == MiniGameCatalog.ID_WATER_SORT) {
        val label = if (waterSortTutorialDone) {
            "最新第 $waterSortLatestLevel 关 · ★$waterSortTotalStars"
        } else "含互动新手教程"
        return label to waterSortHasSnapshot
    }

    val hasSnap = collectionStorage.loadSnapshot(game.id) != null
    if (game.isImported) {
        val best = collectionStorage.getBestScore(game.id)
        val wins = collectionStorage.getWins(game.id)
        val label = when {
            best > 0 -> "最高 $best 分 · v${game.version ?: "1.0.0"}"
            wins > 0 -> "已通关 $wins 局 · v${game.version ?: "1.0.0"}"
            else -> "已导入 · v${game.version ?: "1.0.0"}"
        }
        return label to hasSnap
    }
    val label = when (game.id) {
        MiniGameCatalog.ID_PET_LINK -> {
            val latest = collectionStorage.getLatestProgressStage(game.id, 1).coerceIn(1, 50)
            val cleared = collectionStorage.getClearedStages(game.id).size
            val best = collectionStorage.getBestScore(game.id)
            when {
                !collectionStorage.isTutorialDone(game.id) && cleared == 0 && best == 0 -> "原版50关 · 含互动教学"
                cleared > 0 && best > 0 -> "已通 $cleared/50 关 · 最高 $best"
                best > 0 -> "第 $latest/50 关 · 最高 $best"
                else -> "第 $latest/50 关 · 随时存档"
            }
        }

        MiniGameCatalog.ID_LINKLINK,
        MiniGameCatalog.ID_MATCH3 -> {
            val latest = collectionStorage.getLatestProgressStage(game.id, 1)
            val best = collectionStorage.getBestScore(game.id)
            when {
                !collectionStorage.isTutorialDone(game.id) && latest == 1 && best == 0 -> "含互动新手教程"
                best > 0 -> "最新第 $latest 关 · 最高 $best"
                else -> "最新进度：第 $latest 关"
            }
        }

        MiniGameCatalog.ID_KLOTSKI -> {
            val cleared = collectionStorage.getClearedStages(game.id).size
            val latest = collectionStorage.getLatestProgressStage(game.id, 0) + 1
            if (!collectionStorage.isTutorialDone(game.id) && cleared == 0) "含互动新手教程"
            else "第 $latest 局 · 已通 $cleared/8"
        }

        MiniGameCatalog.ID_STARWATCH -> {
            val cleared = collectionStorage.getInt("sw_cleared_levels", 0)
            val stars = collectionStorage.getInt("sw_total_stars", 0)
            when {
                cleared > 0 -> "已通 $cleared/100 关 · ★$stars"
                collectionStorage.isTutorialDone(game.id) -> "100关战役 · 图鉴已开启"
                else -> "100关塔防 · 含互动训练营"
            }
        }

        MiniGameCatalog.ID_2048,
        MiniGameCatalog.ID_WATERMELON,
        MiniGameCatalog.ID_TETRIS,
        MiniGameCatalog.ID_SNAKE,
        MiniGameCatalog.ID_MEMORY -> {
            val best = collectionStorage.getBestScore(game.id)
            if (best > 0) "最高 $best 分" else if (collectionStorage.isTutorialDone(game.id)) "已学会 · 开玩" else "含互动新手教程"
        }

        else -> {
            val wins = collectionStorage.getWins(game.id)
            if (wins > 0) "已通关 $wins 局" else if (collectionStorage.isTutorialDone(game.id)) "已学会 · 开玩" else "含互动新手教程"
        }
    }
    return label to hasSnap
}

@Composable
private fun ArcadeGameGridCard(
    game: MiniGameDescriptor,
    progressLabel: String,
    hasSavedSnapshot: Boolean,
    windowInfo: AdaptiveWindowInfo,
    palette: GameThemePalette,
    onPlay: () -> Unit,
    onOpenRules: () -> Unit
) {
    val iconSize = windowInfo.hubCardIconSize
    val titleSp = when {
        windowInfo.isLargeTablet -> 18.5.sp
        windowInfo.isTablet || windowInfo.seniorMode -> 17.sp
        windowInfo.isCompactPhoneLandscape -> 14.5.sp
        else -> 16.sp
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surfaceGlass)
            .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            .bouncyClickable(onClick = onPlay)
            .padding(
                when {
                    windowInfo.isLargeTablet -> 17.dp
                    windowInfo.isTablet -> 15.dp
                    windowInfo.isCompactPhoneLandscape -> 10.dp
                    else -> 13.dp
                }
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(iconSize)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Brush.linearGradient(listOf(game.accentStart, game.accentEnd))),
                contentAlignment = Alignment.Center
            ) {
                Text(text = game.iconEmoji, fontSize = if (windowInfo.isTablet) 31.sp else 27.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                if (game.isImported && !hasSavedSnapshot) {
                    Text(
                        text = if (game.isNativePlugin) "⚡原生" else "导入",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (game.isNativePlugin) Color(0xFF8B5CF6) else Color(0xFF0EA5E9))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                if (hasSavedSnapshot) {
                    Text(
                        text = "有残局",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF1E1B4B),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFDE047))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(if (windowInfo.seniorMode) 36.dp else 32.dp)
                        .clip(CircleShape)
                        .background(palette.surfaceGlass)
                        .border(1.dp, palette.surfaceBorder, CircleShape)
                        .clickable(onClick = onOpenRules),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "?",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.textPrimary
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = game.title,
            fontSize = titleSp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = game.subtitle,
            fontSize = if (windowInfo.seniorMode) 12.5.sp else 11.5.sp,
            color = palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(game.accentStart.copy(alpha = 0.22f), game.accentEnd.copy(alpha = 0.22f))
                    )
                )
                .padding(horizontal = 8.dp, vertical = 5.dp)
        ) {
            Text(
                text = progressLabel,
                fontSize = if (windowInfo.seniorMode) 12.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HubGlobalSettingsSheet(
    palette: GameThemePalette,
    themeStyle: AppThemeStyle,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    otaMirrorPrefix: String,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onSelectControlSize: (ControlSizeTier) -> Unit,
    onSelectResumePolicy: (ResumePolicy) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onMirrorPrefixChange: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sheetBg = if (palette.isDark) Color(0xFF141D3D) else Color(0xFFFFF8F2)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "游戏盒子 · 全局设置 (v${BuildConfig.VERSION_NAME})",
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                color = palette.textPrimary
            )

            Text(
                text = "🔘 适老化按键大小挡位（当前：${controlSizeTier.label}）",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ControlSizeTier.entries.forEach { tier ->
                    GlassChipButton(
                        text = tier.label,
                        selected = controlSizeTier == tier,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectControlSize(tier) }
                    )
                }
            }
            Text(
                text = "小号精致紧凑，中号标准舒适，大号适合长辈日常，超大号提供最大触控区与特大字号。",
                fontSize = 12.sp,
                color = palette.textSecondary
            )

            HubSwitchRow(
                title = "🔊 游戏音效",
                subtitle = "全合集通用点击、合成与通关音效",
                checked = soundEnabled,
                palette = palette,
                onCheckedChange = onToggleSound
            )
            HubSwitchRow(
                title = "📳 震动反馈",
                subtitle = "按键与过关轻触震动",
                checked = hapticsEnabled,
                palette = palette,
                onCheckedChange = onToggleHaptics
            )

            Text(
                text = "💾 残局续玩提醒方式",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ResumePolicy.entries.forEach { p ->
                    GlassChipButton(
                        text = p.label,
                        selected = resumePolicy == p,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectResumePolicy(p) }
                    )
                }
            }
            Text(
                text = resumePolicy.desc,
                fontSize = 12.sp,
                color = palette.textSecondary
            )

            Text(
                text = "🎨 界面主题风格",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppThemeStyle.entries.forEach { st ->
                    GlassChipButton(
                        text = st.displayName,
                        selected = themeStyle == st,
                        palette = palette,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTheme(st) }
                    )
                }
            }

            AppOtaUpdateSection(
                palette = palette,
                mirrorPrefix = otaMirrorPrefix,
                onMirrorPrefixChange = onMirrorPrefixChange
            )
        }
    }
}

@Composable
private fun EmptyImportedGamesCard(
    palette: GameThemePalette,
    windowInfo: AdaptiveWindowInfo,
    onOpenImportSheet: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(palette.surfaceGlass)
            .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 20.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = "📦", fontSize = 42.sp)
        Text(
            text = "还没有自行导入的小游戏",
            fontSize = if (windowInfo.seniorMode) 19.sp else 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = palette.textPrimary
        )
        Text(
            text = "支持导入纯原生 Kotlin/Compose 插件（.gbplugin / .zip）或离线小游戏，无需重新安装 App 就能无限扩充原生游戏库！",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = palette.textSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        ErgonomicActionButton(
            text = "➕ 立即导入游戏 / 体验示例",
            palette = palette,
            windowInfo = windowInfo,
            highlighted = true,
            modifier = Modifier.fillMaxWidth(),
            onClick = onOpenImportSheet
        )
    }
}

@Composable
private fun HubSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    palette: GameThemePalette,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(palette.surfaceGlass)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
            Text(subtitle, fontSize = 12.sp, color = palette.textSecondary)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accentPrimary
            )
        )
    }
}
