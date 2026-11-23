package com.example

import com.example.data.FirestoreChannelStat
import com.example.data.FirestoreUserNotification
import com.example.data.VizmoFirestoreCollections
import com.example.data.VizmoShareFormatter
import com.example.ui.DeleteMediaTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VizmoCoreFeaturesTest {

    @Test
    fun shareFormatter_buildsLongVideoShortAndChannelUrlsAndPayloads() {
        val (videoSubject, videoBody) = VizmoShareFormatter.buildMediaSharePayload(
            title = "Himalayan Sunrise 4K",
            mediaId = "vid_101",
            isShort = false,
            creatorName = "Aarav Studio"
        )
        assertTrue(videoSubject.contains("Himalayan Sunrise 4K"))
        assertTrue(videoBody.contains("https://vizmo.app/watch/vid_101"))
        assertTrue(videoBody.contains("Aarav Studio"))

        val (shortSubject, shortBody) = VizmoShareFormatter.buildMediaSharePayload(
            title = "Quick Chai Trick",
            mediaId = "short_55",
            isShort = true,
            creatorName = "Neha Clips"
        )
        assertTrue(shortSubject.contains("Vizmo Short"))
        assertTrue(shortBody.contains("https://vizmo.app/shorts/short_55"))
        assertTrue(shortBody.contains("Neha Clips"))

        val (channelSubject, channelBody) = VizmoShareFormatter.buildChannelSharePayload(
            channelName = "TechPulse India",
            handle = "@techpulse",
            channelId = "uid_creator_9"
        )
        assertEquals("TechPulse India on Vizmo", channelSubject)
        assertTrue(channelBody.contains("(@techpulse)"))
        assertTrue(channelBody.contains("https://vizmo.app/channel/uid_creator_9"))
    }

    @Test
    fun notificationsPayload_containsAllRequiredFieldsForLikeAndComment() {
        assertEquals("notifications", VizmoFirestoreCollections.NOTIFICATIONS)

        val likeMap = FirestoreUserNotification(
            notificationId = "like_vid1_bob_1700000",
            recipientUserId = "alice_uid",
            actorUserId = "bob_uid",
            actorName = "Bob Viewer",
            actorColorHex = 0xFFFF6600,
            type = "LIKE",
            title = "Bob Viewer liked your video",
            message = "Street Food Tour",
            videoId = "vid1",
            channelId = "alice_uid",
            unread = true
        ).toCreateMap()

        assertEquals("LIKE", likeMap["type"])
        assertEquals("alice_uid", likeMap["recipientUserId"])
        assertEquals("bob_uid", likeMap["actorUserId"])
        assertEquals(true, likeMap["unread"])
        assertEquals("vid1", likeMap["videoId"])
        assertTrue(likeMap.containsKey("createdAt"))
        assertTrue(likeMap.containsKey("updatedAt"))

        val commentMap = FirestoreUserNotification(
            notificationId = "cmt_sc_123",
            recipientUserId = "alice_uid",
            actorUserId = "bob_uid",
            actorName = "Bob Viewer",
            actorColorHex = 0xFFFF6600,
            type = "COMMENT",
            title = "Bob Viewer commented on your Short",
            message = "Loved this Short!",
            videoId = "short_99",
            channelId = "alice_uid",
            unread = true
        ).toCreateMap()

        assertEquals("COMMENT", commentMap["type"])
        assertEquals("short_99", commentMap["videoId"])
        assertEquals("Loved this Short!", commentMap["message"])
    }

    @Test
    fun deleteMediaTarget_andChannelStatsCoerceSafely() {
        val videoTarget = DeleteMediaTarget(id = "vid_del_1", title = "Old Draft", isShort = false)
        val shortTarget = DeleteMediaTarget(id = "short_del_2", title = "Test Reel", isShort = true)
        assertFalse(videoTarget.isShort)
        assertTrue(shortTarget.isShort)

        val statsMap = FirestoreChannelStat(
            channelId = "creator_1",
            subscriberCount = -5L
        ).toCreateMap()
        assertEquals("creator_1", statsMap["channelId"])
        assertEquals(0L, statsMap["subscriberCount"])
    }
}
