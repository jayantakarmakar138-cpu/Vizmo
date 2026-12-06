package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MonetizationFormValidator
import com.example.data.MonetizationSetupFormInput
import com.example.data.model.CreatorPayoutKycSummary
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoChipSurface
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

private val MonetizationActiveGreen = Color(0xFF168A3E)
private val ValidationErrorRed = Color(0xFFD32F2F)

/**
 * Reusable crisp "Monetization ON" badge/pill displayed beside every video or Short
 * whose monetization format is active.
 */
@Composable
fun MonetizationOnBadge(
    tagId: String,
    compact: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(if (compact) 6.dp else 14.dp))
            .background(MonetizationActiveGreen.copy(alpha = 0.16f))
            .border(
                width = 1.dp,
                color = MonetizationActiveGreen.copy(alpha = 0.7f),
                shape = RoundedCornerShape(if (compact) 6.dp else 14.dp)
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(
                horizontal = if (compact) 7.dp else 10.dp,
                vertical = if (compact) 3.dp else 5.dp
            )
            .testTag("monetization_on_badge_$tagId"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.MonetizationOn,
            contentDescription = "Monetization ON",
            tint = MonetizationActiveGreen,
            modifier = Modifier.size(if (compact) 12.dp else 14.dp)
        )
        Text(
            text = "Monetization ON",
            style = MaterialTheme.typography.labelSmall.copy(
                color = MonetizationActiveGreen,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 10.sp else 11.sp
            ),
            maxLines = 1
        )
    }
}

