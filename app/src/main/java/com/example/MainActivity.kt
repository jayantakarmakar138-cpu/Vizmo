package com.example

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ads.VizmoInterstitialAdController
import com.example.ads.VizmoShortsNativeAdController
import com.example.analytics.VizmoAnalyticsManager
import com.example.auth.VizmoAuthManager
import com.example.auth.VizmoAuthResult
import com.example.data.MonetizationEngine
import com.example.data.VizmoAdFormat
import com.example.data.VizmoAdSurface
import com.example.data.VizmoFirestoreRepository
import com.example.data.model.VideoCategory
import com.example.data.model.VideoFormatType
import com.example.data.model.VizmoTab
import com.example.notifications.VizmoNotificationHelper
import com.example.ui.CreateMode
import com.example.ui.VizmoViewModel
import com.example.ui.components.CreateChannelBottomSheet
import com.example.ui.components.CreateContentBottomSheet
import com.example.ui.components.EditProfileBottomSheet
import com.example.ui.components.ExploreBottomSheet
import com.example.ui.components.MonetizationSetupBottomSheet
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.components.ShortCommentsBottomSheet
import com.example.ui.components.VideoOptionsBottomSheet
import com.example.ui.components.VizmoBottomBar
import com.example.ui.components.VizmoNavigationRail
import com.example.ui.components.VizmoPlayerOverlay
import com.example.ui.components.VizmoTopBar
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreatorChannelScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ShortsScreen
import com.example.ui.screens.SubscriptionsScreen
import com.example.ui.screens.VizmoSplashScreen
import com.example.ui.screens.YouProfileScreen
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var deepLinkVideoId by mutableStateOf<String?>(null)
    private var deepLinkChannelId by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { extractDeepLinks(intent) }
        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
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
        uiState.optionsMenuVideo != null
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

    if (!showSplash && uiState.selectedCreatorChannel != null && !uiState.isPlayerExpanded) {
        BackHandler {
            viewModel.closeCreatorChannel()
        }
    } else if (!showSplash && uiState.isSearchActive) {
        BackHandler {
            viewModel.toggleSearch(false)
        }
    } else if (!showSplash && uiState.activeTab != VizmoTab.HOME && !uiState.isPlayerExpanded) {
        BackHandler {
            viewModel.selectTab(VizmoTab.HOME)
        }
    }

    val shareContent: (String, String?, Boolean) -> Unit = { title, mediaId, isShort ->
        if (!mediaId.isNullOrBlank()) {
            viewModel.recordShare(mediaId, isShort = isShort)
        }
        runCatching {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Watch \"$title\" on Vizmo")
            }
            context.startActivity(Intent.createChooser(shareIntent, "Share via"))
        }.onFailure {
            viewModel.showMessage("Unable to open share sheet on this device.")
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(VizmoBackground)
    ) {
        val isExpandedWidth = maxWidth >= 840.dp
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
                onInlinePlayClick = { viewModel.toggleInlinePlay(it.id) },
                onVideoClick = { viewModel.playVideo(it.id) },
                onShortClick = { shortItem -> viewModel.openShort(shortItem.id) },
                onOptionsClick = { viewModel.openVideoOptions(it.id) }
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpandedWidth && !uiState.isPlayerExpanded) {
                    VizmoNavigationRail(
                        activeTab = uiState.activeTab,
                        userInitials = uiState.userProfile.avatarInitials,
                        hasSubscriptionUpdates = uiState.subscribedChannels.any { it.hasNewContent },
                        onTabSelected = viewModel::selectTab
                    )
                }
                Scaffold(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    containerColor = VizmoBackground,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        if (uiState.activeTab != VizmoTab.SHORTS && !uiState.isPlayerExpanded) {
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
                                }
                            )
                        }
                    },
                    bottomBar = {
                        if (!uiState.isPlayerExpanded && !isExpandedWidth) {
                            androidx.compose.foundation.layout.Column(modifier = Modifier.fillMaxWidth()) {
                                if (uiState.activeVideo != null) {
                                    Spacer(modifier = Modifier.height(63.dp))
                                }
                                VizmoBottomBar(
                                    activeTab = uiState.activeTab,
                                    userInitials = uiState.userProfile.avatarInitials,
                                    hasSubscriptionUpdates = uiState.subscribedChannels.any { it.hasNewContent },
                                    onTabSelected = viewModel::selectTab
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    val topPadding = innerPadding.calculateTopPadding()
                    val bottomPadding = innerPadding.calculateBottomPadding()

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (uiState.activeTab == VizmoTab.SHORTS) 0.dp else topPadding,
                            bottom = if (uiState.activeTab == VizmoTab.SHORTS) bottomPadding else 0.dp
                        )
                ) {
                    when (uiState.activeTab) {
                        VizmoTab.HOME, VizmoTab.CREATE -> {
                            HomeScreen(
                                videos = uiState.filteredHomeVideos,
                                shorts = uiState.filteredHomeShorts,
                                matchingChannels = uiState.matchingSearchChannels,
                                selectedCategory = uiState.selectedCategory,
                                isSearchActive = uiState.isSearchActive,
                                searchQuery = uiState.searchQuery,
                                searchSuggestions = uiState.liveSearchSuggestions,
                                isHydratingRemoteFeed = uiState.isHydratingRemoteFeed,
                                inlinePlayingVideoId = uiState.inlinePlayingVideoId,
                                bottomPadding = bottomPadding,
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
                                onVideoImpression = { viewModel.recordThumbnailImpression(it.id) }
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
                                onShareShort = { shareContent(it.title, it.id, true) },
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
                                onInitialShortConsumed = viewModel::consumeSelectedShort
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
                                bottomPadding = bottomPadding,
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
                                subscribedChannels = uiState.subscribedChannels,
                                payoutHistory = uiState.payoutHistory,
                                pendingPayoutRequests = uiState.pendingPayoutRequests,
                                recentRevenueLedger = uiState.recentRevenueLedger,
                                isSubmittingPayoutRequest = uiState.isSubmittingPayoutRequest,
                                bottomPadding = bottomPadding,
                                onVideoClick = { viewModel.playVideo(it.id) },
                                onShortClick = { shortItem -> viewModel.openShort(shortItem.id) },
                                onOptionsClick = { viewModel.openVideoOptions(it.id) },
                                onCreateClick = { viewModel.openCreateSheet(CreateMode.UPLOAD_VIDEO) },
                                onCreateShortClick = { viewModel.openCreateSheet(CreateMode.CREATE_SHORT) },
                                onShowMessage = viewModel::showMessage,
                                onOpenMyChannel = {
                                    val uid = uiState.userProfile.uid
                                    if (uid.isNotBlank()) {
                                        viewModel.openCreatorChannel(uid)
                                    }
                                },
                                onCreateChannelClick = viewModel::openCreateChannelSheet,
                                onEditProfileClick = viewModel::openEditProfileSheet,
                                onOpenCreatorChannel = viewModel::openCreatorChannel,
                                onToggleSubscribe = viewModel::toggleSubscribe,
                                onOpenMonetizationSetup = viewModel::openMonetizationSetupSheet,
                                onRequestPayout = viewModel::requestCreatorPayout,
                                onSignOutClick = onSignOutClick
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
                            Modifier
                                .widthIn(max = 600.dp)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(bottom = 60.dp)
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
                    onShareClick = { shareContent(activeVideo.title, activeVideo.id, false) },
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
                    onToggleCommentLike = { commentId -> viewModel.toggleCommentLike(activeVideo.id, commentId) }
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
                onPublishShort = viewModel::publishUserShort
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
                    when {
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

        val optionsVideo = uiState.optionsMenuVideo
        if (optionsVideo != null) {
            VideoOptionsBottomSheet(
                video = optionsVideo,
                isSavedWatchLater = uiState.watchLaterIds.contains(optionsVideo.id),
                isSubscribed = uiState.subscribedChannelIds.contains(optionsVideo.channel.id),
                onToggleWatchLater = { viewModel.toggleWatchLater(optionsVideo.id) },
                onToggleSubscribe = { viewModel.toggleSubscribe(optionsVideo.channel.id) },
                onShare = { shareContent(optionsVideo.title, optionsVideo.id, false) },
                onDownload = { viewModel.showMessage("Queued \"${optionsVideo.title}\" for offline viewing") },
                onDismiss = viewModel::closeVideoOptions
            )
        }

        val activeShort = uiState.activeShortForComments
        if (activeShort != null) {
            ShortCommentsBottomSheet(
                shortItem = activeShort,
                onDismiss = viewModel::closeShortComments
            )
        }
    }
}
