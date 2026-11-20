package com.example.data

import com.example.data.model.ShortItem
import com.example.data.model.VideoCategory
import com.example.data.model.VideoItem
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class DistributionTier(val badgeLabel: String) {
    INITIAL_TESTING_POOL("TESTING FEED"),
    STANDARD_FEED("ORGANIC"),
    ALGORITHMIC_BOOST("BOOSTED"),
    TRENDING_VIRAL("TRENDING")
}

data class VideoTelemetrySnapshot(
    val mediaId: String,
    val impressions: Long,
    val thumbnailClicks: Long,
    val views: Long,
    val totalWatchSeconds: Long,
    val durationSeconds: Long,
    val likes: Int,
    val dislikes: Int,
    val comments: Int,
    val shares: Int,
    val ageHours: Double,
    val isUserUploaded: Boolean
)

data class VideoRankingEvaluation(
    val mediaId: String,
    val retentionRate: Double,
    val retentionPercent: Int,
    val ctrRate: Double,
    val ctrPercent: Double,
    val engagementScore: Double,
    val freshnessScore: Double,
    val qualityScore: Double,
    val boostMultiplier: Double,
    val trendingScore: Double,
    val distributionTier: DistributionTier,
    val testingPoolProgress: Float,
    val isInInitialTestingPool: Boolean
)

/**
 * Core ranking and recommendation engine for Vizmo.
 *
 * Evaluates each video and Short using:
 * 1. Audience Retention % (avgWatchSeconds / durationSeconds) — 40% weight
 * 2. Thumbnail & Title CTR (clicks / impressions) — 25% weight
 * 3. Real-time Interactions (likes, comments, shares minus dislike penalty) — 25% weight
 * 4. Freshness / Upload Velocity — 10% weight
 *
 * Lifecycle:
 * - Newly uploaded or low-impression videos (< 250 test impressions & <= 72h old) are
 *   automatically placed into the Initial Testing Pool so every creator gets fair sample
 *   audience exposure in Home & Category feeds.
 * - Videos achieving high retention, CTR, and interaction scores automatically earn
 *   ALGORITHMIC_BOOST or TRENDING_VIRAL tier promotion across Home, Categories,
 *   Trending, and Search results.
 */
object VideoRankingEngine {

    const val INITIAL_TEST_IMPRESSION_BUDGET = 250L
    const val INITIAL_TEST_MAX_VIEWS = 500L
    const val INITIAL_TEST_MAX_AGE_HOURS = 72.0
    const val MIN_SAMPLE_VIEWS_FOR_PROMOTION = 10L
    const val MIN_SAMPLE_IMPRESSIONS_FOR_PROMOTION = 60L

    private const val WEIGHT_RETENTION = 0.40
    private const val WEIGHT_CTR = 0.25
    private const val WEIGHT_ENGAGEMENT = 0.25
    private const val WEIGHT_FRESHNESS = 0.10

    const val BOOST_MIN_QUALITY_SCORE = 56.0
    const val BOOST_MIN_RETENTION = 0.45
    const val TRENDING_MIN_QUALITY_SCORE = 72.0
    const val TRENDING_MIN_RETENTION = 0.58

    fun parseDurationSeconds(durationLabel: String, isShort: Boolean = false): Long {
        if (isShort) {
            val parts = durationLabel.trim().split(":")
            if (parts.size == 2) {
                val m = parts[0].toLongOrNull() ?: 0L
                val s = parts[1].toLongOrNull() ?: 45L
                return (m * 60L + s).coerceIn(15L, 180L)
            }
            return 45L
        }
        val clean = durationLabel.trim().uppercase()
        return when (clean) {
            "LIVE" -> 1800L
            "ORIGINAL" -> 180L
            "STREAM" -> 300L
            else -> {
                val parts = clean.split(":")
                when (parts.size) {
                    3 -> {
                        val h = parts[0].toLongOrNull() ?: 0L
                        val m = parts[1].toLongOrNull() ?: 0L
                        val s = parts[2].toLongOrNull() ?: 0L
                        (h * 3600L + m * 60L + s).coerceAtLeast(30L)
                    }
                    2 -> {
                        val m = parts[0].toLongOrNull() ?: 0L
                        val s = parts[1].toLongOrNull() ?: 0L
                        (m * 60L + s).coerceAtLeast(30L)
                    }
                    else -> 180L
                }
            }
        }
    }

