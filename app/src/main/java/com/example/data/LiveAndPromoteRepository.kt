package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.unwrapFirestoreThrowable
import com.example.model.LiveChatMessageRecord
import com.example.model.LiveStreamRecord
import com.example.model.PromoteCampaignRecord
import com.example.model.PromoteGoal
import com.example.model.PromoteRegion
import com.example.model.PublicProfile
import com.example.model.SoundRecord
import com.example.model.VideoRecord
import com.example.model.VirtualGiftCatalogItem
import com.example.model.WalletSummaryRecord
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

class LiveAndPromoteRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observeSounds(): Flow<List<SoundRecord>> =
        db.collection("sounds")
            .snapshots()
            .map { snap ->
                snap.toObjects(SoundRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.useCount }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser != null) handleFirestoreError(unwrapped, OperationType.LIST, "sounds")
                throw unwrapped
            }

    fun observeLiveStreams(): Flow<List<LiveStreamRecord>> =
        db.collection("live_streams")
            .snapshots()
            .map { snap ->
                snap.toObjects(LiveStreamRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "live" }
                    .sortedByDescending { it.viewerCount }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser != null) handleFirestoreError(unwrapped, OperationType.LIST, "live_streams")
                throw unwrapped
            }

    fun observeLiveChat(streamId: String): Flow<List<LiveChatMessageRecord>> =
        db.collection("live_streams").document(streamId).collection("chat")
            .whereEqualTo("streamId", streamId)
            .snapshots()
            .map { snap ->
                snap.toObjects(LiveChatMessageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser != null) handleFirestoreError(unwrapped, OperationType.LIST, "live_streams/$streamId/chat")
                throw unwrapped
            }

    suspend fun startLiveStream(
        host: PublicProfile,
        title: String,
        category: String,
        playbackUrl: String?
    ): Result<LiveStreamRecord> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanTitle = title.trim().take(100)
        if (cleanTitle.isEmpty()) return Result.failure(IllegalArgumentException("Enter a LIVE title."))
        val streamId = "live_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val cleanUrl = playbackUrl?.trim()?.takeIf { it.startsWith("https://") }
        return try {
            ensureStarterWallet(uid)
            val payload = buildMap<String, Any> {
                put("hostId", uid)
                put("hostUsername", host.username)
                put("hostDisplayName", host.displayName)
                host.avatarUrl?.takeIf { it.isNotBlank() }?.let { put("hostAvatarUrl", it) }
                put("title", cleanTitle)
                put("category", category.trim().ifBlank { "Chat" }.take(40))
                put("status", "live")
                put("provider", "livekit_hook")
                cleanUrl?.let { put("playbackUrl", it) }
                put("viewerCount", 1L)
                put("totalCoinsReceived", 0L)
                put("startedAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("live_streams").document(streamId).set(payload).await()
            Result.success(
                LiveStreamRecord(
                    id = streamId,
                    hostId = uid,
                    hostUsername = host.username,
                    hostDisplayName = host.displayName,
                    hostAvatarUrl = host.avatarUrl,
                    title = cleanTitle,
                    category = category,
                    status = "live",
                    playbackUrl = cleanUrl,
                    viewerCount = 1L
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "live_streams/$streamId")
            Result.failure(e)
        }
    }

    suspend fun endLiveStream(streamId: String): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            db.collection("live_streams").document(streamId).update(
                mapOf("status" to "ended", "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "live_streams/$streamId")
            Result.failure(e)
        }
    }

    suspend fun updateViewerPresence(streamId: String, delta: Long) {
        if (auth.currentUser == null) return
        runCatching {
            val ref = db.collection("live_streams").document(streamId)
            val snap = ref.get().await()
            if (!snap.exists()) return
            val current = snap.getLong("viewerCount") ?: 0L
            if (delta < 0 && current <= 0) return
            ref.update(mapOf("viewerCount" to FieldValue.increment(delta), "updatedAt" to FieldValue.serverTimestamp())).await()
        }
    }

    suspend fun sendLiveChatMessage(streamId: String, sender: PublicProfile, rawText: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val clean = rawText.trim().take(300)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty."))
        val msgId = "lc_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        return try {
            db.collection("live_streams").document(streamId).collection("chat").document(msgId).set(
                mapOf(
                    "streamId" to streamId,
                    "senderId" to uid,
                    "senderUsername" to sender.username,
                    "senderDisplayName" to sender.displayName,
                    "text" to clean,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "live_streams/$streamId/chat/$msgId")
            Result.failure(e)
        }
    }

    fun observeWallet(userId: String): Flow<WalletSummaryRecord?> =
        db.collection("users").document(userId).collection("wallet").document("summary")
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(WalletSummaryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) handleFirestoreError(unwrapped, OperationType.GET, "users/$userId/wallet/summary")
                throw unwrapped
            }

    suspend fun ensureStarterWallet(userId: String = requireUserId()): Result<WalletSummaryRecord> = try {
        val ref = db.collection("users").document(userId).collection("wallet").document("summary")
        val snap = ref.get().await()
        if (snap.exists()) {
            Result.success(snap.toObject(WalletSummaryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)!!)
        } else {
            val payload = mapOf(
                "userId" to userId,
                "coinsBalance" to 500L,
                "totalCoinsSpent" to 0L,
                "totalCoinsEarned" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            Result.success(WalletSummaryRecord(id = "summary", userId = userId, coinsBalance = 500L))
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users/$userId/wallet/summary")
        Result.failure(e)
    }

    suspend fun sendVirtualGift(
        stream: LiveStreamRecord,
        sender: PublicProfile,
        gift: VirtualGiftCatalogItem
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val senderWallet = ensureStarterWallet(uid).getOrThrow()
            if (senderWallet.coinsBalance < gift.coins) {
                return Result.failure(IllegalStateException("Insufficient virtual coins (${senderWallet.coinsBalance} left)."))
            }
            val senderWalletRef = db.collection("users").document(uid).collection("wallet").document("summary")
            val hostWalletRef = db.collection("users").document(stream.hostId).collection("wallet").document("summary")
            val hostWalletSnap = runCatching { hostWalletRef.get().await() }.getOrNull()
            val streamRef = db.collection("live_streams").document(stream.id)
            val chatId = "gift_${UUID.randomUUID().toString().replace("-", "").take(14)}"
            val chatRef = streamRef.collection("chat").document(chatId)

            val batch = db.batch()
            if (stream.hostId != uid) {
                batch.update(
                    senderWalletRef,
                    mapOf(
                        "coinsBalance" to FieldValue.increment(-gift.coins),
                        "totalCoinsSpent" to FieldValue.increment(gift.coins),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (hostWalletSnap != null && hostWalletSnap.exists()) {
                    batch.update(
                        hostWalletRef,
                        mapOf(
                            "coinsBalance" to FieldValue.increment(gift.coins),
                            "totalCoinsEarned" to FieldValue.increment(gift.coins),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.update(
                streamRef,
                mapOf(
                    "totalCoinsReceived" to FieldValue.increment(gift.coins),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                chatRef,
                mapOf(
                    "streamId" to stream.id,
                    "senderId" to uid,
                    "senderUsername" to sender.username,
                    "senderDisplayName" to sender.displayName,
                    "text" to "Sent ${gift.emoji} ${gift.name} (${gift.coins} coins)",
                    "giftName" to gift.name,
                    "giftCoins" to gift.coins,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "live_streams/${stream.id}/gift")
            Result.failure(e)
        }
    }

    fun observeActivePromoteCampaigns(): Flow<List<PromoteCampaignRecord>> =
        db.collection("promote_campaigns")
            .whereEqualTo("status", "active")
            .snapshots()
            .map { snap ->
                snap.toObjects(PromoteCampaignRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser != null) handleFirestoreError(unwrapped, OperationType.LIST, "promote_campaigns")
                throw unwrapped
            }

    fun observeMyPromoteCampaigns(userId: String): Flow<List<PromoteCampaignRecord>> =
        db.collection("promote_campaigns")
            .whereEqualTo("ownerId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(PromoteCampaignRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) handleFirestoreError(unwrapped, OperationType.LIST, "promote_campaigns")
                throw unwrapped
            }

    suspend fun launchFreePromoteCampaign(
        owner: PublicProfile,
        video: VideoRecord,
        goal: PromoteGoal,
        region: PromoteRegion,
        durationDays: Long
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val campId = "promo_${video.id}"
        return try {
            val batch = db.batch()
            val payload = buildMap<String, Any> {
                put("ownerId", uid)
                put("ownerUsername", owner.username)
                put("videoId", video.id)
                put("videoCaption", video.caption.take(300))
                put("goal", goal.wireValue)
                put("audienceRegion", region.wireValue)
                put("durationDays", durationDays.coerceIn(1L, 30L))
                put("budgetInr", 0L)
                put("status", "active")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            batch.set(db.collection("promote_campaigns").document(campId), payload)
            if (video.authorId == uid) {
                val creatorRef = db.collection("users").document(uid).collection("creator_videos").document(video.id)
                if (creatorRef.get().await().exists()) {
                    batch.update(creatorRef, mapOf("promotedFree" to true, "updatedAt" to FieldValue.serverTimestamp()))
                }
                if (video.privacy == "public") {
                    val pubRef = db.collection("videos").document(video.id)
                    if (pubRef.get().await().exists()) {
                        batch.update(pubRef, mapOf("promotedFree" to true, "updatedAt" to FieldValue.serverTimestamp()))
                    }
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "promote_campaigns/$campId")
            Result.failure(e)
        }
    }

    suspend fun toggleCampaignStatus(campaign: PromoteCampaignRecord): Result<Unit> {
        try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val nextStatus = if (campaign.status == "active") "paused" else "active"
        return try {
            db.collection("promote_campaigns").document(campaign.id).update(
                mapOf("status" to nextStatus, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "promote_campaigns/${campaign.id}")
            Result.failure(e)
        }
    }
}
