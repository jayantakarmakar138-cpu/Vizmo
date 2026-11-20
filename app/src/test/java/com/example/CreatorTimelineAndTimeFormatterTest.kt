package com.example

import com.example.data.model.Channel
import com.example.data.model.CreatorMediaItem
import com.example.data.model.ShortItem
import com.example.data.model.VideoCategory
import com.example.data.model.VideoItem
import com.example.data.model.buildCreatorTimeline
import com.example.data.model.formatRelativeUploadTime
import com.example.data.model.parseRelativeAgeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatorTimelineAndTimeFormatterTest {

    private val testChannel = Channel(
        id = "creator_alice",
        name = "Alice Studio",
        handle = "@alicestudio",
        subscriberCountLabel = "1.2K subscribers",
        avatarColorHex = 0xFFFF6600L
    )

    @Test
    fun `formatRelativeUploadTime formats seconds minutes hours days and weeks`() {
        val now = 1_800_000_000_000L
        assertEquals("Just now", formatRelativeUploadTime(now - 20_000L, now))
        assertEquals("1 min ago", formatRelativeUploadTime(now - 65_000L, now))
        assertEquals("23 hours ago", formatRelativeUploadTime(now - 23 * 3_600_000L, now))
        assertEquals("2 days ago", formatRelativeUploadTime(now - 2 * 86_400_000L, now))
        assertEquals("2 weeks ago", formatRelativeUploadTime(now - 14 * 86_400_000L, now))
    }

    @Test
    fun `buildCreatorTimeline orders mixed videos and shorts strictly latest first`() {
        val now = 1_800_000_000_000L
        val olderVideo = VideoItem(
            id = "vid_old",
            title = "Older Tutorial",
            channel = testChannel,
            videoUrl = "content://media/old.mp4",
            durationLabel = "10:00",
            viewsCountLabel = "420 views",
            timeAgoLabel = "2 days ago",
            category = VideoCategory.TECH,
            viewCount = 420L,
            description = "Old",
            baseLikesCount = 10,
            isUserUploaded = true,
            ownerUid = "creator_alice",
            createdAtMillis = now - 2 * 86_400_000L
        )
        val midShort = ShortItem(
            id = "short_mid",
            title = "Behind the Scenes Reel",
            caption = "#bts",
            creator = testChannel,
            musicTrackName = "Original Audio",
            videoUrl = "content://media/mid.mp4",
            viewCount = 910L,
            timeAgoLabel = "23 hours ago",
            baseLikesCount = 45,
            commentsCount = 3,
            sharesCount = 2,
            isUserUploaded = true,
            ownerUid = "creator_alice",
            createdAtMillis = now - 23 * 3_600_000L
        )
        val newestVideo = VideoItem(
            id = "vid_new",
            title = "Brand New Launch Vlog",
            channel = testChannel,
            videoUrl = "content://media/new.mp4",
            durationLabel = "05:30",
            viewsCountLabel = "1 view",
            timeAgoLabel = "Just now",
            category = VideoCategory.VLOGS,
            viewCount = 1L,
            description = "Fresh upload",
            baseLikesCount = 1,
            isUserUploaded = true,
            ownerUid = "creator_alice",
            createdAtMillis = now - 5_000L
        )

        val timeline = buildCreatorTimeline(
            videos = listOf(olderVideo, newestVideo),
            shorts = listOf(midShort),
            formatViewsLabel = { views -> "$views views" }
        )

        assertEquals(3, timeline.size)
        assertTrue(timeline[0] is CreatorMediaItem.LongVideo)
        assertEquals("Brand New Launch Vlog", timeline[0].title)
        assertEquals("Just now", timeline[0].timeAgoLabel)

        assertTrue(timeline[1] is CreatorMediaItem.ShortClip)
        assertEquals("Behind the Scenes Reel", timeline[1].title)
        assertEquals("910 views", timeline[1].viewsCountLabel)
        assertEquals("23 hours ago", timeline[1].timeAgoLabel)

        assertTrue(timeline[2] is CreatorMediaItem.LongVideo)
        assertEquals("Older Tutorial", timeline[2].title)
        assertEquals("420 views", timeline[2].viewsCountLabel)
    }

    @Test
    fun `parseRelativeAgeMillis preserves chronological ordering`() {
        val now = 1_800_000_000_000L
        val streaming = parseRelativeAgeMillis("Streaming now", now)
        val twoHours = parseRelativeAgeMillis("2 hours ago", now)
        val twoWeeks = parseRelativeAgeMillis("2 weeks ago", now)

        assertTrue(streaming > twoHours)
        assertTrue(twoHours > twoWeeks)
    }
}
