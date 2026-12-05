package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.MonetizationOn
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.example.data.SelectedSupportScreenshotInfo
import com.example.data.SupportScreenshotStorageUploader
import com.example.data.model.SUPPORT_DESCRIPTION_MAX_CHARS
import com.example.data.model.SupportIssueCategory
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketStatus
import com.example.data.model.buildSupportDeviceInfo
import com.example.data.model.formatSupportTicketRelativeTime
import com.example.ui.theme.VizmoActionOrange
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoInfoBlue
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeGlow
import com.example.ui.theme.VizmoSuccessGreen
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoTextMuted
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupportTicketsBottomSheet(
    tickets: List<SupportTicket>,
    isSubmitting: Boolean,
    uploadProgress: Float,
    uploadStatusMessage: String?,
    onDismiss: () -> Unit,
    onSubmitTicket: (
        category: SupportIssueCategory,
        description: String,
        screenshotUri: Uri?,
        onSuccessReset: () -> Unit
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedCategory by remember { mutableStateOf(SupportIssueCategory.APP_BUG_CRASH) }
    var categoryDropdownExpanded by remember { mutableStateOf(false) }
    var description by rememberSaveable { mutableStateOf("") }
    var selectedScreenshot by remember { mutableStateOf<SelectedSupportScreenshotInfo?>(null) }
    var screenshotError by remember { mutableStateOf<String?>(null) }
    var ticketStatusFilter by remember { mutableStateOf<SupportTicketStatus?>(null) }
    var previewScreenshotModel by remember { mutableStateOf<Any?>(null) }

    val deviceInfo = remember { buildSupportDeviceInfo() }

    val screenshotPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            screenshotError = null
            scope.launch {
                SupportScreenshotStorageUploader.inspectSelectedScreenshot(context, uri)
                    .onSuccess { info ->
                        selectedScreenshot = info
                    }
                    .onFailure { err ->
                        screenshotError = err.message ?: "Could not load selected screenshot."
                        onShowMessage(screenshotError!!)
                    }
            }
        }
    }

    val filteredTickets = remember(tickets, ticketStatusFilter) {
        if (ticketStatusFilter == null) tickets
        else tickets.filter { it.status == ticketStatusFilter }
    }

    val openCount = remember(tickets) { tickets.count { it.status == SupportTicketStatus.OPEN } }
    val inProgressCount = remember(tickets) { tickets.count { it.status == SupportTicketStatus.IN_PROGRESS } }
    val resolvedCount = remember(tickets) { tickets.count { it.status == SupportTicketStatus.RESOLVED } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoBackground,
        contentColor = VizmoTextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(VizmoDivider)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = VizmoActionOrange.copy(alpha = 0.14f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.SupportAgent,
                            contentDescription = "Vizmo Support",
                            tint = VizmoActionOrange,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Help & Support",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = VizmoTextPrimary
                    )
                    Text(
                        text = "Report a Problem (সমস্যা জানান)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = VizmoActionOrange
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("support_sheet_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Help and Support",
                        tint = VizmoTextSecondary
                    )
                }
            }

            HorizontalDivider(color = VizmoDivider)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Report a Problem Form Card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = VizmoSurface,
                    border = BorderStroke(1.dp, VizmoDivider)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Submit a Technical Issue",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VizmoTextPrimary
                            )
                            Text(
                                text = "Describe your bug or problem in Bengali or English. Our team replies right here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary
                            )
                        }

                        // 1. Issue Category Dropdown
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Issue Category",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = VizmoTextPrimary
                            )
                            ExposedDropdownMenuBox(
                                expanded = categoryDropdownExpanded,
                                onExpandedChange = {
                                    if (!isSubmitting) {
                                        categoryDropdownExpanded = !categoryDropdownExpanded
                                    }
                                }
                            ) {
                                OutlinedTextField(
                                    value = selectedCategory.label,
                                    onValueChange = {},
                                    readOnly = true,
                                    enabled = !isSubmitting,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = categoryIconFor(selectedCategory),
                                            contentDescription = null,
                                            tint = VizmoActionOrange,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(
                                            expanded = categoryDropdownExpanded
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = VizmoBackground,
                                        unfocusedContainerColor = VizmoBackground,
                                        focusedBorderColor = VizmoActionOrange,
                                        unfocusedBorderColor = VizmoDivider,
                                        focusedTextColor = VizmoTextPrimary,
                                        unfocusedTextColor = VizmoTextPrimary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                        .testTag("support_category_dropdown")
                                )

                                ExposedDropdownMenu(
                                    expanded = categoryDropdownExpanded,
                                    onDismissRequest = { categoryDropdownExpanded = false },
                                    containerColor = VizmoBackground
                                ) {
                                    SupportIssueCategory.entries.forEach { category ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = category.label,
                                                    fontWeight = if (category == selectedCategory) {
                                                        FontWeight.Bold
                                                    } else {
                                                        FontWeight.Medium
                                                    },
                                                    color = if (category == selectedCategory) {
                                                        VizmoActionOrange
                                                    } else {
                                                        VizmoTextPrimary
                                                    }
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = categoryIconFor(category),
                                                    contentDescription = null,
                                                    tint = if (category == selectedCategory) {
                                                        VizmoActionOrange
                                                    } else {
                                                        VizmoTextSecondary
                                                    },
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            },
                                            onClick = {
                                                selectedCategory = category
                                                categoryDropdownExpanded = false
                                            },
                                            modifier = Modifier.testTag("support_category_option_${category.name.lowercase()}")
                                        )
                                    }
                                }
                            }
                        }

                        // 2. Problem Description Box (up to 1000 chars)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Problem Description",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VizmoTextPrimary
                                )
                                Text(
                                    text = "${description.length}/$SUPPORT_DESCRIPTION_MAX_CHARS",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        description.length >= SUPPORT_DESCRIPTION_MAX_CHARS -> VizmoLiveRed
                                        description.length >= 850 -> VizmoActionOrange
                                        else -> VizmoTextMuted
                                    },
                                    modifier = Modifier.testTag("support_description_counter")
                                )
                            }

                            OutlinedTextField(
                                value = description,
                                onValueChange = { next ->
                                    if (next.length <= SUPPORT_DESCRIPTION_MAX_CHARS) {
                                        description = next
                                    } else {
                                        description = next.take(SUPPORT_DESCRIPTION_MAX_CHARS)
                                    }
                                },
                                enabled = !isSubmitting,
                                placeholder = {
                                    Text(
                                        text = "Write your problem clearly in Bengali (বাংলা) or English...\nExample: Video upload stops at 70% or payout status not updating.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = VizmoTextMuted
                                    )
                                },
                                minLines = 4,
                                maxLines = 8,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = VizmoBackground,
                                    unfocusedContainerColor = VizmoBackground,
                                    focusedBorderColor = VizmoActionOrange,
                                    unfocusedBorderColor = VizmoDivider,
                                    focusedTextColor = VizmoTextPrimary,
                                    unfocusedTextColor = VizmoTextPrimary,
                                    cursorColor = VizmoActionOrange
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("support_description_input")
                            )
                        }

                        // 3. Attach Screenshot (Optional, Max 1 Image)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Attach Screenshot (Optional)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VizmoTextPrimary
                                )
                                Text(
                                    text = "Max 1 image · <200KB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VizmoTextMuted
                                )
                            }

                            val screenshot = selectedScreenshot
                            if (screenshot == null) {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = !isSubmitting) {
                                            screenshotPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                        .testTag("support_attach_screenshot_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = VizmoBackground,
                                    border = BorderStroke(1.dp, VizmoDivider)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = VizmoActionOrange.copy(alpha = 0.12f),
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                                    contentDescription = "Attach screenshot",
                                                    tint = VizmoActionOrange,
                                                    modifier = Modifier.size(22.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Upload screenshot from gallery",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = VizmoTextPrimary
                                            )
                                            Text(
                                                text = "Auto-compressed (max 720px, JPEG 60%, under 200KB)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VizmoTextSecondary
                                            )
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                    color = VizmoBackground,
                                    border = BorderStroke(1.dp, VizmoActionOrange.copy(alpha = 0.45f))
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(176.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(VizmoChipSurface)
                                        ) {
                                            AsyncImage(
                                                model = screenshot.uri,
                                                contentDescription = "Selected support screenshot preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(176.dp)
                                                    .clickable {
                                                        previewScreenshotModel = screenshot.uri
                                                    }
                                            )

                                            // High-contrast Remove (X) button
                                            Surface(
                                                shape = CircleShape,
                                                color = VizmoTextPrimary.copy(alpha = 0.85f),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(8.dp)
                                                    .size(48.dp)
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        if (!isSubmitting) {
                                                            selectedScreenshot = null
                                                            screenshotError = null
                                                        }
                                                    },
                                                    enabled = !isSubmitting,
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("support_remove_screenshot_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Close,
                                                        contentDescription = "Remove screenshot",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = screenshot.displayName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = VizmoTextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Will optimize to ≤720px · JPEG 60% · <200KB",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = VizmoSuccessGreen
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    screenshotPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                enabled = !isSubmitting,
                                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                                shape = RoundedCornerShape(10.dp),
                                                border = BorderStroke(1.dp, VizmoDivider)
                                            ) {
                                                Text(
                                                    text = "Change",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = VizmoTextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!screenshotError.isNullOrBlank()) {
                                Text(
                                    text = screenshotError!!,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VizmoLiveRed
                                )
                            }
                        }

                        // Auto-detected Device Info
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = VizmoChipSurface,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhoneAndroid,
                                    contentDescription = "Device info",
                                    tint = VizmoTextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Device info attached: $deviceInfo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VizmoTextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Upload / Compression Progress
                        if (isSubmitting) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { uploadProgress.coerceIn(0.08f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape),
                                    color = VizmoActionOrange,
                                    trackColor = VizmoDivider
                                )
                                Text(
                                    text = uploadStatusMessage ?: "Sending support ticket...",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = VizmoActionOrange
                                )
                            }
                        }

                        // High-Contrast Orange Submit Button (#FF6B00)
                        Button(
                            onClick = {
                                val trimmed = description.trim()
                                if (trimmed.isEmpty()) {
                                    onShowMessage("Please describe your problem before sending.")
                                    return@Button
                                }
                                onSubmitTicket(
                                    selectedCategory,
                                    trimmed,
                                    selectedScreenshot?.uri
                                ) {
                                    description = ""
                                    selectedScreenshot = null
                                    screenshotError = null
                                    selectedCategory = SupportIssueCategory.APP_BUG_CRASH
                                }
                            },
                            enabled = !isSubmitting && description.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VizmoActionOrange,
                                contentColor = Color.White,
                                disabledContainerColor = VizmoActionOrange.copy(alpha = 0.4f),
                                disabledContentColor = Color.White.copy(alpha = 0.85f)
                            ),
                            contentPadding = PaddingValues(vertical = 14.dp, horizontal = 20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .testTag("submit_support_ticket_button")
                        ) {
                            if (isSubmitting) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Sending Report...",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Send Report to Support",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                // My Support Tickets Tab / Section (Directly Below the Form)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "My Support Tickets (${tickets.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = VizmoTextPrimary
                            )
                            Text(
                                text = "Track ticket status & replies from the Vizmo team",
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary
                            )
                        }
                    }

                    // Filter Chips Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("support_tickets_tab_strip"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SupportStatusFilterChip(
                            label = "All (${tickets.size})",
                            selected = ticketStatusFilter == null,
                            accentColor = VizmoTextPrimary,
                            onClick = { ticketStatusFilter = null }
                        )
                        SupportStatusFilterChip(
                            label = "Open ($openCount)",
                            selected = ticketStatusFilter == SupportTicketStatus.OPEN,
                            accentColor = VizmoActionOrange,
                            onClick = { ticketStatusFilter = SupportTicketStatus.OPEN }
                        )
                        SupportStatusFilterChip(
                            label = "In Progress ($inProgressCount)",
                            selected = ticketStatusFilter == SupportTicketStatus.IN_PROGRESS,
                            accentColor = VizmoInfoBlue,
                            onClick = { ticketStatusFilter = SupportTicketStatus.IN_PROGRESS }
                        )
                        SupportStatusFilterChip(
                            label = "Resolved ($resolvedCount)",
                            selected = ticketStatusFilter == SupportTicketStatus.RESOLVED,
                            accentColor = VizmoSuccessGreen,
                            onClick = { ticketStatusFilter = SupportTicketStatus.RESOLVED }
                        )
                    }

                    if (filteredTickets.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = VizmoSurface,
                            border = BorderStroke(1.dp, VizmoDivider)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 24.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SupportAgent,
                                    contentDescription = null,
                                    tint = VizmoTextMuted,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = if (tickets.isEmpty()) {
                                        "No support tickets yet"
                                    } else {
                                        "No tickets in this status"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = VizmoTextPrimary
                                )
                                Text(
                                    text = if (tickets.isEmpty()) {
                                        "Any issue you submit above will appear here with live status updates and Vizmo team replies."
                                    } else {
                                        "Switch filters above to view your other submitted reports."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VizmoTextSecondary
                                )
                            }
                        }
                    } else {
                        filteredTickets.forEach { ticket ->
                            SupportTicketCard(
                                ticket = ticket,
                                onViewScreenshot = { model -> previewScreenshotModel = model }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Full-screen Screenshot Preview Lightbox
    if (previewScreenshotModel != null) {
        Dialog(
            onDismissRequest = { previewScreenshotModel = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = previewScreenshotModel,
                    contentDescription = "Full screenshot attachment",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 240.dp, max = 560.dp)
                )
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.72f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(48.dp)
                ) {
                    IconButton(
                        onClick = { previewScreenshotModel = null },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close screenshot preview",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportStatusFilterChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accentColor.copy(alpha = 0.14f),
            selectedLabelColor = accentColor,
            containerColor = VizmoChipSurface,
            labelColor = VizmoTextSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = Color.Transparent,
            selectedBorderColor = accentColor.copy(alpha = 0.5f)
        )
    )
}

@Composable
private fun SupportTicketCard(
    ticket: SupportTicket,
    onViewScreenshot: (Any) -> Unit
) {
    val badgeColor = statusBadgeColor(ticket.status)
    val screenshotModel: Any? = remember(ticket.screenshotBase64, ticket.screenshotUrl) {
        SupportScreenshotStorageUploader.decodeScreenshotBase64ToBytes(ticket.screenshotBase64)
            ?: ticket.screenshotUrl.takeIf { it.isNotBlank() }
    }
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("support_ticket_card_${ticket.ticketId}"),
        shape = RoundedCornerShape(14.dp),
        color = VizmoBackground,
        border = BorderStroke(1.dp, VizmoDivider)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Category + Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = categoryIconFor(ticket.category),
                        contentDescription = null,
                        tint = VizmoActionOrange,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = ticket.category.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = VizmoTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeColor.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(badgeColor)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = ticket.status.displayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeColor
                        )
                    }
                }
            }

            // Description
            Text(
                text = ticket.description,
                style = MaterialTheme.typography.bodyMedium,
                color = VizmoTextPrimary,
                lineHeight = 20.sp
            )

            // Attached Screenshot Thumbnail
            if (screenshotModel != null) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = VizmoSurface,
                    border = BorderStroke(1.dp, VizmoDivider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onViewScreenshot(screenshotModel) }
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AsyncImage(
                            model = screenshotModel,
                            contentDescription = "Attached screenshot",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(VizmoChipSurface)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Screenshot attached",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = VizmoTextPrimary
                            )
                            Text(
                                text = "Tap to view full screenshot",
                                style = MaterialTheme.typography.labelSmall,
                                color = VizmoTextSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.Image,
                            contentDescription = null,
                            tint = VizmoTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Vizmo Team Reply Box
            if (ticket.hasAdminReply) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("support_ticket_reply_${ticket.ticketId}"),
                    shape = RoundedCornerShape(12.dp),
                    color = VizmoSuccessGreen.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, VizmoSuccessGreen.copy(alpha = 0.35f))
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Vizmo Team Reply",
                                tint = VizmoSuccessGreen,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Vizmo Support Team Reply",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = VizmoSuccessGreen
                            )
                        }
                        if (ticket.replies.isNotEmpty()) {
                            ticket.replies.forEach { reply ->
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    if (ticket.replies.size > 1) {
                                        Text(
                                            text = reply.sender,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = VizmoSuccessGreen
                                        )
                                    }
                                    Text(
                                        text = reply.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VizmoTextPrimary,
                                        lineHeight = 19.sp
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = ticket.effectiveReplyText,
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextPrimary,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = VizmoTextMuted,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (ticket.status == SupportTicketStatus.IN_PROGRESS) {
                            "Vizmo engineering is reviewing your report..."
                        } else {
                            "Received · Awaiting reply from Vizmo Support"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary
                    )
                }
            }

            // Footer Metadata
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ID: ${ticket.ticketId.take(18)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatSupportTicketRelativeTime(ticket.createdAtMillis),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = VizmoTextMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VizmoSettingsBottomSheet(
    openSupportTicketsCount: Int,
    onDismiss: () -> Unit,
    onOpenSupportClick: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var autoPlayHd by rememberSaveable { mutableStateOf(true) }
    var wifiOnlyDownloads by rememberSaveable { mutableStateOf(true) }
    var dataSaverMode by rememberSaveable { mutableStateOf(false) }
    val deviceInfo = remember { buildSupportDeviceInfo() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoBackground,
        contentColor = VizmoTextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(VizmoDivider)
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = VizmoActionOrange,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vizmo Settings",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = VizmoTextPrimary
                        )
                        Text(
                            text = "Playback, downloads & quick support",
                            style = MaterialTheme.typography.bodySmall,
                            color = VizmoTextSecondary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close Settings",
                            tint = VizmoTextSecondary
                        )
                    }
                }

                HorizontalDivider(color = VizmoDivider)

                SettingsToggleCard(
                    icon = Icons.Outlined.HighQuality,
                    title = "Auto-Play HD 1080p",
                    subtitle = "Stream videos and Shorts in crisp high definition",
                    checked = autoPlayHd,
                    onCheckedChange = { enabled ->
                        autoPlayHd = enabled
                        onShowMessage(if (enabled) "Auto-play HD 1080p enabled" else "Standard quality enabled")
                    }
                )

                SettingsToggleCard(
                    icon = Icons.Outlined.DownloadForOffline,
                    title = "Download Over Wi-Fi Only",
                    subtitle = "Save mobile data when saving offline videos",
                    checked = wifiOnlyDownloads,
                    onCheckedChange = { enabled ->
                        wifiOnlyDownloads = enabled
                        onShowMessage(if (enabled) "Wi-Fi only downloads enabled" else "Mobile data downloads allowed")
                    }
                )

                SettingsToggleCard(
                    icon = Icons.Outlined.Speed,
                    title = "Data Saver Previews",
                    subtitle = "Reduce thumbnail and feed prefetch bandwidth",
                    checked = dataSaverMode,
                    onCheckedChange = { enabled ->
                        dataSaverMode = enabled
                        onShowMessage(if (enabled) "Data Saver enabled" else "Data Saver disabled")
                    }
                )

                // Direct Help & Support Card in Settings
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onDismiss()
                            onOpenSupportClick()
                        }
                        .testTag("settings_report_problem_row"),
                    shape = RoundedCornerShape(14.dp),
                    color = VizmoOrangeGlow,
                    border = BorderStroke(1.dp, VizmoActionOrange.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = VizmoActionOrange,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.SupportAgent,
                                    contentDescription = "Help and Support",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Help & Support · সমস্যা জানান",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = VizmoTextPrimary
                            )
                            Text(
                                text = if (openSupportTicketsCount > 0) {
                                    "$openSupportTicketsCount active ticket${if (openSupportTicketsCount == 1) "" else "s"} · Tap to report or view replies"
                                } else {
                                    "Report bugs, upload issues, or payout help"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = VizmoTextSecondary
                            )
                        }
                    }
                }

                // Device & Version Info
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = VizmoSurface,
                    border = BorderStroke(1.dp, VizmoDivider)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = "App version info",
                            tint = VizmoTextMuted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = deviceInfo,
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                    }
                }
            }

            // Quick Floating Support Icon inside Settings
            FloatingActionButton(
                onClick = {
                    onDismiss()
                    onOpenSupportClick()
                },
                containerColor = VizmoActionOrange,
                contentColor = Color.White,
                shape = CircleShape,
                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 6.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 20.dp, bottom = 20.dp)
                    .size(56.dp)
                    .testTag("settings_floating_support_fab")
            ) {
                Icon(
                    imageVector = Icons.Filled.SupportAgent,
                    contentDescription = "Quick Support — Report a Problem",
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = VizmoSurface,
        border = BorderStroke(1.dp, VizmoDivider)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = VizmoTextPrimary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = VizmoTextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = VizmoActionOrange,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = VizmoDivider
                )
            )
        }
    }
}

private fun statusBadgeColor(status: SupportTicketStatus): Color {
    return when (status) {
        SupportTicketStatus.OPEN -> VizmoActionOrange
        SupportTicketStatus.IN_PROGRESS -> VizmoInfoBlue
        SupportTicketStatus.RESOLVED -> VizmoSuccessGreen
    }
}

private fun categoryIconFor(category: SupportIssueCategory): ImageVector {
    return when (category) {
        SupportIssueCategory.APP_BUG_CRASH -> Icons.Filled.BugReport
        SupportIssueCategory.UPLOAD_ISSUE -> Icons.Outlined.VideoCall
        SupportIssueCategory.MONETIZATION_PAYOUTS -> Icons.Outlined.MonetizationOn
        SupportIssueCategory.LIVE_STREAM_ISSUE -> Icons.Outlined.LiveTv
        SupportIssueCategory.ACCOUNT_PROFILE_ISSUE -> Icons.Outlined.PersonOutline
        SupportIssueCategory.OTHER -> Icons.Outlined.ReportProblem
    }
}
