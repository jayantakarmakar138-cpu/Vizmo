package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.AnalyticsOverviewMetric
import com.example.data.AudienceSegmentRow
import com.example.data.CreatorAnalyticsCalculator
import com.example.data.LiveTrendStat
import com.example.data.model.CreatorMediaItem
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoInfoBlue
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoSuccessGreen
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import java.util.Locale

private enum class AnalyticsSubTab(val label: String) {
    OVERVIEW("Overview"),
    CONTENT("Content"),
    AUDIENCE("Audience"),
    TRENDS("Trends")
}

private data class AnalyticsChartCardData(
    val title: String,
    val primaryValue: String,
    val deltaBadge: String,
    val subtitle: String,
    val accentColor: Color,
    val points: List<Float>,
    val peakLabel: String,
    val hasData: Boolean
)

@Composable
fun CreatorStudioAnalyticsTab(
    userProfile: UserProfile,
    userUploadedVideos: List<VideoItem>,
    userUploadedShorts: List<ShortItem>,
    userUploadedTimeline: List<CreatorMediaItem>,
    allCatalogVideos: List<VideoItem> = emptyList(),
    allCatalogShorts: List<ShortItem> = emptyList(),
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onCreateShortClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by rememberSaveable { mutableStateOf(AnalyticsSubTab.OVERVIEW) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("studio_analytics_tab")
    ) {
        // Top Sub-Tabs: Overview | Content | Audience | Trends
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .height(44.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnalyticsSubTab.entries.forEach { tab ->
                val isSelected = tab == selectedSubTab
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clickable { selectedSubTab = tab }
                        .testTag("analytics_subtab_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isSelected) VizmoTextPrimary else VizmoTextSecondary,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.5.sp
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.72f)
                            .height(2.5.dp)
                            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                            .background(if (isSelected) VizmoTextPrimary else Color.Transparent)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            when (selectedSubTab) {
                AnalyticsSubTab.OVERVIEW -> {
                    item(key = "overview_pager") {
                        AnalyticsOverviewPagerSection(
                            userProfile = userProfile,
                            userUploadedTimeline = userUploadedTimeline,
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                        )
                    }
                    item(key = "overview_realtime") {
                        AnalyticsRealtimeCard(
                            userProfile = userProfile,
                            userUploadedTimeline = userUploadedTimeline,
                            onVideoClick = onVideoClick,
                            onShortClick = onShortClick,
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )
                    }
                }

                AnalyticsSubTab.CONTENT -> {
                    item(key = "content_top_shorts") {
                        AnalyticsTopShortsSection(
                            shorts = userUploadedShorts,
                            onShortClick = onShortClick,
                            onCreateShortClick = onCreateShortClick,
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )
                    }
                    item(key = "content_top_videos_live") {
                        AnalyticsTopVideosAndLiveSection(
                            videos = userUploadedVideos,
                            onVideoClick = onVideoClick,
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                        )
                    }
                    item(key = "content_top_remixed") {
                        AnalyticsTopRemixedSection(
                            shorts = userUploadedShorts,
                            videos = userUploadedVideos,
                            onCreateShortClick = onCreateShortClick,
                            onShowMessage = onShowMessage,
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                        )
                    }
                }

                AnalyticsSubTab.AUDIENCE -> {
                    val demographics = CreatorAnalyticsCalculator.computeAudienceDemographics(
                        userProfile = userProfile,
                        userUploadedVideos = userUploadedVideos,
                        userUploadedShorts = userUploadedShorts
                    )
                    if (!demographics.hasData) {
                        item(key = "audience_empty") {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(VizmoSurface)
                                    .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                                    .clickable(onClick = onCreateShortClick)
                                    .padding(20.dp)
                                    .testTag("audience_empty_card")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        text = "Not enough audience data yet",
                                        fontFamily = OutfitFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.sp,
                                        color = VizmoTextPrimary
                                    )
                                    Text(
                                        text = "Age, Gender, and Geography demographics appear automatically once your videos or Shorts receive real viewers and subscribers. Tap here to publish a Short.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VizmoTextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        item(key = "audience_age") {
                            AudienceProgressCard(
                                title = "Age",
                                subtitle = "Viewer distribution · Last 28 days",
                                rows = demographics.ageRows,
                                barColor = VizmoOrange,
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .testTag("audience_age_card")
                            )
                        }
                        item(key = "audience_gender") {
                            AudienceProgressCard(
                                title = "Gender",
                                subtitle = "Viewer distribution · Last 28 days",
                                rows = demographics.genderRows,
                                barColor = VizmoInfoBlue,
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .testTag("audience_gender_card")
                            )
                        }
                        item(key = "audience_geography") {
                            AudienceProgressCard(
                                title = "Geography",
                                subtitle = "Top viewer countries · Last 28 days",
                                rows = demographics.geographyRows,
                                barColor = VizmoSuccessGreen,
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .testTag("audience_geography_card")
                            )
                        }
                    }
                }

                AnalyticsSubTab.TRENDS -> {
                    item(key = "trends_header") {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Trends for you",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = VizmoTextPrimary
                            )
                            Text(
                                text = "Rising audio tracks and topics computed from live Vizmo activity",
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary
                            )
                        }
                    }

                    val liveTrends = CreatorAnalyticsCalculator.computeLiveTrends(
                        allCatalogShorts = allCatalogShorts.ifEmpty { userUploadedShorts },
                        allCatalogVideos = allCatalogVideos.ifEmpty { userUploadedVideos }
                    )

                    if (liveTrends.isEmpty()) {
                        item(key = "trends_empty") {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(VizmoSurface)
                                    .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                                    .clickable(onClick = onCreateShortClick)
                                    .padding(18.dp)
                                    .testTag("trends_empty_card")
                            ) {
                                Text(
                                    text = "No trending sounds or topics available yet. Publish a Short or video to kick off a trend on Vizmo.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VizmoTextSecondary
                                )
                            }
                        }
                    } else {
                        items(items = liveTrends, key = { it.id }) { trend ->
                            TrendForYouRow(
                                trend = trend,
                                onUseTrend = {
                                    if (trend.isAudio) {
                                        onCreateShortClick()
                                    } else {
                                        onShowMessage("Saved topic \"${trend.title}\" to your Studio ideas")
                                    }
                                },
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsOverviewPagerSection(
    userProfile: UserProfile,
    userUploadedTimeline: List<CreatorMediaItem>,
    modifier: Modifier = Modifier
) {
    val cards = remember(userProfile, userUploadedTimeline) {
        CreatorAnalyticsCalculator.computeOverviewCards(
            userProfile = userProfile,
            userUploadedTimeline = userUploadedTimeline
        ).map { metric: AnalyticsOverviewMetric ->
            val accent = when (metric.id) {
                "views" -> VizmoOrange
                "watch_time" -> VizmoInfoBlue
                else -> VizmoSuccessGreen
            }
            AnalyticsChartCardData(
                title = metric.title,
                primaryValue = metric.primaryValue,
                deltaBadge = metric.deltaBadge,
                subtitle = metric.subtitle,
                accentColor = accent,
                points = metric.points,
                peakLabel = metric.peakLabel,
                hasData = metric.hasData
            )
        }
    }

    val pagerState = rememberPagerState(pageCount = { cards.size })

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 16.dp),
            pageSpacing = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("analytics_overview_pager")
        ) { page ->
            val card = cards[page]
            AnalyticsLineChartCard(card = card)
        }

        // Dots Indicator
        Row(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.testTag("analytics_pager_dots")
        ) {
            repeat(cards.size) { idx ->
                val active = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .height(7.dp)
                        .width(if (active) 20.dp else 7.dp)
                        .clip(CircleShape)
                        .background(if (active) VizmoOrange else VizmoDivider)
                )
            }
        }
    }
}

@Composable
private fun AnalyticsLineChartCard(
    card: AnalyticsChartCardData
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = card.title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = VizmoTextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = card.primaryValue,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 28.sp,
                    color = VizmoTextPrimary
                )
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (card.hasData) VizmoSuccessGreen.copy(alpha = 0.13f)
                        else VizmoChipSurface
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (card.hasData) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = VizmoSuccessGreen,
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = card.deltaBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (card.hasData) VizmoSuccessGreen else VizmoTextSecondary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Text(
            text = card.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = VizmoTextSecondary
        )

        // Custom smooth Canvas line + area chart
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(144.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 8.dp, bottom = 18.dp)
            ) {
                val width = size.width
                val height = size.height
                if (width <= 0f || height <= 0f || card.points.size < 2) return@Canvas

                // Subtle horizontal reference gridlines
                val gridLines = 3
                for (i in 0..gridLines) {
                    val y = height * (i.toFloat() / gridLines)
                    drawLine(
                        color = VizmoDivider.copy(alpha = 0.8f),
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val stepX = width / (card.points.size - 1)
                val coords = card.points.mapIndexed { idx, value ->
                    Offset(
                        x = idx * stepX,
                        y = height - (value.coerceIn(0.05f, 0.98f) * height)
                    )
                }

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        val prev = coords[i - 1]
                        val curr = coords[i]
                        val midX = (prev.x + curr.x) / 2f
                        cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                    }
                }

                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(coords.last().x, height)
                    lineTo(coords.first().x, height)
                    close()
                }

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            card.accentColor.copy(alpha = 0.26f),
                            card.accentColor.copy(alpha = 0.02f)
                        )
                    )
                )

                drawPath(
                    path = linePath,
                    color = card.accentColor,
                    style = Stroke(
                        width = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                // Highlight latest endpoint dot
                val endPt = coords.last()
                drawCircle(
                    color = VizmoBackground,
                    radius = 5.5.dp.toPx(),
                    center = endPt
                )
                drawCircle(
                    color = card.accentColor,
                    radius = 3.6.dp.toPx(),
                    center = endPt
                )
            }

            // X-axis date anchors
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("28d ago", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = VizmoTextSecondary)
                Text("14d ago", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = VizmoTextSecondary)
                Text("Today · Peak ${card.peakLabel}", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = VizmoTextSecondary)
            }
        }
    }
}

