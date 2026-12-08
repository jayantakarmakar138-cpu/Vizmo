package com.example

import com.example.data.VizmoLiveUpdateChecker
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RealtimeCountersAndSecurityTest {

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

        // Approved KYC payoutSettings must be read-only for creators
        assertTrue(rules.contains("existing().kycStatus != 'APPROVED'"))
    }
}
