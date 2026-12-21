package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.R
import com.example.game.CoreData
import com.example.game.SettingsState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Plays Tiderealms' real bundled .ogg soundtrack tracks matched to gameplay mood pools:
 * menu/camp -> harbor_groove / emerald_shores
 * day -> emerald_shores / sunset_funk
 * night -> moonlit_reef
 * sea -> cold_middle
 * boss -> bell_tolls_for_thee
 */
class MusicManager(private val context: Context) {
    private var player: MediaPlayer? = null
    private var currentResId: Int = 0
    private var enabled: Boolean = true
    private var volume: Float = 0.45f

    fun updateSettings(s: SettingsState) {
        enabled = s.music
        volume = s.musicVolume.coerceIn(0f, 1f)
        if (!enabled) {
            player?.let { if (it.isPlaying) it.pause() }
        } else {
            player?.setVolume(volume, volume)
            player?.let { if (!it.isPlaying) runCatching { it.start() } }
        }
    }

    fun playMood(mood: String) {
        val targetRes = when (mood) {
            "menu" -> R.raw.harbor_groove
            "boss" -> R.raw.bell_tolls_for_thee
            "sea" -> R.raw.cold_middle
            "night" -> R.raw.moonlit_reef
            "funk" -> R.raw.sunset_funk
            else -> R.raw.emerald_shores
        }
        if (targetRes == currentResId && player != null) {
            if (enabled && player?.isPlaying == false) runCatching { player?.start() }
            return
        }
        release()
        currentResId = targetRes
        if (!enabled) return
        runCatching {
            player = MediaPlayer.create(context, targetRes)?.apply {
                isLooping = true
                setVolume(volume, volume)
                start()
            }
        }
    }

    fun pause() {
        runCatching { if (player?.isPlaying == true) player?.pause() }
    }

    fun resume() {
        if (enabled && currentResId != 0) {
            if (player == null) playMood("day")
            else runCatching { player?.start() }
        }
    }

    fun release() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }
}

/**
 * Zero-asset procedural retro chiptune SFX synthesizer running off the UI thread.
 */
class SfxEngine {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    @Volatile var enabled: Boolean = true
    @Volatile var volume: Float = 0.75f

    fun play(kind: String) {
        if (!enabled || volume <= 0.01f) return
        scope.launch {
            val (fStart, fEnd, durMs, wave) = when (kind) {
                "hit" -> Tone(240f, 110f, 80, 1)
                "mine" -> Tone(520f, 260f, 75, 2)
                "coin", "pickup" -> Tone(660f, 1040f, 95, 0)
                "buy" -> Tone(520f, 880f, 120, 0)
                "level", "quest" -> Tone(440f, 880f, 240, 0)
                "dash" -> Tone(420f, 160f, 90, 2)
                "heal" -> Tone(380f, 720f, 150, 0)
                "hurt" -> Tone(180f, 80f, 140, 1)
                "boss" -> Tone(140f, 62f, 340, 1)
                "splash" -> Tone(320f, 190f, 100, 2)
                "click" -> Tone(700f, 520f, 45, 0)
                else -> Tone(480f, 360f, 70, 0)
            }
            playTone(fStart, fEnd, durMs, wave, volume * 0.25f)
        }
    }

    private data class Tone(val fStart: Float, val fEnd: Float, val durMs: Int, val wave: Int)

    private fun playTone(fStart: Float, fEnd: Float, durMs: Int, wave: Int, gain: Float) {
        val sampleRate = 22050
        val count = (sampleRate * durMs) / 1000
        if (count <= 0) return
        val pcm = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val t = i.toFloat() / count
            val freq = fStart + (fEnd - fStart) * t
            phase += 2.0 * PI * freq / sampleRate
            val env = exp((-t * 4.0).toDouble()).toFloat() * (1f - t * 0.35f)
            val raw = when (wave) {
                1 -> if (sin(phase) >= 0.0) 1.0 else -1.0 // square
                2 -> ((phase / PI) % 2.0) - 1.0 // saw
                else -> sin(phase) // sine
            }
            pcm[i] = (raw * env * gain * Short.MAX_VALUE).toInt().coerceIn(-32767, 32767).toShort()
        }
        runCatching {
            val track = AudioTrack.Builder()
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
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            Thread.sleep(durMs.toLong() + 30L)
            track.release()
        }
    }
}

/**
 * Embedded on-device offline TextToSpeech engine for NPCs and cutscenes.
 * Disabled at launch by default; only activates when explicitly enabled in Settings.
 */
class OfflineVoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ready: Boolean = false
    private var initializing: Boolean = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _availableOffline = MutableStateFlow(false)
    val availableOffline: StateFlow<Boolean> = _availableOffline.asStateFlow()

    private var enabled: Boolean = false
    private var offlineOnly: Boolean = true
    private var baseRate: Float = 1.0f
    private var pitchOffset: Float = 0.0f

    fun applySettings(s: SettingsState) {
        enabled = s.ttsEnabled
        offlineOnly = s.ttsOfflineOnly
        baseRate = s.ttsRate.coerceIn(0.6f, 1.6f)
        pitchOffset = s.ttsPitchOffset.coerceIn(-0.35f, 0.35f)
        if (enabled && !ready && !initializing) {
            initEngine()
        } else if (!enabled) {
            stop()
        }
    }

    private fun initEngine() {
        initializing = true
        runCatching {
            tts = TextToSpeech(appContext) { status ->
                initializing = false
                ready = (status == TextToSpeech.SUCCESS)
                if (ready) {
                    val engine = tts ?: return@TextToSpeech
                    engine.language = Locale.US
                    val offlineVoice = engine.voices?.firstOrNull { v ->
                        !v.isNetworkConnectionRequired && v.locale.language == Locale.getDefault().language
                    } ?: engine.voices?.firstOrNull { v -> !v.isNetworkConnectionRequired }
                    if (offlineVoice != null) {
                        _availableOffline.value = true
                        if (offlineOnly) engine.voice = offlineVoice
                    } else {
                        _availableOffline.value = false
                    }
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) { _isSpeaking.value = true }
                        override fun onDone(utteranceId: String?) { _isSpeaking.value = false }
                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) { _isSpeaking.value = false }
                    })
                }
            }
        }.onFailure {
            initializing = false
            ready = false
        }
    }

    fun speak(speaker: String, text: String, force: Boolean = false) {
        if (!force && !enabled) return
        if (!ready) {
            if (force) initEngine()
            return
        }
        val engine = tts ?: return
        val (spPitch, spRate) = CoreData.speakerVoiceProfile(speaker)
        engine.setPitch((spPitch + pitchOffset).coerceIn(0.55f, 1.65f))
        engine.setSpeechRate((spRate * baseRate).coerceIn(0.6f, 1.8f))
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "tider_${System.currentTimeMillis()}")
    }

    fun stop() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
        ready = false
    }
}
