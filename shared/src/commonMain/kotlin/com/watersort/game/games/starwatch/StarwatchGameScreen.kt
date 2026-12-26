package com.watersort.game.games.starwatch

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.platform.StarwatchPlatformWebView
import com.watersort.game.ui.theme.GameThemePalette

/**
 * Multiplatform Game #13: 🏰 星界守望 (100-Level Tower Defense + Monster Bestiary).
 * Uses Android WebView on Android and WKWebView on iOS, both 100% offline with native persistence.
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
    var showRules by remember { mutableStateOf(false) }
    var restartNonce by remember { mutableIntStateOf(0) }
    var totalStars by remember { mutableIntStateOf(storage.getInt("sw_total_stars", 0)) }
    var clearedLevels by remember { mutableIntStateOf(storage.getInt("sw_cleared_levels", 0)) }

    val subtitleText = when {
        clearedLevels > 0 -> "已通 $clearedLevels/100 关 · ★$totalStars"
        totalStars > 0 -> "已获 ★$totalStars · 100关塔防"
        else -> "100关独立地图 · 50种怪物图鉴 · 12首原声"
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
        onBackToHub = onBackToHub,
        onOpenRules = { showRules = true },
        onCloseRules = { showRules = false },
        onStartTutorial = {},
        onSkipTutorial = {},
        onRestart = {
            audio.playSelect()
            restartNonce++
        }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color(0xFF07171E))
        ) {
            StarwatchPlatformWebView(
                controlSizeId = controlSizeTier.id,
                restartNonce = restartNonce,
                loadNativeJson = { key -> storage.getString("sw_kv_$key", "") },
                saveNativeJson = { key, json -> storage.putString("sw_kv_$key", json) },
                onSyncHubProgress = { stars, cleared, endlessBest, tutorialDone ->
                    storage.putInt("sw_total_stars", stars)
                    storage.putInt("sw_cleared_levels", cleared)
                    if (endlessBest > 0) storage.saveBestScore(gameId, endlessBest)
                    if (cleared > 0) storage.advanceLatestProgress(gameId, (cleared + 1).coerceAtMost(100))
                    if (tutorialDone) storage.markTutorialDone(gameId)
                    totalStars = stars
                    clearedLevels = cleared
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
