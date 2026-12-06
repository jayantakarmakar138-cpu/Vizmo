package com.example.data

import com.example.data.model.Channel
import com.example.data.model.MonetizationSetupStatus
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoFormatType
import com.example.data.model.VideoItem
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

enum class PayoutStream(
    val firestoreValue: String,
    val scheduleDay: Int,
    val currency: String,
    val minThreshold: Double,
    val displayTitle: String
) {
    AD_REVENUE(
        firestoreValue = "ad_revenue",
        scheduleDay = 5,
        currency = "USD",
        minThreshold = 50.0,
        displayTitle = "Ad Revenue"
    ),
    FAN_FUNDING(
        firestoreValue = "fan_funding",
        scheduleDay = 15,
        currency = "INR",
        minThreshold = 2000.0,
        displayTitle = "Gifts & Memberships"
    );

    companion object {
        fun fromFirestoreValue(raw: String?): PayoutStream {
            return when (raw?.trim()?.lowercase(Locale.US)) {
                "fan_funding", "gifts_memberships", "gifts_and_memberships" -> FAN_FUNDING
                else -> AD_REVENUE
            }
        }
    }
}

enum class PayoutVerificationStatus(val firestoreValue: String, val displayLabel: String) {
    UNVERIFIED("unverified", "Not Verified"),
    PENDING("pending", "Pending Verification"),
    VERIFIED("verified", "Verified (One-Time)"),
    REJECTED("rejected", "Action Needed");

    companion object {
        fun fromFirestoreValue(raw: String?, fallbackSetup: MonetizationSetupStatus = MonetizationSetupStatus.NOT_SUBMITTED): PayoutVerificationStatus {
            return when (raw?.trim()?.lowercase(Locale.US)) {
                "verified", "approved" -> VERIFIED
                "pending" -> PENDING
                "rejected" -> REJECTED
                "unverified", "not_submitted" -> when (fallbackSetup) {
                    MonetizationSetupStatus.APPROVED -> VERIFIED
                    MonetizationSetupStatus.PENDING -> PENDING
                    MonetizationSetupStatus.REJECTED -> REJECTED
                    MonetizationSetupStatus.NOT_SUBMITTED -> UNVERIFIED
                }
                else -> when (fallbackSetup) {
                    MonetizationSetupStatus.APPROVED -> VERIFIED
                    MonetizationSetupStatus.PENDING -> PENDING
                    MonetizationSetupStatus.REJECTED -> REJECTED
                    MonetizationSetupStatus.NOT_SUBMITTED -> UNVERIFIED
                }
            }
        }
    }
}

enum class RevenueBeneficiary(val badgeLabel: String) {
    CREATOR_PARTNER("Partner Monetized"),
    PLATFORM_ADMOB("Platform AdMob Revenue"),
    AD_FREE_BELOW_THRESHOLD("No Ads Yet")
}

enum class ChannelMonetizationTier {
    BOTH_ACTIVE,
    SHORTS_ONLY,
    LONG_FORMAT_ONLY,
    IN_PROGRESS
}

enum class VizmoAdSurface {
    LONG_FORMAT_PLAYER,
    SHORTS_VERTICAL_FEED,
    BROWSE_FEED_OR_NAVIGATION
}

enum class VizmoAdFormat(
    val displayLabel: String,
    val firestoreAdUnitType: String
) {
    IMA_PREROLL_VIDEO("IMA Pre-Roll Video Ad", "INTERSTITIAL"),
    IMA_MIDROLL_VIDEO("IMA Mid-Roll Video Ad", "INTERSTITIAL"),
    LONG_FORMAT_VIDEO_INTERSTITIAL("In-Player Video Interstitial", "INTERSTITIAL"),
    SHORTS_VERTICAL_INTERSTITIAL("Shorts Vertical Interstitial", "INTERSTITIAL"),
    SHORTS_SPONSORED_NATIVE("Shorts Sponsored Reel Ad", "INTERSTITIAL"),
    IN_PLAYER_BANNER("In-Player Banner", "BANNER")
}

data class PlatformAdAccountConfig(
    val platformAccountLabel: String = "Vizmo Central AdSense/AdMob",
    val adMobAppId: String,
    val adSensePublisherId: String,
    val bannerAdUnitId: String,
    val longVideoInterstitialAdUnitId: String,
    val shortsVerticalAdUnitId: String,
    val shortsSponsoredNativeAdUnitId: String,
    val imaPreMidRollTagUri: String,
    val payoutThresholdUsd: Double = 50.0
) {
    val isUsingGoogleTestUnits: Boolean
        get() = adMobAppId.contains("3940256099942544") ||
            adSensePublisherId == "pub-0000000000000000"
}

