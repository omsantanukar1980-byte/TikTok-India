package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.i18n.LocalAppStrings
import com.example.model.ConversationRecord
import com.example.model.DirectMessageRecord
import com.example.model.NotificationRecord
import com.example.model.PublicProfile
import com.example.ui.components.CreatorAvatar
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseSurfaceElevated
import com.example.ui.theme.PulseVoidBlack
import com.google.firebase.Timestamp
import java.text.DateFormat
import java.util.Date

@Composable
fun InboxScreen(
    myProfile: PublicProfile,
    conversationsState: UiState<List<ConversationRecord>>,
    notificationsState: UiState<List<NotificationRecord>>,
    selectedConversationId: String?,
    messagesState: UiState<List<DirectMessageRecord>>,
    isRefreshing: Boolean,
    onSelectConversation: (String?) -> Unit,
    onRefreshConversations: () -> Unit,
    onSendMessage: (conversationId: String, otherUserId: String, text: String) -> Unit,
    onMarkNotificationRead: (String) -> Unit,
    onMarkAllNotificationsRead: (List<String>) -> Unit,
    onOpenCreator: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .statusBarsPadding()
    ) {
        val isWide = maxWidth >= 680.dp

        if (!isWide && selectedConversationId != null) {
            BackHandler { onSelectConversation(null) }
            val activeConv = (conversationsState as? UiState.Success)?.data?.firstOrNull { it.id == selectedConversationId }
            ChatThreadPane(
                myProfile = myProfile,
                conversation = activeConv,
                messagesState = messagesState,
                showBackButton = true,
                onBack = { onSelectConversation(null) },
                onRefresh = onRefreshConversations,
                onSendMessage = { text ->
                    val otherUid = activeConv?.participantIds?.firstOrNull { it != myProfile.userId } ?: return@ChatThreadPane
                    onSendMessage(activeConv.id, otherUid, text)
                }
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(if (isWide) 0.42f else 1f)
                        .fillMaxHeight()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(strings.inboxTitle, style = MaterialTheme.typography.headlineMedium)
                        IconButton(
                            onClick = onRefreshConversations,
                            enabled = !isRefreshing,
                            modifier = Modifier.testTag("inbox_refresh_button")
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = strings.refresh)
                            }
                        }
                    }

                    PrimaryTabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text(strings.messagesTab) },
                            modifier = Modifier.testTag("inbox_tab_messages")
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text(strings.activityTab) },
                            modifier = Modifier.testTag("inbox_tab_activity")
                        )
                    }

                    if (selectedTab == 0) {
                        ConversationsListPane(
                            myUserId = myProfile.userId,
                            state = conversationsState,
                            selectedId = selectedConversationId,
                            onSelect = onSelectConversation
                        )
                    } else {
                        NotificationsListPane(
                            state = notificationsState,
                            onMarkRead = onMarkNotificationRead,
                            onMarkAllRead = onMarkAllNotificationsRead,
                            onOpenCreator = onOpenCreator
                        )
                    }
                }

                if (isWide) {
                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxHeight()
                            .width(1.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Box(modifier = Modifier.weight(0.58f).fillMaxHeight()) {
                        val activeConv = (conversationsState as? UiState.Success)?.data?.firstOrNull { it.id == selectedConversationId }
                        if (activeConv != null) {
                            ChatThreadPane(
                                myProfile = myProfile,
                                conversation = activeConv,
                                messagesState = messagesState,
                                showBackButton = false,
                                onBack = { onSelectConversation(null) },
                                onRefresh = onRefreshConversations,
                                onSendMessage = { text ->
                                    val otherUid = activeConv.participantIds.firstOrNull { it != myProfile.userId } ?: return@ChatThreadPane
                                    onSendMessage(activeConv.id, otherUid, text)
                                }
                            )
                        } else {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text(strings.noConversations, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationsListPane(
    myUserId: String,
    state: UiState<List<ConversationRecord>>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    when (state) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(state.message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(20.dp))
        }
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = strings.noConversations,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            text = strings.chatSyncNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                        )
                    }
                    items(state.data, key = { it.id }) { conv ->
                        val otherUid = conv.participantIds.firstOrNull { it != myUserId }.orEmpty()
                        val otherName = conv.participantNames[otherUid] ?: "Creator"
                        val otherAvatar = conv.participantAvatars[otherUid]
                        val isUnread = myUserId in conv.unreadBy

                        Card(
                            onClick = { onSelect(conv.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (conv.id == selectedId) PulseSurfaceElevated else MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("conversation_row_${conv.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CreatorAvatar(displayName = otherName, avatarUrl = otherAvatar, size = 46.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = otherName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = conv.lastMessageText.ifBlank { strings.startNewChatHint },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = formatShortTimestamp(conv.updatedAt ?: conv.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isUnread) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .background(PulseCoral, CircleShape)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ChatThreadPane(
    myProfile: PublicProfile,
    conversation: ConversationRecord?,
    messagesState: UiState<List<DirectMessageRecord>>,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onRefresh: () -> Unit,
    onSendMessage: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }
    val otherUid = conversation?.participantIds?.firstOrNull { it != myProfile.userId }.orEmpty()
    val otherName = conversation?.participantNames?.get(otherUid) ?: strings.startNewChatHint
    val otherAvatar = conversation?.participantAvatars?.get(otherUid)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showBackButton) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                }
                CreatorAvatar(displayName = otherName, avatarUrl = otherAvatar, size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Text(
                    text = otherName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = strings.refresh)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (messagesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(messagesState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(messagesState.data, key = { it.id }) { msg ->
                            val isMine = msg.senderId == myProfile.userId
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isMine) PulseCoral else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.padding(
                                        start = if (isMine) 56.dp else 0.dp,
                                        end = if (isMine) 0.dp else 56.dp
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = formatShortTimestamp(msg.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isMine) Color.White.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 1000) draft = it },
                placeholder = { Text(strings.messageHint) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )
            IconButton(
                onClick = {
                    val trimmed = draft.trim()
                    if (trimmed.isNotEmpty()) {
                        onSendMessage(trimmed)
                        draft = ""
                    }
                },
                enabled = draft.isNotBlank(),
                modifier = Modifier.testTag("chat_send_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = strings.send,
                    tint = if (draft.isNotBlank()) PulseCoral else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun NotificationsListPane(
    state: UiState<List<NotificationRecord>>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<String>) -> Unit,
    onOpenCreator: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    when (state) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
        }
        is UiState.Success -> {
            val items = state.data
            if (items.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(strings.noNotifications, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
                }
            } else {
                val unreadIds = items.filter { !it.read }.map { it.id }
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (unreadIds.isNotEmpty()) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onMarkAllRead(unreadIds) }) {
                                    Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.markAllRead)
                                }
                            }
                        }
                    }
                    items(items, key = { it.id }) { notif ->
                        val verb = when (notif.type) {
                            "like" -> strings.notifLiked
                            "comment" -> strings.notifCommented
                            "reply" -> strings.notifReplied
                            "follow" -> strings.notifFollowed
                            "gift" -> strings.notifGifted
                            else -> strings.notifMessaged
                        }
                        Card(
                            onClick = {
                                if (!notif.read) onMarkRead(notif.id)
                                onOpenCreator(notif.actorId)
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (!notif.read) PulseSurfaceElevated else MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CreatorAvatar(
                                    displayName = notif.actorDisplayName,
                                    avatarUrl = notif.actorAvatarUrl,
                                    size = 42.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "@${notif.actorUsername} $verb",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (!notif.read) FontWeight.Bold else FontWeight.Normal
                                    )
                                    notif.previewText?.takeIf { it.isNotBlank() }?.let { preview ->
                                        Text(
                                            text = preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Text(
                                    text = formatShortTimestamp(notif.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}

private fun formatShortTimestamp(ts: Timestamp?): String {
    if (ts == null) return ""
    return DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(ts.seconds * 1000L))
}
