package com.watersort.game.platform

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap

/**
 * Multiplatform key-value persistence abstraction:
 * - Android: SharedPreferences (preserves 100% of existing user data!)
 * - iOS: NSUserDefaults
 */
interface KeyValueStore {
    fun getInt(key: String, defaultValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, defaultValue: String?): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
}

expect fun createKeyValueStore(name: String): KeyValueStore

expect object PlatformSoundBackend {
    fun playPcm(pcm: ShortArray, sampleRate: Int)
    fun vibrate(durationMs: Long, amplitude: Int)
    fun shutdown()
}

expect fun loadBundledImage(relativePath: String): ImageBitmap?

expect class BundledAudioPlayer(assetMap: Map<String, String>) {
    fun play(key: String, enabled: Boolean)
    fun release()
}

expect @Composable fun PlatformBackHandler(enabled: Boolean = true, onBack: () -> Unit)

data class PlatformWindowMetrics(
    val widthDp: Int,
    val heightDp: Int,
    val isTablet: Boolean
)

expect @Composable fun rememberPlatformWindowMetrics(): PlatformWindowMetrics

expect @Composable fun ObserveTiltAndShake(
    enabled: Boolean,
    onGravityChanged: (gx: Float, gy: Float) -> Unit,
    onShakeDetected: () -> Unit
)

expect fun monotonicTimeMillis(): Long

expect fun currentSystemNanoSeed(): Long

expect @Composable fun StarwatchPlatformWebView(
    controlSizeId: String,
    restartNonce: Int,
    loadNativeJson: (key: String) -> String,
    saveNativeJson: (key: String, json: String) -> Unit,
    onSyncHubProgress: (totalStars: Int, clearedLevels: Int, endlessBest: Int, tutorialDone: Boolean) -> Unit,
    modifier: Modifier
)
