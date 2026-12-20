package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight procedural New Year / Winter holiday music-box & sleigh bells loop
 * that plays softly while the player is in the Main Menu (Title screen).
 */
class NewYearMusicEngine {
    private val sampleRate = 22050
    private val running = AtomicBoolean(false)
    private val enabled = AtomicBoolean(true)
    private val released = AtomicBoolean(false)

    @Volatile
    private var worker: Thread? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    // Festive winter melody inspired by classic holiday chimes (frequencies in Hz, beats)
    private val melody = listOf(
        // Phrase 1: "Jingle bells" motif
        659.25f to 1.0f, 659.25f to 1.0f, 659.25f to 2.0f,
        659.25f to 1.0f, 659.25f to 1.0f, 659.25f to 2.0f,
        659.25f to 1.0f, 783.99f to 1.0f, 523.25f to 1.5f, 587.33f to 0.5f,
        659.25f to 3.5f, 0f to 0.5f,
        // Phrase 2
        698.46f to 1.0f, 698.46f to 1.0f, 698.46f to 1.5f, 698.46f to 0.5f,
        698.46f to 1.0f, 659.25f to 1.0f, 659.25f to 1.0f, 659.25f to 0.5f, 659.25f to 0.5f,
        659.25f to 1.0f, 587.33f to 1.0f, 587.33f to 1.0f, 659.25f to 1.0f,
        587.33f to 2.0f, 783.99f to 2.0f,
        // Phrase 3: Ukrainian "Щедрик" (Carol of the Bells) festive sparkle tag
        659.25f to 1.0f, 622.25f to 0.5f, 659.25f to 0.5f, 523.25f to 1.0f, 0f to 0.25f,
        659.25f to 1.0f, 622.25f to 0.5f, 659.25f to 0.5f, 523.25f to 1.0f, 0f to 0.25f,
        659.25f to 1.0f, 622.25f to 0.5f, 659.25f to 0.5f, 523.25f to 1.0f, 0f to 0.25f,
        783.99f to 1.0f, 659.25f to 1.0f, 523.25f to 2.5f, 0f to 0.5f,
    )

    private val cachedLoopPcm: ShortArray by lazy { synthesizeLoop() }

    private fun synthesizeLoop(): ShortArray {
        val beatSec = 0.255f
        val totalSec = melody.sumOf { (it.second * beatSec).toDouble() }.toFloat()
        val totalSamples = (totalSec * sampleRate).toInt().coerceAtLeast(1)
        val pcm = ShortArray(totalSamples)
        var cursor = 0

        for ((freq, beats) in melody) {
            val durSec = beats * beatSec
            val count = (durSec * sampleRate).toInt()
            val bassFreq = when {
                freq == 0f -> 0f
                freq >= 690f -> 174.61f // F3
                freq >= 640f -> 130.81f // C3
                else -> 196.00f         // G3
            }
            for (i in 0 until count) {
                val outIdx = cursor + i
                if (outIdx >= totalSamples) break
                val t = i.toFloat() / sampleRate
                var sample = 0.0
                if (freq > 0f) {
                    // Warm celesta / music-box bell harmonics
                    val attack = (t / 0.012f).coerceIn(0f, 1f)
                    val decay = exp(-t * 3.8f)
                    val bell = sin(2.0 * PI * freq * t) * 0.62 +
                        sin(2.0 * PI * freq * 2.0 * t) * 0.24 * exp(-t * 6.5f) +
                        sin(2.0 * PI * freq * 3.0 * t) * 0.09 * exp(-t * 9.0f)
                    // Gentle warm bass chime under beat
                    val bass = sin(2.0 * PI * bassFreq * t) * 0.20 * exp(-t * 2.4f)
                    // Soft sleigh-bell shimmer on downbeats
                    val sparkle = if (t < 0.055f && beats >= 1.0f) {
                        (sin(2.0 * PI * 3520.0 * t) * 0.05 + sin(2.0 * PI * 4435.0 * t) * 0.04) *
                            exp(-t * 38f)
                    } else 0.0
                    sample = (bell * attack * decay + bass + sparkle) * 0.22
                }
                pcm[outIdx] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            cursor += count
        }
        return pcm
    }

    fun syncMenuState(inMenu: Boolean, soundEnabled: Boolean, appPaused: Boolean) {
        enabled.set(soundEnabled)
        val shouldPlay = !released.get() && inMenu && soundEnabled && !appPaused
        if (shouldPlay) {
            start()
        } else {
            stop()
        }
    }

    private fun start() {
        if (!running.compareAndSet(false, true)) return
        val thread = Thread({
            var track: AudioTrack? = null
            try {
                val loop = cachedLoopPcm
                val minBuf = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(8192)
                track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build(),
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) return@Thread
                activeTrack = track
                track.play()

                val chunk = 2048
                var offset = 0
                while (running.get() && enabled.get() && !released.get() && !Thread.currentThread().isInterrupted) {
                    val toWrite = minOf(chunk, loop.size - offset)
                    val written = track.write(loop, offset, toWrite)
                    if (written <= 0) {
                        Thread.sleep(25L)
                    } else {
                        offset += written
                        if (offset >= loop.size) offset = 0
                    }
                }
            } catch (_: Throwable) {
            } finally {
                try {
                    track?.pause()
                    track?.flush()
                    track?.stop()
                    track?.release()
                } catch (_: Throwable) {
                }
                if (activeTrack === track) activeTrack = null
                running.set(false)
            }
        }, "DymerkaNewYearMusic").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
        worker = thread
        thread.start()
    }

    fun stop() {
        running.set(false)
        try {
            activeTrack?.pause()
            activeTrack?.flush()
        } catch (_: Throwable) {
        }
        worker?.interrupt()
        worker = null
    }

    fun release() {
        released.set(true)
        stop()
    }
}
