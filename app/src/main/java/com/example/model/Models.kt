package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PrivacyMode(val wireValue: String) {
    PUBLIC("public"),
    PRIVATE("private");

    companion object {
        fun fromWire(value: String?): PrivacyMode =
            entries.firstOrNull { it.wireValue == value } ?: PUBLIC
    }
}

enum class AccountType(val wireValue: String) {
    CREATOR("creator"),
    BUSINESS("business");

    companion object {
        fun fromWire(value: String?): AccountType =
            entries.firstOrNull { it.wireValue == value } ?: CREATOR
    }
}

enum class VideoPrivacy(val wireValue: String) {
    PUBLIC("public"),
    FOLLOWERS("followers"),
    PRIVATE("private");

    companion object {
        fun fromWire(value: String?): VideoPrivacy =
            entries.firstOrNull { it.wireValue == value } ?: PUBLIC
    }
}

enum class MediaPostType(val wireValue: String) {
    VIDEO("video"),
    PHOTO_CAROUSEL("photo_carousel");

    companion object {
        fun fromWire(value: String?): MediaPostType =
            entries.firstOrNull { it.wireValue == value } ?: VIDEO
    }
}

enum class MediaSourceType(val wireValue: String) {
    FIREBASE_STORAGE("firebase_storage"),
    EXTERNAL_HTTPS("external_https");

    companion object {
        fun fromWire(value: String?): MediaSourceType =
            entries.firstOrNull { it.wireValue == value } ?: FIREBASE_STORAGE
    }
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarUrl: String? = null,
    val privacyMode: String = PrivacyMode.PUBLIC.wireValue,
    val accountType: String = AccountType.CREATOR.wireValue,
    val businessCategory: String? = null,
    val businessWebsite: String? = null,
    val verified: Boolean = false,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val videosCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isBusinessAccount: Boolean get() = accountType == AccountType.BUSINESS.wireValue

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("userId", userId)
        put("username", username)
        put("displayName", displayName)
        put("bio", bio)
        avatarUrl?.takeIf { it.isNotBlank() }?.let { put("avatarUrl", it) }
        put("privacyMode", privacyMode)
        put("accountType", accountType)
        businessCategory?.takeIf { it.isNotBlank() }?.let { put("businessCategory", it) }
        businessWebsite?.takeIf { it.isNotBlank() }?.let { put("businessWebsite", it) }
        put("verified", false)
        put("followersCount", 0L)
        put("followingCount", 0L)
        put("videosCount", 0L)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class PrivateUserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String? = null,
    val languageCode: String = "en",
    val reducedMotion: Boolean = false,
    val payoutProvider: String = "none",
    val payoutHandle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoRecord(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarUrl: String? = null,
    val authorAccountType: String = AccountType.CREATOR.wireValue,
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val soundId: String? = null,
    val soundTitle: String = "",
    val privacy: String = VideoPrivacy.PUBLIC.wireValue,
    val mediaType: String = MediaPostType.VIDEO.wireValue,
    val mediaSourceType: String = MediaSourceType.FIREBASE_STORAGE.wireValue,
    val storagePath: String? = null,
    val mediaUrl: String? = null,
    val hlsUrl: String? = null,
    val photoUrls: List<String> = emptyList(),
    val thumbnailUrl: String? = null,
    val captionsVtt: String? = null,
    val duetSourceVideoId: String? = null,
    val stitchSourceVideoId: String? = null,
    val replyToCommentId: String? = null,
    val replyToCommentText: String? = null,
    val moderationStatus: String = "approved",
    val promotedFree: Boolean = false,
    val durationMs: Long = 0L,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val savesCount: Long = 0L,
    val viewsCount: Long = 0L,
    val replaysCount: Long = 0L,
    val totalWatchTimeMs: Long = 0L,
    val completionSamples: Long = 0L,
    val completionSumPct: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val postType: MediaPostType get() = MediaPostType.fromWire(mediaType)
    val avgCompletionPct: Int
        get() = if (completionSamples > 0L) (completionSumPct / completionSamples).toInt().coerceIn(0, 100) else 0

    fun toCreateMap(): Map<String, Any> = buildMap {
        put("authorId", authorId)
        put("authorUsername", authorUsername)
        put("authorDisplayName", authorDisplayName)
        authorAvatarUrl?.takeIf { it.isNotBlank() }?.let { put("authorAvatarUrl", it) }
        put("authorAccountType", authorAccountType)
        put("caption", caption)
        put("hashtags", hashtags)
        soundId?.takeIf { it.isNotBlank() }?.let { put("soundId", it) }
        put("soundTitle", soundTitle)
        put("privacy", privacy)
        put("mediaType", mediaType)
        put("mediaSourceType", mediaSourceType)
        storagePath?.takeIf { it.isNotBlank() }?.let { put("storagePath", it) }
        if (privacy == VideoPrivacy.PUBLIC.wireValue) {
            mediaUrl?.takeIf { it.isNotBlank() }?.let { put("mediaUrl", it) }
            hlsUrl?.takeIf { it.isNotBlank() }?.let { put("hlsUrl", it) }
            if (photoUrls.isNotEmpty()) put("photoUrls", photoUrls.take(10))
        }
        thumbnailUrl?.takeIf { it.isNotBlank() }?.let { put("thumbnailUrl", it) }
        captionsVtt?.takeIf { it.isNotBlank() }?.let { put("captionsVtt", it.take(8000)) }
        duetSourceVideoId?.takeIf { it.isNotBlank() }?.let { put("duetSourceVideoId", it) }
        stitchSourceVideoId?.takeIf { it.isNotBlank() }?.let { put("stitchSourceVideoId", it) }
        replyToCommentId?.takeIf { it.isNotBlank() }?.let { put("replyToCommentId", it) }
        replyToCommentText?.takeIf { it.isNotBlank() }?.let { put("replyToCommentText", it.take(240)) }
        put("moderationStatus", moderationStatus)
        put("promotedFree", promotedFree)
        put("durationMs", durationMs)
        put("likesCount", 0L)
        put("commentsCount", 0L)
        put("savesCount", 0L)
        put("viewsCount", 0L)
        put("replaysCount", 0L)
        put("totalWatchTimeMs", 0L)
        put("completionSamples", 0L)
        put("completionSumPct", 0L)
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }
}

@Keep
@IgnoreExtraProperties
data class SavedVideo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val caption: String = "",
    val thumbnailUrl: String? = null,
    val mediaUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommentRecord(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val authorId: String = "",
    val authorUsername: String = "",
    val authorDisplayName: String = "",
    val authorAvatarUrl: String? = null,
    val text: String = "",
    val parentCommentId: String? = null,
    val replyToUsername: String? = null,
    val pinned: Boolean = false,
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowRecord(
    @DocumentId val id: String = "",
    val followerId: String = "",
    val followingId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationRecord(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    val unreadBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessageRecord(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val senderId: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    val sharedVideoId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationRecord(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorUsername: String = "",
    val actorDisplayName: String = "",
    val actorAvatarUrl: String? = null,
    val type: String = "like",
    val videoId: String? = null,
    val previewText: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUserRecord(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val blockedUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModerationReportRecord(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "video",
    val targetId: String = "",
    val reason: String = "",
    val details: String? = null,
    val status: String = "submitted",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class HashtagSummary(
    val tag: String,
    val count: Int
)
