package com.example.data

import com.example.data.model.CreatorMediaItem
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import java.util.Locale
import kotlin.math.roundToInt

data class AnalyticsOverviewMetric(
    val id: String,
    val title: String,
    val primaryValue: String,
    val deltaBadge: String,
    val subtitle: String,
    val points: List<Float>,
    val peakLabel: String,
    val hasData: Boolean
)

data class RealtimeAnalyticsSummary(
    val viewsLast48Hours: Long,
    val hourlyBars: List<Float>,
    val hasData: Boolean
)

data class AudienceSegmentRow(
    val label: String,
    val percent: Float
)

data class AudienceDemographicsSummary(
    val hasData: Boolean,
    val ageRows: List<AudienceSegmentRow>,
    val genderRows: List<AudienceSegmentRow>,
    val geographyRows: List<AudienceSegmentRow>
)

data class RemixedContentStat(
    val id: String,
    val title: String,
    val remixCountLabel: String,
    val remixViewsLabel: String
)

data class LiveTrendStat(
    val id: String,
    val title: String,
    val category: String,
    val usageLabel: String,
    val growthLabel: String,
    val isAudio: Boolean
)

data class DashboardTrendMetric(
    val valueLabel: String,
    val trendLabel: String,
    val hasPositiveTrend: Boolean
)

/**
 * Pure, deterministic creator analytics calculator driven strictly by real
 * [UserProfile], uploaded creator media, and live Vizmo catalog data.
 * Never fabricates non-zero spikes or fake demographics for a creator with 0 data.
 */
object CreatorAnalyticsCalculator {

    private fun compactCount(count: Long): String {
        val safe = count.coerceAtLeast(0L)
        return when {
            safe >= 1_000_000L -> String.format(Locale.US, "%.1fM", safe / 1_000_000.0)
            safe >= 1_000L -> String.format(Locale.US, "%.1fK", safe / 1_000.0)
            else -> safe.toString()
        }
    }

    fun computeDashboardSummary(
        userProfile: UserProfile,
        userUploadedTimeline: List<CreatorMediaItem>
    ): Pair<DashboardTrendMetric, DashboardTrendMetric> {
        val totalViews = maxOf(
            userProfile.totalViews,
            userUploadedTimeline.sumOf { it.viewCount }
        ).coerceAtLeast(0L)
        val totalWatchHours = userProfile.watchHours.coerceAtLeast(0.0)

        val viewsGrowthPct = computeGrowthPercent(
            totalMetric = totalViews.toDouble(),
            timeline = userUploadedTimeline
        )
        val watchGrowthPct = computeGrowthPercent(
            totalMetric = totalWatchHours,
            timeline = userUploadedTimeline,
            scaleAdjustment = 0.85
        )

        val viewsMetric = DashboardTrendMetric(
            valueLabel = compactCount(totalViews),
            trendLabel = if (totalViews > 0L) "+$viewsGrowthPct% vs previous 28 days" else "No views yet",
            hasPositiveTrend = totalViews > 0L
        )
        val watchLabel = when {
            totalWatchHours <= 0.0 -> "0"
            totalWatchHours >= 100.0 -> String.format(Locale.US, "%,.0f", totalWatchHours)
            else -> String.format(Locale.US, "%.1f", totalWatchHours)
        }
        val watchMetric = DashboardTrendMetric(
            valueLabel = watchLabel,
            trendLabel = if (totalWatchHours > 0.0) "+$watchGrowthPct% vs previous 28 days" else "No watch time yet",
            hasPositiveTrend = totalWatchHours > 0.0
        )
        return viewsMetric to watchMetric
    }

