package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Schedule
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BoostPackageTier
import com.example.data.model.BoostRequestRecord
import com.example.data.model.BoostTargetMedia
import com.example.data.model.BoostValidator
import com.example.data.model.PlatformFundingBankConfig
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoBadgeDark
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoLiveRed
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoSuccessGreen
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextMuted
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PromotedBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(VizmoBadgeDark)
            .border(0.6.dp, VizmoOrangeLight.copy(alpha = 0.45f), RoundedCornerShape(4.dp))
            .padding(
                horizontal = if (compact) 5.dp else 7.dp,
                vertical = if (compact) 2.dp else 3.dp
            )
            .testTag("promoted_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.AutoAwesome,
            contentDescription = null,
            tint = VizmoOrangeLight,
            modifier = Modifier.size(if (compact) 10.dp else 11.dp)
        )
        Text(
            text = "Promoted",
            style = MaterialTheme.typography.labelSmall.copy(
                color = VizmoOrangeLight,
                fontWeight = FontWeight.SemiBold,
                fontSize = if (compact) 9.5.sp else 10.5.sp,
                letterSpacing = 0.2.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
fun BoostActionPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "Boost",
    isCurrentlyBoosted: Boolean = false
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isCurrentlyBoosted) {
                    VizmoSuccessGreen.copy(alpha = 0.16f)
                } else {
                    VizmoOrange.copy(alpha = 0.16f)
                }
            )
            .border(
                width = 1.dp,
                color = if (isCurrentlyBoosted) {
                    VizmoSuccessGreen.copy(alpha = 0.65f)
                } else {
                    VizmoOrange.copy(alpha = 0.75f)
                },
                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.RocketLaunch,
            contentDescription = label,
            tint = if (isCurrentlyBoosted) VizmoSuccessGreen else VizmoOrange,
            modifier = Modifier.size(13.dp)
        )
        Text(
            text = if (isCurrentlyBoosted) "Boosted" else label,
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (isCurrentlyBoosted) VizmoSuccessGreen else VizmoOrangeLight,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp
            ),
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BoostPromoteBottomSheet(
    target: BoostTargetMedia,
    fundingBank: PlatformFundingBankConfig,
    isLoadingFundingBank: Boolean,
    isSubmitting: Boolean,
    existingRequestsForMedia: List<BoostRequestRecord>,
    onRefreshFundingBank: () -> Unit,
    onSubmitBoostRequest: (BoostPackageTier, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    var selectedPackageName by rememberSaveable(target.mediaId) {
        mutableStateOf(BoostPackageTier.GROWTH_3D.name)
    }
    var utrInput by rememberSaveable(target.mediaId) { mutableStateOf("") }
    var copiedLabel by remember { mutableStateOf<String?>(null) }
    var attemptedSubmit by rememberSaveable(target.mediaId) { mutableStateOf(false) }

    val selectedPackage = remember(selectedPackageName) {
        BoostPackageTier.entries.firstOrNull { it.name == selectedPackageName } ?: BoostPackageTier.GROWTH_3D
    }
    val utrError = remember(utrInput, attemptedSubmit) {
        if (!attemptedSubmit && utrInput.isBlank()) null else BoostValidator.validateUtr(utrInput)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurface,
        contentColor = VizmoTextPrimary,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(VizmoDivider)
            )
        },
        modifier = Modifier.testTag("boost_promote_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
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
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(VizmoOrange, Color(0xFFFF9A3C))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.RocketLaunch,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (target.isShort) "Boost Short" else "Boost Video",
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "Promote in Home & Shorts feeds with priority reach",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoTextSecondary,
                                fontSize = 12.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("boost_sheet_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close Boost sheet",
                        tint = VizmoTextSecondary
                    )
                }
            }

            // Target media summary card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(0.8.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(VizmoOrange.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (target.isShort) "SHORT" else "VIDEO",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = target.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (target.isCurrentlyBoosted && target.boostExpiresAtMillis > System.currentTimeMillis()) {
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Currently Promoted until ${formatBoostExpiry(target.boostExpiresAtMillis)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoSuccessGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            // Step 1: Boost Packages
            SectionStepHeader(
                stepNumber = "1",
                title = "Choose Boost Package"
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BoostPackageTier.entries.forEach { pkg ->
                    val isSelected = pkg == selectedPackage
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) VizmoOrange.copy(alpha = 0.12f) else VizmoSurfaceElevated
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 0.8.dp,
                                color = if (isSelected) VizmoOrange else VizmoDivider,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { selectedPackageName = pkg.name }
                            .padding(horizontal = 12.dp, vertical = 11.dp)
                            .testTag("boost_package_${pkg.packageId}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = pkg.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                if (!pkg.highlightTag.isNullOrBlank()) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(VizmoOrange)
                                            .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                    ) {
                                        Text(
                                            text = pkg.highlightTag,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp
                                            )
                                        )
                                    }
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Schedule,
                                        contentDescription = null,
                                        tint = VizmoTextSecondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = pkg.durationLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = VizmoTextSecondary,
                                            fontSize = 12.sp
                                        )
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                                        contentDescription = null,
                                        tint = VizmoOrangeLight,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = pkg.estimatedReachLabel,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = VizmoTextPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                    )
                                }
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = pkg.formattedPriceInr,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = if (isSelected) VizmoOrangeLight else VizmoTextPrimary,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected",
                                    tint = VizmoOrange,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Step 2: Platform Funding Bank Account Details (loaded from Firestore)
            SectionStepHeader(
                stepNumber = "2",
                title = "Transfer ${selectedPackage.formattedPriceInr} to Platform Funding Account"
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(0.8.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(14.dp)
                    .testTag("boost_funding_bank_card"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            imageVector = Icons.Filled.AccountBalance,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Vizmo Funding Bank Details",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    IconButton(
                        onClick = onRefreshFundingBank,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("boost_refresh_bank_button")
                    ) {
                        if (isLoadingFundingBank) {
                            CircularProgressIndicator(
                                color = VizmoOrange,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Refresh bank details",
                                tint = VizmoTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                if (fundingBank.isConfigured) {
                    if (fundingBank.accountHolderName.isNotBlank()) {
                        BankDetailCopyRow(
                            label = "Account Holder",
                            value = fundingBank.accountHolderName,
                            isMonospace = false,
                            onCopy = {
                                copyToClipboard(context, "Account Holder", fundingBank.accountHolderName)
                                copiedLabel = "Account Holder copied"
                            }
                        )
                    }
                    if (fundingBank.bankName.isNotBlank()) {
                        BankDetailCopyRow(
                            label = "Bank Name",
                            value = fundingBank.bankName,
                            isMonospace = false,
                            onCopy = {
                                copyToClipboard(context, "Bank Name", fundingBank.bankName)
                                copiedLabel = "Bank Name copied"
                            }
                        )
                    }
                    BankDetailCopyRow(
                        label = "Account Number",
                        value = fundingBank.accountNumber,
                        isMonospace = true,
                        onCopy = {
                            copyToClipboard(context, "Account Number", fundingBank.accountNumber)
                            copiedLabel = "Account Number copied"
                        }
                    )
                    BankDetailCopyRow(
                        label = "IFSC Code",
                        value = fundingBank.ifscCode,
                        isMonospace = true,
                        onCopy = {
                            copyToClipboard(context, "IFSC Code", fundingBank.ifscCode)
                            copiedLabel = "IFSC Code copied"
                        }
                    )
                    if (fundingBank.branchName.isNotBlank()) {
                        BankDetailCopyRow(
                            label = "Branch",
                            value = fundingBank.branchName,
                            isMonospace = false,
                            onCopy = null
                        )
                    }
                    if (fundingBank.upiId.isNotBlank()) {
                        BankDetailCopyRow(
                            label = "UPI ID",
                            value = fundingBank.upiId,
                            isMonospace = true,
                            onCopy = {
                                copyToClipboard(context, "UPI ID", fundingBank.upiId)
                                copiedLabel = "UPI ID copied"
                            }
                        )
                    }
                    if (fundingBank.paymentInstructions.isNotBlank()) {
                        HorizontalDivider(color = VizmoDivider, thickness = 0.6.dp)
                        Text(
                            text = fundingBank.paymentInstructions,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoTextSecondary,
                                fontSize = 11.5.sp
                            )
                        )
                    }
                    if (!copiedLabel.isNullOrBlank()) {
                        Text(
                            text = copiedLabel!!,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoSuccessGreen,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                } else {
                    Text(
                        text = if (isLoadingFundingBank) {
                            "Loading funding bank account & IFSC from Firestore..."
                        } else {
                            "Funding bank account & IFSC are managed in Firestore (platform_settings/funding_bank). Once configured by Vizmo Admin, the account details will appear here automatically."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextSecondary,
                            lineHeight = 17.sp
                        )
                    )
                    OutlinedButton(
                        onClick = onRefreshFundingBank,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("boost_retry_bank_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Reload Bank Details",
                            color = VizmoTextPrimary,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            // Step 3: UTR / Transaction ID Entry
            SectionStepHeader(
                stepNumber = "3",
                title = "Enter Payment UTR / Transaction ID"
            )
            OutlinedTextField(
                value = utrInput,
                onValueChange = { raw ->
                    utrInput = raw.take(64)
                },
                label = { Text("UTR / Reference / Transaction ID") },
                placeholder = { Text("e.g., 432198765432 or IMPS261122001") },
                singleLine = true,
                isError = utrError != null,
                supportingText = {
                    if (utrError != null) {
                        Text(utrError, color = VizmoLiveRed)
                    } else {
                        Text(
                            text = "After completing the ${selectedPackage.formattedPriceInr} transfer, paste your bank UTR / Transaction ID so Vizmo can verify and activate your boost.",
                            color = VizmoTextSecondary
                        )
                    }
                },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VizmoOrange,
                    unfocusedBorderColor = VizmoDivider,
                    focusedLabelColor = VizmoOrange,
                    unfocusedLabelColor = VizmoTextSecondary,
                    cursorColor = VizmoOrange,
                    focusedTextColor = VizmoTextPrimary,
                    unfocusedTextColor = VizmoTextPrimary,
                    focusedContainerColor = VizmoBackground,
                    unfocusedContainerColor = VizmoBackground
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("boost_utr_input")
            )

            // Submit CTA
            Button(
                onClick = {
                    attemptedSubmit = true
                    if (BoostValidator.validateUtr(utrInput) == null) {
                        onSubmitBoostRequest(selectedPackage, utrInput)
                    }
                },
                enabled = !isSubmitting && utrInput.trim().length >= 6,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White,
                    disabledContainerColor = VizmoChipSurface,
                    disabledContentColor = VizmoTextMuted
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("boost_submit_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Submitting Request...",
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.RocketLaunch,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Submit Boost Request · ${selectedPackage.formattedPriceInr}",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Recent boost requests for this upload
            if (existingRequestsForMedia.isNotEmpty()) {
                HorizontalDivider(color = VizmoDivider, thickness = 0.8.dp)
                Text(
                    text = "Recent Boost Requests for this Upload",
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    existingRequestsForMedia.take(5).forEach { req ->
                        val statusColor = when (req.status.uppercase()) {
                            "ACTIVE", "APPROVED" -> VizmoSuccessGreen
                            "REJECTED", "EXPIRED" -> VizmoLiveRed
                            else -> VizmoOrange
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VizmoSurfaceElevated)
                                .border(0.6.dp, VizmoDivider, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "${req.packageName} · ${BoostPackageTier.formatInr(req.amountInr)}",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                                Text(
                                    text = "UTR: ${req.utrNumber} · ${req.estimatedReachLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = VizmoTextSecondary,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(statusColor.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = req.status.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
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

@Composable
private fun SectionStepHeader(
    stepNumber: String,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(VizmoOrange),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNumber,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                color = VizmoTextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

@Composable
private fun BankDetailCopyRow(
    label: String,
    value: String,
    isMonospace: Boolean,
    onCopy: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(VizmoBackground)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoTextSecondary,
                    fontSize = 10.5.sp
                )
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (isMonospace) FontFamily.Monospace else FontFamily.Default
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (onCopy != null) {
            IconButton(
                onClick = onCopy,
                modifier = Modifier.size(34.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy $label",
                    tint = VizmoOrangeLight,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
    }
}

private fun formatBoostExpiry(expiryMillis: Long): String {
    return runCatching {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(expiryMillis))
    }.getOrDefault("active")
}
