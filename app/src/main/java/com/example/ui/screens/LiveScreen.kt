package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.core.UiState
import com.example.i18n.LocalAppStrings
import com.example.integrations.ExternalServiceHooks
import com.example.model.LiveChatMessageRecord
import com.example.model.LiveStreamRecord
import com.example.model.PublicProfile
import com.example.model.VirtualGiftCatalog
import com.example.model.VirtualGiftCatalogItem
import com.example.model.WalletSummaryRecord
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseSurfaceElevated
import com.example.ui.theme.PulseVoidBlack

@Composable
fun LiveScreen(
    myProfile: PublicProfile,
    liveStreamsState: UiState<List<LiveStreamRecord>>,
    activeStreamId: String?,
    liveChatMessages: List<LiveChatMessageRecord>,
    wallet: WalletSummaryRecord?,
    onBack: () -> Unit,
    onEnterStream: (String) -> Unit,
    onLeaveStream: () -> Unit,
    onStartLiveStream: (title: String, category: String, playbackUrl: String?) -> Unit,
    onEndLiveStream: (String) -> Unit,
    onSendChat: (streamId: String, text: String) -> Unit,
    onSendGift: (LiveStreamRecord, VirtualGiftCatalogItem) -> Unit
) {
    val strings = LocalAppStrings.current
    var showGoLiveDialog by remember { mutableStateOf(false) }

    val activeStream = (liveStreamsState as? UiState.Success)?.data
        ?.firstOrNull { it.id == activeStreamId }

    if (activeStream != null) {
        LiveRoomView(
            stream = activeStream,
            myProfile = myProfile,
            chatMessages = liveChatMessages,
            wallet = wallet,
            onLeave = onLeaveStream,
            onEndStream = { onEndLiveStream(activeStream.id) },
            onSendChat = { text -> onSendChat(activeStream.id, text) },
            onSendGift = { gift -> onSendGift(activeStream, gift) }
        )
        return
    }

    BackHandler(onBack = onBack)
    val webrtcHook = remember {
        ExternalServiceHooks.inspectAll().firstOrNull { it.id == "live_broadcast" }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("live_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                    }
                    Text(
                        text = strings.liveTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = PulseSurfaceElevated
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = PulseAmber, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${wallet?.coinsBalance ?: 500L}",
                                style = MaterialTheme.typography.labelLarge,
                                color = PulseAmber
                            )
                        }
                    }
                    Button(
                        onClick = { showGoLiveDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("go_live_button")
                    ) {
                        Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.goLiveAction)
                    }
                }
            }

            webrtcHook?.let { hook ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "${hook.title}: ${hook.fallbackBehavior}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            when (liveStreamsState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(liveStreamsState.message, color = MaterialTheme.colorScheme.error)
                }
                is UiState.Success -> {
                    if (liveStreamsState.data.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.LiveTv, contentDescription = null, modifier = Modifier.size(54.dp), tint = PulseCoral)
                                Text(
                                    text = strings.noLiveStreams,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 160.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(bottom = 84.dp)
                        ) {
                            items(liveStreamsState.data, key = { it.id }) { stream ->
                                LiveStreamCard(stream = stream, onClick = { onEnterStream(stream.id) })
                            }
                        }
                    }
                }
            }
        }
    }

    if (showGoLiveDialog) {
        GoLiveDialog(
            onDismiss = { showGoLiveDialog = false },
            onConfirm = { title, category, url ->
                showGoLiveDialog = false
                onStartLiveStream(title, category, url)
            }
        )
    }
}