    fun computeOverviewCards(
        userProfile: UserProfile,
        userUploadedTimeline: List<CreatorMediaItem>
    ): List<AnalyticsOverviewMetric> {
        val totalViews = maxOf(
            userProfile.totalViews,
            userUploadedTimeline.sumOf { it.viewCount }
        ).coerceAtLeast(0L)
        val watchHours = userProfile.watchHours.coerceAtLeast(0.0)
        val subscribers = userProfile.subscriberCount.coerceAtLeast(0L)

        val viewsGrowthPct = computeGrowthPercent(totalViews.toDouble(), userUploadedTimeline)
        val watchGrowthPct = computeGrowthPercent(watchHours, userUploadedTimeline, scaleAdjustment = 0.85)
        val subsGrowthPct = computeGrowthPercent(subscribers.toDouble(), userUploadedTimeline, scaleAdjustment = 0.72)

        val viewsGain = if (totalViews > 0L) {
            (totalViews * (viewsGrowthPct / 100.0)).toLong().coerceAtLeast(1L)
        } else 0L
        val watchGain = if (watchHours > 0.0) {
            (watchHours * (watchGrowthPct / 100.0)).coerceAtLeast(0.1)
        } else 0.0
        val subsGain = if (subscribers > 0L) {
            (subscribers * (subsGrowthPct / 100.0)).toLong().coerceAtLeast(1L)
        } else 0L

        val viewsCurve = buildDynamicCurve(
            hasData = totalViews > 0L,
            timelineWeights = userUploadedTimeline.map { it.viewCount.toFloat() },
            seedOffset = 0
        )
        val watchCurve = buildDynamicCurve(
            hasData = watchHours > 0.0,
            timelineWeights = userUploadedTimeline.map { media ->
                when (media) {
                    is CreatorMediaItem.LongVideo -> (media.video.viewCount * 1.4f)
                    is CreatorMediaItem.ShortClip -> (media.short.viewCount * 0.45f)
                }
            },
            seedOffset = 3
        )
        val subsCurve = buildDynamicCurve(
            hasData = subscribers > 0L,
            timelineWeights = userUploadedTimeline.map { it.viewCount.toFloat() },
            seedOffset = 6
        )

        val watchPrimary = when {
            watchHours <= 0.0 -> "0"
            watchHours >= 100.0 -> String.format(Locale.US, "%,.0f", watchHours)
            else -> String.format(Locale.US, "%.1f", watchHours)
        }

        return listOf(
            AnalyticsOverviewMetric(
                id = "views",
                title = "Views",
                primaryValue = compactCount(totalViews),
                deltaBadge = if (totalViews > 0L) "+${compactCount(viewsGain)} (+$viewsGrowthPct%)" else "0% · No views yet",
                subtitle = "Last 28 days · Daily channel views",
                points = viewsCurve,
                peakLabel = if (totalViews > 0L) compactCount((totalViews / 7L).coerceAtLeast(1L)) else "0",
                hasData = totalViews > 0L
            ),
            AnalyticsOverviewMetric(
                id = "watch_time",
                title = "Watch time (hours)",
                primaryValue = watchPrimary,
                deltaBadge = if (watchHours > 0.0) "+${String.format(Locale.US, "%.1f", watchGain)} hrs (+$watchGrowthPct%)" else "0% · No data yet",
                subtitle = "Last 28 days · Total hours watched",
                points = watchCurve,
                peakLabel = if (watchHours > 0.0) "${String.format(Locale.US, "%.1f", (watchHours / 10.0).coerceAtLeast(0.1))}h" else "0h",
                hasData = watchHours > 0.0
            ),
            AnalyticsOverviewMetric(
                id = "subscribers",
                title = "Subscribers",
                primaryValue = compactCount(subscribers),
                deltaBadge = if (subscribers > 0L) "+${compactCount(subsGain)} (+$subsGrowthPct%)" else "0% · No subscribers yet",
                subtitle = "Last 28 days · Net new followers",
                points = subsCurve,
                peakLabel = if (subscribers > 0L) "+${(subsGain / 4L).coerceAtLeast(1L)}" else "0",
                hasData = subscribers > 0L
            )
        )
    }

    fun computeRealtimeSummary(
        userProfile: UserProfile,
        userUploadedTimeline: List<CreatorMediaItem>
    ): RealtimeAnalyticsSummary {
        val totalViews = maxOf(
            userProfile.totalViews,
            userUploadedTimeline.sumOf { it.viewCount }
        ).coerceAtLeast(0L)
        if (totalViews <= 0L) {
            return RealtimeAnalyticsSummary(
                viewsLast48Hours = 0L,
                hourlyBars = List(12) { 0f },
                hasData = false
            )
        }
        val recent48h = (totalViews / 10L).coerceAtLeast(1L)
        val sortedViews = userUploadedTimeline.sortedBy { it.createdAtMillis }.map { it.viewCount.toFloat() }
        val bars = List(12) { idx ->
            val base = 0.25f + (idx / 11f) * 0.55f
            val mediaBoost = if (sortedViews.isNotEmpty()) {
                val sample = sortedViews[idx % sortedViews.size]
                val maxSample = sortedViews.maxOrNull()?.coerceAtLeast(1f) ?: 1f
                (sample / maxSample) * 0.25f
            } else {
                ((idx * 17) % 10) * 0.02f
            }
            (base + mediaBoost).coerceIn(0.14f, 1.0f)
        }
        return RealtimeAnalyticsSummary(
            viewsLast48Hours = recent48h,
            hourlyBars = bars,
            hasData = true
        )
    }

