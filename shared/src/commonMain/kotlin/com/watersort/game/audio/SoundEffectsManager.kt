package com.watersort.game.audio

import com.watersort.game.platform.PlatformSoundBackend
import com.watersort.game.platform.currentSystemNanoSeed
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Multiplatform procedural PCM synthesizer (runs identically on Android AudioTrack & iOS AVAudioPlayer).
 */
class SoundEffectsManager {
    private val sampleRate = 22050

    var soundEnabled: Boolean = true
    var hapticsEnabled: Boolean = true

    fun playSelect() {
        vibrate(14L, 65)
        if (!soundEnabled) return
        val durationMs = 75
        val numSamples = sampleRate * durationMs / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 58.0)
            val sig = 0.65 * sin(2.0 * PI * 1480.0 * t) + 0.35 * sin(2.0 * PI * 2960.0 * t)
            pcm[i] = (sig * env * 12000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    fun playPour(durationMs: Int = 380) {
        vibrate(18L, 45)
        if (!soundEnabled) return
        val safeDuration = durationMs.coerceIn(180, 700)
        val numSamples = sampleRate * safeDuration / 1000
        val pcm = ShortArray(numSamples)
        val rng = Random(currentSystemNanoSeed())
        var lp = 0.0
        var lp2 = 0.0
        var bubblePhase = 0.0
        for (i in 0 until numSamples) {
            val progress = i.toDouble() / numSamples
            val t = i.toDouble() / sampleRate
            val attack = (progress / 0.12).coerceAtMost(1.0)
            val release = ((1.0 - progress) / 0.18).coerceAtMost(1.0)
            val env = attack * release
            val baseFreq = 360.0 + progress * 340.0 + sin(2.0 * PI * 14.0 * t) * 55.0
            bubblePhase += 2.0 * PI * baseFreq / sampleRate
            val bubble = sin(bubblePhase) * 0.42 + sin(bubblePhase * 1.5) * 0.18
            val white = rng.nextDouble() * 2.0 - 1.0
            lp += 0.14 * (white - lp)
            lp2 += 0.22 * (lp - lp2)
            val streamNoise = (lp - lp2) * 1.9
            val mixed = (bubble * 0.55 + streamNoise * 0.45) * env
            pcm[i] = (mixed * 14000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    fun playInvalid() {
        vibrate(32L, 110)
        if (!soundEnabled) return
        val durationMs = 110
        val numSamples = sampleRate * durationMs / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 28.0)
            val freq = 190.0 - t * 240.0
            val sig = sin(2.0 * PI * freq * t)
            pcm[i] = (sig * env * 13000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    fun playUndo() {
        vibrate(12L, 50)
        if (!soundEnabled) return
        val durationMs = 95
        val numSamples = sampleRate * durationMs / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 32.0)
            val freq = 720.0 - t * 1800.0
            val sig = sin(2.0 * PI * freq.coerceAtLeast(220.0) * t)
            pcm[i] = (sig * env * 10000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    fun playMerge(tier: Int = 1) {
        vibrate(20L, 80)
        if (!soundEnabled) return
        val baseFreq = 420.0 + tier.coerceIn(0, 10) * 65.0
        val durationMs = 150
        val numSamples = sampleRate * durationMs / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 22.0)
            val f = baseFreq + t * 900.0
            val sig = 0.7 * sin(2.0 * PI * f * t) + 0.3 * sin(2.0 * PI * f * 1.5 * t)
            pcm[i] = (sig * env * 12000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    fun playGameOver() {
        vibrate(55L, 160)
        if (!soundEnabled) return
        val notes = doubleArrayOf(392.0, 349.23, 311.13, 261.63)
        val numSamples = sampleRate * 520 / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            var sample = 0.0
            for (n in notes.indices) {
                val start = n * 0.11
                if (t >= start) {
                    val dt = t - start
                    sample += exp(-dt * 9.0) * sin(2.0 * PI * notes[n] * dt)
                }
            }
            pcm[i] = (sample * 9000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    fun playBottleComplete() {
        vibrate(35L, 140)
        if (!soundEnabled) return
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
        val numSamples = sampleRate * 460 / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            var sample = 0.0
            for (n in notes.indices) {
                val start = n * 0.065
                if (t >= start) {
                    val dt = t - start
                    sample += exp(-dt * 11.0) * (0.7 * sin(2.0 * PI * notes[n] * dt) + 0.3 * sin(2.0 * PI * notes[n] * 2.0 * dt))
                }
            }
            pcm[i] = (sample * 8500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    fun playVictory() {
        vibrate(60L, 180)
        if (!soundEnabled) return
        val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
        val numSamples = sampleRate * 760 / 1000
        val pcm = ShortArray(numSamples)
        for (i in 0 until numSamples) {
            val t = i.toDouble() / sampleRate
            var sample = 0.0
            for (n in notes.indices) {
                val start = n * 0.095
                if (t >= start) {
                    val dt = t - start
                    val decay = if (n == notes.lastIndex) 5.5 else 9.0
                    sample += exp(-dt * decay) * (
                        0.65 * sin(2.0 * PI * notes[n] * dt) +
                            0.25 * sin(2.0 * PI * notes[n] * 2.0 * dt) +
                            0.10 * sin(2.0 * PI * notes[n] * 3.0 * dt)
                        )
                }
            }
            pcm[i] = (sample * 7500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        PlatformSoundBackend.playPcm(pcm, sampleRate)
    }

    private fun vibrate(durationMs: Long, amplitude: Int) {
        if (hapticsEnabled) PlatformSoundBackend.vibrate(durationMs, amplitude)
    }

    fun release() {
        PlatformSoundBackend.shutdown()
    }
}