data class MonetizationSetupFormInput(
    val accountHolderName: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val confirmAccountNumber: String = "",
    val ifscCode: String = "",
    val panNumber: String = "",
    val streetAddress: String = "",
    val cityDistrict: String = "",
    val state: String = "",
    val pinCode: String = "",
    val contactPhone: String = "",
    val addressProofType: String = "Aadhaar Card",
    val addressProofNumber: String = "",
    val termsAccepted: Boolean = false
)

data class MonetizationSetupValidationResult(
    val accountHolderNameError: String? = null,
    val bankNameError: String? = null,
    val accountNumberError: String? = null,
    val confirmAccountNumberError: String? = null,
    val ifscCodeError: String? = null,
    val panNumberError: String? = null,
    val streetAddressError: String? = null,
    val cityDistrictError: String? = null,
    val stateError: String? = null,
    val pinCodeError: String? = null,
    val contactPhoneError: String? = null,
    val addressProofTypeError: String? = null,
    val addressProofNumberError: String? = null,
    val termsAcceptedError: String? = null
) {
    val isValid: Boolean
        get() = accountHolderNameError == null &&
            bankNameError == null &&
            accountNumberError == null &&
            confirmAccountNumberError == null &&
            ifscCodeError == null &&
            panNumberError == null &&
            streetAddressError == null &&
            cityDistrictError == null &&
            stateError == null &&
            pinCodeError == null &&
            contactPhoneError == null &&
            addressProofTypeError == null &&
            addressProofNumberError == null &&
            termsAcceptedError == null
}

object MonetizationFormValidator {
    val BANK_ACCOUNT_REGEX = Regex("^[0-9]{9,18}$")
    val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")
    val PIN_CODE_REGEX = Regex("^[1-9][0-9]{5}$")
    val PHONE_REGEX = Regex("^[6-9][0-9]{9}$")

    fun normalizeIfsc(raw: String): String = raw.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(11)

    fun normalizePan(raw: String): String = raw.uppercase(Locale.US).replace(Regex("[^A-Z0-9]"), "").take(10)

    fun normalizeDigits(raw: String, maxLen: Int): String = raw.filter { it.isDigit() }.take(maxLen)

    fun validate(input: MonetizationSetupFormInput): MonetizationSetupValidationResult {
        val holder = input.accountHolderName.trim()
        val bank = input.bankName.trim()
        val accNum = input.accountNumber.trim()
        val confirmAcc = input.confirmAccountNumber.trim()
        val ifsc = input.ifscCode.trim().uppercase(Locale.US)
        val pan = input.panNumber.trim().uppercase(Locale.US)
        val street = input.streetAddress.trim()
        val city = input.cityDistrict.trim()
        val state = input.state.trim()
        val pin = input.pinCode.trim()
        val phone = input.contactPhone.trim()
        val proofType = input.addressProofType.trim()
        val proofNum = input.addressProofNumber.trim()

        return MonetizationSetupValidationResult(
            accountHolderNameError = when {
                holder.isBlank() -> "Account holder name is required"
                holder.length < 2 -> "Enter full legal name as on bank records"
                holder.length > 100 -> "Name must be 100 characters or fewer"
                else -> null
            },
            bankNameError = when {
                bank.isBlank() -> "Bank name is required"
                bank.length < 2 -> "Enter a valid bank name"
                bank.length > 100 -> "Bank name must be 100 characters or fewer"
                else -> null
            },
            accountNumberError = when {
                accNum.isBlank() -> "Bank account number is required"
                !BANK_ACCOUNT_REGEX.matches(accNum) -> "Must be 9 to 18 digits (numbers only)"
                else -> null
            },
            confirmAccountNumberError = when {
                confirmAcc.isBlank() -> "Please confirm your bank account number"
                confirmAcc != accNum -> "Bank account numbers do not match"
                else -> null
            },
            ifscCodeError = when {
                ifsc.isBlank() -> "IFSC code is required"
                !IFSC_REGEX.matches(ifsc) -> "Invalid IFSC format (11 chars, e.g. SBIN0001234)"
                else -> null
            },
            panNumberError = when {
                pan.isBlank() -> "PAN number is required"
                !PAN_REGEX.matches(pan) -> "Invalid PAN format (10 chars, e.g. ABCDE1234F)"
                else -> null
            },
            streetAddressError = when {
                street.isBlank() -> "Street / Village / House No. is required"
                street.length < 5 -> "Enter complete street, village, or house address"
                street.length > 200 -> "Address must be 200 characters or fewer"
                else -> null
            },
            cityDistrictError = when {
                city.isBlank() -> "City / District is required"
                city.length < 2 -> "Enter a valid city or district"
                city.length > 80 -> "City / District must be 80 characters or fewer"
                else -> null
            },
            stateError = when {
                state.isBlank() -> "State is required"
                state.length < 2 -> "Enter a valid state name"
                state.length > 80 -> "State must be 80 characters or fewer"
                else -> null
            },
            pinCodeError = when {
                pin.isBlank() -> "6-digit Indian PIN code is required"
                !PIN_CODE_REGEX.matches(pin) -> "Enter a valid 6-digit PIN code (cannot start with 0)"
                else -> null
            },
            contactPhoneError = when {
                phone.isBlank() -> "10-digit contact phone number is required"
                !PHONE_REGEX.matches(phone) -> "Enter a valid 10-digit Indian mobile number"
                else -> null
            },
            addressProofTypeError = when {
                proofType.isBlank() -> "Select an address proof document type"
                proofType.length < 2 -> "Enter a valid address proof type"
                proofType.length > 60 -> "Address proof type must be 60 characters or fewer"
                else -> null
            },
            addressProofNumberError = when {
                proofNum.isBlank() -> "Address proof document number is required"
                proofNum.length < 4 -> "Enter a valid document number (min 4 chars)"
                proofNum.length > 60 -> "Document number must be 60 characters or fewer"
                else -> null
            },
            termsAcceptedError = if (!input.termsAccepted) {
                "You must accept Vizmo Guidelines & Terms and Conditions"
            } else {
                null
            }
        )
    }

