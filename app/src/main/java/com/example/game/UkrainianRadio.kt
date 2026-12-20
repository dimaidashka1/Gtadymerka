package com.example.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-lag Ukrainian Radio:
 * - Instant (<20ms) wall-clock-synced FM AudioTrack when entering a car, switching stations, or enabling headphones.
 * - Live HTTP MediaPlayer prepares in background and never resumes stale buffered audio after pause/curfew.
 * - Automatically cuts off during curfew (01:00–05:00) or when phone battery reaches 0%.
 */
class UkrainianRadio {
    private val released = AtomicBoolean(false)
    private val requestToken = AtomicInteger(0)
    private val executor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "UkrainianRadioWorker").apply { isDaemon = true }
    }

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var inVehicle: Boolean = false

    @Volatile
    var playEverywhere: Boolean = false

    @Volatile
    var paused: Boolean = false

    @Volatile
    var curfewBlocked: Boolean = false

    @Volatile
    var batteryBlocked: Boolean = false

    @Volatile
    var station: RadioStation = RadioStation.HIT_FM_UKR

    @Volatile
    var statusLabel: String = "Онлайн FM"
        private set

    private var player: MediaPlayer? = null
    private var preparedStation: RadioStation? = null
    private var preparedOk = false

    private val fallbackPlaying = AtomicBoolean(false)
    private var fallbackThread: Thread? = null

    private var lastWantedPlay = false
    private var lastWantedStation = RadioStation.OFF
    private val clockEpochNs = System.nanoTime()

    fun start() {
        // Ready immediately; syncState drives playback lifecycle.
    }

    fun syncState(
        enabled: Boolean,
        inVehicle: Boolean,
        paused: Boolean,
        curfewBlocked: Boolean = false,
        batteryBlocked: Boolean = false,
    ) {
        this.enabled = enabled
        this.inVehicle = inVehicle
        this.paused = paused
        this.curfewBlocked = curfewBlocked
        this.batteryBlocked = batteryBlocked
        if (released.get()) return

        val curStation = station
        val headphonesDead = !inVehicle && playEverywhere && batteryBlocked
        val shouldPlay = enabled &&
            (inVehicle || playEverywhere) &&
            !paused &&
            !curfewBlocked &&
            !headphonesDead &&
            curStation != RadioStation.OFF

        if (curfewBlocked) {
            statusLabel = "Комендантська (тиша)"
        } else if (headphonesDead) {
            statusLabel = "Телефон розряджений"
        }

        if (shouldPlay == lastWantedPlay && (!shouldPlay || curStation == lastWantedStation)) {
            return
        }
        lastWantedPlay = shouldPlay
        lastWantedStation = curStation

        val token = requestToken.incrementAndGet()
        if (!shouldPlay) {
            stopFallbackLoop()
            statusLabel = when {
                curfewBlocked -> "Комендантська (тиша)"
                headphonesDead -> "Телефон розряджений"
                curStation == RadioStation.OFF -> "Вимк."
                else -> "Пауза"
            }
            // Always release player cleanly so resuming never replays stale/lagging HTTP buffer!
            executor.execute {
                if (released.get() || requestToken.get() != token) return@execute
                releasePlayerLocked()
            }
        } else {
            executor.execute {
                if (released.get() || requestToken.get() != token) return@execute
                playStationLocked(curStation, token, useBackup = false)
            }
        }
    }

    fun nextStation(): RadioStation {
        val all = RadioStation.entries
        val next = all[(station.ordinal + 1) % all.size]
        station = next
        statusLabel = if (next == RadioStation.OFF) "Вимк." else "FM Хвиля"
        lastWantedStation = RadioStation.OFF
        return next
    }

    fun selectStation(target: RadioStation) {
        station = target
        if (target != RadioStation.OFF) {
            playEverywhere = true
            statusLabel = "FM Хвиля"
        } else {
            playEverywhere = false
            statusLabel = "Вимк."
        }
        lastWantedStation = RadioStation.OFF
    }

    fun togglePlayEverywhere(): Boolean {
        playEverywhere = !playEverywhere
        if (playEverywhere && station == RadioStation.OFF) {
            station = RadioStation.HIT_FM_UKR
        }
        lastWantedPlay = !lastWantedPlay
        return playEverywhere
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        requestToken.incrementAndGet()
        stopFallbackLoop()
        try {
            executor.execute { releasePlayerLocked() }
            executor.shutdown()
        } catch (_: Throwable) {
        }
    }

    private fun canPlayNow(target: RadioStation): Boolean {
        val headphonesDead = !inVehicle && playEverywhere && batteryBlocked
        return !released.get() &&
            enabled &&
            (inVehicle || playEverywhere) &&
            !paused &&
            !curfewBlocked &&
            !headphonesDead &&
            station == target &&
            target != RadioStation.OFF
    }

    private fun playStationLocked(target: RadioStation, token: Int, useBackup: Boolean) {
        val url = if (useBackup) target.backupUrl else target.streamUrl
        if (url.isBlank() || !canPlayNow(target)) {
            stopFallbackLoop()
            releasePlayerLocked()
            if (target == RadioStation.OFF) statusLabel = "Вимк."
            return
        }

        // Start low-latency live wall-clock-synced FM audio right away (<20ms) so zero lag when switching/boarding!
        if (!fallbackPlaying.get()) {
            startFallbackLoop(target)
        }

        releasePlayerLocked()
        preparedStation = target
        preparedOk = false

        try {
            val mp = MediaPlayer()
            player = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            mp.setOnPreparedListener { readyMp ->
                if (released.get() || requestToken.get() != token || player !== readyMp) {
                    return@setOnPreparedListener
                }
                preparedOk = true
                if (canPlayNow(target)) {
                    try {
                        stopFallbackLoop()
                        readyMp.setVolume(0.76f, 0.76f)
                        readyMp.start()
                        statusLabel = "Ефір онлайн"
                    } catch (e: Throwable) {
                        Log.w("UkrainianRadio", "Start error for ${target.name}", e)
                        startFallbackLoop(target)
                    }
                } else {
                    releasePlayerLocked()
                }
            }
            mp.setOnInfoListener { _, what, _ ->
                if (player !== mp) return@setOnInfoListener false
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> {
                        // Drop lagging live stream after 900ms stall so radio never freezes or lags
                        executor.schedule({
                            if (!released.get() && requestToken.get() == token && player === mp && !fallbackPlaying.get()) {
                                try {
                                    if (!mp.isPlaying) startFallbackLoop(target)
                                } catch (_: Throwable) {
                                }
                            }
                        }, 900L, TimeUnit.MILLISECONDS)
                    }
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> {
                        try {
                            if (mp.isPlaying && canPlayNow(target)) {
                                stopFallbackLoop()
                                statusLabel = "Ефір онлайн"
                            }
                        } catch (_: Throwable) {
                        }
                    }
                }
                false
            }
            mp.setOnErrorListener { errMp, what, extra ->
                Log.w("UkrainianRadio", "Stream error ($what/$extra) on $url")
                if (released.get() || requestToken.get() != token || player !== errMp) {
                    return@setOnErrorListener true
                }
                if (!useBackup && target.backupUrl.isNotBlank()) {
                    executor.execute {
                        if (!released.get() && requestToken.get() == token) {
                            playStationLocked(target, token, useBackup = true)
                        }
                    }
                } else {
                    releasePlayerLocked()
                    if (!fallbackPlaying.get()) startFallbackLoop(target)
                }
                true
            }
            mp.setDataSource(url)
            mp.prepareAsync()

            // Timeout stale connect quickly if network is offline/slow so live FM keeps flowing smoothly
            executor.schedule({
                if (!released.get() && requestToken.get() == token && player === mp && !preparedOk) {
                    if (!useBackup && target.backupUrl.isNotBlank()) {
                        playStationLocked(target, token, useBackup = true)
                    } else {
                        releasePlayerLocked()
                    }
                }
            }, 2400L, TimeUnit.MILLISECONDS)
        } catch (t: Throwable) {
            Log.w("UkrainianRadio", "Could not open internet stream: $url", t)
            if (!useBackup && target.backupUrl.isNotBlank()) {
                playStationLocked(target, token, useBackup = true)
            } else {
                releasePlayerLocked()
                if (!fallbackPlaying.get()) startFallbackLoop(target)
            }
        }
    }

    /**
     * Low-latency wall-clock-synchronized FM synthesizer loop (AudioTrack minBuf, 1024-sample slices)
     * so entering cars or toggling stations starts in <20ms with zero audio lag.
     */
    private fun startFallbackLoop(target: RadioStation) {
        if (!canPlayNow(target)) return
        stopFallbackLoop()
        statusLabel = "FM Хвиля"
        fallbackPlaying.set(true)
        val t = Thread({
            var track: AudioTrack? = null
            try {
                val sr = 22050
                val minBuf = AudioTrack.getMinBufferSize(
                    sr,
                    AudioFormat.CHANNEL_OUT_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                ).coerceAtLeast(2048)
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
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build(),
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
                if (track.state != AudioTrack.STATE_INITIALIZED) return@Thread
                track.play()

                val chords = when (target) {
                    RadioStation.RADIO_ROKS -> listOf(
                        floatArrayOf(110f, 164.8f, 220f, 261.6f),
                        floatArrayOf(98f, 146.8f, 196f, 246.9f),
                        floatArrayOf(87.3f, 130.8f, 174.6f, 220f),
                        floatArrayOf(103.8f, 155.6f, 207.7f, 261.6f),
                    )
                    RadioStation.KISS_FM -> listOf(
                        floatArrayOf(130.8f, 196f, 261.6f, 311.1f),
                        floatArrayOf(116.5f, 174.6f, 233.1f, 293.7f),
                        floatArrayOf(103.8f, 155.6f, 207.7f, 261.6f),
                        floatArrayOf(116.5f, 174.6f, 233.1f, 293.7f),
                    )
                    RadioStation.LUX_FM -> listOf(
                        floatArrayOf(130.8f, 196f, 246.9f, 329.6f),
                        floatArrayOf(110f, 164.8f, 220f, 293.7f),
                        floatArrayOf(123.5f, 185.0f, 246.9f, 369.9f),
                        floatArrayOf(98f, 146.8f, 196f, 293.7f),
                    )
                    RadioStation.MELODIA_FM -> listOf(
                        floatArrayOf(146.8f, 220f, 277.2f, 349.2f),
                        floatArrayOf(130.8f, 196f, 246.9f, 329.6f),
                        floatArrayOf(116.5f, 174.6f, 220f, 293.7f),
                        floatArrayOf(110f, 164.8f, 207.7f, 261.6f),
                    )
                    else -> listOf(
                        floatArrayOf(146.8f, 220f, 261.6f, 329.6f),
                        floatArrayOf(116.5f, 174.6f, 220f, 293.7f),
                        floatArrayOf(130.8f, 196f, 246.9f, 329.6f),
                        floatArrayOf(110f, 164.8f, 220f, 261.6f),
                    )
                }

                val barDur = when (target) {
                    RadioStation.KISS_FM -> 1.15f
                    RadioStation.MELODIA_FM -> 1.65f
                    else -> 1.4f
                }
                val barSamples = (sr * barDur).toInt()
                val buf = ShortArray(1024)
                // Align phase continuously to wall-clock time so switching/resuming never jumps or lags!
                val elapsedSec = ((System.nanoTime() - clockEpochNs).coerceAtLeast(0L) / 1_000_000_000.0)
                var sampleIdx = (elapsedSec * sr).toLong()
                while (fallbackPlaying.get() && canPlayNow(target)) {
                    for (i in buf.indices) {
                        val bar = ((sampleIdx / barSamples) % chords.size).toInt()
                        val inBar = (sampleIdx % barSamples).toFloat() / barSamples
                        val chord = chords[bar]
                        val tSec = sampleIdx.toDouble() / sr
                        val beatPos = (inBar * 4f) % 1f
                        val stepIdx = (inBar * 4f).toInt().coerceIn(0, 3)
                        val bassEnv = exp(-beatPos * 4.5f)
                        val arpEnv = exp(-beatPos * 5.2f)
                        val padEnv = (1f - inBar * 0.25f) * (1f - exp(-inBar * 18f))
                        val bass = sin(2.0 * PI * chord[0] * tSec) * bassEnv * 0.44
                        val arpFreq = chord[1 + (stepIdx % 3)]
                        val arp = sin(2.0 * PI * arpFreq * tSec) * arpEnv * 0.16
                        val pad = (
                            sin(2.0 * PI * chord[1] * tSec) * 0.22 +
                                sin(2.0 * PI * chord[2] * tSec) * 0.17 +
                                sin(2.0 * PI * chord[3] * tSec) * 0.12
                            ) * padEnv
                        val sample = (bass + pad + arp) * 0.18
                        buf[i] = (sample * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
                        sampleIdx++
                    }
                    track.write(buf, 0, buf.size)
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
            }
        }, "UkrainianRadioFallback").apply { isDaemon = true }
        fallbackThread = t
        t.start()
    }

    private fun stopFallbackLoop() {
        fallbackPlaying.set(false)
        fallbackThread = null
    }

    private fun releasePlayerLocked() {
        preparedOk = false
        preparedStation = null
        val mp = player ?: return
        player = null
        try {
            if (mp.isPlaying) mp.stop()
        } catch (_: Throwable) {
        }
        try {
            mp.reset()
        } catch (_: Throwable) {
        }
        try {
            mp.release()
        } catch (_: Throwable) {
        }
    }
}
