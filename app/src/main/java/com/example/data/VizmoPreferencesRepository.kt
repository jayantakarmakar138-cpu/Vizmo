package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.VizmoAppSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.vizmoDataStore by preferencesDataStore(name = "vizmo_user_prefs")

data class PersistedUserState(
    val subscribedChannelIds: Set<String> = VizmoSampleCatalog.initialSubscribedChannelIds,
    val likedVideoIds: Set<String> = emptySet(),
    val dislikedVideoIds: Set<String> = emptySet(),
    val watchLaterIds: Set<String> = setOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ"),
    val likedShortIds: Set<String> = emptySet(),
    val historyVideoIds: List<String> = listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE"),
    val categoryInterests: Map<String, Int> = emptyMap(),
    val channelMembershipsByCreatorId: Map<String, String> = emptyMap(),
    val appSettings: VizmoAppSettings = VizmoAppSettings(),
    val lastSyncedBundleVersion: String = VizmoLiveReleaseConfig.DEFAULT_BUNDLE_VERSION
)

class VizmoPreferencesRepository(private val context: Context) {

    private object Keys {
        val SUBSCRIBED_CHANNELS = stringSetPreferencesKey("subscribed_channels")
        val LIKED_VIDEOS = stringSetPreferencesKey("liked_videos")
        val DISLIKED_VIDEOS = stringSetPreferencesKey("disliked_videos")
        val WATCH_LATER = stringSetPreferencesKey("watch_later")
        val LIKED_SHORTS = stringSetPreferencesKey("liked_shorts")
        val WATCH_HISTORY = stringPreferencesKey("watch_history_csv")
        val CATEGORY_INTERESTS = stringPreferencesKey("category_interests_csv")
        val CHANNEL_MEMBERSHIPS = stringPreferencesKey("channel_memberships_csv")

        // Settings keys
        val APPEARANCE_MODE = stringPreferencesKey("set_appearance_mode")
        val RESTRICTED_MODE = booleanPreferencesKey("set_restricted_mode")
        val DOUBLE_TAP_SEEK = intPreferencesKey("set_double_tap_seek")
        val ZOOM_TO_FILL = booleanPreferencesKey("set_zoom_to_fill")
        val SUPERVISED_EXPERIENCE = booleanPreferencesKey("set_supervised_exp")
        val CONTENT_AGE_FILTER = stringPreferencesKey("set_content_age_filter")
        val APP_LANGUAGE = stringPreferencesKey("set_app_language")
        val AUDIO_LANGUAGE = stringPreferencesKey("set_audio_language")
        val CONTENT_LANGUAGE = stringPreferencesKey("set_content_language")
        val REMIND_BREAK = booleanPreferencesKey("set_remind_break")
        val BREAK_MINUTES = intPreferencesKey("set_break_minutes")
        val BEDTIME_REMINDER = booleanPreferencesKey("set_bedtime_reminder")
        val BEDTIME_WINDOW_LABEL = stringPreferencesKey("set_bedtime_window_label")
        val NOTIFY_SUBS = booleanPreferencesKey("set_notify_subs")
        val NOTIFY_RECOMMENDED = booleanPreferencesKey("set_notify_recommended")
        val NOTIFY_COMMENTS = booleanPreferencesKey("set_notify_comments")
        val NOTIFY_LIVE = booleanPreferencesKey("set_notify_live")
        val NOTIFY_DIGEST = booleanPreferencesKey("set_notify_digest")
        val PAUSE_WATCH_HISTORY = booleanPreferencesKey("set_pause_watch_history")
        val PAUSE_SEARCH_HISTORY = booleanPreferencesKey("set_pause_search_history")
        val PRIVATE_SUBS = booleanPreferencesKey("set_private_subs")
        val PRIVATE_PLAYLISTS = booleanPreferencesKey("set_private_playlists")
        val PERSONALIZED_ADS = booleanPreferencesKey("set_personalized_ads")
        val MOBILE_QUALITY = stringPreferencesKey("set_mobile_quality")
        val WIFI_QUALITY = stringPreferencesKey("set_wifi_quality")
        val AUTOPLAY_NEXT = booleanPreferencesKey("set_autoplay_next")
        val PLAYBACK_FEEDS = stringPreferencesKey("set_playback_feeds")
        val PIP_ENABLED = booleanPreferencesKey("set_pip_enabled")
        val DEFAULT_SPEED = stringPreferencesKey("set_default_speed")
        val CAPTIONS_ENABLED = booleanPreferencesKey("set_captions_enabled")
        val CAPTION_LANG = stringPreferencesKey("set_caption_lang")
        val CAPTION_SIZE = stringPreferencesKey("set_caption_size")
        val CAPTION_STYLE = stringPreferencesKey("set_caption_style")
        val DATA_SAVING = booleanPreferencesKey("set_data_saving")
        val REDUCE_VIDEO_QUALITY = booleanPreferencesKey("set_reduce_video_quality")
        val REDUCE_DOWNLOAD_QUALITY = booleanPreferencesKey("set_reduce_download_quality")
        val UPLOAD_WIFI_ONLY = booleanPreferencesKey("set_upload_wifi_only")
        val DOWNLOAD_QUALITY = stringPreferencesKey("set_download_quality")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("set_download_wifi_only")
        val SMART_DOWNLOADS = booleanPreferencesKey("set_smart_downloads")
        val LIVE_CHAT_VIEW = stringPreferencesKey("set_live_chat_view")
        val HOLD_INAPPROPRIATE_CHAT = booleanPreferencesKey("set_hold_inappropriate_chat")
        val LIVE_GIFT_ANIMATIONS = booleanPreferencesKey("set_live_gift_animations")
        val LAST_SYNCED_BUNDLE_VERSION = stringPreferencesKey("ota_last_synced_bundle_version")
    }

