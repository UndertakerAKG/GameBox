package com.watersort.game.importer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.data.SavedSnapshot
import com.watersort.game.hub.GameRuleStep
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.plugin.NativeGamePlugin
import com.watersort.game.plugin.PluginControlSize
import com.watersort.game.plugin.PluginHostBridge
import com.watersort.game.plugin.PluginSound
import com.watersort.game.plugin.PluginThemeColors
import com.watersort.game.ui.theme.GameThemePalette

/**
 * Pure-native Jetpack Compose host screen for dynamically loaded Kotlin/Compose game plugins
 * (`.gbplugin` / `.zip` with `classes.dex`). Zero WebView — 100% native rendering!
 */
@Composable
fun NativePluginPlayerScreen(
    record: ImportedGameRecord,
    packageManager: GamePackageManager,
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    onBackToHub: () -> Unit
) {
    val context = LocalContext.current.applicationContext
    var reloadNonce by remember(record.id) { mutableIntStateOf(0) }

    val loadResult = remember(record.id, record.importedAtMs, reloadNonce) {
        val dexFile = packageManager.resolveAssetFile(record.id, record.entryFile)
        if (dexFile == null) {
            NativePluginLoadResult.Failure("找不到插件文件（${record.entryFile}），请重新导入。")
        } else {
            NativePluginLoader.loadPlugin(context, record, dexFile)
        }
    }

    val loadedPlugin: NativeGamePlugin? = (loadResult as? NativePluginLoadResult.Loaded)?.plugin

    // Merge rules from plugin instance if manifest had none
    val descriptor = remember(record, loadedPlugin) {
        val base = record.toDescriptor()
        if (loadedPlugin != null && record.rules.isEmpty() && loadedPlugin.rules.isNotEmpty()) {
            base.copy(
                rules = loadedPlugin.rules.map { GameRuleStep(it.icon, it.title, it.description) },
                tips = loadedPlugin.tips
            )
        } else base
    }

    var showRules by remember { mutableStateOf(false) }
    var bestScore by remember(record.id) { mutableIntStateOf(storage.getBestScore(record.id)) }
    var wins by remember(record.id) { mutableIntStateOf(storage.getWins(record.id)) }
    var latestStage by remember(record.id) { mutableIntStateOf(storage.getLatestProgressStage(record.id, 1)) }

    var restartCallback by remember(record.id) { mutableStateOf<(() -> Unit)?>(null) }
    var resumeCallback by remember(record.id) { mutableStateOf<((String) -> Unit)?>(null) }
    var newGameCallback by remember(record.id) { mutableStateOf<(() -> Unit)?>(null) }

    val initialSnapshot: SavedSnapshot? = remember(record.id) { storage.loadSnapshot(record.id) }
    var showResumePrompt by remember(record.id) {
        mutableStateOf(initialSnapshot != null && resumePolicy == ResumePolicy.ASK)
    }
    var pendingAutoResume by remember(record.id) {
        mutableStateOf(
            when {
                initialSnapshot == null -> null
                resumePolicy == ResumePolicy.AUTO_RESUME -> initialSnapshot.payload
                resumePolicy == ResumePolicy.ALWAYS_NEW -> {
                    storage.clearSnapshot(record.id)
                    null
                }
                else -> null
            }
        )
    }

    LaunchedEffect(pendingAutoResume, resumeCallback) {
        val payload = pendingAutoResume
        val cb = resumeCallback
        if (payload != null && cb != null && !showResumePrompt) {
            cb(payload)
            pendingAutoResume = null
        }
    }

    val pluginTheme = remember(palette) {
        PluginThemeColors(
            isDark = palette.isDark,
            backgroundTop = palette.backgroundTop.toArgb().toLong() and 0xFFFFFFFFL,
            backgroundMid = palette.backgroundMid.toArgb().toLong() and 0xFFFFFFFFL,
            backgroundBottom = palette.backgroundBottom.toArgb().toLong() and 0xFFFFFFFFL,
            surfaceGlass = palette.surfaceGlass.toArgb().toLong() and 0xFFFFFFFFL,
            surfaceBorder = palette.surfaceBorder.toArgb().toLong() and 0xFFFFFFFFL,
            textPrimary = palette.textPrimary.toArgb().toLong() and 0xFFFFFFFFL,
            textSecondary = palette.textSecondary.toArgb().toLong() and 0xFFFFFFFFL,
            accentPrimary = palette.accentPrimary.toArgb().toLong() and 0xFFFFFFFFL,
            accentSecondary = palette.accentSecondary.toArgb().toLong() and 0xFFFFFFFFL
        )
    }

    val pluginControlSize = when (controlSizeTier) {
        ControlSizeTier.SMALL -> PluginControlSize.SMALL
        ControlSizeTier.MEDIUM -> PluginControlSize.MEDIUM
        ControlSizeTier.LARGE -> PluginControlSize.LARGE
        ControlSizeTier.EXTRA_LARGE -> PluginControlSize.EXTRA_LARGE
    }

    val hostBridge = remember(record.id, pluginTheme, pluginControlSize, bestScore, wins, latestStage) {
        object : PluginHostBridge {
            override val themeColors: PluginThemeColors = pluginTheme
            override val controlSize: PluginControlSize = pluginControlSize
            override val bestScore: Int = bestScore
            override val wins: Int = wins
            override val latestStage: Int = latestStage

            override fun playSound(sound: PluginSound) {
                when (sound) {
                    PluginSound.SELECT -> audio.playSelect()
                    PluginSound.MERGE -> audio.playMerge(2)
                    PluginSound.COMPLETE -> audio.playBottleComplete()
                    PluginSound.WIN -> audio.playVictory()
                    PluginSound.LOSE -> audio.playGameOver()
                    PluginSound.UNDO -> audio.playUndo()
                    PluginSound.INVALID -> audio.playInvalid()
                }
            }

            override fun saveBestScore(score: Int): Boolean {
                val isNew = storage.saveBestScore(record.id, score)
                bestScore = storage.getBestScore(record.id)
                return isNew
            }

            override fun incrementWins(): Int {
                val next = storage.incrementWins(record.id)
                wins = next
                return next
            }

            override fun advanceStage(stage: Int): Int {
                val updated = storage.advanceLatestProgress(record.id, stage)
                latestStage = updated
                return updated
            }

            override fun saveSnapshot(summary: String, payload: String) {
                storage.saveSnapshot(record.id, summary.take(80), payload)
            }

            override fun loadSnapshot(): String? = storage.loadSnapshot(record.id)?.payload

            override fun clearSnapshot() {
                storage.clearSnapshot(record.id)
            }

            override fun exitToHub() {
                onBackToHub()
            }

            override fun registerRestartHandler(onRestart: () -> Unit) {
                restartCallback = onRestart
            }

            override fun registerResumeHandler(onResume: (String) -> Unit, onNewGame: () -> Unit) {
                resumeCallback = onResume
                newGameCallback = onNewGame
            }
        }
    }

    val subtitleText = buildString {
        append("⚡ 原生 v${record.version}")
        if (bestScore > 0) append(" · 最高 $bestScore 分")
        else if (wins > 0) append(" · 已通关 $wins 局")
    }

    MiniGameScaffold(
        game = descriptor,
        palette = palette,
        subtitle = subtitleText,
        isTutorialMode = false,
        tutorialBannerText = null,
        showRulesSheet = showRules,
        controlSizeTier = controlSizeTier,
        onOpenLevels = null,
        onBackToHub = onBackToHub,
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = {},
        onSkipTutorial = {},
        onRestart = {
            audio.playSelect()
            storage.clearSnapshot(record.id)
            val cb = restartCallback
            if (cb != null) cb() else reloadNonce++
        }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
        ) {
            when (loadResult) {
                is NativePluginLoadResult.Loaded -> {
                    loadResult.plugin.Content(host = hostBridge)
                }

                is NativePluginLoadResult.Failure -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(palette.surfaceGlass)
                                .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
                                .padding(22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(text = "⚠️", fontSize = 42.sp)
                            Text(
                                text = "原生插件加载失败",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.textPrimary
                            )
                            Text(
                                text = loadResult.reason,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = palette.textSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { reloadNonce++ },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
                            ) {
                                Text(
                                    text = "🔄 重试加载",
                                    fontWeight = FontWeight.Bold,
                                    color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showResumePrompt && initialSnapshot != null) {
        ResumeGameDialog(
            gameTitle = record.title,
            summary = initialSnapshot.summary,
            palette = palette,
            currentPolicy = resumePolicy,
            onPolicyChange = onChangeResumePolicy,
            onResume = {
                showResumePrompt = false
                val cb = resumeCallback
                if (cb != null) cb(initialSnapshot.payload) else pendingAutoResume = initialSnapshot.payload
            },
            onStartNew = {
                showResumePrompt = false
                pendingAutoResume = null
                storage.clearSnapshot(record.id)
                newGameCallback?.invoke()
            }
        )
    }
}
