package com.watersort.game.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Procedural WebAudio-style PCM synthesizer using Android AudioTrack.
 * Generates crisp glass clinks, bubbly water pouring, bottle completion chimes,
 * and victory fanfare with zero external asset files.
 */
class SoundEffectsManager(private val context: Context) {

    private val executor = Executors.newCachedThreadPool()
    private val sampleRate = 22050

    @Volatile
    var soundEnabled: Boolean = true

    @Volatile
    var hapticsEnabled: Boolean = true

    fun playSelect() {
        vibrate(14L, 65)
        if (!soundEnabled) return
        executor.execute {
            // Crisp glass clink: high sine + overtone with rapid exponential decay
            val durationMs = 75
            val numSamples = sampleRate * durationMs / 1000
            val pcm = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                val env = exp(-t * 58.0)
                val sig = 0.65 * sin(2.0 * PI * 1480.0 * t) +
                    0.35 * sin(2.0 * PI * 2960.0 * t)
                pcm[i] = (sig * env * 12000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(pcm)
        }
    }

    fun playPour(durationMs: Int = 380) {
        vibrate(18L, 45)
        if (!soundEnabled) return
        executor.execute {
            val safeDuration = durationMs.coerceIn(180, 700)
            val numSamples = sampleRate * safeDuration / 1000
            val pcm = ShortArray(numSamples)
            val rng = Random(System.nanoTime())
            var lp = 0.0
            var lp2 = 0.0
            var bubblePhase = 0.0
            for (i in 0 until numSamples) {
                val progress = i.toDouble() / numSamples
                val t = i.toDouble() / sampleRate
                // Smooth fade-in & fade-out envelope
                val attack = (progress / 0.12).coerceAtMost(1.0)
                val release = ((1.0 - progress) / 0.18).coerceAtMost(1.0)
                val env = attack * release

                // Rising resonant pitch as bottle fills up (glug-glug liquid harmonic)
                val baseFreq = 360.0 + progress * 340.0 + sin(2.0 * PI * 14.0 * t) * 55.0
                bubblePhase += 2.0 * PI * baseFreq / sampleRate
                val bubble = sin(bubblePhase) * 0.42 + sin(bubblePhase * 1.5) * 0.18

                // Filtered soft water stream noise
                val white = rng.nextDouble() * 2.0 - 1.0
                lp += 0.14 * (white - lp)
                lp2 += 0.22 * (lp - lp2)
                val streamNoise = (lp - lp2) * 1.9

                val mixed = (bubble * 0.55 + streamNoise * 0.45) * env
                pcm[i] = (mixed * 14000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(pcm)
        }
    }

    fun playInvalid() {
        vibrate(32L, 110)
        if (!soundEnabled) return
        executor.execute {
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
            playPcm(pcm)
        }
    }

    fun playUndo() {
        vibrate(12L, 50)
        if (!soundEnabled) return
        executor.execute {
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
            playPcm(pcm)
        }
    }

    fun playMerge(tier: Int = 1) {
        vibrate(20L, 80)
        if (!soundEnabled) return
        executor.execute {
            val baseFreq = (420.0 + tier.coerceIn(0, 10) * 65.0)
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
            playPcm(pcm)
        }
    }

    fun playGameOver() {
        vibrate(55L, 160)
        if (!soundEnabled) return
        executor.execute {
            val notes = doubleArrayOf(392.0, 349.23, 311.13, 261.63)
            val totalMs = 520
            val numSamples = sampleRate * totalMs / 1000
            val pcm = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                var sample = 0.0
                for (n in notes.indices) {
                    val start = n * 0.11
                    if (t >= start) {
                        val dt = t - start
                        val env = exp(-dt * 9.0)
                        sample += env * sin(2.0 * PI * notes[n] * dt)
                    }
                }
                pcm[i] = (sample * 9000.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(pcm)
        }
    }

    fun playBottleComplete() {
        vibrate(35L, 140)
        if (!soundEnabled) return
        executor.execute {
            // Cork pop + bright ascending C5-E5-G5-C6 sparkle chime
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50)
            val totalMs = 460
            val numSamples = sampleRate * totalMs / 1000
            val pcm = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                var sample = 0.0
                for (n in notes.indices) {
                    val start = n * 0.065
                    if (t >= start) {
                        val dt = t - start
                        val env = exp(-dt * 11.0)
                        sample += env * (
                            0.7 * sin(2.0 * PI * notes[n] * dt) +
                                0.3 * sin(2.0 * PI * notes[n] * 2.0 * dt)
                            )
                    }
                }
                pcm[i] = (sample * 8500.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(pcm)
        }
    }

    fun playVictory() {
        vibrate(60L, 180)
        if (!soundEnabled) return
        executor.execute {
            val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51)
            val totalMs = 760
            val numSamples = sampleRate * totalMs / 1000
            val pcm = ShortArray(numSamples)
            for (i in 0 until numSamples) {
                val t = i.toDouble() / sampleRate
                var sample = 0.0
                for (n in notes.indices) {
                    val start = n * 0.095
                    if (t >= start) {
                        val dt = t - start
                        val decay = if (n == notes.lastIndex) 5.5 else 9.0
                        val env = exp(-dt * decay)
                        sample += env * (
                            0.65 * sin(2.0 * PI * notes[n] * dt) +
                                0.25 * sin(2.0 * PI * notes[n] * 2.0 * dt) +
                                0.10 * sin(2.0 * PI * notes[n] * 3.0 * dt)
                            )
                    }
                }
                pcm[i] = (sample * 7500.0).toInt().coerceIn(-32767, 32767).toShort()
            }
            playPcm(pcm)
        }
    }

    private fun playPcm(pcm: ShortArray) {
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
            // Silently ignore if audio output is unavailable on headless devices
        } finally {
            try {
                track?.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrate(durationMs: Long, amplitude: Int) {
        if (!hapticsEnabled) return
        try {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(
                            durationMs,
                            amplitude.coerceIn(1, 255)
                        )
                    )
                } else {
                    vibrator.vibrate(durationMs)
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun release() {
        executor.shutdownNow()
    }
}
