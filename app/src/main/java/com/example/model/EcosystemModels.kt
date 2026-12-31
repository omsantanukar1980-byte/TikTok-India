package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SavedCollectionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val itemsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SoundRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val creatorId: String = "",
    val creatorUsername: String = "",
    val audioUrl: String? = null,
    val useCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveStreamRecord(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostUsername: String = "",
    val hostDisplayName: String = "",
    val hostAvatarUrl: String? = null,
    val title: String = "",
    val category: String = "Chat",
    val status: String = "live",
    val provider: String = "livekit_hook",
    val playbackUrl: String? = null,
    val viewerCount: Long = 1L,
    val totalCoinsReceived: Long = 0L,
    @ServerTimestamp val startedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveChatMessageRecord(
    @DocumentId val id: String = "",
    val streamId: String = "",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderDisplayName: String = "",
    val text: String = "",
    val giftName: String? = null,
    val giftCoins: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WalletSummaryRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val coinsBalance: Long = 500L,
    val totalCoinsSpent: Long = 0L,
    val totalCoinsEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class PromoteGoal(val wireValue: String) {
    MORE_VIEWS("more_views"),
    MORE_FOLLOWERS("more_followers"),
    PROFILE_VISITS("profile_visits");

    companion object {
        fun fromWire(value: String?): PromoteGoal =
            entries.firstOrNull { it.wireValue == value } ?: MORE_VIEWS
    }
}

enum class PromoteRegion(val wireValue: String) {
    INDIA("india"),
    GLOBAL("global");

    companion object {
        fun fromWire(value: String?): PromoteRegion =
            entries.firstOrNull { it.wireValue == value } ?: INDIA
    }
}

@Keep
@IgnoreExtraProperties
data class PromoteCampaignRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val ownerUsername: String = "",
    val videoId: String = "",
    val videoCaption: String? = null,
    val goal: String = PromoteGoal.MORE_VIEWS.wireValue,
    val audienceRegion: String = PromoteRegion.INDIA.wireValue,
    val durationDays: Long = 7L,
    val budgetInr: Long = 0L,
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class VirtualGiftCatalogItem(
    val id: String,
    val name: String,
    val emoji: String,
    val coins: Long
)

object VirtualGiftCatalog {
    val items = listOf(
        VirtualGiftCatalogItem("rose", "Rose", "🌹", 5L),
        VirtualGiftCatalogItem("chai", "Masala Chai", "☕", 25L),
        VirtualGiftCatalogItem("diya", "Golden Diya", "🪔", 50L),
        VirtualGiftCatalogItem("peacock", "Peacock Crown", "🦚", 100L)
    )
}

data class CreatorAnalyticsSummary(
    val totalPosts: Int = 0,
    val totalViews: Long = 0L,
    val totalLikes: Long = 0L,
    val totalComments: Long = 0L,
    val totalSaves: Long = 0L,
    val totalReplays: Long = 0L,
    val totalWatchTimeMs: Long = 0L,
    val averageCompletionPct: Int = 0,
    val activePromotedPosts: Int = 0,
    val topPost: VideoRecord? = null
)

data class VttCue(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

data class AiChatMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val searchQueryHint: String? = null
)

sealed interface CreationSourceContext {
    data object Standard : CreationSourceContext
    data class Duet(val sourceVideo: VideoRecord) : CreationSourceContext
    data class Stitch(val sourceVideo: VideoRecord) : CreationSourceContext
    data class VideoReply(val sourceVideo: VideoRecord, val comment: CommentRecord) : CreationSourceContext
    data class UseSound(val soundTitle: String, val soundId: String?) : CreationSourceContext
}
