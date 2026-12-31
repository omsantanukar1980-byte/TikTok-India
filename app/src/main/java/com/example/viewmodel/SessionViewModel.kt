package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.PreferencesStore
import com.example.core.UiState
import com.example.core.unwrapFirestoreThrowable
import com.example.data.UserRepository
import com.example.i18n.AppLanguage
import com.example.model.AccountType
import com.example.model.BlockedUserRecord
import com.example.model.PrivacyMode
import com.example.model.PrivateUserAccount
import com.example.model.PublicProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SessionViewModel(
    private val userRepository: UserRepository,
    private val preferencesStore: PreferencesStore,
    private val currentUserId: String
) : ViewModel() {

    val myProfileState: StateFlow<UiState<PublicProfile?>> =
        userRepository.observePublicProfile(currentUserId)
            .map<PublicProfile?, UiState<PublicProfile?>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val myAccountState: StateFlow<PrivateUserAccount?> =
        userRepository.observePrivateAccount(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val followingIds: StateFlow<Set<String>> =
        userRepository.observeFollowingIds(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val blockedUsers: StateFlow<List<BlockedUserRecord>> =
        userRepository.observeBlockedUsers(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _profileSaveLoading = MutableStateFlow(false)
    val profileSaveLoading: StateFlow<Boolean> = _profileSaveLoading.asStateFlow()

    private val _profileSaveError = MutableStateFlow<String?>(null)
    val profileSaveError: StateFlow<String?> = _profileSaveError.asStateFlow()

    fun clearProfileError() {
        _profileSaveError.value = null
    }

    fun saveProfile(
        username: String,
        displayName: String,
        bio: String,
        avatarUrl: String?,
        privacyMode: PrivacyMode,
        language: AppLanguage,
        reducedMotion: Boolean,
        accountType: AccountType = AccountType.CREATOR,
        businessCategory: String? = null,
        businessWebsite: String? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _profileSaveLoading.value = true
            _profileSaveError.value = null
            val result = userRepository.saveProfile(
                rawUsername = username,
                rawDisplayName = displayName,
                rawBio = bio,
                rawAvatarUrl = avatarUrl,
                privacyMode = privacyMode,
                languageCode = language.code,
                reducedMotion = reducedMotion,
                accountType = accountType,
                businessCategory = businessCategory,
                businessWebsite = businessWebsite
            )
            _profileSaveLoading.value = false
            result.onSuccess {
                preferencesStore.setLanguageCode(language.code)
                preferencesStore.setReducedMotion(reducedMotion)
                onSuccess()
            }.onFailure { err ->
                _profileSaveError.value = err.message ?: "Failed to save profile"
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferencesStore.setLanguageCode(language.code)
            val reduced = myAccountState.value?.reducedMotion ?: false
            userRepository.updateAccountPreferences(language.code, reduced)
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch {
            preferencesStore.setReducedMotion(enabled)
            val lang = myAccountState.value?.languageCode ?: "en"
            userRepository.updateAccountPreferences(lang, enabled)
        }
    }

    fun toggleFollow(myProfile: PublicProfile, targetUserId: String, currentlyFollowing: Boolean, onDone: (Result<Boolean>) -> Unit = {}) {
        viewModelScope.launch {
            onDone(userRepository.toggleFollow(myProfile, targetUserId, currentlyFollowing))
        }
    }

    fun blockUser(targetUid: String, targetUsername: String, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onDone(userRepository.blockUser(targetUid, targetUsername))
        }
    }

    fun unblockUser(targetUid: String, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onDone(userRepository.unblockUser(targetUid))
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String?,
        onDone: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onDone(userRepository.submitReport(targetType, targetId, reason, details))
        }
    }
}
