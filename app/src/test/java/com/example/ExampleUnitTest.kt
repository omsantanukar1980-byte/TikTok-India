package com.example

import com.example.data.VideoRepository
import com.example.engine.RecommendationEngine
import com.example.engine.VttParser
import com.example.i18n.AppLanguage
import com.example.i18n.AppStrings
import com.example.i18n.ArabicStrings
import com.example.i18n.EnglishStrings
import com.example.i18n.HindiStrings
import com.example.i18n.OdiaStrings
import com.example.i18n.SpanishStrings
import com.example.i18n.stringsForLanguage
import com.example.model.MediaPostType
import com.example.model.MediaSourceType
import com.example.model.PrivacyMode
import com.example.model.PublicProfile
import com.example.model.VideoPrivacy
import com.example.model.VideoRecord
import com.example.ui.components.formatCompactCount
import com.example.viewmodel.TikTokAiViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun parseHashtags_extractsExplicitAndCaptionTagsNormalizedAndCapped() {
        val tags = VideoRepository.parseHashtags(
            hashtagsInput = "#Dance, Travel, #coding, #DANCE, invalid!tag",
            caption = "Vibing in Mumbai #mumbai #dance #indie #bharat #tech #travel #food #music #art #vlog #extra"
        )
        assertEquals(10, tags.size)
        assertTrue(tags.contains("dance"))
        assertTrue(tags.contains("travel"))
        assertTrue(tags.contains("coding"))
        assertTrue(tags.contains("mumbai"))
        assertEquals(tags.distinct().size, tags.size)
    }

    @Test
    fun parseHashtags_supportsHindiOdiaAndArabicScripts() {
        val tags = VideoRepository.parseHashtags(
            hashtagsInput = "#भारत #دبي #ଓଡ଼ିଶା",
            caption = "Creator reel #संगीत"
        )
        assertTrue(tags.contains("भारत"))
        assertTrue(tags.contains("دبي"))
        assertTrue(tags.contains("ଓଡ଼ିଶା"))
        assertTrue(tags.contains("संगीत"))
    }

    @Test
    fun publicProfile_toCreateMap_omitsDocumentIdAndBlankAvatar() {
        val profile = PublicProfile(
            id = "uid_123",
            userId = "uid_123",
            username = "ananya_vlogs",
            displayName = "Ananya",
            bio = "Creator",
            avatarUrl = "   ",
            privacyMode = PrivacyMode.PUBLIC.wireValue
        )
        val map = profile.toCreateMap()
        assertFalse(map.containsKey("id"))
        assertFalse(map.containsKey("avatarUrl"))
        assertEquals("uid_123", map["userId"])
        assertEquals("ananya_vlogs", map["username"])
        assertEquals(0L, map["followersCount"])
        assertEquals(0L, map["followingCount"])
        assertEquals(0L, map["videosCount"])
    }

    @Test
    fun videoRecord_toCreateMap_enforcesNoPublicUrlOnPrivateAndFollowersPosts() {
        val privatePost = VideoRecord(
            id = "vid_priv",
            authorId = "uid_1",
            authorUsername = "creator_1",
            authorDisplayName = "Creator One",
            caption = "Draft",
            hashtags = listOf("bts"),
            soundTitle = "Original Audio",
            privacy = VideoPrivacy.PRIVATE.wireValue,
            mediaType = MediaPostType.PHOTO_CAROUSEL.wireValue,
            mediaSourceType = MediaSourceType.FIREBASE_STORAGE.wireValue,
            storagePath = "photos/uid_1/vid_priv",
            mediaUrl = "https://should-never-leak.example.com/private.mp4",
            hlsUrl = "https://should-never-leak.example.com/private.m3u8",
            photoUrls = listOf("https://should-never-leak.example.com/1.jpg"),
            durationMs = 10_000L
        )
        val privateMap = privatePost.toCreateMap()
        assertFalse(privateMap.containsKey("id"))
        assertFalse(privateMap.containsKey("mediaUrl"))
        assertFalse(privateMap.containsKey("hlsUrl"))
        assertFalse(privateMap.containsKey("photoUrls"))

        val followersPost = privatePost.copy(privacy = VideoPrivacy.FOLLOWERS.wireValue)
        assertFalse(followersPost.toCreateMap().containsKey("mediaUrl"))
        assertFalse(followersPost.toCreateMap().containsKey("photoUrls"))

        val publicPost = privatePost.copy(privacy = VideoPrivacy.PUBLIC.wireValue)
        val publicMap = publicPost.toCreateMap()
        assertEquals("https://should-never-leak.example.com/private.mp4", publicMap["mediaUrl"])
        assertEquals("https://should-never-leak.example.com/private.m3u8", publicMap["hlsUrl"])
        assertTrue((publicMap["photoUrls"] as List<*>).size == 1)
    }

    @Test
    fun allFiveLanguages_haveCompleteNonBlankTranslationsAndCorrectRtlFlags() {
        assertFalse(AppLanguage.EN.isRtl)
        assertFalse(AppLanguage.HI.isRtl)
        assertFalse(AppLanguage.OR.isRtl)
        assertTrue(AppLanguage.AR.isRtl)
        assertFalse(AppLanguage.ES.isRtl)

        val packs = listOf(
            "EN" to EnglishStrings,
            "HI" to HindiStrings,
            "OR" to OdiaStrings,
            "AR" to ArabicStrings,
            "ES" to SpanishStrings
        )

        AppStrings::class.java.declaredFields
            .filter { it.type == String::class.java }
            .forEach { field ->
                field.isAccessible = true
                packs.forEach { (code, strings) ->
                    val value = field.get(strings) as String
                    assertTrue("Translation '$code.${field.name}' must not be blank", value.isNotBlank())
                }
            }

        assertEquals(HindiStrings, stringsForLanguage(AppLanguage.HI))
        assertEquals(OdiaStrings, stringsForLanguage(AppLanguage.OR))
        assertEquals(ArabicStrings, stringsForLanguage(AppLanguage.AR))
        assertEquals(SpanishStrings, stringsForLanguage(AppLanguage.ES))
        assertEquals(EnglishStrings, stringsForLanguage(AppLanguage.fromCode("unknown")))
    }

    @Test
    fun recommendationEngine_ranksPromotedAndHighRetentionPostsAndComputesAnalytics() {
        val lowEngagement = VideoRecord(
            id = "v_low",
            authorId = "u1",
            viewsCount = 100L,
            likesCount = 2L,
            completionSamples = 10L,
            completionSumPct = 200L
        )
        val highRetentionPromoted = VideoRecord(
            id = "v_top",
            authorId = "u2",
            hashtags = listOf("odisha"),
            promotedFree = true,
            viewsCount = 100L,
            likesCount = 40L,
            savesCount = 12L,
            replaysCount = 15L,
            totalWatchTimeMs = 120_000L,
            completionSamples = 10L,
            completionSumPct = 900L
        )

        val ranked = RecommendationEngine.rankForYou(
            videos = listOf(lowEngagement, highRetentionPromoted),
            followingIds = setOf("u2"),
            preferredHashtags = setOf("odisha")
        )
        assertEquals("v_top", ranked.first().id)

        val analytics = RecommendationEngine.computeAnalytics(listOf(lowEngagement, highRetentionPromoted), activeCampaignCount = 1)
        assertEquals(2, analytics.totalPosts)
        assertEquals(200L, analytics.totalViews)
        assertEquals(55, analytics.averageCompletionPct)
        assertEquals(1, analytics.activePromotedPosts)
        assertEquals("v_top", analytics.topPost?.id)
    }

    @Test
    fun vttParser_parsesCuesAndResolvesActiveCue() {
        val sampleVtt = """
            WEBVTT

            00:00.500 --> 00:03.000
            Welcome to TikTok India

            00:03.500 --> 00:06.000
            Swipe for Photo Mode
        """.trimIndent()

        val cues = VttParser.parse(sampleVtt)
        assertEquals(2, cues.size)
        assertEquals("Welcome to TikTok India", VttParser.activeCueText(cues, 1500L))
        assertNull(VttParser.activeCueText(cues, 3200L))
        assertEquals("Swipe for Photo Mode", VttParser.activeCueText(cues, 4500L))
    }

    @Test
    fun tikTokAiViewModel_extractsWebQueryHintCleanly() {
        val (clean, query) = TikTokAiViewModel.extractWebHint(
            "Here is your Reel hook plan for Puri Beach.\nWEB_QUERY: Puri Beach Odisha sunset reels"
        )
        assertEquals("Here is your Reel hook plan for Puri Beach.", clean)
        assertEquals("Puri Beach Odisha sunset reels", query)
    }

    @Test
    fun formatCompactCount_formatsThousandsAndMillions() {
        assertEquals("0", formatCompactCount(0L))
        assertEquals("999", formatCompactCount(999L))
        assertEquals("1.5K", formatCompactCount(1_500L))
        assertEquals("2.5M", formatCompactCount(2_500_000L))
    }
}
