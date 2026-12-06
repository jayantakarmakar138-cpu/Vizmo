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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.ShoppingBag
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.MonetizationEngine
import com.example.data.VizmoPaymentGatewayManager
import com.example.data.model.AutomatedCheckoutRequest
import com.example.data.model.AutomatedPaymentActionType
import com.example.data.model.AutomatedPaymentMethod
import com.example.data.model.BoostPackageTier
import com.example.data.model.PaymentVoucherRecord
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoBackground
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

private val POPULAR_INDIAN_BANKS = listOf(
    "HDFC Bank",
    "State Bank of India",
    "ICICI Bank",
    "Axis Bank",
    "Kotak Mahindra Bank",
    "Punjab National Bank"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VizmoPaymentCheckoutSheet(
    request: AutomatedCheckoutRequest,
    isProcessing: Boolean,
    errorMessage: String?,
    onPayNow: (method: AutomatedPaymentMethod, methodSummary: String, upiVpa: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isLiveRazorpay = remember { VizmoPaymentGatewayManager.isLiveRazorpayKeyConfigured() }

    val gpayInstalled = remember {
        VizmoPaymentGatewayManager.isUpiAppInstalled(context, AutomatedPaymentMethod.GPAY.upiAppPackage)
    }
    val phonePeInstalled = remember {
        VizmoPaymentGatewayManager.isUpiAppInstalled(context, AutomatedPaymentMethod.PHONEPE.upiAppPackage)
    }
    val paytmInstalled = remember {
        VizmoPaymentGatewayManager.isUpiAppInstalled(context, AutomatedPaymentMethod.PAYTM.upiAppPackage)
    }

    var selectedMethodName by rememberSaveable(request.title) {
        mutableStateOf(AutomatedPaymentMethod.GPAY.name)
    }
    var upiVpaInput by rememberSaveable(request.title) { mutableStateOf("") }
    var selectedBankName by rememberSaveable(request.title) { mutableStateOf(POPULAR_INDIAN_BANKS.first()) }
    var cardLast4Preview by rememberSaveable(request.title) { mutableStateOf("") }
    var cardExpiryInput by rememberSaveable(request.title) { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val selectedMethod = remember(selectedMethodName) {
        AutomatedPaymentMethod.entries.firstOrNull { it.name == selectedMethodName }
            ?: AutomatedPaymentMethod.GPAY
    }

    val formattedInr = remember(request.amountInr) { BoostPackageTier.formatInr(request.amountInr) }
    val formattedUsd = remember(request.amountUsd) { MonetizationEngine.formatUsd(request.amountUsd) }

    ModalBottomSheet(
        onDismissRequest = { if (!isProcessing) onDismiss() },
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
        modifier = Modifier.testTag("automated_payment_checkout_sheet")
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
                            .background(Brush.linearGradient(listOf(VizmoOrange, Color(0xFFFF9838)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Instant Checkout",
                            fontFamily = OutfitFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = VizmoTextPrimary
                        )
                        Text(
                            text = "100% automated delivery · Zero manual verification",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoSuccessGreen,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isProcessing) onDismiss() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("checkout_sheet_close")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close checkout",
                        tint = VizmoTextSecondary
                    )
                }
            }

            // Order summary card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(VizmoSurfaceElevated)
                    .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(VizmoOrange.copy(alpha = 0.16f))
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = request.actionType.badgeLabel.uppercase(Locale.US),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = VizmoOrangeLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                )
                            )
                        }
                        Text(
                            text = request.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = request.subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(color = VizmoTextSecondary),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = formattedInr,
                            style = MaterialTheme.typography.titleLarge.copy(
                                color = VizmoOrangeLight,
                                fontWeight = FontWeight.ExtraBold
                            )
                        )
                        Text(
                            text = formattedUsd,
                            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
                        )
                    }
                }

                HorizontalDivider(color = VizmoDivider, thickness = 0.7.dp)

                val deliverySummary = when (request.actionType) {
                    AutomatedPaymentActionType.LIVE_CHEER ->
                        "Instant live chat animation + auto-credit 70% (${MonetizationEngine.formatUsd(request.creatorShareUsd)}) to creator wallet & 30% platform."
                    AutomatedPaymentActionType.CHANNEL_MEMBERSHIP ->
                        "Instant loyalty badge & perks + auto digital voucher + 70% creator split (${MonetizationEngine.formatUsd(request.creatorShareUsd)})."
                    AutomatedPaymentActionType.VIDEO_BOOST ->
                        "Instant campaign activation (Active immediately) + priority feed reach + digital voucher."
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Verified,
                        contentDescription = null,
                        tint = VizmoSuccessGreen,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = deliverySummary,
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoTextSecondary,
                            lineHeight = 15.sp
                        )
                    )
                }
            }

            // 1-Tap UPI Apps (GPay, PhonePe, Paytm)
            Text(
                text = "1-Tap UPI Apps",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UpiQuickTile(
                    label = "GPay",
                    accentColor = Color(0xFF4285F4),
                    installed = gpayInstalled,
                    selected = selectedMethod == AutomatedPaymentMethod.GPAY,
                    onClick = {
                        selectedMethodName = AutomatedPaymentMethod.GPAY.name
                        validationError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_method_gpay")
                )
                UpiQuickTile(
                    label = "PhonePe",
                    accentColor = Color(0xFF7B4DFF),
                    installed = phonePeInstalled,
                    selected = selectedMethod == AutomatedPaymentMethod.PHONEPE,
                    onClick = {
                        selectedMethodName = AutomatedPaymentMethod.PHONEPE.name
                        validationError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_method_phonepe")
                )
                UpiQuickTile(
                    label = "Paytm",
                    accentColor = Color(0xFF00BAF2),
                    installed = paytmInstalled,
                    selected = selectedMethod == AutomatedPaymentMethod.PAYTM,
                    onClick = {
                        selectedMethodName = AutomatedPaymentMethod.PAYTM.name
                        validationError = null
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("checkout_method_paytm")
                )
            }

            // Other Payment Rails (UPI ID, Net Banking, Cards, Google Play Billing)
            Text(
                text = "UPI ID, Bank, Cards & Play Billing",
                style = MaterialTheme.typography.titleSmall.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethodRow(
                    icon = Icons.Filled.QrCode2,
                    method = AutomatedPaymentMethod.UPI_ID,
                    selected = selectedMethod == AutomatedPaymentMethod.UPI_ID,
                    onClick = {
                        selectedMethodName = AutomatedPaymentMethod.UPI_ID.name
                        validationError = null
                    },
                    testTag = "checkout_method_upi_id"
                )
                if (selectedMethod == AutomatedPaymentMethod.UPI_ID) {
                    OutlinedTextField(
                        value = upiVpaInput,
                        onValueChange = {
                            upiVpaInput = it.take(64)
                            validationError = null
                        },
                        label = { Text("Enter UPI ID (VPA)") },
                        placeholder = { Text("e.g., yourname@okhdfcbank") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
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
                            .testTag("checkout_upi_vpa_input")
                    )
                }

                PaymentMethodRow(
                    icon = Icons.Filled.AccountBalance,
                    method = AutomatedPaymentMethod.NET_BANKING,
                    selected = selectedMethod == AutomatedPaymentMethod.NET_BANKING,
                    onClick = {
                        selectedMethodName = AutomatedPaymentMethod.NET_BANKING.name
                        validationError = null
                    },
                    testTag = "checkout_method_netbanking"
                )
                if (selectedMethod == AutomatedPaymentMethod.NET_BANKING) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(VizmoBackground)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Select Bank",
                            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
                        )
                        POPULAR_INDIAN_BANKS.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pair.forEach { bank ->
                                    val bankSelected = selectedBankName == bank
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (bankSelected) VizmoOrange.copy(alpha = 0.16f) else VizmoSurfaceElevated
                                            )
                                            .border(
                                                width = if (bankSelected) 1.2.dp else 0.7.dp,
                                                color = if (bankSelected) VizmoOrange else VizmoDivider,
                                                shape = RoundedCornerShape(8.dp)
                                            )
                                            .clickable { selectedBankName = bank }
                                            .padding(horizontal = 8.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = bank,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = if (bankSelected) VizmoOrangeLight else VizmoTextPrimary,
                                                fontWeight = if (bankSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                PaymentMethodRow(
                    icon = Icons.Filled.CreditCard,
                    method = AutomatedPaymentMethod.CARD,
                    selected = selectedMethod == AutomatedPaymentMethod.CARD,
                    onClick = {
                        selectedMethodName = AutomatedPaymentMethod.CARD.name
                        validationError = null
                    },
                    testTag = "checkout_method_card"
                )
                if (selectedMethod == AutomatedPaymentMethod.CARD && !isLiveRazorpay) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = cardLast4Preview,
                            onValueChange = { raw ->
                                cardLast4Preview = raw.filter { it.isDigit() }.take(4)
                                validationError = null
                            },
                            label = { Text("Card Last 4 (Test)") },
                            placeholder = { Text("4242") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VizmoOrange,
                                unfocusedBorderColor = VizmoDivider,
                                focusedLabelColor = VizmoOrange,
                                unfocusedLabelColor = VizmoTextSecondary,
                                focusedTextColor = VizmoTextPrimary,
                                unfocusedTextColor = VizmoTextPrimary,
                                focusedContainerColor = VizmoBackground,
                                unfocusedContainerColor = VizmoBackground
                            ),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cardExpiryInput,
                            onValueChange = { raw ->
                                cardExpiryInput = raw.take(5)
                                validationError = null
                            },
                            label = { Text("MM/YY") },
                            placeholder = { Text("12/28") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = VizmoOrange,
                                unfocusedBorderColor = VizmoDivider,
                                focusedLabelColor = VizmoOrange,
                                unfocusedLabelColor = VizmoTextSecondary,
                                focusedTextColor = VizmoTextPrimary,
                                unfocusedTextColor = VizmoTextPrimary,
                                focusedContainerColor = VizmoBackground,
                                unfocusedContainerColor = VizmoBackground
                            ),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }

                PaymentMethodRow(
                    icon = Icons.Filled.ShoppingBag,
                    method = AutomatedPaymentMethod.GOOGLE_PLAY_BILLING,
                    selected = selectedMethod == AutomatedPaymentMethod.GOOGLE_PLAY_BILLING,
                    onClick = {
                        selectedMethodName = AutomatedPaymentMethod.GOOGLE_PLAY_BILLING.name
                        validationError = null
                    },
                    testTag = "checkout_method_play_billing"
                )
            }

            // Gateway status badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(VizmoBackground)
                    .border(0.7.dp, VizmoDivider, RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = VizmoSuccessGreen,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isLiveRazorpay) {
                        "Secured by Razorpay Checkout SDK & Google Play Billing · Automated webhook capture"
                    } else {
                        "Razorpay Sandbox Mode active · Add RAZORPAY_KEY_ID in AI Studio Secrets for live charges"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoTextSecondary,
                        fontSize = 11.sp
                    )
                )
            }

            val combinedError = validationError ?: errorMessage
            if (!combinedError.isNullOrBlank()) {
                Text(
                    text = combinedError,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = VizmoLiveRed,
                        fontWeight = FontWeight.Medium
                    )
                )
            }

            Button(
                onClick = {
                    val vpa = upiVpaInput.trim()
                    if (selectedMethod == AutomatedPaymentMethod.UPI_ID && !VizmoPaymentGatewayManager.isValidUpiVpa(vpa)) {
                        validationError = "Enter a valid UPI ID (e.g., name@okhdfcbank)"
                        return@Button
                    }
                    val summary = when (selectedMethod) {
                        AutomatedPaymentMethod.GPAY -> "UPI · Google Pay"
                        AutomatedPaymentMethod.PHONEPE -> "UPI · PhonePe"
                        AutomatedPaymentMethod.PAYTM -> "UPI · Paytm"
                        AutomatedPaymentMethod.UPI_ID -> "UPI · $vpa"
                        AutomatedPaymentMethod.NET_BANKING -> "Net Banking · $selectedBankName"
                        AutomatedPaymentMethod.CARD -> {
                            val tail = cardLast4Preview.takeIf { it.length == 4 } ?: "4242"
                            "Card •••• $tail"
                        }
                        AutomatedPaymentMethod.GOOGLE_PLAY_BILLING -> "Google Play Billing"
                    }
                    onPayNow(selectedMethod, summary, vpa)
                },
                enabled = !isProcessing,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VizmoOrange,
                    contentColor = Color.White,
                    disabledContainerColor = VizmoChipSurface,
                    disabledContentColor = VizmoTextMuted
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("checkout_pay_now_button")
            ) {
                if (isProcessing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Verifying Payment & Delivering...",
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Pay $formattedInr Instantly · ${selectedMethod.displayLabel}",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun UpiQuickTile(
    label: String,
    accentColor: Color,
    installed: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accentColor.copy(alpha = 0.18f) else VizmoSurfaceElevated)
            .border(
                width = if (selected) 1.6.dp else 0.9.dp,
                color = if (selected) accentColor else VizmoDivider,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(accentColor.copy(alpha = 0.22f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label.take(1),
                style = MaterialTheme.typography.labelLarge.copy(
                    color = accentColor,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                color = VizmoTextPrimary,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Text(
            text = if (installed) "Installed" else "UPI",
            style = MaterialTheme.typography.labelSmall.copy(
                color = if (installed) VizmoSuccessGreen else VizmoTextSecondary,
                fontSize = 10.sp
            )
        )
    }
}

@Composable
private fun PaymentMethodRow(
    icon: ImageVector,
    method: AutomatedPaymentMethod,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) VizmoOrange.copy(alpha = 0.12f) else VizmoSurfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 0.8.dp,
                color = if (selected) VizmoOrange else VizmoDivider,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) VizmoOrangeLight else VizmoTextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = method.displayLabel,
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            )
            Text(
                text = method.subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = VizmoTextSecondary,
                    fontSize = 11.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Selected",
                tint = VizmoOrange,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun DigitalPaymentVoucherDialog(
    voucher: PaymentVoucherRecord,
    onDismiss: () -> Unit
) {
    val formattedDate = remember(voucher.createdAtMillis) {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(voucher.createdAtMillis))
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = VizmoSurface,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, VizmoSuccessGreen.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
                .testTag("digital_payment_voucher_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(VizmoSuccessGreen.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = VizmoSuccessGreen,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Payment Confirmed",
                                fontFamily = OutfitFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = VizmoTextPrimary
                            )
                            Text(
                                text = "Auto-generated Digital Voucher",
                                style = MaterialTheme.typography.labelSmall.copy(color = VizmoSuccessGreen)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(VizmoSuccessGreen.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = voucher.fulfillmentStatus.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoSuccessGreen,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            )
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(VizmoSurfaceElevated)
                        .border(0.8.dp, VizmoDivider, RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    VoucherDetailRow("Voucher No.", voucher.voucherNumber, monospace = true)
                    VoucherDetailRow("Payment ID", voucher.paymentId, monospace = true)
                    VoucherDetailRow("Item", voucher.itemTitle)
                    VoucherDetailRow("Method", voucher.paymentMethodLabel)
                    VoucherDetailRow(
                        "Amount Paid",
                        "${BoostPackageTier.formatInr(voucher.grossAmountInr)} (${MonetizationEngine.formatUsd(voucher.grossAmountUsd)})",
                        highlight = true
                    )
                    if (voucher.creatorShareUsd > 0.0) {
                        VoucherDetailRow(
                            "Creator Wallet (70%)",
                            MonetizationEngine.formatUsd(voucher.creatorShareUsd)
                        )
                        VoucherDetailRow(
                            "Platform Fee (30%)",
                            MonetizationEngine.formatUsd(voucher.platformCommissionUsd)
                        )
                    } else {
                        VoucherDetailRow(
                            "Campaign Status",
                            "ACTIVE IMMEDIATELY"
                        )
                    }
                    VoucherDetailRow("Timestamp", formattedDate)
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VizmoOrange,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("voucher_dialog_done_button")
                ) {
                    Text(text = "Done", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun VoucherDetailRow(
    label: String,
    value: String,
    monospace: Boolean = false,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(color = VizmoTextSecondary)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                color = if (highlight) VizmoOrangeLight else VizmoTextPrimary,
                fontWeight = if (highlight || monospace) FontWeight.Bold else FontWeight.SemiBold,
                fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
