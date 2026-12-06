package com.example.ads

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Central configuration constants for Vizmo's first-party ad network ("Vizmo AdNetwork").
 * Runs alongside existing Google AdMob & Google IMA placements without modifying them.
 */
object VizmoAdNetworkConfig {
    const val AD_UNIT_KEY = "vizmo_pub_jfwixlnrtwq"
    const val NETWORK_NAME = "Vizmo AdNetwork"
    const val REVENUE_RULE = "VIZMO_OWNED_100_PERCENT"
    const val VIZMO_OWNED_REVENUE_PERCENT = 100
    const val PLATFORM_COMMISSION_PERCENT = 0

    // Firestore collection paths in the unified (default) database
    const val COLLECTION_AD_CAMPAIGNS = "ad_campaigns"
    const val COLLECTION_AD_NETWORK_EVENTS = "ad_network_events"
    const val COLLECTION_AD_NETWORK_STATS = "ad_network_stats"

    // Strictly blocked country ISO codes (Pakistan)
    val HARD_BLOCKED_COUNTRIES: Set<String> = setOf("PK", "PAK", "PAKISTAN")
    val HARD_BLOCKED_TIMEZONES: Set<String> = setOf("Asia/Karachi", "PKT")

    // Default estimated eCPM / CPC attribution when a campaign does not specify custom rates
    const val DEFAULT_CPM_USD = 2.40
    const val DEFAULT_CPC_USD = 0.08
}

enum class VizmoAdNetworkFormat(val wireValue: String) {
    NATIVE("native"),
    BANNER("banner"),
    INTERSTITIAL("interstitial"),
    ALL("all");

    companion object {
        fun fromWire(raw: String?): VizmoAdNetworkFormat {
            return when (raw?.trim()?.lowercase()) {
                "native", "native_feed", "feed" -> NATIVE
                "banner", "companion_banner" -> BANNER
                "interstitial", "fullscreen", "shorts_interstitial", "video_interstitial" -> INTERSTITIAL
                else -> ALL
            }
        }
    }
}

enum class VizmoAdNetworkPlacement(val wireValue: String) {
    HOME_VIDEO_FEED("home_video_feed"),
    SHORTS_INTERVAL("shorts_interval"),
    VIDEO_WATCH_BANNER("video_watch_banner"),
    VIDEO_WATCH_INTERSTITIAL("video_watch_interstitial")
}

/**
 * Clean UI model representing an active, approved Vizmo AdNetwork campaign fetched from Firestore.
 */
data class VizmoAdNetworkCampaign(
    val campaignId: String,
    val adUnitKey: String = VizmoAdNetworkConfig.AD_UNIT_KEY,
    val title: String,
    val description: String,
    val advertiserName: String,
    val callToAction: String = "Learn More",
    val creativeUrl: String = "",
    val landingUrl: String,
    val format: VizmoAdNetworkFormat = VizmoAdNetworkFormat.ALL,
    val status: String = "active",
    val approvalStatus: String = "approved",
    val blockedCountries: List<String> = listOf("PK"),
    val targetCountries: List<String> = emptyList(),
    val cpmUsd: Double = VizmoAdNetworkConfig.DEFAULT_CPM_USD,
    val cpcUsd: Double = VizmoAdNetworkConfig.DEFAULT_CPC_USD,
    val priority: Int = 1,
    val impressionsCount: Long = 0L,
    val clicksCount: Long = 0L
) {
    fun matchesFormat(requested: VizmoAdNetworkFormat): Boolean {
        return format == VizmoAdNetworkFormat.ALL ||
            format == requested ||
            (requested == VizmoAdNetworkFormat.NATIVE && format == VizmoAdNetworkFormat.BANNER) ||
            (requested == VizmoAdNetworkFormat.BANNER && format == VizmoAdNetworkFormat.NATIVE)
    }

    fun isEligibleForCountry(countryCode: String): Boolean {
        val normalized = countryCode.trim().uppercase()
        if (normalized in VizmoAdNetworkConfig.HARD_BLOCKED_COUNTRIES) return false
        if (blockedCountries.any { it.trim().equals(normalized, ignoreCase = true) }) return false
        if (targetCountries.isNotEmpty() && normalized.isNotBlank()) {
            return targetCountries.any {
                it.trim().equals(normalized, ignoreCase = true) ||
                    it.trim().equals("ALL", ignoreCase = true) ||
                    it.trim() == "*"
            }
        }
        return true
    }
}

