package com.example

import com.example.data.MonetizationEngine
import com.example.data.model.Channel
import com.example.data.model.VideoComment
import com.example.data.model.VideoFormatType
import com.example.data.model.VideoItem
import com.example.data.model.VideoCategory
import com.example.ui.components.formatCompactCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerAndEngagementLogicTest {

    @Test
    fun likeAndDislikeTransitionsMaintainExactMutualExclusionDeltas() {
        var likes = 100
        var dislikes = 4
        var isLiked = false
        var isDisliked = false

        // 1. Tap Like -> +1 like, 0 dislike
        if (!isLiked) {
            likes += 1
            if (isDisliked) {
                dislikes = (dislikes - 1).coerceAtLeast(0)
                isDisliked = false
            }
            isLiked = true
        }
        assertEquals(101, likes)
        assertEquals(4, dislikes)
        assertTrue(isLiked)
        assertFalse(isDisliked)

        // 2. Tap Dislike while Liked -> -1 like, +1 dislike
        if (!isDisliked) {
            dislikes += 1
            if (isLiked) {
                likes = (likes - 1).coerceAtLeast(0)
                isLiked = false
            }
            isDisliked = true
        }
        assertEquals(100, likes)
        assertEquals(5, dislikes)
        assertFalse(isLiked)
        assertTrue(isDisliked)

        // 3. Tap Dislike again -> -1 dislike
        if (isDisliked) {
            dislikes = (dislikes - 1).coerceAtLeast(0)
            isDisliked = false
        }
        assertEquals(100, likes)
        assertEquals(4, dislikes)
        assertFalse(isDisliked)
    }

    @Test
    fun subscribeToggleUpdatesSubscriberCountAndMonetizationIndependently() {
        val channelBefore = Channel(
            id = "ch_test",
            name = "Rising Studio",
            handle = "@rising",
            subscriberCountLabel = "499 subscribers",
            avatarColorHex = 0xFFFF6600,
            subscriberCount = 499L,
            shortsViews = 120_000L,
            watchHours = 2_200.0
        )

        assertFalse(MonetizationEngine.isShortsMonetized(channelBefore.subscriberCount, channelBefore.shortsViews))
        assertFalse(MonetizationEngine.isLongFormatMonetized(channelBefore.subscriberCount, channelBefore.watchHours))

        val nextSubs = channelBefore.subscriberCount + 1L
        val channelAfter = channelBefore.copy(
            subscriberCount = nextSubs,
            subscriberCountLabel = "${formatCompactCount(nextSubs.toInt())} subscribers",
            shortsMonetized = MonetizationEngine.isShortsMonetized(nextSubs, channelBefore.shortsViews),
            longFormatMonetized = MonetizationEngine.isLongFormatMonetized(nextSubs, channelBefore.watchHours)
        )

        assertEquals(500L, channelAfter.subscriberCount)
        assertEquals("500 subscribers", channelAfter.subscriberCountLabel)
        assertTrue(channelAfter.shortsMonetized)
        // Long-format monetization requires 1,000 subscribers + 2,000 watch hours
        assertFalse(channelAfter.longFormatMonetized)

        val longEligibleSubs = 1_000L
        assertTrue(MonetizationEngine.isLongFormatMonetized(longEligibleSubs, channelAfter.watchHours))

        val unsubCount = (channelAfter.subscriberCount - 1L).coerceAtLeast(0L)
        assertEquals(499L, unsubCount)
        assertFalse(MonetizationEngine.isShortsMonetized(unsubCount, channelAfter.shortsViews))
    }

    @Test
    fun mergedCommentsDeduplicateByIdWithRemoteAuthoritativeStateFirst() {
        val optimisticLocal = VideoComment(
            id = "c_101",
            authorName = "Alex",
            authorInitials = "AL",
            authorColorHex = 0xFFFF6600,
            text = "Smooth playback!",
            timeAgo = "Just now",
            likesCount = 0,
            isLiked = false,
            userId = "u1",
            createdAtMillis = 2000L
        )
        val remotePersisted = optimisticLocal.copy(likesCount = 3, isLiked = true)
        val catalogOlder = VideoComment(
            id = "c_seed",
            authorName = "Maya",
            authorInitials = "MA",
            authorColorHex = 0xFF2E7D9B,
            text = "Great mix",
            timeAgo = "2h ago",
            likesCount = 12,
            createdAtMillis = 1000L
        )

        val merged = (listOf(remotePersisted) + listOf(optimisticLocal, catalogOlder))
            .distinctBy { it.id }

        assertEquals(2, merged.size)
        assertEquals("c_101", merged[0].id)
        assertEquals(3, merged[0].likesCount)
        assertTrue(merged[0].isLiked)
        assertEquals("c_seed", merged[1].id)
    }

    @Test
    fun videoItemStoresRealTimeDislikesAndRemoteCommentsCount() {
        val video = VideoItem(
            id = "v1",
            title = "Studio Session",
            channel = Channel("ch1", "Creator", "@creator", "1.2K subscribers", 0xFFFF6600),
            videoUrl = "https://example.com/v.mp4",
            durationLabel = "4:20",
            viewsCountLabel = "450 views",
            timeAgoLabel = "1h ago",
            category = VideoCategory.MUSIC,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 450L,
            description = "Live session",
            baseLikesCount = 82,
            dislikesCount = 3,
            remoteCommentsCount = 14
        )
        assertEquals(82, video.baseLikesCount)
        assertEquals(3, video.dislikesCount)
        assertEquals(14, video.remoteCommentsCount)
    }
}
