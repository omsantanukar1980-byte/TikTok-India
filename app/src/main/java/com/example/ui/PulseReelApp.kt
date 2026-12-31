package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.ai.AiAppSnapshotContext
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.core.AppContainer
import com.example.core.UiState
import com.example.i18n.AppLanguage
import com.example.i18n.LocalAppStrings
import com.example.i18n.LocalReducedMotion
import com.example.i18n.stringsForLanguage
import com.example.model.CreationSourceContext
import com.example.model.PublicProfile
import com.example.model.VideoRecord
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CommentsBottomSheet
import com.example.ui.screens.CreateScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.HashtagDetailScreen
import com.example.ui.screens.InboxScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.ProfileEditorScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SoundDetailScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.TikTokAiScreen
import com.example.ui.screens.VideoPlayerDetailScreen
import com.example.ui.theme.PulseReelTheme
import com.example.ui.theme.PulseSurfaceDark
import com.example.viewmodel.CreateViewModel
import com.example.viewmodel.DiscoverViewModel
import com.example.viewmodel.FeedMode
import com.example.viewmodel.FeedViewModel
import com.example.viewmodel.InboxViewModel
import com.example.viewmodel.LiveViewModel
import com.example.viewmodel.ProfileViewModel
import com.example.viewmodel.SessionViewModel
import com.example.viewmodel.StudioViewModel
import com.example.viewmodel.TikTokAiViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable data object FeedRoute
@Serializable data object DiscoverRoute
@Serializable data object CreateRoute
@Serializable data object TikTokAiRoute
@Serializable data object LiveRoute
@Serializable data object StudioRoute
@Serializable data object InboxRoute
@Serializable data object OwnProfileRoute
@Serializable data class CreatorProfileRoute(val userId: String)
@Serializable data class VideoDetailRoute(val videoId: String)
@Serializable data class SoundDetailRoute(val soundTitle: String, val soundId: String? = null)
@Serializable data class HashtagDetailRoute(val tag: String)