    fun maskAccountNumber(accountNumber: String): String {
        val clean = accountNumber.filter { it.isDigit() }
        if (clean.length <= 4) return "XXXX"
        return "${"X".repeat((clean.length - 4).coerceAtLeast(4))}${clean.takeLast(4)}"
    }

    fun formatFullAddress(
        streetAddress: String,
        cityDistrict: String,
        state: String,
        pinCode: String
    ): String {
        return listOf(streetAddress.trim(), cityDistrict.trim(), state.trim())
            .filter { it.isNotBlank() }
            .joinToString(", ") +
            if (pinCode.trim().isNotBlank()) " - ${pinCode.trim()}" else ""
    }
}

object MonetizationEngine {
    // One-time Monetization Setup & Shorts eligibility thresholds
    const val MIN_SUBSCRIBERS_ELIGIBLE = 500L
    const val SETUP_MIN_SUBSCRIBERS_ELIGIBLE = 500L
    const val SETUP_MIN_TOTAL_VIEWS_ELIGIBLE = 100_000L
    const val SHORTS_MIN_SUBSCRIBERS_ELIGIBLE = 500L
    const val SHORTS_MIN_VIEWS_ELIGIBLE = 100_000L

    // Long-Format automatic monetization thresholds (1,000 subscribers/followers + 2,000 watch hours)
    const val LONG_MIN_SUBSCRIBERS_ELIGIBLE = 1_000L
    const val LONG_MIN_WATCH_HOURS_ELIGIBLE = 2_000.0

    const val SHORTS_AD_MIN_VIEWS = 500L
    const val LONG_AD_MIN_VIEWS = 200L

    const val SHORTS_CREATOR_PERCENT = 70
    const val SHORTS_PLATFORM_PERCENT = 30
    const val LONG_CREATOR_PERCENT = 65
    const val LONG_PLATFORM_PERCENT = 35
    const val LIVE_CHEER_CREATOR_PERCENT = 70
    const val LIVE_CHEER_PLATFORM_PERCENT = 30
    const val MEMBERSHIP_CREATOR_PERCENT = 70
    const val MEMBERSHIP_PLATFORM_PERCENT = 30
    const val PRE_MONETIZATION_CREATOR_PERCENT = 0
    const val PRE_MONETIZATION_PLATFORM_PERCENT = 100

    const val SHORTS_CREATOR_SHARE = 0.70
    const val SHORTS_PLATFORM_SHARE = 0.30
    const val LONG_CREATOR_SHARE = 0.65
    const val LONG_PLATFORM_SHARE = 0.35
    const val LIVE_CHEER_CREATOR_SHARE = 0.70
    const val MEMBERSHIP_CREATOR_SHARE = 0.70
    const val PRE_MONETIZATION_CREATOR_SHARE = 0.0
    const val PRE_MONETIZATION_PLATFORM_SHARE = 1.00

    const val PAYOUT_THRESHOLD_USD = 50.0

    fun computeLiveCheerSplit(grossAmountUsd: Double): CreatorSupportSplit {
        val safeGross = roundMicroUsd(grossAmountUsd.coerceIn(0.01, 250.0))
        val creatorUsd = roundMicroUsd(safeGross * LIVE_CHEER_CREATOR_SHARE)
        val platformUsd = roundMicroUsd((safeGross - creatorUsd).coerceAtLeast(0.0))
        return CreatorSupportSplit(
            grossAmountUsd = safeGross,
            creatorSharePercent = LIVE_CHEER_CREATOR_PERCENT,
            platformSharePercent = LIVE_CHEER_PLATFORM_PERCENT,
            creatorShareUsd = creatorUsd,
            platformCommissionUsd = platformUsd
        )
    }

