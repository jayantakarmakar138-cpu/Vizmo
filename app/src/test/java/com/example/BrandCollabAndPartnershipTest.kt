package com.example

import com.example.data.FirestoreBrandCollab
import com.example.data.FirestoreUserNotification
import com.example.data.FirestoreVideoRecord
import com.example.data.model.BrandCollabStatus
import com.example.data.model.BrandCollabValidator
import com.example.data.model.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandCollabAndPartnershipTest {

    @Test
    fun eligibilityChecksVerifiedOrPopularThreshold() {
        val verifiedSmall = Channel(
            id = "ch_verified",
            name = "Verified Creator",
            handle = "@verified",
            subscriberCountLabel = "120 subscribers",
            avatarColorHex = 0xFFFF6B1A,
            isVerified = true,
            subscriberCount = 120L
        )
        val popularUnverified = Channel(
            id = "ch_popular",
            name = "Popular Creator",
            handle = "@popular",
            subscriberCountLabel = "500 subscribers",
            avatarColorHex = 0xFFFF6B1A,
            isVerified = false,
            subscriberCount = 500L
        )
        val newCreator = Channel(
            id = "ch_new",
            name = "New Creator",
            handle = "@new",
            subscriberCountLabel = "42 subscribers",
            avatarColorHex = 0xFFFF6B1A,
            isVerified = false,
            subscriberCount = 42L
        )

        assertTrue(BrandCollabValidator.isEligibleForBrandCollab(verifiedSmall))
        assertTrue(BrandCollabValidator.isEligibleForBrandCollab(popularUnverified))
        assertFalse(BrandCollabValidator.isEligibleForBrandCollab(newCreator))
    }

    @Test
    fun validatorRejectsMissingFieldsAndAcceptsValidSubmission() {
        assertNotNull(
            BrandCollabValidator.validateSubmission(
                brandName = "A",
                contactInfo = "brand@example.com",
                campaignBrief = "Sponsored 60s shoutout in next upload.",
                offeredBudget = "₹25,000"
            )
        )
        assertNotNull(
            BrandCollabValidator.validateSubmission(
                brandName = "Nova Audio",
                contactInfo = "hi",
                campaignBrief = "Sponsored 60s shoutout in next upload.",
                offeredBudget = "₹25,000"
            )
        )
        assertNotNull(
            BrandCollabValidator.validateSubmission(
                brandName = "Nova Audio",
                contactInfo = "partners@novaaudio.com",
                campaignBrief = "Hi",
                offeredBudget = "₹25,000"
            )
        )
        assertNotNull(
            BrandCollabValidator.validateSubmission(
                brandName = "Nova Audio",
                contactInfo = "partners@novaaudio.com",
                campaignBrief = "Sponsored 60s shoutout in next upload.",
                offeredBudget = "   "
            )
        )
        assertNull(
            BrandCollabValidator.validateSubmission(
                brandName = "Nova Audio Labs",
                contactInfo = "partners@novaaudio.com",
                campaignBrief = "60-second dedicated integration for our wireless studio mic launch.",
                offeredBudget = "₹35,000"
            )
        )
    }

    @Test
    fun statusParserFallsBackSafelyToPending() {
        assertEquals(BrandCollabStatus.ACCEPTED, BrandCollabStatus.fromFirestoreValue("accepted"))
        assertEquals(BrandCollabStatus.DECLINED, BrandCollabStatus.fromFirestoreValue("DECLINED"))
        assertEquals(BrandCollabStatus.PENDING, BrandCollabStatus.fromFirestoreValue("PENDING"))
        assertEquals(BrandCollabStatus.PENDING, BrandCollabStatus.fromFirestoreValue("UNKNOWN_STATE"))
        assertEquals(BrandCollabStatus.PENDING, BrandCollabStatus.fromFirestoreValue(null))
    }

    @Test
    fun firestoreBrandCollabCreateMapMatchesRulesSchema() {
        val doc = FirestoreBrandCollab(
            collabId = "collab_test_001",
            creatorId = "creator_123",
            creatorName = "Priya Vlogs",
            creatorHandle = "@priyavlogs",
            senderUserId = "brand_sender_999",
            senderName = "Nova Marketing",
            brandName = "Nova Audio Labs",
            contactInfo = "partners@novaaudio.com",
            campaignBrief = "Integrate our studio mic into your next tech setup video.",
            offeredBudget = "₹40,000",
            status = "ACCEPTED" // must be forced to PENDING on create
        )

        val map = doc.toCreateMap()
        val expectedKeys = setOf(
            "collabId", "creatorId", "creatorName", "creatorHandle",
            "senderUserId", "senderName", "brandName", "contactInfo",
            "campaignBrief", "offeredBudget", "status", "createdAt", "updatedAt"
        )
        assertEquals(expectedKeys, map.keys)
        assertEquals("PENDING", map["status"])
        assertFalse(map.containsKey("creatorResponseNote"))
    }

    @Test
    fun firestoreVideoRecordPersistsPaidPartnershipFieldsCleanly() {
        val sponsored = FirestoreVideoRecord(
            userId = "creator_123",
            creatorId = "creator_123",
            creatorName = "Priya Vlogs",
            creatorHandle = "@priyavlogs",
            title = "Studio Tour with Nova Mic",
            videoUrl = "https://example.com/v.mp4",
            paidPartnership = true,
            sponsorBrandName = "  Nova Audio Labs  "
        ).toCreateMap()

        assertEquals(true, sponsored["paidPartnership"])
        assertEquals("Nova Audio Labs", sponsored["sponsorBrandName"])

        val nonSponsored = FirestoreVideoRecord(
            userId = "creator_123",
            creatorId = "creator_123",
            creatorName = "Priya Vlogs",
            creatorHandle = "@priyavlogs",
            title = "Regular Daily Vlog",
            videoUrl = "https://example.com/v2.mp4",
            paidPartnership = false,
            sponsorBrandName = "Should Be Stripped"
        ).toCreateMap()

        assertEquals(false, nonSponsored["paidPartnership"])
        assertFalse(nonSponsored.containsKey("sponsorBrandName"))
    }

    @Test
    fun brandCollabNotificationTypeIsPreserved() {
        val notifMap = FirestoreUserNotification(
            notificationId = "collab_123",
            recipientUserId = "creator_123",
            actorUserId = "brand_999",
            actorName = "Nova Audio",
            type = "BRAND_COLLAB",
            title = "New Brand Collab Request",
            message = "Budget: ₹40,000"
        ).toCreateMap()

        assertEquals("BRAND_COLLAB", notifMap["type"])
    }
}
