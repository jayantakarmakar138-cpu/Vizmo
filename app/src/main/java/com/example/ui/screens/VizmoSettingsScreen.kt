package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.DataSaverOn
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.PaymentVoucherRecord
import com.example.data.model.SettingsDestination
import com.example.data.model.SettingsSection
import com.example.data.model.UserProfile
import com.example.data.model.VizmoAppSettings
import com.example.ui.theme.VizmoBackground
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoSurfaceElevated
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
fun VizmoSettingsScreen(
    userProfile: UserProfile,
    appSettings: VizmoAppSettings,
    historyCount: Int,
    activeMemberships: List<ChannelMembershipRecord>,
    paymentVouchers: List<PaymentVoucherRecord>,
    openSupportTicketsCount: Int,
    onUpdateSettings: ((VizmoAppSettings) -> VizmoAppSettings) -> Unit,
    onClearWatchHistory: () -> Unit,
    onOpenEditChannel: () -> Unit,
    onOpenMonetizationSetup: () -> Unit,
    onOpenVoucher: (PaymentVoucherRecord) -> Unit,
    onOpenSupportClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeSubPage by rememberSaveable { mutableStateOf<SettingsDestination?>(null) }
    val settingsListState = rememberLazyListState()

    BackHandler {
        if (activeSubPage != null) {
            activeSubPage = null
        } else {
            onBack()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(VizmoBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("vizmo_settings_screen")
    ) {
        // Clean Settings Top Bar
        Row(
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .widthIn(max = 860.dp)
                .fillMaxWidth()
                .height(56.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (activeSubPage != null) {
                        activeSubPage = null
                    } else {
                        onBack()
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = VizmoTextPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = activeSubPage?.title ?: "Settings",
                style = MaterialTheme.typography.titleLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Bold
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_screen_title")
            )
        }

        HorizontalDivider(thickness = 0.5.dp, color = VizmoDivider)

        AnimatedContent(
            targetState = activeSubPage,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "SettingsSubPageTransition",
            modifier = Modifier.weight(1f)
        ) { destination ->
            if (destination == null) {
                SettingsMainList(
                    listState = settingsListState,
                    onSelectDestination = { activeSubPage = it }
                )
            } else {
                VizmoSettingsSubPageContent(
                    destination = destination,
                    userProfile = userProfile,
                    appSettings = appSettings,
                    historyCount = historyCount,
                    activeMemberships = activeMemberships,
                    paymentVouchers = paymentVouchers,
                    openSupportTicketsCount = openSupportTicketsCount,
                    onUpdateSettings = onUpdateSettings,
                    onClearWatchHistory = onClearWatchHistory,
                    onOpenEditChannel = onOpenEditChannel,
                    onOpenMonetizationSetup = onOpenMonetizationSetup,
                    onOpenVoucher = onOpenVoucher,
                    onOpenSupportClick = onOpenSupportClick,
                    onSignOutClick = onSignOutClick,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@Composable
private fun SettingsMainList(
    listState: LazyListState,
    onSelectDestination: (SettingsDestination) -> Unit
) {
    val accountItems = remember {
        SettingsDestination.entries.filter { it.section == SettingsSection.ACCOUNT }
    }
    val videoAudioItems = remember {
        SettingsDestination.entries.filter { it.section == SettingsSection.VIDEO_AUDIO }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_main_list"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Section 1: Account
        item(key = "section_account_header") {
            SettingsSectionHeader(
                title = SettingsSection.ACCOUNT.title,
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
            )
        }

        items(items = accountItems, key = { it.name }) { destination ->
            SettingsCategoryItemRow(
                icon = iconForDestination(destination),
                title = destination.title,
                onClick = { onSelectDestination(destination) },
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .testTag("settings_item_${destination.name.lowercase()}")
            )
        }

        item(key = "section_divider") {
            HorizontalDivider(
                thickness = 1.dp,
                color = VizmoDivider,
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
            )
        }

        // Section 2: Video and audio preferences
        item(key = "section_video_audio_header") {
            SettingsSectionHeader(
                title = SettingsSection.VIDEO_AUDIO.title,
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
            )
        }

        items(items = videoAudioItems, key = { it.name }) { destination ->
            SettingsCategoryItemRow(
                icon = iconForDestination(destination),
                title = destination.title,
                onClick = { onSelectDestination(destination) },
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
                    .testTag("settings_item_${destination.name.lowercase()}")
            )
        }
    }
}

private fun iconForDestination(destination: SettingsDestination): ImageVector = when (destination) {
    SettingsDestination.GENERAL -> Icons.Outlined.Tune
    SettingsDestination.SWITCH_OR_MANAGE_ACCOUNT -> Icons.Outlined.SwitchAccount
    SettingsDestination.FAMILY_CENTRE -> Icons.Outlined.FamilyRestroom
    SettingsDestination.LANGUAGES -> Icons.Outlined.Language
    SettingsDestination.TIME_MANAGEMENT -> Icons.Outlined.Schedule
    SettingsDestination.NOTIFICATIONS -> Icons.Outlined.Notifications
    SettingsDestination.PURCHASES_AND_MEMBERSHIPS -> Icons.Outlined.CardMembership
    SettingsDestination.BILLING_AND_PAYMENTS -> Icons.Outlined.AccountBalanceWallet
    SettingsDestination.MANAGE_ALL_HISTORY -> Icons.Outlined.History
    SettingsDestination.YOUR_DATA_IN_VIZMO -> Icons.Outlined.AdminPanelSettings
    SettingsDestination.PRIVACY -> Icons.Outlined.Lock
    SettingsDestination.CONNECTED_APPS -> Icons.Outlined.Extension
    SettingsDestination.QUALITY -> Icons.Outlined.HighQuality
    SettingsDestination.PLAYBACK -> Icons.Outlined.PlayCircleOutline
    SettingsDestination.CAPTIONS -> Icons.Outlined.ClosedCaption
    SettingsDestination.DATA_SAVING -> Icons.Outlined.DataSaverOn
    SettingsDestination.DOWNLOADS -> Icons.Outlined.DownloadForOffline
    SettingsDestination.LIVE_CHAT -> Icons.Outlined.ChatBubbleOutline
}

@Composable
internal fun SettingsSectionHeader(
    title: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(
            color = VizmoTextPrimary,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        ),
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@Composable
private fun SettingsCategoryItemRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = VizmoTextPrimary,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                color = VizmoTextPrimary,
                fontSize = 15.5.sp,
                fontWeight = FontWeight.Normal
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open $title",
            tint = VizmoTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
internal fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 17.sp
                )
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = VizmoOrange,
                uncheckedThumbColor = VizmoTextSecondary,
                uncheckedTrackColor = VizmoSurface
            )
        )
    }
}

@Composable
internal fun SettingsChoiceRow(
    title: String,
    currentValue: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { showDialog = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = VizmoTextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = currentValue,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary
                )
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Choose $title",
            tint = VizmoTextSecondary,
            modifier = Modifier.size(20.dp)
        )
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            containerColor = VizmoSurfaceElevated,
            titleContentColor = VizmoTextPrimary,
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelect(option)
                                    showDialog = false
                                }
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = option == currentValue,
                                onClick = {
                                    onSelect(option)
                                    showDialog = false
                                },
                                colors = RadioButtonDefaults.colors(selectedColor = VizmoOrange)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    color = VizmoTextPrimary,
                                    fontWeight = if (option == currentValue) FontWeight.SemiBold else FontWeight.Normal
                                )
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = "Cancel", color = VizmoTextSecondary)
                }
            }
        )
    }
}

@Composable
internal fun SettingsActionRow(
    title: String,
    subtitle: String,
    trailingBadge: String? = null,
    isDestructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    color = if (isDestructive) Color(0xFFD32F2F) else VizmoTextPrimary,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp
                )
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = VizmoTextSecondary,
                    lineHeight = 17.sp
                )
            )
        }
        if (!trailingBadge.isNullOrBlank()) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(VizmoOrange.copy(alpha = 0.14f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = trailingBadge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = VizmoOrange,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        } else {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = VizmoTextSecondary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
