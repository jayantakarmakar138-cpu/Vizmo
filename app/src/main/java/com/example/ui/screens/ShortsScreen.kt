package com.example.ui.screens

import android.media.MediaCodec
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Comment
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.view.LayoutInflater
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.rememberUpdatedState
import coil.compose.AsyncImage
import com.example.R
import com.example.ads.VizmoShortsSponsoredOverlay
import com.example.data.MonetizationEngine
import com.example.data.VizmoAdSurface
import com.example.data.model.ShortItem
import com.example.data.model.VideoFormatType
import com.google.android.gms.ads.nativead.NativeAd
import com.example.ui.components.ChannelAvatar
import com.example.ui.components.PaidPartnershipBadge
import com.example.ui.components.PromotedBadge
import com.example.ui.components.ShortThumbnailArtwork
import com.example.ui.components.YouTubeIFramePlayer
import com.example.ui.components.formatCompactCount
import com.example.ui.components.rememberYouTubePlayerController
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun ShortsScreen(
    shorts: List<ShortItem>,
    likedShortIds: Set<String>,
    subscribedChannelIds: Set<String>,
    onToggleLike: (String) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onShareShort: (ShortItem) -> Unit,
    onOpenCreateShort: () -> Unit,
    onSearchClick: () -> Unit,
    onChannelClick: (String) -> Unit = {},
    isPausedForAd: Boolean = false,
    sponsoredNativeAd: NativeAd? = null,
    isShowingSponsoredAd: Boolean = false,
    onSponsoredAdImpression: (ShortItem) -> Unit = {},
    onDismissSponsoredAd: () -> Unit = {},
    onShortViewed: (ShortItem, Int) -> Unit = { _, _ -> },
    initialShortId: String? = null,
    onInitialShortConsumed: () -> Unit = {},
    currentUserId: String = "",
    onBoostShortClick: ((ShortItem) -> Unit)? = null,
    onDeleteShortClick: ((ShortItem) -> Unit)? = null,
    isLoadingMoreShorts: Boolean = false,
    hasMoreShorts: Boolean = false,
    onLoadMoreShorts: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (shorts.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(VizmoBackground),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No Shorts available yet",
                style = MaterialTheme.typography.titleMedium,
                color = VizmoTextPrimary
            )
        }
        return
    }

    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { shorts.size })
    var isLocalPlaying by remember { mutableStateOf(true) }

    LaunchedEffect(initialShortId, shorts) {
        if (!initialShortId.isNullOrBlank()) {
            val targetIdx = shorts.indexOfFirst { it.id == initialShortId }
            if (targetIdx >= 0 && pagerState.currentPage != targetIdx) {
                pagerState.scrollToPage(targetIdx)
            }
            onInitialShortConsumed()
        }
    }

    LaunchedEffect(pagerState.currentPage, shorts.size, hasMoreShorts, isLoadingMoreShorts) {
        if (hasMoreShorts && !isLoadingMoreShorts && shorts.isNotEmpty() &&
            pagerState.currentPage >= (shorts.size - 2).coerceAtLeast(0)
        ) {
            onLoadMoreShorts()
        }
    }

    // ExoPlayer used strictly for local device-uploaded Shorts (content:// URIs) or fallback streams
    val localExoPlayer = remember(context) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = false
        }
    }

    var shortsScrollCount by remember { mutableIntStateOf(0) }
    var lastTrackedShortId by remember { mutableStateOf<String?>(null) }
    var isLifecycleStopped by remember { mutableStateOf(false) }
    var savedExoPositionMs by remember { mutableLongStateOf(0L) }
    var codecRecoveryAttempts by remember { mutableIntStateOf(0) }

    val isAdBlockingPlayback = isPausedForAd || isShowingSponsoredAd
    val latestIsAdBlocking = rememberUpdatedState(isAdBlockingPlayback)
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, localExoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    isLifecycleStopped = true
                    if (localExoPlayer.mediaItemCount > 0) {
                        savedExoPositionMs = localExoPlayer.currentPosition.coerceAtLeast(0L)
                        localExoPlayer.stop()
                    }
                }
                Lifecycle.Event.ON_START -> {
                    isLifecycleStopped = false
                    if (!latestIsAdBlocking.value &&
                        localExoPlayer.mediaItemCount > 0 &&
                        localExoPlayer.playbackState == Player.STATE_IDLE
                    ) {
                        if (savedExoPositionMs > 0L) localExoPlayer.seekTo(savedExoPositionMs)
                        localExoPlayer.prepare()
                        localExoPlayer.playWhenReady = isLocalPlaying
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

    DisposableEffect(localExoPlayer) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                codecRecoveryAttempts = 0
            }

            override fun onPlayerError(error: PlaybackException) {
                val isCodecReclaimed =
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED ||
                        error.cause is MediaCodec.CodecException
                if (isCodecReclaimed && codecRecoveryAttempts < 1 && localExoPlayer.mediaItemCount > 0) {
                    codecRecoveryAttempts += 1
                    val savedPos = localExoPlayer.currentPosition.coerceAtLeast(savedExoPositionMs)
                    savedExoPositionMs = savedPos
                    localExoPlayer.stop()
                    if (!isLifecycleStopped && !latestIsAdBlocking.value) {
                        if (savedPos > 0L) localExoPlayer.seekTo(savedPos)
                        localExoPlayer.prepare()
                        localExoPlayer.playWhenReady = true
                        isLocalPlaying = true
                    }
                    return
                }
                isLocalPlaying = false
            }
        }
        localExoPlayer.addListener(listener)
        onDispose {
            localExoPlayer.removeListener(listener)
            localExoPlayer.stop()
            localExoPlayer.clearMediaItems()
            localExoPlayer.release()
        }
    }

    val currentShort = shorts[pagerState.currentPage]
    LaunchedEffect(currentShort.id) {
        codecRecoveryAttempts = 0
        savedExoPositionMs = 0L
        if (lastTrackedShortId == null) {
            lastTrackedShortId = currentShort.id
        } else if (lastTrackedShortId != currentShort.id) {
            lastTrackedShortId = currentShort.id
            shortsScrollCount += 1
        }
        onShortViewed(currentShort, shortsScrollCount)
        if (currentShort.youtubeVideoId.isNullOrBlank()) {
            isLocalPlaying = !isAdBlockingPlayback
            localExoPlayer.setMediaItem(MediaItem.fromUri(currentShort.videoUrl))
            if (!isLifecycleStopped && !isAdBlockingPlayback) {
                localExoPlayer.prepare()
                localExoPlayer.playWhenReady = true
            }
        } else {
            localExoPlayer.stop()
            localExoPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(isAdBlockingPlayback) {
        if (localExoPlayer.mediaItemCount > 0) {
            if (isAdBlockingPlayback) {
                savedExoPositionMs = localExoPlayer.currentPosition.coerceAtLeast(savedExoPositionMs)
                isLocalPlaying = false
                localExoPlayer.stop()
            } else if (!isLifecycleStopped) {
                isLocalPlaying = true
                if (localExoPlayer.playbackState == Player.STATE_IDLE) {
                    if (savedExoPositionMs > 0L) localExoPlayer.seekTo(savedExoPositionMs)
                    localExoPlayer.prepare()
                }
                localExoPlayer.playWhenReady = true
            }
        }
    }

    val pagerScope = rememberCoroutineScope()

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(Color(0xFF0F1115)),
        contentAlignment = Alignment.Center
    ) {
        val isWideViewport = maxWidth >= 680.dp
        val wideReelHeight = (maxHeight - 84.dp).coerceAtLeast(360.dp)
        val wideReelWidth = (wideReelHeight * 9f / 16f)
            .coerceIn(290.dp, minOf(430.dp, (maxWidth - 132.dp).coerceAtLeast(290.dp)))

        VerticalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .zIndex(0f)
                .testTag("shorts_vertical_pager")
        ) { page ->
            val item = shorts[page]
            val isCurrentPage = pagerState.currentPage == page
            val isLiked = likedShortIds.contains(item.id)
            val isSubscribed = subscribedChannelIds.contains(item.creator.id)
            val ytController = rememberYouTubePlayerController()
            var isStreamReady by remember(item.id) { mutableStateOf(false) }
            var useFallbackExoPlayer by remember(item.id) { mutableStateOf(false) }
            var isPausedByTap by remember(item.id) { mutableStateOf(false) }
            val playViaYt = !item.youtubeVideoId.isNullOrBlank() && !useFallbackExoPlayer

            LaunchedEffect(isCurrentPage, useFallbackExoPlayer, item.id) {
                if (isCurrentPage && useFallbackExoPlayer) {
                    isLocalPlaying = !isAdBlockingPlayback
                    localExoPlayer.setMediaItem(MediaItem.fromUri(item.fallbackStreamUrl))
                    if (!isLifecycleStopped && !isAdBlockingPlayback) {
                        localExoPlayer.prepare()
                        localExoPlayer.playWhenReady = true
                    }
                }
            }

            LaunchedEffect(isCurrentPage, isAdBlockingPlayback, playViaYt) {
                if (isCurrentPage && playViaYt) {
                    if (isAdBlockingPlayback) {
                        ytController.pause()
                    } else if (!isPausedByTap) {
                        ytController.play()
                    }
                }
            }

            val actionRailContent: @Composable () -> Unit = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(if (isWideViewport) 14.dp else 16.dp)
                ) {
                    if (isWideViewport) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E2128))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                .clickable(enabled = page > 0) {
                                    pagerScope.launch { pagerState.animateScrollToPage((page - 1).coerceAtLeast(0)) }
                                }
                                .testTag("short_prev_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Previous Short",
                                tint = if (page > 0) Color.White else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1E2128))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                                .clickable(enabled = page < shorts.lastIndex) {
                                    pagerScope.launch { pagerState.animateScrollToPage((page + 1).coerceAtMost(shorts.lastIndex)) }
                                }
                                .testTag("short_next_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowDown,
                                contentDescription = "Next Short",
                                tint = if (page < shorts.lastIndex) Color.White else Color.White.copy(alpha = 0.3f),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    ShortRailAction(
                        icon = Icons.Filled.ThumbUp,
                        label = formatCompactCount(item.baseLikesCount),
                        tint = if (isLiked) VizmoOrange else Color.White,
                        onClick = { onToggleLike(item.id) },
                        modifier = Modifier.testTag("short_like_${item.id}")
                    )
                    ShortRailAction(
                        icon = Icons.Filled.ThumbDown,
                        label = "Dislike",
                        tint = Color.White,
                        onClick = {}
                    )
                    ShortRailAction(
                        icon = Icons.Filled.Comment,
                        label = formatCompactCount(item.commentsCount),
                        tint = Color.White,
                        onClick = { onOpenComments(item.id) },
                        modifier = Modifier.testTag("short_comments_${item.id}")
                    )
                    ShortRailAction(
                        icon = Icons.Filled.Share,
                        label = formatCompactCount(item.sharesCount),
                        tint = Color.White,
                        onClick = { onShareShort(item) }
                    )
                    val isOwnShort = item.isUserUploaded && currentUserId.isNotBlank() &&
                        (item.ownerUid == currentUserId || item.creator.id == currentUserId)
                    if (isOwnShort && onBoostShortClick != null) {
                        ShortRailAction(
                            icon = Icons.Filled.RocketLaunch,
                            label = if (item.isActivelyBoosted()) "Boosted" else "Boost",
                            tint = VizmoOrange,
                            onClick = { onBoostShortClick(item) },
                            modifier = Modifier.testTag("short_boost_${item.id}")
                        )
                    }
                    if (isOwnShort && onDeleteShortClick != null) {
                        ShortRailAction(
                            icon = Icons.Outlined.DeleteOutline,
                            label = "Delete",
                            tint = Color(0xFFFF6B6B),
                            onClick = { onDeleteShortClick(item) },
                            modifier = Modifier.testTag("short_delete_${item.id}")
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(1.5.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                            .background(VizmoOrange),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = "Audio track",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0F1115)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = if (isWideViewport) {
                        Modifier.padding(top = 56.dp, bottom = 14.dp, start = 16.dp, end = 16.dp)
                    } else {
                        Modifier.fillMaxSize()
                    },
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(if (isWideViewport) 18.dp else 0.dp)
                ) {
                    // 9:16 Vertical Viewport Card (full-bleed on mobile, crisp centered rounded card on wide screens)
                    Box(
                        modifier = if (isWideViewport) {
                            Modifier
                                .width(wideReelWidth)
                                .height(wideReelHeight)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, VizmoDivider, RoundedCornerShape(18.dp))
                                .background(Color.Black)
                        } else {
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        }
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(9f / 16f, matchHeightConstraintsFirst = true)
                                .align(Alignment.Center)
                        ) {
                    ShortThumbnailArtwork(
                        short = item,
                        modifier = Modifier.fillMaxSize()
                    )

                    if (isCurrentPage) {
                        val ytId = item.youtubeVideoId
                        if (!ytId.isNullOrBlank() && !useFallbackExoPlayer) {
                            YouTubeIFramePlayer(
                                videoId = ytId,
                                controller = ytController,
                                autoplay = true,
                                loop = true,
                                showNativeControls = false,
                                isVerticalShortCrop = true,
                                onReady = { isStreamReady = true },
                                onStateChanged = { playing ->
                                    isPausedByTap = !playing
                                },
                                onError = {
                                    useFallbackExoPlayer = true
                                    isStreamReady = true
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            AndroidView(
                                factory = { ctx ->
                                    (LayoutInflater.from(ctx).inflate(R.layout.vizmo_texture_player_view, null) as PlayerView).apply {
                                        useController = false
                                        isClickable = false
                                        isFocusable = false
                                        isFocusableInTouchMode = false
                                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                        layoutParams = ViewGroup.LayoutParams(
                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                            ViewGroup.LayoutParams.MATCH_PARENT
                                        )
                                        player = localExoPlayer
                                    }
                                },
                                update = { view ->
                                    if (view.player !== localExoPlayer) {
                                        view.player = localExoPlayer
                                    }
                                },
                                onRelease = { view ->
                                    view.player = null
                                },
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clipToBounds()
                            )
                        }
                    }

                    // Transparent tap overlay for Play / Pause toggle (blocks accidental YouTube link taps)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                if (isCurrentPage) {
                                    if (playViaYt) {
                                        ytController.togglePlayPause()
                                        isPausedByTap = !isPausedByTap
                                    } else {
                                        isLocalPlaying = !isLocalPlaying
                                        isPausedByTap = !isLocalPlaying
                                        if (isLocalPlaying) localExoPlayer.play() else localExoPlayer.pause()
                                    }
                                }
                            }
                    )
                }

                // Bottom legibility gradient scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.82f)
                                )
                            )
                        )
                )

                if (isCurrentPage && !item.youtubeVideoId.isNullOrBlank() && !isStreamReady) {
                    CircularProgressIndicator(
                        color = VizmoOrange,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier
                            .size(34.dp)
                            .align(Alignment.Center)
                    )
                }

                // Center Play/Pause feedback badge
                androidx.compose.animation.AnimatedVisibility(
                    visible = isCurrentPage && isPausedByTap,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Paused",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }

                if (!isWideViewport) {
                    // Right vertical action rail overlaid on compact mobile viewports
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 12.dp, bottom = 22.dp)
                    ) {
                        actionRailContent()
                    }
                }

                // Bottom-left Creator info + Subscribe + Caption + Sound ticker
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(
                            start = 16.dp,
                            end = if (isWideViewport) 16.dp else 88.dp,
                            bottom = 20.dp
                        )
                ) {
                    if (item.isActivelyBoosted() || item.isPaidPartnership) {
                        Row(
                            modifier = Modifier.padding(bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (item.isActivelyBoosted()) {
                                PromotedBadge(compact = true)
                            }
                            if (item.isPaidPartnership) {
                                PaidPartnershipBadge(
                                    sponsorBrandName = item.sponsorBrandName,
                                    compact = false,
                                    onDarkSurface = true
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable { onChannelClick(item.creator.id) }
                        ) {
                            ChannelAvatar(channel = item.creator, size = 36.dp, showLiveRing = false)
                            Text(
                                text = item.creator.handle,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                softWrap = false
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(if (isSubscribed) Color.Black.copy(alpha = 0.62f) else VizmoOrange)
                                .then(
                                    if (isSubscribed) {
                                        Modifier.border(1.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(18.dp))
                                    } else Modifier
                                )
                                .clickable { onToggleSubscribe(item.creator.id) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("short_subscribe_${item.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isSubscribed) "Subscribed" else "Subscribe",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip
                            )
                        }
                    }

                    if (com.example.data.MonetizationEngine.isVideoMonetizationOn(
                            creator = item.creator,
                            formatType = com.example.data.model.VideoFormatType.SHORTS
                        )
                    ) {
                        Spacer(modifier = Modifier.height(6.dp))
                        com.example.ui.components.MonetizationOnBadge(
                            tagId = "short_${item.id}",
                            compact = true
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    if (!item.location.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Filming location",
                                tint = VizmoOrange,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = item.location,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 20.sp
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2,
                        softWrap = true,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (item.caption.isNotBlank() && item.caption != item.title) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = item.caption,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.White.copy(alpha = 0.88f),
                                lineHeight = 16.sp
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = item.musicTrackName,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontSize = 12.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                    }

                    if (isWideViewport) {
                        // Clean external action rail positioned beside the 9:16 card on wide screens
                        Box(modifier = Modifier.padding(bottom = 8.dp)) {
                            actionRailContent()
                        }
                    }
                }
            }
        }

        // Clean full-screen Shorts top header (centered in responsive container on wide screens)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(50f)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding(),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .widthIn(max = 1280.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .testTag("shorts_top_header"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 20.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(VizmoOrange)
                )
                Text(
                    text = "Shorts",
                    fontFamily = OutfitFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    color = Color.White
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(
                    onClick = onSearchClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search Shorts",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onOpenCreateShort,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CameraAlt,
                        contentDescription = "Create Short",
                        tint = VizmoOrange
                    )
                }
            }
        }
        }

        AnimatedVisibility(
            visible = isShowingSponsoredAd && !isPausedForAd,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val sponsoredBeneficiary = MonetizationEngine.evaluateRevenueBeneficiary(
                creator = currentShort.creator,
                formatType = VideoFormatType.SHORTS,
                viewCount = currentShort.viewCount
            )
            VizmoShortsSponsoredOverlay(
                surface = VizmoAdSurface.SHORTS_VERTICAL_FEED,
                beneficiary = sponsoredBeneficiary,
                nativeAd = sponsoredNativeAd,
                onImpressionRecorded = { onSponsoredAdImpression(currentShort) },
                onDismissAd = onDismissSponsoredAd,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ShortRailAction(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.38f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp
            )
        )
    }
}
