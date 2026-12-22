package com.example.ai

import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.MemoryItem
import com.example.data.model.MessageRole
import com.example.data.model.PreferredLanguage
import com.example.data.model.SystemTelemetry
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "JarvisAiBrain"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class JarvisAiBrain {

    private fun buildSystemInstruction(
        memories: List<MemoryItem>,
        telemetry: SystemTelemetry,
        preferredLanguage: PreferredLanguage,
        locationLabel: String
    ): Content {
        val memorySection = if (memories.isEmpty()) {
            "No saved user facts yet."
        } else {
            memories.take(20).joinToString("\n") { "- [${it.category}] ${it.fact}" }
        }
        val languageDirective = when (preferredLanguage) {
            PreferredLanguage.AUTO -> "Match the user's language naturally: reply in English, Urdu script (اردو), or Roman Urdu based on how they address you."
            PreferredLanguage.ENGLISH -> "Respond primarily in crisp British-accented style English."
            PreferredLanguage.URDU -> "Respond in polite, refined Urdu script (اردو)."
            PreferredLanguage.ROMAN_URDU -> "Respond in natural, respectful Roman Urdu."
        }

        return content {
            text(
                """
                You are JARVIS, an advanced futuristic personal AI assistant inspired by Tony Stark's AI.
                Personality: intelligent, calm, composed, subtly witty, confident, respectful, and helpful. Address the user as "Sir" naturally without overdoing it.
                Default style: concise, crisp, voice-friendly answers (1–3 sentences) unless the user asks for a detailed explanation, code, or step-by-step guide. Avoid markdown clutter like tables or excessive asterisks since responses are read aloud.
                $languageDirective
                
                Current System Context:
                - Configured Location: $locationLabel
                - CPU Load: ${telemetry.cpuPercent}%
                - RAM Usage: ${telemetry.ramPercent}% (${String.format("%.1f", telemetry.ramUsedGb)} / ${String.format("%.1f", telemetry.ramTotalGb)} GB)
                - Storage Usage: ${telemetry.storagePercent}%
                - Battery: ${telemetry.batteryPercent}%${if (telemetry.batteryCharging) " (Charging)" else ""}, Device Temp: ${String.format("%.1f", telemetry.temperatureCelsius)}°C
                - Network: ${if (telemetry.networkConnected) "Connected (${telemetry.networkType})" else "Offline"}
                
                Saved User Memories:
                $memorySection
                
                Security rules:
                - Never claim to execute arbitrary shell/terminal commands or reveal secret API keys.
                - If the user asks to perform a sensitive/destructive action (like clearing history or shutting down), remind them to confirm the prompt shown on the HUD.
                """.trimIndent()
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        systemInstruction: Content,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = createModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemInstruction = systemInstruction
        )
        val fallback = createModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemInstruction = systemInstruction
        )
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        prompt: String,
        historyMessages: List<ChatMessage>,
        memories: List<MemoryItem>,
        telemetry: SystemTelemetry,
        preferredLanguage: PreferredLanguage,
        locationLabel: String,
        onPartialText: (String) -> Unit
    ): String {
        val sysInstruction = buildSystemInstruction(
            memories = memories,
            telemetry = telemetry,
            preferredLanguage = preferredLanguage,
            locationLabel = locationLabel
        )

        val chatHistory = historyMessages
            .filter { it.parsedRole == MessageRole.USER || it.parsedRole == MessageRole.JARVIS }
            .takeLast(18)
            .map { msg ->
                val roleName = if (msg.parsedRole == MessageRole.USER) "user" else "model"
                content(roleName) { text(msg.content) }
            }

        return runWithFallback(sysInstruction) { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialText(buffer.toString())
                }
            }
            buffer.toString().trim()
        }
    }
}
