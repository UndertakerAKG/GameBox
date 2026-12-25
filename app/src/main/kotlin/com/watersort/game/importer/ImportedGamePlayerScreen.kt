package com.watersort.game.importer

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.data.ResumePolicy
import com.watersort.game.data.SavedSnapshot
import com.watersort.game.engine.AppThemeStyle
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.hub.ResumeGameDialog
import com.watersort.game.ui.theme.GameThemePalette
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.nio.charset.StandardCharsets

/**
 * Sandboxed 100% offline HTML5 mini-game host powered by Android WebView.
 *
 * - Serves files from `filesDir/imported_games/<id>/` over virtual origin `https://gamebox.local/`
 * - Blocks all external network traffic (zero ads, zero telemetry, works fully offline)
 * - Bridges native sound/haptics, theme, 4-tier control sizes, high scores, and resume snapshots
 *   via `window.GameBoxBridge`
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ImportedGamePlayerScreen(
    record: ImportedGameRecord,
    packageManager: GamePackageManager,
    palette: GameThemePalette,
    themeStyle: AppThemeStyle,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    resumePolicy: ResumePolicy,
    onChangeResumePolicy: (ResumePolicy) -> Unit,
    onBackToHub: () -> Unit
) {
    val context = LocalContext.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val descriptor = remember(record) { record.toDescriptor() }

    var showRules by remember { mutableStateOf(false) }
    var bestScore by remember(record.id) { mutableIntStateOf(storage.getBestScore(record.id)) }
    var wins by remember(record.id) { mutableIntStateOf(storage.getWins(record.id)) }
    var latestStage by remember(record.id) { mutableIntStateOf(storage.getLatestProgressStage(record.id, 1)) }

    var pageLoaded by remember(record.id) { mutableStateOf(false) }
    var webViewRef by remember(record.id) { mutableStateOf<WebView?>(null) }

    // Unfinished match resume policy integration
    val initialSnapshot: SavedSnapshot? = remember(record.id) { storage.loadSnapshot(record.id) }
    var showResumePrompt by remember(record.id) {
        mutableStateOf(initialSnapshot != null && resumePolicy == ResumePolicy.ASK)
    }
    var pendingResumePayload by remember(record.id) {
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

    fun dispatchResumeIfReady(wv: WebView?, payload: String?) {
        if (wv == null || payload == null) return
        val quoted = SimpleJsonCodec.quote(payload)
        wv.evaluateJavascript(
            "if (typeof window.onGameBoxResume === 'function') { window.onGameBoxResume($quoted); }",
            null
        )
    }

    val bridge = remember(record.id, themeStyle, controlSizeTier) {
        GameBoxJsBridge(
            record = record,
            themeStyle = themeStyle,
            controlSizeTier = controlSizeTier,
            storage = storage,
            audio = audio,
            onScoreUpdated = { score ->
                mainHandler.post { bestScore = maxOf(bestScore, score) }
            },
            onWinsUpdated = { newWins ->
                mainHandler.post { wins = newWins }
            },
            onStageUpdated = { newStage ->
                mainHandler.post { latestStage = newStage }
            },
            onExitRequested = {
                mainHandler.post { onBackToHub() }
            }
        )
    }

    val subtitleText = buildString {
        append("v${record.version}")
        if (bestScore > 0) append(" · 最高 $bestScore 分")
        else if (wins > 0) append(" · 已通关 $wins 局")
        else append(" · 离线导入游戏")
    }

    DisposableEffect(record.id) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching {
                    wv.removeJavascriptInterface("GameBoxBridge")
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.destroy()
                }
            }
            webViewRef = null
        }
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
            val wv = webViewRef
            if (wv != null) {
                wv.evaluateJavascript(
                    "(function(){ if (typeof window.onGameBoxRestart === 'function') { window.onGameBoxRestart(); return 'handled'; } return 'reload'; })()"
                ) { result ->
                    if (result == null || !result.contains("handled")) {
                        wv.reload()
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxSize()
                .clip(RoundedCornerShape(22.dp))
                .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(22.dp))
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                        overScrollMode = WebView.OVER_SCROLL_NEVER
                        isVerticalScrollBarEnabled = false
                        isHorizontalScrollBarEnabled = false

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            mediaPlaybackRequiresUserGesture = false
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(false)
                            builtInZoomControls = false
                            displayZoomControls = false
                        }

                        addJavascriptInterface(bridge, "GameBoxBridge")

                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val uri = request?.url ?: return true
                                // Block navigating outside our offline virtual origin
                                return uri.host != GamePackageManager.VIRTUAL_HOST
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val uri = request?.url ?: return offlineBlockedResponse()
                                val scheme = uri.scheme?.lowercase()
                                if (scheme == "data" || scheme == "blob") return null
                                if (uri.host != GamePackageManager.VIRTUAL_HOST) {
                                    return offlineBlockedResponse()
                                }
                                val relPath = uri.path?.trimStart('/')?.ifEmpty { record.entryFile }
                                    ?: record.entryFile
                                val assetFile = packageManager.resolveAssetFile(record.id, relPath)
                                    ?: return WebResourceResponse(
                                        "text/plain",
                                        "utf-8",
                                        404,
                                        "Not Found",
                                        emptyMap(),
                                        ByteArrayInputStream(ByteArray(0))
                                    )
                                val mime = GamePackageManager.guessMimeType(assetFile.name)
                                val encoding = if (mime.startsWith("text/") || mime == "application/javascript" || mime == "application/json" || mime == "image/svg+xml") {
                                    "utf-8"
                                } else null
                                return try {
                                    WebResourceResponse(
                                        mime,
                                        encoding,
                                        200,
                                        "OK",
                                        mapOf(
                                            "Access-Control-Allow-Origin" to GamePackageManager.VIRTUAL_ORIGIN.trimEnd('/'),
                                            "Cache-Control" to "no-store"
                                        ),
                                        FileInputStream(assetFile)
                                    )
                                } catch (_: Exception) {
                                    offlineBlockedResponse()
                                }
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                pageLoaded = true
                                val payload = pendingResumePayload
                                if (payload != null && !showResumePrompt) {
                                    dispatchResumeIfReady(view, payload)
                                    pendingResumePayload = null
                                }
                            }
                        }

                        val entryUrl = GamePackageManager.VIRTUAL_ORIGIN + record.entryFile.trimStart('/')
                        loadUrl(entryUrl)
                        webViewRef = this
                    }
                },
                update = { wv ->
                    // Push live theme / control size updates into running game if it subscribes
                    if (pageLoaded) {
                        val tier = SimpleJsonCodec.quote(controlSizeTier.id)
                        val theme = SimpleJsonCodec.quote(themeStyle.name.lowercase())
                        wv.evaluateJavascript(
                            "if (typeof window.onGameBoxConfigChanged === 'function') { window.onGameBoxConfigChanged({ controlSize: $tier, theme: $theme }); }",
                            null
                        )
                    }
                }
            )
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
                if (pageLoaded) {
                    dispatchResumeIfReady(webViewRef, initialSnapshot.payload)
                } else {
                    pendingResumePayload = initialSnapshot.payload
                }
            },
            onStartNew = {
                showResumePrompt = false
                pendingResumePayload = null
                storage.clearSnapshot(record.id)
                if (pageLoaded) {
                    webViewRef?.evaluateJavascript(
                        "if (typeof window.onGameBoxNewGame === 'function') { window.onGameBoxNewGame(); }",
                        null
                    )
                }
            }
        )
    }
}

private fun offlineBlockedResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "utf-8",
    403,
    "Offline Sandbox Blocked",
    emptyMap(),
    ByteArrayInputStream("Offline mode: external network requests are disabled.".toByteArray(StandardCharsets.UTF_8))
)

/**
 * JavaScript Bridge exposed as `window.GameBoxBridge` inside every imported game.
 */