    fun computeChannelMembershipSplit(monthlyPriceUsd: Double): CreatorSupportSplit {
        val safePrice = roundMicroUsd(monthlyPriceUsd.coerceIn(0.01, 100.0))
        val creatorUsd = roundMicroUsd(safePrice * MEMBERSHIP_CREATOR_SHARE)
        val platformUsd = roundMicroUsd((safePrice - creatorUsd).coerceAtLeast(0.0))
        return CreatorSupportSplit(
            grossAmountUsd = safePrice,
            creatorSharePercent = MEMBERSHIP_CREATOR_PERCENT,
            platformSharePercent = MEMBERSHIP_PLATFORM_PERCENT,
            creatorShareUsd = creatorUsd,
            platformCommissionUsd = platformUsd
        )
    }

    const val BANNER_IMPRESSION_LONG_USD = 0.004
    const val BANNER_IMPRESSION_SHORTS_USD = 0.0012
    const val INTERSTITIAL_IMPRESSION_LONG_USD = 0.015
    const val INTERSTITIAL_IMPRESSION_SHORTS_USD = 0.006
    const val IMA_PREROLL_LONG_USD = 0.022
    const val IMA_MIDROLL_LONG_USD = 0.024
    const val SHORTS_SPONSORED_VERTICAL_USD = 0.0085

    private const val SHORTS_ESTIMATED_RPM_USD = 0.12
    private const val LONG_FORMAT_ESTIMATED_RPM_USD = 2.40

    fun isMonetizationSetupUnlocked(subscribers: Long, totalViews: Long): Boolean {
        return subscribers >= SETUP_MIN_SUBSCRIBERS_ELIGIBLE &&
            totalViews >= SETUP_MIN_TOTAL_VIEWS_ELIGIBLE
    }

    fun isMonetizationSetupUnlocked(profile: UserProfile): Boolean {
        return isMonetizationSetupUnlocked(
            subscribers = profile.subscriberCount,
            totalViews = maxOf(profile.totalViews, profile.shortsViews)
        )
    }

    fun isShortsThresholdMet(subscribers: Long, totalViews: Long, shortsViews: Long = totalViews): Boolean {
        return subscribers >= SHORTS_MIN_SUBSCRIBERS_ELIGIBLE &&
            maxOf(totalViews, shortsViews) >= SHORTS_MIN_VIEWS_ELIGIBLE
    }

    fun isShortsMonetized(
        subscribers: Long,
        shortsViews: Long,
        totalViews: Long = shortsViews,
        setupStatus: MonetizationSetupStatus = MonetizationSetupStatus.APPROVED
    ): Boolean {
        return isShortsThresholdMet(subscribers, totalViews, shortsViews) &&
            setupStatus == MonetizationSetupStatus.APPROVED
    }

    fun isLongFormatMonetized(subscribers: Long, watchHours: Double): Boolean {
        return subscribers >= LONG_MIN_SUBSCRIBERS_ELIGIBLE &&
            watchHours >= LONG_MIN_WATCH_HOURS_ELIGIBLE
    }

    fun isAnyFormatMonetized(
        subscribers: Long,
        shortsViews: Long,
        watchHours: Double,
        totalViews: Long = shortsViews,
        setupStatus: MonetizationSetupStatus = MonetizationSetupStatus.APPROVED
    ): Boolean {
        return isShortsMonetized(subscribers, shortsViews, totalViews, setupStatus) ||
            isLongFormatMonetized(subscribers, watchHours)
    }

    fun isMonetizationRevokedByStrikes(profile: UserProfile): Boolean {
        return profile.accountSuspended || !profile.monetizationEnabled || profile.strikeCount >= 3
    }

    fun isAnyFormatMonetized(profile: UserProfile): Boolean {
        if (isMonetizationRevokedByStrikes(profile)) return false
        val shortsActive = profile.shortsMonetized || isShortsMonetized(
            subscribers = profile.subscriberCount,
            shortsViews = profile.shortsViews,
            totalViews = profile.totalViews,
            setupStatus = profile.monetizationSetupStatus
        )
        val longActive = profile.longFormatMonetized || isLongFormatMonetized(
            subscribers = profile.subscriberCount,
            watchHours = profile.watchHours
        )
        return shortsActive || longActive
    }

