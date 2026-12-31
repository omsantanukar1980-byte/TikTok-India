package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.UiState
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.model.BlockedUserRecord
import com.example.model.PublicProfile
import com.example.model.SavedCollectionRecord
import com.example.model.SavedVideo
import com.example.model.VideoPrivacy
import com.example.model.VideoRecord
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.LanguageSelectorChip
import com.example.ui.components.ReportContentDialog
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.PulseCyan
import com.example.ui.theme.PulseVoidBlack

@Composable
fun ProfileScreen(
    profileState: UiState<PublicProfile?>,
    videosState: UiState<List<VideoRecord>>,
    likedVideos: List<SavedVideo>,
    savedVideos: List<SavedVideo>,
    collections: List<SavedCollectionRecord>,
    selectedCollectionId: String?,
    selectedCollectionItems: List<SavedVideo>,
    blockedUsers: List<BlockedUserRecord>,
    isOwnProfile: Boolean,
    isFollowing: Boolean,
    currentLanguage: AppLanguage,
    reducedMotion: Boolean,
    onBack: (() -> Unit)?,
    onToggleFollow: (PublicProfile) -> Unit,
    onMessageUser: (PublicProfile) -> Unit,
    onEditOwnProfile: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenAi: () -> Unit,
    onSelectCollection: (String?) -> Unit,
    onCreateCollection: (String) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onReducedMotionChanged: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    onOpenVideo: (VideoRecord) -> Unit,
    onOpenSavedVideoId: (String) -> Unit,
    onEditVideo: (VideoRecord, String, String, String) -> Unit,
    onDeleteVideo: (VideoRecord) -> Unit,
    onUnblockUser: (String) -> Unit,
    onBlockUser: (PublicProfile) -> Unit,
    onReportUser: (PublicProfile, String, String?) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    if (!isOwnProfile && onBack != null) {
        BackHandler(onBack = onBack)
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showNewCollectionDialog by remember { mutableStateOf(false) }
    var editingVideo by remember { mutableStateOf<VideoRecord?>(null) }
    var deletingVideo by remember { mutableStateOf<VideoRecord?>(null) }
    var reportingProfile by remember { mutableStateOf<PublicProfile?>(null) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PulseVoidBlack)
            .statusBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        when (profileState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(profileState.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                val profile = profileState.data
                if (profile == null) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(strings.searchNoResults, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    val videosList = (videosState as? UiState.Success)?.data.orEmpty()
                    val totalLikes = videosList.sumOf { it.likesCount }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 820.dp)
                    ) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (onBack != null && !isOwnProfile) {
                                        IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back)
                                        }
                                    } else {
                                        Row {
                                            IconButton(onClick = onOpenStudio, modifier = Modifier.testTag("profile_studio_button")) {
                                                Icon(Icons.Default.Analytics, contentDescription = strings.navStudio, tint = PulseCoral)
                                            }
                                            IconButton(onClick = onOpenAi, modifier = Modifier.testTag("profile_ai_button")) {
                                                Icon(Icons.Default.AutoAwesome, contentDescription = strings.navAi, tint = PulseCyan)
                                            }
                                        }
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("@${profile.username}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        if (profile.verified) {
                                            Icon(Icons.Default.Verified, contentDescription = "Verified", tint = PulseCyan, modifier = Modifier.size(16.dp))
                                        }
                                    }

                                    if (isOwnProfile) {
                                        IconButton(onClick = { showSettingsDialog = true }, modifier = Modifier.testTag("profile_settings_button")) {
                                            Icon(Icons.Default.Settings, contentDescription = strings.settingsTitle)
                                        }
                                    } else {
                                        Box {
                                            IconButton(onClick = { showOverflowMenu = true }) {
                                                Icon(Icons.Default.MoreVert, contentDescription = strings.reportContent)
                                            }
                                            DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                                                DropdownMenuItem(text = { Text(strings.reportContent) }, onClick = { showOverflowMenu = false; reportingProfile = profile })
                                                DropdownMenuItem(text = { Text(strings.blockUser) }, onClick = { showOverflowMenu = false; onBlockUser(profile) })
                                            }
                                        }
                                    }
                                }

                                CreatorAvatar(displayName = profile.displayName, avatarUrl = profile.avatarUrl, size = 84.dp)
                                Spacer(Modifier.height(10.dp))
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.headlineSmall)
                                    if (profile.isBusinessAccount) {
                                        Surface(shape = RoundedCornerShape(8.dp), color = PulseCyan.copy(alpha = 0.2f)) {
                                            Text(
                                                text = profile.businessCategory?.ifBlank { strings.businessBadge } ?: strings.businessBadge,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PulseCyan,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (profile.bio.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(profile.bio, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                profile.businessWebsite?.takeIf { it.startsWith("https://") || it.startsWith("http://") }?.let { url ->
                                    TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) {
                                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(url, maxLines = 1)
                                    }
                                }

                                Spacer(Modifier.height(12.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    StatBlock(formatCompactCount(profile.followingCount), strings.followingLabel)
                                    StatBlock(formatCompactCount(profile.followersCount), strings.followersLabel)
                                    StatBlock(formatCompactCount(totalLikes), strings.likesLabel)
                                }

                                Spacer(Modifier.height(14.dp))
                                if (isOwnProfile) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                                        OutlinedButton(onClick = onEditOwnProfile, modifier = Modifier.heightIn(min = 48.dp).testTag("edit_profile_button")) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.editProfile)
                                        }
                                        Button(onClick = onOpenStudio, modifier = Modifier.heightIn(min = 48.dp).testTag("open_studio_cta")) {
                                            Text(strings.navStudio)
                                        }
                                    }
                                } else {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)) {
                                        Button(
                                            onClick = { onToggleFollow(profile) },
                                            colors = if (isFollowing) ButtonDefaults.outlinedButtonColors() else ButtonDefaults.buttonColors(),
                                            modifier = Modifier.heightIn(min = 48.dp).testTag("profile_follow_button")
                                        ) {
                                            Text(if (isFollowing) strings.following else strings.follow)
                                        }
                                        OutlinedButton(onClick = { onMessageUser(profile) }, modifier = Modifier.heightIn(min = 48.dp).testTag("profile_message_button")) {
                                            Icon(Icons.AutoMirrored.Filled.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(strings.messageUser)
                                        }
                                    }
                                }

                                Spacer(Modifier.height(14.dp))
                                if (isOwnProfile) {
                                    PrimaryTabRow(selectedTabIndex = selectedTab, containerColor = Color.Transparent) {
                                        Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("${strings.myVideosTab} (${videosList.size})") }, modifier = Modifier.testTag("profile_tab_posts"))
                                        Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("${strings.likedTab} (${likedVideos.size})") }, modifier = Modifier.testTag("profile_tab_liked"))
                                        Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("${strings.savedTab} (${savedVideos.size})") }, modifier = Modifier.testTag("profile_tab_collections"))
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }

                        if (!isOwnProfile || selectedTab == 0) {
                            when (videosState) {
                                is UiState.Loading -> item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                                }
                                is UiState.Error -> item(span = { GridItemSpan(maxLineSpan) }) {
                                    Text(videosState.message, color = MaterialTheme.colorScheme.error)
                                }
                                is UiState.Success -> {
                                    if (videosState.data.isEmpty()) {
                                        item(span = { GridItemSpan(maxLineSpan) }) {
                                            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                                Text(strings.noVideosYet, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    } else {
                                        items(videosState.data, key = { it.id }) { video ->
                                            val privacyBadge = if (isOwnProfile) {
                                                when (VideoPrivacy.fromWire(video.privacy)) {
                                                    VideoPrivacy.PUBLIC -> strings.privacyPublic
                                                    VideoPrivacy.FOLLOWERS -> strings.privacyFollowers
                                                    VideoPrivacy.PRIVATE -> strings.privacyPrivate
                                                }
                                            } else null
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                DiscoverVideoCard(video = video, onClick = { onOpenVideo(video) }, badgeLabel = privacyBadge)
                                                if (isOwnProfile) {
                                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                                        IconButton(onClick = { editingVideo = video }) {
                                                            Icon(Icons.Default.Edit, contentDescription = strings.editVideoTitle, modifier = Modifier.size(18.dp))
                                                        }
                                                        IconButton(onClick = { deletingVideo = video }) {
                                                            Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (selectedTab == 1) {
                            if (likedVideos.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        Text(strings.noLikedVideosYet, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            } else {
                                items(likedVideos, key = { it.videoId }) { liked ->
                                    SavedVideoGridTile(item = liked, onClick = { onOpenSavedVideoId(liked.videoId) })
                                }
                            }
                        } else {
                            item(span = { GridItemSpan(maxLineSpan) }) {
                                LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 4.dp)
                                ) {
                                    item {
                                        FilterChip(
                                            selected = selectedCollectionId == null,
                                            onClick = { onSelectCollection(null) },
                                            label = { Text("${strings.savedTab} (${savedVideos.size})") }
                                        )
                                    }
                                    items(collections, key = { it.id }) { col ->
                                        FilterChip(
                                            selected = selectedCollectionId == col.id,
                                            onClick = { onSelectCollection(col.id) },
                                            label = { Text("${col.name} (${col.itemsCount})") }
                                        )
                                    }
                                    item {
                                        OutlinedButton(onClick = { showNewCollectionDialog = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.newCollectionAction)
                                        }
                                    }
                                }
                            }
                            val activeItems = if (selectedCollectionId == null) savedVideos else selectedCollectionItems
                            if (activeItems.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                                        Text(strings.noSavedVideos, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            } else {
                                items(activeItems, key = { it.videoId }) { saved ->
                                    SavedVideoGridTile(item = saved, onClick = { onOpenSavedVideoId(saved.videoId) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showSettingsDialog = false },
            title = { Text(strings.settingsTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleSmall)
                        LanguageSelectorChip(currentLanguage = currentLanguage, onLanguageSelected = onLanguageSelected)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(strings.reducedMotionLabel, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Switch(checked = reducedMotion, onCheckedChange = onReducedMotionChanged)
                    }
                    if (blockedUsers.isNotEmpty()) {
                        Text(strings.blockedUsersTitle, style = MaterialTheme.typography.titleSmall)
                        blockedUsers.forEach { blocked ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("@${blocked.blockedUsername}", style = MaterialTheme.typography.bodyMedium)
                                TextButton(onClick = { onUnblockUser(blocked.blockedUid) }) { Text(strings.unblock) }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = { showSettingsDialog = false; onSignOut() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("sign_out_button")
                    ) {
                        Text(strings.signOut, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSettingsDialog = false }) { Text(strings.close) } }
        )
    }

    if (showNewCollectionDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCollectionDialog = false },
            title = { Text(strings.newCollectionAction) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text(strings.collectionNameHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) onCreateCollection(name.trim())
                        showNewCollectionDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showNewCollectionDialog = false }) { Text(strings.cancel) } }
        )
    }

    editingVideo?.let { target ->
        var editCaption by remember(target.id) { mutableStateOf(target.caption) }
        var editHashtags by remember(target.id) { mutableStateOf(target.hashtags.joinToString(" ") { "#$it" }) }
        var editSound by remember(target.id) { mutableStateOf(target.soundTitle) }
        AlertDialog(
            onDismissRequest = { editingVideo = null },
            title = { Text(strings.editVideoTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = editCaption, onValueChange = { if (it.length <= 300) editCaption = it }, label = { Text(strings.captionLabel) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editHashtags, onValueChange = { editHashtags = it }, label = { Text(strings.hashtagsLabel) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = editSound, onValueChange = { if (it.length <= 80) editSound = it }, label = { Text(strings.soundLabel) }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = { onEditVideo(target, editCaption, editHashtags, editSound); editingVideo = null }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { editingVideo = null }) { Text(strings.cancel) } }
        )
    }

    deletingVideo?.let { target ->
        AlertDialog(
            onDismissRequest = { deletingVideo = null },
            title = { Text(strings.delete) },
            text = { Text(strings.deleteVideoConfirm) },
            confirmButton = {
                Button(onClick = { onDeleteVideo(target); deletingVideo = null }, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) {
                    Text(strings.delete)
                }
            },
            dismissButton = { TextButton(onClick = { deletingVideo = null }) { Text(strings.cancel) } }
        )
    }

    reportingProfile?.let { target ->
        ReportContentDialog(
            onDismiss = { reportingProfile = null },
            onSubmit = { reason, details -> onReportUser(target, reason, details); reportingProfile = null }
        )
    }
}

@Composable
private fun SavedVideoGridTile(item: SavedVideo, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("@${item.authorUsername}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary, maxLines = 1)
            Text(item.caption.ifBlank { item.videoId }, style = MaterialTheme.typography.bodySmall, maxLines = 3)
        }
    }
}

@Composable
private fun StatBlock(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
