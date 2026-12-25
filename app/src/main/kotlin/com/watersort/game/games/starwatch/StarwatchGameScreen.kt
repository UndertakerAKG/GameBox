package com.watersort.game.games.starwatch

import android.annotation.SuppressLint
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.watersort.game.audio.SoundEffectsManager
import com.watersort.game.data.CollectionStorage
import com.watersort.game.data.ControlSizeTier
import com.watersort.game.hub.MiniGameCatalog
import com.watersort.game.hub.MiniGameScaffold
import com.watersort.game.ui.theme.GameThemePalette
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

/**
 * Built-in Game #13: 🏰 星界守望 (Astral Bastion — 100-Level Tower Defense + Monster Bestiary).
 *
 * Runs 100% offline from `file:///android_asset/games/starwatch/index.html` inside a sandboxed
 * WebView with `blockNetworkLoads = true` and bidirectional native persistence via [StarwatchBridge],
 * so all 100 campaign levels, 300 stars, Monster Bestiary entries, and Endless records survive
 * every future APK OTA update.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StarwatchGameScreen(
    palette: GameThemePalette,
    storage: CollectionStorage,
    audio: SoundEffectsManager,
    controlSizeTier: ControlSizeTier,
    onBackToHub: () -> Unit
) {
    val gameId = MiniGameCatalog.ID_STARWATCH
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    var showRules by remember { mutableStateOf(false) }
    var pageLoaded by remember { mutableStateOf(false) }
    var totalStars by remember { mutableIntStateOf(storage.getInt("sw_total_stars", 0)) }
    var clearedLevels by remember { mutableIntStateOf(storage.getInt("sw_cleared_levels", 0)) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val bridge = remember(controlSizeTier) {
        StarwatchBridge(
            gameId = gameId,
            storage = storage,
            controlSizeTier = controlSizeTier,
            onProgressSynced = { stars, cleared ->
                mainHandler.post {
                    totalStars = stars
                    clearedLevels = cleared
                }
            }
        )
    }

    val subtitleText = when {
        clearedLevels > 0 -> "已通 $clearedLevels/100 关 · ★$totalStars"
        totalStars > 0 -> "已获 ★$totalStars · 100关塔防"
        else -> "100关魔法塔防 · 怪物图鉴 · 4首原声"
    }

    DisposableEffect(Unit) {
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

    val bgColor = Color(0xFF07171E)
    val bgArgb = bgColor.toArgb()

    MiniGameScaffold(
        game = MiniGameCatalog.starwatchGame,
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
            webViewRef?.evaluateJavascript(
                "if (typeof window.onGameBoxRestart === 'function') { window.onGameBoxRestart(); }",
                null
            )
        }
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .border(1.2.dp, palette.surfaceBorder, RoundedCornerShape(14.dp))
                .background(bgColor)
        ) {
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

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            allowFileAccess = true
                            allowContentAccess = false
                            @Suppress("DEPRECATION")
                            allowFileAccessFromFileURLs = true
                            @Suppress("DEPRECATION")
                            allowUniversalAccessFromFileURLs = false
                            blockNetworkLoads = true
                            cacheMode = WebSettings.LOAD_DEFAULT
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
                                val url = request?.url?.toString().orEmpty()
                                return !url.startsWith(ASSET_ROOT_PREFIX)
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val uri = request?.url ?: return blockedResponse()
                                val scheme = uri.scheme?.lowercase()
                                if (scheme == "data" || scheme == "blob" || scheme == "about") return null
                                if (uri.toString().startsWith(ASSET_ROOT_PREFIX)) return null
                                return blockedResponse()
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                pageLoaded = true
                            }
                        }

                        onResume()
                        resumeTimers()
                        webViewRef = this
                        loadUrl("${ASSET_ROOT_PREFIX}index.html")
                    }
                },
                update = { wv ->
                    if (pageLoaded) {
                        wv.evaluateJavascript(
                            "if (typeof window.onGameBoxConfigChanged === 'function') { window.onGameBoxConfigChanged({ controlSize: '${controlSizeTier.id}' }); }",
                            null
                        )
                    }
                }
            )

            if (!pageLoaded) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(bgColor),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color(0xFFEFCE83))
                }
            }
        }
    }
}

private const val ASSET_ROOT_PREFIX = "file:///android_asset/games/starwatch/"

private fun blockedResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "utf-8",
    403,
    "Offline Sandbox Blocked",
    emptyMap(),
    ByteArrayInputStream("Offline mode".toByteArray(StandardCharsets.UTF_8))
)

private class StarwatchBridge(
    private val gameId: String,
    private val storage: CollectionStorage,
    private val controlSizeTier: ControlSizeTier,
    private val onProgressSynced: (totalStars: Int, clearedLevels: Int) -> Unit
) {
    @JavascriptInterface
    fun loadNativeJson(key: String): String = storage.getString("sw_kv_$key", "")

    @JavascriptInterface
    fun saveNativeJson(key: String, json: String) {
        if (json.length <= 256 * 1024) {
            storage.putString("sw_kv_$key", json)
        }
    }

    @JavascriptInterface
    fun syncHubProgress(totalStars: Int, clearedLevels: Int, endlessBest: Int, tutorialDone: Boolean) {
        storage.putInt("sw_total_stars", totalStars)
        storage.putInt("sw_cleared_levels", clearedLevels)
        if (endlessBest > 0) storage.saveBestScore(gameId, endlessBest)
        if (clearedLevels > 0) storage.advanceLatestProgress(gameId, (clearedLevels + 1).coerceAtMost(100))
        if (tutorialDone) storage.markTutorialDone(gameId)
        onProgressSynced(totalStars, clearedLevels)
    }

    @JavascriptInterface
    fun getControlSize(): String = controlSizeTier.id
}
