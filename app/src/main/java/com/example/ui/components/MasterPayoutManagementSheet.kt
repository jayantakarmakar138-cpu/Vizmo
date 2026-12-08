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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.MonetizationEngine
import com.example.data.PayoutStream
import com.example.data.model.PayoutRecord
import com.example.ui.MasterKycPendingItem
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

private enum class MasterPayoutTab(val shortLabel: String, val fullHeader: String) {
    AD_5TH("5th Ad", "5th Monthly Ad Payouts ($50+)"),
    FAN_15TH("15th Gifts", "15th Monthly Gift/Join Payouts (₹2,000+)"),
    KYC_VERIFY("KYC", "One-Time Bank & KYC Verification Queue"),
    LIVE_OTA("Live OTA", "Over-The-Air Live Config & Version Sync")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MasterPayoutManagementSheet(
    adPayoutQueue: List<PayoutRecord>,
    fanPayoutQueue: List<PayoutRecord>,
    pendingKycRequests: List<MasterKycPendingItem>,
    isBatchDisbursing: Boolean,
    approvingKycUid: String?,
    liveReleaseConfig: com.example.data.VizmoLiveReleaseConfig = com.example.data.VizmoLiveReleaseConfig(),
    isPublishingLiveUpdate: Boolean = false,
    onBatchDisburseStream: (PayoutStream) -> Unit,
    onApproveKyc: (String) -> Unit,
    onPublishLiveUpdate: (version: String, notes: String, banner: String, webUrl: String) -> Unit = { _, _, _, _ -> },
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableStateOf(MasterPayoutTab.AD_5TH) }

