package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Procedural streaming Ukrainian car radio synthesizer.
 * Plays recognizable Ukrainian folk/patriotic/modern melodies continuously on a safe daemon thread
 * whenever the player is inside a vehicle and radio is not OFF.
 */
class UkrainianRadio {
    private val sampleRate = 22050
    private val released = AtomicBoolean(false)

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var inVehicle: Boolean = false

    @Volatile
    var paused: Boolean = false

    @Volatile
    var station: RadioStation = RadioStation.KALYNA

    private var workerThread: Thread? = null

    fun start() {
        if (workerThread != null || released.get()) return
        val t = Thread({ runLoop() }, "UkrainianRadio").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY + 1
        }
        workerThread = t
        try {
            t.start()
        } catch (e: Throwable) {
            Log.w("UkrainianRadio", "Could not start radio thread", e)
        }
    }

    fun nextStation(): RadioStation {
        val all = RadioStation.entries
        val next = all[(station.ordinal + 1) % all.size]
        station = next
        return next
    }

    fun release() {
        released.set(true)
        try {
            workerThread?.interrupt()
        } catch (_: Throwable) {
        }
        workerThread = null
    }

    // Frequency helper from semitone offset relative to A4 (440 Hz)
    private fun hz(midi: Int): Float = (440.0 * Math.pow(2.0, (midi - 69) / 12.0)).toFloat()

    private data class TrackStep(val leadMidi: Int, val bassMidi: Int, val durSec: Float)

    private fun songFor(s: RadioStation): List<TrackStep> = when (s) {
        RadioStation.OFF -> emptyList()

        // "Ой у лузі червона калина" opening melodic phrasing (D minor)
        RadioStation.KALYNA -> listOf(
            TrackStep(62, 50, 0.34f), TrackStep(62, 50, 0.18f), TrackStep(65, 50, 0.34f), TrackStep(69, 50, 0.52f),
            TrackStep(67, 48, 0.32f), TrackStep(65, 48, 0.18f), TrackStep(64, 45, 0.34f), TrackStep(62, 50, 0.52f),
            TrackStep(62, 50, 0.24f), TrackStep(65, 53, 0.24f), TrackStep(67, 55, 0.24f), TrackStep(69, 57, 0.44f),
            TrackStep(70, 50, 0.30f), TrackStep(69, 50, 0.22f), TrackStep(67, 48, 0.34f), TrackStep(65, 50, 0.56f),
            TrackStep(74, 50, 0.40f), TrackStep(72, 48, 0.24f), TrackStep(70, 46, 0.32f), TrackStep(69, 45, 0.50f),
            TrackStep(67, 48, 0.32f), TrackStep(65, 50, 0.22f), TrackStep(64, 45, 0.34f), TrackStep(62, 50, 0.66f),
        )

        // "Щедрик" (Leontovych) iconic 4-note ostinato & rising motif
        RadioStation.SHCHEDRYK -> listOf(
            // Phrase 1
            TrackStep(67, 55, 0.26f), TrackStep(66, 55, 0.14f), TrackStep(67, 55, 0.14f), TrackStep(64, 55, 0.26f),
            TrackStep(67, 52, 0.26f), TrackStep(66, 52, 0.14f), TrackStep(67, 52, 0.14f), TrackStep(64, 52, 0.26f),
            TrackStep(67, 50, 0.26f), TrackStep(66, 50, 0.14f), TrackStep(67, 50, 0.14f), TrackStep(64, 50, 0.26f),
            TrackStep(67, 48, 0.26f), TrackStep(66, 48, 0.14f), TrackStep(67, 48, 0.14f), TrackStep(64, 48, 0.26f),
            // Rising bells
            TrackStep(71, 55, 0.24f), TrackStep(71, 55, 0.14f), TrackStep(71, 55, 0.14f), TrackStep(69, 54, 0.26f),
            TrackStep(67, 52, 0.24f), TrackStep(67, 52, 0.14f), TrackStep(67, 52, 0.14f), TrackStep(66, 50, 0.26f),
            TrackStep(64, 48, 0.26f), TrackStep(66, 50, 0.14f), TrackStep(67, 52, 0.14f), TrackStep(64, 55, 0.30f),
            TrackStep(62, 50, 0.26f), TrackStep(64, 52, 0.14f), TrackStep(66, 54, 0.14f), TrackStep(67, 55, 0.42f),
        )

        // Heroic Cossack March (spirited E minor rhythm)
        RadioStation.KOZAK_MARCH -> listOf(
            TrackStep(64, 40, 0.20f), TrackStep(64, 40, 0.20f), TrackStep(67, 43, 0.20f), TrackStep(71, 47, 0.36f),
            TrackStep(69, 45, 0.20f), TrackStep(67, 43, 0.20f), TrackStep(66, 42, 0.20f), TrackStep(64, 40, 0.36f),
            TrackStep(64, 40, 0.20f), TrackStep(67, 43, 0.20f), TrackStep(71, 47, 0.20f), TrackStep(76, 52, 0.38f),
            TrackStep(74, 50, 0.22f), TrackStep(72, 48, 0.20f), TrackStep(71, 47, 0.22f), TrackStep(69, 45, 0.38f),
            TrackStep(71, 47, 0.20f), TrackStep(72, 48, 0.20f), TrackStep(71, 47, 0.20f), TrackStep(69, 45, 0.20f),
            TrackStep(67, 43, 0.22f), TrackStep(66, 42, 0.22f), TrackStep(64, 40, 0.46f), TrackStep(0, 40, 0.14f),
        )

        // "Ніч яка місячна" warm lyrical folk melody (A minor waltz feel)
        RadioStation.MOONLIGHT -> listOf(
            TrackStep(69, 45, 0.48f), TrackStep(72, 48, 0.32f), TrackStep(71, 52, 0.32f), TrackStep(69, 45, 0.56f),
            TrackStep(64, 40, 0.44f), TrackStep(69, 45, 0.30f), TrackStep(71, 47, 0.30f), TrackStep(72, 48, 0.58f),
            TrackStep(74, 50, 0.46f), TrackStep(76, 52, 0.30f), TrackStep(74, 50, 0.30f), TrackStep(72, 48, 0.54f),
            TrackStep(71, 47, 0.40f), TrackStep(69, 45, 0.30f), TrackStep(68, 40, 0.34f), TrackStep(69, 45, 0.72f),
        )

        // Modern upbeat Kyiv folk-synth groove
        RadioStation.KYIV_BEAT -> listOf(
            TrackStep(62, 38, 0.18f), TrackStep(69, 38, 0.18f), TrackStep(65, 41, 0.18f), TrackStep(69, 41, 0.18f),
            TrackStep(67, 43, 0.18f), TrackStep(74, 43, 0.18f), TrackStep(69, 45, 0.18f), TrackStep(72, 45, 0.18f),
            TrackStep(74, 50, 0.18f), TrackStep(69, 50, 0.18f), TrackStep(70, 46, 0.18f), TrackStep(69, 46, 0.18f),
            TrackStep(67, 48, 0.18f), TrackStep(65, 48, 0.18f), TrackStep(64, 45, 0.18f), TrackStep(62, 50, 0.24f),
        )
    }

    private fun runLoop() {
        var track: AudioTrack? = null
        try {
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
            ).coerceAtLeast(4096)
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
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) return
            track.play()

            val chunk = ShortArray(512)
            var leadPhase = 0.0
            var bassPhase = 0.0
            var stepIdx = 0
            var stepSample = 0
            var lastStation = RadioStation.OFF

            while (!released.get()) {
                val activeStation = station
                val shouldPlay = enabled && inVehicle && !paused && activeStation != RadioStation.OFF
                if (!shouldPlay) {
                    lastStation = activeStation
                    Thread.sleep(60L)
                    continue
                }
                if (activeStation != lastStation) {
                    lastStation = activeStation
                    stepIdx = 0
                    stepSample = 0
                }
                val song = songFor(activeStation)
                if (song.isEmpty()) {
                    Thread.sleep(60L)
                    continue
                }

                val isBeat = activeStation == RadioStation.KYIV_BEAT || activeStation == RadioStation.KOZAK_MARCH
                val volume = if (activeStation == RadioStation.MOONLIGHT) 0.14 else 0.16

                for (i in chunk.indices) {
                    if (station != activeStation || !inVehicle || paused || !enabled || released.get()) {
                        chunk[i] = 0
                        continue
                    }
                    val step = song[stepIdx % song.size]
                    val totalStepSamples = (step.durSec * sampleRate).toInt().coerceAtLeast(1)
                    val p = stepSample.toFloat() / totalStepSamples

                    var sample = 0.0
                    if (step.leadMidi > 0) {
                        val fLead = hz(step.leadMidi)
                        leadPhase += 2.0 * PI * fLead / sampleRate
                        // Soft folk-flute/accordion harmonic blend
                        val leadEnv = (1f - exp(-p * 26f)) * (1f - p * 0.62f)
                        val wave = sin(leadPhase) * 0.68 + sin(leadPhase * 2.0) * 0.22 + sin(leadPhase * 3.0) * 0.10
                        sample += wave * leadEnv * 0.72
                    }
                    if (step.bassMidi > 0) {
                        val fBass = hz(step.bassMidi)
                        bassPhase += 2.0 * PI * fBass / sampleRate
                        val bassEnv = (1f - exp(-p * 18f)) * exp(-p * (if (isBeat) 4.2f else 2.2f))
                        sample += sin(bassPhase) * bassEnv * (if (isBeat) 0.45 else 0.30)
                    }
                    // Gentle percussive kick pulse on modern/march stations
                    if (isBeat && stepSample < 950) {
                        val kt = stepSample.toFloat() / 950f
                        val kick = sin(2.0 * PI * (120.0 - 75.0 * kt) * (stepSample.toDouble() / sampleRate)) * (1f - kt)
                        sample += kick * 0.28
                    }

                    chunk[i] = (sample * volume * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                    stepSample++
                    if (stepSample >= totalStepSamples) {
                        stepSample = 0
                        stepIdx = (stepIdx + 1) % song.size
                    }
                }
                track.write(chunk, 0, chunk.size)
            }
        } catch (_: InterruptedException) {
            // Normal shutdown
        } catch (t: Throwable) {
            Log.w("UkrainianRadio", "Radio stream stopped safely", t)
        } finally {
            try {
                if (track?.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track?.release()
            } catch (_: Throwable) {
            }
        }
    }
}
