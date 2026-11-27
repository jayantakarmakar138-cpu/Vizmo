package com.example.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import android.view.ViewGroup
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

data class SelectedVideoMediaInfo(
    val displayName: String,
    val sizeLabel: String?,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0
) {
    val durationLabel: String?
        get() = if (durationMs > 0L) formatPreviewMillis(durationMs) else null

    val resolutionLabel: String?
        get() = if (width > 0 && height > 0) "${width}×${height}" else null

    val qualityTag: String?
        get() {
            val shortSide = minOf(width, height)
            return when {
                shortSide >= 2160 -> "4K"
                shortSide >= 1440 -> "1440p"
                shortSide >= 1080 -> "1080p"
                shortSide >= 720 -> "720p"
                shortSide >= 480 -> "480p"
                shortSide > 0 -> "${shortSide}p"
                else -> null
            }
        }
}

data class CustomThumbnailInfo(
    val persistedUri: String,
    val displayName: String,
    val formatLabel: String,
    val width: Int,
    val height: Int
) {
    val dimensionsLabel: String?
        get() = if (width > 0 && height > 0) "${width}×${height}" else null
}

sealed class ThumbnailPickResult {
    data class Success(val info: CustomThumbnailInfo) : ThumbnailPickResult()
    data class Error(val message: String) : ThumbnailPickResult()
}

fun formatPreviewMillis(millis: Long): String {
    val totalSeconds = (millis.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

suspend fun extractSelectedVideoMediaInfo(
    context: Context,
    uri: Uri
): SelectedVideoMediaInfo = withContext(Dispatchers.IO) {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "original_video.mp4"
    var sizeBytes: Long? = null
    try {
        context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) {
                    cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                    sizeBytes = cursor.getLong(sizeIdx)
                }
            }
        }
    } catch (_: Throwable) {
        // Provider may omit OpenableColumns
    }

    var durationMs = 0L
    var width = 0
    var height = 0
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(context, uri)
        durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull() ?: 0L
        val rawW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            ?.toIntOrNull() ?: 0
        val rawH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            ?.toIntOrNull() ?: 0
        val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            ?.toIntOrNull() ?: 0
        if (rotation == 90 || rotation == 270) {
            width = rawH
            height = rawW
        } else {
            width = rawW
            height = rawH
        }
    } catch (_: Throwable) {
        // ExoPlayer will still resolve dimensions/duration once prepared
    } finally {
        runCatching { retriever.release() }
    }

    val sizeLabel = sizeBytes?.takeIf { it > 0L }?.let { bytes ->
        val mb = bytes / (1024.0 * 1024.0)
        if (mb >= 1.0) String.format(Locale.US, "%.1f MB", mb) else "${(bytes / 1024L).coerceAtLeast(1L)} KB"
    }
    SelectedVideoMediaInfo(
        displayName = name,
        sizeLabel = sizeLabel,
        durationMs = durationMs,
        width = width,
        height = height
    )
}

