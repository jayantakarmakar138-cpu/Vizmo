package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CreatorAnalyticsCalculator
import com.example.data.MonetizationEngine
import com.example.data.model.CreatorMediaItem
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.ui.components.CreatorModerationActionCard
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoSuccessGreen
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import java.util.Locale

@Composable
fun CreatorStudioDashboardTab(
    userProfile: UserProfile,
    userUploadedVideos: List<VideoItem>,
    userUploadedShorts: List<ShortItem>,
    userUploadedTimeline: List<CreatorMediaItem>,
    flaggedOwnerMedia: List<CreatorMediaItem>,
    onOpenAnalytics: () -> Unit,
    onOpenEarn: () -> Unit,
    onOpenContent: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onCreateVideoClick: () -> Unit,
    onCreateChannelClick: () -> Unit,
    onFixFlaggedClick: (CreatorMediaItem) -> Unit,
    onDeleteClick: (CreatorMediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestMedia = remember(userUploadedTimeline) {
        userUploadedTimeline.firstOrNull()
    }
    val latestRankByViews = remember(userUploadedTimeline, latestMedia) {
        if (latestMedia == null) 1
        else {
            val sorted = userUploadedTimeline.sortedByDescending { it.viewCount }
            (sorted.indexOfFirst { it.id == latestMedia.id } + 1).coerceAtLeast(1)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("studio_dashboard_tab"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Header: Channel Avatar, Channel Name, and Total Subscribers count
        item(key = "dashboard_header") {
            DashboardChannelHeader(
                userProfile = userProfile,
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
            )
        }

        // Optional prompt to create channel if not created yet
        if (!userProfile.isCreatorChannelCreated) {
            item(key = "dashboard_create_channel") {
                Box(
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(VizmoOrange.copy(alpha = 0.08f))
                        .border(1.dp, VizmoOrange.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Activate your Vizmo Creator Channel",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Set your channel name & handle to track full analytics and unlock monetization.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary
                            )
                        }
                        Button(
                            onClick = onCreateChannelClick,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Text("Create", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // 2. "Channel analytics (Last 28 days)" side-by-side summary cards
        item(key = "dashboard_analytics_28d") {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Channel analytics",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = VizmoTextPrimary
                        )
                        Text(
                            text = "Last 28 days",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenAnalytics)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("dashboard_view_analytics_link"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "View more",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = VizmoOrange,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                val (viewsSummary, watchSummary) = remember(userProfile, userUploadedTimeline) {
                    CreatorAnalyticsCalculator.computeDashboardSummary(
                        userProfile = userProfile,
                        userUploadedTimeline = userUploadedTimeline
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardMetricSummaryCard(
                        label = "Views",
                        value = viewsSummary.valueLabel,
                        trendLabel = viewsSummary.trendLabel,
                        hasPositiveTrend = viewsSummary.hasPositiveTrend,
                        onClick = onOpenAnalytics,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_views_card")
                    )
                    DashboardMetricSummaryCard(
                        label = "Watch time (hours)",
                        value = watchSummary.valueLabel,
                        trendLabel = watchSummary.trendLabel,
                        hasPositiveTrend = watchSummary.hasPositiveTrend,
                        onClick = onOpenAnalytics,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dashboard_watch_time_card")
                    )
                }
            }
        }

        // 3. "Latest published content" card with expandable stats
        item(key = "dashboard_latest_content") {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Latest published content",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = VizmoTextPrimary
                    )
                    if (userUploadedTimeline.size > 1) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenContent)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "All (${userUploadedTimeline.size})",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = VizmoTextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = VizmoTextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                if (latestMedia != null) {
                    LatestPublishedContentCard(
                        media = latestMedia,
                        rankByViews = latestRankByViews,
                        totalUploads = userUploadedTimeline.size,
                        onOpenMedia = {
                            when (latestMedia) {
                                is CreatorMediaItem.LongVideo -> onVideoClick(latestMedia.video)
                                is CreatorMediaItem.ShortClip -> onShortClick(latestMedia.short)
                            }
                        },
                        onGoToVideoAnalytics = onOpenAnalytics
                    )
                } else {
                    EmptyLatestContentCard(onUploadClick = onCreateVideoClick)
                }
            }
        }

        // 4. Policy / Flagged media alert (only shown when action is needed)
        if (flaggedOwnerMedia.isNotEmpty()) {
            item(key = "dashboard_flagged_alert") {
                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                    CreatorModerationActionCard(
                        flaggedMedia = flaggedOwnerMedia,
                        onFixClick = onFixFlaggedClick,
                        onDeleteClick = onDeleteClick
                    )
                }
            }
        }

        // 5. Compact Earnings Snapshot Shortcut -> routes straight to Earn tab
        item(key = "dashboard_earn_shortcut") {
            Row(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenEarn)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .testTag("dashboard_earn_shortcut_card"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(VizmoOrange.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MonetizationOn,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Monetization & Payouts",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Balance: ${MonetizationEngine.formatUsd(userProfile.creatorBalanceUsd)} · KYC: ${userProfile.monetizationSetupStatus.displayLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = "Open Earn tab",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun DashboardChannelHeader(
    userProfile: UserProfile,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("dashboard_channel_header"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(VizmoOrangeLight, VizmoOrange))
                )
                .border(1.5.dp, VizmoDivider, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = userProfile.avatarInitials.take(2),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = Color.White
            )
            if (!userProfile.avatarPhotoUri.isNullOrBlank()) {
                AsyncImage(
                    model = userProfile.avatarPhotoUri,
                    contentDescription = "${userProfile.name} avatar",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = userProfile.name,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = VizmoTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (userProfile.isCreatorChannelCreated) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Creator channel",
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatCompactCount(userProfile.subscriberCount.toInt()),
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 24.sp,
                color = VizmoTextPrimary
            )
            Text(
                text = "Total subscribers",
                style = MaterialTheme.typography.labelMedium,
                color = VizmoTextSecondary
            )
        }
    }
}

@Composable
private fun DashboardMetricSummaryCard(
    label: String,
    value: String,
    trendLabel: String,
    hasPositiveTrend: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = VizmoTextSecondary,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = value,
                fontFamily = OutfitFontFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 22.sp,
                color = VizmoTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (hasPositiveTrend) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(VizmoSuccessGreen.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = "Upward trend",
                        tint = VizmoSuccessGreen,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
        Text(
            text = trendLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (hasPositiveTrend) VizmoSuccessGreen else VizmoTextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun LatestPublishedContentCard(
    media: CreatorMediaItem,
    rankByViews: Int,
    totalUploads: Int,
    onOpenMedia: () -> Unit,
    onGoToVideoAnalytics: () -> Unit
) {
    var expanded by remember { mutableStateOf(true) }

    val avgPercentViewed = when (media) {
        is CreatorMediaItem.LongVideo -> media.video.retentionPercent.coerceIn(0, 100)
        is CreatorMediaItem.ShortClip -> media.short.retentionPercent.coerceIn(0, 100)
    }
    val likesCount = when (media) {
        is CreatorMediaItem.LongVideo -> media.video.baseLikesCount
        is CreatorMediaItem.ShortClip -> media.short.baseLikesCount
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("dashboard_latest_content_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Media Row: Thumbnail + Title + Publish time
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenMedia),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(108.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF1F2430), VizmoOrange.copy(alpha = 0.72f))
                        )
                    )
            ) {
                val mediaThumbUrl = when (media) {
                    is CreatorMediaItem.LongVideo -> media.video.resolvedThumbnailUrl
                    is CreatorMediaItem.ShortClip -> media.short.resolvedCoverUrl
                }
                if (!mediaThumbUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = mediaThumbUrl,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(VizmoBadgeDark)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (media.isShort) "SHORT" else media.durationLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = media.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 19.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Published ${media.timeAgoLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)

        // Expand/Collapse Header for Stats
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 2.dp)
                .testTag("dashboard_latest_stats_toggle"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Performance stats",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse stats" else "Expand stats",
                tint = VizmoTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LatestStatRow(
                    label = "Ranking by views",
                    value = "$rankByViews of ${totalUploads.coerceAtLeast(1)}",
                    showGreenTrend = rankByViews == 1
                )
                LatestStatRow(
                    label = "Views",
                    value = formatCompactCount(media.viewCount.toInt()),
                    showGreenTrend = media.viewCount > 0L
                )
                LatestStatRow(
                    label = "Average percentage viewed",
                    value = "$avgPercentViewed%",
                    showGreenTrend = avgPercentViewed >= 50
                )
                LatestStatRow(
                    label = "Likes",
                    value = formatCompactCount(likesCount),
                    showGreenTrend = likesCount > 0,
                    trailingIcon = Icons.Outlined.ThumbUp
                )

                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(999.dp))
                        .background(VizmoChipSurface)
                        .clickable(onClick = onGoToVideoAnalytics)
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = VizmoTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Go to video analytics",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun LatestStatRow(
    label: String,
    value: String,
    showGreenTrend: Boolean,
    trailingIcon: androidx.compose.ui.graphics.vector.ImageVector? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(
                color = VizmoTextSecondary,
                fontSize = 13.sp
            )
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (trailingIcon != null) {
                Icon(
                    imageVector = trailingIcon,
                    contentDescription = null,
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(14.dp)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            if (showGreenTrend) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(VizmoSuccessGreen.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowUpward,
                        contentDescription = null,
                        tint = VizmoSuccessGreen,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLatestContentCard(
    onUploadClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(VizmoOrange.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.VideoCall,
                contentDescription = null,
                tint = VizmoOrange,
                modifier = Modifier.size(26.dp)
            )
        }
        Text(
            text = "No published content yet",
            style = MaterialTheme.typography.titleSmall.copy(
                color = VizmoTextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = "Upload your first video or Short to unlock live ranking, retention, and view stats here.",
            style = MaterialTheme.typography.bodySmall,
            color = VizmoTextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onUploadClick,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = VizmoOrange,
                contentColor = Color.White
            )
        ) {
            Text("Upload content", fontWeight = FontWeight.Bold)
        }
    }
}
