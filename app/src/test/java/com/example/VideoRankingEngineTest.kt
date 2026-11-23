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

    @Test
    fun applyCategoryInterestSignal_accumulatesClampsAndDropsZeroScores() {
        var interests = emptyMap<String, Int>()
        interests = VideoRankingEngine.applyCategoryInterestSignal(
            current = interests,
            categories = listOf("ALL", "TRENDING", "comedy", "music"),
            delta = VideoRankingEngine.InterestSignalWeight.LIKE.delta
        )
        assertEquals(mapOf("COMEDY" to 8, "MUSIC" to 8), interests)

        interests = VideoRankingEngine.applyCategoryInterestSignal(
            current = interests,
            categories = listOf("COMEDY"),
            delta = VideoRankingEngine.InterestSignalWeight.VIDEO_PLAY.delta
        )
        assertEquals(13, interests["COMEDY"])

        interests = VideoRankingEngine.applyCategoryInterestSignal(
            current = interests,
            categories = listOf("MUSIC"),
            delta = -20
        )
        assertTrue(!interests.containsKey("MUSIC"))
        assertEquals(13, interests["COMEDY"])

        val manyCategories = (1..25).map { "CAT_$it" }
        val capped = VideoRankingEngine.applyCategoryInterestSignal(
            current = emptyMap(),
            categories = manyCategories,
            delta = 5
        )
        assertEquals(VideoRankingEngine.MAX_TRACKED_INTEREST_CATEGORIES, capped.size)
    }

    @Test
    fun smartHomeRanking_prioritizesPreferredCategoryAndKeepsLowEngagementLower() {
        val now = 1_700_000_000_000L
        val devotionalHit = VideoItem(
            id = "vid_devotional_hit",
            title = "Morning Devotional Bhajan Live",
            channel = testCreator,
            videoUrl = "https://example.com/dev.mp4",
            durationLabel = "10:00",
            viewsCountLabel = "2.5K views",
            timeAgoLabel = "5 hours ago",
            category = VideoCategory.DEVOTIONAL,
            viewCount = 2_500L,
            watchSeconds = 2_500L * 420L, // 70% retention
            impressionsCount = 20_000L,
            thumbnailClicksCount = 2_500L, // 12.5% CTR
            description = "Peaceful morning devotional",
            baseLikesCount = 340,
            remoteCommentsCount = 45,
            sharesCount = 30,
            createdAtMillis = now - 5 * 3_600_000L
        )
        val gamingStrong = devotionalHit.copy(
            id = "vid_gaming_strong",
            title = "Pro Esports Highlights",
            category = VideoCategory.GAMING,
            baseLikesCount = 360, // Slightly higher base likes, but non-preferred category
            sharesCount = 32
        )
        val devotionalLowEngagement = VideoItem(
            id = "vid_devotional_poor",
            title = "Low Quality Devotional Clickbait",
            channel = bigStaleCreator,
            videoUrl = "https://example.com/poor.mp4",
            durationLabel = "10:00",
            viewsCountLabel = "1.2K views",
            timeAgoLabel = "6 days ago",
            category = VideoCategory.DEVOTIONAL,
            viewCount = 1_200L,
            watchSeconds = 1_200L * 50L, // 8.3% retention
            impressionsCount = 40_000L,
            thumbnailClicksCount = 1_200L, // 3% CTR
            description = "Low retention upload",
            baseLikesCount = 5,
            dislikesCount = 24,
            createdAtMillis = now - 144 * 3_600_000L
        )

        val enriched = VideoRankingEngine.enrichVideos(
            videos = listOf(gamingStrong, devotionalLowEngagement, devotionalHit),
            nowMillis = now
        )
        val userInterests = mapOf("DEVOTIONAL" to 28, "MUSIC" to 6)

        val ranked = VideoRankingEngine.rankHomeOrCategoryFeed(
            matchedVideos = enriched,
            selectedCategory = VideoCategory.ALL,
            userCategoryInterests = userInterests
        )

        assertEquals("vid_devotional_hit", ranked[0].id)
        assertEquals("vid_gaming_strong", ranked[1].id)
        assertEquals("vid_devotional_poor", ranked[2].id)
    }

    @Test
    fun smartHomeRanking_balancesCategoriesAndPreservesFreshCreatorExposure() {
        val now = 1_700_000_000_000L
        val comedy1 = VideoItem(
            id = "comedy_1",
            title = "Standup Comedy Special 1",
            channel = bigStaleCreator,
            videoUrl = "https://example.com/c1.mp4",
            durationLabel = "08:00",
            viewsCountLabel = "15K views",
            timeAgoLabel = "3 hours ago",
            category = VideoCategory.COMEDY,
            viewCount = 15_000L,
            watchSeconds = 15_000L * 360L,
            impressionsCount = 100_000L,
            thumbnailClicksCount = 15_000L,
            description = "Comedy special",
            baseLikesCount = 2_400,
            sharesCount = 300,
            createdAtMillis = now - 3 * 3_600_000L
        )
        val comedy2 = comedy1.copy(id = "comedy_2", title = "Standup Comedy Special 2", baseLikesCount = 2_100)
        val comedy3 = comedy1.copy(id = "comedy_3", title = "Standup Comedy Special 3", baseLikesCount = 1_900)
        val musicHit = comedy1.copy(
            id = "music_hit",
            title = "Acoustic Studio Session",
            category = VideoCategory.MUSIC,
            baseLikesCount = 2_000
        )
        val freshCreatorVlog = VideoItem(
            id = "fresh_vlog",
            title = "My First Street Food Vlog",
            channel = testCreator,
            videoUrl = "content://fresh_vlog",
            durationLabel = "05:00",
            viewsCountLabel = "2 views",
            timeAgoLabel = "Just now",
            category = VideoCategory.VLOGS,
            viewCount = 2L,
            watchSeconds = 90L,
            description = "Fresh upload from new creator",
            baseLikesCount = 1,
            isUserUploaded = true,
            createdAtMillis = now - 180_000L
        )

        val enriched = VideoRankingEngine.enrichVideos(
            videos = listOf(comedy1, comedy2, comedy3, musicHit, freshCreatorVlog),
            nowMillis = now
        )
        val userInterests = mapOf("COMEDY" to 40)
        val ranked = VideoRankingEngine.rankHomeOrCategoryFeed(
            matchedVideos = enriched,
            selectedCategory = VideoCategory.ALL,
            userCategoryInterests = userInterests
        )

        // Top slot matches user's preferred category with high performance
        assertEquals("comedy_1", ranked[0].id)
        // Slot 1 gives fresh new creator initial feed exposure
        assertEquals("fresh_vlog", ranked[1].id)
        // Balanced mix ensures music_hit appears before a 3rd consecutive organic comedy video
        val musicIdx = ranked.indexOfFirst { it.id == "music_hit" }
        val comedy3Idx = ranked.indexOfFirst { it.id == "comedy_3" }
        assertTrue(musicIdx in 2 until comedy3Idx)
    }

    @Test
    fun smartShortsRanking_boostsInterestMatchedShortsWhileKeepingFreshSlot() {
        val now = 1_700_000_000_000L
        val comedyShort = ShortItem(
            id = "short_comedy",
            title = "Office Comedy Skit",
            caption = "Funny daily skit #comedy",
            creator = bigStaleCreator,
            musicTrackName = "Comedy Beat",
            videoUrl = "https://example.com/sc.mp4",
            viewCount = 4_000L,
            timeAgoLabel = "3 hours ago",
            baseLikesCount = 520,
            commentsCount = 70,
            sharesCount = 120,
            impressionsCount = 28_000L,
            thumbnailClicksCount = 4_000L,
            uploadCategoryLabel = "Comedy",
            createdAtMillis = now - 3 * 3_600_000L
        )
        val techShort = comedyShort.copy(
            id = "short_tech",
            title = "Android Kotlin Tip",
            caption = "Quick coding trick #tech",
            musicTrackName = "Lo-Fi Code",
            baseLikesCount = 580, // Slightly higher base likes, different topic
            uploadCategoryLabel = "Tech"
        )
        val freshShort = ShortItem(
            id = "short_fresh",
            title = "First Comedy Reel",
            caption = "New creator skit #comedy",
            creator = testCreator,
            musicTrackName = "Original",
            videoUrl = "content://short_fresh",
            viewCount = 1L,
            timeAgoLabel = "Just now",
            baseLikesCount = 1,
            commentsCount = 0,
            sharesCount = 0,
            uploadCategoryLabel = "Comedy",
            isUserUploaded = true,
            createdAtMillis = now - 60_000L
        )

        val enriched = VideoRankingEngine.enrichShorts(
            shorts = listOf(techShort, comedyShort, freshShort),
            nowMillis = now
        )
        val ranked = VideoRankingEngine.rankShortsFeed(
            shorts = enriched,
            userCategoryInterests = mapOf("COMEDY" to 30, "SHORTS" to 15)
        )

        assertEquals("short_comedy", ranked[0].id)
        assertEquals("short_fresh", ranked[1].id)
        assertEquals("short_tech", ranked[2].id)
    }
}
