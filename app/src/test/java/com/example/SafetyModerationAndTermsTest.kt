package com.example

import com.example.ai.CommentModerationResult
import com.example.ai.UploadModerationDecision
import com.example.ai.UploadModerationResult
import com.example.ai.UploadViolationCategory
import com.example.ai.VizmoSafetyModerationService
import com.example.data.ChannelMonetizationTier
import com.example.data.FirestoreFlaggedComment
import com.example.data.FirestoreMonetizationApplication
import com.example.data.MonetizationEngine
import com.example.data.MonetizationFormValidator
import com.example.data.MonetizationSetupFormInput
import com.example.data.model.MonetizationSetupStatus
import com.example.data.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyModerationAndTermsTest {

    @Test
    fun parseUploadModerationJson_approvesSafeOriginalContent() {
        val raw = """{"decision":"approved","violationCategory":"NONE","confidence":0.97,"reason":"Original travel vlog."}"""
        val result = VizmoSafetyModerationService.parseUploadModerationJson(raw, 1200L)
        assertTrue(result is UploadModerationResult.Approved)
        assertEquals(1200L, (result as UploadModerationResult.Approved).durationMs)
    }

    @Test
    fun parseUploadModerationJson_blocksPolicyAndCopyrightViolations() {
        val childSafety = VizmoSafetyModerationService.parseUploadModerationJson(
            """{"decision":"blocked_policy_violation","violationCategory":"CHILD_SAFETY","confidence":0.99,"reason":"Child safety risk detected."}""",
            850L
        )
        assertTrue(childSafety is UploadModerationResult.Blocked)
        val blockedChild = childSafety as UploadModerationResult.Blocked
        assertEquals(UploadModerationDecision.BLOCKED_POLICY_VIOLATION, blockedChild.decision)
        assertEquals(UploadViolationCategory.CHILD_SAFETY, blockedChild.violationCategory)

        val copyright = VizmoSafetyModerationService.parseUploadModerationJson(
            """{"decision":"copyright_violation","violationCategory":"COPYRIGHT","confidence":0.94,"reason":"Re-uploaded copyrighted movie clip."}""",
            920L
        )
        assertTrue(copyright is UploadModerationResult.Blocked)
        val blockedCopy = copyright as UploadModerationResult.Blocked
        assertEquals(UploadModerationDecision.COPYRIGHT_VIOLATION, blockedCopy.decision)
        assertEquals(UploadViolationCategory.COPYRIGHT, blockedCopy.violationCategory)
    }

    @Test
    fun parseCommentModerationJson_allowsSafeAndBlocksAbusiveOrThreats() {
        val safe = VizmoSafetyModerationService.parseCommentModerationJson(
            """{"allowed":true,"violationCategory":"SAFE","severity":"LOW","reason":"Respectful feedback."}""",
            410L
        )
        assertTrue(safe is CommentModerationResult.Allowed)

        val threat = VizmoSafetyModerationService.parseCommentModerationJson(
            """{"allowed":false,"violationCategory":"THREAT_VIOLENCE","severity":"CRITICAL","reason":"Contains direct threat of harm."}""",
            430L
        )
        assertTrue(threat is CommentModerationResult.Blocked)
        val blocked = threat as CommentModerationResult.Blocked
        assertEquals("THREAT_VIOLENCE", blocked.violationCategory)
        assertEquals("CRITICAL", blocked.severity)
    }

    @Test
    fun monetizationFormValidator_requiresTermsCheckboxAndAddressProof() {
        val baseInput = MonetizationSetupFormInput(
            accountHolderName = "Sonali Karmakar",
            bankName = "State Bank of India",
            accountNumber = "123456789012",
            confirmAccountNumber = "123456789012",
            ifscCode = "SBIN0001234",
            panNumber = "ABCDE1234F",
            streetAddress = "14B Park Street, Sector 5",
            cityDistrict = "Kolkata",
            state = "West Bengal",
            pinCode = "700016",
            contactPhone = "9876543210",
            addressProofType = "Aadhaar Card",
            addressProofNumber = "",
            termsAccepted = false
        )

        val invalidResult = MonetizationFormValidator.validate(baseInput)
        assertFalse(invalidResult.isValid)
        assertNotNull(invalidResult.addressProofNumberError)
        assertNotNull(invalidResult.termsAcceptedError)

        val validResult = MonetizationFormValidator.validate(
            baseInput.copy(
                addressProofNumber = "AADHAAR-4422-8811",
                termsAccepted = true
            )
        )
        assertTrue(validResult.isValid)
    }

    @Test
    fun monetizationEngine_revokesMonetizationWhenThreeStrikesOrSuspended() {
        val activeCreator = UserProfile(
            name = "Vizmo Partner",
            handle = "@partner",
            subscriberCount = 1500L,
            totalViews = 250_000L,
            shortsViews = 150_000L,
            watchHours = 2500.0,
            shortsMonetized = true,
            longFormatMonetized = true,
            monetizationSetupStatus = MonetizationSetupStatus.APPROVED,
            strikeCount = 0,
            monetizationEnabled = true,
            accountSuspended = false
        )
        assertTrue(MonetizationEngine.isAnyFormatMonetized(activeCreator))
        assertEquals(ChannelMonetizationTier.BOTH_ACTIVE, MonetizationEngine.resolveTier(activeCreator))

        val suspendedCreator = activeCreator.copy(
            strikeCount = 3,
            monetizationEnabled = false,
            accountSuspended = true
        )
        assertTrue(MonetizationEngine.isMonetizationRevokedByStrikes(suspendedCreator))
        assertFalse(MonetizationEngine.isAnyFormatMonetized(suspendedCreator))
        assertEquals(ChannelMonetizationTier.IN_PROGRESS, MonetizationEngine.resolveTier(suspendedCreator))
    }

    @Test
    fun firestoreModerationAndMonetizationPayloads_includeRequiredFields() {
        val flagged = FirestoreFlaggedComment(
            flagId = "flag_1",
            videoId = "vid_123",
            mediaType = "SHORT",
            authorUserId = "uid_99",
            authorName = "Test Viewer",
            commentText = "Abusive sample",
            violationCategory = "ABUSIVE_LANGUAGE",
            severity = "HIGH",
            reason = "Abusive language detected"
        ).toCreateMap()
        assertEquals("BLOCKED", flagged["status"])
        assertEquals("SHORT", flagged["mediaType"])
        assertEquals("ABUSIVE_LANGUAGE", flagged["violationCategory"])

        val appMap = FirestoreMonetizationApplication(
            applicationId = "uid_99",
            userId = "uid_99",
            creatorId = "uid_99",
            creatorName = "Sonali Karmakar",
            creatorHandle = "@sonali",
            accountHolderName = "Sonali Karmakar",
            bankName = "State Bank of India",
            maskedAccountNumber = "XXXXXXXX9012",
            ifscCode = "SBIN0001234",
            panNumber = "ABCDE1234F",
            streetAddress = "14B Park Street",
            cityDistrict = "Kolkata",
            state = "West Bengal",
            pinCode = "700016",
            contactPhone = "9876543210",
            addressProofType = "Voter ID",
            addressProofNumber = "WB/01/123456",
            termsAccepted = true
        ).toCreateMap()
        assertEquals(true, appMap["termsAccepted"])
        assertNotNull(appMap["termsAcceptedAt"])
        assertEquals("Voter ID", appMap["addressProofType"])
        assertEquals("WB/01/123456", appMap["addressProofNumber"])
    }
}
