package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.analytics.VizmoAnalyticsManager
import com.example.data.MonetizationEngine
import com.example.data.PlatformAdAccountConfig
import com.example.data.RevenueBeneficiary
import com.example.data.VizmoAdFormat
import com.example.data.VizmoAdSurface
import com.example.data.model.VideoFormatType
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import com.google.ads.interactivemedia.v3.api.ImaSdkFactory
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.VideoOptions
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.delay

/**
 * Central AdMob + AdSense & Google IMA configuration registry for Vizmo.
 * All ad units route revenue through the platform owner's linked central AdSense/AdMob account
 * before applying MonetizationEngine's automated 100% Platform (pre-eligibility) or
 * 70/30 (Shorts) and 65/35 (Long-format) creator revenue splits.
 */
object VizmoAdConfig {
    const val PRODUCTION_APP_ID = "ca-app-pub-8812356484715598~6323223899"
    const val PRODUCTION_PUBLISHER_ID = "pub-8812356484715598"
    const val PRODUCTION_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-8812356484715598/8757815549"

    data class LinkingOverrides(
        val adMobAppId: String? = null,
        val adSensePublisherId: String? = null,
        val bannerAdUnitId: String? = null,
        val longVideoInterstitialAdUnitId: String? = null,
        val shortsVerticalAdUnitId: String? = null,
        val shortsSponsoredNativeAdUnitId: String? = null,
        val imaPreMidRollTagUri: String? = null
    )

    @Volatile
    private var overrides = LinkingOverrides()

    val adMobAppId: String
        get() = overrides.adMobAppId?.takeIf { it.isNotBlank() }
            ?: BuildConfig.ADMOB_APP_ID.ifBlank { PRODUCTION_APP_ID }

    val adSensePublisherId: String
        get() = overrides.adSensePublisherId?.takeIf { it.isNotBlank() }
            ?: BuildConfig.PLATFORM_ADSENSE_PUBLISHER_ID.ifBlank { PRODUCTION_PUBLISHER_ID }

    val interstitialAdUnitId: String
        get() = overrides.longVideoInterstitialAdUnitId?.takeIf { it.isNotBlank() }
            ?: BuildConfig.ADMOB_INTERSTITIAL_AD_UNIT_ID.ifBlank { PRODUCTION_INTERSTITIAL_AD_UNIT_ID }

    val bannerAdUnitId: String
        get() = overrides.bannerAdUnitId?.takeIf { it.isNotBlank() } ?: BuildConfig.ADMOB_BANNER_AD_UNIT_ID

    val longVideoInterstitialAdUnitId: String
        get() = overrides.longVideoInterstitialAdUnitId?.takeIf { it.isNotBlank() }
            ?: BuildConfig.ADMOB_LONG_VIDEO_INTERSTITIAL_AD_UNIT_ID.ifBlank { PRODUCTION_INTERSTITIAL_AD_UNIT_ID }

    val shortsVerticalAdUnitId: String
        get() = overrides.shortsVerticalAdUnitId?.takeIf { it.isNotBlank() }
            ?: BuildConfig.ADMOB_SHORTS_VERTICAL_AD_UNIT_ID.ifBlank { PRODUCTION_INTERSTITIAL_AD_UNIT_ID }

    val shortsSponsoredNativeAdUnitId: String
        get() = overrides.shortsSponsoredNativeAdUnitId?.takeIf { it.isNotBlank() }
            ?: BuildConfig.ADMOB_SHORTS_SPONSORED_NATIVE_AD_UNIT_ID

    val imaPreMidRollTagUri: String
        get() = overrides.imaPreMidRollTagUri?.takeIf { it.isNotBlank() }
            ?: BuildConfig.IMA_PREROLL_MIDROLL_VAST_TAG_URI

    private val isAdMobInitialized = AtomicBoolean(false)
    private val isImaInitialized = AtomicBoolean(false)

    /**
     * Configuration hook allowing Firebase Remote Config or platform admin config
     * to link live central AdMob App ID, AdSense Publisher ID, and VAST/VMAP tags.
     */
    fun configurePlatformAccount(newOverrides: LinkingOverrides) {
        overrides = newOverrides
    }

