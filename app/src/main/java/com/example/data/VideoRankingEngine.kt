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

    const val MAX_TRACKED_INTEREST_CATEGORIES = 20
    const val MAX_INTEREST_SCORE_PER_CATEGORY = 10_000
    private const val MAX_VIDEO_INTEREST_BOOST = 28.0
    private const val MAX_SHORT_INTEREST_BOOST = 24.0
    private const val INTEREST_CONFIDENCE_SATURATION = 18.0

    enum class InterestSignalWeight(val delta: Int) {
        CATEGORY_BROWSE(2),
        SHORT_VIEW(4),
        VIDEO_PLAY(5),
        WATCH_LATER(6),
        COMMENT(7),
        LIKE(8),
        SHARE(9),
        DISLIKE(-6)
    }

    fun watchProgressInterestDelta(watchedDeltaSeconds: Long): Int {
        if (watchedDeltaSeconds <= 0L) return 0
        return (watchedDeltaSeconds / 10L).coerceIn(1L, 12L).toInt()
    }

    fun resolveVideoInterestCategories(video: VideoItem): Set<String> {
        val categories = linkedSetOf<String>()
        if (video.category != VideoCategory.ALL && video.category != VideoCategory.TRENDING) {
            categories.add(video.category.name)
        }
        if (video.isLive) {
            categories.add(VideoCategory.LIVE.name)
        }
        mapUploadLabelToCategories(video.uploadCategoryLabel).forEach { categories.add(it) }
        if (categories.isEmpty()) {
            inferTopicCategoriesFromText(
                text = "${video.title} ${video.keywords.joinToString(" ")}",
                fallbackCategory = null
            ).forEach { categories.add(it) }
        }
        return categories
    }

    fun resolveShortInterestCategories(shortItem: ShortItem): Set<String> {
        val categories = linkedSetOf(VideoCategory.SHORTS.name)
        mapUploadLabelToCategories(shortItem.uploadCategoryLabel).forEach { categories.add(it) }
        inferTopicCategoriesFromText(
            text = "${shortItem.title} ${shortItem.caption} ${shortItem.musicTrackName} ${shortItem.keywords.joinToString(" ")}",
            fallbackCategory = null
        ).forEach { categories.add(it) }
        return categories
    }

    fun applyCategoryInterestSignal(
        current: Map<String, Int>,
        categories: Collection<String>,
        delta: Int
    ): Map<String, Int> {
        if (categories.isEmpty() || delta == 0) return current
        val updated = current.toMutableMap()
        categories.forEach { rawKey ->
            val key = rawKey.trim().uppercase().take(32)
            if (key.isBlank() || key == VideoCategory.ALL.name || key == VideoCategory.TRENDING.name) {
                return@forEach
            }
            val nextScore = ((updated[key] ?: 0) + delta).coerceIn(0, MAX_INTEREST_SCORE_PER_CATEGORY)
            if (nextScore <= 0) {
                updated.remove(key)
            } else {
                updated[key] = nextScore
            }
        }
        return updated.entries
            .sortedByDescending { it.value }
            .take(MAX_TRACKED_INTEREST_CATEGORIES)
            .associate { it.key to it.value }
    }

    fun computeCategoryAffinityScore(
        categories: Set<String>,
        userCategoryInterests: Map<String, Int>
    ): Double {
        if (categories.isEmpty() || userCategoryInterests.isEmpty()) return 0.0
        val maxScore = userCategoryInterests.values.maxOrNull()?.coerceAtLeast(1) ?: return 0.0
        val totalScore = userCategoryInterests.values.sum().coerceAtLeast(1)
        val confidence = (totalScore.toDouble() / INTEREST_CONFIDENCE_SATURATION).coerceIn(0.25, 1.0)

        var bestMatch = 0.0
        categories.forEach { cat ->
            val direct = (userCategoryInterests[cat] ?: 0).toDouble() / maxScore.toDouble()
            if (direct > bestMatch) bestMatch = direct
            relatedCategoriesFor(cat).forEach { related ->
                val relatedScore = ((userCategoryInterests[related] ?: 0).toDouble() / maxScore.toDouble()) * 0.5
                if (relatedScore > bestMatch) bestMatch = relatedScore
            }
        }
        return (bestMatch * confidence).coerceIn(0.0, 1.0)
    }

    fun computeSmartFeedScore(
        video: VideoItem,
        userCategoryInterests: Map<String, Int>
    ): Double {
        val basePerformance = video.rankingScore
        if (userCategoryInterests.isEmpty()) return basePerformance

        val affinity = computeCategoryAffinityScore(
            categories = resolveVideoInterestCategories(video),
            userCategoryInterests = userCategoryInterests
        )
        val isLowEngagement = (video.dislikesCount > video.baseLikesCount && video.dislikesCount >= 5) ||
            (video.viewCount >= 50L && video.retentionPercent in 1..19)
        val qualityGate = if (isLowEngagement) 0.35 else 1.0
        val interestBoost = affinity * MAX_VIDEO_INTEREST_BOOST * qualityGate
        return basePerformance + interestBoost
    }

    fun computeSmartShortScore(
        shortItem: ShortItem,
        userCategoryInterests: Map<String, Int>
    ): Double {
        val basePerformance = shortItem.rankingScore
        if (userCategoryInterests.isEmpty()) return basePerformance

        val topicCategories = resolveShortInterestCategories(shortItem) - VideoCategory.SHORTS.name
        val topicAffinity = computeCategoryAffinityScore(topicCategories, userCategoryInterests)
        val shortsFormatAffinity = computeCategoryAffinityScore(
            setOf(VideoCategory.SHORTS.name),
            userCategoryInterests
        ) * 0.25
        val combinedAffinity = max(topicAffinity, shortsFormatAffinity)
        val isLowEngagement = shortItem.viewCount >= 50L && shortItem.retentionPercent in 1..19
        val qualityGate = if (isLowEngagement) 0.35 else 1.0
        return basePerformance + (combinedAffinity * MAX_SHORT_INTEREST_BOOST * qualityGate)
    }

    /**
     * Ranks Home and Category feeds using a combination of:
     * 1. Personalized user category interest affinity
     * 2. Video engagement, retention, CTR, and watch-time performance
     * 3. Balanced Initial Testing Pool slots so new creators and fresh uploads
     *    always receive initial feed exposure alongside top-performing videos.
     */
    fun rankHomeOrCategoryFeed(
        matchedVideos: List<VideoItem>,
        selectedCategory: VideoCategory,
        userCategoryInterests: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<VideoItem> {
        if (matchedVideos.size <= 1) return matchedVideos

        // Actively boosted videos (isBoosted == true && boostExpiresAtMillis > nowMillis)
        // are prioritized at the top of Home, Category, and Trending feeds.
        val promotedVideos = matchedVideos
            .filter { it.isActivelyBoosted(nowMillis) }
            .sortedWith(
                compareByDescending<VideoItem> { computeSmartFeedScore(it, userCategoryInterests) }
                    .thenByDescending { it.boostExpiresAtMillis }
                    .thenByDescending { it.createdAtMillis }
            )
        val promotedIds = promotedVideos.map { it.id }.toSet()
        val nonPromotedVideos = matchedVideos.filterNot { promotedIds.contains(it.id) }

        if (selectedCategory == VideoCategory.TRENDING) {
            val rankedTrending = nonPromotedVideos
                .filter {
                    it.distributionTier == DistributionTier.TRENDING_VIRAL ||
                        it.distributionTier == DistributionTier.ALGORITHMIC_BOOST ||
                        it.rankingScore >= 55.0
                }
                .ifEmpty { nonPromotedVideos }
                .sortedWith(
                    compareByDescending<VideoItem> { tierPriorityForTrending(it.distributionTier) }
                        .thenByDescending { computeSmartFeedScore(it, userCategoryInterests) }
                        .thenByDescending { it.createdAtMillis }
                )
            return promotedVideos + rankedTrending
        }

        // Separate Initial Testing Pool uploads from organically ranked videos.
        // Prioritize fresh uploads that match the user's preferred categories first,
        // while still guaranteeing exposure for non-matching fresh uploads.
        val testingPoolCandidates = nonPromotedVideos
            .filter { it.distributionTier == DistributionTier.INITIAL_TESTING_POOL }
            .sortedWith(
                compareByDescending<VideoItem> {
                    computeCategoryAffinityScore(resolveVideoInterestCategories(it), userCategoryInterests) > 0.25
                }
                    .thenByDescending { it.isUserUploaded }
                    .thenByDescending { it.createdAtMillis }
            )
            .take(2)

        val testingIds = testingPoolCandidates.map { it.id }.toSet()

        val organicSorted = nonPromotedVideos
            .filterNot { testingIds.contains(it.id) }
            .sortedWith(
                compareByDescending<VideoItem> { computeSmartFeedScore(it, userCategoryInterests) }
                    .thenByDescending { it.rankingScore }
                    .thenByDescending { it.retentionPercent }
                    .thenByDescending { it.createdAtMillis }
            )

        // Keep a balanced mix in the main ALL feed so one category never crowds out
        // every top slot when high-performing items exist across other categories.
        val balancedOrganic = if (selectedCategory == VideoCategory.ALL && userCategoryInterests.isNotEmpty()) {
            applyBalancedCategoryMix(organicSorted)
        } else {
            organicSorted
        }

        if (testingPoolCandidates.isEmpty()) return promotedVideos + balancedOrganic

        // Inject initial testing videos into prime sample-audience exposure slots (slot 1 and slot 3)
        // while keeping the #1 highest-scoring video at the top organic slot.
        val blended = balancedOrganic.toMutableList()
        testingPoolCandidates.forEachIndexed { idx, testVideo ->
            val targetSlot = min(if (idx == 0) 1 else 3, blended.size)
            blended.add(targetSlot, testVideo)
        }
        return promotedVideos + blended
    }

    /**
     * Ranks search results by combining creator tag/title/location relevance
     * with real-time algorithmic quality, Trending/Boost promotion, and light
     * category interest tie-breaking.
     */
    fun rankSearchResults(
        matchedVideos: List<VideoItem>,
        tokens: List<String>,
        userCategoryInterests: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<VideoItem> {
        val normalizedTokens = tokens.map { VizmoSearchHelper.normalizeUnicode(it) }.filter { it.isNotBlank() }
        if (normalizedTokens.isEmpty()) {
            return rankHomeOrCategoryFeed(matchedVideos, VideoCategory.ALL, userCategoryInterests, nowMillis)
        }
        val fullPhrase = normalizedTokens.joinToString(" ")
        return matchedVideos.sortedByDescending { video ->
            val lowerTags = video.tags.map { VizmoSearchHelper.normalizeUnicode(it) }.filter { it.isNotBlank() }
            val lowerKeywords = (lowerTags + video.keywords.map { VizmoSearchHelper.normalizeUnicode(it) })
                .filter { it.isNotBlank() }
                .distinct()
            val lowerTitle = video.titleLowercase.takeIf { it.isNotBlank() }
                ?.let { VizmoSearchHelper.normalizeUnicode(it) }
                ?: VizmoSearchHelper.normalizeUnicode(video.title)
            val lowerDescription = VizmoSearchHelper.normalizeUnicode(video.description)
            val lowerCreator = VizmoSearchHelper.normalizeUnicode("${video.channel.name} ${video.channel.handle}")
            val lowerLocation = VizmoSearchHelper.normalizeUnicode(video.location.orEmpty())

            var keywordScore = 0.0
            // Exact full-phrase match in creator's explicit SEO Tags/Keywords always dominates #1 ranking
            if (lowerTags.any { it == fullPhrase }) keywordScore += 160.0
            else if (lowerTags.any { it.contains(fullPhrase) }) keywordScore += 105.0

            if (lowerKeywords.any { it == fullPhrase }) keywordScore += 120.0
            else if (lowerKeywords.any { it.contains(fullPhrase) }) keywordScore += 75.0

            if (lowerTitle == fullPhrase) keywordScore += 110.0
            else if (lowerTitle.startsWith(fullPhrase)) keywordScore += 95.0
            else if (lowerTitle.contains(fullPhrase)) keywordScore += 80.0

            if (lowerDescription.contains(fullPhrase)) keywordScore += 22.0

            keywordScore += normalizedTokens.sumOf { token ->
                var score = 0.0
                if (lowerTags.any { it == token }) score += 45.0
                else if (lowerTags.any { it.contains(token) }) score += 28.0
                if (lowerKeywords.any { it == token }) score += 32.0
                else if (lowerKeywords.any { it.contains(token) }) score += 18.0
                if (lowerTitle.contains(token)) score += 26.0
                if (lowerDescription.contains(token)) score += 8.0
                if (lowerCreator.contains(token)) score += 12.0
                if (lowerLocation.contains(token)) score += 6.0
                score
            }
            val tierBonus = when (video.distributionTier) {
                DistributionTier.TRENDING_VIRAL -> 14.0
                DistributionTier.ALGORITHMIC_BOOST -> 8.0
                DistributionTier.INITIAL_TESTING_POOL -> 4.0
                DistributionTier.STANDARD_FEED -> 0.0
            }
            val paidBoostBonus = if (video.isActivelyBoosted(nowMillis)) 22.0 else 0.0
            val interestTieBreaker = computeCategoryAffinityScore(
                categories = resolveVideoInterestCategories(video),
                userCategoryInterests = userCategoryInterests
            ) * 6.0
            keywordScore + (video.rankingScore * 0.25) + tierBonus + paidBoostBonus + interestTieBreaker
        }
    }

    /**
     * Ranks searched Shorts so exact creator keyword/tag and title matches rank #1 at the top.
     */
    fun rankSearchShorts(
        matchedShorts: List<ShortItem>,
        tokens: List<String>,
        userCategoryInterests: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<ShortItem> {
        val normalizedTokens = tokens.map { VizmoSearchHelper.normalizeUnicode(it) }.filter { it.isNotBlank() }
        if (normalizedTokens.isEmpty()) {
            return rankShortsFeed(matchedShorts, userCategoryInterests, nowMillis)
        }
        val fullPhrase = normalizedTokens.joinToString(" ")
        return matchedShorts.sortedByDescending { shortItem ->
            val lowerTags = shortItem.tags.map { VizmoSearchHelper.normalizeUnicode(it) }.filter { it.isNotBlank() }
            val lowerKeywords = (lowerTags + shortItem.keywords.map { VizmoSearchHelper.normalizeUnicode(it) })
                .filter { it.isNotBlank() }
                .distinct()
            val lowerTitle = shortItem.titleLowercase.takeIf { it.isNotBlank() }
                ?.let { VizmoSearchHelper.normalizeUnicode(it) }
                ?: VizmoSearchHelper.normalizeUnicode(shortItem.title)
            val lowerCaption = VizmoSearchHelper.normalizeUnicode(shortItem.caption)
            val lowerCreator = VizmoSearchHelper.normalizeUnicode("${shortItem.creator.name} ${shortItem.creator.handle}")

            var keywordScore = 0.0
            if (lowerTags.any { it == fullPhrase }) keywordScore += 160.0
            else if (lowerTags.any { it.contains(fullPhrase) }) keywordScore += 105.0

            if (lowerKeywords.any { it == fullPhrase }) keywordScore += 120.0
            else if (lowerKeywords.any { it.contains(fullPhrase) }) keywordScore += 75.0

            if (lowerTitle.contains(fullPhrase)) keywordScore += 85.0
            if (lowerCaption.contains(fullPhrase)) keywordScore += 22.0

            keywordScore += normalizedTokens.sumOf { token ->
                var score = 0.0
                if (lowerTags.any { it == token }) score += 45.0
                else if (lowerTags.any { it.contains(token) }) score += 28.0
                if (lowerKeywords.any { it == token }) score += 32.0
                else if (lowerKeywords.any { it.contains(token) }) score += 18.0
                if (lowerTitle.contains(token)) score += 26.0
                if (lowerCaption.contains(token)) score += 8.0
                if (lowerCreator.contains(token)) score += 12.0
                score
            }
            val boostBonus = if (shortItem.isActivelyBoosted(nowMillis)) 18.0 else 0.0
            keywordScore + (shortItem.rankingScore * 0.25) + boostBonus
        }
    }

    /**
     * Suggests related public videos for a search query based on partial keyword/token overlap
     * (e.g., searching "চিকেন বিরিয়ানি" also suggests "চিকেন রোস্ট"), shared creator tags,
     * matched categories, and matched creators, excluding videos already in direct results.
     */
    fun findRelatedSearchVideos(
        allVideos: List<VideoItem>,
        directMatches: List<VideoItem>,
        queryTokens: List<String>,
        matchedChannelIds: Set<String> = emptySet(),
        maxResults: Int = 8
    ): List<VideoItem> {
        val directIds = directMatches.map { it.id }.toSet()
        val normalizedTokens = queryTokens.map { VizmoSearchHelper.normalizeUnicode(it) }
            .filter { it.length >= 2 }
            .distinct()
        val matchedCategories = directMatches.map { it.category }.toSet()
        val matchedCreators = (directMatches.map { it.channel.id } + matchedChannelIds).toSet()
        val directTags = directMatches
            .flatMap { it.tags + it.keywords }
            .map { VizmoSearchHelper.normalizeUnicode(it) }
            .filter { it.length >= 2 && it != "vizmo" && it != "shorts" }
            .toSet()

        val scored = allVideos
            .asSequence()
            .filter { it.isPubliclyDiscoverable && it.id !in directIds }
            .mapNotNull { candidate ->
                val candTags = (candidate.tags + candidate.keywords)
                    .map { VizmoSearchHelper.normalizeUnicode(it) }
                    .filter { it.isNotBlank() }
                val candText = VizmoSearchHelper.normalizeUnicode(
                    "${candidate.title} ${candidate.description} ${candTags.joinToString(" ")} ${candidate.channel.name} ${candidate.category.label} ${candidate.uploadCategoryLabel.orEmpty()}"
                )

                var relevance = 0.0
                // Partial query word matches (e.g. "চিকেন" matches "চিকেন রোস্ট"!)
                normalizedTokens.forEach { token ->
                    if (candTags.any { it == token || it.contains(token) }) relevance += 38.0
                    else if (candText.contains(token)) relevance += 24.0
                }
                // Shared tags/keywords with direct search results
                val sharedTagCount = candTags.count { it in directTags }
                relevance += sharedTagCount * 18.0
                // Same creator as direct hits or matched handle/name
                if (candidate.channel.id in matchedCreators) relevance += 30.0
                // Same category as direct hits
                if (candidate.category in matchedCategories) relevance += 12.0

                if (relevance > 0.0) {
                    candidate to (relevance + candidate.rankingScore * 0.15)
                } else {
                    null
                }
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(maxResults)
            .toList()

        if (scored.isNotEmpty()) return scored

        // Friendly fallback: if query had zero direct & zero partial hits, show top trending public videos as related suggestions
        return if (directMatches.isEmpty()) {
            allVideos
                .filter { it.isPubliclyDiscoverable && it.id !in directIds }
                .sortedByDescending { it.rankingScore }
                .take(4)
        } else {
            emptyList()
        }
    }

    /**
     * Suggests related public Shorts for a search query based on partial keyword/token overlap,
     * shared creator tags, and matched creators, excluding Shorts already in direct results.
     */
    fun findRelatedSearchShorts(
        allShorts: List<ShortItem>,
        directMatchShorts: List<ShortItem>,
        directMatchVideos: List<VideoItem>,
        queryTokens: List<String>,
        matchedChannelIds: Set<String> = emptySet(),
        maxResults: Int = 8
    ): List<ShortItem> {
        val directIds = directMatchShorts.map { it.id }.toSet()
        val normalizedTokens = queryTokens.map { VizmoSearchHelper.normalizeUnicode(it) }
            .filter { it.length >= 2 }
            .distinct()
        val matchedCreators = (
            directMatchShorts.map { it.creator.id } +
                directMatchVideos.map { it.channel.id } +
                matchedChannelIds
            ).toSet()
        val directTags = (
            directMatchShorts.flatMap { it.tags + it.keywords } +
                directMatchVideos.flatMap { it.tags + it.keywords }
            )
            .map { VizmoSearchHelper.normalizeUnicode(it) }
            .filter { it.length >= 2 && it != "vizmo" && it != "shorts" }
            .toSet()

        return allShorts
            .asSequence()
            .filter { it.isPubliclyDiscoverable && it.id !in directIds }
            .mapNotNull { candidate ->
                val candTags = (candidate.tags + candidate.keywords)
                    .map { VizmoSearchHelper.normalizeUnicode(it) }
                    .filter { it.isNotBlank() }
                val candText = VizmoSearchHelper.normalizeUnicode(
                    "${candidate.title} ${candidate.caption} ${candTags.joinToString(" ")} ${candidate.creator.name} ${candidate.uploadCategoryLabel.orEmpty()}"
                )

                var relevance = 0.0
                normalizedTokens.forEach { token ->
                    if (candTags.any { it == token || it.contains(token) }) relevance += 38.0
                    else if (candText.contains(token)) relevance += 24.0
                }
                val sharedTagCount = candTags.count { it in directTags }
                relevance += sharedTagCount * 18.0
                if (candidate.creator.id in matchedCreators) relevance += 30.0

                if (relevance > 0.0) {
                    candidate to (relevance + candidate.rankingScore * 0.15)
                } else {
                    null
                }
            }
            .sortedByDescending { it.second }
            .map { it.first }
            .take(maxResults)
            .toList()
    }

    /**
     * Ranks Shorts feed using active paid Boost priority, user category interests +
     * engagement/retention performance, while guaranteeing fresh creator Shorts
     * receive initial testing exposure slots.
     */
    fun rankShortsFeed(
        shorts: List<ShortItem>,
        userCategoryInterests: Map<String, Int> = emptyMap(),
        nowMillis: Long = System.currentTimeMillis()
    ): List<ShortItem> {
        if (shorts.size <= 1) return shorts

        val promotedShorts = shorts
            .filter { it.isActivelyBoosted(nowMillis) }
            .sortedWith(
                compareByDescending<ShortItem> { computeSmartShortScore(it, userCategoryInterests) }
                    .thenByDescending { it.boostExpiresAtMillis }
                    .thenByDescending { it.createdAtMillis }
            )
        val promotedIds = promotedShorts.map { it.id }.toSet()
        val nonPromotedShorts = shorts.filterNot { promotedIds.contains(it.id) }

        val maxTestingSlots = if (nonPromotedShorts.size >= 5) 2 else 1
        val testingCandidates = nonPromotedShorts
            .filter { it.distributionTier == DistributionTier.INITIAL_TESTING_POOL }
            .sortedWith(
                compareByDescending<ShortItem> {
                    computeCategoryAffinityScore(
                        categories = resolveShortInterestCategories(it) - VideoCategory.SHORTS.name,
                        userCategoryInterests = userCategoryInterests
                    )
                }
                    .thenByDescending { it.isUserUploaded }
                    .thenByDescending { it.createdAtMillis }
            )
            .take(maxTestingSlots)
        val testingIds = testingCandidates.map { it.id }.toSet()

        val organic = nonPromotedShorts
            .filterNot { testingIds.contains(it.id) }
            .sortedWith(
                compareByDescending<ShortItem> { computeSmartShortScore(it, userCategoryInterests) }
                    .thenByDescending { it.rankingScore }
                    .thenByDescending { it.createdAtMillis }
            )

        if (testingCandidates.isEmpty()) return promotedShorts + organic
        val blended = organic.toMutableList()
        testingCandidates.forEachIndexed { idx, testShort ->
            val targetSlot = min(if (idx == 0) 1 else 4, blended.size)
            blended.add(targetSlot, testShort)
        }
        return promotedShorts + blended
    }

    private fun applyBalancedCategoryMix(sortedVideos: List<VideoItem>): List<VideoItem> {
        if (sortedVideos.size <= 3) return sortedVideos
        val remaining = sortedVideos.toMutableList()
        val result = ArrayList<VideoItem>(sortedVideos.size)
        var lastCategory: VideoCategory? = null
        var consecutiveCount = 0

        while (remaining.isNotEmpty()) {
            val pickIndex = if (consecutiveCount >= 2 && lastCategory != null) {
                val alternateIdx = remaining.indexOfFirst { it.category != lastCategory }
                if (alternateIdx in 1..4) alternateIdx else 0
            } else {
                0
            }
            val chosen = remaining.removeAt(pickIndex)
            if (chosen.category == lastCategory) {
                consecutiveCount += 1
            } else {
                lastCategory = chosen.category
                consecutiveCount = 1
            }
            result.add(chosen)
        }
        return result
    }

    private fun mapUploadLabelToCategories(label: String?): Set<String> {
        val clean = label?.trim()?.lowercase().orEmpty()
        if (clean.isBlank()) return emptySet()
        val out = linkedSetOf<String>()
        if (clean.contains("music") || clean.contains("song")) out.add(VideoCategory.MUSIC.name)
        if (clean.contains("vlog") || clean.contains("daily")) out.add(VideoCategory.VLOGS.name)
        if (clean.contains("comedy")) out.add(VideoCategory.COMEDY.name)
        if (clean.contains("entertainment")) out.add(VideoCategory.ENTERTAINMENT.name)
        if (clean.contains("gaming") || clean.contains("game")) out.add(VideoCategory.GAMING.name)
        if (clean.contains("tech") || clean.contains("education")) out.add(VideoCategory.TECH.name)
        if (clean.contains("devotional") || clean.contains("spiritual")) out.add(VideoCategory.DEVOTIONAL.name)
        if (clean.contains("short") || clean.contains("reel")) out.add(VideoCategory.SHORTS.name)
        if (clean.contains("podcast")) out.add(VideoCategory.PODCASTS.name)
        if (clean.contains("nature")) out.add(VideoCategory.NATURE.name)
        if (clean.contains("mix")) out.add(VideoCategory.MIXES.name)
        return out
    }

    private fun inferTopicCategoriesFromText(
        text: String,
        fallbackCategory: VideoCategory?
    ): Set<String> {
        val lower = text.lowercase()
        val out = linkedSetOf<String>()
        if (lower.contains("comedy") || lower.contains("funny") || lower.contains("skit") || lower.contains("standup")) {
            out.add(VideoCategory.COMEDY.name)
        }
        if (lower.contains("music") || lower.contains("song") || lower.contains("lofi") || lower.contains("beat") || lower.contains("synth") || lower.contains("acoustic")) {
            out.add(VideoCategory.MUSIC.name)
        }
        if (lower.contains("devotional") || lower.contains("bhajan") || lower.contains("aarti") || lower.contains("mantra") || lower.contains("spiritual")) {
            out.add(VideoCategory.DEVOTIONAL.name)
        }
        if (lower.contains("vlog") || lower.contains("travel") || lower.contains("daily") || lower.contains("street")) {
            out.add(VideoCategory.VLOGS.name)
        }
        if (lower.contains("gaming") || lower.contains("esports") || lower.contains("gameplay")) {
            out.add(VideoCategory.GAMING.name)
        }
        if (lower.contains("tech") || lower.contains("coding") || lower.contains("android") || lower.contains("kotlin") || lower.contains("studio")) {
            out.add(VideoCategory.TECH.name)
        }
        if (lower.contains("nature") || lower.contains("wildlife") || lower.contains("4k")) {
            out.add(VideoCategory.NATURE.name)
        }
        if (lower.contains("podcast") || lower.contains("interview")) {
            out.add(VideoCategory.PODCASTS.name)
        }
        if (lower.contains("entertainment") || lower.contains("cinema")) {
            out.add(VideoCategory.ENTERTAINMENT.name)
        }
        if (out.isEmpty() && fallbackCategory != null && fallbackCategory != VideoCategory.ALL) {
            out.add(fallbackCategory.name)
        }
        return out
    }

    private fun relatedCategoriesFor(categoryKey: String): Set<String> = when (categoryKey) {
        VideoCategory.COMEDY.name -> setOf(VideoCategory.ENTERTAINMENT.name)
        VideoCategory.ENTERTAINMENT.name -> setOf(VideoCategory.COMEDY.name)
        VideoCategory.MUSIC.name -> setOf(VideoCategory.MIXES.name)
        VideoCategory.MIXES.name -> setOf(VideoCategory.MUSIC.name)
        else -> emptySet()
    }

    private fun tierPriorityForTrending(tier: DistributionTier): Int = when (tier) {
        DistributionTier.TRENDING_VIRAL -> 4
        DistributionTier.ALGORITHMIC_BOOST -> 3
        DistributionTier.INITIAL_TESTING_POOL -> 2
        DistributionTier.STANDARD_FEED -> 1
    }
}
