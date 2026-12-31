package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.core.unwrapFirestoreThrowable
import com.example.model.AccountType
import com.example.model.BlockedUserRecord
import com.example.model.FollowRecord
import com.example.model.PrivacyMode
import com.example.model.PrivateUserAccount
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

class UserRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in.")

    fun observePublicProfile(userId: String): Flow<PublicProfile?> =
        db.collection("public_profiles").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid != null) {
                    handleFirestoreError(unwrapped, OperationType.GET, "public_profiles/$userId")
                }
                throw unwrapped
            }

    fun observePrivateAccount(userId: String): Flow<PrivateUserAccount?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(PrivateUserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.GET, "users/$userId")
                }
                throw unwrapped
            }

    suspend fun getPublicProfile(userId: String): Result<PublicProfile?> = try {
        requireUserId()
        val snap = db.collection("public_profiles").document(userId).get().await()
        val profile = if (snap.exists()) {
            snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } else {
            null
        }
        Result.success(profile)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "public_profiles/$userId")
        Result.failure(e)
    }

    suspend fun saveProfile(
        rawUsername: String,
        rawDisplayName: String,
        rawBio: String,
        rawAvatarUrl: String?,
        privacyMode: PrivacyMode,
        languageCode: String,
        reducedMotion: Boolean,
        accountType: AccountType = AccountType.CREATOR,
        businessCategory: String? = null,
        businessWebsite: String? = null
    ): Result<PublicProfile> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val username = rawUsername.trim().lowercase()
        val displayName = rawDisplayName.trim()
        val bio = rawBio.trim()
        val avatarUrl = rawAvatarUrl?.trim()?.takeIf { it.isNotEmpty() }
        val cleanCategory = businessCategory?.trim()?.take(48)?.takeIf { it.isNotEmpty() }
        val cleanWebsite = businessWebsite?.trim()?.take(300)?.takeIf { it.isNotEmpty() }

        return try {
            require(username.matches(Regex("^[a-z0-9_]{3,24}$"))) {
                "Username must be 3-24 lowercase letters, numbers, or underscores."
            }
            require(displayName.length in 1..50) { "Display name must be 1-50 characters." }
            require(bio.length <= 200) { "Bio must be 200 characters or fewer." }
            if (avatarUrl != null) {
                require(avatarUrl.length <= 500 && (avatarUrl.startsWith("https://") || avatarUrl.startsWith("http://"))) {
                    "Avatar URL must start with https://"
                }
            }
            if (cleanWebsite != null) {
                require(cleanWebsite.startsWith("https://") || cleanWebsite.startsWith("http://")) {
                    "Business website must start with https://"
                }
            }

            val existingProfileSnap = db.collection("public_profiles").document(uid).get().await()
            val existingProfile = existingProfileSnap.toObject(PublicProfile::class.java)
            val oldUsername = existingProfile?.username

            if (oldUsername != username) {
                val usernameDoc = db.collection("usernames").document(username).get().await()
                if (usernameDoc.exists() && usernameDoc.getString("userId") != uid) {
                    return Result.failure(IllegalStateException("USERNAME_TAKEN"))
                }
            }

            val batch = db.batch()
            if (oldUsername != username) {
                if (!oldUsername.isNullOrBlank()) {
                    batch.delete(db.collection("usernames").document(oldUsername))
                }
                batch.set(
                    db.collection("usernames").document(username),
                    mapOf(
                        "userId" to uid,
                        "username" to username,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val profileRef = db.collection("public_profiles").document(uid)
            if (!existingProfileSnap.exists()) {
                val newProfile = PublicProfile(
                    id = uid,
                    userId = uid,
                    username = username,
                    displayName = displayName,
                    bio = bio,
                    avatarUrl = avatarUrl,
                    privacyMode = privacyMode.wireValue,
                    accountType = accountType.wireValue,
                    businessCategory = cleanCategory,
                    businessWebsite = cleanWebsite,
                    verified = false
                )
                batch.set(profileRef, newProfile.toCreateMap())
            } else {
                val updateMap = buildMap<String, Any> {
                    put("username", username)
                    put("displayName", displayName)
                    put("bio", bio)
                    put("privacyMode", privacyMode.wireValue)
                    put("accountType", accountType.wireValue)
                    put("businessCategory", cleanCategory ?: "")
                    put("businessWebsite", cleanWebsite ?: "")
                    put("updatedAt", FieldValue.serverTimestamp())
                    if (avatarUrl != null) {
                        put("avatarUrl", avatarUrl)
                    } else if (existingProfile?.avatarUrl != null) {
                        put("avatarUrl", "")
                    }
                }
                batch.update(profileRef, updateMap)
            }

            val accountRef = db.collection("users").document(uid)
            val accountSnap = accountRef.get().await()
            val email = auth.currentUser?.email?.takeIf { it.isNotBlank() }
            if (!accountSnap.exists()) {
                val accountMap = buildMap<String, Any> {
                    put("userId", uid)
                    email?.let { put("email", it) }
                    put("languageCode", languageCode)
                    put("reducedMotion", reducedMotion)
                    put("payoutProvider", "none")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.set(accountRef, accountMap)
            } else {
                val accountUpdate = buildMap<String, Any> {
                    email?.let { put("email", it) }
                    put("languageCode", languageCode)
                    put("reducedMotion", reducedMotion)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                batch.update(accountRef, accountUpdate)
            }

            batch.commit().await()
            val savedSnap = profileRef.get().await()
            val savedProfile = savedSnap.toObject(
                PublicProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: PublicProfile(
                id = uid,
                userId = uid,
                username = username,
                displayName = displayName,
                bio = bio,
                avatarUrl = avatarUrl,
                privacyMode = privacyMode.wireValue,
                accountType = accountType.wireValue,
                businessCategory = cleanCategory,
                businessWebsite = cleanWebsite
            )
            Result.success(savedProfile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "public_profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateBusinessProfile(
        accountType: AccountType,
        businessCategory: String,
        businessWebsite: String
    ): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanWebsite = businessWebsite.trim().take(300)
        if (cleanWebsite.isNotEmpty() && !cleanWebsite.startsWith("https://") && !cleanWebsite.startsWith("http://")) {
            return Result.failure(IllegalArgumentException("Website must start with https://"))
        }
        return try {
            db.collection("public_profiles").document(uid).update(
                mapOf(
                    "accountType" to accountType.wireValue,
                    "businessCategory" to businessCategory.trim().take(48),
                    "businessWebsite" to cleanWebsite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "public_profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updatePayoutHook(provider: String, handle: String): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (provider !in listOf("none", "razorpay", "stripe")) {
            return Result.failure(IllegalArgumentException("Invalid payout provider"))
        }
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "payoutProvider" to provider,
                    "payoutHandle" to handle.trim().take(120),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateAccountPreferences(languageCode: String, reducedMotion: Boolean): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val accountRef = db.collection("users").document(uid)
            val snap = accountRef.get().await()
            if (snap.exists()) {
                accountRef.update(
                    mapOf(
                        "languageCode" to languageCode,
                        "reducedMotion" to reducedMotion,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val map = buildMap<String, Any> {
                    put("userId", uid)
                    auth.currentUser?.email?.takeIf { it.isNotBlank() }?.let { put("email", it) }
                    put("languageCode", languageCode)
                    put("reducedMotion", reducedMotion)
                    put("payoutProvider", "none")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                accountRef.set(map).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun searchPublicCreators(query: String): Result<List<PublicProfile>> = try {
        requireUserId()
        val snap = db.collection("public_profiles")
            .whereEqualTo("privacyMode", PrivacyMode.PUBLIC.wireValue)
            .limit(80)
            .get()
            .await()
        val normalized = query.trim().lowercase().removePrefix("@")
        val profiles = snap.toObjects(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { profile ->
                normalized.isBlank() ||
                    profile.username.lowercase().contains(normalized) ||
                    profile.displayName.lowercase().contains(normalized) ||
                    profile.bio.lowercase().contains(normalized) ||
                    profile.businessCategory.orEmpty().lowercase().contains(normalized)
            }
            .sortedByDescending { it.followersCount }
        Result.success(profiles)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "public_profiles")
        Result.failure(e)
    }

    fun observeFollowingIds(userId: String): Flow<Set<String>> =
        db.collection("follows")
            .whereEqualTo("followerId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FollowRecord::class.java).map { it.followingId }.toSet()
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "follows")
                }
                throw unwrapped
            }

    suspend fun toggleFollow(
        myProfile: PublicProfile,
        targetUserId: String,
        currentlyFollowing: Boolean
    ): Result<Boolean> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (myUid == targetUserId) return Result.failure(IllegalArgumentException("Cannot follow yourself."))

        val followId = "${myUid}_${targetUserId}"
        val followRef = db.collection("follows").document(followId)
        val targetProfileRef = db.collection("public_profiles").document(targetUserId)
        val myProfileRef = db.collection("public_profiles").document(myUid)

        return try {
            val existingFollow = followRef.get().await()
            val batch = db.batch()
            val newState: Boolean
            if (existingFollow.exists() || currentlyFollowing) {
                if (!existingFollow.exists()) return Result.success(false)
                batch.delete(followRef)
                batch.update(
                    targetProfileRef,
                    mapOf("followersCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    myProfileRef,
                    mapOf("followingCount" to FieldValue.increment(-1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                newState = false
            } else {
                batch.set(
                    followRef,
                    mapOf("followerId" to myUid, "followingId" to targetUserId, "createdAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    targetProfileRef,
                    mapOf("followersCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                batch.update(
                    myProfileRef,
                    mapOf("followingCount" to FieldValue.increment(1L), "updatedAt" to FieldValue.serverTimestamp())
                )
                val notifId = "follow_${myUid}_${System.currentTimeMillis()}"
                val notifMap = buildMap<String, Any> {
                    put("recipientId", targetUserId)
                    put("actorId", myUid)
                    put("actorUsername", myProfile.username)
                    put("actorDisplayName", myProfile.displayName)
                    myProfile.avatarUrl?.takeIf { it.isNotBlank() }?.let { put("actorAvatarUrl", it) }
                    put("type", "follow")
                    put("read", false)
                    put("createdAt", FieldValue.serverTimestamp())
                }
                batch.set(
                    db.collection("users").document(targetUserId).collection("notifications").document(notifId),
                    notifMap
                )
                newState = true
            }
            batch.commit().await()
            Result.success(newState)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "follows/$followId")
            Result.failure(e)
        }
    }

    fun observeBlockedUsers(userId: String): Flow<List<BlockedUserRecord>> =
        db.collection("users").document(userId).collection("blocks")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(BlockedUserRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreThrowable(error)
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "users/$userId/blocks")
                }
                throw unwrapped
            }

    suspend fun blockUser(targetUid: String, targetUsername: String): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        if (myUid == targetUid) return Result.failure(IllegalArgumentException("Cannot block yourself."))
        return try {
            db.collection("users").document(myUid).collection("blocks").document(targetUid)
                .set(
                    mapOf(
                        "blockedUid" to targetUid,
                        "blockedUsername" to targetUsername.take(24),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$myUid/blocks/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            db.collection("users").document(myUid).collection("blocks").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$myUid/blocks/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String?
    ): Result<Unit> {
        val myUid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        return try {
            val payload = buildMap<String, Any> {
                put("reporterId", myUid)
                put("targetType", targetType)
                put("targetId", targetId)
                put("reason", reason.take(80))
                details?.trim()?.takeIf { it.isNotEmpty() }?.let { put("details", it.take(500)) }
                put("status", "submitted")
                put("createdAt", FieldValue.serverTimestamp())
            }
            db.collection("reports").document(reportId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports/$reportId")
            Result.failure(e)
        }
    }
}