    fun evaluateTelemetry(snapshot: VideoTelemetrySnapshot): VideoRankingEvaluation {
        val safeViews = max(snapshot.views, 1L)
        val safeDuration = max(snapshot.durationSeconds, 15L)
        val avgWatchSeconds = (snapshot.totalWatchSeconds.toDouble() / safeViews.toDouble())
            .coerceIn(0.0, safeDuration.toDouble())

        // 1. Audience Retention (0.0 .. 1.0 -> scaled 0 .. 100)
        val retentionRate = (avgWatchSeconds / safeDuration.toDouble()).coerceIn(0.0, 1.0)
        val retentionPercent = (retentionRate * 100.0).roundToInt().coerceIn(0, 100)
        val retentionScore = retentionRate * 100.0

        // 2. Click-Through Rate on thumbnails & titles (0.0 .. 0.35; >= 15% CTR = 100 pts)
        val safeImpressions = max(snapshot.impressions, safeViews)
        val ctrRate = (snapshot.thumbnailClicks.toDouble() / safeImpressions.toDouble())
            .coerceIn(0.0, 0.35)
        val ctrPercent = ((ctrRate * 1000.0).roundToInt() / 10.0).coerceIn(0.0, 35.0)
        val ctrScore = (ctrRate / 0.15).coerceIn(0.0, 1.0) * 100.0

        // 3. Real-time User Interactions (likes, comments, shares minus dislikes)
        val weightedInteractions = (snapshot.likes * 1.0) +
            (snapshot.comments * 2.5) +
            (snapshot.shares * 4.0) -
            (snapshot.dislikes * 1.5)
        val denominator = max(safeViews.toDouble(), 10.0)
        val interactionRatio = (weightedInteractions / denominator).coerceAtLeast(0.0)
        val engagementScore = (interactionRatio / 0.18).coerceIn(0.0, 1.0) * 100.0

        // 4. Freshness / Recency Score
        val ageHours = snapshot.ageHours.coerceAtLeast(0.0)
        val freshnessScore = when {
            ageHours <= 6.0 -> 100.0
            ageHours <= 24.0 -> 85.0
            ageHours <= 48.0 -> 70.0
            ageHours <= 72.0 -> 58.0
            ageHours <= 168.0 -> 40.0
            else -> 22.0
        }

        val rawQualityScore = (
            retentionScore * WEIGHT_RETENTION +
                ctrScore * WEIGHT_CTR +
                engagementScore * WEIGHT_ENGAGEMENT +
                freshnessScore * WEIGHT_FRESHNESS
            ).coerceIn(0.0, 100.0)

        val negativeRatioExceeded = snapshot.dislikes > snapshot.likes && snapshot.dislikes >= 5
        val isEarlyTestingEligible = (snapshot.isUserUploaded || snapshot.views < INITIAL_TEST_MAX_VIEWS) &&
            ageHours <= INITIAL_TEST_MAX_AGE_HOURS &&
            safeImpressions < INITIAL_TEST_IMPRESSION_BUDGET
        val hasEnoughSampleForPromotion = snapshot.views >= MIN_SAMPLE_VIEWS_FOR_PROMOTION ||
            safeImpressions >= MIN_SAMPLE_IMPRESSIONS_FOR_PROMOTION

        val tier = when {
            negativeRatioExceeded -> DistributionTier.STANDARD_FEED
            hasEnoughSampleForPromotion &&
                rawQualityScore >= TRENDING_MIN_QUALITY_SCORE &&
                retentionRate >= TRENDING_MIN_RETENTION &&
                (ctrRate >= 0.08 || weightedInteractions >= 6.0) -> DistributionTier.TRENDING_VIRAL
            hasEnoughSampleForPromotion &&
                rawQualityScore >= BOOST_MIN_QUALITY_SCORE &&
                retentionRate >= BOOST_MIN_RETENTION -> DistributionTier.ALGORITHMIC_BOOST
            isEarlyTestingEligible -> DistributionTier.INITIAL_TESTING_POOL
            else -> DistributionTier.STANDARD_FEED
        }

        val boostMultiplier = when (tier) {
            DistributionTier.TRENDING_VIRAL -> 1.45
            DistributionTier.ALGORITHMIC_BOOST -> 1.25
            DistributionTier.INITIAL_TESTING_POOL -> 1.12
            DistributionTier.STANDARD_FEED -> if (negativeRatioExceeded) 0.65 else 1.0
        }

        val trendingScore = (rawQualityScore * boostMultiplier) +
            if (tier == DistributionTier.TRENDING_VIRAL) 15.0 else 0.0

        val testingProgress = (safeImpressions.toFloat() / INITIAL_TEST_IMPRESSION_BUDGET.toFloat())
            .coerceIn(0f, 1f)

        return VideoRankingEvaluation(
            mediaId = snapshot.mediaId,
            retentionRate = retentionRate,
            retentionPercent = retentionPercent,
            ctrRate = ctrRate,
            ctrPercent = ctrPercent,
            engagementScore = engagementScore,
            freshnessScore = freshnessScore,
            qualityScore = (rawQualityScore * 10.0).roundToInt() / 10.0,
            boostMultiplier = boostMultiplier,
            trendingScore = (trendingScore * 10.0).roundToInt() / 10.0,
            distributionTier = tier,
            testingPoolProgress = testingProgress,
            isInInitialTestingPool = tier == DistributionTier.INITIAL_TESTING_POOL || isEarlyTestingEligible
        )
    }

