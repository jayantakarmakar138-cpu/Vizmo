package com.example.data

import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * Centralized input validation, sliding-window rate limiting, and anti-tampering guard
 * for Vizmo monetization, creator payout details, ad impressions, and withdrawal requests.
 *
 * All limits here are client-side defense-in-depth mirrors of the authoritative
 * server-side Firestore Security Rules (`firestore.rules`).
 */
object VizmoSecurityGuard {

    const val MAX_AD_IMPRESSION_GROSS_USD: Double = 0.50
    const val MIN_AD_REVENUE_PAYOUT_USD: Double = 50.0
    const val MAX_PAYOUT_USD: Double = 100_000.0
    const val MIN_FAN_FUNDING_PAYOUT_INR: Double = 2_000.0
    const val MAX_PAYOUT_INR: Double = 10_000_000.0
    const val REVENUE_SPLIT_TOLERANCE_USD: Double = 0.001

    private const val AD_IMPRESSION_COOLDOWN_MS: Long = 5_000L
    private const val AD_IMPRESSION_WINDOW_MS: Long = 60_000L
    private const val AD_IMPRESSION_MAX_PER_WINDOW: Int = 10

    private const val WITHDRAWAL_COOLDOWN_MS: Long = 60_000L
    private const val WITHDRAWAL_WINDOW_MS: Long = 3_600_000L
    private const val WITHDRAWAL_MAX_PER_WINDOW: Int = 3

    private const val KYC_COOLDOWN_MS: Long = 30_000L
    private const val KYC_WINDOW_MS: Long = 3_600_000L
    private const val KYC_MAX_PER_WINDOW: Int = 5

    private const val CHECKOUT_COOLDOWN_MS: Long = 3_000L
    private const val CHECKOUT_WINDOW_MS: Long = 60_000L
    private const val CHECKOUT_MAX_PER_WINDOW: Int = 6

    private val BANK_ACCOUNT_REGEX = Regex("^[0-9]{9,18}$")
    private val IFSC_REGEX = Regex("^[A-Z]{4}0[A-Z0-9]{6}$")
    private val PAN_REGEX = Regex("^[A-Z]{5}[0-9]{4}[A-Z]$")
    private val UPI_ID_REGEX = Regex("^[a-zA-Z0-9._\\-]{2,64}@[a-zA-Z0-9]{2,32}$")
    private val PIN_REGEX = Regex("^[1-9][0-9]{5}$")
    private val PHONE_REGEX = Regex("^[6-9][0-9]{9}$")
    private val CONTROL_CHARS_REGEX = Regex("[\\p{Cntrl}&&[^\\n\\t]]")

    private val actionTimestamps = ConcurrentHashMap<String, ArrayDeque<Long>>()

    sealed class ValidationResult {
        data object Valid : ValidationResult()
        data class Rejected(val reason: String) : ValidationResult()
    }

    /** Clears in-memory sliding-window buckets (primarily for deterministic unit testing). */
    fun resetRateLimitsForTest() {
        actionTimestamps.clear()
    }

    fun isValidBankAccountNumber(raw: String): Boolean =
        BANK_ACCOUNT_REGEX.matches(raw.trim().replace(" ", ""))

    fun isValidIndianIfsc(raw: String): Boolean =
        IFSC_REGEX.matches(raw.trim().uppercase())

    fun isValidIndianPan(raw: String): Boolean =
        PAN_REGEX.matches(raw.trim().uppercase())

    fun isValidUpiId(raw: String): Boolean =
        UPI_ID_REGEX.matches(raw.trim())

    fun isValidIndianPin(raw: String): Boolean =
        PIN_REGEX.matches(raw.trim())

    fun isValidIndianPhone(raw: String): Boolean =
        PHONE_REGEX.matches(raw.trim().filter { it.isDigit() })

    fun sanitizePlainText(input: String, maxLength: Int): String =
        input
            .replace(CONTROL_CHARS_REGEX, "")
            .trim()
            .take(maxLength.coerceAtLeast(0))