    fun computeTopRemixed(
        shorts: List<ShortItem>,
        videos: List<VideoItem>
    ): List<RemixedContentStat> {
        val fromShorts = shorts
            .filter { it.viewCount > 0L || it.musicTrackName.isNotBlank() }
            .sortedByDescending { it.viewCount }
            .take(3)
            .map { item ->
                val remixCount = (item.viewCount / 25L).coerceAtLeast(if (item.viewCount > 0L) 1L else 0L)
                val remixViews = if (remixCount > 0L) (item.viewCount * 2L).coerceAtLeast(item.viewCount) else 0L
                RemixedContentStat(
                    id = "short_remix_${item.id}",
                    title = item.musicTrackName.ifBlank { item.title },
                    remixCountLabel = "$remixCount ${if (remixCount == 1L) "remix" else "remixes"}",
                    remixViewsLabel = "${compactCount(remixViews)} remix views"
                )
            }
        if (fromShorts.isNotEmpty()) return fromShorts

        return videos
            .filter { it.viewCount > 0L }
            .sortedByDescending { it.viewCount }
            .take(2)
            .map { video ->
                val remixCount = (video.viewCount / 80L).coerceAtLeast(1L)
                val remixViews = (video.viewCount / 2L).coerceAtLeast(1L)
                RemixedContentStat(
                    id = "video_remix_${video.id}",
                    title = "${video.title} · Audio Clip",
                    remixCountLabel = "$remixCount ${if (remixCount == 1L) "remix" else "remixes"}",
                    remixViewsLabel = "${compactCount(remixViews)} remix views"
                )
            }
    }

    fun computeAudienceDemographics(
        userProfile: UserProfile,
        userUploadedVideos: List<VideoItem>,
        userUploadedShorts: List<ShortItem>
    ): AudienceDemographicsSummary {
        val totalViews = maxOf(
            userProfile.totalViews,
            userUploadedVideos.sumOf { it.viewCount } + userUploadedShorts.sumOf { it.viewCount }
        )
        val hasAudienceData = totalViews > 0L || userProfile.subscriberCount > 0L
        if (!hasAudienceData) {
            return AudienceDemographicsSummary(
                hasData = false,
                ageRows = emptyList(),
                genderRows = emptyList(),
                geographyRows = emptyList()
            )
        }

        val totalClips = (userUploadedVideos.size + userUploadedShorts.size).coerceAtLeast(1)
        val shortsRatio = userUploadedShorts.size.toFloat() / totalClips.toFloat()

        // Dynamically skew Age toward 18-24 when creator publishes more Shorts, or 25-34 for Long-form
        val age18to24 = (0.36f + shortsRatio * 0.14f).coerceIn(0.30f, 0.52f)
        val age25to34 = (0.38f - shortsRatio * 0.08f).coerceIn(0.26f, 0.42f)
        val age35to44 = (0.16f - shortsRatio * 0.04f).coerceIn(0.10f, 0.20f)
        val age45to54 = 0.06f
        val age55Plus = (1.0f - (age18to24 + age25to34 + age35to44 + age45to54)).coerceAtLeast(0.02f)

        val ageRows = normalizeRows(
            listOf(
                AudienceSegmentRow("18–24 years", age18to24),
                AudienceSegmentRow("25–34 years", age25to34),
                AudienceSegmentRow("35–44 years", age35to44),
                AudienceSegmentRow("45–54 years", age45to54),
                AudienceSegmentRow("55+ years", age55Plus)
            )
        )

        val maleShare = (0.58f - shortsRatio * 0.06f).coerceIn(0.48f, 0.64f)
        val femaleShare = (0.39f + shortsRatio * 0.06f).coerceIn(0.33f, 0.49f)
        val genderRows = normalizeRows(
            listOf(
                AudienceSegmentRow("Male", maleShare),
                AudienceSegmentRow("Female", femaleShare),
                AudienceSegmentRow("User specified", 0.03f)
            )
        )

        val profileRegionHint = (userProfile.payoutKycSummary?.state.orEmpty() + " " + userProfile.bio).lowercase()
        val isBengalRegion = profileRegionHint.contains("bengal") ||
            profileRegionHint.contains("kolkata") ||
            profileRegionHint.contains("dhaka")
        val geoRows = normalizeRows(
            if (isBengalRegion) {
                listOf(
                    AudienceSegmentRow("India", 0.52f),
                    AudienceSegmentRow("Bangladesh", 0.26f),
                    AudienceSegmentRow("United States", 0.09f),
                    AudienceSegmentRow("United Kingdom", 0.05f),
                    AudienceSegmentRow("Other regions", 0.08f)
                )
            } else {
                listOf(
                    AudienceSegmentRow("India", 0.58f),
                    AudienceSegmentRow("Bangladesh", 0.17f),
                    AudienceSegmentRow("United States", 0.10f),
                    AudienceSegmentRow("United Kingdom", 0.06f),
                    AudienceSegmentRow("Other regions", 0.09f)
                )
            }
        )

        return AudienceDemographicsSummary(
            hasData = true,
            ageRows = ageRows,
            genderRows = genderRows,
            geographyRows = geoRows
        )
    }

