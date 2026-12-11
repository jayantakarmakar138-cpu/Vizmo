package com.example

import com.example.data.VizmoLiveUpdateChecker
import com.example.data.VizmoSecurityGuard
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class RealtimeCountersAndSecurityTest {

    @Before
    fun resetGuardBuckets() {
        VizmoSecurityGuard.resetRateLimitsForTest()
    }

    @Test
    fun otaVersionComparisonDetectsNewerSemanticVersionsOnly() {
        assertTrue(VizmoLiveUpdateChecker.isNewerVersion("1.1.0", "1.0.0"))
        assertTrue(VizmoLiveUpdateChecker.isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(VizmoLiveUpdateChecker.isNewerVersion("v1.0.2", "1.0.1"))
        assertFalse(VizmoLiveUpdateChecker.isNewerVersion("1.0.0", "1.0.0"))
        assertFalse(VizmoLiveUpdateChecker.isNewerVersion("1.0.0", "1.2.0"))
        assertFalse(VizmoLiveUpdateChecker.isNewerVersion("", "1.0.0"))
    }

    @Test
    fun otaManifestUrlRejectsUnsafeOrLocalSchemes() {
        assertTrue(VizmoLiveUpdateChecker.isSafeManifestUrl("https://vizmo.example.com/version.json"))
        assertFalse(VizmoLiveUpdateChecker.isSafeManifestUrl("http://vizmo.example.com/version.json"))
        assertFalse(VizmoLiveUpdateChecker.isSafeManifestUrl("file:///sdcard/evil.dex"))
        assertFalse(VizmoLiveUpdateChecker.isSafeManifestUrl("javascript:alert(1)"))
        assertFalse(VizmoLiveUpdateChecker.isSafeManifestUrl("https://localhost/version.json"))
        assertFalse(VizmoLiveUpdateChecker.isSafeManifestUrl("https://127.0.0.1/version.json"))
        assertFalse(VizmoLiveUpdateChecker.isSafeManifestUrl("https://192.168.1.10/version.json"))
    }

    @Test
    fun securityGuardBlocksSelfAdImpressionsInflatedRevenueAndTamperedSplits() {
        // Valid non-owner Shorts impression (70/30 split) passes
        val valid = VizmoSecurityGuard.validateAdImpressionEvent(
            viewerUserId = "viewer_bob",
            creatorId = "creator_alice",
            videoId = "short_101",
            formatType = "SHORTS",
            beneficiary = "CREATOR_PARTNER",
            grossRevenueUsd = 0.02,
            creatorRevenueUsd = 0.014,
            platformRevenueUsd = 0.006,
            impressionsCount = 1
        )
        assertTrue(valid is VizmoSecurityGuard.ValidationResult.Valid)

        // Self-impression farming blocked
        val selfImpression = VizmoSecurityGuard.validateAdImpressionEvent(
            viewerUserId = "creator_alice",
            creatorId = "creator_alice",
            videoId = "short_101",
            formatType = "SHORTS",
            beneficiary = "CREATOR_PARTNER",
            grossRevenueUsd = 0.02,
            creatorRevenueUsd = 0.014,
            platformRevenueUsd = 0.006,
            impressionsCount = 1
        )
        assertTrue(selfImpression is VizmoSecurityGuard.ValidationResult.Rejected)

        // Inflated gross revenue above $0.50 cap blocked
        val inflated = VizmoSecurityGuard.validateAdImpressionEvent(
            viewerUserId = "viewer_bob",
            creatorId = "creator_alice",
            videoId = "short_101",
            formatType = "SHORTS",
            beneficiary = "CREATOR_PARTNER",
            grossRevenueUsd = 4.99,
            creatorRevenueUsd = 3.493,
            platformRevenueUsd = 1.497,
            impressionsCount = 1
        )
        assertTrue(inflated is VizmoSecurityGuard.ValidationResult.Rejected)

        // Tampered split (claiming 100% creator share on Shorts) blocked
        val tamperedSplit = VizmoSecurityGuard.validateAdImpressionEvent(
            viewerUserId = "viewer_bob",
            creatorId = "creator_alice",
            videoId = "short_101",
            formatType = "SHORTS",
            beneficiary = "CREATOR_PARTNER",
            grossRevenueUsd = 0.02,
            creatorRevenueUsd = 0.02,
            platformRevenueUsd = 0.0,
            impressionsCount = 1
        )
        assertTrue(tamperedSplit is VizmoSecurityGuard.ValidationResult.Rejected)

        // Batch impression count > 1 blocked
        val batchSpoof = VizmoSecurityGuard.validateAdImpressionEvent(
            viewerUserId = "viewer_bob",
            creatorId = "creator_alice",
            videoId = "short_101",
            formatType = "SHORTS",
            beneficiary = "CREATOR_PARTNER",
            grossRevenueUsd = 0.02,
            creatorRevenueUsd = 0.014,
            platformRevenueUsd = 0.006,
            impressionsCount = 5
        )
        assertTrue(batchSpoof is VizmoSecurityGuard.ValidationResult.Rejected)
    }

    @Test
    fun securityGuardEnforcesSlidingWindowRateLimits() {
        val t0 = 1_000_000L
        assertTrue(
            VizmoSecurityGuard.checkAdImpressionRateLimit("bob", "vid_1", t0)
                is VizmoSecurityGuard.ValidationResult.Valid
        )
        // Immediate burst within 5-second cooldown rejected
        assertTrue(
            VizmoSecurityGuard.checkAdImpressionRateLimit("bob", "vid_1", t0 + 1_500L)
                is VizmoSecurityGuard.ValidationResult.Rejected
        )
        // After cooldown passes, succeeds
        assertTrue(
            VizmoSecurityGuard.checkAdImpressionRateLimit("bob", "vid_1", t0 + 6_000L)
                is VizmoSecurityGuard.ValidationResult.Valid
        )

        // Withdrawal cooldown (60 seconds)
        assertTrue(
            VizmoSecurityGuard.checkWithdrawalRateLimit("alice", t0)
                is VizmoSecurityGuard.ValidationResult.Valid
        )
        assertTrue(
            VizmoSecurityGuard.checkWithdrawalRateLimit("alice", t0 + 15_000L)
                is VizmoSecurityGuard.ValidationResult.Rejected
        )
    }

    @Test
    fun securityGuardValidatesWithdrawalsAndPayoutDetails() {
        // Unverified KYC blocked
        val unverified = VizmoSecurityGuard.validateWithdrawalRequest(
            requestedAmountUsd = 75.0,
            requestedAmountInr = null,
            payoutStream = "ad_revenue",
            verifiedServerBalanceUsd = 100.0,
            verifiedServerBalanceInr = null,
            verifiedPayoutStatus = "pending"
        )
        assertTrue(unverified is VizmoSecurityGuard.ValidationResult.Rejected)

        // Request exceeding server-verified balance blocked
        val overBalance = VizmoSecurityGuard.validateWithdrawalRequest(
            requestedAmountUsd = 120.0,
            requestedAmountInr = null,
            payoutStream = "ad_revenue",
            verifiedServerBalanceUsd = 80.0,
            verifiedServerBalanceInr = null,
            verifiedPayoutStatus = "verified"
        )
        assertTrue(overBalance is VizmoSecurityGuard.ValidationResult.Rejected)

        // Valid verified withdrawal within server balance allowed
        val validWithdrawal = VizmoSecurityGuard.validateWithdrawalRequest(
            requestedAmountUsd = 75.0,
            requestedAmountInr = null,
            payoutStream = "ad_revenue",
            verifiedServerBalanceUsd = 80.0,
            verifiedServerBalanceInr = null,
            verifiedPayoutStatus = "verified"
        )
        assertTrue(validWithdrawal is VizmoSecurityGuard.ValidationResult.Valid)

        // UPI ID & Bank/IFSC/PAN validation
        assertTrue(VizmoSecurityGuard.isValidUpiId("sonali.creator@okhdfcbank"))
        assertFalse(VizmoSecurityGuard.isValidUpiId("not-a-upi-id"))
        assertFalse(VizmoSecurityGuard.isValidUpiId("<script>@upi"))
        assertTrue(
            VizmoSecurityGuard.validatePayoutDetails(
                accountHolderName = "Sonali Karmakar",
                bankName = "State Bank of India",
                accountNumber = "123456789012",
                ifscCode = "SBIN0001234",
                panNumber = "ABCDE1234F",
                upiId = "sonali@sbi"
            ) is VizmoSecurityGuard.ValidationResult.Valid
        )
        assertTrue(
            VizmoSecurityGuard.validatePayoutDetails(
                accountHolderName = "Sonali Karmakar",
                bankName = "State Bank of India",
                accountNumber = "123456789012",
                ifscCode = "SBIN0001234",
                panNumber = "ABCDE1234F",
                upiId = "bad@@upi"
            ) is VizmoSecurityGuard.ValidationResult.Rejected
        )
    }

    @Test
    fun buildGradleExcludesPrivateServerSecretsFromClientBuildConfig() {
        val gradleFile = listOf(
            File("app/build.gradle.kts"),
            File("build.gradle.kts")
        ).firstOrNull { it.exists() && it.readText().contains("secrets {") }
        assertTrue("app/build.gradle.kts must exist", gradleFile != null)
        val content = gradleFile!!.readText()
        assertTrue(content.contains("ignoreList.add(\"RAZORPAY_KEY_SECRET\")"))
        assertTrue(content.contains("ignoreList.add(\"BUNNY_STREAM_API_KEY\")"))
        assertTrue(content.contains("ignoreList.add(\"BUNNY_STORAGE_API_KEY\")"))
        assertTrue(content.contains("ignoreList.add(\"CLOUDFLARE_STREAM_API_TOKEN\")"))
    }

    @Test
    fun firestoreRulesLockFinancialCollectionsAndPreventSelfInflation() {
        val rulesFile = listOf(
            File("firestore.rules"),
            File("../firestore.rules")
        ).firstOrNull { it.exists() }
        assertTrue("firestore.rules must exist at workspace root", rulesFile != null)
        val rules = rulesFile!!.readText()

        // Financial collections locked strictly to Master Admin for writes
        assertTrue(rules.contains("match /app_config/{docId}"))
        assertTrue(rules.contains("allow create, update, delete: if isMasterAdmin() && isValidId(docId);"))

        // Payout requests and transactions must never allow client-side creation by regular creators
        assertFalse(rules.contains("incoming().status in ['pending', 'PENDING', 'AUTO_COMPLETED']"))

        // Comment deletion strictly enforced to comment author or Master Admin
        assertTrue(rules.contains("(existing().userId == request.auth.uid || isMasterAdmin())"))

        // Channel stats must block creator self-subscription inflation
        assertTrue(rules.contains("(channelId != request.auth.uid || isMasterAdmin())"))

        // Videos and shorts must block owners from modifying viewCount/watchSeconds/baseLikesCount
        assertTrue(rules.contains("'viewCount', 'watchSeconds', 'baseLikesCount'"))

        // Approved KYC payoutSettings and kyc_requests must be read-only for creators
        assertTrue(rules.contains("existing().kycStatus != 'APPROVED'"))
        assertTrue(rules.contains("!(existing().status in ['approved', 'APPROVED'])"))

        // Hardened creator payout vaults, UPI validation, anti-self-farming, and server-clock rate limits
        assertTrue(rules.contains("function isValidUpiId(upi)"))
        assertTrue(rules.contains("match /payout_details/{docId}"))
        assertTrue(rules.contains("match /creator_payout_details/{userId}"))
        assertTrue(rules.contains("match /rate_limits/{actionKey}"))
        assertTrue(rules.contains("(incoming().creatorId != request.auth.uid || isMasterAdmin())"))
    }
}