    fun buildVideoTelemetry(
        video: VideoItem,
        extraImpressions: Long = 0L,
        extraClicks: Long = 0L,
        extraWatchSeconds: Long = 0L,
        extraShares: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): VideoTelemetrySnapshot {
        val durationSec = parseDurationSeconds(video.durationLabel, isShort = false)
        val createdAt = if (video.createdAtMillis > 0L) video.createdAtMillis else nowMillis - 3_600_000L * 24L
        val ageHours = max(0.25, (nowMillis - createdAt).toDouble() / 3_600_000.0)

        // Baseline seed impressions & clicks represent prior distribution before this session
        val baselineImpressions = if (video.impressionsCount > 0L) {
            video.impressionsCount
        } else if (video.isUserUploaded && video.viewCount < 50L) {
            max(video.viewCount * 10L, 12L)
        } else {
            max(video.viewCount * 9L, 20L)
        }

        val baselineClicks = if (video.thumbnailClicksCount > 0L) {
            video.thumbnailClicksCount
        } else {
            video.viewCount
        }

        val commentsTotal = maxOf(video.remoteCommentsCount, video.comments.size)
        val totalShares = video.sharesCount + extraShares
        val totalWatch = video.watchSeconds + extraWatchSeconds
        val effectiveViews = max(video.viewCount, if (extraClicks > 0L) 1L + extraClicks else 1L)

        return VideoTelemetrySnapshot(
            mediaId = video.id,
            impressions = baselineImpressions + extraImpressions,
            thumbnailClicks = baselineClicks + extraClicks,
            views = effectiveViews,
            totalWatchSeconds = totalWatch,
            durationSeconds = durationSec,
            likes = video.baseLikesCount,
            dislikes = video.dislikesCount,
            comments = commentsTotal,
            shares = totalShares,
            ageHours = ageHours,
            isUserUploaded = video.isUserUploaded
        )
    }

