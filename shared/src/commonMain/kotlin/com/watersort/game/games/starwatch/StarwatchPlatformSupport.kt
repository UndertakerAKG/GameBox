package com.watersort.game.games.starwatch

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import com.watersort.game.platform.BundledBgmPlayer
import com.watersort.game.platform.loadBundledImage

class StarwatchAssetCache {
    private val cache = HashMap<String, ImageBitmap?>()

    fun get(assetPath: String): ImageBitmap? {
        if (cache.containsKey(assetPath)) return cache[assetPath]
        val bmp = loadBundledImage(assetPath)
        cache[assetPath] = bmp
        return bmp
    }

    fun clear() {
        cache.clear()
    }
}

class StarwatchBgmPlayer {
    private val backend = BundledBgmPlayer()
    private var startedActive = false
    private var pausedByUser = false
    private var looping = false

    fun play(assetPath: String, volume: Float, loop: Boolean, restart: Boolean = false) {
        looping = loop
        pausedByUser = false
        startedActive = true
        backend.play(assetPath, volume, loop, restart)
    }

    fun setVolume(volume: Float) = backend.setVolume(volume)

    fun setLooping(loop: Boolean) {
        looping = loop
        backend.setLooping(loop)
    }

    fun pause() {
        pausedByUser = true
        backend.pause()
    }

    fun resume() {
        pausedByUser = false
        backend.resume()
    }

    fun consumeFinished(): Boolean {
        if (startedActive && !pausedByUser && !looping && !backend.isPlaying()) {
            startedActive = false
            return true
        }
        return false
    }

    fun stop() {
        startedActive = false
        pausedByUser = false
        backend.stop()
    }

    fun release() {
        startedActive = false
        pausedByUser = false
        backend.release()
    }
}

@Composable
fun rememberStarwatchAssetCache(): StarwatchAssetCache = remember { StarwatchAssetCache() }

@Composable
fun rememberStarwatchBgmPlayer(): StarwatchBgmPlayer = remember { StarwatchBgmPlayer() }
