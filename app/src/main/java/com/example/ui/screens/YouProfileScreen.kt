package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BrandCollabRequest
import com.example.data.model.Channel
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.ChannelPlaylistFolder
import com.example.data.model.ChannelPollOption
import com.example.data.model.ChannelScheduledLive
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPost
import com.example.data.model.LocalChannelPostItem
import com.example.data.model.PaymentVoucherRecord
import com.example.data.model.PayoutRecord
import com.example.data.model.RevenueLedgerRecord
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.data.model.VizmoAppSettings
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
import com.example.ui.components.ChannelUpcomingLiveCard
import com.example.ui.components.ChannelVideoListRow
import com.example.ui.components.CommunityPostCard
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import java.util.UUID

@Composable
fun YouProfileScreen(
    userProfile: UserProfile,
    historyVideos: List<VideoItem>,
    watchLaterVideos: List<VideoItem>,
    likedVideos: List<VideoItem>,
    userUploadedVideos: List<VideoItem>,
    userUploadedShorts: List<ShortItem>,
    userUploadedTimeline: List<CreatorMediaItem>,
    userPosts: List<CreatorPost> = emptyList(),
    likedPostIds: Set<String> = emptySet(),
    subscribedChannels: List<Channel> = emptyList(),
    activeMemberships: List<ChannelMembershipRecord> = emptyList(),
    appSettings: VizmoAppSettings = VizmoAppSettings(),
    payoutHistory: List<PayoutRecord> = emptyList(),
    pendingPayoutRequests: List<PayoutRecord> = emptyList(),
    recentRevenueLedger: List<RevenueLedgerRecord> = emptyList(),
    isSubmittingPayoutRequest: Boolean = false,
    bottomPadding: Dp,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    onCreateClick: () -> Unit,
    onCreateShortClick: () -> Unit,
    onCreatePostClick: () -> Unit = {},
    onGoLiveClick: () -> Unit = {},
    onPublishQuickTextPost: (String) -> Unit = {},
    onTogglePostLike: (String) -> Unit = {},
    onOpenPostComments: (String) -> Unit = {},
    onSharePost: (CreatorPost) -> Unit = {},
    onDeletePost: (CreatorPost) -> Unit = {},
    onShowMessage: (String) -> Unit,
    onOpenMyChannel: () -> Unit = {},
    onCreateChannelClick: () -> Unit = {},
    onEditProfileClick: () -> Unit = {},
    onOpenSearchClick: () -> Unit = {},
    onOpenCreatorChannel: (String) -> Unit = {},
    onToggleSubscribe: (String) -> Unit = {},
    onOpenMonetizationSetup: () -> Unit = {},
    onRequestPayout: () -> Unit = {},
    onUpdateAppSettings: ((VizmoAppSettings) -> VizmoAppSettings) -> Unit = {},
    onClearWatchHistory: () -> Unit = {},
    onSignOutClick: () -> Unit = {},
    onEditThumbnailClick: (CreatorMediaItem) -> Unit = {},
    onEditSeoClick: (CreatorMediaItem) -> Unit = {},
    onFixFlaggedClick: (CreatorMediaItem) -> Unit = {},
    flaggedOwnerMedia: List<CreatorMediaItem> = emptyList(),
    onBoostClick: (CreatorMediaItem) -> Unit = {},
    onDeleteClick: (CreatorMediaItem) -> Unit = {},
    onShareMyChannel: () -> Unit = {},
    incomingBrandCollabs: List<BrandCollabRequest> = emptyList(),
    sentBrandCollabs: List<BrandCollabRequest> = emptyList(),
    updatingBrandCollabId: String? = null,
    onAcceptBrandCollab: (String) -> Unit = {},
    onDeclineBrandCollab: (String) -> Unit = {},
    activeOwnerLiveReplays: List<CreatorMediaItem> = emptyList(),
    downloadingLiveReplayIds: Set<String> = emptySet(),
    downloadedLiveReplayIds: Set<String> = emptySet(),
    onDownloadLiveReplayClick: (CreatorMediaItem) -> Unit = {},
    supportTicketsCount: Int = 0,
    openSupportTicketsCount: Int = 0,
    onOpenSupportClick: () -> Unit = {},
    paymentVouchers: List<PaymentVoucherRecord> = emptyList(),
    onOpenVoucher: (PaymentVoucherRecord) -> Unit = {},
    isMasterAdmin: Boolean = false,
    masterPendingAdPayoutCount: Int = 0,
    masterPendingFanPayoutCount: Int = 0,
    masterPendingKycCount: Int = 0,
    onOpenMasterPayoutPanel: () -> Unit = {},
    onSubScreenOpenChange: (Boolean) -> Unit = {},
    allCatalogVideos: List<VideoItem> = emptyList(),
    allCatalogShorts: List<ShortItem> = emptyList(),
    openCreatorStudioTrigger: Int = 0,
    onToggleVideoCommentLike: (String, String) -> Unit = { _, _ -> },
    onPublishTaggedCommunityPost: (String, List<String>) -> Unit = { text, _ -> onPublishQuickTextPost(text) },
    modifier: Modifier = Modifier
) {
    // Sub-screen navigation states (Settings, Creator Studio Hub, Playlist Detail)
    var showSettingsScreen by rememberSaveable { mutableStateOf(false) }
    var showCreatorHubScreen by rememberSaveable { mutableStateOf(false) }
    var creatorHubInitialTab by rememberSaveable { mutableStateOf(CreatorStudioTab.DASHBOARD) }
    var selectedPlaylist by remember { mutableStateOf<ChannelPlaylistFolder?>(null) }
    val profileListState = rememberLazyListState()

    LaunchedEffect(openCreatorStudioTrigger) {
        if (openCreatorStudioTrigger > 0) {
            showSettingsScreen = false
            selectedPlaylist = null
            creatorHubInitialTab = CreatorStudioTab.DASHBOARD
            showCreatorHubScreen = true
        }
    }

    // Notify parent scaffold whether a full-screen sub-page is open (so bottom bar hides cleanly)
    val isInSubScreen = showSettingsScreen || showCreatorHubScreen || selectedPlaylist != null
    LaunchedEffect(isInSubScreen) {
        onSubScreenOpenChange(isInSubScreen)
    }

    // Channel Content Tab & Filter states
    var selectedTab by rememberSaveable { mutableStateOf(ChannelContentTab.VIDEOS) }

    // Videos tab filters
    var videosSort by rememberSaveable { mutableStateOf(ChannelSortOption.LATEST) }
    var videosVisibilityFilter by rememberSaveable { mutableStateOf<String?>(null) } // null, "Public", "Private"

    // Shorts tab filters
    var shortsSort by rememberSaveable { mutableStateOf(ChannelSortOption.LATEST) }
    var shortsVisibilityFilter by rememberSaveable { mutableStateOf<String?>(null) } // null, "Public", "Unlisted"

    // Live tab filters & creator-scheduled upcoming live items (honest empty state by default)
    var liveSort by rememberSaveable { mutableStateOf(ChannelSortOption.LATEST) }
    var liveVisibilityFilter by rememberSaveable { mutableStateOf<String?>(null) } // null, "Public", "Private"
    var showScheduleLiveDialog by remember { mutableStateOf(false) }
    val scheduledLives = remember { mutableStateListOf<ChannelScheduledLive>() }

    // Posts tab filters & interactive session polls / scheduled / archived posts backed by Firestore
    var postsFilter by rememberSaveable { mutableStateOf("Published") } // Published, Scheduled, Archived, Polls
    val localPosts = remember { mutableStateListOf<LocalChannelPostItem>() }

    // Route to full-screen sub-pages cleanly
    if (showSettingsScreen) {
        VizmoSettingsScreen(
            userProfile = userProfile,
            appSettings = appSettings,
            historyCount = historyVideos.size,
            activeMemberships = activeMemberships,
            paymentVouchers = paymentVouchers,
            openSupportTicketsCount = openSupportTicketsCount,
            onUpdateSettings = onUpdateAppSettings,
            onClearWatchHistory = onClearWatchHistory,
            onOpenEditChannel = {
                showSettingsScreen = false
                onEditProfileClick()
            },
            onOpenMonetizationSetup = {
                showSettingsScreen = false
                creatorHubInitialTab = CreatorStudioTab.EARN
                showCreatorHubScreen = true
            },
            onOpenVoucher = onOpenVoucher,
            onOpenSupportClick = {
                showSettingsScreen = false
                onOpenSupportClick()
            },
            onSignOutClick = {
                showSettingsScreen = false
                onSignOutClick()
            },
            onShowMessage = onShowMessage,
            onBack = { showSettingsScreen = false },
            modifier = modifier
        )
        return
    }

    if (showCreatorHubScreen) {
        CreatorStudioHubScreen(
            userProfile = userProfile,
            userUploadedVideos = userUploadedVideos,
            userUploadedShorts = userUploadedShorts,
            userUploadedTimeline = userUploadedTimeline,
            userPosts = userPosts,
            likedPostIds = likedPostIds,
            activeMemberships = activeMemberships,
            flaggedOwnerMedia = flaggedOwnerMedia,
            payoutHistory = payoutHistory,
            pendingPayoutRequests = pendingPayoutRequests,
            recentRevenueLedger = recentRevenueLedger,
            isSubmittingPayoutRequest = isSubmittingPayoutRequest,
            incomingBrandCollabs = incomingBrandCollabs,
            sentBrandCollabs = sentBrandCollabs,
            updatingBrandCollabId = updatingBrandCollabId,
            paymentVouchers = paymentVouchers,
            downloadingLiveReplayIds = downloadingLiveReplayIds,
            downloadedLiveReplayIds = downloadedLiveReplayIds,
            isMasterAdmin = isMasterAdmin,
            masterPendingAdPayoutCount = masterPendingAdPayoutCount,
            masterPendingFanPayoutCount = masterPendingFanPayoutCount,
            masterPendingKycCount = masterPendingKycCount,
            onVideoClick = onVideoClick,
            onShortClick = onShortClick,
            onCreateVideoClick = onCreateClick,
            onCreateShortClick = onCreateShortClick,
            onCreatePostClick = onCreatePostClick,
            onGoLiveClick = onGoLiveClick,
            onTogglePostLike = onTogglePostLike,
            onOpenPostComments = onOpenPostComments,
            onSharePost = onSharePost,
            onDeletePost = onDeletePost,
            onCreateChannelClick = {
                showCreatorHubScreen = false
                onCreateChannelClick()
            },
            onEditThumbnailClick = onEditThumbnailClick,
            onEditSeoClick = onEditSeoClick,
            onBoostClick = onBoostClick,
            onFixFlaggedClick = onFixFlaggedClick,
            onDeleteClick = onDeleteClick,
            onDownloadLiveReplayClick = onDownloadLiveReplayClick,
            onOpenMonetizationSetup = onOpenMonetizationSetup,
            onRequestPayout = onRequestPayout,
            onAcceptBrandCollab = onAcceptBrandCollab,
            onDeclineBrandCollab = onDeclineBrandCollab,
            onOpenVoucher = onOpenVoucher,
            onOpenMasterPayoutPanel = onOpenMasterPayoutPanel,
            onShowMessage = onShowMessage,
            onBack = { showCreatorHubScreen = false },
            initialTab = creatorHubInitialTab,
            allCatalogVideos = allCatalogVideos,
            allCatalogShorts = allCatalogShorts,
            onToggleVideoCommentLike = onToggleVideoCommentLike,
            modifier = modifier
        )
        return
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

    // Prepare filtered data per tab
    val filteredVideos = remember(userUploadedVideos, videosSort, videosVisibilityFilter) {
        val nonLive = userUploadedVideos.filter { !it.isLive && !it.isLiveReplay }
        val byVis = when (videosVisibilityFilter) {
            "Public" -> nonLive.filter { it.isPublic && !it.status.equals("private", ignoreCase = true) }
            "Private" -> nonLive.filter { !it.isPublic || it.status.equals("private", ignoreCase = true) }
            else -> nonLive
        }
        when (videosSort) {
            ChannelSortOption.LATEST -> byVis.sortedByDescending { it.createdAtMillis }
            ChannelSortOption.POPULAR -> byVis.sortedByDescending { it.viewCount }
            ChannelSortOption.OLDEST -> byVis.sortedBy { it.createdAtMillis }
        }
    }

    val filteredShorts = remember(userUploadedShorts, shortsSort, shortsVisibilityFilter) {
        val byVis = when (shortsVisibilityFilter) {
            "Public" -> userUploadedShorts.filter { it.isPublic && !it.status.equals("unlisted", ignoreCase = true) }
            "Unlisted" -> userUploadedShorts.filter { it.status.equals("unlisted", ignoreCase = true) || it.isFlaggedForCorrection }
            else -> userUploadedShorts
        }
        when (shortsSort) {
            ChannelSortOption.LATEST -> byVis.sortedByDescending { it.createdAtMillis }
            ChannelSortOption.POPULAR -> byVis.sortedByDescending { it.viewCount }
            ChannelSortOption.OLDEST -> byVis.sortedBy { it.createdAtMillis }
        }
    }

    val liveVideos = remember(userUploadedVideos, liveSort, liveVisibilityFilter) {
        val lives = userUploadedVideos.filter { it.isLive || it.isLiveReplay }
        val byVis = when (liveVisibilityFilter) {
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

    val filteredScheduledLives = remember(scheduledLives.toList(), liveVisibilityFilter) {
        when (liveVisibilityFilter) {
            "Public" -> scheduledLives.filter { it.isPublic }
            "Private" -> scheduledLives.filter { !it.isPublic }
            else -> scheduledLives.toList()
        }
    }

    val playlistFolders = remember(
        watchLaterVideos,
        likedVideos,
        historyVideos,
        userUploadedVideos,
        appSettings.keepSavedPlaylistsPrivate
    ) {
        buildList {
            if (userUploadedVideos.isNotEmpty()) {
                add(
                    ChannelPlaylistFolder(
                        id = "pl_uploads",
                        title = "Uploaded Videos",
                        isPublic = true,
                        videos = userUploadedVideos
                    )
                )
            }
            add(
                ChannelPlaylistFolder(
                    id = "pl_watch_later",
                    title = "Watch Later",
                    isPublic = !appSettings.keepSavedPlaylistsPrivate,
                    videos = watchLaterVideos
                )
            )
            add(
                ChannelPlaylistFolder(
                    id = "pl_liked",
                    title = "Liked Videos",
                    isPublic = false,
                    videos = likedVideos
                )
            )
            add(
                ChannelPlaylistFolder(
                    id = "pl_history",
                    title = "Watch History",
                    isPublic = false,
                    videos = historyVideos
                )
            )
        }
    }

    val externalLink = remember(userProfile.handle) {
        val cleanHandle = userProfile.handle.trim().removePrefix("@").ifBlank { "vizmo_creator" }
        "vizmo.tv/@$cleanHandle"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .statusBarsPadding()
            .testTag("you_profile_screen")
    ) {
        // Sleek Profile Top Bar (Channel title + Search + Share + Settings Gear)
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .height(52.dp)
                .padding(start = 16.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = userProfile.name,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onOpenSearchClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("profile_top_search")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = VizmoTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
            IconButton(
                onClick = onShareMyChannel,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("profile_top_share")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Share channel",
                    tint = VizmoTextPrimary,
                    modifier = Modifier.size(21.dp)
                )
            }
            IconButton(
                onClick = { showSettingsScreen = true },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("profile_top_settings")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = VizmoTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

        LazyColumn(
            state = profileListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomPadding + 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Channel Header (Banner, Avatar, Name, @handle, Subs, Bio + ...more modal, External Link)
            item(key = "channel_header") {
                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                    ChannelHeaderSection(
                        channelName = userProfile.name,
                        handle = userProfile.handle,
                        subscriberCountLabel = userProfile.subscriberCountLabel,
                        bio = userProfile.bio,
                        externalLink = externalLink,
                        avatarInitials = userProfile.avatarInitials,
                        avatarPhotoUri = userProfile.avatarPhotoUri,
                        coverPhotoUri = userProfile.coverPhotoUri,
                        avatarColorHex = 0xFFFF6B1A,
                        isVerified = userProfile.isCreatorChannelCreated,
                        totalViewsLabel = userProfile.totalViewsLabel,
                        totalUploadsCount = userUploadedTimeline.size,
                        onExternalLinkClick = { onShowMessage("Channel link: https://$externalLink") },
                        onShareChannelClick = onShareMyChannel
                    )
                }
            }

            // 2. Primary Action Row ("Monetization", "Edit Channel", and full-width "Community" button)
            item(key = "channel_primary_actions") {
                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                    ChannelPrimaryActionRow(
                        onMonetizationClick = {
                            creatorHubInitialTab = CreatorStudioTab.DASHBOARD
                            showCreatorHubScreen = true
                        },
                        onEditChannelClick = {
                            if (userProfile.isCreatorChannelCreated) {
                                onEditProfileClick()
                            } else {
                                onCreateChannelClick()
                            }
                        },
                        onCommunityClick = {
                            selectedTab = ChannelContentTab.POSTS
                        }
                    )
                }
            }

            // 3. Horizontal Content Tabs (Single scrollable row with active underline indicator)
            item(key = "channel_tabs") {
                Box(modifier = Modifier.widthIn(max = 860.dp)) {
                    ChannelContentTabBar(
                        selectedTab = selectedTab,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }

            // 4. Tab Content Area
            when (selectedTab) {
                ChannelContentTab.VIDEOS -> {
                    item(key = "videos_filters") {
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelSortAndFilterChipRow(
                                selectedSort = videosSort,
                                onSelectSort = { videosSort = it },
                                filterChips = listOf("Public", "Private"),
                                selectedFilter = videosVisibilityFilter,
                                onSelectFilter = { videosVisibilityFilter = it }
                            )
                        }
                    }

                    if (filteredVideos.isEmpty()) {
                        item(key = "videos_empty") {
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelEmptyTabState(
                                    title = "No videos found",
                                    subtitle = if (videosVisibilityFilter != null) {
                                        "No $videosVisibilityFilter videos match this filter."
                                    } else {
                                        "Upload your first video to start building your channel library."
                                    },
                                    actionLabel = "Upload video",
                                    onActionClick = onCreateClick
                                )
                            }
                        }
                    } else {
                        items(items = filteredVideos, key = { "my_vid_${it.id}" }) { video ->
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
                    item(key = "shorts_filters") {
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelSortAndFilterChipRow(
                                selectedSort = shortsSort,
                                onSelectSort = { shortsSort = it },
                                filterChips = listOf("Public", "Unlisted"),
                                selectedFilter = shortsVisibilityFilter,
                                onSelectFilter = { shortsVisibilityFilter = it }
                            )
                        }
                    }

                    if (filteredShorts.isEmpty()) {
                        item(key = "shorts_empty") {
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelEmptyTabState(
                                    title = "No Shorts yet",
                                    subtitle = if (shortsVisibilityFilter != null) {
                                        "No $shortsVisibilityFilter Shorts match this filter."
                                    } else {
                                        "Create vertical 9:16 Shorts to reach new viewers."
                                    },
                                    actionLabel = "Create a Short",
                                    onActionClick = onCreateShortClick
                                )
                            }
                        }
                    } else {
                        val rows = filteredShorts.chunked(3)
                        items(items = rows, key = { "my_short_row_${it.first().id}" }) { rowItems ->
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelShortsThreeColumnRow(
                                    rowShorts = rowItems,
                                    onShortClick = onShortClick
                                )
                            }
                        }
                    }
                }

                ChannelContentTab.LIVE -> {
                    item(key = "live_filters") {
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelSortAndFilterChipRow(
                                selectedSort = liveSort,
                                onSelectSort = { liveSort = it },
                                filterChips = listOf("Public", "Private"),
                                selectedFilter = liveVisibilityFilter,
                                onSelectFilter = { liveVisibilityFilter = it }
                            )
                        }
                    }

                    items(items = filteredScheduledLives, key = { "sched_${it.id}" }) { scheduled ->
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelUpcomingLiveCard(
                                scheduled = scheduled,
                                onNotifyClick = {
                                    onShowMessage("Upcoming stream: ${scheduled.title} (${scheduled.scheduledDateLabel})")
                                }
                            )
                        }
                    }

                    items(items = liveVideos, key = { "my_live_${it.id}" }) { video ->
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelLiveVideoCard(
                                video = video,
                                onClick = { onVideoClick(video) },
                                onOptionsClick = { onOptionsClick(video) }
                            )
                        }
                    }

                    if (filteredScheduledLives.isEmpty() && liveVideos.isEmpty()) {
                        item(key = "live_empty") {
                            Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                ChannelEmptyTabState(
                                    title = "No live streams found",
                                    subtitle = "Go live now or schedule an upcoming broadcast for your subscribers.",
                                    actionLabel = "Schedule live",
                                    onActionClick = { showScheduleLiveDialog = true }
                                )
                            }
                        }
                    } else {
                        item(key = "live_schedule_footer") {
                            Row(
                                modifier = Modifier
                                    .widthIn(max = 860.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onGoLiveClick,
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VizmoOrange,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                ) {
                                    Text("Go Live", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                Button(
                                    onClick = { showScheduleLiveDialog = true },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VizmoChipSurface,
                                        contentColor = VizmoTextPrimary
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                ) {
                                    Text("Schedule Live", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }

                ChannelContentTab.PLAYLISTS -> {
                    items(items = playlistFolders, key = { it.id }) { folder ->
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelPlaylistFolderCard(
                                playlist = folder,
                                onClick = { selectedPlaylist = folder }
                            )
                        }
                    }
                }

                ChannelContentTab.POSTS -> {
                    item(key = "posts_filters") {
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
                                        .padding(horizontal = 14.dp)
                                        .testTag("posts_filter_${chip.lowercase()}"),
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

                    // Inline Post Composer Box
                    item(key = "inline_post_composer") {
                        Box(modifier = Modifier.widthIn(max = 860.dp)) {
                            ChannelInlinePostComposer(
                                avatarInitials = userProfile.avatarInitials,
                                avatarPhotoUri = userProfile.avatarPhotoUri,
                                onPublishQuickTextPost = { text ->
                                    onPublishQuickTextPost(text)
                                    postsFilter = "Published"
                                },
                                onOpenPhotoPostComposer = onCreatePostClick,
                                onCreateInlinePoll = { question, options ->
                                    val formattedPoll = buildString {
                                        append(question)
                                        append("\n")
                                        options.forEachIndexed { idx, opt ->
                                            append("\n${idx + 1}. $opt")
                                        }
                                    }
                                    onPublishTaggedCommunityPost(formattedPoll, listOf("poll"))
                                    localPosts.add(
                                        0,
                                        LocalChannelPostItem(
                                            id = "poll_${UUID.randomUUID()}",
                                            text = question,
                                            timeLabel = "Just now",
                                            statusBucket = "polls",
                                            pollOptions = options.mapIndexed { idx, label ->
                                                ChannelPollOption(id = "o_$idx", label = label, votes = 0)
                                            }
                                        )
                                    )
                                    postsFilter = "Polls"
                                },
                                onCreateScheduledPost = { text, scheduleLabel ->
                                    onPublishTaggedCommunityPost(
                                        "[Scheduled · $scheduleLabel]\n$text",
                                        listOf("scheduled")
                                    )
                                    localPosts.add(
                                        0,
                                        LocalChannelPostItem(
                                            id = "sched_${UUID.randomUUID()}",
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

                    when (postsFilter) {
                        "Published" -> {
                            val publishedReal = userPosts.filter { post ->
                                !post.status.equals("archived", ignoreCase = true) &&
                                    post.keywords.none { it.equals("scheduled", ignoreCase = true) }
                            }
                            if (publishedReal.isEmpty()) {
                                item(key = "posts_published_empty") {
                                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                        ChannelEmptyTabState(
                                            title = "No published posts yet",
                                            subtitle = "Use the composer above to share updates, photos, or polls with your subscribers."
                                        )
                                    }
                                }
                            } else {
                                items(items = publishedReal, key = { "my_post_${it.id}" }) { post ->
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 860.dp)
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    ) {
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

                        "Scheduled" -> {
                            val remoteScheduled = userPosts.filter { post ->
                                post.keywords.any { it.equals("scheduled", ignoreCase = true) }
                            }
                            val localScheduled = localPosts.filter { local ->
                                local.statusBucket == "scheduled" &&
                                    remoteScheduled.none { it.text.contains(local.text, ignoreCase = true) }
                            }
                            if (remoteScheduled.isEmpty() && localScheduled.isEmpty()) {
                                item(key = "posts_sched_empty") {
                                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                        ChannelEmptyTabState(
                                            title = "No scheduled posts",
                                            subtitle = "Tap Schedule in the composer above to queue a post for later."
                                        )
                                    }
                                }
                            } else {
                                items(items = remoteScheduled, key = { "sched_remote_${it.id}" }) { post ->
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 860.dp)
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    ) {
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
                                items(items = localScheduled, key = { it.id }) { post ->
                                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                        ChannelLocalPostCard(
                                            authorName = userProfile.name,
                                            authorInitials = userProfile.avatarInitials,
                                            post = post,
                                            onVotePollOption = { _, _ -> }
                                        )
                                    }
                                }
                            }
                        }

                        "Archived" -> {
                            val remoteArchived = userPosts.filter { it.status.equals("archived", ignoreCase = true) }
                            val localArchived = localPosts.filter { it.statusBucket == "archived" }
                            if (remoteArchived.isEmpty() && localArchived.isEmpty()) {
                                item(key = "posts_archived_empty") {
                                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                        ChannelEmptyTabState(
                                            title = "No archived posts",
                                            subtitle = "Archived community updates will be kept privately here."
                                        )
                                    }
                                }
                            } else {
                                items(items = remoteArchived, key = { "arch_remote_${it.id}" }) { post ->
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 860.dp)
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    ) {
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
                                items(items = localArchived, key = { it.id }) { post ->
                                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                        ChannelLocalPostCard(
                                            authorName = userProfile.name,
                                            authorInitials = userProfile.avatarInitials,
                                            post = post,
                                            onVotePollOption = { _, _ -> }
                                        )
                                    }
                                }
                            }
                        }

                        "Polls" -> {
                            val localPolls = localPosts.filter { it.statusBucket == "polls" }
                            val remotePolls = userPosts.filter { post ->
                                post.keywords.any { it.equals("poll", ignoreCase = true) } &&
                                    localPolls.none { lp -> post.text.startsWith(lp.text, ignoreCase = true) }
                            }
                            if (localPolls.isEmpty() && remotePolls.isEmpty()) {
                                item(key = "posts_polls_empty") {
                                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                        ChannelEmptyTabState(
                                            title = "No active polls",
                                            subtitle = "Tap Poll in the composer above to ask your community a question."
                                        )
                                    }
                                }
                            } else {
                                items(items = localPolls, key = { it.id }) { pollPost ->
                                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                                        ChannelLocalPostCard(
                                            authorName = userProfile.name,
                                            authorInitials = userProfile.avatarInitials,
                                            post = pollPost,
                                            onVotePollOption = { postId, optionId ->
                                                val idx = localPosts.indexOfFirst { it.id == postId }
                                                if (idx >= 0) {
                                                    val current = localPosts[idx]
                                                    if (current.selectedPollOptionId != optionId) {
                                                        val updatedOpts = current.pollOptions.map { opt ->
                                                            when (opt.id) {
                                                                optionId -> opt.copy(votes = opt.votes + 1)
                                                                current.selectedPollOptionId -> opt.copy(votes = (opt.votes - 1).coerceAtLeast(0))
                                                                else -> opt
                                                            }
                                                        }
                                                        localPosts[idx] = current.copy(
                                                            pollOptions = updatedOpts,
                                                            selectedPollOptionId = optionId
                                                        )
                                                    }
                                                }
                                            }
                                        )
                                    }
                                }
                                items(items = remotePolls, key = { "poll_remote_${it.id}" }) { post ->
                                    Box(
                                        modifier = Modifier
                                            .widthIn(max = 860.dp)
                                            .padding(horizontal = 16.dp, vertical = 6.dp)
                                    ) {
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
                    }
                }
            }
        }
    }

    if (showScheduleLiveDialog) {
        var titleDraft by remember { mutableStateOf("") }
        var dateDraft by remember { mutableStateOf("Sun, Dec 14 · 7:00 PM") }
        AlertDialog(
            onDismissRequest = { showScheduleLiveDialog = false },
            containerColor = VizmoSurfaceElevated,
            title = { Text("Schedule Live Stream", fontWeight = FontWeight.Bold, color = VizmoTextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it.take(100) },
                        label = { Text("Stream title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = dateDraft,
                        onValueChange = { dateDraft = it.take(60) },
                        label = { Text("Scheduled date & time") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanTitle = titleDraft.trim().ifBlank { "Upcoming Live Broadcast" }
                        val cleanDate = dateDraft.trim().ifBlank { "Sun, Dec 14 · 7:00 PM" }
                        scheduledLives.add(
                            0,
                            ChannelScheduledLive(
                                id = "sched_${UUID.randomUUID()}",
                                title = cleanTitle,
                                scheduledDateLabel = cleanDate,
                                isPublic = true,
                                waitingCount = 1
                            )
                        )
                        showScheduleLiveDialog = false
                        onShowMessage("Scheduled \"$cleanTitle\" for $cleanDate")
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VizmoOrange, contentColor = Color.White)
                ) {
                    Text("Schedule", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showScheduleLiveDialog = false }) {
                    Text("Cancel", color = VizmoTextSecondary)
                }
            }
        )
    }
}