@Composable
private fun LiveStreamCard(
    stream: LiveStreamRecord,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 13f)
            .testTag("live_card_${stream.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(PulseSurfaceElevated, PulseVoidBlack)))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.align(Alignment.TopStart),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(shape = RoundedCornerShape(8.dp), color = PulseCoral) {
                    Text(
                        text = strings.feedLive,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(shape = RoundedCornerShape(8.dp), color = Color.Black.copy(alpha = 0.6f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Visibility, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        Text(
                            text = formatCompactCount(stream.viewerCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CreatorAvatar(displayName = stream.hostDisplayName, avatarUrl = stream.hostAvatarUrl, size = 40.dp)
                Text(
                    text = stream.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${stream.hostUsername} • ${stream.category}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PulseCyan,
                    maxLines = 1
                )
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun LiveRoomView(
    stream: LiveStreamRecord,
    myProfile: PublicProfile,
    chatMessages: List<LiveChatMessageRecord>,
    wallet: WalletSummaryRecord?,
    onLeave: () -> Unit,
    onEndStream: () -> Unit,
    onSendChat: (String) -> Unit,
    onSendGift: (VirtualGiftCatalogItem) -> Unit
) {
    BackHandler(onBack = onLeave)
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var chatDraft by remember { mutableStateOf("") }
    var showGiftStrip by remember { mutableStateOf(false) }

    val hasPlaybackUrl = !stream.playbackUrl.isNullOrBlank()
    val player = remember(stream.id, stream.playbackUrl) {
        if (hasPlaybackUrl) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(stream.playbackUrl!!))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                playWhenReady = true
            }
        } else null
    }
    DisposableEffect(player) {
        onDispose { player?.release() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .statusBarsPadding()
            .imePadding()
    ) {
        if (player != null) {
            PlayerSurface(
                player = player,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(PulseSurfaceElevated, PulseVoidBlack))),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    CreatorAvatar(displayName = stream.hostDisplayName, avatarUrl = stream.hostAvatarUrl, size = 84.dp)
                    Text(stream.title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                    Text("@${stream.hostUsername} • ${stream.category}", style = MaterialTheme.typography.bodyMedium, color = PulseCyan)
                }
            }
        }

        // Top HUD
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                    IconButton(onClick = onLeave, modifier = Modifier.testTag("live_room_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = Color.White)
                    }
                }
                Surface(shape = RoundedCornerShape(16.dp), color = Color.Black.copy(alpha = 0.55f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(strings.feedLive, color = PulseCoral, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        Text("${formatCompactCount(stream.viewerCount)} ${strings.liveViewersSuffix}", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Text("• ${stream.totalCoinsReceived}🪙", color = PulseAmber, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (stream.hostId == myProfile.userId) {
                Button(
                    onClick = onEndStream,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("end_live_button")
                ) {
                    Text(strings.endLiveAction)
                }
            }
        }

        // Bottom live chat & gifts
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(chatMessages, key = { it.id }) { msg ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (msg.giftCoins != null) PulseAmber.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.48f)
                    ) {
                        Text(
                            text = "@${msg.senderUsername}: ${msg.text}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (msg.giftCoins != null) PulseAmber else Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (showGiftStrip) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VirtualGiftCatalog.items, key = { it.id }) { gift ->
                        Card(
                            onClick = { onSendGift(gift) },
                            colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("gift_item_${gift.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(gift.emoji, style = MaterialTheme.typography.titleLarge)
                                Text(gift.name, style = MaterialTheme.typography.labelSmall, color = Color.White)
                                Text("${gift.coins}🪙", style = MaterialTheme.typography.labelSmall, color = PulseAmber)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = chatDraft,
                    onValueChange = { if (it.length <= 240) chatDraft = it },
                    placeholder = { Text(strings.liveChatHint) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_chat_input")
                )
                IconButton(
                    onClick = { showGiftStrip = !showGiftStrip },
                    modifier = Modifier.testTag("live_toggle_gifts_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CardGiftcard,
                        contentDescription = strings.sendGiftAction,
                        tint = if (showGiftStrip) PulseAmber else Color.White
                    )
                }
                IconButton(
                    onClick = {
                        val trimmed = chatDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendChat(trimmed)
                            chatDraft = ""
                        }
                    },
                    enabled = chatDraft.isNotBlank(),
                    modifier = Modifier.testTag("live_chat_send_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = strings.send, tint = PulseCyan)
                }
            }
            Text(
                text = "${strings.virtualWalletCoins}: ${wallet?.coinsBalance ?: 500L}",
                style = MaterialTheme.typography.labelSmall,
                color = PulseAmber
            )
        }
    }
}

@Composable
private fun GoLiveDialog(
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: String, playbackUrl: String?) -> Unit
) {
    val strings = LocalAppStrings.current
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Chat") }
    var streamUrl by remember { mutableStateOf("") }
    val categories = listOf("Chat", "Music", "Gaming", "Comedy", "Education")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.goLiveAction) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 80) title = it },
                    label = { Text(strings.liveStreamTitleHint) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("go_live_title_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(categories) { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }
                OutlinedTextField(
                    value = streamUrl,
                    onValueChange = { streamUrl = it },
                    label = { Text("Optional HLS .m3u8 / .mp4 URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        title.trim().ifBlank { "TikTok India LIVE" },
                        category,
                        streamUrl.trim().takeIf { it.startsWith("https://") }
                    )
                },
                modifier = Modifier.testTag("confirm_go_live_button")
            ) {
                Text(strings.goLiveAction)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
