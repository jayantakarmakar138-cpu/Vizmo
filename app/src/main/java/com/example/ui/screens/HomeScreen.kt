package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ads.VizmoAdNetworkCampaign
import com.example.ads.VizmoAdNetworkFormat
import com.example.ads.VizmoAdNetworkNativeFeedCard
import com.example.data.model.Channel
import com.example.data.model.CreatorPost
import com.example.data.model.ShortItem
import com.example.data.model.VideoCategory
import com.example.data.model.VideoItem
import com.example.ui.components.CategoryFilterBar
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CommunityPostCard
import com.example.ui.components.PromotedBadge
import com.example.ui.components.ShortThumbnailArtwork
import com.example.ui.components.VideoCard
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun HomeScreen(
    videos: List<VideoItem>,
    shorts: List<ShortItem>,
    matchingChannels: List<Channel> = emptyList(),
    selectedCategory: VideoCategory,
    isSearchActive: Boolean,
    searchQuery: String,
    searchSuggestions: List<String>,
    isHydratingRemoteFeed: Boolean,
    inlinePlayingVideoId: String?,
    bottomPadding: Dp,
    onCategorySelected: (VideoCategory) -> Unit,
    onOpenExplore: () -> Unit = {},
    onSuggestionClick: (String) -> Unit,
    onInlinePlayClick: (VideoItem) -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onChannelClick: (String) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    onShortShelfClick: (ShortItem) -> Unit,
    onResetFilters: () -> Unit,
    onVideoImpression: (VideoItem) -> Unit = {},
    currentUserId: String = "",
    onEditVideoThumbnailClick: ((VideoItem) -> Unit)? = null,
    onBoostVideoClick: ((VideoItem) -> Unit)? = null,
    isLoadingMoreVideos: Boolean = false,
    hasMoreVideos: Boolean = false,
    onLoadMoreVideos: () -> Unit = {},
    communityPosts: List<CreatorPost> = emptyList(),
    likedPostIds: Set<String> = emptySet(),
    onCreatePostClick: () -> Unit = {},
    onTogglePostLike: (String) -> Unit = {},
    onOpenPostComments: (String) -> Unit = {},
    onSharePost: (CreatorPost) -> Unit = {},
    onDeletePost: (CreatorPost) -> Unit = {},
    vizmoAdNetworkCampaigns: List<VizmoAdNetworkCampaign> = emptyList(),
    onVizmoFeedAdImpression: (VizmoAdNetworkCampaign, String) -> Unit = { _, _ -> },
    onVizmoFeedAdClick: (VizmoAdNetworkCampaign) -> Unit = {},
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 1360.dp)
                .fillMaxWidth()
        ) {
            if (!isSearchActive) {
                CategoryFilterBar(
                    selectedCategory = selectedCategory,
                    onCategorySelected = onCategorySelected,
                    onExploreClick = onOpenExplore
                )
            } else {
                // Live category tabs inside Search + Autocomplete / Topic Suggestion Chips
                CategoryFilterBar(
                    selectedCategory = selectedCategory,
                    onCategorySelected = onCategorySelected,
                    showExploreButton = false
                )
                val quickTags = listOf("Lofi", "Vlogs", "Entertainment", "Shorts", "Tech", "Gaming", "Meditation", "Live")
                val activeSuggestions = if (searchSuggestions.isNotEmpty()) searchSuggestions else quickTags
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = activeSuggestions, key = { it }) { suggestion ->
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(VizmoChipSurface)
                                .clickable { onSuggestionClick(suggestion) }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("search_suggestion_$suggestion"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = VizmoOrange,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = VizmoTextPrimary,
                                    fontSize = 12.5.sp
                                )
                            )
                        }
                    }
                }

                if (searchQuery.isNotBlank()) {
                    val totalHits = videos.size + shorts.size + matchingChannels.size
                    Text(
                        text = "$totalHits live Firestore results for \"$searchQuery\" in ${selectedCategory.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VizmoTextSecondary,
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .testTag("search_results_summary")
                    )
                }
            }
        }

        if (isHydratingRemoteFeed) {
            LinearProgressIndicator(
                color = VizmoOrange,
                trackColor = VizmoDivider,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        val isCommunityFeed = selectedCategory == VideoCategory.COMMUNITY
        val hasAnyResults = isCommunityFeed ||
            videos.isNotEmpty() ||
            (selectedCategory == VideoCategory.SHORTS && shorts.isNotEmpty()) ||
            (isSearchActive && (matchingChannels.isNotEmpty() || shorts.isNotEmpty()))

        if (isCommunityFeed) {
            CommunityPostsFeedContent(
                posts = communityPosts,
                likedPostIds = likedPostIds,
                currentUserId = currentUserId,
                bottomPadding = bottomPadding,
                onCreatePostClick = onCreatePostClick,
                onAuthorClick = onChannelClick,
                onLikeClick = onTogglePostLike,
                onCommentClick = onOpenPostComments,
                onShareClick = onSharePost,
                onDeleteClick = onDeletePost
            )
        } else if (!hasAnyResults) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomPadding, start = 24.dp, end = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.SearchOff,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(52.dp)
                    )
                    Text(
                        text = "No matching streams found",
                        style = MaterialTheme.typography.titleLarge,
                        color = VizmoTextPrimary
                    )
                    Text(
                        text = "Try searching by video title, topic, keyword, or creator channel name.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VizmoTextSecondary
                    )
                    Button(
                        onClick = onResetFilters,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VizmoOrange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reset_filters_button")
                    ) {
                        Text("Show all streams")
                    }
                }
            }
        } else {
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                val isWideScreen = maxWidth >= 640.dp
                if (isWideScreen) {
                    val columns = when {
                        maxWidth >= 1240.dp -> 4
                        maxWidth >= 900.dp -> 3
                        else -> 2
                    }
                    val gridState = rememberLazyGridState()
                    LaunchedEffect(gridState, videos.size, hasMoreVideos, isLoadingMoreVideos, isSearchActive) {
                        snapshotFlow {
                            val layoutInfo = gridState.layoutInfo
                            val totalItems = layoutInfo.totalItemsCount
                            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            totalItems > 0 && lastVisible >= totalItems - 2
                        }.distinctUntilChanged().collect { nearEnd ->
                            if (nearEnd && !isSearchActive && hasMoreVideos && !isLoadingMoreVideos) {
                                onLoadMoreVideos()
                            }
                        }
                    }
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = bottomPadding + 20.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .widthIn(max = 1360.dp)
                            .fillMaxSize()
                            .testTag("home_video_feed")
                    ) {
                        if (isSearchActive && matchingChannels.isNotEmpty()) {
                            item(span = { GridItemSpan(columns) }, key = "search_channels_wide") {
                                MatchingChannelsSearchRow(
                                    channels = matchingChannels,
                                    onChannelClick = onChannelClick
                                )
                            }
                        }
                        if (selectedCategory == VideoCategory.TRENDING && !isSearchActive) {
                            item(span = { GridItemSpan(columns) }, key = "trending_banner_wide") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VizmoSurfaceElevated)
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                        .testTag("trending_feed_banner"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(VizmoOrange.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.TrendingUp,
                                            contentDescription = null,
                                            tint = VizmoOrange,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Trending & Boosted Creators",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = VizmoTextPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Text(
                                            text = "Ranked live by audience retention %, thumbnail CTR & viewer engagement",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = VizmoTextSecondary,
                                                lineHeight = 15.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        if (selectedCategory == VideoCategory.SHORTS && shorts.isNotEmpty()) {
                            item(span = { GridItemSpan(columns) }, key = "shorts_category_shelf_wide") {
                                ShortsHomeShelf(
                                    shorts = shorts,
                                    onShortClick = onShortShelfClick
                                )
                            }
                        }
                        val feedAdCandidatesWide = vizmoAdNetworkCampaigns.filter {
                            it.matchesFormat(VizmoAdNetworkFormat.NATIVE) || it.matchesFormat(VizmoAdNetworkFormat.BANNER)
                        }.ifEmpty { vizmoAdNetworkCampaigns }
                        items(
                            items = videos,
                            key = { it.id }
                        ) { video ->
                            val isOwnUpload = video.isUserUploaded && currentUserId.isNotBlank() &&
                                (video.ownerUid == currentUserId || video.channel.id == currentUserId)
                            VideoCard(
                                video = video,
                                isInlinePlaying = inlinePlayingVideoId == video.id,
                                onInlinePlayClick = { onInlinePlayClick(video) },
                                onVideoClick = { onVideoClick(video) },
                                onChannelClick = { onChannelClick(video.channel.id) },
                                onOptionsClick = { onOptionsClick(video) },
                                onEditThumbnailClick = if (isOwnUpload && onEditVideoThumbnailClick != null) {
                                    { onEditVideoThumbnailClick(video) }
                                } else null,
                                onBoostClick = if (isOwnUpload && onBoostVideoClick != null) {
                                    { onBoostVideoClick(video) }
                                } else null,
                                onCardShown = { onVideoImpression(video) },
                                isGridCard = true
                            )
                        }
                        if (feedAdCandidatesWide.isNotEmpty() && videos.isNotEmpty()) {
                            item(span = { GridItemSpan(columns) }, key = "vizmo_adnetwork_wide_slot_0") {
                                val adCampaign = feedAdCandidatesWide.first()
                                VizmoAdNetworkNativeFeedCard(
                                    campaign = adCampaign,
                                    slotKey = "home_wide_0",
                                    onImpression = onVizmoFeedAdImpression,
                                    onClick = onVizmoFeedAdClick,
                                    isGridCard = true
                                )
                            }
                        }
                        if (shorts.isNotEmpty() && selectedCategory != VideoCategory.SHORTS) {
                            item(span = { GridItemSpan(columns) }, key = "shorts_shelf_wide") {
                                ShortsHomeShelf(
                                    shorts = shorts,
                                    onShortClick = onShortShelfClick
                                )
                            }
                        }
                        if (!isSearchActive && (isLoadingMoreVideos || hasMoreVideos)) {
                            item(span = { GridItemSpan(columns) }, key = "pagination_footer_wide") {
                                FeedPaginationFooter(
                                    isLoadingMore = isLoadingMoreVideos,
                                    hasMore = hasMoreVideos,
                                    onLoadMore = onLoadMoreVideos
                                )
                            }
                        }
                    }
                } else {
                    val listState = rememberLazyListState()
                    LaunchedEffect(listState, videos.size, hasMoreVideos, isLoadingMoreVideos, isSearchActive) {
                        snapshotFlow {
                            val layoutInfo = listState.layoutInfo
                            val totalItems = layoutInfo.totalItemsCount
                            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                            totalItems > 0 && lastVisible >= totalItems - 2
                        }.distinctUntilChanged().collect { nearEnd ->
                            if (nearEnd && !isSearchActive && hasMoreVideos && !isLoadingMoreVideos) {
                                onLoadMoreVideos()
                            }
                        }
                    }
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("home_video_feed"),
                        contentPadding = PaddingValues(bottom = bottomPadding + 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isSearchActive && matchingChannels.isNotEmpty()) {
                            item(key = "search_channels_row") {
                                Box(modifier = Modifier.widthIn(max = 600.dp)) {
                                    MatchingChannelsSearchRow(
                                        channels = matchingChannels,
                                        onChannelClick = onChannelClick
                                    )
                                }
                            }
                        }
                        if (selectedCategory == VideoCategory.SHORTS && shorts.isNotEmpty()) {
                            item(key = "shorts_category_showcase") {
                                ShortsHomeShelf(
                                    shorts = shorts,
                                    onShortClick = onShortShelfClick,
                                    modifier = Modifier.widthIn(max = 600.dp)
                                )
                            }
                        }
                        if (selectedCategory == VideoCategory.TRENDING && !isSearchActive) {
                            item(key = "trending_banner_header") {
                                Row(
                                    modifier = Modifier
                                        .widthIn(max = 600.dp)
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VizmoSurfaceElevated)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("trending_feed_banner"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(VizmoOrange.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.TrendingUp,
                                            contentDescription = null,
                                            tint = VizmoOrange,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Trending & Boosted Creators",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = VizmoTextPrimary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        Text(
                                            text = "Ranked live by audience retention %, thumbnail CTR & viewer engagement",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = VizmoTextSecondary,
                                                lineHeight = 15.sp
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        val feedAdCandidatesMobile = vizmoAdNetworkCampaigns.filter {
                            it.matchesFormat(VizmoAdNetworkFormat.NATIVE) || it.matchesFormat(VizmoAdNetworkFormat.BANNER)
                        }.ifEmpty { vizmoAdNetworkCampaigns }
                        itemsIndexed(
                            items = videos,
                            key = { _, item -> item.id }
                        ) { index, video ->
                            val isOwnUpload = video.isUserUploaded && currentUserId.isNotBlank() &&
                                (video.ownerUid == currentUserId || video.channel.id == currentUserId)
                            Box(modifier = Modifier.widthIn(max = 600.dp)) {
                                VideoCard(
                                    video = video,
                                    isInlinePlaying = inlinePlayingVideoId == video.id,
                                    onInlinePlayClick = { onInlinePlayClick(video) },
                                    onVideoClick = { onVideoClick(video) },
                                    onChannelClick = { onChannelClick(video.channel.id) },
                                    onOptionsClick = { onOptionsClick(video) },
                                    onEditThumbnailClick = if (isOwnUpload && onEditVideoThumbnailClick != null) {
                                        { onEditVideoThumbnailClick(video) }
                                    } else null,
                                    onBoostClick = if (isOwnUpload && onBoostVideoClick != null) {
                                        { onBoostVideoClick(video) }
                                    } else null,
                                    onCardShown = { onVideoImpression(video) }
                                )
                            }
                            if (index == 1 && shorts.isNotEmpty() && selectedCategory != VideoCategory.SHORTS) {
                                ShortsHomeShelf(
                                    shorts = shorts,
                                    onShortClick = onShortShelfClick,
                                    modifier = Modifier.widthIn(max = 600.dp)
                                )
                            }
                            if (feedAdCandidatesMobile.isNotEmpty() && (index == 2 || (index > 2 && (index - 2) % 4 == 0))) {
                                val slotOrdinal = (index - 2) / 4
                                val adCampaign = feedAdCandidatesMobile[slotOrdinal % feedAdCandidatesMobile.size]
                                Box(modifier = Modifier.widthIn(max = 600.dp)) {
                                    VizmoAdNetworkNativeFeedCard(
                                        campaign = adCampaign,
                                        slotKey = "home_feed_$slotOrdinal",
                                        onImpression = onVizmoFeedAdImpression,
                                        onClick = onVizmoFeedAdClick
                                    )
                                }
                            }
                        }
                        if (isSearchActive && videos.size <= 1 && shorts.isNotEmpty() && selectedCategory != VideoCategory.SHORTS) {
                            item(key = "search_shorts_fallback") {
                                ShortsHomeShelf(
                                    shorts = shorts,
                                    onShortClick = onShortShelfClick,
                                    modifier = Modifier.widthIn(max = 600.dp)
                                )
                            }
                        }
                        if (!isSearchActive && (isLoadingMoreVideos || hasMoreVideos)) {
                            item(key = "pagination_footer_mobile") {
                                Box(modifier = Modifier.widthIn(max = 600.dp)) {
                                    FeedPaginationFooter(
                                        isLoadingMore = isLoadingMoreVideos,
                                        hasMore = hasMoreVideos,
                                        onLoadMore = onLoadMoreVideos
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

@Composable
private fun CommunityPostsFeedContent(
    posts: List<CreatorPost>,
    likedPostIds: Set<String>,
    currentUserId: String,
    bottomPadding: Dp,
    onCreatePostClick: () -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeClick: (String) -> Unit,
    onCommentClick: (String) -> Unit,
    onShareClick: (CreatorPost) -> Unit,
    onDeleteClick: (CreatorPost) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("community_posts_feed"),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = 8.dp,
            bottom = bottomPadding + 20.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = "community_feed_header") {
            Row(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(VizmoSurfaceElevated)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("community_feed_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VizmoOrange.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forum,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Community Posts",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Photos & creator updates from the Vizmo community",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = onCreatePostClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(20.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("community_feed_create_post_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Post",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }

        if (posts.isEmpty()) {
            item(key = "community_feed_empty") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .fillMaxWidth()
                        .padding(vertical = 48.dp, horizontal = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "No community posts yet",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Share a photo from your gallery or post an update for everyone on Vizmo.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VizmoTextSecondary
                    )
                    Button(
                        onClick = onCreatePostClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VizmoOrange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("community_empty_create_post_button")
                    ) {
                        Text("Create First Post", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            items(items = posts, key = { "community_post_${it.id}" }) { post ->
                val isOwnPost = currentUserId.isNotBlank() && post.creatorId == currentUserId
                CommunityPostCard(
                    post = post,
                    isLiked = likedPostIds.contains(post.id),
                    isOwnPost = isOwnPost,
                    onAuthorClick = { onAuthorClick(post.creatorId) },
                    onLikeClick = { onLikeClick(post.id) },
                    onCommentClick = { onCommentClick(post.id) },
                    onShareClick = { onShareClick(post) },
                    onDeleteClick = if (isOwnPost) ({ onDeleteClick(post) }) else null,
                    modifier = Modifier.widthIn(max = 680.dp)
                )
            }
        }
    }
}

@Composable
private fun FeedPaginationFooter(
    isLoadingMore: Boolean,
    hasMore: Boolean,
    onLoadMore: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp, horizontal = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoadingMore) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.testTag("feed_pagination_loading")
            ) {
                CircularProgressIndicator(
                    color = VizmoOrange,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Loading next 10 videos...",
                    style = MaterialTheme.typography.bodySmall,
                    color = VizmoTextSecondary
                )
            }
        } else if (hasMore) {
            OutlinedButton(
                onClick = onLoadMore,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("load_more_videos_button")
            ) {
                Text(
                    text = "Load more videos",
                    color = VizmoOrange,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@Composable
private fun MatchingChannelsSearchRow(
    channels: List<Channel>,
    onChannelClick: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = "Matching Creator Channels",
            style = MaterialTheme.typography.labelLarge.copy(
                color = VizmoTextSecondary,
                fontWeight = FontWeight.SemiBold
            ),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(items = channels, key = { "search_ch_${it.id}" }) { channel ->
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VizmoSurfaceElevated)
                        .clickable { onChannelClick(channel.id) }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("search_channel_card_${channel.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChannelAvatar(channel = channel, size = 38.dp)
                    Column {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            ),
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
            }
        }
    }
}

@Composable
private fun ShortsHomeShelf(
    shorts: List<ShortItem>,
    onShortClick: (ShortItem) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(VizmoOrange),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Shorts",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(
                items = shorts,
                key = { _, item -> item.id }
            ) { _, shortItem ->
                Box(
                    modifier = Modifier
                        .width(154.dp)
                        .aspectRatio(9f / 16f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VizmoSurfaceElevated)
                        .clickable { onShortClick(shortItem) }
                        .testTag("home_short_card_${shortItem.id}")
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
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.82f)
                                    ),
                                    startY = 260f
                                )
                            )
                    )

                    if (shortItem.isActivelyBoosted()) {
                        PromotedBadge(
                            compact = true,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                        )
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = shortItem.title,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                lineHeight = 16.sp
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${formatCompactCount(shortItem.baseLikesCount)} likes",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }
    }
}
