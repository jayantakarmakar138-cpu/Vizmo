package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.MonetizationEngine
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.PaymentVoucherRecord
import com.example.data.model.SettingsDestination
import com.example.data.model.UserProfile
import com.example.data.model.VizmoAppSettings
import com.example.data.model.VizmoSupportedLanguages
import com.example.ui.theme.OutfitFontFamily
import com.example.ui.theme.VizmoDivider
import com.example.ui.theme.VizmoOrange
import com.example.ui.theme.VizmoOrangeLight
import com.example.ui.theme.VizmoSurface
import com.example.ui.theme.VizmoTextPrimary
import com.example.ui.theme.VizmoTextSecondary

@Composable
internal fun VizmoSettingsSubPageContent(
    destination: SettingsDestination,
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
    onShowMessage: (String) -> Unit
) {
    var activeDialogTitle by remember { mutableStateOf<String?>(null) }
    var activeDialogBody by remember { mutableStateOf("") }
    var activeDialogActionLabel by remember { mutableStateOf<String?>(null) }
    var activeDialogAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    fun openDetailDialog(
        title: String,
        body: String,
        actionLabel: String? = null,
        onAction: (() -> Unit)? = null
    ) {
        activeDialogTitle = title
        activeDialogBody = body
        activeDialogActionLabel = actionLabel
        activeDialogAction = onAction
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_subpage_${destination.name.lowercase()}"),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item(key = destination.name) {
            Column(
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxWidth()
            ) {
                when (destination) {
                    SettingsDestination.GENERAL -> {
                        SettingsChoiceRow(
                            title = "Appearance",
                            currentValue = appSettings.appearanceMode,
                            options = listOf("Use device theme", "Light theme", "Dark theme"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(appearanceMode = choice) }
                                onShowMessage("Appearance set to $choice")
                            }
                        )
                        SettingsChoiceRow(
                            title = "Double-tap to seek",
                            currentValue = "${appSettings.doubleTapSeekSeconds} seconds",
                            options = listOf("5 seconds", "10 seconds", "15 seconds", "30 seconds"),
                            onSelect = { choice ->
                                val sec = choice.substringBefore(" ").toIntOrNull() ?: 10
                                onUpdateSettings { it.copy(doubleTapSeekSeconds = sec) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Zoom to fill screen",
                            subtitle = "Always zoom so that videos fill the screen in fullscreen",
                            checked = appSettings.zoomToFillScreen,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(zoomToFillScreen = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Restricted Mode",
                            subtitle = "Helps hide potentially mature videos on this device",
                            checked = appSettings.restrictedMode,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(restrictedMode = enabled) }
                            }
                        )
                        HorizontalDivider(color = VizmoDivider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsActionRow(
                            title = "Help & Support",
                            subtitle = if (openSupportTicketsCount > 0) {
                                "$openSupportTicketsCount active support ticket(s)"
                            } else {
                                "Report a problem or send feedback to Vizmo team"
                            },
                            trailingBadge = if (openSupportTicketsCount > 0) "$openSupportTicketsCount" else null,
                            onClick = onOpenSupportClick
                        )
                    }

                    SettingsDestination.SWITCH_OR_MANAGE_ACCOUNT -> {
                        // Active Account Card
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(VizmoSurface)
                                .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(VizmoOrangeLight, VizmoOrange))),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = userProfile.avatarInitials,
                                    fontFamily = OutfitFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = Color.White
                                )
                                if (!userProfile.avatarPhotoUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = userProfile.avatarPhotoUri,
                                        contentDescription = userProfile.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userProfile.name,
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        color = VizmoTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = userProfile.email.ifBlank { userProfile.handle },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = VizmoTextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        SettingsActionRow(
                            title = "Edit channel details",
                            subtitle = "Update channel name, @handle, bio, and banner",
                            onClick = onOpenEditChannel
                        )
                        SettingsActionRow(
                            title = "Manage your Google Account",
                            subtitle = "Security, sign-in methods, and synced credentials",
                            onClick = {
                                val isGuestAcc = userProfile.uid.isBlank() || userProfile.uid == "guest_creator"
                                openDetailDialog(
                                    title = "Google Account & Sync",
                                    body = if (isGuestAcc) {
                                        "You are currently browsing in Guest Preview mode. Sign in with Google to permanently sync your channel, subscriptions, watch history, and settings to Firebase."
                                    } else {
                                        "Account: ${userProfile.email.ifBlank { userProfile.handle }}\nChannel: ${userProfile.name} (${userProfile.handle})\nCloud Sync: Active via Firebase Authentication & Firestore."
                                    },
                                    actionLabel = if (isGuestAcc) "Sign in with Google" else "Switch Account",
                                    onAction = onSignOutClick
                                )
                            }
                        )
                        HorizontalDivider(color = VizmoDivider, modifier = Modifier.padding(vertical = 8.dp))
                        val isGuest = userProfile.uid.isBlank() || userProfile.uid == "guest_creator"
                        SettingsActionRow(
                            title = if (isGuest) "Sign in with Google" else "Sign out",
                            subtitle = if (isGuest) "Sync your subscriptions, uploads, and playlists" else "Switch to another Google account on this device",
                            isDestructive = !isGuest,
                            onClick = onSignOutClick
                        )
                    }

                    SettingsDestination.FAMILY_CENTRE -> {
                        SettingsToggleRow(
                            title = "Supervised experience",
                            subtitle = "Manage content limits and viewing guardrails for younger family members",
                            checked = appSettings.supervisedExperienceEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(supervisedExperienceEnabled = enabled) }
                            }
                        )
                        SettingsChoiceRow(
                            title = "Content setting",
                            currentValue = appSettings.contentAgeFilter,
                            options = listOf("Explore (9+)", "Explore (13+)", "Most of Vizmo (16+)"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(contentAgeFilter = choice) }
                            }
                        )
                        SettingsActionRow(
                            title = "Parent & teen controls",
                            subtitle = "Review daily viewing insights and live chat safety filters",
                            onClick = {
                                openDetailDialog(
                                    title = "Family Centre Summary",
                                    body = "Supervised experience: ${if (appSettings.supervisedExperienceEnabled) "Enabled" else "Off"}\n" +
                                        "Content tier: ${appSettings.contentAgeFilter}\n" +
                                        "Restricted Mode: ${if (appSettings.restrictedMode) "On" else "Off"}\n" +
                                        "Live chat filter: ${if (appSettings.holdPotentiallyInappropriateChat) "Active" else "Off"}\n" +
                                        "Watch history items: $historyCount",
                                    actionLabel = if (appSettings.supervisedExperienceEnabled) "Disable Guardrails" else "Enable Guardrails",
                                    onAction = {
                                        onUpdateSettings {
                                            it.copy(
                                                supervisedExperienceEnabled = !it.supervisedExperienceEnabled,
                                                restrictedMode = !it.supervisedExperienceEnabled || it.restrictedMode
                                            )
                                        }
                                        onShowMessage("Family safety settings updated")
                                    }
                                )
                            }
                        )
                    }

                    SettingsDestination.LANGUAGES -> {
                        val isCloudSignedIn = userProfile.uid.isNotBlank() && userProfile.uid != "guest_creator"
                        SettingsSectionHeader(title = "Language preferences")
                        SettingsChoiceRow(
                            title = "App language",
                            currentValue = appSettings.appLanguage,
                            options = VizmoSupportedLanguages.appLanguages,
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(appLanguage = choice) }
                                onShowMessage("App language saved: $choice")
                            }
                        )
                        SettingsChoiceRow(
                            title = "Preferred audio track",
                            currentValue = appSettings.preferredAudioLanguage,
                            options = VizmoSupportedLanguages.audioTrackLanguages,
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(preferredAudioLanguage = choice) }
                                onShowMessage("Audio track language saved: $choice")
                            }
                        )
                        SettingsChoiceRow(
                            title = "Video & feed content language",
                            currentValue = appSettings.preferredContentLanguage,
                            options = VizmoSupportedLanguages.contentLanguages,
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(preferredContentLanguage = choice) }
                                onShowMessage("Content language saved: $choice")
                            }
                        )
                        HorizontalDivider(color = VizmoDivider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsInfoBanner(
                            title = if (isCloudSignedIn) {
                                "Saved & synced with Firebase"
                            } else {
                                "Saved on this device"
                            },
                            body = "App: ${appSettings.appLanguage}\n" +
                                "Audio: ${appSettings.preferredAudioLanguage}\n" +
                                "Feed content: ${appSettings.preferredContentLanguage}\n" +
                                "Captions: ${appSettings.captionLanguage}"
                        )
                    }

                    SettingsDestination.TIME_MANAGEMENT -> {
                        SettingsToggleRow(
                            title = "Remind me to take a break",
                            subtitle = if (appSettings.remindBreakEnabled) {
                                "Every ${appSettings.breakReminderMinutes} minutes"
                            } else {
                                "Pause video after your chosen watch duration"
                            },
                            checked = appSettings.remindBreakEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(remindBreakEnabled = enabled) }
                            }
                        )
                        SettingsChoiceRow(
                            title = "Reminder frequency",
                            currentValue = "Every ${appSettings.breakReminderMinutes} minutes",
                            options = listOf("Every 30 minutes", "Every 60 minutes", "Every 90 minutes", "Every 120 minutes"),
                            onSelect = { choice ->
                                val mins = choice.removePrefix("Every ").substringBefore(" ").toIntOrNull() ?: 60
                                onUpdateSettings { it.copy(breakReminderMinutes = mins) }
                                onShowMessage("Break reminder set to every $mins minutes")
                            }
                        )
                        SettingsToggleRow(
                            title = "Remind me when it's bedtime",
                            subtitle = appSettings.bedtimeWindowLabel,
                            checked = appSettings.bedtimeReminderEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(bedtimeReminderEnabled = enabled) }
                            }
                        )
                        SettingsChoiceRow(
                            title = "Bedtime schedule",
                            currentValue = appSettings.bedtimeWindowLabel,
                            options = VizmoSupportedLanguages.bedtimeSchedules,
                            onSelect = { choice ->
                                onUpdateSettings {
                                    it.copy(
                                        bedtimeWindowLabel = choice,
                                        bedtimeReminderEnabled = true
                                    )
                                }
                                onShowMessage("Bedtime schedule saved: $choice")
                            }
                        )
                    }

                    SettingsDestination.NOTIFICATIONS -> {
                        SettingsToggleRow(
                            title = "Scheduled digest",
                            subtitle = "Get all notifications as a single daily digest at 7:00 PM",
                            checked = appSettings.notifyDigestOnly,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(notifyDigestOnly = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Subscriptions",
                            subtitle = "Notify me about activity from the channels I'm subscribed to",
                            checked = appSettings.notifySubscriptions,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(notifySubscriptions = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Recommended videos",
                            subtitle = "Notify me of videos I might like based on what I watch",
                            checked = appSettings.notifyRecommended,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(notifyRecommended = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Activity on my channel & comments",
                            subtitle = "Notify me about replies, likes, and mentions on my posts and videos",
                            checked = appSettings.notifyCommentsReplies,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(notifyCommentsReplies = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Live streams & premieres",
                            subtitle = "Get notified when subscribed creators go live",
                            checked = appSettings.notifyLiveStreams,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(notifyLiveStreams = enabled) }
                            }
                        )
                    }

                    SettingsDestination.PURCHASES_AND_MEMBERSHIPS -> {
                        if (activeMemberships.isEmpty()) {
                            SettingsInfoBanner(
                                title = "No active channel memberships",
                                body = "Join your favorite creators to unlock custom badges, member-only community posts, and live chat perks."
                            )
                        } else {
                            SettingsSectionHeader(title = "Active memberships (${activeMemberships.size})")
                            activeMemberships.forEach { membership ->
                                SettingsActionRow(
                                    title = membership.creatorName.ifBlank { "Creator Membership" },
                                    subtitle = "${membership.tier.displayName} · ${MonetizationEngine.formatUsd(membership.monthlyPriceUsd)}/mo",
                                    trailingBadge = "Active",
                                    onClick = { onShowMessage("Membership active for ${membership.creatorName}") }
                                )
                            }
                        }
                        if (paymentVouchers.isNotEmpty()) {
                            HorizontalDivider(color = VizmoDivider, modifier = Modifier.padding(vertical = 8.dp))
                            SettingsSectionHeader(title = "Digital receipts (${paymentVouchers.size})")
                            paymentVouchers.take(6).forEach { voucher ->
                                SettingsActionRow(
                                    title = voucher.itemTitle.ifBlank { "Vizmo Purchase" },
                                    subtitle = "${voucher.voucherNumber} · ${voucher.paymentMethodLabel}",
                                    trailingBadge = MonetizationEngine.formatUsd(voucher.grossAmountUsd),
                                    onClick = { onOpenVoucher(voucher) }
                                )
                            }
                        }
                    }

                    SettingsDestination.BILLING_AND_PAYMENTS -> {
                        SettingsInfoBanner(
                            title = "Billing & Payment Methods",
                            body = "Manage UPI, cards, and Google Play Billing for memberships and gifts. Creator payouts & KYC live inside Creator Studio."
                        )
                        SettingsActionRow(
                            title = "Payment methods",
                            subtitle = "UPI, Razorpay & Google Play Billing enabled for memberships and gifts",
                            onClick = {
                                openDetailDialog(
                                    title = "Supported Payment Methods",
                                    body = "Active checkout rails on your account:\n" +
                                        "• UPI AutoPay & Instant UPI (INR)\n" +
                                        "• Credit / Debit Cards via Razorpay\n" +
                                        "• Google Play Billing\n\n" +
                                        "Digital receipts saved: ${paymentVouchers.size}\nActive memberships: ${activeMemberships.size}",
                                    actionLabel = "Open Payout & KYC",
                                    onAction = onOpenMonetizationSetup
                                )
                            }
                        )
                        SettingsActionRow(
                            title = "Creator Monetization & Payouts",
                            subtitle = "Manage KYC, bank details & payouts in Creator Studio",
                            trailingBadge = "Studio",
                            onClick = onOpenMonetizationSetup
                        )
                    }

                    SettingsDestination.MANAGE_ALL_HISTORY -> {
                        SettingsToggleRow(
                            title = "Pause watch history",
                            subtitle = "Prevent newly watched videos from being saved to your watch history",
                            checked = appSettings.pauseWatchHistory,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(pauseWatchHistory = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Pause search history",
                            subtitle = "Prevent your Vizmo searches from being saved for recommendations",
                            checked = appSettings.pauseSearchHistory,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(pauseSearchHistory = enabled) }
                            }
                        )
                        HorizontalDivider(color = VizmoDivider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsActionRow(
                            title = "Clear watch history",
                            subtitle = "$historyCount watched video${if (historyCount == 1) "" else "s"} currently saved",
                            isDestructive = true,
                            onClick = onClearWatchHistory
                        )
                    }

                    SettingsDestination.YOUR_DATA_IN_VIZMO -> {
                        SettingsInfoBanner(
                            title = "Your Vizmo Activity & Controls",
                            body = "Review how your channel activity, watch history, and preferences personalize your feed. You remain in control of your data."
                        )
                        SettingsActionRow(
                            title = "Channel & upload data",
                            subtitle = "${userProfile.totalViewsLabel} total views · ${userProfile.subscriberCountLabel}",
                            onClick = {
                                openDetailDialog(
                                    title = "Your Vizmo Channel Data",
                                    body = "Channel: ${userProfile.name} (${userProfile.handle})\n" +
                                        "Subscribers: ${userProfile.subscriberCountLabel}\n" +
                                        "Total Views: ${userProfile.totalViewsLabel}\n" +
                                        "Watch History Saved: $historyCount item(s)\n" +
                                        "History Recording: ${if (appSettings.pauseWatchHistory) "Paused" else "Active"}",
                                    actionLabel = "Edit Channel",
                                    onAction = onOpenEditChannel
                                )
                            }
                        )
                        SettingsActionRow(
                            title = "Download a copy of your data",
                            subtitle = "Export playlists, watch history, and channel metadata",
                            onClick = {
                                openDetailDialog(
                                    title = "Export Vizmo Data Archive",
                                    body = "Includes your channel profile, saved playlists, $historyCount watch history entries, notification preferences, and ${paymentVouchers.size} receipt(s).\n\nDestination: ${userProfile.email.ifBlank { userProfile.handle }}",
                                    actionLabel = "Request Export",
                                    onAction = {
                                        onShowMessage("Data export request queued for ${userProfile.email.ifBlank { userProfile.handle }}")
                                    }
                                )
                            }
                        )
                        SettingsActionRow(
                            title = "Report a problem or policy question",
                            subtitle = "Contact Vizmo Support with screenshots and diagnostics",
                            trailingBadge = if (openSupportTicketsCount > 0) "$openSupportTicketsCount" else null,
                            onClick = onOpenSupportClick
                        )
                    }

                    SettingsDestination.PRIVACY -> {
                        SettingsToggleRow(
                            title = "Keep all my subscriptions private",
                            subtitle = "Your subscriptions won't be visible to others on your channel",
                            checked = appSettings.keepSubscriptionsPrivate,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(keepSubscriptionsPrivate = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Keep all my saved playlists private",
                            subtitle = "Saved playlists like Watch Later stay visible only to you",
                            checked = appSettings.keepSavedPlaylistsPrivate,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(keepSavedPlaylistsPrivate = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Personalized ads",
                            subtitle = "Use your Vizmo watch interests to tailor ad relevance",
                            checked = appSettings.personalizedAdsEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(personalizedAdsEnabled = enabled) }
                            }
                        )
                    }

                    SettingsDestination.CONNECTED_APPS -> {
                        SettingsInfoBanner(
                            title = "Connected Accounts & Integrations",
                            body = "Manage connected viewing devices and account sign-in. Creator monetization & payout accounts are managed inside Monetization (Creator Studio)."
                        )
                        val isSignedInGoogle = userProfile.uid.isNotBlank() && userProfile.uid != "guest_creator"
                        SettingsActionRow(
                            title = "Google Account",
                            subtitle = if (isSignedInGoogle) "Connected (${userProfile.email.ifBlank { userProfile.handle }})" else "Not signed in",
                            trailingBadge = if (isSignedInGoogle) "Connected" else "Connect",
                            onClick = {
                                openDetailDialog(
                                    title = "Google Account Integration",
                                    body = if (isSignedInGoogle) {
                                        "Connected to ${userProfile.email.ifBlank { userProfile.handle }} for cloud Firestore sync and Google Sign-In."
                                    } else {
                                        "Sign in with Google to connect your account across devices."
                                    },
                                    actionLabel = if (isSignedInGoogle) "Switch Account" else "Sign In",
                                    onAction = onSignOutClick
                                )
                            }
                        )
                        SettingsActionRow(
                            title = "Vizmo Cast / Smart TV",
                            subtitle = if (appSettings.pictureInPicture) "Ready to cast on local Wi-Fi" else "Available when on Wi-Fi",
                            trailingBadge = "Available",
                            onClick = {
                                openDetailDialog(
                                    title = "Vizmo Cast / Smart TV",
                                    body = "Connect your phone and Smart TV to the same Wi-Fi network to cast Vizmo videos and live streams in ${appSettings.wifiVideoQuality} quality."
                                )
                            }
                        )
                    }

                    // SECTION 2: VIDEO AND AUDIO PREFERENCES
                    SettingsDestination.QUALITY -> {
                        SettingsSectionHeader(title = "Video quality on mobile networks")
                        SettingsChoiceRow(
                            title = "Mobile network quality",
                            currentValue = appSettings.mobileVideoQuality,
                            options = listOf("Auto (recommended)", "Higher picture quality", "Data saver"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(mobileVideoQuality = choice) }
                            }
                        )
                        HorizontalDivider(color = VizmoDivider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsSectionHeader(title = "Video quality on Wi-Fi")
                        SettingsChoiceRow(
                            title = "Wi-Fi quality",
                            currentValue = appSettings.wifiVideoQuality,
                            options = listOf("Auto (recommended)", "Higher picture quality", "Data saver"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(wifiVideoQuality = choice) }
                            }
                        )
                    }

                    SettingsDestination.PLAYBACK -> {
                        SettingsToggleRow(
                            title = "Autoplay next video",
                            subtitle = "Automatically play a related video when the current video finishes",
                            checked = appSettings.autoplayNextVideo,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(autoplayNextVideo = enabled) }
                            }
                        )
                        SettingsChoiceRow(
                            title = "Playback in feeds",
                            currentValue = appSettings.playbackInFeeds,
                            options = listOf("Always on", "Wi-Fi only", "Off"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(playbackInFeeds = choice) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Picture-in-picture",
                            subtitle = "Continue watching in a floating window when switching apps",
                            checked = appSettings.pictureInPicture,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(pictureInPicture = enabled) }
                            }
                        )
                        SettingsChoiceRow(
                            title = "Default playback speed",
                            currentValue = appSettings.defaultPlaybackSpeed,
                            options = listOf("0.75x", "1.0x (Normal)", "1.25x", "1.5x", "2.0x"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(defaultPlaybackSpeed = choice) }
                            }
                        )
                    }

                    SettingsDestination.CAPTIONS -> {
                        SettingsToggleRow(
                            title = "Show captions",
                            subtitle = "Display subtitles automatically when available on videos and Shorts",
                            checked = appSettings.captionsEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(captionsEnabled = enabled) }
                            }
                        )
                        SettingsChoiceRow(
                            title = "Language",
                            currentValue = appSettings.captionLanguage,
                            options = VizmoSupportedLanguages.captionLanguages,
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(captionLanguage = choice) }
                                onShowMessage("Caption language saved: $choice")
                            }
                        )
                        SettingsChoiceRow(
                            title = "Text size",
                            currentValue = appSettings.captionTextSize,
                            options = listOf("Small", "Medium", "Large", "Extra large"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(captionTextSize = choice) }
                            }
                        )
                        SettingsChoiceRow(
                            title = "Caption style",
                            currentValue = appSettings.captionStyle,
                            options = listOf(
                                "Default (White on dark)",
                                "Yellow on black",
                                "White on transparent",
                                "High contrast"
                            ),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(captionStyle = choice) }
                            }
                        )
                    }

                    SettingsDestination.DATA_SAVING -> {
                        SettingsToggleRow(
                            title = "Data saving mode",
                            subtitle = "Automatically adjusts settings to save mobile data",
                            checked = appSettings.dataSavingMode,
                            onCheckedChange = { enabled ->
                                onUpdateSettings {
                                    it.copy(
                                        dataSavingMode = enabled,
                                        reduceVideoQualityOnMobile = enabled,
                                        reduceDownloadQuality = enabled
                                    )
                                }
                            }
                        )
                        HorizontalDivider(color = VizmoDivider, modifier = Modifier.padding(vertical = 8.dp))
                        SettingsToggleRow(
                            title = "Reduce video quality",
                            subtitle = "Lower video resolution when streaming on mobile networks",
                            checked = appSettings.reduceVideoQualityOnMobile,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(reduceVideoQualityOnMobile = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Reduce download quality",
                            subtitle = "Use compact file sizes for offline videos",
                            checked = appSettings.reduceDownloadQuality,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(reduceDownloadQuality = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Only upload over Wi-Fi",
                            subtitle = "Pause creator video and Short uploads until connected to Wi-Fi",
                            checked = appSettings.uploadOverWifiOnly,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(uploadOverWifiOnly = enabled) }
                            }
                        )
                    }

                    SettingsDestination.DOWNLOADS -> {
                        SettingsChoiceRow(
                            title = "Download quality",
                            currentValue = appSettings.downloadQuality,
                            options = listOf("Full HD (1080p)", "High (720p)", "Medium (360p)", "Ask each time"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(downloadQuality = choice) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Download over Wi-Fi only",
                            subtitle = "Save mobile data when downloading videos and live replays",
                            checked = appSettings.downloadOverWifiOnly,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(downloadOverWifiOnly = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Smart downloads",
                            subtitle = "Automatically cache recommended videos when on Wi-Fi",
                            checked = appSettings.smartDownloadsEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(smartDownloadsEnabled = enabled) }
                            }
                        )
                    }

                    SettingsDestination.LIVE_CHAT -> {
                        SettingsChoiceRow(
                            title = "Default chat view",
                            currentValue = appSettings.liveChatDefaultView,
                            options = listOf("Top chat", "Live chat (all messages)"),
                            onSelect = { choice ->
                                onUpdateSettings { it.copy(liveChatDefaultView = choice) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Hold potentially inappropriate messages",
                            subtitle = "Automatically filter spam and abusive live chat messages",
                            checked = appSettings.holdPotentiallyInappropriateChat,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(holdPotentiallyInappropriateChat = enabled) }
                            }
                        )
                        SettingsToggleRow(
                            title = "Show live gift & cheer animations",
                            subtitle = "Display animated Super Cheers and badges during livestreams",
                            checked = appSettings.showLiveGiftAnimations,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { it.copy(showLiveGiftAnimations = enabled) }
                            }
                        )
                    }
                }
            }
        }
    }

    val dialogTitle = activeDialogTitle
    if (dialogTitle != null) {
        AlertDialog(
            onDismissRequest = { activeDialogTitle = null },
            containerColor = VizmoSurface,
            title = {
                Text(
                    text = dialogTitle,
                    fontWeight = FontWeight.Bold,
                    color = VizmoTextPrimary
                )
            },
            text = {
                Text(
                    text = activeDialogBody,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VizmoTextSecondary
                )
            },
            confirmButton = {
                val actionLbl = activeDialogActionLabel
                val actionCb = activeDialogAction
                if (actionLbl != null && actionCb != null) {
                    TextButton(
                        onClick = {
                            activeDialogTitle = null
                            actionCb()
                        }
                    ) {
                        Text(actionLbl, color = VizmoOrange, fontWeight = FontWeight.Bold)
                    }
                } else {
                    TextButton(onClick = { activeDialogTitle = null }) {
                        Text("Done", color = VizmoOrange, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = if (activeDialogActionLabel != null) {
                {
                    TextButton(onClick = { activeDialogTitle = null }) {
                        Text("Close", color = VizmoTextSecondary)
                    }
                }
            } else null
        )
    }
}

@Composable
private fun SettingsInfoBanner(
    title: String,
    body: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(VizmoSurface)
            .border(1.dp, VizmoDivider, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(
                color = VizmoTextPrimary,
                fontWeight = FontWeight.Bold
            )
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall.copy(
                color = VizmoTextSecondary,
                lineHeight = 18.sp
            )
        )
    }
}
