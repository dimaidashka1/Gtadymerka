package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor()
    @Volatile
    var enabled: Boolean = true

    fun playCoin() = playToneSeq(listOf(880f to 0.06f, 1320f to 0.11f), 0.24f)

    fun playHorn() = playDualTone(392f, 494f, 0.26f, 0.22f)

    fun playSwitchHero() = playSweep(280f, 640f, 0.18f, 0.18f)

    fun playEnterCar() = playSweep(140f, 260f, 0.16f, 0.2f)

    fun playJump() = playSweep(220f, 520f, 0.14f, 0.16f)

    fun playBump() = playSweep(130f, 52f, 0.12f, 0.25f)

    fun playNitro() = playSweep(240f, 760f, 0.22f, 0.15f)

    fun playSirenChirp() = playToneSeq(listOf(680f to 0.09f, 920f to 0.09f), 0.12f)

    fun playMissionComplete() = playToneSeq(
        listOf(523.25f to 0.1f, 659.25f to 0.1f, 783.99f to 0.12f, 1046.5f to 0.25f),
        0.24f,
    )

    fun playUpgrade() = playToneSeq(listOf(440f to 0.08f, 587f to 0.08f, 880f to 0.16f), 0.22f)

    private fun playToneSeq(notes: List<Pair<Float, Float>>, volume: Float) {
        if (!enabled) return
        executor.execute {
            val totalSamples = notes.sumOf { (it.second * sampleRate).toInt() }
            val pcm = ShortArray(totalSamples)
            var offset = 0
            for ((freq, dur) in notes) {
                val count = (dur * sampleRate).toInt()
                for (i in 0 until count) {
                    val t = i.toFloat() / sampleRate
                    val env = exp(-t * 6.5f) * (1f - exp(-t * 120f))
                    val s = sin(2.0 * PI * freq * t) * env * volume
                    pcm[offset + i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                }
                offset += count
            }
            writePcm(pcm)
        }
    }

    private fun playDualTone(f1: Float, f2: Float, dur: Float, volume: Float) {
        if (!enabled) return
        executor.execute {
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                val fadeOut = ((dur - t) / 0.05f).coerceIn(0f, 1f)
                val fadeIn = (t / 0.015f).coerceIn(0f, 1f)
                val s = (sin(2.0 * PI * f1 * t) * 0.55 + sin(2.0 * PI * f2 * t) * 0.45) *
                    fadeIn * fadeOut * volume
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    private fun playSweep(startF: Float, endF: Float, dur: Float, volume: Float) {
        if (!enabled) return
        executor.execute {
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val p = i.toFloat() / count
                val freq = startF + (endF - startF) * p
                phase += 2.0 * PI * freq / sampleRate
                val env = (1f - p) * (1f - exp(-(i.toFloat() / sampleRate) * 90f))
                val s = sin(phase) * env * volume
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    private fun writePcm(pcm: ShortArray) {
        try {
            val byteSize = pcm.size * 2
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setBufferSizeInBytes(byteSize.coerceAtLeast(4096))
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (pcm.size * 1000L / sampleRate) + 40L
            Thread.sleep(sleepMs)
            track.stop()
            track.release()
        } catch (_: Exception) {
            // AudioTrack may fail in headless environments; ignore silently.
        }
    }

    fun release() {
        executor.shutdownNow()
    }
}