    fun isFormatMonetized(creator: Channel, formatType: VideoFormatType): Boolean {
        return when (formatType) {
            VideoFormatType.SHORTS -> creator.shortsMonetized || isShortsMonetized(
                subscribers = creator.subscriberCount,
                shortsViews = creator.shortsViews,
                totalViews = creator.totalViews,
                setupStatus = creator.monetizationSetupStatus
            )
            VideoFormatType.LONG_FORMAT -> creator.longFormatMonetized || isLongFormatMonetized(
                subscribers = creator.subscriberCount,
                watchHours = creator.watchHours
            )
        }
    }

    fun isVideoMonetizationOn(creator: Channel, formatType: VideoFormatType): Boolean {
        return isFormatMonetized(creator, formatType)
    }

    fun resolveTier(shortsMonetized: Boolean, longFormatMonetized: Boolean): ChannelMonetizationTier {
        return when {
            shortsMonetized && longFormatMonetized -> ChannelMonetizationTier.BOTH_ACTIVE
            shortsMonetized -> ChannelMonetizationTier.SHORTS_ONLY
            longFormatMonetized -> ChannelMonetizationTier.LONG_FORMAT_ONLY
            else -> ChannelMonetizationTier.IN_PROGRESS
        }
    }

    fun resolveTier(channel: Channel): ChannelMonetizationTier {
        return resolveTier(
            shortsMonetized = isFormatMonetized(channel, VideoFormatType.SHORTS),
            longFormatMonetized = isFormatMonetized(channel, VideoFormatType.LONG_FORMAT)
        )
    }

    fun resolveTier(profile: UserProfile): ChannelMonetizationTier {
        if (isMonetizationRevokedByStrikes(profile)) return ChannelMonetizationTier.IN_PROGRESS
        val shortsActive = profile.shortsMonetized || isShortsMonetized(
            subscribers = profile.subscriberCount,
            shortsViews = profile.shortsViews,
            totalViews = profile.totalViews,
            setupStatus = profile.monetizationSetupStatus
        )
        val longActive = profile.longFormatMonetized || isLongFormatMonetized(
            subscribers = profile.subscriberCount,
            watchHours = profile.watchHours
        )
        return resolveTier(
            shortsMonetized = shortsActive,
            longFormatMonetized = longActive
        )
    }

    fun shouldRunAdsOnVideo(video: VideoItem): Boolean {
        return when (video.formatType) {
            VideoFormatType.SHORTS -> video.viewCount >= SHORTS_AD_MIN_VIEWS
            VideoFormatType.LONG_FORMAT -> video.viewCount >= LONG_AD_MIN_VIEWS
        }
    }

    fun shouldRunAdsOnShort(shortItem: ShortItem): Boolean {
        return shortItem.viewCount >= SHORTS_AD_MIN_VIEWS
    }

    fun shouldRunAds(formatType: VideoFormatType, viewCount: Long): Boolean {
        val threshold = if (formatType == VideoFormatType.SHORTS) {
            SHORTS_AD_MIN_VIEWS
        } else {
            LONG_AD_MIN_VIEWS
        }
        return viewCount >= threshold
    }

    fun isAdSurfaceAllowed(surface: VizmoAdSurface): Boolean {
        return surface == VizmoAdSurface.LONG_FORMAT_PLAYER ||
            surface == VizmoAdSurface.SHORTS_VERTICAL_FEED
    }

    fun canDisplayAdOnSurface(
        surface: VizmoAdSurface,
        isPlayerExpanded: Boolean,
        isActivelyPlaying: Boolean,
        formatType: VideoFormatType,
        viewCount: Long,
        shortsScrollCount: Int = 0
    ): Boolean {
        if (!isAdSurfaceAllowed(surface) || !shouldRunAds(formatType, viewCount)) {
            return false
        }
        return when (surface) {
            VizmoAdSurface.LONG_FORMAT_PLAYER -> isPlayerExpanded && isActivelyPlaying
            VizmoAdSurface.SHORTS_VERTICAL_FEED -> isActivelyPlaying && shortsScrollCount >= 1
            VizmoAdSurface.BROWSE_FEED_OR_NAVIGATION -> false
        }
    }

    fun shouldTriggerInterstitialBreak(
        surface: VizmoAdSurface,
        isPlayerExpanded: Boolean,
        isActivelyPlaying: Boolean,
        formatType: VideoFormatType,
        viewCount: Long,
        shortsScrollCount: Int = 0
    ): Boolean {
        if (!canDisplayAdOnSurface(
                surface = surface,
                isPlayerExpanded = isPlayerExpanded,
                isActivelyPlaying = isActivelyPlaying,
                formatType = formatType,
                viewCount = viewCount,
                shortsScrollCount = shortsScrollCount
            )
        ) {
            return false
        }
        return when (surface) {
            VizmoAdSurface.LONG_FORMAT_PLAYER -> true
            VizmoAdSurface.SHORTS_VERTICAL_FEED -> shortsScrollCount >= 2
            VizmoAdSurface.BROWSE_FEED_OR_NAVIGATION -> false
        }
    }

