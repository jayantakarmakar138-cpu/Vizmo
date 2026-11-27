package com.example

import com.example.ai.CommentModerationResult
import com.example.ai.VizmoSafetyModerationService
import com.example.data.FirestoreVideoComment
import com.example.data.FirestoreVideoEngagement
import com.example.data.model.formatRelativeUploadTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentsAndLiveChatTest {

    @Test
    fun firestoreVideoCommentCreateMap_matchesSecurityRulesKeysAndBounds() {
        val comment = FirestoreVideoComment(
            commentId = "  c_12345  ",
            videoId = "  vid_live_01  ",
            userId = "  user_abc  ",
            authorName = "   ",
            authorInitials = "   ",
            authorColorHex = 0xFFFF6600,
            text = "  Great live stream!  ",
            likesCount = 99L
        )
        val payload = comment.toCreateMap()
        val expectedKeys = setOf(
            "commentId",
            "videoId",
            "userId",
            "authorName",
            "authorInitials",
            "authorColorHex",
            "text",
            "likesCount",
            "createdAt",
            "updatedAt"
        )

        assertEquals(expectedKeys, payload.keys)
        assertEquals("c_12345", payload["commentId"])
        assertEquals("vid_live_01", payload["videoId"])
        assertEquals("user_abc", payload["userId"])
        assertEquals("Vizmo Viewer", payload["authorName"])
        assertEquals("VV", payload["authorInitials"])
        assertEquals("Great live stream!", payload["text"])
        assertEquals(0L, payload["likesCount"])
    }

    @Test
    fun firestoreVideoCommentCreateMap_truncatesOversizedFieldsWithinRulesLimits() {
        val longName = "A".repeat(120)
        val longInitials = "ABCDEF"
        val longText = "Hello ".repeat(300)
        val comment = FirestoreVideoComment(
            commentId = "c_long",
            videoId = "short_01",
            userId = "user_xyz",
            authorName = longName,
            authorInitials = longInitials,
            authorColorHex = 0xFFFF6600,
            text = longText
        )
        val payload = comment.toCreateMap()

        assertTrue((payload["authorName"] as String).length in 1..80)
        assertTrue((payload["authorInitials"] as String).length in 1..4)
        assertTrue((payload["text"] as String).length in 1..1000)
    }

    @Test
    fun firestoreVideoEngagementCreateMap_enforcesNonNegativeCounters() {
        val eng = FirestoreVideoEngagement(
            videoId = "vid_01",
            likesCount = -5L,
            dislikesCount = -1L,
            commentsCount = 3L
        )
        val payload = eng.toCreateMap()
        assertEquals(
            setOf("videoId", "likesCount", "dislikesCount", "commentsCount", "createdAt", "updatedAt"),
            payload.keys
        )
        assertEquals(0L, payload["likesCount"])
        assertEquals(0L, payload["dislikesCount"])
        assertEquals(3L, payload["commentsCount"])
    }

    @Test
    fun commentSafetyParser_allowsCleanAndBlocksAbusiveComments() {
        val clean = VizmoSafetyModerationService.parseCommentModerationJson(
            rawJson = """{"allowed":true,"violationCategory":"SAFE","severity":"LOW","reason":"Friendly comment"}""",
            durationMs = 120L
        )
        assertTrue(clean is CommentModerationResult.Allowed)

        val blocked = VizmoSafetyModerationService.parseCommentModerationJson(
            rawJson = """{"allowed":false,"violationCategory":"THREAT_VIOLENCE","severity":"HIGH","reason":"Contains violent threat"}""",
            durationMs = 150L
        )
        assertTrue(blocked is CommentModerationResult.Blocked)
    }

    @Test
    fun relativeTimestamp_formatsRecentCommentsCleanly() {
        val now = System.currentTimeMillis()
        assertEquals("Just now", formatRelativeUploadTime(now - 5_000L, now))
        assertEquals("5 mins ago", formatRelativeUploadTime(now - 5 * 60_000L, now))
    }
}
