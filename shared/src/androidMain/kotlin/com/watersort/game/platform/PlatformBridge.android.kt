package com.watersort.game.platform

import android.content.Context
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.Surface
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.io.File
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

actual class BundledBgmPlayer actual constructor() {
    private var player: MediaPlayer? = null
    private var currentPath: String? = null

    actual fun play(relativePath: String, volume: Float, loop: Boolean, restart: Boolean) {
        val ctx = runCatching { AndroidPlatformContext.requireContext() }.getOrNull() ?: return
        val vol = volume.coerceIn(0f, 1f)
        if (!restart && currentPath == relativePath && player != null) {
            runCatching {
                player?.isLooping = loop
                player?.setVolume(vol, vol)
                if (player?.isPlaying == false) player?.start()
            }
            return
        }
        stop()
        runCatching {
            val afd = ctx.assets.openFd(relativePath)
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = loop
                setVolume(vol, vol)
                prepare()
                start()
            }
            player = mp
            currentPath = relativePath
        }
    }

    actual fun setVolume(volume: Float) {
        val vol = volume.coerceIn(0f, 1f)
        runCatching { player?.setVolume(vol, vol) }
    }

    actual fun setLooping(loop: Boolean) {
        runCatching { player?.isLooping = loop }
    }

    actual fun pause() {
        runCatching { if (player?.isPlaying == true) player?.pause() }
    }

    actual fun resume() {
        runCatching { if (player?.isPlaying == false) player?.start() }
    }

    actual fun isPlaying(): Boolean = runCatching { player?.isPlaying == true }.getOrDefault(false)

    actual fun stop() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        currentPath = null
    }

    actual fun release() = stop()
}