    fun buildShortTelemetry(
        shortItem: ShortItem,
        extraImpressions: Long = 0L,
        extraClicks: Long = 0L,
        extraWatchSeconds: Long = 0L,
        extraShares: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): VideoTelemetrySnapshot {
        val durationSec = 45L
        val createdAt = if (shortItem.createdAtMillis > 0L) shortItem.createdAtMillis else nowMillis - 3_600_000L * 24L
        val ageHours = max(0.25, (nowMillis - createdAt).toDouble() / 3_600_000.0)

        val baselineImpressions = if (shortItem.impressionsCount > 0L) {
            shortItem.impressionsCount
        } else if (shortItem.isUserUploaded && shortItem.viewCount < 50L) {
            max(shortItem.viewCount * 10L, 15L)
        } else {
            max(shortItem.viewCount * 8L, 25L)
        }
        val baselineClicks = if (shortItem.thumbnailClicksCount > 0L) {
            shortItem.thumbnailClicksCount
        } else {
            shortItem.viewCount
        }

        // Shorts default to ~30s average watch unless explicitly incremented
        val baselineWatchSeconds = max(shortItem.viewCount * 30L, 15L) + extraWatchSeconds

        return VideoTelemetrySnapshot(
            mediaId = shortItem.id,
            impressions = baselineImpressions + extraImpressions,
            thumbnailClicks = baselineClicks + extraClicks,
            views = max(shortItem.viewCount, 1L),
            totalWatchSeconds = baselineWatchSeconds,
            durationSeconds = durationSec,
            likes = shortItem.baseLikesCount,
            dislikes = 0,
            comments = shortItem.commentsCount,
            shares = shortItem.sharesCount + extraShares,
            ageHours = ageHours,
            isUserUploaded = shortItem.isUserUploaded
        )
    }

