package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.unwrapFirestoreThrowable
import com.example.model.ConversationRecord
import com.example.model.DirectMessageRecord
import com.example.model.NotificationRecord
import com.example.model.PublicProfile
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class InboxRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun conversationIdFor(uidA: String, uidB: String): String =
        listOf(uidA, uidB).sorted().joinToString("_")

    fun observeConversations(userId: String): Flow<List<ConversationRecord>> =
        db.collection("conversations")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ConversationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "conversations")
                }
                throw unwrapped
            }

    suspend fun refreshConversations(userId: String): Result<List<ConversationRecord>> = try {
        requireUserId()
        val snap = db.collection("conversations")
            .whereArrayContains("participantIds", userId)
            .get()
            .await()
        val list = snap.toObjects(ConversationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        Result.success(list)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "conversations")
        Result.failure(e)
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<DirectMessageRecord>> =
        db.collection("conversations").document(conversationId).collection("messages")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(DirectMessageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "conversations/$conversationId/messages")
                }
                throw unwrapped
            }

    suspend fun openOrCreateConversation(
        myProfile: PublicProfile,
        otherProfile: PublicProfile
    ): Result<String> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (myUid == otherProfile.userId) {
            return Result.failure(IllegalArgumentException("Cannot message yourself."))
        }
        val convId = conversationIdFor(myUid, otherProfile.userId)
        val convRef = db.collection("conversations").document(convId)
        return try {
            val snap = convRef.get().await()
            if (!snap.exists()) {
                val participants = listOf(myUid, otherProfile.userId).sorted()
                val names = mapOf(
                    myUid to myProfile.displayName,
                    otherProfile.userId to otherProfile.displayName
                )
                val avatars = buildMap {
                    myProfile.avatarUrl?.takeIf { it.isNotBlank() }?.let { put(myUid, it) }
                    otherProfile.avatarUrl?.takeIf { it.isNotBlank() }?.let { put(otherProfile.userId, it) }
                }
                val payload = buildMap<String, Any> {
                    put("participantIds", participants)
                    put("participantNames", names)
                    if (avatars.isNotEmpty()) put("participantAvatars", avatars)
                    put("lastMessageText", "")
                    put("lastSenderId", myUid)
                    put("unreadBy", emptyList<String>())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                convRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$convId")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        myProfile: PublicProfile,
        otherUserId: String,
        rawText: String,
        sharedVideoId: String? = null
    ): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanText = rawText.trim()
        if (cleanText.isEmpty() || cleanText.length > 1000) {
            return Result.failure(IllegalArgumentException("Message must be 1-1000 characters."))
        }
        val participants = listOf(myUid, otherUserId).sorted()
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val convRef = db.collection("conversations").document(conversationId)
        val msgRef = convRef.collection("messages").document(msgId)

        return try {
            val batch = db.batch()
            val msgPayload = buildMap<String, Any> {
                put("conversationId", conversationId)
                put("senderId", myUid)
                put("participantIds", participants)
                put("text", cleanText)
                sharedVideoId?.takeIf { it.isNotBlank() }?.let { put("sharedVideoId", it) }
                put("createdAt", FieldValue.serverTimestamp())
            }
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessageText" to cleanText.take(300),
                    "lastSenderId" to myUid,
                    "unreadBy" to listOf(otherUserId),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val notifId = "msg_$msgId"
            val notifMap = buildMap<String, Any> {
                put("recipientId", otherUserId)
                put("actorId", myUid)
                put("actorUsername", myProfile.username)
                put("actorDisplayName", myProfile.displayName)
                myProfile.avatarUrl?.takeIf { it.isNotBlank() }?.let { put("actorAvatarUrl", it) }
                put("type", "message")
                put("previewText", cleanText.take(140))
                put("read", false)
                put("createdAt", FieldValue.serverTimestamp())
            }
            batch.set(
                db.collection("users").document(otherUserId).collection("notifications").document(notifId),
                notifMap
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations/$conversationId/messages/$msgId")
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(conversationId: String): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val convRef = db.collection("conversations").document(conversationId)
            val snap = convRef.get().await()
            val unread = (snap.get("unreadBy") as? List<*>)?.filterIsInstance<String>().orEmpty()
            if (myUid in unread) {
                convRef.update(
                    mapOf(
                        "unreadBy" to unread.filter { it != myUid },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    fun observeNotifications(userId: String): Flow<List<NotificationRecord>> =
        db.collection("users").document(userId).collection("notifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(NotificationRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/notifications")
                }
                throw unwrapped
            }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            db.collection("users").document(myUid).collection("notifications")
                .document(notificationId)
                .update(mapOf("read" to true))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$myUid/notifications/$notificationId")
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (unreadIds.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            unreadIds.take(100).forEach { id ->
                batch.update(
                    db.collection("users").document(myUid).collection("notifications").document(id),
                    mapOf("read" to true)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$myUid/notifications")
            Result.failure(e)
        }
    }
}