    fun evaluateRevenueBeneficiary(
        creator: Channel,
        formatType: VideoFormatType,
        viewCount: Long
    ): RevenueBeneficiary {
        if (!shouldRunAds(formatType, viewCount)) return RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD

        return if (isFormatMonetized(creator, formatType)) {
            RevenueBeneficiary.CREATOR_PARTNER
        } else {
            RevenueBeneficiary.PLATFORM_ADMOB
        }
    }

    fun evaluateAdImpressionGrossUsd(
        formatType: VideoFormatType,
        isInterstitial: Boolean = false
    ): Double {
        return evaluateAdImpressionGrossUsd(
            formatType = formatType,
            adFormat = when {
                isInterstitial && formatType == VideoFormatType.SHORTS -> VizmoAdFormat.SHORTS_VERTICAL_INTERSTITIAL
                isInterstitial -> VizmoAdFormat.LONG_FORMAT_VIDEO_INTERSTITIAL
                else -> VizmoAdFormat.IN_PLAYER_BANNER
            }
        )
    }

    fun evaluateAdImpressionGrossUsd(
        formatType: VideoFormatType,
        adFormat: VizmoAdFormat
    ): Double {
        return when (adFormat) {
            VizmoAdFormat.IMA_PREROLL_VIDEO -> IMA_PREROLL_LONG_USD
            VizmoAdFormat.IMA_MIDROLL_VIDEO -> IMA_MIDROLL_LONG_USD
            VizmoAdFormat.LONG_FORMAT_VIDEO_INTERSTITIAL -> INTERSTITIAL_IMPRESSION_LONG_USD
            VizmoAdFormat.SHORTS_VERTICAL_INTERSTITIAL -> INTERSTITIAL_IMPRESSION_SHORTS_USD
            VizmoAdFormat.SHORTS_SPONSORED_NATIVE -> SHORTS_SPONSORED_VERTICAL_USD
            VizmoAdFormat.IN_PLAYER_BANNER -> if (formatType == VideoFormatType.SHORTS) {
                BANNER_IMPRESSION_SHORTS_USD
            } else {
                BANNER_IMPRESSION_LONG_USD
            }
        }
    }

    fun resolveCentralCollectionDestination(
        beneficiary: RevenueBeneficiary,
        adSensePublisherId: String
    ): String {
        return when (beneficiary) {
            RevenueBeneficiary.PLATFORM_ADMOB -> "100% -> Platform Owner AdSense ($adSensePublisherId)"
            RevenueBeneficiary.CREATOR_PARTNER -> "Auto-Split Active · Settled via AdSense ($adSensePublisherId)"
            RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD -> "Below ad view threshold"
        }
    }

    fun resolveRevenueSplit(
        creator: Channel,
        formatType: VideoFormatType,
        viewCount: Long,
        grossRevenueUsd: Double
    ): RevenueSplitAllocation {
        val beneficiary = evaluateRevenueBeneficiary(creator, formatType, viewCount)
        return resolveRevenueSplitForBeneficiary(
            beneficiary = beneficiary,
            formatType = formatType,
            grossRevenueUsd = grossRevenueUsd
        )
    }

    fun resolveRevenueSplitForStatus(
        isFormatMonetized: Boolean,
        formatType: VideoFormatType,
        viewCount: Long,
        grossRevenueUsd: Double
    ): RevenueSplitAllocation {
        val beneficiary = when {
            !shouldRunAds(formatType, viewCount) -> RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD
            isFormatMonetized -> RevenueBeneficiary.CREATOR_PARTNER
            else -> RevenueBeneficiary.PLATFORM_ADMOB
        }
        return resolveRevenueSplitForBeneficiary(
            beneficiary = beneficiary,
            formatType = formatType,
            grossRevenueUsd = grossRevenueUsd
        )
    }