/**
 * Firestore DTO for `/ad_campaigns/{campaignId}` with tolerant field aliases so campaigns created
 * in Vizmo AdNetwork / Vizmo Master deserialize safely without crashing on missing or extra fields.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreAdCampaign(
    @DocumentId val id: String = "",
    val campaignId: String = "",
    val adUnitKey: String = "",
    val publisherKey: String = "",
    val title: String = "",
    val headline: String = "",
    val description: String = "",
    val body: String = "",
    val advertiserName: String = "",
    val brandName: String = "",
    val callToAction: String = "",
    val ctaText: String = "",
    val creativeUrl: String = "",
    val imageUrl: String = "",
    val bannerUrl: String = "",
    val landingUrl: String = "",
    val targetUrl: String = "",
    val clickUrl: String = "",
    val format: String = "all",
    val adFormat: String = "",
    val status: String = "",
    val approvalStatus: String = "",
    val blockedCountries: List<String> = emptyList(),
    val targetCountries: List<String> = emptyList(),
    val cpmUsd: Double = VizmoAdNetworkConfig.DEFAULT_CPM_USD,
    val cpcUsd: Double = VizmoAdNetworkConfig.DEFAULT_CPC_USD,
    val priority: Int = 1,
    val impressionsCount: Long = 0L,
    val impressions: Long = 0L,
    val clicksCount: Long = 0L,
    val clicks: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toDomainCampaignOrNull(): VizmoAdNetworkCampaign? {
        val resolvedId = campaignId.ifBlank { id }.trim()
        val resolvedTitle = title.ifBlank { headline }.trim()
        val resolvedLanding = landingUrl.ifBlank { targetUrl }.ifBlank { clickUrl }.trim()
        if (resolvedId.isBlank() || resolvedTitle.isBlank() || resolvedLanding.isBlank()) return null

        val lowerStatus = status.trim().lowercase()
        val lowerApproval = approvalStatus.trim().lowercase()
        val isActive = lowerStatus in setOf("active", "approved", "running", "live")
        val isApproved = lowerApproval.isBlank() || lowerApproval in setOf("approved", "active")
        if (!isActive || !isApproved) return null

        val resolvedUnitKey = adUnitKey.ifBlank { publisherKey }.trim()
        if (resolvedUnitKey.isNotBlank() &&
            resolvedUnitKey != "*" &&
            !resolvedUnitKey.equals("ALL", ignoreCase = true) &&
            resolvedUnitKey != VizmoAdNetworkConfig.AD_UNIT_KEY
        ) {
            return null
        }

        val resolvedDesc = description.ifBlank { body }.trim()
            .ifBlank { "Sponsored promotion via Vizmo AdNetwork" }
        val resolvedAdvertiser = advertiserName.ifBlank { brandName }.trim()
            .ifBlank { "Vizmo Partner" }
        val resolvedCta = callToAction.ifBlank { ctaText }.trim().ifBlank { "Learn More" }
        val resolvedCreative = creativeUrl.ifBlank { imageUrl }.ifBlank { bannerUrl }.trim()
        val resolvedFormat = VizmoAdNetworkFormat.fromWire(adFormat.ifBlank { format })

        return VizmoAdNetworkCampaign(
            campaignId = resolvedId,
            adUnitKey = resolvedUnitKey.ifBlank { VizmoAdNetworkConfig.AD_UNIT_KEY },
            title = resolvedTitle,
            description = resolvedDesc,
            advertiserName = resolvedAdvertiser,
            callToAction = resolvedCta,
            creativeUrl = resolvedCreative,
            landingUrl = resolvedLanding,
            format = resolvedFormat,
            status = lowerStatus,
            approvalStatus = lowerApproval.ifBlank { "approved" },
            blockedCountries = (blockedCountries + "PK").distinct(),
            targetCountries = targetCountries,
            cpmUsd = cpmUsd.coerceIn(0.0, 50.0),
            cpcUsd = cpcUsd.coerceIn(0.0, 5.0),
            priority = priority.coerceAtLeast(1),
            impressionsCount = maxOf(impressionsCount, impressions),
            clicksCount = maxOf(clicksCount, clicks)
        )
    }
}

/**
 * Immutable impression/click telemetry event written to `/ad_network_events/{eventId}`.
 * Enforces 100% Vizmo-Owned App revenue rule and valid Firestore server timestamps.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreAdNetworkEvent(
    val eventId: String = "",
    val uid: String = "",
    val adUnitKey: String = VizmoAdNetworkConfig.AD_UNIT_KEY,
    val campaignId: String = "",
    val advertiserName: String = "",
    val eventType: String = "impression", // "impression" | "click"
    val placement: String = VizmoAdNetworkPlacement.HOME_VIDEO_FEED.wireValue,
    val adFormat: String = VizmoAdNetworkFormat.NATIVE.wireValue,
    val countryCode: String = "IN",
    val landingUrl: String = "",
    val revenueRule: String = VizmoAdNetworkConfig.REVENUE_RULE,
    val vizmoOwnedRevenuePercent: Int = VizmoAdNetworkConfig.VIZMO_OWNED_REVENUE_PERCENT,
    val platformCommissionPercent: Int = VizmoAdNetworkConfig.PLATFORM_COMMISSION_PERCENT,
    val estimatedRevenueUsd: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "eventId" to eventId,
        "uid" to uid,
        "adUnitKey" to adUnitKey,
        "campaignId" to campaignId,
        "advertiserName" to advertiserName.take(100),
        "eventType" to eventType,
        "placement" to placement,
        "adFormat" to adFormat,
        "countryCode" to countryCode.uppercase().take(8),
        "landingUrl" to landingUrl.take(500),
        "revenueRule" to revenueRule,
        "vizmoOwnedRevenuePercent" to vizmoOwnedRevenuePercent,
        "platformCommissionPercent" to platformCommissionPercent,
        "estimatedRevenueUsd" to estimatedRevenueUsd,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
