package com.example.game

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * Live Internet Streaming Ukrainian Car Radio backed by Android MediaPlayer.
 * Streams real online FM radio stations (Hit FM, Lux FM, Radio ROKS, Kiss FM)
 * asynchronously on a single control thread without blocking gameplay or rendering.
 */
class UkrainianRadio {
    private val released = AtomicBoolean(false)
    private val requestToken = AtomicInteger(0)
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "UkrainianRadioWorker").apply { isDaemon = true }
    }

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var inVehicle: Boolean = false

    @Volatile
    var paused: Boolean = false

    @Volatile
    var station: RadioStation = RadioStation.HIT_FM_UKR

    @Volatile
    var statusLabel: String = "Онлайн FM"
        private set

    private var player: MediaPlayer? = null
    private var preparedStation: RadioStation? = null
    private var preparedOk = false
    private var tryingBackup = false

    private var lastWantedPlay = false
    private var lastWantedStation = RadioStation.OFF

    fun start() {
        // Ready immediately; syncPlaybackState drives MediaPlayer lifecycle.
    }

    /**
     * Called once per simulation step (~60Hz); only dispatches work to executor when state changes.
     */
    fun syncState(enabled: Boolean, inVehicle: Boolean, paused: Boolean) {
        this.enabled = enabled
        this.inVehicle = inVehicle
        this.paused = paused
        if (released.get()) return

        val curStation = station
        val shouldPlay = enabled && inVehicle && !paused && curStation != RadioStation.OFF
        if (shouldPlay == lastWantedPlay && (!shouldPlay || curStation == lastWantedStation)) {
            return
        }
        lastWantedPlay = shouldPlay
        lastWantedStation = curStation

        val token = requestToken.incrementAndGet()
        if (!shouldPlay) {
            if (curStation == RadioStation.OFF) {
                statusLabel = "Вимк."
            }
            executor.execute {
                if (released.get() || requestToken.get() != token) return@execute
                pauseOrStopLocked(releaseIfOff = curStation == RadioStation.OFF)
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
        statusLabel = if (next == RadioStation.OFF) "Вимк." else "Підключення..."
        lastWantedStation = RadioStation.OFF // Force immediate station switch on next sync
        return next
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        requestToken.incrementAndGet()
        try {
            executor.execute {
                releasePlayerLocked()
            }
            executor.shutdown()
        } catch (_: Throwable) {
        }
    }

    private fun playStationLocked(target: RadioStation, token: Int, useBackup: Boolean) {
        val url = if (useBackup) target.backupUrl else target.streamUrl
        if (url.isBlank()) {
            statusLabel = "Вимк."
            releasePlayerLocked()
            return
        }

        // Fast resume if same station is already prepared
        if (!useBackup && preparedOk && preparedStation == target && player != null) {
            try {
                player?.let { mp ->
                    if (!mp.isPlaying) {
                        mp.setVolume(0.75f, 0.75f)
                        mp.start()
                    }
                    statusLabel = "Ефір онлайн"
                    return
                }
            } catch (_: Throwable) {
                // Fall through and recreate
            }
        }

        releasePlayerLocked()
        preparedStation = target
        preparedOk = false
        tryingBackup = useBackup
        statusLabel = "Буферизація..."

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
                if (enabled && inVehicle && !paused && station == target) {
                    try {
                        readyMp.setVolume(0.75f, 0.75f)
                        readyMp.start()
                        statusLabel = "Ефір онлайн"
                    } catch (e: Throwable) {
                        Log.w("UkrainianRadio", "Start error for ${target.name}", e)
                        statusLabel = "Помилка потоку"
                    }
                } else {
                    statusLabel = "Пауза"
                }
            }
            mp.setOnInfoListener { _, what, _ ->
                if (player !== mp) return@setOnInfoListener false
                when (what) {
                    MediaPlayer.MEDIA_INFO_BUFFERING_START -> statusLabel = "Буферизація..."
                    MediaPlayer.MEDIA_INFO_BUFFERING_END -> if (mp.isPlaying) statusLabel = "Ефір онлайн"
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
                    statusLabel = "Немає мережі"
                    releasePlayerLocked()
                }
                true
            }
            mp.setDataSource(url)
            mp.prepareAsync()
        } catch (t: Throwable) {
            Log.w("UkrainianRadio", "Could not open internet stream: $url", t)
            if (!useBackup && target.backupUrl.isNotBlank()) {
                playStationLocked(target, token, useBackup = true)
            } else {
                statusLabel = "Немає мережі"
                releasePlayerLocked()
            }
        }
    }

    private fun pauseOrStopLocked(releaseIfOff: Boolean) {
        if (releaseIfOff) {
            releasePlayerLocked()
            return
        }
        val mp = player ?: return
        try {
            if (preparedOk && mp.isPlaying) {
                mp.pause()
            }
        } catch (_: Throwable) {
        }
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
