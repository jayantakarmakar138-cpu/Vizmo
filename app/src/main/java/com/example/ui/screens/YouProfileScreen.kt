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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material.icons.outlined.WatchLater
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ads.VizmoAdConfig
import com.example.data.ChannelMonetizationTier
import com.example.data.DistributionTier
import com.example.data.MonetizationEngine
import com.example.data.model.BrandCollabRequest
import com.example.data.model.BrandCollabStatus
import com.example.data.model.Channel
import com.example.data.model.CreatorMediaItem
import com.example.data.model.BoostPackageTier
import com.example.data.model.MonetizationSetupStatus
import com.example.data.model.PaymentVoucherRecord
import com.example.data.model.PayoutRecord
import com.example.data.model.RevenueLedgerRecord
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoItem
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Surface
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.CreatorBrandCollabsStudioCard
import com.example.ui.components.CreatorMediaListRow
import com.example.ui.components.CreatorModerationActionCard
import com.example.ui.components.MonetizationOnBadge
import com.example.ui.components.SubscriptionsManageBottomSheet
import com.example.ui.components.VideoThumbnailArtwork
import com.example.ui.components.VizmoSettingsBottomSheet
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoActionOrange
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

private enum class ProfileUploadFilter(val label: String) {
    ALL("All"),
    VIDEOS("Videos"),
    SHORTS("Shorts")
}

private enum class YouDashboardTab(val label: String) {
    PROFILE_LIBRARY("Profile & Library"),
    EARNINGS_ANALYTICS("Earnings & Analytics")
}