private class GameBoxJsBridge(
    private val record: ImportedGameRecord,
    private val themeStyle: AppThemeStyle,
    private val controlSizeTier: ControlSizeTier,
    private val storage: CollectionStorage,
    private val audio: SoundEffectsManager,
    private val onScoreUpdated: (Int) -> Unit,
    private val onWinsUpdated: (Int) -> Unit,
    private val onStageUpdated: (Int) -> Unit,
    private val onExitRequested: () -> Unit
) {
    @JavascriptInterface
    fun getGameInfo(): String {
        val info = linkedMapOf<String, Any?>(
            "id" to record.id,
            "title" to record.title,
            "version" to record.version,
            "theme" to themeStyle.name.lowercase(),
            "controlSize" to controlSizeTier.id,
            "bestScore" to storage.getBestScore(record.id),
            "wins" to storage.getWins(record.id),
            "latestStage" to storage.getLatestProgressStage(record.id, 1),
            "soundEnabled" to audio.soundEnabled,
            "hapticsEnabled" to audio.hapticsEnabled
        )
        return SimpleJsonCodec.toJson(info)
    }

    @JavascriptInterface
    fun saveBestScore(score: Int): Boolean {
        val isNew = storage.saveBestScore(record.id, score)
        onScoreUpdated(storage.getBestScore(record.id))
        return isNew
    }

    @JavascriptInterface
    fun getBestScore(): Int = storage.getBestScore(record.id)

    @JavascriptInterface
    fun incrementWins(): Int {
        val next = storage.incrementWins(record.id)
        onWinsUpdated(next)
        return next
    }

    @JavascriptInterface
    fun getWins(): Int = storage.getWins(record.id)

    @JavascriptInterface
    fun advanceStage(stage: Int): Int {
        val updated = storage.advanceLatestProgress(record.id, stage)
        onStageUpdated(updated)
        return updated
    }

    @JavascriptInterface
    fun getLatestStage(): Int = storage.getLatestProgressStage(record.id, 1)

    @JavascriptInterface
    fun saveState(summary: String, payload: String) {
        if (payload.length <= 256 * 1024) {
            storage.saveSnapshot(record.id, summary.take(80), payload)
        }
    }

    @JavascriptInterface
    fun loadState(): String = storage.loadSnapshot(record.id)?.payload ?: ""

    @JavascriptInterface
    fun clearState() {
        storage.clearSnapshot(record.id)
    }

    @JavascriptInterface
    fun playSound(type: String) {
        when (type.lowercase()) {
            "select", "click", "tap" -> audio.playSelect()
            "merge", "pop", "hit", "score" -> audio.playMerge(2)
            "win", "victory" -> audio.playVictory()
            "lose", "gameover", "over" -> audio.playGameOver()
            "undo" -> audio.playUndo()
            "invalid", "error" -> audio.playInvalid()
            "complete", "clear" -> audio.playBottleComplete()
            else -> audio.playSelect()
        }
    }

    @JavascriptInterface
    fun exitGame() {
        onExitRequested()
    }
}
