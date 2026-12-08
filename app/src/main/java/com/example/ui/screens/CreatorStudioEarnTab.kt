package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MonetizationEngine
import com.example.data.PayoutStream
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.PaymentVoucherRecord
import com.example.data.model.PayoutRecord
import com.example.data.model.RevenueLedgerRecord
import com.example.data.model.UserProfile
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoInfoBlue
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSuccessGreen
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary
import java.util.Locale

@Composable
fun CreatorStudioEarnTab(
    userProfile: UserProfile,
    activeMemberships: List<ChannelMembershipRecord>,
    payoutHistory: List<PayoutRecord>,
    pendingPayoutRequests: List<PayoutRecord>,
    recentRevenueLedger: List<RevenueLedgerRecord>,
    paymentVouchers: List<PaymentVoucherRecord>,
    isSubmittingPayoutRequest: Boolean,
    isMasterAdmin: Boolean,
    masterPendingTotal: Int,
    onOpenMonetizationSetup: () -> Unit,
    onRequestPayout: () -> Unit,
    onOpenVoucher: (PaymentVoucherRecord) -> Unit,
    onOpenMasterPayoutPanel: () -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var shortsFolderExpanded by rememberSaveable { mutableStateOf(true) }
    var longVideoFolderExpanded by rememberSaveable { mutableStateOf(true) }
    var giftsMembershipFolderExpanded by rememberSaveable { mutableStateOf(false) }
    var payoutKycFolderExpanded by rememberSaveable { mutableStateOf(true) }

    val shortsFollowerProgress = (userProfile.subscriberCount.toFloat() / MonetizationEngine.SHORTS_MIN_SUBSCRIBERS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    val shortsViewsProgress = (userProfile.shortsViews.toFloat() / MonetizationEngine.SHORTS_MIN_VIEWS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    val isShortsActive = userProfile.shortsMonetized ||
        (userProfile.subscriberCount >= MonetizationEngine.SHORTS_MIN_SUBSCRIBERS_ELIGIBLE &&
            userProfile.shortsViews >= MonetizationEngine.SHORTS_MIN_VIEWS_ELIGIBLE)

    val longSubsProgress = (userProfile.subscriberCount.toFloat() / MonetizationEngine.LONG_MIN_SUBSCRIBERS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    val longWatchProgress = (userProfile.watchHours.toFloat() / MonetizationEngine.LONG_MIN_WATCH_HOURS_ELIGIBLE.toFloat()).coerceIn(0f, 1f)
    val isLongActive = userProfile.longFormatMonetized ||
        (userProfile.subscriberCount >= MonetizationEngine.LONG_MIN_SUBSCRIBERS_ELIGIBLE &&
            userProfile.watchHours >= MonetizationEngine.LONG_MIN_WATCH_HOURS_ELIGIBLE)

    val effectiveAdBalanceUsd = if (userProfile.adRevenueBalanceUsd > 0.0) {
        userProfile.adRevenueBalanceUsd
    } else {
        userProfile.creatorBalanceUsd
    }
    val adThresholdProgress = (effectiveAdBalanceUsd / MonetizationEngine.PAYOUT_THRESHOLD_USD).toFloat().coerceIn(0f, 1f)

    val effectiveFanInr = if (userProfile.fanFundingBalanceInr > 0.0) {
        userProfile.fanFundingBalanceInr
    } else {
        userProfile.fanFundingBalanceUsd * 84.0
    }
    val fanThresholdInr = PayoutStream.FAN_FUNDING.minThreshold
    val fanThresholdProgress = (effectiveFanInr / fanThresholdInr).toFloat().coerceIn(0f, 1f)

    val canRequestAdPayout = userProfile.isPayoutVerified &&
        effectiveAdBalanceUsd >= MonetizationEngine.PAYOUT_THRESHOLD_USD &&
        !isSubmittingPayoutRequest

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .testTag("studio_earn_tab"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Earnings Overview Card
        item(key = "earn_summary_banner") {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(VizmoSurface)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "Earn on Vizmo",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = VizmoTextPrimary
                        )
                        Text(
                            text = "Partner revenue shares, fan funding & payouts",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (userProfile.isPayoutVerified) VizmoSuccessGreen.copy(alpha = 0.14f)
                                else VizmoOrange.copy(alpha = 0.14f)
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = userProfile.monetizationSetupStatus.displayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (userProfile.isPayoutVerified) VizmoSuccessGreen else VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EarnBalanceTile(
                        label = "Ad Revenue Balance",
                        value = MonetizationEngine.formatUsd(effectiveAdBalanceUsd),
                        scheduleNote = "Paid by 5th of month",
                        accent = VizmoOrange,
                        modifier = Modifier.weight(1f)
                    )
                    EarnBalanceTile(
                        label = "Gifts & Memberships",
                        value = String.format(Locale.US, "₹%,.0f", effectiveFanInr),
                        scheduleNote = "Paid on 15th of month",
                        accent = VizmoInfoBlue,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Read-Only Tamper-Protection Notice (only Vizmo Master can modify balances/approvals)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VizmoChipSurface)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                        .testTag("earn_readonly_lock_banner"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = "Read-only financial records",
                        tint = VizmoTextSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Balances, monetization approvals, KYC status & payout records are read-only and verified exclusively by Vizmo Master.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            lineHeight = 15.sp
                        )
                    )
                }
            }
        }

        // Folder 1: Shorts Monetization (70% Revenue Share)
        item(key = "earn_folder_shorts") {
            EarnExpandableFolderCard(
                title = "Shorts Monetization",
                subtitle = "70% Revenue Share · Shorts Feed Ads",
                statusBadge = if (isShortsActive) "Active" else "In Progress",
                isBadgePositive = isShortsActive,
                icon = Icons.Outlined.PlayCircleOutline,
                iconTint = VizmoOrange,
                expanded = shortsFolderExpanded,
                onToggle = { shortsFolderExpanded = !shortsFolderExpanded },
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .testTag("earn_folder_shorts")
            ) {
                EarnProgressBarItem(
                    label = "Followers",
                    currentText = formatCompactCount(userProfile.subscriberCount.toInt()),
                    targetText = "500",
                    progress = shortsFollowerProgress,
                    barColor = if (shortsFollowerProgress >= 1f) VizmoSuccessGreen else VizmoOrange
                )
                EarnProgressBarItem(
                    label = "Shorts Views (90 days)",
                    currentText = formatCompactCount(userProfile.shortsViews.toInt()),
                    targetText = "100K",
                    progress = shortsViewsProgress,
                    barColor = if (shortsViewsProgress >= 1f) VizmoSuccessGreen else VizmoOrange
                )
                Text(
                    text = "Creators keep 70% of net Shorts ad revenue once 500 followers and 100K public Shorts views are reached.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 16.sp
                    )
                )
            }
        }

        // Folder 2: Long Video Monetization (65% Revenue Share)
        item(key = "earn_folder_long_video") {
            EarnExpandableFolderCard(
                title = "Long Video Monetization",
                subtitle = "65% Revenue Share · Watch Page Ads",
                statusBadge = if (isLongActive) "Active" else "In Progress",
                isBadgePositive = isLongActive,
                icon = Icons.Outlined.SmartDisplay,
                iconTint = VizmoInfoBlue,
                expanded = longVideoFolderExpanded,
                onToggle = { longVideoFolderExpanded = !longVideoFolderExpanded },
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .testTag("earn_folder_long_video")
            ) {
                EarnProgressBarItem(
                    label = "Subscribers",
                    currentText = formatCompactCount(userProfile.subscriberCount.toInt()),
                    targetText = "1,000",
                    progress = longSubsProgress,
                    barColor = if (longSubsProgress >= 1f) VizmoSuccessGreen else VizmoInfoBlue
                )
                EarnProgressBarItem(
                    label = "Public Watch Hours",
                    currentText = String.format(Locale.US, "%,.0f hrs", userProfile.watchHours),
                    targetText = "2,000 hrs",
                    progress = longWatchProgress,
                    barColor = if (longWatchProgress >= 1f) VizmoSuccessGreen else VizmoInfoBlue
                )
                Text(
                    text = "Creators keep 65% of pre-roll, mid-roll, and display ad revenue once 1,000 subscribers and 2,000 watch hours are met.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 16.sp
                    )
                )
            }
        }

        // Folder 3: Live Cheer Gifts & Channel Memberships Tracker
        item(key = "earn_folder_gifts_memberships") {
            EarnExpandableFolderCard(
                title = "Live Cheer Gifts & Memberships",
                subtitle = "70% Creator Share · Fan Funding Tracker",
                statusBadge = "${activeMemberships.size} active",
                isBadgePositive = activeMemberships.isNotEmpty() || effectiveFanInr > 0.0,
                icon = Icons.Outlined.CardGiftcard,
                iconTint = VizmoSuccessGreen,
                expanded = giftsMembershipFolderExpanded,
                onToggle = { giftsMembershipFolderExpanded = !giftsMembershipFolderExpanded },
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .testTag("earn_folder_gifts_memberships")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Fan Funding Balance", style = MaterialTheme.typography.labelSmall, color = VizmoTextSecondary)
                        Text(
                            text = String.format(Locale.US, "₹%,.0f", effectiveFanInr),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = VizmoTextPrimary
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Paid Out Total", style = MaterialTheme.typography.labelSmall, color = VizmoTextSecondary)
                        Text(
                            text = String.format(Locale.US, "₹%,.0f", userProfile.totalPaidOutInr),
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = VizmoSuccessGreen
                        )
                    }
                }

                Text(
                    text = "Earn 70% from every Live Cheer virtual gift and monthly Channel Membership perk. Disbursed automatically on the 15th of each month.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 16.sp
                    )
                )

                if (paymentVouchers.isNotEmpty()) {
                    HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Outlined.ReceiptLong, null, tint = VizmoOrange, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Recent Digital Vouchers (${paymentVouchers.size})",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    paymentVouchers.take(4).forEach { voucher ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VizmoBackground)
                                .border(1.dp, VizmoDivider, RoundedCornerShape(10.dp))
                                .clickable { onOpenVoucher(voucher) }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = voucher.itemTitle.ifBlank { "Vizmo Voucher" },
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${voucher.voucherNumber} · ${voucher.paymentMethodLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VizmoTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = MonetizationEngine.formatUsd(voucher.grossAmountUsd),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
        }

        // Folder 4: Payout & KYC Settings Sub-Folder
        item(key = "earn_folder_payout_kyc") {
            val kyc = userProfile.payoutKycSummary
            EarnExpandableFolderCard(
                title = "Payout & KYC Settings",
                subtitle = "Bank/IFSC, Verification & Monthly Payout Trackers",
                statusBadge = userProfile.monetizationSetupStatus.displayLabel,
                isBadgePositive = userProfile.isPayoutVerified,
                icon = Icons.Outlined.AccountBalance,
                iconTint = VizmoTextPrimary,
                expanded = payoutKycFolderExpanded,
                onToggle = { payoutKycFolderExpanded = !payoutKycFolderExpanded },
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .testTag("earn_folder_payout_kyc")
            ) {
                // Bank & IFSC KYC Status Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VizmoBackground)
                        .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = if (userProfile.isPayoutVerified) VizmoSuccessGreen else VizmoOrange,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Bank / IFSC & KYC Status",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                        Text(
                            text = userProfile.monetizationSetupStatus.displayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = if (userProfile.isPayoutVerified) VizmoSuccessGreen else VizmoOrange,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    if (kyc != null && kyc.bankName.isNotBlank()) {
                        Text(
                            text = "${kyc.bankName} · ${kyc.maskedAccountNumber.ifBlank { "Account linked" }} · IFSC: ${kyc.ifscCode}",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                        if (kyc.panNumber.isNotBlank()) {
                            Text(
                                text = "Account Holder: ${kyc.accountHolderName} · PAN: ${kyc.panNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VizmoTextSecondary
                            )
                        }
                    } else {
                        Text(
                            text = "Add your Bank Account, IFSC Code, PAN, and Address Proof once to unlock automated monthly payouts.",
                            style = MaterialTheme.typography.labelSmall,
                            color = VizmoTextSecondary
                        )
                    }
                }

                // Ad Payout Tracker ($50 minimum, paid by the 5th of each month)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VizmoBackground)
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
                            text = "Ad Revenue Payout ($50 min)",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, null, tint = VizmoOrange, modifier = Modifier.size(13.dp))
                            Text(
                                text = "Paid by 5th of month",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                    EarnProgressBarItem(
                        label = "Threshold progress",
                        currentText = MonetizationEngine.formatUsd(effectiveAdBalanceUsd),
                        targetText = "$50.00",
                        progress = adThresholdProgress,
                        barColor = if (adThresholdProgress >= 1f) VizmoSuccessGreen else VizmoOrange
                    )
                }

                // Gifts/Membership Payout Tracker (paid on the 15th of each month)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VizmoBackground)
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
                            text = "Gifts & Memberships Payout",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Outlined.Schedule, null, tint = VizmoInfoBlue, modifier = Modifier.size(13.dp))
                            Text(
                                text = "Paid on 15th of month",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoInfoBlue,
                                    fontWeight = FontWeight.SemiBold
                                )
                            )
                        }
                    }
                    EarnProgressBarItem(
                        label = "Threshold progress",
                        currentText = String.format(Locale.US, "₹%,.0f", effectiveFanInr),
                        targetText = "₹2,000",
                        progress = fanThresholdProgress,
                        barColor = if (fanThresholdProgress >= 1f) VizmoSuccessGreen else VizmoInfoBlue
                    )
                }

                Text(
                    text = "${pendingPayoutRequests.size} pending · ${payoutHistory.size} completed payouts · ${recentRevenueLedger.size} ledger entries",
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary
                )

                // Action Buttons Row: One-Time Bank/KYC Submission (Locked Read-Only once Verified) & Auto-Payout Status
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (userProfile.isPayoutVerified) {
                                onShowMessage("Your Bank & KYC details are verified and locked read-only by Vizmo Master.")
                            } else {
                                onOpenMonetizationSetup()
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("earn_setup_kyc_button")
                    ) {
                        if (userProfile.isPayoutVerified) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "KYC Verified and Locked",
                                tint = VizmoSuccessGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                        }
                        Text(
                            text = if (userProfile.isPayoutVerified) "KYC Locked" else "Submit Bank & KYC",
                            style = MaterialTheme.typography.labelLarge.copy(
                                color = if (userProfile.isPayoutVerified) VizmoSuccessGreen else VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp
                            ),
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(
                        onClick = {
                            if (userProfile.isPayoutVerified) {
                                onRequestPayout()
                            } else {
                                onShowMessage("Submit Bank & KYC once. Payout approvals & disbursements are managed automatically by Vizmo Master on the 5th & 15th.")
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (userProfile.isPayoutVerified) VizmoSuccessGreen else VizmoOrange,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("earn_request_payout_button")
                    ) {
                        if (isSubmittingPayoutRequest) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (userProfile.isPayoutVerified) "Auto-Payout Active" else "Payout Schedule",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                ),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Master Admin Console (strictly housed inside Earn tab for Master Admin only)
        if (isMasterAdmin) {
            item(key = "earn_master_admin") {
                Row(
                    modifier = Modifier
                        .widthIn(max = 860.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(VizmoTextPrimary)
                        .clickable(onClick = onOpenMasterPayoutPanel)
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("earn_master_admin_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Master Payout & KYC Queue",
                            style = MaterialTheme.typography.titleSmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = "$masterPendingTotal pending creator disbursements & verifications",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(VizmoOrange)
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Open",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EarnBalanceTile(
    label: String,
    value: String,
    scheduleNote: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(VizmoBackground)
            .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = VizmoTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            fontFamily = OutfitFontFamily,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 20.sp,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = scheduleNote,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = VizmoTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EarnExpandableFolderCard(
    title: String,
    subtitle: String,
    statusBadge: String,
    isBadgePositive: Boolean,
    icon: ImageVector,
    iconTint: Color,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(iconTint.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = VizmoTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (isBadgePositive) VizmoSuccessGreen.copy(alpha = 0.13f)
                        else VizmoChipSurface
                    )
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = statusBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = if (isBadgePositive) VizmoSuccessGreen else VizmoTextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp
                    ),
                    maxLines = 1,
                    softWrap = false
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = VizmoTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                HorizontalDivider(thickness = 0.6.dp, color = VizmoDivider)
                content()
            }
        }
    }
}

@Composable
private fun EarnProgressBarItem(
    label: String,
    currentText: String,
    targetText: String,
    progress: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Medium
                )
            )
            Text(
                text = "$currentText / $targetText",
                style = MaterialTheme.typography.labelMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(VizmoChipSurface)
        ) {
            if (progress > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0.03f, 1f))
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(barColor)
                )
            }
        }
    }
}
