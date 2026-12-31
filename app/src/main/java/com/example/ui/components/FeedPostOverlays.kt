package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.i18n.LocalAppStrings
import com.example.i18n.LocalReducedMotion
import com.example.model.SavedCollectionRecord
import com.example.model.VideoPrivacy
import com.example.model.VideoRecord
import com.example.model.VttCue
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCyan
import kotlinx.coroutines.delay

@Composable
fun PhotoCarouselStage(
    photoUrls: List<String>,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    if (photoUrls.isEmpty()) {
        Box(modifier = modifier.background(Color.Black), contentAlignment = Alignment.Center) {
            Text(strings.photoModeBadge, color = Color.White)
        }
        return
    }
    val pagerState = rememberPagerState(pageCount = { photoUrls.size })
    Box(modifier = modifier.background(Color.Black)) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("photo_carousel_pager")
        ) { page ->
            AsyncImage(
                model = photoUrls[page],
                contentDescription = "${strings.photoModeBadge} ${page + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (photoUrls.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 178.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(photoUrls.size) { index ->
                    val active = index == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .size(if (active) 8.dp else 6.dp)
                            .clip(CircleShape)
                            .background(if (active) PulseCoral else Color.White.copy(alpha = 0.55f))
                    )
                }
            }
        }
    }
}

@Composable
fun VttSubtitleOverlay(
    cues: List<VttCue>,
    positionMs: Long,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    if (!enabled || cues.isEmpty()) return
    val currentText = cues.firstOrNull { positionMs in it.startMs..it.endMs }?.text ?: return
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color.Black.copy(alpha = 0.72f),
        modifier = modifier.padding(horizontal = 24.dp)
    ) {
        Text(
            text = currentText,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
fun DoubleTapHeartOverlay(
    burstTrigger: Int,
    modifier: Modifier = Modifier
) {
    val reducedMotion = LocalReducedMotion.current
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(burstTrigger) {
        if (burstTrigger > 0) {
            visible = true
            delay(550L)
            visible = false
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) fadeIn(tween(1)) else scaleIn(initialScale = 0.55f) + fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Filled.Favorite,
            contentDescription = null,
            tint = PulseCoral,
            modifier = Modifier.size(96.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedActionSheet(
    video: VideoRecord,
    isOwnVideo: Boolean,
    collections: List<SavedCollectionRecord>,
    onDuet: () -> Unit,
    onStitch: () -> Unit,
    onSaveToCollection: (collectionId: String) -> Unit,
    onCreateCollectionAndSave: (name: String) -> Unit,
    onPromoteFree: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var newCollectionName by remember { mutableStateOf("") }
    var showCollectionCreator by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 18.dp)
        ) {
            Text(
                text = "@${video.authorUsername}",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (video.privacy == VideoPrivacy.PUBLIC.wireValue) {
                ListItem(
                    headlineContent = { Text(strings.duetAction) },
                    leadingContent = { Icon(Icons.Default.People, contentDescription = null, tint = PulseCyan) },
                    modifier = Modifier
                        .clickable {
                            onDismiss()
                            onDuet()
                        }
                        .testTag("action_duet")
                )
                ListItem(
                    headlineContent = { Text(strings.stitchAction) },
                    leadingContent = { Icon(Icons.Default.ContentCut, contentDescription = null, tint = PulseCoral) },
                    modifier = Modifier
                        .clickable {
                            onDismiss()
                            onStitch()
                        }
                        .testTag("action_stitch")
                )
            }

            ListItem(
                headlineContent = { Text(strings.saveToCollection) },
                leadingContent = { Icon(Icons.Default.BookmarkAdd, contentDescription = null, tint = PulseCyan) },
                modifier = Modifier
                    .clickable { showCollectionCreator = !showCollectionCreator }
                    .testTag("action_save_collection")
            )

            if (showCollectionCreator) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (collections.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(collections, key = { it.id }) { col ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onSaveToCollection(col.id)
                                        onDismiss()
                                    },
                                    label = { Text(col.name) }
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newCollectionName,
                            onValueChange = { if (it.length <= 40) newCollectionName = it },
                            placeholder = { Text(strings.collectionNameHint) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                val clean = newCollectionName.trim()
                                if (clean.isNotEmpty()) {
                                    onCreateCollectionAndSave(clean)
                                    onDismiss()
                                }
                            },
                            enabled = newCollectionName.isNotBlank()
                        ) {
                            Text(strings.confirm)
                        }
                    }
                }
            }

            if (isOwnVideo && video.privacy == VideoPrivacy.PUBLIC.wireValue) {
                ListItem(
                    headlineContent = { Text(strings.promoteFreeAction) },
                    leadingContent = { Icon(Icons.Default.Campaign, contentDescription = null, tint = PulseCoral) },
                    modifier = Modifier
                        .clickable {
                            onDismiss()
                            onPromoteFree()
                        }
                        .testTag("action_promote_free")
                )
            }

            if (!isOwnVideo) {
                ListItem(
                    headlineContent = { Text(strings.reportContent) },
                    leadingContent = { Icon(Icons.Default.Flag, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onDismiss()
                        onReport()
                    }
                )
                ListItem(
                    headlineContent = { Text(strings.blockUser, color = MaterialTheme.colorScheme.error) },
                    leadingContent = { Icon(Icons.Default.PersonOff, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                    modifier = Modifier.clickable {
                        onDismiss()
                        onBlock()
                    }
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}
