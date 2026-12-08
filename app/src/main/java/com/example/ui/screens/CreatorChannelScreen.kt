package com.example.ui.screens

import com.example.ui.components.SubscribeButtonStyle
import com.example.ui.components.SubscribeControlButton

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BrandCollabValidator
import com.example.data.model.Channel
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.ChannelPlaylistFolder
import com.example.data.model.ChannelPollOption
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPost
import com.example.data.model.LocalChannelPostItem
import com.example.data.model.ShortItem
import com.example.data.model.VideoItem
import com.example.ui.components.ChannelContentTab
import com.example.ui.components.ChannelContentTabBar
import com.example.ui.components.ChannelEmptyTabState
import com.example.ui.components.ChannelHeaderSection
import com.example.ui.components.ChannelInlinePostComposer
import com.example.ui.components.ChannelLiveVideoCard
import com.example.ui.components.ChannelLocalPostCard
import com.example.ui.components.ChannelPlaylistDetailScreen
import com.example.ui.components.ChannelPlaylistFolderCard
import com.example.ui.components.ChannelPrimaryActionRow
import com.example.ui.components.ChannelShortsThreeColumnRow
import com.example.ui.components.ChannelSortAndFilterChipRow
import com.example.ui.components.ChannelSortOption
import com.example.ui.components.ChannelVideoListRow
import com.example.ui.components.CommunityPostCard
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import java.util.UUID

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
    onOpenMonetizationHub: () -> Unit = onBack,
    onInlinePlayClick: (VideoItem) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    onEditThumbnailClick: ((CreatorMediaItem) -> Unit)? = null,
    onEditSeoClick: ((CreatorMediaItem) -> Unit)? = null,
    onBoostClick: ((CreatorMediaItem) -> Unit)? = null,
    onDeleteClick: ((CreatorMediaItem) -> Unit)? = null,
    onRepostClick: ((CreatorMediaItem) -> Unit)? = null,
    onShareChannel: () -> Unit = {},
    activeMembership: ChannelMembershipRecord? = null,
    onOpenMembershipSheet: () -> Unit = {},
    onOpenBrandCollabSheet: () -> Unit = {},
    downloadingLiveReplayIds: Set<String> = emptySet(),
    downloadedLiveReplayIds: Set<String> = emptySet(),
    onDownloadLiveReplayClick: ((CreatorMediaItem) -> Unit)? = null,
    likedPostIds: Set<String> = emptySet(),
    onCreatePostClick: (() -> Unit)? = null,
    onPublishQuickTextPost: ((String) -> Unit)? = null,
    onTogglePostLike: (String) -> Unit = {},
    onOpenPostComments: (String) -> Unit = {},
    onSharePost: (CreatorPost) -> Unit = {},
    onDeletePost: (CreatorPost) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedPlaylist by remember(channel.id) { mutableStateOf<ChannelPlaylistFolder?>(null) }
    val channelListState = rememberLazyListState()
    var selectedTab by rememberSaveable(channel.id) { mutableStateOf(ChannelContentTab.VIDEOS) }
    var videosSort by rememberSaveable(channel.id) { mutableStateOf(ChannelSortOption.LATEST) }
    var videosFilter by rememberSaveable(channel.id) { mutableStateOf<String?>(null) }
    var shortsSort by rememberSaveable(channel.id) { mutableStateOf(ChannelSortOption.LATEST) }
    var shortsFilter by rememberSaveable(channel.id) { mutableStateOf<String?>(null) }
    var liveSort by rememberSaveable(channel.id) { mutableStateOf(ChannelSortOption.LATEST) }
    var liveFilter by rememberSaveable(channel.id) { mutableStateOf<String?>(null) }
    var postsFilter by rememberSaveable(channel.id) { mutableStateOf("Published") }
    val localPosts = remember(channel.id) { mutableStateListOf<LocalChannelPostItem>() }

    BackHandler {
        if (selectedPlaylist != null) {
            selectedPlaylist = null
        } else {
            onBack()
        }
    }

    val openPlaylist = selectedPlaylist
    if (openPlaylist != null) {
        ChannelPlaylistDetailScreen(
            playlist = openPlaylist,
            onVideoClick = onVideoClick,
            onOptionsClick = onOptionsClick,
            onBack = { selectedPlaylist = null },
            modifier = modifier
        )
        return
    }

    val initials = remember(channel.name) {
        channel.name.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "VC" }
    }
    val externalLink = remember(channel.handle) {
        val clean = channel.handle.trim().removePrefix("@").ifBlank { "vizmo" }
        "vizmo.tv/@$clean"
    }

    val filteredVideos = remember(videos, videosSort, videosFilter) {
        val standard = videos.filter { !it.isLive && !it.isLiveReplay }
        val byVis = when (videosFilter) {
            "Public" -> standard.filter { it.isPublic && !it.status.equals("private", ignoreCase = true) }
            "Private" -> standard.filter { !it.isPublic || it.status.equals("private", ignoreCase = true) }
            else -> standard
        }
        when (videosSort) {
            ChannelSortOption.LATEST -> byVis.sortedByDescending { it.createdAtMillis }
            ChannelSortOption.POPULAR -> byVis.sortedByDescending { it.viewCount }
            ChannelSortOption.OLDEST -> byVis.sortedBy { it.createdAtMillis }
        }
    }

    val filteredShorts = remember(shorts, shortsSort, shortsFilter) {
        val byVis = when (shortsFilter) {
            "Public" -> shorts.filter { it.isPublic && !it.status.equals("unlisted", ignoreCase = true) }
            "Unlisted" -> shorts.filter { it.status.equals("unlisted", ignoreCase = true) || it.isFlaggedForCorrection }
            else -> shorts
        }
        when (shortsSort) {
            ChannelSortOption.LATEST -> byVis.sortedByDescending { it.createdAtMillis }
            ChannelSortOption.POPULAR -> byVis.sortedByDescending { it.viewCount }
            ChannelSortOption.OLDEST -> byVis.sortedBy { it.createdAtMillis }
        }
    }

    val filteredLives = remember(videos, liveSort, liveFilter) {
        val lives = videos.filter { it.isLive || it.isLiveReplay }
        val byVis = when (liveFilter) {
            "Public" -> lives.filter { it.isPublic && !it.status.equals("private", ignoreCase = true) }
            "Private" -> lives.filter { !it.isPublic || it.status.equals("private", ignoreCase = true) }
            else -> lives
        }
        when (liveSort) {
            ChannelSortOption.LATEST -> byVis.sortedByDescending { it.createdAtMillis }
            ChannelSortOption.POPULAR -> byVis.sortedByDescending { it.viewCount }
            ChannelSortOption.OLDEST -> byVis.sortedBy { it.createdAtMillis }
        }
    }

    val channelPlaylists = remember(channel.id, videos) {
        buildList {
            if (videos.isNotEmpty()) {
                add(
                    ChannelPlaylistFolder(
                        id = "${channel.id}_uploads",
                        title = "Popular Uploads",
                        isPublic = true,
                        videos = videos.sortedByDescending { it.viewCount }
                    )
                )
            }
            val byCategory = videos.groupBy { it.category }
            byCategory.entries.take(3).forEach { (category, list) ->
                if (list.isNotEmpty()) {
                    add(
                        ChannelPlaylistFolder(
                            id = "${channel.id}_cat_${category.name}",
                            title = "${category.label} Mix",
                            isPublic = true,
                            videos = list
                        )
                    )
                }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("creator_channel_screen")
    ) {
        // Minimal YouTube-style Top Header Bar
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
        }

        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

        LazyColumn(
            state = channelListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            item(key = "creator_channel_header") {
                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                    ChannelHeaderSection(
                        channelName = channel.name,
                        handle = channel.handle,
                        subscriberCountLabel = channel.subscriberCountLabel,
                        bio = channel.bio,
                        externalLink = externalLink,
                        avatarInitials = initials,
                        avatarPhotoUri = channel.avatarPhotoUri,
                        coverPhotoUri = channel.coverPhotoUri,
                        avatarColorHex = channel.avatarColorHex,
                        isVerified = channel.isVerified,
                        totalViewsLabel = formatCompactCount(channel.totalViews.toInt()),
                        totalUploadsCount = timeline.size,
                        onExternalLinkClick = onShareChannel,
                        onShareChannelClick = onShareChannel
                    )
                }
            }

            // Primary Action Pills
            item(key = "creator_primary_actions") {
                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                    if (isOwnChannel) {
                        ChannelPrimaryActionRow(
                            onMonetizationClick = onOpenMonetizationHub,
                            onEditChannelClick = onEditProfileClick,
                            onCommunityClick = { selectedTab = ChannelContentTab.POSTS }
                        )
                    } else {
                        val isMember = activeMembership?.isActive == true
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SubscribeControlButton(
                                    isSubscribed = isSubscribed,
                                    channelName = channel.name,
                                    onToggleSubscribe = onToggleSubscribe,
                                    style = SubscribeButtonStyle.CHANNEL_SOLID,
                                    testTagPrefix = "creator_channel_subscribe",
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                )
                                Button(
                                    onClick = onOpenMembershipSheet,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VizmoChipSurface,
                                        contentColor = VizmoTextPrimary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .testTag("creator_channel_membership_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WorkspacePremium,
                                        contentDescription = null,
                                        tint = VizmoOrange,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isMember) "Member" else "Join",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            if (BrandCollabValidator.isEligibleForBrandCollab(channel)) {
                                Button(
                                    onClick = onOpenBrandCollabSheet,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VizmoChipSurface,
                                        contentColor = VizmoTextPrimary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(40.dp)
                                        .testTag("creator_channel_brand_collab_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Handshake,
                                        contentDescription = null,
                                        tint = VizmoOrange,
                                        modifier = Modifier.size(17.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Brand Collab / Sponsor", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // 5 Horizontal Scrollable Content Tabs
            item(key = "creator_tabs") {
                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                    ChannelContentTabBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }

            when (selectedTab) {
                ChannelContentTab.VIDEOS -> {
                    item(key = "ch_vid_filters") {
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelSortAndFilterChipRow(
                                selectedSort = videosSort,
                                onSelectSort = { videosSort = it },
                                filterChips = listOf("Public", "Private"),
                                selectedFilter = videosFilter,
                                onSelectFilter = { videosFilter = it }
                            )
                        }
                    }
                    if (filteredVideos.isEmpty()) {
                        item(key = "ch_vid_empty") {
                            ChannelEmptyTabState(
                                title = "No videos yet",
                                subtitle = "Videos published on this channel will appear here."
                            )
                        }
                    } else {
                        items(items = filteredVideos, key = { "ch_vid_${it.id}" }) { video ->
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

                ChannelContentTab.SHORTS -> {
                    item(key = "ch_shorts_filters") {
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelSortAndFilterChipRow(
                                selectedSort = shortsSort,
                                onSelectSort = { shortsSort = it },
                                filterChips = listOf("Public", "Unlisted"),
                                selectedFilter = shortsFilter,
                                onSelectFilter = { shortsFilter = it }
                            )
                        }
                    }
                    if (filteredShorts.isEmpty()) {
                        item(key = "ch_shorts_empty") {
                            ChannelEmptyTabState(
                                title = "No Shorts yet",
                                subtitle = "Vertical Shorts uploaded by this channel will appear here."
                            )
                        }
                    } else {
                        items(items = filteredShorts.chunked(3), key = { "ch_sh_${it.first().id}" }) { row ->
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelShortsThreeColumnRow(
                                    rowShorts = row,
                                    onShortClick = onShortClick
                                )
                            }
                        }
                    }
                }

                ChannelContentTab.LIVE -> {
                    item(key = "ch_live_filters") {
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelSortAndFilterChipRow(
                                selectedSort = liveSort,
                                onSelectSort = { liveSort = it },
                                filterChips = listOf("Public", "Private"),
                                selectedFilter = liveFilter,
                                onSelectFilter = { liveFilter = it }
                            )
                        }
                    }
                    if (filteredLives.isEmpty()) {
                        item(key = "ch_live_empty") {
                            ChannelEmptyTabState(
                                title = "No live streams",
                                subtitle = "Upcoming and past livestreams from this channel will appear here."
                            )
                        }
                    } else {
                        items(items = filteredLives, key = { "ch_live_${it.id}" }) { liveVid ->
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelLiveVideoCard(
                                    video = liveVid,
                                    onClick = { onVideoClick(liveVid) },
                                    onOptionsClick = { onOptionsClick(liveVid) }
                                )
                            }
                        }
                    }
                }

                ChannelContentTab.PLAYLISTS -> {
                    if (channelPlaylists.isEmpty()) {
                        item(key = "ch_pl_empty") {
                            ChannelEmptyTabState(
                                title = "No playlists yet",
                                subtitle = "Public playlists curated by this channel will appear here."
                            )
                        }
                    } else {
                        items(items = channelPlaylists, key = { it.id }) { folder ->
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelPlaylistFolderCard(
                                    playlist = folder,
                                    onClick = { selectedPlaylist = folder }
                                )
                            }
                        }
                    }
                }

                ChannelContentTab.POSTS -> {
                    item(key = "ch_posts_filters") {
                        Row(
                            modifier = Modifier
                                .widthIn(max = 860.dp)
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("Published", "Scheduled", "Archived", "Polls").forEach { chip ->
                                val selected = postsFilter == chip
                                Box(
                                    modifier = Modifier
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (selected) VizmoTextPrimary else VizmoChipSurface)
                                        .clickable { postsFilter = chip }
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) Color.White else VizmoTextPrimary,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            fontSize = 13.sp
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    if (isOwnChannel) {
                        item(key = "ch_inline_composer") {
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelInlinePostComposer(
                                    avatarInitials = initials,
                                    avatarPhotoUri = channel.avatarPhotoUri,
                                    onPublishQuickTextPost = { text -> onPublishQuickTextPost?.invoke(text) },
                                    onOpenPhotoPostComposer = { onCreatePostClick?.invoke() },
                                    onCreateInlinePoll = { question, options ->
                                        localPosts.add(
                                            0,
                                            LocalChannelPostItem(
                                                id = "ch_poll_${UUID.randomUUID()}",
                                                text = question,
                                                timeLabel = "Just now",
                                                statusBucket = "polls",
                                                pollOptions = options.mapIndexed { idx, l ->
                                                    ChannelPollOption("o_$idx", l, 0)
                                                }
                                            )
                                        )
                                        postsFilter = "Polls"
                                    },
                                    onCreateScheduledPost = { text, scheduleLabel ->
                                        localPosts.add(
                                            0,
                                            LocalChannelPostItem(
                                                id = "ch_sched_${UUID.randomUUID()}",
                                                text = text,
                                                timeLabel = "Scheduled",
                                                statusBucket = "scheduled",
                                                scheduledForLabel = scheduleLabel
                                            )
                                        )
                                        postsFilter = "Scheduled"
                                    }
                                )
                            }
                        }
                    }

                    if (postsFilter == "Published") {
                        if (posts.isEmpty()) {
                            item(key = "ch_posts_empty") {
                                ChannelEmptyTabState(
                                    title = "No community posts yet",
                                    subtitle = "Community updates from ${channel.name} will appear here."
                                )
                            }
                        } else {
                            items(items = posts, key = { "ch_post_${it.id}" }) { post ->
                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 860.dp)
                                        .padding(horizontal = 16.dp, vertical = 6.dp)
                                ) {
                                    CommunityPostCard(
                                        post = post,
                                        isLiked = likedPostIds.contains(post.id),
                                        isOwnPost = isOwnChannel,
                                        onAuthorClick = {},
                                        onLikeClick = { onTogglePostLike(post.id) },
                                        onCommentClick = { onOpenPostComments(post.id) },
                                        onShareClick = { onSharePost(post) },
                                        onDeleteClick = if (isOwnChannel) ({ onDeletePost(post) }) else null
                                    )
                                }
                            }
                        }
                    } else {
                        val bucket = postsFilter.lowercase()
                        val matching = localPosts.filter { it.statusBucket == bucket }
                        if (matching.isEmpty()) {
                            item(key = "ch_posts_bucket_empty") {
                                ChannelEmptyTabState(
                                    title = "No $postsFilter posts",
                                    subtitle = "Nothing in $postsFilter right now."
                                )
                            }
                        } else {
                            items(items = matching, key = { it.id }) { post ->
                                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                    ChannelLocalPostCard(
                                        authorName = channel.name,
                                        authorInitials = initials,
                                        post = post,
                                        onVotePollOption = { postId, optionId ->
                                            val idx = localPosts.indexOfFirst { it.id == postId }
                                            if (idx >= 0) {
                                                val cur = localPosts[idx]
                                                if (cur.selectedPollOptionId != optionId) {
                                                    localPosts[idx] = cur.copy(
                                                        pollOptions = cur.pollOptions.map { opt ->
                                                            when (opt.id) {
                                                                optionId -> opt.copy(votes = opt.votes + 1)
                                                                cur.selectedPollOptionId -> opt.copy(votes = (opt.votes - 1).coerceAtLeast(0))
                                                                else -> opt
                                                            }
                                                        },
                                                        selectedPollOptionId = optionId
                                                    )
                                                }
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
