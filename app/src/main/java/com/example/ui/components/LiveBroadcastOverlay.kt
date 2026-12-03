package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.LiveReplayStorageAndDownloadManager
import com.example.data.model.LiveCheerEvent
import com.example.data.model.VideoComment
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Collections
import java.util.Locale

data class ActiveLiveBroadcastSession(
    val videoId: String,
    val title: String,
    val categoryLabel: String,
    val location: String? = null,
    val startedAtMillis: Long = System.currentTimeMillis(),
    val isSyncedToCloud: Boolean = false,
    val syncErrorMessage: String? = null
)

private class LiveRecordingController {
    @Volatile
    var activeRecording: Recording? = null

    @Volatile
    var activeFinalizeDeferred: CompletableDeferred<File?>? = null

    @Volatile
    var isStoppingForEnd: Boolean = false

    val segmentFiles: MutableList<File> = Collections.synchronizedList(mutableListOf())

    @Volatile
    var segmentCounter: Int = 0
}

@Composable
fun LiveBroadcastOverlay(
    session: ActiveLiveBroadcastSession,
    onEndBroadcast: (elapsedSeconds: Long, recordedVideoFilePath: String?, recordedThumbnailFilePath: String?) -> Unit,
    liveComments: List<VideoComment> = emptyList(),
    liveCheers: List<LiveCheerEvent> = emptyList(),
    latestCheerBanner: LiveCheerEvent? = null,
    userInitials: String = "VV",
    isCloudSynced: Boolean = true,
    isPostingComment: Boolean = false,
    onSendLiveComment: (String) -> Unit = {},
    onSignInPrompt: () -> Unit = {},
    onOpenGiftPicker: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()
    val recordingController = remember(session.videoId) { LiveRecordingController() }
    var isLiveChatExpanded by remember(session.videoId) { mutableStateOf(true) }
    var liveChatDraft by remember(session.videoId) { mutableStateOf("") }
    var isRecordingActive by remember(session.videoId) { mutableStateOf(false) }
    var isFinalizingRecording by remember(session.videoId) { mutableStateOf(false) }
    val chatListState = rememberLazyListState()

    LaunchedEffect(liveComments.size, isLiveChatExpanded) {
        if (isLiveChatExpanded && liveComments.isNotEmpty()) {
            runCatching {
                chatListState.animateScrollToItem(liveComments.lastIndex)
            }
        }
    }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var isMicMuted by remember { mutableStateOf(false) }
    var cameraErrorMessage by remember { mutableStateOf<String?>(null) }
    var cameraBindNonce by remember { mutableIntStateOf(0) }
    var elapsedSeconds by remember(session.videoId) { mutableLongStateOf(0L) }
    var showEndConfirmDialog by remember { mutableStateOf(false) }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        if (hasCameraPermission) {
            cameraErrorMessage = null
            cameraBindNonce += 1
        }
    }

    LaunchedEffect(Unit) {
        if (!permissionRequestedOnce && (!hasCameraPermission || !hasAudioPermission)) {
            permissionRequestedOnce = true
            runCatching {
                permissionsLauncher.launch(
                    arrayOf(
                        Manifest.permission.CAMERA,
                        Manifest.permission.RECORD_AUDIO
                    )
                )
            }.onFailure { error ->
                cameraErrorMessage = "Unable to request camera/mic permissions: ${error.localizedMessage ?: "System error"}"
            }
        }
    }

    LaunchedEffect(session.videoId) {
        while (true) {
            delay(1000L)
            if (!isFinalizingRecording) {
                elapsedSeconds += 1L
            }
        }
    }

    LaunchedEffect(isMicMuted) {
        runCatching { recordingController.activeRecording?.mute(isMicMuted) }
    }

    BackHandler {
        if (!isFinalizingRecording) {
            showEndConfirmDialog = true
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )

    val formattedElapsed = remember(elapsedSeconds) {
        val hours = elapsedSeconds / 3600L
        val mins = (elapsedSeconds % 3600L) / 60L
        val secs = elapsedSeconds % 60L
        if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }

    val simulatedLiveViewers = remember(elapsedSeconds) {
        (12 + (elapsedSeconds / 4L).toInt()).coerceAtMost(999)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("live_broadcast_overlay")
    ) {
        if (hasCameraPermission && cameraErrorMessage == null) {
            LiveCameraPreviewSurface(
                videoId = session.videoId,
                useFrontCamera = useFrontCamera,
                hasAudioPermission = hasAudioPermission,
                isMicMuted = isMicMuted,
                bindNonce = cameraBindNonce,
                lifecycleOwner = lifecycleOwner,
                recordingController = recordingController,
                onRecordingStateChanged = { active -> isRecordingActive = active },
                onCameraError = { err -> cameraErrorMessage = err },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            LiveFallbackBackdrop(
                hasCameraPermission = hasCameraPermission,
                hasAudioPermission = hasAudioPermission,
                errorMessage = cameraErrorMessage,
                onRequestPermissions = {
                    runCatching {
                        permissionsLauncher.launch(
                            arrayOf(
                                Manifest.permission.CAMERA,
                                Manifest.permission.RECORD_AUDIO
                            )
                        )
                    }.onFailure { error ->
                        cameraErrorMessage = error.localizedMessage ?: "Permission dialog unavailable"
                    }
                },
                onRetryCamera = {
                    cameraErrorMessage = null
                    cameraBindNonce += 1
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Top and bottom legibility scrims
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                    )
                )
        )

        // Top Live Status Bar + End Live Control
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(VizmoLiveRed)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.RadioButtonChecked,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(12.dp)
                            .alpha(pulseAlpha)
                    )
                    Text(
                        text = if (isRecordingActive) "LIVE · REC · $formattedElapsed" else "LIVE · $formattedElapsed",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.58f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Visibility,
                        contentDescription = "Live viewers",
                        tint = Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$simulatedLiveViewers",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            Button(
                onClick = { showEndConfirmDialog = true },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoLiveRed,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("end_live_broadcast_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "End Live",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        // Bottom Broadcast Info, Live Chat & Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            LiveCheerBannerOverlay(
                cheer = latestCheerBanner,
                modifier = Modifier.fillMaxWidth()
            )

            // Real-Time Live Chat Panel (Host & Viewers synced via Firestore)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black.copy(alpha = 0.48f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("live_broadcast_chat_panel"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isLiveChatExpanded = !isLiveChatExpanded }
                        .padding(vertical = 2.dp)
                        .testTag("live_chat_toggle_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ChatBubble,
                            contentDescription = "Live chat",
                            tint = VizmoOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Live Chat · ${liveComments.size}",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Icon(
                        imageVector = if (isLiveChatExpanded) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                        contentDescription = if (isLiveChatExpanded) "Hide live chat" else "Show live chat",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                if (isLiveChatExpanded) {
                    if (liveComments.isEmpty()) {
                        Text(
                            text = "Live chat is open — viewer comments appear here in real time.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.White.copy(alpha = 0.78f)
                            ),
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    } else {
                        LazyColumn(
                            state = chatListState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 152.dp)
                                .testTag("live_chat_messages_list"),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(items = liveComments, key = { it.id }) { comment ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.Black.copy(alpha = 0.42f))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Color(comment.authorColorHex)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = comment.authorInitials.take(2).uppercase(),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            )
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Text(
                                                text = comment.authorName,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = VizmoOrange,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Text(
                                                text = "· ${comment.timeAgo}",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = Color.White.copy(alpha = 0.65f),
                                                    fontSize = 10.sp
                                                ),
                                                maxLines = 1
                                            )
                                        }
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isCloudSynced) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black.copy(alpha = 0.45f))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Sign in to chat live",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            )
                            Button(
                                onClick = onSignInPrompt,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VizmoOrange,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("live_chat_signin_button")
                            ) {
                                Text("Sign in", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    } else {
                        val canSendLive = liveChatDraft.isNotBlank() && !isPostingComment
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(
                                    width = 1.dp,
                                    color = if (liveChatDraft.isNotBlank()) VizmoOrange.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(22.dp)
                                )
                                .padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(VizmoOrange),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = userInitials.take(2).uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    )
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 36.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (liveChatDraft.isEmpty()) {
                                    Text(
                                        text = "Reply in live chat...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.65f)
                                    )
                                }
                                BasicTextField(
                                    value = liveChatDraft,
                                    onValueChange = { liveChatDraft = it.take(1000) },
                                    enabled = !isPostingComment,
                                    maxLines = 2,
                                    cursorBrush = SolidColor(VizmoOrange),
                                    textStyle = MaterialTheme.typography.bodySmall.copy(
                                        color = Color.White
                                    ),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (canSendLive) {
                                                val toSend = liveChatDraft.trim()
                                                liveChatDraft = ""
                                                onSendLiveComment(toSend)
                                            }
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("live_chat_input")
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (canSendLive) {
                                        val toSend = liveChatDraft.trim()
                                        liveChatDraft = ""
                                        onSendLiveComment(toSend)
                                    }
                                },
                                enabled = canSendLive,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("live_chat_send_button")
                            ) {
                                if (isPostingComment) {
                                    CircularProgressIndicator(
                                        color = VizmoOrange,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Send live chat message",
                                        tint = if (liveChatDraft.isNotBlank()) VizmoOrange else Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val statusText = buildString {
                    append(session.categoryLabel)
                    if (!session.location.isNullOrBlank()) {
                        append(" · ${session.location}")
                    }
                    append(" · ")
                    when {
                        !session.syncErrorMessage.isNullOrBlank() -> append("Cloud sync warning: ${session.syncErrorMessage}")
                        session.isSyncedToCloud -> append("Live in Vizmo feed")
                        else -> append("Connecting to Vizmo feed...")
                    }
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = Color.White.copy(alpha = 0.85f)
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!hasAudioPermission) {
                    Text(
                        text = "Microphone permission not granted — streaming without mic audio.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Medium
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveControlPill(
                    icon = Icons.Filled.Cameraswitch,
                    label = if (useFrontCamera) "Front Cam" else "Back Cam",
                    active = true,
                    onClick = {
                        useFrontCamera = !useFrontCamera
                        cameraErrorMessage = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_flip_camera_button")
                )

                LiveControlPill(
                    icon = if (isMicMuted || !hasAudioPermission) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = when {
                        !hasAudioPermission -> "Mic Denied"
                        isMicMuted -> "Muted"
                        else -> "Mic Live"
                    },
                    active = hasAudioPermission && !isMicMuted,
                    onClick = {
                        if (!hasAudioPermission) {
                            runCatching {
                                permissionsLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            }
                        } else {
                            isMicMuted = !isMicMuted
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_mute_mic_button")
                )

                LiveControlPill(
                    icon = Icons.Filled.CardGiftcard,
                    label = if (liveCheers.isEmpty()) "Cheers" else "Cheers (${liveCheers.size})",
                    active = false,
                    onClick = onOpenGiftPicker,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_broadcast_cheers_button")
                )
            }
        }
        if (isFinalizingRecording) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(enabled = false, onClick = {}),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(VizmoSurfaceElevated)
                        .border(1.dp, VizmoOrange.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 24.dp, vertical = 20.dp)
                ) {
                    CircularProgressIndicator(
                        color = VizmoOrange,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Saving Live Recording…",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Finalizing video for 7-day replay playback & download",
                        style = MaterialTheme.typography.bodySmall.copy(color = VizmoTextSecondary),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }

    if (showEndConfirmDialog && !isFinalizingRecording) {
        AlertDialog(
            onDismissRequest = { showEndConfirmDialog = false },
            containerColor = VizmoSurface,
            titleContentColor = VizmoTextPrimary,
            textContentColor = VizmoTextSecondary,
            title = {
                Text(
                    text = "End Live Broadcast?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Your live session ($formattedElapsed) will stop broadcasting and save your real recording as a 7-day replay on your Vizmo channel."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showEndConfirmDialog = false
                        isFinalizingRecording = true
                        val finalElapsed = elapsedSeconds.coerceAtLeast(1L)
                        coroutineScope.launch {
                            recordingController.isStoppingForEnd = true
                            val pendingFinalize = recordingController.activeFinalizeDeferred
                            runCatching { recordingController.activeRecording?.stop() }
                            recordingController.activeRecording = null
                            if (pendingFinalize != null) {
                                withTimeoutOrNull(5000L) {
                                    pendingFinalize.await()
                                }
                            }
                            val capturedSegments = synchronized(recordingController.segmentFiles) {
                                recordingController.segmentFiles.toList()
                            }
                            val combinedVideoFile = LiveReplayStorageAndDownloadManager.combineRecordedSegments(
                                context = context,
                                liveId = session.videoId,
                                segmentFiles = capturedSegments
                            )
                            val extractedThumbFile = combinedVideoFile?.let { file ->
                                LiveReplayStorageAndDownloadManager.extractThumbnailFrameFromVideo(
                                    context = context,
                                    liveId = session.videoId,
                                    videoFile = file
                                )
                            }
                            isFinalizingRecording = false
                            onEndBroadcast(
                                finalElapsed,
                                combinedVideoFile?.absolutePath,
                                extractedThumbFile?.absolutePath
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoLiveRed,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_end_live_button")
                ) {
                    Text("End Live", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndConfirmDialog = false }) {
                    Text("Keep Streaming", color = VizmoTextPrimary)
                }
            }
        )
    }
}

@SuppressLint("MissingPermission")
@Composable
private fun LiveCameraPreviewSurface(
    videoId: String,
    useFrontCamera: Boolean,
    hasAudioPermission: Boolean,
    isMicMuted: Boolean,
    bindNonce: Int,
    lifecycleOwner: androidx.lifecycle.LifecycleOwner,
    recordingController: LiveRecordingController,
    onRecordingStateChanged: (Boolean) -> Unit,
    onCameraError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewView = remember(context) {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
    }

    DisposableEffect(videoId, useFrontCamera, hasAudioPermission, bindNonce, lifecycleOwner) {
        var boundProvider: ProcessCameraProvider? = null
        var localRecording: Recording? = null
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val mainExecutor = ContextCompat.getMainExecutor(context)

        providerFuture.addListener(
            {
                if (recordingController.isStoppingForEnd) return@addListener
                try {
                    val cameraProvider = providerFuture.get()
                    boundProvider = cameraProvider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val preferredSelector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                    val fallbackSelector = if (useFrontCamera) {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    } else {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    }

                    val resolvedSelector = when {
                        runCatching { cameraProvider.hasCamera(preferredSelector) }.getOrDefault(false) -> preferredSelector
                        runCatching { cameraProvider.hasCamera(fallbackSelector) }.getOrDefault(false) -> fallbackSelector
                        else -> null
                    }

                    if (resolvedSelector == null) {
                        onCameraError("No camera sensor detected on this device. Your live stream remains active in audio/studio mode.")
                        return@addListener
                    }

                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.fromOrderedList(
                                listOf(Quality.HD, Quality.SD, Quality.LOWEST),
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST)
                            )
                        )
                        .build()
                    val videoCapture = VideoCapture.withOutput(recorder)

                    cameraProvider.unbindAll()
                    val boundWithVideo = try {
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            resolvedSelector,
                            preview,
                            videoCapture
                        )
                        true
                    } catch (bindErr: Throwable) {
                        Log.w("VizmoLive", "VideoCapture bind fallback to preview-only: ${bindErr.message}")
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            resolvedSelector,
                            preview
                        )
                        false
                    }

                    if (boundWithVideo && !recordingController.isStoppingForEnd) {
                        val cleanId = videoId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "live" }
                        val segIdx = recordingController.segmentCounter++
                        val segmentFile = File(
                            LiveReplayStorageAndDownloadManager.getLocalLiveReplaysDir(context),
                            "live_${cleanId}_seg_${segIdx}.mp4"
                        )
                        val outputOptions = FileOutputOptions.Builder(segmentFile).build()
                        val audioGranted = hasAudioPermission &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                            PackageManager.PERMISSION_GRANTED
                        var pending = videoCapture.output.prepareRecording(context, outputOptions)
                        if (audioGranted) {
                            pending = pending.withAudioEnabled()
                        }
                        val finalizeDeferred = CompletableDeferred<File?>()
                        recordingController.activeFinalizeDeferred = finalizeDeferred
                        val startedRecording = pending.start(mainExecutor) { event ->
                            when (event) {
                                is VideoRecordEvent.Start -> {
                                    onRecordingStateChanged(true)
                                }
                                is VideoRecordEvent.Finalize -> {
                                    onRecordingStateChanged(false)
                                    if (segmentFile.exists() && segmentFile.length() > 1024L) {
                                        recordingController.segmentFiles.add(segmentFile)
                                        finalizeDeferred.complete(segmentFile)
                                    } else {
                                        runCatching { if (segmentFile.exists()) segmentFile.delete() }
                                        finalizeDeferred.complete(null)
                                    }
                                    if (event.hasError()) {
                                        Log.w("VizmoLive", "Segment finalize status code=${event.error}: ${event.cause?.message}")
                                    }
                                }
                            }
                        }
                        runCatching { startedRecording.mute(isMicMuted) }
                        localRecording = startedRecording
                        recordingController.activeRecording = startedRecording
                    }
                } catch (e: Throwable) {
                    Log.e("VizmoLive", "CameraX bind failed: ${e.message}", e)
                    onCameraError(
                        "Camera preview unavailable (${e.localizedMessage ?: "hardware busy"}). Your broadcast stays live — tap Retry Camera anytime."
                    )
                }
            },
            mainExecutor
        )

        onDispose {
            runCatching {
                localRecording?.stop()
                if (recordingController.activeRecording === localRecording) {
                    recordingController.activeRecording = null
                }
            }
            onRecordingStateChanged(false)
            runCatching { boundProvider?.unbindAll() }
        }
    }

    AndroidView(
        factory = { previewView },
        modifier = modifier
    )
}

@Composable
private fun LiveFallbackBackdrop(
    hasCameraPermission: Boolean,
    hasAudioPermission: Boolean,
    errorMessage: String?,
    onRequestPermissions: () -> Unit,
    onRetryCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF1F120A), Color(0xFF14161B), Color(0xFF140D09))
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(VizmoSurfaceElevated.copy(alpha = 0.92f))
                .border(1.dp, VizmoDivider, RoundedCornerShape(18.dp))
                .padding(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(VizmoOrange.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (!hasCameraPermission) Icons.Filled.VideocamOff else Icons.Filled.Sensors,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = if (!hasCameraPermission) {
                    "Camera Permission Needed"
                } else {
                    "Live Studio Audio Fallback"
                },
                style = MaterialTheme.typography.titleMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                textAlign = TextAlign.Center
            )

            Text(
                text = errorMessage ?: if (!hasCameraPermission) {
                    "Allow Camera and Microphone access to stream your live video preview. Your broadcast entry stays active while you grant access."
                } else {
                    "Camera preview is initializing..."
                },
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 18.sp
                ),
                textAlign = TextAlign.Center
            )

            if (!hasCameraPermission || !hasAudioPermission) {
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_grant_permissions_button")
                ) {
                    Text("Allow Camera & Mic", fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = onRetryCamera,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_retry_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry Camera", color = VizmoTextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun LiveControlPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(22.dp))
            .background(if (active) Color.Black.copy(alpha = 0.62f) else VizmoChipSurface.copy(alpha = 0.85f))
            .border(
                1.dp,
                if (active) Color.White.copy(alpha = 0.25f) else VizmoOrange.copy(alpha = 0.6f),
                RoundedCornerShape(22.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color.White else VizmoOrange,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                color = Color.White,
                fontWeight = FontWeight.SemiBold
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
