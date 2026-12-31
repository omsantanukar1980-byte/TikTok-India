package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.core.UiState
import com.example.engine.VttParser
import com.example.i18n.LocalAppStrings
import com.example.i18n.LocalReducedMotion
import com.example.model.MediaPostType
import com.example.model.PublicProfile
import com.example.model.SavedCollectionRecord
import com.example.model.VideoPrivacy
import com.example.model.VideoRecord
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.DoubleTapHeartOverlay
import com.example.ui.components.FeedActionSheet
import com.example.ui.components.PhotoCarouselStage
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.VttSubtitleOverlay
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseSuccess
import com.example.ui.theme.PulseVoidBlack
import com.example.viewmodel.FeedMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun FeedScreen(
    feedMode: FeedMode,
    discoveryState: UiState<List<VideoRecord>>,
    followingState: UiState<List<VideoRecord>>,
    myProfile: PublicProfile,
    likedVideoIds: Set<String>,
    savedVideoIds: Set<String>,
    followingIds: Set<String>,
    collections: List<SavedCollectionRecord>,
    resolvedUrls: Map<String, String>,
    isMuted: Boolean,
    isClearMode: Boolean,
    captionsEnabled: Boolean,
    onSelectMode: (FeedMode) -> Unit,
    onOpenLive: () -> Unit,
    onOpenAi: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleClearMode: () -> Unit,
    onToggleCaptions: () -> Unit,
    onLoadMore: () -> Unit,
    onRefresh: () -> Unit,
    onPrefetchAround: (List<VideoRecord>, Int) -> Unit,
    onResolveUrl: (VideoRecord) -> Unit,
    onRecordView: (VideoRecord) -> Unit,
    onRecordWatchTelemetry: (VideoRecord, Long, Int, Int) -> Unit,
    onToggleLike: (VideoRecord) -> Unit,
    onToggleSave: (VideoRecord) -> Unit,
    onSaveToCollection: (collectionId: String, VideoRecord) -> Unit,
    onCreateCollectionAndSave: (name: String, VideoRecord) -> Unit,
    onOpenComments: (VideoRecord) -> Unit,
    onToggleFollow: (authorId: String, currentlyFollowing: Boolean) -> Unit,
    onOpenCreator: (authorId: String) -> Unit,
    onOpenHashtag: (tag: String) -> Unit,
    onOpenSound: (soundTitle: String, soundId: String?) -> Unit,
    onStartDuet: (VideoRecord) -> Unit,
    onStartStitch: (VideoRecord) -> Unit,
    onPromoteFree: (VideoRecord) -> Unit,
    onShowMessage: (String) -> Unit,
    onReportVideo: (videoId: String, reason: String, details: String?) -> Unit,
    onBlockUser: (userId: String, username: String) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val activeState = if (feedMode == FeedMode.FOLLOWING) followingState else discoveryState
    var reportTargetVideo by remember { mutableStateOf<VideoRecord?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
    ) {
        when (activeState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(activeState.message, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = onRefresh, modifier = Modifier.testTag("feed_retry_button")) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.retry)
                    }
                }
            }
            is UiState.Success -> {
                val videos = activeState.data
                if (videos.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(56.dp), tint = PulseCyan)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = if (feedMode == FeedMode.FOLLOWING) strings.followingEmptyTitle else strings.feedEmptyTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (feedMode == FeedMode.FOLLOWING) strings.followingEmptySubtitle else strings.feedEmptySubtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { videos.size })
                    LaunchedEffect(pagerState.settledPage, videos) {
                        onPrefetchAround(videos, pagerState.settledPage)
                        if (feedMode == FeedMode.DISCOVERY && videos.size >= 5 && pagerState.settledPage >= videos.size - 2) {
                            onLoadMore()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (keyEvent.key) {
                                    Key.DirectionDown -> {
                                        val next = (pagerState.currentPage + 1).coerceAtMost(videos.lastIndex)
                                        scope.launch { pagerState.animateScrollToPage(next) }
                                        true
                                    }
                                    Key.DirectionUp -> {
                                        val prev = (pagerState.currentPage - 1).coerceAtLeast(0)
                                        scope.launch { pagerState.animateScrollToPage(prev) }
                                        true
                                    }
                                    Key.M -> {
                                        onToggleMute()
                                        true
                                    }
                                    else -> false
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        VerticalPager(
                            state = pagerState,
                            flingBehavior = PagerDefaults.flingBehavior(state = pagerState),
                            modifier = Modifier
                                .fillMaxHeight()
                                .widthIn(max = 540.dp)
                                .fillMaxWidth()
                                .testTag("video_vertical_pager")
                        ) { page ->
                            val video = videos[page]
                            val isActive = pagerState.settledPage == page
                            FeedVideoPage(
                                video = video,
                                playableUrl = resolvedUrls[video.id] ?: video.mediaUrl,
                                isActive = isActive,
                                isMuted = isMuted,
                                isClearMode = isClearMode,
                                captionsEnabled = captionsEnabled,
                                isLiked = video.id in likedVideoIds,
                                isSaved = video.id in savedVideoIds,
                                isFollowing = video.authorId in followingIds,
                                isOwnVideo = video.authorId == myProfile.userId,
                                collections = collections,
                                onRequestUrl = { onResolveUrl(video) },
                                onToggleMute = onToggleMute,
                                onToggleClearMode = onToggleClearMode,
                                onToggleCaptions = onToggleCaptions,
                                onRecordView = { onRecordView(video) },
                                onRecordWatchTelemetry = { watchMs, pct, replays ->
                                    onRecordWatchTelemetry(video, watchMs, pct, replays)
                                },
                                onToggleLike = { onToggleLike(video) },
                                onToggleSave = { onToggleSave(video) },
                                onSaveToCollection = { colId -> onSaveToCollection(colId, video) },
                                onCreateCollectionAndSave = { name -> onCreateCollectionAndSave(name, video) },
                                onOpenComments = { onOpenComments(video) },
                                onToggleFollow = { onToggleFollow(video.authorId, video.authorId in followingIds) },
                                onOpenCreator = { onOpenCreator(video.authorId) },
                                onOpenHashtag = onOpenHashtag,
                                onOpenSound = { onOpenSound(video.soundTitle, video.soundId) },
                                onStartDuet = { onStartDuet(video) },
                                onStartStitch = { onStartStitch(video) },
                                onPromoteFree = { onPromoteFree(video) },
                                onShowMessage = onShowMessage,
                                onRequestReport = { reportTargetVideo = video },
                                onBlockAuthor = { onBlockUser(video.authorId, video.authorUsername) }
                            )
                        }
                    }
                }
            }
        }

        // Top Bar: LIVE pill + Following | For You + TikTok AI & Clear Mode
        if (!isClearMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = onOpenLive,
                    shape = RoundedCornerShape(12.dp),
                    color = PulseCoral.copy(alpha = 0.9f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("feed_live_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                        Text(
                            text = strings.feedLive,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FeedModeTab(
                        label = strings.feedFollowing,
                        selected = feedMode == FeedMode.FOLLOWING,
                        onClick = { onSelectMode(FeedMode.FOLLOWING) },
                        modifier = Modifier.testTag("tab_following_feed")
                    )
                    FeedModeTab(
                        label = strings.feedForYou,
                        selected = feedMode == FeedMode.DISCOVERY,
                        onClick = { onSelectMode(FeedMode.DISCOVERY) },
                        modifier = Modifier.testTag("tab_discovery_feed")
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleClearMode,
                        modifier = Modifier.testTag("clear_mode_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.VisibilityOff,
                            contentDescription = strings.clearModeOn,
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = onOpenAi,
                        modifier = Modifier.testTag("feed_ai_shortcut")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = strings.navAi,
                            tint = PulseCyan
                        )
                    }
                }
            }
        } else {
            Surface(
                onClick = onToggleClearMode,
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .heightIn(min = 48.dp)
                    .testTag("exit_clear_mode_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Visibility, contentDescription = strings.clearModeOff, tint = Color.White, modifier = Modifier.size(18.dp))
                    Text(strings.clearModeOff, color = Color.White, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    reportTargetVideo?.let { target ->
        ReportContentDialog(
            onDismiss = { reportTargetVideo = null },
            onSubmit = { reason, details ->
                onReportVideo(target.id, reason, details)
                reportTargetVideo = null
            }
        )
    }
}

@Composable
private fun FeedModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
        )
        Spacer(Modifier.height(4.dp))
        if (selected) {
            HorizontalDivider(modifier = Modifier.width(26.dp), thickness = 3.dp, color = PulseCoral)
        }
    }
}

