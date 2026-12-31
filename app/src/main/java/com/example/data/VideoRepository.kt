package com.example.data

import android.net.Uri
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.unwrapFirestoreThrowable
import com.example.model.CreationSourceContext
import com.example.model.FollowRecord
import com.example.model.MediaPostType
import com.example.model.MediaSourceType
import com.example.model.PromoteGoal
import com.example.model.PromoteRegion
import com.example.model.PublicProfile
import com.example.model.SavedVideo
import com.example.model.VideoPrivacy
import com.example.model.VideoRecord
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID

sealed interface PublishStage {
    data class Uploading(val progress: Float) : PublishStage
    data object SavingMetadata : PublishStage
    data class Completed(val videoId: String) : PublishStage
    data class Failed(val message: String, val isStorageConfigError: Boolean = false) : PublishStage
}

data class PublishPostRequest(
    val authorProfile: PublicProfile,
    val mediaType: MediaPostType,
    val localVideoUri: Uri? = null,
    val externalHttpsUrl: String? = null,
    val localPhotoUris: List<Uri> = emptyList(),
    val externalPhotoUrls: List<String> = emptyList(),
    val caption: String,
    val hashtagsRaw: String,
    val soundTitle: String,
    val existingSoundId: String? = null,
    val captionsVtt: String? = null,
    val privacy: VideoPrivacy,
    val durationMs: Long,
    val promoteFree: Boolean = false,
    val creationSource: CreationSourceContext = CreationSourceContext.Standard
)

class VideoRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth,
    private val storage: FirebaseStorage
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observePublicVideos(limit: Long = 60L): Flow<List<VideoRecord>> =
        db.collection("videos")
            .whereEqualTo("privacy", VideoPrivacy.PUBLIC.wireValue)
            .limit(limit)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VideoRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.moderationStatus != "rejected" }
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser != null) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "videos")
                }
                throw unwrapped
            }

    fun observeFollowingVideos(userId: String, followingIds: Set<String>): Flow<List<VideoRecord>> {
        val publicFlow = observePublicVideos(limit = 100L).map { list ->
            list.filter { it.authorId in followingIds || it.authorId == userId }
        }
        val followerOnlyFlow = db.collection("users").document(userId).collection("following_feed")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VideoRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/following_feed")
                }
                throw unwrapped
            }

        return combine(publicFlow, followerOnlyFlow) { publicList, followerList ->
            (publicList + followerList)
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
    }

    fun observeCreatorPublicVideos(authorId: String): Flow<List<VideoRecord>> =
        observePublicVideos(limit = 120L).map { list ->
            list.filter { it.authorId == authorId }
        }

    fun observeMyLibraryVideos(userId: String): Flow<List<VideoRecord>> =
        db.collection("users").document(userId).collection("creator_videos")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(VideoRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/creator_videos")
                }
                throw unwrapped
            }

    fun observeSavedVideos(userId: String): Flow<List<SavedVideo>> =
        db.collection("users").document(userId).collection("saved_videos")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SavedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/saved_videos")
                }
                throw unwrapped
            }

    fun observeLikedVideos(userId: String): Flow<List<SavedVideo>> =
        db.collection("users").document(userId).collection("liked_videos")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SavedVideo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/liked_videos")
                }
                throw unwrapped
            }

    fun observeLikedVideoIds(userId: String, videoIds: List<String>): Flow<Set<String>> {
        if (videoIds.isEmpty()) return kotlinx.coroutines.flow.flowOf(emptySet())
        return callbackFlow {
            val liked = mutableSetOf<String>()
            val registrations = videoIds.distinct().take(40).map { vid ->
                db.collection("videos").document(vid).collection("likes").document(userId)
                    .addSnapshotListener { snap, _ ->
                        if (snap != null && snap.exists()) liked.add(vid) else liked.remove(vid)
                        trySend(liked.toSet())
                    }
            }
            awaitClose { registrations.forEach { it.remove() } }
        }
    }

    suspend fun getVideoById(videoId: String): Result<VideoRecord?> = try {
        val myUid = requireUserId()
        val publicSnap = db.collection("videos").document(videoId).get().await()
        val video = when {
            publicSnap.exists() -> publicSnap.toObject(VideoRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            else -> {
                val ownSnap = db.collection("users").document(myUid)
                    .collection("creator_videos").document(videoId).get().await()
                if (ownSnap.exists()) {
                    ownSnap.toObject(VideoRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    val followerSnap = db.collection("users").document(myUid)
                        .collection("following_feed").document(videoId).get().await()
                    if (followerSnap.exists()) {
                        followerSnap.toObject(VideoRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
            }
        }
        Result.success(video)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "videos/$videoId")
        Result.failure(e)
    }

    suspend fun resolvePlayableUrl(video: VideoRecord): Result<String> {
        video.hlsUrl?.takeIf { it.isNotBlank() }?.let { return Result.success(it) }
        video.mediaUrl?.takeIf { it.isNotBlank() }?.let { return Result.success(it) }
        val path = video.storagePath?.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("No playable media reference found."))
        return try {
            val uri = storage.reference.child(path).downloadUrl.await()
            Result.success(uri.toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun publishPost(req: PublishPostRequest): Flow<PublishStage> = callbackFlow {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            trySend(PublishStage.Failed(e.localizedMessage ?: "Sign in required"))
            close()
            return@callbackFlow
        }

        val cleanCaption = req.caption.trim().take(300)
        val cleanSound = req.soundTitle.trim().ifBlank { "Original Audio" }.take(80)
        val parsedTags = parseHashtags(req.hashtagsRaw, cleanCaption)
        val postId = "vid_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val soundDocId = (req.existingSoundId ?: buildSoundId(cleanSound, req.authorProfile.userId))

        val job = launch {
            try {
                var storagePath: String? = null
                var publicMediaUrl: String? = null
                var hlsUrl: String? = null
                var uploadedPhotoUrls: List<String> = emptyList()
                val sourceType: MediaSourceType

                if (req.mediaType == MediaPostType.PHOTO_CAROUSEL) {
                    if (req.localPhotoUris.isNotEmpty()) {
                        sourceType = MediaSourceType.FIREBASE_STORAGE
                        val urls = mutableListOf<String>()
                        val total = req.localPhotoUris.size.coerceAtMost(10)
                        for (index in 0 until total) {
                            val photoUri = req.localPhotoUris[index]
                            val photoPath = "photos/$uid/${postId}_$index.jpg"
                            val ref = storage.reference.child(photoPath)
                            try {
                                ref.putFile(photoUri).await()
                                trySend(PublishStage.Uploading((index + 1).toFloat() / total.toFloat()))
                                if (req.privacy == VideoPrivacy.PUBLIC) {
                                    urls.add(ref.downloadUrl.await().toString())
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                trySend(PublishStage.Failed(e.localizedMessage ?: "Firebase Storage photo upload failed.", isStorageConfigError = true))
                                close()
                                return@launch
                            }
                        }
                        storagePath = "photos/$uid/$postId"
                        uploadedPhotoUrls = urls
                    } else {
                        val validUrls = req.externalPhotoUrls.map { it.trim() }.filter { it.startsWith("https://") }.take(10)
                        if (validUrls.isEmpty()) {
                            trySend(PublishStage.Failed("Add at least one valid https:// photo URL or pick photos from your device."))
                            close()
                            return@launch
                        }
                        if (req.privacy != VideoPrivacy.PUBLIC) {
                            trySend(PublishStage.Failed("External photo URLs can only be used for Public posts."))
                            close()
                            return@launch
                        }
                        sourceType = MediaSourceType.EXTERNAL_HTTPS
                        uploadedPhotoUrls = validUrls
                    }
                    // Optional background audio HTTPS URL
                    req.externalHttpsUrl?.trim()?.takeIf { it.startsWith("https://") && req.privacy == VideoPrivacy.PUBLIC }?.let {
                        publicMediaUrl = it
                    }
                } else if (req.localVideoUri != null) {
                    sourceType = MediaSourceType.FIREBASE_STORAGE
                    val objectPath = "videos/$uid/$postId.mp4"
                    val storageRef = storage.reference.child(objectPath)
                    try {
                        val uploadTask = storageRef.putFile(req.localVideoUri)
                        uploadTask.addOnProgressListener { taskSnap ->
                            val total = taskSnap.totalByteCount.coerceAtLeast(1L)
                            trySend(PublishStage.Uploading((taskSnap.bytesTransferred.toFloat() / total.toFloat()).coerceIn(0f, 1f)))
                        }
                        uploadTask.await()
                        storagePath = objectPath
                        if (req.privacy == VideoPrivacy.PUBLIC) {
                            publicMediaUrl = storageRef.downloadUrl.await().toString()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        trySend(PublishStage.Failed(e.localizedMessage ?: "Firebase Storage upload failed.", isStorageConfigError = true))
                        close()
                        return@launch
                    }
                } else {
                    val trimmedUrl = req.externalHttpsUrl?.trim().orEmpty()
                    if (!trimmedUrl.startsWith("https://") || trimmedUrl.length > 1000) {
                        trySend(PublishStage.Failed("Enter a valid https:// video URL (.mp4 or .m3u8)."))
                        close()
                        return@launch
                    }
                    if (req.privacy != VideoPrivacy.PUBLIC) {
                        trySend(PublishStage.Failed("External URLs can only be used for Public videos."))
                        close()
                        return@launch
                    }
                    sourceType = MediaSourceType.EXTERNAL_HTTPS
                    if (trimmedUrl.contains(".m3u8", ignoreCase = true)) {
                        hlsUrl = trimmedUrl
                    }
                    publicMediaUrl = trimmedUrl
                }

                trySend(PublishStage.SavingMetadata)

                val duetId = (req.creationSource as? CreationSourceContext.Duet)?.sourceVideo?.id
                val stitchId = (req.creationSource as? CreationSourceContext.Stitch)?.sourceVideo?.id
                val replyCtx = req.creationSource as? CreationSourceContext.VideoReply

                val record = VideoRecord(
                    id = postId,
                    authorId = uid,
                    authorUsername = req.authorProfile.username,
                    authorDisplayName = req.authorProfile.displayName,
                    authorAvatarUrl = req.authorProfile.avatarUrl,
                    authorAccountType = req.authorProfile.accountType,
                    caption = cleanCaption,
                    hashtags = parsedTags,
                    soundId = soundDocId,
                    soundTitle = cleanSound,
                    privacy = req.privacy.wireValue,
                    mediaType = req.mediaType.wireValue,
                    mediaSourceType = sourceType.wireValue,
                    storagePath = storagePath,
                    mediaUrl = if (req.privacy == VideoPrivacy.PUBLIC) publicMediaUrl else null,
                    hlsUrl = if (req.privacy == VideoPrivacy.PUBLIC) hlsUrl else null,
                    photoUrls = if (req.privacy == VideoPrivacy.PUBLIC) uploadedPhotoUrls else emptyList(),
                    thumbnailUrl = if (req.privacy == VideoPrivacy.PUBLIC) uploadedPhotoUrls.firstOrNull() else null,
                    captionsVtt = req.captionsVtt?.takeIf { it.isNotBlank() },
                    duetSourceVideoId = duetId,
                    stitchSourceVideoId = stitchId,
                    replyToCommentId = replyCtx?.comment?.id,
                    replyToCommentText = replyCtx?.comment?.let { "@${it.authorUsername}: ${it.text}".take(240) },
                    moderationStatus = "approved",
                    promotedFree = req.promoteFree && req.privacy == VideoPrivacy.PUBLIC,
                    durationMs = req.durationMs.coerceIn(0L, 600_000L)
                )

                val payload = record.toCreateMap()
                val batch = db.batch()
                batch.set(db.collection("users").document(uid).collection("creator_videos").document(postId), payload)
                if (req.privacy == VideoPrivacy.PUBLIC) {
                    batch.set(db.collection("videos").document(postId), payload)
                } else if (req.privacy == VideoPrivacy.FOLLOWERS) {
                    val followersSnap = db.collection("follows").whereEqualTo("followingId", uid).limit(200).get().await()
                    val followerIds = followersSnap.toObjects(FollowRecord::class.java).map { it.followerId }
                    followerIds.forEach { followerUid ->
                        batch.set(db.collection("users").document(followerUid).collection("following_feed").document(postId), payload)
                    }
                }
                batch.update(
                    db.collection("public_profiles").document(uid),
                    mapOf("videosCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )

                // Register or increment sound catalog entry cleanly
                val soundRef = db.collection("sounds").document(soundDocId)
                val existingSound = runCatching { soundRef.get().await() }.getOrNull()
                if (existingSound != null && existingSound.exists()) {
                    batch.update(soundRef, mapOf("useCount" to FieldValue.increment(1L)))
                } else {
                    val soundPayload = buildMap<String, Any> {
                        put("title", cleanSound)
                        put("creatorId", uid)
                        put("creatorUsername", req.authorProfile.username)
                        publicMediaUrl?.takeIf { it.isNotBlank() && req.privacy == VideoPrivacy.PUBLIC }?.let { put("audioUrl", it) }
                        put("useCount", 1L)
                        put("createdAt", FieldValue.serverTimestamp())
                    }
                    batch.set(soundRef, soundPayload)
                }

                // Launch ₹0 Free Promote campaign if requested
                if (req.promoteFree && req.privacy == VideoPrivacy.PUBLIC) {
                    val campId = "promo_${postId}"
                    val promoPayload = buildMap<String, Any> {
                        put("ownerId", uid)
                        put("ownerUsername", req.authorProfile.username)
                        put("videoId", postId)
                        put("videoCaption", cleanCaption)
                        put("goal", PromoteGoal.MORE_VIEWS.wireValue)
                        put("audienceRegion", PromoteRegion.INDIA.wireValue)
                        put("durationDays", 7L)
                        put("budgetInr", 0L)
                        put("status", "active")
                        put("createdAt", FieldValue.serverTimestamp())
                        put("updatedAt", FieldValue.serverTimestamp())
                    }
                    batch.set(db.collection("promote_campaigns").document(campId), promoPayload)
                }

                batch.commit().await()
                trySend(PublishStage.Completed(postId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, "videos/$postId")
                trySend(PublishStage.Failed(e.localizedMessage ?: "Failed to publish post"))
            } finally {
                close()
            }
        }
        awaitClose { job.cancel() }
    }

    suspend fun updateVideoMetadata(
        video: VideoRecord,
        newCaption: String,
        newHashtagsRaw: String,
        newSoundTitle: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (video.authorId != uid) return Result.failure(IllegalAccessException("Only the creator can edit this post."))
        val cleanCaption = newCaption.trim().take(300)
        val cleanSound = newSoundTitle.trim().ifBlank { "Original Audio" }.take(80)
        val tags = parseHashtags(newHashtagsRaw, cleanCaption)

        return try {
            val updates = mapOf(
                "caption" to cleanCaption,
                "hashtags" to tags,
                "soundTitle" to cleanSound,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            val creatorRef = db.collection("users").document(uid).collection("creator_videos").document(video.id)
            if (creatorRef.get().await().exists()) batch.update(creatorRef, updates)
            if (video.privacy == VideoPrivacy.PUBLIC.wireValue) {
                val publicRef = db.collection("videos").document(video.id)
                if (publicRef.get().await().exists()) batch.update(publicRef, updates)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "videos/${video.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteVideo(video: VideoRecord): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (video.authorId != uid) return Result.failure(IllegalAccessException("Only the creator can delete this post."))
        return try {
            val batch = db.batch()
            batch.delete(db.collection("users").document(uid).collection("creator_videos").document(video.id))
            if (video.privacy == VideoPrivacy.PUBLIC.wireValue) {
                batch.delete(db.collection("videos").document(video.id))
            }
            val profileRef = db.collection("public_profiles").document(uid)
            val currentVideosCount = profileRef.get().await().getLong("videosCount") ?: 0L
            if (currentVideosCount > 0L) {
                batch.update(profileRef, mapOf("videosCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            video.storagePath?.takeIf { it.isNotBlank() && it.endsWith(".mp4") }?.let { path ->
                runCatching { storage.reference.child(path).delete().await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "videos/${video.id}")
            Result.failure(e)
        }
    }

    companion object {
        fun buildSoundId(soundTitle: String, creatorId: String): String {
            val slug = soundTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(36)
            return "snd_${slug.ifBlank { "audio" }}_${creatorId.take(6)}"
        }

        fun parseHashtags(hashtagsInput: String, caption: String): List<String> {
            val explicit = hashtagsInput
                .split(Regex("[,\\s]+"))
                .map { it.trim().removePrefix("#").lowercase().replace(Regex("[^\\p{L}\\p{M}0-9_]"), "") }
                .filter { it.isNotEmpty() && it.length <= 32 }
            val fromCaption = Regex("#([\\p{L}\\p{M}0-9_]{1,32})")
                .findAll(caption)
                .map { it.groupValues[1].lowercase() }
                .toList()
            return (explicit + fromCaption).distinct().take(10)
        }
    }
}