@Composable
fun YouProfileScreen(
    userProfile: UserProfile,
    historyVideos: List<VideoItem>,
    watchLaterVideos: List<VideoItem>,
    likedVideos: List<VideoItem>,
    userUploadedVideos: List<VideoItem>,
    userUploadedShorts: List<ShortItem>,
    userUploadedTimeline: List<CreatorMediaItem>,
    subscribedChannels: List<Channel> = emptyList(),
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
    onShowMessage: (String) -> Unit,
    onOpenMyChannel: () -> Unit = {},
    onCreateChannelClick: () -> Unit = {},
    onEditProfileClick: () -> Unit = {},
    onOpenCreatorChannel: (String) -> Unit = {},
    onToggleSubscribe: (String) -> Unit = {},
    onOpenMonetizationSetup: () -> Unit = {},
    onRequestPayout: () -> Unit = {},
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
    modifier: Modifier = Modifier
) {
    var selectedDashboardTab by remember { mutableStateOf(YouDashboardTab.PROFILE_LIBRARY) }
    var selectedUploadFilter by remember { mutableStateOf(ProfileUploadFilter.ALL) }
    var showManageSubscriptionsSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    val displayedUploads = remember(
        selectedUploadFilter,
        userUploadedTimeline,
        userUploadedVideos,
        userUploadedShorts
    ) {
        when (selectedUploadFilter) {
            ProfileUploadFilter.ALL -> userUploadedTimeline
            ProfileUploadFilter.VIDEOS -> userUploadedTimeline.filterIsInstance<CreatorMediaItem.LongVideo>()
            ProfileUploadFilter.SHORTS -> userUploadedTimeline.filterIsInstance<CreatorMediaItem.ShortClip>()
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("you_profile_screen"),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding + 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Channel Identity Header
        item(key = "profile_header") {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                if (!userProfile.coverPhotoUri.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(86.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VizmoSurfaceElevated)
                            .border(1.dp, VizmoOrange.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                            .testTag("profile_cover_banner")
                    ) {
                        AsyncImage(
                            model = userProfile.coverPhotoUri,
                            contentDescription = "Channel cover banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(VizmoOrangeLight, VizmoOrange)
                                )
                            )
                            .border(2.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userProfile.avatarInitials,
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 24.sp,
                            color = Color.White
                        )
                        if (!userProfile.avatarPhotoUri.isNullOrBlank()) {
                            AsyncImage(
                                model = userProfile.avatarPhotoUri,
                                contentDescription = "${userProfile.name} avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = userProfile.name,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val isGuest = userProfile.uid.isBlank() || userProfile.uid == "guest_creator"
                        val contactIdentity = userProfile.email.ifBlank { userProfile.phoneNumber }
                        Text(
                            text = if (userProfile.isCreatorChannelCreated) {
                                "${userProfile.handle} · ${userProfile.subscriberCountLabel}"
                            } else if (isGuest) {
                                "Guest preview · Viewer mode"
                            } else {
                                contactIdentity.ifBlank { userProfile.handle } + " · Viewer account"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VizmoTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (userProfile.isCreatorChannelCreated && contactIdentity.isNotBlank()) {
                            Text(
                                text = contactIdentity,
                                style = MaterialTheme.typography.labelSmall,
                                color = VizmoTextSecondary.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (userProfile.isCreatorChannelCreated) "View channel >" else "Create a channel >",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = VizmoOrange
                            ),
                            modifier = Modifier.clickable {
                                if (userProfile.isCreatorChannelCreated) {
                                    onOpenMyChannel()
                                } else {
                                    onCreateChannelClick()
                                }
                            }
                        )
                    }
                }

                if (userProfile.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = userProfile.bio,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextSecondary,
                            lineHeight = 18.sp
                        ),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("profile_bio_text")
                    )
                }

                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickProfilePill(
                        icon = Icons.Outlined.Edit,
                        label = "Edit profile",
                        onClick = onEditProfileClick,
                        modifier = Modifier.testTag("edit_profile_button")
                    )
                    QuickProfilePill(
                        icon = Icons.Outlined.AddPhotoAlternate,
                        label = "Create post",
                        onClick = onCreatePostClick,
                        modifier = Modifier.testTag("you_pill_create_post")
                    )
                    if (userProfile.isCreatorChannelCreated) {
                        QuickProfilePill(
                            icon = Icons.Outlined.VideoCall,
                            label = "Upload video",
                            onClick = onCreateClick
                        )
                        QuickProfilePill(
                            icon = Icons.Outlined.SwitchAccount,
                            label = "Open channel",
                            onClick = onOpenMyChannel
                        )
                        QuickProfilePill(
                            icon = Icons.Outlined.Share,
                            label = "Share channel",
                            onClick = onShareMyChannel,
                            modifier = Modifier.testTag("you_pill_share_channel")
                        )
                    } else {
                        QuickProfilePill(
                            icon = Icons.Outlined.VideoCall,
                            label = "Create channel",
                            onClick = onCreateChannelClick,
                            modifier = Modifier.testTag("you_pill_create_channel")
                        )
                    }
                    QuickProfilePill(
                        icon = Icons.Outlined.Settings,
                        label = "Settings",
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.testTag("you_pill_settings")
                    )
                    val isGuest = userProfile.uid.isBlank() || userProfile.uid == "guest_creator"
                    QuickProfilePill(
                        icon = Icons.AutoMirrored.Outlined.Logout,
                        label = if (isGuest) "Sign in" else "Sign out",
                        onClick = onSignOutClick,
                        modifier = Modifier.testTag("sign_out_button")
                    )
                }

                // High-Contrast "Report a Problem / Support" Button inside Profile / Creator Studio Menu
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onOpenSupportClick,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoActionOrange,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("profile_report_problem_support_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = "Report a Problem or Support",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Report a Problem / Support",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (openSupportTicketsCount > 0) {
                                "সমস্যা জানান · $openSupportTicketsCount active ticket${if (openSupportTicketsCount == 1) "" else "s"}"
                            } else {
                                "সমস্যা জানান · Send bug report with screenshot"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (supportTicketsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.White.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.4f))
                        ) {
                            Text(
                                text = "$supportTicketsCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }

        // Dashboard Switcher: Profile & Library vs Earnings & Analytics
        item(key = "you_dashboard_tabs") {
            Row(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                YouDashboardTab.entries.forEach { tab ->
                    val selected = selectedDashboardTab == tab
                    val tag = if (tab == YouDashboardTab.PROFILE_LIBRARY) {
                        "you_tab_profile_library"
                    } else {
                        "you_tab_earnings_analytics"
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) VizmoOrange else Color.Transparent)
                            .clickable { selectedDashboardTab = tab }
                            .testTag(tag),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (selected) Color.White else VizmoTextSecondary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (selectedDashboardTab == YouDashboardTab.EARNINGS_ANALYTICS) {
            // Creator Analytics & Views Summary Card
            item(key = "analytics_summary_card") {
                CreatorAnalyticsSummaryCard(
                    userProfile = userProfile,
                    userUploadedVideos = userUploadedVideos,
                    userUploadedShorts = userUploadedShorts,
                    userUploadedTimeline = userUploadedTimeline,
                    onCreateChannelClick = onCreateChannelClick,
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            // Monetization Eligibility & Dual-Schedule Automated Payouts Card
            item(key = "monetization_eligibility_card") {
                MonetizationEligibilityCard(
                    userProfile = userProfile,
                    payoutHistory = payoutHistory,
                    pendingPayoutRequests = pendingPayoutRequests,
                    recentRevenueLedger = recentRevenueLedger,
                    isSubmittingPayoutRequest = isSubmittingPayoutRequest,
                    onOpenMonetizationSetup = onOpenMonetizationSetup,
                    onRequestPayout = onRequestPayout,
                    isMasterAdmin = isMasterAdmin,
                    masterPendingAdPayoutCount = masterPendingAdPayoutCount,
                    masterPendingFanPayoutCount = masterPendingFanPayoutCount,
                    masterPendingKycCount = masterPendingKycCount,
                    onOpenMasterPayoutPanel = onOpenMasterPayoutPanel,
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Auto-Generated Digital Payment Vouchers & Receipts
            item(key = "digital_payment_vouchers_card") {
                DigitalPaymentVouchersCard(
                    vouchers = paymentVouchers,
                    onOpenVoucher = onOpenVoucher,
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }

            // Creator Brand Collaboration & Sponsorship Inbox Card
            item(key = "creator_brand_collabs_card") {
                CreatorBrandCollabsStudioCard(
                    incomingRequests = incomingBrandCollabs,
                    sentRequests = sentBrandCollabs,
                    updatingCollabId = updatingBrandCollabId,
                    onAccept = onAcceptBrandCollab,
                    onDecline = onDeclineBrandCollab,
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        } else {
            val pendingBrandCollabsCount = incomingBrandCollabs.count { it.status == BrandCollabStatus.PENDING }
            if (pendingBrandCollabsCount > 0) {
                item(key = "pending_brand_collab_banner") {
                    Row(
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VizmoOrange.copy(alpha = 0.12f))
                            .border(1.dp, VizmoOrange.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                            .clickable { selectedDashboardTab = YouDashboardTab.EARNINGS_ANALYTICS }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("pending_brand_collab_banner"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Handshake,
                                contentDescription = "Pending Brand Collaboration",
                                tint = VizmoOrange,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "$pendingBrandCollabsCount Pending Brand Collab ${if (pendingBrandCollabsCount == 1) "Request" else "Requests"}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                Text(
                                    text = "Tap to review budget & accept or decline in Studio",
                                    style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(VizmoOrange)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "Review",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
            if (!userProfile.isCreatorChannelCreated) {
                item(key = "create_channel_onboarding_card") {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(VizmoSurfaceElevated)
                            .border(1.dp, VizmoOrange.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .padding(16.dp)
                            .testTag("create_channel_cta_card"),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.VideoCall,
                                contentDescription = null,
                                tint = VizmoOrange,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Become a Creator on Vizmo",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Text(
                            text = "You're currently browsing as a viewer. Create your channel to upload videos & 9:16 Shorts, unlock Vizmo Studio analytics, and track AdSense/AdMob monetization thresholds.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoTextSecondary,
                                lineHeight = 18.sp
                            )
                        )
                        Button(
                            onClick = onCreateChannelClick,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("create_channel_cta_button")
                        ) {
                            Text("Create Your Channel", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Followed Channels / Subscriptions Summary Shelf
            item(key = "you_subscriptions_shelf") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .testTag("you_subscriptions_section")
                ) {
                    SectionHeaderRow(
                        icon = Icons.Outlined.Subscriptions,
                        title = "Subscriptions (${subscribedChannels.size})",
                        actionLabel = "Manage",
                        onActionClick = { showManageSubscriptionsSheet = true }
                    )
                    if (subscribedChannels.isEmpty()) {
                        Text(
                            text = "Channels you subscribe to will appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = VizmoTextSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(
                                items = subscribedChannels,
                                key = { "you_sub_${it.id}" }
                            ) { channel ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .clickable { onOpenCreatorChannel(channel.id) }
                                ) {
                                    ChannelAvatar(channel = channel, size = 52.dp)
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (flaggedOwnerMedia.isNotEmpty()) {
                item(key = "creator_moderation_action_section") {
                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                        CreatorModerationActionCard(
                            flaggedMedia = flaggedOwnerMedia,
                            onFixClick = onFixFlaggedClick,
                            onDeleteClick = onDeleteClick
                        )
                    }
                }
            }

        // Creator Videos & Shorts Chronological Feed (YouTube Channel Layout)
        if (userProfile.isCreatorChannelCreated || userUploadedTimeline.isNotEmpty()) {
            item(key = "user_uploads_header") {
                Column(
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .testTag("you_creator_uploads_section")
                ) {
                    SectionHeaderRow(
                        icon = Icons.Outlined.SmartDisplay,
                        title = "Your Channel Videos",
                        actionLabel = if (userProfile.isCreatorChannelCreated) "View channel" else "+ Upload",
                        onActionClick = {
                            if (userProfile.isCreatorChannelCreated) onOpenMyChannel() else onCreateClick()
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProfileUploadFilter.entries.forEach { filter ->
                                val count = when (filter) {
                                    ProfileUploadFilter.ALL -> userUploadedTimeline.size
                                    ProfileUploadFilter.VIDEOS -> userUploadedVideos.size
                                    ProfileUploadFilter.SHORTS -> userUploadedShorts.size
                                }
                                val selected = selectedUploadFilter == filter
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) VizmoOrange else VizmoChipSurface)
                                        .clickable { selectedUploadFilter = filter }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                        .testTag("you_uploads_filter_${filter.name.lowercase()}")
                                ) {
                                    Text(
                                        text = "${filter.label} ($count)",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = if (selected) Color.White else VizmoTextPrimary,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Latest first",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoOrange,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            if (displayedUploads.isEmpty()) {
                item(key = "user_uploads_empty") {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 860.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(VizmoSurfaceElevated)
                            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = when (selectedUploadFilter) {
                                ProfileUploadFilter.ALL -> "No original videos or Shorts uploaded yet."
                                ProfileUploadFilter.VIDEOS -> "No long-format videos uploaded yet."
                                ProfileUploadFilter.SHORTS -> "No 9:16 Shorts uploaded yet."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = VizmoTextSecondary
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickProfilePill(
                                icon = Icons.Outlined.VideoCall,
                                label = "Upload Video",
                                onClick = onCreateClick
                            )
                            QuickProfilePill(
                                icon = Icons.Outlined.Bolt,
                                label = "Create a Short",
                                onClick = onCreateShortClick
                            )
                        }
                    }
                }
            } else {
                items(
                    items = displayedUploads,
                    key = { "you_upload_${it.id}" }
                ) { mediaItem ->
                    Box(modifier = Modifier.widthIn(max = 860.dp)) {
                        CreatorMediaListRow(
                            item = mediaItem,
                            onVideoClick = onVideoClick,
                            onShortClick = onShortClick,
                            onOptionsClick = onOptionsClick,
                            onEditThumbnailClick = onEditThumbnailClick,
                            onEditSeoClick = onEditSeoClick,
                            onFixFlaggedClick = onFixFlaggedClick,
                            onBoostClick = onBoostClick,
                            onDeleteClick = onDeleteClick,
                            onRepostClick = { onCreateClick() },
                            isDownloadingLiveReplay = downloadingLiveReplayIds.contains(mediaItem.rawMediaId),
                            isLiveReplayDownloaded = downloadedLiveReplayIds.contains(mediaItem.rawMediaId),
                            onDownloadLiveReplayClick = onDownloadLiveReplayClick
                        )
                    }
                }
            }
        }

        // History Section
        item(key = "history_section") {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                SectionHeaderRow(
                    icon = Icons.Outlined.History,
                    title = "History",
                    actionLabel = "View all",
                    onActionClick = {
                        historyVideos.firstOrNull()?.let(onVideoClick)
                            ?: onShowMessage("No watch history yet")
                    }
                )

                if (historyVideos.isEmpty()) {
                    Text(
                        text = "Videos you watch will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VizmoTextSecondary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(items = historyVideos, key = { "hist_${it.id}" }) { video ->
                            CompactVideoShelfCard(
                                video = video,
                                onClick = { onVideoClick(video) }
                            )
                        }
                    }
                }
            }
        }

        // Playlists Section (Watch Later & Liked Videos)
        item(key = "playlists_section") {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(top = 8.dp)
            ) {
                SectionHeaderRow(
                    icon = Icons.AutoMirrored.Outlined.PlaylistPlay,
                    title = "Playlists",
                    actionLabel = "${watchLaterVideos.size + likedVideos.size} saved",
                    onActionClick = {
                        watchLaterVideos.firstOrNull()?.let(onVideoClick)
                            ?: onShowMessage("Save videos to Watch Later from any card menu")
                    }
                )

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PlaylistTileCard(
                            title = "Watch Later",
                            subtitle = "${watchLaterVideos.size} videos · Private",
                            icon = Icons.Outlined.WatchLater,
                            accentColor = VizmoOrange,
                            onClick = {
                                watchLaterVideos.firstOrNull()?.let(onVideoClick)
                                    ?: onShowMessage("Watch Later is empty")
                            }
                        )
                    }
                    item {
                        PlaylistTileCard(
                            title = "Liked Videos",
                            subtitle = "${likedVideos.size} videos · Private",
                            icon = Icons.Outlined.ThumbUp,
                            accentColor = Color(0xFF2E7D9B),
                            onClick = {
                                likedVideos.firstOrNull()?.let(onVideoClick)
                                    ?: onShowMessage("Tap Like on any video to add it here")
                            }
                        )
                    }
                }
            }
        }

        // Library Menu Rows
        item(key = "library_links") {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
                ProfileMenuRow(
                    icon = Icons.Outlined.SmartDisplay,
                    title = "Your videos",
                    subtitle = if (userUploadedTimeline.isEmpty()) {
                        "Publish your first video or Short"
                    } else {
                        "${userUploadedTimeline.size} published · Latest first"
                    },
                    onClick = {
                        if (userProfile.isCreatorChannelCreated) {
                            onOpenMyChannel()
                        } else {
                            onCreateClick()
                        }
                    }
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.WatchLater,
                    title = "Watch Later",
                    subtitle = "${watchLaterVideos.size} saved videos",
                    onClick = {
                        watchLaterVideos.firstOrNull()?.let(onVideoClick)
                            ?: onShowMessage("No videos in Watch Later")
                    }
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.DownloadForOffline,
                    title = "Downloads",
                    subtitle = "Smart downloads · Wi-Fi only",
                    onClick = { onShowMessage("Smart offline caching ready on Wi-Fi") }
                )
                ProfileMenuRow(
                    icon = Icons.Outlined.ThumbUp,
                    title = "Liked videos",
                    subtitle = "${likedVideos.size} liked",
                    onClick = {
                        likedVideos.firstOrNull()?.let(onVideoClick)
                            ?: onShowMessage("No liked videos yet")
                    }
                )
                ProfileMenuRow(
                    icon = Icons.Filled.SupportAgent,
                    title = "Help & Support (সমস্যা জানান)",
                    subtitle = if (supportTicketsCount > 0) {
                        "$supportTicketsCount submitted ticket${if (supportTicketsCount == 1) "" else "s"} · View Vizmo replies"
                    } else {
                        "Report a problem, upload issue, or payout query"
                    },
                    onClick = onOpenSupportClick
                )
            }
        }
        }
    }

    if (showManageSubscriptionsSheet) {
        SubscriptionsManageBottomSheet(
            subscribedChannels = subscribedChannels,
            onOpenChannel = { channelId ->
                showManageSubscriptionsSheet = false
                onOpenCreatorChannel(channelId)
            },
            onToggleSubscribe = onToggleSubscribe,
            onDismiss = { showManageSubscriptionsSheet = false }
        )
    }

    if (showSettingsSheet) {
        VizmoSettingsBottomSheet(
            openSupportTicketsCount = openSupportTicketsCount,
            onDismiss = { showSettingsSheet = false },
            onOpenSupportClick = onOpenSupportClick,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun CreatorAnalyticsSummaryCard(
    userProfile: UserProfile,
    userUploadedVideos: List<VideoItem>,
    userUploadedShorts: List<ShortItem>,
    userUploadedTimeline: List<CreatorMediaItem>,
    onCreateChannelClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("analytics_summary_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Analytics,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Vizmo Studio · Channel Analytics",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(VizmoOrange.copy(alpha = 0.16f))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = userProfile.revenueGrowthLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StudioMetricColumn(label = "Total Views", value = userProfile.totalViewsLabel)
            StudioMetricColumn(label = "Watch Hours", value = userProfile.watchHoursLabel)
            StudioMetricColumn(label = "Uploads", value = "${userUploadedTimeline.size}")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StudioMetricColumn(label = "Long Videos", value = "${userUploadedVideos.size}")
            StudioMetricColumn(label = "9:16 Shorts", value = "${userUploadedShorts.size}")
            StudioMetricColumn(
                label = "Shorts Views",
                value = formatCompactCount(userProfile.shortsViews.toInt())
            )
        }

        if (userUploadedTimeline.isNotEmpty()) {
            val retentions = userUploadedVideos.map { it.retentionPercent } +
                userUploadedShorts.map { it.retentionPercent }
            val ctrs = userUploadedVideos.map { it.ctrPercent } +
                userUploadedShorts.map { it.ctrPercent }
            val avgRetention = if (retentions.isNotEmpty()) retentions.average().toInt() else 0
            val avgCtr = if (ctrs.isNotEmpty()) {
                kotlin.math.round(ctrs.average() * 10.0) / 10.0
            } else 0.0
            val bestTier = (userUploadedVideos.map { it.distributionTier } +
                userUploadedShorts.map { it.distributionTier })
                .firstOrNull { it == DistributionTier.TRENDING_VIRAL }
                ?: (userUploadedVideos.map { it.distributionTier } +
                    userUploadedShorts.map { it.distributionTier })
                    .firstOrNull { it == DistributionTier.ALGORITHMIC_BOOST }
                ?: DistributionTier.INITIAL_TESTING_POOL

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_ranking_metrics_row"),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StudioMetricColumn(label = "Avg Retention", value = "$avgRetention%")
                StudioMetricColumn(label = "Avg CTR", value = "$avgCtr%")
                StudioMetricColumn(label = "Top Reach Tier", value = bestTier.badgeLabel)
            }
        } else if (!userProfile.isCreatorChannelCreated) {
            Button(
                onClick = onCreateChannelClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Create Channel to Track Uploads & Revenue", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun QuickProfilePill(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(VizmoChipSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VizmoTextPrimary,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = VizmoTextPrimary,
                fontSize = 12.5.sp
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun MonetizationEligibilityCard(
    userProfile: UserProfile,
    payoutHistory: List<PayoutRecord>,
    pendingPayoutRequests: List<PayoutRecord>,
    recentRevenueLedger: List<RevenueLedgerRecord>,
    isSubmittingPayoutRequest: Boolean,
    onOpenMonetizationSetup: () -> Unit,
    onRequestPayout: () -> Unit,
    isMasterAdmin: Boolean = false,
    masterPendingAdPayoutCount: Int = 0,
    masterPendingFanPayoutCount: Int = 0,
    masterPendingKycCount: Int = 0,
    onOpenMasterPayoutPanel: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val effectiveTotalViews = maxOf(userProfile.totalViews, userProfile.shortsViews)
    val isSuspendedByStrikes = MonetizationEngine.isMonetizationRevokedByStrikes(userProfile)
    val setupUnlocked = !isSuspendedByStrikes && MonetizationEngine.isMonetizationSetupUnlocked(
        subscribers = userProfile.subscriberCount,
        totalViews = effectiveTotalViews
    )
    val tier = MonetizationEngine.resolveTier(userProfile)
    val shortsUnlocked = !isSuspendedByStrikes && (userProfile.shortsMonetized || MonetizationEngine.isShortsMonetized(
        subscribers = userProfile.subscriberCount,
        shortsViews = userProfile.shortsViews,
        totalViews = userProfile.totalViews,
        setupStatus = userProfile.monetizationSetupStatus
    ))
    val longUnlocked = !isSuspendedByStrikes && (userProfile.longFormatMonetized || MonetizationEngine.isLongFormatMonetized(
        subscribers = userProfile.subscriberCount,
        watchHours = userProfile.watchHours
    ))
    val anyEligible = shortsUnlocked || longUnlocked
    val estimatedEarnings = MonetizationEngine.estimateCreatorEarningsUsd(userProfile)
    val adRevenueBalanceUsd = userProfile.adRevenueBalanceUsd
    val fanFundingBalanceInr = userProfile.fanFundingBalanceInr
    val adProgress = MonetizationEngine.adRevenueProgress(adRevenueBalanceUsd)
    val fanProgress = MonetizationEngine.fanFundingProgress(fanFundingBalanceInr)
    val remainingAdUsd = MonetizationEngine.remainingAdRevenueUsd(adRevenueBalanceUsd)
    val remainingFanInr = MonetizationEngine.remainingFanFundingInr(fanFundingBalanceInr)
    val adThresholdMet = MonetizationEngine.isAdRevenueThresholdReached(adRevenueBalanceUsd)
    val fanThresholdMet = MonetizationEngine.isFanFundingThresholdReached(fanFundingBalanceInr)
    val nextAdDateLabel = remember(adThresholdMet) {
        MonetizationEngine.nextMonthlyPayoutDateLabel(
            scheduleDay = MonetizationEngine.AD_REVENUE_PAYOUT_DAY,
            rolloverToNextMonth = !adThresholdMet && MonetizationEngine.isTodayScheduleDay(MonetizationEngine.AD_REVENUE_PAYOUT_DAY)
        )
    }
    val nextFanDateLabel = remember(fanThresholdMet) {
        MonetizationEngine.nextMonthlyPayoutDateLabel(
            scheduleDay = MonetizationEngine.FAN_FUNDING_PAYOUT_DAY,
            rolloverToNextMonth = !fanThresholdMet && MonetizationEngine.isTodayScheduleDay(MonetizationEngine.FAN_FUNDING_PAYOUT_DAY)
        )
    }
    val hasPendingAdPayout = pendingPayoutRequests.any {
        it.payoutStream.equals("ad_revenue", ignoreCase = true) && it.status.equals("pending", ignoreCase = true)
    }
    val hasPendingFanPayout = pendingPayoutRequests.any {
        it.payoutStream.equals("fan_funding", ignoreCase = true) && it.status.equals("pending", ignoreCase = true)
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurfaceElevated)
            .border(
                1.dp,
                if (anyEligible) VizmoOrange.copy(alpha = 0.45f) else VizmoDivider,
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp)
            .testTag("monetization_dashboard_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.MonetizationOn,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Monetization & Revenue Split",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            isSuspendedByStrikes -> Color(0xFFFF4D4F).copy(alpha = 0.18f)
                            anyEligible -> VizmoOrange.copy(alpha = 0.16f)
                            else -> VizmoChipSurface
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = when {
                        isSuspendedByStrikes -> "SUSPENDED (3/3)"
                        tier == ChannelMonetizationTier.BOTH_ACTIVE -> "SHORTS & LONG ON"
                        tier == ChannelMonetizationTier.SHORTS_ONLY -> "SHORTS 70/30 ON"
                        tier == ChannelMonetizationTier.LONG_FORMAT_ONLY -> "LONG 65/35 ON"
                        else -> "IN PROGRESS"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = when {
                            isSuspendedByStrikes -> Color(0xFFD32F2F)
                            anyEligible -> VizmoOrange
                            else -> VizmoTextSecondary
                        },
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        if (userProfile.strikeCount > 0 || isSuspendedByStrikes) {
            val strikeBg = if (isSuspendedByStrikes) Color(0xFFD32F2F).copy(alpha = 0.10f) else VizmoOrange.copy(alpha = 0.10f)
            val strikeBorder = if (isSuspendedByStrikes) Color(0xFFD32F2F).copy(alpha = 0.45f) else VizmoOrange.copy(alpha = 0.45f)
            val strikeAccent = if (isSuspendedByStrikes) Color(0xFFD32F2F) else VizmoOrange
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(strikeBg)
                    .border(1.dp, strikeBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .testTag("creator_strike_standing_banner"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isSuspendedByStrikes) {
                        "Account Suspended · Monetization Disabled (${userProfile.strikeCount}/3 Strikes)"
                    } else {
                        "Policy Strike Warning: ${userProfile.strikeCount} / 3 Strikes"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = strikeAccent,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                Text(
                    text = if (isSuspendedByStrikes) {
                        userProfile.suspensionReason.ifBlank {
                            "Monetization has been automatically disabled and uploads suspended after reaching 3 policy/copyright strikes."
                        }
                    } else {
                        "Reaching 3 safety or copyright strikes will automatically disable monetization and suspend your account."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextPrimary,
                        lineHeight = 16.sp
                    )
                )
                if (userProfile.lastStrikeReason.isNotBlank()) {
                    Text(
                        text = "Latest notice: ${userProfile.lastStrikeReason}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            lineHeight = 15.sp
                        )
                    )
                }
            }
        }

        // Section 1: One-Time Monetization Setup Eligibility (500 Followers + 100,000 Total Views)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VizmoSurface)
                .border(
                    width = 1.dp,
                    color = if (setupUnlocked) VizmoOrange.copy(alpha = 0.45f) else VizmoDivider,
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(12.dp)
                .testTag("monetization_setup_eligibility_box"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (setupUnlocked) Icons.Outlined.AccountBalance else Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = if (setupUnlocked) VizmoOrange else VizmoTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "One-Time Monetization Setup",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                val statusLabel = when {
                    userProfile.isPayoutVerified -> "VERIFIED (ONE-TIME)"
                    userProfile.monetizationSetupStatus == MonetizationSetupStatus.PENDING -> "UNDER REVIEW"
                    userProfile.monetizationSetupStatus == MonetizationSetupStatus.REJECTED -> "RESUBMIT"
                    setupUnlocked -> "UNLOCKED"
                    else -> "LOCKED"
                }
                val statusBg = when {
                    userProfile.isPayoutVerified -> Color(0xFF1DB954).copy(alpha = 0.18f)
                    userProfile.monetizationSetupStatus == MonetizationSetupStatus.PENDING -> VizmoOrange.copy(alpha = 0.18f)
                    userProfile.monetizationSetupStatus == MonetizationSetupStatus.REJECTED -> Color(0xFFFF4D4F).copy(alpha = 0.18f)
                    setupUnlocked -> VizmoOrange.copy(alpha = 0.18f)
                    else -> VizmoChipSurface
                }
                val statusFg = when {
                    userProfile.isPayoutVerified -> Color(0xFF1DB954)
                    userProfile.monetizationSetupStatus == MonetizationSetupStatus.PENDING -> VizmoOrange
                    userProfile.monetizationSetupStatus == MonetizationSetupStatus.REJECTED -> Color(0xFFFF4D4F)
                    setupUnlocked -> VizmoOrange
                    else -> VizmoTextSecondary
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = statusFg,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }

            EligibilityProgressRow(
                label = "Followers / Subscribers",
                currentLabel = "${userProfile.subscriberCount} / 500",
                progress = MonetizationEngine.subscriberProgress(userProfile),
                isUnlocked = userProfile.subscriberCount >= MonetizationEngine.SETUP_MIN_SUBSCRIBERS_ELIGIBLE
            )

            EligibilityProgressRow(
                label = "Total Channel Views",
                currentLabel = "${formatCompactCount(effectiveTotalViews.toInt())} / 100K",
                progress = MonetizationEngine.totalViewsProgress(userProfile),
                isUnlocked = effectiveTotalViews >= MonetizationEngine.SETUP_MIN_TOTAL_VIEWS_ELIGIBLE
            )

            when {
                userProfile.isPayoutVerified || userProfile.monetizationSetupStatus == MonetizationSetupStatus.PENDING -> {
                    val summary = userProfile.payoutKycSummary
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(VizmoSurfaceElevated)
                            .border(1.dp, VizmoDivider, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                            .testTag("monetization_kyc_summary_card"),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = if (userProfile.isPayoutVerified) {
                                    Color(0xFF1DB954)
                                } else {
                                    VizmoOrange
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (userProfile.isPayoutVerified) {
                                    "Bank & KYC Verified Once · Auto-Payouts Active (No Monthly Requests)"
                                } else {
                                    "Bank, PAN & ID Proof submitted (One-Time) · Verification in progress"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                        if (summary != null) {
                            if (summary.bankName.isNotBlank() || summary.maskedAccountNumber.isNotBlank()) {
                                Text(
                                    text = "${summary.bankName} · A/C ${summary.maskedAccountNumber} · IFSC ${summary.ifscCode}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (summary.panNumber.isNotBlank()) {
                                Text(
                                    text = "PAN: ${summary.panNumber} · ${summary.accountHolderName}",
                                    style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (summary.fullAddress.isNotBlank()) {
                                Text(
                                    text = summary.fullAddress,
                                    style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                else -> {
                    val reviewNote = userProfile.payoutKycSummary?.reviewNotes.orEmpty()
                    if (userProfile.monetizationSetupStatus == MonetizationSetupStatus.REJECTED && reviewNote.isNotBlank()) {
                        Text(
                            text = "Review note: $reviewNote",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFFF4D4F),
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                    if (isSuspendedByStrikes) {
                        Text(
                            text = "Monetization activation is disabled because your account has reached 3 safety/copyright strikes.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color(0xFFD32F2F),
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 16.sp
                            )
                        )
                    } else if (setupUnlocked) {
                        Text(
                            text = "Eligibility unlocked! Accept Vizmo Guidelines & Terms, then submit your Bank Account, PAN & Address Proof once to enable monetization and payouts.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoOrange,
                                fontWeight = FontWeight.Medium,
                                lineHeight = 15.sp
                            )
                        )
                        Button(
                            onClick = onOpenMonetizationSetup,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("open_monetization_setup_button")
                        ) {
                            Text(
                                text = if (userProfile.monetizationSetupStatus == MonetizationSetupStatus.REJECTED) {
                                    "Update & Resubmit Monetization Form"
                                } else {
                                    "Accept Terms & Setup Monetization"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        val subsLeft = (MonetizationEngine.SETUP_MIN_SUBSCRIBERS_ELIGIBLE - userProfile.subscriberCount).coerceAtLeast(0L)
                        val viewsLeft = (MonetizationEngine.SETUP_MIN_TOTAL_VIEWS_ELIGIBLE - effectiveTotalViews).coerceAtLeast(0L)
                        Text(
                            text = "Unlocks at 500 followers & 100K views ($subsLeft followers and ${formatCompactCount(viewsLeft.toInt())} views remaining). Fill this form only once after unlocking.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoTextSecondary,
                                lineHeight = 15.sp
                            )
                        )
                    }
                }
            }
        }

        // Section 2: Shorts Monetization Track (70/30 Split)
        FormatTrackBox(
            title = "Shorts Monetization · 70% Creator / 30% Platform",
            metricLabel = "${formatCompactCount(effectiveTotalViews.toInt())} / 100K views",
            progress = MonetizationEngine.totalViewsProgress(userProfile),
            isFormatActive = shortsUnlocked,
            activeStatus = "Monetization ON · Earning 70% Creator / 30% Vizmo share on Shorts.",
            pendingStatus = if (setupUnlocked && userProfile.monetizationSetupStatus == MonetizationSetupStatus.PENDING) {
                "Threshold met · Activates as soon as your one-time setup is approved."
            } else {
                "Requires 500 followers, 100K views & one-time monetization setup approval."
            },
            badgeTagId = "studio_shorts"
        )

        // Section 3: Long Video Monetization Track (1,000 Subscribers + 2,000 Watch Hours · Auto-ON)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VizmoSurface)
                .border(
                    width = 1.dp,
                    color = if (longUnlocked) Color(0xFF1DB954).copy(alpha = 0.55f) else VizmoDivider,
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(12.dp)
                .testTag("long_format_monetization_track"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Long Videos · 65% Creator / 35% Platform",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (longUnlocked) {
                    MonetizationOnBadge(tagId = "studio_long", compact = true)
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(VizmoChipSurface)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "AUTO-ON AT 1K + 2K HRS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoTextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            )
                        )
                    }
                }
            }

            EligibilityProgressRow(
                label = "Subscribers / Followers",
                currentLabel = "${userProfile.subscriberCount} / 1,000",
                progress = MonetizationEngine.longSubscriberProgress(userProfile),
                isUnlocked = userProfile.subscriberCount >= MonetizationEngine.LONG_MIN_SUBSCRIBERS_ELIGIBLE
            )

            EligibilityProgressRow(
                label = "Public Watch Time",
                currentLabel = "${userProfile.watchHours.toInt()} / 2,000 hrs",
                progress = MonetizationEngine.watchHoursProgress(userProfile),
                isUnlocked = userProfile.watchHours >= MonetizationEngine.LONG_MIN_WATCH_HOURS_ELIGIBLE
            )

            Text(
                text = if (longUnlocked) {
                    "Monetization ON automatically · Earning 65% Creator / 35% Vizmo share on Long Videos."
                } else {
                    "Turns ON automatically once your channel reaches 1,000 subscribers and 2,000 watch hours — no second form needed."
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (longUnlocked) Color(0xFF1DB954) else VizmoTextSecondary,
                    lineHeight = 14.sp
                )
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

        // Section 4: Automated Dual-Schedule Monthly Payouts (5th Ad Revenue & 15th Gifts/Memberships)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VizmoSurface)
                .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(12.dp)
                .testTag("adsense_payout_panel"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Automated Monthly Payouts",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "One-time bank KYC · Auto-scheduled on 5th & 15th",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (userProfile.isPayoutVerified) Color(0xFF1DB954).copy(alpha = 0.18f)
                            else VizmoOrange.copy(alpha = 0.16f)
                        )
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (userProfile.isPayoutVerified) "AUTO-PAY ACTIVE" else "VERIFY ONCE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (userProfile.isPayoutVerified) Color(0xFF1DB954) else VizmoOrange,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                StudioMetricColumn(
                    label = "Paid Out (USD)",
                    value = MonetizationEngine.formatUsd(userProfile.totalPaidOutUsd)
                )
                StudioMetricColumn(
                    label = "Paid Out (INR)",
                    value = MonetizationEngine.formatInr(userProfile.totalPaidOutInr)
                )
                StudioMetricColumn(
                    label = "Est. Lifetime",
                    value = MonetizationEngine.formatUsd(estimatedEarnings)
                )
            }

            // Stream A — Ad Revenue Payouts (5th of Every Month, Min $50 USD)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoOrange.copy(alpha = 0.30f), RoundedCornerShape(10.dp))
                    .padding(11.dp)
                    .testTag("stream_a_ad_revenue_card"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ad Revenue: Next Payout on 5th (Min $50)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${MonetizationEngine.formatUsd(adRevenueBalanceUsd)} / $50",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }

                LinearProgressIndicator(
                    progress = { adProgress },
                    color = VizmoOrange,
                    trackColor = VizmoChipSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .testTag("ad_revenue_payout_progress")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Next Date: $nextAdDateLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    )
                    Text(
                        text = when {
                            hasPendingAdPayout -> "Auto-Queued"
                            adThresholdMet && userProfile.isPayoutVerified -> "Ready for 5th"
                            adThresholdMet -> "Awaiting One-Time KYC"
                            else -> "Auto-Rollover (< $50)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (adThresholdMet && userProfile.isPayoutVerified) Color(0xFF1DB954) else VizmoTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    )
                }

                Text(
                    text = when {
                        hasPendingAdPayout ->
                            "Automatically queued for the 5th of the month to your verified bank account."
                        adThresholdMet && userProfile.isPayoutVerified ->
                            "Threshold reached! ${MonetizationEngine.formatUsd(adRevenueBalanceUsd)} will auto-queue on $nextAdDateLabel."
                        adThresholdMet ->
                            "Complete one-time Bank & KYC verification above so payouts trigger automatically on the 5th."
                        else ->
                            "${MonetizationEngine.formatUsd(remainingAdUsd)} more needed. Balances below $50 automatically roll over to next month."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 14.sp
                    )
                )
            }

            // Stream B — Live Gifts & Channel Join Membership Payouts (15th of Every Month, Min ₹2,000 INR)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, Color(0xFF1DB954).copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                    .padding(11.dp)
                    .testTag("stream_b_fan_funding_card"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Gifts & Memberships: Next Payout on 15th (Min ₹2,000)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${MonetizationEngine.formatInr(fanFundingBalanceInr)} / ₹2,000",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF1DB954),
                            fontWeight = FontWeight.ExtraBold
                        )
                    )
                }

                LinearProgressIndicator(
                    progress = { fanProgress },
                    color = Color(0xFF1DB954),
                    trackColor = VizmoChipSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .testTag("fan_funding_payout_progress")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Next Date: $nextFanDateLabel",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color(0xFF1DB954),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    )
                    Text(
                        text = when {
                            hasPendingFanPayout -> "Auto-Queued"
                            fanThresholdMet && userProfile.isPayoutVerified -> "Ready for 15th"
                            fanThresholdMet -> "Awaiting One-Time KYC"
                            else -> "Auto-Rollover (< ₹2,000)"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (fanThresholdMet && userProfile.isPayoutVerified) Color(0xFF1DB954) else VizmoTextSecondary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp
                        )
                    )
                }

                Text(
                    text = when {
                        hasPendingFanPayout ->
                            "70% Live Cheer & Join share auto-queued for the 15th to your verified bank account."
                        fanThresholdMet && userProfile.isPayoutVerified ->
                            "Threshold reached! ${MonetizationEngine.formatInr(fanFundingBalanceInr)} (70% creator share) will auto-queue on $nextFanDateLabel."
                        fanThresholdMet ->
                            "Complete one-time Bank & KYC verification above so Gift & Join payouts trigger automatically on the 15th."
                        else ->
                            "${MonetizationEngine.formatInr(remainingFanInr)} more needed (70% creator share). Balances below ₹2,000 automatically roll over to next month."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 14.sp
                    )
                )
            }

            if (userProfile.isPayoutVerified) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF1DB954).copy(alpha = 0.12f))
                        .border(1.dp, Color(0xFF1DB954).copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 9.dp)
                        .testTag("auto_payout_verified_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = Color(0xFF1DB954),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "No monthly payout requests needed — verified payouts trigger automatically on the 5th & 15th.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 15.sp
                        )
                    )
                }
            } else if (setupUnlocked && userProfile.monetizationSetupStatus != MonetizationSetupStatus.PENDING) {
                Button(
                    onClick = onOpenMonetizationSetup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("request_payout_button")
                ) {
                    Text(
                        text = "Complete One-Time Bank & KYC Setup",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (isMasterAdmin) {
                Button(
                    onClick = onOpenMasterPayoutPanel,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF1E293B),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .border(1.dp, VizmoOrange.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .testTag("open_master_payout_panel_button")
                ) {
                    Text(
                        text = "Vizmo Master · Payouts (5th: $masterPendingAdPayoutCount · 15th: $masterPendingFanPayoutCount · KYC: $masterPendingKycCount)",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (pendingPayoutRequests.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
                Text(
                    text = "Scheduled & Recent Auto-Payouts",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                pendingPayoutRequests.take(4).forEach { req ->
                    val isFan = req.payoutStream.equals("fan_funding", ignoreCase = true)
                    val streamTag = if (isFan) "15th Gifts & Join" else "5th Ad Revenue"
                    val formattedAmount = if (isFan) {
                        MonetizationEngine.formatInr(req.amountInr)
                    } else {
                        MonetizationEngine.formatUsd(req.amountUsd)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$streamTag · ${req.status.uppercase()} · ${req.timeAgoLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formattedAmount,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isFan) Color(0xFF1DB954) else VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            val platformAdConfig = remember { VizmoAdConfig.snapshotPlatformConfig() }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(VizmoSurfaceElevated)
                    .padding(horizontal = 10.dp, vertical = 8.dp)
                    .testTag("platform_admob_linking_info"),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Linked Central AdMob / AdSense Pipeline",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "App ID: ${platformAdConfig.adMobAppId}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Interstitial Unit: ${platformAdConfig.longVideoInterstitialAdUnitId}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "AdSense Publisher: ${platformAdConfig.adSensePublisherId} · Live Video & Shorts Interstitials",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (payoutHistory.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
                Text(
                    text = "Completed Payouts",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                payoutHistory.take(3).forEach { payout ->
                    val isFan = payout.payoutStream.equals("fan_funding", ignoreCase = true)
                    val streamPrefix = if (isFan) "15th Gifts & Join" else "5th Ad Revenue"
                    val paidAmountLabel = if (isFan) {
                        MonetizationEngine.formatInr(payout.amountInr)
                    } else {
                        MonetizationEngine.formatUsd(payout.amountUsd)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "$streamPrefix · ${payout.timeAgoLabel}",
                            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = paidAmountLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isFan) Color(0xFF1DB954) else VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            if (recentRevenueLedger.isNotEmpty()) {
                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
                Text(
                    text = "Latest Revenue Split Events",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                recentRevenueLedger.take(2).forEach { entry ->
                    val formatTag = entry.adFormatLabel.ifBlank { entry.adUnitType }
                    val splitLabel = if (entry.creatorSharePercent > 0) {
                        "${entry.formatType.label} ($formatTag): ${entry.creatorSharePercent}/${entry.platformSharePercent}"
                    } else {
                        "${entry.formatType.label} ($formatTag): 100% Platform"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = splitLabel,
                            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "+${MonetizationEngine.formatUsd(entry.creatorRevenueUsd)} creator",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (entry.creatorSharePercent > 0) VizmoOrange else VizmoTextSecondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DigitalPaymentVouchersCard(
    vouchers: List<PaymentVoucherRecord>,
    onOpenVoucher: (PaymentVoucherRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("digital_payment_vouchers_card"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ReceiptLong,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = "Digital Payment Vouchers & Receipts",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Auto-generated for Memberships, Live Cheers & Boosts",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
            }
            if (vouchers.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(VizmoOrange.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "${vouchers.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrangeLight,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        if (vouchers.isEmpty()) {
            Text(
                text = "No payment receipts yet. All Channel Memberships, Live Cheers, and Video Boosts generate an instant digital voucher here with zero manual verification.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 17.sp
                )
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                vouchers.take(8).forEach { voucher ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VizmoBackground)
                            .border(0.7.dp, VizmoDivider, RoundedCornerShape(12.dp))
                            .clickable { onOpenVoucher(voucher) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("payment_voucher_row_${voucher.voucherId}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = voucher.itemTitle,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${voucher.voucherNumber} · ${voucher.paymentMethodLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoTextSecondary,
                                    fontSize = 11.sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = BoostPackageTier.formatInr(voucher.grossAmountInr),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = VizmoOrangeLight,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            Text(
                                text = voucher.fulfillmentStatus.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color(0xFF2ECC71),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 9.5.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FormatTrackBox(
    title: String,
    metricLabel: String,
    progress: Float,
    isFormatActive: Boolean,
    activeStatus: String,
    pendingStatus: String,
    badgeTagId: String = "track"
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VizmoSurface)
            .border(
                width = 1.dp,
                color = if (isFormatActive) Color(0xFF1DB954).copy(alpha = 0.55f) else VizmoDivider,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (isFormatActive) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Monetized",
                        tint = Color(0xFF1DB954),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(15.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isFormatActive) {
                MonetizationOnBadge(tagId = badgeTagId, compact = true)
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(VizmoChipSurface)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "PENDING",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            color = VizmoOrange,
            trackColor = VizmoChipSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (isFormatActive) activeStatus else pendingStatus,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (isFormatActive) VizmoOrangeLight else VizmoTextSecondary,
                    lineHeight = 14.sp
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = metricLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = if (isFormatActive) VizmoOrange else VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
    }
}

@Composable
private fun EligibilityProgressRow(
    label: String,
    currentLabel: String,
    progress: Float,
    isUnlocked: Boolean
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (isUnlocked) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "Unlocked",
                        tint = VizmoOrange,
                        modifier = Modifier
                            .padding(end = 5.dp)
                            .size(14.dp)
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(color = VizmoTextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = currentLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = if (isUnlocked) VizmoOrange else VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        LinearProgressIndicator(
            progress = { progress },
            color = VizmoOrange,
            trackColor = VizmoChipSurface,
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
        )
    }
}

@Composable
private fun StudioMetricColumn(label: String, value: String) {
    Column {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                color = VizmoTextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = VizmoTextSecondary
        )
    }
}

@Composable
private fun SectionHeaderRow(
    icon: ImageVector,
    title: String,
    actionLabel: String,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VizmoTextPrimary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                .clickable(onClick = onActionClick)
                .padding(horizontal = 12.dp, vertical = 5.dp)
        ) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = VizmoTextPrimary
                )
            )
        }
    }
}

@Composable
private fun CompactVideoShelfCard(
    video: VideoItem,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(164.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
        ) {
            VideoThumbnailArtwork(video = video, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(VizmoBadgeDark)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
                Text(
                    text = video.durationLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontSize = 10.sp
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = video.title,
            style = MaterialTheme.typography.titleSmall.copy(
                color = VizmoTextPrimary,
                fontSize = 13.sp,
                lineHeight = 16.sp
            ),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = video.channel.name,
            style = MaterialTheme.typography.bodySmall.copy(
                color = VizmoTextSecondary,
                fontSize = 11.5.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlaylistTileCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(164.dp)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(VizmoSurface, accentColor.copy(alpha = 0.55f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(color = VizmoTextPrimary),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(
                color = VizmoTextSecondary,
                fontSize = 11.5.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = VizmoTextPrimary,
            modifier = Modifier.size(23.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(color = VizmoTextPrimary)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = VizmoTextSecondary
            )
        }
    }
}
