package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.unwrapFirestoreThrowable
import com.example.data.UserRepository
import com.example.data.VideoEngagementRepository
import com.example.data.VideoRepository
import com.example.engine.RecommendationEngine
import com.example.model.CommentRecord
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FeedMode { DISCOVERY, FOLLOWING, LIVE }

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel(
    private val videoRepository: VideoRepository,
    private val engagementRepository: VideoEngagementRepository,
    private val userRepository: UserRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _feedMode = MutableStateFlow(FeedMode.DISCOVERY)
    val feedMode: StateFlow<FeedMode> = _feedMode.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _isClearMode = MutableStateFlow(false)
    val isClearMode: StateFlow<Boolean> = _isClearMode.asStateFlow()

    private val _captionsEnabled = MutableStateFlow(true)
    val captionsEnabled: StateFlow<Boolean> = _captionsEnabled.asStateFlow()

    private val _pageLimit = MutableStateFlow(20L)
    private val _refreshTrigger = MutableStateFlow(0)

    private val _activeCommentVideo = MutableStateFlow<VideoRecord?>(null)
    val activeCommentVideo: StateFlow<VideoRecord?> = _activeCommentVideo.asStateFlow()

    private val _resolvedUrls = MutableStateFlow<Map<String, String>>(emptyMap())
    val resolvedUrls: StateFlow<Map<String, String>> = _resolvedUrls.asStateFlow()

    private val _sessionPreferredHashtags = MutableStateFlow<Set<String>>(emptySet())

    private val followingIdsFlow = userRepository.observeFollowingIds(currentUserId)
        .catch { unwrapFirestoreThrowable(it) }

    private val blockedIdsFlow = userRepository.observeBlockedUsers(currentUserId)
        .map { list -> list.map { it.blockedUid }.toSet() }
        .catch { unwrapFirestoreThrowable(it) }

    val discoveryFeedState: StateFlow<UiState<List<VideoRecord>>> =
        combine(_pageLimit, _refreshTrigger) { limit, _ -> limit }
            .flatMapLatest { limit ->
                combine(
                    videoRepository.observePublicVideos(limit),
                    blockedIdsFlow,
                    followingIdsFlow,
                    _sessionPreferredHashtags
                ) { videos, blocked, following, prefTags ->
                    val visible = videos.filter { it.authorId !in blocked }
                    RecommendationEngine.rankForYou(visible, following, prefTags)
                }
            }
            .map<List<VideoRecord>, UiState<List<VideoRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load feed"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val followingFeedState: StateFlow<UiState<List<VideoRecord>>> =
        followingIdsFlow
            .flatMapLatest { followingIds ->
                combine(
                    videoRepository.observeFollowingVideos(currentUserId, followingIds),
                    blockedIdsFlow
                ) { videos, blocked ->
                    videos.filter { it.authorId !in blocked }
                }
            }
            .map<List<VideoRecord>, UiState<List<VideoRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load following feed"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val savedVideos: StateFlow<List<SavedVideo>> =
        videoRepository.observeSavedVideos(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val collections: StateFlow<List<SavedCollectionRecord>> =
        engagementRepository.observeCollections(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val likedVideoIds: StateFlow<Set<String>> =
        combine(discoveryFeedState, followingFeedState) { disc, foll ->
            val ids = mutableListOf<String>()
            if (disc is UiState.Success) ids.addAll(disc.data.map { it.id })
            if (foll is UiState.Success) ids.addAll(foll.data.map { it.id })
            ids.distinct()
        }
            .flatMapLatest { ids -> videoRepository.observeLikedVideoIds(currentUserId, ids) }
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val commentsState: StateFlow<UiState<List<CommentRecord>>> =
        _activeCommentVideo.flatMapLatest { video ->
            if (video == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                combine(
                    engagementRepository.observeComments(video.id),
                    blockedIdsFlow
                ) { comments, blocked ->
                    UiState.Success(comments.filter { it.authorId !in blocked }) as UiState<List<CommentRecord>>
                }.catch { error ->
                    val root = unwrapFirestoreThrowable(error)
                    emit(UiState.Error(root.localizedMessage ?: "Failed to load comments"))
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val recordedViewsThisSession = mutableSetOf<String>()

    fun setFeedMode(mode: FeedMode) {
        _feedMode.value = mode
    }

    fun toggleMute() {
        _isMuted.value = !_isMuted.value
    }

    fun toggleClearMode() {
        _isClearMode.value = !_isClearMode.value
    }

    fun toggleCaptions() {
        _captionsEnabled.value = !_captionsEnabled.value
    }

    fun loadMore() {
        _pageLimit.value = (_pageLimit.value + 15L).coerceAtMost(150L)
    }

    fun refresh() {
        _refreshTrigger.value += 1
    }

    fun prefetchAroundIndex(videos: List<VideoRecord>, activeIndex: Int) {
        val window = listOfNotNull(
            videos.getOrNull(activeIndex),
            videos.getOrNull(activeIndex + 1),
            videos.getOrNull(activeIndex + 2)
        )
        window.forEach { ensurePlayableUrl(it) }
    }

    fun ensurePlayableUrl(video: VideoRecord) {
        if (_resolvedUrls.value.containsKey(video.id)) return
        viewModelScope.launch {
            videoRepository.resolvePlayableUrl(video).onSuccess { url ->
                _resolvedUrls.value = _resolvedUrls.value + (video.id to url)
            }
        }
    }

    fun recordResponsibleView(video: VideoRecord) {
        if (video.privacy != "public") return
        if (recordedViewsThisSession.contains(video.id)) return
        recordedViewsThisSession.add(video.id)
        viewModelScope.launch {
            engagementRepository.recordResponsibleView(video.id)
        }
    }

    fun recordWatchTelemetry(video: VideoRecord, watchTimeMs: Long, completionPct: Int, replays: Int) {
        if (video.privacy != "public") return
        if (completionPct >= 65) {
            _sessionPreferredHashtags.value = (_sessionPreferredHashtags.value + video.hashtags.map { it.lowercase() }).take(20).toSet()
        }
        viewModelScope.launch {
            engagementRepository.recordWatchTelemetry(video.id, watchTimeMs, completionPct, replays)
        }
    }

    fun toggleLike(video: VideoRecord, myProfile: PublicProfile, onError: (String) -> Unit = {}) {
        viewModelScope.launch {
            engagementRepository.toggleLike(video, myProfile).onSuccess { liked ->
                if (liked) {
                    _sessionPreferredHashtags.value = (_sessionPreferredHashtags.value + video.hashtags.map { it.lowercase() }).take(20).toSet()
                }
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Failed to update like")
            }
        }
    }

    fun toggleSave(video: VideoRecord, onResult: (Result<Boolean>) -> Unit = {}) {
        viewModelScope.launch {
            onResult(engagementRepository.toggleSave(video))
        }
    }

    fun createAndSaveToCollection(name: String, video: VideoRecord, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = engagementRepository.createCollection(name)
            res.onSuccess { col ->
                onDone(engagementRepository.saveVideoToCollection(col.id, video))
            }.onFailure { err ->
                onDone(Result.failure(err))
            }
        }
    }

    fun saveToCollection(collectionId: String, video: VideoRecord, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onDone(engagementRepository.saveVideoToCollection(collectionId, video))
        }
    }

    fun openComments(video: VideoRecord?) {
        _activeCommentVideo.value = video
    }

    fun addComment(
        video: VideoRecord,
        myProfile: PublicProfile,
        text: String,
        parentComment: CommentRecord?,
        onDone: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            onDone(engagementRepository.addComment(video, myProfile, text, parentComment))
        }
    }

    fun togglePinComment(videoId: String, comment: CommentRecord, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onDone(engagementRepository.togglePinComment(videoId, comment))
        }
    }

    fun deleteComment(videoId: String, commentId: String, onDone: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            onDone(engagementRepository.deleteComment(videoId, commentId))
        }
    }

    fun toggleCommentLike(videoId: String, commentId: String) {
        viewModelScope.launch {
            engagementRepository.toggleCommentLike(videoId, commentId)
        }
    }
}
