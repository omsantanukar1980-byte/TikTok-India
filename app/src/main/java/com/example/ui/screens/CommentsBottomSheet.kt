package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.i18n.LocalAppStrings
import com.example.model.CommentRecord
import com.example.model.VideoRecord
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    video: VideoRecord,
    commentsState: UiState<List<CommentRecord>>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSendComment: (text: String, parentComment: CommentRecord?) -> Unit,
    onToggleCommentLike: (commentId: String) -> Unit,
    onTogglePinComment: (CommentRecord) -> Unit,
    onReplyWithVideo: (CommentRecord) -> Unit,
    onDeleteComment: (commentId: String) -> Unit,
    onCreatorClick: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<CommentRecord?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${strings.commentsTitle} (${formatCompactCount(video.commentsCount)})", style = MaterialTheme.typography.titleMedium)
                IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, contentDescription = strings.close) }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            when (commentsState) {
                is UiState.Loading -> Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                is UiState.Error -> Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) { Text(commentsState.message, color = MaterialTheme.colorScheme.error) }
                is UiState.Success -> {
                    val allComments = commentsState.data
                    if (allComments.isEmpty()) {
                        Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                            Text(strings.commentsEmpty, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        val topLevel = allComments.filter { it.parentCommentId == null }.sortedByDescending { it.pinned }
                        val repliesByParent = allComments.filter { it.parentCommentId != null }.groupBy { it.parentCommentId!! }

                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 380.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item { Spacer(Modifier.height(4.dp)) }
                            topLevel.forEach { comment ->
                                item(key = comment.id) {
                                    CommentRow(
                                        comment = comment,
                                        isReply = false,
                                        canPin = video.authorId == currentUserId,
                                        canDelete = comment.authorId == currentUserId || video.authorId == currentUserId,
                                        onCreatorClick = { onCreatorClick(comment.authorId) },
                                        onReplyClick = { replyingTo = comment },
                                        onReplyVideoClick = { onReplyWithVideo(comment) },
                                        onPinClick = { onTogglePinComment(comment) },
                                        onLikeClick = { onToggleCommentLike(comment.id) },
                                        onDeleteClick = { onDeleteComment(comment.id) }
                                    )
                                }
                                val replies = repliesByParent[comment.id].orEmpty()
                                items(replies, key = { it.id }) { reply ->
                                    CommentRow(
                                        comment = reply,
                                        isReply = true,
                                        canPin = false,
                                        canDelete = reply.authorId == currentUserId || video.authorId == currentUserId,
                                        onCreatorClick = { onCreatorClick(reply.authorId) },
                                        onReplyClick = { replyingTo = comment },
                                        onReplyVideoClick = { onReplyWithVideo(reply) },
                                        onPinClick = {},
                                        onLikeClick = { onToggleCommentLike(reply.id) },
                                        onDeleteClick = { onDeleteComment(reply.id) }
                                    )
                                }
                            }
                            item { Spacer(Modifier.height(8.dp)) }
                        }
                    }
                }
            }

            replyingTo?.let { target ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(8.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strings.replyingTo} @${target.authorUsername}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
                    TextButton(onClick = { replyingTo = null }) { Text(strings.cancelReply) }
                }
                Spacer(Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 300) commentText = it },
                    placeholder = { Text(if (replyingTo != null) strings.replyHint else strings.commentHint) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("comment_input")
                )
                IconButton(
                    onClick = {
                        val text = commentText.trim()
                        if (text.isNotEmpty()) {
                            onSendComment(text, replyingTo)
                            commentText = ""
                            replyingTo = null
                        }
                    },
                    enabled = commentText.isNotBlank(),
                    modifier = Modifier.testTag("send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.send,
                        tint = if (commentText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: CommentRecord,
    isReply: Boolean,
    canPin: Boolean,
    canDelete: Boolean,
    onCreatorClick: () -> Unit,
    onReplyClick: () -> Unit,
    onReplyVideoClick: () -> Unit,
    onPinClick: () -> Unit,
    onLikeClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (isReply) 36.dp else 0.dp),
        verticalAlignment = Alignment.Top
    ) {
        CreatorAvatar(
            displayName = comment.authorDisplayName,
            avatarUrl = comment.authorAvatarUrl,
            size = if (isReply) 28.dp else 36.dp,
            modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onCreatorClick)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "@${comment.authorUsername}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.minimumInteractiveComponentSize().clickable(onClick = onCreatorClick)
                )
                if (comment.pinned) {
                    Surface(shape = RoundedCornerShape(6.dp), color = PulseCoral.copy(alpha = 0.2f)) {
                        Text(strings.pinnedBadge, style = MaterialTheme.typography.labelSmall, color = PulseCoral, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            Text(
                text = if (comment.replyToUsername != null) "@${comment.replyToUsername} ${comment.text}" else comment.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onReplyClick) { Text(strings.replyAction, style = MaterialTheme.typography.labelMedium) }
                IconButton(onClick = onReplyVideoClick) {
                    Icon(Icons.Default.Videocam, contentDescription = strings.replyWithVideo, modifier = Modifier.size(18.dp), tint = PulseCyan)
                }
                if (canPin) {
                    IconButton(onClick = onPinClick) {
                        Icon(
                            Icons.Default.PushPin,
                            contentDescription = if (comment.pinned) strings.unpinComment else strings.pinComment,
                            modifier = Modifier.size(18.dp),
                            tint = if (comment.pinned) PulseCoral else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (canDelete) {
                    IconButton(onClick = onDeleteClick) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onLikeClick) {
                Icon(
                    imageVector = if (comment.likesCount > 0L) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = strings.likeVideo,
                    modifier = Modifier.size(18.dp),
                    tint = if (comment.likesCount > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (comment.likesCount > 0L) {
                Text(formatCompactCount(comment.likesCount), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
