package com.example.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.BuildConfig
import com.example.data.model.JarvisPreferences
import com.example.data.model.TtsMode
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.Locale
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val TAG = "JarvisVoiceEngine"

@JsonClass(generateAdapter = true)
data class VoiceSettingsPayload(
    @Json(name = "stability") val stability: Double,
    @Json(name = "similarity_boost") val similarityBoost: Double,
    @Json(name = "speed") val speed: Double
)

@JsonClass(generateAdapter = true)
data class SpeechSynthPayload(
    @Json(name = "text") val text: String,
    @Json(name = "model_id") val modelId: String = "eleven_multilingual_v2",
    @Json(name = "voice_settings") val voiceSettings: VoiceSettingsPayload
)

enum class ActiveTtsEngine(val label: String) {
    ELEVENLABS("ElevenLabs Ready"),
    SYSTEM("System TTS Active"),
    INITIALIZING("Initializing Audio")
}

class JarvisVoiceEngine(private val context: Context) {

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val adapter = moshi.adapter(SpeechSynthPayload::class.java)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var player: MediaPlayer? = null
    private var localTts: TextToSpeech? = null
    private var localReady = false
    private var lastText: String? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeEngine = MutableStateFlow(ActiveTtsEngine.INITIALIZING)
    val activeEngine: StateFlow<ActiveTtsEngine> = _activeEngine.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val isElevenLabsConfigured: Boolean
        get() {
            val key = BuildConfig.ELEVENLABS_API_KEY.trim()
            return key.isNotEmpty() && !key.startsWith("MY_")
        }

    val defaultVoiceId: String
        get() = BuildConfig.ELEVENLABS_VOICE_ID.trim()
            .takeIf { it.isNotEmpty() }
            ?: JarvisPreferences.DEFAULT_VOICE_ID

    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val ttsInitRunnable = Runnable { initLocalTts() }

    init {
        mainHandler.postDelayed(ttsInitRunnable, 600L)
    }