@kotlin.OptIn(ExperimentalLayoutApi::class)
@OptIn(UnstableApi::class)
@Composable
fun FeedVideoPage(
    video: VideoRecord,
    playableUrl: String?,
    isActive: Boolean,
    isMuted: Boolean,
    isClearMode: Boolean,
    captionsEnabled: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    isOwnVideo: Boolean,
    collections: List<SavedCollectionRecord>,
    onRequestUrl: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleClearMode: () -> Unit,
    onToggleCaptions: () -> Unit,
    onRecordView: () -> Unit,
    onRecordWatchTelemetry: (watchTimeMs: Long, completionPct: Int, replays: Int) -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit,
    onSaveToCollection: (String) -> Unit,
    onCreateCollectionAndSave: (String) -> Unit,
    onOpenComments: () -> Unit,
    onToggleFollow: () -> Unit,
    onOpenCreator: () -> Unit,
    onOpenHashtag: (String) -> Unit,
    onOpenSound: () -> Unit,
    onStartDuet: () -> Unit,
    onStartStitch: () -> Unit,
    onPromoteFree: () -> Unit,
    onShowMessage: (String) -> Unit,
    onRequestReport: () -> Unit,
    onBlockAuthor: () -> Unit
) {
    val strings = LocalAppStrings.current
    val reducedMotion = LocalReducedMotion.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var userPaused by remember(video.id) { mutableStateOf(false) }
    var is2xSpeed by remember(video.id) { mutableStateOf(false) }
    var suppressNextTap by remember(video.id) { mutableStateOf(false) }
    var heartBurstCount by remember(video.id) { mutableIntStateOf(0) }
    var positionMs by remember(video.id) { mutableLongStateOf(0L) }
    var durationMs by remember(video.id) { mutableLongStateOf(video.durationMs.coerceAtLeast(1L)) }
    var showActionSheet by remember { mutableStateOf(false) }

    val parsedCues = remember(video.captionsVtt) { VttParser.parse(video.captionsVtt) }
    val isPhotoMode = video.postType == MediaPostType.PHOTO_CAROUSEL

    LaunchedEffect(video.id, playableUrl) {
        if (!isPhotoMode && playableUrl.isNullOrBlank()) {
            onRequestUrl()
        }
    }

    val exoPlayer = remember(video.id) {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
        }
    }
    DisposableEffect(exoPlayer) {
        onDispose { exoPlayer.release() }
    }

    LaunchedEffect(playableUrl) {
        if (!playableUrl.isNullOrBlank()) {
            exoPlayer.setMediaItem(MediaItem.fromUri(playableUrl))
            exoPlayer.prepare()
        }
    }

    LaunchedEffect(isActive, userPaused, isMuted, playableUrl) {
        exoPlayer.volume = if (isMuted) 0f else 1f
        if (isActive && !userPaused && !playableUrl.isNullOrBlank()) {
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        } else {
            exoPlayer.playWhenReady = false
            exoPlayer.pause()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE) exoPlayer.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var accumulatedPlayMs by remember(video.id) { mutableLongStateOf(0L) }
    var maxPosMs by remember(video.id) { mutableLongStateOf(0L) }
    var replayCount by remember(video.id) { mutableIntStateOf(0) }

    LaunchedEffect(isActive, userPaused, playableUrl) {
        var recorded = false
        var lastPos = 0L
        while (isActive) {
            if (!playableUrl.isNullOrBlank()) {
                val dur = exoPlayer.duration
                if (dur > 0) durationMs = dur
                val cur = exoPlayer.currentPosition.coerceAtLeast(0L)
                if (cur + 1500L < lastPos && lastPos > 3000L) {
                    replayCount += 1
                }
                lastPos = cur
                positionMs = cur
                if (cur > maxPosMs) maxPosMs = cur
            } else if (isPhotoMode && !userPaused) {
                positionMs += 250L
                maxPosMs = positionMs
            }

            val activelyConsuming = if (!playableUrl.isNullOrBlank()) {
                exoPlayer.isPlaying && !userPaused
            } else {
                isPhotoMode && !userPaused
            }
            if (activelyConsuming) {
                accumulatedPlayMs += 250L
                if (!recorded && accumulatedPlayMs >= 3000L) {
                    recorded = true
                    onRecordView()
                }
            }
            delay(250L)
        }
    }

    DisposableEffect(isActive, video.id) {
        onDispose {
            if (accumulatedPlayMs >= 1000L) {
                val baseDur = durationMs.coerceAtLeast(1000L)
                val pct = ((maxPosMs.toFloat() / baseDur.toFloat()) * 100f).toInt().coerceIn(0, 100)
                onRecordWatchTelemetry(accumulatedPlayMs, pct, replayCount)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .pointerInput(video.id, isPhotoMode) {
                detectTapGestures(
                    onPress = { offset ->
                        val isEdge = offset.x < size.width * 0.28f || offset.x > size.width * 0.72f
                        if (isEdge && !isPhotoMode && !playableUrl.isNullOrBlank()) {
                            val speedJob = scope.launch {
                                delay(240L)
                                is2xSpeed = true
                                suppressNextTap = true
                                exoPlayer.setPlaybackParameters(PlaybackParameters(2.0f))
                            }
                            tryAwaitRelease()
                            speedJob.cancel()
                            if (is2xSpeed) {
                                is2xSpeed = false
                                exoPlayer.setPlaybackParameters(PlaybackParameters(1.0f))
                            }
                        }
                    },
                    onTap = {
                        if (suppressNextTap) {
                            suppressNextTap = false
                        } else {
                            userPaused = !userPaused
                        }
                    },
                    onDoubleTap = {
                        heartBurstCount += 1
                        if (!isLiked) onToggleLike()
                    }
                )
            }
    ) {
        if (isPhotoMode) {
            PhotoCarouselStage(
                photoUrls = video.photoUrls,
                modifier = Modifier.fillMaxSize()
            )
        } else if (!playableUrl.isNullOrBlank()) {
            PlayerSurface(
                player = exoPlayer,
                surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = PulseCyan)
            }
        }

        if (!isClearMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(270.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, PulseVoidBlack.copy(alpha = 0.9f))
                        )
                    )
            )
        }

        // 2x Speed Pill
        AnimatedVisibility(
            visible = is2xSpeed,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
        ) {
            Surface(shape = RoundedCornerShape(16.dp), color = Color.Black.copy(alpha = 0.7f)) {
                Text(
                    text = "${strings.speed2xBadge} >>",
                    color = PulseCyan,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Double-Tap Heart Burst
        DoubleTapHeartOverlay(
            burstTrigger = heartBurstCount,
            modifier = Modifier.align(Alignment.Center)
        )

        // Pause indicator
        AnimatedVisibility(
            visible = userPaused && !is2xSpeed,
            enter = if (reducedMotion) fadeIn(initialAlpha = 1f) else fadeIn(),
            exit = if (reducedMotion) fadeOut(targetAlpha = 0f) else fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f), modifier = Modifier.size(72.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = strings.tapToPlay, tint = Color.White, modifier = Modifier.size(42.dp))
                }
            }
        }

        if (!isClearMode) {
            VttSubtitleOverlay(
                cues = parsedCues,
                positionMs = positionMs,
                enabled = captionsEnabled,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 160.dp)
            )

            // Right Action Rail
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 10.dp, bottom = 52.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(contentAlignment = Alignment.BottomCenter) {
                    CreatorAvatar(
                        displayName = video.authorDisplayName,
                        avatarUrl = video.authorAvatarUrl,
                        size = 48.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onOpenCreator)
                            .testTag("feed_creator_avatar_${video.id}")
                    )
                    if (!isOwnVideo) {
                        Box(
                            modifier = Modifier
                                .padding(top = 24.dp)
                                .minimumInteractiveComponentSize()
                                .clickable(
                                    onClickLabel = if (isFollowing) strings.following else strings.follow,
                                    onClick = onToggleFollow
                                )
                                .testTag("feed_follow_badge_${video.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isFollowing) MaterialTheme.colorScheme.secondary else PulseCoral,
                                modifier = Modifier.size(22.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isFollowing) Icons.Default.Check else Icons.Default.Add,
                                        contentDescription = if (isFollowing) strings.following else strings.follow,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                val isPublicVideo = video.privacy == VideoPrivacy.PUBLIC.wireValue
                if (isPublicVideo) {
                    ActionRailButton(
                        icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        tint = if (isLiked) PulseCoral else Color.White,
                        label = formatCompactCount(video.likesCount),
                        contentDescription = if (isLiked) strings.unlikeVideo else strings.likeVideo,
                        onClick = onToggleLike,
                        modifier = Modifier.testTag("like_button_${video.id}")
                    )

                    ActionRailButton(
                        icon = Icons.Filled.ChatBubble,
                        tint = Color.White,
                        label = formatCompactCount(video.commentsCount),
                        contentDescription = strings.commentsAction,
                        onClick = onOpenComments,
                        modifier = Modifier.testTag("comments_button_${video.id}")
                    )
                }

                ActionRailButton(
                    icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    tint = if (isSaved) MaterialTheme.colorScheme.tertiary else Color.White,
                    label = formatCompactCount(video.savesCount),
                    contentDescription = if (isSaved) strings.unsaveVideo else strings.saveVideo,
                    onClick = onToggleSave,
                    modifier = Modifier.testTag("save_button_${video.id}")
                )

                if (isPublicVideo) {
                    ActionRailButton(
                        icon = Icons.Filled.Share,
                        tint = Color.White,
                        label = strings.shareVideo,
                        contentDescription = strings.shareVideo,
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("TikTok India", "https://tiktokindia.app/v/${video.id}"))
                            onShowMessage(strings.linkCopied)
                        },
                        modifier = Modifier.testTag("share_button_${video.id}")
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleMute, modifier = Modifier.testTag("mute_button_${video.id}")) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) strings.unmuteAudio else strings.muteAudio,
                            tint = Color.White
                        )
                    }
                }

                if (parsedCues.isNotEmpty()) {
                    IconButton(onClick = onToggleCaptions, modifier = Modifier.testTag("captions_toggle_button")) {
                        Icon(
                            imageVector = Icons.Default.ClosedCaption,
                            contentDescription = strings.captionsToggle,
                            tint = if (captionsEnabled) PulseCyan else Color.White.copy(alpha = 0.6f)
                        )
                    }
                }

                IconButton(
                    onClick = { showActionSheet = true },
                    modifier = Modifier.testTag("video_more_button_${video.id}")
                ) {
                    Icon(Icons.Default.MoreHoriz, contentDescription = strings.duetAction, tint = Color.White)
                }
            }

            // Bottom-left metadata & badges
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, end = 88.dp, bottom = 46.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (video.promotedFree) {
                        Surface(shape = RoundedCornerShape(8.dp), color = PulseSuccess.copy(alpha = 0.22f)) {
                            Text(strings.promotedFreeBadge, style = MaterialTheme.typography.labelSmall, color = PulseSuccess, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                    if (video.authorAccountType == "business") {
                        Surface(shape = RoundedCornerShape(8.dp), color = PulseCyan.copy(alpha = 0.22f)) {
                            Text(strings.businessBadge, style = MaterialTheme.typography.labelSmall, color = PulseCyan, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                    if (isPhotoMode) {
                        Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.16f)) {
                            Text(strings.photoModeBadge, style = MaterialTheme.typography.labelSmall, color = Color.White, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                        }
                    }
                }

                video.replyToCommentText?.takeIf { it.isNotBlank() }?.let { sticker ->
                    Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.18f)) {
                        Text(
                            text = "${strings.replyWithVideo}: $sticker",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 2,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "@${video.authorUsername}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onOpenCreator)
                            .testTag("feed_author_handle_${video.id}")
                    )
                    Text(
                        text = "• ${formatCompactCount(video.viewsCount)} ${strings.viewsLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                if (video.caption.isNotBlank()) {
                    Text(
                        text = video.caption,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (video.hashtags.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        video.hashtags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenHashtag(tag) },
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(shape = RoundedCornerShape(10.dp), color = Color.White.copy(alpha = 0.14f)) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PulseCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable(onClick = onOpenSound)
                        .testTag("feed_sound_pill_${video.id}")
                ) {
                    Icon(Icons.Default.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.9f), modifier = Modifier.size(16.dp))
                    Text(
                        text = video.soundTitle.ifBlank { strings.originalSound },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.9f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Bottom seek / play-pause bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { userPaused = !userPaused },
                    modifier = Modifier.testTag("play_pause_button_${video.id}")
                ) {
                    Icon(
                        imageVector = if (userPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = if (userPaused) strings.tapToPlay else strings.tapToPause,
                        tint = Color.White
                    )
                }
                val safeDuration = durationMs.coerceAtLeast(1L).toFloat()
                Slider(
                    value = positionMs.coerceIn(0L, durationMs).toFloat(),
                    onValueChange = { targetPos ->
                        positionMs = targetPos.toLong()
                        if (!playableUrl.isNullOrBlank()) exoPlayer.seekTo(targetPos.toLong())
                    },
                    valueRange = 0f..safeDuration,
                    colors = SliderDefaults.colors(
                        thumbColor = PulseCoral,
                        activeTrackColor = PulseCoral,
                        inactiveTrackColor = Color.White.copy(alpha = 0.3f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("video_seek_slider_${video.id}")
                )
            }
        }
    }

    if (showActionSheet) {
        FeedActionSheet(
            video = video,
            isOwnVideo = isOwnVideo,
            collections = collections,
            onDuet = onStartDuet,
            onStitch = onStartStitch,
            onSaveToCollection = onSaveToCollection,
            onCreateCollectionAndSave = onCreateCollectionAndSave,
            onPromoteFree = onPromoteFree,
            onReport = onRequestReport,
            onBlock = onBlockAuthor,
            onDismiss = { showActionSheet = false }
        )
    }
}

@Composable
private fun ActionRailButton(
    icon: ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
    ) {
        IconButton(onClick = onClick) {
            Icon(imageVector = icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(30.dp))
        }
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White, maxLines = 1)
    }
}
