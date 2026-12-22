package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import com.example.data.model.PreferredLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "SpeechInputManager"

class SpeechInputManager(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onErrorMessage: (String, Boolean) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var recognizer: SpeechRecognizer? = null
    private var activeWakeMode = false
    private var wakeWordPhrase = "hey jarvis"
    private var lastLanguageTag = "en-US"
    private var maxRmsObserved = 0f
    private var receivedAnySpeech = false
    private var pendingStartRunnable: Runnable? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun buildVoiceDialogIntent(preferredLanguage: PreferredLanguage): Intent {
        val langTag = resolveLanguageTag(preferredLanguage)
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, langTag)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to JARVIS...")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }

    fun startListening(
        wakeMode: Boolean = false,
        wakePhrase: String = "Hey JARVIS",
        preferredLanguage: PreferredLanguage = PreferredLanguage.AUTO,
        delayMs: Long = 220L
    ) {
        activeWakeMode = wakeMode
        wakeWordPhrase = wakePhrase.trim().lowercase(Locale.ROOT).ifEmpty { "hey jarvis" }
        lastLanguageTag = resolveLanguageTag(preferredLanguage)

        pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
        val startTask = Runnable { startListeningInternal() }
        pendingStartRunnable = startTask
        // Brief delay lets MediaPlayer/TTS release audio focus before opening the mic stream.
        mainHandler.postDelayed(startTask, delayMs)
    }

    private fun startListeningInternal() {
        if (!isAvailable) {
            onErrorMessage("Speech service unavailable. Tap Voice Popup or type below.", true)
            return
        }
        if (audioManager?.isMicrophoneMute == true) {
            onErrorMessage("Device microphone is muted. Unmute and try again, Sir.", false)
            return
        }
        try {
            recreateRecognizer()
            maxRmsObserved = 0f
            receivedAnySpeech = false
            _partialTranscript.value = ""
            _isListening.value = true

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lastLanguageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, lastLanguageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2200L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            }
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start listening", e)
            _isListening.value = false
            onErrorMessage("Could not start microphone listener. Try Voice Popup.", true)
        }
    }

    private fun recreateRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext).also {
            it.setRecognitionListener(listener)
        }
    }

    private fun resolveLanguageTag(preferred: PreferredLanguage): String = when (preferred) {
        PreferredLanguage.ENGLISH -> "en-US"
        PreferredLanguage.URDU -> "ur-PK"
        PreferredLanguage.ROMAN_URDU -> "en-PK"
        PreferredLanguage.AUTO -> Locale.getDefault().toLanguageTag().ifBlank { "en-US" }
    }

    fun stopListening() {
        activeWakeMode = false
        pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
        mainHandler.post {
            runCatching { recognizer?.stopListening() }
            runCatching { recognizer?.cancel() }
            _isListening.value = false
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
        }
    }

    fun destroy() {
        activeWakeMode = false
        pendingStartRunnable?.let { mainHandler.removeCallbacks(it) }
        mainHandler.post {
            runCatching { recognizer?.destroy() }
            recognizer = null
            _isListening.value = false
            _rmsLevel.value = 0f
        }
    }

    private fun handleWakePhrase(spoken: String): String? {
        val lower = spoken.lowercase(Locale.ROOT)
        val idx = lower.indexOf(wakeWordPhrase)
        if (idx < 0) {
            val jarvisIdx = lower.indexOf("jarvis")
            if (jarvisIdx < 0) return null
            val remainder = spoken.substring(jarvisIdx + "jarvis".length).trim(' ', ',', '.', '!')
            return remainder.ifEmpty { "Hello JARVIS" }
        }
        val remainder = spoken.substring(idx + wakeWordPhrase.length).trim(' ', ',', '.', '!')
        return remainder.ifEmpty { "Hello JARVIS" }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _isListening.value = true
            _partialTranscript.value = "Listening ($lastLanguageTag)..."
        }

        override fun onBeginningOfSpeech() {
            receivedAnySpeech = true
        }

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 10f).coerceIn(0f, 1f)
            _rmsLevel.value = normalized
            if (normalized > maxRmsObserved) {
                maxRmsObserved = normalized
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _rmsLevel.value = 0f
        }

        override fun onError(error: Int) {
            _isListening.value = false
            _rmsLevel.value = 0f
            _partialTranscript.value = ""
            // Always destroy after error so the next listen gets a clean binder connection.
            runCatching { recognizer?.destroy() }
            recognizer = null

            if (activeWakeMode && (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) {
                mainHandler.postDelayed({
                    if (activeWakeMode) {
                        startListening(
                            wakeMode = true,
                            wakePhrase = wakeWordPhrase,
                            preferredLanguage = PreferredLanguage.AUTO,
                            delayMs = 300L
                        )
                    }
                }, 450L)
                return
            }

            val noMicAudio = !receivedAnySpeech && maxRmsObserved < 0.08f
            val (msg, offerPopupFallback) = when (error) {
                SpeechRecognizer.ERROR_AUDIO ->
                    "Mic audio unavailable. Try Voice Popup or install on phone." to true
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Microphone permission required." to false
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Speech network unavailable. Check internet connection." to true
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    if (noMicAudio) {
                        "No mic audio received (preview emulator has no live mic). Type, use keyboard mic, or tap Voice Popup on phone." to true
                    } else {
                        "Speech not recognized. Speak clearly or try Voice Popup." to true
                    }
                }
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                    "Voice engine busy. Tap mic again in a moment." to false
                else ->
                    "Voice error ($error). Try Voice Popup or text input." to true
            }
            if (error != SpeechRecognizer.ERROR_CLIENT) {
                Log.w(TAG, "SpeechRecognizer error=$error maxRms=$maxRmsObserved spoke=$receivedAnySpeech")
                onErrorMessage(msg, offerPopupFallback)
            }
        }

        override fun onResults(results: Bundle?) {
            _isListening.value = false
            _rmsLevel.value = 0f
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            _partialTranscript.value = ""
            if (text.isNotEmpty()) {
                if (activeWakeMode) {
                    val extracted = handleWakePhrase(text)
                    if (extracted != null) {
                        activeWakeMode = false
                        onResult(extracted)
                    } else {
                        mainHandler.postDelayed({
                            if (activeWakeMode) {
                                startListening(wakeMode = true, wakePhrase = wakeWordPhrase, delayMs = 250L)
                            }
                        }, 300L)
                    }
                } else {
                    onResult(text)
                }
            } else {
                onErrorMessage("No speech detected. Try again or use Voice Popup.", true)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                receivedAnySpeech = true
                _partialTranscript.value = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }
}
