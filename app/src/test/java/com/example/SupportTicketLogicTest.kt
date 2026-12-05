package com.example

import com.example.data.FirestoreSupportTicket
import com.example.data.SupportScreenshotStorageUploader
import com.example.data.model.SUPPORT_DESCRIPTION_MAX_CHARS
import com.example.data.model.SUPPORT_SCREENSHOT_INITIAL_JPEG_QUALITY
import com.example.data.model.SUPPORT_SCREENSHOT_MAX_BYTES
import com.example.data.model.SUPPORT_SCREENSHOT_MAX_WIDTH_PX
import com.example.data.model.SupportIssueCategory
import com.example.data.model.SupportTicketStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SupportTicketLogicTest {

    @Test
    fun supportIssueCategoriesMatchRequiredDropdownLabels() {
        val labels = SupportIssueCategory.entries.map { it.label }
        assertEquals(
            listOf(
                "App Bug / Crash",
                "Video or Short Upload Issue",
                "Monetization & Payouts",
                "Live Stream Issue",
                "Account / Profile Issue",
                "Other"
            ),
            labels
        )
        assertEquals(SupportIssueCategory.MONETIZATION_PAYOUTS, SupportIssueCategory.fromLabel("Monetization & Payouts"))
        assertEquals(SupportIssueCategory.OTHER, SupportIssueCategory.fromLabel("unknown_value"))
    }

    @Test
    fun supportTicketStatusMapsOpenInProgressAndResolved() {
        assertEquals(SupportTicketStatus.OPEN, SupportTicketStatus.fromValue("open"))
        assertEquals(SupportTicketStatus.IN_PROGRESS, SupportTicketStatus.fromValue("in_progress"))
        assertEquals(SupportTicketStatus.RESOLVED, SupportTicketStatus.fromValue("resolved"))
        assertEquals("Open", SupportTicketStatus.OPEN.displayLabel)
        assertEquals("In Progress", SupportTicketStatus.IN_PROGRESS.displayLabel)
        assertEquals("Resolved", SupportTicketStatus.RESOLVED.displayLabel)
    }

    @Test
    fun screenshotOptimizationConstraintsAndStoragePathAreExact() {
        assertEquals(720, SUPPORT_SCREENSHOT_MAX_WIDTH_PX)
        assertEquals(60, SUPPORT_SCREENSHOT_INITIAL_JPEG_QUALITY)
        assertEquals(200 * 1024, SUPPORT_SCREENSHOT_MAX_BYTES)
        assertEquals(
            "support_tickets/user_123/ticket_abc.jpg",
            SupportScreenshotStorageUploader.buildStoragePath("user_123", "ticket_abc")
        )

        // Downscales width > 720 preserving aspect ratio
        val (w1, h1) = SupportScreenshotStorageUploader.computeTargetDimensions(1440, 2880)
        assertEquals(720, w1)
        assertEquals(1440, h1)

        // Preserves width <= 720 without upscaling
        val (w2, h2) = SupportScreenshotStorageUploader.computeTargetDimensions(540, 960)
        assertEquals(540, w2)
        assertEquals(960, h2)
    }

    @Test
    fun firestoreSupportTicketCreateMapMatchesSecurityRuleContract() {
        val longBengaliText = "সমস্যা ".repeat(200) // > 1000 chars
        val record = FirestoreSupportTicket(
            ticketId = "ticket_001",
            userId = "uid_sonali",
            userName = "Sonali Kitchen",
            userHandle = "sonalikitchen",
            userEmail = "sonali@example.com",
            category = "Video or Short Upload Issue",
            description = longBengaliText,
            screenshotUrl = "https://example.com/screen.jpg",
            storagePath = "support_tickets/uid_sonali/ticket_001.jpg",
            deviceInfo = "Vizmo v1.0 (1) • Android 14",
            status = "resolved", // Must be forced to "open" on create
            adminReply = "spoofed" // Must be forced to "" on create
        )

        val map = record.toCreateMap()
        assertEquals("ticket_001", map["ticketId"])
        assertEquals("uid_sonali", map["userId"])
        assertEquals("@sonalikitchen", map["userHandle"])
        assertEquals("Video or Short Upload Issue", map["category"])
        assertEquals("open", map["status"])
        assertEquals("", map["adminReply"])
        assertTrue((map["description"] as String).length <= SUPPORT_DESCRIPTION_MAX_CHARS)
        assertTrue(map.containsKey("createdAt"))
        assertTrue(map.containsKey("updatedAt"))
        assertFalse(map.containsKey("id"))
    }
}