private val ADDRESS_PROOF_TYPES = listOf(
    "Aadhaar Card",
    "Voter ID",
    "Passport",
    "Driving License",
    "Utility Bill"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MonetizationSetupBottomSheet(
    initialSummary: CreatorPayoutKycSummary?,
    isSubmitting: Boolean,
    onSubmit: (MonetizationSetupFormInput) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var termsChecked by remember(initialSummary) {
        mutableStateOf(initialSummary?.termsAccepted == true)
    }
    var termsUnlockedForm by remember { mutableStateOf(false) }

    var form by remember(initialSummary) {
        mutableStateOf(
            MonetizationSetupFormInput(
                accountHolderName = initialSummary?.accountHolderName.orEmpty(),
                bankName = initialSummary?.bankName.orEmpty(),
                accountNumber = "",
                confirmAccountNumber = "",
                ifscCode = initialSummary?.ifscCode.orEmpty(),
                panNumber = initialSummary?.panNumber.orEmpty(),
                streetAddress = initialSummary?.streetAddress.orEmpty(),
                cityDistrict = initialSummary?.cityDistrict.orEmpty(),
                state = initialSummary?.state.orEmpty(),
                pinCode = initialSummary?.pinCode.orEmpty(),
                contactPhone = initialSummary?.contactPhone.orEmpty(),
                addressProofType = initialSummary?.addressProofType?.takeIf { it.isNotBlank() } ?: "Aadhaar Card",
                addressProofNumber = initialSummary?.addressProofNumber.orEmpty(),
                termsAccepted = false
            )
        )
    }
    var touchedFields by remember { mutableStateOf(emptySet<String>()) }
    var submittedOnce by remember { mutableStateOf(false) }
    var showAccountDigits by remember { mutableStateOf(false) }

    val validation = remember(form) { MonetizationFormValidator.validate(form) }

    fun showErrorFor(key: String, error: String?): String? {
        return if (submittedOnce || key in touchedFields) error else null
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState,
        containerColor = VizmoSurface,
        contentColor = VizmoTextPrimary,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .testTag("monetization_setup_sheet")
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
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(VizmoOrange.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (!termsUnlockedForm) Icons.Filled.Gavel else Icons.Outlined.VerifiedUser,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = if (!termsUnlockedForm) {
                                "Vizmo Guidelines & Terms"
                            } else {
                                "Bank & Address Proof Setup"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Text(
                            text = if (!termsUnlockedForm) {
                                "Step 1 of 2 · Accept Creator Safety Rules to Continue"
                            } else {
                                "Step 2 of 2 · Submit Once (Auto-Payouts on 5th & 15th Once Verified)"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoTextSecondary
                            )
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isSubmitting) onDismiss() },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_monetization_setup_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close setup form",
                        tint = VizmoTextSecondary
                    )
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

            if (!termsUnlockedForm) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                        .testTag("monetization_terms_gate_step"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VizmoOrange.copy(alpha = 0.12f))
                            .border(1.dp, VizmoOrange.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Shield,
                            contentDescription = null,
                            tint = VizmoOrange,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Before unlocking Bank Account & Address Proof setup, review and accept Vizmo's Creator Monetization Guidelines & Safety Terms.",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoTextPrimary,
                                lineHeight = 17.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }

                    GuidelinePolicyCard(
                        number = "1",
                        title = "Zero Tolerance for Child Safety Violations",
                        description = "Any content exploiting, endangering, or sexualizing minors is strictly forbidden. Violating uploads are blocked immediately by Vizmo AI Safety and receive a policy strike."
                    )
                    GuidelinePolicyCard(
                        number = "2",
                        title = "No Sexual, Nudity, Explicit, or Harmful Content",
                        description = "Pornography, sexually explicit thumbnails or videos, graphic violence, self-harm promotion, hate speech, and dangerous/negative content are strictly prohibited."
                    )
                    GuidelinePolicyCard(
                        number = "3",
                        title = "Original Content & Copyright Rules",
                        description = "Upload only your own original videos and Shorts. Re-uploaded movies, copyrighted songs, watermarked clips, or duplicate content are rejected as copyright_violation."
                    )
                    GuidelinePolicyCard(
                        number = "4",
                        title = "No Abusive Language or Threats in Comments",
                        description = "Vizmo's real-time AI Comment Safety Filter blocks abusive/vulgar words, harassment, and threats across Long Videos, Shorts, and Live Streams and logs violations for review."
                    )
                    GuidelinePolicyCard(
                        number = "5",
                        title = "3-Strike Monetization Revocation & Account Suspension",
                        description = "Every policy or copyright violation increments your strike count. Reaching 3 strikes automatically disables monetization (monetizationEnabled = false) and suspends your account.",
                        highlightWarning = true
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(VizmoSurfaceElevated)
                            .border(
                                1.dp,
                                if (termsChecked) MonetizationActiveGreen.copy(alpha = 0.65f) else VizmoDivider,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable { termsChecked = !termsChecked }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = termsChecked,
                            onCheckedChange = { termsChecked = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = VizmoOrange,
                                uncheckedColor = VizmoTextSecondary,
                                checkmarkColor = Color.White
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("monetization_terms_checkbox")
                        )
                        Text(
                            text = "I have read and agree to the Guidelines & Terms and Conditions",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = VizmoTextPrimary,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 17.sp
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            if (termsChecked) {
                                form = form.copy(termsAccepted = true)
                                termsUnlockedForm = true
                            }
                        },
                        enabled = termsChecked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VizmoOrange,
                            contentColor = Color.White,
                            disabledContainerColor = VizmoChipSurface,
                            disabledContentColor = VizmoTextSecondary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("monetization_accept_continue_button")
                    ) {
                        Text(
                            text = "Accept & Continue",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                }
            } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Accepted Terms confirmation banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MonetizationActiveGreen.copy(alpha = 0.12f))
                        .border(1.dp, MonetizationActiveGreen.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = MonetizationActiveGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Guidelines & Terms accepted. Enter your Bank Account & Address Proof below.",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = VizmoTextPrimary,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                    Text(
                        text = "Review",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = VizmoOrange,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { termsUnlockedForm = false }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }

                // Section 1: Bank Details
                SetupSectionHeader(
                    icon = Icons.Outlined.AccountBalance,
                    title = "1. Bank Account Details"
                )

                ValidatedSetupTextField(
                    value = form.accountHolderName,
                    onValueChange = { value ->
                        form = form.copy(accountHolderName = value.take(100))
                        touchedFields = touchedFields + "holder"
                    },
                    label = "Account Holder Name *",
                    placeholder = "Full legal name as on bank account",
                    errorText = showErrorFor("holder", validation.accountHolderNameError),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    testTag = "kyc_account_holder_input"
                )

                ValidatedSetupTextField(
                    value = form.bankName,
                    onValueChange = { value ->
                        form = form.copy(bankName = value.take(100))
                        touchedFields = touchedFields + "bank"
                    },
                    label = "Bank Name *",
                    placeholder = "e.g. State Bank of India, HDFC Bank",
                    errorText = showErrorFor("bank", validation.bankNameError),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    testTag = "kyc_bank_name_input"
                )

                ValidatedSetupTextField(
                    value = form.accountNumber,
                    onValueChange = { value ->
                        val digits = MonetizationFormValidator.normalizeDigits(value, 18)
                        form = form.copy(accountNumber = digits)
                        touchedFields = touchedFields + "account"
                    },
                    label = "Bank Account Number *",
                    placeholder = "9 to 18 digits",
                    errorText = showErrorFor("account", validation.accountNumberError),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    visualTransformation = if (showAccountDigits) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(
                            onClick = { showAccountDigits = !showAccountDigits },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (showAccountDigits) {
                                    Icons.Filled.VisibilityOff
                                } else {
                                    Icons.Filled.Visibility
                                },
                                contentDescription = if (showAccountDigits) "Hide account number" else "Show account number",
                                tint = VizmoTextSecondary
                            )
                        }
                    },
                    testTag = "kyc_account_number_input"
                )

                ValidatedSetupTextField(
                    value = form.confirmAccountNumber,
                    onValueChange = { value ->
                        val digits = MonetizationFormValidator.normalizeDigits(value, 18)
                        form = form.copy(confirmAccountNumber = digits)
                        touchedFields = touchedFields + "confirm_account"
                    },
                    label = "Confirm Bank Account Number *",
                    placeholder = "Re-enter bank account number",
                    errorText = showErrorFor("confirm_account", validation.confirmAccountNumberError),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    testTag = "kyc_confirm_account_input"
                )

                ValidatedSetupTextField(
                    value = form.ifscCode,
                    onValueChange = { value ->
                        val normalized = MonetizationFormValidator.normalizeIfsc(value)
                        form = form.copy(ifscCode = normalized)
                        touchedFields = touchedFields + "ifsc"
                    },
                    label = "IFSC Code (11 Characters) *",
                    placeholder = "e.g. SBIN0001234",
                    errorText = showErrorFor("ifsc", validation.ifscCodeError),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    testTag = "kyc_ifsc_input"
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Section 2: PAN Identity
                SetupSectionHeader(
                    icon = Icons.Outlined.Badge,
                    title = "2. Tax / KYC Identity (PAN)"
                )

                ValidatedSetupTextField(
                    value = form.panNumber,
                    onValueChange = { value ->
                        val normalized = MonetizationFormValidator.normalizePan(value)
                        form = form.copy(panNumber = normalized)
                        touchedFields = touchedFields + "pan"
                    },
                    label = "PAN Number (10 Characters) *",
                    placeholder = "e.g. ABCDE1234F",
                    errorText = showErrorFor("pan", validation.panNumberError),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    testTag = "kyc_pan_input"
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Section 3: Address Proof & Residential Address
                SetupSectionHeader(
                    icon = Icons.Outlined.LocationOn,
                    title = "3. Address Proof & Full Address"
                )

                Text(
                    text = "Select Address Proof Document Type *",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = VizmoTextSecondary,
                        fontWeight = FontWeight.SemiBold
                    )
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ADDRESS_PROOF_TYPES.forEach { proofType ->
                        val isSelected = form.addressProofType.equals(proofType, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) VizmoOrange.copy(alpha = 0.2f) else VizmoBackground)
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) VizmoOrange else VizmoDivider,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    form = form.copy(addressProofType = proofType)
                                    touchedFields = touchedFields + "address_proof_type"
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp)
                                .testTag("kyc_address_proof_type_${proofType.lowercase().replace(" ", "_")}")
                        ) {
                            Text(
                                text = proofType,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    color = if (isSelected) VizmoOrange else VizmoTextPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }

                ValidatedSetupTextField(
                    value = form.addressProofNumber,
                    onValueChange = { value ->
                        form = form.copy(addressProofNumber = value.take(60))
                        touchedFields = touchedFields + "address_proof_number"
                    },
                    label = "${form.addressProofType.ifBlank { "Address Proof" }} Number / ID *",
                    placeholder = "e.g. Last 4 digits or Document Reference ID",
                    errorText = showErrorFor("address_proof_number", validation.addressProofNumberError),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    testTag = "kyc_address_proof_number_input"
                )

                ValidatedSetupTextField(
                    value = form.streetAddress,
                    onValueChange = { value ->
                        form = form.copy(streetAddress = value.take(200))
                        touchedFields = touchedFields + "street"
                    },
                    label = "Street / Village / House No. *",
                    placeholder = "House No., Street, Locality, Village",
                    errorText = showErrorFor("street", validation.streetAddressError),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    singleLine = false,
                    maxLines = 2,
                    testTag = "kyc_street_input"
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ValidatedSetupTextField(
                        value = form.cityDistrict,
                        onValueChange = { value ->
                            form = form.copy(cityDistrict = value.take(80))
                            touchedFields = touchedFields + "city"
                        },
                        label = "City / District *",
                        placeholder = "e.g. Kolkata",
                        errorText = showErrorFor("city", validation.cityDistrictError),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        testTag = "kyc_city_input",
                        modifier = Modifier.weight(1f)
                    )
                    ValidatedSetupTextField(
                        value = form.state,
                        onValueChange = { value ->
                            form = form.copy(state = value.take(80))
                            touchedFields = touchedFields + "state"
                        },
                        label = "State *",
                        placeholder = "e.g. West Bengal",
                        errorText = showErrorFor("state", validation.stateError),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        testTag = "kyc_state_input",
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ValidatedSetupTextField(
                        value = form.pinCode,
                        onValueChange = { value ->
                            val digits = MonetizationFormValidator.normalizeDigits(value, 6)
                            form = form.copy(pinCode = digits)
                            touchedFields = touchedFields + "pin"
                        },
                        label = "6-Digit PIN Code *",
                        placeholder = "e.g. 700001",
                        errorText = showErrorFor("pin", validation.pinCodeError),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        testTag = "kyc_pin_input",
                        modifier = Modifier.weight(1f)
                    )
                    ValidatedSetupTextField(
                        value = form.contactPhone,
                        onValueChange = { value ->
                            val digits = MonetizationFormValidator.normalizeDigits(value, 10)
                            form = form.copy(contactPhone = digits)
                            touchedFields = touchedFields + "phone"
                        },
                        label = "10-Digit Phone *",
                        placeholder = "e.g. 9876543210",
                        errorText = showErrorFor("phone", validation.contactPhoneError),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        testTag = "kyc_phone_input",
                        modifier = Modifier.weight(1f)
                    )
                }

                if (submittedOnce && !validation.isValid) {
                    Text(
                        text = "Please complete all required fields accurately and ensure Bank Account Numbers match before submitting.",
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = ValidationErrorRed,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 16.sp
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(ValidationErrorRed.copy(alpha = 0.12f))
                            .border(1.dp, ValidationErrorRed.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            .padding(10.dp)
                            .testTag("kyc_form_summary_error")
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = {
                        submittedOnce = true
                        val readyForm = form.copy(termsAccepted = true)
                        form = readyForm
                        val latestValidation = MonetizationFormValidator.validate(readyForm)
                        if (latestValidation.isValid && !isSubmitting) {
                            onSubmit(readyForm)
                        }
                    },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (validation.isValid) VizmoOrange else VizmoChipSurface,
                        contentColor = if (validation.isValid) Color.White else VizmoTextSecondary,
                        disabledContainerColor = if (isSubmitting) VizmoOrange.copy(alpha = 0.72f) else VizmoChipSurface,
                        disabledContentColor = if (isSubmitting) Color.White else VizmoTextSecondary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("kyc_submit_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Saving & Submitting Setup...", fontWeight = FontWeight.Bold)
                    } else {
                        Text(
                            text = "Save Bank & Address Proof",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }
            }
        }
    }
}

@Composable
private fun GuidelinePolicyCard(
    number: String,
    title: String,
    description: String,
    highlightWarning: Boolean = false
) {
    val accentColor = if (highlightWarning) ValidationErrorRed else VizmoOrange
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (highlightWarning) ValidationErrorRed.copy(alpha = 0.08f) else VizmoBackground)
            .border(
                width = 1.dp,
                color = if (highlightWarning) ValidationErrorRed.copy(alpha = 0.4f) else VizmoDivider,
                shape = RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(accentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium.copy(
                    color = accentColor,
                    fontWeight = FontWeight.ExtraBold
                )
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    color = if (highlightWarning) ValidationErrorRed else VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                )
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 17.sp
                )
            )
        }
    }
}

