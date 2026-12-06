package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MonetizationEngine
import com.example.data.model.LiveCheerEvent
import com.example.data.model.VirtualGiftOption
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveGiftPickerBottomSheet(
    hostName: String,
    streamTitle: String,
    recentCheers: List<LiveCheerEvent>,
    onSendGift: (VirtualGiftOption, String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGift by remember { mutableStateOf(VirtualGiftOption.FIRE_BOOST) }
    var cheerMessage by remember { mutableStateOf("") }

    val split = remember(selectedGift) {
        MonetizationEngine.computeLiveCheerSplit(selectedGift.priceUsd)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = VizmoSurface,
        contentColor = VizmoTextPrimary,
        modifier = Modifier.testTag("live_gift_picker_sheet")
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
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(VizmoOrange.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CardGiftcard,
                            contentDescription = "Live Cheers",
                            tint = VizmoOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Send Live Cheer",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = VizmoTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Support $hostName · $streamTitle",
                            style = MaterialTheme.typography.bodySmall,
                            color = VizmoTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("live_gift_picker_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close gift picker",
                        tint = VizmoTextSecondary
                    )
                }
            }

            // 2 rows x 3 columns virtual gift grid
            val giftRows = remember { VirtualGiftOption.entries.chunked(3) }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                giftRows.forEach { rowGifts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowGifts.forEach { gift ->
                            val isSelected = selectedGift == gift
                            val accentColor = Color(gift.accentColorHex)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (isSelected) accentColor.copy(alpha = 0.18f) else VizmoSurfaceElevated
                                    )
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) accentColor else VizmoDivider,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedGift = gift }
                                    .padding(horizontal = 8.dp, vertical = 10.dp)
                                    .testTag("live_gift_option_${gift.giftId.lowercase()}"),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = gift.emoji,
                                    fontSize = 26.sp,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = gift.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${MonetizationEngine.formatUsd(gift.priceUsd)} · ${gift.coinsAmount}c",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = if (isSelected) accentColor else VizmoTextSecondary,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = cheerMessage,
                onValueChange = { if (it.length <= 140) cheerMessage = it },
                placeholder = {
                    Text(
                        text = "Add a shoutout message (optional)...",
                        color = VizmoTextSecondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VizmoOrange,
                    unfocusedBorderColor = VizmoDivider,
                    focusedTextColor = VizmoTextPrimary,
                    unfocusedTextColor = VizmoTextPrimary,
                    cursorColor = VizmoOrange
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_gift_message_input")
            )

            // Creator Share vs. Platform Commission Breakdown
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Creator Share (${split.creatorSharePercent}%)",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoTextPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    Text(
                        text = MonetizationEngine.formatUsd(split.creatorShareUsd),
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Vizmo Platform Commission (${split.platformSharePercent}%)",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary
                        )
                    )
                    Text(
                        text = MonetizationEngine.formatUsd(split.platformCommissionUsd),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    )
                }
                Text(
                    text = "Instant UPI, Cards, Net Banking & Play Billing · Posts live animation & auto-credits 70% to creatorWallet.",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        lineHeight = 15.sp
                    )
                )
            }

            Button(
                onClick = {
                    onSendGift(selectedGift, cheerMessage.trim())
                    cheerMessage = ""
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("live_gift_send_button")
            ) {
                Text(
                    text = "${selectedGift.emoji} Pay & Send ${selectedGift.displayName} · ${MonetizationEngine.formatUsd(selectedGift.priceUsd)}",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (recentCheers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Recent Live Cheers (${recentCheers.size})",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = VizmoTextSecondary,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                    recentCheers.take(4).forEach { cheer ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(VizmoChipSurface)
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(text = cheer.gift.emoji, fontSize = 16.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${cheer.senderName} sent ${cheer.gift.displayName}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (cheer.message.isNotBlank()) {
                                    Text(
                                        text = cheer.message,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = VizmoTextSecondary,
                                            fontSize = 11.5.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = MonetizationEngine.formatUsd(cheer.grossAmountUsd),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoOrange,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
fun LiveCheerBannerOverlay(
    cheer: LiveCheerEvent?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = cheer != null,
        enter = fadeIn() + slideInVertically { it / 2 },
        exit = fadeOut() + slideOutVertically { -it / 2 },
        modifier = modifier
    ) {
        if (cheer != null) {
            val accent = Color(cheer.gift.accentColorHex)
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xE61F130A),
                                accent.copy(alpha = 0.88f)
                            )
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("live_cheer_banner"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(text = cheer.gift.emoji, fontSize = 20.sp)
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = "${cheer.senderName} cheered ${cheer.gift.displayName}!",
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (cheer.message.isNotBlank()) {
                        Text(
                            text = cheer.message,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = Color.White.copy(alpha = 0.92f)
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.35f))
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = MonetizationEngine.formatUsd(cheer.grossAmountUsd),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun LiveCheersStrip(
    cheers: List<LiveCheerEvent>,
    onOpenGiftPicker: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalUsd = remember(cheers) { cheers.sumOf { it.grossAmountUsd } }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurfaceElevated)
            .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("live_cheers_strip"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                Icon(
                    imageVector = Icons.Filled.AutoAwesome,
                    contentDescription = null,
                    tint = VizmoOrange,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = if (cheers.isEmpty()) {
                        "Live Cheers · Be the first to cheer!"
                    } else {
                        "Live Cheers (${cheers.size}) · ${MonetizationEngine.formatUsd(totalUsd)}"
                    },
                    style = MaterialTheme.typography.labelLarge.copy(
                        color = VizmoTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(VizmoOrange)
                    .clickable(onClick = onOpenGiftPicker)
                    .padding(horizontal = 10.dp, vertical = 5.dp)
                    .testTag("live_cheers_strip_send_button")
            ) {
                Text(
                    text = "Send Gift",
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
        if (cheers.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(end = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(items = cheers.take(10), key = { it.id }) { cheer ->
                    val accent = Color(cheer.gift.accentColorHex)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(accent.copy(alpha = 0.16f))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(text = cheer.gift.emoji, fontSize = 14.sp)
                        Text(
                            text = "${cheer.senderName}: ${cheer.gift.displayName}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = MonetizationEngine.formatUsd(cheer.grossAmountUsd),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = accent,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}
