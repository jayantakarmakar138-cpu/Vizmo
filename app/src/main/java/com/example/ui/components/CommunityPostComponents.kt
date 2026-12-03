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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.compose.AsyncImagePainter
import coil.request.ImageRequest
import com.example.data.PhotoPostStorageUploader
import com.example.data.SelectedPostImageInfo
import com.example.data.model.CreatorPost
import com.example.data.model.VideoComment
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

private const val MIN_FEED_PHOTO_ASPECT_RATIO = 0.75f
private const val MAX_FEED_PHOTO_ASPECT_RATIO = 1.91f

@Composable
fun CreatePostFormContent(
    isPublishingPost: Boolean,
    postUploadProgress: Float,
    postUploadStatusMessage: String?,
    onPublishPost: (text: String, imageUri: Uri?, tags: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var postText by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedImageInfo by remember { mutableStateOf<SelectedPostImageInfo?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            selectedImageUri = uri
            validationError = null
        }
    }

    LaunchedEffect(selectedImageUri) {
        val uri = selectedImageUri
        selectedImageInfo = if (uri != null) {
            PhotoPostStorageUploader.inspectSelectedPostImage(context, uri).getOrNull()
        } else {
            null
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("create_post_form"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Gallery Image Picker + Clear Pre-Publish Preview
        val activeImageUri = selectedImageUri
        if (activeImageUri != null) {
            val previewRatio = (selectedImageInfo?.aspectRatio ?: (4f / 3f))
                .coerceIn(MIN_FEED_PHOTO_ASPECT_RATIO, MAX_FEED_PHOTO_ASPECT_RATIO)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoOrange.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                    .testTag("create_post_image_preview")
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(previewRatio)
                        .background(Color(0xFF0F0F11)),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(activeImageUri)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Selected post photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Top-left photo metadata pill
                    val metaText = selectedImageInfo?.let { info ->
                        listOfNotNull(
                            info.resolutionLabel.takeIf { it.isNotBlank() },
                            info.sizeLabel.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                    }.orEmpty().ifBlank { "Gallery photo ready" }

                    Box(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.72f))
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }

                    // Top-right remove button (48dp touch target)
                    if (!isPublishingPost) {
                        IconButton(
                            onClick = {
                                selectedImageUri = null
                                selectedImageInfo = null
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("create_post_remove_photo_button")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.76f))
                                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove selected photo",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Compressed JPEG · Uploads to community_posts",
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !isPublishingPost,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_post_change_photo_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PhotoLibrary,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Change",
                            color = VizmoOrange,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoSurface)
                    .border(
                        width = 1.dp,
                        color = VizmoOrange.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(enabled = !isPublishingPost) {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .padding(14.dp)
                    .testTag("create_post_pick_photo_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(VizmoOrange.copy(alpha = 0.16f))
                        .border(1.dp, VizmoOrange.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Image,
                        contentDescription = "Select image from gallery",
                        tint = VizmoOrange,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Select photo from gallery",
                        style = MaterialTheme.typography.titleSmall.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Preview before posting · Auto-compressed for fast feed loading",
                        style = MaterialTheme.typography.bodySmall,
                        color = VizmoTextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(VizmoOrange.copy(alpha = 0.18f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Gallery",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        // 2. Post Text Input
        OutlinedTextField(
            value = postText,
            onValueChange = { incoming ->
                postText = incoming.take(2000)
                if (validationError != null) validationError = null
            },
            enabled = !isPublishingPost,
            label = { Text("Share an update with your community") },
            placeholder = { Text("Behind the scenes, studio update, poll question, or photo caption...") },
            minLines = 3,
            maxLines = 6,
            supportingText = {
                Text(
                    text = "${postText.length}/2000",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary
                )
            },
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_post_text_input")
        )

        // 3. Optional Tags
        OutlinedTextField(
            value = tagsText,
            onValueChange = { tagsText = it.take(240) },
            enabled = !isPublishingPost,
            label = { Text("Topics / hashtags (optional, comma separated)") },
            placeholder = { Text("e.g. behindthescenes, photography, announcement") },
            singleLine = true,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("create_post_tags_input")
        )

        // 4. Upload & Compression Progress Indicator
        if (isPublishingPost) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoOrange.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
                    .testTag("create_post_upload_progress"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = postUploadStatusMessage ?: "Uploading photo...",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${(postUploadProgress.coerceIn(0f, 1f) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                LinearProgressIndicator(
                    progress = { postUploadProgress.coerceIn(0.05f, 1f) },
                    color = VizmoOrange,
                    trackColor = VizmoDivider,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(4.dp))
                )
            }
        }

        if (!validationError.isNullOrBlank()) {
            Text(
                text = validationError!!,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoLiveRed,
                    fontWeight = FontWeight.SemiBold
                ),
                modifier = Modifier.testTag("create_post_validation_error")
            )
        }

        // 5. Publish CTA Button
        Button(
            onClick = {
                val trimmedText = postText.trim()
                if (trimmedText.isBlank() && selectedImageUri == null) {
                    validationError = "Please add a photo or write a message before posting."
                } else {
                    validationError = null
                    val parsedTags = tagsText.split(",", " ")
                        .map { it.trim().removePrefix("#").take(60) }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(20)
                    onPublishPost(trimmedText, selectedImageUri, parsedTags)
                }
            },
            enabled = !isPublishingPost,
            colors = ButtonDefaults.buttonColors(
                containerColor = VizmoOrange,
                contentColor = Color.White,
                disabledContainerColor = VizmoOrange.copy(alpha = 0.55f),
                disabledContentColor = Color.White
            ),
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("publish_community_post_button")
        ) {
            if (isPublishingPost) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = postUploadStatusMessage ?: "Publishing...",
                    fontWeight = FontWeight.Bold
                )
            } else {
                Text(
                    text = if (selectedImageUri != null) "Publish Photo Post" else "Publish Community Post",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommunityPostCard(
    post: CreatorPost,
    isLiked: Boolean,
    isOwnPost: Boolean,
    onAuthorClick: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showFullPhotoLightbox by remember(post.id) { mutableStateOf(false) }
    val displayAuthorName = post.creatorName.ifBlank { "Vizmo Creator" }
    val displayAuthorHandle = post.creatorHandle.ifBlank { "@vizmo_creator" }
    val initials = remember(displayAuthorName) {
        displayAuthorName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "VC" }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
            .padding(14.dp)
            .testTag("community_post_card_${post.id}"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Author Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onAuthorClick)
                    .testTag("community_post_author_${post.id}")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color(post.creatorAvatarColorHex)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initials,
                        fontFamily = OutfitFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    if (!post.creatorAvatarPhotoUri.isNullOrBlank()) {
                        AsyncImage(
                            model = post.creatorAvatarPhotoUri,
                            contentDescription = "$displayAuthorName avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayAuthorName,
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$displayAuthorHandle · ${post.timeAgo}",
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val badge = post.badgeLabel?.takeIf { it.isNotBlank() }
                    ?: if (post.isPhotoPost) "Photo" else "Community"
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(VizmoOrange.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                if (isOwnPost && onDeleteClick != null) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete community post",
                            tint = VizmoTextSecondary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Post Text Body
        if (post.text.isNotBlank()) {
            Text(
                text = post.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = VizmoTextPrimary,
                    fontSize = 14.5.sp,
                    lineHeight = 21.sp
                ),
                modifier = Modifier.testTag("community_post_text_${post.id}")
            )
        }

        // Uploaded Photo with Proper Aspect Ratio
        val imageUrl = post.imageUrl?.takeIf { it.isNotBlank() }
        if (imageUrl != null) {
            var resolvedAspectRatio by remember(post.id, imageUrl, post.imageAspectRatio) {
                mutableFloatStateOf(
                    (post.imageAspectRatio ?: (4f / 3f))
                        .coerceIn(MIN_FEED_PHOTO_ASPECT_RATIO, MAX_FEED_PHOTO_ASPECT_RATIO)
                )
            }
            var rawIntrinsicRatio by remember(post.id, imageUrl, post.imageAspectRatio) {
                mutableFloatStateOf(post.imageAspectRatio ?: (4f / 3f))
            }
            var imageState by remember(post.id, imageUrl) {
                mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty)
            }
            val needsFitInsideFrame = rawIntrinsicRatio < MIN_FEED_PHOTO_ASPECT_RATIO ||
                rawIntrinsicRatio > MAX_FEED_PHOTO_ASPECT_RATIO

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(resolvedAspectRatio)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFF101012))
                    .border(0.5.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .clickable { showFullPhotoLightbox = true }
                    .testTag("community_post_photo_${post.id}"),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = if (post.text.isNotBlank()) {
                        "Community post photo: ${post.text.take(80)}"
                    } else {
                        "Community post photo by $displayAuthorName"
                    },
                    contentScale = if (needsFitInsideFrame) ContentScale.Fit else ContentScale.Crop,
                    onState = { state ->
                        imageState = state
                        if (state is AsyncImagePainter.State.Success) {
                            val d = state.result.drawable
                            if (d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
                                val naturalRatio = d.intrinsicWidth.toFloat() / d.intrinsicHeight.toFloat()
                                rawIntrinsicRatio = naturalRatio
                                resolvedAspectRatio = naturalRatio.coerceIn(
                                    MIN_FEED_PHOTO_ASPECT_RATIO,
                                    MAX_FEED_PHOTO_ASPECT_RATIO
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                when (imageState) {
                    is AsyncImagePainter.State.Loading -> {
                        CircularProgressIndicator(
                            color = VizmoOrange,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    is AsyncImagePainter.State.Error -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BrokenImage,
                                contentDescription = "Photo unavailable",
                                tint = VizmoTextSecondary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Unable to load photo",
                                style = MaterialTheme.typography.labelMedium,
                                color = VizmoTextSecondary
                            )
                        }
                    }
                    else -> Unit
                }
            }

            if (showFullPhotoLightbox) {
                PhotoPostLightboxDialog(
                    imageUrl = imageUrl,
                    caption = post.text,
                    authorName = displayAuthorName,
                    onDismiss = { showFullPhotoLightbox = false }
                )
            }
        }

        // Optional Hashtag Pills
        if (post.keywords.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                post.keywords.take(5).forEach { tag ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(VizmoChipSurface)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "#${tag.removePrefix("#")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                    }
                }
            }
        }

        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

        // Action Bar (48dp touch targets)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onLikeClick)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("post_like_button_${post.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = if (isLiked) "Unlike post" else "Like post",
                        tint = if (isLiked) VizmoOrange else VizmoTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = formatCompactCount(post.likesCount),
                        style = MaterialTheme.typography.labelLarge.copy(
                            color = if (isLiked) VizmoOrange else VizmoTextSecondary,
                            fontWeight = if (isLiked) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }

                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(onClick = onCommentClick)
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                        .testTag("post_comment_button_${post.id}"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Forum,
                        contentDescription = "Open post comments",
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = formatCompactCount(post.commentsCount),
                        style = MaterialTheme.typography.labelLarge,
                        color = VizmoTextSecondary
                    )
                }
            }

            IconButton(
                onClick = onShareClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("post_share_button_${post.id}")
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share community post",
                    tint = VizmoTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PhotoPostLightboxDialog(
    imageUrl: String,
    caption: String,
    authorName: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .clickable(onClick = onDismiss)
                .testTag("photo_post_lightbox")
        ) {
            AsyncImage(
                model = imageUrl,
                contentDescription = "Full size photo by $authorName",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 56.dp, horizontal = 8.dp)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("close_photo_lightbox_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close full-screen photo",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            if (caption.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "$authorName · $caption",
                        style = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostCommentsBottomSheet(
    post: CreatorPost,
    comments: List<VideoComment>,
    onAddComment: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentDraft by remember(post.id) { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurfaceElevated,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp)
                .testTag("post_comments_sheet")
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Comments (${maxOf(post.commentsCount, comments.size)})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = post.creatorName.ifBlank { "Community Post" },
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
            Spacer(modifier = Modifier.height(10.dp))

            if (comments.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No comments yet. Start the conversation!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = VizmoTextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(items = comments, key = { it.id }) { comment ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                                    text = comment.authorInitials,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = Color.White
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${comment.authorName} · ${comment.timeAgo}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VizmoTextSecondary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = comment.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        color = VizmoTextPrimary,
                                        lineHeight = 19.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { commentDraft = it.take(1000) },
                    placeholder = { Text("Add a comment...") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = VizmoOrange,
                        unfocusedBorderColor = VizmoDivider,
                        focusedTextColor = VizmoTextPrimary,
                        unfocusedTextColor = VizmoTextPrimary,
                        cursorColor = VizmoOrange
                    ),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("post_comment_input")
                )
                IconButton(
                    onClick = {
                        val trimmed = commentDraft.trim()
                        if (trimmed.isNotBlank()) {
                            onAddComment(trimmed)
                            commentDraft = ""
                        }
                    },
                    enabled = commentDraft.isNotBlank(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(if (commentDraft.isNotBlank()) VizmoOrange else VizmoChipSurface)
                        .testTag("post_comment_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send comment",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
