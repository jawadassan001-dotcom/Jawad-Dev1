package com.example.viewmodel

import android.app.Application
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.JarvisAiBrain
import com.example.data.model.ChatMessage
import com.example.data.model.ConversationSession
import com.example.data.model.JarvisCoreState
import com.example.data.model.JarvisPreferences
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.data.model.MessageRole
import com.example.data.model.PendingConfirmation
import com.example.data.model.SystemTelemetry
import com.example.data.model.UiState
import com.example.data.repository.JarvisRepository
import com.example.system.CommandOutcome
import com.example.system.JarvisCommandHandler
import com.example.system.SystemTelemetryMonitor
import com.example.voice.ActiveTtsEngine
import com.example.voice.JarvisVoiceEngine
import com.example.voice.SpeechInputManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

private const val TAG = "JarvisViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class JarvisViewModel(
    private val appContext: Application,
    private val repository: JarvisRepository,
    private val aiBrain: JarvisAiBrain = JarvisAiBrain(),
    val voiceEngine: JarvisVoiceEngine = JarvisVoiceEngine(appContext),
    private val telemetryMonitor: SystemTelemetryMonitor = SystemTelemetryMonitor(appContext)
) : ViewModel() {

    private val _coreState = MutableStateFlow(JarvisCoreState.READY)
    val coreState: StateFlow<JarvisCoreState> = _coreState.asStateFlow()

    private val _statusMessage = MutableStateFlow("Ready")
    val statusMessage: StateFlow<String> = _statusMessage.asStateFlow()

    private val _activeDialogTitle = MutableStateFlow("Hello, Sir!")
    val activeDialogTitle: StateFlow<String> = _activeDialogTitle.asStateFlow()

    private val _activeDialogText = MutableStateFlow("How can I help you today?")
    val activeDialogText: StateFlow<String> = _activeDialogText.asStateFlow()

    private val _streamingText = MutableStateFlow("")
    val streamingText: StateFlow<String> = _streamingText.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _micPermissionMissing = MutableStateFlow(false)
    val micPermissionMissing: StateFlow<Boolean> = _micPermissionMissing.asStateFlow()

    private val _showVoicePopupFallback = MutableStateFlow(false)
    val showVoicePopupFallback: StateFlow<Boolean> = _showVoicePopupFallback.asStateFlow()

    val isSpeaking: StateFlow<Boolean> = voiceEngine.isSpeaking
    val activeTtsEngine: StateFlow<ActiveTtsEngine> = voiceEngine.activeEngine
    val ttsLastError: StateFlow<String?> = voiceEngine.lastError
    val isElevenLabsConfigured: Boolean get() = voiceEngine.isElevenLabsConfigured

    private val speechInput = SpeechInputManager(
        context = appContext,
        onResult = { spoken ->
            _showVoicePopupFallback.value = false
            _statusMessage.value = "Processing request..."
            submitPrompt(spoken)
        },
        onErrorMessage = { msg, suggestPopup ->
            _statusMessage.value = msg
            _showVoicePopupFallback.value = suggestPopup
            if (msg.contains("permission", ignoreCase = true)) {
                _micPermissionMissing.value = true
                _coreState.value = JarvisCoreState.ERROR
            } else if (_coreState.value == JarvisCoreState.LISTENING) {
                _coreState.value = JarvisCoreState.READY
            }
        }
    )

    val isListening: StateFlow<Boolean> = speechInput.isListening
    val partialTranscript: StateFlow<String> = speechInput.partialTranscript
    val rmsLevel: StateFlow<Float> = speechInput.rmsLevel

    val telemetry: StateFlow<SystemTelemetry> = telemetryMonitor.observeTelemetry(1600L)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SystemTelemetry())

    val sessionsState: StateFlow<UiState<List<ConversationSession>>> = repository.observeSessions()
        .map<List<ConversationSession>, UiState<List<ConversationSession>>> { sessions ->
            if (_activeSessionId.value == null && sessions.isNotEmpty()) {
                _activeSessionId.value = sessions.first().id
            }
            UiState.Success(sessions)
        }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load sessions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<ChatMessage>>> = _activeSessionId
        .flatMapLatest { sessionId ->
            if (sessionId.isNullOrBlank()) {
                flowOf<UiState<List<ChatMessage>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(sessionId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        emit(UiState.Error((fsError ?: error).message ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val memoriesState: StateFlow<UiState<List<MemoryItem>>> = repository.observeMemories()
        .map<List<MemoryItem>, UiState<List<MemoryItem>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load memories"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val preferences: StateFlow<JarvisPreferences> =
        repository.observePreferences(voiceEngine.defaultVoiceId)
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                emit(JarvisPreferences(voiceId = voiceEngine.defaultVoiceId))
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5000L),
                JarvisPreferences(voiceId = voiceEngine.defaultVoiceId)
            )

    private var activePromptJob: Job? = null

    init {
        viewModelScope.launch {
            isSpeaking.collect { speaking ->
                if (speaking) {
                    _coreState.value = JarvisCoreState.SPEAKING
                    _statusMessage.value = "Speaking..."
                } else if (_coreState.value == JarvisCoreState.SPEAKING || _coreState.value == JarvisCoreState.GENERATING_VOICE) {
                    _coreState.value = JarvisCoreState.READY
                    _statusMessage.value = "Ready"
                }
            }
        }
        viewModelScope.launch {
            isListening.collect { listening ->
                if (listening) {
                    _coreState.value = JarvisCoreState.LISTENING
                    _statusMessage.value = "Listening..."
                } else if (_coreState.value == JarvisCoreState.LISTENING) {
                    _coreState.value = JarvisCoreState.READY
                    _statusMessage.value = "Ready"
                }
            }
        }
    }

    fun selectSession(sessionId: String) {
        _activeSessionId.value = sessionId
        _errorBanner.value = null
    }

    fun startNewSession() {
        viewModelScope.launch {
            val result = repository.createSession("New Session")
            result.onSuccess { id ->
                _activeSessionId.value = id
                _activeDialogTitle.value = "Hello, Sir!"
                _activeDialogText.value = "New channel initialized. How may I assist you?"
                _statusMessage.value = "Ready"
                _coreState.value = JarvisCoreState.READY
            }.onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Unable to create session."
            }
        }
    }

    fun deleteSession(sessionId: String) {
        _pendingConfirmation.value = PendingConfirmation(
            title = "Delete Conversation?",
            description = "This will permanently remove this session and its messages from cloud memory.",
            actionLabel = "Delete",
            onConfirm = {
                viewModelScope.launch {
                    repository.deleteSession(sessionId).onSuccess {
                        if (_activeSessionId.value == sessionId) {
                            _activeSessionId.value = null
                        }
                    }.onFailure {
                        _errorBanner.value = it.localizedMessage ?: "Failed to delete session."
                    }
                }
            }
        )
    }

    fun requestClearAllHistory() {
        _pendingConfirmation.value = PendingConfirmation(
            title = "Clear All History?",
            description = "Permission required: this permanently deletes all saved JARVIS conversation sessions.",
            actionLabel = "Clear All",
            onConfirm = {
                viewModelScope.launch {
                    repository.clearAllSessions().onSuccess {
                        _activeSessionId.value = null
                        _activeDialogTitle.value = "Memory Purged"
                        _activeDialogText.value = "All conversation archives have been cleared, Sir."
                        speakIfEnabled("All conversation archives have been cleared, Sir.")
                    }.onFailure {
                        _errorBanner.value = it.localizedMessage ?: "Failed to clear history."
                    }
                }
            }
        )
    }

    fun requestShutdown() {
        _pendingConfirmation.value = PendingConfirmation(
            title = "Enter Standby / Shutdown?",
            description = "Confirm to silence audio, pause wake monitoring, and put JARVIS core into standby mode.",
            actionLabel = "Standby",
            onConfirm = {
                enterSleepMode()
            }
        )
    }

    fun dismissConfirmation() {
        _pendingConfirmation.value = null
    }

    fun dismissError() {
        _errorBanner.value = null
        if (_coreState.value == JarvisCoreState.ERROR) {
            _coreState.value = JarvisCoreState.READY
            _statusMessage.value = "Ready"
        }
    }

    fun buildVoiceDialogIntent(): android.content.Intent =
        speechInput.buildVoiceDialogIntent(preferences.value.parsedLanguage)

    fun onMicButtonPressed(hasPermission: Boolean, wakeMode: Boolean = false) {
        if (!hasPermission) {
            _micPermissionMissing.value = true
            _statusMessage.value = "Microphone permission required."
            return
        }
        _micPermissionMissing.value = false
        _showVoicePopupFallback.value = false
        _errorBanner.value = null

        if (isListening.value) {
            speechInput.stopListening()
            _coreState.value = JarvisCoreState.READY
            _statusMessage.value = "Ready"
        } else {
            val wasSpeaking = voiceEngine.isSpeaking.value
            voiceEngine.stopSpeaking()
            speechInput.startListening(
                wakeMode = wakeMode,
                wakePhrase = preferences.value.wakeWord,
                preferredLanguage = preferences.value.parsedLanguage,
                delayMs = if (wasSpeaking) 320L else 120L
            )
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _micPermissionMissing.value = !granted
        if (granted) {
            _statusMessage.value = "Microphone authorized."
            _coreState.value = JarvisCoreState.READY
        } else {
            _statusMessage.value = "Microphone permission required."
            _coreState.value = JarvisCoreState.ERROR
        }
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
        if (_coreState.value == JarvisCoreState.SPEAKING || _coreState.value == JarvisCoreState.GENERATING_VOICE) {
            _coreState.value = JarvisCoreState.READY
            _statusMessage.value = "Ready"
        }
    }

    fun replayLastResponse() {
        viewModelScope.launch {
            _coreState.value = JarvisCoreState.GENERATING_VOICE
            _statusMessage.value = "Generating voice..."
            voiceEngine.replayLast(preferences.value) { status ->
                _statusMessage.value = status
            }
        }
    }

    fun enterSleepMode() {
        voiceEngine.stopSpeaking()
        speechInput.stopListening()
        _coreState.value = JarvisCoreState.SLEEPING
        _statusMessage.value = "Standby Mode"
        _activeDialogTitle.value = "Standby"
        _activeDialogText.value = "Core systems resting. Tap the arc core or mic whenever you need me, Sir."
    }

    fun submitPrompt(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty()) return

        _errorBanner.value = null
        voiceEngine.stopSpeaking()
        if (isListening.value) speechInput.stopListening()

        val prefs = preferences.value
        when (val outcome = JarvisCommandHandler.processCommand(appContext, text, prefs.locationLabel)) {
            is CommandOutcome.StopSpeaking -> {
                stopSpeaking()
                _activeDialogTitle.value = "Audio Halted"
                _activeDialogText.value = "Standing by silently, Sir."
            }
            is CommandOutcome.Sleep -> {
                enterSleepMode()
            }
            is CommandOutcome.RequestClearHistory -> {
                requestClearAllHistory()
            }
            is CommandOutcome.RequestShutdown -> {
                requestShutdown()
            }
            is CommandOutcome.RememberFact -> {
                saveMemoryAndReply(text, outcome.fact)
            }
            is CommandOutcome.Handled -> {
                recordLocalExchange(text, outcome.reply, outcome.tag)
            }
            CommandOutcome.ForwardToAi -> {
                sendToAi(text)
            }
        }
    }

    private fun saveMemoryAndReply(userText: String, fact: String) {
        if (fact.isBlank()) {
            _activeDialogTitle.value = "Clarification Needed"
            _activeDialogText.value = "What detail would you like me to store in memory, Sir?"
            return
        }
        viewModelScope.launch {
            repository.saveMemory(fact, MemoryCategory.FACT)
                .onSuccess {
                    val reply = "Understood, Sir. I have committed that to long-term memory."
                    recordLocalExchange(userText, reply, "MEMORY_SAVED")
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not save memory."
                }
        }
    }

    fun addManualMemory(fact: String, category: MemoryCategory) {
        viewModelScope.launch {
            repository.saveMemory(fact, category).onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to save memory."
            }
        }
    }

    fun removeMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId).onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to delete memory."
            }
        }
    }

    fun savePreferences(updated: JarvisPreferences) {
        viewModelScope.launch {
            repository.savePreferences(updated).onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to save settings."
            }
        }
    }

    private fun recordLocalExchange(userText: String, reply: String, tag: String) {
        _activeDialogTitle.value = "JARVIS"
        _activeDialogText.value = reply
        _streamingText.value = ""
        viewModelScope.launch {
            val sessionId = ensureActiveSession(userText) ?: return@launch
            val currentCount = (messagesState.value as? UiState.Success)?.data?.size?.toLong() ?: 0L
            val titleUpdate = if (currentCount == 0L) userText.take(40) else null
            repository.addMessage(sessionId, MessageRole.USER, userText, tag, titleUpdate, currentCount + 1)
            repository.addMessage(sessionId, MessageRole.JARVIS, reply, tag, null, currentCount + 2)
            speakIfEnabled(reply)
        }
    }

    private fun sendToAi(prompt: String) {
        activePromptJob?.cancel()
        activePromptJob = viewModelScope.launch {
            _coreState.value = JarvisCoreState.CONNECTING_AI
            _statusMessage.value = "Connecting to AI..."
            _activeDialogTitle.value = "Processing..."
            _streamingText.value = ""

            val sessionId = ensureActiveSession(prompt)
            val existingMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
            val memories = (memoriesState.value as? UiState.Success)?.data.orEmpty()
            val nextCount = existingMessages.size.toLong()
            val titleUpdate = if (existingMessages.isEmpty()) prompt.take(42) else null

            if (sessionId != null) {
                repository.addMessage(
                    sessionId = sessionId,
                    role = MessageRole.USER,
                    content = prompt,
                    newSessionTitle = titleUpdate,
                    nextMessageCount = nextCount + 1
                )
            }

            try {
                _coreState.value = JarvisCoreState.THINKING
                _statusMessage.value = "Processing request..."
                val reply = aiBrain.streamReply(
                    prompt = prompt,
                    historyMessages = existingMessages,
                    memories = memories,
                    telemetry = telemetry.value,
                    preferredLanguage = preferences.value.parsedLanguage,
                    locationLabel = preferences.value.locationLabel,
                    onPartialText = { partial ->
                        _streamingText.value = partial
                        _activeDialogTitle.value = "JARVIS"
                        _activeDialogText.value = partial
                    }
                )
                if (reply.isNotBlank()) {
                    _streamingText.value = ""
                    _activeDialogTitle.value = "JARVIS"
                    _activeDialogText.value = reply
                    if (sessionId != null) {
                        repository.addMessage(
                            sessionId = sessionId,
                            role = MessageRole.JARVIS,
                            content = reply,
                            nextMessageCount = nextCount + 2
                        )
                    }
                    speakIfEnabled(reply)
                } else {
                    _coreState.value = JarvisCoreState.ERROR
                    _statusMessage.value = "Empty response from AI."
                    _errorBanner.value = "AI returned an empty response. Please try again."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                _coreState.value = JarvisCoreState.ERROR
                _statusMessage.value = "Connection timed out."
                _errorBanner.value = "AI request timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI generation failed", e)
                _coreState.value = JarvisCoreState.ERROR
                _statusMessage.value = "Connection failed"
                _errorBanner.value = e.localizedMessage ?: "Failed to reach JARVIS AI core."
            }
        }
    }

    private suspend fun ensureActiveSession(firstMessage: String): String? {
        val current = _activeSessionId.value
        if (!current.isNullOrBlank()) return current
        val created = repository.createSession(firstMessage.take(42))
        return created.getOrNull()?.also { _activeSessionId.value = it }
    }

    private fun speakIfEnabled(text: String) {
        if (!preferences.value.autoSpeakEnabled) {
            _coreState.value = JarvisCoreState.READY
            _statusMessage.value = "Ready"
            return
        }
        viewModelScope.launch {
            _coreState.value = JarvisCoreState.GENERATING_VOICE
            _statusMessage.value = "Generating voice..."
            voiceEngine.speak(text, preferences.value) { status ->
                _statusMessage.value = status
            }
            if (!voiceEngine.isSpeaking.value && _coreState.value == JarvisCoreState.GENERATING_VOICE) {
                _coreState.value = JarvisCoreState.READY
                _statusMessage.value = "Ready"
            }
        }
    }

    override fun onCleared() {
        activePromptJob?.cancel()
        speechInput.destroy()
        voiceEngine.release()
        super.onCleared()
    }
}
