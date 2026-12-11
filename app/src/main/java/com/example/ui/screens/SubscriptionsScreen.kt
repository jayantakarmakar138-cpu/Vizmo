package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Channel
import com.example.data.model.SubscriptionFilter
import com.example.data.model.VideoItem
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.SubscriptionsManageBottomSheet
import com.example.ui.components.VideoCard
import com.example.ui.components.resolveVizmoLayoutMetrics
import com.example.ui.components.vizmoFocusHighlight
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun SubscriptionsScreen(
    subscribedChannels: List<Channel>,
    allChannels: List<Channel>,
    videos: List<VideoItem>,
    selectedChannelId: String?,
    selectedFilter: SubscriptionFilter,
    inlinePlayingVideoId: String?,
    bottomPadding: Dp,
    onChannelSelected: (String?) -> Unit,
    onFilterSelected: (SubscriptionFilter) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onOpenCreatorChannel: (String) -> Unit = {},
    onInlinePlayClick: (VideoItem) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var showManageSubscriptionsSheet by remember { mutableStateOf(false) }
    val selectedChannel = remember(subscribedChannels, selectedChannelId) {
        subscribedChannels.firstOrNull { it.id == selectedChannelId }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
    ) {
        if (subscribedChannels.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 24.dp, vertical = 32.dp)
                    .padding(bottom = bottomPadding),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Subscriptions,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = "No subscriptions yet",
                        style = MaterialTheme.typography.titleLarge,
                        color = VizmoTextPrimary
                    )
                    Text(
                        text = "Subscribe to creators to see all their channels and jump straight to their profile anytime.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VizmoTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    allChannels.take(4).forEach { channel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 460.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VizmoChipSurface)
                                .clickable { onOpenCreatorChannel(channel.id) }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("sub_suggested_channel_${channel.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                ChannelAvatar(channel = channel, size = 38.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = VizmoTextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${channel.handle} · ${channel.subscriberCountLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VizmoTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = { onToggleSubscribe(channel.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VizmoOrange,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Subscribe")
                            }
                        }
                    }
                }
            }
        } else {
            // Top horizontal Subscribed Creators strip + always-accessible "All" button
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 1920.dp)
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(
                        items = subscribedChannels,
                        key = { it.id }
                    ) { channel ->
                        val isSelected = selectedChannelId == channel.id
                        Column(
                            modifier = Modifier
                                .width(68.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .vizmoFocusHighlight(
                                    shape = RoundedCornerShape(12.dp),
                                    onActivate = {
                                        if (isSelected) {
                                            onOpenCreatorChannel(channel.id)
                                        } else {
                                            onChannelSelected(channel.id)
                                        }
                                    }
                                )
                                .clickable {
                                    if (isSelected) {
                                        onOpenCreatorChannel(channel.id)
                                    } else {
                                        onChannelSelected(channel.id)
                                    }
                                }
                                .padding(vertical = 2.dp)
                                .testTag("sub_channel_${channel.id}"),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(contentAlignment = Alignment.BottomEnd) {
                                Box(
                                    modifier = Modifier
                                        .then(
                                            if (isSelected) {
                                                Modifier
                                                    .border(2.dp, VizmoOrange, CircleShape)
                                                    .padding(3.dp)
                                            } else {
                                                Modifier
                                            }
                                        )
                                ) {
                                    ChannelAvatar(channel = channel, size = 52.dp)
                                }
                                if (channel.isLiveNow) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(VizmoLiveRed)
                                            .padding(horizontal = 4.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = channel.name.split(" ").first(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isSelected) VizmoOrange else VizmoTextSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                // Always-visible "All" button to view every subscribed channel and open any channel ID
                Box(
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .vizmoFocusHighlight(
                            shape = RoundedCornerShape(10.dp),
                            onActivate = { showManageSubscriptionsSheet = true }
                        )
                        .background(VizmoOrange.copy(alpha = 0.12f))
                        .clickable { showManageSubscriptionsSheet = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("sub_all_channels_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "All (${subscribedChannels.size})",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            // Direct "View Channel" banner whenever a subscribed creator is selected in the top strip
            if (selectedChannel != null) {
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 1920.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(VizmoSurfaceElevated)
                        .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                        .clickable { onOpenCreatorChannel(selectedChannel.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("sub_selected_channel_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        ChannelAvatar(channel = selectedChannel, size = 40.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = selectedChannel.name,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (selectedChannel.isVerified) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Verified channel",
                                        tint = VizmoOrange,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${selectedChannel.handle} · ${selectedChannel.subscriberCountLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onChannelSelected(null) },
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sub_reset_channel_filter")
                        ) {
                            Text(
                                text = "All Feed",
                                style = MaterialTheme.typography.labelMedium.copy(color = VizmoTextPrimary)
                            )
                        }
                        Button(
                            onClick = { onOpenCreatorChannel(selectedChannel.id) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(18.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sub_visit_selected_channel")
                        ) {
                            Text(
                                text = "View Channel",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

            // Filter pills row
            LazyRow(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 1920.dp)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = SubscriptionFilter.entries,
                    key = { it.name }
                ) { filter ->
                    val isSelected = filter == selectedFilter
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) VizmoOrange else VizmoChipSurface,
                        label = "SubFilterChipBg"
                    )
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .vizmoFocusHighlight(
                                shape = RoundedCornerShape(8.dp),
                                onActivate = { onFilterSelected(filter) }
                            )
                            .background(bg)
                            .clickable { onFilterSelected(filter) }
                            .padding(horizontal = 14.dp)
                            .testTag("sub_filter_${filter.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = filter.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (isSelected) Color.White else VizmoTextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    }
                }
            }

            if (videos.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = bottomPadding, start = 24.dp, end = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "No videos match this filter",
                            style = MaterialTheme.typography.titleMedium,
                            color = VizmoTextPrimary
                        )
                        Text(
                            text = if (selectedChannel != null) {
                                "Visit ${selectedChannel.name}'s channel directly or switch back to all subscriptions."
                            } else {
                                "Switch to 'All' to browse every upload from your subscriptions."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VizmoTextSecondary
                        )
                        if (selectedChannel != null) {
                            Button(
                                onClick = { onOpenCreatorChannel(selectedChannel.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VizmoOrange,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Open ${selectedChannel.name}'s Channel")
                            }
                        }
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val layoutMetrics = resolveVizmoLayoutMetrics(
                        widthDp = maxWidth.value.toInt(),
                        isSidebarExpanded = false
                    )
                    if (layoutMetrics.gridColumns > 1) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(layoutMetrics.gridColumns),
                            modifier = Modifier
                                .widthIn(max = layoutMetrics.maxContentWidthDp.dp)
                                .fillMaxSize()
                                .testTag("subscriptions_feed"),
                            contentPadding = PaddingValues(
                                start = layoutMetrics.horizontalPaddingDp.dp,
                                end = layoutMetrics.horizontalPaddingDp.dp,
                                top = if (layoutMetrics.isTvHighContrast) 16.dp else 10.dp,
                                bottom = bottomPadding + 20.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(layoutMetrics.cardSpacingDp.dp),
                            verticalArrangement = Arrangement.spacedBy(layoutMetrics.cardSpacingDp.dp)
                        ) {
                            items(
                                items = videos,
                                key = { it.id }
                            ) { video ->
                                VideoCard(
                                    video = video,
                                    isInlinePlaying = inlinePlayingVideoId == video.id,
                                    onInlinePlayClick = { onInlinePlayClick(video) },
                                    onVideoClick = { onVideoClick(video) },
                                    onChannelClick = { onOpenCreatorChannel(video.channel.id) },
                                    onOptionsClick = { onOptionsClick(video) },
                                    isGridCard = true,
                                    isTvLargeCard = layoutMetrics.isTvHighContrast
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("subscriptions_feed"),
                            contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            items(
                                items = videos,
                                key = { it.id }
                            ) { video ->
                                Box(modifier = Modifier.widthIn(max = 600.dp)) {
                                    VideoCard(
                                        video = video,
                                        isInlinePlaying = inlinePlayingVideoId == video.id,
                                        onInlinePlayClick = { onInlinePlayClick(video) },
                                        onVideoClick = { onVideoClick(video) },
                                        onChannelClick = { onOpenCreatorChannel(video.channel.id) },
                                        onOptionsClick = { onOptionsClick(video) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showManageSubscriptionsSheet) {
        SubscriptionsManageBottomSheet(
            subscribedChannels = subscribedChannels,
            onOpenChannel = onOpenCreatorChannel,
            onToggleSubscribe = onToggleSubscribe,
            onDismiss = { showManageSubscriptionsSheet = false }
        )
    }
}
