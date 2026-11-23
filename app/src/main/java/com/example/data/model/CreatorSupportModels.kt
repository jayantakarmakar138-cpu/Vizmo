package com.example.data.model

import com.example.data.MonetizationEngine

enum class VirtualGiftOption(
    val giftId: String,
    val displayName: String,
    val emoji: String,
    val coinsAmount: Int,
    val priceUsd: Double,
    val accentColorHex: Long
) {
    SPARK_CHEER(
        giftId = "SPARK_CHEER",
        displayName = "Spark Cheer",
        emoji = "\u2728",
        coinsAmount = 100,
        priceUsd = 0.99,
        accentColorHex = 0xFFFFB74D
    ),
    FIRE_BOOST(
        giftId = "FIRE_BOOST",
        displayName = "Fire Boost",
        emoji = "\uD83D\uDD25",
        coinsAmount = 300,
        priceUsd = 2.99,
        accentColorHex = 0xFFFF6600
    ),
    SUPER_HEART(
        giftId = "SUPER_HEART",
        displayName = "Super Heart",
        emoji = "\uD83D\uDC96",
        coinsAmount = 500,
        priceUsd = 4.99,
        accentColorHex = 0xFFFF4D8D
    ),
    GOLDEN_MIC(
        giftId = "GOLDEN_MIC",
        displayName = "Golden Mic",
        emoji = "\uD83C\uDFA4",
        coinsAmount = 1000,
        priceUsd = 9.99,
        accentColorHex = 0xFFFFD54F
    ),
    DIAMOND_CROWN(
        giftId = "DIAMOND_CROWN",
        displayName = "Diamond Crown",
        emoji = "\uD83D\uDC51",
        coinsAmount = 2500,
        priceUsd = 24.99,
        accentColorHex = 0xFF4FC3F7
    ),
    GALAXY_TROPHY(
        giftId = "GALAXY_TROPHY",
        displayName = "Galaxy Trophy",
        emoji = "\uD83C\uDFC6",
        coinsAmount = 5000,
        priceUsd = 49.99,
        accentColorHex = 0xFFBA68C8
    );

    companion object {
        fun fromGiftId(raw: String?): VirtualGiftOption {
            return entries.firstOrNull { it.giftId.equals(raw?.trim(), ignoreCase = true) }
                ?: SPARK_CHEER
        }
    }
}

data class LiveCheerEvent(
    val id: String,
    val videoId: String,
    val creatorId: String,
    val creatorName: String,
    val senderUserId: String,
    val senderName: String,
    val senderColorHex: Long,
    val gift: VirtualGiftOption,
    val coinsAmount: Int,
    val grossAmountUsd: Double,
    val creatorSharePercent: Int = MonetizationEngine.LIVE_CHEER_CREATOR_PERCENT,
    val platformSharePercent: Int = MonetizationEngine.LIVE_CHEER_PLATFORM_PERCENT,
    val creatorShareUsd: Double,
    val platformCommissionUsd: Double,
    val message: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class ChannelMembershipTier(
    val tierId: String,
    val displayName: String,
    val badgeLabel: String,
    val monthlyPriceUsd: Double,
    val accentColorHex: Long,
    val perks: List<String>
) {
    SUPPORTER(
        tierId = "SUPPORTER",
        displayName = "Supporter",
        badgeLabel = "Supporter",
        monthlyPriceUsd = 1.99,
        accentColorHex = 0xFFFF8F3F,
        perks = listOf(
            "Loyalty member badge beside your name in comments & live chat",
            "Priority comment highlight on new videos",
            "Access to member-only community posts"
        )
    ),
    INSIDER(
        tierId = "INSIDER",
        displayName = "Insider",
        badgeLabel = "Insider",
        monthlyPriceUsd = 4.99,
        accentColorHex = 0xFFFF6600,
        perks = listOf(
            "All Supporter perks included",
            "Early access to upcoming creator videos & Shorts",
            "Custom live stream cheer badge & monthly Q&A shoutouts"
        )
    ),
    VIP_BACKER(
        tierId = "VIP_BACKER",
        displayName = "VIP Backer",
        badgeLabel = "VIP",
        monthlyPriceUsd = 9.99,
        accentColorHex = 0xFFFFC107,
        perks = listOf(
            "All Insider perks included",
            "VIP gold badge during live broadcasts",
            "Behind-the-scenes studio updates & creator thank-you credits"
        )
    );

    companion object {
        fun fromTierId(raw: String?): ChannelMembershipTier? {
            return entries.firstOrNull { it.tierId.equals(raw?.trim(), ignoreCase = true) }
        }
    }
}

data class ChannelMembershipRecord(
    val id: String,
    val creatorId: String,
    val creatorName: String,
    val creatorHandle: String,
    val memberUserId: String,
    val memberName: String,
    val tier: ChannelMembershipTier,
    val monthlyPriceUsd: Double,
    val creatorSharePercent: Int = MonetizationEngine.MEMBERSHIP_CREATOR_PERCENT,
    val platformSharePercent: Int = MonetizationEngine.MEMBERSHIP_PLATFORM_PERCENT,
    val creatorShareUsd: Double,
    val platformCommissionUsd: Double,
    val isActive: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)
