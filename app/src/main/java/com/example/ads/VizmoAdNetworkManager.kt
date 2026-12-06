package com.example.ads

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telephony.TelephonyManager
import android.util.Log
import com.example.data.OperationType
import com.example.data.handleFirestoreError
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToLong

/**
 * Multi-signal geo-blocker enforcing strict Pakistan (PK) blocking for Vizmo AdNetwork.
 * Evaluates cellular network ISO, SIM ISO, system Locale, and TimeZone without requiring
 * location permissions.
 */
object VizmoAdGeoPolicy {

    data class GeoStatus(
        val countryCode: String,
        val isBlocked: Boolean,
        val blockReason: String? = null
    )

    fun resolveGeoStatus(context: Context): GeoStatus {
        val signals = mutableListOf<String>()
        runCatching {
            val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            tm?.networkCountryIso?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.let { signals.add(it) }
            tm?.simCountryIso?.trim()?.uppercase()?.takeIf { it.isNotBlank() }?.let { signals.add(it) }
        }
        val localeCountry = runCatching {
            context.resources.configuration.locales[0]?.country?.trim()?.uppercase()
        }.getOrNull() ?: Locale.getDefault().country.trim().uppercase()
        if (localeCountry.isNotBlank()) {
            signals.add(localeCountry)
        }

        val tzId = runCatching { TimeZone.getDefault().id }.getOrDefault("")
        val blockedByCountry = signals.any { it in VizmoAdNetworkConfig.HARD_BLOCKED_COUNTRIES }
        val blockedByTimezone = tzId in VizmoAdNetworkConfig.HARD_BLOCKED_TIMEZONES

        if (blockedByCountry || blockedByTimezone) {
            return GeoStatus(
                countryCode = "PK",
                isBlocked = true,
                blockReason = "Vizmo AdNetwork serving restricted in Pakistan (PK)"
            )
        }

        val primaryCountry = signals.firstOrNull { it.length == 2 } ?: "IN"
        return GeoStatus(
            countryCode = primaryCountry,
            isBlocked = false
        )
    }

    fun isSafeLandingUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank() || trimmed.length > 500) return false
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.trim().orEmpty()
        return (scheme == "https" || scheme == "http") && host.isNotBlank()
    }
}

/**
 * Real-time Vizmo AdNetwork repository & ad-serving coordinator targeting the single shared
 * `(default)` Cloud Firestore database in `vizmo-fa12f` for Ad Unit Key `vizmo_pub_jfwixlnrtwq`.
 *
 * Applies:
 * - Strict Pakistan (PK) geo-blocking across fetch, serve, and telemetry.
 * - Real-time active & approved campaign streaming.
 * - Deduplicated impression & click tracking with 100% Vizmo-Owned App revenue attribution.
 * - Safe external browser launch for campaign Landing URLs.
 */
class VizmoAdNetworkManager(private val appContext: Context) {

    private val db: FirebaseFirestore by lazy {
        val app = runCatching {
            FirebaseApp.getApps(appContext).firstOrNull() ?: FirebaseApp.initializeApp(appContext)
        }.getOrNull() ?: FirebaseApp.getInstance()
        FirebaseFirestore.getInstance(app)
    }

    private val impressionDedupeSet = ConcurrentHashMap.newKeySet<String>()
    private val rotationCursor = AtomicInteger(0)

    fun currentGeoStatus(): VizmoAdGeoPolicy.GeoStatus = VizmoAdGeoPolicy.resolveGeoStatus(appContext)