    fun snapshotPlatformConfig(): PlatformAdAccountConfig {
        return PlatformAdAccountConfig(
            adMobAppId = adMobAppId,
            adSensePublisherId = adSensePublisherId,
            bannerAdUnitId = bannerAdUnitId,
            longVideoInterstitialAdUnitId = longVideoInterstitialAdUnitId,
            shortsVerticalAdUnitId = shortsVerticalAdUnitId,
            shortsSponsoredNativeAdUnitId = shortsSponsoredNativeAdUnitId,
            imaPreMidRollTagUri = imaPreMidRollTagUri,
            payoutThresholdUsd = MonetizationEngine.PAYOUT_THRESHOLD_USD
        )
    }

    fun resolveAdUnitId(adFormat: VizmoAdFormat): String {
        return when (adFormat) {
            VizmoAdFormat.IMA_PREROLL_VIDEO,
            VizmoAdFormat.IMA_MIDROLL_VIDEO -> imaPreMidRollTagUri
            VizmoAdFormat.LONG_FORMAT_VIDEO_INTERSTITIAL -> longVideoInterstitialAdUnitId
            VizmoAdFormat.SHORTS_VERTICAL_INTERSTITIAL -> shortsVerticalAdUnitId
            VizmoAdFormat.SHORTS_SPONSORED_NATIVE -> shortsSponsoredNativeAdUnitId
            VizmoAdFormat.IN_PLAYER_BANNER -> bannerAdUnitId
        }
    }

    fun ensureInitialized(context: Context) {
        if (isAdMobInitialized.compareAndSet(false, true)) {
            try {
                MobileAds.initialize(context.applicationContext) {
                    Log.d("VizmoAds", "AdMob MobileAds SDK initialized for $adMobAppId ($adSensePublisherId)")
                }
            } catch (t: Throwable) {
                Log.w("VizmoAds", "MobileAds init skipped: ${t.message}")
            }
        }
    }

    fun initializeImaSdk(context: Context) {
        if (isImaInitialized.compareAndSet(false, true)) {
            try {
                val imaSdkFactory = ImaSdkFactory.getInstance()
                val settings = imaSdkFactory.createImaSdkSettings().apply {
                    playerType = "VizmoMedia3Player"
                    playerVersion = "1.0"
                }
                imaSdkFactory.initialize(context.applicationContext, settings)
                Log.d("VizmoIMA", "Google IMA SDK initialized for Long-Format playback")
            } catch (t: Throwable) {
                Log.w("VizmoIMA", "IMA SDK init skipped: ${t.message}")
            }
        }
    }
}

class VizmoInterstitialAdController(private val appContext: Context) {
    private var longInterstitialAd: InterstitialAd? = null
    private var shortsInterstitialAd: InterstitialAd? = null
    private var isLoadingLong = false
    private var isLoadingShorts = false
    private var lastShownTimestampMs = 0L

    private fun usesSharedInterstitialUnit(): Boolean {
        return VizmoAdConfig.longVideoInterstitialAdUnitId == VizmoAdConfig.shortsVerticalAdUnitId
    }

    /**
     * Warms up the live AdMob Interstitial ad in memory (never displayed outside active
     * video playback or Shorts scrolling) so the first eligible break renders seamlessly.
     */
    fun preloadForActivePlayback(surface: VizmoAdSurface) {
        if (!MonetizationEngine.isAdSurfaceAllowed(surface)) return
        if (usesSharedInterstitialUnit()) {
            preloadLongVideoInterstitial()
            return
        }
        when (surface) {
            VizmoAdSurface.LONG_FORMAT_PLAYER -> preloadLongVideoInterstitial()
            VizmoAdSurface.SHORTS_VERTICAL_FEED -> preloadShortsVerticalInterstitial()
            VizmoAdSurface.BROWSE_FEED_OR_NAVIGATION -> Unit
        }
    }

