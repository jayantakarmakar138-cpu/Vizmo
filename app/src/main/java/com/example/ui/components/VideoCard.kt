package com.example.ui.components

import android.media.MediaCodec
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.data.DistributionTier
import com.example.data.MonetizationEngine
import com.example.data.RevenueBeneficiary
import com.example.data.VideoRankingEngine
import com.example.data.model.VideoItem
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun VideoCard(
    video: VideoItem,
    isInlinePlaying: Boolean = false,
    onInlinePlayClick: () -> Unit = {},
    onVideoClick: () -> Unit,
    onChannelClick: () -> Unit,
    onOptionsClick: () -> Unit,
    onEditThumbnailClick: (() -> Unit)? = null,
    onBoostClick: (() -> Unit)? = null,
    onCardShown: () -> Unit = {},
    isGridCard: Boolean = false,
    modifier: Modifier = Modifier
) {
    LaunchedEffect(video.id) {
        onCardShown()
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onVideoClick)
            .padding(bottom = 18.dp)
            .testTag("video_card_${video.id}")
    ) {
        // 16:9 Embedded YouTube IFrame Player (with zero native YT chrome + tap shield + ExoPlayer safety fallback)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .then(if (isGridCard) Modifier.clip(RoundedCornerShape(12.dp)) else Modifier)
                .background(Color.Black)
        ) {
            if (isInlinePlaying && !video.youtubeVideoId.isNullOrBlank()) {
                val inlineController = rememberYouTubePlayerController()
                var useFallbackStream by remember(video.id) { mutableStateOf(false) }

                if (!useFallbackStream) {
                    YouTubeIFramePlayer(
                        videoId = video.youtubeVideoId,
                        controller = inlineController,
                        autoplay = true,
                        loop = false,
                        showNativeControls = false,
                        onError = { useFallbackStream = true },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!inlineController.isReady) {
                        VideoThumbnailArtwork(
                            video = video,
                            modifier = Modifier.matchParentSize()
                        )
                        CircularProgressIndicator(
                            color = VizmoOrange,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier
                                .size(34.dp)
                                .align(Alignment.Center)
                        )
                    }
                } else {
                    InlineFallbackExoPlayer(
                        streamUrl = video.fallbackStreamUrl,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Transparent Vizmo tap-shield overlay prevents tapping YouTube external branding/links
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!useFallbackStream) {
                                inlineController.togglePlayPause()
                            } else {
                                onVideoClick()
                            }
                        }
                )

                // Top-right Expand to Watch pill
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.72f))
                        .clickable(onClick = onVideoClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInFull,
                            contentDescription = "Expand player",
                            tint = VizmoOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Watch",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                // Bottom-left compact Vizmo Play/Pause control + bottom orange progress bar
                if (!useFallbackStream) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 10.dp, bottom = 10.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.7f))
                            .clickable { inlineController.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (inlineController.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (inlineController.isPlaying) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val progress = if (inlineController.durationSeconds > 0f) {
                        (inlineController.currentTimeSeconds / inlineController.durationSeconds).coerceIn(0f, 1f)
                    } else 0f
                    LinearProgressIndicator(
                        progress = { progress },
                        color = VizmoOrange,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .align(Alignment.BottomCenter)
                    )
                }
            } else {
                VideoThumbnailArtwork(
                    video = video,
                    modifier = Modifier.matchParentSize()
                )

                // Center interactive Inline-Play button for embedded streaming cards
                if (!video.youtubeVideoId.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.62f))
                            .border(1.5.dp, VizmoOrange.copy(alpha = 0.9f), CircleShape)
                            .clickable(onClick = onInlinePlayClick)
                            .testTag("inline_play_${video.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Play embedded stream",
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                // Top-left Promoted, Paid Partnership & category / HDR badges
                val isPromoted = video.isActivelyBoosted()
                if (isPromoted || video.isPaidPartnership || (!video.subtitleBadge.isNullOrBlank() && !video.isLive)) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isPromoted) {
                            PromotedBadge(compact = isGridCard)
                        }
                        if (video.isPaidPartnership) {
                            PaidPartnershipBadge(
                                sponsorBrandName = video.sponsorBrandName,
                                compact = isGridCard,
                                onDarkSurface = true
                            )
                        }
                        if (!video.subtitleBadge.isNullOrBlank() && !video.isLive) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(VizmoBadgeDark)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = video.subtitleBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = VizmoOrange
                                    )
                                )
                            }
                        }
                    }
                }

                // Top-right Boost + pencil thumbnail edit controls for creator's own uploaded video
                if (onEditThumbnailClick != null || onBoostClick != null) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (onBoostClick != null) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("boost_video_button_${video.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                BoostActionPill(
                                    onClick = onBoostClick,
                                    isCurrentlyBoosted = video.isActivelyBoosted()
                                )
                            }
                        }
                        if (onEditThumbnailClick != null) {
                            IconButton(
                                onClick = onEditThumbnailClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("edit_video_thumbnail_${video.id}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.72f))
                                        .border(1.dp, VizmoOrange.copy(alpha = 0.85f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Edit,
                                        contentDescription = "Edit thumbnail for ${video.title}",
                                        tint = VizmoOrange,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Bottom-right Duration or LIVE badge
                if (video.isLive) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(VizmoLiveRed)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RadioButtonChecked,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(VizmoBadgeDark)
                            .padding(horizontal = 6.dp, vertical = 2.5.dp)
                    ) {
                        Text(
                            text = video.durationLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Creator Avatar + Title + Channel/Views + 3-dot Options Menu
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = if (isGridCard) 4.dp else 12.dp,
                    end = if (isGridCard) 0.dp else 4.dp
                ),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onChannelClick)
            ) {
                ChannelAvatar(channel = video.channel, size = 38.dp)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = video.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 20.sp
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onChannelClick)
                ) {
                    Text(
                        text = video.channel.name,
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 12.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (video.channel.isVerified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Verified channel",
                            tint = VizmoTextSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = " · ${video.viewsCountLabel} · ${video.timeAgoLabel}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 12.5.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!video.location.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "📍 ${video.location}${video.uploadCategoryLabel?.let { " · $it" } ?: ""}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 11.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val isMonetizationOn = MonetizationEngine.isVideoMonetizationOn(
                    creator = video.channel,
                    formatType = video.formatType
                )
                val beneficiary = MonetizationEngine.evaluateRevenueBeneficiary(
                    creator = video.channel,
                    formatType = video.formatType,
                    viewCount = video.viewCount
                )
                if (isMonetizationOn) {
                    Spacer(modifier = Modifier.height(5.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MonetizationOnBadge(
                            tagId = video.id,
                            compact = true
                        )
                        Text(
                            text = if (video.formatType == com.example.data.model.VideoFormatType.SHORTS) {
                                "70/30 Split"
                            } else {
                                "65/35 Split"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoTextSecondary,
                                fontSize = 10.sp
                            )
                        )
                    }
                } else if (beneficiary == RevenueBeneficiary.PLATFORM_ADMOB) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "AdMob Active · ${video.viewCount} views (Platform Revenue)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
                if (video.distributionTier != DistributionTier.STANDARD_FEED) {
                    Spacer(modifier = Modifier.height(5.dp))
                    val pillText = when (video.distributionTier) {
                        DistributionTier.TRENDING_VIRAL ->
                            "TRENDING · ${video.retentionPercent}% retention · ${video.ctrPercent}% CTR"
                        DistributionTier.ALGORITHMIC_BOOST ->
                            "BOOSTED · Score ${video.rankingScore.toInt()} · ${video.retentionPercent}% retention"
                        DistributionTier.INITIAL_TESTING_POOL ->
                            "TESTING FEED · Sample audience ${video.impressionsCount}/${VideoRankingEngine.INITIAL_TEST_IMPRESSION_BUDGET}"
                        DistributionTier.STANDARD_FEED -> ""
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (video.distributionTier == DistributionTier.INITIAL_TESTING_POOL) {
                                    VizmoChipSurface
                                } else {
                                    VizmoOrange.copy(alpha = 0.14f)
                                }
                            )
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                            .testTag("ranking_tier_badge_${video.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TrendingUp,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = pillText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (video.distributionTier == DistributionTier.INITIAL_TESTING_POOL) {
                                    VizmoTextPrimary
                                } else {
                                    VizmoOrange
                                },
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(
                onClick = onOptionsClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("video_options_${video.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "More options for ${video.title}",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun InlineFallbackExoPlayer(
    streamUrl: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val player = remember(streamUrl) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            setMediaItem(MediaItem.fromUri(streamUrl))
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            playWhenReady = true
        }
    }
    DisposableEffect(lifecycleOwner, player) {
        var recoveredOnce = false
        val listener = object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                val isCodecReclaimed =
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                        error.cause is MediaCodec.CodecException
                if (isCodecReclaimed && !recoveredOnce) {
                    recoveredOnce = true
                    player.stop()
                    player.prepare()
                    player.playWhenReady = true
                }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> player.stop()
                Lifecycle.Event.ON_START -> {
                    if (player.playbackState == Player.STATE_IDLE) {
                        player.prepare()
                        player.playWhenReady = true
                    }
                }
                else -> Unit
            }
        }
        player.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.removeListener(listener)
            player.stop()
            player.clearMediaItems()
            player.release()
        }
    }
    AndroidView(
        factory = { ctx ->
            (LayoutInflater.from(ctx).inflate(R.layout.vizmo_texture_player_view, null) as PlayerView).apply {
                useController = false
                isClickable = false
                isFocusable = false
                isFocusableInTouchMode = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                this.player = player
            }
        },
        onRelease = { view ->
            view.player = null
        },
        modifier = modifier.clipToBounds()
    )
}
