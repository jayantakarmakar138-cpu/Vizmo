package com.example.ui.components

import android.content.Context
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.RadioButtonChecked
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Subscriptions
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import com.example.data.model.Channel
import com.example.data.model.UserProfile
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.NotificationItem
import com.example.data.model.ShortItem
import com.example.data.model.UploadContentCategory
import com.example.data.model.VideoCategory
import com.example.data.model.VideoItem
import com.example.ui.CreateMode
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

private fun containsDisallowedUrl(text: String): Boolean {
    val lower = text.lowercase()
    return lower.contains("http://") ||
        lower.contains("https://") ||
        lower.contains("youtu.be") ||
        lower.contains("youtube.com") ||
        lower.contains("vimeo.com") ||
        lower.contains("www.")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateContentBottomSheet(
    createMode: CreateMode,
    onModeChange: (CreateMode) -> Unit,
    onDismiss: () -> Unit,
    onPublishVideo: (
        title: String,
        description: String,
        uploadCategory: UploadContentCategory,
        location: String?,
        tags: List<String>,
        mediaUri: Uri?,
        mediaDisplayName: String?,
        isLive: Boolean,
        customThumbnailUri: String?,
        durationLabel: String?,
        isPaidPartnership: Boolean,
        sponsorBrandName: String?
    ) -> Unit,
    onPublishShort: (
        title: String,
        caption: String,
        uploadCategory: UploadContentCategory,
        location: String?,
        tags: List<String>,
        mediaUri: Uri?,
        mediaDisplayName: String?,
        customThumbnailUri: String?,
        durationLabel: String?,
        isPaidPartnership: Boolean,
        sponsorBrandName: String?
    ) -> Unit,
    isRunningSafetyCheck: Boolean = false,
    safetyCheckStatus: String? = null,
    onPublishPost: (text: String, imageUri: Uri?, tags: List<String>) -> Unit = { _, _, _ -> },
    isPublishingPost: Boolean = false,
    postUploadProgress: Float = 0f,
    postUploadStatusMessage: String? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember(createMode) { mutableStateOf("") }
    var description by remember(createMode) { mutableStateOf("") }
    var selectedCategory by remember(createMode) {
        mutableStateOf<UploadContentCategory?>(
            when (createMode) {
                CreateMode.CREATE_SHORT -> UploadContentCategory.SHORTS_REELS
                CreateMode.GO_LIVE -> UploadContentCategory.VLOGS_DAILY_LIFE
                else -> null
            }
        )
    }
    var categoryMenuExpanded by remember(createMode) { mutableStateOf(false) }
    var locationTag by remember(createMode) { mutableStateOf("") }
    var tagInput by remember(createMode) { mutableStateOf("") }
    var addedTags by remember(createMode) { mutableStateOf<List<String>>(emptyList()) }
    var selectedMediaUri by remember(createMode) { mutableStateOf<Uri?>(null) }
    var selectedMediaMeta by remember(createMode) { mutableStateOf<SelectedVideoMediaInfo?>(null) }
    var resolvedDurationMs by remember(createMode) { mutableStateOf(0L) }
    var customThumbnailInfo by remember(createMode) { mutableStateOf<CustomThumbnailInfo?>(null) }
    var thumbnailError by remember(createMode) { mutableStateOf<String?>(null) }
    var isPaidPartnership by remember(createMode) { mutableStateOf(false) }
    var sponsorBrandName by remember(createMode) { mutableStateOf("") }
    var validationError by remember(createMode) { mutableStateOf<String?>(null) }

    val effectiveIsShortFormat = createMode == CreateMode.CREATE_SHORT ||
        (createMode == CreateMode.UPLOAD_VIDEO && selectedCategory?.isShortsCategory == true)

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            selectedMediaUri = uri
            selectedMediaMeta = SelectedVideoMediaInfo(
                displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "original_video.mp4",
                sizeLabel = null
            )
            resolvedDurationMs = 0L
            validationError = null
            scope.launch {
                val info = extractSelectedVideoMediaInfo(context, uri)
                if (selectedMediaUri == uri) {
                    selectedMediaMeta = info
                    if (info.durationMs > 0L) {
                        resolvedDurationMs = info.durationMs
                    }
                }
            }
        }
    }

    val thumbnailPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            thumbnailError = null
            scope.launch {
                when (val result = copyAndInspectCustomThumbnail(context, uri, effectiveIsShortFormat)) {
                    is ThumbnailPickResult.Success -> {
                        customThumbnailInfo = result.info
                        thumbnailError = null
                    }
                    is ThumbnailPickResult.Error -> {
                        thumbnailError = result.message
                    }
                }
            }
        }
    }

    val commitTagInput: () -> Unit = {
        val parsed = tagInput.split(",", "\n")
            .map { it.trim().removePrefix("#").take(60) }
            .filter { it.isNotBlank() }
        if (parsed.any { containsDisallowedUrl(it) }) {
            validationError = "External URLs cannot be added as keywords."
        } else if (parsed.isNotEmpty()) {
            addedTags = (addedTags + parsed)
                .distinctBy { com.example.data.VizmoSearchHelper.normalizeUnicode(it) }
                .take(40)
            tagInput = ""
            validationError = null
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VizmoOrange,
        focusedLabelColor = VizmoOrange,
        cursorColor = VizmoOrange,
        unfocusedBorderColor = VizmoDivider,
        focusedTextColor = VizmoTextPrimary,
        unfocusedTextColor = VizmoTextPrimary
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isRunningSafetyCheck && !isPublishingPost) onDismiss() },
        sheetState = sheetState,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("create_bottom_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (createMode != CreateMode.MENU) {
                        IconButton(onClick = { onModeChange(CreateMode.MENU) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = VizmoTextPrimary
                            )
                        }
                    }
                    Text(
                        text = when (createMode) {
                            CreateMode.MENU -> "Create"
                            CreateMode.UPLOAD_VIDEO -> "Upload Video"
                            CreateMode.CREATE_SHORT -> "Create a Short"
                            CreateMode.GO_LIVE -> "Go Live"
                            CreateMode.CREATE_POST -> "Create Post"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                IconButton(
                    onClick = { if (!isRunningSafetyCheck && !isPublishingPost) onDismiss() }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = VizmoTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            when (createMode) {
                CreateMode.MENU -> {
                    CreateActionRow(
                        icon = Icons.Filled.FileUpload,
                        iconBg = Color(0xFF2E7D9B),
                        title = "Upload Video",
                        subtitle = "Direct original video file upload from your device",
                        onClick = { onModeChange(CreateMode.UPLOAD_VIDEO) },
                        modifier = Modifier.testTag("create_option_upload")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CreateActionRow(
                        icon = Icons.Filled.Bolt,
                        iconBg = VizmoOrange,
                        title = "Create a Short",
                        subtitle = "Original 9:16 vertical Short up to 60 seconds",
                        onClick = { onModeChange(CreateMode.CREATE_SHORT) },
                        modifier = Modifier.testTag("create_option_short")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CreateActionRow(
                        icon = Icons.Filled.Image,
                        iconBg = Color(0xFF2E9B6B),
                        title = "Create Post",
                        subtitle = "Share a gallery photo & community update with your followers",
                        onClick = { onModeChange(CreateMode.CREATE_POST) },
                        modifier = Modifier.testTag("create_option_post")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CreateActionRow(
                        icon = Icons.Filled.RadioButtonChecked,
                        iconBg = VizmoLiveRed,
                        title = "Go Live",
                        subtitle = "Live stream with real-time audience chat",
                        onClick = { onModeChange(CreateMode.GO_LIVE) },
                        modifier = Modifier.testTag("create_option_live")
                    )
                }

                CreateMode.CREATE_POST -> {
                    CreatePostFormContent(
                        isPublishingPost = isPublishingPost,
                        postUploadProgress = postUploadProgress,
                        postUploadStatusMessage = postUploadStatusMessage,
                        onPublishPost = onPublishPost
                    )
                }

                CreateMode.UPLOAD_VIDEO, CreateMode.GO_LIVE, CreateMode.CREATE_SHORT -> {
                    val isLive = createMode == CreateMode.GO_LIVE
                    val isShortMode = createMode == CreateMode.CREATE_SHORT

                    // 1. Direct Original Video File Upload Selector + Live Inline Video Preview Player
                    if (!isLive) {
                        val activeVideoUri = selectedMediaUri
                        if (activeVideoUri != null) {
                            UploadVideoPreviewPlayer(
                                mediaUri = activeVideoUri,
                                mediaInfo = selectedMediaMeta,
                                isShortFormat = effectiveIsShortFormat,
                                onDurationResolved = { durationMs ->
                                    if (durationMs > 0L) resolvedDurationMs = durationMs
                                },
                                onReplaceVideoClick = {
                                    mediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                }
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(VizmoSurface)
                                    .border(
                                        width = if (validationError?.contains("file", ignoreCase = true) == true) 1.5.dp else 1.dp,
                                        color = if (validationError?.contains("file", ignoreCase = true) == true) VizmoLiveRed else VizmoDivider,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        mediaPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    }
                                    .padding(14.dp)
                                    .testTag("direct_video_file_picker")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(VizmoChipSurface),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (effectiveIsShortFormat) Icons.Filled.Bolt else Icons.Filled.VideoFile,
                                            contentDescription = "Select original video file",
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (effectiveIsShortFormat) {
                                                "Select original 9:16 video file *"
                                            } else {
                                                "Select original 16:9 video file *"
                                            },
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                color = VizmoTextPrimary,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "Tap to pick MP4/MOV · Live preview player loads immediately",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = VizmoTextSecondary
                                        )
                                    }
                                    Text(
                                        text = "Browse",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = VizmoOrange,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.VerifiedUser,
                                        contentDescription = null,
                                        tint = VizmoTextSecondary,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Original uploads only — external links & embeds are disabled",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VizmoTextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    // 1b. Custom Thumbnail Uploader (Strict 16:9 for Long Videos, Strict 9:16 for Shorts)
                    CustomThumbnailUploaderCard(
                        thumbnailInfo = customThumbnailInfo,
                        thumbnailError = thumbnailError,
                        isShortFormat = effectiveIsShortFormat,
                        onPickThumbnailClick = {
                            thumbnailPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        onRemoveThumbnailClick = {
                            customThumbnailInfo = null
                            thumbnailError = null
                        }
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // 2. Title
                    OutlinedTextField(
                        value = title,
                        onValueChange = {
                            title = it
                            if (validationError != null) validationError = null
                        },
                        label = {
                            Text(
                                when {
                                    isLive -> "Live stream title *"
                                    isShortMode -> "Short title *"
                                    else -> "Video title *"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                when {
                                    isLive -> "Acoustic Sunset Session LIVE"
                                    isShortMode -> "Late night synth jam in 30s"
                                    else -> "Morning coffee & studio workflow vlog"
                                }
                            )
                        },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_title_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // 3. Description / Caption
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            if (validationError != null) validationError = null
                        },
                        label = { Text(if (isShortMode) "Caption & story" else "Description") },
                        placeholder = {
                            Text(
                                if (isShortMode) "Tell viewers the story behind your Short"
                                else "Describe your original video (external URLs disallowed)"
                            )
                        },
                        minLines = 2,
                        maxLines = 3,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_description_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // 4. Mandatory Content Categories Dropdown
                    ExposedDropdownMenuBox(
                        expanded = categoryMenuExpanded,
                        onExpandedChange = { categoryMenuExpanded = !categoryMenuExpanded },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = selectedCategory?.displayLabel.orEmpty(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Content category * (Required)") },
                            placeholder = { Text("Choose a category") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Category,
                                    contentDescription = null,
                                    tint = if (selectedCategory != null) VizmoOrange else VizmoTextSecondary
                                )
                            },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryMenuExpanded)
                            },
                            colors = fieldColors,
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("upload_category_dropdown")
                        )

                        ExposedDropdownMenu(
                            expanded = categoryMenuExpanded,
                            onDismissRequest = { categoryMenuExpanded = false },
                            containerColor = VizmoSurface
                        ) {
                            UploadContentCategory.entries.forEach { category ->
                                val isSelected = selectedCategory == category
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = category.displayLabel,
                                                color = if (isSelected) VizmoOrange else VizmoTextPrimary,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Filled.CheckCircle,
                                                    contentDescription = "Selected",
                                                    tint = VizmoOrange,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        selectedCategory = category
                                        categoryMenuExpanded = false
                                        if (validationError?.contains("category", ignoreCase = true) == true) {
                                            validationError = null
                                        }
                                    },
                                    modifier = Modifier.testTag("category_option_${category.name}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 5. Optional Location Tag
                    OutlinedTextField(
                        value = locationTag,
                        onValueChange = {
                            locationTag = it.take(120)
                            if (validationError != null) validationError = null
                        },
                        label = { Text("Location (Optional)") },
                        placeholder = { Text("Add filming city or venue (e.g. Mumbai, India)") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Filming location",
                                tint = if (locationTag.isNotBlank()) VizmoOrange else VizmoTextSecondary
                            )
                        },
                        trailingIcon = if (locationTag.isNotBlank()) {
                            {
                                IconButton(onClick = { locationTag = "" }) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear location",
                                        tint = VizmoTextSecondary
                                    )
                                }
                            }
                        } else null,
                        colors = fieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("upload_location_input")
                    )

                    if (locationTag.isBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    "Mumbai, India",
                                    "Kolkata, India",
                                    "New Delhi, India",
                                    "Bengaluru, India",
                                    "Home Studio"
                                )
                            ) { preset ->
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(VizmoChipSurface)
                                        .clickable { locationTag = preset }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "+ $preset",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VizmoTextSecondary
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // 6. Dedicated Tags & Keywords Input Field (English & Bengali / Unicode)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Search Keywords / Tags (সার্চ কিওয়ার্ড) (${addedTags.size}/40)",
                            style = MaterialTheme.typography.labelLarge,
                            color = VizmoTextSecondary
                        )
                        Text(
                            text = "Ranks in English & বাংলা search",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoOrange
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = tagInput,
                            onValueChange = { incoming ->
                                if (incoming.contains(',')) {
                                    val segments = incoming.split(',')
                                    val complete = segments.dropLast(1)
                                        .map { it.trim().removePrefix("#").take(60) }
                                        .filter { it.isNotBlank() }
                                    if (complete.any { containsDisallowedUrl(it) }) {
                                        validationError = "External URLs cannot be added as keywords."
                                    } else if (complete.isNotEmpty()) {
                                        addedTags = (addedTags + complete)
                                            .distinctBy { com.example.data.VizmoSearchHelper.normalizeUnicode(it) }
                                            .take(40)
                                    }
                                    tagInput = segments.last().take(60)
                                } else {
                                    tagInput = incoming.take(60)
                                }
                            },
                            label = { Text("Add keywords / tags (comma separated)") },
                            placeholder = { Text("e.g. chicken biryani, চিকেন বিরিয়ানি, recipe") },
                            singleLine = true,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Filled.Tag,
                                    contentDescription = "Search keywords and tags",
                                    tint = VizmoOrange
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { commitTagInput() }),
                            colors = fieldColors,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("upload_tags_input")
                        )

                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (tagInput.isNotBlank()) VizmoOrange else VizmoChipSurface
                                )
                                .clickable(enabled = tagInput.isNotBlank()) { commitTagInput() }
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                                .testTag("add_tag_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Add tag",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    if (addedTags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            addedTags.forEach { tag ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(VizmoOrange.copy(alpha = 0.16f))
                                        .border(
                                            1.dp,
                                            VizmoOrange.copy(alpha = 0.55f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable {
                                            addedTags = addedTags.filterNot { it.equals(tag, ignoreCase = true) }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = "#$tag",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove $tag",
                                        tint = VizmoOrange,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Paid Partnership / Brand Sponsorship Disclosure Toggle
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(VizmoSurfaceElevated)
                            .border(
                                width = 1.dp,
                                color = if (isPaidPartnership) VizmoOrange else VizmoDivider,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = "Paid Partnership",
                                    tint = if (isPaidPartnership) VizmoOrange else VizmoTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Paid Partnership",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                    Text(
                                        text = "Show a clear Paid Partnership label on this ${if (isShortMode) "Short" else "video"}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = VizmoTextSecondary
                                        )
                                    )
                                }
                            }
                            Switch(
                                checked = isPaidPartnership,
                                onCheckedChange = { enabled ->
                                    isPaidPartnership = enabled
                                    if (!enabled) sponsorBrandName = ""
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = VizmoOrange,
                                    uncheckedThumbColor = VizmoTextSecondary,
                                    uncheckedTrackColor = VizmoChipSurface
                                ),
                                modifier = Modifier.testTag("upload_paid_partnership_switch")
                            )
                        }

                        if (isPaidPartnership) {
                            OutlinedTextField(
                                value = sponsorBrandName,
                                onValueChange = { sponsorBrandName = it.take(80) },
                                label = { Text("Sponsor / Brand Name (optional)") },
                                placeholder = { Text("e.g. Nova Audio Labs") },
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = VizmoOrange,
                                    unfocusedBorderColor = VizmoDivider,
                                    focusedLabelColor = VizmoOrange,
                                    unfocusedLabelColor = VizmoTextSecondary,
                                    focusedTextColor = VizmoTextPrimary,
                                    unfocusedTextColor = VizmoTextPrimary,
                                    cursorColor = VizmoOrange
                                ),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("upload_sponsor_brand_input")
                            )
                        }
                    }

                    if (!validationError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = validationError!!,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoLiveRed,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.testTag("upload_validation_error")
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Button(
                        onClick = {
                            val pendingTags = tagInput.split(",", "\n")
                                .map { it.trim().removePrefix("#").take(60) }
                                .filter { it.isNotBlank() }
                            val finalTags = (addedTags + pendingTags)
                                .distinctBy { com.example.data.VizmoSearchHelper.normalizeUnicode(it) }
                                .take(40)

                            val hasUrl = containsDisallowedUrl(title) ||
                                containsDisallowedUrl(description) ||
                                containsDisallowedUrl(locationTag) ||
                                finalTags.any { containsDisallowedUrl(it) }

                            val pickedCategory = selectedCategory

                            when {
                                hasUrl -> {
                                    validationError = "External copy-pasted URLs are not allowed. Upload original content only."
                                }
                                !isLive && selectedMediaUri == null -> {
                                    validationError = "Please select an original video file from your device before publishing."
                                }
                                pickedCategory == null -> {
                                    validationError = "Please select a mandatory content category from the dropdown."
                                }
                                else -> {
                                    validationError = null
                                    val resolvedDurationLabel = when {
                                        resolvedDurationMs > 0L -> formatPreviewMillis(resolvedDurationMs)
                                        else -> selectedMediaMeta?.durationLabel
                                    }
                                    val chosenThumbUri = customThumbnailInfo?.persistedUri
                                    val resolvedSponsorBrand = if (isPaidPartnership) {
                                        sponsorBrandName.trim().take(80).takeIf { it.isNotBlank() }
                                    } else null
                                    if (isShortMode) {
                                        onPublishShort(
                                            title,
                                            description,
                                            pickedCategory,
                                            locationTag,
                                            finalTags,
                                            selectedMediaUri,
                                            selectedMediaMeta?.displayName,
                                            chosenThumbUri,
                                            resolvedDurationLabel,
                                            isPaidPartnership,
                                            resolvedSponsorBrand
                                        )
                                    } else {
                                        onPublishVideo(
                                            title,
                                            description,
                                            pickedCategory,
                                            locationTag,
                                            finalTags,
                                            selectedMediaUri,
                                            selectedMediaMeta?.displayName,
                                            isLive,
                                            chosenThumbUri,
                                            resolvedDurationLabel,
                                            isPaidPartnership,
                                            resolvedSponsorBrand
                                        )
                                    }
                                }
                            }
                        },
                        enabled = !isRunningSafetyCheck,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLive) VizmoLiveRed else VizmoOrange,
                            contentColor = Color.White,
                            disabledContainerColor = VizmoOrange.copy(alpha = 0.55f),
                            disabledContentColor = Color.White
                        ),
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag(if (isShortMode) "publish_short_button" else "publish_video_button")
                    ) {
                        if (isRunningSafetyCheck) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = safetyCheckStatus ?: "AI Safety & Copyright Check...",
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = when {
                                    isLive -> "Start Live Broadcast"
                                    isShortMode -> "Upload Original Short"
                                    else -> "Upload Original Video"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateActionRow(
    icon: ImageVector,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(iconBg.copy(alpha = 0.18f))
                .border(1.dp, iconBg.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = iconBg,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = VizmoTextSecondary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsBottomSheet(
    notifications: List<NotificationItem>,
    hasPushPermission: Boolean = true,
    onRequestPushPermission: () -> Unit = {},
    onNotificationClick: (NotificationItem) -> Unit,
    onMarkAllReadClick: () -> Unit = {},
    onDeleteNotificationClick: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    var selectedFilter by remember {
        mutableStateOf(com.example.data.model.NotificationCategory.ALL)
    }
    val unreadCount = notifications.count { it.isUnread }
    val filteredNotifications = remember(notifications, selectedFilter) {
        if (selectedFilter == com.example.data.model.NotificationCategory.ALL) {
            notifications
        } else {
            notifications.filter { it.category == selectedFilter }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Notifications",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(VizmoOrange)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = unreadCount.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (unreadCount > 0) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onMarkAllReadClick)
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("mark_all_notifications_read_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DoneAll,
                                contentDescription = "Mark all read",
                                tint = VizmoOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Mark read",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_notifications_sheet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close notifications",
                            tint = VizmoTextSecondary
                        )
                    }
                }
            }

            if (!hasPushPermission) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(VizmoOrange.copy(alpha = 0.14f))
                        .border(1.dp, VizmoOrange.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onRequestPushPermission)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("enable_push_notifications_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Push Alerts",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Get instant FCM alerts for uploads, likes, comments & milestones.",
                            style = MaterialTheme.typography.bodySmall,
                            color = VizmoTextSecondary
                        )
                    }
                    Text(
                        text = "Turn On",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = com.example.data.model.NotificationCategory.entries,
                    key = { it.name }
                ) { category ->
                    val isSelected = selectedFilter == category
                    val categoryUnread = if (category == com.example.data.model.NotificationCategory.ALL) {
                        unreadCount
                    } else {
                        notifications.count { it.category == category && it.isUnread }
                    }
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isSelected) VizmoOrange else VizmoChipSurface)
                            .clickable { selectedFilter = category }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("notif_filter_${category.name.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = category.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = if (isSelected) Color.White else VizmoTextPrimary,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                        if (categoryUnread > 0 && category != com.example.data.model.NotificationCategory.ALL) {
                            Text(
                                text = categoryUnread.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = if (isSelected) Color.White else VizmoOrange,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
            if (filteredNotifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsNone,
                            contentDescription = null,
                            tint = VizmoTextSecondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (selectedFilter == com.example.data.model.NotificationCategory.ALL) {
                                "You're all caught up"
                            } else {
                                "No ${selectedFilter.label.lowercase()} alerts yet"
                            },
                            color = VizmoTextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(items = filteredNotifications, key = { it.id }) { item ->
                        val rowBg = if (item.isUnread) {
                            VizmoOrange.copy(alpha = 0.08f)
                        } else {
                            Color.Transparent
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(rowBg)
                                .clickable { onNotificationClick(item) }
                                .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp)
                                .testTag("notification_item_${item.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (item.isUnread) VizmoOrange else Color.Transparent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(modifier = Modifier.size(42.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color(item.channelColorHex)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = item.channelName.firstOrNull()?.uppercase() ?: "V",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }
                                val (badgeIcon, badgeColor) = when (item.category) {
                                    com.example.data.model.NotificationCategory.UPLOADS ->
                                        Icons.Filled.VideoLibrary to VizmoOrange
                                    com.example.data.model.NotificationCategory.ACTIVITY ->
                                        Icons.Filled.Favorite to Color(0xFFFF4D6D)
                                    com.example.data.model.NotificationCategory.MILESTONES ->
                                        Icons.Filled.EmojiEvents to Color(0xFFFFB300)
                                    else -> Icons.Filled.NotificationsActive to VizmoOrange
                                }
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .align(Alignment.BottomEnd)
                                        .clip(CircleShape)
                                        .background(badgeColor)
                                        .border(1.5.dp, VizmoSurfaceElevated, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = badgeIcon,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = if (item.isUnread) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.message.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = item.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VizmoTextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = item.timeAgo,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isUnread) VizmoOrange else VizmoTextSecondary
                                )
                            }
                            IconButton(
                                onClick = { onDeleteNotificationClick(item.id) },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("delete_notification_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete notification",
                                    tint = VizmoTextSecondary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VideoOptionsBottomSheet(
    video: VideoItem,
    isSavedWatchLater: Boolean,
    isSubscribed: Boolean,
    isOwnUpload: Boolean = false,
    onToggleWatchLater: () -> Unit,
    onToggleSubscribe: () -> Unit,
    onShare: () -> Unit,
    onDownload: () -> Unit,
    onEditSeo: (() -> Unit)? = null,
    onFixFlagged: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = video.title,
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
            OptionMenuItem(
                icon = if (isSavedWatchLater) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                label = if (isSavedWatchLater) "Remove from Watch Later" else "Save to Watch Later",
                tint = if (isSavedWatchLater) VizmoOrange else VizmoTextPrimary,
                onClick = {
                    onToggleWatchLater()
                    onDismiss()
                }
            )
            if (!isOwnUpload) {
                OptionMenuItem(
                    icon = Icons.Filled.Subscriptions,
                    label = if (isSubscribed) "Unsubscribe from ${video.channel.name}" else "Subscribe to ${video.channel.name}",
                    onClick = {
                        onToggleSubscribe()
                        onDismiss()
                    }
                )
            }
            val isOwnLiveReplay = isOwnUpload && video.isLiveReplay && !video.isLive && !video.isExpiredLiveReplay()
            val downloadLabel = if (isOwnLiveReplay) {
                val remaining = com.example.data.VizmoSearchHelper.formatLiveReplayTimeRemaining(video.expiresAtMillis)
                "Download Live Video (ডাউনলোড করুন) · $remaining"
            } else {
                "Download video"
            }
            OptionMenuItem(
                icon = Icons.Filled.DownloadForOffline,
                label = downloadLabel,
                tint = if (isOwnLiveReplay) VizmoOrange else VizmoTextPrimary,
                onClick = {
                    onDownload()
                    onDismiss()
                },
                modifier = if (isOwnLiveReplay) Modifier.testTag("options_download_live_replay") else Modifier
            )
            OptionMenuItem(
                icon = Icons.Filled.Share,
                label = "Share",
                onClick = {
                    onShare()
                    onDismiss()
                }
            )
            if (isOwnUpload && video.isFlaggedForCorrection && onFixFlagged != null) {
                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
                OptionMenuItem(
                    icon = Icons.Filled.Edit,
                    label = "Fix / Edit & Re-submit (সংশোধন করুন)",
                    tint = VizmoOrange,
                    onClick = {
                        onDismiss()
                        onFixFlagged()
                    },
                    modifier = Modifier.testTag("options_fix_flagged_video")
                )
            }
            if (isOwnUpload && onEditSeo != null) {
                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
                OptionMenuItem(
                    icon = Icons.Filled.Tag,
                    label = "Edit Search Keywords & SEO (সার্চ কিওয়ার্ড)",
                    tint = VizmoOrange,
                    onClick = {
                        onDismiss()
                        onEditSeo()
                    },
                    modifier = Modifier.testTag("options_edit_video_seo")
                )
            }
            if (isOwnUpload && onDelete != null) {
                HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
                OptionMenuItem(
                    icon = Icons.Outlined.DeleteOutline,
                    label = "Delete video",
                    tint = VizmoLiveRed,
                    onClick = {
                        onDismiss()
                        onDelete()
                    },
                    modifier = Modifier.testTag("options_delete_video")
                )
            }
        }
    }
}

@Composable
private fun OptionMenuItem(
    icon: ImageVector,
    label: String,
    tint: Color = VizmoTextPrimary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = tint,
                fontSize = 15.sp
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShortCommentsBottomSheet(
    shortItem: ShortItem,
    comments: List<com.example.data.model.VideoComment>,
    userInitials: String,
    isCloudSynced: Boolean = true,
    isPostingComment: Boolean = false,
    onSignInPrompt: () -> Unit = {},
    onAddComment: (String) -> Unit,
    onToggleCommentLike: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val commentsListState = rememberLazyListState()
    var commentDraft by remember(shortItem.id) { mutableStateOf("") }
    val displayCount = maxOf(shortItem.commentsCount, comments.size)
    val canSubmit = commentDraft.isNotBlank() && !isPostingComment

    LaunchedEffect(comments.firstOrNull()?.id) {
        if (comments.isNotEmpty()) {
            runCatching { commentsListState.animateScrollToItem(0) }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .testTag("short_comments_sheet")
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
                    Text(
                        text = "Comments · ${formatCompactCount(displayCount)}",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    if (isCloudSynced) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(VizmoOrange.copy(alpha = 0.16f))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "Live",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close comments",
                        tint = VizmoTextSecondary
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
            Spacer(modifier = Modifier.height(8.dp))

            if (comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "No comments yet",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                        Text(
                            text = "Be the first to drop a comment on this Short!",
                            style = MaterialTheme.typography.bodySmall,
                            color = VizmoTextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = commentsListState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items = comments, key = { it.id }) { comment ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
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
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { onToggleCommentLike(comment.id) }
                                        .padding(horizontal = 4.dp, vertical = 4.dp)
                                        .testTag("short_comment_like_${comment.id}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (comment.isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                                        contentDescription = "Like comment",
                                        tint = if (comment.isLiked) VizmoOrange else VizmoTextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    if (comment.likesCount > 0) {
                                        Text(
                                            text = formatCompactCount(comment.likesCount),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (comment.isLiked) VizmoOrange else VizmoTextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
            Spacer(modifier = Modifier.height(10.dp))

            if (!isCloudSynced) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(VizmoSurface)
                        .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sign in with Google to post comments",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.Medium
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            onDismiss()
                            onSignInPrompt()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VizmoOrange,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("short_comment_signin_button")
                    ) {
                        Text("Sign in", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
                // Pinned Real-Time Comment Composer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(VizmoSurface)
                        .border(
                            width = 1.dp,
                            color = if (commentDraft.isNotBlank()) VizmoOrange.copy(alpha = 0.75f) else VizmoDivider,
                            shape = RoundedCornerShape(24.dp)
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
                                text = "Add a comment...",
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
                                    if (canSubmit) {
                                        val toSend = commentDraft.trim()
                                        commentDraft = ""
                                        onAddComment(toSend)
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("short_comment_input")
                        )
                    }
                    IconButton(
                        onClick = {
                            if (canSubmit) {
                                val toSend = commentDraft.trim()
                                commentDraft = ""
                                onAddComment(toSend)
                            }
                        },
                        enabled = canSubmit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("short_comment_send")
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
                                contentDescription = "Post comment",
                                tint = if (commentDraft.isNotBlank()) VizmoOrange else VizmoTextSecondary.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateChannelBottomSheet(
    initialName: String,
    initialHandle: String,
    onCreateChannel: (channelName: String, handle: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var channelName by remember(initialName) { mutableStateOf(initialName) }
    var channelHandle by remember(initialHandle) { mutableStateOf(initialHandle) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("create_channel_bottom_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Create your Vizmo channel",
                    style = MaterialTheme.typography.titleLarge.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = VizmoTextSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Set up your public creator profile to upload videos & Shorts, track Studio analytics, and monitor AdSense/AdMob monetization.",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 18.sp
                )
            )
            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = channelName,
                onValueChange = { channelName = it },
                label = { Text("Channel name") },
                placeholder = { Text("Sonali Studio") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VizmoOrange,
                    focusedLabelColor = VizmoOrange,
                    cursorColor = VizmoOrange,
                    unfocusedBorderColor = VizmoDivider,
                    focusedTextColor = VizmoTextPrimary,
                    unfocusedTextColor = VizmoTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_channel_name_input")
            )

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = channelHandle,
                onValueChange = { channelHandle = it },
                label = { Text("Handle") },
                placeholder = { Text("@sonali_vizmo") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VizmoOrange,
                    focusedLabelColor = VizmoOrange,
                    cursorColor = VizmoOrange,
                    unfocusedBorderColor = VizmoDivider,
                    focusedTextColor = VizmoTextPrimary,
                    unfocusedTextColor = VizmoTextPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_channel_handle_input")
            )

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = { onCreateChannel(channelName, channelHandle) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("confirm_create_channel_button")
            ) {
                Text("Create channel", fontWeight = FontWeight.Bold)
            }
        }
    }
}

private suspend fun copyPickedProfileImageToInternalStorage(
    context: Context,
    sourceUri: Uri,
    filePrefix: String
): String? = withContext(Dispatchers.IO) {
    try {
        val dir = File(context.filesDir, "profile_media").apply { mkdirs() }
        val targetFile = File(dir, "${filePrefix}_${System.currentTimeMillis()}.jpg")
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            targetFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
        if (targetFile.exists() && targetFile.length() > 0L) {
            Uri.fromFile(targetFile).toString()
        } else {
            sourceUri.toString()
        }
    } catch (_: Throwable) {
        sourceUri.toString()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileBottomSheet(
    userProfile: UserProfile,
    onSaveProfile: (
        channelName: String,
        handle: String,
        bio: String,
        avatarPhotoUri: String?,
        coverPhotoUri: String?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var channelName by remember(userProfile.name) { mutableStateOf(userProfile.name) }
    var channelHandle by remember(userProfile.handle) { mutableStateOf(userProfile.handle) }
    var bio by remember(userProfile.bio) { mutableStateOf(userProfile.bio) }
    var avatarUri by remember(userProfile.avatarPhotoUri) { mutableStateOf(userProfile.avatarPhotoUri) }
    var coverUri by remember(userProfile.coverPhotoUri) { mutableStateOf(userProfile.coverPhotoUri) }
    var nameError by remember { mutableStateOf<String?>(null) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                avatarUri = copyPickedProfileImageToInternalStorage(context, pickedUri, "avatar")
            }
        }
    }

    val coverPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { pickedUri ->
        if (pickedUri != null) {
            scope.launch {
                coverUri = copyPickedProfileImageToInternalStorage(context, pickedUri, "cover")
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VizmoOrange,
        focusedLabelColor = VizmoOrange,
        cursorColor = VizmoOrange,
        unfocusedBorderColor = VizmoDivider,
        focusedTextColor = VizmoTextPrimary,
        unfocusedTextColor = VizmoTextPrimary
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("edit_profile_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Filled.Edit,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Customize Channel & Profile",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = VizmoTextSecondary
                    )
                }
            }

            // Cover Photo Banner Picker
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF28160C), Color(0xFF141414), VizmoOrange.copy(alpha = 0.5f))
                        )
                    )
                    .border(1.dp, VizmoOrange.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .clickable {
                        coverPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("pick_cover_photo_button"),
                contentAlignment = Alignment.Center
            ) {
                if (!coverUri.isNullOrBlank()) {
                    AsyncImage(
                        model = coverUri,
                        contentDescription = "Channel cover photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(112.dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(112.dp)
                            .background(Color.Black.copy(alpha = 0.35f))
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.62f))
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (coverUri.isNullOrBlank()) "Add cover photo" else "Change cover photo",
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }

            // Profile Picture Picker Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(VizmoOrange)
                        .border(2.dp, VizmoOrange.copy(alpha = 0.6f), CircleShape)
                        .clickable {
                            avatarPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("pick_avatar_photo_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = userProfile.avatarInitials,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 22.sp,
                        color = Color.White
                    )
                    if (!avatarUri.isNullOrBlank()) {
                        AsyncImage(
                            model = avatarUri,
                            contentDescription = "Profile photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(VizmoSurfaceElevated)
                            .border(1.dp, VizmoOrange, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoCamera,
                            contentDescription = "Change profile photo",
                            tint = VizmoOrange,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Profile Picture",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Tap the avatar to choose a photo cleanly via Android Photo Picker.",
                        style = MaterialTheme.typography.bodySmall,
                        color = VizmoTextSecondary
                    )
                    if (!avatarUri.isNullOrBlank() || !coverUri.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (!avatarUri.isNullOrBlank()) {
                                Text(
                                    text = "Reset avatar",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = VizmoOrange,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.clickable { avatarUri = null }
                                )
                            }
                            if (!coverUri.isNullOrBlank()) {
                                Text(
                                    text = "Reset cover",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = VizmoOrange,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    modifier = Modifier.clickable { coverUri = null }
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = channelName,
                onValueChange = {
                    channelName = it.take(80)
                    if (nameError != null) nameError = null
                },
                label = { Text("Channel / Display name *") },
                placeholder = { Text("Sonali Studio") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_name_input")
            )

            OutlinedTextField(
                value = channelHandle,
                onValueChange = { channelHandle = it.take(60) },
                label = { Text("Handle") },
                placeholder = { Text("@sonali_vizmo") },
                singleLine = true,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_handle_input")
            )

            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it.take(500) },
                label = { Text("Channel bio / About (${bio.length}/500)") },
                placeholder = { Text("Share what you create on Vizmo, filming schedule, or gear...") },
                minLines = 3,
                maxLines = 4,
                colors = fieldColors,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edit_profile_bio_input")
            )

            if (!nameError.isNullOrBlank()) {
                Text(
                    text = nameError!!,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoLiveRed,
                        fontWeight = FontWeight.SemiBold
                    )
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    if (channelName.trim().isEmpty()) {
                        nameError = "Channel name cannot be empty."
                    } else {
                        onSaveProfile(channelName, channelHandle, bio, avatarUri, coverUri)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("save_profile_button")
            ) {
                Text("Save profile changes", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionsManageBottomSheet(
    subscribedChannels: List<Channel>,
    onOpenChannel: (String) -> Unit,
    onToggleSubscribe: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
                .testTag("subscriptions_manage_sheet")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Subscriptions,
                        contentDescription = null,
                        tint = VizmoOrange,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Subscriptions (${subscribedChannels.size})",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close",
                        tint = VizmoTextSecondary
                    )
                }
            }
            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)
            if (subscribedChannels.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Follow channels from Home or Search to track them here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VizmoTextSecondary
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth()) {
                    items(items = subscribedChannels, key = { "sub_mgr_${it.id}" }) { channel ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenChannel(channel.id)
                                    onDismiss()
                                }
                                .padding(horizontal = 18.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                ChannelAvatar(channel = channel, size = 44.dp)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = channel.name,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            color = VizmoTextPrimary,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${channel.handle} · ${channel.subscriberCountLabel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VizmoTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedButton(
                                onClick = { onToggleSubscribe(channel.id) },
                                border = androidx.compose.foundation.BorderStroke(1.dp, VizmoDivider),
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = "Subscribed",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreBottomSheet(
    selectedCategory: VideoCategory,
    filteredVideos: List<VideoItem>,
    filteredShorts: List<ShortItem>,
    onCategorySelected: (VideoCategory) -> Unit,
    onTopicSearchClick: (String) -> Unit,
    onOpenFullSearch: () -> Unit,
    onVideoClick: (VideoItem) -> Unit,
    onShortClick: (ShortItem) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val topicTags = remember {
        listOf("Lofi", "Vlogs", "Entertainment", "Shorts", "Tech", "Gaming", "Devotional", "4K Nature", "Podcasts", "Live")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Explore Vizmo",
                        style = MaterialTheme.typography.titleLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = "Browse real-time Firebase streams by category & topic",
                        style = MaterialTheme.typography.bodySmall,
                        color = VizmoTextSecondary
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_explore_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close explore",
                        tint = VizmoTextSecondary
                    )
                }
            }

            // Quick Search Launcher inside Explore
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(24.dp))
                    .background(VizmoChipSurface)
                    .clickable {
                        onDismiss()
                        onOpenFullSearch()
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("explore_search_launcher"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Search video titles, keywords, topics, creators...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = VizmoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Horizontal Category Filter Tabs in Explore screen
            CategoryFilterBar(
                selectedCategory = selectedCategory,
                onCategorySelected = onCategorySelected,
                showExploreButton = false
            )

            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = topicTags, key = { "explore_topic_$it" }) { topic ->
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .background(VizmoOrange.copy(alpha = 0.14f))
                            .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                            .clickable {
                                onDismiss()
                                onTopicSearchClick(topic)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("explore_topic_$topic"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tag,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp)
            ) {
                if (selectedCategory == VideoCategory.SHORTS && filteredShorts.isNotEmpty()) {
                    items(items = filteredShorts, key = { "exp_short_${it.id}" }) { shortItem ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onShortClick(shortItem)
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(46.dp)
                                    .aspectRatio(9f / 16f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(shortItem.creator.avatarColorHex))
                            ) {
                                ShortThumbnailArtwork(short = shortItem, modifier = Modifier.fillMaxSize())
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = shortItem.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${shortItem.creator.name} · ${formatCompactCount(shortItem.viewCount.toInt())} views · Shorts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VizmoTextSecondary
                                )
                            }
                        }
                    }
                }
                items(items = filteredVideos, key = { "exp_vid_${it.id}" }) { video ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onVideoClick(video)
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("explore_video_row_${video.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(112.dp)
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(VizmoChipSurface)
                        ) {
                            VideoThumbnailArtwork(
                                video = video,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = video.title,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${video.channel.name} · ${video.viewsCountLabel} · ${video.category.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
