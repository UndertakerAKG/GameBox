package com.watersort.game.platform

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Surface
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import kotlin.math.sqrt

object AndroidPlatformContext {
    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun requireContext(): Context =
        appContext ?: error("AndroidPlatformContext.init(context) must be called in Application/MainActivity before using GameBox shared services.")
}

private class AndroidKeyValueStore(context: Context, name: String) : KeyValueStore {
    private val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)
    override fun putInt(key: String, value: Int) { prefs.edit().putInt(key, value).apply() }
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)
    override fun putBoolean(key: String, value: Boolean) { prefs.edit().putBoolean(key, value).apply() }
    override fun getString(key: String, defaultValue: String?): String? = prefs.getString(key, defaultValue)
    override fun putString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
    override fun remove(key: String) { prefs.edit().remove(key).apply() }
}

actual fun createKeyValueStore(name: String): KeyValueStore =
    AndroidKeyValueStore(AndroidPlatformContext.requireContext(), name)

actual object PlatformSoundBackend {
    private val executor = Executors.newCachedThreadPool()

    actual fun playPcm(pcm: ShortArray, sampleRate: Int) {
        executor.execute {
            var track: AudioTrack? = null
            try {
                val byteLen = pcm.size * 2
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(byteLen)

                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = (pcm.size * 1000L / sampleRate) + 45L
                Thread.sleep(sleepMs)
            } catch (_: Throwable) {
            } finally {
                runCatching { track?.stop(); track?.release() }
            }
        }
    }

    @Suppress("DEPRECATION")
    actual fun vibrate(durationMs: Long, amplitude: Int) {
        try {
            val ctx = AndroidPlatformContext.requireContext()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(durationMs, amplitude.coerceIn(1, 255)))
                } else {
                    vibrator.vibrate(durationMs)
                }
            }
        } catch (_: Throwable) {
        }
    }

    actual fun shutdown() {
        // Shared daemon pool stays reusable across screen transitions
    }
}

actual fun loadBundledImage(relativePath: String): ImageBitmap? {
    val ctx = runCatching { AndroidPlatformContext.requireContext() }.getOrNull() ?: return null
    return runCatching {
        ctx.assets.open(relativePath).use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()
}

actual class BundledAudioPlayer actual constructor(assetMap: Map<String, String>) {
    private val context = AndroidPlatformContext.requireContext()
    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    private val soundIds: Map<String, Int> = assetMap.mapValues { (key, path) ->
        runCatching {
            context.assets.openFd(path).use { afd -> soundPool.load(afd, 1) }
        }.getOrElse {
            runCatching {
                val ext = path.substringAfterLast('.', "bin")
                val outFile = File(context.cacheDir, "gb_snd_${key}.$ext")
                if (!outFile.exists() || outFile.length() == 0L) {
                    context.assets.open(path).use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                soundPool.load(outFile.absolutePath, 1)
            }.getOrDefault(0)
        }
    }

    actual fun play(key: String, enabled: Boolean) {
        if (!enabled) return
        val id = soundIds[key] ?: 0
        if (id != 0) soundPool.play(id, 0.98f, 0.98f, 1, 0, 1.0f)
    }

    actual fun release() {
        runCatching { soundPool.release() }
    }
}

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    BackHandler(enabled = enabled, onBack = onBack)
}

@Composable
actual fun rememberPlatformWindowMetrics(): PlatformWindowMetrics {
    val config = LocalConfiguration.current
    return PlatformWindowMetrics(
        widthDp = config.screenWidthDp,
        heightDp = config.screenHeightDp,
        isTablet = config.smallestScreenWidthDp >= 600
    )
}

@Suppress("DEPRECATION")
@Composable
actual fun ObserveTiltAndShake(
    enabled: Boolean,
    onGravityChanged: (gx: Float, gy: Float) -> Unit,
    onShakeDetected: () -> Unit
) {
    val context = LocalContext.current
    val curGravity by rememberUpdatedState(onGravityChanged)
    val curShake by rememberUpdatedState(onShakeDetected)

    DisposableEffect(context, enabled) {
        if (!enabled) {
            curGravity(0f, 1f)
            return@DisposableEffect onDispose {}
        }
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sm == null || accel == null) {
            return@DisposableEffect onDispose {}
        }

        var smoothGx = 0f
        var smoothGy = 1f
        var lastShakeMs = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val rawX = event.values[0]
                val rawY = event.values[1]
                val rawZ = event.values[2]

                val rotation = try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        context.display?.rotation ?: Surface.ROTATION_0
                    } else {
                        (context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay?.rotation ?: Surface.ROTATION_0
                    }
                } catch (_: Throwable) {
                    Surface.ROTATION_0
                }

                val (screenX, screenY) = when (rotation) {
                    Surface.ROTATION_90 -> rawY to rawX
                    Surface.ROTATION_180 -> rawX to -rawY
                    Surface.ROTATION_270 -> -rawY to -rawX
                    else -> -rawX to rawY
                }

                val gx = (screenX / 9.81f).coerceIn(-0.92f, 0.92f)
                val gy = (screenY / 9.81f).coerceIn(0.28f, 1.25f)
                smoothGx = smoothGx * 0.72f + gx * 0.28f
                smoothGy = smoothGy * 0.72f + gy * 0.28f
                curGravity(smoothGx, smoothGy)

                val mag = sqrt(rawX * rawX + rawY * rawY + rawZ * rawZ)
                val gForce = mag / 9.81f
                val now = SystemClock.elapsedRealtime()
                if (gForce > 2.25f && now - lastShakeMs > 1200L) {
                    lastShakeMs = now
                    curShake()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        onDispose {
            sm.unregisterListener(listener)
        }
    }
}

