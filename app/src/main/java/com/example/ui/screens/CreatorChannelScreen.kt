package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.MonetizationEngine
import com.example.data.model.BrandCollabValidator
import com.example.data.model.Channel
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPost
import com.example.data.model.ShortItem
import com.example.data.model.VideoItem
import com.example.ui.components.BoostActionPill
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CreatorMediaListRow
import com.example.ui.components.PromotedBadge
import com.example.ui.components.ShortThumbnailArtwork
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun CreatorChannelScreen(
    channel: Channel,
    timeline: List<CreatorMediaItem>,
    videos: List<VideoItem>,
    shorts: List<ShortItem>,
    posts: List<CreatorPost>,
    isSubscribed: Boolean,
    isOwnChannel: Boolean = false,
    inlinePlayingVideoId: String?,
    onBack: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onEditProfileClick: () -> Unit = {},
    onInlinePlayClick: (VideoItem) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    onEditThumbnailClick: ((CreatorMediaItem) -> Unit)? = null,
    onBoostClick: ((CreatorMediaItem) -> Unit)? = null,
    onDeleteClick: ((CreatorMediaItem) -> Unit)? = null,
    onShareChannel: () -> Unit = {},
    activeMembership: ChannelMembershipRecord? = null,
    onOpenMembershipSheet: () -> Unit = {},
    onOpenBrandCollabSheet: () -> Unit = {},
    downloadingLiveReplayIds: Set<String> = emptySet(),
    downloadedLiveReplayIds: Set<String> = emptySet(),
    onDownloadLiveReplayClick: ((CreatorMediaItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var selectedTabIndex by remember(channel.id) { mutableIntStateOf(0) }
    val tabTitles = listOf(
        "Latest (${timeline.size})",
        "Videos (${videos.size})",
        "Shorts (${shorts.size})",
        "Posts (${posts.size})"
    )

    val shortsEligible = MonetizationEngine.isShortsMonetized(channel.subscriberCount, channel.shortsViews)
    val longEligible = MonetizationEngine.isLongFormatMonetized(channel.subscriberCount, channel.watchHours)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("creator_channel_screen")
    ) {
        // Top Header Bar (centered inside responsive container on wide screens)
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 920.dp)
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("creator_channel_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = VizmoTextPrimary
                )
            }
            Text(
                text = channel.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onShareChannel,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("creator_channel_share")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share ${channel.name}",
                    tint = VizmoTextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Box(
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        when {
                            isOwnChannel -> VizmoChipSurface
                            isSubscribed -> VizmoChipSurface
                            else -> VizmoOrange
                        }
                    )
                    .clickable(onClick = if (isOwnChannel) onEditProfileClick else onToggleSubscribe)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
                    .testTag(if (isOwnChannel) "creator_channel_edit_profile" else "creator_channel_subscribe")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isOwnChannel) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit profile",
                            tint = VizmoOrange,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = when {
                            isOwnChannel -> "Edit profile"
                            isSubscribed -> "Subscribed"
                            else -> "Subscribe"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isOwnChannel || isSubscribed) VizmoTextPrimary else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Instant Creator Banner & Metrics Header
            item(key = "creator_banner") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(channel.avatarColorHex).copy(alpha = 0.72f),
                                        Color(0xFF1A120C),
                                        VizmoOrange.copy(alpha = 0.65f)
                                    )
                                )
                            )
                    ) {
                        if (!channel.coverPhotoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = channel.coverPhotoUri,
                                contentDescription = "${channel.name} cover banner",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.25f))
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ChannelAvatar(channel = channel, size = 64.dp)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = channel.name,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = VizmoTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (channel.isVerified) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Verified",
                                        tint = VizmoOrange,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${channel.handle} · ${channel.subscriberCountLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary
                            )
                            if (channel.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = channel.bio,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = VizmoTextPrimary,
                                        lineHeight = 16.sp
                                    ),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("creator_channel_bio")
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(VizmoSurfaceElevated)
                                    .border(
                                        1.dp,
                                        if (shortsEligible || longEligible) VizmoOrange.copy(alpha = 0.5f) else VizmoDivider,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MonetizationOn,
                                    contentDescription = null,
                                    tint = if (shortsEligible || longEligible) VizmoOrange else VizmoTextSecondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = when {
                                        shortsEligible && longEligible -> "70/30 Shorts & 65/35 Long Revenue Split Active"
                                        shortsEligible -> "Shorts 70/30 Split Active · Long 100% Platform AdMob"
                                        longEligible -> "Long-Format 65/35 Split Active · Shorts 100% Platform AdMob"
                                        else -> "Pre-Monetization · 100% Platform AdMob (Ops & Hosting)"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (shortsEligible || longEligible) VizmoOrange else VizmoTextSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChannelFormatStatusChip(
                                    label = if (shortsEligible) "Shorts: 70/30 Split" else "Shorts: ${formatCompactCount(channel.shortsViews.toInt())}/100K",
                                    isActive = shortsEligible
                                )
                                ChannelFormatStatusChip(
                                    label = if (longEligible) "Long: 65/35 Split" else "Long: ${channel.watchHours.toInt()}/2K hrs",
                                    isActive = longEligible
                                )
                            }
                        }
                    }

                    // Channel Membership & Creator Support Action Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val isMember = activeMembership?.isActive == true
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(
                                    if (isMember) VizmoOrange.copy(alpha = 0.16f) else VizmoSurfaceElevated
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isMember) VizmoOrange else VizmoOrange.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(onClick = onOpenMembershipSheet)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("creator_channel_membership_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WorkspacePremium,
                                    contentDescription = "Channel Membership",
                                    tint = VizmoOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = when {
                                            isOwnChannel -> "Channel Memberships Active"
                                            isMember -> "Member · ${activeMembership?.tier?.displayName}"
                                            else -> "Join Channel Membership"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            isOwnChannel -> "Supporter, Insider & VIP tiers · 70% creator / 30% Vizmo"
                                            isMember -> "${MonetizationEngine.formatUsd(activeMembership?.monthlyPriceUsd ?: 0.0)}/mo · Manage tier & perks"
                                            else -> "Unlock badges & perks from $1.99/mo · 70% goes to creator"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = VizmoTextSecondary,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (isMember || isOwnChannel) VizmoChipSurface else VizmoOrange)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = when {
                                        isOwnChannel -> "Tiers"
                                        isMember -> "Manage"
                                        else -> "Join"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isMember || isOwnChannel) VizmoTextPrimary else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    // Brand Collaboration / Sponsor button for Verified & Popular Creator Profiles (private phone stays hidden)
                    if (!isOwnChannel && BrandCollabValidator.isEligibleForBrandCollab(channel)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 12.dp)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .background(VizmoSurfaceElevated)
                                .border(
                                    width = 1.dp,
                                    color = VizmoTextPrimary.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable(onClick = onOpenBrandCollabSheet)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("creator_channel_brand_collab_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Handshake,
                                    contentDescription = "Brand Collab or Sponsor",
                                    tint = VizmoOrange,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Brand Collab / Sponsor",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Send paid partnership brief · Private phone protected",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = VizmoTextSecondary,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(VizmoTextPrimary)
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = "Sponsor",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }

                    // Instant Tabs: Videos / Shorts / Posts
                    TabRow(
                        selectedTabIndex = selectedTabIndex,
                        containerColor = VizmoBackground,
                        contentColor = VizmoOrange,
                        indicator = { tabPositions ->
                            if (selectedTabIndex < tabPositions.size) {
                                TabRowDefaults.SecondaryIndicator(
                                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                                    color = VizmoOrange
                                )
                            }
                        }
                    ) {
                        tabTitles.forEachIndexed { index, title ->
                            Tab(
                                selected = selectedTabIndex == index,
                                onClick = { selectedTabIndex = index },
                                text = {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = if (selectedTabIndex == index) VizmoTextPrimary else VizmoTextSecondary,
                                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            when (selectedTabIndex) {
                0 -> {
                    if (timeline.isEmpty()) {
                        item(key = "empty_timeline") {
                            EmptyChannelTabMessage("No videos or Shorts published by this creator yet.")
                        }
                    } else {
                        item(key = "latest_sort_bar") {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 920.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "All uploads · Sorted Latest first",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = VizmoTextSecondary
                                    )
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(VizmoOrange.copy(alpha = 0.16f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Latest",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = VizmoOrange,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                            }
                        }
                        items(items = timeline, key = { "creator_timeline_${it.id}" }) { mediaItem ->
                            Box(modifier = Modifier.widthIn(max = 920.dp)) {
                                CreatorMediaListRow(
                                    item = mediaItem,
                                    onVideoClick = onVideoClick,
                                    onShortClick = onShortClick,
                                    onOptionsClick = onOptionsClick,
                                    onEditThumbnailClick = if (isOwnChannel) onEditThumbnailClick else null,
                                    onBoostClick = if (isOwnChannel) onBoostClick else null,
                                    onDeleteClick = if (isOwnChannel) onDeleteClick else null,
                                    isDownloadingLiveReplay = downloadingLiveReplayIds.contains(mediaItem.rawMediaId),
                                    isLiveReplayDownloaded = downloadedLiveReplayIds.contains(mediaItem.rawMediaId),
                                    onDownloadLiveReplayClick = if (isOwnChannel) onDownloadLiveReplayClick else null
                                )
                            }
                        }
                    }
                }

                1 -> {
                    if (videos.isEmpty()) {
                        item(key = "empty_videos") {
                            EmptyChannelTabMessage("No long-format videos published by this creator yet.")
                        }
                    } else {
                        items(items = videos, key = { "creator_vid_${it.id}" }) { video ->
                            Box(modifier = Modifier.widthIn(max = 920.dp)) {
                                CreatorMediaListRow(
                                    item = CreatorMediaItem.LongVideo(video),
                                    onVideoClick = onVideoClick,
                                    onShortClick = onShortClick,
                                    onOptionsClick = onOptionsClick,
                                    onEditThumbnailClick = if (isOwnChannel) onEditThumbnailClick else null,
                                    onBoostClick = if (isOwnChannel) onBoostClick else null,
                                    onDeleteClick = if (isOwnChannel) onDeleteClick else null,
                                    isDownloadingLiveReplay = downloadingLiveReplayIds.contains(video.id),
                                    isLiveReplayDownloaded = downloadedLiveReplayIds.contains(video.id),
                                    onDownloadLiveReplayClick = if (isOwnChannel) onDownloadLiveReplayClick else null
                                )
                            }
                        }
                    }
                }

                2 -> {
                    if (shorts.isEmpty()) {
                        item(key = "empty_shorts") {
                            EmptyChannelTabMessage("No vertical Shorts published by this creator yet.")
                        }
                    } else {
                        val rows = shorts.chunked(2)
                        items(items = rows, key = { "short_row_${it.first().id}" }) { rowItems ->
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 920.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { shortItem ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(9f / 16f)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(VizmoSurfaceElevated)
                                            .clickable { onShortClick(shortItem) }
                                    ) {
                                        ShortThumbnailArtwork(
                                            short = shortItem,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)),
                                                        startY = 210f
                                                    )
                                                )
                                        )
                                        Row(
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(8.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(VizmoOrange.copy(alpha = 0.9f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Bolt,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "${formatCompactCount(shortItem.viewCount.toInt())} views",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color.White,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                        if (isOwnChannel && (onEditThumbnailClick != null || onDeleteClick != null)) {
                                            Column(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                if (onEditThumbnailClick != null) {
                                                    IconButton(
                                                        onClick = {
                                                            onEditThumbnailClick(
                                                                CreatorMediaItem.ShortClip(
                                                                    short = shortItem,
                                                                    formattedViewsLabel = "${formatCompactCount(shortItem.viewCount.toInt())} views"
                                                                )
                                                            )
                                                        },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("edit_short_thumbnail_${shortItem.id}")
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(32.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.Black.copy(alpha = 0.72f))
                                                                .border(1.dp, VizmoOrange.copy(alpha = 0.85f), CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Filled.Edit,
                                                                contentDescription = "Edit thumbnail for ${shortItem.title}",
                                                                tint = VizmoOrange,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (onDeleteClick != null) {
                                                    IconButton(
                                                        onClick = {
                                                            onDeleteClick(
                                                                CreatorMediaItem.ShortClip(
                                                                    short = shortItem,
                                                                    formattedViewsLabel = "${formatCompactCount(shortItem.viewCount.toInt())} views"
                                                                )
                                                            )
                                                        },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("delete_short_${shortItem.id}")
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(32.dp)
                                                                .clip(CircleShape)
                                                                .background(Color.Black.copy(alpha = 0.72f))
                                                                .border(1.dp, VizmoLiveRed.copy(alpha = 0.85f), CircleShape),
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.DeleteOutline,
                                                                contentDescription = "Delete Short ${shortItem.title}",
                                                                tint = VizmoLiveRed,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (shortItem.isActivelyBoosted()) {
                                                PromotedBadge(compact = true)
                                            }
                                            Text(
                                                text = shortItem.title,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${formatCompactCount(shortItem.viewCount.toInt())} views · ${shortItem.timeAgoLabel}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = VizmoTextSecondary,
                                                    fontSize = 11.sp
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isOwnChannel && onBoostClick != null) {
                                                BoostActionPill(
                                                    onClick = {
                                                        onBoostClick(
                                                            CreatorMediaItem.ShortClip(
                                                                short = shortItem,
                                                                formattedViewsLabel = "${formatCompactCount(shortItem.viewCount.toInt())} views"
                                                            )
                                                        )
                                                    },
                                                    isCurrentlyBoosted = shortItem.isActivelyBoosted(),
                                                    modifier = Modifier.testTag("boost_short_${shortItem.id}")
                                                )
                                            }
                                        }
                                    }
                                }
                                if (rowItems.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                3 -> {
                    if (posts.isEmpty()) {
                        item(key = "empty_posts") {
                            EmptyChannelTabMessage("No community posts from this creator yet.")
                        }
                    } else {
                        items(items = posts, key = { "creator_post_${it.id}" }) { post ->
                            CreatorPostCard(
                                channel = channel,
                                post = post,
                                modifier = Modifier
                                    .widthIn(max = 920.dp)
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorPostCard(
    channel: Channel,
    post: CreatorPost,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelAvatar(channel = channel, size = 32.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = post.timeAgo,
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary
                    )
                }
            }
            if (!post.badgeLabel.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(VizmoOrange.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = post.badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = post.text,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = VizmoTextPrimary,
                lineHeight = 20.sp
            )
        )
        Spacer(modifier = Modifier.height(10.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ThumbUp,
                    contentDescription = "Likes",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = formatCompactCount(post.likesCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = VizmoTextSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Forum,
                    contentDescription = "Comments",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = formatCompactCount(post.commentsCount),
                    style = MaterialTheme.typography.labelMedium,
                    color = VizmoTextSecondary
                )
            }
        }
    }
}

@Composable
private fun EmptyChannelTabMessage(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 42.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = VizmoTextSecondary
        )
    }
}

@Composable
private fun ChannelFormatStatusChip(
    label: String,
    isActive: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (isActive) VizmoOrange.copy(alpha = 0.16f) else VizmoChipSurface)
            .border(
                width = 1.dp,
                color = if (isActive) VizmoOrange.copy(alpha = 0.45f) else VizmoDivider,
                shape = RoundedCornerShape(6.dp)
            )
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (isActive) VizmoOrange else VizmoTextSecondary,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                fontSize = 10.sp
            )
        )
    }
}

