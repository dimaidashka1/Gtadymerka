package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Random
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

class SoundEngine {
    private val sampleRate = 22050
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "DymerkaSfxWorker").apply { isDaemon = true }
    }
    private val trainExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "DymerkaTrainSfxWorker").apply { isDaemon = true }
    }
    private val googleDownloadExecutor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "DymerkaGoogleSoundFetch").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
        }
    }
    private val streamStopScheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "DymerkaSoundTrim").apply { isDaemon = true }
    }

    private val released = AtomicBoolean(false)
    private val activeTracks = AtomicInteger(0)
    private val trainPlaying = AtomicBoolean(false)
    private val lastStepMs = AtomicLong(0L)
    private val lastEngineMs = AtomicLong(0L)
    private val lastSkySfxMs = AtomicLong(0L)
    private val lastWindMs = AtomicLong(0L)
    private val googleCooldownMs = ConcurrentHashMap<String, Long>()
    private val rng = Random()

    @Volatile
    private var soundPool: SoundPool? = null
    private val googleSoundIds = ConcurrentHashMap<String, Int>()
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()
    private val contextAttached = AtomicBoolean(false)

    @Volatile
    var enabled: Boolean = true

    /**
     * Verified Google Actions Sound Library (.ogg) audio effects catalog.
     * Downloaded once to app cacheDir and played via Android SoundPool, with instant
     * multi-layered PCM synthesis alongside/as fallback when offline or still caching.
     */
    private val googleSoundUrls: Map<String, String> = mapOf(
        "big_explosion" to "https://actions.google.com/sounds/v1/weapons/big_explosion_distant.ogg",
        "explosion_cut" to "https://actions.google.com/sounds/v1/weapons/big_explosion_cut_off.ogg",
        "gun_close" to "https://actions.google.com/sounds/v1/weapons/big_gun_shots_close.ogg",
        "gun_auto" to "https://actions.google.com/sounds/v1/weapons/automatic_gun.ogg",
        "siren_approach" to "https://actions.google.com/sounds/v1/emergency/emergency_siren_approaching.ogg",
        "siren_distant" to "https://actions.google.com/sounds/v1/emergency/emergency_siren_distant.ogg",
        "ambulance_siren" to "https://actions.google.com/sounds/v1/emergency/ambulance_siren.ogg",
        "alarm_red" to "https://actions.google.com/sounds/v1/alarms/spaceship_alarm.ogg",
        "alarm_yellow" to "https://actions.google.com/sounds/v1/alarms/dosimeter_alarm.ogg",
        "alarm_curfew" to "https://actions.google.com/sounds/v1/alarms/alarm_clock.ogg",
        "car_door" to "https://actions.google.com/sounds/v1/transportation/car_door.ogg",
        "car_start" to "https://actions.google.com/sounds/v1/transportation/muscle_car_start_idle_and_drive_away.ogg",
        "air_horn" to "https://actions.google.com/sounds/v1/transportation/air_horn_in_close_hall_series.ogg",
        "crash_metal" to "https://actions.google.com/sounds/v1/impacts/metal_thud_and_fall.ogg",
        "impact_stone" to "https://actions.google.com/sounds/v1/impacts/stone_drop.ogg",
        "storm_boom" to "https://actions.google.com/sounds/v1/weather/afternoon_storm_long.ogg",
        "winter_wind" to "https://actions.google.com/sounds/v1/weather/wind_through_window.ogg",
        "foley_step" to "https://actions.google.com/sounds/v1/foley/dress_shoe_sidestep_on_wood.ogg",
    )

    fun attachContext(context: Context) {
        if (!contextAttached.compareAndSet(false, true) || released.get()) return
        val appCtx = context.applicationContext
        val pool = SoundPool.Builder()
            .setMaxStreams(12)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        pool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                loadedSampleIds.add(sampleId)
            }
        }
        soundPool = pool

        val dir = File(appCtx.cacheDir, "google_sounds")
        if (!dir.exists()) dir.mkdirs()

        for ((key, urlStr) in googleSoundUrls) {
            try {
                googleDownloadExecutor.execute {
                    if (released.get()) return@execute
                    val target = File(dir, "$key.ogg")
                    if (!target.exists() || target.length() < 512L) {
                        downloadGoogleClip(urlStr, target)
                    }
                    if (!released.get() && target.exists() && target.length() >= 512L) {
                        try {
                            val sid = pool.load(target.absolutePath, 1)
                            if (sid > 0) {
                                googleSoundIds[key] = sid
                            }
                        } catch (_: Throwable) {
                        }
                    }
                }
            } catch (_: Throwable) {
            }
        }
    }

    private fun downloadGoogleClip(urlStr: String, target: File) {
        var conn: HttpURLConnection? = null
        val tmp = File(target.parentFile, "${target.name}.tmp")
        try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                connectTimeout = 3500
                readTimeout = 4500
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "DymerkaGame/1.0 (Android)")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.use { input ->
                    FileOutputStream(tmp).use { out ->
                        val buf = ByteArray(8192)
                        while (!released.get()) {
                            val read = input.read(buf)
                            if (read <= 0) break
                            out.write(buf, 0, read)
                        }
                    }
                }
                if (tmp.exists() && tmp.length() >= 512L) {
                    tmp.renameTo(target)
                } else {
                    tmp.delete()
                }
            }
        } catch (_: Throwable) {
            tmp.delete()
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    private fun playGoogleClip(
        key: String,
        volume: Float = 0.85f,
        rate: Float = 1.0f,
        minCooldownMs: Long = 160L,
        maxDurationMs: Long = 0L,
        priority: Int = 1,
    ): Boolean {
        if (!enabled || released.get()) return false
        val pool = soundPool ?: return false
        val sid = googleSoundIds[key] ?: return false
        if (!loadedSampleIds.contains(sid)) return false

        val now = System.currentTimeMillis()
        val prev = googleCooldownMs[key] ?: 0L
        if (now - prev < minCooldownMs) return false
        googleCooldownMs[key] = now

        val v = volume.coerceIn(0.05f, 1.0f)
        val r = rate.coerceIn(0.65f, 1.55f)
        val streamId = try {
            pool.play(sid, v, v, priority, 0, r)
        } catch (_: Throwable) {
            0
        }
        if (streamId != 0 && maxDurationMs > 0L && !streamStopScheduler.isShutdown) {
            try {
                streamStopScheduler.schedule(
                    {
                        try {
                            pool.stop(streamId)
                        } catch (_: Throwable) {
                        }
                    },
                    maxDurationMs,
                    TimeUnit.MILLISECONDS,
                )
            } catch (_: Throwable) {
            }
        }
        return streamId != 0
    }

    fun playCoin() = playToneSeq(listOf(880f to 0.06f, 1320f to 0.11f), 0.24f)

    fun playHorn() {
        val played = playGoogleClip("air_horn", volume = 0.65f, rate = 1.05f, minCooldownMs = 420L, maxDurationMs = 750L)
        if (!played) {
            playDualTone(392f, 494f, 0.26f, 0.22f)
        }
    }

    fun playBikeBell() = playToneSeq(listOf(1560f to 0.07f, 2340f to 0.09f, 1560f to 0.07f), 0.22f)

    fun playSwitchHero() = playSweep(280f, 640f, 0.18f, 0.18f)

    fun playEnterCar() {
        val doorOk = playGoogleClip("car_door", volume = 0.78f, rate = 1.0f, minCooldownMs = 260L, maxDurationMs = 650L)
        playGoogleClip("car_start", volume = 0.48f, rate = 1.05f, minCooldownMs = 950L, maxDurationMs = 1450L)
        if (!doorOk) {
            playSweep(140f, 260f, 0.16f, 0.2f)
        }
    }

    fun playJump() = playSweep(220f, 520f, 0.14f, 0.16f)

    fun playLand() = submit {
        val dur = 0.13f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 28f)
            phase += 2.0 * PI * (115f - 68f * (t / dur)) / sampleRate
            val noise = (rng.nextFloat() * 2f - 1f) * 0.35f * exp(-t * 42f)
            val s = (sin(phase) * 0.72 + noise) * env * 0.24
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playBump() {
        playGoogleClip("crash_metal", volume = 0.62f, rate = 1.05f + rng.nextFloat() * 0.12f, minCooldownMs = 280L, maxDurationMs = 750L)
        playSweep(130f, 52f, 0.12f, 0.25f)
    }

    fun playStep(onSnow: Boolean = true, sprinting: Boolean = false) {
        val now = System.currentTimeMillis()
        val minGap = if (sprinting) 210L else 300L
        if (now - lastStepMs.get() < minGap) return
        lastStepMs.set(now)
        if (!onSnow) {
            playGoogleClip(
                "foley_step",
                volume = if (sprinting) 0.38f else 0.26f,
                rate = if (sprinting) 1.24f else 1.0f,
                minCooldownMs = 190L,
                maxDurationMs = 260L,
            )
        }
        submit {
            val dur = if (onSnow) 0.095f else 0.075f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var last = 0f
            val vol = if (sprinting) 0.17 else 0.12
            for (i in 0 until count) {
                val p = i.toFloat() / count
                val t = i.toFloat() / sampleRate
                val env = (p / 0.12f).coerceIn(0f, 1f) * exp(-t * (if (onSnow) 24f else 34f))
                val white = rng.nextFloat() * 2f - 1f
                val crunch = if (onSnow) {
                    (white - last * 0.55f) * 0.72f
                } else {
                    (white - last * 0.80f) * 0.26f
                }
                last = white
                val thudFreq = if (onSnow) 78.0 else 135.0
                val thud = sin(2.0 * PI * thudFreq * t) * 0.52 * exp(-t * 36f)
                val s = (crunch + thud) * env * vol
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playIceGlide() {
        val now = System.currentTimeMillis()
        if (now - lastStepMs.get() < 260L) return
        lastStepMs.set(now)
        submit {
            val dur = 0.16f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var last = 0f
            for (i in 0 until count) {
                val p = i.toFloat() / count
                val white = rng.nextFloat() * 2f - 1f
                val hp = white - last * 0.88f
                last = white
                val env = sin(PI * p).toFloat()
                val s = hp * env * 0.11
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playEnginePurr(speedRatio: Float, isSport: Boolean = false, isHeavy: Boolean = false) {
        val now = System.currentTimeMillis()
        if (now - lastEngineMs.get() < 220L) return
        lastEngineMs.set(now)
        submit {
            val r = speedRatio.coerceIn(0.05f, 1f)
            val dur = 0.24f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            val baseFreq = when {
                isHeavy -> 44f + r * 54f
                isSport -> 64f + r * 118f
                else -> 52f + r * 84f
            }
            var ph = 0.0
            for (i in 0 until count) {
                val p = i.toFloat() / count
                ph += 2.0 * PI * baseFreq / sampleRate
                val env = sin(PI * p).toFloat()
                val eng = sin(ph) * 0.62 + sin(ph * 2.0) * 0.28 + sin(ph * 3.0) * (if (isSport) 0.18 else 0.08)
                val s = eng * env * (0.065 + r * 0.055)
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playTireScreech() = submit {
        val dur = 0.22f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var ph = 0.0
        for (i in 0 until count) {
            val p = i.toFloat() / count
            ph += 2.0 * PI * (920f + sin(p * 18.0).toFloat() * 65f) / sampleRate
            val env = sin(PI * p).toFloat()
            val hiss = (rng.nextFloat() * 2f - 1f) * 0.25f
            val s = (sin(ph) * 0.42 + hiss) * env * 0.14
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playPunch() {
        playGoogleClip("impact_stone", volume = 0.46f, rate = 1.2f, minCooldownMs = 150L, maxDurationMs = 240L)
        playSweep(190f, 60f, 0.11f, 0.3f)
    }

    fun playCarHit() {
        playGoogleClip("crash_metal", volume = 0.62f, rate = 1.18f + rng.nextFloat() * 0.18f, minCooldownMs = 140L, maxDurationMs = 360L)
        submit {
            val dur = 0.16f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var ph = 0.0
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                ph += 2.0 * PI * (155f * exp(-t * 14f) + 58f) / sampleRate
                val env = exp(-t * 20f)
                val clank = (sin(ph) * 0.68 + sin(ph * 2.9) * 0.25 + (rng.nextFloat() * 2f - 1f) * 0.32) * env * 0.34
                pcm[i] = (clank * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playGolfSwing() = submit {
        val dur = 0.19f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var ph = 0.0
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val t = i.toFloat() / sampleRate
            // Sharp metallic whoosh then club ping
            val whoosh = (rng.nextFloat() * 2f - 1f) * sin(PI * p).toFloat() * 0.22f
            val pingEnv = if (p > 0.35f) exp(-(t - 0.066f) * 26f) else 0f
            ph += 2.0 * PI * 940.0 / sampleRate
            val ping = (sin(ph) * 0.55 + sin(ph * 1.9) * 0.30) * pingEnv * 0.30
            val s = (whoosh + ping).toDouble()
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playTrainGrab() = playToneSeq(listOf(220f to 0.05f, 340f to 0.08f), 0.22f)

    fun playWheelie() = playToneSeq(listOf(520f to 0.05f, 780f to 0.08f), 0.16f)

    fun playNitro() = playSweep(240f, 760f, 0.22f, 0.15f)

    fun playSirenChirp() {
        val ok = playGoogleClip("ambulance_siren", volume = 0.44f, rate = 1.15f, minCooldownMs = 950L, maxDurationMs = 750L)
        if (!ok) {
            playToneSeq(listOf(680f to 0.09f, 920f to 0.09f), 0.12f)
        }
    }

    fun playCurfewAlarm() {
        playGoogleClip("alarm_curfew", volume = 0.72f, rate = 0.92f, minCooldownMs = 1500L, maxDurationMs = 1800L)
        playToneSeq(
            listOf(440f to 0.12f, 587.33f to 0.12f, 392f to 0.20f),
            0.20f,
        )
    }

    fun playMissionComplete() = playToneSeq(
        listOf(523.25f to 0.1f, 659.25f to 0.1f, 783.99f to 0.12f, 1046.5f to 0.25f),
        0.24f,
    )

    fun playUpgrade() = playToneSeq(listOf(440f to 0.08f, 587f to 0.08f, 880f to 0.16f), 0.22f)

    fun playGunshot() {
        val googleOk = playGoogleClip(
            "gun_close",
            volume = 0.72f,
            rate = 0.95f + rng.nextFloat() * 0.16f,
            minCooldownMs = 100L,
            maxDurationMs = 450L,
        )
        submit {
            val dur = 0.11f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var phase = 0.0
            val gain = if (googleOk) 0.18 else 0.34
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 36f)
                phase += 2.0 * PI * (340f - 260f * (t / dur)) / sampleRate
                val noise = (rng.nextFloat() * 2f - 1f) * 0.72f
                val body = sin(phase) * 0.52
                val s = (noise + body) * env * gain
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playAlarm() {
        playGoogleClip("siren_approach", volume = 0.65f, rate = 1.0f, minCooldownMs = 1200L, maxDurationMs = 1800L)
        playToneSeq(listOf(980f to 0.11f, 640f to 0.11f, 980f to 0.11f), 0.18f)
    }

    fun playYellowAlertChime() {
        playGoogleClip("alarm_yellow", volume = 0.68f, rate = 1.0f, minCooldownMs = 1500L, maxDurationMs = 1500L)
        playToneSeq(
            listOf(587.33f to 0.16f, 440f to 0.16f, 587.33f to 0.22f),
            0.18f,
        )
    }

    fun playRedAlertSiren() {
        playGoogleClip("alarm_red", volume = 0.72f, rate = 0.94f, minCooldownMs = 1500L, maxDurationMs = 2400L)
        playGoogleClip("siren_distant", volume = 0.55f, rate = 0.90f, minCooldownMs = 1500L, maxDurationMs = 2400L)
        submit {
            val dur = 1.15f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toFloat() / dur
                val freq = 420f + sin(t * PI * 3.0).toFloat() * 195f
                phase += 2.0 * PI * freq / sampleRate
                val env = (t / 0.08f).coerceIn(0f, 1f) * ((1f - t) / 0.14f).coerceIn(0f, 1f)
                val s = (sin(phase) * 0.72 + sin(phase * 2.0) * 0.18) * env * 0.22
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playAlertClearChime() = playToneSeq(
        listOf(440f to 0.14f, 554.37f to 0.14f, 659.25f to 0.24f),
        0.16f,
    )

    /**
     * Unmistakable Shahed 2-stroke moped-engine drone buzz heard during Yellow Alert.
     */
    fun playShahedBuzz() {
        val now = System.currentTimeMillis()
        if (now - lastSkySfxMs.get() < 950L) return
        lastSkySfxMs.set(now)
        submit {
            val dur = 0.72f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val p = i.toFloat() / count
                val t = i.toFloat() / sampleRate
                val env = (p / 0.12f).coerceIn(0f, 1f) * ((1f - p) / 0.22f).coerceIn(0f, 1f)
                val freq = 76f + sin(p * PI).toFloat() * 14f
                phase += 2.0 * PI * freq / sampleRate
                val flutter = 0.68 + 0.32 * sin(2.0 * PI * 21.0 * t)
                val buzz = sin(phase) * 0.45 + sin(phase * 2.0) * 0.34 + sin(phase * 3.0) * 0.22 +
                    (rng.nextFloat() * 2f - 1f) * 0.08f
                val s = buzz * flutter * env * 0.22
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    /**
     * Supersonic cruise/ballistic missile flyover jet roar heard during Red Alert.
     */
    fun playMissileRoar() {
        val now = System.currentTimeMillis()
        if (now - lastSkySfxMs.get() < 950L) return
        lastSkySfxMs.set(now)
        submit {
            val dur = 0.80f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var phase = 0.0
            var last = 0f
            for (i in 0 until count) {
                val p = i.toFloat() / count
                val env = (p / 0.14f).coerceIn(0f, 1f) * ((1f - p) / 0.26f).coerceIn(0f, 1f)
                val doppler = 540f - 390f * p
                phase += 2.0 * PI * doppler / sampleRate
                val white = rng.nextFloat() * 2f - 1f
                val jetNoise = (white + last) * 0.36f
                last = white
                val sub = sin(phase * 0.18) * 0.38
                val whistle = sin(phase) * 0.34
                val s = (jetNoise + sub + whistle) * env * 0.24
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playPatriotRadarPing() = playToneSeq(listOf(1480f to 0.045f, 1980f to 0.075f), 0.16f)

    /**
     * ППО surface-to-air interceptor missile launch sound.
     */
    fun playAirDefenseLaunch() {
        playGoogleClip("gun_auto", volume = 0.38f, rate = 0.72f, minCooldownMs = 350L, maxDurationMs = 360L)
        submit {
            val dur = 0.42f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val p = i.toFloat() / count
                val t = i.toFloat() / sampleRate
                phase += 2.0 * PI * (185f + 860f * p) / sampleRate
                val env = (1f - p * 0.45f) * (1f - exp(-t * 95f))
                val whoosh = (rng.nextFloat() * 2f - 1f) * 0.52f * exp(-t * 4.2f)
                val s = (sin(phase) * 0.46 + whoosh) * env * 0.26
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    /**
     * Massive multi-layered ППО detonation boom when shooting down a Shahed or ballistic missile:
     * triggers verified Google Sounds explosion clips layered with deep PCM sub-bass shockwave.
     */
    fun playSkyInterceptBoom(isMissile: Boolean = false) {
        val rate = if (isMissile) 0.82f else 0.96f
        playGoogleClip("big_explosion", volume = 1.0f, rate = rate, minCooldownMs = 240L, maxDurationMs = 3200L, priority = 3)
        playGoogleClip("explosion_cut", volume = 0.92f, rate = rate + 0.08f, minCooldownMs = 240L, maxDurationMs = 1800L, priority = 3)
        if (isMissile) {
            playGoogleClip("storm_boom", volume = 0.68f, rate = 0.85f, minCooldownMs = 600L, maxDurationMs = 2800L, priority = 2)
        }

        submit {
            val dur = if (isMissile) 1.75f else 1.28f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var subPhase = 0.0
            var midPhase = 0.0
            var lpNoise = 0f
            val peakGain = if (isMissile) 0.72 else 0.56
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                val p = i.toFloat() / count
                // Fast shockwave snap + deep rolling detonation + lingering echo rumble
                val subFreq = (if (isMissile) 84f else 98f) - 58f * p
                subPhase += 2.0 * PI * subFreq / sampleRate
                midPhase += 2.0 * PI * (180f - 135f * p) / sampleRate

                val attack = 1f - exp(-t * 240f)
                val initialSnap = exp(-t * 24f)
                val mainBody = exp(-t * (if (isMissile) 2.6f else 3.4f))
                val echoTail = if (t > 0.35f) exp(-(t - 0.35f) * 2.1f) * 0.42f else 0f

                val white = rng.nextFloat() * 2f - 1f
                lpNoise = lpNoise * 0.76f + white * 0.24f
                val crackle = if (t < 0.28f) white * 0.55f else lpNoise * 0.75f

                val boom = sin(subPhase) * 0.82 * mainBody +
                    sin(midPhase) * 0.44 * initialSnap +
                    crackle * (mainBody * 0.85f + echoTail)

                // Soft limiter tanh-like curve to stay punchy without harsh clipping distortion
                val raw = boom * attack * peakGain
                val limited = raw / (1.0 + kotlin.math.abs(raw) * 0.45)
                pcm[i] = (limited * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    /**
     * Gentle outdoor winter wind gust ambience triggered periodically.
     */
    fun playWinterWindAmbience() {
        val now = System.currentTimeMillis()
        if (now - lastWindMs.get() < 16_000L) return
        lastWindMs.set(now)
        playGoogleClip("winter_wind", volume = 0.22f, rate = 1.0f, minCooldownMs = 15_000L, maxDurationMs = 3600L, priority = 0)
    }

    fun playPickup() = playToneSeq(listOf(660f to 0.06f, 990f to 0.09f), 0.22f)

    fun playRadioClick() = playSweep(520f, 840f, 0.05f, 0.16f)

    fun playBusted() = playToneSeq(listOf(440f to 0.14f, 349f to 0.16f, 261f to 0.28f), 0.24f)

    fun playWasted() = playToneSeq(listOf(330f to 0.18f, 247f to 0.18f, 165f to 0.34f), 0.26f)

    fun playMeow() = playToneSeq(listOf(720f to 0.08f, 940f to 0.11f, 680f to 0.14f), 0.22f)

    fun playPhoneBeep(freq: Float = 860f) = playToneSeq(listOf(freq to 0.06f), 0.18f)

    fun playPhoneDial() = playToneSeq(listOf(440f to 0.12f, 440f to 0.12f), 0.18f)

    fun playCameraShutter() = submit {
        val dur = 0.085f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val click1 = if (i < count / 3) (rng.nextFloat() * 2f - 1f) * exp(-t * 85f) * 0.45f else 0f
            val click2 = if (i > count / 2) (rng.nextFloat() * 2f - 1f) * exp(-(t - dur * 0.5f) * 95f) * 0.35f else 0f
            val mech = sin(2.0 * PI * 1450.0 * t) * exp(-t * 60f) * 0.18
            val s = (click1 + click2 + mech) * 0.35
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playChargeDing() = playToneSeq(listOf(783.99f to 0.07f, 1046.5f to 0.12f, 1318.5f to 0.16f), 0.22f)

    fun playCashRegister() = playToneSeq(listOf(987f to 0.06f, 1318f to 0.12f, 1568f to 0.14f), 0.22f)

    fun playTankCannon() {
        playGoogleClip("explosion_cut", volume = 0.85f, rate = 0.9f, minCooldownMs = 260L, maxDurationMs = 1400L, priority = 2)
        submit {
            val dur = 0.46f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var phase = 0.0
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 8.5f)
                phase += 2.0 * PI * (128f - 88f * (t / dur)) / sampleRate
                val boom = sin(phase) * 0.78
                val blast = (rng.nextFloat() * 2f - 1f) * 0.52f * exp(-t * 14f)
                val s = (boom + blast) * env * 0.48
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playDoorOpen() = playSweep(180f, 320f, 0.12f, 0.18f)

    fun playSnowballThrow() = submit {
        val dur = 0.14f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var last = 0f
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val env = sin(PI * p).toFloat()
            val white = rng.nextFloat() * 2f - 1f
            val air = (white - last * 0.65f) * 0.52f
            last = white
            val whoosh = sin(2.0 * PI * (320f + 240f * p) * (i.toFloat() / sampleRate)) * 0.25
            val s = (air + whoosh) * env * 0.20
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playSnowballSplash() {
        playGoogleClip("impact_stone", volume = 0.34f, rate = 1.45f, minCooldownMs = 110L, maxDurationMs = 160L)
        submit {
            val dur = 0.13f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var last = 0f
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                val env = exp(-t * 28f)
                val white = rng.nextFloat() * 2f - 1f
                val crunch = (white - last * 0.45f) * 0.72f
                last = white
                val pop = sin(2.0 * PI * 190.0 * t) * 0.32 * exp(-t * 42f)
                val s = (crunch + pop) * env * 0.22
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playFireworkLaunch() = submit {
        val dur = 0.48f
        val count = (dur * sampleRate).toInt()
        val pcm = ShortArray(count)
        var phase = 0.0
        var last = 0f
        for (i in 0 until count) {
            val p = i.toFloat() / count
            val freq = 420f + 1380f * p * p
            phase += 2.0 * PI * freq / sampleRate
            val env = sin(PI * p).toFloat()
            val white = rng.nextFloat() * 2f - 1f
            val fizz = (white - last * 0.75f) * 0.34f
            last = white
            val s = (sin(phase) * 0.48 + fizz) * env * 0.24
            pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        writePcm(pcm)
    }

    fun playFireworkBurst() {
        playGoogleClip("explosion_cut", volume = 0.48f, rate = 1.28f + rng.nextFloat() * 0.14f, minCooldownMs = 150L, maxDurationMs = 520L)
        submit {
            val dur = 0.56f
            val count = (dur * sampleRate).toInt()
            val pcm = ShortArray(count)
            var last = 0f
            for (i in 0 until count) {
                val t = i.toFloat() / sampleRate
                val thump = sin(2.0 * PI * (125.0 - 70.0 * (t / dur)) * t) * exp(-t * 14f) * 0.55
                val white = rng.nextFloat() * 2f - 1f
                val hp = white - last * 0.82f
                last = white
                val sparkleGate = if (rng.nextFloat() > 0.94f) 1.5f else 0.35f
                val crackle = hp * sparkleGate * exp(-t * 4.5f) * 0.55f
                val s = (thump + crackle) * 0.32
                pcm[i] = (s * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
            }
            writePcm(pcm)
        }
    }

    fun playGiftUnwrap() = playToneSeq(
        listOf(587.33f to 0.07f, 783.99f to 0.07f, 987.77f to 0.08f, 1174.66f to 0.18f),
        0.24f,
    )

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
        if (activeTracks.get() >= 6) return
        activeTracks.incrementAndGet()
        try {
            executor.execute {
                try {
                    if (!released.get()) block()
                } catch (_: Throwable) {
                } finally {
                    activeTracks.decrementAndGet()
                }
            }
        } catch (_: RejectedExecutionException) {
            activeTracks.decrementAndGet()
        } catch (_: Throwable) {
            activeTracks.decrementAndGet()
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
            soundPool?.release()
            soundPool = null
            loadedSampleIds.clear()
            googleSoundIds.clear()
        } catch (_: Throwable) {
        }
        try {
            googleDownloadExecutor.shutdownNow()
        } catch (_: Throwable) {
        }
        try {
            streamStopScheduler.shutdownNow()
        } catch (_: Throwable) {
        }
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
