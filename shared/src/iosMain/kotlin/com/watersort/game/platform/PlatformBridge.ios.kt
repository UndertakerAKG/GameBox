@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.watersort.game.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.viewinterop.UIKitView
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.AVAudioSessionCategoryAmbient
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSBundle
import platform.Foundation.NSData
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSURL
import platform.Foundation.NSUserDefaults
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.math.sqrt

private class IosKeyValueStore(private val prefix: String) : KeyValueStore {
    private val defaults = NSUserDefaults.standardUserDefaults
    private fun k(key: String) = "${prefix}__$key"

    override fun getInt(key: String, defaultValue: Int): Int {
        val obj = defaults.objectForKey(k(key)) ?: return defaultValue
        return defaults.integerForKey(k(key)).toInt()
    }

    override fun putInt(key: String, value: Int) {
        defaults.setInteger(value.toLong(), forKey = k(key))
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean {
        val obj = defaults.objectForKey(k(key)) ?: return defaultValue
        return defaults.boolForKey(k(key))
    }

    override fun putBoolean(key: String, value: Boolean) {
        defaults.setBool(value, forKey = k(key))
    }

    override fun getString(key: String, defaultValue: String?): String? {
        return defaults.stringForKey(k(key)) ?: defaultValue
    }

    override fun putString(key: String, value: String) {
        defaults.setObject(value, forKey = k(key))
    }

    override fun remove(key: String) {
        defaults.removeObjectForKey(k(key))
    }
}

actual fun createKeyValueStore(name: String): KeyValueStore = IosKeyValueStore(name)

private fun buildWavBytes(pcm: ShortArray, sampleRate: Int): ByteArray {
    val dataSize = pcm.size * 2
    val totalSize = 44 + dataSize
    val out = ByteArray(totalSize)
    fun putStr(off: Int, s: String) { for (i in s.indices) out[off + i] = s[i].code.toByte() }
    fun putIntLE(off: Int, v: Int) {
        out[off] = (v and 0xFF).toByte()
        out[off + 1] = ((v shr 8) and 0xFF).toByte()
        out[off + 2] = ((v shr 16) and 0xFF).toByte()
        out[off + 3] = ((v shr 24) and 0xFF).toByte()
    }
    fun putShortLE(off: Int, v: Int) {
        out[off] = (v and 0xFF).toByte()
        out[off + 1] = ((v shr 8) and 0xFF).toByte()
    }
    putStr(0, "RIFF")
    putIntLE(4, 36 + dataSize)
    putStr(8, "WAVE")
    putStr(12, "fmt ")
    putIntLE(16, 16)
    putShortLE(20, 1) // PCM
    putShortLE(22, 1) // Mono
    putIntLE(24, sampleRate)
    putIntLE(28, sampleRate * 2)
    putShortLE(32, 2)
    putShortLE(34, 16)
    putStr(36, "data")
    putIntLE(40, dataSize)
    var p = 44
    for (s in pcm) {
        val v = s.toInt()
        out[p++] = (v and 0xFF).toByte()
        out[p++] = ((v shr 8) and 0xFF).toByte()
    }
    return out
}

private fun byteArrayToNSData(bytes: ByteArray): NSData {
    return bytes.usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
    }
}

private fun nsDataToByteArray(data: NSData): ByteArray {
    val len = data.length.toInt()
    if (len <= 0) return ByteArray(0)
    val bytes = ByteArray(len)
    bytes.usePinned { pinned ->
        memcpy(pinned.addressOf(0), data.bytes, data.length)
    }
    return bytes
}

private fun resolveIosBundleFilePath(relativePath: String): String? {
    val bundleRoot = NSBundle.mainBundle.resourcePath ?: return null
    val clean = relativePath.trimStart('/')
    val direct = "$bundleRoot/$clean"
    if (NSData.dataWithContentsOfFile(direct) != null) return direct
    val underAssets = "$bundleRoot/assets/$clean"
    if (NSData.dataWithContentsOfFile(underAssets) != null) return underAssets
    return null
}

actual object PlatformSoundBackend {
    private val activePlayers = mutableListOf<AVAudioPlayer>()
    private var audioSessionConfigured = false

    private fun ensureAudioSession() {
        if (!audioSessionConfigured) {
            audioSessionConfigured = true
            runCatching {
                AVAudioSession.sharedInstance().setCategory(AVAudioSessionCategoryAmbient, null)
            }
        }
    }

    actual fun playPcm(pcm: ShortArray, sampleRate: Int) {
        ensureAudioSession()
        runCatching {
            val wavData = byteArrayToNSData(buildWavBytes(pcm, sampleRate))
            val player = AVAudioPlayer(data = wavData, error = null)
            player.prepareToPlay()
            player.play()
            if (activePlayers.size >= 6) activePlayers.removeAt(0)
            activePlayers.add(player)
        }
    }

    actual fun vibrate(durationMs: Long, amplitude: Int) {
        runCatching {
            val style = when {
                amplitude >= 150 -> UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy
                amplitude >= 90 -> UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium
                else -> UIImpactFeedbackStyle.UIImpactFeedbackStyleLight
            }
            val gen = UIImpactFeedbackGenerator(style)
            gen.prepare()
            gen.impactOccurred()
        }
    }

    actual fun shutdown() {
        activePlayers.forEach { runCatching { it.stop() } }
        activePlayers.clear()
    }
}

