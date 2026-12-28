package com.watersort.game.games.starwatch

import android.content.Context
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext

class StarwatchAssetCache(private val context: Context) {
    private val cache = HashMap<String, ImageBitmap?>()

    fun get(assetPath: String): ImageBitmap? {
        if (cache.containsKey(assetPath)) return cache[assetPath]
        val bmp = runCatching {
            context.assets.open(assetPath).use { stream ->
                BitmapFactory.decodeStream(stream)?.asImageBitmap()
            }
        }.getOrNull()
        cache[assetPath] = bmp
        return bmp
    }

    fun clear() {
        cache.clear()
    }
}

class StarwatchBgmPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var currentPath: String? = null
    private var finished: Boolean = false

    fun play(assetPath: String, volume: Float, loop: Boolean, restart: Boolean = false) {
        val vol = volume.coerceIn(0f, 1f)
        if (!restart && currentPath == assetPath && player != null) {
            runCatching {
                player?.isLooping = loop
                player?.setVolume(vol, vol)
                if (player?.isPlaying == false && !finished) {
                    player?.start()
                }
            }
            return
        }
        stop()
        runCatching {
            val afd = context.assets.openFd(assetPath)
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
                setOnCompletionListener {
                    if (!it.isLooping) finished = true
                }
                prepare()
                start()
            }
            player = mp
            currentPath = assetPath
            finished = false
        }
    }

    fun setVolume(volume: Float) {
        val vol = volume.coerceIn(0f, 1f)
        runCatching { player?.setVolume(vol, vol) }
    }

    fun setLooping(loop: Boolean) {
        runCatching { player?.isLooping = loop }
    }

    fun pause() {
        runCatching { if (player?.isPlaying == true) player?.pause() }
    }

    fun resume() {
        runCatching { if (player?.isPlaying == false && !finished) player?.start() }
    }

    fun consumeFinished(): Boolean {
        if (finished) {
            finished = false
            return true
        }
        return false
    }

    fun stop() {
        runCatching {
            player?.stop()
            player?.release()
        }
        player = null
        currentPath = null
        finished = false
    }

    fun release() = stop()
}

@Composable
fun rememberStarwatchAssetCache(): StarwatchAssetCache {
    val ctx = LocalContext.current.applicationContext
    return remember(ctx) { StarwatchAssetCache(ctx) }
}

@Composable
fun rememberStarwatchBgmPlayer(): StarwatchBgmPlayer {
    val ctx = LocalContext.current.applicationContext
    return remember(ctx) { StarwatchBgmPlayer(ctx) }
}