actual fun monotonicTimeMillis(): Long = SystemClock.elapsedRealtime()

actual fun currentSystemNanoSeed(): Long = System.nanoTime()

private const val STARWATCH_ASSET_PREFIX = "file:///android_asset/games/starwatch/"

private fun blockedOfflineResponse(): WebResourceResponse = WebResourceResponse(
    "text/plain",
    "utf-8",
    403,
    "Offline Sandbox Blocked",
    emptyMap(),
    ByteArrayInputStream("Offline mode".toByteArray(StandardCharsets.UTF_8))
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
actual fun StarwatchPlatformWebView(
    controlSizeId: String,
    restartNonce: Int,
    loadNativeJson: (key: String) -> String,
    saveNativeJson: (key: String, json: String) -> Unit,
    onSyncHubProgress: (totalStars: Int, clearedLevels: Int, endlessBest: Int, tutorialDone: Boolean) -> Unit,
    modifier: Modifier
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var pageLoaded by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val curSizeId by rememberUpdatedState(controlSizeId)

    LaunchedEffect(restartNonce) {
        if (restartNonce > 0) {
            webViewRef?.evaluateJavascript(
                "if (typeof window.onGameBoxRestart === 'function') { window.onGameBoxRestart(); }",
                null
            )
        }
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

    Box(modifier = modifier.background(Color(0xFF07171E))) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(android.graphics.Color.parseColor("#07171E"))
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
                        mediaPlaybackRequiresUserGesture = false
                        blockNetworkLoads = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        setSupportZoom(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                    }
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean = true
                    }
                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val url = request?.url?.toString().orEmpty()
                            return !url.startsWith(STARWATCH_ASSET_PREFIX)
                        }

                        override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                            val uri = request?.url ?: return blockedOfflineResponse()
                            val scheme = uri.scheme?.lowercase()
                            if (scheme == "data" || scheme == "blob" || scheme == "about") return null
                            if (uri.toString().startsWith(STARWATCH_ASSET_PREFIX)) return null
                            return blockedOfflineResponse()
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            pageLoaded = true
                        }
                    }
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun loadNativeJson(key: String): String = loadNativeJson.invoke(key)

                            @JavascriptInterface
                            fun saveNativeJson(key: String, json: String) {
                                if (json.length <= 256 * 1024) saveNativeJson.invoke(key, json)
                            }

                            @JavascriptInterface
                            fun syncHubProgress(totalStars: Int, clearedLevels: Int, endlessBest: Int, tutorialDone: Boolean) {
                                mainHandler.post {
                                    onSyncHubProgress(totalStars, clearedLevels, endlessBest, tutorialDone)
                                }
                            }

                            @JavascriptInterface
                            fun getControlSize(): String = curSizeId
                        },
                        "GameBoxBridge"
                    )
                    onResume()
                    resumeTimers()
                    webViewRef = this
                    loadUrl("${STARWATCH_ASSET_PREFIX}index.html")
                }
            },
            update = { wv ->
                if (pageLoaded) {
                    wv.evaluateJavascript(
                        "if (typeof window.onGameBoxConfigChanged === 'function') { window.onGameBoxConfigChanged({ controlSize: '$controlSizeId' }); }",
                        null
                    )
                }
            }
        )
        if (!pageLoaded) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xFF07171E)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Color(0xFFEFCE83))
            }
        }
    }
}
