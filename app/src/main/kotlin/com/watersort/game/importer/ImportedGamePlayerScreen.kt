package com.watersort.game.importer

import android.annotation.SuppressLint
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import java.io.File
import java.nio.charset.StandardCharsets

/**
 * Sandboxed 100% offline HTML5 mini-game host powered by Android WebView.
 *
 * Uses local `file://` URLs confined strictly to `filesDir/imported_games/<id>/` with
 * `blockNetworkLoads = true` so games run smoothly on EVERY Android version without needing
 * `android.permission.INTERNET`, while blocking all external network traffic and out-of-folder
 * file reads.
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
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val descriptor = remember(record) { record.toDescriptor() }
    val entryFile = remember(record.id, record.entryFile) {
        packageManager.resolveAssetFile(record.id, record.entryFile)
    }
    val allowedRootCanonical = remember(record.id) {
        runCatching { packageManager.gameDir(record.id).canonicalPath }.getOrDefault("")
    }

    var showRules by remember { mutableStateOf(false) }
    var bestScore by remember(record.id) { mutableIntStateOf(storage.getBestScore(record.id)) }
    var wins by remember(record.id) { mutableIntStateOf(storage.getWins(record.id)) }
    var latestStage by remember(record.id) { mutableIntStateOf(storage.getLatestProgressStage(record.id, 1)) }

    var pageLoaded by remember(record.id) { mutableStateOf(false) }
    var loadError by remember(record.id) {
        mutableStateOf(if (entryFile == null) "找不到游戏入口文件（${record.entryFile}），请重新导入该游戏包。" else null)
    }
    var usedDataFallback by remember(record.id) { mutableStateOf(false) }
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

    fun isAllowedFileUri(uri: Uri?): Boolean {
        if (uri == null || uri.scheme?.lowercase() != "file") return false
        val path = uri.path ?: return false
        if (allowedRootCanonical.isEmpty()) return false
        return runCatching {
            val targetCanonical = File(path).canonicalPath
            targetCanonical == allowedRootCanonical ||
                targetCanonical.startsWith(allowedRootCanonical + File.separator)
        }.getOrDefault(false)
    }

    fun loadGameInto(wv: WebView, forceDataBaseUrl: Boolean = false) {
        val file = entryFile ?: return
        loadError = null
        pageLoaded = false
        if (!forceDataBaseUrl) {
            wv.loadUrl(Uri.fromFile(file).toString())
        } else {
            val html = runCatching { file.readText(StandardCharsets.UTF_8) }.getOrNull()
            if (html == null) {
                loadError = "无法读取游戏入口文件：${file.name}"
                return
            }
            val baseDir = file.parentFile ?: packageManager.gameDir(record.id)
            val baseUrl = Uri.fromFile(baseDir).toString().trimEnd('/') + "/"
            wv.loadDataWithBaseURL(baseUrl, html, "text/html", "UTF-8", null)
        }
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
                    wv.onPause()
                    wv.removeJavascriptInterface("GameBoxBridge")
                    wv.stopLoading()
                    wv.loadUrl("about:blank")
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    val bgArgb = palette.backgroundBottom.toArgb()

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
                if (loadError != null) {
                    loadGameInto(wv, forceDataBaseUrl = usedDataFallback)
                } else {
                    wv.evaluateJavascript(
                        "(function(){ if (typeof window.onGameBoxRestart === 'function') { window.onGameBoxRestart(); return 'handled'; } return 'reload'; })()"
                    ) { result ->
                        if (result == null || !result.contains("handled")) {
                            loadGameInto(wv, forceDataBaseUrl = usedDataFallback)
                        }
                    }
                }
            }
        }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
                .background(palette.backgroundBottom)
        ) {
            if (entryFile != null) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            setBackgroundColor(bgArgb)
                            overScrollMode = WebView.OVER_SCROLL_NEVER
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                allowFileAccess = true
                                allowContentAccess = false
                                @Suppress("DEPRECATION")
                                allowFileAccessFromFileURLs = true
                                @Suppress("DEPRECATION")
                                allowUniversalAccessFromFileURLs = false
                                // 100% offline: blocks external http/https network traffic without needing INTERNET permission
                                blockNetworkLoads = true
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
                                    // Only permit navigations inside this game's own local directory
                                    return !isAllowedFileUri(uri)
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val uri = request?.url ?: return offlineBlockedResponse()
                                    val scheme = uri.scheme?.lowercase()
                                    if (scheme == "data" || scheme == "blob" || scheme == "about") {
                                        return null
                                    }
                                    if (scheme == "file") {
                                        // Allow Chromium native local file loader strictly within this game's folder
                                        return if (isAllowedFileUri(uri)) null else offlineBlockedResponse()
                                    }
                                    return offlineBlockedResponse()
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        val wv = view
                                        if (!usedDataFallback && wv != null) {
                                            usedDataFallback = true
                                            mainHandler.post { loadGameInto(wv, forceDataBaseUrl = true) }
                                        } else {
                                            val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                                                ?: "页面加载失败"
                                            mainHandler.post {
                                                loadError = "游戏加载失败：$desc"
                                                pageLoaded = true
                                            }
                                        }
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

                            onResume()
                            resumeTimers()
                            webViewRef = this
                            loadGameInto(this, forceDataBaseUrl = false)
                        }
                    },
                    update = { wv ->
                        if (pageLoaded && loadError == null) {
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

            // Loading indicator while initial page boots
            if (!pageLoaded && loadError == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.backgroundBottom.copy(alpha = 0.85f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(color = palette.accentPrimary)
                        Text(
                            text = "正在加载「${record.title}」…",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary
                        )
                    }
                }
            }

            // Friendly error overlay if anything went wrong
            val err = loadError
            if (err != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(palette.backgroundBottom.copy(alpha = 0.96f))
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.surfaceGlass)
                            .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(20.dp))
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = "⚠️", fontSize = 40.sp)
                        Text(
                            text = "游戏未能正常启动",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.textPrimary
                        )
                        Text(
                            text = err,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp,
                            color = palette.textSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                webViewRef?.let { wv ->
                                    loadGameInto(wv, forceDataBaseUrl = !usedDataFallback)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accentPrimary)
                        ) {
                            Text(
                                text = "🔄 重新加载",
                                fontWeight = FontWeight.Bold,
                                color = if (palette.isDark) Color(0xFF0A1228) else Color.White
                            )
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
