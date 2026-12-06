package com.example.data.model

import com.example.data.MonetizationEngine
import java.util.Locale

enum class AutomatedPaymentActionType(
    val wireValue: String,
    val displayTitle: String,
    val badgeLabel: String
) {
    LIVE_CHEER(
        wireValue = "live_cheer",
        displayTitle = "Live Cheer Gift",
        badgeLabel = "Live Cheer"
    ),
    CHANNEL_MEMBERSHIP(
        wireValue = "channel_membership",
        displayTitle = "Channel Membership",
        badgeLabel = "Membership"
    ),
    VIDEO_BOOST(
        wireValue = "video_boost",
        displayTitle = "Video / Short Boost",
        badgeLabel = "Boost"
    );

    companion object {
        fun fromWireValue(raw: String?): AutomatedPaymentActionType {
            return entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) }
                ?: LIVE_CHEER
        }
    }
}

enum class AutomatedPaymentMethod(
    val wireValue: String,
    val displayLabel: String,
    val subtitle: String,
    val razorpayMethodKey: String,
    val upiAppPackage: String? = null
) {
    GPAY(
        wireValue = "upi_gpay",
        displayLabel = "Google Pay (GPay)",
        subtitle = "Instant UPI checkout via Google Pay",
        razorpayMethodKey = "upi",
        upiAppPackage = "com.google.android.apps.nbu.paisa.user"
    ),
    PHONEPE(
        wireValue = "upi_phonepe",
        displayLabel = "PhonePe",
        subtitle = "Instant UPI checkout via PhonePe",
        razorpayMethodKey = "upi",
        upiAppPackage = "com.phonepe.app"
    ),
    PAYTM(
        wireValue = "upi_paytm",
        displayLabel = "Paytm UPI",
        subtitle = "Instant UPI checkout via Paytm",
        razorpayMethodKey = "upi",
        upiAppPackage = "net.one97.paytm"
    ),
    UPI_ID(
        wireValue = "upi_id",
        displayLabel = "Any UPI ID",
        subtitle = "Pay with BHIM, CRED, or any VPA (name@bank)",
        razorpayMethodKey = "upi"
    ),
    NET_BANKING(
        wireValue = "netbanking",
        displayLabel = "Net Banking",
        subtitle = "HDFC, SBI, ICICI, Axis & 50+ Indian banks",
        razorpayMethodKey = "netbanking"
    ),
    CARD(
        wireValue = "card",
        displayLabel = "Debit / Credit Card",
        subtitle = "Visa, Mastercard, RuPay with instant OTP",
        razorpayMethodKey = "card"
    ),
    GOOGLE_PLAY_BILLING(
        wireValue = "google_play_billing",
        displayLabel = "Google Play Billing",
        subtitle = "Native Play Store 1-tap billing sheet",
        razorpayMethodKey = "play_billing"
    )
}

/**
 * Unified automated checkout payload launched directly from:
 * - Join (Channel Membership)
 * - Send Live Cheer (Virtual Gift)
 * - Boost (Video / Short Promotion)
 */
sealed class AutomatedCheckoutRequest {
    abstract val actionType: AutomatedPaymentActionType
    abstract val title: String
    abstract val subtitle: String
    abstract val amountUsd: Double
    abstract val amountInr: Double
    abstract val creatorId: String
    abstract val creatorName: String
    abstract val creatorShareUsd: Double
    abstract val platformCommissionUsd: Double
    abstract val playProductId: String

    data class LiveCheerCheckout(
        val videoId: String,
        val streamTitle: String,
        override val creatorId: String,
        override val creatorName: String,
        val gift: VirtualGiftOption,
        val shoutoutMessage: String
    ) : AutomatedCheckoutRequest() {
        private val split = MonetizationEngine.computeLiveCheerSplit(gift.priceUsd)
        override val actionType: AutomatedPaymentActionType = AutomatedPaymentActionType.LIVE_CHEER
        override val title: String = "${gift.emoji} ${gift.displayName}"
        override val subtitle: String = "Live Cheer for $creatorName"
        override val amountUsd: Double = split.grossAmountUsd
        override val amountInr: Double = usdToInr(split.grossAmountUsd)
        override val creatorShareUsd: Double = split.creatorShareUsd
        override val platformCommissionUsd: Double = split.platformCommissionUsd
        override val playProductId: String = "vizmo_cheer_${gift.giftId.lowercase(Locale.US)}"
    }