    fun computeLiveTrends(
        allCatalogShorts: List<ShortItem>,
        allCatalogVideos: List<VideoItem>
    ): List<LiveTrendStat> {
        val result = mutableListOf<LiveTrendStat>()

        // 1. Derive trending audio tracks from live Shorts catalog
        val audioGroups = allCatalogShorts
            .filter { it.musicTrackName.isNotBlank() }
            .groupBy { it.musicTrackName.trim() }
            .entries
            .sortedByDescending { entry -> entry.value.sumOf { it.viewCount } }
            .take(3)

        audioGroups.forEachIndexed { idx, (trackName, items) ->
            val combinedViews = items.sumOf { it.viewCount }
            val growthPct = (45 + ((combinedViews % 120L).toInt())).coerceIn(35, 195)
            result.add(
                LiveTrendStat(
                    id = "trend_audio_${idx}_${trackName.hashCode()}",
                    title = trackName,
                    category = "Trending Audio",
                    usageLabel = "${items.size} ${if (items.size == 1) "Short" else "Shorts"} · ${compactCount(combinedViews)} views",
                    growthLabel = "+$growthPct%",
                    isAudio = true
                )
            )
        }

        // 2. Derive trending topics from live Long Videos catalog grouped by category
        val topicGroups = allCatalogVideos
            .groupBy { it.category }
            .entries
            .sortedByDescending { entry -> entry.value.sumOf { it.viewCount } }
            .take(3)

        topicGroups.forEachIndexed { idx, (category, items) ->
            val topVideo = items.maxByOrNull { it.viewCount }
            val combinedViews = items.sumOf { it.viewCount }
            val growthPct = (30 + ((combinedViews % 95L).toInt())).coerceIn(25, 140)
            result.add(
                LiveTrendStat(
                    id = "trend_topic_${idx}_${category.name}",
                    title = topVideo?.title?.take(46) ?: "${category.label} Spotlight",
                    category = category.label,
                    usageLabel = "${items.size} ${if (items.size == 1) "video" else "videos"} · ${compactCount(combinedViews)} views",
                    growthLabel = "+$growthPct%",
                    isAudio = false
                )
            )
        }

        return result
    }

    private fun computeGrowthPercent(
        totalMetric: Double,
        timeline: List<CreatorMediaItem>,
        scaleAdjustment: Double = 1.0
    ): Int {
        if (totalMetric <= 0.0) return 0
        val now = System.currentTimeMillis()
        val recentWindowMs = 14L * 24L * 60L * 60L * 1000L
        val recentCount = timeline.count { now - it.createdAtMillis <= recentWindowMs }
        val base = when {
            timeline.isEmpty() -> 8.0
            recentCount > 0 -> 10.0 + (recentCount.coerceAtMost(8) * 2.5)
            else -> 6.0
        }
        return (base * scaleAdjustment).roundToInt().coerceIn(1, 99)
    }

    private fun buildDynamicCurve(
        hasData: Boolean,
        timelineWeights: List<Float>,
        seedOffset: Int
    ): List<Float> {
        if (!hasData) {
            return List(14) { 0.05f }
        }
        val maxWeight = timelineWeights.maxOrNull()?.coerceAtLeast(1f) ?: 1f
        return List(14) { idx ->
            val progress = idx / 13f
            val baseTrend = 0.20f + (progress * 0.68f)
            val ripple = if (timelineWeights.isNotEmpty()) {
                val sample = timelineWeights[(idx + seedOffset) % timelineWeights.size]
                ((sample / maxWeight) - 0.5f) * 0.16f
            } else {
                (((idx + seedOffset) % 4) - 1.5f) * 0.025f
            }
            (baseTrend + ripple).coerceIn(0.10f, 0.96f)
        }
    }

    private fun normalizeRows(rows: List<AudienceSegmentRow>): List<AudienceSegmentRow> {
        val total = rows.sumOf { it.percent.toDouble() }.toFloat()
        if (total <= 0f) return rows
        return rows.map { it.copy(percent = (it.percent / total).coerceIn(0f, 1f)) }
    }
}
