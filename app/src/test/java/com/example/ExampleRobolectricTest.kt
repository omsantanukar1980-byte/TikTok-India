package com.example

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.example.ai.AiAppSnapshotContext
import com.example.core.UiState
import com.example.i18n.AppLanguage
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.i18n.HindiStrings
import com.example.i18n.LocalAppStrings
import com.example.i18n.LocalReducedMotion
import com.example.i18n.OdiaStrings
import com.example.i18n.stringsForLanguage
import com.example.model.AccountType
import com.example.model.CreatorAnalyticsSummary
import com.example.model.HashtagSummary
import com.example.model.LiveStreamRecord
import com.example.model.PromoteGoal
import com.example.model.PromoteRegion
import com.example.model.PublicProfile
import com.example.model.SoundRecord
import com.example.model.VideoRecord
import com.example.model.WalletSummaryRecord
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.LiveScreen
import com.example.ui.screens.ProfileEditorScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.TikTokAiScreen
import com.example.ui.theme.PulseReelTheme
import com.example.viewmodel.AiPromptUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun appNameMatchesTikTokIndia() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("TikTok India", context.getString(R.string.app_name))
    }

    @Test
    fun authScreen_languageSelectorSwitchesToArabicRtlOdiaAndHindi() {
        var latestDirection: LayoutDirection? = null
        composeRule.setContent {
            var lang by remember { mutableStateOf(AppLanguage.EN) }
            val strings = stringsForLanguage(lang)
            val direction = if (lang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            latestDirection = direction
            PulseReelTheme {
                CompositionLocalProvider(
                    LocalAppStrings provides strings,
                    LocalLayoutDirection provides direction,
                    LocalReducedMotion provides false
                ) {
                    AuthScreen(
                        currentLanguage = lang,
                        onLanguageSelected = { lang = it },
                        onAuthSuccess = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").assertExists()
        composeRule.onNodeWithText(EnglishStrings.signInWithGoogle).assertExists()
        assertEquals(LayoutDirection.Ltr, latestDirection)

        // Arabic RTL
        composeRule.onNodeWithTag("language_selector_button").performClick()
        composeRule.onNodeWithTag("lang_option_ar").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(ArabicStrings.signInWithGoogle).assertExists()
        assertEquals(LayoutDirection.Rtl, latestDirection)

        // Odia
        composeRule.onNodeWithTag("language_selector_button").performClick()
        composeRule.onNodeWithTag("lang_option_or").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(OdiaStrings.signInWithGoogle).assertExists()
        assertEquals(LayoutDirection.Ltr, latestDirection)

        // Hindi
        composeRule.onNodeWithTag("language_selector_button").performClick()
        composeRule.onNodeWithTag("lang_option_hi").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(HindiStrings.signInWithGoogle).assertExists()
    }

    @Test
    fun discoverScreen_rendersPostsCreatorsSoundsAndHashtags() {
        var openedVideoId: String? = null
        var openedCreatorId: String? = null
        var openedSoundTitle: String? = null
        val sampleVideo = VideoRecord(
            id = "vid_real_1",
            authorId = "uid_creator_1",
            authorUsername = "rohan_beats",
            authorDisplayName = "Rohan Beats",
            caption = "Street percussion #mumbai",
            hashtags = listOf("mumbai", "beats"),
            soundTitle = "Live Dhol",
            privacy = "public",
            mediaUrl = "https://example.com/clip.mp4",
            viewsCount = 42L,
            likesCount = 12L
        )
        val sampleProfile = PublicProfile(
            id = "uid_creator_1",
            userId = "uid_creator_1",
            username = "rohan_beats",
            displayName = "Rohan Beats",
            bio = "Percussion artist",
            followersCount = 1200L
        )
        val sampleSound = SoundRecord(
            id = "snd_dhol",
            title = "Live Dhol",
            creatorId = "uid_creator_1",
            creatorUsername = "rohan_beats",
            useCount = 3L
        )

        composeRule.setContent {
            PulseReelTheme {
                CompositionLocalProvider(
                    LocalAppStrings provides EnglishStrings,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                    LocalReducedMotion provides false
                ) {
                    DiscoverScreen(
                        query = "",
                        creatorsState = UiState.Success(listOf(sampleProfile)),
                        videosState = UiState.Success(listOf(sampleVideo)),
                        sounds = listOf(sampleSound),
                        activeHashtags = listOf(HashtagSummary("mumbai", 1)),
                        onQueryChange = {},
                        onRetryCreators = {},
                        onOpenCreator = { openedCreatorId = it },
                        onOpenVideo = { openedVideoId = it.id },
                        onOpenSound = { title, _ -> openedSoundTitle = title },
                        onOpenHashtagDetail = {},
                        onOpenAi = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("video_card_vid_real_1").performClick()
        assertEquals("vid_real_1", openedVideoId)

        composeRule.onNodeWithTag("discover_tab_creators").performClick()
        composeRule.onNodeWithTag("creator_row_uid_creator_1").performClick()
        assertEquals("uid_creator_1", openedCreatorId)

        composeRule.onNodeWithTag("discover_tab_sounds").performClick()
        composeRule.onNodeWithTag("sound_row_snd_dhol").performClick()
        assertEquals("Live Dhol", openedSoundTitle)

        composeRule.onNodeWithTag("discover_tab_hashtags").performClick()
        composeRule.onNodeWithTag("hashtag_row_mumbai").assertExists()
    }

    @Test
    fun profileEditorScreen_validatesUsernameAndSubmitsBusinessAccount() {
        var submittedUsername: String? = null
        var submittedType: AccountType? = null
        composeRule.setContent {
            PulseReelTheme {
                CompositionLocalProvider(
                    LocalAppStrings provides EnglishStrings,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                    LocalReducedMotion provides false
                ) {
                    ProfileEditorScreen(
                        initialProfile = null,
                        suggestedDisplayName = "Meera",
                        suggestedAvatarUrl = null,
                        currentLanguage = AppLanguage.EN,
                        reducedMotion = false,
                        isLoading = false,
                        errorMessage = null,
                        isOnboarding = true,
                        onLanguageSelected = {},
                        onReducedMotionChanged = {},
                        onSave = { username, _, _, _, _, acctType, _, _ ->
                            submittedUsername = username
                            submittedType = acctType
                        }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("profile_username_input").performTextReplacement("ab")
        composeRule.onNodeWithTag("save_profile_button").assertIsNotEnabled()

        composeRule.onNodeWithTag("profile_username_input").performTextReplacement("meera_dance")
        composeRule.onNodeWithTag("profile_business_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("save_profile_button").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithTag("save_profile_button").performScrollTo().performClick()
        assertEquals("meera_dance", submittedUsername)
        assertEquals(AccountType.BUSINESS, submittedType)
    }

    @Test
    fun studioScreen_launchesFreeZeroInrPromoteCampaign() {
        var launchedVideoId: String? = null
        val myProfile = PublicProfile(id = "u1", userId = "u1", username = "ananya", displayName = "Ananya")
        val myVideo = VideoRecord(id = "v_pub_1", authorId = "u1", caption = "Puri Sunrise", privacy = "public")

        composeRule.setContent {
            PulseReelTheme {
                CompositionLocalProvider(
                    LocalAppStrings provides EnglishStrings,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                    LocalReducedMotion provides false
                ) {
                    StudioScreen(
                        myProfile = myProfile,
                        myAccount = null,
                        myVideos = listOf(myVideo),
                        analytics = CreatorAnalyticsSummary(totalPosts = 1, totalViews = 2500L, averageCompletionPct = 82),
                        campaigns = emptyList(),
                        wallet = WalletSummaryRecord(userId = "u1", coinsBalance = 500L),
                        onBack = {},
                        onOpenVideo = {},
                        onLaunchFreePromote = { video, goal, region, days ->
                            launchedVideoId = "${video.id}:${goal.wireValue}:${region.wireValue}:$days"
                        },
                        onToggleCampaignStatus = {},
                        onSaveBusinessSettings = { _, _, _ -> },
                        onSavePayoutSettings = { _, _ -> }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("2.5K").assertExists()
        composeRule.onNodeWithTag("studio_tab_promote").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("launch_free_promote_button").performScrollTo().performClick()
        assertEquals("v_pub_1:more_views:india:7", launchedVideoId)
    }

    @Test
    fun tikTokAiScreen_submitsPromptAndShowsErrorStateCleanly() {
        var sentPrompt: String? = null
        val snapshot = AiAppSnapshotContext(
            myProfile = PublicProfile(id = "u1", userId = "u1", username = "rohan"),
            analytics = CreatorAnalyticsSummary(),
            publicFeed = emptyList(),
            trendingHashtags = emptyList(),
            topSounds = emptyList(),
            activePromoteCampaigns = emptyList(),
            languageName = "English"
        )

        composeRule.setContent {
            PulseReelTheme {
                CompositionLocalProvider(
                    LocalAppStrings provides EnglishStrings,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                    LocalReducedMotion provides false
                ) {
                    TikTokAiScreen(
                        messages = emptyList(),
                        promptState = AiPromptUiState.Error("App Check verification failed."),
                        snapshotContext = snapshot,
                        onBack = null,
                        onSendPrompt = { p, _ -> sentPrompt = p },
                        onClearChat = {},
                        onDismissError = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("App Check verification failed.").assertExists()
        composeRule.onNodeWithTag("tiktok_ai_input").performTextReplacement("Suggest 3 hooks")
        composeRule.onNodeWithTag("tiktok_ai_send_button").performClick()
        assertEquals("Suggest 3 hooks", sentPrompt)
    }

    @Test
    fun liveScreen_displaysWalletAndStartsLiveRoomFromDialog() {
        var startedTitle: String? = null
        val myProfile = PublicProfile(id = "u1", userId = "u1", username = "meera", displayName = "Meera")
        val stream = LiveStreamRecord(id = "live_1", hostId = "u2", hostUsername = "rahul", hostDisplayName = "Rahul", title = "Acoustic Session", viewerCount = 12L)

        composeRule.setContent {
            PulseReelTheme {
                CompositionLocalProvider(
                    LocalAppStrings provides EnglishStrings,
                    LocalLayoutDirection provides LayoutDirection.Ltr,
                    LocalReducedMotion provides false
                ) {
                    LiveScreen(
                        myProfile = myProfile,
                        liveStreamsState = UiState.Success(listOf(stream)),
                        activeStreamId = null,
                        liveChatMessages = emptyList(),
                        wallet = WalletSummaryRecord(userId = "u1", coinsBalance = 500L),
                        onBack = {},
                        onEnterStream = {},
                        onLeaveStream = {},
                        onStartLiveStream = { title, _, _ -> startedTitle = title },
                        onEndLiveStream = {},
                        onSendChat = { _, _ -> },
                        onSendGift = { _, _ -> }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_card_live_1").assertExists()
        composeRule.onNodeWithText("500").assertExists()
        composeRule.onNodeWithTag("go_live_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("go_live_title_input").performTextReplacement("Evening Q&A")
        composeRule.onNodeWithTag("confirm_go_live_button").performClick()
        assertTrue(startedTitle == "Evening Q&A")
    }
}
