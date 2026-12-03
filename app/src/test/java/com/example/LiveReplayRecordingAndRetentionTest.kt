package com.example

import com.example.data.LiveReplayStorageAndDownloadManager
import com.example.data.model.Channel
import com.example.data.model.VideoCategory
import com.example.data.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveReplayRecordingAndRetentionTest {

    @Test
    fun isPlayableLiveReplayUrl_acceptsRealUrlsAndRejectsPlaceholdersAndDemoFallback() {
        assertTrue(
            LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(
                "https://firebasestorage.googleapis.com/v0/b/vizmo-fa12f.appspot.com/o/live_replays%2Fuid1%2Flive1.mp4?alt=media"
            )
        )
        assertTrue(
            LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(
                "https://firebasestorage.googleapis.com/v0/b/vizmo-fa12f.appspot.com/o/live_replays%2Fuid1%2Flive1.webm?alt=media"
            )
        )
        assertTrue(
            LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(
                "file:///data/user/0/com.aistudio.vizmo/files/live_replays/live_123.mp4"
            )
        )

        assertFalse(LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(""))
        assertFalse(LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl("   "))
        assertFalse(LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl("vizmo://live-stream/live_1"))
        assertFalse(LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl("vizmo://live-replay-expired/live_1"))
        assertFalse(
            LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(
                "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny_320x180.mp4"
            )
        )
    }

    @Test
    fun storagePaths_followUserIdAndLiveIdConventionAndDeriveThumbnailPath() {
        val mp4Path = LiveReplayStorageAndDownloadManager.buildLiveReplayStoragePath("user_42", "live_99")
        assertEquals("live_replays/user_42/live_99.mp4", mp4Path)

        val webmPath = LiveReplayStorageAndDownloadManager.buildLiveReplayStoragePath("user_42", "live_99", "webm")
        assertEquals("live_replays/user_42/live_99.webm", webmPath)

        val thumbPath = LiveReplayStorageAndDownloadManager.buildLiveReplayThumbnailStoragePath("user_42", "live_99")
        assertEquals("live_replays/user_42/live_99_thumb.jpg", thumbPath)

        assertEquals(thumbPath, LiveReplayStorageAndDownloadManager.deriveThumbnailStoragePathFromVideoPath(mp4Path))
        assertEquals(thumbPath, LiveReplayStorageAndDownloadManager.deriveThumbnailStoragePathFromVideoPath(webmPath))
    }

    @Test
    fun buildDownloadFileName_preservesRequestedExtension() {
        val mp4Name = LiveReplayStorageAndDownloadManager.buildDownloadFileName("Sunset Live!", 1_700_000_000_000L, "mp4")
        assertTrue(mp4Name.endsWith(".mp4"))
        assertTrue(mp4Name.startsWith("Vizmo_Live_Replay_Sunset_Live_"))

        val webmName = LiveReplayStorageAndDownloadManager.buildDownloadFileName("Studio Jam", 1_700_000_000_000L, "webm")
        assertTrue(webmName.endsWith(".webm"))
        assertTrue(webmName.startsWith("Vizmo_Live_Replay_Studio_Jam_"))
    }

    @Test
    fun liveReplayExpiration_respectsSevenDayWindowAndExpiredFlag() {
        val channel = Channel(
            id = "ch_1",
            name = "Creator",
            handle = "@creator",
            subscriberCountLabel = "10K",
            avatarColorHex = 0xFFFF6D00
        )
        val now = 1_700_000_000_000L
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L

        val activeReplay = VideoItem(
            id = "v_live_1",
            title = "Live Session",
            description = "Recorded live",
            channel = channel,
            viewsCountLabel = "120 views",
            timeAgoLabel = "Just now",
            durationLabel = "12:00",
            category = VideoCategory.LIVE,
            baseLikesCount = 5,
            videoUrl = "https://firebasestorage.googleapis.com/v0/b/vizmo/o/live_replays%2Fu1%2Fv_live_1.mp4?alt=media",
            fallbackStreamUrl = "https://firebasestorage.googleapis.com/v0/b/vizmo/o/live_replays%2Fu1%2Fv_live_1.mp4?alt=media",
            isLive = false,
            isLiveReplay = true,
            expiresAtMillis = now + sevenDaysMs
        )
        assertFalse(activeReplay.isExpiredLiveReplay(nowMillis = now))
        assertTrue(activeReplay.isExpiredLiveReplay(nowMillis = now + sevenDaysMs + 1_000L))
        assertTrue(activeReplay.copy(liveReplayExpired = true).isExpiredLiveReplay(nowMillis = now))
    }
}