    data class ChannelMembershipCheckout(
        val channelId: String,
        val channelHandle: String,
        override val creatorId: String,
        override val creatorName: String,
        val tier: ChannelMembershipTier
    ) : AutomatedCheckoutRequest() {
        private val split = MonetizationEngine.computeChannelMembershipSplit(tier.monthlyPriceUsd)
        override val actionType: AutomatedPaymentActionType = AutomatedPaymentActionType.CHANNEL_MEMBERSHIP
        override val title: String = "${tier.displayName} Membership"
        override val subtitle: String = "Monthly perks & loyalty badge on $creatorName"
        override val amountUsd: Double = split.grossAmountUsd
        override val amountInr: Double = usdToInr(split.grossAmountUsd)
        override val creatorShareUsd: Double = split.creatorShareUsd
        override val platformCommissionUsd: Double = split.platformCommissionUsd
        override val playProductId: String = "vizmo_member_${tier.tierId.lowercase(Locale.US)}"
    }

    data class VideoBoostCheckout(
        val target: BoostTargetMedia,
        val packageTier: BoostPackageTier,
        override val creatorId: String,
        override val creatorName: String
    ) : AutomatedCheckoutRequest() {
        override val actionType: AutomatedPaymentActionType = AutomatedPaymentActionType.VIDEO_BOOST
        override val title: String = "${packageTier.displayName} (${packageTier.durationLabel})"
        override val subtitle: String = "Instant reach (${packageTier.estimatedReachLabel}) · ${target.title}"
        override val amountInr: Double = packageTier.amountInr
        override val amountUsd: Double = inrToUsd(packageTier.amountInr)
        override val creatorShareUsd: Double = 0.0
        override val platformCommissionUsd: Double = inrToUsd(packageTier.amountInr)
        override val playProductId: String = "vizmo_boost_${packageTier.packageId.lowercase(Locale.US)}"
    }

    companion object {
        const val INR_PER_USD = 84.0

        fun usdToInr(usd: Double): Double = kotlin.math.round(usd * INR_PER_USD).coerceAtLeast(1.0)

        fun inrToUsd(inr: Double): Double = MonetizationEngine.roundMicroUsd((inr / INR_PER_USD).coerceAtLeast(0.01))
    }
}

/**
 * Emitted strictly by Razorpay Checkout, Google Play Billing, or verified automated gateway callback
 * (`payment_success`) — triggers immediate automated fulfillment with zero manual admin approval.
 */
data class AutomatedPaymentSuccessCallback(
    val request: AutomatedCheckoutRequest,
    val paymentId: String,
    val orderId: String,
    val voucherNumber: String,
    val paymentGateway: String,
    val paymentMethod: AutomatedPaymentMethod,
    val paymentMethodSummary: String,
    val paidAtMillis: Long = System.currentTimeMillis()
)

/**
 * Auto-generated digital payment voucher / receipt displayed in the user's transaction history
 * and mirrored into Vizmo Master live revenue logs.
 */
data class PaymentVoucherRecord(
    val voucherId: String,
    val voucherNumber: String,
    val uid: String,
    val payerName: String,
    val creatorId: String,
    val creatorName: String,
    val actionType: AutomatedPaymentActionType,
    val itemTitle: String,
    val itemSubtitle: String,
    val grossAmountUsd: Double,
    val grossAmountInr: Double,
    val creatorShareUsd: Double,
    val platformCommissionUsd: Double,
    val paymentGateway: String,
    val paymentId: String,
    val orderId: String,
    val paymentMethodLabel: String,
    val paymentStatus: String = "captured",
    val fulfillmentStatus: String = "delivered",
    val createdAtMillis: Long = System.currentTimeMillis()
)
