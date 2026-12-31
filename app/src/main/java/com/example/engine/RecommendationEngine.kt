package com.example.engine

import com.example.model.CreatorAnalyticsSummary
import com.example.model.VideoRecord
import com.example.model.VttCue
import kotlin.math.exp

object RecommendationEngine {

    fun scoreForYou(
        video: VideoRecord,
        followingIds: Set<String>,
        preferredHashtags: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): Double {
        val views = video.viewsCount.coerceAtLeast(1L).toDouble()
        val engagementScore = (
            video.likesCount * 2.5 +
                video.commentsCount * 4.0 +
                video.savesCount * 5.0 +
                video.replaysCount * 3.0
            ) / views

        val completionRatio = if (video.completionSamples > 0L) {
            (video.completionSumPct.toDouble() / video.completionSamples.toDouble()) / 100.0
        } else {
            0.35
        }

        val createdMs = video.createdAt?.toDate()?.time ?: nowMillis
        val ageHours = ((nowMillis - createdMs).coerceAtLeast(0L)) / 3_600_000.0
        val recencyDecay = exp(-0.025 * ageHours)

        val creatorAffinity = if (video.authorId in followingIds) 0.35 else 0.0
        val hashtagOverlap = video.hashtags.count { it.lowercase() in preferredHashtags } * 0.25
        val promoteBoost = if (video.promotedFree) 1.25 else 0.0

        return (completionRatio * 2.0 + engagementScore * 1.4 + creatorAffinity + hashtagOverlap + promoteBoost) *
            (0.45 + 0.55 * recencyDecay)
    }

    fun rankForYou(
        videos: List<VideoRecord>,
        followingIds: Set<String>,
        preferredHashtags: Set<String>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<VideoRecord> = videos.sortedByDescending {
        scoreForYou(it, followingIds, preferredHashtags, nowMillis)
    }

    fun computeAnalytics(videos: List<VideoRecord>, activeCampaignCount: Int): CreatorAnalyticsSummary {
        if (videos.isEmpty()) return CreatorAnalyticsSummary(activePromotedPosts = activeCampaignCount)
        val totalViews = videos.sumOf { it.viewsCount }
        val totalLikes = videos.sumOf { it.likesCount }
        val totalComments = videos.sumOf { it.commentsCount }
        val totalSaves = videos.sumOf { it.savesCount }
        val totalReplays = videos.sumOf { it.replaysCount }
        val totalWatchMs = videos.sumOf { it.totalWatchTimeMs }
        val totalSamples = videos.sumOf { it.completionSamples }
        val totalCompletionPct = videos.sumOf { it.completionSumPct }
        val avgCompletion = if (totalSamples > 0L) (totalCompletionPct / totalSamples).toInt().coerceIn(0, 100) else 0
        val top = videos.maxByOrNull { it.viewsCount * 2 + it.likesCount * 3 + it.savesCount * 4 }
        return CreatorAnalyticsSummary(
            totalPosts = videos.size,
            totalViews = totalViews,
            totalLikes = totalLikes,
            totalComments = totalComments,
            totalSaves = totalSaves,
            totalReplays = totalReplays,
            totalWatchTimeMs = totalWatchMs,
            averageCompletionPct = avgCompletion,
            activePromotedPosts = activeCampaignCount,
            topPost = top
        )
    }
}

object VttParser {
    private val timeRegex = Regex("""(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3})\s*-->\s*(?:(\d{1,2}):)?(\d{2}):(\d{2})[.,](\d{3})""")

    fun parse(vttContent: String?): List<VttCue> {
        if (vttContent.isNullOrBlank()) return emptyList()
        val lines = vttContent.lines()
        val cues = mutableListOf<VttCue>()
        var i = 0
        while (i < lines.size) {
            val match = timeRegex.find(lines[i].trim())
            if (match != null) {
                val startMs = toMillis(
                    match.groupValues[1],
                    match.groupValues[2],
                    match.groupValues[3],
                    match.groupValues[4]
                )
                val endMs = toMillis(
                    match.groupValues[5],
                    match.groupValues[6],
                    match.groupValues[7],
                    match.groupValues[8]
                )
                val textBuilder = StringBuilder()
                i++
                while (i < lines.size && lines[i].isNotBlank()) {
                    if (textBuilder.isNotEmpty()) textBuilder.append(" ")
                    textBuilder.append(lines[i].trim())
                    i++
                }
                val captionText = textBuilder.toString().trim()
                if (captionText.isNotEmpty() && endMs > startMs) {
                    cues.add(VttCue(startMs, endMs, captionText))
                }
            }
            i++
        }
        return cues
    }

    fun activeCueText(cues: List<VttCue>, positionMs: Long): String? =
        cues.firstOrNull { positionMs in it.startMs..it.endMs }?.text

    private fun toMillis(h: String, m: String, s: String, ms: String): Long {
        val hours = h.toLongOrNull() ?: 0L
        val mins = m.toLongOrNull() ?: 0L
        val secs = s.toLongOrNull() ?: 0L
        val millis = ms.toLongOrNull() ?: 0L
        return ((hours * 3600L) + (mins * 60L) + secs) * 1000L + millis
    }
}