    private fun initLocalTts() {
        if (localTts != null) return
        try {
            localTts = TextToSpeech(context.applicationContext) { code ->
                localReady = code == TextToSpeech.SUCCESS
                if (localReady) {
                    val res = localTts?.setLanguage(Locale.UK)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        localTts?.setLanguage(Locale.US)
                    }
                    localTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) { _isSpeaking.value = true }
                        override fun onDone(id: String?) { _isSpeaking.value = false }
                        @Deprecated("Deprecated")
                        override fun onError(id: String?) { _isSpeaking.value = false }
                    })
                    _activeEngine.value = if (isElevenLabsConfigured) {
                        ActiveTtsEngine.ELEVENLABS
                    } else {
                        ActiveTtsEngine.SYSTEM
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize local TTS", e)
        }
    }

    suspend fun speak(
        text: String,
        prefs: JarvisPreferences,
        onStatusChanged: (String) -> Unit = {}
    ) {
        val cleaned = cleanText(text)
        if (cleaned.isBlank()) return
        lastText = cleaned
        _lastError.value = null
        stopSpeaking()

        val tryRemote = when (prefs.parsedTtsMode) {
            TtsMode.ELEVENLABS -> true
            TtsMode.AUTO -> isElevenLabsConfigured
            TtsMode.SYSTEM -> false
        }

        if (tryRemote) {
            if (!isElevenLabsConfigured) {
                _lastError.value = "Configure ELEVENLABS_API_KEY in AI Studio Secrets."
                speakLocally(cleaned, prefs)
                return
            }
            onStatusChanged("Connecting to ElevenLabs...")
            if (playRemoteSpeech(cleaned, prefs)) {
                _activeEngine.value = ActiveTtsEngine.ELEVENLABS
            } else if (prefs.parsedTtsMode == TtsMode.AUTO) {
                speakLocally(cleaned, prefs)
            }
        } else {
            speakLocally(cleaned, prefs)
        }
    }

    suspend fun replayLast(prefs: JarvisPreferences, onStatusChanged: (String) -> Unit = {}) {
        lastText?.let { speak(it, prefs, onStatusChanged) }
    }

    private suspend fun playRemoteSpeech(text: String, prefs: JarvisPreferences): Boolean =
        withContext(Dispatchers.IO) {
            val voice = prefs.voiceId.trim().ifEmpty { defaultVoiceId }
            val payload = adapter.toJson(
                SpeechSynthPayload(
                    text = text,
                    voiceSettings = VoiceSettingsPayload(
                        stability = prefs.voiceStability.coerceIn(0.0, 1.0),
                        similarityBoost = prefs.voiceSimilarityBoost.coerceIn(0.0, 1.0),
                        speed = prefs.voiceSpeed.coerceIn(0.7, 1.2)
                    )
                )
            )
            val req = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$voice")
                .addHeader("xi-api-key", BuildConfig.ELEVENLABS_API_KEY.trim())
                .addHeader("Accept", "audio/mpeg")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            try {
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        _lastError.value = "ElevenLabs HTTP ${resp.code}"
                        return@withContext false
                    }
                    val audio = resp.body?.bytes()
                    if (audio == null || audio.isEmpty()) {
                        _lastError.value = "Empty audio response."
                        return@withContext false
                    }
                    val mp3 = File(context.cacheDir, "jarvis_reply.mp3")
                    mp3.writeBytes(audio)
                    startPlayer(mp3, prefs.voiceVolume.toFloat().coerceIn(0f, 1f))
                    true
                }
            } catch (e: Exception) {
                Log.e(TAG, "ElevenLabs synthesis error", e)
                _lastError.value = e.localizedMessage ?: "Voice service unavailable."
                false
            }
        }

    private suspend fun startPlayer(file: File, volume: Float) = withContext(Dispatchers.Main) {
        try {
            player?.release()
            player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_ASSISTANT)
                        .build()
                )
                setDataSource(file.absolutePath)
                setVolume(volume, volume)
                setOnCompletionListener {
                    _isSpeaking.value = false
                    it.release()
                    if (player == it) player = null
                }
                setOnErrorListener { mp, _, _ ->
                    _isSpeaking.value = false
                    mp.release()
                    if (player == mp) player = null
                    true
                }
                prepare()
                start()
            }
            _isSpeaking.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Playback error", e)
            _isSpeaking.value = false
            _lastError.value = "Audio playback failed."
        }
    }

    private fun speakLocally(text: String, prefs: JarvisPreferences) {
        if (localTts == null) {
            initLocalTts()
        }
        if (!localReady || localTts == null) return
        val hasArabicScript = text.any { it in '\u0600'..'\u06FF' }
        val locale = if (hasArabicScript) Locale.forLanguageTag("ur-PK") else Locale.UK
        val status = localTts?.setLanguage(locale)
        if (status == TextToSpeech.LANG_MISSING_DATA || status == TextToSpeech.LANG_NOT_SUPPORTED) {
            localTts?.setLanguage(Locale.US)
        }
        localTts?.setSpeechRate(prefs.voiceSpeed.toFloat().coerceIn(0.7f, 1.4f))
        localTts?.setPitch(0.95f)
        val args = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, prefs.voiceVolume.toFloat().coerceIn(0f, 1f))
        }
        _activeEngine.value = ActiveTtsEngine.SYSTEM
        _isSpeaking.value = true
        localTts?.speak(text, TextToSpeech.QUEUE_FLUSH, args, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
        runCatching { localTts?.stop() }
        _isSpeaking.value = false
    }

    fun release() {
        mainHandler.removeCallbacks(ttsInitRunnable)
        stopSpeaking()
        runCatching { localTts?.shutdown() }
        localTts = null
    }

    private fun cleanText(input: String): String =
        input.replace(Regex("```[\\s\\S]*?```"), "Code is shown on your screen.")
            .replace(Regex("[*_`#>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(1200)
}
