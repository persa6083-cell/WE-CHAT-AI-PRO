package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.app.isFirebaseConfigured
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

class FirestoreChatRepository(private val context: Context) {

    private val db: FirebaseFirestore? by lazy {
        if (!isFirebaseConfigured(context)) return@lazy null
        try {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(databaseId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "init")
            null
        }
    }

    private fun requireDb(): FirebaseFirestore {
        return db ?: throw IllegalStateException("Cloud database is not configured in this build.")
    }

    private fun requireUserId(): String {
        return Firebase.auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeConversations(uid: String): Flow<List<FirestoreConversation>> = flow {
        require(uid.isNotBlank()) { "UID must not be blank" }
        val firestore = db ?: run {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/conversations"
        emitAll(
            firestore.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<FirestoreMessage>> = flow {
        require(uid.isNotBlank() && conversationId.isNotBlank()) { "UID and conversationId must not be blank" }
        val firestore = db ?: run {
            emit(emptyList())
            return@flow
        }
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            firestore.collection("users").document(uid)
                .collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && Firebase.auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createConversation(conversationId: String, title: String): Result<Unit> {
        var path = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().ifBlank { "محادثة جديدة" }.take(120)
            path = "users/$uid/conversations/$conversationId"
            val payload = mapOf(
                "title" to safeTitle,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            requireDb().document(path).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun touchConversation(conversationId: String, newTitle: String? = null): Result<Unit> {
        var path = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/conversations/$conversationId"
            val payload = buildMap<String, Any> {
                if (!newTitle.isNullOrBlank()) {
                    put("title", newTitle.trim().take(120))
                }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            requireDb().document(path).update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(conversationId: String): Result<Unit> {
        var path = "users/unauthenticated/conversations/$conversationId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/conversations/$conversationId"
            val firestore = requireDb()
            val messagesSnapshot = firestore.document(path).collection("messages").get().await()
            val batch = firestore.batch()
            for (doc in messagesSnapshot.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(firestore.document(path))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertMessage(
        conversationId: String,
        messageId: String,
        role: String,
        text: String,
        hasImage: Boolean = false,
        hasError: Boolean = false,
        hasRefusal: Boolean = false,
        imageCaption: String? = null,
        isUpdate: Boolean = false
    ): Result<Unit> {
        var path = "users/unauthenticated/conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val safeText = text.take(50000)
            val safeCaption = imageCaption?.take(500)
            path = "users/$uid/conversations/$conversationId/messages/$messageId"
            val docRef = requireDb().document(path)
            if (isUpdate) {
                val updates = buildMap<String, Any> {
                    put("text", safeText)
                    put("hasImage", hasImage)
                    put("hasError", hasError)
                    put("hasRefusal", hasRefusal)
                    if (safeCaption != null) {
                        put("imageCaption", safeCaption)
                    }
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.update(updates).await()
            } else {
                val payload = buildMap<String, Any> {
                    put("role", if (role == "USER") "USER" else "MODEL")
                    put("text", safeText)
                    put("hasImage", hasImage)
                    put("hasError", hasError)
                    put("hasRefusal", hasRefusal)
                    if (safeCaption != null) {
                        put("imageCaption", safeCaption)
                    }
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
