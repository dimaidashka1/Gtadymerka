package com.example.game

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.speech.tts.TextToSpeech
import android.util.Log
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

enum class VoiceRole(val pitch: Float, val rate: Float) {
    HERO_MALE(0.92f, 1.00f),
    HERO_FEMALE(1.00f, 0.98f),
    BABKA(0.86f, 0.90f),
    AUNT(0.98f, 0.96f),
    SON(1.04f, 1.04f),
    OFFICER(0.90f, 1.00f),
    TEACHER(0.96f, 0.96f),
    CLERK(0.94f, 1.00f),
    ASLBEK(0.88f, 0.98f),
    DISPATCH(0.98f, 0.98f),
}

/**
 * Natural non-squeaky Ukrainian voice acting engine.
 * Streams crisp Ukrainian speech audio from the web when online and automatically
 * falls back to on-device Ukrainian TextToSpeech with natural adult/character pitch.
 */
class UkrainianVoiceEngine {
    private val released = AtomicBoolean(false)
    private val speakToken = AtomicInteger(0)
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "UkrainianVoiceWorker").apply { isDaemon = true }
    }

    @Volatile
    var enabled: Boolean = true

    @Volatile
    private var appContext: Context? = null

    private var tts: TextToSpeech? = null

    @Volatile
    private var ttsReady = false

    private var mediaPlayer: MediaPlayer? = null
    private var lastSpokenText = ""
    private var lastSpokenMs = 0L

    fun attachContext(context: Context) {
        if (released.get() || appContext != null) return
        val app = context.applicationContext ?: return
        appContext = app
        try {
            tts = TextToSpeech(app) { status ->
                if (status == TextToSpeech.SUCCESS && !released.get()) {
                    try {
                        val ukLocale = Locale("uk", "UA")
                        val res = tts?.setLanguage(ukLocale)
                        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                            tts?.language = Locale.getDefault()
                        }
                        ttsReady = true
                    } catch (_: Throwable) {
                    }
                }
            }
        } catch (t: Throwable) {
            Log.w("UkrainianVoice", "TTS init skipped", t)
        }
    }

    fun speak(rawText: String, role: VoiceRole = VoiceRole.HERO_MALE) {
        if (!enabled || released.get()) return
        val clean = rawText.trim().take(180)
        if (clean.isEmpty()) return
        val now = System.currentTimeMillis()
        if (clean == lastSpokenText && now - lastSpokenMs < 2400L) return
        lastSpokenText = clean
        lastSpokenMs = now

        val token = speakToken.incrementAndGet()
        try {
            executor.execute {
                if (released.get() || speakToken.get() != token || !enabled) return@execute
                playWebVoiceLocked(clean, role, token)
            }
        } catch (_: Throwable) {
        }
    }

    fun stop() {
        speakToken.incrementAndGet()
        try {
            executor.execute {
                releasePlayerLocked()
                try {
                    tts?.stop()
                } catch (_: Throwable) {
                }
            }
        } catch (_: Throwable) {
        }
    }

    fun release() {
        if (!released.compareAndSet(false, true)) return
        speakToken.incrementAndGet()
        try {
            executor.execute {
                releasePlayerLocked()
                try {
                    tts?.stop()
                    tts?.shutdown()
                } catch (_: Throwable) {
                }
                tts = null
            }
            executor.shutdown()
        } catch (_: Throwable) {
        }
    }

    private fun playWebVoiceLocked(text: String, role: VoiceRole, token: Int, useBackupEndpoint: Boolean = false) {
        val ctx = appContext ?: return
        releasePlayerLocked()
        try {
            val encoded = URLEncoder.encode(text, "UTF-8")
            val url = if (!useBackupEndpoint) {
                "https://translate.google.com/translate_tts?ie=UTF-8&tl=uk&client=tw-ob&q=$encoded"
            } else {
                "https://translate.googleapis.com/translate_tts?ie=UTF-8&tl=uk&client=gtx&q=$encoded"
            }
            val mp = MediaPlayer()
            mediaPlayer = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setOnPreparedListener { ready ->
                if (released.get() || speakToken.get() != token || mediaPlayer !== ready || !enabled) {
                    return@setOnPreparedListener
                }
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val params = ready.playbackParams
                        // Clamp pitch in natural human register so voice never sounds squeaky
                        params.pitch = role.pitch.coerceIn(0.84f, 1.05f)
                        params.speed = role.rate.coerceIn(0.88f, 1.06f)
                        ready.playbackParams = params
                    }
                    ready.setVolume(1.0f, 1.0f)
                    ready.start()
                } catch (_: Throwable) {
                    speakLocalTtsFallback(text, role)
                }
            }
            mp.setOnCompletionListener { finished ->
                if (mediaPlayer === finished) {
                    releasePlayerLocked()
                }
            }
            mp.setOnErrorListener { errMp, _, _ ->
                if (mediaPlayer === errMp) {
                    releasePlayerLocked()
                }
                if (!released.get() && speakToken.get() == token && enabled) {
                    if (!useBackupEndpoint) {
                        executor.execute {
                            if (!released.get() && speakToken.get() == token && enabled) {
                                playWebVoiceLocked(text, role, token, useBackupEndpoint = true)
                            }
                        }
                    } else {
                        speakLocalTtsFallback(text, role)
                    }
                }
                true
            }
            val headers = mapOf(
                "User-Agent" to "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36",
                "Referer" to "https://translate.google.com/",
            )
            mp.setDataSource(ctx, android.net.Uri.parse(url), headers)
            mp.prepareAsync()
        } catch (_: Throwable) {
            releasePlayerLocked()
            if (!released.get() && speakToken.get() == token && enabled) {
                if (!useBackupEndpoint) {
                    playWebVoiceLocked(text, role, token, useBackupEndpoint = true)
                } else {
                    speakLocalTtsFallback(text, role)
                }
            }
        }
    }

    private fun speakLocalTtsFallback(text: String, role: VoiceRole) {
        val engine = tts
        if (engine == null || !ttsReady || released.get() || !enabled) return
        try {
            engine.setPitch(role.pitch.coerceIn(0.84f, 1.05f))
            engine.setSpeechRate(role.rate.coerceIn(0.88f, 1.06f))
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "dymerka_voice_${System.nanoTime()}")
        } catch (_: Throwable) {
        }
    }

    private fun releasePlayerLocked() {
        val mp = mediaPlayer ?: return
        mediaPlayer = null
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