@Composable
fun PulseReelApp(container: AppContainer) {
    val prefsLangCode by container.preferencesStore.languageCodeFlow.collectAsStateWithLifecycle(initialValue = "en")
    val prefsReducedMotion by container.preferencesStore.reducedMotionFlow.collectAsStateWithLifecycle(initialValue = false)

    val scope = rememberCoroutineScope()
    val currentUser by container.auth.authStateFlow().collectAsStateWithLifecycle(initialValue = container.auth.currentUser)

    val activeLanguage = AppLanguage.fromCode(prefsLangCode)
    val appStrings = remember(activeLanguage) { stringsForLanguage(activeLanguage) }
    val layoutDirection = if (activeLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    PulseReelTheme {
        CompositionLocalProvider(
            LocalAppStrings provides appStrings,
            LocalLayoutDirection provides layoutDirection,
            LocalReducedMotion provides prefsReducedMotion
        ) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    currentLanguage = activeLanguage,
                    onLanguageSelected = { lang -> scope.launch { container.preferencesStore.setLanguageCode(lang.code) } },
                    onAuthSuccess = {}
                )
            } else {
                key(user.uid) {
                    AuthenticatedShell(
                        container = container,
                        currentUserId = user.uid,
                        suggestedDisplayName = user.displayName.orEmpty(),
                        suggestedAvatarUrl = user.photoUrl?.toString(),
                        fallbackLanguage = activeLanguage,
                        fallbackReducedMotion = prefsReducedMotion
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedShell(
    container: AppContainer,
    currentUserId: String,
    suggestedDisplayName: String,
    suggestedAvatarUrl: String?,
    fallbackLanguage: AppLanguage,
    fallbackReducedMotion: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val sessionViewModel: SessionViewModel = viewModel(
        key = "session_$currentUserId",
        factory = viewModelFactory {
            initializer { SessionViewModel(container.userRepository, container.preferencesStore, currentUserId) }
        }
    )

    val myProfileState by sessionViewModel.myProfileState.collectAsStateWithLifecycle()
    val myAccount by sessionViewModel.myAccountState.collectAsStateWithLifecycle()
    val followingIds by sessionViewModel.followingIds.collectAsStateWithLifecycle()
    val blockedUsers by sessionViewModel.blockedUsers.collectAsStateWithLifecycle()
    val profileSaveLoading by sessionViewModel.profileSaveLoading.collectAsStateWithLifecycle()
    val profileSaveError by sessionViewModel.profileSaveError.collectAsStateWithLifecycle()

    val effectiveLanguage = myAccount?.languageCode?.let { AppLanguage.fromCode(it) } ?: fallbackLanguage
    val effectiveReducedMotion = myAccount?.reducedMotion ?: fallbackReducedMotion

    LaunchedEffect(myAccount?.languageCode, myAccount?.reducedMotion) {
        myAccount?.let { acc ->
            container.preferencesStore.setLanguageCode(acc.languageCode)
            container.preferencesStore.setReducedMotion(acc.reducedMotion)
        }
    }

    val effectiveStrings = remember(effectiveLanguage) { stringsForLanguage(effectiveLanguage) }
    val effectiveDirection = if (effectiveLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppStrings provides effectiveStrings,
        LocalLayoutDirection provides effectiveDirection,
        LocalReducedMotion provides effectiveReducedMotion
    ) {
        when (val state = myProfileState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is UiState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text(state.message, color = MaterialTheme.colorScheme.error) }
            is UiState.Success -> {
                val myProfile = state.data
                if (myProfile == null) {
                    ProfileEditorScreen(
                        initialProfile = null,
                        suggestedDisplayName = suggestedDisplayName,
                        suggestedAvatarUrl = suggestedAvatarUrl,
                        currentLanguage = effectiveLanguage,
                        reducedMotion = effectiveReducedMotion,
                        isLoading = profileSaveLoading,
                        errorMessage = profileSaveError,
                        isOnboarding = true,
                        onLanguageSelected = { sessionViewModel.setLanguage(it) },
                        onReducedMotionChanged = { sessionViewModel.setReducedMotion(it) },
                        onSave = { username, displayName, bio, avatarUrl, privacyMode, acctType, bizCat, bizWeb ->
                            sessionViewModel.saveProfile(
                                username = username,
                                displayName = displayName,
                                bio = bio,
                                avatarUrl = avatarUrl,
                                privacyMode = privacyMode,
                                language = effectiveLanguage,
                                reducedMotion = effectiveReducedMotion,
                                accountType = acctType,
                                businessCategory = bizCat,
                                businessWebsite = bizWeb
                            )
                        },
                        onSignOut = { signOut(credentialManager, scope) }
                    )
                } else {
                    MainSocialScaffold(
                        container = container,
                        sessionViewModel = sessionViewModel,
                        myProfile = myProfile,
                        myAccount = myAccount,
                        followingIds = followingIds,
                        blockedUsers = blockedUsers,
                        currentLanguage = effectiveLanguage,
                        reducedMotion = effectiveReducedMotion,
                        onSignOut = { signOut(credentialManager, scope) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainSocialScaffold(
    container: AppContainer,
    sessionViewModel: SessionViewModel,
    myProfile: PublicProfile,
    myAccount: com.example.model.PrivateUserAccount?,
    followingIds: Set<String>,
    blockedUsers: List<com.example.model.BlockedUserRecord>,
    currentLanguage: AppLanguage,
    reducedMotion: Boolean,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val feedViewModel: FeedViewModel = viewModel(
        key = "feed_${myProfile.userId}",
        factory = viewModelFactory {
            initializer {
                FeedViewModel(container.videoRepository, container.engagementRepository, container.userRepository, myProfile.userId)
            }
        }
    )
    val createViewModel: CreateViewModel = viewModel(
        key = "create_${myProfile.userId}",
        factory = viewModelFactory {
            initializer { CreateViewModel(container.videoRepository, container.tikTokAiService) }
        }
    )
    val discoverViewModel: DiscoverViewModel = viewModel(
        key = "discover_${myProfile.userId}",
        factory = viewModelFactory {
            initializer {
                DiscoverViewModel(container.videoRepository, container.userRepository, container.liveAndPromoteRepository, myProfile.userId)
            }
        }
    )
    val inboxViewModel: InboxViewModel = viewModel(
        key = "inbox_${myProfile.userId}",
        factory = viewModelFactory {
            initializer { InboxViewModel(container.inboxRepository, container.userRepository, myProfile.userId) }
        }
    )
    val tikTokAiViewModel: TikTokAiViewModel = viewModel(
        key = "ai_${myProfile.userId}",
        factory = viewModelFactory { initializer { TikTokAiViewModel(container.tikTokAiService) } }
    )
    val liveViewModel: LiveViewModel = viewModel(
        key = "live_${myProfile.userId}",
        factory = viewModelFactory { initializer { LiveViewModel(container.liveAndPromoteRepository, myProfile.userId) } }
    )
    val studioViewModel: StudioViewModel = viewModel(
        key = "studio_${myProfile.userId}",
        factory = viewModelFactory {
            initializer {
                StudioViewModel(container.userRepository, container.videoRepository, container.liveAndPromoteRepository, myProfile.userId)
            }
        }
    )

    val feedMode by feedViewModel.feedMode.collectAsStateWithLifecycle()
    val discoveryState by feedViewModel.discoveryFeedState.collectAsStateWithLifecycle()
    val followingState by feedViewModel.followingFeedState.collectAsStateWithLifecycle()
    val savedVideos by feedViewModel.savedVideos.collectAsStateWithLifecycle()
    val collections by feedViewModel.collections.collectAsStateWithLifecycle()
    val likedVideoIds by feedViewModel.likedVideoIds.collectAsStateWithLifecycle()
    val resolvedUrls by feedViewModel.resolvedUrls.collectAsStateWithLifecycle()
    val isMuted by feedViewModel.isMuted.collectAsStateWithLifecycle()
    val isClearMode by feedViewModel.isClearMode.collectAsStateWithLifecycle()
    val captionsEnabled by feedViewModel.captionsEnabled.collectAsStateWithLifecycle()
    val activeCommentVideo by feedViewModel.activeCommentVideo.collectAsStateWithLifecycle()
    val commentsState by feedViewModel.commentsState.collectAsStateWithLifecycle()

    val conversationsState by inboxViewModel.conversationsState.collectAsStateWithLifecycle()
    val notificationsState by inboxViewModel.notificationsState.collectAsStateWithLifecycle()

    val unreadInboxCount = remember(conversationsState, notificationsState, myProfile.userId) {
        val convUnread = (conversationsState as? UiState.Success)?.data?.count { myProfile.userId in it.unreadBy } ?: 0
        val notifUnread = (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0
        convUnread + notifUnread
    }

    var isEditingOwnProfile by remember { mutableStateOf(false) }
    var selectedVideoForDetail by remember { mutableStateOf<VideoRecord?>(null) }

    val profileSaveLoading by sessionViewModel.profileSaveLoading.collectAsStateWithLifecycle()
    val profileSaveError by sessionViewModel.profileSaveError.collectAsStateWithLifecycle()

    if (isEditingOwnProfile) {
        ProfileEditorScreen(
            initialProfile = myProfile,
            suggestedDisplayName = myProfile.displayName,
            suggestedAvatarUrl = myProfile.avatarUrl,
            currentLanguage = currentLanguage,
            reducedMotion = reducedMotion,
            isLoading = profileSaveLoading,
            errorMessage = profileSaveError,
            isOnboarding = false,
            onLanguageSelected = { sessionViewModel.setLanguage(it) },
            onReducedMotionChanged = { sessionViewModel.setReducedMotion(it) },
            onSave = { username, displayName, bio, avatarUrl, privacyMode, acctType, bizCat, bizWeb ->
                sessionViewModel.saveProfile(
                    username = username,
                    displayName = displayName,
                    bio = bio,
                    avatarUrl = avatarUrl,
                    privacyMode = privacyMode,
                    language = currentLanguage,
                    reducedMotion = reducedMotion,
                    accountType = acctType,
                    businessCategory = bizCat,
                    businessWebsite = bizWeb,
                    onSuccess = { isEditingOwnProfile = false }
                )
            },
            onCancel = {
                sessionViewModel.clearProfileError()
                isEditingOwnProfile = false
            }
        )
        return
    }

    fun showToast(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun openCreator(userId: String) {
        if (userId == myProfile.userId) {
            navController.navigate(OwnProfileRoute) { launchSingleTop = true }
        } else {
            navController.navigate(CreatorProfileRoute(userId)) { launchSingleTop = true }
        }
    }

    fun openVideoDetail(video: VideoRecord) {
        selectedVideoForDetail = video
        navController.navigate(VideoDetailRoute(video.id)) { launchSingleTop = true }
    }

    fun openCreationWithContext(ctx: CreationSourceContext) {
        createViewModel.setCreationSource(ctx)
        navController.navigate(CreateRoute) { launchSingleTop = true }
    }

    val isTopLevelRoute = currentDestination?.hasRoute<FeedRoute>() == true ||
        currentDestination?.hasRoute<DiscoverRoute>() == true ||
        currentDestination?.hasRoute<CreateRoute>() == true ||
        currentDestination?.hasRoute<InboxRoute>() == true ||
        currentDestination?.hasRoute<OwnProfileRoute>() == true

    val bottomNavItems = listOf(
        Triple(FeedRoute, strings.navFeed, Icons.Filled.Home to Icons.Outlined.Home),
        Triple(DiscoverRoute, strings.navDiscover, Icons.Filled.Explore to Icons.Outlined.Explore),
        Triple(CreateRoute, strings.navCreate, Icons.Filled.AddBox to Icons.Outlined.AddBox),
        Triple(InboxRoute, strings.navInbox, Icons.Filled.Inbox to Icons.Outlined.Inbox),
        Triple(OwnProfileRoute, strings.navProfile, Icons.Filled.Person to Icons.Outlined.Person)
    )
    val railNavItems = listOf(
        Triple(FeedRoute, strings.navFeed, Icons.Filled.Home to Icons.Outlined.Home),
        Triple(DiscoverRoute, strings.navDiscover, Icons.Filled.Explore to Icons.Outlined.Explore),
        Triple(CreateRoute, strings.navCreate, Icons.Filled.AddBox to Icons.Outlined.AddBox),
        Triple(TikTokAiRoute, strings.navAi, Icons.Filled.AutoAwesome to Icons.Outlined.AutoAwesome),
        Triple(LiveRoute, strings.navLive, Icons.Filled.LiveTv to Icons.Outlined.LiveTv),
        Triple(InboxRoute, strings.navInbox, Icons.Filled.Inbox to Icons.Outlined.Inbox),
        Triple(StudioRoute, strings.navStudio, Icons.Filled.Analytics to Icons.Outlined.Analytics),
        Triple(OwnProfileRoute, strings.navProfile, Icons.Filled.Person to Icons.Outlined.Person)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useRail && isTopLevelRoute && !isClearMode) {
                    NavigationBar(
                        containerColor = PulseSurfaceDark.copy(alpha = 0.96f),
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        bottomNavItems.forEach { (route, label, icons) ->
                            val selected = currentDestination?.hasRoute(route::class) == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(route) {
                                        popUpTo<FeedRoute> { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    val iconVec = if (selected) icons.first else icons.second
                                    if (route == InboxRoute && unreadInboxCount > 0) {
                                        BadgedBox(badge = { Badge { Text(unreadInboxCount.toString()) } }) {
                                            Icon(iconVec, contentDescription = label)
                                        }
                                    } else {
                                        Icon(iconVec, contentDescription = label)
                                    }
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${route::class.simpleName}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail && !isClearMode) {
                    NavigationRail(containerColor = PulseSurfaceDark, modifier = Modifier.fillMaxHeight()) {
                        railNavItems.forEach { (route, label, icons) ->
                            val selected = currentDestination?.hasRoute(route::class) == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(route) {
                                        popUpTo<FeedRoute> { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    val iconVec = if (selected) icons.first else icons.second
                                    if (route == InboxRoute && unreadInboxCount > 0) {
                                        BadgedBox(badge = { Badge { Text(unreadInboxCount.toString()) } }) {
                                            Icon(iconVec, contentDescription = label)
                                        }
                                    } else {
                                        Icon(iconVec, contentDescription = label)
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = FeedRoute,
                    modifier = Modifier.weight(1f).fillMaxHeight()
                ) {
                    composable<FeedRoute> {
                        FeedScreen(
                            feedMode = feedMode,
                            discoveryState = discoveryState,
                            followingState = followingState,
                            myProfile = myProfile,
                            likedVideoIds = likedVideoIds,
                            savedVideoIds = savedVideos.map { it.videoId }.toSet(),
                            followingIds = followingIds,
                            collections = collections,
                            resolvedUrls = resolvedUrls,
                            isMuted = isMuted,
                            isClearMode = isClearMode,
                            captionsEnabled = captionsEnabled,
                            onSelectMode = {
                                if (it == FeedMode.LIVE) {
                                    navController.navigate(LiveRoute) { launchSingleTop = true }
                                } else {
                                    feedViewModel.setFeedMode(it)
                                }
                            },
                            onOpenLive = { navController.navigate(LiveRoute) { launchSingleTop = true } },
                            onOpenAi = { navController.navigate(TikTokAiRoute) { launchSingleTop = true } },
                            onToggleMute = { feedViewModel.toggleMute() },
                            onToggleClearMode = { feedViewModel.toggleClearMode() },
                            onToggleCaptions = { feedViewModel.toggleCaptions() },
                            onLoadMore = { feedViewModel.loadMore() },
                            onRefresh = { feedViewModel.refresh() },
                            onPrefetchAround = { vids, idx -> feedViewModel.prefetchAroundIndex(vids, idx) },
                            onResolveUrl = { feedViewModel.ensurePlayableUrl(it) },
                            onRecordView = { feedViewModel.recordResponsibleView(it) },
                            onRecordWatchTelemetry = { v, ms, pct, rep -> feedViewModel.recordWatchTelemetry(v, ms, pct, rep) },
                            onToggleLike = { v -> feedViewModel.toggleLike(v, myProfile) { showToast(it) } },
                            onToggleSave = { v -> feedViewModel.toggleSave(v) },
                            onSaveToCollection = { colId, v ->
                                feedViewModel.saveToCollection(colId, v) { res ->
                                    res.onSuccess { showToast(strings.saveVideo) }
                                        .onFailure { showToast(it.localizedMessage ?: "Failed to save") }
                                }
                            },
                            onCreateCollectionAndSave = { name, v ->
                                feedViewModel.createAndSaveToCollection(name, v) { res ->
                                    res.onSuccess { showToast(strings.saveVideo) }
                                        .onFailure { showToast(it.localizedMessage ?: "Failed to save") }
                                }
                            },
                            onOpenComments = { feedViewModel.openComments(it) },
                            onToggleFollow = { authorId, foll -> sessionViewModel.toggleFollow(myProfile, authorId, foll) },
                            onOpenCreator = { openCreator(it) },
                            onOpenHashtag = { tag -> navController.navigate(HashtagDetailRoute(tag)) { launchSingleTop = true } },
                            onOpenSound = { title, id -> navController.navigate(SoundDetailRoute(title, id)) { launchSingleTop = true } },
                            onStartDuet = { v -> openCreationWithContext(CreationSourceContext.Duet(v)) },
                            onStartStitch = { v -> openCreationWithContext(CreationSourceContext.Stitch(v)) },
                            onPromoteFree = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                            onShowMessage = { showToast(it) },
                            onReportVideo = { vidId, reason, details ->
                                sessionViewModel.submitReport("video", vidId, reason, details) { showToast(strings.reportSubmitted) }
                            },
                            onBlockUser = { uid, uname ->
                                sessionViewModel.blockUser(uid, uname) { showToast(strings.blockSuccess) }
                            }
                        )
                    }

                    composable<DiscoverRoute> {
                        val query by discoverViewModel.query.collectAsStateWithLifecycle()
                        val creators by discoverViewModel.creatorsResult.collectAsStateWithLifecycle()
                        val videos by discoverViewModel.matchingVideos.collectAsStateWithLifecycle()
                        val sounds by discoverViewModel.matchingSounds.collectAsStateWithLifecycle()
                        val hashtags by discoverViewModel.activeHashtags.collectAsStateWithLifecycle()
                        DiscoverScreen(
                            query = query,
                            creatorsState = creators,
                            videosState = videos,
                            sounds = sounds,
                            activeHashtags = hashtags,
                            onQueryChange = { discoverViewModel.updateQuery(it) },
                            onRetryCreators = { discoverViewModel.searchCreators() },
                            onOpenCreator = { openCreator(it) },
                            onOpenVideo = { openVideoDetail(it) },
                            onOpenSound = { title, id -> navController.navigate(SoundDetailRoute(title, id)) { launchSingleTop = true } },
                            onOpenHashtagDetail = { tag -> navController.navigate(HashtagDetailRoute(tag)) { launchSingleTop = true } },
                            onOpenAi = { navController.navigate(TikTokAiRoute) { launchSingleTop = true } }
                        )
                    }

                    composable<CreateRoute> {
                        val publishState by createViewModel.publishState.collectAsStateWithLifecycle()
                        val creationSource by createViewModel.creationSource.collectAsStateWithLifecycle()
                        val aiGenerating by createViewModel.aiGenerating.collectAsStateWithLifecycle()
                        CreateScreen(
                            myProfile = myProfile,
                            publishState = publishState,
                            creationSource = creationSource,
                            aiGenerating = aiGenerating,
                            onClearCreationSource = { createViewModel.clearCreationSource() },
                            onGenerateAiDraft = { topic, sound, onDone ->
                                createViewModel.generateAiDraftAndCaptions(topic, sound, currentLanguage.nativeName, onDone)
                            },
                            onPublish = { req -> createViewModel.publishPost(req) },
                            onResetState = { createViewModel.resetState() },
                            onShowMessage = { showToast(it) },
                            onPublishedNavigateToProfile = { navController.navigate(OwnProfileRoute) { launchSingleTop = true } }
                        )
                    }

                    composable<TikTokAiRoute> {
                        val aiMessages by tikTokAiViewModel.messages.collectAsStateWithLifecycle()
                        val promptState by tikTokAiViewModel.promptState.collectAsStateWithLifecycle()
                        val analytics by studioViewModel.analyticsSummary.collectAsStateWithLifecycle()
                        val campaigns by studioViewModel.myCampaigns.collectAsStateWithLifecycle()
                        val publicFeedList = (discoveryState as? UiState.Success)?.data.orEmpty()
                        val hashtags by discoverViewModel.activeHashtags.collectAsStateWithLifecycle()
                        val sounds by discoverViewModel.matchingSounds.collectAsStateWithLifecycle()
                        val snapshotContext = remember(myProfile, analytics, publicFeedList, hashtags, sounds, campaigns, currentLanguage) {
                            AiAppSnapshotContext(
                                myProfile = myProfile,
                                analytics = analytics,
                                publicFeed = publicFeedList,
                                trendingHashtags = hashtags,
                                topSounds = sounds,
                                activePromoteCampaigns = campaigns,
                                languageName = currentLanguage.nativeName
                            )
                        }
                        TikTokAiScreen(
                            messages = aiMessages,
                            promptState = promptState,
                            snapshotContext = snapshotContext,
                            onBack = { navController.popBackStack() },
                            onSendPrompt = { prompt, ctx -> tikTokAiViewModel.sendPrompt(prompt, ctx) },
                            onClearChat = { tikTokAiViewModel.clearConversation() },
                            onDismissError = { tikTokAiViewModel.clearError() }
                        )
                    }

                    composable<LiveRoute> {
                        val streams by liveViewModel.liveStreamsState.collectAsStateWithLifecycle()
                        val activeStreamId by liveViewModel.activeStreamId.collectAsStateWithLifecycle()
                        val liveChat by liveViewModel.liveChatState.collectAsStateWithLifecycle()
                        val wallet by liveViewModel.walletState.collectAsStateWithLifecycle()
                        LiveScreen(
                            myProfile = myProfile,
                            liveStreamsState = streams,
                            activeStreamId = activeStreamId,
                            liveChatMessages = liveChat,
                            wallet = wallet,
                            onBack = { navController.popBackStack() },
                            onEnterStream = { liveViewModel.enterStream(it) },
                            onLeaveStream = { liveViewModel.leaveStream() },
                            onStartLiveStream = { title, cat, url ->
                                liveViewModel.startLiveStream(myProfile, title, cat, url) { res ->
                                    res.onFailure { showToast(it.localizedMessage ?: "Failed to go LIVE") }
                                }
                            },
                            onEndLiveStream = { streamId ->
                                liveViewModel.endLiveStream(streamId) { res ->
                                    res.onFailure { showToast(it.localizedMessage ?: "Failed to end LIVE") }
                                }
                            },
                            onSendChat = { streamId, text ->
                                liveViewModel.sendChat(streamId, myProfile, text) { res ->
                                    res.onFailure { showToast(it.localizedMessage ?: "Failed to send chat") }
                                }
                            },
                            onSendGift = { stream, gift ->
                                liveViewModel.sendGift(stream, myProfile, gift) { res ->
                                    res.onSuccess { showToast("Sent ${gift.emoji} ${gift.name}!") }
                                        .onFailure { showToast(it.localizedMessage ?: "Gift failed") }
                                }
                            }
                        )
                    }

                    composable<StudioRoute> {
                        val myVideos by studioViewModel.myVideos.collectAsStateWithLifecycle()
                        val analytics by studioViewModel.analyticsSummary.collectAsStateWithLifecycle()
                        val campaigns by studioViewModel.myCampaigns.collectAsStateWithLifecycle()
                        val wallet by studioViewModel.walletSummary.collectAsStateWithLifecycle()
                        StudioScreen(
                            myProfile = myProfile,
                            myAccount = myAccount,
                            myVideos = myVideos,
                            analytics = analytics,
                            campaigns = campaigns,
                            wallet = wallet,
                            onBack = { navController.popBackStack() },
                            onOpenVideo = { openVideoDetail(it) },
                            onLaunchFreePromote = { video, goal, region, days ->
                                studioViewModel.launchFreePromote(myProfile, video, goal, region, days) { res ->
                                    res.onSuccess { showToast("Free ₹0 Promote campaign launched!") }
                                        .onFailure { showToast(it.localizedMessage ?: "Promote failed") }
                                }
                            },
                            onToggleCampaignStatus = { camp ->
                                studioViewModel.toggleCampaignStatus(camp) { res ->
                                    res.onFailure { showToast(it.localizedMessage ?: "Update failed") }
                                }
                            },
                            onSaveBusinessSettings = { acctType, cat, web ->
                                studioViewModel.updateBusinessSettings(acctType, cat, web) { res ->
                                    res.onSuccess { showToast(strings.saveBusinessSettings) }
                                        .onFailure { showToast(it.localizedMessage ?: "Update failed") }
                                }
                            },
                            onSavePayoutSettings = { prov, handle ->
                                studioViewModel.updatePayoutSettings(prov, handle) { res ->
                                    res.onSuccess { showToast(strings.savePayoutSettings) }
                                        .onFailure { showToast(it.localizedMessage ?: "Update failed") }
                                }
                            }
                        )
                    }

                    composable<SoundDetailRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<SoundDetailRoute>()
                        val matching by discoverViewModel.matchingVideos.collectAsStateWithLifecycle()
                        val soundVideos = remember(matching, route.soundTitle) {
                            (matching as? UiState.Success)?.data
                                ?.filter { it.soundTitle.equals(route.soundTitle, ignoreCase = true) }
                                .orEmpty()
                        }
                        SoundDetailScreen(
                            soundTitle = route.soundTitle,
                            soundId = route.soundId,
                            videos = soundVideos,
                            onBack = { navController.popBackStack() },
                            onUseThisSound = { title, id ->
                                openCreationWithContext(CreationSourceContext.UseSound(title, id))
                            },
                            onOpenVideo = { openVideoDetail(it) }
                        )
                    }

                    composable<HashtagDetailRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<HashtagDetailRoute>()
                        val matching by discoverViewModel.matchingVideos.collectAsStateWithLifecycle()
                        val tagVideos = remember(matching, route.tag) {
                            val clean = route.tag.trim().lowercase().removePrefix("#")
                            (matching as? UiState.Success)?.data
                                ?.filter { v -> v.hashtags.any { it.equals(clean, ignoreCase = true) } }
                                .orEmpty()
                        }
                        HashtagDetailScreen(
                            hashtag = route.tag,
                            videos = tagVideos,
                            onBack = { navController.popBackStack() },
                            onOpenVideo = { openVideoDetail(it) }
                        )
                    }

                    composable<InboxRoute> {
                        val selectedConvId by inboxViewModel.selectedConversationId.collectAsStateWithLifecycle()
                        val messagesState by inboxViewModel.messagesState.collectAsStateWithLifecycle()
                        val isRefreshing by inboxViewModel.isRefreshing.collectAsStateWithLifecycle()
                        InboxScreen(
                            myProfile = myProfile,
                            conversationsState = conversationsState,
                            notificationsState = notificationsState,
                            selectedConversationId = selectedConvId,
                            messagesState = messagesState,
                            isRefreshing = isRefreshing,
                            onSelectConversation = { inboxViewModel.selectConversation(it) },
                            onRefreshConversations = { inboxViewModel.refreshConversations() },
                            onSendMessage = { convId, otherUid, text ->
                                inboxViewModel.sendMessage(convId, myProfile, otherUid, text) { res ->
                                    res.onFailure { showToast(it.localizedMessage ?: "Failed to send") }
                                }
                            },
                            onMarkNotificationRead = { inboxViewModel.markNotificationRead(it) },
                            onMarkAllNotificationsRead = { inboxViewModel.markAllNotificationsRead(it) },
                            onOpenCreator = { openCreator(it) }
                        )
                    }

                    composable<OwnProfileRoute> {
                        val ownProfileVm: ProfileViewModel = viewModel(
                            key = "profile_${myProfile.userId}",
                            factory = viewModelFactory {
                                initializer {
                                    ProfileViewModel(
                                        container.userRepository,
                                        container.videoRepository,
                                        container.engagementRepository,
                                        myProfile.userId,
                                        isOwnProfile = true
                                    )
                                }
                            }
                        )
                        val pState by ownProfileVm.profileState.collectAsStateWithLifecycle()
                        val vState by ownProfileVm.videosState.collectAsStateWithLifecycle()
                        val lVideos by ownProfileVm.likedVideosState.collectAsStateWithLifecycle()
                        val sVideos by ownProfileVm.savedVideosState.collectAsStateWithLifecycle()
                        val pCollections by ownProfileVm.collectionsState.collectAsStateWithLifecycle()
                        val selColId by ownProfileVm.selectedCollectionId.collectAsStateWithLifecycle()
                        val selColItems by ownProfileVm.selectedCollectionItems.collectAsStateWithLifecycle()

                        ProfileScreen(
                            profileState = pState,
                            videosState = vState,
                            likedVideos = lVideos,
                            savedVideos = sVideos,
                            collections = pCollections,
                            selectedCollectionId = selColId,
                            selectedCollectionItems = selColItems,
                            blockedUsers = blockedUsers,
                            isOwnProfile = true,
                            isFollowing = false,
                            currentLanguage = currentLanguage,
                            reducedMotion = reducedMotion,
                            onBack = null,
                            onToggleFollow = {},
                            onMessageUser = {},
                            onEditOwnProfile = { isEditingOwnProfile = true },
                            onOpenStudio = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                            onOpenAi = { navController.navigate(TikTokAiRoute) { launchSingleTop = true } },
                            onSelectCollection = { ownProfileVm.selectCollection(it) },
                            onCreateCollection = { name ->
                                ownProfileVm.createCollection(name) { res ->
                                    res.onFailure { showToast(it.localizedMessage ?: "Failed to create collection") }
                                }
                            },
                            onLanguageSelected = { sessionViewModel.setLanguage(it) },
                            onReducedMotionChanged = { sessionViewModel.setReducedMotion(it) },
                            onSignOut = onSignOut,
                            onOpenVideo = { openVideoDetail(it) },
                            onOpenSavedVideoId = { vidId ->
                                scope.launch {
                                    container.videoRepository.getVideoById(vidId).onSuccess { found ->
                                        if (found != null) openVideoDetail(found)
                                        else showToast(strings.searchNoResults)
                                    }
                                }
                            },
                            onEditVideo = { video, caption, tags, sound ->
                                ownProfileVm.updateVideoMetadata(video, caption, tags, sound) {
                                    it.onFailure { err -> showToast(err.localizedMessage ?: "Failed to update") }
                                }
                            },
                            onDeleteVideo = { video ->
                                ownProfileVm.deleteVideo(video) {
                                    it.onFailure { err -> showToast(err.localizedMessage ?: "Failed to delete") }
                                }
                            },
                            onUnblockUser = { uid -> sessionViewModel.unblockUser(uid) },
                            onBlockUser = {},
                            onReportUser = { _, _, _ -> }
                        )
                    }

                    composable<CreatorProfileRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<CreatorProfileRoute>()
                        val creatorProfileVm: ProfileViewModel = viewModel(
                            key = "profile_${route.userId}",
                            factory = viewModelFactory {
                                initializer {
                                    ProfileViewModel(
                                        container.userRepository,
                                        container.videoRepository,
                                        container.engagementRepository,
                                        route.userId,
                                        isOwnProfile = false
                                    )
                                }
                            }
                        )
                        val pState by creatorProfileVm.profileState.collectAsStateWithLifecycle()
                        val vState by creatorProfileVm.videosState.collectAsStateWithLifecycle()
                        ProfileScreen(
                            profileState = pState,
                            videosState = vState,
                            likedVideos = emptyList(),
                            savedVideos = emptyList(),
                            collections = emptyList(),
                            selectedCollectionId = null,
                            selectedCollectionItems = emptyList(),
                            blockedUsers = emptyList(),
                            isOwnProfile = false,
                            isFollowing = route.userId in followingIds,
                            currentLanguage = currentLanguage,
                            reducedMotion = reducedMotion,
                            onBack = { navController.popBackStack() },
                            onToggleFollow = { target ->
                                sessionViewModel.toggleFollow(myProfile, target.userId, target.userId in followingIds)
                            },
                            onMessageUser = { target ->
                                inboxViewModel.openConversationWith(
                                    myProfile = myProfile,
                                    otherProfile = target,
                                    onOpened = { navController.navigate(InboxRoute) { launchSingleTop = true } },
                                    onError = { showToast(it) }
                                )
                            },
                            onEditOwnProfile = {},
                            onOpenStudio = {},
                            onOpenAi = {},
                            onSelectCollection = {},
                            onCreateCollection = {},
                            onLanguageSelected = {},
                            onReducedMotionChanged = {},
                            onSignOut = {},
                            onOpenVideo = { openVideoDetail(it) },
                            onOpenSavedVideoId = {},
                            onEditVideo = { _, _, _, _ -> },
                            onDeleteVideo = {},
                            onUnblockUser = {},
                            onBlockUser = { target ->
                                sessionViewModel.blockUser(target.userId, target.username) {
                                    showToast(strings.blockSuccess)
                                    navController.popBackStack()
                                }
                            },
                            onReportUser = { target, reason, details ->
                                sessionViewModel.submitReport("user", target.userId, reason, details) {
                                    showToast(strings.reportSubmitted)
                                }
                            }
                        )
                    }

                    composable<VideoDetailRoute> { backStackEntry ->
                        val route = backStackEntry.toRoute<VideoDetailRoute>()
                        var loadedVideo by remember(route.videoId) {
                            mutableStateOf(selectedVideoForDetail?.takeIf { it.id == route.videoId })
                        }
                        LaunchedEffect(route.videoId) {
                            if (loadedVideo == null) {
                                container.videoRepository.getVideoById(route.videoId).onSuccess { loadedVideo = it }
                            }
                        }
                        val liveVideo = (discoveryState as? UiState.Success)?.data?.firstOrNull { it.id == route.videoId } ?: loadedVideo

                        VideoPlayerDetailScreen(
                            video = liveVideo,
                            myProfile = myProfile,
                            playableUrl = liveVideo?.let { resolvedUrls[it.id] ?: it.mediaUrl },
                            isMuted = isMuted,
                            isClearMode = isClearMode,
                            captionsEnabled = captionsEnabled,
                            isLiked = route.videoId in likedVideoIds,
                            isSaved = savedVideos.any { it.videoId == route.videoId },
                            isFollowing = liveVideo?.authorId in followingIds,
                            collections = collections,
                            onBack = { navController.popBackStack() },
                            onRequestUrl = { feedViewModel.ensurePlayableUrl(it) },
                            onToggleMute = { feedViewModel.toggleMute() },
                            onToggleClearMode = { feedViewModel.toggleClearMode() },
                            onToggleCaptions = { feedViewModel.toggleCaptions() },
                            onRecordView = { feedViewModel.recordResponsibleView(it) },
                            onRecordWatchTelemetry = { v, ms, pct, rep -> feedViewModel.recordWatchTelemetry(v, ms, pct, rep) },
                            onToggleLike = { v -> feedViewModel.toggleLike(v, myProfile) { showToast(it) } },
                            onToggleSave = { v -> feedViewModel.toggleSave(v) },
                            onSaveToCollection = { colId, v -> feedViewModel.saveToCollection(colId, v) {} },
                            onCreateCollectionAndSave = { name, v -> feedViewModel.createAndSaveToCollection(name, v) {} },
                            onOpenComments = { v -> feedViewModel.openComments(v) },
                            onToggleFollow = { authorId, foll -> sessionViewModel.toggleFollow(myProfile, authorId, foll) },
                            onOpenCreator = { openCreator(it) },
                            onOpenHashtag = { tag -> navController.navigate(HashtagDetailRoute(tag)) { launchSingleTop = true } },
                            onOpenSound = { title, id -> navController.navigate(SoundDetailRoute(title, id)) { launchSingleTop = true } },
                            onStartDuet = { v -> openCreationWithContext(CreationSourceContext.Duet(v)) },
                            onStartStitch = { v -> openCreationWithContext(CreationSourceContext.Stitch(v)) },
                            onPromoteFree = { navController.navigate(StudioRoute) { launchSingleTop = true } },
                            onShowMessage = { showToast(it) },
                            onReportVideo = { vidId, reason, details ->
                                sessionViewModel.submitReport("video", vidId, reason, details) { showToast(strings.reportSubmitted) }
                            },
                            onBlockUser = { uid, username ->
                                sessionViewModel.blockUser(uid, username) {
                                    showToast(strings.blockSuccess)
                                    navController.popBackStack()
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    activeCommentVideo?.let { commentTarget ->
        CommentsBottomSheet(
            video = commentTarget,
            commentsState = commentsState,
            currentUserId = myProfile.userId,
            onDismiss = { feedViewModel.openComments(null) },
            onSendComment = { text, parent ->
                feedViewModel.addComment(commentTarget, myProfile, text, parent) { res ->
                    res.onFailure { showToast(it.localizedMessage ?: "Failed to post comment") }
                }
            },
            onToggleCommentLike = { commentId -> feedViewModel.toggleCommentLike(commentTarget.id, commentId) },
            onTogglePinComment = { comment -> feedViewModel.togglePinComment(commentTarget.id, comment) },
            onReplyWithVideo = { comment ->
                feedViewModel.openComments(null)
                openCreationWithContext(CreationSourceContext.VideoReply(commentTarget, comment))
            },
            onDeleteComment = { commentId -> feedViewModel.deleteComment(commentTarget.id, commentId) },
            onCreatorClick = { authorId ->
                feedViewModel.openComments(null)
                openCreator(authorId)
            }
        )
    }
}
