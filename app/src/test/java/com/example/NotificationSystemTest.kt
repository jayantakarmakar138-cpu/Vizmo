package com.example

import com.example.data.FirestoreUserDevice
import com.example.data.FirestoreUserNotification
import com.example.notifications.VizmoNotificationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationSystemTest {

    @Test
    fun `topic sanitization keeps FCM valid characters and creator prefixes`() {
        assertEquals(
            "vizmo_creator_user_123_abc",
            VizmoNotificationHelper.topicForCreatorUploads("user@123/abc")
        )
        assertEquals(
            "vizmo_activity_uid_99",
            VizmoNotificationHelper.topicForCreatorActivity("uid:99")
        )
    }

    @Test
    fun `FirestoreUserNotification clamps invalid types and omits blank deep links`() {
        val uploadNotif = FirestoreUserNotification(
            notificationId = "n_up_1",
            recipientUserId = "follower_1",
            actorUserId = "creator_1",
            actorName = "Aranya Studio",
            actorColorHex = 0xFFFF6600,
            type = "UPLOAD",
            title = "Aranya Studio uploaded a new video",
            message = "Night Synth Jam",
            videoId = "vid_1",
            channelId = "creator_1",
            unread = true
        ).toCreateMap()

        assertEquals("UPLOAD", uploadNotif["type"])
        assertEquals("vid_1", uploadNotif["videoId"])
        assertEquals("creator_1", uploadNotif["channelId"])
        assertEquals(true, uploadNotif["unread"])

        val fallbackType = FirestoreUserNotification(
            notificationId = "n_bad_1",
            recipientUserId = "u1",
            actorUserId = "u2",
            actorName = "Test",
            type = "UNKNOWN_EVENT",
            title = "Interaction",
            videoId = "   ",
            channelId = null
        ).toCreateMap()

        assertEquals("UPLOAD", fallbackType["type"])
        assertFalse(fallbackType.containsKey("videoId"))
        assertFalse(fallbackType.containsKey("channelId"))
    }

    @Test
    fun `FirestoreUserDevice validates platform Android and truncated token`() {
        val device = FirestoreUserDevice(
            deviceId = "dev_1",
            userId = "u1",
            fcmToken = "token_abc1234567890",
            pushEnabled = true
        ).toCreateMap()

        assertEquals("ANDROID", device["platform"])
        assertEquals(true, device["pushEnabled"])
        assertTrue((device["fcmToken"] as String).startsWith("token_"))
    }
}
