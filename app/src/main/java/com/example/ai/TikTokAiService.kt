package com.example.ai

import android.util.Log
import com.example.model.AiChatMessage
import com.example.model.CreatorAnalyticsSummary
import com.example.model.HashtagSummary
import com.example.model.PromoteCampaignRecord
import com.example.model.PublicProfile
import com.example.model.SoundRecord
import com.example.model.VideoRecord
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "TikTokAiService"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

data class AiAppSnapshotContext(
    val myProfile: PublicProfile,
    val analytics: CreatorAnalyticsSummary,
    val publicFeed: List<VideoRecord>,
    val trendingHashtags: List<HashtagSummary>,
    val topSounds: List<SoundRecord>,
    val activePromoteCampaigns: List<PromoteCampaignRecord>,
    val languageName: String
)

data class GeneratedPostDraft(
    val caption: String,
    val hashtags: String,
    val captionsVtt: String
)

sealed interface AiStreamEvent {
    data object Loading : AiStreamEvent
    data class Delta(val accumulatedText: String) : AiStreamEvent
    data class Completed(val finalText: String) : AiStreamEvent
}

class TikTokAiService {

    private val systemPromptText = """
        You are TikTok AI, the integrated creative, analytics, discovery, and internet-knowledge assistant inside TikTok India.
        You have direct visibility into the user's real in-app context (their profile, Creator Analytics, published public posts, trending hashtags, sounds, LIVE ecosystem, and ₹0 Free Promote campaigns) provided in each prompt.
        - Be concise, creator-friendly, energetic, and accurate to the in-app numbers provided. Never invent fake posts or fake metrics that aren't in the supplied context.
        - When asked about topics beyond the app (general internet facts, India trends, music, recipes, coding, festivals, current affairs concepts), answer cleanly using your general knowledge and, if live real-time browsing is helpful, end with a line starting with `WEB_QUERY:` followed by a concise search query so the user can open a live Google Search tab with one tap.
        - Note that Promote campaigns inside TikTok India are 100% Free (₹0 INR) for all creators and businesses.
        - Respond in the user's active app language when requested (English, Hindi, Odia, Arabic, or Spanish).
    """.trimIndent()

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )

    private val primaryChatModel by lazy {
        createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val draftSchema = Schema.obj(
        properties = mapOf(
            "caption" to Schema.string(description = "Engaging short-form caption under 220 characters"),
            "hashtags" to Schema.string(description = "Space-separated hashtags starting with #"),
            "captionsVtt" to Schema.string(description = "Valid WEBVTT subtitle block starting with WEBVTT and timestamp cues")
        )
    )

    private fun draftConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = draftSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryDraftModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = draftConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackDraftModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = draftConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryChatModel,
        fallback: GenerativeModel = fallbackChatModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun streamAssistantReply(
        userPrompt: String,
        history: List<AiChatMessage>,
        snapshot: AiAppSnapshotContext
    ): Flow<AiStreamEvent> = channelFlow {
        send(AiStreamEvent.Loading)
        val contextSummary = buildContextBlock(snapshot)
        val enrichedPrompt = "$contextSummary\n\nUSER QUESTION: $userPrompt"

        val chatHistory: List<Content> = history.takeLast(8).map { msg ->
            content(if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val fullText = runWithFallback { model ->
            val chat = model.startChat(history = chatHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(enrichedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    send(AiStreamEvent.Delta(buffer.toString()))
                }
            }
            buffer.toString()
        }

        if (fullText.isBlank()) {
            throw IllegalStateException("TikTok AI returned an empty response.")
        }
        send(AiStreamEvent.Completed(fullText))
    }

    suspend fun generatePostDraftAndCaptions(
        topicOrScript: String,
        soundTitle: String,
        languageName: String
    ): Result<GeneratedPostDraft> = try {
        val prompt = """
            Generate a short-form TikTok India post package in $languageName for this topic/script:
            Topic: $topicOrScript
            Sound: $soundTitle
            Return raw JSON matching the schema with:
            - caption: punchy creator caption (max 200 chars)
            - hashtags: 4 to 6 relevant hashtags
            - captionsVtt: valid WEBVTT cues covering 00:00.000 to 00:12.000 synced cleanly in 3-second segments.
        """.trimIndent()

        val jsonText = runWithFallback(
            primary = primaryDraftModel,
            fallback = fallbackDraftModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonText.isBlank()) {
            Result.failure(IllegalStateException("Model returned empty JSON."))
        } else {
            val obj = JSONObject(jsonText)
            Result.success(
                GeneratedPostDraft(
                    caption = obj.optString("caption", topicOrScript).take(300),
                    hashtags = obj.optString("hashtags", "#tiktokindia #trending"),
                    captionsVtt = obj.optString("captionsVtt", "")
                )
            )
        }
    } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Draft generation timed out", e)
        Result.failure(IllegalStateException("AI generation timed out. Please try again."))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(TAG, "Draft generation failed", e)
        Result.failure(e)
    }

    private fun buildContextBlock(snapshot: AiAppSnapshotContext): String {
        val p = snapshot.myProfile
        val a = snapshot.analytics
        val topFeedLines = snapshot.publicFeed.take(8).joinToString("\n") { v ->
            "- @${v.authorUsername} (${v.postType.wireValue}): \"${v.caption.take(80)}\" | ${v.viewsCount} views, ${v.likesCount} likes, #${v.hashtags.joinToString(" #")}"
        }.ifBlank { "No public posts published yet." }
        val tagsLine = snapshot.trendingHashtags.take(10).joinToString(", ") { "#${it.tag}(${it.count})" }
            .ifBlank { "None yet" }
        val soundsLine = snapshot.topSounds.take(6).joinToString(", ") { "${it.title}(${it.useCount})" }
            .ifBlank { "None yet" }

        return """
            [LIVE TIKTOK INDIA APP CONTEXT]
            Preferred Language: ${snapshot.languageName}
            Signed-in Account: @${p.username} (${p.displayName}), Mode=${p.accountType}, Followers=${p.followersCount}, Following=${p.followingCount}, Posts=${p.videosCount}
            Creator Analytics: TotalViews=${a.totalViews}, TotalLikes=${a.totalLikes}, Comments=${a.totalComments}, Saves=${a.totalSaves}, AvgCompletion=${a.averageCompletionPct}%, ActiveFreePromoteCampaigns=${snapshot.activePromoteCampaigns.size}
            Trending Hashtags: $tagsLine
            Top Sounds: $soundsLine
            Recent Public Feed Posts:
            $topFeedLines
        """.trimIndent()
    }
}