    fun enrichVideos(
        videos: List<VideoItem>,
        extraImpressions: Map<String, Long> = emptyMap(),
        extraClicks: Map<String, Long> = emptyMap(),
        extraWatchSeconds: Map<String, Long> = emptyMap(),
        extraShares: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<VideoItem> {
        return videos.map { video ->
            val snapshot = buildVideoTelemetry(
                video = video,
                extraImpressions = extraImpressions[video.id] ?: 0L,
                extraClicks = extraClicks[video.id] ?: 0L,
                extraWatchSeconds = extraWatchSeconds[video.id] ?: 0L,
                extraShares = extraShares[video.id] ?: 0,
                nowMillis = nowMillis
            )
            val eval = evaluateTelemetry(snapshot)
            video.copy(
                impressionsCount = snapshot.impressions,
                thumbnailClicksCount = snapshot.thumbnailClicks,
                sharesCount = snapshot.shares,
                rankingScore = eval.trendingScore,
                retentionPercent = eval.retentionPercent,
                ctrPercent = eval.ctrPercent,
                distributionTier = eval.distributionTier,
                testingAudienceProgress = eval.testingPoolProgress
            )
        }
    }

    fun enrichShorts(
        shorts: List<ShortItem>,
        extraImpressions: Map<String, Long> = emptyMap(),
        extraClicks: Map<String, Long> = emptyMap(),
        extraWatchSeconds: Map<String, Long> = emptyMap(),
        extraShares: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<ShortItem> {
        return shorts.map { short ->
            val snapshot = buildShortTelemetry(
                shortItem = short,
                extraImpressions = extraImpressions[short.id] ?: 0L,
                extraClicks = extraClicks[short.id] ?: 0L,
                extraWatchSeconds = extraWatchSeconds[short.id] ?: 0L,
                extraShares = extraShares[short.id] ?: 0,
                nowMillis = nowMillis
            )
            val eval = evaluateTelemetry(snapshot)
            short.copy(
                impressionsCount = snapshot.impressions,
                thumbnailClicksCount = snapshot.thumbnailClicks,
                sharesCount = snapshot.shares,
                rankingScore = eval.trendingScore,
                retentionPercent = eval.retentionPercent,
                ctrPercent = eval.ctrPercent,
                distributionTier = eval.distributionTier,
                testingAudienceProgress = eval.testingPoolProgress
            )
        }
    }

    /**
     * Ranks Home and Category feeds while guaranteeing Initial Testing Pool slots
     * for newly uploaded or low-impression creator videos so every creator receives
     * real audience testing before algorithmic promotion.
     */
    fun rankHomeOrCategoryFeed(
        matchedVideos: List<VideoItem>,
        selectedCategory: VideoCategory
    ): List<VideoItem> {
        if (matchedVideos.size <= 1) return matchedVideos

        if (selectedCategory == VideoCategory.TRENDING) {
            return matchedVideos
                .filter {
                    it.distributionTier == DistributionTier.TRENDING_VIRAL ||
                        it.distributionTier == DistributionTier.ALGORITHMIC_BOOST ||
                        it.rankingScore >= 55.0
                }
                .ifEmpty { matchedVideos }
                .sortedWith(
                    compareByDescending<VideoItem> { tierPriorityForTrending(it.distributionTier) }
                        .thenByDescending { it.rankingScore }
                        .thenByDescending { it.createdAtMillis }
                )
        }

        // Separate Initial Testing Pool uploads from organically ranked videos
        val testingPoolCandidates = matchedVideos
            .filter { it.distributionTier == DistributionTier.INITIAL_TESTING_POOL }
            .sortedWith(
                compareByDescending<VideoItem> { it.isUserUploaded }
                    .thenByDescending { it.createdAtMillis }
            )
            .take(2)

        val testingIds = testingPoolCandidates.map { it.id }.toSet()

        val organicRanked = matchedVideos
            .filterNot { testingIds.contains(it.id) }
            .sortedWith(
                compareByDescending<VideoItem> { it.rankingScore }
                    .thenByDescending { it.retentionPercent }
                    .thenByDescending { it.createdAtMillis }
            )

        if (testingPoolCandidates.isEmpty()) return organicRanked

        // Inject initial testing videos into prime sample-audience exposure slots (slot 1 and slot 3)
        // while keeping the #1 highest-ranked/trending video at the top slot (index 0).
        val blended = organicRanked.toMutableList()
        testingPoolCandidates.forEachIndexed { idx, testVideo ->
            val targetSlot = min(if (idx == 0) 1 else 3, blended.size)
            blended.add(targetSlot, testVideo)
        }
        return blended
    }

    /**
     * Ranks search results by combining creator tag/title/location relevance
     * with real-time algorithmic quality & Trending/Boost promotion.
     */
    fun rankSearchResults(
        matchedVideos: List<VideoItem>,
        tokens: List<String>
    ): List<VideoItem> {
        if (tokens.isEmpty()) return rankHomeOrCategoryFeed(matchedVideos, VideoCategory.ALL)
        return matchedVideos.sortedByDescending { video ->
            val lowerKeywords = video.keywords.map { it.lowercase() }
            val lowerTitle = video.title.lowercase()
            val lowerLocation = video.location?.lowercase().orEmpty()
            val keywordScore = tokens.sumOf { token ->
                var score = 0.0
                if (lowerKeywords.any { it == token }) score += 16.0
                else if (lowerKeywords.any { it.contains(token) }) score += 8.0
                if (lowerTitle.contains(token)) score += 12.0
                if (lowerLocation.contains(token)) score += 6.0
                score
            }
            val tierBonus = when (video.distributionTier) {
                DistributionTier.TRENDING_VIRAL -> 14.0
                DistributionTier.ALGORITHMIC_BOOST -> 8.0
                DistributionTier.INITIAL_TESTING_POOL -> 4.0
                DistributionTier.STANDARD_FEED -> 0.0
            }
            keywordScore + (video.rankingScore * 0.35) + tierBonus
        }
    }

    /**
     * Ranks Shorts feed so high-retention/engaged Shorts rise naturally while newly
     * uploaded creator Shorts receive immediate initial testing exposure.
     */
    fun rankShortsFeed(shorts: List<ShortItem>): List<ShortItem> {
        if (shorts.size <= 1) return shorts
        val testingCandidates = shorts
            .filter { it.distributionTier == DistributionTier.INITIAL_TESTING_POOL }
            .sortedByDescending { it.createdAtMillis }
            .take(1)
        val testingIds = testingCandidates.map { it.id }.toSet()

        val organic = shorts
            .filterNot { testingIds.contains(it.id) }
            .sortedByDescending { it.rankingScore }

        if (testingCandidates.isEmpty()) return organic
        val blended = organic.toMutableList()
        val slot = min(1, blended.size)
        blended.add(slot, testingCandidates.first())
        return blended
    }

    private fun tierPriorityForTrending(tier: DistributionTier): Int = when (tier) {
        DistributionTier.TRENDING_VIRAL -> 4
        DistributionTier.ALGORITHMIC_BOOST -> 3
        DistributionTier.INITIAL_TESTING_POOL -> 2
        DistributionTier.STANDARD_FEED -> 1
    }
}
