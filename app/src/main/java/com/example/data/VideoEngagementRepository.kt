package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.unwrapFirestoreThrowable
import com.example.model.CommentRecord
import com.example.model.PublicProfile
import com.example.model.SavedCollectionRecord
import com.example.model.SavedVideo
import com.example.model.VideoPrivacy
import com.example.model.VideoRecord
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

class VideoEngagementRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    suspend fun toggleLike(video: VideoRecord, myProfile: PublicProfile): Result<Boolean> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (video.privacy != VideoPrivacy.PUBLIC.wireValue) {
            return Result.failure(IllegalStateException("Likes are only available on public posts."))
        }
        val videoRef = db.collection("videos").document(video.id)
        val likeRef = videoRef.collection("likes").document(myUid)
        val likedIndexRef = db.collection("users").document(myUid).collection("liked_videos").document(video.id)

        return try {
            val existing = likeRef.get().await()
            val batch = db.batch()
            val likedNow: Boolean
            if (existing.exists()) {
                batch.delete(likeRef)
                batch.delete(likedIndexRef)
                batch.update(videoRef, mapOf("likesCount" to FieldValue.increment(-1L)))
                likedNow = false
            } else {
                batch.set(likeRef, mapOf("userId" to myUid, "videoId" to video.id, "createdAt" to FieldValue.serverTimestamp()))
                batch.set(likedIndexRef, buildSavedIndexPayload(myUid, video))
                batch.update(videoRef, mapOf("likesCount" to FieldValue.increment(1L)))
                if (video.authorId != myUid) {
                    val notifId = "like_${video.id}_$myUid"
                    val notifMap = buildMap<String, Any> {
                        put("recipientId", video.authorId)
                        put("actorId", myUid)
                        put("actorUsername", myProfile.username)
                        put("actorDisplayName", myProfile.displayName)
                        myProfile.avatarUrl?.takeIf { it.isNotBlank() }?.let { put("actorAvatarUrl", it) }
                        put("type", "like")
                        put("videoId", video.id)
                        video.caption.takeIf { it.isNotBlank() }?.let { put("previewText", it.take(140)) }
                        put("read", false)
                        put("createdAt", FieldValue.serverTimestamp())
                    }
                    batch.set(db.collection("users").document(video.authorId).collection("notifications").document(notifId), notifMap)
                }
                likedNow = true
            }
            batch.commit().await()
            Result.success(likedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "videos/${video.id}/likes/$myUid")
            Result.failure(e)
        }
    }

    suspend fun toggleSave(video: VideoRecord): Result<Boolean> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val savedRef = db.collection("users").document(myUid).collection("saved_videos").document(video.id)
        val videoRef = db.collection("videos").document(video.id)
        return try {
            val existing = savedRef.get().await()
            val batch = db.batch()
            val savedNow: Boolean
            if (existing.exists()) {
                batch.delete(savedRef)
                if (video.privacy == VideoPrivacy.PUBLIC.wireValue) {
                    batch.update(videoRef, mapOf("savesCount" to FieldValue.increment(-1L)))
                }
                savedNow = false
            } else {
                batch.set(savedRef, buildSavedIndexPayload(myUid, video))
                if (video.privacy == VideoPrivacy.PUBLIC.wireValue) {
                    batch.update(videoRef, mapOf("savesCount" to FieldValue.increment(1L)))
                }
                savedNow = true
            }
            batch.commit().await()
            Result.success(savedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$myUid/saved_videos/${video.id}")
            Result.failure(e)
        }
    }

    fun observeCollections(userId: String): Flow<List<SavedCollectionRecord>> =
        db.collection("users").document(userId).collection("collections")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedCollectionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/collections")
                }
                throw unwrapped
            }

    fun observeCollectionItems(userId: String, collectionId: String): Flow<List<SavedVideo>> =
        db.collection("users").document(userId).collection("collections")
            .document(collectionId).collection("items")
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/collections/$collectionId/items")
                }
                throw unwrapped
            }

    suspend fun createCollection(name: String): Result<SavedCollectionRecord> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanName = name.trim().take(40)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("Collection name cannot be empty."))
        val colId = "col_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            val payload = mapOf(
                "userId" to myUid,
                "name" to cleanName,
                "itemsCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(myUid).collection("collections").document(colId).set(payload).await()
            Result.success(SavedCollectionRecord(id = colId, userId = myUid, name = cleanName, itemsCount = 0L))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$myUid/collections/$colId")
            Result.failure(e)
        }
    }

    suspend fun saveVideoToCollection(collectionId: String, video: VideoRecord): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val colRef = db.collection("users").document(myUid).collection("collections").document(collectionId)
        val itemRef = colRef.collection("items").document(video.id)
        return try {
            val existing = itemRef.get().await()
            if (existing.exists()) return Result.success(Unit)
            val batch = db.batch()
            batch.set(itemRef, buildSavedIndexPayload(myUid, video))
            batch.update(colRef, mapOf("itemsCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp()))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$myUid/collections/$collectionId/items/${video.id}")
            Result.failure(e)
        }
    }

    suspend fun recordResponsibleView(videoId: String): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val videoRef = db.collection("videos").document(videoId)
        val viewRef = videoRef.collection("views").document(myUid)
        return try {
            val existing = viewRef.get().await()
            if (existing.exists()) return Result.success(Unit)
            val batch = db.batch()
            batch.set(viewRef, mapOf("userId" to myUid, "videoId" to videoId, "createdAt" to FieldValue.serverTimestamp()))
            batch.update(videoRef, mapOf("viewsCount" to FieldValue.increment(1L)))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "videos/$videoId/views/$myUid")
            Result.failure(e)
        }
    }

    suspend fun recordWatchTelemetry(
        videoId: String,
        watchTimeMs: Long,
        completionPct: Int,
        replays: Int
    ): Result<Unit> {
        if (auth.currentUser == null) return Result.success(Unit)
        val boundedMs = watchTimeMs.coerceIn(500L, 599_000L)
        val boundedPct = completionPct.coerceIn(0, 100).toLong()
        val boundedReplays = replays.coerceIn(0, 5).toLong()
        return try {
            db.collection("videos").document(videoId).update(
                mapOf(
                    "replaysCount" to FieldValue.increment(boundedReplays),
                    "totalWatchTimeMs" to FieldValue.increment(boundedMs),
                    "completionSamples" to FieldValue.increment(1L),
                    "completionSumPct" to FieldValue.increment(boundedPct)
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silently fail telemetry on non-public/deleted clips without disrupting UX
            Result.failure(e)
        }
    }

    fun observeComments(videoId: String): Flow<List<CommentRecord>> =
        db.collection("videos").document(videoId).collection("comments")
            .whereEqualTo("videoId", videoId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CommentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<CommentRecord> { it.pinned }.thenBy { it.createdAt ?: Timestamp(0, 0) })
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "videos/$videoId/comments")
                }
                throw unwrapped
            }

    suspend fun addComment(
        video: VideoRecord,
        myProfile: PublicProfile,
        rawText: String,
        parentComment: CommentRecord? = null
    ): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (video.privacy != VideoPrivacy.PUBLIC.wireValue) {
            return Result.failure(IllegalStateException("Comments are only available on public posts."))
        }
        val cleanText = rawText.trim()
        if (cleanText.isEmpty() || cleanText.length > 300) {
            return Result.failure(IllegalArgumentException("Comment must be 1-300 characters."))
        }
        val commentId = "cmt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val videoRef = db.collection("videos").document(video.id)
        val commentRef = videoRef.collection("comments").document(commentId)
        return try {
            val payload = buildMap<String, Any> {
                put("videoId", video.id)
                put("authorId", myUid)
                put("authorUsername", myProfile.username)
                put("authorDisplayName", myProfile.displayName)
                myProfile.avatarUrl?.takeIf { it.isNotBlank() }?.let { put("authorAvatarUrl", it) }
                put("text", cleanText)
                parentComment?.let {
                    put("parentCommentId", it.id)
                    put("replyToUsername", it.authorUsername)
                }
                put("pinned", false)
                put("likesCount", 0L)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(videoRef, mapOf("commentsCount" to FieldValue.increment(1L)))

            val recipientId = parentComment?.authorId ?: video.authorId
            if (recipientId != myUid) {
                val notifId = "cmt_$commentId"
                val notifType = if (parentComment != null) "reply" else "comment"
                val notifMap = buildMap<String, Any> {
                    put("recipientId", recipientId)
                    put("actorId", myUid)
                    put("actorUsername", myProfile.username)
                    put("actorDisplayName", myProfile.displayName)
                    myProfile.avatarUrl?.takeIf { it.isNotBlank() }?.let { put("actorAvatarUrl", it) }
                    put("type", notifType)
                    put("videoId", video.id)
                    put("previewText", cleanText.take(140))
                    put("read", false)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                batch.set(db.collection("users").document(recipientId).collection("notifications").document(notifId), notifMap)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "videos/${video.id}/comments/$commentId")
            Result.failure(e)
        }
    }

    suspend fun togglePinComment(videoId: String, comment: CommentRecord): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            db.collection("videos").document(videoId).collection("comments").document(comment.id)
                .update(mapOf("pinned" to !comment.pinned, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/$videoId/comments/${comment.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteComment(videoId: String, commentId: String): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val videoRef = db.collection("videos").document(videoId)
        val commentRef = videoRef.collection("comments").document(commentId)
        return try {
            val batch = db.batch()
            batch.delete(commentRef)
            batch.update(videoRef, mapOf("commentsCount" to FieldValue.increment(-1L)))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "videos/$videoId/comments/$commentId")
            Result.failure(e)
        }
    }

    suspend fun toggleCommentLike(videoId: String, commentId: String): Result<Boolean> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val commentRef = db.collection("videos").document(videoId).collection("comments").document(commentId)
        val likeRef = commentRef.collection("likes").document(myUid)
        return try {
            val existing = likeRef.get().await()
            val batch = db.batch()
            val likedNow: Boolean
            if (existing.exists()) {
                batch.delete(likeRef)
                batch.update(commentRef, mapOf("likesCount" to FieldValue.increment(-1L)))
                likedNow = false
            } else {
                batch.set(likeRef, mapOf("userId" to myUid, "createdAt" to FieldValue.serverTimestamp()))
                batch.update(commentRef, mapOf("likesCount" to FieldValue.increment(1L)))
                likedNow = true
            }
            batch.commit().await()
            Result.success(likedNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "videos/$videoId/comments/$commentId/likes/$myUid")
            Result.failure(e)
        }
    }

    private fun buildSavedIndexPayload(userId: String, video: VideoRecord): Map<String, Any> = buildMap {
        put("userId", userId)
        put("videoId", video.id)
        put("authorId", video.authorId)
        put("authorUsername", video.authorUsername)
        put("caption", video.caption)
        video.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { put("thumbnailUrl", it) }
        if (video.privacy == VideoPrivacy.PUBLIC.wireValue) {
            (video.mediaUrl ?: video.photoUrls.firstOrNull())?.takeIf { it.isNotBlank() }?.let { put("mediaUrl", it) }
        }
        put("createdAt", FieldValue.serverTimestamp())
    }
}
