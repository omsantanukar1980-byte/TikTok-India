package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.unwrapFirestoreThrowable
import com.example.data.LiveAndPromoteRepository
import com.example.data.UserRepository
import com.example.data.VideoRepository
import com.example.model.HashtagSummary
import com.example.model.PublicProfile
import com.example.model.SoundRecord
import com.example.model.VideoRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DiscoverViewModel(
    private val videoRepository: VideoRepository,
    private val userRepository: UserRepository,
    private val liveAndPromoteRepository: LiveAndPromoteRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val _creatorsResult = MutableStateFlow<UiState<List<PublicProfile>>>(UiState.Success(emptyList()))
    val creatorsResult: StateFlow<UiState<List<PublicProfile>>> = _creatorsResult.asStateFlow()

    private val blockedIdsFlow = userRepository.observeBlockedUsers(currentUserId)
        .mapToSet()

    private val allPublicVideosFlow = videoRepository.observePublicVideos(120L)
        .catch { unwrapFirestoreThrowable(it) }

    val matchingVideos: StateFlow<UiState<List<VideoRecord>>> =
        combine(allPublicVideosFlow, blockedIdsFlow, _query) { videos, blocked, q ->
            val clean = q.trim().lowercase().removePrefix("#")
            val visible = videos.filter { it.authorId !in blocked }
            if (clean.isBlank()) {
                visible
            } else {
                visible.filter { v ->
                    v.caption.lowercase().contains(clean) ||
                        v.authorUsername.lowercase().contains(clean) ||
                        v.authorDisplayName.lowercase().contains(clean) ||
                        v.soundTitle.lowercase().contains(clean) ||
                        v.hashtags.any { it.lowercase().contains(clean) }
                }
            }
        }
            .mapToUiState()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val matchingSounds: StateFlow<List<SoundRecord>> =
        combine(
            liveAndPromoteRepository.observeSounds().catch { unwrapFirestoreThrowable(it) },
            _query
        ) { sounds, q ->
            val clean = q.trim().lowercase()
            if (clean.isBlank()) sounds
            else sounds.filter {
                it.title.lowercase().contains(clean) || it.creatorUsername.lowercase().contains(clean)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeHashtags: StateFlow<List<HashtagSummary>> =
        combine(allPublicVideosFlow, blockedIdsFlow) { videos, blocked ->
            val counts = mutableMapOf<String, Int>()
            videos.filter { it.authorId !in blocked }.forEach { video ->
                video.hashtags.forEach { tag ->
                    val normalized = tag.trim().lowercase()
                    if (normalized.isNotEmpty()) {
                        counts[normalized] = (counts[normalized] ?: 0) + 1
                    }
                }
            }
            counts.entries.sortedByDescending { it.value }.map { HashtagSummary(it.key, it.value) }
        }
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        searchCreators("")
    }

    fun updateQuery(newQuery: String) {
        _query.value = newQuery
        searchCreators(newQuery)
    }

    fun searchCreators(rawQuery: String = _query.value) {
        viewModelScope.launch {
            _creatorsResult.value = UiState.Loading
            userRepository.searchPublicCreators(rawQuery)
                .onSuccess { list ->
                    _creatorsResult.value = UiState.Success(list.filter { it.userId != currentUserId })
                }
                .onFailure { err ->
                    _creatorsResult.value = UiState.Error(err.localizedMessage ?: "Search failed")
                }
        }
    }

    fun videosForSound(soundTitle: String): List<VideoRecord> {
        val list = (matchingVideos.value as? UiState.Success)?.data.orEmpty()
        return list.filter { it.soundTitle.equals(soundTitle, ignoreCase = true) }
    }

    fun videosForHashtag(tag: String): List<VideoRecord> {
        val clean = tag.trim().lowercase().removePrefix("#")
        val list = (matchingVideos.value as? UiState.Success)?.data.orEmpty()
        return list.filter { v -> v.hashtags.any { it.equals(clean, ignoreCase = true) } }
    }

    private fun kotlinx.coroutines.flow.Flow<List<com.example.model.BlockedUserRecord>>.mapToSet() =
        kotlinx.coroutines.flow.flow {
            collect { list -> emit(list.map { it.blockedUid }.toSet()) }
        }.catch { unwrapFirestoreThrowable(it) }

    private fun <T> kotlinx.coroutines.flow.Flow<T>.mapToUiState(): kotlinx.coroutines.flow.Flow<UiState<T>> =
        kotlinx.coroutines.flow.flow<UiState<T>> {
            collect { value -> emit(UiState.Success(value)) }
        }.catch { err ->
            val root = unwrapFirestoreThrowable(err)
            emit(UiState.Error(root.localizedMessage ?: "Failed to load discovery results"))
        }
}
