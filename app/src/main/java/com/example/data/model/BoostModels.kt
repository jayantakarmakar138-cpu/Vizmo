package com.example.data.model

import java.util.Locale

enum class BoostPackageTier(
    val packageId: String,
    val displayName: String,
    val durationLabel: String,
    val durationHours: Int,
    val estimatedReachLabel: String,
    val amountInr: Double,
    val highlightTag: String? = null
) {
    STARTER_24H(
        packageId = "STARTER_24H",
        displayName = "Starter Boost",
        durationLabel = "24 Hours",
        durationHours = 24,
        estimatedReachLabel = "2K - 5K views",
        amountInr = 99.0
    ),
    GROWTH_3D(
        packageId = "GROWTH_3D",
        displayName = "Growth Boost",
        durationLabel = "3 Days",
        durationHours = 72,
        estimatedReachLabel = "8K - 18K views",
        amountInr = 299.0,
        highlightTag = "POPULAR"
    ),
    VIRAL_7D(
        packageId = "VIRAL_7D",
        displayName = "Viral Boost",
        durationLabel = "7 Days",
        durationHours = 168,
        estimatedReachLabel = "25K - 55K views",
        amountInr = 699.0
    ),
    MAX_14D(
        packageId = "MAX_14D",
        displayName = "Max Spotlight",
        durationLabel = "14 Days",
        durationHours = 336,
        estimatedReachLabel = "70K - 150K views",
        amountInr = 1499.0,
        highlightTag = "BEST REACH"
    );

    val formattedPriceInr: String
        get() = formatInr(amountInr)

    companion object {
        fun fromPackageId(raw: String?): BoostPackageTier {
            return entries.firstOrNull { it.packageId.equals(raw?.trim(), ignoreCase = true) }
                ?: GROWTH_3D
        }

        fun formatInr(amount: Double): String {
            val rounded = amount.toLong()
            return if (kotlin.math.abs(amount - rounded.toDouble()) < 0.01) {
                String.format(Locale.US, "\u20B9%,d", rounded)
            } else {
                String.format(Locale.US, "\u20B9%,.2f", amount)
            }
        }
    }
}

data class PlatformFundingBankConfig(
    val accountHolderName: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val ifscCode: String = "",
    val branchName: String = "",
    val upiId: String = "",
    val paymentInstructions: String = "",
    val isActive: Boolean = true,
    val isLoadedFromCloud: Boolean = false
) {
    val isConfigured: Boolean
        get() = accountNumber.isNotBlank() && ifscCode.isNotBlank()
}

data class BoostRequestRecord(
    val id: String,
    val videoId: String,
    val mediaTitle: String,
    val formatType: String,
    val packageId: String,
    val packageName: String,
    val durationHours: Int,
    val estimatedReachLabel: String,
    val amountInr: Double,
    val utrNumber: String,
    val paymentId: String = "",
    val paymentGateway: String = "razorpay",
    val paymentMethod: String = "UPI",
    val voucherNumber: String = "",
    val paymentStatus: String = "captured",
    val status: String,
    val reviewNotes: String? = null,
    val boostExpiresAtMillis: Long = 0L,
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class BoostTargetMedia(
    val mediaId: String,
    val title: String,
    val isShort: Boolean,
    val thumbnailUri: String? = null,
    val accentGradientColors: List<Long> = listOf(0xFF1F1612, 0xFFFF6600),
    val isCurrentlyBoosted: Boolean = false,
    val boostExpiresAtMillis: Long = 0L
)

object BoostValidator {
    private val UTR_REGEX = Regex("^[A-Za-z0-9_\\-\\/]{6,64}$")

    fun normalizeUtr(raw: String): String = raw.trim().replace(" ", "").uppercase(Locale.US)

    fun validateUtr(raw: String): String? {
        val normalized = normalizeUtr(raw)
        return when {
            normalized.isBlank() -> "Enter your payment UTR / Transaction ID"
            normalized.length < 6 -> "UTR / Transaction ID must be at least 6 characters"
            normalized.length > 64 -> "UTR / Transaction ID must be 64 characters or fewer"
            !UTR_REGEX.matches(normalized) -> "Use letters, numbers, '-', '_' or '/' only"
            else -> null
        }
    }
}
