package com.example

import com.example.data.FirestoreChannelMembership
import com.example.data.FirestoreLiveCheer
import com.example.data.MonetizationEngine
import com.example.data.model.ChannelMembershipTier
import com.example.data.model.VirtualGiftOption
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatorSupportMonetizationTest {

    @Test
    fun liveCheerSplits_enforce70CreatorAnd30PlatformAcrossAllVirtualGifts() {
        VirtualGiftOption.entries.forEach { gift ->
            val split = MonetizationEngine.computeLiveCheerSplit(gift.priceUsd)
            assertEquals(70, split.creatorSharePercent)
            assertEquals(30, split.platformSharePercent)
            assertEquals(gift.priceUsd, split.grossAmountUsd, 0.0001)
            assertEquals(gift.priceUsd * 0.70, split.creatorShareUsd, 0.005)
            assertEquals(gift.priceUsd * 0.30, split.platformCommissionUsd, 0.005)
            assertEquals(
                split.grossAmountUsd,
                split.creatorShareUsd + split.platformCommissionUsd,
                0.0001
            )
        }
    }

    @Test
    fun channelMembershipSplits_enforce70CreatorAnd30PlatformAcrossAllTiers() {
        ChannelMembershipTier.entries.forEach { tier ->
            val split = MonetizationEngine.computeChannelMembershipSplit(tier.monthlyPriceUsd)
            assertEquals(70, split.creatorSharePercent)
            assertEquals(30, split.platformSharePercent)
            assertEquals(tier.monthlyPriceUsd, split.grossAmountUsd, 0.0001)
            assertEquals(tier.monthlyPriceUsd * 0.70, split.creatorShareUsd, 0.005)
            assertEquals(tier.monthlyPriceUsd * 0.30, split.platformCommissionUsd, 0.005)
            assertEquals(
                split.grossAmountUsd,
                split.creatorShareUsd + split.platformCommissionUsd,
                0.0001
            )
        }
    }

    @Test
    fun firestoreLiveCheer_toCreateMap_serializesSplitAndOmitsBlankMessage() {
        val cheer = FirestoreLiveCheer(
            cheerId = "cheer_123",
            videoId = "live_vid_1",
            creatorId = "creator_1",
            creatorName = "Vizmo Host",
            senderUserId = "viewer_1",
            senderName = "Fan One",
            giftId = VirtualGiftOption.GOLDEN_MIC.giftId,
            giftName = VirtualGiftOption.GOLDEN_MIC.displayName,
            giftEmoji = VirtualGiftOption.GOLDEN_MIC.emoji,
            coinsAmount = VirtualGiftOption.GOLDEN_MIC.coinsAmount,
            grossAmountUsd = VirtualGiftOption.GOLDEN_MIC.priceUsd,
            message = "   "
        )

        val map = cheer.toCreateMap()
        assertEquals("cheer_123", map["cheerId"])
        assertEquals("GOLDEN_MIC", map["giftId"])
        assertEquals(70, map["creatorSharePercent"])
        assertEquals(30, map["platformSharePercent"])
        assertEquals(9.99, map["grossAmountUsd"] as Double, 0.0001)
        assertEquals(6.993, map["creatorShareUsd"] as Double, 0.005)
        assertEquals(2.997, map["platformCommissionUsd"] as Double, 0.005)
        assertFalse(map.containsKey("message"))
    }

    @Test
    fun firestoreChannelMembership_createAndUpdateMaps_preserveCommissionMathAndStatus() {
        val membership = FirestoreChannelMembership(
            membershipId = "creator_1_viewer_1",
            creatorId = "creator_1",
            creatorName = "Vizmo Host",
            creatorHandle = "@vizmo_host",
            memberUserId = "viewer_1",
            memberName = "Fan One",
            tierId = ChannelMembershipTier.VIP_BACKER.tierId,
            tierName = ChannelMembershipTier.VIP_BACKER.displayName,
            monthlyPriceUsd = ChannelMembershipTier.VIP_BACKER.monthlyPriceUsd,
            status = "ACTIVE"
        )

        val createMap = membership.toCreateMap()
        assertEquals("ACTIVE", createMap["status"])
        assertEquals("VIP_BACKER", createMap["tierId"])
        assertEquals(70, createMap["creatorSharePercent"])
        assertEquals(30, createMap["platformSharePercent"])
        assertEquals(9.99, createMap["monthlyPriceUsd"] as Double, 0.0001)
        assertEquals(6.993, createMap["creatorShareUsd"] as Double, 0.005)
        assertEquals(2.997, createMap["platformCommissionUsd"] as Double, 0.005)

        val cancelMap = membership.copy(status = "CANCELLED").toUpdateMap()
        assertEquals("CANCELLED", cancelMap["status"])
        assertFalse(cancelMap.containsKey("creatorId"))
        assertFalse(cancelMap.containsKey("memberUserId"))
        assertTrue(cancelMap.containsKey("updatedAt"))
    }
}
