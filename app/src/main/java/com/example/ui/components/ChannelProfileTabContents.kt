package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ChannelPlaylistFolder
import com.example.data.model.ChannelScheduledLive
import com.example.data.model.CreatorMediaItem
import com.example.data.model.LocalChannelPostItem
import com.example.data.model.ShortItem
import com.example.data.model.VideoItem
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

/**
 * Clean YouTube-style Video row for the Videos tab:
 * Thumbnail + Duration badge + Title + Views & Date + Visibility icon + Likes & Comments count + 3-dot menu.
 */
@Composable
fun ChannelVideoListRow(
    video: VideoItem,
    isOwnChannel: Boolean,
    onVideoClick: () -> Unit,
    onOptionsClick: () -> Unit,
    onEditThumbnailClick: (() -> Unit)? = null,
    onEditSeoClick: (() -> Unit)? = null,
    onBoostClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    onDownloadReplayClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var showOverflow by remember(video.id) { mutableStateOf(false) }
    val commentsCount = maxOf(video.remoteCommentsCount, video.comments.size)
    val isPrivate = !video.isPublic || video.status.equals("private", ignoreCase = true)
    val isUnlisted = video.status.equals("unlisted", ignoreCase = true) || video.isFlaggedForCorrection
    val visibilityIcon = when {
        isPrivate -> Icons.Outlined.Lock
        isUnlisted -> Icons.Outlined.Link
        else -> Icons.Outlined.Public
    }
    val visibilityLabel = when {
        isPrivate -> "Private"
        isUnlisted -> "Unlisted"
        else -> "Public"
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onVideoClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("channel_video_row_${video.id}"),
        verticalAlignment = Alignment.Top
    ) {
        // Left: 16:9 Thumbnail with bottom-right duration badge
        Box(
            modifier = Modifier
                .width(142.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
        ) {
            VideoThumbnailArtwork(
                video = video,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (video.isLive) VizmoLiveRed else VizmoBadgeDark)
                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
            ) {
                Text(
                    text = if (video.isLive) "LIVE" else video.durationLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Middle: Title, views/date, and clean visibility + likes + comments row
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${video.viewsCountLabel} · ${video.timeAgoLabel}",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    fontSize = 12.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 2.dp)
            ) {
                Icon(
                    imageVector = visibilityIcon,
                    contentDescription = visibilityLabel,
                    tint = if (isPrivate || isUnlisted) VizmoOrange else VizmoTextSecondary,
                    modifier = Modifier.size(14.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ThumbUp,
                        contentDescription = "Likes",
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = formatCompactCount(video.baseLikesCount),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = "Comments",
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = formatCompactCount(commentsCount),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
            }
        }

        // Right: Clean subtle 3-dot overflow menu
        Box {
            IconButton(
                onClick = {
                    if (isOwnChannel) {
                        showOverflow = true
                    } else {
                        onOptionsClick()
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("channel_video_menu_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "More options for ${video.title}",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            if (isOwnChannel) {
                DropdownMenu(
                    expanded = showOverflow,
                    onDismissRequest = { showOverflow = false },
                    containerColor = VizmoSurfaceElevated
                ) {
                    if (onEditThumbnailClick != null) {
                        DropdownMenuItem(
                            text = { Text("Edit thumbnail", color = VizmoTextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Filled.Edit, null, tint = VizmoTextPrimary, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showOverflow = false
                                onEditThumbnailClick()
                            }
                        )
                    }
                    if (onEditSeoClick != null) {
                        DropdownMenuItem(
                            text = { Text("Edit SEO & tags", color = VizmoTextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Filled.Tag, null, tint = VizmoTextPrimary, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showOverflow = false
                                onEditSeoClick()
                            }
                        )
                    }
                    if (onBoostClick != null && !video.isFlaggedForCorrection) {
                        DropdownMenuItem(
                            text = { Text("Promote / Boost", color = VizmoTextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Filled.Bolt, null, tint = VizmoOrange, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showOverflow = false
                                onBoostClick()
                            }
                        )
                    }
                    if (onDownloadReplayClick != null && video.isLiveReplay && !video.isLive) {
                        DropdownMenuItem(
                            text = { Text("Download replay", color = VizmoTextPrimary) },
                            leadingIcon = {
                                Icon(Icons.Outlined.Download, null, tint = VizmoTextPrimary, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showOverflow = false
                                onDownloadReplayClick()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Share & video options", color = VizmoTextPrimary) },
                        onClick = {
                            showOverflow = false
                            onOptionsClick()
                        }
                    )
                    if (onDeleteClick != null) {
                        DropdownMenuItem(
                            text = { Text("Delete video", color = VizmoLiveRed) },
                            leadingIcon = {
                                Icon(Icons.Outlined.DeleteOutline, null, tint = VizmoLiveRed, modifier = Modifier.size(18.dp))
                            },
                            onClick = {
                                showOverflow = false
                                onDeleteClick()
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 3-column vertical Shorts grid row showing view counts cleanly at the bottom.
 */
@Composable
fun ChannelShortsThreeColumnRow(
    rowShorts: List<ShortItem>,
    onShortClick: (ShortItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 1.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        rowShorts.forEach { shortItem ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(9f / 16f)
                    .background(Color.Black)
                    .clickable { onShortClick(shortItem) }
                    .testTag("channel_short_grid_${shortItem.id}")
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
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                                startY = 180f
                            )
                        )
                )
                if (shortItem.status.equals("unlisted", ignoreCase = true) || shortItem.isFlaggedForCorrection) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.7f))
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "Unlisted",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${formatCompactCount(shortItem.viewCount.toInt())} views",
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
        repeat(3 - rowShorts.size) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Upcoming or Active/Past Live card for the Live tab.
 */
@Composable
fun ChannelLiveVideoCard(
    video: VideoItem,
    onClick: () -> Unit,
    onOptionsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLiveNow = video.isLive
    val isPrivate = !video.isPublic || video.status.equals("private", ignoreCase = true)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("channel_live_row_${video.id}"),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(142.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
        ) {
            VideoThumbnailArtwork(video = video, modifier = Modifier.fillMaxSize())
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (isLiveNow) VizmoLiveRed else VizmoBadgeDark)
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (isLiveNow) {
                    Icon(
                        imageVector = Icons.Filled.Sensors,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                }
                Text(
                    text = if (isLiveNow) "LIVE" else video.durationLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (isLiveNow) {
                    video.liveViewersLabel ?: "${video.viewsCountLabel} watching"
                } else {
                    "Streamed ${video.timeAgoLabel} · ${video.viewsCountLabel}"
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    fontSize = 12.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (isPrivate) Icons.Outlined.Lock else Icons.Outlined.Public,
                    contentDescription = if (isPrivate) "Private" else "Public",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = if (isLiveNow) "Live now" else "Past live stream",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (isLiveNow) VizmoLiveRed else VizmoTextSecondary,
                        fontWeight = if (isLiveNow) FontWeight.Bold else FontWeight.Medium
                    )
                )
            }
        }

        IconButton(
            onClick = onOptionsClick,
            modifier = Modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = Icons.Filled.MoreVert,
                contentDescription = "Live options",
                tint = VizmoTextSecondary,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
fun ChannelUpcomingLiveCard(
    scheduled: ChannelScheduledLive,
    onNotifyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onNotifyClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag("channel_upcoming_live_${scheduled.id}"),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .width(142.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(listOf(Color(0xFF1A1D24), VizmoOrange.copy(alpha = 0.85f)))
                ),
            contentAlignment = Alignment.Center
        ) {
            if (!scheduled.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = scheduled.thumbnailUrl,
                    contentDescription = scheduled.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Sensors,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.size(28.dp)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(VizmoBadgeDark)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "Upcoming",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = scheduled.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    lineHeight = 18.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarMonth,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "Scheduled · ${scheduled.scheduledDateLabel}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary,
                        fontSize = 12.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (scheduled.isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${if (scheduled.isPublic) "Public" else "Private"} · ${scheduled.waitingCount} waiting",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary
                )
            }
        }
    }
}

/**
 * YouTube-style Playlist Folder Card with layered thumbnail stack, video count badge, title, and Public/Private status.
 */
@Composable
fun ChannelPlaylistFolderCard(
    playlist: ChannelPlaylistFolder,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val coverVideo = playlist.videos.firstOrNull()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("playlist_folder_card_${playlist.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Layered Thumbnail Stack
        Column(
            modifier = Modifier.width(146.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Back stack bar 1
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.82f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    .background(VizmoTextSecondary.copy(alpha = 0.25f))
            )
            Spacer(modifier = Modifier.height(1.5.dp))
            // Back stack bar 2
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                    .background(VizmoTextSecondary.copy(alpha = 0.42f))
            )
            Spacer(modifier = Modifier.height(1.5.dp))
            // Front 16:9 Cover Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFF1E222A))
            ) {
                if (coverVideo != null) {
                    VideoThumbnailArtwork(
                        video = coverVideo,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF232730), Color(0xFF3A404D)))
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.PlaylistPlay,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.7f),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Video Count Badge (bottom-right)
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(VizmoBadgeDark)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.PlaylistPlay,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "${playlist.videos.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (playlist.isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                    contentDescription = if (playlist.isPublic) "Public" else "Private",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = "${if (playlist.isPublic) "Public" else "Private"} · ${playlist.videos.size} video${if (playlist.videos.size == 1) "" else "s"}",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "View full playlist",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = VizmoOrange,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

/**
 * Full-screen Playlist Detail View opened when tapping any Playlist folder card.
 */
@Composable
fun ChannelPlaylistDetailScreen(
    playlist: ChannelPlaylistFolder,
    onVideoClick: (VideoItem) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("playlist_detail_screen")
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("playlist_detail_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = VizmoTextPrimary
                )
            }
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "playlist_hero") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(VizmoSurface)
                        .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = playlist.title,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = VizmoTextPrimary
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (playlist.isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = VizmoTextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${if (playlist.isPublic) "Public" else "Private"} playlist · ${playlist.videos.size} video${if (playlist.videos.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = VizmoTextSecondary
                        )
                    }
                    if (playlist.videos.isNotEmpty()) {
                        Button(
                            onClick = { onVideoClick(playlist.videos.first()) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoTextPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Play all", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (playlist.videos.isEmpty()) {
                item(key = "playlist_empty") {
                    ChannelEmptyTabState(
                        title = "No videos in ${playlist.title} yet",
                        subtitle = "Videos saved to this playlist will appear neatly here."
                    )
                }
            } else {
                items(items = playlist.videos, key = { "pl_vid_${it.id}" }) { video ->
                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                        ChannelVideoListRow(
                            video = video,
                            isOwnChannel = false,
                            onVideoClick = { onVideoClick(video) },
                            onOptionsClick = { onOptionsClick(video) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Inline Post Composer Box for the Posts tab (supports text, photo sheet trigger, inline poll, or scheduled post).
 */
@Composable
fun ChannelInlinePostComposer(
    avatarInitials: String,
    avatarPhotoUri: String?,
    onPublishQuickTextPost: (String) -> Unit,
    onOpenPhotoPostComposer: () -> Unit,
    onCreateInlinePoll: (question: String, options: List<String>) -> Unit,
    onCreateScheduledPost: (text: String, scheduleLabel: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draftText by remember { mutableStateOf("") }
    var composerMode by remember { mutableStateOf("text") } // text, poll, schedule
    var pollOption1 by remember { mutableStateOf("") }
    var pollOption2 by remember { mutableStateOf("") }
    var scheduleDateText by remember { mutableStateOf("Tomorrow · 6:00 PM") }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("inline_post_composer"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(VizmoOrange),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = avatarInitials,
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White
                )
                if (!avatarPhotoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = avatarPhotoUri,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Text(
                text = when (composerMode) {
                    "poll" -> "Create a community poll"
                    "schedule" -> "Schedule a community post"
                    else -> "Share an update with your subscribers"
                },
                style = MaterialTheme.typography.labelLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }

        val fieldColors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = VizmoOrange,
            unfocusedBorderColor = VizmoDivider,
            focusedContainerColor = VizmoBackground,
            unfocusedContainerColor = VizmoBackground,
            focusedTextColor = VizmoTextPrimary,
            unfocusedTextColor = VizmoTextPrimary,
            cursorColor = VizmoOrange
        )

        OutlinedTextField(
            value = draftText,
            onValueChange = { draftText = it.take(1000) },
            placeholder = {
                Text(
                    text = if (composerMode == "poll") "Ask your community a question..." else "Write a post, update, or announcement...",
                    style = MaterialTheme.typography.bodySmall,
                    color = VizmoTextSecondary
                )
            },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(10.dp),
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("inline_post_input")
        )

        if (composerMode == "poll") {
            OutlinedTextField(
                value = pollOption1,
                onValueChange = { pollOption1 = it.take(80) },
                placeholder = { Text("Option 1", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = pollOption2,
                onValueChange = { pollOption2 = it.take(80) },
                placeholder = { Text("Option 2", style = MaterialTheme.typography.bodySmall) },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        } else if (composerMode == "schedule") {
            OutlinedTextField(
                value = scheduleDateText,
                onValueChange = { scheduleDateText = it.take(60) },
                label = { Text("Schedule time") },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ComposerModeChip(
                    icon = Icons.Outlined.Image,
                    label = "Photo",
                    selected = false,
                    onClick = onOpenPhotoPostComposer
                )
                ComposerModeChip(
                    icon = Icons.Filled.Poll,
                    label = "Poll",
                    selected = composerMode == "poll",
                    onClick = { composerMode = if (composerMode == "poll") "text" else "poll" }
                )
                ComposerModeChip(
                    icon = Icons.Outlined.Schedule,
                    label = "Schedule",
                    selected = composerMode == "schedule",
                    onClick = { composerMode = if (composerMode == "schedule") "text" else "schedule" }
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val clean = draftText.trim()
                    if (clean.isNotBlank()) {
                        when (composerMode) {
                            "poll" -> {
                                val opts = listOf(pollOption1.trim(), pollOption2.trim()).filter { it.isNotBlank() }
                                onCreateInlinePoll(clean, if (opts.size >= 2) opts else listOf("Yes", "No"))
                                pollOption1 = ""
                                pollOption2 = ""
                            }
                            "schedule" -> {
                                onCreateScheduledPost(clean, scheduleDateText.trim().ifBlank { "Tomorrow · 6:00 PM" })
                            }
                            else -> onPublishQuickTextPost(clean)
                        }
                        draftText = ""
                        composerMode = "text"
                    }
                },
                enabled = draftText.isNotBlank(),
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("inline_post_submit_button")
            ) {
                Text(
                    text = if (composerMode == "schedule") "Schedule" else "Post",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun ComposerModeChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) VizmoOrange.copy(alpha = 0.16f) else VizmoChipSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) VizmoOrange else VizmoTextSecondary,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (selected) VizmoOrange else VizmoTextPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun ChannelLocalPostCard(
    authorName: String,
    authorInitials: String,
    post: LocalChannelPostItem,
    onVotePollOption: (postId: String, optionId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalVotes = post.pollOptions.sumOf { it.votes }.coerceAtLeast(1)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(VizmoOrange),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = authorInitials,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = Color.White
                    )
                }
                Column {
                    Text(
                        text = authorName,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = post.scheduledForLabel?.let { "Scheduled · $it" } ?: post.timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(VizmoChipSurface)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = post.statusBucket.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        Text(
            text = post.text,
            style = MaterialTheme.typography.bodyMedium.copy(
                color = VizmoTextPrimary,
                lineHeight = 20.sp
            )
        )

        if (post.pollOptions.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                post.pollOptions.forEach { option ->
                    val isVoted = post.selectedPollOptionId == option.id
                    val pct = if (post.selectedPollOptionId != null) {
                        ((option.votes * 100f) / totalVotes).toInt()
                    } else null

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isVoted) 1.5.dp else 1.dp,
                                color = if (isVoted) VizmoOrange else VizmoDivider,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .background(if (isVoted) VizmoOrange.copy(alpha = 0.10f) else VizmoBackground)
                            .clickable { onVotePollOption(post.id, option.id) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = if (isVoted) FontWeight.Bold else FontWeight.Medium
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            if (pct != null) {
                                Text(
                                    text = "$pct%",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = if (isVoted) VizmoOrange else VizmoTextSecondary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "${post.pollOptions.sumOf { it.votes }} votes",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary
                )
            }
        }
    }
}

@Composable
fun ChannelEmptyTabState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                color = VizmoTextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(
                color = VizmoTextSecondary,
                lineHeight = 18.sp
            )
        )
        if (!actionLabel.isNullOrBlank() && onActionClick != null) {
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onActionClick,
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    text = actionLabel,
                    color = VizmoOrange,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
