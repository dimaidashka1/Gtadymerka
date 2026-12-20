package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.Random
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "DymerkaSfxWorker").apply { isDaemon = true }
    }
    private val trainExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "DymerkaTrainSfxWorker").apply { isDaemon = true }
    }
    private val released = AtomicBoolean(false)
    private val playing = AtomicBoolean(false)
    private val trainPlaying = AtomicBoolean(false)
    private val rng = Random()

    @Volatile
    var enabled: Boolean = true

    fun playCoin() = playToneSeq(listOf(880f to 0.06f, 1320f to 0.11f), 0.24f)

    fun playHorn() = playDualTone(392f, 494f, 0.26f, 0.22f)

    fun playSwitchHero() = playSweep(280f, 640f, 0.18f, 0.18f)

    fun playEnterCar() = playSweep(140f, 260f, 0.16f, 0.2f)

    fun playJump() = playSweep(220f, 520f, 0.14f, 0.16f)

    fun playBump() = playSweep(130f, 52f, 0.12f, 0.25f)

    fun playStep() = playSweep(95f, 155f, 0.16f, 0.13f)

    fun playPunch() = playSweep(190f, 60f, 0.11f, 0.3f)

    fun playTrainGrab() = playToneSeq(listOf(220f to 0.05f, 340f to 0.08f), 0.22f)

    fun playWheelie() = playToneSeq(listOf(520f to 0.05f, 780f to 0.08f), 0.16f)

    fun playNitro() = playSweep(240f, 760f, 0.22f, 0.15f)

    fun playSirenChirp() = playToneSeq(listOf(680f to 0.09f, 920f to 0.09f), 0.12f)

    fun playMissionComplete() = playToneSeq(
        listOf(523.25f to 0.1f, 659.25f to 0.1f, 783.99f to 0.12f, 1046.5f to 0.25f),
        0.24f,
    )

    fun playUpgrade() = playToneSeq(listOf(440f to 0.08f, 587f to 0.08f, 880f to 0.16f), 0.22f)

    fun playGunshot() = submit {
        val dur = 0.11f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 36f)
            phase += 2.0 * PI * (340f - 260f * (t / dur)) / sampleRate
            val noise = (rng.nextFloat() * 2f - 1f) * 0.72f
            val body = sin(phase) * 0.52
            val s = (noise + body) * env * 0.34
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playAlarm() = playToneSeq(listOf(980f to 0.11f, 640f to 0.11f, 980f to 0.11f), 0.18f)

    fun playYellowAlertChime() = playToneSeq(
        listOf(587.33f to 0.16f, 440f to 0.16f, 587.33f to 0.22f),
        0.16f,
    )

    fun playRedAlertSiren() = submit {
        val dur = 1.05f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / dur
            val freq = 420f + sin(t * PI * 3.0).toFloat() * 195f
            phase += 2.0 * PI * freq / sampleRate
            val env = (t / 0.08f).coerceIn(0f, 1f) * ((1f - t) / 0.14f).coerceIn(0f, 1f)
            val s = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.18) * env * 0.20
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playAlertClearChime() = playToneSeq(
        listOf(440f to 0.14f, 554.37f to 0.14f, 659.25f to 0.24f),
        0.15f,
    )

    fun playPickup() = playToneSeq(listOf(660f to 0.06f, 990f to 0.09f), 0.22f)

    fun playRadioClick() = playSweep(520f, 840f, 0.05f, 0.16f)

    fun playBusted() = playToneSeq(listOf(440f to 0.14f, 349f to 0.16f, 261f to 0.28f), 0.24f)

    fun playWasted() = playToneSeq(listOf(330f to 0.18f, 247f to 0.18f, 165f to 0.34f), 0.26f)

    fun playMeow() = playToneSeq(listOf(720f to 0.08f, 940f to 0.11f, 680f to 0.14f), 0.22f)

    fun playPhoneBeep(freq: Float = 860f) = playToneSeq(listOf(freq to 0.06f), 0.18f)

    fun playPhoneDial() = playToneSeq(listOf(440f to 0.12f, 440f to 0.12f), 0.18f)

    fun playCashRegister() = playToneSeq(listOf(987f to 0.06f, 1318f to 0.12f, 1568f to 0.14f), 0.22f)

    fun playTankCannon() = submit {
        val dur = 0.32f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 11f)
            phase += 2.0 * PI * (135f - 95f * (t / dur)) / sampleRate
            val boom = sin(phase) * 0.72
            val blast = (rng.nextFloat() * 2f - 1f) * 0.45f * exp(-t * 18f)
            val s = (boom + blast) * env * 0.38
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playDoorOpen() = playSweep(180f, 320f, 0.12f, 0.18f)

    fun playCompanyIntro() = submit {
        val dur = 1.15f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val fadeIn = (t / 0.08f).coerceIn(0f, 1f)
            val fadeOut = ((dur - t) / 0.42f).coerceIn(0f, 1f)
            val bass = sin(2.0 * PI * 146.83 * t) * 0.34 + sin(2.0 * PI * 220.0 * t) * 0.26
            val chime = if (t > 0.18f) {
                val lt = t - 0.18f
                sin(2.0 * PI * 587.33 * lt) * exp(-lt * 3.8f) * 0.30 +
                    sin(2.0 * PI * 880.0 * lt) * exp(-lt * 4.4f) * 0.20
            } else 0.0
            val shimmer = (rng.nextFloat() * 2f - 1f) * 0.03f * exp(-t * 2.5f)
            val s = (bass + chime + shimmer) * fadeIn * fadeOut * 0.34
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playSizzle() = submit {
        val dur = 0.55f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var last = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / dur
            val env = (t / 0.1f).coerceIn(0f, 1f) * ((1f - t) / 0.35f).coerceIn(0f, 1f)
            val white = rng.nextFloat() * 2f - 1f
            val crackle = if (rng.nextFloat() > 0.992f) 1.4f else 0.5f
            val hp = (white - last * 0.72f) * crackle
            last = white
            val s = hp * env * 0.18f
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playElectricHum() = submitTrain {
        val dur = 0.42f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = sin(PI * (i.toFloat() / count)).toFloat()
            val hum = sin(2.0 * PI * 100.0 * t) * 0.42 +
                sin(2.0 * PI * 200.0 * t) * 0.22 +
                sin(2.0 * PI * 300.0 * t) * 0.10
            val spark = if (i in (count / 3)..(count / 3 + 320)) {
                (rng.nextFloat() * 2f - 1f) * 0.45f
            } else 0f
            val s = (hum + spark) * env * 0.14
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    /**
     * Authentic Ukrainian electric train (Укрзалізниця / ЕПЛ9Т / ЕР9М) dual-tone horn (тифон Т-9).
     */
    fun playTrainHorn() = submitTrain {
        val dur = 0.92f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val fadeIn = (t / 0.06f).coerceIn(0f, 1f)
            val fadeOut = ((dur - t) / 0.18f).coerceIn(0f, 1f)
            val f1 = 294.0
            val f2 = 352.0
            val tone = sin(2.0 * PI * f1 * t) * 0.42 +
                sin(2.0 * PI * f2 * t) * 0.36 +
                sin(2.0 * PI * f1 * 2.0 * t) * 0.14 +
                sin(2.0 * PI * f2 * 2.0 * t) * 0.10 +
                (rng.nextFloat() * 2f - 1f) * 0.05f
            val s = tone * fadeIn * fadeOut * 0.32
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    /**
     * Electric traction motor & gearbox acceleration hum typical for Ukrainian suburban EMU trains.
     */
    fun playTrainAccelHum(speedRatio: Float) = submitTrain {
        val r = speedRatio.coerceIn(0.05f, 1f)
        val dur = 0.38f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var p1 = 0.0
        var p2 = 0.0
        val startF = 110f + r * 260f
        val endF = startF + 38f * (1f - r * 0.4f)
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = startF + (endF - startF) * t
            p1 += 2.0 * PI * freq / sampleRate
            p2 += 2.0 * PI * (freq * 1.98f) / sampleRate
            val env = sin(PI * t).toFloat()
            val motor = sin(p1) * 0.55 + sin(p2) * 0.25 + (rng.nextFloat() * 2f - 1f) * 0.10f
            val s = motor * env * (0.14f + r * 0.12f)
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    /**
     * Rhythmic rail-joint clack ("ту-дух... ту-дух") scaled by train speed.
     */
    fun playTrainClack(speedRatio: Float) = submitTrain {
        val r = speedRatio.coerceIn(0.15f, 1f)
        val dur = 0.24f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        val gapSamples = (0.095f * sampleRate * (1.15f - r * 0.45f)).toInt().coerceAtLeast(800)
        for (i in 0 until count) {
            var s = 0.0
            if (i < 1100) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 58f)
                s += (sin(2.0 * PI * 92.0 * t) * 0.65 + (rng.nextFloat() * 2f - 1f) * 0.45f) * env
            }
            val j = i - gapSamples
            if (j in 0 until 1300) {
                val t = j.toFloat() / sampleRate
                val env = exp(-t * 50f)
                s += (sin(2.0 * PI * 80.0 * t) * 0.72 + (rng.nextFloat() * 2f - 1f) * 0.48f) * env
            }
            pcm[i] = (s * (0.16 + r * 0.14) * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    /**
     * Pneumatic air brake release hiss ("пшшшш") when stopping at stations.
     */
    fun playTrainBrakeHiss() = submitTrain {
        val dur = 0.56f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var last = 0f
        for (i in 0 until count) {
            val t = i.toFloat() / dur
            val env = (t / 0.08f).coerceIn(0f, 1f) * ((1f - t) / 0.55f).coerceIn(0f, 1f)
            val white = rng.nextFloat() * 2f - 1f
            // High-pass shimmer for crisp air valve sound
            val hp = white - last * 0.62f
            last = white
            val s = hp * env * 0.22f
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    /**
     * Ukrainian electric train door-closing warning beep + pneumatic slide.
     */
    fun playTrainDoorChime() = submitTrain {
        val dur = 0.46f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            var s = 0.0
            if (t < 0.12f) {
                s = sin(2.0 * PI * 740.0 * t) * exp(-t * 14f) * 0.22
            } else if (t in 0.16f..0.28f) {
                val lt = t - 0.16f
                s = sin(2.0 * PI * 587.0 * lt) * exp(-lt * 14f) * 0.22
            } else if (t > 0.28f) {
                val lt = t - 0.28f
                s = (rng.nextFloat() * 2f - 1f) * exp(-lt * 12f) * 0.12
            }
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    private fun submit(block: () -> Unit) {
        if (!enabled || released.get() || executor.isShutdown) return
        if (!playing.compareAndSet(false, true)) return
        try {
            executor.execute {
                try {
                    if (!released.get()) block()
                } catch (_: Throwable) {
                } finally {
                    playing.set(false)
                }
            }
        } catch (_: RejectedExecutionException) {
            playing.set(false)
        } catch (_: Throwable) {
            playing.set(false)
        }
    }

    private fun submitTrain(block: () -> Unit) {
        if (!enabled || released.get() || trainExecutor.isShutdown) return
        if (!trainPlaying.compareAndSet(false, true)) return
        try {
            trainExecutor.execute {
                try {
                    if (!released.get()) block()
                } catch (_: Throwable) {
                } finally {
                    trainPlaying.set(false)
                }
            }
        } catch (_: RejectedExecutionException) {
            trainPlaying.set(false)
        } catch (_: Throwable) {
            trainPlaying.set(false)
        }
    }

    private fun playToneSeq(notes: List<Pair<Float, Float>>, volume: Float) = submit {
        val totalSamples = notes.sumOf { (it.second * sampleRate).toInt() }
        if (totalSamples <= 0) return@submit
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

    private fun playDualTone(f1: Float, f2: Float, dur: Float, volume: Float) = submit {
        val count = (dur * sampleRate).toInt()
        if (count <= 0) return@submit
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

    private fun playSweep(startF: Float, endF: Float, dur: Float, volume: Float) = submit {
        val count = (dur * sampleRate).toInt()
        if (count <= 0) return@submit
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

    private fun writePcm(pcm: ShortArray) {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
            val byteSize = (pcm.size * 2).coerceAtLeast(minBuf)
            track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(byteSize)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.write(pcm, 0, pcm.size)
            track.play()
            val sleepMs = (pcm.size * 1000L / sampleRate) + 35L
            Thread.sleep(sleepMs)
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
        } catch (_: Throwable) {
            // AudioTrack may fail in emulators/background; ignore safely.
        } finally {
            try {
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }

    fun release() {
        released.set(true)
        try {
            executor.shutdownNow()
        } catch (_: Throwable) {
        }
        try {
            trainExecutor.shutdownNow()
        } catch (_: Throwable) {
        }
    }
}