@Composable
private fun AnalyticsRealtimeCard(
    userProfile: UserProfile,
    userUploadedTimeline: List<CreatorMediaItem>,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val realtime = remember(userProfile, userUploadedTimeline) {
        CreatorAnalyticsCalculator.computeRealtimeSummary(
            userProfile = userProfile,
            userUploadedTimeline = userUploadedTimeline
        )
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Realtime",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = VizmoTextPrimary
                )
                Text(
                    text = "Updating live · Last 48 hours",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary
                )
            }
            Text(
                text = "${formatCompactCount(realtime.viewsLast48Hours.toInt())} views",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp,
                color = if (realtime.hasData) VizmoOrange else VizmoTextSecondary
            )
        }

        if (!realtime.hasData) {
            Text(
                text = "No realtime views yet. Views from the last 48 hours will chart here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = VizmoTextSecondary
            )
        } else {
            // Mini bar chart
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                realtime.hourlyBars.forEachIndexed { idx, ratio ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height((ratio * 50f).coerceAtLeast(4f).dp)
                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                            .background(
                                if (idx >= realtime.hourlyBars.size - 2) VizmoOrange else VizmoOrange.copy(alpha = 0.35f)
                            )
                    )
                }
            }
        }

        if (userUploadedTimeline.isNotEmpty()) {
            HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)
            userUploadedTimeline.sortedByDescending { it.viewCount }.take(3).forEach { media ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            when (media) {
                                is CreatorMediaItem.LongVideo -> onVideoClick(media.video)
                                is CreatorMediaItem.ShortClip -> onShortClick(media.short)
                            }
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = media.title,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = formatCompactCount(media.viewCount.toInt()),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsTopShortsSection(
    shorts: List<ShortItem>,
    onShortClick: (ShortItem) -> Unit,
    onCreateShortClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val topShorts = remember(shorts) {
        shorts.sortedByDescending { it.viewCount }.take(6)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Top Shorts",
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = VizmoTextPrimary
        )

        if (topShorts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                    .clickable(onClick = onCreateShortClick)
                    .padding(16.dp)
            ) {
                Text(
                    text = "Publish vertical Shorts to see your top-performing 3-column Shorts leaderboard here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VizmoTextSecondary
                )
            }
        } else {
            topShorts.chunked(3).forEach { rowShorts ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowShorts.forEach { shortItem ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(9f / 15f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0xFF1F2330), VizmoOrange.copy(alpha = 0.72f))
                                    )
                                )
                                .clickable { onShortClick(shortItem) }
                                .testTag("analytics_top_short_${shortItem.id}")
                        ) {
                            val thumb = shortItem.resolvedCoverUrl
                            if (!thumb.isNullOrBlank()) {
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = shortItem.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.76f))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = formatCompactCount(shortItem.viewCount.toInt()),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    repeat(3 - rowShorts.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsTopVideosAndLiveSection(
    videos: List<VideoItem>,
    onVideoClick: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val topVideos = remember(videos) {
        videos.sortedByDescending { it.viewCount }.take(8)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Top videos and live streams",
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
            color = VizmoTextPrimary,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        if (topVideos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = "Upload long-form videos or go live to track your top-performing broadcasts here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VizmoTextSecondary
                )
            }
        } else {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(items = topVideos, key = { "top_vid_${it.id}" }) { video ->
                    Column(
                        modifier = Modifier
                            .width(214.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VizmoSurface)
                            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                            .clickable { onVideoClick(video) }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .background(
                                    Brush.linearGradient(listOf(Color(0xFF1F2430), VizmoOrange.copy(alpha = 0.65f)))
                                )
                        ) {
                            val thumb = video.resolvedThumbnailUrl
                            if (!thumb.isNullOrBlank()) {
                                AsyncImage(
                                    model = thumb,
                                    contentDescription = video.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (video.isLive) VizmoLiveRed else VizmoBadgeDark)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (video.isLive) "LIVE" else video.durationLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatCompactCount(video.viewCount.toInt())} views · ${video.timeAgoLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VizmoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsTopRemixedSection(
    shorts: List<ShortItem>,
    videos: List<VideoItem>,
    onCreateShortClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val remixedEntries = remember(shorts, videos) {
        CreatorAnalyticsCalculator.computeTopRemixed(shorts = shorts, videos = videos)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Repeat,
                contentDescription = null,
                tint = VizmoOrange,
                modifier = Modifier.size(19.dp)
            )
            Text(
                text = "Top remixed",
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = VizmoTextPrimary
            )
        }

        if (remixedEntries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onCreateShortClick)
                    .padding(vertical = 4.dp)
                    .testTag("analytics_remixed_empty")
            ) {
                Text(
                    text = "No remixed audio or clips yet. Publish a Short with original audio to track remixes here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = VizmoTextSecondary
                )
            }
        } else {
            remixedEntries.forEachIndexed { idx, entry ->
                if (idx > 0) HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onShowMessage("${entry.title} · ${entry.remixCountLabel} (${entry.remixViewsLabel})")
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VizmoOrange.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.GraphicEq,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${entry.remixCountLabel} · ${entry.remixViewsLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AudienceProgressCard(
    title: String,
    subtitle: String,
    rows: List<AudienceSegmentRow>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp,
                color = VizmoTextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = VizmoTextSecondary
            )
        }

        rows.forEach { row ->
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = row.label,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                    Text(
                        text = String.format(Locale.US, "%.1f%%", row.percent * 100f),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(VizmoChipSurface)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(row.percent.coerceIn(0.02f, 1f))
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(barColor)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendForYouRow(
    trend: LiveTrendStat,
    onUseTrend: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .clickable(onClick = onUseTrend)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    if (trend.isAudio) VizmoOrange.copy(alpha = 0.14f)
                    else VizmoInfoBlue.copy(alpha = 0.14f)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (trend.isAudio) Icons.Outlined.MusicNote else Icons.Rounded.TrendingUp,
                contentDescription = null,
                tint = if (trend.isAudio) VizmoOrange else VizmoInfoBlue,
                modifier = Modifier.size(21.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = trend.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${trend.category} · ${trend.usageLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = VizmoTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .background(VizmoSuccessGreen.copy(alpha = 0.13f))
                .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Text(
                text = trend.growthLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoSuccessGreen,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}