actual fun loadBundledImage(relativePath: String): ImageBitmap? {
    val fullPath = resolveIosBundleFilePath(relativePath) ?: return null
    val data = NSData.dataWithContentsOfFile(fullPath) ?: return null
    val bytes = nsDataToByteArray(data)
    if (bytes.isEmpty()) return null
    return runCatching {
        Image.makeFromEncoded(bytes).toComposeImageBitmap()
    }.getOrNull()
}

actual class BundledAudioPlayer actual constructor(assetMap: Map<String, String>) {
    private val players: Map<String, AVAudioPlayer> = assetMap.mapNotNull { (key, path) ->
        val fullPath = resolveIosBundleFilePath(path) ?: return@mapNotNull null
        val url = NSURL.fileURLWithPath(fullPath)
        val player = runCatching { AVAudioPlayer(contentsOfURL = url, error = null) }.getOrNull()
            ?: return@mapNotNull null
        player.prepareToPlay()
        key to player
    }.toMap()

    actual fun play(key: String, enabled: Boolean) {
        if (!enabled) return
        val p = players[key] ?: return
        runCatching {
            p.stop()
            p.currentTime = 0.0
            p.play()
        }
    }

    actual fun release() {
        players.values.forEach { runCatching { it.stop() } }
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // iOS navigation uses the in-app top-bar back button
}

@Composable
actual fun rememberPlatformWindowMetrics(): PlatformWindowMetrics {
    val windowSize = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current.density.coerceAtLeast(1f)
    val wDp = (windowSize.width / density).toInt().coerceAtLeast(320)
    val hDp = (windowSize.height / density).toInt().coerceAtLeast(320)
    val shortSide = minOf(wDp, hDp)
    return PlatformWindowMetrics(
        widthDp = wDp,
        heightDp = hDp,
        isTablet = shortSide >= 600
    )
}

@Composable
actual fun ObserveTiltAndShake(
    enabled: Boolean,
    onGravityChanged: (gx: Float, gy: Float) -> Unit,
    onShakeDetected: () -> Unit
) {
    val curGravity by rememberUpdatedState(onGravityChanged)
    val curShake by rememberUpdatedState(onShakeDetected)

    DisposableEffect(enabled) {
        if (!enabled) {
            curGravity(0f, 1f)
            return@DisposableEffect onDispose {}
        }
        val manager = CMMotionManager()
        if (!manager.accelerometerAvailable) {
            return@DisposableEffect onDispose {}
        }
        manager.accelerometerUpdateInterval = 1.0 / 45.0
        var smoothGx = 0f
        var smoothGy = 1f
        var lastShakeMs = 0L

        manager.startAccelerometerUpdatesToQueue(NSOperationQueue.mainQueue) { data, _ ->
            val acc = data ?: return@startAccelerometerUpdatesToQueue
            var ax = 0.0
            var ay = 0.0
            var az = 0.0
            acc.acceleration.useContents {
                ax = x
                ay = y
                az = z
            }
            // CoreMotion reports acceleration in g units (portrait down = ay ~ -1.0)
            val gx = ax.toFloat().coerceIn(-0.92f, 0.92f)
            val gy = (-ay.toFloat()).coerceIn(0.28f, 1.25f)
            smoothGx = smoothGx * 0.72f + gx * 0.28f
            smoothGy = smoothGy * 0.72f + gy * 0.28f
            curGravity(smoothGx, smoothGy)

            val gForce = sqrt(ax * ax + ay * ay + az * az).toFloat()
            val now = monotonicTimeMillis()
            if (gForce > 2.25f && now - lastShakeMs > 1200L) {
                lastShakeMs = now
                curShake()
            }
        }
        onDispose {
            manager.stopAccelerometerUpdates()
        }
    }
}

actual fun monotonicTimeMillis(): Long =
    (NSProcessInfo.processInfo.systemUptime * 1000.0).toLong()

actual fun currentSystemNanoSeed(): Long =
    (NSProcessInfo.processInfo.systemUptime * 1_000_000_000.0).toLong()

private class StarwatchIosMessageHandler(
    private val saveNativeJson: (String, String) -> Unit,
    private val onSyncHubProgress: (Int, Int, Int, Boolean) -> Unit
) : NSObject(), WKScriptMessageHandlerProtocol {
    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage
    ) {
        val body = didReceiveScriptMessage.body as? Map<*, *> ?: return
        when (body["type"] as? String) {
            "saveNativeJson" -> {
                val key = body["key"] as? String ?: return
                val json = body["json"] as? String ?: return
                if (json.length <= 256 * 1024) saveNativeJson(key, json)
            }
            "syncHubProgress" -> {
                val totalStars = (body["totalStars"] as? Number)?.toInt() ?: 0
                val clearedLevels = (body["clearedLevels"] as? Number)?.toInt() ?: 0
                val endlessBest = (body["endlessBest"] as? Number)?.toInt() ?: 0
                val tutorialDone = (body["tutorialDone"] as? Boolean) ?: false
                onSyncHubProgress(totalStars, clearedLevels, endlessBest, tutorialDone)
            }
        }
    }
}