    private fun preloadLongVideoInterstitial() {
        if (isLoadingLong || longInterstitialAd != null) return
        VizmoAdConfig.ensureInitialized(appContext)
        isLoadingLong = true
        val unitId = VizmoAdConfig.longVideoInterstitialAdUnitId
        try {
            InterstitialAd.load(
                appContext,
                unitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        longInterstitialAd = ad
                        isLoadingLong = false
                        Log.d("VizmoAds", "Live interstitial ad loaded ($unitId)")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        longInterstitialAd = null
                        isLoadingLong = false
                        VizmoAnalyticsManager.logAdLoadFailed(unitId, error.code, error.message)
                        Log.d("VizmoAds", "Live interstitial deferred ($unitId): ${error.message}")
                    }
                }
            )
        } catch (t: Throwable) {
            isLoadingLong = false
            Log.w("VizmoAds", "Interstitial preload skipped: ${t.message}")
        }
    }

    private fun preloadShortsVerticalInterstitial() {
        if (isLoadingShorts || shortsInterstitialAd != null) return
        VizmoAdConfig.ensureInitialized(appContext)
        isLoadingShorts = true
        val unitId = VizmoAdConfig.shortsVerticalAdUnitId
        try {
            InterstitialAd.load(
                appContext,
                unitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        shortsInterstitialAd = ad
                        isLoadingShorts = false
                        Log.d("VizmoAds", "Shorts vertical interstitial ready ($unitId)")
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        shortsInterstitialAd = null
                        isLoadingShorts = false
                        VizmoAnalyticsManager.logAdLoadFailed(unitId, error.code, error.message)
                        Log.d("VizmoAds", "Shorts vertical interstitial deferred ($unitId): ${error.message}")
                    }
                }
            )
        } catch (t: Throwable) {
            isLoadingShorts = false
            Log.w("VizmoAds", "Shorts vertical interstitial preload skipped: ${t.message}")
        }
    }

    fun maybeShowAdForStream(
        activity: Activity?,
        surface: VizmoAdSurface,
        isPlayerExpanded: Boolean,
        isActivelyPlaying: Boolean,
        formatType: VideoFormatType,
        viewCount: Long,
        shortsScrollCount: Int = 0,
        beneficiary: RevenueBeneficiary,
        onBeforeAdShown: () -> Unit = {},
        onAdImpressionRecorded: (VizmoAdFormat) -> Unit = {},
        onAfterAdDismissed: () -> Unit = {}
    ): Boolean {
        if (!MonetizationEngine.shouldTriggerInterstitialBreak(
                surface = surface,
                isPlayerExpanded = isPlayerExpanded,
                isActivelyPlaying = isActivelyPlaying,
                formatType = formatType,
                viewCount = viewCount,
                shortsScrollCount = shortsScrollCount
            ) || beneficiary == RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD
        ) {
            return false
        }
        val now = System.currentTimeMillis()
        if (now - lastShownTimestampMs < 45_000L) {
            return false
        }
        val adFormat = if (surface == VizmoAdSurface.SHORTS_VERTICAL_FEED) {
            VizmoAdFormat.SHORTS_VERTICAL_INTERSTITIAL
        } else {
            VizmoAdFormat.LONG_FORMAT_VIDEO_INTERSTITIAL
        }
        val shared = usesSharedInterstitialUnit()
        val ad = when {
            shared -> longInterstitialAd ?: shortsInterstitialAd
            surface == VizmoAdSurface.SHORTS_VERTICAL_FEED -> shortsInterstitialAd
            else -> longInterstitialAd
        }
        if (activity == null || ad == null) {
            preloadForActivePlayback(surface)
            return false
        }
        lastShownTimestampMs = now
        if (ad === longInterstitialAd) {
            longInterstitialAd = null
        }
        if (ad === shortsInterstitialAd) {
            shortsInterstitialAd = null
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                VizmoAnalyticsManager.logAdImpression(
                    adUnitId = VizmoAdConfig.resolveAdUnitId(adFormat),
                    adFormat = "interstitial",
                    surface = surface.name
                )
                onAdImpressionRecorded(adFormat)
            }

            override fun onAdDismissedFullScreenContent() {
                onAfterAdDismissed()
                preloadForActivePlayback(surface)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                onAfterAdDismissed()
                preloadForActivePlayback(surface)
            }
        }
        onBeforeAdShown()
        return runCatching {
            ad.show(activity)
            true
        }.getOrElse { error ->
            Log.w("VizmoAds", "Interstitial show failed safely: ${error.message}")
            onAfterAdDismissed()
            preloadForActivePlayback(surface)
            false
        }
    }
}

