package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.VizmoSearchHelper
import com.example.data.model.CreatorMediaItem
import com.example.ui.EditVideoSeoTarget
import com.example.ui.FixFlaggedMediaTarget
import com.example.ui.theme.VizmoActionOrange
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import kotlinx.coroutines.delay

@Composable
fun CreatorLiveReplayRetentionCard(
    liveReplays: List<CreatorMediaItem>,
    downloadingIds: Set<String>,
    downloadedIds: Set<String>,
    onDownloadClick: (CreatorMediaItem) -> Unit,
    onRepostClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (liveReplays.isEmpty()) return

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(liveReplays.size) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoOrange.copy(alpha = 0.08f))
            .border(1.dp, VizmoOrange.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("creator_live_replay_retention_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.LiveTv,
                contentDescription = "Live Replay 7-Day Auto-Delete Notice",
                tint = VizmoOrange,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Replays · 7-Day Auto-Delete Policy",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "Live replays are automatically deleted after 7 days. Download now to save or re-post.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 16.sp
                    )
                )
            }
        }

        liveReplays.forEach { item ->
            val timeRemaining = VizmoSearchHelper.formatLiveReplayTimeRemaining(
                expiresAtMillis = item.expiresAtMillis,
                nowMillis = nowMillis
            )
            val isDownloading = downloadingIds.contains(item.rawMediaId)
            val isDownloaded = downloadedIds.contains(item.rawMediaId)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(VizmoOrange.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = "Auto-delete countdown",
                            tint = VizmoOrange,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = timeRemaining,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onDownloadClick(item) },
                        enabled = !isDownloading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VizmoOrange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("studio_download_live_replay_${item.rawMediaId}")
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Downloading…",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        } else {
                            Icon(
                                imageVector = if (isDownloaded) Icons.Filled.CheckCircle else Icons.Filled.Download,
                                contentDescription = "Download Live Video",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDownloaded) "Downloaded · Save Again" else "Download Live Video (ডাউনলোড)",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRepostClick,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("studio_repost_live_replay_${item.rawMediaId}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Upload,
                            contentDescription = "Re-post as permanent video",
                            tint = VizmoTextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Re-post",
                            color = VizmoTextPrimary,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }

        Text(
            text = "Financial records, live gift earnings & payout history are always kept permanently even after live videos expire.",
            style = MaterialTheme.typography.labelSmall.copy(
                color = VizmoTextSecondary,
                lineHeight = 15.sp
            )
        )
    }
}