    private fun resolveRevenueSplitForBeneficiary(
        beneficiary: RevenueBeneficiary,
        formatType: VideoFormatType,
        grossRevenueUsd: Double
    ): RevenueSplitAllocation {
        val safeGross = roundMicroUsd(grossRevenueUsd.coerceIn(0.0, 5.0))
        return when (beneficiary) {
            RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD -> RevenueSplitAllocation(
                beneficiary = beneficiary,
                formatType = formatType,
                creatorSharePercent = 0,
                platformSharePercent = 0,
                grossRevenueUsd = 0.0,
                creatorRevenueUsd = 0.0,
                platformRevenueUsd = 0.0,
                splitSummaryLabel = "No ads below view threshold"
            )

            RevenueBeneficiary.PLATFORM_ADMOB -> RevenueSplitAllocation(
                beneficiary = beneficiary,
                formatType = formatType,
                creatorSharePercent = PRE_MONETIZATION_CREATOR_PERCENT,
                platformSharePercent = PRE_MONETIZATION_PLATFORM_PERCENT,
                grossRevenueUsd = safeGross,
                creatorRevenueUsd = 0.0,
                platformRevenueUsd = safeGross,
                splitSummaryLabel = "100% Platform AdMob (Ops & Hosting)"
            )

            RevenueBeneficiary.CREATOR_PARTNER -> when (formatType) {
                VideoFormatType.SHORTS -> {
                    val creatorShare = roundMicroUsd(safeGross * SHORTS_CREATOR_SHARE)
                    val platformShare = roundMicroUsd((safeGross - creatorShare).coerceAtLeast(0.0))
                    RevenueSplitAllocation(
                        beneficiary = beneficiary,
                        formatType = formatType,
                        creatorSharePercent = SHORTS_CREATOR_PERCENT,
                        platformSharePercent = SHORTS_PLATFORM_PERCENT,
                        grossRevenueUsd = safeGross,
                        creatorRevenueUsd = creatorShare,
                        platformRevenueUsd = platformShare,
                        splitSummaryLabel = "70% Creator / 30% Vizmo"
                    )
                }

                VideoFormatType.LONG_FORMAT -> {
                    val creatorShare = roundMicroUsd(safeGross * LONG_CREATOR_SHARE)
                    val platformShare = roundMicroUsd((safeGross - creatorShare).coerceAtLeast(0.0))
                    RevenueSplitAllocation(
                        beneficiary = beneficiary,
                        formatType = formatType,
                        creatorSharePercent = LONG_CREATOR_PERCENT,
                        platformSharePercent = LONG_PLATFORM_PERCENT,
                        grossRevenueUsd = safeGross,
                        creatorRevenueUsd = creatorShare,
                        platformRevenueUsd = platformShare,
                        splitSummaryLabel = "65% Creator / 35% Vizmo"
                    )
                }
            }
        }
    }

    fun estimateCreatorEarningsUsd(profile: UserProfile): Double {
        val shortsEligible = profile.shortsMonetized || isShortsMonetized(
            subscribers = profile.subscriberCount,
            shortsViews = profile.shortsViews,
            totalViews = profile.totalViews,
            setupStatus = profile.monetizationSetupStatus
        )
        val longEligible = profile.longFormatMonetized || isLongFormatMonetized(
            subscribers = profile.subscriberCount,
            watchHours = profile.watchHours
        )
        val longFormatViews = (profile.totalViews - profile.shortsViews).coerceAtLeast(0L)
        val shortsRevenue = if (shortsEligible) {
            (profile.shortsViews.toDouble() / 1000.0) * SHORTS_ESTIMATED_RPM_USD * SHORTS_CREATOR_SHARE
        } else {
            0.0
        }
        val longRevenue = if (longEligible) {
            (longFormatViews.toDouble() / 1000.0) * LONG_FORMAT_ESTIMATED_RPM_USD * LONG_CREATOR_SHARE
        } else {
            0.0
        }
        val estimatedFromViews = roundMicroUsd(shortsRevenue + longRevenue)
        return maxOf(profile.lifetimeCreatorEarningsUsd, estimatedFromViews)
    }

    const val AD_REVENUE_PAYOUT_DAY = 5
    const val AD_REVENUE_MIN_THRESHOLD_USD = 50.0
    const val FAN_FUNDING_PAYOUT_DAY = 15
    const val FAN_FUNDING_MIN_THRESHOLD_INR = 2000.0
    const val USD_TO_INR_RATE = 84.0
    const val MASTER_ADMIN_EMAIL = "karmakarsonali769@gmail.com"

    fun isMasterAdminEmail(email: String?): Boolean {
        return email?.trim()?.equals(MASTER_ADMIN_EMAIL, ignoreCase = true) == true
    }

    fun usdToInr(amountUsd: Double): Double {
        return kotlin.math.round(amountUsd.coerceAtLeast(0.0) * USD_TO_INR_RATE * 100.0) / 100.0
    }

    fun inrToUsd(amountInr: Double): Double {
        return roundMicroUsd(amountInr.coerceAtLeast(0.0) / USD_TO_INR_RATE)
    }

    fun isPayoutThresholdReached(balanceUsd: Double): Boolean {
        return balanceUsd + 1e-6 >= PAYOUT_THRESHOLD_USD
    }

    fun isAdRevenueThresholdReached(adRevenueUsd: Double): Boolean {
        return adRevenueUsd + 1e-6 >= AD_REVENUE_MIN_THRESHOLD_USD
    }

