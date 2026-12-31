package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.unwrapFirestoreThrowable
import com.example.data.UserRepository
import com.example.data.VideoEngagementRepository
import com.example.data.VideoRepository
import com.example.model.PublicProfile
import com.example.model.SavedCollectionRecord
import com.example.model.SavedVideo
import com.example.model.VideoRecord
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModel(
    private val userRepository: UserRepository,
    private val videoRepository: VideoRepository,
    private val engagementRepository: VideoEngagementRepository,
    private val targetUserId: String,
    private val isOwnProfile: Boolean
) : ViewModel() {

    val profileState: StateFlow<UiState<PublicProfile?>> =
        userRepository.observePublicProfile(targetUserId)
            .map<PublicProfile?, UiState<PublicProfile?>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val videosState: StateFlow<UiState<List<VideoRecord>>> =
        (if (isOwnProfile) {
            videoRepository.observeMyLibraryVideos(targetUserId)
        } else {
            videoRepository.observeCreatorPublicVideos(targetUserId)
        })
            .map<List<VideoRecord>, UiState<List<VideoRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load posts"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val likedVideosState: StateFlow<List<SavedVideo>> =
        if (isOwnProfile) {
            videoRepository.observeLikedVideos(targetUserId)
                .catch { unwrapFirestoreThrowable(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    val savedVideosState: StateFlow<List<SavedVideo>> =
        if (isOwnProfile) {
            videoRepository.observeSavedVideos(targetUserId)
                .catch { unwrapFirestoreThrowable(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    val collectionsState: StateFlow<List<SavedCollectionRecord>> =
        if (isOwnProfile) {
            engagementRepository.observeCollections(targetUserId)
                .catch { unwrapFirestoreThrowable(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())
        } else {
            MutableStateFlow(emptyList())
        }

    private val _selectedCollectionId = MutableStateFlow<String?>(null)
    val selectedCollectionId: StateFlow<String?> = _selectedCollectionId.asStateFlow()

    val selectedCollectionItems: StateFlow<List<SavedVideo>> =
        _selectedCollectionId.flatMapLatest { colId ->
            if (!isOwnProfile || colId == null) flowOf(emptyList())
            else engagementRepository.observeCollectionItems(targetUserId, colId)
                .catch { unwrapFirestoreThrowable(it) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectCollection(collectionId: String?) {
        _selectedCollectionId.value = collectionId
    }

    fun createCollection(name: String, onDone: (Result<SavedCollectionRecord>) -> Unit) {
        viewModelScope.launch {
            onDone(engagementRepository.createCollection(name))
        }
    }

    fun updateVideoMetadata(
        video: VideoRecord,
        caption: String,
        hashtagsRaw: String,
        soundTitle: String,
        onDone: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onDone(videoRepository.updateVideoMetadata(video, caption, hashtagsRaw, soundTitle))
        }
    }

    fun deleteVideo(video: VideoRecord, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(videoRepository.deleteVideo(video))
        }
    }
}