class VizmoShortsNativeAdController(private val appContext: Context) {
    var loadedNativeAd: NativeAd? by mutableStateOf(null)
        private set
    private var isLoading = false

    fun preloadForShorts(surface: VizmoAdSurface) {
        if (surface != VizmoAdSurface.SHORTS_VERTICAL_FEED) return
        if (isLoading || loadedNativeAd != null) return
        VizmoAdConfig.ensureInitialized(appContext)
        isLoading = true
        try {
            val videoOptions = VideoOptions.Builder()
                .setStartMuted(false)
                .build()
            val nativeOptions = NativeAdOptions.Builder()
                .setMediaAspectRatio(NativeAdOptions.NATIVE_MEDIA_ASPECT_RATIO_PORTRAIT)
                .setVideoOptions(videoOptions)
                .build()
            val loader = AdLoader.Builder(appContext, VizmoAdConfig.shortsSponsoredNativeAdUnitId)
                .forNativeAd { nativeAd ->
                    loadedNativeAd?.destroy()
                    loadedNativeAd = nativeAd
                    isLoading = false
                    Log.d("VizmoAds", "Shorts vertical native video ad ready")
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoading = false
                        Log.d("VizmoAds", "Shorts sponsored native deferred: ${error.message}")
                    }
                })
                .withNativeAdOptions(nativeOptions)
                .build()
            loader.loadAd(AdRequest.Builder().build())
        } catch (t: Throwable) {
            isLoading = false
            Log.w("VizmoAds", "Shorts sponsored native skipped: ${t.message}")
        }
    }

    fun consumeOrRelease() {
        loadedNativeAd?.destroy()
        loadedNativeAd = null
    }
}

