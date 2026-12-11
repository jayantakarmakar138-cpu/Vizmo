package com.example

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.VizmoInterstitialAdController
import com.example.ads.VizmoShortsNativeAdController
import com.example.ai.configureAppCheck
import com.example.analytics.VizmoAnalyticsManager
import com.example.auth.VizmoAuthManager
import com.example.auth.VizmoAuthResult
import com.example.data.MonetizationEngine
import com.example.data.VizmoAdFormat
import com.example.data.VizmoAdSurface
import com.example.data.VizmoFirestoreRepository
import com.example.data.VizmoPaymentGatewayManager
import com.example.data.VizmoShareFormatter
import com.example.data.model.VideoCategory
import com.example.data.model.VideoFormatType
import com.example.data.model.VizmoTab
import com.example.notifications.VizmoNotificationHelper
import com.example.ui.CreateMode
import com.example.ui.VizmoViewModel
import com.example.ui.components.BoostPromoteBottomSheet
import com.example.ui.components.BrandCollabRequestBottomSheet
import com.example.ui.components.ChannelMembershipBottomSheet
import com.example.ui.components.CreateChannelBottomSheet
import com.example.ui.components.CreateContentBottomSheet
import com.example.ui.components.DigitalPaymentVoucherDialog
import com.example.ui.components.EditProfileBottomSheet
import com.example.ui.components.EditThumbnailBottomSheet
import com.example.ui.components.EditVideoSeoBottomSheet
import com.example.ui.components.ExploreBottomSheet
import com.example.ui.components.FixFlaggedMediaBottomSheet
import com.example.ui.components.LiveBroadcastOverlay
import com.example.ui.components.LiveGiftPickerBottomSheet
import com.example.ui.components.MonetizationSetupBottomSheet
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.components.PostCommentsBottomSheet
import com.example.ui.components.ShortCommentsBottomSheet
import com.example.ui.components.SupportTicketsBottomSheet
import com.example.ui.components.VideoOptionsBottomSheet
import com.example.ui.components.VizmoBottomBar
import com.example.ui.components.VizmoNavigationRail
import com.example.ui.components.VizmoPaymentCheckoutSheet
import com.example.ui.components.VizmoPlayerOverlay
import com.example.ui.components.VizmoTopBar
import com.example.ui.components.resolveVizmoLayoutMetrics
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreatorChannelScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.VizmoSplashScreen
import com.example.ui.screens.YouProfileScreen
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import com.example.ui.theme.VizmoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {
    private var deepLinkVideoId by mutableStateOf<String?>(null)
    private var deepLinkChannelId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        VizmoPaymentGatewayManager.preload(this)
        runCatching { extractDeepLinks(intent) }
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.light(
                    AndroidColor.TRANSPARENT,
                    AndroidColor.TRANSPARENT
                ),
                navigationBarStyle = SystemBarStyle.light(
                    AndroidColor.TRANSPARENT,
                    AndroidColor.TRANSPARENT
                )
            )
        }
        setContent {
            VizmoTheme {
                VizmoRoot(
                    deepLinkVideoId = deepLinkVideoId,
                    deepLinkChannelId = deepLinkChannelId,
                    onConsumeDeepLinks = {
                        deepLinkVideoId = null
                        deepLinkChannelId = null
                    }
                )
            }
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        VizmoPaymentGatewayManager.handleRazorpayPaymentSuccess(razorpayPaymentId, paymentData)
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        VizmoPaymentGatewayManager.handleRazorpayPaymentError(code, response, paymentData)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        runCatching { extractDeepLinks(intent) }
    }

    private fun extractDeepLinks(intent: Intent?) {
        val vid = runCatching { intent?.getStringExtra(VizmoNotificationHelper.EXTRA_VIDEO_ID) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        val cid = runCatching { intent?.getStringExtra(VizmoNotificationHelper.EXTRA_CHANNEL_ID) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        if (vid != null) deepLinkVideoId = vid
        if (cid != null) deepLinkChannelId = cid
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun VizmoRoot(
    deepLinkVideoId: String? = null,
    deepLinkChannelId: String? = null,
    onConsumeDeepLinks: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val coroutineScope = rememberCoroutineScope()

    val authManager = remember { VizmoAuthManager(context.applicationContext) }
    val firestoreRepository = remember { VizmoFirestoreRepository(context.applicationContext) }
    val interstitialAdController = remember { VizmoInterstitialAdController(context.applicationContext) }
    val shortsNativeAdController = remember { VizmoShortsNativeAdController(context.applicationContext) }

    val currentUser by authManager.authStateFlow.collectAsStateWithLifecycle(
        initialValue = authManager.currentUser()
    )
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            if (authManager.currentUser() == null) {
                authManager.trySilentSignIn(activity ?: context)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            android.util.Log.w("VizmoMain", "Silent sign-in skipped safely: ${t.message}")
        }
    }

    LaunchedEffect(currentUser?.uid) {
        val user = currentUser
        runCatching { VizmoAnalyticsManager.setUserId(user?.uid) }
        if (user != null) {
            withContext(Dispatchers.IO) {
                try {
                    firestoreRepository.ensureUserCreatorInitialized(user)
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    android.util.Log.w("VizmoMain", "Background profile bootstrap deferred safely: ${t.message}")
                }
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VizmoBackground)
    ) {
        val signedInUser = currentUser
        if (signedInUser == null) {
            AuthScreen(
                isSigningIn = isSigningIn,
                errorMessage = authError,
                onGoogleSignInClick = {
                    if (!isSigningIn) {
                        coroutineScope.launch {
                            isSigningIn = true
                            authError = null
                            try {
                                when (val result = authManager.signInInteractive(activity ?: context)) {
                                    is VizmoAuthResult.Success -> {
                                        // Any public Google account enters Home immediately;
                                        // Firestore user profile auto-creates safely in LaunchedEffect(currentUser?.uid).
                                        authError = null
                                    }
                                    is VizmoAuthResult.Cancelled -> {
                                        authError = null
                                    }
                                    is VizmoAuthResult.Error -> {
                                        authError = result.message
                                    }
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (t: Throwable) {
                                android.util.Log.e("VizmoMain", "Uncaught sign-in failure", t)
                                authError = VizmoAuthManager.formatAuthException(t)
                            } finally {
                                isSigningIn = false
                            }
                        }
                    }
                }
            )
        } else {
            val scopeKey = signedInUser.uid
            key(scopeKey) {
                val viewModel: VizmoViewModel = viewModel(
                    key = scopeKey,
                    factory = VizmoViewModel.factory(
                        appContext = context.applicationContext,
                        currentUserId = signedInUser.uid,
                        currentUserEmail = signedInUser.email.orEmpty(),
                        currentUserPhone = signedInUser.phoneNumber.orEmpty()
                    )
                )
                VizmoAppContent(
                    viewModel = viewModel,
                    showSplash = showSplash,
                    activity = activity,
                    interstitialAdController = interstitialAdController,
                    shortsNativeAdController = shortsNativeAdController,
                    deepLinkVideoId = deepLinkVideoId,
                    deepLinkChannelId = deepLinkChannelId,
                    onConsumeDeepLinks = onConsumeDeepLinks,
                    onSignOutClick = {
                        coroutineScope.launch {
                            authManager.signOut()
                        }
                    }
                )
            }
        }

        // Fast ~1.1s Splash Screen fading smoothly into Auth or Home within 1-2 seconds
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(animationSpec = tween(durationMillis = 250))
        ) {
            VizmoSplashScreen(
                onSplashFinished = { showSplash = false }
            )
        }
    }
}

@Composable
private fun VizmoAppContent(
    viewModel: VizmoViewModel,
    showSplash: Boolean,
    activity: Activity?,
    interstitialAdController: VizmoInterstitialAdController,
    shortsNativeAdController: VizmoShortsNativeAdController,
    deepLinkVideoId: String?,
    deepLinkChannelId: String?,
    onConsumeDeepLinks: () -> Unit,
    onSignOutClick: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var hasNotificationPermission by remember {
        mutableStateOf(VizmoNotificationHelper.hasNotificationPermission(context))
    }
    var requestedPushPermissionOnce by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            viewModel.showMessage("Real-time creator & activity push alerts enabled")
        }
    }

    LaunchedEffect(showSplash, uiState.userProfile.uid) {
        if (!showSplash &&
            uiState.userProfile.uid.isNotBlank() &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotificationPermission &&
            !requestedPushPermissionOnce
        ) {
            requestedPushPermissionOnce = true
            runCatching {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(showSplash, deepLinkVideoId, deepLinkChannelId) {
        if (!showSplash && (!deepLinkVideoId.isNullOrBlank() || !deepLinkChannelId.isNullOrBlank())) {
            if (!deepLinkVideoId.isNullOrBlank()) {
                viewModel.playVideo(deepLinkVideoId)
            } else if (!deepLinkChannelId.isNullOrBlank()) {
                viewModel.openCreatorChannel(deepLinkChannelId)
            }
            onConsumeDeepLinks()
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeMessage()
        }
    }

    LaunchedEffect(uiState.firestoreErrorMessage) {
        val err = uiState.firestoreErrorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar("Cloud sync warning: $err")
        }
    }

    LaunchedEffect(uiState.activeTab) {
        VizmoAnalyticsManager.logScreenView(screenName = uiState.activeTab.name.lowercase())
    }

    LaunchedEffect(uiState.activeVideoId) {
        val video = uiState.activeVideo
        if (video != null) {
            VizmoAnalyticsManager.logVideoPlay(
                videoId = video.id,
                title = video.title,
                category = video.category.label,
                format = video.formatType.name.lowercase()
            )
        }
    }

    LaunchedEffect(uiState.searchQuery, uiState.selectedCategory) {
        if (uiState.isSearchActive && uiState.searchQuery.trim().length >= 2) {
            VizmoAnalyticsManager.logSearch(
                query = uiState.searchQuery,
                category = uiState.selectedCategory.label
            )
        }
    }

    var isPausedForAd by remember { mutableStateOf(false) }
    var isShowingSponsoredShortAd by remember { mutableStateOf(false) }

    val isBlockingBrowseOrModal = uiState.isSearchActive ||
        uiState.isCreateSheetOpen ||
        uiState.isCreateChannelSheetOpen ||
        uiState.isEditProfileSheetOpen ||
        uiState.isExploreSheetOpen ||
        uiState.isMonetizationSetupSheetOpen ||
        uiState.isNotificationsSheetOpen ||
        uiState.selectedCreatorChannel != null ||
        uiState.optionsMenuVideo != null ||
        uiState.activeShortCommentsId != null ||
        uiState.activePostCommentsId != null ||
        uiState.activeLiveBroadcast != null ||
        uiState.editingThumbnailTarget != null ||
        uiState.brandCollabTargetChannel != null ||
        uiState.activeCheckoutRequest != null ||
        uiState.latestPaymentVoucher != null
    val isLongPlayerActive = !showSplash &&
        !isBlockingBrowseOrModal &&
        uiState.activeVideo != null &&
        uiState.isPlayerExpanded
    val isShortsFeedActive = !showSplash &&
        !isBlockingBrowseOrModal &&
        uiState.activeTab == VizmoTab.SHORTS &&
        uiState.activeVideo == null

    // Warm up live AdMob interstitial cache in memory post-splash so the first video play or Shorts scroll
    // triggers smoothly (strictly never displayed on Home/Browse/Profile/Search surfaces).
    LaunchedEffect(showSplash) {
        if (!showSplash) {
            interstitialAdController.preloadForActivePlayback(VizmoAdSurface.LONG_FORMAT_PLAYER)
        }
    }

    // Lazily preload ads ONLY inside active player or active Shorts feed (zero ads on Home/Browse/Profile/Search)
    LaunchedEffect(isLongPlayerActive, isShortsFeedActive) {
        when {
            isLongPlayerActive -> {
                isShowingSponsoredShortAd = false
                interstitialAdController.preloadForActivePlayback(VizmoAdSurface.LONG_FORMAT_PLAYER)
            }
            isShortsFeedActive -> {
                interstitialAdController.preloadForActivePlayback(VizmoAdSurface.SHORTS_VERTICAL_FEED)
                shortsNativeAdController.preloadForShorts(VizmoAdSurface.SHORTS_VERTICAL_FEED)
            }
            else -> {
                isPausedForAd = false
                isShowingSponsoredShortAd = false
            }
        }
    }

    // Trigger pre-roll video interstitial ONLY when opening a YouTube-backed Long-Format stream
    // (ExoPlayer streams natively use Google Media3 IMA SDK ImaAdsLoader inside the player viewport).
    LaunchedEffect(uiState.activeVideoId, isLongPlayerActive) {
        isPausedForAd = false
        val video = uiState.activeVideo
        if (video != null && isLongPlayerActive && !video.youtubeVideoId.isNullOrBlank()) {
            val beneficiary = MonetizationEngine.evaluateRevenueBeneficiary(
                creator = video.channel,
                formatType = video.formatType,
                viewCount = video.viewCount
            )
            interstitialAdController.maybeShowAdForStream(
                activity = activity,
                surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                isPlayerExpanded = true,
                isActivelyPlaying = true,
                formatType = video.formatType,
                viewCount = video.viewCount,
                beneficiary = beneficiary,
                onBeforeAdShown = { isPausedForAd = true },
                onAdImpressionRecorded = { adFormat ->
                    viewModel.recordAdImpressionEvent(
                        videoId = video.id,
                        creator = video.channel,
                        formatType = video.formatType,
                        viewCount = video.viewCount,
                        surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                        adFormat = adFormat
                    )
                },
                onAfterAdDismissed = { isPausedForAd = false }
            )
        }
    }

    var isProfileSubScreenOpen by remember { mutableStateOf(false) }
    var openCreatorStudioTrigger by rememberSaveable { mutableIntStateOf(0) }

    if (!showSplash && uiState.selectedCreatorChannel != null && !uiState.isPlayerExpanded) {
        BackHandler {
            viewModel.closeCreatorChannel()
        }
    } else if (!showSplash && uiState.isSearchActive) {
        BackHandler {
            viewModel.toggleSearch(false)
        }
    } else if (!showSplash && uiState.activeTab != VizmoTab.HOME && !uiState.isPlayerExpanded && !isProfileSubScreenOpen) {
        BackHandler {
            viewModel.selectTab(VizmoTab.HOME)
        }
    }

    val shareContent: (String, String?, Boolean, String?) -> Unit = { title, mediaId, isShort, creatorName ->
        if (!mediaId.isNullOrBlank()) {
            viewModel.recordShare(mediaId, isShort = isShort)
        }
        val (subject, body) = VizmoShareFormatter.buildMediaSharePayload(
            title = title,
            mediaId = mediaId,
            isShort = isShort,
            creatorName = creatorName
        )
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putExtra(Intent.EXTRA_TITLE, subject)
            }
            val chooser = Intent.createChooser(shareIntent, "Share via").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        }.onFailure {
            viewModel.showMessage("Unable to open share sheet on this device.")
        }
    }

    val shareCreatorProfile: (String, String, String?) -> Unit = { channelName, handle, channelId ->
        val (subject, body) = VizmoShareFormatter.buildChannelSharePayload(
            channelName = channelName,
            handle = handle,
            channelId = channelId
        )
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, body)
                putExtra(Intent.EXTRA_TITLE, subject)
            }
            val chooser = Intent.createChooser(shareIntent, "Share channel via").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        }.onFailure {
            viewModel.showMessage("Unable to open share sheet on this device.")
        }
    }

    val shareCommunityPost: (com.example.data.model.CreatorPost) -> Unit = { post ->
        val author = post.creatorName.ifBlank { "Vizmo Creator" }
        val snippet = post.text.trim().take(160).ifBlank { "Shared a photo on Vizmo Community" }
        val body = buildString {
            append("$author on Vizmo Community:\n\"$snippet\"")
            if (!post.imageUrl.isNullOrBlank() && post.imageUrl.startsWith("http")) {
                append("\n${post.imageUrl}")
            }
        }
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "$author · Vizmo Community Post")
                putExtra(Intent.EXTRA_TEXT, body)
            }
            val chooser = Intent.createChooser(shareIntent, "Share post via").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            context.startActivity(chooser)
        }.onFailure {
            viewModel.showMessage("Unable to open share sheet on this device.")
        }
    }

    var isSidebarExpanded by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VizmoBackground)
    ) {
        val layoutMetrics = resolveVizmoLayoutMetrics(
            widthDp = maxWidth.value.toInt(),
            isSidebarExpanded = isSidebarExpanded
        )
        val isExpandedWidth = layoutMetrics.useSidebar
        val selectedCreator = uiState.selectedCreatorChannel
        if (selectedCreator != null) {
            val ownUid = uiState.userProfile.uid.ifBlank { "guest_creator" }
            CreatorChannelScreen(
                channel = selectedCreator,
                timeline = uiState.selectedCreatorTimeline,
                videos = uiState.selectedCreatorVideos,
                shorts = uiState.selectedCreatorShorts,
                posts = uiState.selectedCreatorPosts,
                isSubscribed = uiState.subscribedChannelIds.contains(selectedCreator.id),
                isOwnChannel = selectedCreator.id == ownUid,
                inlinePlayingVideoId = uiState.inlinePlayingVideoId,
                onBack = viewModel::closeCreatorChannel,
                onToggleSubscribe = { viewModel.toggleSubscribe(selectedCreator.id) },
                onEditProfileClick = viewModel::openEditProfileSheet,
                onOpenMonetizationHub = {
                    viewModel.closeCreatorChannel()
                    viewModel.selectTab(VizmoTab.YOU)
                    openCreatorStudioTrigger += 1
                },
                onInlinePlayClick = { viewModel.toggleInlinePlay(it.id) },
                onVideoClick = { viewModel.playVideo(it.id) },
                onShortClick = { shortItem -> viewModel.openShort(shortItem.id) },
                onOptionsClick = { viewModel.openVideoOptions(it.id) },
                onEditThumbnailClick = null,
                onEditSeoClick = null,
                onBoostClick = null,
                onDeleteClick = null,
                onRepostClick = { viewModel.openCreateSheet(CreateMode.UPLOAD_VIDEO) },
                onShareChannel = {
                    shareCreatorProfile(selectedCreator.name, selectedCreator.handle, selectedCreator.id)
                },
                activeMembership = uiState.activeMembershipsByCreatorId[selectedCreator.id],
                onOpenMembershipSheet = { viewModel.openChannelMembershipSheet(selectedCreator.id) },
                onOpenBrandCollabSheet = { viewModel.openBrandCollabSheet(selectedCreator.id) },
                downloadingLiveReplayIds = uiState.downloadingLiveReplayIds,
                downloadedLiveReplayIds = uiState.downloadedLiveReplayIds,
                onDownloadLiveReplayClick = null,
                likedPostIds = uiState.likedPostIds,
                onCreatePostClick = { viewModel.openCreateSheet(CreateMode.CREATE_POST) },
                onPublishQuickTextPost = { text -> viewModel.publishCommunityPost(text, null, emptyList()) },
                onTogglePostLike = viewModel::toggleLikeCommunityPost,
                onOpenPostComments = viewModel::openPostComments,
                onSharePost = shareCommunityPost,
                onDeletePost = viewModel::deleteCommunityPost
            )
        } else {
            val hideChromeForProfileSubScreen = uiState.activeTab == VizmoTab.YOU && isProfileSubScreenOpen
            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpandedWidth && !uiState.isPlayerExpanded && !hideChromeForProfileSubScreen) {
                    VizmoNavigationRail(
                        activeTab = uiState.activeTab,
                        userInitials = uiState.userProfile.avatarInitials,
                        hasSubscriptionUpdates = uiState.subscribedChannels.any { it.hasNewContent },
                        userAvatarPhotoUri = uiState.userProfile.avatarPhotoUri,
                        isExpanded = isSidebarExpanded,
                        isTvMode = layoutMetrics.isTvHighContrast,
                        onToggleExpand = { isSidebarExpanded = !isSidebarExpanded },
                        onTabSelected = { tab ->
                            isProfileSubScreenOpen = false
                            viewModel.selectTab(tab)
                        },
                        modifier = Modifier.zIndex(50f)
                    )
                }
                Scaffold(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = VizmoBackground,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        if (uiState.activeTab != VizmoTab.SHORTS &&
                            uiState.activeTab != VizmoTab.YOU &&
                            !uiState.isPlayerExpanded
                        ) {
                            VizmoTopBar(
                                isSearchActive = uiState.isSearchActive,
                                searchQuery = uiState.searchQuery,
                                unreadNotificationsCount = uiState.unreadNotificationsCount,
                                onSearchToggle = viewModel::toggleSearch,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onNotificationsClick = viewModel::openNotificationsSheet,
                                onCastClick = { viewModel.showMessage("Searching for Vizmo Cast devices nearby...") },
                                onLogoClick = {
                                    viewModel.selectTab(VizmoTab.HOME)
                                    viewModel.selectCategory(VideoCategory.ALL)
                                    viewModel.toggleSearch(false)
                                },
                                showSidebarToggle = isExpandedWidth,
                                isSidebarExpanded = isSidebarExpanded,
                                onToggleSidebar = { isSidebarExpanded = !isSidebarExpanded },
                                maxContentWidth = layoutMetrics.maxContentWidthDp.dp,
                                isTvMode = layoutMetrics.isTvHighContrast,
                                modifier = Modifier.zIndex(50f)
                            )
                        }
                    },
                    bottomBar = {
                        if (!uiState.isPlayerExpanded && !isExpandedWidth && !hideChromeForProfileSubScreen) {
                            androidx.compose.foundation.layout.Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zIndex(50f)
                            ) {
                                if (uiState.activeVideo != null) {
                                    Spacer(modifier = Modifier.height(66.dp))
                                }
                                VizmoBottomBar(
                                    activeTab = uiState.activeTab,
                                    userInitials = uiState.userProfile.avatarInitials,
                                    hasSubscriptionUpdates = uiState.subscribedChannels.any { it.hasNewContent },
                                    userAvatarPhotoUri = uiState.userProfile.avatarPhotoUri,
                                    onTabSelected = { tab ->
                                        isProfileSubScreenOpen = false
                                        viewModel.selectTab(tab)
                                    },
                                    modifier = Modifier.zIndex(50f)
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    val topPadding = innerPadding.calculateTopPadding()
                    val bottomPadding = innerPadding.calculateBottomPadding()
                    val feedBottomSpacing = 16.dp

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (uiState.activeTab == VizmoTab.SHORTS || uiState.activeTab == VizmoTab.YOU) 0.dp else topPadding,
                            bottom = bottomPadding
                        )
                        .clipToBounds()
                        .zIndex(0f)
                ) {
                    val liveOtaState = uiState.liveUpdateState
                    if (liveOtaState.hasFreshLiveUpdate) {
                        LaunchedEffect(liveOtaState.activeConfig.bundleVersion, liveOtaState.lastSyncedAtMillis) {
                            kotlinx.coroutines.delay(5500L)
                            viewModel.dismissLiveUpdateBanner()
                        }
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .zIndex(80f)
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                                .widthIn(max = 560.dp)
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(VizmoTextPrimary.copy(alpha = 0.94f))
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("live_ota_sync_banner"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = liveOtaState.statusMessage.ifBlank {
                                        "Vizmo updated to v${liveOtaState.activeConfig.bundleVersion}"
                                    },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (liveOtaState.activeConfig.releaseNotes.isNotBlank()) {
                                    Text(
                                        text = liveOtaState.activeConfig.releaseNotes,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color.White.copy(alpha = 0.80f)
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "Refresh",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { viewModel.applyLiveAppUpdateNow() }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("live_ota_refresh_button")
                            )
                        }
                    }

                    when (uiState.activeTab) {
                        VizmoTab.HOME, VizmoTab.CREATE -> {
                            HomeScreen(
                                videos = uiState.filteredHomeVideos,
                                shorts = uiState.filteredHomeShorts,
                                matchingChannels = uiState.matchingSearchChannels,
                                relatedSearchVideos = uiState.relatedSearchVideos,
                                relatedSearchShorts = uiState.relatedSearchShorts,
                                subscribedChannelIds = uiState.subscribedChannelIds,
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                selectedCategory = uiState.selectedCategory,
                                isSearchActive = uiState.isSearchActive,
                                searchQuery = uiState.searchQuery,
                                searchSuggestions = uiState.liveSearchSuggestions,
                                isHydratingRemoteFeed = uiState.isHydratingRemoteFeed,
                                inlinePlayingVideoId = uiState.inlinePlayingVideoId,
                                bottomPadding = feedBottomSpacing,
                                onCategorySelected = viewModel::selectCategory,
                                onOpenExplore = viewModel::openExploreSheet,
                                onSuggestionClick = { suggestion ->
                                    viewModel.updateSearchQuery(suggestion)
                                },
                                onInlinePlayClick = { viewModel.toggleInlinePlay(it.id) },
                                onVideoClick = { viewModel.playVideo(it.id) },
                                onChannelClick = { channelId ->
                                    viewModel.openCreatorChannel(channelId)
                                },
                                onOptionsClick = { viewModel.openVideoOptions(it.id) },
                                onShortShelfClick = { shortItem -> viewModel.openShort(shortItem.id) },
                                onResetFilters = {
                                    viewModel.selectCategory(VideoCategory.ALL)
                                    viewModel.toggleSearch(false)
                                },
                                onVideoImpression = { viewModel.recordThumbnailImpression(it.id) },
                                currentUserId = uiState.userProfile.uid.ifBlank { "guest_creator" },
                                onEditVideoThumbnailClick = null,
                                onBoostVideoClick = null,
                                isLoadingMoreVideos = uiState.isLoadingMoreVideos,
                                hasMoreVideos = uiState.hasMoreFeedVideos,
                                onLoadMoreVideos = viewModel::loadNextFeedPage,
                                communityPosts = uiState.filteredCommunityPosts,
                                likedPostIds = uiState.likedPostIds,
                                onCreatePostClick = { viewModel.openCreateSheet(CreateMode.CREATE_POST) },
                                onTogglePostLike = viewModel::toggleLikeCommunityPost,
                                onOpenPostComments = viewModel::openPostComments,
                                onSharePost = shareCommunityPost,
                                onDeletePost = viewModel::deleteCommunityPost
                            )
                        }

                        VizmoTab.SHORTS -> {
                            ShortsScreen(
                                shorts = uiState.shorts,
                                likedShortIds = uiState.likedShortIds,
                                subscribedChannelIds = uiState.subscribedChannelIds,
                                onToggleLike = viewModel::toggleLikeShort,
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                onOpenComments = viewModel::openShortComments,
                                onShareShort = { shareContent(it.title, it.id, true, it.creator.name) },
                                onOpenCreateShort = { viewModel.openCreateSheet(CreateMode.CREATE_SHORT) },
                                onSearchClick = {
                                    viewModel.selectTab(VizmoTab.HOME)
                                    viewModel.toggleSearch(true)
                                },
                                onChannelClick = { channelId ->
                                    viewModel.openCreatorChannel(channelId)
                                },
                                isPausedForAd = isPausedForAd,
                                sponsoredNativeAd = shortsNativeAdController.loadedNativeAd,
                                isShowingSponsoredAd = isShowingSponsoredShortAd,
                                onSponsoredAdImpression = { shortItem ->
                                    viewModel.recordAdImpressionEvent(
                                        videoId = shortItem.id,
                                        creator = shortItem.creator,
                                        formatType = VideoFormatType.SHORTS,
                                        viewCount = shortItem.viewCount,
                                        surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                                        adFormat = VizmoAdFormat.SHORTS_SPONSORED_NATIVE
                                    )
                                },
                                onDismissSponsoredAd = {
                                    isShowingSponsoredShortAd = false
                                    shortsNativeAdController.consumeOrRelease()
                                    if (isShortsFeedActive) {
                                        shortsNativeAdController.preloadForShorts(VizmoAdSurface.SHORTS_VERTICAL_FEED)
                                    }
                                },
                                onShortViewed = { shortItem, scrollCount ->
                                    viewModel.recordShortView(shortItem.id)
                                    if (isShortsFeedActive && !isShowingSponsoredShortAd) {
                                        val beneficiary = MonetizationEngine.evaluateRevenueBeneficiary(
                                            creator = shortItem.creator,
                                            formatType = VideoFormatType.SHORTS,
                                            viewCount = shortItem.viewCount
                                        )
                                        val showedInterstitial = interstitialAdController.maybeShowAdForStream(
                                            activity = activity,
                                            surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                                            isPlayerExpanded = false,
                                            isActivelyPlaying = true,
                                            formatType = VideoFormatType.SHORTS,
                                            viewCount = shortItem.viewCount,
                                            shortsScrollCount = scrollCount,
                                            beneficiary = beneficiary,
                                            onBeforeAdShown = { isPausedForAd = true },
                                            onAdImpressionRecorded = { adFormat ->
                                                viewModel.recordAdImpressionEvent(
                                                    videoId = shortItem.id,
                                                    creator = shortItem.creator,
                                                    formatType = VideoFormatType.SHORTS,
                                                    viewCount = shortItem.viewCount,
                                                    surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                                                    adFormat = adFormat
                                                )
                                            },
                                            onAfterAdDismissed = { isPausedForAd = false }
                                        )
                                        if (!showedInterstitial &&
                                            scrollCount >= 2 &&
                                            scrollCount % 3 == 2 &&
                                            MonetizationEngine.canDisplayAdOnSurface(
                                                surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                                                isPlayerExpanded = true,
                                                isActivelyPlaying = true,
                                                formatType = VideoFormatType.SHORTS,
                                                viewCount = shortItem.viewCount,
                                                shortsScrollCount = scrollCount
                                            )
                                        ) {
                                            isShowingSponsoredShortAd = true
                                        }
                                    }
                                },
                                initialShortId = uiState.selectedShortId,
                                onInitialShortConsumed = viewModel::consumeSelectedShort,
                                currentUserId = uiState.userProfile.uid.ifBlank { "guest_creator" },
                                onBoostShortClick = null,
                                onDeleteShortClick = null,
                                isLoadingMoreShorts = uiState.isLoadingMoreVideos,
                                hasMoreShorts = uiState.hasMoreFeedVideos,
                                onLoadMoreShorts = viewModel::loadNextFeedPage
                            )
                        }

                        VizmoTab.SUBSCRIPTIONS -> {
                            SubscriptionsScreen(
                                subscribedChannels = uiState.subscribedChannels,
                                allChannels = uiState.channels,
                                videos = uiState.subscriptionFeedVideos,
                                selectedChannelId = uiState.selectedSubscriptionChannelId,
                                selectedFilter = uiState.selectedSubscriptionFilter,
                                inlinePlayingVideoId = uiState.inlinePlayingVideoId,
                                bottomPadding = feedBottomSpacing,
                                onChannelSelected = viewModel::selectSubscriptionChannel,
                                onFilterSelected = viewModel::selectSubscriptionFilter,
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                onOpenCreatorChannel = viewModel::openCreatorChannel,
                                onInlinePlayClick = { viewModel.toggleInlinePlay(it.id) },
                                onVideoClick = { viewModel.playVideo(it.id) },
                                onOptionsClick = { viewModel.openVideoOptions(it.id) }
                            )
                        }

                        VizmoTab.YOU -> {
                            YouProfileScreen(
                                userProfile = uiState.userProfile,
                                historyVideos = uiState.historyVideos,
                                watchLaterVideos = uiState.watchLaterVideos,
                                likedVideos = uiState.likedVideos,
                                userUploadedVideos = uiState.userUploadedVideos,
                                userUploadedShorts = uiState.userUploadedShorts,
                                userUploadedTimeline = uiState.userUploadedTimeline,
                                userPosts = uiState.userOwnPosts,
                                likedPostIds = uiState.likedPostIds,
                                subscribedChannels = uiState.subscribedChannels,
                                activeMemberships = uiState.activeMembershipsByCreatorId.values.toList(),
                                appSettings = uiState.appSettings,
                                payoutHistory = uiState.payoutHistory,
                                pendingPayoutRequests = uiState.pendingPayoutRequests,
                                recentRevenueLedger = uiState.recentRevenueLedger,
                                isSubmittingPayoutRequest = uiState.isSubmittingPayoutRequest,
                                bottomPadding = feedBottomSpacing,
                                onVideoClick = { viewModel.playVideo(it.id) },
                                onShortClick = { shortItem -> viewModel.openShort(shortItem.id) },
                                onOptionsClick = { viewModel.openVideoOptions(it.id) },
                                onCreateClick = { viewModel.openCreateSheet(CreateMode.UPLOAD_VIDEO) },
                                onCreateShortClick = { viewModel.openCreateSheet(CreateMode.CREATE_SHORT) },
                                onCreatePostClick = { viewModel.openCreateSheet(CreateMode.CREATE_POST) },
                                onGoLiveClick = { viewModel.openCreateSheet(CreateMode.GO_LIVE) },
                                onPublishQuickTextPost = { text -> viewModel.publishCommunityPost(text, null, emptyList()) },
                                onTogglePostLike = viewModel::toggleLikeCommunityPost,
                                onOpenPostComments = viewModel::openPostComments,
                                onSharePost = shareCommunityPost,
                                onDeletePost = viewModel::deleteCommunityPost,
                                onShowMessage = viewModel::showMessage,
                                onOpenMyChannel = {
                                    val uid = uiState.userProfile.uid
                                    if (uid.isNotBlank()) {
                                        viewModel.openCreatorChannel(uid)
                                    }
                                },
                                onCreateChannelClick = viewModel::openCreateChannelSheet,
                                onEditProfileClick = viewModel::openEditProfileSheet,
                                onOpenSearchClick = {
                                    viewModel.selectTab(VizmoTab.HOME)
                                    viewModel.toggleSearch(true)
                                },
                                onOpenCreatorChannel = viewModel::openCreatorChannel,
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                onOpenMonetizationSetup = viewModel::openMonetizationSetupSheet,
                                onRequestPayout = viewModel::requestCreatorPayout,
                                onUpdateAppSettings = viewModel::updateAppSettings,
                                onClearWatchHistory = viewModel::clearWatchHistory,
                                onSignOutClick = onSignOutClick,
                                onEditThumbnailClick = viewModel::openEditThumbnail,
                                onEditSeoClick = viewModel::openEditVideoSeoSheet,
                                onFixFlaggedClick = viewModel::openFixFlaggedMediaSheet,
                                flaggedOwnerMedia = uiState.flaggedOwnerMedia,
                                onBoostClick = viewModel::openBoostForMedia,
                                onDeleteClick = viewModel::requestDeleteMedia,
                                onShareMyChannel = {
                                    shareCreatorProfile(
                                        uiState.userProfile.name,
                                        uiState.userProfile.handle,
                                        uiState.userProfile.uid
                                    )
                                },
                                incomingBrandCollabs = uiState.incomingBrandCollabs,
                                sentBrandCollabs = uiState.sentBrandCollabs,
                                updatingBrandCollabId = uiState.updatingBrandCollabId,
                                onAcceptBrandCollab = { collabId ->
                                    viewModel.respondToBrandCollab(collabId = collabId, accept = true)
                                },
                                onDeclineBrandCollab = { collabId ->
                                    viewModel.respondToBrandCollab(collabId = collabId, accept = false)
                                },
                                activeOwnerLiveReplays = uiState.activeOwnerLiveReplays,
                                downloadingLiveReplayIds = uiState.downloadingLiveReplayIds,
                                downloadedLiveReplayIds = uiState.downloadedLiveReplayIds,
                                onDownloadLiveReplayClick = viewModel::downloadLiveReplay,
                                supportTicketsCount = uiState.supportTickets.size,
                                openSupportTicketsCount = uiState.openSupportTicketsCount,
                                onOpenSupportClick = viewModel::openSupportSheet,
                                paymentVouchers = uiState.paymentVouchers,
                                onOpenVoucher = viewModel::openPaymentVoucher,
                                isMasterAdmin = uiState.isMasterAdmin,
                                masterPendingAdPayoutCount = uiState.masterAdPayoutQueue.count {
                                    it.status.equals("pending", ignoreCase = true)
                                },
                                masterPendingFanPayoutCount = uiState.masterFanPayoutQueue.count {
                                    it.status.equals("pending", ignoreCase = true)
                                },
                                masterPendingKycCount = uiState.masterPendingKycRequests.size,
                                onOpenMasterPayoutPanel = viewModel::openMasterPayoutSheet,
                                onSubScreenOpenChange = { isOpen -> isProfileSubScreenOpen = isOpen },
                                allCatalogVideos = uiState.videos,
                                allCatalogShorts = uiState.shorts,
                                openCreatorStudioTrigger = openCreatorStudioTrigger,
                                onToggleVideoCommentLike = viewModel::toggleCommentLike,
                                onPublishTaggedCommunityPost = { text, tags ->
                                    viewModel.publishCommunityPost(text, null, tags)
                                }
                            )
                        }
                    }
                }
            }
            }
        }

        // Single persistent Player Overlay (Expanded Watch Screen OR Docked Miniplayer)
        val activeVideo = uiState.activeVideo
        if (activeVideo != null) {
            Box(
                modifier = Modifier
                    .zIndex(if (uiState.isPlayerExpanded) 100f else 40f)
                    .align(
                        if (!uiState.isPlayerExpanded && isExpandedWidth) {
                            Alignment.BottomEnd
                        } else {
                            Alignment.BottomCenter
                        }
                    )
                    .then(
                        if (uiState.isPlayerExpanded) {
                            Modifier.fillMaxSize()
                        } else if (isExpandedWidth) {
                            Modifier
                                .widthIn(max = 440.dp)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(end = 20.dp, bottom = 20.dp)
                        } else {
                            val miniBottomClearance = if (selectedCreator != null) 12.dp else 72.dp
                            Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(bottom = miniBottomClearance)
                        }
                    )
            ) {
                VizmoPlayerOverlay(
                    activeVideo = activeVideo,
                    upNextVideos = uiState.videos,
                    isExpanded = uiState.isPlayerExpanded,
                    isFullscreen = uiState.isPlayerFullscreen,
                    isLiked = uiState.likedVideoIds.contains(activeVideo.id),
                    isDisliked = uiState.dislikedVideoIds.contains(activeVideo.id),
                    isSubscribed = uiState.subscribedChannelIds.contains(activeVideo.channel.id),
                    isSavedWatchLater = uiState.watchLaterIds.contains(activeVideo.id),
                    onMinimize = viewModel::minimizePlayer,
                    onExpand = viewModel::expandPlayer,
                    onClose = viewModel::closePlayer,
                    onToggleFullscreen = viewModel::toggleFullscreen,
                    onToggleLike = { viewModel.toggleLikeVideo(activeVideo.id) },
                    onToggleDislike = { viewModel.toggleDislikeVideo(activeVideo.id) },
                    onToggleSubscribe = { viewModel.toggleSubscribe(activeVideo.channel.id) },
                    onToggleWatchLater = { viewModel.toggleWatchLater(activeVideo.id) },
                    onShareClick = { shareContent(activeVideo.title, activeVideo.id, false, activeVideo.channel.name) },
                    onAddComment = { text -> viewModel.addComment(activeVideo.id, text) },
                    onSelectUpNext = { viewModel.playVideo(it.id) },
                    onOptionsClick = { viewModel.openVideoOptions(it.id) },
                    onChannelClick = { channelId -> viewModel.openCreatorChannel(channelId) },
                    userInitials = uiState.userProfile.avatarInitials,
                    isCloudSynced = uiState.userProfile.uid.isNotBlank() && uiState.userProfile.uid != "guest_creator",
                    isPausedForAd = isPausedForAd,
                    onTriggerMidRollAd = { video ->
                        if (isLongPlayerActive) {
                            val beneficiary = MonetizationEngine.evaluateRevenueBeneficiary(
                                creator = video.channel,
                                formatType = video.formatType,
                                viewCount = video.viewCount
                            )
                            interstitialAdController.maybeShowAdForStream(
                                activity = activity,
                                surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                                isPlayerExpanded = true,
                                isActivelyPlaying = true,
                                formatType = video.formatType,
                                viewCount = video.viewCount,
                                beneficiary = beneficiary,
                                onBeforeAdShown = { isPausedForAd = true },
                                onAdImpressionRecorded = { adFormat ->
                                    viewModel.recordAdImpressionEvent(
                                        videoId = video.id,
                                        creator = video.channel,
                                        formatType = video.formatType,
                                        viewCount = video.viewCount,
                                        surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                                        adFormat = adFormat
                                    )
                                },
                                onAfterAdDismissed = { isPausedForAd = false }
                            )
                        }
                    },
                    onVideoAdImpression = { video, adFormat ->
                        viewModel.recordAdImpressionEvent(
                            videoId = video.id,
                            creator = video.channel,
                            formatType = video.formatType,
                            viewCount = video.viewCount,
                            surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                            adFormat = adFormat
                        )
                    },
                    onWatchTimeTick = { deltaSec -> viewModel.recordWatchProgress(activeVideo.id, deltaSec) },
                    onToggleCommentLike = { commentId -> viewModel.toggleCommentLike(activeVideo.id, commentId) },
                    onDeleteComment = { commentId -> viewModel.deleteComment(activeVideo.id, commentId) },
                    currentUserId = uiState.userProfile.uid,
                    isMasterAdmin = uiState.isMasterAdmin,
                    activeLiveCheers = uiState.activeLiveCheers,
                    latestLiveCheerBanner = uiState.latestLiveCheerBanner?.takeIf { it.videoId == activeVideo.id },
                    activeMembership = uiState.activeMembershipsByCreatorId[activeVideo.channel.id],
                    isOwnChannel = activeVideo.channel.id == uiState.userProfile.uid.ifBlank { "guest_creator" },
                    isPostingComment = uiState.isCheckingCommentSafety,
                    onSignInPrompt = onSignOutClick,
                    onOpenLiveGiftPicker = { viewModel.openLiveGiftPicker(activeVideo.id) },
                    onOpenMembershipSheet = { viewModel.openChannelMembershipSheet(activeVideo.channel.id) },
                    appSettings = uiState.appSettings
                )
            }
        }

        // Modal Bottom Sheets
        if (uiState.isEditProfileSheetOpen) {
            EditProfileBottomSheet(
                userProfile = uiState.userProfile,
                onSaveProfile = viewModel::updateCreatorProfile,
                onDismiss = viewModel::closeEditProfileSheet
            )
        }

        if (uiState.isCreateChannelSheetOpen) {
            CreateChannelBottomSheet(
                initialName = uiState.userProfile.name.takeIf { it != "Vizmo Viewer" }.orEmpty(),
                initialHandle = uiState.userProfile.handle,
                onCreateChannel = viewModel::createCreatorChannel,
                onDismiss = viewModel::closeCreateChannelSheet
            )
        }

        if (uiState.isMonetizationSetupSheetOpen) {
            MonetizationSetupBottomSheet(
                initialSummary = uiState.userProfile.payoutKycSummary,
                isSubmitting = uiState.isSubmittingMonetizationSetup,
                onSubmit = viewModel::submitMonetizationSetup,
                onDismiss = viewModel::closeMonetizationSetupSheet
            )
        }

        if (uiState.isCreateSheetOpen) {
            CreateContentBottomSheet(
                createMode = uiState.createMode,
                onModeChange = viewModel::setCreateMode,
                onDismiss = viewModel::closeCreateSheet,
                onPublishVideo = viewModel::publishUserVideo,
                onPublishShort = viewModel::publishUserShort,
                isRunningSafetyCheck = uiState.isRunningUploadSafetyCheck,
                safetyCheckStatus = uiState.uploadSafetyStatusMessage,
                onPublishPost = viewModel::publishCommunityPost,
                isPublishingPost = uiState.isPublishingPost,
                postUploadProgress = uiState.postUploadProgress,
                postUploadStatusMessage = uiState.postUploadStatusMessage
            )
        }

        if (uiState.isExploreSheetOpen) {
            ExploreBottomSheet(
                selectedCategory = uiState.selectedCategory,
                filteredVideos = uiState.filteredHomeVideos,
                filteredShorts = uiState.filteredHomeShorts,
                onCategorySelected = viewModel::selectCategory,
                onTopicSearchClick = { topic ->
                    viewModel.selectTab(VizmoTab.HOME)
                    viewModel.selectCategory(VideoCategory.ALL)
                    viewModel.toggleSearch(true)
                    viewModel.updateSearchQuery(topic)
                },
                onOpenFullSearch = {
                    viewModel.selectTab(VizmoTab.HOME)
                    viewModel.toggleSearch(true)
                },
                onVideoClick = { video -> viewModel.playVideo(video.id) },
                onShortClick = { shortItem -> viewModel.openShort(shortItem.id) },
                onDismiss = viewModel::closeExploreSheet
            )
        }

        if (uiState.isNotificationsSheetOpen) {
            NotificationsBottomSheet(
                notifications = uiState.notifications,
                hasPushPermission = hasNotificationPermission,
                onRequestPushPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        runCatching {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }.onFailure {
                            viewModel.showMessage("Please enable notifications in Android system settings.")
                        }
                    } else {
                        viewModel.showMessage("Notifications can be enabled in Android system settings.")
                    }
                },
                onNotificationClick = { notification ->
                    viewModel.markNotificationRead(notification.id)
                    val targetVideoId = notification.videoId
                    val targetChannelId = notification.channelId
                    val flaggedItem = if (!targetVideoId.isNullOrBlank()) {
                        uiState.flaggedOwnerMedia.firstOrNull { it.rawMediaId == targetVideoId }
                    } else null
                    when {
                        flaggedItem != null -> {
                            viewModel.closeNotificationsSheet()
                            viewModel.openFixFlaggedMediaSheet(flaggedItem)
                        }
                        !targetVideoId.isNullOrBlank() && uiState.shorts.any { it.id == targetVideoId } -> {
                            viewModel.closeNotificationsSheet()
                            viewModel.openShort(targetVideoId)
                        }
                        !targetVideoId.isNullOrBlank() -> viewModel.playVideo(targetVideoId)
                        !targetChannelId.isNullOrBlank() -> {
                            viewModel.closeNotificationsSheet()
                            viewModel.openCreatorChannel(targetChannelId)
                        }
                        else -> viewModel.closeNotificationsSheet()
                    }
                },
                onMarkAllReadClick = viewModel::markAllNotificationsRead,
                onDeleteNotificationClick = viewModel::deleteNotification,
                onDismiss = viewModel::closeNotificationsSheet
            )
        }

        if (uiState.isSupportSheetOpen) {
            SupportTicketsBottomSheet(
                tickets = uiState.supportTickets,
                isSubmitting = uiState.isSubmittingSupportTicket,
                uploadProgress = uiState.supportUploadProgress,
                uploadStatusMessage = uiState.supportUploadStatusMessage,
                onDismiss = viewModel::closeSupportSheet,
                onSubmitTicket = viewModel::submitSupportTicket,
                onShowMessage = viewModel::showMessage
            )
        }

        val optionsVideo = uiState.optionsMenuVideo
        if (optionsVideo != null) {
            val ownUid = uiState.userProfile.uid.ifBlank { "guest_creator" }
            val isOwnUpload = optionsVideo.isUserUploaded &&
                (optionsVideo.ownerUid == ownUid || optionsVideo.channel.id == ownUid)
            VideoOptionsBottomSheet(
                video = optionsVideo,
                isSavedWatchLater = uiState.watchLaterIds.contains(optionsVideo.id),
                isSubscribed = uiState.subscribedChannelIds.contains(optionsVideo.channel.id),
                isOwnUpload = isOwnUpload,
                onToggleWatchLater = { viewModel.toggleWatchLater(optionsVideo.id) },
                onToggleSubscribe = { viewModel.toggleSubscribe(optionsVideo.channel.id) },
                onShare = { shareContent(optionsVideo.title, optionsVideo.id, false, optionsVideo.channel.name) },
                onDownload = {
                    if (isOwnUpload && optionsVideo.isLiveReplay && !optionsVideo.isLive) {
                        viewModel.downloadLiveReplay(optionsVideo)
                    } else {
                        viewModel.showMessage("Queued \"${optionsVideo.title}\" for offline viewing")
                    }
                },
                onEditSeo = null,
                onFixFlagged = null,
                onDelete = null,
                onDismiss = viewModel::closeVideoOptions
            )
        }

        val activeShort = uiState.activeShortForComments
        if (activeShort != null) {
            ShortCommentsBottomSheet(
                shortItem = activeShort,
                comments = uiState.activeShortComments,
                userInitials = uiState.userProfile.avatarInitials,
                isCloudSynced = uiState.userProfile.uid.isNotBlank() && uiState.userProfile.uid != "guest_creator",
                isPostingComment = uiState.isCheckingCommentSafety,
                onSignInPrompt = onSignOutClick,
                onAddComment = { text -> viewModel.addShortComment(activeShort.id, text) },
                onToggleCommentLike = { commentId -> viewModel.toggleShortCommentLike(activeShort.id, commentId) },
                onDismiss = viewModel::closeShortComments
            )
        }

        val activePost = uiState.activePostForComments
        if (activePost != null) {
            PostCommentsBottomSheet(
                post = activePost,
                comments = uiState.activePostComments,
                onAddComment = { text -> viewModel.addCommunityPostComment(activePost.id, text) },
                onDismiss = viewModel::closePostComments
            )
        }

        val editingThumbnailTarget = uiState.editingThumbnailTarget
        if (editingThumbnailTarget != null) {
            EditThumbnailBottomSheet(
                target = editingThumbnailTarget,
                onSaveThumbnail = viewModel::saveEditedThumbnail,
                onDismiss = viewModel::closeEditThumbnail
            )
        }

        val fixFlaggedTarget = uiState.fixFlaggedMediaTarget
        if (fixFlaggedTarget != null) {
            FixFlaggedMediaBottomSheet(
                target = fixFlaggedTarget,
                isSubmitting = uiState.isSubmittingMediaCorrection,
                onDismiss = viewModel::dismissFixFlaggedMediaSheet,
                onDeleteCleanly = {
                    viewModel.deleteFlaggedMediaCleanly(
                        mediaId = fixFlaggedTarget.mediaId,
                        isShort = fixFlaggedTarget.isShort
                    )
                },
                onSubmitCorrection = { title, desc, tags, replacementUri, replacementFileName, muteAudio, appealNote ->
                    viewModel.submitFlaggedMediaCorrection(
                        mediaId = fixFlaggedTarget.mediaId,
                        isShort = fixFlaggedTarget.isShort,
                        updatedTitle = title,
                        updatedDescription = desc,
                        updatedTags = tags,
                        replacementVideoUri = replacementUri,
                        replacementFileName = replacementFileName,
                        muteOrTrimAudio = muteAudio,
                        appealNote = appealNote
                    )
                }
            )
        }

        val editSeoTarget = uiState.editVideoSeoTarget
        if (editSeoTarget != null) {
            EditVideoSeoBottomSheet(
                target = editSeoTarget,
                isSaving = uiState.isSavingVideoSeo,
                onDismiss = viewModel::dismissEditVideoSeoSheet,
                onSave = { title, desc, tags ->
                    viewModel.saveVideoSeoKeywords(
                        mediaId = editSeoTarget.mediaId,
                        isShort = editSeoTarget.isShort,
                        updatedTitle = title,
                        updatedDescription = desc,
                        updatedTags = tags
                    )
                }
            )
        }

        val activeLiveSession = uiState.activeLiveBroadcast
        if (activeLiveSession != null) {
            LiveBroadcastOverlay(
                session = activeLiveSession,
                onEndBroadcast = { elapsedSeconds, recordedVideoPath, recordedThumbPath ->
                    viewModel.endLiveBroadcast(
                        elapsedSeconds = elapsedSeconds,
                        recordedVideoFilePath = recordedVideoPath,
                        recordedThumbnailFilePath = recordedThumbPath
                    )
                },
                liveComments = uiState.activeLiveComments,
                liveCheers = uiState.activeLiveCheers,
                latestCheerBanner = uiState.latestLiveCheerBanner?.takeIf { it.videoId == activeLiveSession.videoId },
                userInitials = uiState.userProfile.avatarInitials,
                isCloudSynced = uiState.userProfile.uid.isNotBlank() && uiState.userProfile.uid != "guest_creator",
                isPostingComment = uiState.isCheckingCommentSafety,
                onSendLiveComment = { text -> viewModel.addComment(activeLiveSession.videoId, text) },
                onSignInPrompt = onSignOutClick,
                onOpenGiftPicker = { viewModel.openLiveGiftPicker(activeLiveSession.videoId) },
                modifier = Modifier.fillMaxSize()
            )
        }

        val giftPickerVideoId = uiState.giftPickerVideoId
        if (giftPickerVideoId != null) {
            val targetLiveVideo = uiState.giftPickerVideo
            val matchingBroadcast = uiState.activeLiveBroadcast?.takeIf { it.videoId == giftPickerVideoId }
            val hostName = targetLiveVideo?.channel?.name
                ?: matchingBroadcast?.let { uiState.userProfile.name }
                ?: "Vizmo Creator"
            val streamTitle = targetLiveVideo?.title
                ?: matchingBroadcast?.title
                ?: "Live Stream"
            LiveGiftPickerBottomSheet(
                hostName = hostName,
                streamTitle = streamTitle,
                recentCheers = uiState.activeLiveCheers.filter { it.videoId == giftPickerVideoId },
                onSendGift = { gift, msg -> viewModel.initiateLiveCheerCheckout(giftPickerVideoId, gift, msg) },
                onDismiss = viewModel::closeLiveGiftPicker
            )
        }

        val membershipSheetChannel = uiState.membershipSheetChannel
        if (membershipSheetChannel != null) {
            val ownUid = uiState.userProfile.uid.ifBlank { "guest_creator" }
            ChannelMembershipBottomSheet(
                channel = membershipSheetChannel,
                activeMembership = uiState.activeMembershipsByCreatorId[membershipSheetChannel.id],
                isOwnChannel = membershipSheetChannel.id == ownUid,
                onConfirmMembership = { tier ->
                    viewModel.initiateMembershipCheckout(membershipSheetChannel.id, tier)
                },
                onCancelMembership = {
                    viewModel.cancelChannelMembership(membershipSheetChannel.id)
                },
                onDismiss = viewModel::closeChannelMembershipSheet
            )
        }

        val boostTarget = uiState.boostTargetMedia
        if (boostTarget != null) {
            BoostPromoteBottomSheet(
                target = boostTarget,
                isSubmitting = uiState.isSubmittingBoostRequest,
                existingRequestsForMedia = uiState.userBoostRequests.filter { it.videoId == boostTarget.mediaId },
                onSelectPackageForCheckout = { pkg ->
                    viewModel.initiateBoostCheckout(boostTarget, pkg)
                },
                onDismiss = viewModel::closeBoostSheet
            )
        }

        val checkoutRequest = uiState.activeCheckoutRequest
        if (checkoutRequest != null) {
            VizmoPaymentCheckoutSheet(
                request = checkoutRequest,
                isProcessing = uiState.isProcessingCheckout,
                errorMessage = uiState.checkoutErrorMessage,
                onPayNow = { method, methodSummary, upiVpa ->
                    val hostActivity = activity
                    if (hostActivity == null) {
                        viewModel.onAutomatedPaymentFailed("Unable to launch payment sheet on this screen.")
                    } else {
                        viewModel.setCheckoutProcessing(true)
                        VizmoPaymentGatewayManager.startAutomatedCheckout(
                            activity = hostActivity,
                            request = checkoutRequest,
                            method = method,
                            methodSummary = methodSummary,
                            customerName = uiState.userProfile.name,
                            customerEmail = uiState.userProfile.email,
                            upiVpa = upiVpa,
                            onSuccess = { callback ->
                                viewModel.handleAutomatedPaymentSuccess(callback)
                            },
                            onFailure = { err ->
                                viewModel.onAutomatedPaymentFailed(err)
                            }
                        )
                    }
                },
                onDismiss = viewModel::closeCheckoutSheet
            )
        }

        val latestVoucher = uiState.latestPaymentVoucher
        if (latestVoucher != null) {
            DigitalPaymentVoucherDialog(
                voucher = latestVoucher,
                onDismiss = viewModel::dismissPaymentVoucher
            )
        }

        val brandCollabChannel = uiState.brandCollabTargetChannel
        if (brandCollabChannel != null) {
            BrandCollabRequestBottomSheet(
                channel = brandCollabChannel,
                isSubmitting = uiState.isSubmittingBrandCollab,
                onSubmit = { brandName, contactInfo, campaignBrief, offeredBudget ->
                    viewModel.submitBrandCollabRequest(
                        channel = brandCollabChannel,
                        brandName = brandName,
                        contactInfo = contactInfo,
                        campaignBrief = campaignBrief,
                        offeredBudget = offeredBudget
                    )
                },
                onDismiss = viewModel::closeBrandCollabSheet
            )
        }

        val deleteTarget = uiState.deleteTargetMedia
        if (deleteTarget != null) {
            val mediaKind = if (deleteTarget.isShort) "Short" else "video"
            AlertDialog(
                onDismissRequest = {
                    if (!uiState.isDeletingMedia) viewModel.dismissDeleteDialog()
                },
                containerColor = VizmoSurfaceElevated,
                titleContentColor = VizmoTextPrimary,
                textContentColor = VizmoTextSecondary,
                title = {
                    Text(
                        text = "Delete $mediaKind?",
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = "Permanently remove \"${deleteTarget.title}\" from your Vizmo channel and feed? This action cannot be undone."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = viewModel::confirmDeleteMedia,
                        enabled = !uiState.isDeletingMedia,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VizmoLiveRed,
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("confirm_delete_media_button")
                    ) {
                        Text(
                            text = if (uiState.isDeletingMedia) "Deleting..." else "Delete",
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::dismissDeleteDialog,
                        enabled = !uiState.isDeletingMedia,
                        modifier = Modifier.testTag("cancel_delete_media_button")
                    ) {
                        Text(text = "Cancel", color = VizmoTextPrimary)
                    }
                },
                modifier = Modifier.testTag("delete_media_confirm_dialog")
            )
        }

        val uploadAlert = uiState.uploadModerationAlert?.takeUnless { it.isServiceError }
        if (uploadAlert != null) {
            val alertTitle = when {
                uploadAlert.isUnlistedForCorrection && !uploadAlert.strikeLocked ->
                    "Video Unlisted · 48h Correction Window"
                uploadAlert.accountSuspended && uploadAlert.isPostUploadTakedown ->
                    "Video Unlisted · Account Suspended (3/3 Strikes)"
                uploadAlert.accountSuspended ->
                    "Account Suspended (3/3 Strikes)"
                uploadAlert.decisionCode == "copyright_violation" ->
                    "Copyright Warning · Video Unlisted"
                uploadAlert.isPostUploadTakedown ->
                    "Safety Policy Warning · Video Unlisted"
                else ->
                    "Upload Blocked · Safety Violation"
            }
            AlertDialog(
                onDismissRequest = viewModel::dismissUploadModerationAlert,
                containerColor = VizmoSurfaceElevated,
                titleContentColor = VizmoTextPrimary,
                textContentColor = VizmoTextSecondary,
                title = {
                    Text(
                        text = alertTitle,
                        fontWeight = FontWeight.Bold,
                        color = if (uploadAlert.isUnlistedForCorrection && !uploadAlert.strikeLocked) VizmoOrange else VizmoLiveRed
                    )
                },
                text = {
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        if (!uploadAlert.removedMediaTitle.isNullOrBlank()) {
                            Text(
                                text = "Upload: \"${uploadAlert.removedMediaTitle.take(80)}\"",
                                fontWeight = FontWeight.SemiBold,
                                color = VizmoTextPrimary
                            )
                        }
                        Text(
                            text = "Category: ${uploadAlert.violationCategoryLabel}",
                            fontWeight = FontWeight.SemiBold,
                            color = VizmoTextPrimary
                        )
                        if (uploadAlert.isUnlistedForCorrection && !uploadAlert.strikeLocked) {
                            val remaining = com.example.data.VizmoSearchHelper.formatCorrectionTimeRemaining(
                                uploadAlert.correctionDeadlineAtMillis
                            )
                            Text(
                                text = "Time Remaining to Fix: $remaining",
                                color = VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = uploadAlert.reason)
                            Text(
                                text = "Your video is currently Unlisted (hidden from public feed & search) and NO permanent strike has been added yet. Fix, mute/replace, or delete it within 48 hours to restore public visibility with 0 strikes.",
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Text(
                                text = "Enforcement Code: ${uploadAlert.decisionCode}",
                                color = VizmoLiveRed,
                                fontWeight = FontWeight.Bold
                            )
                            Text(text = uploadAlert.reason)
                            Text(
                                text = if (uploadAlert.accountSuspended || uploadAlert.monetizationDisabled) {
                                    "Policy Strikes: ${uploadAlert.strikeCount} / 3 · Your monetization has been disabled and your creator account is now suspended."
                                } else {
                                    "Policy Strikes: ${uploadAlert.strikeCount} / 3 · Reaching 3 strikes will automatically disable monetization and suspend your account."
                                },
                                color = if (uploadAlert.accountSuspended) VizmoLiveRed else VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                },
                confirmButton = {
                    if (uploadAlert.isUnlistedForCorrection && uploadAlert.mediaId.isNotBlank()) {
                        Button(
                            onClick = {
                                viewModel.openFixFlaggedMediaSheet(
                                    mediaId = uploadAlert.mediaId,
                                    isShort = uploadAlert.isShort
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("open_fix_from_moderation_alert_button")
                        ) {
                            Text(text = "Fix / সংশোধন করুন", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = viewModel::dismissUploadModerationAlert,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoLiveRed,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("dismiss_upload_moderation_alert_button")
                        ) {
                            Text(text = "Understood", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = if (uploadAlert.isUnlistedForCorrection && uploadAlert.mediaId.isNotBlank()) {
                    {
                        TextButton(
                            onClick = viewModel::dismissUploadModerationAlert,
                            modifier = Modifier.testTag("later_upload_moderation_alert_button")
                        ) {
                            Text(text = "Later", color = VizmoTextSecondary)
                        }
                    }
                } else null,
                modifier = Modifier.testTag("upload_moderation_alert_dialog")
            )
        }

        val commentWarning = uiState.commentSafetyWarning?.takeUnless { it.isServiceError }
        if (commentWarning != null) {
            var editedCommentDraft by remember(commentWarning.flagId, commentWarning.originalCommentText) {
                mutableStateOf(commentWarning.originalCommentText)
            }
            AlertDialog(
                onDismissRequest = viewModel::dismissCommentSafetyWarning,
                containerColor = VizmoSurfaceElevated,
                titleContentColor = VizmoTextPrimary,
                textContentColor = VizmoTextSecondary,
                title = {
                    Text(
                        text = "Comment Policy Warning",
                        fontWeight = FontWeight.Bold,
                        color = VizmoOrange
                    )
                },
                text = {
                    androidx.compose.foundation.layout.Column(
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Reason: ${commentWarning.categoryLabel}",
                            fontWeight = FontWeight.SemiBold,
                            color = VizmoLiveRed
                        )
                        Text(text = commentWarning.reason)
                        Text(
                            text = "Your comment was blocked before posting publicly. Edit & resubmit a respectful comment or discard it within 24 hours so no strike affects your profile.",
                            color = VizmoTextSecondary
                        )
                        if (commentWarning.mediaId.isNotBlank()) {
                            OutlinedTextField(
                                value = editedCommentDraft,
                                onValueChange = { editedCommentDraft = it.take(1000) },
                                label = { Text("Edit your comment") },
                                minLines = 2,
                                maxLines = 4,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VizmoOrange,
                                    unfocusedBorderColor = VizmoDivider,
                                    focusedLabelColor = VizmoOrange,
                                    unfocusedLabelColor = VizmoTextSecondary,
                                    focusedTextColor = VizmoTextPrimary,
                                    unfocusedTextColor = VizmoTextPrimary,
                                    cursorColor = VizmoOrange
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edit_blocked_comment_input")
                            )
                        }
                    }
                },
                confirmButton = {
                    if (commentWarning.mediaId.isNotBlank()) {
                        Button(
                            onClick = { viewModel.resubmitEditedCommentFromWarning(editedCommentDraft) },
                            enabled = editedCommentDraft.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("resubmit_edited_comment_button")
                        ) {
                            Text(text = "Edit & Resubmit", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = viewModel::dismissCommentSafetyWarning,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoOrange,
                                contentColor = Color.White
                            ),
                            modifier = Modifier.testTag("dismiss_comment_safety_warning_button")
                        ) {
                            Text(text = "OK", fontWeight = FontWeight.Bold)
                        }
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::discardBlockedCommentFromWarning,
                        modifier = Modifier.testTag("discard_blocked_comment_button")
                    ) {
                        Text(text = "Discard (0 Strike)", color = VizmoLiveRed, fontWeight = FontWeight.SemiBold)
                    }
                },
                modifier = Modifier.testTag("comment_safety_warning_dialog")
            )
        }

        if (uiState.isMasterAdmin && uiState.isMasterPayoutSheetOpen) {
            com.example.ui.components.MasterPayoutManagementSheet(
                adPayoutQueue = uiState.masterAdPayoutQueue,
                fanPayoutQueue = uiState.masterFanPayoutQueue,
                pendingKycRequests = uiState.masterPendingKycRequests,
                isBatchDisbursing = uiState.isMasterBatchDisbursing,
                approvingKycUid = uiState.masterApprovingKycUid,
                liveReleaseConfig = uiState.liveUpdateState.activeConfig,
                isPublishingLiveUpdate = uiState.isPublishingLiveUpdate,
                onBatchDisburseStream = viewModel::batchDisburseMasterPayoutStream,
                onApproveKyc = viewModel::approveMasterCreatorKyc,
                onPublishLiveUpdate = viewModel::publishLiveAppRelease,
                onDismiss = viewModel::closeMasterPayoutSheet
            )
        }
    }
}
