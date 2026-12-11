package com.example.ui.components

import androidx.compose.material.icons.outlined.DeleteOutline

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.MediaCodec
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Crop169
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.ima.ImaAdsLoader
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.ads.VizmoAdConfig
import com.example.ads.VizmoBannerAdPlacement
import com.example.data.LiveReplayStorageAndDownloadManager
import com.example.data.MonetizationEngine
import com.example.data.RevenueBeneficiary
import com.example.data.VizmoAdFormat
import com.example.data.VizmoAdSurface
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.LiveCheerEvent
import com.example.data.model.VideoItem
import com.example.data.model.VizmoAppSettings
import com.google.ads.interactivemedia.v3.api.AdEvent
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun VizmoPlayerOverlay(
    activeVideo: VideoItem,
    upNextVideos: List<VideoItem>,
    isExpanded: Boolean,
    isFullscreen: Boolean,
    isLiked: Boolean,
    isDisliked: Boolean,
    isSubscribed: Boolean,
    isSavedWatchLater: Boolean,
    onMinimize: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleDislike: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onToggleWatchLater: () -> Unit,
    onShareClick: () -> Unit,
    onAddComment: (String) -> Unit,
    onSelectUpNext: (VideoItem) -> Unit,
    onOptionsClick: (VideoItem) -> Unit,
    onChannelClick: (String) -> Unit = {},
    userInitials: String = "YO",
    isCloudSynced: Boolean = false,
    isPausedForAd: Boolean = false,
    onTriggerMidRollAd: (VideoItem) -> Unit = {},
    onVideoAdImpression: (VideoItem, VizmoAdFormat) -> Unit = { _, _ -> },
    onWatchTimeTick: (Long) -> Unit = {},
    onToggleCommentLike: (String) -> Unit = {},
    onDeleteComment: (String) -> Unit = {},
    currentUserId: String = "",
    isMasterAdmin: Boolean = false,
    activeLiveCheers: List<LiveCheerEvent> = emptyList(),
    latestLiveCheerBanner: LiveCheerEvent? = null,
    activeMembership: ChannelMembershipRecord? = null,
    isOwnChannel: Boolean = false,
    isPostingComment: Boolean = false,
    onSignInPrompt: () -> Unit = {},
    onOpenLiveGiftPicker: () -> Unit = {},
    onOpenMembershipSheet: () -> Unit = {},
    appSettings: VizmoAppSettings = VizmoAppSettings(),
    modifier: Modifier = Modifier
) {
    val isYouTubeSource = !activeVideo.youtubeVideoId.isNullOrBlank()
    var fallbackVideoId by remember { mutableStateOf<String?>(null) }
    val useFallbackExoPlayer = fallbackVideoId == activeVideo.id
    val useYouTube = isYouTubeSource && !useFallbackExoPlayer
    val isExpiredLiveReplay = activeVideo.isLiveReplay && activeVideo.isExpiredLiveReplay()
    val hasPlayableLiveReplayStream = !activeVideo.isLiveReplay ||
        LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(activeVideo.videoUrl)
    val isUnavailableLiveReplay = activeVideo.isLiveReplay && (isExpiredLiveReplay || !hasPlayableLiveReplayStream)
    val ytController = rememberYouTubePlayerController()
    val coroutineScope = rememberCoroutineScope()
    val watchListState = rememberLazyListState()
    val desktopUpNextListState = rememberLazyListState()
    val commentFocusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    val context = LocalContext.current
    var isPlayingImaAd by remember(activeVideo.id) { mutableStateOf(false) }
    var imaServedForVideo by remember(activeVideo.id) { mutableStateOf(false) }
    var currentPositionSnapshotMs by remember(activeVideo.id) { mutableLongStateOf(0L) }
    val latestVideoState = androidx.compose.runtime.rememberUpdatedState(activeVideo)

    val playerView = remember(context) {
        PlayerView(context).apply {
            useController = false
            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    val adsLoader = remember(context) {
        ImaAdsLoader.Builder(context)
            .setAdEventListener { adEvent ->
                when (adEvent.type) {
                    AdEvent.AdEventType.STARTED -> {
                        isPlayingImaAd = true
                        imaServedForVideo = true
                        val adFormat = if (currentPositionSnapshotMs < 5_000L) {
                            VizmoAdFormat.IMA_PREROLL_VIDEO
                        } else {
                            VizmoAdFormat.IMA_MIDROLL_VIDEO
                        }
                        onVideoAdImpression(latestVideoState.value, adFormat)
                    }
                    AdEvent.AdEventType.COMPLETED,
                    AdEvent.AdEventType.SKIPPED,
                    AdEvent.AdEventType.ALL_ADS_COMPLETED -> {
                        isPlayingImaAd = false
                    }
                    else -> Unit
                }
            }
            .setAdErrorListener { errorEvent ->
                Log.d("VizmoIMA", "IMA video ad deferred: ${errorEvent.error.message}")
                isPlayingImaAd = false
            }
            .build()
    }

    val exoPlayer = remember(context, adsLoader, playerView) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        val mediaSourceFactory = DefaultMediaSourceFactory(context)
            .setLocalAdInsertionComponents({ adsLoader }, playerView)
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .build()
            .apply {
                playWhenReady = false
            }.also { player ->
                adsLoader.setPlayer(player)
                playerView.player = player
            }
    }

    var localIsPlaying by remember { mutableStateOf(true) }
    var localIsBuffering by remember { mutableStateOf(true) }
    var localFirstFrame by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf(false) }
    var localDurationMs by remember { mutableLongStateOf(0L) }
    var localPositionMs by remember { mutableLongStateOf(0L) }
    val configuredDefaultSpeed = remember(appSettings.defaultPlaybackSpeed) {
        parsePlaybackSpeedSetting(appSettings.defaultPlaybackSpeed)
    }
    var playbackSpeed by remember { mutableFloatStateOf(configuredDefaultSpeed) }
    var showPlayerControls by remember { mutableStateOf(true) }
    var codecRecoveryAttempts by remember(activeVideo.id) { mutableIntStateOf(0) }
    var resumePositionMs by remember(activeVideo.id) { mutableLongStateOf(0L) }
    var wasPlayingBeforeStop by remember(activeVideo.id) { mutableStateOf(false) }
    var isLifecycleStopped by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestUseYouTube = androidx.compose.runtime.rememberUpdatedState(useYouTube)
    val latestIsPausedForAd = androidx.compose.runtime.rememberUpdatedState(isPausedForAd)
    val latestAutoplayNext = androidx.compose.runtime.rememberUpdatedState(appSettings.autoplayNextVideo)
    val latestUpNextVideos = androidx.compose.runtime.rememberUpdatedState(upNextVideos)
    val latestOnSelectUpNext = androidx.compose.runtime.rememberUpdatedState(onSelectUpNext)

    LaunchedEffect(configuredDefaultSpeed) {
        playbackSpeed = configuredDefaultSpeed
        if (useYouTube) {
            ytController.setPlaybackRate(configuredDefaultSpeed)
        } else {
            exoPlayer.setPlaybackSpeed(configuredDefaultSpeed)
        }
    }

    LaunchedEffect(isFullscreen, appSettings.zoomToFillScreen) {
        playerView.resizeMode = if (isFullscreen && appSettings.zoomToFillScreen) {
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        } else {
            AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }

    LaunchedEffect(
        exoPlayer,
        appSettings.dataSavingMode,
        appSettings.reduceVideoQualityOnMobile,
        appSettings.mobileVideoQuality,
        appSettings.wifiVideoQuality
    ) {
        val preferDataSaver = appSettings.dataSavingMode ||
            appSettings.reduceVideoQualityOnMobile ||
            appSettings.mobileVideoQuality.contains("Data saver", ignoreCase = true)
        val preferHighQuality = !preferDataSaver &&
            (appSettings.mobileVideoQuality.contains("Higher", ignoreCase = true) ||
                appSettings.wifiVideoQuality.contains("Higher", ignoreCase = true))
        val (maxW, maxH, maxBitrate) = when {
            preferDataSaver -> Triple(854, 480, 1_200_000)
            preferHighQuality -> Triple(1920, 1080, 5_000_000)
            else -> Triple(1280, 720, 2_500_000)
        }
        exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
            .buildUpon()
            .setMaxVideoSize(maxW, maxH)
            .setMaxVideoBitrate(maxBitrate)
            .build()
    }

    DisposableEffect(lifecycleOwner, exoPlayer, playerView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    isLifecycleStopped = true
                    if (!latestUseYouTube.value && exoPlayer.mediaItemCount > 0) {
                        wasPlayingBeforeStop = exoPlayer.playWhenReady || exoPlayer.isPlaying
                        resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                        exoPlayer.stop()
                    }
                    playerView.onPause()
                }
                Lifecycle.Event.ON_START -> {
                    isLifecycleStopped = false
                    playerView.onResume()
                    if (!latestUseYouTube.value &&
                        !latestIsPausedForAd.value &&
                        exoPlayer.mediaItemCount > 0 &&
                        exoPlayer.playbackState == Player.STATE_IDLE
                    ) {
                        if (resumePositionMs > 0L) {
                            exoPlayer.seekTo(resumePositionMs)
                        }
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = wasPlayingBeforeStop
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    DisposableEffect(exoPlayer, adsLoader) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                localIsPlaying = playing
                isPlayingImaAd = exoPlayer.isPlayingAd
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                localIsBuffering = playbackState == Player.STATE_BUFFERING
                isPlayingImaAd = exoPlayer.isPlayingAd
                if (exoPlayer.duration > 0) {
                    localDurationMs = exoPlayer.duration
                }
                if (playbackState == Player.STATE_ENDED &&
                    !exoPlayer.isPlayingAd &&
                    latestAutoplayNext.value
                ) {
                    val currentId = latestVideoState.value.id
                    val nextVideo = latestUpNextVideos.value.firstOrNull { it.id != currentId }
                    if (nextVideo != null) {
                        latestOnSelectUpNext.value(nextVideo)
                    }
                }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                isPlayingImaAd = exoPlayer.isPlayingAd
            }

            override fun onRenderedFirstFrame() {
                localFirstFrame = true
                localIsBuffering = false
                localError = false
                codecRecoveryAttempts = 0
            }

            override fun onPlayerError(error: PlaybackException) {
                val isCodecReclaimed =
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
                        error.cause is MediaCodec.CodecException
                if (isCodecReclaimed && codecRecoveryAttempts < 1 && !latestUseYouTube.value) {
                    codecRecoveryAttempts += 1
                    val savedPos = exoPlayer.currentPosition.coerceAtLeast(resumePositionMs)
                    resumePositionMs = savedPos
                    exoPlayer.stop()
                    if (!isLifecycleStopped && !latestIsPausedForAd.value && exoPlayer.mediaItemCount > 0) {
                        if (savedPos > 0L) exoPlayer.seekTo(savedPos)
                        exoPlayer.prepare()
                        exoPlayer.playWhenReady = true
                    }
                    return
                }
                localIsBuffering = false
                isPlayingImaAd = false
                localError = true
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            playerView.player = null
            adsLoader.setPlayer(null)
            exoPlayer.release()
            adsLoader.release()
        }
    }

    LaunchedEffect(activeVideo.id) {
        fallbackVideoId = null
        playbackSpeed = configuredDefaultSpeed
        showPlayerControls = true
        if (watchListState.firstVisibleItemIndex > 0 || watchListState.firstVisibleItemScrollOffset > 0) {
            runCatching { watchListState.animateScrollToItem(0) }
        }
        if (desktopUpNextListState.firstVisibleItemIndex > 0 || desktopUpNextListState.firstVisibleItemScrollOffset > 0) {
            runCatching { desktopUpNextListState.animateScrollToItem(0) }
        }
    }

    LaunchedEffect(
        activeVideo.id,
        activeVideo.videoUrl,
        activeVideo.isLiveReplay,
        activeVideo.liveReplayExpired,
        useYouTube
    ) {
        // Always stop and reset the previous stream cleanly before loading the newly selected video
        isPlayingImaAd = false
        resumePositionMs = 0L
        localPositionMs = 0L
        currentPositionSnapshotMs = 0L
        localDurationMs = 0L
        localFirstFrame = false
        localError = false

        if (!useYouTube) {
            ytController.stopAndClear()
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.seekTo(0L)

            if (isUnavailableLiveReplay) {
                localIsPlaying = false
                localIsBuffering = false
                return@LaunchedEffect
            }

            // Live Replays MUST play their exact saved recording URL (never fall back to a random demo video).
            val streamUri = when {
                activeVideo.isLiveReplay -> activeVideo.videoUrl
                isYouTubeSource -> activeVideo.fallbackStreamUrl
                activeVideo.videoUrl.isBlank() || activeVideo.videoUrl.startsWith("vizmo://") -> activeVideo.fallbackStreamUrl
                else -> activeVideo.videoUrl
            }
            localIsBuffering = true

            val shouldAttachImaAds = isExpanded &&
                !activeVideo.isLiveReplay &&
                MonetizationEngine.shouldRunAdsOnVideo(activeVideo) &&
                VizmoAdConfig.imaPreMidRollTagUri.isNotBlank()

            val mediaItem = if (shouldAttachImaAds) {
                VizmoAdConfig.initializeImaSdk(context)
                MediaItem.Builder()
                    .setUri(streamUri)
                    .setAdsConfiguration(
                        MediaItem.AdsConfiguration.Builder(Uri.parse(VizmoAdConfig.imaPreMidRollTagUri))
                            .setAdsId("vizmo_long_${activeVideo.id}")
                            .build()
                    )
                    .build()
            } else {
                MediaItem.fromUri(streamUri)
            }

            exoPlayer.setMediaItem(mediaItem)
            exoPlayer.setPlaybackSpeed(playbackSpeed)
            if (!isLifecycleStopped && !isPausedForAd) {
                playerView.onResume()
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }
        } else {
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            localIsPlaying = false
            localIsBuffering = false
            activeVideo.youtubeVideoId?.takeIf { it.isNotBlank() }?.let { ytId ->
                ytController.loadVideo(ytId)
            }
        }
    }

    LaunchedEffect(exoPlayer, activeVideo.id, useYouTube) {
        if (!useYouTube) {
            while (true) {
                isPlayingImaAd = exoPlayer.isPlayingAd
                if (exoPlayer.isPlaying && !exoPlayer.isPlayingAd) {
                    localPositionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
                    currentPositionSnapshotMs = localPositionMs
                    if (exoPlayer.duration > 0L) {
                        localDurationMs = exoPlayer.duration
                    }
                }
                delay(350L)
            }
        }
    }

    val effectiveIsPlaying = if (useYouTube) ytController.isPlaying else localIsPlaying
    val effectiveDurationSec = if (useYouTube) ytController.durationSeconds else (localDurationMs / 1000f)
    val effectiveCurrentSec = if (useYouTube) ytController.currentTimeSeconds else (localPositionMs / 1000f)
    val effectiveProgress = if (effectiveDurationSec > 0f) {
        (effectiveCurrentSec / effectiveDurationSec).coerceIn(0f, 1f)
    } else 0f

    LaunchedEffect(showPlayerControls, effectiveIsPlaying) {
        if (showPlayerControls && effectiveIsPlaying) {
            delay(3500L)
            showPlayerControls = false
        }
    }

    LaunchedEffect(activeVideo.id, useYouTube) {
        if (useYouTube) {
            delay(4500L)
            if (!ytController.isReady || ytController.errorCode != null || (ytController.isVideoLoading && !ytController.isPlaying)) {
                fallbackVideoId = activeVideo.id
            }
        }
    }

    LaunchedEffect(isPausedForAd, isExpanded, useYouTube) {
        if (isPausedForAd) {
            if (!useYouTube && exoPlayer.mediaItemCount > 0) {
                resumePositionMs = exoPlayer.currentPosition.coerceAtLeast(resumePositionMs)
                exoPlayer.stop()
                playerView.onPause()
            } else {
                exoPlayer.stop()
            }
            if (useYouTube) ytController.pause()
        } else if (isExpanded && !isLifecycleStopped) {
            if (useYouTube) {
                ytController.play()
            } else if (exoPlayer.mediaItemCount > 0) {
                playerView.onResume()
                if (exoPlayer.playbackState == Player.STATE_IDLE) {
                    if (resumePositionMs > 0L) exoPlayer.seekTo(resumePositionMs)
                    exoPlayer.prepare()
                }
                exoPlayer.playWhenReady = true
            }
        }
    }

    var midRollTriggeredForVideo by remember(activeVideo.id) { mutableStateOf(false) }
    LaunchedEffect(activeVideo.id, isExpanded, effectiveIsPlaying, isPausedForAd, isPlayingImaAd, effectiveCurrentSec) {
        if (isExpanded &&
            effectiveIsPlaying &&
            !isPausedForAd &&
            !isPlayingImaAd &&
            !imaServedForVideo &&
            !midRollTriggeredForVideo &&
            effectiveCurrentSec >= 25f &&
            MonetizationEngine.shouldRunAdsOnVideo(activeVideo)
        ) {
            midRollTriggeredForVideo = true
            onTriggerMidRollAd(activeVideo)
        }
    }

    LaunchedEffect(activeVideo.id, isExpanded, effectiveIsPlaying, isPausedForAd, isPlayingImaAd) {
        if (isExpanded && effectiveIsPlaying && !isPausedForAd && !isPlayingImaAd) {
            while (true) {
                delay(10_000L)
                onWatchTimeTick(10L)
            }
        }
    }

    if (isExpanded) {
        BackHandler {
            if (isFullscreen) {
                onToggleFullscreen()
            } else {
                onMinimize()
            }
        }
    }

    var isDescriptionExpanded by remember(activeVideo.id) { mutableStateOf(false) }
    var areAllCommentsExpanded by remember(activeVideo.id) { mutableStateOf(false) }
    var commentDraft by remember(activeVideo.id) { mutableStateOf("") }

    val youtubeContent = remember {
        movableContentOf { ytVideoId: String ->
            YouTubeIFramePlayer(
                videoId = ytVideoId,
                controller = ytController,
                autoplay = true,
                loop = false,
                showNativeControls = false,
                onEnded = {
                    if (latestAutoplayNext.value) {
                        val currentId = latestVideoState.value.id
                        val nextVideo = latestUpNextVideos.value.firstOrNull { it.id != currentId }
                        if (nextVideo != null) {
                            latestOnSelectUpNext.value(nextVideo)
                        }
                    }
                },
                onError = { fallbackVideoId = latestVideoState.value.id },
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    // Rotate screen cleanly into 90-degree landscape when entering Long Video fullscreen,
    // and restore portrait + system bars cleanly when exiting fullscreen or closing player.
    DisposableEffect(context, isExpanded, isFullscreen) {
        val activity = context.findVizmoActivity()
        val window = activity?.window
        if (activity != null && window != null) {
            val insetsController = WindowCompat.getInsetsController(window, window.decorView)
            if (isExpanded && isFullscreen) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                insetsController.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insetsController.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                if (activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE ||
                    activity.requestedOrientation == ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                ) {
                    activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                }
                insetsController.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val act = context.findVizmoActivity()
            val win = act?.window
            if (act != null && win != null) {
                act.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                WindowCompat.getInsetsController(win, win.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    var isTheaterMode by remember { mutableStateOf(true) }
    var isCommentFieldFocused by remember { mutableStateOf(false) }

    if (isExpanded) {
        val seekSecondsForKeys = appSettings.doubleTapSeekSeconds.coerceIn(5, 60)
        BoxWithConstraints(
            modifier = modifier
                .fillMaxSize()
                .background(if (isFullscreen) Color.Black else VizmoBackground)
                .then(
                    if (!isFullscreen) {
                        Modifier
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .imePadding()
                    } else {
                        Modifier
                    }
                )
                .onPreviewKeyEvent { keyEvent ->
                    if (keyEvent.type == KeyEventType.KeyDown && !isCommentFieldFocused) {
                        when (keyEvent.key) {
                            Key.Spacebar, Key.K, Key.MediaPlayPause -> {
                                if (!isUnavailableLiveReplay && !isPlayingImaAd) {
                                    showPlayerControls = true
                                    if (useYouTube) {
                                        ytController.togglePlayPause()
                                    } else {
                                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                    }
                                    true
                                } else false
                            }
                            Key.J -> {
                                if (!isUnavailableLiveReplay && !isPlayingImaAd) {
                                    showPlayerControls = true
                                    if (useYouTube) {
                                        val nextSec = (ytController.currentTimeSeconds - seekSecondsForKeys.toFloat()).coerceAtLeast(0f)
                                        ytController.seekTo(nextSec)
                                    } else {
                                        val nextMs = (exoPlayer.currentPosition - seekSecondsForKeys * 1_000L).coerceAtLeast(0L)
                                        exoPlayer.seekTo(nextMs)
                                        localPositionMs = nextMs
                                    }
                                    true
                                } else false
                            }
                            Key.L -> {
                                if (!isUnavailableLiveReplay && !isPlayingImaAd) {
                                    showPlayerControls = true
                                    if (useYouTube) {
                                        val maxSec = ytController.durationSeconds.takeIf { it > 0f } ?: Float.MAX_VALUE
                                        val nextSec = (ytController.currentTimeSeconds + seekSecondsForKeys.toFloat()).coerceAtMost(maxSec)
                                        ytController.seekTo(nextSec)
                                    } else {
                                        val maxDur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                                        val nextMs = (exoPlayer.currentPosition + seekSecondsForKeys * 1_000L).coerceAtMost(maxDur)
                                        exoPlayer.seekTo(nextMs)
                                        localPositionMs = nextMs
                                    }
                                    true
                                } else false
                            }
                            Key.F -> {
                                onToggleFullscreen()
                                true
                            }
                            Key.T -> {
                                isTheaterMode = !isTheaterMode
                                true
                            }
                            Key.Escape, Key.Back -> {
                                if (isFullscreen) {
                                    onToggleFullscreen()
                                } else {
                                    onMinimize()
                                }
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                }
                .testTag("expanded_watch_screen"),
            contentAlignment = Alignment.TopCenter
        ) {
            val playerLayoutMetrics = resolveVizmoLayoutMetrics(
                widthDp = maxWidth.value.toInt(),
                isSidebarExpanded = false
            )
            val supportsTheaterMode = !isFullscreen && playerLayoutMetrics.useTheaterWatchMode
            val isCenteredTheater = supportsTheaterMode && isTheaterMode
            val isTwoPaneDesktop = !isFullscreen && maxWidth >= 900.dp && !isCenteredTheater
            val isMediumTablet = !isFullscreen && maxWidth in 600.dp..899.dp && !isCenteredTheater
            val isTvPlayer = playerLayoutMetrics.isTvHighContrast
            val cappedPlayerHeight = (maxHeight * when {
                isCenteredTheater && isTvPlayer -> 0.66f
                isCenteredTheater -> 0.62f
                isTwoPaneDesktop -> 0.56f
                else -> 0.44f
            }).coerceAtLeast(220.dp)
            val filteredUpNext = remember(upNextVideos, activeVideo.id) {
                upNextVideos.filter { it.id != activeVideo.id }
            }

            Row(
                modifier = when {
                    isCenteredTheater -> Modifier
                        .widthIn(max = if (isTvPlayer) 1600.dp else 1280.dp)
                        .fillMaxSize()
                        .padding(horizontal = if (isTvPlayer) 32.dp else 20.dp, vertical = 10.dp)
                    isTwoPaneDesktop -> Modifier
                        .widthIn(max = 1440.dp)
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                    isMediumTablet -> Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                    else -> Modifier.fillMaxSize()
                },
                horizontalArrangement = Arrangement.spacedBy(if (isTwoPaneDesktop) 20.dp else 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(if (isTwoPaneDesktop) 0.66f else 1f)
                        .fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Top Player Viewport (Unified Vizmo custom Chrome & Tap Shield over YouTube IFrame / ExoPlayer + IMA SDK)
                    Box(
                        modifier = Modifier
                            .then(
                                if (isCenteredTheater) {
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(if (isTvPlayer) 18.dp else 14.dp))
                                        .background(Color(0xFF0A0A0D))
                                } else {
                                    Modifier.fillMaxWidth()
                                }
                            )
                            .then(
                                when {
                                    isFullscreen -> Modifier.fillMaxSize()
                                    isCenteredTheater -> Modifier
                                        .heightIn(max = cappedPlayerHeight)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(if (isTvPlayer) 18.dp else 14.dp))
                                    isTwoPaneDesktop -> Modifier
                                        .heightIn(max = cappedPlayerHeight)
                                        .aspectRatio(16f / 9f)
                                        .clip(RoundedCornerShape(14.dp))
                                    isMediumTablet -> Modifier
                                        .heightIn(max = cappedPlayerHeight)
                                        .aspectRatio(16f / 9f)
                                    else -> Modifier.aspectRatio(16f / 9f)
                                }
                            )
                            .clipToBounds()
                            .background(Color.Black)
                            .then(
                                if (!isPlayingImaAd) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { showPlayerControls = !showPlayerControls }
                                } else {
                                    Modifier
                                }
                            )
                    ) {
                if (useYouTube) {
                    youtubeContent(activeVideo.youtubeVideoId.orEmpty())
                    if (!ytController.isReady || ytController.isVideoLoading) {
                        VideoThumbnailArtwork(video = activeVideo, modifier = Modifier.fillMaxSize())
                        CircularProgressIndicator(
                            color = VizmoOrange,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                                .size(38.dp)
                                .align(Alignment.Center)
                        )
                    }
                } else if (isUnavailableLiveReplay) {
                    VideoThumbnailArtwork(video = activeVideo, modifier = Modifier.fillMaxSize())
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.68f)),
                        contentAlignment = Alignment.Center
                    ) {
                        val isUploadingRecording = !isExpiredLiveReplay &&
                            (activeVideo.videoUrl.startsWith("vizmo://live-stream/") || activeVideo.videoUrl.isBlank())
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .padding(horizontal = 24.dp)
                                .testTag("live_replay_unavailable_notice")
                        ) {
                            if (isUploadingRecording) {
                                CircularProgressIndicator(
                                    color = VizmoOrange,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = when {
                                    isExpiredLiveReplay -> "Live Replay expired after 7 days"
                                    isUploadingRecording -> "Saving Live Replay recording…"
                                    else -> "Live Replay recording unavailable"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = when {
                                    isExpiredLiveReplay -> "The recorded video was removed automatically. All Live gift and revenue records remain safe."
                                    isUploadingRecording -> "Playback will start automatically as soon as the upload finishes."
                                    else -> "This broadcast ended before a playable replay recording was saved."
                                },
                                style = MaterialTheme.typography.bodySmall.copy(color = Color.White.copy(alpha = 0.8f)),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    if (!localFirstFrame && !isPlayingImaAd) {
                        VideoThumbnailArtwork(video = activeVideo, modifier = Modifier.fillMaxSize())
                    }
                    AndroidView(
                        factory = {
                            (playerView.parent as? ViewGroup)?.removeView(playerView)
                            playerView
                        },
                        update = { view -> if (view.player !== exoPlayer) view.player = exoPlayer },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (isPlayingImaAd) {
                        val activeBeneficiary = MonetizationEngine.evaluateRevenueBeneficiary(
                            creator = activeVideo.channel,
                            formatType = activeVideo.formatType,
                            viewCount = activeVideo.viewCount
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .border(1.dp, VizmoOrange.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                .testTag("ima_video_ad_badge")
                        ) {
                            Text(
                                text = if (activeBeneficiary == RevenueBeneficiary.CREATOR_PARTNER) {
                                    "IMA Video Ad · 65/35 Split"
                                } else {
                                    "IMA Video Ad · 100% Platform AdMob"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    } else if (localIsBuffering && !localFirstFrame) {
                        CircularProgressIndicator(
                            color = VizmoOrange,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                                .size(40.dp)
                                .align(Alignment.Center)
                        )
                    } else if (localError) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.78f))
                                .clickable {
                                    val retryUrl = when {
                                        activeVideo.isLiveReplay -> {
                                            activeVideo.videoUrl.takeIf {
                                                LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(it)
                                            }
                                        }
                                        isYouTubeSource -> activeVideo.fallbackStreamUrl
                                        else -> activeVideo.videoUrl
                                    }
                                    if (!retryUrl.isNullOrBlank()) {
                                        localError = false
                                        localIsBuffering = true
                                        exoPlayer.setMediaItem(MediaItem.fromUri(retryUrl))
                                        exoPlayer.prepare()
                                        exoPlayer.playWhenReady = true
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Unable to stream · Tap to retry",
                                style = MaterialTheme.typography.labelLarge.copy(color = VizmoOrange)
                            )
                        }
                    }
                }

                // Unified Vizmo Player Controls Overlay (hidden automatically while IMA renders native video ad UI)
                androidx.compose.animation.AnimatedVisibility(
                    visible = !isPlayingImaAd && (showPlayerControls || !effectiveIsPlaying || isUnavailableLiveReplay),
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f))
                    ) {
                        // Top bar: Minimize, LIVE badge, Speed pill
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.TopCenter)
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = if (isFullscreen) onToggleFullscreen else onMinimize,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .vizmoFocusHighlight(
                                        shape = CircleShape,
                                        isTvMode = isTvPlayer,
                                        onActivate = if (isFullscreen) onToggleFullscreen else onMinimize
                                    )
                                    .testTag("player_minimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowDown,
                                    contentDescription = "Minimize player",
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (activeVideo.isLive) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(VizmoLiveRed)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "LIVE",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                } else if (activeVideo.isLiveReplay) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(VizmoOrange)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = if (isExpiredLiveReplay) "REPLAY EXPIRED" else "LIVE REPLAY",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                                if (!isUnavailableLiveReplay) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable {
                                                val speeds = listOf(1.0f, 1.25f, 1.5f, 2.0f)
                                                val nextIdx = (speeds.indexOf(playbackSpeed) + 1) % speeds.size
                                                playbackSpeed = speeds[nextIdx]
                                                if (useYouTube) {
                                                    ytController.setPlaybackRate(playbackSpeed)
                                                } else {
                                                    exoPlayer.setPlaybackSpeed(playbackSpeed)
                                                }
                                            }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = "${playbackSpeed}x",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = VizmoOrange,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        // Center controls: Replay, Play/Pause, Forward (honors user seek preference)
                        if (!isUnavailableLiveReplay) {
                        val seekSeconds = appSettings.doubleTapSeekSeconds.coerceIn(5, 60)
                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(28.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (useYouTube) {
                                        val nextSec = (ytController.currentTimeSeconds - seekSeconds.toFloat()).coerceAtLeast(0f)
                                        ytController.seekTo(nextSec)
                                    } else {
                                        val nextMs = (exoPlayer.currentPosition - seekSeconds * 1_000L).coerceAtLeast(0L)
                                        exoPlayer.seekTo(nextMs)
                                        localPositionMs = nextMs
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .vizmoFocusHighlight(
                                        shape = CircleShape,
                                        isTvMode = isTvPlayer,
                                        onActivate = {
                                            if (useYouTube) {
                                                val nextSec = (ytController.currentTimeSeconds - seekSeconds.toFloat()).coerceAtLeast(0f)
                                                ytController.seekTo(nextSec)
                                            } else {
                                                val nextMs = (exoPlayer.currentPosition - seekSeconds * 1_000L).coerceAtLeast(0L)
                                                exoPlayer.seekTo(nextMs)
                                                localPositionMs = nextMs
                                            }
                                        }
                                    )
                                    .testTag("player_rewind_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Replay10,
                                    contentDescription = "Rewind $seekSeconds seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .vizmoFocusHighlight(
                                        shape = CircleShape,
                                        isTvMode = isTvPlayer,
                                        onActivate = {
                                            if (useYouTube) {
                                                ytController.togglePlayPause()
                                            } else {
                                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                            }
                                        }
                                    )
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .clickable {
                                        if (useYouTube) {
                                            ytController.togglePlayPause()
                                        } else {
                                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                        }
                                    }
                                    .testTag("player_play_pause"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (effectiveIsPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (effectiveIsPlaying) "Pause" else "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (useYouTube) {
                                        val maxSec = ytController.durationSeconds.takeIf { it > 0f } ?: Float.MAX_VALUE
                                        val nextSec = (ytController.currentTimeSeconds + seekSeconds.toFloat()).coerceAtMost(maxSec)
                                        ytController.seekTo(nextSec)
                                    } else {
                                        val maxDur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                                        val nextMs = (exoPlayer.currentPosition + seekSeconds * 1_000L).coerceAtMost(maxDur)
                                        exoPlayer.seekTo(nextMs)
                                        localPositionMs = nextMs
                                    }
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .vizmoFocusHighlight(
                                        shape = CircleShape,
                                        isTvMode = isTvPlayer,
                                        onActivate = {
                                            if (useYouTube) {
                                                val maxSec = ytController.durationSeconds.takeIf { it > 0f } ?: Float.MAX_VALUE
                                                val nextSec = (ytController.currentTimeSeconds + seekSeconds.toFloat()).coerceAtMost(maxSec)
                                                ytController.seekTo(nextSec)
                                            } else {
                                                val maxDur = exoPlayer.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
                                                val nextMs = (exoPlayer.currentPosition + seekSeconds * 1_000L).coerceAtMost(maxDur)
                                                exoPlayer.seekTo(nextMs)
                                                localPositionMs = nextMs
                                            }
                                        }
                                    )
                                    .testTag("player_forward_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Forward10,
                                    contentDescription = "Forward $seekSeconds seconds",
                                    tint = Color.White,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        }

                        // Bottom bar: Time + Theater Mode (Desktop/TV) + Fullscreen + Orange Scrub Slider
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 10.dp, vertical = 2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val currentMs = (effectiveCurrentSec * 1000f).toLong()
                                val totalText = if (effectiveDurationSec > 0f) {
                                    formatTimeMs((effectiveDurationSec * 1000f).toLong())
                                } else {
                                    activeVideo.durationLabel
                                }
                                Text(
                                    text = "${formatTimeMs(currentMs)} / $totalText",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (supportsTheaterMode) {
                                        IconButton(
                                            onClick = { isTheaterMode = !isTheaterMode },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .vizmoFocusHighlight(
                                                    shape = CircleShape,
                                                    isTvMode = isTvPlayer,
                                                    onActivate = { isTheaterMode = !isTheaterMode }
                                                )
                                                .testTag("player_theater_mode_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Crop169,
                                                contentDescription = if (isTheaterMode) "Exit theater mode" else "Enter theater mode",
                                                tint = if (isTheaterMode) VizmoOrange else Color.White
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onToggleFullscreen,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .vizmoFocusHighlight(
                                                shape = CircleShape,
                                                isTvMode = isTvPlayer,
                                                onActivate = onToggleFullscreen
                                            )
                                            .testTag("player_fullscreen_button")
                                    ) {
                                        Icon(
                                            imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                            contentDescription = "Toggle fullscreen",
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                            if (effectiveDurationSec > 0f) {
                                Slider(
                                    value = effectiveCurrentSec.coerceIn(0f, effectiveDurationSec),
                                    onValueChange = { targetSec ->
                                        if (useYouTube) {
                                            ytController.seekTo(targetSec)
                                        } else {
                                            val ms = (targetSec * 1000f).toLong()
                                            exoPlayer.seekTo(ms)
                                            localPositionMs = ms
                                        }
                                    },
                                    valueRange = 0f..effectiveDurationSec,
                                    colors = SliderDefaults.colors(
                                        thumbColor = VizmoOrange,
                                        activeTrackColor = VizmoOrange,
                                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                )
                            }
                        }
                    }
                }
                if (activeVideo.isLive && latestLiveCheerBanner != null) {
                    LiveCheerBannerOverlay(
                        cheer = latestLiveCheerBanner,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 12.dp, top = 46.dp, end = 12.dp)
                    )
                }
            }

            if (!isFullscreen) {
                LazyColumn(
                    state = watchListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    item(key = "watch_meta") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isDescriptionExpanded = !isDescriptionExpanded }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = activeVideo.title,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    color = VizmoTextPrimary,
                                    fontSize = 18.sp,
                                    lineHeight = 24.sp
                                )
                            )
                            if (activeVideo.isPaidPartnership) {
                                Spacer(modifier = Modifier.height(6.dp))
                                PaidPartnershipBadge(
                                    sponsorBrandName = activeVideo.sponsorBrandName,
                                    compact = false,
                                    onDarkSurface = false
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            val categoryDisplay = activeVideo.uploadCategoryLabel ?: activeVideo.category.label
                            Text(
                                text = "${activeVideo.viewsCountLabel} · ${activeVideo.timeAgoLabel} · $categoryDisplay  ${if (isDescriptionExpanded) "less" else "...more"}",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = VizmoTextSecondary,
                                    fontSize = 12.5.sp
                                )
                            )
                            if (!activeVideo.location.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.LocationOn,
                                        contentDescription = "Location",
                                        tint = VizmoOrange,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = activeVideo.location,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = VizmoOrange,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                            }
                            if (isDescriptionExpanded) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VizmoSurfaceElevated)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = activeVideo.description,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = VizmoTextPrimary
                                        )
                                    )
                                    if (activeVideo.keywords.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(10.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            activeVideo.keywords.take(10).forEach { tag ->
                                                Box(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(VizmoChipSurface)
                                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = "#$tag",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = VizmoOrange
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "watch_channel") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clickable { onChannelClick(activeVideo.channel.id) }
                                    .testTag("player_channel_header")
                            ) {
                                ChannelAvatar(channel = activeVideo.channel, size = 42.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = activeVideo.channel.name,
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = VizmoTextPrimary,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (activeVideo.channel.isVerified) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "Verified channel",
                                                tint = VizmoOrange,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = activeVideo.channel.subscriberCountLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = VizmoTextSecondary,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = Modifier.testTag("player_subscriber_count")
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!isOwnChannel) {
                                    val isMember = activeMembership?.isActive == true
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(22.dp))
                                            .background(
                                                if (isMember) VizmoOrange.copy(alpha = 0.2f) else VizmoChipSurface
                                            )
                                            .border(
                                                width = 1.dp,
                                                color = if (isMember) VizmoOrange else VizmoOrange.copy(alpha = 0.55f),
                                                shape = RoundedCornerShape(22.dp)
                                            )
                                            .clickable(onClick = onOpenMembershipSheet)
                                            .padding(horizontal = 11.dp, vertical = 10.dp)
                                            .testTag("player_join_membership_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.WorkspacePremium,
                                            contentDescription = "Channel Membership",
                                            tint = VizmoOrange,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (isMember) activeMembership?.tier?.badgeLabel ?: "Member" else "Join",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                color = if (isMember) VizmoOrange else VizmoTextPrimary,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (!isOwnChannel) {
                                    SubscribeControlButton(
                                        isSubscribed = isSubscribed,
                                        channelName = activeVideo.channel.name,
                                        onToggleSubscribe = onToggleSubscribe,
                                        style = SubscribeButtonStyle.PLAYER_ORANGE,
                                        testTagPrefix = "player_subscribe_button"
                                    )
                                }
                            }
                        }
                    }

                    item(key = "watch_actions") {
                        val totalCommentsCount = maxOf(activeVideo.comments.size, activeVideo.remoteCommentsCount)
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                Row(
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(VizmoChipSurface)
                                        .then(
                                            if (isLiked || isDisliked) {
                                                Modifier.border(
                                                    width = 1.dp,
                                                    color = VizmoOrange.copy(alpha = 0.55f),
                                                    shape = RoundedCornerShape(20.dp)
                                                )
                                            } else Modifier
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable(onClick = onToggleLike)
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                            .testTag("player_like_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                            contentDescription = "Like video",
                                            tint = if (isLiked) VizmoOrange else VizmoTextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = formatCompactCount(activeVideo.baseLikesCount),
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                color = if (isLiked) VizmoOrange else VizmoTextPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(22.dp)
                                            .background(VizmoDivider)
                                    )
                                    Row(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable(onClick = onToggleDislike)
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                            .testTag("player_dislike_button"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isDisliked) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                                            contentDescription = "Dislike video",
                                            tint = if (isDisliked) VizmoOrange else VizmoTextPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        if (activeVideo.dislikesCount > 0) {
                                            Text(
                                                text = formatCompactCount(activeVideo.dislikesCount),
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    color = if (isDisliked) VizmoOrange else VizmoTextPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            if (activeVideo.isLive) {
                                item {
                                    WatchActionPill(
                                        icon = Icons.Filled.CardGiftcard,
                                        label = if (activeLiveCheers.isEmpty()) "Cheer" else "Cheer (${activeLiveCheers.size})",
                                        isActive = true,
                                        onClick = onOpenLiveGiftPicker,
                                        modifier = Modifier.testTag("player_live_cheer_button")
                                    )
                                }
                            }
                            item {
                                WatchActionPill(
                                    icon = Icons.Filled.Comment,
                                    label = when {
                                        activeVideo.isLive -> if (totalCommentsCount > 0) "Live Chat (${formatCompactCount(totalCommentsCount)})" else "Live Chat"
                                        totalCommentsCount > 0 -> formatCompactCount(totalCommentsCount)
                                        else -> "Comments"
                                    },
                                    isActive = activeVideo.isLive,
                                    onClick = {
                                        coroutineScope.launch {
                                            val targetIdx = 3 +
                                                (if (activeVideo.isLive) 1 else 0) +
                                                (if (isExpanded && MonetizationEngine.shouldRunAdsOnVideo(activeVideo)) 1 else 0)
                                            runCatching {
                                                watchListState.animateScrollToItem(targetIdx)
                                            }
                                            if (isCloudSynced) {
                                                delay(150L)
                                                runCatching { commentFocusRequester.requestFocus() }
                                            }
                                        }
                                    },
                                    modifier = Modifier.testTag("player_comments_button")
                                )
                            }
                            item {
                                WatchActionPill(
                                    icon = Icons.Filled.Share,
                                    label = "Share",
                                    isActive = false,
                                    onClick = onShareClick,
                                    modifier = Modifier.testTag("player_share_button")
                                )
                            }
                            item {
                                WatchActionPill(
                                    icon = if (isSavedWatchLater) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    label = if (isSavedWatchLater) "Saved" else "Save",
                                    isActive = isSavedWatchLater,
                                    onClick = onToggleWatchLater,
                                    modifier = Modifier.testTag("player_save_button")
                                )
                            }
                        }
                    }

                    if (activeVideo.isLive) {
                        item(key = "watch_live_cheers_strip") {
                            LiveCheersStrip(
                                cheers = activeLiveCheers,
                                onOpenGiftPicker = onOpenLiveGiftPicker
                            )
                        }
                    }

                    val beneficiary = MonetizationEngine.evaluateRevenueBeneficiary(
                        creator = activeVideo.channel,
                        formatType = activeVideo.formatType,
                        viewCount = activeVideo.viewCount
                    )
                    if (isExpanded && MonetizationEngine.shouldRunAdsOnVideo(activeVideo)) {
                        item(key = "watch_admob_banner") {
                            VizmoBannerAdPlacement(
                                surface = VizmoAdSurface.LONG_FORMAT_PLAYER,
                                beneficiary = beneficiary,
                                viewThresholdLabel = if (activeVideo.formatType == com.example.data.model.VideoFormatType.SHORTS) {
                                    "Shorts >= 500 views"
                                } else {
                                    "Long-format >= 200 views"
                                },
                                formatLabel = activeVideo.formatType.label,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                            )
                        }
                    }

                    item(key = "watch_comments") {
                        val totalCommentsCount = maxOf(activeVideo.comments.size, activeVideo.remoteCommentsCount)
                        val defaultVisibleLimit = if (activeVideo.isLive) 12 else 5
                        val canSubmitComment = commentDraft.isNotBlank() && !isPostingComment
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(VizmoSurfaceElevated)
                                .border(
                                    width = if (activeVideo.isLive) 1.dp else 0.5.dp,
                                    color = if (activeVideo.isLive) VizmoLiveRed.copy(alpha = 0.32f) else VizmoDivider,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .padding(14.dp)
                                .testTag("player_comments_section")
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
                                    if (activeVideo.isLive) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(VizmoLiveRed)
                                        )
                                    }
                                    Text(
                                        text = if (activeVideo.isLive) {
                                            "Live Chat · $totalCommentsCount"
                                        } else {
                                            "Comments · $totalCommentsCount"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    if (isCloudSynced) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(
                                                    if (activeVideo.isLive) VizmoLiveRed.copy(alpha = 0.14f)
                                                    else VizmoOrange.copy(alpha = 0.16f)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = if (activeVideo.isLive) "LIVE" else "Live",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = if (activeVideo.isLive) VizmoLiveRed else VizmoOrange,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                                if (activeVideo.comments.size > defaultVisibleLimit) {
                                    Text(
                                        text = if (areAllCommentsExpanded) "Show less" else "View all",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = VizmoOrange,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier
                                            .clickable { areAllCommentsExpanded = !areAllCommentsExpanded }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            if (!isCloudSynced) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(VizmoSurface)
                                        .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (activeVideo.isLive) {
                                            "Sign in to send live chat messages"
                                        } else {
                                            "Sign in with Google to add a comment"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = VizmoTextSecondary,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(
                                        onClick = onSignInPrompt,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = VizmoOrange,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(18.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("player_comment_signin_button")
                                    ) {
                                        Text(
                                            text = "Sign in",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(22.dp))
                                        .background(VizmoSurface)
                                        .border(
                                            width = 1.dp,
                                            color = if (commentDraft.isNotBlank()) VizmoOrange.copy(alpha = 0.75f) else VizmoDivider,
                                            shape = RoundedCornerShape(22.dp)
                                        )
                                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(VizmoOrange),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = userInitials.take(2).uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 38.dp),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        if (commentDraft.isEmpty()) {
                                            Text(
                                                text = if (activeVideo.isLive) {
                                                    "Say something in live chat..."
                                                } else {
                                                    "Add a comment..."
                                                },
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = VizmoTextSecondary
                                            )
                                        }
                                        BasicTextField(
                                            value = commentDraft,
                                            onValueChange = { commentDraft = it.take(1000) },
                                            enabled = !isPostingComment,
                                            maxLines = 4,
                                            cursorBrush = SolidColor(VizmoOrange),
                                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                color = VizmoTextPrimary
                                            ),
                                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                            keyboardActions = KeyboardActions(
                                                onSend = {
                                                    if (canSubmitComment) {
                                                        val toSend = commentDraft.trim()
                                                        commentDraft = ""
                                                        onAddComment(toSend)
                                                    }
                                                }
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .focusRequester(commentFocusRequester)
                                                .onFocusChanged { isCommentFieldFocused = it.isFocused }
                                                .testTag("player_comment_input")
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (canSubmitComment) {
                                                val toSend = commentDraft.trim()
                                                commentDraft = ""
                                                onAddComment(toSend)
                                            }
                                        },
                                        enabled = canSubmitComment,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("player_comment_send")
                                    ) {
                                        if (isPostingComment) {
                                            CircularProgressIndicator(
                                                color = VizmoOrange,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = if (activeVideo.isLive) "Send live chat message" else "Post comment",
                                                tint = if (commentDraft.isNotBlank()) VizmoOrange else VizmoTextSecondary.copy(alpha = 0.5f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            if (activeVideo.comments.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                val visibleComments = if (areAllCommentsExpanded) {
                                    activeVideo.comments
                                } else {
                                    activeVideo.comments.take(defaultVisibleLimit)
                                }
                                visibleComments.forEach { comment ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(Color(comment.authorColorHex)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = comment.authorInitials.take(2).uppercase(),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = comment.authorName,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        color = VizmoTextPrimary,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                Text(
                                                    text = "· ${comment.timeAgo}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VizmoTextSecondary,
                                                    maxLines = 1
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = comment.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = VizmoTextPrimary
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            val canDeleteComment = isMasterAdmin ||
                                                (currentUserId.isNotBlank() && comment.userId == currentUserId)
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { onToggleCommentLike(comment.id) }
                                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                                        .testTag("comment_like_${comment.id}"),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (comment.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                                        contentDescription = "Like comment",
                                                        tint = if (comment.isLiked) VizmoOrange else VizmoTextSecondary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Text(
                                                        text = formatCompactCount(comment.likesCount),
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            color = if (comment.isLiked) VizmoOrange else VizmoTextSecondary,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    )
                                                }
                                                if (canDeleteComment) {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(12.dp))
                                                            .clickable { onDeleteComment(comment.id) }
                                                            .padding(vertical = 4.dp, horizontal = 6.dp)
                                                            .testTag("comment_delete_${comment.id}"),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.DeleteOutline,
                                                            contentDescription = "Delete your comment",
                                                            tint = VizmoTextSecondary,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = "Delete",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                color = VizmoTextSecondary,
                                                                fontWeight = FontWeight.Medium
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (activeVideo.isLive) {
                                        "Live chat is open — be the first to say hello!"
                                    } else {
                                        "Be the first to share your thoughts!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VizmoTextSecondary
                                )
                            }
                        }
                    }

                    if (!isTwoPaneDesktop) {
                        item(key = "up_next_header") {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = VizmoDivider,
                                modifier = Modifier.padding(top = 14.dp)
                            )
                            Text(
                                text = "Up next",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }

                        items(
                            items = filteredUpNext,
                            key = { "upnext_${it.id}" }
                        ) { nextVideo ->
                            VideoCard(
                                video = nextVideo,
                                onInlinePlayClick = {
                                    focusManager.clearFocus()
                                    onSelectUpNext(nextVideo)
                                },
                                onVideoClick = {
                                    focusManager.clearFocus()
                                    onSelectUpNext(nextVideo)
                                },
                                onChannelClick = { onChannelClick(nextVideo.channel.id) },
                                onOptionsClick = { onOptionsClick(nextVideo) },
                                isUpNextCard = true
                            )
                        }
                    }
                }
            }
                }

                if (isTwoPaneDesktop) {
                    LazyColumn(
                        state = desktopUpNextListState,
                        modifier = Modifier
                            .weight(0.34f)
                            .widthIn(min = 290.dp, max = 420.dp)
                            .fillMaxHeight()
                            .testTag("desktop_up_next_pane"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "desktop_up_next_header") {
                            Text(
                                text = "Up next",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                        }
                        items(
                            items = filteredUpNext,
                            key = { "desktop_upnext_${it.id}" }
                        ) { nextVideo ->
                            VideoCard(
                                video = nextVideo,
                                onInlinePlayClick = {
                                    focusManager.clearFocus()
                                    onSelectUpNext(nextVideo)
                                },
                                onVideoClick = {
                                    focusManager.clearFocus()
                                    onSelectUpNext(nextVideo)
                                },
                                onChannelClick = { onChannelClick(nextVideo.channel.id) },
                                onOptionsClick = { onOptionsClick(nextVideo) },
                                isGridCard = true,
                                isUpNextCard = true
                            )
                        }
                    }
                }
            }
        }
    } else {
        // Docked Miniplayer Bar (keeps YouTube WebView / ExoPlayer alive underneath seamlessly!)
        Box(modifier = modifier.fillMaxWidth()) {
            // Keep underlying 1x1 live WebView attached when minimized so audio keeps streaming seamlessly
            if (useYouTube) {
                Box(modifier = Modifier.size(1.dp)) {
                    youtubeContent(activeVideo.youtubeVideoId.orEmpty())
                }
            }
            DockedMiniPlayerBar(
                video = activeVideo,
                isPlaying = effectiveIsPlaying,
                progress = effectiveProgress,
                onExpand = onExpand,
                onPlayPause = {
                    if (useYouTube) {
                        ytController.togglePlayPause()
                    } else {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    }
                },
                onClose = onClose
            )
        }
    }
}

@Composable
private fun DockedMiniPlayerBar(
    video: VideoItem,
    isPlaying: Boolean,
    progress: Float,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 12.dp, bottomEnd = 12.dp))
            .border(0.75.dp, VizmoDivider, RoundedCornerShape(12.dp))
            .background(VizmoSurfaceElevated)
            .clickable(onClick = onExpand)
            .testTag("mini_player_bar")
    ) {
        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp),
            color = VizmoOrange,
            trackColor = VizmoDivider
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(106.dp)
                    .height(60.dp)
            ) {
                VideoThumbnailArtwork(video = video, modifier = Modifier.fillMaxSize())
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontSize = 13.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
            IconButton(
                onClick = onPlayPause,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_player_play_pause")
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = VizmoTextPrimary
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("mini_player_close")
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close player",
                    tint = VizmoTextSecondary
                )
            }
        }
    }
}

@Composable
private fun WatchActionPill(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(40.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .background(VizmoChipSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (isActive) VizmoOrange else VizmoTextPrimary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = if (isActive) VizmoOrange else VizmoTextPrimary
            )
        )
    }
}

private fun formatTimeMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format("%d:%02d", minutes, seconds)
}

internal fun parsePlaybackSpeedSetting(label: String): Float {
    val normalized = label.trim().lowercase()
    if (normalized.isBlank() || normalized.contains("normal")) return 1.0f
    val numeric = normalized.removeSuffix("x").trim().toFloatOrNull()
    return numeric?.coerceIn(0.5f, 2.0f) ?: 1.0f
}

private tailrec fun Context.findVizmoActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findVizmoActivity()
    else -> null
}