@Composable
fun VizmoShortsSponsoredOverlay(
    surface: VizmoAdSurface,
    beneficiary: RevenueBeneficiary,
    nativeAd: NativeAd?,
    onImpressionRecorded: () -> Unit,
    onDismissAd: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (surface != VizmoAdSurface.SHORTS_VERTICAL_FEED ||
        beneficiary == RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD
    ) {
        return
    }

    var secondsRemaining by remember { mutableIntStateOf(5) }
    LaunchedEffect(Unit) {
        onImpressionRecorded()
        while (secondsRemaining > 0) {
            delay(1000L)
            secondsRemaining -= 1
        }
    }

    val isPartner = beneficiary == RevenueBeneficiary.CREATOR_PARTNER

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .testTag("shorts_vertical_sponsored_ad"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF17120F), Color(0xFF111318), Color(0xFF1A110C))
                    )
                )
                .padding(horizontal = 18.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Sponsored Ad badge + Skip / Dismiss
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(VizmoOrange)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "SPONSORED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.6.sp
                            )
                        )
                    }
                    Text(
                        text = if (isPartner) "70% Creator / 30% Vizmo" else "100% Platform AdMob",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .background(VizmoSurfaceElevated)
                        .border(1.dp, VizmoOrange.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                        .clickable { onDismissAd() }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("shorts_sponsored_skip_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (secondsRemaining > 0) "Skip ($secondsRemaining)" else "Skip Ad",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Skip Shorts ad",
                            tint = VizmoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Center 9:16 Native Video MediaView or Sponsored Vertical Visual
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 18.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (nativeAd != null) {
                    AndroidView(
                        factory = { ctx ->
                            val nativeAdView = NativeAdView(ctx)
                            val mediaView = MediaView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            }
                            nativeAdView.addView(mediaView)
                            nativeAdView.mediaView = mediaView
                            nativeAdView.setNativeAd(nativeAd)
                            nativeAdView.tag = nativeAd
                            nativeAdView
                        },
                        update = { view ->
                            if (view.tag !== nativeAd) {
                                view.setNativeAd(nativeAd)
                                view.tag = nativeAd
                            }
                        },
                        onRelease = { view ->
                            view.tag = null
                            view.destroy()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(VizmoOrange.copy(alpha = 0.16f))
                                .border(1.5.dp, VizmoOrange, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Campaign,
                                contentDescription = null,
                                tint = VizmoOrange,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Text(
                            text = "Vizmo Vertical Video Ad",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = if (isPartner) {
                                "Creator-monetized Shorts reel ad · 70% creator / 30% platform routed via AdSense (${VizmoAdConfig.adSensePublisherId})"
                            } else {
                                "Pre-monetization creator reel · 100% routed to platform owner AdSense (${VizmoAdConfig.adSensePublisherId})"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoTextSecondary,
                                lineHeight = 18.sp
                            ),
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Unit: ${VizmoAdConfig.shortsSponsoredNativeAdUnitId}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoOrange,
                                fontSize = 10.sp
                            )
                        )
                    }
                }
            }

            // Bottom Headline + Continue button
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = nativeAd?.headline ?: "Discover Verified Partners on Vizmo",
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = nativeAd?.body
                        ?: "In-reel vertical ads never interrupt browsing menus, home feeds, or creator dashboards.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Button(
                    onClick = onDismissAd,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = nativeAd?.callToAction?.let { "$it · Continue Shorts" } ?: "Continue Watching Shorts",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun VizmoBannerAdPlacement(
    surface: VizmoAdSurface,
    beneficiary: RevenueBeneficiary,
    viewThresholdLabel: String,
    formatLabel: String = "",
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (!MonetizationEngine.isAdSurfaceAllowed(surface) ||
        beneficiary == RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD
    ) {
        return
    }

    val context = LocalContext.current
    var adLoaded by remember { mutableStateOf(false) }

    val adView = remember {
        runCatching {
            VizmoAdConfig.ensureInitialized(context)
            AdView(context).apply {
                adUnitId = VizmoAdConfig.bannerAdUnitId
                setAdSize(AdSize.BANNER)
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        adLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        adLoaded = false
                    }
                }
                try {
                    loadAd(AdRequest.Builder().build())
                } catch (t: Throwable) {
                    Log.w("VizmoAds", "Banner load skipped: ${t.message}")
                }
            }
        }.onFailure { error ->
            Log.w("VizmoAds", "Banner AdView initialization skipped: ${error.message}")
        }.getOrNull()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, adView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { adView?.pause() }
                Lifecycle.Event.ON_RESUME -> runCatching { adView?.resume() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { adView?.destroy() }
        }
    }

    val isPartner = beneficiary == RevenueBeneficiary.CREATOR_PARTNER

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (compact) Color.Black.copy(alpha = 0.72f) else VizmoSurfaceElevated)
            .border(
                width = 1.dp,
                color = if (isPartner) {
                    VizmoOrange.copy(alpha = 0.4f)
                } else if (compact) {
                    Color.White.copy(alpha = 0.14f)
                } else {
                    com.example.ui.theme.VizmoDivider
                },
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = if (compact) 6.dp else 8.dp)
            .testTag("admob_banner_placement")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isPartner) VizmoOrange else if (compact) Color(0xFF22252C) else VizmoSurface)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = "AD",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isPartner) Color.White else VizmoOrange,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp
                        )
                    )
                }
                val cleanFormat = formatLabel.trim()
                val isShortsFormat = cleanFormat.contains("short", ignoreCase = true)
                Text(
                    text = if (isPartner) {
                        if (isShortsFormat) {
                            "Partner 70/30 Split · Creator Shorts Earnings"
                        } else {
                            "Partner 65/35 Split · Creator Long-Format Earnings"
                        }
                    } else {
                        if (cleanFormat.isNotEmpty()) {
                            "Platform AdMob 100% · $cleanFormat Hosting & Ops"
                        } else {
                            "Platform AdMob 100% · Hosting & Ops"
                        }
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (compact) Color.White else VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp
                    )
                )
            }
            Text(
                text = viewThresholdLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (compact) Color.White.copy(alpha = 0.78f) else VizmoTextSecondary,
                    fontSize = 10.sp
                )
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (compact) Color(0xFF141414) else com.example.ui.theme.VizmoChipSurface),
            contentAlignment = Alignment.Center
        ) {
            if (!adLoaded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Campaign,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "AdMob Video & Banner Companion Active",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = if (compact) Color.White.copy(alpha = 0.8f) else VizmoTextSecondary
                        )
                    )
                }
            }
            if (adView != null) {
                AndroidView(
                    factory = { adView },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
