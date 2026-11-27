package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CreatorMediaItem
import com.example.data.model.ShortItem
import com.example.data.model.VideoItem
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreatorMediaListRow(
    item: CreatorMediaItem,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    onEditThumbnailClick: ((CreatorMediaItem) -> Unit)? = null,
    onBoostClick: ((CreatorMediaItem) -> Unit)? = null,
    onDeleteClick: ((CreatorMediaItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable {
                when (item) {
                    is CreatorMediaItem.LongVideo -> onVideoClick(item.video)
                    is CreatorMediaItem.ShortClip -> onShortClick(item.short)
                }
            }
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("creator_media_row_${item.id}"),
        verticalAlignment = Alignment.Top
    ) {
        // Thumbnail box (16:9 for Long Videos, centered 9:16 stage for Shorts so nothing stretches/clips)
        Box(
            modifier = Modifier
                .width(152.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(0.5.dp, VizmoDivider, RoundedCornerShape(10.dp))
        ) {
            when (item) {
                is CreatorMediaItem.LongVideo -> {
                    VideoThumbnailArtwork(
                        video = item.video,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                is CreatorMediaItem.ShortClip -> {
                    ShortThumbnailArtwork(
                        short = item.short,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 16f)
                            .align(Alignment.Center)
                    )
                }
            }

            if (item.isActivelyBoosted()) {
                PromotedBadge(
                    compact = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
            }

            // Duration / SHORTS / LIVE badge
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        when {
                            item.isLive -> VizmoLiveRed
                            item.isShort -> VizmoOrange
                            else -> VizmoBadgeDark
                        }
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (item.isShort) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
                Text(
                    text = item.durationLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Video Title, Views + Relative Upload Timestamp, and Category/Tags Metadata
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Prominent Views + Upload Time row (e.g., "485 views · 23 hours ago")
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(12.dp)
                )
                Text(
                    text = "${item.viewsCountLabel} · ${item.timeAgoLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary,
                        fontSize = 12.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            val isItemMonetized = when (item) {
                is CreatorMediaItem.LongVideo -> com.example.data.MonetizationEngine.isVideoMonetizationOn(
                    creator = item.video.channel,
                    formatType = item.video.formatType
                )
                is CreatorMediaItem.ShortClip -> com.example.data.MonetizationEngine.isVideoMonetizationOn(
                    creator = item.short.creator,
                    formatType = com.example.data.model.VideoFormatType.SHORTS
                )
            }
            if (isItemMonetized || item.isPaidPartnership || onBoostClick != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (item.isPaidPartnership) {
                        PaidPartnershipBadge(
                            sponsorBrandName = item.sponsorBrandName,
                            compact = true,
                            onDarkSurface = false
                        )
                    }
                    if (isItemMonetized) {
                        MonetizationOnBadge(
                            tagId = "row_${item.id}",
                            compact = true
                        )
                    }
                    if (onBoostClick != null) {
                        BoostActionPill(
                            onClick = { onBoostClick(item) },
                            isCurrentlyBoosted = item.isActivelyBoosted(),
                            modifier = Modifier.testTag("boost_media_${item.id}")
                        )
                    }
                }
            }

            // Category / Location / Keywords chips
            val displayTags = item.keywords
                .filterNot { kw ->
                    kw.equals("vizmo", ignoreCase = true) ||
                        kw.equals(item.uploadCategoryLabel.orEmpty(), ignoreCase = true)
                }
                .take(2)
            if (!item.uploadCategoryLabel.isNullOrBlank() || !item.location.isNullOrBlank() || displayTags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (!item.uploadCategoryLabel.isNullOrBlank()) {
                        MetadataTagChip(
                            label = item.uploadCategoryLabel!!,
                            highlighted = true
                        )
                    }
                    if (!item.location.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(VizmoChipSurface)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = VizmoOrange,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = item.location!!,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoTextSecondary,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    displayTags.forEach { tag ->
                        MetadataTagChip(label = "#$tag", highlighted = false)
                    }
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (onEditThumbnailClick != null) {
                IconButton(
                    onClick = { onEditThumbnailClick(item) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("edit_thumbnail_${item.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(VizmoOrange.copy(alpha = 0.16f))
                            .border(1.dp, VizmoOrange.copy(alpha = 0.55f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Edit,
                            contentDescription = "Edit thumbnail for ${item.title}",
                            tint = VizmoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (onDeleteClick != null) {
                IconButton(
                    onClick = { onDeleteClick(item) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("delete_media_${item.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(VizmoLiveRed.copy(alpha = 0.14f))
                            .border(1.dp, VizmoLiveRed.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete ${item.title}",
                            tint = VizmoLiveRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (item is CreatorMediaItem.LongVideo) {
                IconButton(
                    onClick = { onOptionsClick(item.video) },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("creator_media_options_${item.video.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Video options",
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetadataTagChip(
    label: String,
    highlighted: Boolean
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(if (highlighted) VizmoOrange.copy(alpha = 0.14f) else VizmoChipSurface)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (highlighted) VizmoOrange else VizmoTextSecondary,
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = 10.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