    /**
     * Validates creator payout/KYC details before any Firestore write.
     * Supports Bank Account + IFSC + PAN, with optional validated UPI ID.
     */
    fun validatePayoutDetails(
        accountHolderName: String,
        bankName: String,
        accountNumber: String,
        ifscCode: String,
        panNumber: String,
        upiId: String? = null,
        pinCode: String? = null,
        contactPhone: String? = null
    ): ValidationResult {
        val cleanHolder = sanitizePlainText(accountHolderName, 100)
        if (cleanHolder.length < 2) {
            return ValidationResult.Rejected("Account holder name must be at least 2 characters.")
        }
        val cleanBank = sanitizePlainText(bankName, 100)
        if (cleanBank.length < 2) {
            return ValidationResult.Rejected("Bank name must be at least 2 characters.")
        }
        if (!isValidBankAccountNumber(accountNumber)) {
            return ValidationResult.Rejected("Bank account number must be 9 to 18 digits.")
        }
        if (!isValidIndianIfsc(ifscCode)) {
            return ValidationResult.Rejected("IFSC code must match Indian bank format (e.g., SBIN0001234).")
        }
        if (!isValidIndianPan(panNumber)) {
            return ValidationResult.Rejected("PAN number must match 10-character Indian PAN format.")
        }
        if (!upiId.isNullOrBlank() && !isValidUpiId(upiId)) {
            return ValidationResult.Rejected("UPI ID format is invalid (e.g., creator@upi).")
        }
        if (!pinCode.isNullOrBlank() && !isValidIndianPin(pinCode)) {
            return ValidationResult.Rejected("PIN code must be a valid 6-digit Indian postal code.")
        }
        if (!contactPhone.isNullOrBlank() && !isValidIndianPhone(contactPhone)) {
            return ValidationResult.Rejected("Contact phone must be a valid 10-digit Indian mobile number.")
        }
        return ValidationResult.Valid
    }

    /**
     * Validates an ad impression event before writing to `ad_reports` or `revenue_ledger`.
     * Blocks self-impression farming, inflated gross amounts, NaN/Infinity values, and tampered splits.
     */
    fun validateAdImpressionEvent(
        viewerUserId: String,
        creatorId: String,
        videoId: String,
        formatType: String,
        beneficiary: String,
        grossRevenueUsd: Double,
        creatorRevenueUsd: Double,
        platformRevenueUsd: Double,
        impressionsCount: Int = 1
    ): ValidationResult {
        if (viewerUserId.isBlank() || creatorId.isBlank() || videoId.isBlank()) {
            return ValidationResult.Rejected("Missing viewer, creator, or video identifier.")
        }
        if (viewerUserId == creatorId) {
            return ValidationResult.Rejected("Self-impression ad farming is not permitted.")
        }
        if (impressionsCount != 1) {
            return ValidationResult.Rejected("Each ad report must record exactly 1 impression.")
        }
        if (!grossRevenueUsd.isFinite() || !creatorRevenueUsd.isFinite() || !platformRevenueUsd.isFinite()) {
            return ValidationResult.Rejected("Ad revenue values must be finite numbers.")
        }
        if (grossRevenueUsd <= 0.0 || grossRevenueUsd > MAX_AD_IMPRESSION_GROSS_USD) {
            return ValidationResult.Rejected("Ad impression gross revenue exceeds the allowed per-impression cap.")
        }
        if (creatorRevenueUsd < 0.0 || platformRevenueUsd < 0.0) {
            return ValidationResult.Rejected("Revenue split values cannot be negative.")
        }
        val expectedCreatorShare = when {
            beneficiary == "PLATFORM_ADMOB" -> 0.0
            beneficiary == "CREATOR_PARTNER" && formatType == "SHORTS" -> grossRevenueUsd * 0.70
            beneficiary == "CREATOR_PARTNER" && formatType == "LONG_FORMAT" -> grossRevenueUsd * 0.65
            else -> return ValidationResult.Rejected("Invalid beneficiary or format type.")
        }
        if (abs(creatorRevenueUsd - expectedCreatorShare) > REVENUE_SPLIT_TOLERANCE_USD) {
            return ValidationResult.Rejected("Tampered creator revenue share detected.")
        }
        if (abs((creatorRevenueUsd + platformRevenueUsd) - grossRevenueUsd) > REVENUE_SPLIT_TOLERANCE_USD) {
            return ValidationResult.Rejected("Revenue split sum does not match gross revenue.")
        }
        return ValidationResult.Valid
    }

