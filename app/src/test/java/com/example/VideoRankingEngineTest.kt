package com.example

import com.example.data.DistributionTier
import com.example.data.VideoRankingEngine
import com.example.data.VideoTelemetrySnapshot
import com.example.data.model.Channel
import com.example.data.model.ShortItem
import com.example.data.model.VideoCategory
import com.example.data.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoRankingEngineTest {

    private val testCreator = Channel(
        id = "ch_creator_a",
        name = "Creator A",
        handle = "@creatorA",
        subscriberCountLabel = "250 subscribers",
        avatarColorHex = 0xFFFF6600,
        subscriberCount = 250L
    )

    private val bigStaleCreator = Channel(
        id = "ch_big_stale",
        name = "Big Channel",
        handle = "@bigchannel",
        subscriberCountLabel = "2M subscribers",
        avatarColorHex = 0xFF2E7D9B,
        subscriberCount = 2_000_000L
    )

    @Test
    fun parseDurationSeconds_handlesStandardFormatsAndLabels() {
        assertEquals(180L, VideoRankingEngine.parseDurationSeconds("ORIGINAL"))
        assertEquals(1800L, VideoRankingEngine.parseDurationSeconds("LIVE"))
        assertEquals(495L, VideoRankingEngine.parseDurationSeconds("08:15"))
        assertEquals(3852L, VideoRankingEngine.parseDurationSeconds("1:04:12"))
        assertEquals(45L, VideoRankingEngine.parseDurationSeconds("0:45", isShort = true))
    }

    @Test
    fun newlyUploadedVideo_entersInitialTestingPoolAndGetsSampleAudienceSlot() {
        val now = 1_700_000_000_000L
        val freshUpload = VideoItem(
            id = "vid_new_creator",
            title = "My Brand New Studio Track",
            channel = testCreator,
            videoUrl = "content://media/new_track",
            durationLabel = "03:00",
            viewsCountLabel = "1 view",
            timeAgoLabel = "Just now",
            category = VideoCategory.MUSIC,
            viewCount = 1L,
            watchSeconds = 40L,
            description = "Original upload",
            baseLikesCount = 1,
            isUserUploaded = true,
            createdAtMillis = now - 300_000L // 5 min old
        )

        val highTrafficVideo1 = VideoItem(
            id = "vid_popular_1",
            title = "Top Trending Music Mix",
            channel = bigStaleCreator,
            videoUrl = "https://example.com/1.mp4",
            durationLabel = "10:00",
            viewsCountLabel = "100K views",
            timeAgoLabel = "1 hour ago",
            category = VideoCategory.MUSIC,
            viewCount = 1_000L,
            watchSeconds = 480_000L,
            impressionsCount = 7_500L,
            thumbnailClicksCount = 1_000L,
            description = "Popular track",
            baseLikesCount = 180,
            sharesCount = 30,
            createdAtMillis = now - 3_600_000L
        )

        val highTrafficVideo2 = highTrafficVideo1.copy(
            id = "vid_popular_2",
            title = "Another Established Mix",
            baseLikesCount = 150,
            sharesCount = 20
        )

        val enriched = VideoRankingEngine.enrichVideos(
            videos = listOf(highTrafficVideo1, highTrafficVideo2, freshUpload),
            nowMillis = now
        )
        val enrichedNew = enriched.first { it.id == "vid_new_creator" }
        assertEquals(DistributionTier.INITIAL_TESTING_POOL, enrichedNew.distributionTier)
        assertTrue(enrichedNew.impressionsCount < VideoRankingEngine.INITIAL_TEST_IMPRESSION_BUDGET)

        val rankedFeed = VideoRankingEngine.rankHomeOrCategoryFeed(enriched, VideoCategory.ALL)
        assertEquals("vid_popular_1", rankedFeed[0].id)
        // Fresh upload must be injected into an initial testing slot near the top of the feed
        assertEquals("vid_new_creator", rankedFeed[1].id)
    }

    @Test
    fun highRetentionAndEngagementInInitialPhase_promotesToTrendingAboveLowRetentionVideo() {
        val highPerfSnapshot = VideoTelemetrySnapshot(
            mediaId = "rising_hit",
            impressions = 400L,
            thumbnailClicks = 56L, // 14% CTR
            views = 56L,
            totalWatchSeconds = 56L * 150L, // 150s / 180s = 83% retention
            durationSeconds = 180L,
            likes = 14,
            dislikes = 0,
            comments = 5,
            shares = 4,
            ageHours = 3.0,
            isUserUploaded = true
        )

        val staleLowRetentionSnapshot = VideoTelemetrySnapshot(
            mediaId = "stale_clickbait",
            impressions = 50_000L,
            thumbnailClicks = 2_000L, // 4% CTR
            views = 2_000L,
            totalWatchSeconds = 2_000L * 45L, // 45s / 600s = 7.5% retention
            durationSeconds = 600L,
            likes = 30,
            dislikes = 20,
            comments = 2,
            shares = 0,
            ageHours = 96.0,
            isUserUploaded = false
        )

        val hitEval = VideoRankingEngine.evaluateTelemetry(highPerfSnapshot)
        val staleEval = VideoRankingEngine.evaluateTelemetry(staleLowRetentionSnapshot)

        assertEquals(DistributionTier.TRENDING_VIRAL, hitEval.distributionTier)
        assertEquals(DistributionTier.STANDARD_FEED, staleEval.distributionTier)
        assertTrue(hitEval.retentionPercent >= 80)
        assertTrue(hitEval.trendingScore > staleEval.trendingScore)
    }

    @Test
    fun dislikesPenalty_blocksAlgorithmicBoost() {
        val heavilyDisliked = VideoTelemetrySnapshot(
            mediaId = "bad_video",
            impressions = 1_000L,
            thumbnailClicks = 140L,
            views = 140L,
            totalWatchSeconds = 140L * 120L,
            durationSeconds = 180L,
            likes = 3,
            dislikes = 25,
            comments = 4,
            shares = 0,
            ageHours = 4.0,
            isUserUploaded = true
        )

        val eval = VideoRankingEngine.evaluateTelemetry(heavilyDisliked)
        assertEquals(DistributionTier.STANDARD_FEED, eval.distributionTier)
        assertTrue(eval.boostMultiplier < 1.0)
    }

    @Test
    fun searchAndCategoryRanking_boostsHighRetentionVideosOverLowEngagementMatches() {
        val now = 1_700_000_000_000L
        val strongTechVideo = VideoItem(
            id = "tech_rising",
            title = "Kotlin Compose Architecture Deep Dive",
            channel = testCreator,
            videoUrl = "content://tech_rising",
            durationLabel = "10:00",
            viewsCountLabel = "420 views",
            timeAgoLabel = "4 hours ago",
            category = VideoCategory.TECH,
            viewCount = 420L,
            watchSeconds = 420L * 480L, // 80% retention
            impressionsCount = 3_000L,
            thumbnailClicksCount = 420L, // 14% CTR
            description = "Deep dive tutorial",
            baseLikesCount = 85,
            remoteCommentsCount = 18,
            sharesCount = 14,
            keywords = listOf("kotlin", "compose", "android"),
            isUserUploaded = true,
            createdAtMillis = now - 4 * 3_600_000L
        )

        val weakTechVideo = VideoItem(
            id = "tech_weak",
            title = "Kotlin Compose Quick Overview",
            channel = bigStaleCreator,
            videoUrl = "https://example.com/weak.mp4",
            durationLabel = "10:00",
            viewsCountLabel = "10K views",
            timeAgoLabel = "10 days ago",
            category = VideoCategory.TECH,
            viewCount = 10_000L,
            watchSeconds = 10_000L * 60L, // 10% retention
            impressionsCount = 250_000L,
            thumbnailClicksCount = 10_000L, // 4% CTR
            description = "Old overview",
            baseLikesCount = 40,
            keywords = listOf("kotlin", "compose"),
            isUserUploaded = false,
            createdAtMillis = now - 240 * 3_600_000L
        )

        val enriched = VideoRankingEngine.enrichVideos(
            videos = listOf(weakTechVideo, strongTechVideo),
            nowMillis = now
        )
        val searchRanked = VideoRankingEngine.rankSearchResults(enriched, listOf("kotlin", "compose"))
        assertEquals("tech_rising", searchRanked.first().id)

        val trendingRanked = VideoRankingEngine.rankHomeOrCategoryFeed(enriched, VideoCategory.TRENDING)
        assertEquals("tech_rising", trendingRanked.first().id)
    }

    @Test
    fun shortsFeedRanking_includesInitialTestingShortInExposureSlot() {
        val now = 1_700_000_000_000L
        val testingShort = ShortItem(
            id = "short_new",
            title = "Fresh Creator Reel",
            caption = "Original 9:16",
            creator = testCreator,
            musicTrackName = "Original",
            videoUrl = "content://short_new",
            viewCount = 2L,
            timeAgoLabel = "Just now",
            baseLikesCount = 1,
            commentsCount = 0,
            sharesCount = 0,
            isUserUploaded = true,
            createdAtMillis = now - 120_000L
        )
        val viralShort1 = ShortItem(
            id = "short_viral_1",
            title = "Viral Reel 1",
            caption = "#trending",
            creator = bigStaleCreator,
            musicTrackName = "Hit Song",
            videoUrl = "https://example.com/s1.mp4",
            viewCount = 5_000L,
            timeAgoLabel = "2 hours ago",
            baseLikesCount = 900,
            commentsCount = 120,
            sharesCount = 220,
            impressionsCount = 30_000L,
            thumbnailClicksCount = 5_000L,
            createdAtMillis = now - 7_200_000L
        )
        val viralShort2 = viralShort1.copy(id = "short_viral_2", title = "Viral Reel 2", baseLikesCount = 700)

        val enrichedShorts = VideoRankingEngine.enrichShorts(
            shorts = listOf(viralShort1, viralShort2, testingShort),
            nowMillis = now
        )
        val rankedShorts = VideoRankingEngine.rankShortsFeed(enrichedShorts)
        assertEquals("short_viral_1", rankedShorts[0].id)
        assertEquals("short_new", rankedShorts[1].id)
    }
}
