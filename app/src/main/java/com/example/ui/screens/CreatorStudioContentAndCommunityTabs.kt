package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.ThumbUp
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.BrandCollabRequest
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPost
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.ui.components.CommunityPostCard
import com.example.ui.components.CreatorBrandCollabsStudioCard
import com.example.ui.components.CreatorModerationActionCard
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSuccessGreen
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun CreatorStudioContentTab(
    userUploadedVideos: List<VideoItem>,
    userUploadedShorts: List<ShortItem>,
    flaggedOwnerMedia: List<CreatorMediaItem>,
    downloadingLiveReplayIds: Set<String>,
    downloadedLiveReplayIds: Set<String>,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onCreateVideoClick: () -> Unit,
    onCreateShortClick: () -> Unit,
    onGoLiveClick: () -> Unit,
    onEditThumbnailClick: (CreatorMediaItem) -> Unit,
    onEditSeoClick: (CreatorMediaItem) -> Unit,
    onBoostClick: (CreatorMediaItem) -> Unit,
    onFixFlaggedClick: (CreatorMediaItem) -> Unit,
    onDeleteClick: (CreatorMediaItem) -> Unit,
    onDownloadLiveReplayClick: (CreatorMediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by rememberSaveable { mutableStateOf("Videos") }
    val filterTabs = remember(flaggedOwnerMedia.size) {
        buildList {
            add("Videos")
            add("Shorts")
            add("Live")
            if (flaggedOwnerMedia.isNotEmpty()) add("Flagged (${flaggedOwnerMedia.size})")
        }
    }

    val longVideos = remember(userUploadedVideos) {
        userUploadedVideos.filter { !it.isLive && !it.isLiveReplay }
    }
    val liveVideos = remember(userUploadedVideos) {
        userUploadedVideos.filter { it.isLive || it.isLiveReplay }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("studio_content_tab"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Filter chips row
        item(key = "content_filter_chips") {
            Row(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterTabs.forEach { label ->
                    val isSelected = selectedFilter == label ||
                        (label.startsWith("Flagged") && selectedFilter.startsWith("Flagged"))
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) VizmoTextPrimary else VizmoChipSurface)
                            .clickable { selectedFilter = label }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isSelected) Color.White else VizmoTextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        when {
            selectedFilter.startsWith("Flagged") -> {
                item(key = "content_flagged_card") {
                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                        CreatorModerationActionCard(
                            flaggedMedia = flaggedOwnerMedia,
                            onFixClick = onFixFlaggedClick,
                            onDeleteClick = onDeleteClick
                        )
                    }
                }
            }

            selectedFilter == "Videos" -> {
                if (longVideos.isEmpty()) {
                    item(key = "studio_videos_empty") {
                        StudioEmptyPlaceholder(
                            title = "No uploaded videos yet",
                            subtitle = "Upload long-form videos to manage thumbnails, SEO, and promotions right here.",
                            ctaLabel = "Upload video",
                            onCtaClick = onCreateVideoClick
                        )
                    }
                } else {
                    items(items = longVideos, key = { "studio_vid_${it.id}" }) { video ->
                        val media = CreatorMediaItem.LongVideo(video)
                        StudioManagedMediaCard(
                            title = video.title,
                            thumbnailUrl = video.resolvedThumbnailUrl,
                            badgeLabel = video.durationLabel,
                            viewsCount = video.viewCount,
                            likesCount = video.baseLikesCount,
                            commentsCount = video.remoteCommentsCount.coerceAtLeast(video.comments.size),
                            timeAgoLabel = video.timeAgoLabel,
                            isPublic = video.isPublic && !video.status.equals("private", ignoreCase = true),
                            isBoosted = video.isActivelyBoosted(),
                            isReplayDownloadable = false,
                            isReplayDownloading = false,
                            isReplayDownloaded = false,
                            onOpenClick = { onVideoClick(video) },
                            onEditThumbnail = { onEditThumbnailClick(media) },
                            onEditSeo = { onEditSeoClick(media) },
                            onBoost = { onBoostClick(media) },
                            onDownloadReplay = null,
                            onDelete = { onDeleteClick(media) },
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                        )
                    }
                }
            }

            selectedFilter == "Shorts" -> {
                if (userUploadedShorts.isEmpty()) {
                    item(key = "studio_shorts_empty") {
                        StudioEmptyPlaceholder(
                            title = "No Shorts published yet",
                            subtitle = "Create vertical Shorts to reach 100K views and unlock 70% Shorts monetization.",
                            ctaLabel = "Create Short",
                            onCtaClick = onCreateShortClick
                        )
                    }
                } else {
                    items(items = userUploadedShorts, key = { "studio_short_${it.id}" }) { shortItem ->
                        val media = CreatorMediaItem.ShortClip(
                            short = shortItem,
                            formattedViewsLabel = "${formatCompactCount(shortItem.viewCount.toInt())} views"
                        )
                        StudioManagedMediaCard(
                            title = shortItem.title,
                            thumbnailUrl = shortItem.resolvedCoverUrl,
                            badgeLabel = "SHORT",
                            viewsCount = shortItem.viewCount,
                            likesCount = shortItem.baseLikesCount,
                            commentsCount = shortItem.commentsCount,
                            timeAgoLabel = shortItem.timeAgoLabel,
                            isPublic = shortItem.isPublic,
                            isBoosted = shortItem.isActivelyBoosted(),
                            isReplayDownloadable = false,
                            isReplayDownloading = false,
                            isReplayDownloaded = false,
                            onOpenClick = { onShortClick(shortItem) },
                            onEditThumbnail = { onEditThumbnailClick(media) },
                            onEditSeo = { onEditSeoClick(media) },
                            onBoost = { onBoostClick(media) },
                            onDownloadReplay = null,
                            onDelete = { onDeleteClick(media) },
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                        )
                    }
                }
            }

            selectedFilter == "Live" -> {
                if (liveVideos.isEmpty()) {
                    item(key = "studio_live_empty") {
                        StudioEmptyPlaceholder(
                            title = "No live broadcasts yet",
                            subtitle = "Go live to connect with subscribers in real time and receive Live Cheer gifts.",
                            ctaLabel = "Go Live",
                            onCtaClick = onGoLiveClick
                        )
                    }
                } else {
                    items(items = liveVideos, key = { "studio_live_${it.id}" }) { video ->
                        val media = CreatorMediaItem.LongVideo(video)
                        StudioManagedMediaCard(
                            title = video.title,
                            thumbnailUrl = video.resolvedThumbnailUrl,
                            badgeLabel = if (video.isLive) "LIVE" else "REPLAY",
                            isLiveBadge = video.isLive,
                            viewsCount = video.viewCount,
                            likesCount = video.baseLikesCount,
                            commentsCount = video.remoteCommentsCount.coerceAtLeast(video.comments.size),
                            timeAgoLabel = video.timeAgoLabel,
                            isPublic = video.isPublic,
                            isBoosted = video.isActivelyBoosted(),
                            isReplayDownloadable = video.isLiveReplay && !video.isLive,
                            isReplayDownloading = downloadingLiveReplayIds.contains(video.id),
                            isReplayDownloaded = downloadedLiveReplayIds.contains(video.id),
                            onOpenClick = { onVideoClick(video) },
                            onEditThumbnail = { onEditThumbnailClick(media) },
                            onEditSeo = { onEditSeoClick(media) },
                            onBoost = { onBoostClick(media) },
                            onDownloadReplay = { onDownloadLiveReplayClick(media) },
                            onDelete = { onDeleteClick(media) },
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioManagedMediaCard(
    title: String,
    thumbnailUrl: String?,
    badgeLabel: String,
    isLiveBadge: Boolean = false,
    viewsCount: Long,
    likesCount: Int,
    commentsCount: Int,
    timeAgoLabel: String,
    isPublic: Boolean,
    isBoosted: Boolean,
    isReplayDownloadable: Boolean,
    isReplayDownloading: Boolean,
    isReplayDownloaded: Boolean,
    onOpenClick: () -> Unit,
    onEditThumbnail: () -> Unit,
    onEditSeo: () -> Unit,
    onBoost: () -> Unit,
    onDownloadReplay: (() -> Unit)?,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenClick),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.linearGradient(listOf(Color(0xFF1F2430), VizmoOrange.copy(alpha = 0.68f)))
                    )
            ) {
                if (!thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = thumbnailUrl,
                        contentDescription = title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(if (isLiveBadge) VizmoLiveRed else VizmoBadgeDark)
                        .padding(horizontal = 5.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeLabel,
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
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 18.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${formatCompactCount(viewsCount.toInt())} views · $timeAgoLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = if (isPublic) Icons.Outlined.Public else Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = if (isPublic) VizmoSuccessGreen else VizmoTextSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = if (isPublic) "Public" else "Private",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Outlined.ThumbUp, null, tint = VizmoTextSecondary, modifier = Modifier.size(12.dp))
                        Text(formatCompactCount(likesCount), style = MaterialTheme.typography.labelSmall, color = VizmoTextSecondary)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(Icons.Outlined.ChatBubbleOutline, null, tint = VizmoTextSecondary, modifier = Modifier.size(12.dp))
                        Text(formatCompactCount(commentsCount), style = MaterialTheme.typography.labelSmall, color = VizmoTextSecondary)
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)

        // Creator Management Actions Row (strictly housed inside Studio Content tab)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StudioActionChip(
                label = if (isBoosted) "Boosted" else "Boost",
                icon = Icons.Outlined.Bolt,
                accent = true,
                onClick = onBoost
            )
            StudioActionChip(
                label = "SEO & Details",
                icon = Icons.Outlined.Edit,
                onClick = onEditSeo
            )
            StudioActionChip(
                label = "Thumbnail",
                icon = Icons.Outlined.Image,
                onClick = onEditThumbnail
            )
            if (isReplayDownloadable && onDownloadReplay != null) {
                StudioActionChip(
                    label = when {
                        isReplayDownloading -> "Saving..."
                        isReplayDownloaded -> "Saved"
                        else -> "Download"
                    },
                    icon = Icons.Outlined.Download,
                    onClick = onDownloadReplay
                )
            }
            StudioActionChip(
                label = "Delete",
                icon = Icons.Outlined.DeleteOutline,
                destructive = true,
                onClick = onDelete
            )
        }
    }
}

@Composable
private fun StudioActionChip(
    label: String,
    icon: ImageVector,
    accent: Boolean = false,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    val bg = when {
        accent -> VizmoOrange.copy(alpha = 0.13f)
        destructive -> VizmoLiveRed.copy(alpha = 0.09f)
        else -> VizmoChipSurface
    }
    val fg = when {
        accent -> VizmoOrange
        destructive -> VizmoLiveRed
        else -> VizmoTextPrimary
    }
    Row(
        modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = fg,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
fun CreatorStudioCommunityTab(
    userProfile: UserProfile,
    userUploadedVideos: List<VideoItem>,
    userPosts: List<CreatorPost>,
    likedPostIds: Set<String>,
    incomingBrandCollabs: List<BrandCollabRequest>,
    sentBrandCollabs: List<BrandCollabRequest>,
    updatingBrandCollabId: String?,
    onCreatePostClick: () -> Unit,
    onTogglePostLike: (String) -> Unit,
    onOpenPostComments: (String) -> Unit,
    onSharePost: (CreatorPost) -> Unit,
    onDeletePost: (CreatorPost) -> Unit,
    onAcceptBrandCollab: (String) -> Unit,
    onDeclineBrandCollab: (String) -> Unit,
    onToggleVideoCommentLike: (String, String) -> Unit = { _, _ -> },
    onOpenVideo: (VideoItem) -> Unit = {},
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSection by rememberSaveable { mutableStateOf("Comments") }
    val allRecentComments = remember(userUploadedVideos) {
        userUploadedVideos.flatMap { video ->
            video.comments.map { comment -> video to comment }
        }.sortedByDescending { it.second.createdAtMillis }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("studio_community_tab"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "community_filter_chips") {
            Row(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Comments", "Posts", "Brand Collabs").forEach { section ->
                    val isSelected = selectedSection == section
                    Box(
                        modifier = Modifier
                            .height(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isSelected) VizmoTextPrimary else VizmoChipSurface)
                            .clickable { selectedSection = section }
                            .padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = section,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isSelected) Color.White else VizmoTextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        when (selectedSection) {
            "Comments" -> {
                if (allRecentComments.isEmpty()) {
                    item(key = "studio_comments_empty") {
                        StudioEmptyPlaceholder(
                            title = "All caught up on comments",
                            subtitle = "Viewer comments on your videos and Shorts will appear here so you can heart and reply.",
                            ctaLabel = "Create a Post",
                            onCtaClick = onCreatePostClick
                        )
                    }
                } else {
                    items(items = allRecentComments, key = { "cm_${it.first.id}_${it.second.id}" }) { (video, comment) ->
                        Column(
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(VizmoSurface)
                                .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(comment.authorColorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = comment.authorInitials.take(2),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${comment.authorName} · ${comment.timeAgo}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    )
                                    Text(
                                        text = "On: ${video.title}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VizmoTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = comment.text,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = VizmoTextPrimary,
                                    lineHeight = 19.sp
                                )
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StudioActionChip(
                                    label = if (comment.isLiked) "Hearted (${comment.likesCount})" else "Heart",
                                    icon = Icons.Outlined.FavoriteBorder,
                                    accent = comment.isLiked,
                                    onClick = { onToggleVideoCommentLike(video.id, comment.id) }
                                )
                                StudioActionChip(
                                    label = "Open & Reply",
                                    icon = Icons.Outlined.ChatBubbleOutline,
                                    onClick = { onOpenVideo(video) }
                                )
                            }
                        }
                    }
                }
            }

            "Posts" -> {
                item(key = "studio_posts_header") {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Channel Posts (${userPosts.size})",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = VizmoTextPrimary
                        )
                        Button(
                            onClick = onCreatePostClick,
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text("New Post", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                if (userPosts.isEmpty()) {
                    item(key = "studio_posts_empty") {
                        StudioEmptyPlaceholder(
                            title = "No community posts yet",
                            subtitle = "Share updates, polls, and behind-the-scenes photos with ${userProfile.name} subscribers.",
                            ctaLabel = "Create Post",
                            onCtaClick = onCreatePostClick
                        )
                    }
                } else {
                    items(items = userPosts, key = { "studio_post_${it.id}" }) { post ->
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            CommunityPostCard(
                                post = post,
                                isLiked = likedPostIds.contains(post.id),
                                isOwnPost = true,
                                onAuthorClick = {},
                                onLikeClick = { onTogglePostLike(post.id) },
                                onCommentClick = { onOpenPostComments(post.id) },
                                onShareClick = { onSharePost(post) },
                                onDeleteClick = { onDeletePost(post) }
                            )
                        }
                    }
                }
            }

            "Brand Collabs" -> {
                item(key = "studio_brand_collabs") {
                    CreatorBrandCollabsStudioCard(
                        incomingRequests = incomingBrandCollabs,
                        sentRequests = sentBrandCollabs,
                        updatingCollabId = updatingBrandCollabId,
                        onAccept = onAcceptBrandCollab,
                        onDecline = onDeclineBrandCollab,
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioEmptyPlaceholder(
    title: String,
    subtitle: String,
    ctaLabel: String,
    onCtaClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .widthIn(max = 860.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                color = VizmoTextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = VizmoTextSecondary
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = onCtaClick,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = VizmoOrange,
                contentColor = Color.White
            )
        ) {
            Text(ctaLabel, fontWeight = FontWeight.Bold)
        }
    }
}
