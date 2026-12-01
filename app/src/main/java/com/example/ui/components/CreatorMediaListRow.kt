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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
    onEditSeoClick: ((CreatorMediaItem) -> Unit)? = null,
    onFixFlaggedClick: ((CreatorMediaItem) -> Unit)? = null,
    onBoostClick: ((CreatorMediaItem) -> Unit)? = null,
    onDeleteClick: ((CreatorMediaItem) -> Unit)? = null,
    isDownloadingLiveReplay: Boolean = false,
    isLiveReplayDownloaded: Boolean = false,
    onDownloadLiveReplayClick: ((CreatorMediaItem) -> Unit)? = null,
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

            if (item.isFlaggedForCorrection) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(VizmoLiveRed)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.GppMaybe,
                        contentDescription = "Unlisted policy flag",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = "UNLISTED",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    )
                }
            } else if (item.isLiveReplay && !item.isLive && !item.isExpiredLiveReplay()) {
                val countdown = com.example.data.VizmoSearchHelper.formatLiveReplayTimeRemaining(item.expiresAtMillis)
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(VizmoOrange)
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = "Live replay expiry countdown",
                        tint = Color.White,
                        modifier = Modifier.size(10.dp)
                    )
                    Text(
                        text = "REPLAY · $countdown",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp
                        )
                    )
                }
            } else if (item.isActivelyBoosted()) {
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
            if (item.isFlaggedForCorrection) {
                val countdown = if (item.strikeLocked) {
                    "Strike Locked"
                } else {
                    com.example.data.VizmoSearchHelper.formatCorrectionTimeRemaining(item.correctionDeadlineAtMillis)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Unlisted · $countdown",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoLiveRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (onFixFlaggedClick != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VizmoOrange)
                                .clickable { onFixFlaggedClick(item) }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("row_fix_flagged_${item.rawMediaId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Build,
                                contentDescription = "Fix flagged upload",
                                tint = Color.White,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "Fix / সংশোধন",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }
            }

            if (item.isLiveReplay && !item.isLive && !item.isExpiredLiveReplay()) {
                val replayCountdown = com.example.data.VizmoSearchHelper.formatLiveReplayTimeRemaining(item.expiresAtMillis)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(VizmoOrange.copy(alpha = 0.08f))
                        .border(0.75.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Auto-deletes in $replayCountdown · Live replays are automatically deleted after 7 days. Download now to save or re-post.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextPrimary,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    )
                    if (onDownloadLiveReplayClick != null) {
                        Button(
                            onClick = { onDownloadLiveReplayClick(item) },
                            enabled = !isDownloadingLiveReplay,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("download_live_replay_${item.rawMediaId}")
                        ) {
                            if (isDownloadingLiveReplay) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Downloading…",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            } else {
                                Icon(
                                    imageVector = if (isLiveReplayDownloaded) Icons.Filled.CheckCircle else Icons.Filled.Download,
                                    contentDescription = "Download Live Video",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = if (isLiveReplayDownloaded) {
                                        "Downloaded ✓ (ডাউনলোড সম্পন্ন)"
                                    } else {
                                        "Download Live Video (ডাউনলোড করুন)"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (isItemMonetized || item.isPaidPartnership || onBoostClick != null || onEditSeoClick != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    if (onBoostClick != null && !item.isFlaggedForCorrection) {
                        BoostActionPill(
                            onClick = { onBoostClick(item) },
                            isCurrentlyBoosted = item.isActivelyBoosted(),
                            modifier = Modifier.testTag("boost_media_${item.id}")
                        )
                    }
                    if (onEditSeoClick != null) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(VizmoChipSurface)
                                .border(0.75.dp, VizmoOrange.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .clickable { onEditSeoClick(item) }
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                                .testTag("edit_seo_${item.rawMediaId}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tag,
                                contentDescription = "Edit search keywords and SEO",
                                tint = VizmoOrange,
                                modifier = Modifier.size(11.dp)
                            )
                            Text(
                                text = "SEO / Tags",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                )
                            )
                        }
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