    val userState: Flow<PersistedUserState> = context.vizmoDataStore.data
        .map { prefs ->
            val historyCsv = prefs[Keys.WATCH_HISTORY]
            val historyList = if (historyCsv == null) {
                listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE")
            } else if (historyCsv.isBlank()) {
                emptyList()
            } else {
                historyCsv.split(",").filter { it.isNotBlank() }
            }
            val parsedInterests = parseCategoryInterestsCsv(prefs[Keys.CATEGORY_INTERESTS])
            val parsedMemberships = parseChannelMembershipsCsv(prefs[Keys.CHANNEL_MEMBERSHIPS])
            val defaults = VizmoAppSettings()
            val settings = VizmoAppSettings(
                appearanceMode = prefs[Keys.APPEARANCE_MODE] ?: defaults.appearanceMode,
                restrictedMode = prefs[Keys.RESTRICTED_MODE] ?: defaults.restrictedMode,
                doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK] ?: defaults.doubleTapSeekSeconds,
                zoomToFillScreen = prefs[Keys.ZOOM_TO_FILL] ?: defaults.zoomToFillScreen,
                supervisedExperienceEnabled = prefs[Keys.SUPERVISED_EXPERIENCE] ?: defaults.supervisedExperienceEnabled,
                contentAgeFilter = prefs[Keys.CONTENT_AGE_FILTER] ?: defaults.contentAgeFilter,
                appLanguage = prefs[Keys.APP_LANGUAGE] ?: defaults.appLanguage,
                preferredAudioLanguage = prefs[Keys.AUDIO_LANGUAGE] ?: defaults.preferredAudioLanguage,
                preferredContentLanguage = prefs[Keys.CONTENT_LANGUAGE] ?: defaults.preferredContentLanguage,
                remindBreakEnabled = prefs[Keys.REMIND_BREAK] ?: defaults.remindBreakEnabled,
                breakReminderMinutes = prefs[Keys.BREAK_MINUTES] ?: defaults.breakReminderMinutes,
                bedtimeReminderEnabled = prefs[Keys.BEDTIME_REMINDER] ?: defaults.bedtimeReminderEnabled,
                bedtimeWindowLabel = prefs[Keys.BEDTIME_WINDOW_LABEL] ?: defaults.bedtimeWindowLabel,
                notifySubscriptions = prefs[Keys.NOTIFY_SUBS] ?: defaults.notifySubscriptions,
                notifyRecommended = prefs[Keys.NOTIFY_RECOMMENDED] ?: defaults.notifyRecommended,
                notifyCommentsReplies = prefs[Keys.NOTIFY_COMMENTS] ?: defaults.notifyCommentsReplies,
                notifyLiveStreams = prefs[Keys.NOTIFY_LIVE] ?: defaults.notifyLiveStreams,
                notifyDigestOnly = prefs[Keys.NOTIFY_DIGEST] ?: defaults.notifyDigestOnly,
                pauseWatchHistory = prefs[Keys.PAUSE_WATCH_HISTORY] ?: defaults.pauseWatchHistory,
                pauseSearchHistory = prefs[Keys.PAUSE_SEARCH_HISTORY] ?: defaults.pauseSearchHistory,
                keepSubscriptionsPrivate = prefs[Keys.PRIVATE_SUBS] ?: defaults.keepSubscriptionsPrivate,
                keepSavedPlaylistsPrivate = prefs[Keys.PRIVATE_PLAYLISTS] ?: defaults.keepSavedPlaylistsPrivate,
                personalizedAdsEnabled = prefs[Keys.PERSONALIZED_ADS] ?: defaults.personalizedAdsEnabled,
                mobileVideoQuality = prefs[Keys.MOBILE_QUALITY] ?: defaults.mobileVideoQuality,
                wifiVideoQuality = prefs[Keys.WIFI_QUALITY] ?: defaults.wifiVideoQuality,
                autoplayNextVideo = prefs[Keys.AUTOPLAY_NEXT] ?: defaults.autoplayNextVideo,
                playbackInFeeds = prefs[Keys.PLAYBACK_FEEDS] ?: defaults.playbackInFeeds,
                pictureInPicture = prefs[Keys.PIP_ENABLED] ?: defaults.pictureInPicture,
                defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: defaults.defaultPlaybackSpeed,
                captionsEnabled = prefs[Keys.CAPTIONS_ENABLED] ?: defaults.captionsEnabled,
                captionLanguage = prefs[Keys.CAPTION_LANG] ?: defaults.captionLanguage,
                captionTextSize = prefs[Keys.CAPTION_SIZE] ?: defaults.captionTextSize,
                captionStyle = prefs[Keys.CAPTION_STYLE] ?: defaults.captionStyle,
                dataSavingMode = prefs[Keys.DATA_SAVING] ?: defaults.dataSavingMode,
                reduceVideoQualityOnMobile = prefs[Keys.REDUCE_VIDEO_QUALITY] ?: defaults.reduceVideoQualityOnMobile,
                reduceDownloadQuality = prefs[Keys.REDUCE_DOWNLOAD_QUALITY] ?: defaults.reduceDownloadQuality,
                uploadOverWifiOnly = prefs[Keys.UPLOAD_WIFI_ONLY] ?: defaults.uploadOverWifiOnly,
                downloadQuality = prefs[Keys.DOWNLOAD_QUALITY] ?: defaults.downloadQuality,
                downloadOverWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: defaults.downloadOverWifiOnly,
                smartDownloadsEnabled = prefs[Keys.SMART_DOWNLOADS] ?: defaults.smartDownloadsEnabled,
                liveChatDefaultView = prefs[Keys.LIVE_CHAT_VIEW] ?: defaults.liveChatDefaultView,
                holdPotentiallyInappropriateChat = prefs[Keys.HOLD_INAPPROPRIATE_CHAT] ?: defaults.holdPotentiallyInappropriateChat,
                showLiveGiftAnimations = prefs[Keys.LIVE_GIFT_ANIMATIONS] ?: defaults.showLiveGiftAnimations
            )
            PersistedUserState(
                subscribedChannelIds = prefs[Keys.SUBSCRIBED_CHANNELS]
                    ?: VizmoSampleCatalog.initialSubscribedChannelIds,
                likedVideoIds = prefs[Keys.LIKED_VIDEOS] ?: emptySet(),
                dislikedVideoIds = prefs[Keys.DISLIKED_VIDEOS] ?: emptySet(),
                watchLaterIds = prefs[Keys.WATCH_LATER] ?: setOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ"),
                likedShortIds = prefs[Keys.LIKED_SHORTS] ?: emptySet(),
                historyVideoIds = historyList,
                categoryInterests = parsedInterests,
                channelMembershipsByCreatorId = parsedMemberships,
                appSettings = settings,
                lastSyncedBundleVersion = prefs[Keys.LAST_SYNCED_BUNDLE_VERSION]
                    ?: VizmoLiveReleaseConfig.DEFAULT_BUNDLE_VERSION
            )
        }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(PersistedUserState())
        }

    suspend fun toggleSubscribe(channelId: String) {
        context.vizmoDataStore.edit { prefs ->
            val current = (prefs[Keys.SUBSCRIBED_CHANNELS]
                ?: VizmoSampleCatalog.initialSubscribedChannelIds).toMutableSet()
            if (!current.add(channelId)) {
                current.remove(channelId)
            }
            prefs[Keys.SUBSCRIBED_CHANNELS] = current
        }
    }

    suspend fun toggleLikeVideo(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val likes = (prefs[Keys.LIKED_VIDEOS] ?: emptySet()).toMutableSet()
            val dislikes = (prefs[Keys.DISLIKED_VIDEOS] ?: emptySet()).toMutableSet()
            if (likes.contains(videoId)) {
                likes.remove(videoId)
            } else {
                likes.add(videoId)
                dislikes.remove(videoId)
            }
            prefs[Keys.LIKED_VIDEOS] = likes
            prefs[Keys.DISLIKED_VIDEOS] = dislikes
        }
    }

    suspend fun toggleDislikeVideo(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val likes = (prefs[Keys.LIKED_VIDEOS] ?: emptySet()).toMutableSet()
            val dislikes = (prefs[Keys.DISLIKED_VIDEOS] ?: emptySet()).toMutableSet()
            if (dislikes.contains(videoId)) {
                dislikes.remove(videoId)
            } else {
                dislikes.add(videoId)
                likes.remove(videoId)
            }
            prefs[Keys.LIKED_VIDEOS] = likes
            prefs[Keys.DISLIKED_VIDEOS] = dislikes
        }
    }

    suspend fun toggleWatchLater(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val current = (prefs[Keys.WATCH_LATER] ?: setOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ")).toMutableSet()
            if (!current.add(videoId)) {
                current.remove(videoId)
            }
            prefs[Keys.WATCH_LATER] = current
        }
    }

    suspend fun toggleLikeShort(shortId: String) {
        context.vizmoDataStore.edit { prefs ->
            val current = (prefs[Keys.LIKED_SHORTS] ?: emptySet()).toMutableSet()
            if (!current.add(shortId)) {
                current.remove(shortId)
            }
            prefs[Keys.LIKED_SHORTS] = current
        }
    }

    suspend fun recordWatchHistory(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val existing = prefs[Keys.WATCH_HISTORY]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE")
            val updated = (listOf(videoId) + existing.filter { it != videoId }).take(20)
            prefs[Keys.WATCH_HISTORY] = updated.joinToString(",")
        }
    }

    suspend fun saveCategoryInterests(interests: Map<String, Int>) {
        context.vizmoDataStore.edit { prefs ->
            val encoded = interests.entries
                .mapNotNull { (key, value) ->
                    val cleanKey = key.trim().uppercase().replace(Regex("[^A-Z0-9_]"), "").take(32)
                    val cleanVal = value.coerceIn(0, 10_000)
                    if (cleanKey.isNotBlank() && cleanVal > 0) cleanKey to cleanVal else null
                }
                .sortedByDescending { it.second }
                .take(20)
                .joinToString(",") { "${it.first}:${it.second}" }
            prefs[Keys.CATEGORY_INTERESTS] = encoded
        }
    }

    private fun parseCategoryInterestsCsv(csv: String?): Map<String, Int> {
        if (csv.isNullOrBlank()) return emptyMap()
        return csv.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size != 2) return@mapNotNull null
                val key = parts[0].trim().uppercase().take(32)
                val score = parts[1].trim().toIntOrNull()?.coerceIn(0, 10_000) ?: return@mapNotNull null
                if (key.isNotBlank() && score > 0) key to score else null
            }
            .take(20)
            .toMap()
    }

    suspend fun saveChannelMembership(creatorId: String, tierId: String?) {
        val cleanCreatorId = creatorId.trim().replace(",", "_").replace(":", "_").take(128)
        if (cleanCreatorId.isBlank()) return
        context.vizmoDataStore.edit { prefs ->
            val current = parseChannelMembershipsCsv(prefs[Keys.CHANNEL_MEMBERSHIPS]).toMutableMap()
            val cleanTier = tierId?.trim()?.uppercase()?.take(32)?.takeIf { it.isNotBlank() }
            if (cleanTier == null) {
                current.remove(cleanCreatorId)
            } else {
                current[cleanCreatorId] = cleanTier
            }
            prefs[Keys.CHANNEL_MEMBERSHIPS] = current.entries
                .take(100)
                .joinToString(",") { "${it.key}:${it.value}" }
        }
    }

    private fun parseChannelMembershipsCsv(csv: String?): Map<String, String> {
        if (csv.isNullOrBlank()) return emptyMap()
        return csv.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size != 2) return@mapNotNull null
                val creatorId = parts[0].trim().take(128)
                val tierId = parts[1].trim().uppercase().take(32)
                if (creatorId.isNotBlank() && tierId.isNotBlank()) creatorId to tierId else null
            }
            .take(100)
            .toMap()
    }

    suspend fun clearWatchHistory() {
        context.vizmoDataStore.edit { prefs ->
            prefs[Keys.WATCH_HISTORY] = ""
        }
    }

    suspend fun saveAppSettings(settings: VizmoAppSettings) {
        context.vizmoDataStore.edit { prefs ->
            prefs[Keys.APPEARANCE_MODE] = settings.appearanceMode
            prefs[Keys.RESTRICTED_MODE] = settings.restrictedMode
            prefs[Keys.DOUBLE_TAP_SEEK] = settings.doubleTapSeekSeconds
            prefs[Keys.ZOOM_TO_FILL] = settings.zoomToFillScreen
            prefs[Keys.SUPERVISED_EXPERIENCE] = settings.supervisedExperienceEnabled
            prefs[Keys.CONTENT_AGE_FILTER] = settings.contentAgeFilter
            prefs[Keys.APP_LANGUAGE] = settings.appLanguage
            prefs[Keys.AUDIO_LANGUAGE] = settings.preferredAudioLanguage
            prefs[Keys.CONTENT_LANGUAGE] = settings.preferredContentLanguage
            prefs[Keys.REMIND_BREAK] = settings.remindBreakEnabled
            prefs[Keys.BREAK_MINUTES] = settings.breakReminderMinutes
            prefs[Keys.BEDTIME_REMINDER] = settings.bedtimeReminderEnabled
            prefs[Keys.BEDTIME_WINDOW_LABEL] = settings.bedtimeWindowLabel
            prefs[Keys.NOTIFY_SUBS] = settings.notifySubscriptions
            prefs[Keys.NOTIFY_RECOMMENDED] = settings.notifyRecommended
            prefs[Keys.NOTIFY_COMMENTS] = settings.notifyCommentsReplies
            prefs[Keys.NOTIFY_LIVE] = settings.notifyLiveStreams
            prefs[Keys.NOTIFY_DIGEST] = settings.notifyDigestOnly
            prefs[Keys.PAUSE_WATCH_HISTORY] = settings.pauseWatchHistory
            prefs[Keys.PAUSE_SEARCH_HISTORY] = settings.pauseSearchHistory
            prefs[Keys.PRIVATE_SUBS] = settings.keepSubscriptionsPrivate
            prefs[Keys.PRIVATE_PLAYLISTS] = settings.keepSavedPlaylistsPrivate
            prefs[Keys.PERSONALIZED_ADS] = settings.personalizedAdsEnabled
            prefs[Keys.MOBILE_QUALITY] = settings.mobileVideoQuality
            prefs[Keys.WIFI_QUALITY] = settings.wifiVideoQuality
            prefs[Keys.AUTOPLAY_NEXT] = settings.autoplayNextVideo
            prefs[Keys.PLAYBACK_FEEDS] = settings.playbackInFeeds
            prefs[Keys.PIP_ENABLED] = settings.pictureInPicture
            prefs[Keys.DEFAULT_SPEED] = settings.defaultPlaybackSpeed
            prefs[Keys.CAPTIONS_ENABLED] = settings.captionsEnabled
            prefs[Keys.CAPTION_LANG] = settings.captionLanguage
            prefs[Keys.CAPTION_SIZE] = settings.captionTextSize
            prefs[Keys.CAPTION_STYLE] = settings.captionStyle
            prefs[Keys.DATA_SAVING] = settings.dataSavingMode
            prefs[Keys.REDUCE_VIDEO_QUALITY] = settings.reduceVideoQualityOnMobile
            prefs[Keys.REDUCE_DOWNLOAD_QUALITY] = settings.reduceDownloadQuality
            prefs[Keys.UPLOAD_WIFI_ONLY] = settings.uploadOverWifiOnly
            prefs[Keys.DOWNLOAD_QUALITY] = settings.downloadQuality
            prefs[Keys.DOWNLOAD_WIFI_ONLY] = settings.downloadOverWifiOnly
            prefs[Keys.SMART_DOWNLOADS] = settings.smartDownloadsEnabled
            prefs[Keys.LIVE_CHAT_VIEW] = settings.liveChatDefaultView
            prefs[Keys.HOLD_INAPPROPRIATE_CHAT] = settings.holdPotentiallyInappropriateChat
            prefs[Keys.LIVE_GIFT_ANIMATIONS] = settings.showLiveGiftAnimations
        }
    }

    suspend fun saveLastSyncedBundleVersion(bundleVersion: String) {
        val clean = bundleVersion.trim().take(32)
        if (clean.isBlank()) return
        context.vizmoDataStore.edit { prefs ->
            prefs[Keys.LAST_SYNCED_BUNDLE_VERSION] = clean
        }
    }
}
