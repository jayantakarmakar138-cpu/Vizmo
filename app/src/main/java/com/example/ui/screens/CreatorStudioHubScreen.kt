package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPost
import com.example.data.model.PaymentVoucherRecord
import com.example.data.model.PayoutRecord
import com.example.data.model.RevenueLedgerRecord
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

enum class CreatorStudioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD(
        label = "Dashboard",
        selectedIcon = Icons.Filled.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard
    ),
    CONTENT(
        label = "Content",
        selectedIcon = Icons.Filled.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary
    ),
    ANALYTICS(
        label = "Analytics",
        selectedIcon = Icons.Filled.BarChart,
        unselectedIcon = Icons.Outlined.BarChart
    ),
    COMMUNITY(
        label = "Community",
        selectedIcon = Icons.Filled.Forum,
        unselectedIcon = Icons.Outlined.Forum
    ),
    EARN(
        label = "Earn",
        selectedIcon = Icons.Filled.MonetizationOn,
        unselectedIcon = Icons.Outlined.MonetizationOn
    )
}

@Composable
fun CreatorStudioHubScreen(
    userProfile: UserProfile,
    userUploadedVideos: List<VideoItem>,
    userUploadedShorts: List<ShortItem>,
    userUploadedTimeline: List<CreatorMediaItem>,
    userPosts: List<CreatorPost>,
    likedPostIds: Set<String>,
    activeMemberships: List<ChannelMembershipRecord>,
    flaggedOwnerMedia: List<CreatorMediaItem>,
    payoutHistory: List<PayoutRecord>,
    pendingPayoutRequests: List<PayoutRecord>,
    recentRevenueLedger: List<RevenueLedgerRecord>,
    isSubmittingPayoutRequest: Boolean,
    incomingBrandCollabs: List<BrandCollabRequest>,
    sentBrandCollabs: List<BrandCollabRequest>,
    updatingBrandCollabId: String?,
    paymentVouchers: List<PaymentVoucherRecord>,
    downloadingLiveReplayIds: Set<String>,
    downloadedLiveReplayIds: Set<String>,
    isMasterAdmin: Boolean,
    masterPendingAdPayoutCount: Int,
    masterPendingFanPayoutCount: Int,
    masterPendingKycCount: Int,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onCreateVideoClick: () -> Unit,
    onCreateShortClick: () -> Unit,
    onCreatePostClick: () -> Unit,
    onGoLiveClick: () -> Unit,
    onTogglePostLike: (String) -> Unit,
    onOpenPostComments: (String) -> Unit,
    onSharePost: (CreatorPost) -> Unit,
    onDeletePost: (CreatorPost) -> Unit,
    onCreateChannelClick: () -> Unit,
    onEditThumbnailClick: (CreatorMediaItem) -> Unit,
    onEditSeoClick: (CreatorMediaItem) -> Unit,
    onBoostClick: (CreatorMediaItem) -> Unit,
    onFixFlaggedClick: (CreatorMediaItem) -> Unit,
    onDeleteClick: (CreatorMediaItem) -> Unit,
    onDownloadLiveReplayClick: (CreatorMediaItem) -> Unit,
    onOpenMonetizationSetup: () -> Unit,
    onRequestPayout: () -> Unit,
    onAcceptBrandCollab: (String) -> Unit,
    onDeclineBrandCollab: (String) -> Unit,
    onOpenVoucher: (PaymentVoucherRecord) -> Unit,
    onOpenMasterPayoutPanel: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    initialTab: CreatorStudioTab = CreatorStudioTab.DASHBOARD,
    allCatalogVideos: List<VideoItem> = emptyList(),
    allCatalogShorts: List<ShortItem> = emptyList(),
    onToggleVideoCommentLike: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var selectedTab by rememberSaveable { mutableStateOf(initialTab) }

    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }

    BackHandler {
        if (selectedTab != CreatorStudioTab.DASHBOARD) {
            selectedTab = CreatorStudioTab.DASHBOARD
        } else {
            onBack()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("creator_studio_hub_screen"),
        containerColor = VizmoBackground,
        topBar = {
            CreatorStudioTopBar(
                selectedTab = selectedTab,
                userProfile = userProfile,
                onBackClick = onBack,
                onCreateClick = onCreateVideoClick
            )
        },
        bottomBar = {
            CreatorStudioBottomBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(VizmoBackground)
        ) {
            Crossfade(
                targetState = selectedTab,
                animationSpec = tween(durationMillis = 180),
                label = "studio_tab_crossfade"
            ) { tab ->
                when (tab) {
                    CreatorStudioTab.DASHBOARD -> {
                        CreatorStudioDashboardTab(
                            userProfile = userProfile,
                            userUploadedVideos = userUploadedVideos,
                            userUploadedShorts = userUploadedShorts,
                            userUploadedTimeline = userUploadedTimeline,
                            flaggedOwnerMedia = flaggedOwnerMedia,
                            onOpenAnalytics = { selectedTab = CreatorStudioTab.ANALYTICS },
                            onOpenEarn = { selectedTab = CreatorStudioTab.EARN },
                            onOpenContent = { selectedTab = CreatorStudioTab.CONTENT },
                            onVideoClick = onVideoClick,
                            onShortClick = onShortClick,
                            onCreateVideoClick = onCreateVideoClick,
                            onCreateChannelClick = onCreateChannelClick,
                            onFixFlaggedClick = onFixFlaggedClick,
                            onDeleteClick = onDeleteClick
                        )
                    }

                    CreatorStudioTab.CONTENT -> {
                        CreatorStudioContentTab(
                            userUploadedVideos = userUploadedVideos,
                            userUploadedShorts = userUploadedShorts,
                            flaggedOwnerMedia = flaggedOwnerMedia,
                            downloadingLiveReplayIds = downloadingLiveReplayIds,
                            downloadedLiveReplayIds = downloadedLiveReplayIds,
                            onVideoClick = onVideoClick,
                            onShortClick = onShortClick,
                            onCreateVideoClick = onCreateVideoClick,
                            onCreateShortClick = onCreateShortClick,
                            onGoLiveClick = onGoLiveClick,
                            onEditThumbnailClick = onEditThumbnailClick,
                            onEditSeoClick = onEditSeoClick,
                            onBoostClick = onBoostClick,
                            onFixFlaggedClick = onFixFlaggedClick,
                            onDeleteClick = onDeleteClick,
                            onDownloadLiveReplayClick = onDownloadLiveReplayClick
                        )
                    }

                    CreatorStudioTab.ANALYTICS -> {
                        CreatorStudioAnalyticsTab(
                            userProfile = userProfile,
                            userUploadedVideos = userUploadedVideos,
                            userUploadedShorts = userUploadedShorts,
                            userUploadedTimeline = userUploadedTimeline,
                            allCatalogVideos = allCatalogVideos,
                            allCatalogShorts = allCatalogShorts,
                            onVideoClick = onVideoClick,
                            onShortClick = onShortClick,
                            onCreateShortClick = onCreateShortClick,
                            onShowMessage = onShowMessage
                        )
                    }

                    CreatorStudioTab.COMMUNITY -> {
                        CreatorStudioCommunityTab(
                            userProfile = userProfile,
                            userUploadedVideos = userUploadedVideos,
                            userPosts = userPosts,
                            likedPostIds = likedPostIds,
                            incomingBrandCollabs = incomingBrandCollabs,
                            sentBrandCollabs = sentBrandCollabs,
                            updatingBrandCollabId = updatingBrandCollabId,
                            onCreatePostClick = onCreatePostClick,
                            onTogglePostLike = onTogglePostLike,
                            onOpenPostComments = onOpenPostComments,
                            onSharePost = onSharePost,
                            onDeletePost = onDeletePost,
                            onAcceptBrandCollab = onAcceptBrandCollab,
                            onDeclineBrandCollab = onDeclineBrandCollab,
                            onToggleVideoCommentLike = onToggleVideoCommentLike,
                            onOpenVideo = onVideoClick,
                            onShowMessage = onShowMessage
                        )
                    }

                    CreatorStudioTab.EARN -> {
                        CreatorStudioEarnTab(
                            userProfile = userProfile,
                            activeMemberships = activeMemberships,
                            payoutHistory = payoutHistory,
                            pendingPayoutRequests = pendingPayoutRequests,
                            recentRevenueLedger = recentRevenueLedger,
                            paymentVouchers = paymentVouchers,
                            isSubmittingPayoutRequest = isSubmittingPayoutRequest,
                            isMasterAdmin = isMasterAdmin,
                            masterPendingTotal = masterPendingAdPayoutCount + masterPendingFanPayoutCount + masterPendingKycCount,
                            onOpenMonetizationSetup = onOpenMonetizationSetup,
                            onRequestPayout = onRequestPayout,
                            onOpenVoucher = onOpenVoucher,
                            onOpenMasterPayoutPanel = onOpenMasterPayoutPanel,
                            onShowMessage = onShowMessage
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreatorStudioTopBar(
    selectedTab: CreatorStudioTab,
    userProfile: UserProfile,
    onBackClick: () -> Unit,
    onCreateClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(VizmoBackground)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .height(54.dp)
                .padding(start = 4.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("studio_back_to_vizmo_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back to Vizmo",
                    tint = VizmoTextPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(VizmoOrange),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "S",
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                }
                Column {
                    Text(
                        text = if (selectedTab == CreatorStudioTab.DASHBOARD) "Vizmo Studio" else selectedTab.label,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = VizmoTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onCreateClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("studio_quick_create_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AddCircleOutline,
                    contentDescription = "Upload content",
                    tint = VizmoTextPrimary,
                    modifier = Modifier.size(23.dp)
                )
            }

            Spacer(modifier = Modifier.width(2.dp))

            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(listOf(VizmoOrangeLight, VizmoOrange))
                    )
                    .border(1.dp, VizmoDivider, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = userProfile.avatarInitials.take(2),
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = Color.White
                )
                if (!userProfile.avatarPhotoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = userProfile.avatarPhotoUri,
                        contentDescription = userProfile.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
    }
}

@Composable
private fun CreatorStudioBottomBar(
    selectedTab: CreatorStudioTab,
    onSelectTab: (CreatorStudioTab) -> Unit
) {
    Surface(
        color = VizmoBackground,
        tonalElevation = 0.dp,
        shadowElevation = 6.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .height(60.dp)
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CreatorStudioTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val tint = if (isSelected) VizmoOrange else VizmoTextSecondary
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(tab) }
                            .testTag("studio_nav_${tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isSelected) VizmoOrange.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .padding(horizontal = 12.dp, vertical = 3.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = tint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = tint
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
