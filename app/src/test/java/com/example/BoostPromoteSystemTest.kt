package com.example

import com.example.data.FirestoreBoostRequest
import com.example.data.VideoRankingEngine
import com.example.data.model.BoostPackageTier
import com.example.data.model.BoostValidator
import com.example.data.model.Channel
import com.example.data.model.ShortItem
import com.example.data.model.VideoCategory
import com.example.data.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoostPromoteSystemTest {

    private val creator = Channel(
        id = "creator_1",
        name = "Demo Creator",
        handle = "@democreator",
        subscriberCountLabel = "12K",
        avatarColorHex = 0xFFFF6600
    )

    @Test
    fun homeFeedPrioritizesActivelyBoostedVideoAndIgnoresExpiredBoost() {
        val now = 1_800_000_000_000L
        val highOrganic = VideoItem(
            id = "organic_viral",
            title = "Top Organic Video",
            channel = creator,
            videoUrl = "https://example.com/v1.mp4",
            durationLabel = "10:00",
            viewsCountLabel = "500K views",
            timeAgoLabel = "2 hours ago",
            category = VideoCategory.MUSIC,
            description = "Organic video description",
            viewCount = 500_000L,
            baseLikesCount = 25_000,
            rankingScore = 95.0,
            isBoosted = false,
            boostExpiresAtMillis = 0L
        )
        val expiredBoost = VideoItem(
            id = "expired_boost",
            title = "Expired Boost Video",
            channel = creator,
            videoUrl = "https://example.com/v2.mp4",
            durationLabel = "05:00",
            viewsCountLabel = "100 views",
            timeAgoLabel = "1 day ago",
            category = VideoCategory.MUSIC,
            description = "Expired boost description",
            viewCount = 100L,
            baseLikesCount = 5,
            rankingScore = 20.0,
            isBoosted = true,
            boostExpiresAtMillis = now - 60_000L
        )
        val activeBoost = VideoItem(
            id = "active_boost",
            title = "Actively Promoted Video",
            channel = creator,
            videoUrl = "https://example.com/v3.mp4",
            durationLabel = "06:30",
            viewsCountLabel = "350 views",
            timeAgoLabel = "1 hour ago",
            category = VideoCategory.MUSIC,
            description = "Active boost description",
            viewCount = 350L,
            baseLikesCount = 18,
            rankingScore = 30.0,
            isBoosted = true,
            boostExpiresAtMillis = now + 24 * 60 * 60 * 1000L,
            boostPackageId = BoostPackageTier.GROWTH_3D.packageId
        )

        assertTrue(activeBoost.isActivelyBoosted(now))
        assertFalse(expiredBoost.isActivelyBoosted(now))
        assertFalse(highOrganic.isActivelyBoosted(now))

        val ranked = VideoRankingEngine.rankHomeOrCategoryFeed(
            matchedVideos = listOf(highOrganic, expiredBoost, activeBoost),
            selectedCategory = VideoCategory.ALL,
            userCategoryInterests = mapOf("MUSIC" to 50),
            nowMillis = now
        )

        assertEquals("active_boost", ranked.first().id)
        assertEquals("organic_viral", ranked[1].id)
        assertEquals("expired_boost", ranked[2].id)
    }

    @Test
    fun shortsFeedPrioritizesActivelyBoostedShortAndIgnoresExpiredBoost() {
        val now = 1_800_000_000_000L
        val organicShort = ShortItem(
            id = "short_organic",
            title = "High Score Short",
            caption = "Viral clip",
            creator = creator,
            musicTrackName = "Original Audio",
            videoUrl = "https://example.com/s1.mp4",
            viewCount = 900_000L,
            baseLikesCount = 40_000,
            commentsCount = 450,
            sharesCount = 120,
            rankingScore = 92.0
        )
        val expiredShort = ShortItem(
            id = "short_expired",
            title = "Expired Boost Short",
            caption = "Older boost",
            creator = creator,
            musicTrackName = "Original Audio",
            videoUrl = "https://example.com/s2.mp4",
            viewCount = 120L,
            baseLikesCount = 4,
            commentsCount = 1,
            sharesCount = 0,
            rankingScore = 15.0,
            isBoosted = true,
            boostExpiresAtMillis = now - 10_000L
        )
        val boostedShort = ShortItem(
            id = "short_boosted",
            title = "Promoted Short",
            caption = "Fresh boost",
            creator = creator,
            musicTrackName = "Original Audio",
            videoUrl = "https://example.com/s3.mp4",
            viewCount = 240L,
            baseLikesCount = 12,
            commentsCount = 3,
            sharesCount = 2,
            rankingScore = 22.0,
            isBoosted = true,
            boostExpiresAtMillis = now + 72 * 60 * 60 * 1000L
        )

        val ranked = VideoRankingEngine.rankShortsFeed(
            shorts = listOf(organicShort, expiredShort, boostedShort),
            userCategoryInterests = emptyMap(),
            nowMillis = now
        )

        assertEquals("short_boosted", ranked.first().id)
        assertEquals("short_organic", ranked[1].id)
        assertEquals("short_expired", ranked[2].id)
    }

    @Test
    fun boostValidatorAcceptsValidUtrAndRejectsInvalidOnes() {
        assertNull(BoostValidator.validateUtr("432198765432"))
        assertNull(BoostValidator.validateUtr(" imps-2026/1122_01 "))
        assertEquals("IMPS-2026/1122_01", BoostValidator.normalizeUtr(" imps-2026/1122_01 "))

        assertNotNull(BoostValidator.validateUtr(""))
        assertNotNull(BoostValidator.validateUtr("12345"))
        assertNotNull(BoostValidator.validateUtr("UTR@INVALID!"))
    }

    @Test
    fun firestoreBoostRequestSerializesNormalizedPendingPayload() {
        val req = FirestoreBoostRequest(
            requestId = "boost_123",
            videoId = "vid_99",
            mediaTitle = "My Uploaded Video",
            formatType = "LONG_FORMAT",
            creatorId = "uid_1",
            userId = "uid_1",
            creatorName = "Demo Creator",
            creatorHandle = "@democreator",
            packageId = BoostPackageTier.VIRAL_7D.packageId,
            packageName = BoostPackageTier.VIRAL_7D.displayName,
            durationHours = BoostPackageTier.VIRAL_7D.durationHours,
            estimatedReachLabel = BoostPackageTier.VIRAL_7D.estimatedReachLabel,
            amountInr = BoostPackageTier.VIRAL_7D.amountInr,
            utrNumber = "  utr 99887766  ",
            fundingBankName = "HDFC Bank",
            fundingBankAccount = "",
            fundingIfscCode = "hdfc0001234",
            status = "APPROVED" // must be forced to PENDING on creator create
        )

        val payload = req.toCreateMap()
        assertEquals("PENDING", payload["status"])
        assertEquals("UTR99887766", payload["utrNumber"])
        assertEquals("HDFC Bank", payload["fundingBankName"])
        assertEquals("HDFC0001234", payload["fundingIfscCode"])
        assertFalse(payload.containsKey("fundingBankAccount"))
    }
}
