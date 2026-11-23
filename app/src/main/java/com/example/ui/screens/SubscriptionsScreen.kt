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
import androidx.compose.material.icons.outlined.Subscriptions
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
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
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
                        text = "Subscribe to creators to see their latest uploads and live streams here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VizmoTextSecondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    allChannels.take(3).forEach { channel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VizmoChipSurface)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                        color = VizmoTextPrimary
                                    )
                                    Text(
                                        text = channel.subscriberCountLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VizmoTextSecondary
                                    )
                                }
                            }
                            Button(
                                onClick = { onToggleSubscribe(channel.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VizmoOrange,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Text("Subscribe")
                            }
                        }
                    }
                }
            }
        } else {
            // Top horizontal Subscribed Creators strip (centered in responsive container)
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 1360.dp)
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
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
                                .width(66.dp)
                                .clickable { onChannelSelected(channel.id) }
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

                Row(
                    modifier = Modifier.padding(end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (selectedChannelId != null) {
                                    onChannelSelected(null)
                                } else {
                                    showManageSubscriptionsSheet = true
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("sub_all_channels_button")
                    ) {
                        Text(
                            text = if (selectedChannelId == null) "All (${subscribedChannels.size})" else "Reset",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

            // Filter pills row
            LazyRow(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 1360.dp)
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
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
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
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No videos match this filter",
                            style = MaterialTheme.typography.titleMedium,
                            color = VizmoTextPrimary
                        )
                        Text(
                            text = "Switch to 'All' to browse every upload from your subscriptions.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VizmoTextSecondary
                        )
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (maxWidth >= 640.dp) {
                        val columns = when {
                            maxWidth >= 1240.dp -> 4
                            maxWidth >= 900.dp -> 3
                            else -> 2
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            modifier = Modifier
                                .widthIn(max = 1360.dp)
                                .fillMaxSize()
                                .testTag("subscriptions_feed"),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 8.dp,
                                bottom = bottomPadding + 20.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    onChannelClick = { onChannelSelected(video.channel.id) },
                                    onOptionsClick = { onOptionsClick(video) },
                                    isGridCard = true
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
                                        onChannelClick = { onChannelSelected(video.channel.id) },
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
