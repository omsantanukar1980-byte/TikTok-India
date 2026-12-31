package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.unwrapFirestoreThrowable
import com.example.data.InboxRepository
import com.example.data.UserRepository
import com.example.model.ConversationRecord
import com.example.model.DirectMessageRecord
import com.example.model.NotificationRecord
import com.example.model.PublicProfile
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

@OptIn(ExperimentalCoroutinesApi::class)
class InboxViewModel(
    private val inboxRepository: InboxRepository,
    private val userRepository: UserRepository,
    private val currentUserId: String
) : ViewModel() {

    private val _selectedConversationId = MutableStateFlow<String?>(null)
    val selectedConversationId: StateFlow<String?> = _selectedConversationId.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val blockedIdsFlow = userRepository.observeBlockedUsers(currentUserId)
        .map { list -> list.map { it.blockedUid }.toSet() }
        .catch { unwrapFirestoreThrowable(it) }

    val conversationsState: StateFlow<UiState<List<ConversationRecord>>> =
        combine(
            inboxRepository.observeConversations(currentUserId),
            blockedIdsFlow
        ) { list, blocked ->
            list.filter { conv -> conv.participantIds.none { it in blocked } }
        }
            .map<List<ConversationRecord>, UiState<List<ConversationRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load conversations"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<NotificationRecord>>> =
        combine(
            inboxRepository.observeNotifications(currentUserId),
            blockedIdsFlow
        ) { list, blocked ->
            list.filter { it.actorId !in blocked }
        }
            .map<List<NotificationRecord>, UiState<List<NotificationRecord>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreThrowable(error)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load notifications"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<DirectMessageRecord>>> =
        _selectedConversationId.flatMapLatest { convId ->
            if (convId == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                inboxRepository.observeMessages(convId, currentUserId)
                    .map<List<DirectMessageRecord>, UiState<List<DirectMessageRecord>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreThrowable(error)
                        emit(UiState.Error(root.localizedMessage ?: "Failed to load messages"))
                    }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    fun selectConversation(conversationId: String?) {
        _selectedConversationId.value = conversationId
        if (conversationId != null) {
            viewModelScope.launch {
                inboxRepository.markConversationRead(conversationId)
            }
        }
    }

    fun openConversationWith(
        myProfile: PublicProfile,
        otherProfile: PublicProfile,
        onOpened: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            inboxRepository.openOrCreateConversation(myProfile, otherProfile)
                .onSuccess { convId ->
                    _selectedConversationId.value = convId
                    inboxRepository.markConversationRead(convId)
                    onOpened(convId)
                }
                .onFailure { err ->
                    onError(err.localizedMessage ?: "Could not open conversation")
                }
        }
    }

    fun sendMessage(
        conversationId: String,
        myProfile: PublicProfile,
        otherUserId: String,
        text: String,
        onDone: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val res = inboxRepository.sendMessage(conversationId, myProfile, otherUserId, text)
            onDone(res)
        }
    }

    fun refreshConversations() {
        viewModelScope.launch {
            _isRefreshing.value = true
            inboxRepository.refreshConversations(currentUserId)
            _isRefreshing.value = false
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            inboxRepository.markNotificationRead(id)
        }
    }

    fun markAllNotificationsRead(unreadIds: List<String>) {
        viewModelScope.launch {
            inboxRepository.markAllNotificationsRead(unreadIds)
        }
    }
}
