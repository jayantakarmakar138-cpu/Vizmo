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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import com.example.data.model.Channel
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.ChannelMembershipTier
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChannelMembershipBottomSheet(
    channel: Channel,
    activeMembership: ChannelMembershipRecord?,
    isOwnChannel: Boolean,
    onConfirmMembership: (ChannelMembershipTier) -> Unit,
    onCancelMembership: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTier by remember(channel.id, activeMembership?.tier) {
        mutableStateOf(activeMembership?.tier ?: ChannelMembershipTier.INSIDER)
    }

    val split = remember(selectedTier) {
        MonetizationEngine.computeChannelMembershipSplit(selectedTier.monthlyPriceUsd)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurface,
        contentColor = VizmoTextPrimary,
        modifier = Modifier.testTag("channel_membership_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    ChannelAvatar(channel = channel, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = channel.name,
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = VizmoTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.Filled.WorkspacePremium,
                                contentDescription = "Channel Membership",
                                tint = VizmoOrange,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (activeMembership != null && activeMembership.isActive) {
                                "Active ${activeMembership.tier.displayName} Member · ${MonetizationEngine.formatUsd(activeMembership.monthlyPriceUsd)}/mo"
                            } else {
                                "${channel.handle} · Channel Membership Tiers"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (activeMembership != null && activeMembership.isActive) VizmoOrange else VizmoTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("channel_membership_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close membership sheet",
                        tint = VizmoTextSecondary
                    )
                }
            }

            // Tier selector cards
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ChannelMembershipTier.entries.forEach { tier ->
                    val isSelected = selectedTier == tier
                    val isCurrentActiveTier = activeMembership?.isActive == true && activeMembership.tier == tier
                    val accentColor = Color(tier.accentColorHex)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isSelected) accentColor.copy(alpha = 0.14f) else VizmoSurfaceElevated
                            )
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accentColor else VizmoDivider,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedTier = tier }
                            .padding(14.dp)
                            .testTag("membership_tier_${tier.tierId.lowercase()}"),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = tier.displayName,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                                if (isCurrentActiveTier) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(VizmoOrange)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "ACTIVE",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            )
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${MonetizationEngine.formatUsd(tier.monthlyPriceUsd)}/mo",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        tier.perks.forEach { perk ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(14.dp)
                                )
                                Text(
                                    text = perk,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = VizmoTextSecondary,
                                        lineHeight = 16.sp
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Transparent Creator Share vs. Vizmo Platform Commission card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Monthly Support & Commission Breakdown",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Creator Share (${split.creatorSharePercent}%)",
                        style = MaterialTheme.typography.bodySmall,
                        color = VizmoTextPrimary
                    )
                    Text(
                        text = "${MonetizationEngine.formatUsd(split.creatorShareUsd)}/mo",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Vizmo Platform Commission (${split.platformSharePercent}%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = VizmoTextSecondary
                    )
                    Text(
                        text = "${MonetizationEngine.formatUsd(split.platformCommissionUsd)}/mo",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                Text(
                    text = "Instant UPI (GPay, PhonePe, Paytm), Cards, Net Banking & Play Billing · Badge & digital voucher unlock immediately.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 15.sp
                    )
                )
            }

            if (isOwnChannel) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(VizmoOrange.copy(alpha = 0.14f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "Channel Memberships are active on your channel. Viewers join instantly via automated checkout and 70% of each membership is auto-credited to your creatorWallet.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            color = VizmoTextPrimary,
                            lineHeight = 17.sp
                        )
                    )
                }
            } else {
                val isCurrentSelected = activeMembership?.isActive == true && activeMembership.tier == selectedTier
                Button(
                    onClick = { onConfirmMembership(selectedTier) },
                    enabled = !isCurrentSelected,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White,
                        disabledContainerColor = VizmoSurfaceElevated,
                        disabledContentColor = VizmoTextSecondary
                    ),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("channel_membership_confirm_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.WorkspacePremium,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isCurrentSelected -> "Current Plan · ${selectedTier.displayName}"
                            activeMembership?.isActive == true -> "Pay & Switch to ${selectedTier.displayName} · ${MonetizationEngine.formatUsd(selectedTier.monthlyPriceUsd)}/mo"
                            else -> "Pay & Join ${selectedTier.displayName} · ${MonetizationEngine.formatUsd(selectedTier.monthlyPriceUsd)}/mo"
                        },
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (activeMembership?.isActive == true) {
                    OutlinedButton(
                        onClick = onCancelMembership,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("channel_membership_cancel_button")
                    ) {
                        Text(
                            text = "Cancel Membership",
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