suspend fun copyAndInspectCustomThumbnail(
    context: Context,
    sourceUri: Uri,
    isShortFormat: Boolean
): ThumbnailPickResult = withContext(Dispatchers.IO) {
    try {
        val mime = context.contentResolver.getType(sourceUri)?.lowercase(Locale.US).orEmpty()
        var displayName = sourceUri.lastPathSegment?.substringAfterLast('/') ?: "thumbnail.jpg"
        try {
            context.contentResolver.query(
                sourceUri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                }
            }
        } catch (_: Throwable) {
        }

        val lowerName = displayName.lowercase(Locale.US)
        val (extension, formatLabel) = when {
            mime.contains("png") || lowerName.endsWith(".png") -> "png" to "PNG"
            mime.contains("webp") || lowerName.endsWith(".webp") -> "webp" to "WEBP"
            mime.contains("heic") || mime.contains("heif") ||
                lowerName.endsWith(".heic") || lowerName.endsWith(".heif") -> "jpg" to "HEIC"
            mime.contains("jpeg") || mime.contains("jpg") ||
                lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") -> "jpg" to "JPG"
            mime.startsWith("image/") || mime.isBlank() -> "jpg" to "IMG"
            else -> return@withContext ThumbnailPickResult.Error(
                "Please choose an image file (JPG, PNG, WEBP, or HEIC) for your thumbnail."
            )
        }

        val dir = File(context.filesDir, "vizmo_thumbnails").apply { mkdirs() }
        val formatPrefix = if (isShortFormat) "short_9x16" else "long_16x9"
        val targetFile = File(dir, "thumb_${formatPrefix}_${System.currentTimeMillis()}.$extension")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }

        if (!targetFile.exists() || targetFile.length() == 0L) {
            return@withContext ThumbnailPickResult.Error(
                "Unable to read the selected thumbnail image. Please pick another file."
            )
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(targetFile.absolutePath, bounds)
        var imgW = bounds.outWidth.coerceAtLeast(0)
        var imgH = bounds.outHeight.coerceAtLeast(0)
        var finalFile = targetFile

        if ((imgW <= 0 || imgH <= 0) && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            runCatching {
                val source = android.graphics.ImageDecoder.createSource(context.contentResolver, sourceUri)
                val decoded = android.graphics.ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
                }
                val convertedFile = File(dir, "thumb_${formatPrefix}_${System.currentTimeMillis()}_conv.jpg")
                convertedFile.outputStream().use { out ->
                    decoded.compress(android.graphics.Bitmap.CompressFormat.JPEG, 92, out)
                }
                imgW = decoded.width.coerceAtLeast(1)
                imgH = decoded.height.coerceAtLeast(1)
                decoded.recycle()
                if (convertedFile.exists() && convertedFile.length() > 0L) {
                    runCatching { targetFile.delete() }
                    finalFile = convertedFile
                }
            }
        }

        if (imgW <= 0 || imgH <= 0) {
            // Preserve the copied image file as a valid fallback rather than blocking photo selection
            imgW = if (isShortFormat) 1080 else 1280
            imgH = if (isShortFormat) 1920 else 720
        }

        ThumbnailPickResult.Success(
            CustomThumbnailInfo(
                persistedUri = Uri.fromFile(finalFile).toString(),
                displayName = displayName,
                formatLabel = formatLabel,
                width = imgW,
                height = imgH
            )
        )
    } catch (_: Throwable) {
        ThumbnailPickResult.Success(
            CustomThumbnailInfo(
                persistedUri = sourceUri.toString(),
                displayName = sourceUri.lastPathSegment?.substringAfterLast('/') ?: "thumbnail.jpg",
                formatLabel = "IMG",
                width = if (isShortFormat) 1080 else 1280,
                height = if (isShortFormat) 1920 else 720
            )
        )
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun UploadVideoPreviewPlayer(
    mediaUri: Uri,
    mediaInfo: SelectedVideoMediaInfo?,
    isShortFormat: Boolean,
    onDurationResolved: (Long) -> Unit,
    onReplaceVideoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isPlaying by remember(mediaUri) { mutableStateOf(false) }
    var isBuffering by remember(mediaUri) { mutableStateOf(true) }
    var isEnded by remember(mediaUri) { mutableStateOf(false) }
    var isMuted by remember(mediaUri) { mutableStateOf(false) }
    var playbackError by remember(mediaUri) { mutableStateOf<String?>(null) }
    var durationMs by remember(mediaUri) { mutableLongStateOf(mediaInfo?.durationMs ?: 0L) }
    var currentPosMs by remember(mediaUri) { mutableLongStateOf(0L) }
    var isScrubbing by remember(mediaUri) { mutableStateOf(false) }
    var scrubFraction by remember(mediaUri) { mutableFloatStateOf(0f) }
    var playerWidth by remember(mediaUri) { mutableIntStateOf(mediaInfo?.width ?: 0) }
    var playerHeight by remember(mediaUri) { mutableIntStateOf(mediaInfo?.height ?: 0) }

    LaunchedEffect(mediaInfo) {
        if (mediaInfo != null) {
            if (mediaInfo.durationMs > 0L && durationMs <= 0L) {
                durationMs = mediaInfo.durationMs
                onDurationResolved(mediaInfo.durationMs)
            }
            if (mediaInfo.width > 0 && playerWidth <= 0) playerWidth = mediaInfo.width
            if (mediaInfo.height > 0 && playerHeight <= 0) playerHeight = mediaInfo.height
        }
    }

    val exoPlayer = remember(mediaUri) {
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
        ExoPlayer.Builder(context, renderersFactory).build().apply {
            setMediaItem(MediaItem.fromUri(mediaUri))
            repeatMode = Player.REPEAT_MODE_OFF
            volume = 1f
            playWhenReady = true
            prepare()
        }
    }

    DisposableEffect(lifecycleOwner, exoPlayer) {
        var recoveredOnce = false
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                isEnded = playbackState == Player.STATE_ENDED
                if (playbackState == Player.STATE_READY) {
                    playbackError = null
                    val d = exoPlayer.duration
                    if (d > 0L) {
                        durationMs = d
                        onDurationResolved(d)
                    }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    playerWidth = videoSize.width
                    playerHeight = videoSize.height
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val isCodecReclaimed =
                    error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED ||
                        error.errorCode == PlaybackException.ERROR_CODE_DECODING_FAILED ||
                        error.cause is MediaCodec.CodecException
                if (isCodecReclaimed && !recoveredOnce) {
                    recoveredOnce = true
                    exoPlayer.stop()
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                } else {
                    isBuffering = false
                    playbackError = "Preview codec unavailable on this device — tap Replace or Retry."
                }
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                Lifecycle.Event.ON_STOP -> exoPlayer.stop()
                Lifecycle.Event.ON_START -> {
                    if (exoPlayer.playbackState == Player.STATE_IDLE) {
                        exoPlayer.prepare()
                    }
                }
                else -> Unit
            }
        }
        exoPlayer.addListener(listener)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.removeListener(listener)
            exoPlayer.stop()
            exoPlayer.clearMediaItems()
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, isScrubbing) {
        while (true) {
            if (!isScrubbing) {
                val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val dur = exoPlayer.duration.takeIf { it > 0L } ?: durationMs
                currentPosMs = pos
                if (dur > 0L && dur != durationMs) {
                    durationMs = dur
                    onDurationResolved(dur)
                }
            }
            delay(200L)
        }
    }

    val effectiveWidth = if (playerWidth > 0) playerWidth else (mediaInfo?.width ?: 0)
    val effectiveHeight = if (playerHeight > 0) playerHeight else (mediaInfo?.height ?: 0)
    val effectiveResolution = if (effectiveWidth > 0 && effectiveHeight > 0) {
        "${effectiveWidth}×${effectiveHeight}"
    } else null
    val effectiveQuality = remember(effectiveWidth, effectiveHeight) {
        val shortSide = minOf(effectiveWidth, effectiveHeight)
        when {
            shortSide >= 2160 -> "4K"
            shortSide >= 1440 -> "1440p"
            shortSide >= 1080 -> "1080p"
            shortSide >= 720 -> "720p"
            shortSide >= 480 -> "480p"
            shortSide > 0 -> "${shortSide}p"
            else -> null
        }
    }

    val togglePlayPause: () -> Unit = {
        if (isEnded || (durationMs > 0L && currentPosMs >= durationMs - 250L)) {
            exoPlayer.seekTo(0L)
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        } else if (exoPlayer.isPlaying) {
            exoPlayer.pause()
        } else {
            if (exoPlayer.playbackState == Player.STATE_IDLE) {
                exoPlayer.prepare()
            }
            exoPlayer.playWhenReady = true
            exoPlayer.play()
        }
    }

    val toggleMute: () -> Unit = {
        val nextMuted = !isMuted
        isMuted = nextMuted
        exoPlayer.volume = if (nextMuted) 0f else 1f
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.2.dp, VizmoOrange.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
            .padding(12.dp)
            .testTag("upload_video_preview_card")
    ) {
        // Header: Live Preview status + Format badge + Replace button
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(VizmoOrange.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isShortFormat) Icons.Filled.Bolt else Icons.Filled.Videocam,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isShortFormat) "Live 9:16 Short Preview" else "Live 16:9 Video Preview",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = mediaInfo?.displayName ?: "Selected video ready",
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onReplaceVideoClick,
                border = BorderStroke(1.dp, VizmoOrange.copy(alpha = 0.65f)),
                shape = RoundedCornerShape(18.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("replace_video_preview_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = "Replace video",
                    tint = VizmoOrange,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Replace",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Aspect-ratio matched Video Preview Surface (16:9 Long Video or 9:16 Vertical Short)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VizmoBackground),
            contentAlignment = Alignment.Center
        ) {
            val playerFrameModifier = if (isShortFormat) {
                Modifier
                    .padding(vertical = 8.dp)
                    .width(206.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .testTag("preview_player_frame_9_16")
            } else {
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.Black)
                    .testTag("preview_player_frame_16_9")
            }

            Box(
                modifier = playerFrameModifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = togglePlayPause
                )
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = if (isShortFormat) {
                                AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            } else {
                                AspectRatioFrameLayout.RESIZE_MODE_FIT
                            }
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            player = exoPlayer
                        }
                    },
                    update = { view ->
                        if (view.player !== exoPlayer) {
                            view.player = exoPlayer
                        }
                        view.resizeMode = if (isShortFormat) {
                            AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        } else {
                            AspectRatioFrameLayout.RESIZE_MODE_FIT
                        }
                    },
                    onRelease = { view ->
                        view.player = null
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle top & bottom scrim for legible badges
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                )

                // Top-left format ratio badge
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(VizmoOrange.copy(alpha = 0.92f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AspectRatio,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = if (isShortFormat) "9:16 SHORTS" else "16:9 LONG",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }

                // Top-right audio status indicator
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(VizmoBadgeDark)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (isMuted) "MUTED" else "AUDIO ON",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = if (isMuted) VizmoTextSecondary else VizmoOrange,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }

                // Center Play / Replay / Buffering / Error indicator
                when {
                    playbackError != null -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(14.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.82f))
                                .padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = playbackError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextPrimary,
                                textAlign = TextAlign.Center
                            )
                            OutlinedButton(
                                onClick = {
                                    playbackError = null
                                    exoPlayer.prepare()
                                    exoPlayer.playWhenReady = true
                                },
                                border = BorderStroke(1.dp, VizmoOrange),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Retry preview",
                                    tint = VizmoOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Retry", color = VizmoOrange, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    isBuffering -> {
                        CircularProgressIndicator(
                            color = VizmoOrange,
                            strokeWidth = 3.dp,
                            modifier = Modifier
                                .size(38.dp)
                                .align(Alignment.Center)
                        )
                    }
                    !isPlaying -> {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.68f))
                                .border(1.5.dp, VizmoOrange, CircleShape)
                                .clickable(onClick = togglePlayPause),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isEnded) Icons.Filled.Replay else Icons.Filled.PlayArrow,
                                contentDescription = if (isEnded) "Replay preview" else "Play preview",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Interactive Transport Controls: Play/Pause + Timeline Scrubber + Mute/Unmute
        val sliderFraction = if (isScrubbing) {
            scrubFraction
        } else if (durationMs > 0L) {
            (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
        val displayPositionMs = if (isScrubbing && durationMs > 0L) {
            (scrubFraction * durationMs).toLong()
        } else {
            currentPosMs
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = togglePlayPause,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("preview_play_pause_button")
            ) {
                Icon(
                    imageVector = when {
                        isPlaying -> Icons.Filled.Pause
                        isEnded -> Icons.Filled.Replay
                        else -> Icons.Filled.PlayArrow
                    },
                    contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                    tint = VizmoOrange,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Slider(
                    value = sliderFraction,
                    onValueChange = { fraction ->
                        isScrubbing = true
                        scrubFraction = fraction.coerceIn(0f, 1f)
                    },
                    onValueChangeFinished = {
                        if (durationMs > 0L) {
                            val seekMs = (scrubFraction * durationMs).toLong().coerceIn(0L, durationMs)
                            exoPlayer.seekTo(seekMs)
                            currentPosMs = seekMs
                        }
                        isScrubbing = false
                    },
                    enabled = durationMs > 0L,
                    colors = SliderDefaults.colors(
                        thumbColor = VizmoOrange,
                        activeTrackColor = VizmoOrange,
                        inactiveTrackColor = VizmoChipSurface,
                        disabledThumbColor = VizmoTextSecondary,
                        disabledActiveTrackColor = VizmoTextSecondary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .testTag("preview_seek_slider")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatPreviewMillis(displayPositionMs),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        )
                    )
                    Text(
                        text = if (durationMs > 0L) formatPreviewMillis(durationMs) else "--:--",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontSize = 11.sp
                        )
                    )
                }
            }

            IconButton(
                onClick = toggleMute,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("preview_mute_button")
            ) {
                Icon(
                    imageVector = if (isMuted) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                    tint = if (isMuted) VizmoTextSecondary else VizmoTextPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Video Telemetry Chips (Duration, Resolution, Quality, File Size)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(VizmoBackground)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (durationMs > 0L) formatPreviewMillis(durationMs) else "Checking...",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.testTag("preview_duration_label")
                )
            }

            if (effectiveResolution != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.HighQuality,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = listOfNotNull(effectiveResolution, effectiveQuality).joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        modifier = Modifier.testTag("preview_resolution_label")
                    )
                }
            }

            if (!mediaInfo?.sizeLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = mediaInfo!!.sizeLabel!!,
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary
                )
            }
        }

        // Helpful framing hint when video orientation differs from chosen format
        if (effectiveWidth > 0 && effectiveHeight > 0) {
            val isSourceVertical = effectiveHeight > effectiveWidth
            val mismatchHint = when {
                isShortFormat && !isSourceVertical ->
                    "Landscape clip in 9:16 Shorts frame — edges will center-crop in vertical feed."
                !isShortFormat && isSourceVertical ->
                    "Vertical clip in 16:9 Long Video frame — consider switching category to Shorts."
                else -> null
            }
            if (mismatchHint != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = mismatchHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoOrange.copy(alpha = 0.9f)
                )
            }
        }
    }
}

