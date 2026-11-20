package com.example.ui.components

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.Channel
import com.example.data.model.ShortItem
import com.example.data.model.VideoItem
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoTextPrimary
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val videoFrameExtractMutex = Mutex()
private val videoFrameCache = LruCache<String, ImageBitmap>(24)

private fun isLocalImageThumbUri(context: Context, uriString: String?): Boolean {
    if (uriString.isNullOrBlank()) return false
    val isLocal = uriString.startsWith("content://") || uriString.startsWith("file://")
    if (!isLocal) return false
    val cleanPath = uriString.substringBefore('?').lowercase()
    if (cleanPath.endsWith(".jpg") ||
        cleanPath.endsWith(".jpeg") ||
        cleanPath.endsWith(".png") ||
        cleanPath.endsWith(".webp") ||
        cleanPath.endsWith(".gif") ||
        cleanPath.endsWith(".heic") ||
        cleanPath.contains("/vizmo_thumbnails/") ||
        cleanPath.contains("/profile_media/")
    ) {
        return true
    }
    if (uriString.startsWith("content://")) {
        val mime = runCatching { context.contentResolver.getType(Uri.parse(uriString)) }.getOrNull()
        if (mime?.startsWith("image/", ignoreCase = true) == true) {
            return true
        }
    }
    return false
}

@Composable
private fun rememberLocalVideoFrame(uriString: String?, isLocalVideo: Boolean): ImageBitmap? {
    val context = LocalContext.current
    val bitmapState by produceState<ImageBitmap?>(initialValue = null, uriString, isLocalVideo) {
        value = if (!isLocalVideo || uriString.isNullOrBlank()) {
            null
        } else {
            extractVideoFrameBitmap(context, uriString)
        }
    }
    return bitmapState
}

private suspend fun extractVideoFrameBitmap(
    context: Context,
    uriString: String
): ImageBitmap? = withContext(Dispatchers.IO) {
    videoFrameCache.get(uriString)?.let { return@withContext it }
    videoFrameExtractMutex.withLock {
        videoFrameCache.get(uriString)?.let { return@withLock it }
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, Uri.parse(uriString))
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            frame?.asImageBitmap()?.also { bitmap ->
                videoFrameCache.put(uriString, bitmap)
            }
        } catch (_: Throwable) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Throwable) {
            }
        }
    }
}

@Composable
fun VideoThumbnailArtwork(
    video: VideoItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val remoteThumb = video.resolvedThumbnailUrl
    val isLocalUri = !remoteThumb.isNullOrBlank() &&
        (remoteThumb.startsWith("content://") || remoteThumb.startsWith("file://"))
    val isLocalImage = isLocalImageThumbUri(context, remoteThumb)
    val isLocalVideoUri = isLocalUri && !isLocalImage
    val localFrame = rememberLocalVideoFrame(remoteThumb, isLocalVideoUri)

    Box(
        modifier = modifier
            .background(VizmoBackground)
    ) {
        val startColor = Color(video.accentGradientColors.getOrElse(0) { 0xFF1F1612 })
        val endColor = Color(video.accentGradientColors.getOrElse(1) { 0xFFFF6600 })
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(startColor, Color(0xFF121212), endColor.copy(alpha = 0.52f)),
                    start = Offset(0f, 0f),
                    end = Offset(size.width, size.height)
                )
            )
            val wavePath = Path().apply {
                moveTo(0f, size.height * 0.72f)
                cubicTo(
                    size.width * 0.28f, size.height * 0.46f,
                    size.width * 0.62f, size.height * 0.92f,
                    size.width, size.height * 0.56f
                )
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                path = wavePath,
                color = Color.Black.copy(alpha = 0.34f)
            )
        }

        if (localFrame != null) {
            Image(
                bitmap = localFrame,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (!remoteThumb.isNullOrBlank() && !isLocalVideoUri) {
            AsyncImage(
                model = remoteThumb,
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (video.thumbnailRes != null) {
            Image(
                painter = painterResource(id = video.thumbnailRes),
                contentDescription = video.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun ShortThumbnailArtwork(
    short: ShortItem,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coverUrl = short.resolvedCoverUrl
    val isLocalUri = !coverUrl.isNullOrBlank() &&
        (coverUrl.startsWith("content://") || coverUrl.startsWith("file://"))
    val isLocalImage = isLocalImageThumbUri(context, coverUrl)
    val isLocalVideoUri = isLocalUri && !isLocalImage
    val localFrame = rememberLocalVideoFrame(coverUrl, isLocalVideoUri)

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(short.coverGradient.map { Color(it) })
        )
    ) {
        if (localFrame != null) {
            Image(
                bitmap = localFrame,
                contentDescription = short.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (!coverUrl.isNullOrBlank() && !isLocalVideoUri) {
            AsyncImage(
                model = coverUrl,
                contentDescription = short.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else if (short.coverRes != null) {
            Image(
                painter = painterResource(id = short.coverRes),
                contentDescription = short.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
fun ChannelAvatar(
    channel: Channel,
    size: Dp = 38.dp,
    showLiveRing: Boolean = true,
    modifier: Modifier = Modifier
) {
    val initials = channel.name
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "V" }

    val baseColor = Color(channel.avatarColorHex)
    val ringModifier = if (showLiveRing && channel.isLiveNow) {
        Modifier
            .border(2.dp, VizmoLiveRed, CircleShape)
            .padding(2.5.dp)
    } else if (showLiveRing && channel.hasNewContent) {
        Modifier
            .border(1.5.dp, VizmoOrange.copy(alpha = 0.8f), CircleShape)
            .padding(2.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(ringModifier)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(baseColor, baseColor.copy(alpha = 0.7f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                color = VizmoTextPrimary
            )
        )
        if (!channel.avatarPhotoUri.isNullOrBlank()) {
            AsyncImage(
                model = channel.avatarPhotoUri,
                contentDescription = "${channel.name} avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        }
    }
}

fun formatCompactCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format("%.1fM", count / 1_000_000f)
        count >= 1_000 -> String.format("%.1fK", count / 1_000f)
        else -> count.toString()
    }
}
