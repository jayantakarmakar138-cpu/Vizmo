package com.example.data.model

enum class SettingsSection(val title: String) {
    ACCOUNT("Account"),
    VIDEO_AUDIO("Video and audio preferences")
}

enum class SettingsDestination(
    val title: String,
    val section: SettingsSection
) {
    // Section 1: Account
    GENERAL("General", SettingsSection.ACCOUNT),
    SWITCH_OR_MANAGE_ACCOUNT("Switch or manage account", SettingsSection.ACCOUNT),
    FAMILY_CENTRE("Family Centre", SettingsSection.ACCOUNT),
    LANGUAGES("Languages", SettingsSection.ACCOUNT),
    TIME_MANAGEMENT("Time management", SettingsSection.ACCOUNT),
    NOTIFICATIONS("Notifications", SettingsSection.ACCOUNT),
    PURCHASES_AND_MEMBERSHIPS("Purchases and memberships", SettingsSection.ACCOUNT),
    BILLING_AND_PAYMENTS("Billing and payments", SettingsSection.ACCOUNT),
    MANAGE_ALL_HISTORY("Manage all history", SettingsSection.ACCOUNT),
    YOUR_DATA_IN_VIZMO("Your data in Vizmo", SettingsSection.ACCOUNT),
    PRIVACY("Privacy", SettingsSection.ACCOUNT),
    CONNECTED_APPS("Connected apps", SettingsSection.ACCOUNT),

    // Section 2: Video and audio preferences
    QUALITY("Quality", SettingsSection.VIDEO_AUDIO),
    PLAYBACK("Playback", SettingsSection.VIDEO_AUDIO),
    CAPTIONS("Captions", SettingsSection.VIDEO_AUDIO),
    DATA_SAVING("Data saving", SettingsSection.VIDEO_AUDIO),
    DOWNLOADS("Downloads", SettingsSection.VIDEO_AUDIO),
    LIVE_CHAT("Live chat", SettingsSection.VIDEO_AUDIO)
}

data class VizmoAppSettings(
    // General
    val appearanceMode: String = "Light theme",
    val restrictedMode: Boolean = false,
    val doubleTapSeekSeconds: Int = 10,
    val zoomToFillScreen: Boolean = false,
    // Family Centre
    val supervisedExperienceEnabled: Boolean = false,
    val contentAgeFilter: String = "Explore (13+)",
    // Languages
    val appLanguage: String = "English (US)",
    val preferredAudioLanguage: String = "Original audio",
    val preferredContentLanguage: String = "All languages",
    // Time management
    val remindBreakEnabled: Boolean = false,
    val breakReminderMinutes: Int = 60,
    val bedtimeReminderEnabled: Boolean = false,
    val bedtimeWindowLabel: String = "11:00 PM – 7:00 AM",
    // Notifications
    val notifySubscriptions: Boolean = true,
    val notifyRecommended: Boolean = true,
    val notifyCommentsReplies: Boolean = true,
    val notifyLiveStreams: Boolean = true,
    val notifyDigestOnly: Boolean = false,
    // History & Privacy
    val pauseWatchHistory: Boolean = false,
    val pauseSearchHistory: Boolean = false,
    val keepSubscriptionsPrivate: Boolean = true,
    val keepSavedPlaylistsPrivate: Boolean = true,
    val personalizedAdsEnabled: Boolean = true,
    // Video quality
    val mobileVideoQuality: String = "Auto (recommended)",
    val wifiVideoQuality: String = "Higher picture quality",
    // Playback
    val autoplayNextVideo: Boolean = true,
    val playbackInFeeds: String = "Wi-Fi only",
    val pictureInPicture: Boolean = true,
    val defaultPlaybackSpeed: String = "1.0x (Normal)",
    // Captions
    val captionsEnabled: Boolean = false,
    val captionLanguage: String = "English",
    val captionTextSize: String = "Medium",
    val captionStyle: String = "Default (White on dark)",
    // Data saving
    val dataSavingMode: Boolean = false,
    val reduceVideoQualityOnMobile: Boolean = false,
    val reduceDownloadQuality: Boolean = false,
    val uploadOverWifiOnly: Boolean = true,
    // Downloads
    val downloadQuality: String = "High (720p)",
    val downloadOverWifiOnly: Boolean = true,
    val smartDownloadsEnabled: Boolean = true,
    // Live chat
    val liveChatDefaultView: String = "Top chat",
    val holdPotentiallyInappropriateChat: Boolean = true,
    val showLiveGiftAnimations: Boolean = true
)

data class ChannelPlaylistFolder(
    val id: String,
    val title: String,
    val isPublic: Boolean,
    val description: String = "",
    val videos: List<VideoItem>
)

data class ChannelScheduledLive(
    val id: String,
    val title: String,
    val scheduledDateLabel: String,
    val isPublic: Boolean,
    val thumbnailUrl: String? = null,
    val waitingCount: Int = 0
)

data class ChannelPollOption(
    val id: String,
    val label: String,
    val votes: Int
)

data class LocalChannelPostItem(
    val id: String,
    val text: String,
    val timeLabel: String,
    val statusBucket: String, // "published", "scheduled", "archived", "polls"
    val likesCount: Int = 0,
    val commentsCount: Int = 0,
    val pollOptions: List<ChannelPollOption> = emptyList(),
    val selectedPollOptionId: String? = null,
    val scheduledForLabel: String? = null
)

object VizmoSupportedLanguages {
    val appLanguages: List<String> = listOf(
        "English (India)",
        "English (US)",
        "English (UK)",
        "Bengali (বাংলা)",
        "Hindi (हिन्दी)",
        "Assamese (অসমীয়া)",
        "Tamil (தமிழ்)",
        "Telugu (తెలుగు)",
        "Marathi (मराठी)",
        "Gujarati (ગુજરાતી)",
        "Kannada (ಕನ್ನಡ)",
        "Malayalam (മലയാളം)",
        "Punjabi (ਪੰਜਾਬੀ)",
        "Odia (ଓଡ଼ିଆ)",
        "Urdu (اردو)",
        "Nepali (नेपाली)",
        "Arabic (العربية)",
        "Spanish (Español)",
        "French (Français)",
        "Japanese (日本語)"
    )

    val audioTrackLanguages: List<String> = listOf("Original audio") + appLanguages

    val contentLanguages: List<String> = listOf("All languages") + appLanguages

    val captionLanguages: List<String> = listOf("Auto-translate") + appLanguages

    val bedtimeSchedules: List<String> = listOf(
        "10:00 PM – 6:00 AM",
        "10:30 PM – 6:30 AM",
        "11:00 PM – 7:00 AM",
        "11:30 PM – 7:30 AM",
        "12:00 AM – 8:00 AM"
    )
}

