package com.example

import com.example.ads.VizmoAdConfig
import com.example.data.ChannelMonetizationTier
import com.example.data.MonetizationEngine
import com.example.data.MonetizationFormValidator
import com.example.data.MonetizationSetupFormInput
import com.example.data.RevenueBeneficiary
import com.example.data.VizmoAdFormat
import com.example.data.VizmoAdSurface
import com.example.data.model.Channel
import com.example.data.model.MonetizationSetupStatus
import com.example.data.model.UserProfile
import com.example.data.model.VideoFormatType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonetizationEngineTest {

    @Test
    fun shortsCriteriaAlone_activatesShortsMonetizationImmediately() {
        val shortsCreator = Channel(
            id = "ch_shorts_only",
            name = "Shorts Creator",
            handle = "@shortsonly",
            subscriberCountLabel = "500 subscribers",
            avatarColorHex = 0xFFFF6600,
            subscriberCount = 500L,
            totalViews = 100_400L,
            shortsViews = 100_000L,
            watchHours = 120.0
        )

        assertTrue(MonetizationEngine.isShortsMonetized(shortsCreator.subscriberCount, shortsCreator.shortsViews))
        assertFalse(MonetizationEngine.isLongFormatMonetized(shortsCreator.subscriberCount, shortsCreator.watchHours))
        assertEquals(ChannelMonetizationTier.SHORTS_ONLY, MonetizationEngine.resolveTier(shortsCreator))

        // Shorts >= 500 views immediately earn CREATOR_PARTNER revenue
        assertEquals(
            RevenueBeneficiary.CREATOR_PARTNER,
            MonetizationEngine.evaluateRevenueBeneficiary(shortsCreator, VideoFormatType.SHORTS, 500L)
        )
        // Long-format >= 200 views still runs PLATFORM_ADMOB until 2,000 watch-hours
        assertEquals(
            RevenueBeneficiary.PLATFORM_ADMOB,
            MonetizationEngine.evaluateRevenueBeneficiary(shortsCreator, VideoFormatType.LONG_FORMAT, 250L)
        )

        val profile = UserProfile(
            uid = "u1",
            subscriberCount = 500L,
            totalViews = 100_400L,
            shortsViews = 100_000L,
            watchHours = 120.0,
            monetizationSetupStatus = MonetizationSetupStatus.APPROVED
        )
        assertTrue(MonetizationEngine.estimateCreatorEarningsUsd(profile) > 0.0)
    }

    @Test
    fun longFormatCriteriaAlone_activatesAt1000SubscribersAnd2000WatchHours() {
        // 500–999 subscribers + 2,000 watch hours is NOT enough for Long-Format (requires 1,000 subs)
        assertFalse(MonetizationEngine.isLongFormatMonetized(500L, 2_000.0))
        assertFalse(MonetizationEngine.isLongFormatMonetized(999L, 2_500.0))

        val longCreator = Channel(
            id = "ch_long_only",
            name = "Long Creator",
            handle = "@longonly",
            subscriberCountLabel = "1K subscribers",
            avatarColorHex = 0xFFFF6600,
            subscriberCount = 1_000L,
            totalViews = 65_000L,
            shortsViews = 4_000L,
            watchHours = 2_000.0
        )

        assertFalse(MonetizationEngine.isShortsMonetized(longCreator.subscriberCount, longCreator.shortsViews))
        assertTrue(MonetizationEngine.isLongFormatMonetized(longCreator.subscriberCount, longCreator.watchHours))
        assertEquals(ChannelMonetizationTier.LONG_FORMAT_ONLY, MonetizationEngine.resolveTier(longCreator))

        // Long-format >= 200 views immediately earn CREATOR_PARTNER revenue
        assertEquals(
            RevenueBeneficiary.CREATOR_PARTNER,
            MonetizationEngine.evaluateRevenueBeneficiary(longCreator, VideoFormatType.LONG_FORMAT, 200L)
        )
        // Shorts >= 500 views still runs PLATFORM_ADMOB until 100k views
        assertEquals(
            RevenueBeneficiary.PLATFORM_ADMOB,
            MonetizationEngine.evaluateRevenueBeneficiary(longCreator, VideoFormatType.SHORTS, 600L)
        )

        val profile = UserProfile(
            uid = "u2",
            subscriberCount = 1_000L,
            totalViews = 65_000L,
            shortsViews = 4_000L,
            watchHours = 2_000.0
        )
        assertTrue(MonetizationEngine.estimateCreatorEarningsUsd(profile) > 0.0)
    }

    @Test
    fun secondFormatActivatesAutomaticallyWhenCriteriaMetLater() {
        val progressedCreator = Channel(
            id = "ch_both",
            name = "Dual Creator",
            handle = "@dualcreator",
            subscriberCountLabel = "1.2K subscribers",
            avatarColorHex = 0xFFFF6600,
            subscriberCount = 1_200L,
            totalViews = 210_000L,
            shortsViews = 100_000L,
            watchHours = 2_000.0
        )

        assertEquals(ChannelMonetizationTier.BOTH_ACTIVE, MonetizationEngine.resolveTier(progressedCreator))
        assertEquals(
            RevenueBeneficiary.CREATOR_PARTNER,
            MonetizationEngine.evaluateRevenueBeneficiary(progressedCreator, VideoFormatType.SHORTS, 500L)
        )
        assertEquals(
            RevenueBeneficiary.CREATOR_PARTNER,
            MonetizationEngine.evaluateRevenueBeneficiary(progressedCreator, VideoFormatType.LONG_FORMAT, 200L)
        )
        assertEquals(
            RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD,
            MonetizationEngine.evaluateRevenueBeneficiary(progressedCreator, VideoFormatType.SHORTS, 499L)
        )
        assertEquals(
            RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD,
            MonetizationEngine.evaluateRevenueBeneficiary(progressedCreator, VideoFormatType.LONG_FORMAT, 199L)
        )
    }

    @Test
    fun revenueSplit_enforces70_30Shorts_65_35Long_and100PercentPlatformPreMonetization() {
        val shortsOnlyCreator = Channel(
            id = "ch_split_shorts",
            name = "Shorts Split",
            handle = "@shortssplit",
            subscriberCountLabel = "600 subscribers",
            avatarColorHex = 0xFFFF6600,
            subscriberCount = 600L,
            totalViews = 120_000L,
            shortsViews = 110_000L,
            watchHours = 250.0
        )
        // Monetized Shorts -> 70% Creator / 30% Platform
        val shortsSplit = MonetizationEngine.resolveRevenueSplit(
            creator = shortsOnlyCreator,
            formatType = VideoFormatType.SHORTS,
            viewCount = 1200L,
            grossRevenueUsd = 1.00
        )
        assertEquals(RevenueBeneficiary.CREATOR_PARTNER, shortsSplit.beneficiary)
        assertEquals(70, shortsSplit.creatorSharePercent)
        assertEquals(30, shortsSplit.platformSharePercent)
        assertEquals(0.70, shortsSplit.creatorRevenueUsd, 0.0001)
        assertEquals(0.30, shortsSplit.platformRevenueUsd, 0.0001)

        // Pre-monetization Long-format on same channel -> 0% Creator / 100% Platform AdMob
        val preMonetizationLongSplit = MonetizationEngine.resolveRevenueSplit(
            creator = shortsOnlyCreator,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 500L,
            grossRevenueUsd = 1.00
        )
        assertEquals(RevenueBeneficiary.PLATFORM_ADMOB, preMonetizationLongSplit.beneficiary)
        assertEquals(0, preMonetizationLongSplit.creatorSharePercent)
        assertEquals(100, preMonetizationLongSplit.platformSharePercent)
        assertEquals(0.0, preMonetizationLongSplit.creatorRevenueUsd, 0.0001)
        assertEquals(1.00, preMonetizationLongSplit.platformRevenueUsd, 0.0001)

        // Fully eligible creator (1,000+ subs & 2,000+ watch hours) watching Long-format -> 65% Creator / 35% Platform
        val dualCreator = shortsOnlyCreator.copy(subscriberCount = 1_100L, watchHours = 2500.0)
        val longSplit = MonetizationEngine.resolveRevenueSplit(
            creator = dualCreator,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 500L,
            grossRevenueUsd = 2.00
        )
        assertEquals(RevenueBeneficiary.CREATOR_PARTNER, longSplit.beneficiary)
        assertEquals(65, longSplit.creatorSharePercent)
        assertEquals(35, longSplit.platformSharePercent)
        assertEquals(1.30, longSplit.creatorRevenueUsd, 0.0001)
        assertEquals(0.70, longSplit.platformRevenueUsd, 0.0001)
    }

    @Test
    fun preMonetizationChannel_routes100PercentToPlatformAdMobOnAllFormats() {
        val newcomer = Channel(
            id = "ch_new",
            name = "Newcomer",
            handle = "@newcomer",
            subscriberCountLabel = "120 subscribers",
            avatarColorHex = 0xFFFF6600,
            subscriberCount = 120L,
            totalViews = 3_000L,
            shortsViews = 2_000L,
            watchHours = 45.0
        )

        val shortsPre = MonetizationEngine.resolveRevenueSplit(newcomer, VideoFormatType.SHORTS, 800L, 0.50)
        assertEquals(RevenueBeneficiary.PLATFORM_ADMOB, shortsPre.beneficiary)
        assertEquals(0, shortsPre.creatorSharePercent)
        assertEquals(100, shortsPre.platformSharePercent)
        assertEquals(0.0, shortsPre.creatorRevenueUsd, 0.0001)
        assertEquals(0.50, shortsPre.platformRevenueUsd, 0.0001)

        val longPre = MonetizationEngine.resolveRevenueSplit(newcomer, VideoFormatType.LONG_FORMAT, 400L, 0.80)
        assertEquals(RevenueBeneficiary.PLATFORM_ADMOB, longPre.beneficiary)
        assertEquals(0, longPre.creatorSharePercent)
        assertEquals(100, longPre.platformSharePercent)
        assertEquals(0.0, longPre.creatorRevenueUsd, 0.0001)
        assertEquals(0.80, longPre.platformRevenueUsd, 0.0001)
    }

    @Test
    fun payoutThreshold_triggersStrictlyAtFiftyDollarsUsd() {
        assertFalse(MonetizationEngine.isPayoutThresholdReached(0.0))
        assertFalse(MonetizationEngine.isPayoutThresholdReached(49.99))
        assertEquals(0.5f, MonetizationEngine.payoutProgress(25.0), 0.001f)
        assertEquals(12.50, MonetizationEngine.remainingUntilPayoutUsd(37.50), 0.001)

        assertTrue(MonetizationEngine.isPayoutThresholdReached(50.0))
        assertTrue(MonetizationEngine.isPayoutThresholdReached(74.25))
        assertEquals(1.0f, MonetizationEngine.payoutProgress(60.0), 0.001f)
        assertEquals(0.0, MonetizationEngine.remainingUntilPayoutUsd(55.0), 0.001)
    }

    @Test
    fun adPlacement_blocksBrowseFeedsSearchProfileAndAllowsOnlyInPlayerAndScrolledShorts() {
        // 1. Feeds, browse menus, search, and profile tabs NEVER allow ads
        assertFalse(MonetizationEngine.isAdSurfaceAllowed(VizmoAdSurface.BROWSE_FEED_OR_NAVIGATION))
        assertFalse(
            MonetizationEngine.canDisplayAdOnSurface(
                surface = VizmoAdSurface.BROWSE_FEED_OR_NAVIGATION,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = VideoFormatType.LONG_FORMAT,
                viewCount = 10_000L
            )
        )
        assertFalse(
            MonetizationEngine.shouldTriggerInterstitialBreak(
                surface = VizmoAdSurface.BROWSE_FEED_OR_NAVIGATION,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = VideoFormatType.SHORTS,
                viewCount = 50_000L,
                shortsScrollCount = 5
            )
        )

        // 2. Long-format miniplayer (collapsed while browsing) NEVER allows ads
        assertFalse(
            MonetizationEngine.canDisplayAdOnSurface(
                surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                isPlayerExpanded = false,
                isActivelyPlaying = true,
                formatType = VideoFormatType.LONG_FORMAT,
                viewCount = 1_500L
            )
        )
        // Expanded & actively playing Long-format video >= 200 views allows pre-roll / mid-roll ads
        assertTrue(
            MonetizationEngine.shouldTriggerInterstitialBreak(
                surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = VideoFormatType.LONG_FORMAT,
                viewCount = 200L
            )
        )

        // 3. Shorts feed requires scrolling (no popup on landing page 0)
        assertFalse(
            MonetizationEngine.canDisplayAdOnSurface(
                surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = VideoFormatType.SHORTS,
                viewCount = 1_500L,
                shortsScrollCount = 0
            )
        )
        assertTrue(
            MonetizationEngine.canDisplayAdOnSurface(
                surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = VideoFormatType.SHORTS,
                viewCount = 500L,
                shortsScrollCount = 1
            )
        )
        assertFalse(
            MonetizationEngine.shouldTriggerInterstitialBreak(
                surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = VideoFormatType.SHORTS,
                viewCount = 1_000L,
                shortsScrollCount = 1
            )
        )
        assertTrue(
            MonetizationEngine.shouldTriggerInterstitialBreak(
                surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = VideoFormatType.SHORTS,
                viewCount = 1_000L,
                shortsScrollCount = 2
            )
        )
    }

    @Test
    fun videoAdFormats_andCentralAdSenseLinking_enforceRoutingRules() {
        // 1. Official production AdMob + AdSense IDs & runtime configuration hook
        val initialSnapshot = VizmoAdConfig.snapshotPlatformConfig()
        assertEquals("ca-app-pub-8812356484715598~6323223899", initialSnapshot.adMobAppId)
        assertEquals("pub-8812356484715598", initialSnapshot.adSensePublisherId)
        assertEquals("ca-app-pub-8812356484715598/8757815549", initialSnapshot.longVideoInterstitialAdUnitId)
        assertEquals("ca-app-pub-8812356484715598/8757815549", initialSnapshot.shortsVerticalAdUnitId)
        assertEquals(
            "ca-app-pub-8812356484715598/8757815549",
            VizmoAdConfig.resolveAdUnitId(VizmoAdFormat.LONG_FORMAT_VIDEO_INTERSTITIAL)
        )
        assertEquals(
            "ca-app-pub-8812356484715598/8757815549",
            VizmoAdConfig.resolveAdUnitId(VizmoAdFormat.SHORTS_VERTICAL_INTERSTITIAL)
        )
        assertFalse(initialSnapshot.isUsingGoogleTestUnits)
        assertTrue(initialSnapshot.imaPreMidRollTagUri.startsWith("https://"))
        assertEquals(50.0, initialSnapshot.payoutThresholdUsd, 0.001)

        try {
            VizmoAdConfig.configurePlatformAccount(
                VizmoAdConfig.LinkingOverrides(
                    adMobAppId = "ca-app-pub-9999888877776666~1111222233",
                    adSensePublisherId = "pub-9999888877776666",
                    imaPreMidRollTagUri = "https://example.com/vizmo/vmap.xml"
                )
            )
            val updated = VizmoAdConfig.snapshotPlatformConfig()
            assertEquals("ca-app-pub-9999888877776666~1111222233", updated.adMobAppId)
            assertEquals("pub-9999888877776666", updated.adSensePublisherId)
            assertEquals("https://example.com/vizmo/vmap.xml", VizmoAdConfig.resolveAdUnitId(VizmoAdFormat.IMA_PREROLL_VIDEO))
            assertFalse(updated.isUsingGoogleTestUnits)
        } finally {
            VizmoAdConfig.configurePlatformAccount(VizmoAdConfig.LinkingOverrides())
        }

        // 2. Unmonetized creator channel -> 100% of IMA Pre/Mid-Roll & Shorts Vertical ad revenue routes to platform owner
        val unmonetizedCreator = Channel(
            id = "ch_pre_video",
            name = "Starter Creator",
            handle = "@starter",
            subscriberCountLabel = "80 subscribers",
            avatarColorHex = 0xFFFF6600,
            subscriberCount = 80L,
            totalViews = 2_200L,
            shortsViews = 1_400L,
            watchHours = 22.0
        )

        val imaPreRollGross = MonetizationEngine.evaluateAdImpressionGrossUsd(
            formatType = VideoFormatType.LONG_FORMAT,
            adFormat = VizmoAdFormat.IMA_PREROLL_VIDEO
        )
        val preMonetizedImaSplit = MonetizationEngine.resolveRevenueSplit(
            creator = unmonetizedCreator,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 400L,
            grossRevenueUsd = imaPreRollGross
        )
        assertEquals(RevenueBeneficiary.PLATFORM_ADMOB, preMonetizedImaSplit.beneficiary)
        assertEquals(0, preMonetizedImaSplit.creatorSharePercent)
        assertEquals(100, preMonetizedImaSplit.platformSharePercent)
        assertEquals(0.0, preMonetizedImaSplit.creatorRevenueUsd, 0.0001)
        assertEquals(imaPreRollGross, preMonetizedImaSplit.platformRevenueUsd, 0.0001)

        // 3. Shorts unlocked -> 70/30 on Shorts Sponsored Vertical Video Ad
        val shortsEligibleCreator = unmonetizedCreator.copy(subscriberCount = 550L, shortsViews = 125_000L)
        val shortsSponsoredGross = MonetizationEngine.evaluateAdImpressionGrossUsd(
            formatType = VideoFormatType.SHORTS,
            adFormat = VizmoAdFormat.SHORTS_SPONSORED_NATIVE
        )
        val shortsVideoSplit = MonetizationEngine.resolveRevenueSplit(
            creator = shortsEligibleCreator,
            formatType = VideoFormatType.SHORTS,
            viewCount = 900L,
            grossRevenueUsd = shortsSponsoredGross
        )
        assertEquals(RevenueBeneficiary.CREATOR_PARTNER, shortsVideoSplit.beneficiary)
        assertEquals(70, shortsVideoSplit.creatorSharePercent)
        assertEquals(30, shortsVideoSplit.platformSharePercent)

        // 4. Long-format unlocked at 1,000 subs + 2,000 watch hours -> 65/35 on IMA Mid-Roll Video Ad
        val longEligibleCreator = shortsEligibleCreator.copy(subscriberCount = 1_050L, watchHours = 2_100.0)
        val imaMidRollGross = MonetizationEngine.evaluateAdImpressionGrossUsd(
            formatType = VideoFormatType.LONG_FORMAT,
            adFormat = VizmoAdFormat.IMA_MIDROLL_VIDEO
        )
        val longVideoSplit = MonetizationEngine.resolveRevenueSplit(
            creator = longEligibleCreator,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 500L,
            grossRevenueUsd = imaMidRollGross
        )
        assertEquals(RevenueBeneficiary.CREATOR_PARTNER, longVideoSplit.beneficiary)
        assertEquals(65, longVideoSplit.creatorSharePercent)
        assertEquals(35, longVideoSplit.platformSharePercent)
    }

    @Test
    fun oneTimeMonetizationSetup_unlocksAt500FollowersAnd100kViews_andRequiresApprovalForShorts() {
        assertFalse(MonetizationEngine.isMonetizationSetupUnlocked(499L, 100_000L))
        assertFalse(MonetizationEngine.isMonetizationSetupUnlocked(500L, 99_999L))
        assertTrue(MonetizationEngine.isMonetizationSetupUnlocked(500L, 100_000L))

        assertFalse(
            MonetizationEngine.isShortsMonetized(
                subscribers = 550L,
                shortsViews = 120_000L,
                totalViews = 120_000L,
                setupStatus = MonetizationSetupStatus.PENDING
            )
        )
        assertTrue(
            MonetizationEngine.isShortsMonetized(
                subscribers = 550L,
                shortsViews = 120_000L,
                totalViews = 120_000L,
                setupStatus = MonetizationSetupStatus.APPROVED
            )
        )
    }

    @Test
    fun monetizationFormValidator_enforcesStrictIndianBankPanAndAddressRules() {
        val validInput = MonetizationSetupFormInput(
            accountHolderName = "Sonali Karmakar",
            bankName = "State Bank of India",
            accountNumber = "123456789012",
            confirmAccountNumber = "123456789012",
            ifscCode = "sbin0001234",
            panNumber = "abcde1234f",
            streetAddress = "14B Park Street, Sector 5",
            cityDistrict = "Kolkata",
            state = "West Bengal",
            pinCode = "700016",
            contactPhone = "9876543210",
            addressProofType = "Aadhaar Card",
            addressProofNumber = "AADHAAR-9876-5432",
            termsAccepted = true
        )
        val validResult = MonetizationFormValidator.validate(validInput)
        assertTrue(validResult.isValid)
        assertNull(validResult.accountNumberError)
        assertNull(validResult.confirmAccountNumberError)
        assertNull(validResult.ifscCodeError)
        assertNull(validResult.panNumberError)
        assertNull(validResult.pinCodeError)
        assertNull(validResult.contactPhoneError)
        assertEquals("XXXXXXXX9012", MonetizationFormValidator.maskAccountNumber(validInput.accountNumber))

        val invalidInput = validInput.copy(
            accountNumber = "12345",
            confirmAccountNumber = "123456789",
            ifscCode = "SBI10001234",
            panNumber = "12345ABCD9",
            pinCode = "000123",
            contactPhone = "1234567890"
        )
        val invalidResult = MonetizationFormValidator.validate(invalidInput)
        assertFalse(invalidResult.isValid)
        assertNotNull(invalidResult.accountNumberError)
        assertNotNull(invalidResult.confirmAccountNumberError)
        assertNotNull(invalidResult.ifscCodeError)
        assertNotNull(invalidResult.panNumberError)
        assertNotNull(invalidResult.pinCodeError)
        assertNotNull(invalidResult.contactPhoneError)
    }
}