@Composable
fun CreatorModerationActionCard(
    flaggedMedia: List<CreatorMediaItem>,
    onFixClick: (CreatorMediaItem) -> Unit,
    onDeleteClick: (CreatorMediaItem) -> Unit,
    modifier: Modifier = Modifier
) {
    if (flaggedMedia.isEmpty()) return

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(flaggedMedia.size) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoLiveRed.copy(alpha = 0.06f))
            .border(1.dp, VizmoLiveRed.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
            .padding(16.dp)
            .testTag("creator_moderation_action_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.GppMaybe,
                contentDescription = "Action required on unlisted uploads",
                tint = VizmoLiveRed,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Action Required · ${flaggedMedia.size} Unlisted Upload${if (flaggedMedia.size > 1) "s" else ""}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoLiveRed,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text(
                    text = "Hidden from public feed & search. Fix or delete within 48h to avoid a permanent strike.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 16.sp
                    )
                )
            }
        }

        flaggedMedia.forEach { item ->
            val timeRemaining = if (item.strikeLocked) {
                "Strike Locked"
            } else {
                VizmoSearchHelper.formatCorrectionTimeRemaining(item.correctionDeadlineAtMillis, nowMillis)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (item.strikeLocked) VizmoLiveRed.copy(alpha = 0.14f)
                                else VizmoOrange.copy(alpha = 0.14f)
                            )
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = null,
                            tint = if (item.strikeLocked) VizmoLiveRed else VizmoOrange,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = timeRemaining,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (item.strikeLocked) VizmoLiveRed else VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Text(
                    text = item.moderationReason?.takeIf { it.isNotBlank() }
                        ?: "Copyright or policy flag detected. Edit, replace video, mute copyrighted audio, or delete cleanly.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 16.sp
                    ),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onFixClick(item) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VizmoOrange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("fix_flagged_media_${item.rawMediaId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Build,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Fix / সংশোধন করুন",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { onDeleteClick(item) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("delete_flagged_media_${item.rawMediaId}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete flagged video",
                            tint = VizmoLiveRed,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FixFlaggedMediaBottomSheet(
    target: FixFlaggedMediaTarget,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onDeleteCleanly: () -> Unit,
    onSubmitCorrection: (
        title: String,
        description: String,
        tags: List<String>,
        replacementVideoUri: Uri?,
        replacementFileName: String?,
        muteOrTrimAudio: Boolean,
        appealNote: String
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(target.mediaId) { mutableStateOf(target.title) }
    var description by remember(target.mediaId) { mutableStateOf(target.description) }
    var addedTags by remember(target.mediaId) { mutableStateOf(target.tags) }
    var tagInput by remember(target.mediaId) { mutableStateOf("") }
    var replacementVideoUri by remember(target.mediaId) { mutableStateOf<Uri?>(null) }
    var replacementFileName by remember(target.mediaId) { mutableStateOf<String?>(null) }
    var muteOrTrimAudio by remember(target.mediaId) { mutableStateOf(target.audioMutedTrimmed) }
    var appealNote by remember(target.mediaId) { mutableStateOf("") }
    var nowMillis by remember(target.mediaId) { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(target.mediaId) {
        while (true) {
            delay(30_000L)
            nowMillis = System.currentTimeMillis()
        }
    }

    val replacementVideoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            replacementVideoUri = uri
            replacementFileName = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "replaced_original.mp4" }
                ?: "replaced_original.mp4"
        }
    }

    val commitTagInput: () -> Unit = {
        if (tagInput.isNotBlank()) {
            addedTags = VizmoSearchHelper.mergeTagsWithPendingInput(
                addedTags = addedTags,
                pendingInput = tagInput
            )
            tagInput = ""
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VizmoOrange,
        unfocusedBorderColor = VizmoDivider,
        focusedLabelColor = VizmoOrange,
        unfocusedLabelColor = VizmoTextSecondary,
        focusedTextColor = VizmoTextPrimary,
        unfocusedTextColor = VizmoTextPrimary,
        cursorColor = VizmoOrange
    )

    val remainingLabel = if (target.strikeLocked) {
        "Window Expired · Strike Locked"
    } else {
        VizmoSearchHelper.formatCorrectionTimeRemaining(target.correctionDeadlineAtMillis, nowMillis)
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = VizmoSurface,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("fix_flagged_media_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Fix / Edit & Re-submit (সংশোধন করুন)",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Category: ${target.violationCategory}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoLiveRed,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
                IconButton(
                    onClick = { if (!isSubmitting) onDismiss() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_fix_flagged_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close correction sheet",
                        tint = VizmoTextSecondary
                    )
                }
            }

            // Countdown + Exact Reason Banner
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoLiveRed.copy(alpha = 0.08f))
                    .border(1.dp, VizmoLiveRed.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = VizmoLiveRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "48h Correction Window: $remainingLabel",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoLiveRed,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Text(
                    text = target.moderationReason,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextPrimary,
                        lineHeight = 18.sp
                    )
                )
                Text(
                    text = if (target.strikeLocked) {
                        "This window has expired and the strike was locked. You can still fix and re-submit or delete this upload."
                    } else {
                        "No permanent strike is locked yet. Fix the issue below and pass AI re-verification—or delete cleanly—to keep 0 strikes."
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 16.sp
                    )
                )
            }

            // Option 1: Replace video file (Zero-permission Android Photo Picker)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "1. Replace Video File (Optional)",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "Upload an original clip without Facebook/Instagram/TikTok/YouTube watermarks or re-uploaded footage.",
                    style = MaterialTheme.typography.bodySmall.copy(color = VizmoTextSecondary)
                )
                OutlinedButton(
                    onClick = {
                        replacementVideoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                        )
                    },
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("replace_flagged_video_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.VideoFile,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = replacementFileName ?: "Select Replacement Original Video",
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Option 2: Mute / Trim Copyrighted Audio Segment
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VolumeOff,
                    contentDescription = "Mute or trim copyrighted audio",
                    tint = VizmoOrange,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "2. Mute / Trim Copyrighted Audio",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = "Strip flagged background music before restoring public visibility.",
                        style = MaterialTheme.typography.bodySmall.copy(color = VizmoTextSecondary)
                    )
                }
                Switch(
                    checked = muteOrTrimAudio,
                    onCheckedChange = { muteOrTrimAudio = it },
                    enabled = !isSubmitting,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = VizmoOrange
                    ),
                    modifier = Modifier.testTag("mute_trim_audio_switch")
                )
            }

            // Option 3: Edit Metadata, Search Keywords & Appeal Note
            Text(
                text = "3. Update Title, Description & Search Keywords",
                style = MaterialTheme.typography.labelLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(200) },
                label = { Text("Video Title") },
                singleLine = true,
                enabled = !isSubmitting,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fix_media_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(2000) },
                label = { Text("Description") },
                minLines = 2,
                maxLines = 4,
                enabled = !isSubmitting,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fix_media_description_input")
            )

            SearchKeywordsChipEditor(
                addedTags = addedTags,
                tagInput = tagInput,
                onTagInputChange = { incoming ->
                    val update = processKeywordInputChange(
                        currentTags = addedTags,
                        incoming = incoming
                    )
                    addedTags = update.updatedTags
                    tagInput = update.updatedInput
                },
                onCommitTag = commitTagInput,
                onRemoveTag = { tag -> addedTags = addedTags.filterNot { it.equals(tag, ignoreCase = true) } },
                enabled = !isSubmitting,
                fieldColors = fieldColors,
                inputTestTag = "fix_media_tags_input",
                addButtonTestTag = "fix_media_tags_input_add_button",
                counterTestTag = "fix_media_tags_char_counter",
                suggestedTitle = title,
                onQuickAddSuggestion = { suggestion ->
                    addedTags = VizmoSearchHelper.mergeTagsWithPendingInput(
                        addedTags = addedTags,
                        pendingInput = suggestion
                    )
                }
            )

            OutlinedTextField(
                value = appealNote,
                onValueChange = { appealNote = it.take(500) },
                label = { Text("Appeal / Correction Note (Optional)") },
                placeholder = { Text("e.g. Replaced with my original camera clip & muted background track") },
                minLines = 2,
                maxLines = 3,
                enabled = !isSubmitting,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fix_media_appeal_note_input")
            )

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

            // Primary Restore Action + Clean Delete Action
            Button(
                onClick = {
                    val finalTags = VizmoSearchHelper.mergeTagsWithPendingInput(
                        addedTags = addedTags,
                        pendingInput = tagInput
                    )
                    onSubmitCorrection(
                        title,
                        description,
                        finalTags,
                        replacementVideoUri,
                        replacementFileName,
                        muteOrTrimAudio,
                        appealNote
                    )
                },
                enabled = !isSubmitting && title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_flagged_correction_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verifying with AI...", fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = "Re-verify & Restore Public (সংশোধন ও পুনঃযাচাই)",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            OutlinedButton(
                onClick = onDeleteCleanly,
                enabled = !isSubmitting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("delete_flagged_cleanly_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    tint = VizmoLiveRed,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Delete Video Cleanly (0 Strike)",
                    color = VizmoLiveRed,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditVideoSeoBottomSheet(
    target: EditVideoSeoTarget,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, tags: List<String>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(target.mediaId) { mutableStateOf(target.title) }
    var description by remember(target.mediaId) { mutableStateOf(target.description) }
    var addedTags by remember(target.mediaId) { mutableStateOf(target.tags) }
    var tagInput by remember(target.mediaId) { mutableStateOf("") }

    val commitTagInput: () -> Unit = {
        if (tagInput.isNotBlank()) {
            addedTags = VizmoSearchHelper.mergeTagsWithPendingInput(
                addedTags = addedTags,
                pendingInput = tagInput
            )
            tagInput = ""
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VizmoOrange,
        unfocusedBorderColor = VizmoDivider,
        focusedLabelColor = VizmoOrange,
        unfocusedLabelColor = VizmoTextSecondary,
        focusedTextColor = VizmoTextPrimary,
        unfocusedTextColor = VizmoTextPrimary,
        cursorColor = VizmoOrange
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isSaving) onDismiss() },
        sheetState = sheetState,
        containerColor = VizmoSurface,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("edit_video_seo_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Edit Video SEO & Search Keywords",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Boost discovery in English & বাংলা search results",
                        style = MaterialTheme.typography.labelMedium.copy(color = VizmoOrange)
                    )
                }
                IconButton(
                    onClick = { if (!isSaving) onDismiss() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_edit_seo_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close SEO editor",
                        tint = VizmoTextSecondary
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(200) },
                label = { Text("Video Title") },
                singleLine = true,
                enabled = !isSaving,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_seo_title_input")
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it.take(2000) },
                label = { Text("Description") },
                minLines = 2,
                maxLines = 4,
                enabled = !isSaving,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_seo_description_input")
            )

            SearchKeywordsChipEditor(
                addedTags = addedTags,
                tagInput = tagInput,
                onTagInputChange = { incoming ->
                    val update = processKeywordInputChange(
                        currentTags = addedTags,
                        incoming = incoming
                    )
                    addedTags = update.updatedTags
                    tagInput = update.updatedInput
                },
                onCommitTag = commitTagInput,
                onRemoveTag = { tag -> addedTags = addedTags.filterNot { it.equals(tag, ignoreCase = true) } },
                enabled = !isSaving,
                fieldColors = fieldColors,
                inputTestTag = "edit_seo_tags_input",
                addButtonTestTag = "edit_seo_tags_input_add_button",
                counterTestTag = "edit_seo_tags_char_counter",
                suggestedTitle = title,
                onQuickAddSuggestion = { suggestion ->
                    addedTags = VizmoSearchHelper.mergeTagsWithPendingInput(
                        addedTags = addedTags,
                        pendingInput = suggestion
                    )
                }
            )

            Button(
                onClick = {
                    val finalTags = VizmoSearchHelper.mergeTagsWithPendingInput(
                        addedTags = addedTags,
                        pendingInput = tagInput
                    )
                    onSave(title, description, finalTags)
                },
                enabled = !isSaving && title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_video_seo_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Saving SEO...", fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = "Save Search Keywords & SEO",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

internal data class KeywordInputUpdateResult(
    val updatedTags: List<String>,
    val updatedInput: String,
    val disallowedUrlDetected: Boolean = false
)

private val KEYWORD_DELIMITER_CHARS = charArrayOf(',', ';', '\n', '\r', '।', '،')

internal fun processKeywordInputChange(
    currentTags: List<String>,
    incoming: String,
    isDisallowed: (String) -> Boolean = { false }
): KeywordInputUpdateResult {
    val hasDelimiter = incoming.any { ch -> KEYWORD_DELIMITER_CHARS.contains(ch) }
    if (hasDelimiter) {
        val segments = incoming.split(*KEYWORD_DELIMITER_CHARS)
        val completeSegments = segments.dropLast(1)
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() }

        if (completeSegments.any { isDisallowed(it) }) {
            val remaining = VizmoSearchHelper.remainingKeywordInputBudget(currentTags)
            return KeywordInputUpdateResult(
                updatedTags = currentTags,
                updatedInput = segments.last().trimStart().take(remaining),
                disallowedUrlDetected = true
            )
        }

        val updatedTags = if (completeSegments.isNotEmpty()) {
            VizmoSearchHelper.sanitizeTagsWithinCharLimit(
                rawTags = currentTags + completeSegments,
                maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
                isDisallowed = isDisallowed
            )
        } else {
            currentTags
        }
        val remainingAfter = VizmoSearchHelper.remainingKeywordInputBudget(updatedTags)
        val trailing = segments.last().trimStart().take(remainingAfter)
        return KeywordInputUpdateResult(
            updatedTags = updatedTags,
            updatedInput = trailing,
            disallowedUrlDetected = false
        )
    }

    val remaining = VizmoSearchHelper.remainingKeywordInputBudget(currentTags)
    return KeywordInputUpdateResult(
        updatedTags = currentTags,
        updatedInput = if (incoming.length <= remaining) incoming else incoming.take(remaining),
        disallowedUrlDetected = false
    )
}

internal fun buildSmartKeywordSuggestions(
    title: String,
    categoryLabel: String?,
    existingTags: List<String>
): List<String> {
    val existingNorm = existingTags.map { VizmoSearchHelper.normalizeUnicode(it) }.toSet()
    val suggestions = LinkedHashSet<String>()
    val cleanTitle = title.trim()
    if (cleanTitle.length in 3..60) {
        val normTitle = VizmoSearchHelper.normalizeUnicode(cleanTitle)
        if (normTitle !in existingNorm) {
            suggestions.add(cleanTitle)
        }
        val words = VizmoSearchHelper.extractSearchTokens(cleanTitle, maxTokens = 8)
            .filter { it.length >= 2 }
        // Add adjacent 2-word phrases (great for Bengali/English dishes & topics like "চিকেন বিরিয়ানি")
        for (i in 0 until (words.size - 1)) {
            val bigram = "${words[i]} ${words[i + 1]}"
            if (bigram.length <= 40 && VizmoSearchHelper.normalizeUnicode(bigram) !in existingNorm) {
                suggestions.add(bigram)
            }
        }
        words.forEach { w ->
            if (VizmoSearchHelper.normalizeUnicode(w) !in existingNorm) {
                suggestions.add(w)
            }
        }
    }
    val cleanCategory = categoryLabel?.trim().orEmpty()
    if (cleanCategory.length >= 3 && VizmoSearchHelper.normalizeUnicode(cleanCategory) !in existingNorm) {
        suggestions.add(cleanCategory)
    }
    return suggestions.take(6)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SearchKeywordsChipEditor(
    addedTags: List<String>,
    tagInput: String,
    onTagInputChange: (String) -> Unit,
    onCommitTag: () -> Unit,
    onRemoveTag: (String) -> Unit,
    enabled: Boolean,
    fieldColors: androidx.compose.material3.TextFieldColors,
    inputTestTag: String,
    addButtonTestTag: String = "${inputTestTag}_add_button",
    counterTestTag: String = "${inputTestTag}_char_counter",
    suggestedTitle: String = "",
    suggestedCategory: String? = null,
    onQuickAddSuggestion: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val maxChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS
    val totalChars = VizmoSearchHelper.calculateTotalKeywordChars(addedTags, tagInput).coerceAtMost(maxChars)
    val isAtLimit = totalChars >= maxChars
    val remainingChars = VizmoSearchHelper.remainingKeywordInputBudget(addedTags)
    val canCommitInput = enabled && tagInput.trim().removePrefix("#").isNotBlank() && remainingChars > 0
    val quickSuggestions = remember(suggestedTitle, suggestedCategory, addedTags) {
        buildSmartKeywordSuggestions(
            title = suggestedTitle,
            categoryLabel = suggestedCategory,
            existingTags = addedTags
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Header: Title + character counter cleanly aligned without wrapping or clipping
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Search Keywords (সার্চ কিওয়ার্ড)",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = VizmoTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                isAtLimit -> VizmoLiveRed.copy(alpha = 0.14f)
                                totalChars >= 450 -> VizmoActionOrange.copy(alpha = 0.14f)
                                else -> VizmoSurface
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "$totalChars/$maxChars",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = when {
                            isAtLimit -> VizmoLiveRed
                            totalChars >= 450 -> VizmoActionOrange
                            else -> VizmoTextSecondary
                        },
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.testTag(counterTestTag)
                    )
                }
            }
            Text(
                text = "Type multi-word phrases (e.g. চিকেন বিরিয়ানি, চিকেন রোস্ট) then tap Add or comma (,)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.sp
                ),
                color = VizmoTextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Full-width Keyword Input Box (avoids narrow-width label clipping & Bengali IME KeyDown bugs)
        OutlinedTextField(
            value = tagInput,
            onValueChange = onTagInputChange,
            label = {
                Text(
                    text = "Keyword phrase (বাংলা / English)",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            placeholder = {
                Text(
                    text = "চিকেন বিরিয়ানি, চিকেন রোস্ট, biryani",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            singleLine = false,
            minLines = 1,
            maxLines = 3,
            enabled = enabled && !isAtLimit,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Filled.Tag,
                    contentDescription = "Search keywords",
                    tint = VizmoActionOrange,
                    modifier = Modifier.size(20.dp)
                )
            },
            trailingIcon = {
                if (tagInput.isNotEmpty()) {
                    IconButton(
                        onClick = { onTagInputChange("") },
                        enabled = enabled
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Clear keyword text",
                            tint = VizmoTextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            },
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (canCommitInput) onCommitTag()
                }
            ),
            colors = fieldColors,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(inputTestTag)
        )

        // Explicit 48dp Add Keyword Action Row (never clips, crystal clear tap target)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (addedTags.isEmpty()) {
                    "Boosts #1 top search ranking"
                } else {
                    "${addedTags.size} keyword${if (addedTags.size == 1) "" else "s"} ready for top search"
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoActionOrange,
                    fontWeight = FontWeight.SemiBold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp)
            )
            Button(
                onClick = onCommitTag,
                enabled = canCommitInput,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoActionOrange,
                    contentColor = Color.White,
                    disabledContainerColor = VizmoActionOrange.copy(alpha = 0.32f),
                    disabledContentColor = Color.White.copy(alpha = 0.72f)
                ),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(addButtonTestTag)
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add search keyword",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Add Keyword",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // One-tap Smart Keyword Suggestions from Title & Category
        if (quickSuggestions.isNotEmpty() && !isAtLimit && onQuickAddSuggestion != null) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Quick SEO suggestions (ট্যাপ করে যোগ করুন):",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickSuggestions.forEach { suggestion ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(VizmoSurface)
                                .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                                .clickable(enabled = enabled) { onQuickAddSuggestion(suggestion) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add suggested keyword $suggestion",
                                tint = VizmoActionOrange,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                        }
                    }
                }
            }
        }

        if (isAtLimit) {
            Text(
                text = "Maximum $maxChars characters reached. Remove a keyword to add more.",
                style = MaterialTheme.typography.labelSmall,
                color = VizmoLiveRed
            )
        }

        if (addedTags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                addedTags.forEach { tag ->
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(VizmoActionOrange.copy(alpha = 0.14f))
                            .border(1.dp, VizmoActionOrange.copy(alpha = 0.48f), RoundedCornerShape(16.dp))
                            .clickable(enabled = enabled) { onRemoveTag(tag) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Remove keyword $tag",
                            tint = VizmoActionOrange,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
