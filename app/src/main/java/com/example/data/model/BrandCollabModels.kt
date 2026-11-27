package com.example.data.model

enum class BrandCollabStatus(val displayLabel: String) {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    DECLINED("Declined");

    companion object {
        fun fromFirestoreValue(raw: String?): BrandCollabStatus = when (raw?.trim()?.uppercase()) {
            "ACCEPTED" -> ACCEPTED
            "DECLINED" -> DECLINED
            else -> PENDING
        }
    }
}

data class BrandCollabRequest(
    val collabId: String,
    val creatorId: String,
    val creatorName: String,
    val creatorHandle: String,
    val senderUserId: String,
    val senderName: String,
    val brandName: String,
    val contactInfo: String,
    val campaignBrief: String,
    val offeredBudget: String,
    val status: BrandCollabStatus = BrandCollabStatus.PENDING,
    val creatorResponseNote: String? = null,
    val createdAtLabel: String = "Just now",
    val createdAtMillis: Long = System.currentTimeMillis()
)

object BrandCollabValidator {
    const val MIN_POPULAR_SUBSCRIBERS = 500L
    const val MAX_BRAND_NAME_LENGTH = 100
    const val MAX_CONTACT_INFO_LENGTH = 160
    const val MAX_CAMPAIGN_BRIEF_LENGTH = 1000
    const val MAX_OFFERED_BUDGET_LENGTH = 80
    const val MAX_SPONSOR_BRAND_NAME_LENGTH = 80

    fun isEligibleForBrandCollab(channel: Channel): Boolean {
        return channel.isVerified || channel.subscriberCount >= MIN_POPULAR_SUBSCRIBERS
    }

    fun validateSubmission(
        brandName: String,
        contactInfo: String,
        campaignBrief: String,
        offeredBudget: String
    ): String? {
        val cleanBrand = brandName.trim()
        val cleanContact = contactInfo.trim()
        val cleanBrief = campaignBrief.trim()
        val cleanBudget = offeredBudget.trim()

        return when {
            cleanBrand.length < 2 -> "Enter your brand or agency name (at least 2 characters)."
            cleanBrand.length > MAX_BRAND_NAME_LENGTH -> "Brand name must be under $MAX_BRAND_NAME_LENGTH characters."
            cleanContact.length < 3 -> "Provide a valid business email, website, or contact info."
            cleanContact.length > MAX_CONTACT_INFO_LENGTH -> "Contact info must be under $MAX_CONTACT_INFO_LENGTH characters."
            cleanBudget.isEmpty() -> "Enter an offered campaign budget (e.g. ₹25,000 or $500)."
            cleanBudget.length > MAX_OFFERED_BUDGET_LENGTH -> "Budget text must be under $MAX_OFFERED_BUDGET_LENGTH characters."
            cleanBrief.length < 5 -> "Share a short campaign brief (at least 5 characters)."
            cleanBrief.length > MAX_CAMPAIGN_BRIEF_LENGTH -> "Campaign brief must be under $MAX_CAMPAIGN_BRIEF_LENGTH characters."
            else -> null
        }
    }

    fun sanitizeSponsorBrandName(raw: String?): String? {
        return raw?.trim()?.take(MAX_SPONSOR_BRAND_NAME_LENGTH)?.takeIf { it.isNotBlank() }
    }
}