    /**
     * Streams active, approved Vizmo AdNetwork campaigns eligible for Ad Unit Key
     * `vizmo_pub_jfwixlnrtwq` and the user's non-blocked country.
     * Immediately emits emptyList() when geo-blocked (Pakistan / PK) or unauthenticated.
     */
    fun observeActiveApprovedCampaigns(currentUid: String?): Flow<List<VizmoAdNetworkCampaign>> {
        val cleanUid = currentUid?.trim().orEmpty()
        if (cleanUid.isBlank()) return flowOf(emptyList())

        val geo = currentGeoStatus()
        if (geo.isBlocked) {
            Log.d(TAG, "Vizmo AdNetwork blocked for region ${geo.countryCode}: ${geo.blockReason}")
            return flowOf(emptyList())
        }

        val query: Query = db.collection(VizmoAdNetworkConfig.COLLECTION_AD_CAMPAIGNS)
            .whereIn("status", listOf("active", "ACTIVE", "approved", "APPROVED"))
            .limit(40)

        return query.snapshots()
            .map { snapshot ->
                snapshot.documents
                    .mapNotNull { doc -> parseCampaignDocument(doc) }
                    .filter { campaign ->
                        campaign.isEligibleForCountry(geo.countryCode) &&
                            VizmoAdGeoPolicy.isSafeLandingUrl(campaign.landingUrl)
                    }
                    .sortedByDescending { it.priority }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, VizmoAdNetworkConfig.COLLECTION_AD_CAMPAIGNS)
                emit(emptyList())
            }
    }

    private fun parseCampaignDocument(doc: DocumentSnapshot): VizmoAdNetworkCampaign? {
        return runCatching {
            val dto = doc.toObject(FirestoreAdCampaign::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            dto?.toDomainCampaignOrNull()
        }.getOrNull()
    }

    /**
     * Picks the next eligible campaign for a placement using deterministic rotation across
     * active campaigns so multiple advertisers rotate smoothly without flicker.
     */
    fun pickCampaignForSlot(
        campaigns: List<VizmoAdNetworkCampaign>,
        format: VizmoAdNetworkFormat,
        slotIndex: Int
    ): VizmoAdNetworkCampaign? {
        val geo = currentGeoStatus()
        if (geo.isBlocked || campaigns.isEmpty()) return null
        val matching = campaigns.filter { it.matchesFormat(format) && it.isEligibleForCountry(geo.countryCode) }
        val pool = if (matching.isNotEmpty()) matching else campaigns.filter { it.isEligibleForCountry(geo.countryCode) }
        if (pool.isEmpty()) return null
        val safeIndex = ((slotIndex % pool.size) + pool.size) % pool.size
        return pool[safeIndex]
    }

    fun pickNextInterstitialCampaign(campaigns: List<VizmoAdNetworkCampaign>): VizmoAdNetworkCampaign? {
        val geo = currentGeoStatus()
        if (geo.isBlocked || campaigns.isEmpty()) return null
        val interstitialPool = campaigns.filter {
            it.matchesFormat(VizmoAdNetworkFormat.INTERSTITIAL) && it.isEligibleForCountry(geo.countryCode)
        }
        val pool = if (interstitialPool.isNotEmpty()) interstitialPool else campaigns.filter { it.isEligibleForCountry(geo.countryCode) }
        if (pool.isEmpty()) return null
        val index = Math.floorMod(rotationCursor.getAndIncrement(), pool.size)
        return pool[index]
    }

    /**
     * Records a deduplicated real-time ad impression back to Firestore under
     * `ad_network_events`, increments campaign `impressionsCount`, and updates publisher
     * stats for `vizmo_pub_jfwixlnrtwq` with the 100% Vizmo-Owned App revenue rule.
     */
    suspend fun recordImpression(
        currentUid: String,
        campaign: VizmoAdNetworkCampaign,
        placement: VizmoAdNetworkPlacement,
        adFormat: VizmoAdNetworkFormat,
        dedupeKey: String
    ): Result<Unit> {
        val cleanUid = currentUid.trim()
        if (cleanUid.isBlank()) return Result.success(Unit)

        val geo = currentGeoStatus()
        if (geo.isBlocked) return Result.success(Unit)
        if (!impressionDedupeSet.add("${campaign.campaignId}:${placement.wireValue}:$dedupeKey")) {
            return Result.success(Unit)
        }

        val estimatedRevenueUsd = roundMicros((campaign.cpmUsd / 1000.0).coerceIn(0.0, 0.05))
        val eventId = "van_imp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val event = FirestoreAdNetworkEvent(
            eventId = eventId,
            uid = cleanUid,
            adUnitKey = VizmoAdNetworkConfig.AD_UNIT_KEY,
            campaignId = campaign.campaignId,
            advertiserName = campaign.advertiserName,
            eventType = "impression",
            placement = placement.wireValue,
            adFormat = adFormat.wireValue,
            countryCode = geo.countryCode,
            landingUrl = campaign.landingUrl,
            revenueRule = VizmoAdNetworkConfig.REVENUE_RULE,
            vizmoOwnedRevenuePercent = VizmoAdNetworkConfig.VIZMO_OWNED_REVENUE_PERCENT,
            platformCommissionPercent = VizmoAdNetworkConfig.PLATFORM_COMMISSION_PERCENT,
            estimatedRevenueUsd = estimatedRevenueUsd
        )

        return try {
            val batch = db.batch()
            val eventRef = db.collection(VizmoAdNetworkConfig.COLLECTION_AD_NETWORK_EVENTS).document(eventId)
            batch.set(eventRef, event.toCreateMap())

            val campaignRef = db.collection(VizmoAdNetworkConfig.COLLECTION_AD_CAMPAIGNS).document(campaign.campaignId)
            batch.update(
                campaignRef,
                mapOf(
                    "impressionsCount" to FieldValue.increment(1L),
                    "impressions" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            updatePublisherAggregateStats(
                isImpression = true,
                estimatedRevenueUsd = estimatedRevenueUsd
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            handleFirestoreError(
                t,
                OperationType.WRITE,
                "${VizmoAdNetworkConfig.COLLECTION_AD_NETWORK_EVENTS}/$eventId"
            )
            Result.failure(t)
        }
    }

    /**
     * Records a real-time click event for `vizmo_pub_jfwixlnrtwq` (100% Vizmo-Owned App rule)
     * and launches the campaign's validated Landing URL in the user's browser.
     */
    suspend fun recordClick(
        currentUid: String,
        campaign: VizmoAdNetworkCampaign,
        placement: VizmoAdNetworkPlacement,
        adFormat: VizmoAdNetworkFormat
    ): Result<Unit> {
        val cleanUid = currentUid.trim()
        if (cleanUid.isBlank()) return Result.success(Unit)

        val geo = currentGeoStatus()
        if (geo.isBlocked) return Result.success(Unit)

        val estimatedRevenueUsd = roundMicros(campaign.cpcUsd.coerceIn(0.0, 2.0))
        val eventId = "van_clk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(8)}"
        val event = FirestoreAdNetworkEvent(
            eventId = eventId,
            uid = cleanUid,
            adUnitKey = VizmoAdNetworkConfig.AD_UNIT_KEY,
            campaignId = campaign.campaignId,
            advertiserName = campaign.advertiserName,
            eventType = "click",
            placement = placement.wireValue,
            adFormat = adFormat.wireValue,
            countryCode = geo.countryCode,
            landingUrl = campaign.landingUrl,
            revenueRule = VizmoAdNetworkConfig.REVENUE_RULE,
            vizmoOwnedRevenuePercent = VizmoAdNetworkConfig.VIZMO_OWNED_REVENUE_PERCENT,
            platformCommissionPercent = VizmoAdNetworkConfig.PLATFORM_COMMISSION_PERCENT,
            estimatedRevenueUsd = estimatedRevenueUsd
        )

        return try {
            val batch = db.batch()
            val eventRef = db.collection(VizmoAdNetworkConfig.COLLECTION_AD_NETWORK_EVENTS).document(eventId)
            batch.set(eventRef, event.toCreateMap())

            val campaignRef = db.collection(VizmoAdNetworkConfig.COLLECTION_AD_CAMPAIGNS).document(campaign.campaignId)
            batch.update(
                campaignRef,
                mapOf(
                    "clicksCount" to FieldValue.increment(1L),
                    "clicks" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            updatePublisherAggregateStats(
                isImpression = false,
                estimatedRevenueUsd = estimatedRevenueUsd
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            handleFirestoreError(
                t,
                OperationType.WRITE,
                "${VizmoAdNetworkConfig.COLLECTION_AD_NETWORK_EVENTS}/$eventId"
            )
            Result.failure(t)
        }
    }

    /**
     * Opens the campaign's Landing URL safely in an external browser after strict http/https validation.
     */
    fun openLandingUrl(context: Context, landingUrl: String): Boolean {
        if (!VizmoAdGeoPolicy.isSafeLandingUrl(landingUrl)) {
            Log.w(TAG, "Blocked unsafe ad landing URL: $landingUrl")
            return false
        }
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(landingUrl.trim())).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure { error ->
            Log.w(TAG, "Unable to open campaign landing URL: ${error.message}")
        }.getOrDefault(false)
    }

    private suspend fun updatePublisherAggregateStats(
        isImpression: Boolean,
        estimatedRevenueUsd: Double
    ) {
        val statsRef = db.collection(VizmoAdNetworkConfig.COLLECTION_AD_NETWORK_STATS)
            .document(VizmoAdNetworkConfig.AD_UNIT_KEY)
        try {
            val updates = mapOf(
                "adUnitKey" to VizmoAdNetworkConfig.AD_UNIT_KEY,
                "networkName" to VizmoAdNetworkConfig.NETWORK_NAME,
                "revenueRule" to VizmoAdNetworkConfig.REVENUE_RULE,
                "vizmoOwnedRevenuePercent" to VizmoAdNetworkConfig.VIZMO_OWNED_REVENUE_PERCENT,
                "impressionsCount" to FieldValue.increment(if (isImpression) 1L else 0L),
                "clicksCount" to FieldValue.increment(if (isImpression) 0L else 1L),
                "vizmoOwnedRevenueUsd" to FieldValue.increment(estimatedRevenueUsd),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            statsRef.set(updates, SetOptions.merge()).await()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            // Non-blocking: primary event & campaign counters already succeeded
            Log.d(TAG, "Publisher stats aggregate update skipped: ${t.message}")
        }
    }

    private fun roundMicros(value: Double): Double = (value * 100000.0).roundToLong() / 100000.0

    companion object {
        private const val TAG = "VizmoAdNetwork"
    }
}
