package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.i18n.LocalAppStrings
import com.example.model.PublicProfile
import com.example.model.SavedCollectionRecord
import com.example.model.VideoRecord
import com.example.ui.components.ReportContentDialog
import com.example.ui.theme.PulseVoidBlack

@Composable
fun VideoPlayerDetailScreen(
    video: VideoRecord?,
    myProfile: PublicProfile,
    playableUrl: String?,
    isMuted: Boolean,
    isClearMode: Boolean,
    captionsEnabled: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    collections: List<SavedCollectionRecord>,
    onBack: () -> Unit,
    onRequestUrl: (VideoRecord) -> Unit,
    onToggleMute: () -> Unit,
    onToggleClearMode: () -> Unit,
    onToggleCaptions: () -> Unit,
    onRecordView: (VideoRecord) -> Unit,
    onRecordWatchTelemetry: (VideoRecord, Long, Int, Int) -> Unit,
    onToggleLike: (VideoRecord) -> Unit,
    onToggleSave: (VideoRecord) -> Unit,
    onSaveToCollection: (String, VideoRecord) -> Unit,
    onCreateCollectionAndSave: (String, VideoRecord) -> Unit,
    onOpenComments: (VideoRecord) -> Unit,
    onToggleFollow: (String, Boolean) -> Unit,
    onOpenCreator: (String) -> Unit,
    onOpenHashtag: (String) -> Unit,
    onOpenSound: (String, String?) -> Unit,
    onStartDuet: (VideoRecord) -> Unit,
    onStartStitch: (VideoRecord) -> Unit,
    onPromoteFree: (VideoRecord) -> Unit,
    onShowMessage: (String) -> Unit,
    onReportVideo: (String, String, String?) -> Unit,
    onBlockUser: (String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    BackHandler(onBack = onBack)
    var showReport by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack),
        contentAlignment = Alignment.Center
    ) {
        if (video == null) {
            CircularProgressIndicator()
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 540.dp)
            ) {
                FeedVideoPage(
                    video = video,
                    playableUrl = playableUrl ?: video.mediaUrl,
                    isActive = true,
                    isMuted = isMuted,
                    isClearMode = isClearMode,
                    captionsEnabled = captionsEnabled,
                    isLiked = isLiked,
                    isSaved = isSaved,
                    isFollowing = isFollowing,
                    isOwnVideo = video.authorId == myProfile.userId,
                    collections = collections,
                    onRequestUrl = { onRequestUrl(video) },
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
                    onToggleFollow = { onToggleFollow(video.authorId, isFollowing) },
                    onOpenCreator = { onOpenCreator(video.authorId) },
                    onOpenHashtag = onOpenHashtag,
                    onOpenSound = { onOpenSound(video.soundTitle, video.soundId) },
                    onStartDuet = { onStartDuet(video) },
                    onStartStitch = { onStartStitch(video) },
                    onPromoteFree = { onPromoteFree(video) },
                    onShowMessage = onShowMessage,
                    onRequestReport = { showReport = true },
                    onBlockAuthor = { onBlockUser(video.authorId, video.authorUsername) }
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.55f),
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(12.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("video_detail_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = strings.back,
                    tint = Color.White
                )
            }
        }
    }

    if (showReport && video != null) {
        ReportContentDialog(
            onDismiss = { showReport = false },
            onSubmit = { reason, details ->
                onReportVideo(video.id, reason, details)
                showReport = false
            }
        )
    }
}