@Composable
private fun SetupSectionHeader(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(top = 4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VizmoOrange,
            modifier = Modifier.size(18.dp)
        )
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
private fun ValidatedSetupTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    errorText: String?,
    testTag: String,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = 1
) {
    val isError = errorText != null
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label, fontSize = 12.sp) },
            placeholder = {
                Text(
                    text = placeholder,
                    color = VizmoTextSecondary.copy(alpha = 0.65f),
                    fontSize = 13.sp
                )
            },
            isError = isError,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = if (isError) ValidationErrorRed else VizmoOrange,
                unfocusedBorderColor = if (isError) ValidationErrorRed else VizmoDivider,
                errorBorderColor = ValidationErrorRed,
                focusedLabelColor = if (isError) ValidationErrorRed else VizmoOrange,
                unfocusedLabelColor = VizmoTextSecondary,
                errorLabelColor = ValidationErrorRed,
                focusedTextColor = VizmoTextPrimary,
                unfocusedTextColor = VizmoTextPrimary,
                cursorColor = VizmoOrange,
                focusedContainerColor = VizmoBackground,
                unfocusedContainerColor = VizmoBackground,
                errorContainerColor = VizmoBackground
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
        )
        if (errorText != null) {
            Text(
                text = errorText,
                style = MaterialTheme.typography.labelSmall.copy(
                    color = ValidationErrorRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                ),
                modifier = Modifier
                    .padding(start = 6.dp)
                    .testTag("${testTag}_error")
            )
        }
    }
}
