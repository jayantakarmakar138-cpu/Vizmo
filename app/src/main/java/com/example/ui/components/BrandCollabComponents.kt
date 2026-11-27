package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BrandCollabRequest
import com.example.data.model.BrandCollabStatus
import com.example.data.model.BrandCollabValidator
import com.example.data.model.Channel
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun PaidPartnershipBadge(
    sponsorBrandName: String? = null,
    compact: Boolean = false,
    onDarkSurface: Boolean = false,
    modifier: Modifier = Modifier
) {
    val cleanBrand = sponsorBrandName?.trim()?.take(36)?.takeIf { it.isNotBlank() }
    val label = if (!compact && cleanBrand != null) {
        "Paid Partnership · $cleanBrand"
    } else {
        "Paid Partnership"
    }
    val containerColor = if (onDarkSurface) {
        Color(0xE61A1D24)
    } else {
        VizmoOrange.copy(alpha = 0.12f)
    }
    val borderColor = if (onDarkSurface) {
        VizmoOrange.copy(alpha = 0.85f)
    } else {
        VizmoOrange.copy(alpha = 0.5f)
    }
    val contentColor = if (onDarkSurface) Color.White else VizmoTextPrimary
    val iconColor = VizmoOrange

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(containerColor)
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 3.dp else 4.dp
            )
            .testTag("paid_partnership_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Campaign,
            contentDescription = "Paid Partnership disclosure",
            tint = iconColor,
            modifier = Modifier.size(if (compact) 11.dp else 13.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = contentColor,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.sp else 11.sp
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrandCollabRequestBottomSheet(
    channel: Channel,
    isSubmitting: Boolean,
    onSubmit: (brandName: String, contactInfo: String, campaignBrief: String, offeredBudget: String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var brandName by rememberSaveable(channel.id) { mutableStateOf("") }
    var contactInfo by rememberSaveable(channel.id) { mutableStateOf("") }
    var offeredBudget by rememberSaveable(channel.id) { mutableStateOf("") }
    var campaignBrief by rememberSaveable(channel.id) { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = VizmoBackground,
        contentColor = VizmoTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = 24.dp)
                .testTag("brand_collab_request_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(VizmoOrange.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Handshake,
                            contentDescription = "Brand Collaboration",
                            tint = VizmoOrange,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Brand Collab / Sponsor",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = VizmoTextPrimary
                            )
                        )
                        Text(
                            text = "Send an official sponsorship proposal",
                            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isSubmitting) onDismiss() },
                    modifier = Modifier.testTag("brand_collab_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close collaboration form",
                        tint = VizmoTextPrimary
                    )
                }
            }

            // Target Creator Summary Card (strictly public channel metadata — no private phone number)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ChannelAvatar(
                    channel = channel,
                    size = 44.dp,
                    showLiveRing = false
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = channel.name,
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (channel.isVerified) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified Creator",
                                tint = VizmoOrange,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${channel.handle} · ${channel.subscriberCountLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Creator Privacy Protection Banner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoOrange.copy(alpha = 0.08f))
                    .border(1.dp, VizmoOrange.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = "Privacy protected",
                    tint = VizmoOrange,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Creator privacy protected: Personal phone numbers are never shared publicly. Your inquiry goes directly to their Vizmo Studio inbox to accept or decline.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextPrimary,
                        lineHeight = 16.sp
                    )
                )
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

            OutlinedTextField(
                value = brandName,
                onValueChange = {
                    brandName = it.take(BrandCollabValidator.MAX_BRAND_NAME_LENGTH)
                    validationError = null
                },
                label = { Text("Brand / Company Name *") },
                placeholder = { Text("e.g. Nova Audio Labs") },
                singleLine = true,
                enabled = !isSubmitting,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("brand_collab_name_input")
            )

            OutlinedTextField(
                value = contactInfo,
                onValueChange = {
                    contactInfo = it.take(BrandCollabValidator.MAX_CONTACT_INFO_LENGTH)
                    validationError = null
                },
                label = { Text("Business Contact Info (Email / Website / Handle) *") },
                placeholder = { Text("e.g. partnerships@novaaudio.com") },
                singleLine = true,
                enabled = !isSubmitting,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("brand_collab_contact_input")
            )

            OutlinedTextField(
                value = offeredBudget,
                onValueChange = {
                    offeredBudget = it.take(BrandCollabValidator.MAX_OFFERED_BUDGET_LENGTH)
                    validationError = null
                },
                label = { Text("Offered Budget *") },
                placeholder = { Text("e.g. ₹25,000 or $500 USD") },
                singleLine = true,
                enabled = !isSubmitting,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("brand_collab_budget_input")
            )

            OutlinedTextField(
                value = campaignBrief,
                onValueChange = {
                    campaignBrief = it.take(BrandCollabValidator.MAX_CAMPAIGN_BRIEF_LENGTH)
                    validationError = null
                },
                label = { Text("Campaign Brief & Deliverables *") },
                placeholder = { Text("Describe the video/Short integration, key talking points, and timeline...") },
                minLines = 3,
                maxLines = 6,
                enabled = !isSubmitting,
                colors = fieldColors,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("brand_collab_brief_input")
            )

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoLiveRed,
                        fontWeight = FontWeight.SemiBold
                    ),
                    modifier = Modifier.testTag("brand_collab_validation_error")
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    val error = BrandCollabValidator.validateSubmission(
                        brandName = brandName,
                        contactInfo = contactInfo,
                        campaignBrief = campaignBrief,
                        offeredBudget = offeredBudget
                    )
                    if (error != null) {
                        validationError = error
                    } else {
                        validationError = null
                        onSubmit(brandName, contactInfo, campaignBrief, offeredBudget)
                    }
                },
                enabled = !isSubmitting,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("brand_collab_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Sending Proposal...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(
                        imageVector = Icons.Filled.Handshake,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = "Send Collaboration Request", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun CreatorBrandCollabsStudioCard(
    incomingRequests: List<BrandCollabRequest>,
    sentRequests: List<BrandCollabRequest>,
    updatingCollabId: String?,
    onAccept: (String) -> Unit,
    onDecline: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val pendingCount = incomingRequests.count { it.status == BrandCollabStatus.PENDING }
    var showSentSection by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(18.dp))
            .padding(16.dp)
            .testTag("creator_brand_collabs_studio_card"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(VizmoOrange.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Handshake,
                        contentDescription = "Brand Collaborations",
                        tint = VizmoOrange,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Brand Collaborations & Sponsors",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = VizmoTextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Review paid partnership offers securely",
                        style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
                    )
                }
            }

            if (pendingCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(VizmoOrange)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag("brand_collabs_pending_badge")
                ) {
                    Text(
                        text = "$pendingCount Pending",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }

        if (incomingRequests.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoBackground)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "No incoming sponsor requests yet",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = "When brands send sponsorship proposals from your verified or 500+ subscriber channel, they appear here for you to accept or decline—keeping your private phone number hidden.",
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 18.sp
                    )
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                incomingRequests.forEach { req ->
                    BrandCollabRequestItemCard(
                        request = req,
                        isIncoming = true,
                        isUpdating = updatingCollabId == req.collabId,
                        onAccept = { onAccept(req.collabId) },
                        onDecline = { onDecline(req.collabId) }
                    )
                }
            }
        }

        if (sentRequests.isNotEmpty()) {
            HorizontalDivider(color = VizmoDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showSentSection = !showSentSection }
                    .padding(horizontal = 4.dp, vertical = 6.dp)
                    .testTag("toggle_sent_brand_collabs_button"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Sent Sponsor Proposals (${sentRequests.size})",
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                )
                Text(
                    text = if (showSentSection) "Hide" else "View",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            if (showSentSection) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    sentRequests.forEach { req ->
                        BrandCollabRequestItemCard(
                            request = req,
                            isIncoming = false,
                            isUpdating = false,
                            onAccept = {},
                            onDecline = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BrandCollabRequestItemCard(
    request: BrandCollabRequest,
    isIncoming: Boolean,
    isUpdating: Boolean,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val statusBg = when (request.status) {
        BrandCollabStatus.ACCEPTED -> Color(0xFFE8F5E9)
        BrandCollabStatus.DECLINED -> Color(0xFFFFEBEE)
        BrandCollabStatus.PENDING -> VizmoOrange.copy(alpha = 0.14f)
    }
    val statusFg = when (request.status) {
        BrandCollabStatus.ACCEPTED -> Color(0xFF1B5E20)
        BrandCollabStatus.DECLINED -> VizmoLiveRed
        BrandCollabStatus.PENDING -> VizmoOrange
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoBackground)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .padding(14.dp)
            .testTag("brand_collab_item_${request.collabId}"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isIncoming) request.brandName else "To: ${request.creatorName} (${request.brandName})",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${request.createdAtLabel} · Offered Budget: ${request.offeredBudget}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = request.status.displayLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = statusFg,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }

        Text(
            text = request.campaignBrief,
            style = MaterialTheme.typography.bodySmall.copy(
                color = VizmoTextPrimary,
                lineHeight = 18.sp
            )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(VizmoChipSurface)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Contact:",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoTextSecondary,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = request.contactInfo,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Medium
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isIncoming && request.status == BrandCollabStatus.PENDING) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    enabled = !isUpdating,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("brand_collab_decline_${request.collabId}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Decline request",
                        tint = VizmoTextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Decline",
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = onAccept,
                    enabled = !isUpdating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("brand_collab_accept_${request.collabId}")
                ) {
                    if (isUpdating) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Accept request",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Accept", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else if (request.status == BrandCollabStatus.ACCEPTED) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Accepted",
                    tint = Color(0xFF1B5E20),
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isIncoming) {
                        "Accepted · Remember to enable \"Paid Partnership\" when uploading sponsored videos."
                    } else {
                        "Accepted by ${request.creatorName}!"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color(0xFF1B5E20),
                        fontWeight = FontWeight.Medium
                    )
                )
            }
        }
    }
}
