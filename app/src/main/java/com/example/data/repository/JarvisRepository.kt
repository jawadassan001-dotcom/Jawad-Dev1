package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.ConversationSession
import com.example.data.model.JarvisPreferences
import com.example.data.model.MemoryCategory
import com.example.data.model.MemoryItem
import com.example.data.model.MessageRole
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class JarvisRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Please sign in with Google to access cloud memory.")
    }

    private fun sessionsCollection(uid: String) =
        db.collection("users").document(uid).collection("sessions")

    private fun messagesCollection(uid: String, sessionId: String) =
        sessionsCollection(uid).document(sessionId).collection("messages")

    private fun memoriesCollection(uid: String) =
        db.collection("users").document(uid).collection("memories")

    private fun preferencesDocument(uid: String) =
        db.collection("users").document(uid).collection("preferences").document("settings")

    fun observeSessions(): Flow<List<ConversationSession>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions"
        emitAll(
            sessionsCollection(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ConversationSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logTarget = firestoreError ?: (error as? Exception)
                    if (logTarget != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logTarget, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(sessionId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/sessions/$sessionId/messages"
        emitAll(
            messagesCollection(uid, sessionId)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limit(200)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logTarget = firestoreError ?: (error as? Exception)
                    if (logTarget != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logTarget, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(): Flow<List<MemoryItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/memories"
        emitAll(
            memoriesCollection(uid)
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MemoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logTarget = firestoreError ?: (error as? Exception)
                    if (logTarget != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logTarget, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePreferences(defaultVoiceId: String): Flow<JarvisPreferences> = flow {
        val uid = requireUserId()
        val path = "users/$uid/preferences/settings"
        emitAll(
            preferencesDocument(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        JarvisPreferences(voiceId = defaultVoiceId)
                    } else {
                        snapshot.toObject(
                            JarvisPreferences::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: JarvisPreferences(voiceId = defaultVoiceId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val logTarget = firestoreError ?: (error as? Exception)
                    if (logTarget != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(logTarget, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createSession(title: String): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifEmpty { "JARVIS Session" }.take(120)
            val docRef = sessionsCollection(uid).document()
            path = docRef.path
            val payload = mapOf(
                "title" to safeTitle,
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(
        sessionId: String,
        role: MessageRole,
        content: String,
        commandTag: String? = null,
        newSessionTitle: String? = null,
        nextMessageCount: Long
    ): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID must not be blank" }
            val safeContent = content.trim().ifEmpty { "..." }.take(8000)
            val msgRef = messagesCollection(uid, sessionId).document()
            path = msgRef.path
            val msgPayload = buildMap<String, Any> {
                put("role", role.name)
                put("content", safeContent)
                val safeTag = commandTag?.trim()?.takeIf { it.isNotEmpty() }?.take(64)
                if (safeTag != null) {
                    put("commandTag", safeTag)
                }
                put("createdAt", FieldValue.serverTimestamp())
            }
            msgRef.set(msgPayload).await()

            val sessionRef = sessionsCollection(uid).document(sessionId)
            val preview = safeContent.replace("\n", " ").take(240)
            val updateMap = buildMap<String, Any> {
                put("lastMessagePreview", preview)
                put("messageCount", nextMessageCount.coerceIn(0L, 10000L))
                put("updatedAt", FieldValue.serverTimestamp())
                val safeTitle = newSessionTitle?.trim()?.takeIf { it.isNotEmpty() }?.take(120)
                if (safeTitle != null) {
                    put("title", safeTitle)
                }
            }
            sessionRef.update(updateMap).await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSession(sessionId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            require(sessionId.isNotBlank()) { "Session ID must not be blank" }
            val msgs = messagesCollection(uid, sessionId).limit(200).get().await()
            if (!msgs.isEmpty) {
                val batch = db.batch()
                msgs.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            sessionsCollection(uid).document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllSessions(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "users/$uid/sessions"
        return try {
            val sessions = sessionsCollection(uid).limit(50).get().await()
            for (doc in sessions.documents) {
                deleteSession(doc.id).getOrThrow()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun saveMemory(fact: String, category: MemoryCategory): Result<String> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val safeFact = fact.trim().take(500)
            require(safeFact.isNotEmpty()) { "Memory cannot be empty." }
            val docRef = memoriesCollection(uid).document()
            path = docRef.path
            val payload = mapOf(
                "fact" to safeFact,
                "category" to category.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "Memory ID must not be blank" }
            memoriesCollection(uid).document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun savePreferences(prefs: JarvisPreferences): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/preferences/settings"
        return try {
            val uid = requireUserId()
            val docRef = preferencesDocument(uid)
            path = docRef.path
            val payload = mapOf(
                "voiceId" to prefs.voiceId.trim().ifEmpty { JarvisPreferences.DEFAULT_VOICE_ID }.take(128),
                "voiceSpeed" to prefs.voiceSpeed.coerceIn(0.7, 1.2),
                "voiceStability" to prefs.voiceStability.coerceIn(0.0, 1.0),
                "voiceSimilarityBoost" to prefs.voiceSimilarityBoost.coerceIn(0.0, 1.0),
                "voiceVolume" to prefs.voiceVolume.coerceIn(0.0, 1.0),
                "wakeWord" to prefs.wakeWord.trim().ifEmpty { "Hey JARVIS" }.take(64),
                "wakeWordEnabled" to prefs.wakeWordEnabled,
                "autoSpeakEnabled" to prefs.autoSpeakEnabled,
                "ttsMode" to prefs.parsedTtsMode.name,
                "locationLabel" to prefs.locationLabel.trim().ifEmpty { "Pakistan" }.take(80),
                "preferredLanguage" to prefs.parsedLanguage.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
