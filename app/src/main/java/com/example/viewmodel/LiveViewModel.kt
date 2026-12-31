package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.unwrapFirestoreThrowable
import com.example.data.LiveAndPromoteRepository
import com.example.model.LiveChatMessageRecord
import com.example.model.LiveStreamRecord
import com.example.model.PublicProfile
import com.example.model.VirtualGiftCatalogItem
import com.example.model.WalletSummaryRecord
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
class LiveViewModel(
    private val liveRepo: LiveAndPromoteRepository,
    private val currentUserId: String
) : ViewModel() {

    val liveStreamsState: StateFlow<UiState<List<LiveStreamRecord>>> =
        liveRepo.observeLiveStreams()
            .map<List<LiveStreamRecord>, UiState<List<LiveStreamRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load LIVE rooms"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val walletState: StateFlow<WalletSummaryRecord?> =
        liveRepo.observeWallet(currentUserId)
            .catch { unwrapFirestoreThrowable(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _activeStreamId = MutableStateFlow<String?>(null)
    val activeStreamId: StateFlow<String?> = _activeStreamId.asStateFlow()

    val liveChatState: StateFlow<List<LiveChatMessageRecord>> =
        _activeStreamId.flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else liveRepo.observeLiveChat(id).catch { unwrapFirestoreThrowable(it) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            liveRepo.ensureStarterWallet(currentUserId)
        }
    }

    fun startLiveStream(
        host: PublicProfile,
        title: String,
        category: String,
        playbackUrl: String?,
        onResult: (Result<LiveStreamRecord>) -> Unit
    ) {
        viewModelScope.launch {
            val res = liveRepo.startLiveStream(host, title, category, playbackUrl)
            res.onSuccess { stream ->
                _activeStreamId.value = stream.id
            }
            onResult(res)
        }
    }

    fun enterStream(streamId: String) {
        val prev = _activeStreamId.value
        if (prev == streamId) return
        _activeStreamId.value = streamId
        viewModelScope.launch {
            if (prev != null) liveRepo.updateViewerPresence(prev, -1L)
            liveRepo.updateViewerPresence(streamId, 1L)
        }
    }

    fun leaveStream() {
        val current = _activeStreamId.value ?: return
        _activeStreamId.value = null
        viewModelScope.launch {
            liveRepo.updateViewerPresence(current, -1L)
        }
    }

    fun endLiveStream(streamId: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = liveRepo.endLiveStream(streamId)
            res.onSuccess {
                if (_activeStreamId.value == streamId) _activeStreamId.value = null
            }
            onResult(res)
        }
    }

    fun sendChat(streamId: String, sender: PublicProfile, text: String, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(liveRepo.sendLiveChatMessage(streamId, sender, text))
        }
    }

    fun sendGift(stream: LiveStreamRecord, sender: PublicProfile, gift: VirtualGiftCatalogItem, onResult: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            onResult(liveRepo.sendVirtualGift(stream, sender, gift))
        }
    }
}