    fun adRevenueProgress(adRevenueUsd: Double): Float {
        return (adRevenueUsd / AD_REVENUE_MIN_THRESHOLD_USD).toFloat().coerceIn(0f, 1f)
    }

    fun remainingAdRevenueUsd(adRevenueUsd: Double): Double {
        return (AD_REVENUE_MIN_THRESHOLD_USD - adRevenueUsd).coerceAtLeast(0.0)
    }

    fun isFanFundingThresholdReached(fanFundingInr: Double): Boolean {
        return fanFundingInr + 1e-6 >= FAN_FUNDING_MIN_THRESHOLD_INR
    }

    fun fanFundingProgress(fanFundingInr: Double): Float {
        return (fanFundingInr / FAN_FUNDING_MIN_THRESHOLD_INR).toFloat().coerceIn(0f, 1f)
    }

    fun remainingFanFundingInr(fanFundingInr: Double): Double {
        return (FAN_FUNDING_MIN_THRESHOLD_INR - fanFundingInr).coerceAtLeast(0.0)
    }

    fun currentBillingCycleKey(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", year, month)
    }

    fun isTodayScheduleDay(scheduleDay: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return cal.get(Calendar.DAY_OF_MONTH) == scheduleDay
    }

    fun nextMonthlyPayoutDateLabel(
        scheduleDay: Int,
        rolloverToNextMonth: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayDay = cal.get(Calendar.DAY_OF_MONTH)
        if (rolloverToNextMonth || todayDay > scheduleDay) {
            cal.add(Calendar.MONTH, 1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, scheduleDay.coerceAtMost(maxDay))
        val formatter = SimpleDateFormat("d MMM yyyy", Locale.US)
        return formatter.format(cal.time)
    }

    fun automatedPayoutRequestId(uid: String, stream: PayoutStream, billingCycle: String = currentBillingCycleKey()): String {
        val safeUid = uid.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(48)
        val safeCycle = billingCycle.replace("-", "")
        val prefix = if (stream == PayoutStream.FAN_FUNDING) "auto_fan" else "auto_ad"
        return "${prefix}_${safeUid}_${safeCycle}"
    }

    fun payoutProgress(balanceUsd: Double): Float {
        return (balanceUsd / PAYOUT_THRESHOLD_USD).toFloat().coerceIn(0f, 1f)
    }

    fun remainingUntilPayoutUsd(balanceUsd: Double): Double {
        return (PAYOUT_THRESHOLD_USD - balanceUsd).coerceAtLeast(0.0)
    }

    fun roundMicroUsd(amountUsd: Double): Double {
        return kotlin.math.round(amountUsd.coerceAtLeast(0.0) * 10_000.0) / 10_000.0
    }

    fun formatUsd(amountUsd: Double): String {
        val formatter = NumberFormat.getCurrencyInstance(Locale.US)
        return formatter.format(amountUsd.coerceAtLeast(0.0))
    }

    fun formatInr(amountInr: Double): String {
        val rounded = kotlin.math.round(amountInr.coerceAtLeast(0.0)).toLong()
        val nf = NumberFormat.getNumberInstance(Locale("en", "IN"))
        return "₹${nf.format(rounded)}"
    }

    fun subscriberProgress(profile: UserProfile): Float {
        return (profile.subscriberCount.toFloat() / SETUP_MIN_SUBSCRIBERS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    }

    fun longSubscriberProgress(profile: UserProfile): Float {
        return (profile.subscriberCount.toFloat() / LONG_MIN_SUBSCRIBERS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    }

    fun totalViewsProgress(profile: UserProfile): Float {
        val effectiveViews = maxOf(profile.totalViews, profile.shortsViews)
        return (effectiveViews.toFloat() / SETUP_MIN_TOTAL_VIEWS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    }

    fun shortsViewsProgress(profile: UserProfile): Float {
        val effectiveViews = maxOf(profile.totalViews, profile.shortsViews)
        return (effectiveViews.toFloat() / SHORTS_MIN_VIEWS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    }

    fun watchHoursProgress(profile: UserProfile): Float {
        return (profile.watchHours / LONG_MIN_WATCH_HOURS_ELIGIBLE).toFloat().coerceIn(0f, 1f)
    }
}

data class RevenueSplitAllocation(
    val beneficiary: RevenueBeneficiary,
    val formatType: VideoFormatType,
    val creatorSharePercent: Int,
    val platformSharePercent: Int,
    val grossRevenueUsd: Double,
    val creatorRevenueUsd: Double,
    val platformRevenueUsd: Double,
    val splitSummaryLabel: String
)

data class CreatorSupportSplit(
    val grossAmountUsd: Double,
    val creatorSharePercent: Int,
    val platformSharePercent: Int,
    val creatorShareUsd: Double,
    val platformCommissionUsd: Double
)