@Composable
fun CustomThumbnailUploaderCard(
    thumbnailInfo: CustomThumbnailInfo?,
    thumbnailError: String?,
    isShortFormat: Boolean,
    onPickThumbnailClick: () -> Unit,
    onRemoveThumbnailClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ratioLabel = if (isShortFormat) "9:16 Vertical" else "16:9 Widescreen"
    val recommendedSize = if (isShortFormat) "1080×1920" else "1280×720"
    val hasThumbnail = thumbnailInfo != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(
                width = if (hasThumbnail) 1.2.dp else 1.dp,
                color = when {
                    !thumbnailError.isNullOrBlank() -> VizmoLiveRed
                    hasThumbnail -> VizmoOrange.copy(alpha = 0.75f)
                    else -> VizmoDivider
                },
                shape = RoundedCornerShape(16.dp)
            )
            .padding(14.dp)
            .testTag("custom_thumbnail_uploader_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (hasThumbnail) VizmoOrange else VizmoChipSurface),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasThumbnail) Icons.Filled.CheckCircle else Icons.Filled.Image,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column {
                    Text(
                        text = if (isShortFormat) "Custom Short Thumbnail" else "Custom Video Thumbnail",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "JPG, PNG, or WEBP · Recommended $recommendedSize",
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary
                    )
                }
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(VizmoOrange.copy(alpha = 0.16f))
                    .border(1.dp, VizmoOrange.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = ratioLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Strict aspect-ratio preview box: 16:9 for Long Videos, 9:16 for Shorts
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(VizmoBackground)
                .padding(vertical = if (isShortFormat) 10.dp else 0.dp),
            contentAlignment = Alignment.Center
        ) {
            val previewBoxModifier = if (isShortFormat) {
                Modifier
                    .width(152.dp)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, if (hasThumbnail) VizmoOrange.copy(alpha = 0.7f) else VizmoDivider, RoundedCornerShape(12.dp))
                    .background(Color(0xFF141414))
                    .clickable(onClick = onPickThumbnailClick)
                    .testTag("thumbnail_preview_box_9_16")
            } else {
                Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, if (hasThumbnail) VizmoOrange.copy(alpha = 0.7f) else VizmoDivider, RoundedCornerShape(12.dp))
                    .background(Color(0xFF141414))
                    .clickable(onClick = onPickThumbnailClick)
                    .testTag("thumbnail_preview_box_16_9")
            }

            Box(
                modifier = previewBoxModifier,
                contentAlignment = Alignment.Center
            ) {
                if (hasThumbnail) {
                    AsyncImage(
                        model = thumbnailInfo!!.persistedUri,
                        contentDescription = "Custom ${if (isShortFormat) "9:16 Short" else "16:9 Video"} thumbnail preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Ratio & resolution pill on preview
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(VizmoBadgeDark)
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = listOfNotNull(
                                if (isShortFormat) "9:16" else "16:9",
                                thumbnailInfo.dimensionsLabel,
                                thumbnailInfo.formatLabel
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            )
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(VizmoOrange.copy(alpha = 0.16f))
                                .border(1.dp, VizmoOrange.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.UploadFile,
                                contentDescription = "Pick custom thumbnail",
                                tint = VizmoOrange,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = if (isShortFormat) "Tap to upload 9:16 thumbnail" else "Tap to upload 16:9 thumbnail",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Optional · Uses video frame if skipped",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (hasThumbnail) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPickThumbnailClick,
                    border = BorderStroke(1.dp, VizmoOrange.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("replace_thumbnail_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = "Replace thumbnail",
                        tint = VizmoOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Replace",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                OutlinedButton(
                    onClick = onRemoveThumbnailClick,
                    border = BorderStroke(1.dp, VizmoDivider),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("remove_thumbnail_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Remove thumbnail",
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Remove",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPickThumbnailClick,
                border = BorderStroke(1.dp, VizmoOrange.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("pick_custom_thumbnail_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Image,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isShortFormat) "Choose 9:16 Thumbnail (JPG/PNG/WEBP)" else "Choose 16:9 Thumbnail (JPG/PNG/WEBP)",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }
        }

        if (!thumbnailError.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = thumbnailError,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoLiveRed,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.testTag("thumbnail_validation_error")
            )
        }
    }
}