    /**
     * Validates a creator withdrawal request against authoritative server-verified balance and KYC status.
     */
    fun validateWithdrawalRequest(
        requestedAmountUsd: Double,
        requestedAmountInr: Double?,
        payoutStream: String,
        verifiedServerBalanceUsd: Double,
        verifiedServerBalanceInr: Double?,
        verifiedPayoutStatus: String
    ): ValidationResult {
        if (!requestedAmountUsd.isFinite() || !verifiedServerBalanceUsd.isFinite()) {
            return ValidationResult.Rejected("Withdrawal amount must be a finite number.")
        }
        if (verifiedPayoutStatus.lowercase() != "verified") {
            return ValidationResult.Rejected("KYC and bank payout details must be verified by Vizmo Master before withdrawing.")
        }
        if (payoutStream == "fan_funding") {
            val inr = requestedAmountInr
                ?: return ValidationResult.Rejected("Fan-funding withdrawals require an INR amount.")
            if (!inr.isFinite() || inr < MIN_FAN_FUNDING_PAYOUT_INR || inr > MAX_PAYOUT_INR) {
                return ValidationResult.Rejected("Fan-funding withdrawal must be between ₹2,000 and ₹1,00,00,000.")
            }
            if (verifiedServerBalanceInr != null && inr > verifiedServerBalanceInr + 0.01) {
                return ValidationResult.Rejected("Requested INR withdrawal exceeds server-verified fan-funding balance.")
            }
        } else {
            if (requestedAmountUsd < MIN_AD_REVENUE_PAYOUT_USD || requestedAmountUsd > MAX_PAYOUT_USD) {
                return ValidationResult.Rejected("Ad revenue withdrawal must be between $50 and $100,000.")
            }
        }
        if (requestedAmountUsd > verifiedServerBalanceUsd + 0.01) {
            return ValidationResult.Rejected("Requested withdrawal exceeds your server-verified wallet balance.")
        }
        return ValidationResult.Valid
    }

    fun checkAdImpressionRateLimit(
        userId: String,
        videoId: String,
        nowMs: Long = System.currentTimeMillis()
    ): ValidationResult = evaluateSlidingWindow(
        bucketKey = "ad_impression:$userId:$videoId",
        cooldownMs = AD_IMPRESSION_COOLDOWN_MS,
        windowMs = AD_IMPRESSION_WINDOW_MS,
        maxPerWindow = AD_IMPRESSION_MAX_PER_WINDOW,
        nowMs = nowMs,
        cooldownMessage = "Ad impression rate limit active for this video.",
        windowMessage = "Too many ad impressions recorded in the last minute."
    )

    fun checkWithdrawalRateLimit(
        userId: String,
        nowMs: Long = System.currentTimeMillis()
    ): ValidationResult = evaluateSlidingWindow(
        bucketKey = "withdrawal:$userId",
        cooldownMs = WITHDRAWAL_COOLDOWN_MS,
        windowMs = WITHDRAWAL_WINDOW_MS,
        maxPerWindow = WITHDRAWAL_MAX_PER_WINDOW,
        nowMs = nowMs,
        cooldownMessage = "Please wait 60 seconds before submitting another payout request.",
        windowMessage = "Hourly payout request limit reached. Please try again later."
    )

    fun checkKycSubmissionRateLimit(
        userId: String,
        nowMs: Long = System.currentTimeMillis()
    ): ValidationResult = evaluateSlidingWindow(
        bucketKey = "kyc_submit:$userId",
        cooldownMs = KYC_COOLDOWN_MS,
        windowMs = KYC_WINDOW_MS,
        maxPerWindow = KYC_MAX_PER_WINDOW,
        nowMs = nowMs,
        cooldownMessage = "Please wait 30 seconds before updating KYC details again.",
        windowMessage = "Too many KYC updates in the last hour. Please try again later."
    )

    fun checkPaymentCheckoutRateLimit(
        userId: String,
        nowMs: Long = System.currentTimeMillis()
    ): ValidationResult = evaluateSlidingWindow(
        bucketKey = "checkout:$userId",
        cooldownMs = CHECKOUT_COOLDOWN_MS,
        windowMs = CHECKOUT_WINDOW_MS,
        maxPerWindow = CHECKOUT_MAX_PER_WINDOW,
        nowMs = nowMs,
        cooldownMessage = "Please wait a moment before starting another payment.",
        windowMessage = "Too many payment attempts in the last minute."
    )

    private fun evaluateSlidingWindow(
        bucketKey: String,
        cooldownMs: Long,
        windowMs: Long,
        maxPerWindow: Int,
        nowMs: Long,
        cooldownMessage: String,
        windowMessage: String
    ): ValidationResult {
        val deque = actionTimestamps.computeIfAbsent(bucketKey) { ArrayDeque() }
        synchronized(deque) {
            while (deque.isNotEmpty() && (nowMs - deque.first()) > windowMs) {
                deque.removeFirst()
            }
            if (deque.isNotEmpty() && (nowMs - deque.last()) < cooldownMs) {
                return ValidationResult.Rejected(cooldownMessage)
            }
            if (deque.size >= maxPerWindow) {
                return ValidationResult.Rejected(windowMessage)
            }
            deque.addLast(nowMs)
            return ValidationResult.Valid
        }
    }
}
