package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.i18n.LocalAppStrings
import com.example.model.HashtagSummary
import com.example.model.MediaPostType
import com.example.model.PublicProfile
import com.example.model.SoundRecord
import com.example.model.VideoRecord
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseSurfaceElevated
import com.example.ui.theme.PulseVoidBlack

@Composable
fun DiscoverScreen(
    query: String,
    creatorsState: UiState<List<PublicProfile>>,
    videosState: UiState<List<VideoRecord>>,
    sounds: List<SoundRecord>,
    activeHashtags: List<HashtagSummary>,
    onQueryChange: (String) -> Unit,
    onRetryCreators: () -> Unit,
    onOpenCreator: (String) -> Unit,
    onOpenVideo: (VideoRecord) -> Unit,
    onOpenSound: (soundTitle: String, soundId: String?) -> Unit,
    onOpenHashtagDetail: (String) -> Unit,
    onOpenAi: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) }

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
                .widthIn(max = 820.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text(strings.searchPlaceholder) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = strings.clearSelection)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("discover_search_input")
                )
                IconButton(
                    onClick = onOpenAi,
                    modifier = Modifier.testTag("discover_ai_button")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = strings.navAi, tint = PulseCyan)
                }
            }

            Spacer(Modifier.height(10.dp))

            PrimaryTabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(strings.searchVideosTab) }, modifier = Modifier.testTag("discover_tab_videos"))
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(strings.searchCreatorsTab) }, modifier = Modifier.testTag("discover_tab_creators"))
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(strings.searchSoundsTab) }, modifier = Modifier.testTag("discover_tab_sounds"))
                Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text(strings.searchHashtagsTab) }, modifier = Modifier.testTag("discover_tab_hashtags"))
            }

            Spacer(Modifier.height(12.dp))

            when (selectedTab) {
                0 -> VideosResultGrid(state = videosState, emptyText = strings.searchNoResults, onOpenVideo = onOpenVideo)
                1 -> CreatorsResultList(state = creatorsState, emptyText = strings.searchNoResults, onRetry = onRetryCreators, onOpenCreator = onOpenCreator)
                2 -> SoundsList(sounds = sounds, emptyText = strings.searchNoResults, onOpenSound = { onOpenSound(it.title, it.id) })
                3 -> HashtagsList(
                    hashtags = activeHashtags.filter {
                        val clean = query.trim().lowercase().removePrefix("#")
                        clean.isBlank() || it.tag.contains(clean)
                    },
                    onSelectHashtag = onOpenHashtagDetail
                )
            }
        }
    }
}

@Composable
private fun VideosResultGrid(
    state: UiState<List<VideoRecord>>,
    emptyText: String,
    onOpenVideo: (VideoRecord) -> Unit
) {
    when (state) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(state.message, color = MaterialTheme.colorScheme.error) }
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 84.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.data, key = { it.id }) { video ->
                        DiscoverVideoCard(video = video, onClick = { onOpenVideo(video) })
                    }
                }
            }
        }
    }
}

@Composable
fun DiscoverVideoCard(
    video: VideoRecord,
    onClick: () -> Unit,
    badgeLabel: String? = null
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PulseSurfaceElevated),
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(9f / 14f)
            .testTag("video_card_${video.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(PulseSurfaceElevated, PulseVoidBlack)))
        ) {
            Icon(
                imageVector = if (video.postType == MediaPostType.PHOTO_CAROUSEL) Icons.Default.Collections else Icons.Default.PlayCircleOutline,
                contentDescription = video.caption,
                tint = PulseCyan.copy(alpha = 0.75f),
                modifier = Modifier.align(Alignment.Center).size(42.dp)
            )
            if (badgeLabel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(text = badgeLabel, style = MaterialTheme.typography.labelSmall, color = PulseCoral)
                }
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("@${video.authorUsername}", style = MaterialTheme.typography.labelMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (video.caption.isNotBlank()) {
                    Text(video.caption, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.85f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                Text("${formatCompactCount(video.viewsCount)} • ${formatCompactCount(video.likesCount)} ❤", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

@Composable
private fun CreatorsResultList(
    state: UiState<List<PublicProfile>>,
    emptyText: String,
    onRetry: () -> Unit,
    onOpenCreator: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    when (state) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        is UiState.Error -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(state.message, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRetry) { Text(strings.retry) }
        }
        is UiState.Success -> {
            if (state.data.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
                    items(state.data, key = { it.userId }) { profile ->
                        Card(
                            onClick = { onOpenCreator(profile.userId) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().testTag("creator_row_${profile.userId}")
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                CreatorAvatar(displayName = profile.displayName, avatarUrl = profile.avatarUrl, size = 48.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("@${profile.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                    if (profile.bio.isNotBlank()) {
                                        Text(profile.bio, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                                Text("${formatCompactCount(profile.followersCount)} ${strings.followersLabel}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SoundsList(
    sounds: List<SoundRecord>,
    emptyText: String,
    onOpenSound: (SoundRecord) -> Unit
) {
    val strings = LocalAppStrings.current
    if (sounds.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(emptyText, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
            items(sounds, key = { it.id }) { sound ->
                Card(
                    onClick = { onOpenSound(sound) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("sound_row_${sound.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.MusicNote, contentDescription = null, tint = PulseCoral)
                            Column {
                                Text(sound.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("@${sound.creatorUsername}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Text("${sound.useCount} ${strings.videosCountSuffix}", style = MaterialTheme.typography.labelMedium, color = PulseCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun HashtagsList(
    hashtags: List<HashtagSummary>,
    onSelectHashtag: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    if (hashtags.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(strings.searchNoResults, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 84.dp)) {
            item {
                Text(strings.activeHashtagsHeader, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 4.dp))
            }
            items(hashtags, key = { it.tag }) { item ->
                Card(
                    onClick = { onSelectHashtag(item.tag) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("hashtag_row_${item.tag}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Default.Tag, contentDescription = null, tint = PulseCyan)
                            Text("#${item.tag}", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("${item.count} ${strings.videosCountSuffix}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