private fun escapeJsString(raw: String): String = raw
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", "\\n")
    .replace("\r", "")

@Composable
actual fun StarwatchPlatformWebView(
    controlSizeId: String,
    restartNonce: Int,
    loadNativeJson: (key: String) -> String,
    saveNativeJson: (key: String, json: String) -> Unit,
    onSyncHubProgress: (totalStars: Int, clearedLevels: Int, endlessBest: Int, tutorialDone: Boolean) -> Unit,
    modifier: Modifier
) {
    var webViewRef by remember { mutableStateOf<WKWebView?>(null) }

    LaunchedEffect(restartNonce) {
        if (restartNonce > 0) {
            webViewRef?.evaluateJavaScript(
                "if (typeof window.onGameBoxRestart === 'function') { window.onGameBoxRestart(); }",
                completionHandler = null
            )
        }
    }

    LaunchedEffect(controlSizeId) {
        webViewRef?.evaluateJavaScript(
            "if (typeof window.onGameBoxConfigChanged === 'function') { window.onGameBoxConfigChanged({ controlSize: '$controlSizeId' }); }",
            completionHandler = null
        )
    }

    val preloadedKeys = listOf(
        "starwatch_save_v1",
        "starwatch_save_v2",
        "starwatch_progress",
        "starwatch_state",
        "save",
        "state"
    )
    val initialStoreEntries = preloadedKeys.mapNotNull { key ->
        val v = loadNativeJson(key)
        if (v.isNotEmpty()) "\"${escapeJsString(key)}\":\"${escapeJsString(v)}\"" else null
    }.joinToString(",")

    UIKitView(
        modifier = modifier,
        factory = {
            val contentController = WKUserContentController()
            val handler = StarwatchIosMessageHandler(saveNativeJson, onSyncHubProgress)
            contentController.addScriptMessageHandler(handler, name = "gameboxBridge")

            val bridgeJs = """
                (function() {
                  var _cache = { $initialStoreEntries };
                  var _size = "$controlSizeId";
                  window.GameBoxBridge = {
                    loadNativeJson: function(key) {
                      return _cache[String(key)] || "";
                    },
                    saveNativeJson: function(key, json) {
                      var k = String(key);
                      var v = String(json || "");
                      _cache[k] = v;
                      try { window.webkit.messageHandlers.gameboxBridge.postMessage({ type: "saveNativeJson", key: k, json: v }); } catch(e) {}
                    },
                    syncHubProgress: function(totalStars, clearedLevels, endlessBest, tutorialDone) {
                      try {
                        window.webkit.messageHandlers.gameboxBridge.postMessage({
                          type: "syncHubProgress",
                          totalStars: Number(totalStars) || 0,
                          clearedLevels: Number(clearedLevels) || 0,
                          endlessBest: Number(endlessBest) || 0,
                          tutorialDone: Boolean(tutorialDone)
                        });
                      } catch(e) {}
                    },
                    getControlSize: function() { return _size; }
                  };
                })();
            """.trimIndent()
            contentController.addUserScript(
                WKUserScript(
                    source = bridgeJs,
                    injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
                    forMainFrameOnly = true
                )
            )

            val cfg = WKWebViewConfiguration().apply {
                userContentController = contentController
                allowsInlineMediaPlayback = true
                mediaTypesRequiringUserActionForPlayback = 0uL
            }
            val webView = WKWebView(frame = platform.CoreGraphics.CGRectMake(0.0, 0.0, 0.0, 0.0), configuration = cfg)
            webView.opaque = false

            val indexPath = resolveIosBundleFilePath("games/starwatch/index.html")
            if (indexPath != null) {
                val fileUrl = NSURL.fileURLWithPath(indexPath)
                val dirUrl = fileUrl.URLByDeletingLastPathComponent ?: fileUrl
                webView.loadFileURL(fileUrl, allowingReadAccessToURL = dirUrl)
            }
            webViewRef = webView
            webView
        }
    )
}