    val pendingAdVerified = remember(adPayoutQueue) {
        adPayoutQueue.filter {
            (it.status.equals("pending", ignoreCase = true) || it.status.equals("approved", ignoreCase = true)) &&
                it.payoutStatusSnapshot.equals("verified", ignoreCase = true) &&
                MonetizationEngine.isAdRevenueThresholdReached(it.amountUsd)
        }
    }
    val pendingFanVerified = remember(fanPayoutQueue) {
        fanPayoutQueue.filter {
            (it.status.equals("pending", ignoreCase = true) || it.status.equals("approved", ignoreCase = true)) &&
                it.payoutStatusSnapshot.equals("verified", ignoreCase = true) &&
                MonetizationEngine.isFanFundingThresholdReached(it.amountInr)
        }
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isBatchDisbursing) onDismiss() },
        sheetState = sheetState,
        containerColor = VizmoSurface,
        contentColor = VizmoTextPrimary,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("master_payout_management_sheet")
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VizmoSurfaceElevated)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VizmoOrange.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Payments,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Vizmo Master · Payout Management",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Dual-Schedule Batch Disbursement · 5th Ad & 15th Gift/Join",
                            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isBatchDisbursing) onDismiss() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_master_payout_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Master Payout Panel",
                        tint = VizmoTextSecondary
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

            // Schedule Group Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(VizmoSurfaceElevated)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MasterPayoutTab.entries.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val count = when (tab) {
                        MasterPayoutTab.AD_5TH -> pendingAdVerified.size
                        MasterPayoutTab.FAN_15TH -> pendingFanVerified.size
                        MasterPayoutTab.KYC_VERIFY -> pendingKycRequests.size
                        MasterPayoutTab.LIVE_OTA -> 0
                    }
                    val accent = when (tab) {
                        MasterPayoutTab.AD_5TH -> VizmoOrange
                        MasterPayoutTab.FAN_15TH -> Color(0xFF1DB954)
                        MasterPayoutTab.KYC_VERIFY -> Color(0xFF3B82F6)
                        MasterPayoutTab.LIVE_OTA -> Color(0xFF8B5CF6)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) accent.copy(alpha = 0.18f) else VizmoChipSurface)
                            .border(
                                1.dp,
                                if (isSelected) accent else VizmoDivider,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedTab = tab }
                            .padding(horizontal = 6.dp, vertical = 10.dp)
                            .testTag("master_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${tab.shortLabel}${if (count > 0) " ($count)" else ""}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (isSelected) accent else VizmoTextSecondary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = selectedTab.fullHeader,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )

                when (selectedTab) {
                    MasterPayoutTab.AD_5TH -> {
                        val totalPendingUsd = pendingAdVerified.sumOf { it.amountUsd }
                        MasterScheduleBatchSummaryCard(
                            scheduleBadge = "5TH OF EVERY MONTH · MIN $50 USD",
                            accentColor = VizmoOrange,
                            verifiedPendingCount = pendingAdVerified.size,
                            totalAmountLabel = MonetizationEngine.formatUsd(totalPendingUsd),
                            buttonLabel = if (pendingAdVerified.isNotEmpty()) {
                                "Batch Disburse ${pendingAdVerified.size} Verified (${MonetizationEngine.formatUsd(totalPendingUsd)})"
                            } else {
                                "No Verified 5th Ad Payouts Pending"
                            },
                            enabled = pendingAdVerified.isNotEmpty() && !isBatchDisbursing,
                            isLoading = isBatchDisbursing,
                            testTag = "batch_disburse_ad_5th_button",
                            onClick = { onBatchDisburseStream(PayoutStream.AD_REVENUE) }
                        )

                        if (adPayoutQueue.isEmpty()) {
                            EmptyMasterQueueBanner("No 5th-of-month Ad Revenue payouts queued yet. Verified creators with $50+ USD appear here automatically.")
                        } else {
                            adPayoutQueue.forEach { rec ->
                                MasterPayoutItemRow(record = rec, isInrStream = false)
                            }
                        }
                    }

                    MasterPayoutTab.FAN_15TH -> {
                        val totalPendingInr = pendingFanVerified.sumOf { it.amountInr }
                        MasterScheduleBatchSummaryCard(
                            scheduleBadge = "15TH OF EVERY MONTH · MIN ₹2,000 INR",
                            accentColor = Color(0xFF1DB954),
                            verifiedPendingCount = pendingFanVerified.size,
                            totalAmountLabel = MonetizationEngine.formatInr(totalPendingInr),
                            buttonLabel = if (pendingFanVerified.isNotEmpty()) {
                                "Batch Disburse ${pendingFanVerified.size} Verified (${MonetizationEngine.formatInr(totalPendingInr)})"
                            } else {
                                "No Verified 15th Gift/Join Payouts Pending"
                            },
                            enabled = pendingFanVerified.isNotEmpty() && !isBatchDisbursing,
                            isLoading = isBatchDisbursing,
                            testTag = "batch_disburse_fan_15th_button",
                            onClick = { onBatchDisburseStream(PayoutStream.FAN_FUNDING) }
                        )

                        if (fanPayoutQueue.isEmpty()) {
                            EmptyMasterQueueBanner("No 15th-of-month Gift/Join payouts queued yet. Verified creators with ₹2,000+ INR (70% share) appear here automatically.")
                        } else {
                            fanPayoutQueue.forEach { rec ->
                                MasterPayoutItemRow(record = rec, isInrStream = true)
                            }
                        }
                    }

                    MasterPayoutTab.KYC_VERIFY -> {
                        if (pendingKycRequests.isEmpty()) {
                            EmptyMasterQueueBanner("All creator Bank & KYC submissions are verified. Approved accounts receive automated 5th & 15th payouts without re-submitting.")
                        } else {
                            pendingKycRequests.forEach { kyc ->
                                val isApproving = approvingKycUid == kyc.uid
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(VizmoSurfaceElevated)
                                        .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                                        .padding(12.dp)
                                        .testTag("master_kyc_card_${kyc.uid}"),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = kyc.creatorName,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    color = VizmoTextPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                            Text(
                                                text = "${kyc.creatorHandle} · ${kyc.timeAgoLabel}",
                                                style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(VizmoOrange.copy(alpha = 0.16f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = "ONE-TIME KYC",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    color = VizmoOrange,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp
                                                )
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${kyc.bankName} · A/C ${kyc.maskedAccountNumber} · IFSC ${kyc.ifscCode}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextPrimary)
                                    )
                                    Text(
                                        text = "Holder: ${kyc.accountHolderName} · PAN: ${kyc.panNumber} · ${kyc.addressProofType}",
                                        style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
                                    )
                                    Button(
                                        onClick = { onApproveKyc(kyc.uid) },
                                        enabled = !isApproving,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF1DB954),
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("approve_kyc_button_${kyc.uid}")
                                    ) {
                                        if (isApproving) {
                                            CircularProgressIndicator(
                                                color = Color.White,
                                                strokeWidth = 2.dp,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Verifying...", fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(
                                                imageVector = Icons.Filled.VerifiedUser,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Approve & Mark payoutStatus: verified", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    MasterPayoutTab.LIVE_OTA -> {
                        var versionInput by remember(liveReleaseConfig.bundleVersion) {
                            mutableStateOf(liveReleaseConfig.bundleVersion)
                        }
                        var notesInput by remember(liveReleaseConfig.releaseNotes) {
                            mutableStateOf(liveReleaseConfig.releaseNotes)
                        }
                        var bannerInput by remember(liveReleaseConfig.announcementBanner) {
                            mutableStateOf(liveReleaseConfig.announcementBanner)
                        }
                        var webUrlInput by remember(liveReleaseConfig.webBundleUrl) {
                            mutableStateOf(liveReleaseConfig.webBundleUrl)
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(VizmoSurfaceElevated)
                                .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Current Live Version: v${liveReleaseConfig.bundleVersion}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = Color(0xFF8B5CF6),
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Push live config, feature updates, and hosted manifest versions to all installed Vizmo apps immediately—no Play Store re-download required.",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoTextSecondary,
                                    lineHeight = 16.sp
                                )
                            )
                            OutlinedTextField(
                                value = versionInput,
                                onValueChange = { versionInput = it.take(32) },
                                label = { Text("Live Bundle / Config Version (e.g. 1.1.0)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("master_ota_version_input")
                            )
                            OutlinedTextField(
                                value = notesInput,
                                onValueChange = { notesInput = it.take(300) },
                                label = { Text("Release Notes") },
                                maxLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("master_ota_notes_input")
                            )
                            OutlinedTextField(
                                value = bannerInput,
                                onValueChange = { bannerInput = it.take(240) },
                                label = { Text("Live Announcement Banner (optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("master_ota_banner_input")
                            )
                            OutlinedTextField(
                                value = webUrlInput,
                                onValueChange = { webUrlInput = it.take(512) },
                                label = { Text("HTTPS Web Manifest URL (optional)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("master_ota_weburl_input")
                            )
                            Button(
                                onClick = {
                                    onPublishLiveUpdate(
                                        versionInput.trim(),
                                        notesInput.trim(),
                                        bannerInput.trim(),
                                        webUrlInput.trim()
                                    )
                                },
                                enabled = versionInput.isNotBlank() && !isPublishingLiveUpdate,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF8B5CF6),
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .testTag("master_publish_ota_button")
                            ) {
                                if (isPublishingLiveUpdate) {
                                    CircularProgressIndicator(
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = "Publish Live Update Now",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MasterScheduleBatchSummaryCard(
    scheduleBadge: String,
    accentColor: Color,
    verifiedPendingCount: Int,
    totalAmountLabel: String,
    buttonLabel: String,
    enabled: Boolean,
    isLoading: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(accentColor.copy(alpha = 0.10f))
            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = scheduleBadge,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = accentColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                )
            )
            Text(
                text = "$verifiedPendingCount verified ready · $totalAmountLabel",
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }

        Button(
            onClick = onClick,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(
                containerColor = accentColor,
                contentColor = Color.White,
                disabledContainerColor = VizmoChipSurface,
                disabledContentColor = VizmoTextSecondary
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag(testTag)
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Disbursing Batch...", fontWeight = FontWeight.Bold)
            } else {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonLabel,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MasterPayoutItemRow(
    record: PayoutRecord,
    isInrStream: Boolean
) {
    val isPaid = record.status.equals("paid", ignoreCase = true) ||
        record.status.equals("auto_completed", ignoreCase = true)
    val statusColor = if (isPaid) Color(0xFF1DB954) else VizmoOrange
    val amountText = if (isInrStream) {
        MonetizationEngine.formatInr(record.amountInr)
    } else {
        MonetizationEngine.formatUsd(record.amountUsd)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
            .padding(12.dp)
            .testTag("master_payout_row_${record.id}"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.creatorName.ifBlank { "Vizmo Creator" },
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${record.creatorHandle.ifBlank { record.linkedEmail }} · ${record.billingCycle.ifBlank { record.timeAgoLabel }}",
                    style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = if (isInrStream) Color(0xFF1DB954) else VizmoOrange,
                        fontWeight = FontWeight.ExtraBold
                    )
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(statusColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = record.status.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = statusColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AccountBalance,
                contentDescription = null,
                tint = VizmoTextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = buildString {
                    append(record.bankName.ifBlank { "Verified Bank" })
                    if (record.maskedAccountNumber.isNotBlank()) append(" · A/C ${record.maskedAccountNumber}")
                    if (record.ifscCode.isNotBlank()) append(" · IFSC ${record.ifscCode}")
                },
                style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (record.autoTriggered || record.batchId.isNotBlank()) {
            Text(
                text = buildString {
                    if (record.autoTriggered) append("Auto-Scheduled (${record.scheduleDay}th)")
                    if (record.batchId.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append("Batch ${record.batchId.takeLast(10)}")
                    }
                },
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoTextSecondary,
                    fontSize = 10.sp
                )
            )
        }
    }
}

@Composable
private fun EmptyMasterQueueBanner(message: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
            .padding(16.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall.copy(
                color = VizmoTextSecondary,
                lineHeight = 18.sp
            )
        )
    }
}
