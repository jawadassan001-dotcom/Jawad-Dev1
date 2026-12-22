package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MessageRole {
    USER,
    JARVIS,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageRole =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class MemoryCategory(val label: String) {
    PREFERENCE("Preference"),
    NOTE("Note"),
    CONTACT("Contact"),
    FACT("Fact");

    companion object {
        fun fromRaw(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

enum class TtsMode(val label: String) {
    AUTO("Auto (ElevenLabs → System)"),
    ELEVENLABS("ElevenLabs Neural"),
    SYSTEM("Device TTS");

    companion object {
        fun fromRaw(raw: String?): TtsMode =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class PreferredLanguage(val label: String) {
    AUTO("Auto (EN / اردو / Roman)"),
    ENGLISH("English"),
    URDU("اردو (Urdu)"),
    ROMAN_URDU("Roman Urdu");

    companion object {
        fun fromRaw(raw: String?): PreferredLanguage =
            entries.firstOrNull { it.name == raw } ?: AUTO
    }
}

enum class JarvisCoreState(val statusLabel: String) {
    INITIALIZING("Initializing JARVIS..."),
    READY("Ready"),
    LISTENING("Listening..."),
    THINKING("Processing request..."),
    CONNECTING_AI("Connecting to AI..."),
    GENERATING_VOICE("Generating voice..."),
    SPEAKING("Speaking..."),
    SLEEPING("Standby Mode"),
    ERROR("Connection failed")
}

enum class HudTab(val label: String) {
    HUD("HUD"),
    SYSTEM("System"),
    MEMORY("Memory"),
    SETTINGS("Settings")
}

@Keep
@IgnoreExtraProperties
data class ConversationSession(
    @DocumentId val id: String = "",
    val title: String = "New Session",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val role: String = MessageRole.USER.name,
    val content: String = "",
    val commandTag: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val parsedRole: MessageRole get() = MessageRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val fact: String = "",
    val category: String = MemoryCategory.NOTE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: MemoryCategory get() = MemoryCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class JarvisPreferences(
    val voiceId: String = DEFAULT_VOICE_ID,
    val voiceSpeed: Double = 1.0,
    val voiceStability: Double = 0.5,
    val voiceSimilarityBoost: Double = 0.75,
    val voiceVolume: Double = 0.9,
    val wakeWord: String = "Hey JARVIS",
    val wakeWordEnabled: Boolean = false,
    val autoSpeakEnabled: Boolean = true,
    val ttsMode: String = TtsMode.AUTO.name,
    val locationLabel: String = "Pakistan",
    val preferredLanguage: String = PreferredLanguage.AUTO.name,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedTtsMode: TtsMode get() = TtsMode.fromRaw(ttsMode)
    val parsedLanguage: PreferredLanguage get() = PreferredLanguage.fromRaw(preferredLanguage)

    companion object {
        const val DEFAULT_VOICE_ID = "JBFqnCBsd6RMkjVDRZzb"
    }
}

data class SystemTelemetry(
    val cpuPercent: Int = 12,
    val ramPercent: Int = 34,
    val ramUsedGb: Float = 2.4f,
    val ramTotalGb: Float = 8.0f,
    val storagePercent: Int = 48,
    val storageUsedGb: Float = 54.0f,
    val storageTotalGb: Float = 128.0f,
    val networkConnected: Boolean = true,
    val networkType: String = "WIFI",
    val downloadMbps: Float = 0.0f,
    val uploadMbps: Float = 0.0f,
    val temperatureCelsius: Float = 32.0f,
    val batteryPercent: Int = 100,
    val batteryCharging: Boolean = false,
    val fanLoadPercent: Int = 24,
    val cpuHistory: List<Float> = listOf(12f, 15f, 18f, 14f, 22f, 19f, 25f, 21f, 28f, 24f, 20f, 16f)
)

data class PendingConfirmation(
    val title: String,
    val description: String,
    val actionLabel: String,
    val onConfirm: () -> Unit
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
