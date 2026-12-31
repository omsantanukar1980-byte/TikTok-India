package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import com.example.ai.GeneratedPostDraft
import com.example.data.PublishPostRequest
import com.example.i18n.LocalAppStrings
import com.example.model.CreationSourceContext
import com.example.model.MediaPostType
import com.example.model.PublicProfile
import com.example.model.VideoPrivacy
import com.example.ui.components.CameraRecorderView
import com.example.ui.components.PhotoCarouselStage
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseSuccess
import com.example.ui.theme.PulseSurfaceElevated
import com.example.ui.theme.PulseVoidBlack
import com.example.viewmodel.CreateUiState

@OptIn(UnstableApi::class)
@Composable
fun CreateScreen(
    myProfile: PublicProfile,
    publishState: CreateUiState,
    creationSource: CreationSourceContext,
    aiGenerating: Boolean,
    onClearCreationSource: () -> Unit,
    onGenerateAiDraft: (topic: String, soundTitle: String, onDone: (Result<GeneratedPostDraft>) -> Unit) -> Unit,
    onPublish: (PublishPostRequest) -> Unit,
    onResetState: () -> Unit,
    onShowMessage: (String) -> Unit,
    onPublishedNavigateToProfile: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var mediaType by remember { mutableStateOf(MediaPostType.VIDEO) }
    var selectedLocalUri by remember { mutableStateOf<Uri?>(null) }
    var selectedPhotoUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var useExternalUrlMode by remember { mutableStateOf(false) }
    var showCameraRecorder by remember { mutableStateOf(false) }
    var externalHttpsUrl by remember { mutableStateOf("") }
    var externalPhotoUrlsText by remember { mutableStateOf("") }
    var caption by remember { mutableStateOf("") }
    var hashtags by remember { mutableStateOf("") }
    var captionsVtt by remember { mutableStateOf("") }
    var promoteFree by remember { mutableStateOf(false) }
    var soundTitle by remember(creationSource) {
        mutableStateOf(
            when (creationSource) {
                is CreationSourceContext.UseSound -> creationSource.soundTitle
                is CreationSourceContext.Duet -> "Duet • ${creationSource.sourceVideo.soundTitle}"
                is CreationSourceContext.Stitch -> "Stitch • ${creationSource.sourceVideo.soundTitle}"
                else -> strings.originalSound
            }
        )
    }
    var privacy by remember { mutableStateOf(VideoPrivacy.PUBLIC) }
    var detectedDurationMs by remember { mutableLongStateOf(0L) }
    var trimRangeSec by remember(detectedDurationMs) {
        val maxSec = (detectedDurationMs / 1000f).coerceAtLeast(1f)
        mutableStateOf(0f..maxSec)
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedLocalUri = uri
            useExternalUrlMode = false
            showCameraRecorder = false
            detectedDurationMs = readVideoDurationMs(context, uri)
            onResetState()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedPhotoUris = uris.take(10)
            useExternalUrlMode = false
            onResetState()
        }
    }

    var hasCameraAudioPerms by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraAudioPerms = results[Manifest.permission.CAMERA] == true &&
            results[Manifest.permission.RECORD_AUDIO] == true
    }

    if (showCameraRecorder) {
        CameraRecorderView(
            hasPermissions = hasCameraAudioPerms,
            onRequestPermissions = {
                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
            },
            onVideoRecorded = { uri, durMs ->
                selectedLocalUri = uri
                detectedDurationMs = durMs
                useExternalUrlMode = false
                showCameraRecorder = false
                onResetState()
            },
            onClose = { showCameraRecorder = false }
        )
        return
    }

    val previewUrl = selectedLocalUri?.toString()
        ?: externalHttpsUrl.trim().takeIf { useExternalUrlMode && it.startsWith("https://") }
    val previewPhotos = if (selectedPhotoUris.isNotEmpty()) {
        selectedPhotoUris.map { it.toString() }
    } else {
        externalPhotoUrlsText.lines().map { it.trim() }.filter { it.startsWith("https://") }.take(10)
    }

    val previewPlayer = remember {
        ExoPlayer.Builder(context).build().apply { repeatMode = Player.REPEAT_MODE_ONE }
    }
    DisposableEffect(previewPlayer) {
        onDispose { previewPlayer.release() }
    }
    LaunchedEffect(previewUrl, mediaType) {
        if (mediaType == MediaPostType.VIDEO && previewUrl != null) {
            previewPlayer.setMediaItem(MediaItem.fromUri(previewUrl))
            previewPlayer.prepare()
            previewPlayer.playWhenReady = true
        } else {
            previewPlayer.stop()
            previewPlayer.clearMediaItems()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(text = strings.createTitle, style = MaterialTheme.typography.headlineMedium)

            if (creationSource != CreationSourceContext.Standard) {
                val badgeText = when (creationSource) {
                    is CreationSourceContext.Duet -> "${strings.duetAction} with @${creationSource.sourceVideo.authorUsername}"
                    is CreationSourceContext.Stitch -> "${strings.stitchAction} with @${creationSource.sourceVideo.authorUsername}"
                    is CreationSourceContext.VideoReply -> "${strings.replyWithVideo}: \"${creationSource.comment.text.take(60)}\""
                    is CreationSourceContext.UseSound -> "${strings.useThisSound}: ${creationSource.soundTitle}"
                    CreationSourceContext.Standard -> ""
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(badgeText, style = MaterialTheme.typography.labelLarge, color = PulseCyan, modifier = Modifier.weight(1f))
                        IconButton(onClick = onClearCreationSource) {
                            Icon(Icons.Default.Close, contentDescription = strings.clearSelection)
                        }
                    }
                }
            }

            // Video vs Photo Carousel toggle
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mediaType == MediaPostType.VIDEO,
                    onClick = { mediaType = MediaPostType.VIDEO; onResetState() },
                    label = { Text(strings.postTypeVideo) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("post_type_video")
                )
                FilterChip(
                    selected = mediaType == MediaPostType.PHOTO_CAROUSEL,
                    onClick = { mediaType = MediaPostType.PHOTO_CAROUSEL; onResetState() },
                    label = { Text(strings.postTypePhotoMode) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("post_type_photo")
                )
            }

            if (mediaType == MediaPostType.VIDEO) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("pick_video_button")
                    ) {
                        Icon(Icons.Default.VideoFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.selectFromGallery, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (!hasCameraAudioPerms) {
                                permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
                            }
                            showCameraRecorder = true
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 50.dp).testTag("record_video_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.recordWithCamera, maxLines = 1)
                    }
                }
            } else {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("pick_photos_button")
                ) {
                    Icon(Icons.Default.Collections, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("${strings.selectPhotosFromGallery} (${selectedPhotoUris.size}/10)")
                }
            }

            OutlinedButton(
                onClick = {
                    useExternalUrlMode = !useExternalUrlMode
                    if (useExternalUrlMode) {
                        selectedLocalUri = null
                        selectedPhotoUris = emptyList()
                    }
                    onResetState()
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("toggle_external_url_button")
            ) {
                Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(strings.useExternalHttpsUrl)
            }

            if (useExternalUrlMode) {
                if (mediaType == MediaPostType.PHOTO_CAROUSEL) {
                    OutlinedTextField(
                        value = externalPhotoUrlsText,
                        onValueChange = { externalPhotoUrlsText = it },
                        label = { Text(strings.photoUrlsLabel) },
                        placeholder = { Text(strings.photoUrlsHint) },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth().testTag("external_photo_urls_input")
                    )
                }
                OutlinedTextField(
                    value = externalHttpsUrl,
                    onValueChange = { externalHttpsUrl = it },
                    label = { Text(if (mediaType == MediaPostType.PHOTO_CAROUSEL) "Optional Background Audio HTTPS URL" else strings.externalUrlLabel) },
                    placeholder = { Text(strings.externalUrlHint) },
                    isError = externalHttpsUrl.isNotBlank() && !externalHttpsUrl.trim().startsWith("https://"),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("external_video_url_input")
                )
            }

            if ((mediaType == MediaPostType.VIDEO && previewUrl != null) || (mediaType == MediaPostType.PHOTO_CAROUSEL && previewPhotos.isNotEmpty())) {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(strings.previewTitle, style = MaterialTheme.typography.titleSmall)
                            OutlinedButton(onClick = {
                                selectedLocalUri = null
                                selectedPhotoUris = emptyList()
                                externalHttpsUrl = ""
                                externalPhotoUrlsText = ""
                                detectedDurationMs = 0L
                            }) { Text(strings.clearSelection) }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(9f / 13f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black)
                        ) {
                            if (mediaType == MediaPostType.PHOTO_CAROUSEL) {
                                PhotoCarouselStage(photoUrls = previewPhotos, modifier = Modifier.fillMaxSize())
                            } else {
                                PlayerSurface(player = previewPlayer, surfaceType = SURFACE_TYPE_TEXTURE_VIEW, modifier = Modifier.fillMaxSize())
                            }
                        }
                        if (mediaType == MediaPostType.VIDEO && detectedDurationMs > 2000L) {
                            val totalSec = (detectedDurationMs / 1000f).coerceAtLeast(2f)
                            Text(
                                text = "${strings.trimStartLabel}: ${trimRangeSec.start.toInt()}s • ${strings.trimEndLabel}: ${trimRangeSec.endInclusive.toInt()}s",
                                style = MaterialTheme.typography.labelMedium,
                                color = PulseCyan
                            )
                            RangeSlider(
                                value = trimRangeSec,
                                onValueChange = { trimRangeSec = it },
                                valueRange = 0f..totalSec
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    val topic = caption.ifBlank { soundTitle }
                    onGenerateAiDraft(topic, soundTitle) { res ->
                        res.onSuccess { draft ->
                            if (caption.isBlank()) caption = draft.caption
                            if (hashtags.isBlank()) hashtags = draft.hashtags
                            captionsVtt = draft.captionsVtt
                            onShowMessage("TikTok AI generated caption, hashtags & WebVTT subtitles!")
                        }.onFailure { err ->
                            onShowMessage(err.localizedMessage ?: "AI caption generation failed.")
                        }
                    }
                },
                enabled = !aiGenerating,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("ai_auto_captions_button")
            ) {
                if (aiGenerating) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PulseCyan, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(strings.autoCaptionsAiBtn)
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 300) caption = it },
                label = { Text(strings.captionLabel) },
                placeholder = { Text(strings.captionHint) },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth().testTag("create_caption_input")
            )

            OutlinedTextField(
                value = hashtags,
                onValueChange = { hashtags = it },
                label = { Text(strings.hashtagsLabel) },
                placeholder = { Text(strings.hashtagsHint) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_hashtags_input")
            )

            OutlinedTextField(
                value = soundTitle,
                onValueChange = { if (it.length <= 80) soundTitle = it },
                label = { Text(strings.soundLabel) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("create_sound_input")
            )

            OutlinedTextField(
                value = captionsVtt,
                onValueChange = { if (it.length <= 8000) captionsVtt = it },
                label = { Text(strings.captionsVttLabel) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth().testTag("create_vtt_input")
            )

            Card(colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated), shape = RoundedCornerShape(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(strings.promoteOnPublishLabel, style = MaterialTheme.typography.titleSmall)
                        Text(strings.promoteOnPublishDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = promoteFree,
                        onCheckedChange = { promoteFree = it },
                        modifier = Modifier.testTag("promote_on_publish_switch")
                    )
                }
            }

            Text(strings.privacyLabel, style = MaterialTheme.typography.titleSmall)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    VideoPrivacy.PUBLIC to strings.privacyPublic,
                    VideoPrivacy.FOLLOWERS to strings.privacyFollowers,
                    VideoPrivacy.PRIVATE to strings.privacyPrivate
                ).forEach { (option, label) ->
                    FilterChip(
                        selected = privacy == option,
                        onClick = { privacy = option },
                        label = { Text(label) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("privacy_chip_${option.wireValue}")
                    )
                }
            }
            if (privacy != VideoPrivacy.PUBLIC) {
                Text(strings.privacyPrivateNotice, style = MaterialTheme.typography.bodySmall, color = PulseCyan)
            }

            when (publishState) {
                is CreateUiState.Uploading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${strings.uploadingProgress} ${(publishState.progress * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                        LinearProgressIndicator(progress = { publishState.progress }, modifier = Modifier.fillMaxWidth())
                    }
                }
                is CreateUiState.SavingMetadata -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(strings.loading, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                is CreateUiState.Success -> {
                    Card(colors = CardDefaults.cardColors(containerColor = PulseSuccess.copy(alpha = 0.16f)), shape = RoundedCornerShape(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.publishSuccess, color = PulseSuccess, style = MaterialTheme.typography.titleSmall)
                            OutlinedButton(onClick = {
                                onResetState()
                                selectedLocalUri = null
                                selectedPhotoUris = emptyList()
                                externalHttpsUrl = ""
                                externalPhotoUrlsText = ""
                                caption = ""
                                hashtags = ""
                                captionsVtt = ""
                                onClearCreationSource()
                                onPublishedNavigateToProfile()
                            }) { Text(strings.navProfile) }
                        }
                    }
                }
                is CreateUiState.Error -> {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer), shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(publishState.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                            if (publishState.isStorageConfigError) {
                                Text(strings.storageSetupNotice, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                CreateUiState.Idle -> Unit
            }

            val hasMedia = when (mediaType) {
                MediaPostType.VIDEO -> selectedLocalUri != null || (useExternalUrlMode && externalHttpsUrl.trim().startsWith("https://"))
                MediaPostType.PHOTO_CAROUSEL -> selectedPhotoUris.isNotEmpty() || (useExternalUrlMode && previewPhotos.isNotEmpty())
            }
            val canPublish = hasMedia && publishState !is CreateUiState.Uploading && publishState !is CreateUiState.SavingMetadata

            Button(
                onClick = {
                    val effectiveDuration = if (detectedDurationMs > 2000L) {
                        ((trimRangeSec.endInclusive - trimRangeSec.start) * 1000L).toLong().coerceAtLeast(1000L)
                    } else {
                        detectedDurationMs
                    }
                    onPublish(
                        PublishPostRequest(
                            authorProfile = myProfile,
                            mediaType = mediaType,
                            localVideoUri = selectedLocalUri.takeIf { mediaType == MediaPostType.VIDEO },
                            externalHttpsUrl = externalHttpsUrl.takeIf { useExternalUrlMode },
                            localPhotoUris = selectedPhotoUris.takeIf { mediaType == MediaPostType.PHOTO_CAROUSEL }.orEmpty(),
                            externalPhotoUrls = externalPhotoUrlsText.lines().filter { it.trim().startsWith("https://") },
                            caption = caption,
                            hashtagsRaw = hashtags,
                            soundTitle = soundTitle,
                            existingSoundId = (creationSource as? CreationSourceContext.UseSound)?.soundId,
                            captionsVtt = captionsVtt.takeIf { it.isNotBlank() },
                            privacy = privacy,
                            durationMs = effectiveDuration,
                            promoteFree = promoteFree,
                            creationSource = creationSource
                        )
                    )
                },
                enabled = canPublish,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("publish_video_button")
            ) {
                Text(strings.publishAction)
            }
            Spacer(Modifier.height(80.dp))
        }
    }
}

private fun readVideoDurationMs(context: android.content.Context, uri: Uri): Long {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, uri)
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
        0L
    } finally {
        runCatching { retriever.release() }
    }
}
