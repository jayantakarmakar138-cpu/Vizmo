package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()

    val providerInfoList = runCatching {
        currentUser?.providerData?.map { provider ->
            JSONObject().apply {
                put("providerId", provider.providerId)
                put("email", provider.email)
            }
        }
    }.getOrNull() ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserCreator(
    @DocumentId val id: String = "",
    val userId: String = "",
    val uid: String = "",
    val displayName: String = "",
    val name: String = "",
    val handle: String = "",
    val email: String = "",
    val avatar: String = "",
    val avatarInitials: String = "",
    val avatarColorHex: Long = 0xFFFF6600,
    val bio: String? = null,
    val avatarPhotoUri: String? = null,
    val coverPhotoUri: String? = null,
    val subscriberCount: Long = 0L,
    val subscribersCount: Long = 0L,
    val totalViews: Long = 0L,
    val shortsViews: Long = 0L,
    val watchHours: Double = 0.0,
    val shortsMonetized: Boolean = false,
    val longFormatMonetized: Boolean = false,
    val publicCreator: Boolean = false,
    val monetizationSetupCompleted: Boolean = false,
    val monetizationSetupStatus: String = "NOT_SUBMITTED",
    val monetizationStatus: String = "not_monetized",
    val payoutStatus: String = "unverified",
    val streetAddress: String? = null,
    val cityDistrict: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val contactPhone: String? = null,
    val fullAddress: String? = null,
    val creatorWallet: Double = 0.0,
    val creatorBalanceUsd: Double = 0.0,
    val adRevenueBalance: Double = 0.0,
    val fanFundingBalance: Double = 0.0,
    val fanFundingBalanceUsd: Double = 0.0,
    val lifetimeCreatorEarningsUsd: Double = 0.0,
    val totalPaidOutUsd: Double = 0.0,
    val totalPaidOutInr: Double = 0.0,
    val adSenseProfileStatus: String = "LINKED_GOOGLE_PROFILE",
    val payoutThresholdUsd: Double = MonetizationEngine.PAYOUT_THRESHOLD_USD,
    val strikeCount: Int = 0,
    val monetizationEnabled: Boolean = true,
    val accountSuspended: Boolean = false,
    val suspensionReason: String? = null,
    val lastStrikeReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val resolvedUid = userId.ifBlank { uid }
        val resolvedName = displayName.ifBlank { name }.take(80).ifBlank { "Vizmo Creator" }
        val resolvedHandle = handle.take(60).ifBlank { "@vizmo_creator" }
        val resolvedAvatar = avatarPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }
            ?: avatar.trim().take(1000)
        val resolvedSubs = maxOf(subscriberCount, subscribersCount).coerceAtLeast(0L)
        val setupStatusEnum = com.example.data.model.MonetizationSetupStatus.fromFirestoreValue(monetizationSetupStatus)
        val safeStrikes = strikeCount.coerceIn(0, 10)
        val isSuspended = accountSuspended || safeStrikes >= 3
        val isMonetizationActive = monetizationEnabled && !isSuspended
        val shortsEligible = isMonetizationActive && MonetizationEngine.isShortsMonetized(
            subscribers = resolvedSubs,
            shortsViews = shortsViews,
            totalViews = totalViews,
            setupStatus = setupStatusEnum
        )
        val longEligible = isMonetizationActive && MonetizationEngine.isLongFormatMonetized(resolvedSubs, watchHours)
        val resolvedStatus = adSenseProfileStatus.take(64).ifBlank {
            if (shortsEligible || longEligible) "ACTIVE_REVENUE_SPLIT" else "PLATFORM_ADMOB_PRE_ELIGIBILITY"
        }
        val resolvedMonetizationStatus = when {
            isSuspended -> "suspended"
            shortsEligible || longEligible || setupStatusEnum == com.example.data.model.MonetizationSetupStatus.APPROVED -> "approved"
            setupStatusEnum == com.example.data.model.MonetizationSetupStatus.PENDING -> "pending"
            setupStatusEnum == com.example.data.model.MonetizationSetupStatus.REJECTED -> "rejected"
            else -> "not_monetized"
        }
        return mapOf<String, Any?>(
            "userId" to resolvedUid,
            "uid" to resolvedUid,
            "displayName" to resolvedName,
            "name" to resolvedName,
            "handle" to resolvedHandle,
            "email" to email.trim().take(160),
            "avatar" to resolvedAvatar,
            "avatarInitials" to avatarInitials.take(4).ifBlank { "VC" },
            "avatarColorHex" to avatarColorHex,
            "bio" to bio?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "avatarPhotoUri" to avatarPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "coverPhotoUri" to coverPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "subscriberCount" to resolvedSubs,
            "subscribersCount" to resolvedSubs,
            "totalViews" to totalViews.coerceAtLeast(0L),
            "shortsViews" to shortsViews.coerceAtLeast(0L),
            "watchHours" to watchHours.coerceAtLeast(0.0),
            "shortsMonetized" to shortsEligible,
            "longFormatMonetized" to longEligible,
            "publicCreator" to publicCreator,
            "monetizationSetupCompleted" to monetizationSetupCompleted,
            "monetizationSetupStatus" to setupStatusEnum.name,
            "monetizationStatus" to resolvedMonetizationStatus,
            "payoutStatus" to PayoutVerificationStatus.fromFirestoreValue(payoutStatus, setupStatusEnum).firestoreValue,
            "streetAddress" to streetAddress?.trim()?.take(200)?.takeIf { it.isNotBlank() },
            "cityDistrict" to cityDistrict?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "state" to state?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "pinCode" to pinCode?.trim()?.take(6)?.takeIf { it.isNotBlank() },
            "contactPhone" to contactPhone?.trim()?.take(15)?.takeIf { it.isNotBlank() },
            "fullAddress" to fullAddress?.trim()?.take(400)?.takeIf { it.isNotBlank() },
            "creatorWallet" to maxOf(creatorWallet, creatorBalanceUsd).coerceAtLeast(0.0),
            "creatorBalanceUsd" to maxOf(creatorWallet, creatorBalanceUsd).coerceAtLeast(0.0),
            "adRevenueBalance" to adRevenueBalance.coerceAtLeast(0.0),
            "fanFundingBalance" to fanFundingBalance.coerceAtLeast(0.0),
            "fanFundingBalanceUsd" to fanFundingBalanceUsd.coerceAtLeast(0.0),
            "lifetimeCreatorEarningsUsd" to lifetimeCreatorEarningsUsd.coerceAtLeast(0.0),
            "totalPaidOutUsd" to totalPaidOutUsd.coerceAtLeast(0.0),
            "totalPaidOutInr" to totalPaidOutInr.coerceAtLeast(0.0),
            "adSenseProfileStatus" to resolvedStatus,
            "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
            "strikeCount" to safeStrikes,
            "monetizationEnabled" to isMonetizationActive,
            "accountSuspended" to isSuspended,
            "suspensionReason" to suspensionReason?.trim()?.take(300)?.takeIf { it.isNotBlank() },
            "lastStrikeReason" to lastStrikeReason?.trim()?.take(300)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserLibrary(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subscribedChannelIds: List<String> = emptyList(),
    val likedVideoIds: List<String> = emptyList(),
    val dislikedVideoIds: List<String> = emptyList(),
    val watchLaterIds: List<String> = emptyList(),
    val likedShortIds: List<String> = emptyList(),
    val historyVideoIds: List<String> = emptyList(),
    val categoryInterests: Map<String, Long> = emptyMap(),
    val appSettings: Map<String, Any>? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun normalizedCategoryInterests(): Map<String, Int> = categoryInterests.entries
        .mapNotNull { (key, value) ->
            val cleanKey = key.trim().uppercase().take(32)
            val cleanVal = value.coerceIn(0L, 10_000L).toInt()
            if (cleanKey.isNotBlank() && cleanVal > 0) cleanKey to cleanVal else null
        }
        .sortedByDescending { it.second }
        .take(20)
        .toMap()

    fun parsedAppSettings(): com.example.data.model.VizmoAppSettings? {
        val raw = appSettings ?: return null
        if (raw.isEmpty()) return null
        val d = com.example.data.model.VizmoAppSettings()
        fun str(key: String, fallback: String): String =
            (raw[key] as? String)?.takeIf { it.isNotBlank() } ?: fallback
        fun bool(key: String, fallback: Boolean): Boolean =
            (raw[key] as? Boolean) ?: fallback
        fun intVal(key: String, fallback: Int): Int =
            when (val v = raw[key]) {
                is Number -> v.toInt()
                else -> fallback
            }
        return com.example.data.model.VizmoAppSettings(
            appearanceMode = str("appearanceMode", d.appearanceMode),
            restrictedMode = bool("restrictedMode", d.restrictedMode),
            doubleTapSeekSeconds = intVal("doubleTapSeekSeconds", d.doubleTapSeekSeconds).coerceIn(5, 60),
            zoomToFillScreen = bool("zoomToFillScreen", d.zoomToFillScreen),
            supervisedExperienceEnabled = bool("supervisedExperienceEnabled", d.supervisedExperienceEnabled),
            contentAgeFilter = str("contentAgeFilter", d.contentAgeFilter),
            appLanguage = str("appLanguage", d.appLanguage),
            preferredAudioLanguage = str("preferredAudioLanguage", d.preferredAudioLanguage),
            preferredContentLanguage = str("preferredContentLanguage", d.preferredContentLanguage),
            remindBreakEnabled = bool("remindBreakEnabled", d.remindBreakEnabled),
            breakReminderMinutes = intVal("breakReminderMinutes", d.breakReminderMinutes).coerceIn(15, 240),
            bedtimeReminderEnabled = bool("bedtimeReminderEnabled", d.bedtimeReminderEnabled),
            bedtimeWindowLabel = str("bedtimeWindowLabel", d.bedtimeWindowLabel),
            notifySubscriptions = bool("notifySubscriptions", d.notifySubscriptions),
            notifyRecommended = bool("notifyRecommended", d.notifyRecommended),
            notifyCommentsReplies = bool("notifyCommentsReplies", d.notifyCommentsReplies),
            notifyLiveStreams = bool("notifyLiveStreams", d.notifyLiveStreams),
            notifyDigestOnly = bool("notifyDigestOnly", d.notifyDigestOnly),
            pauseWatchHistory = bool("pauseWatchHistory", d.pauseWatchHistory),
            pauseSearchHistory = bool("pauseSearchHistory", d.pauseSearchHistory),
            keepSubscriptionsPrivate = bool("keepSubscriptionsPrivate", d.keepSubscriptionsPrivate),
            keepSavedPlaylistsPrivate = bool("keepSavedPlaylistsPrivate", d.keepSavedPlaylistsPrivate),
            personalizedAdsEnabled = bool("personalizedAdsEnabled", d.personalizedAdsEnabled),
            mobileVideoQuality = str("mobileVideoQuality", d.mobileVideoQuality),
            wifiVideoQuality = str("wifiVideoQuality", d.wifiVideoQuality),
            autoplayNextVideo = bool("autoplayNextVideo", d.autoplayNextVideo),
            playbackInFeeds = str("playbackInFeeds", d.playbackInFeeds),
            pictureInPicture = bool("pictureInPicture", d.pictureInPicture),
            defaultPlaybackSpeed = str("defaultPlaybackSpeed", d.defaultPlaybackSpeed),
            captionsEnabled = bool("captionsEnabled", d.captionsEnabled),
            captionLanguage = str("captionLanguage", d.captionLanguage),
            captionTextSize = str("captionTextSize", d.captionTextSize),
            captionStyle = str("captionStyle", d.captionStyle),
            dataSavingMode = bool("dataSavingMode", d.dataSavingMode),
            reduceVideoQualityOnMobile = bool("reduceVideoQualityOnMobile", d.reduceVideoQualityOnMobile),
            reduceDownloadQuality = bool("reduceDownloadQuality", d.reduceDownloadQuality),
            uploadOverWifiOnly = bool("uploadOverWifiOnly", d.uploadOverWifiOnly),
            downloadQuality = str("downloadQuality", d.downloadQuality),
            downloadOverWifiOnly = bool("downloadOverWifiOnly", d.downloadOverWifiOnly),
            smartDownloadsEnabled = bool("smartDownloadsEnabled", d.smartDownloadsEnabled),
            liveChatDefaultView = str("liveChatDefaultView", d.liveChatDefaultView),
            holdPotentiallyInappropriateChat = bool("holdPotentiallyInappropriateChat", d.holdPotentiallyInappropriateChat),
            showLiveGiftAnimations = bool("showLiveGiftAnimations", d.showLiveGiftAnimations)
        )
    }

    fun toCreateMap(): Map<String, Any> {
        val base = mutableMapOf<String, Any>(
            "userId" to userId,
            "subscribedChannelIds" to subscribedChannelIds.take(250),
            "likedVideoIds" to likedVideoIds.take(250),
            "dislikedVideoIds" to dislikedVideoIds.take(250),
            "watchLaterIds" to watchLaterIds.take(250),
            "likedShortIds" to likedShortIds.take(250),
            "historyVideoIds" to historyVideoIds.take(250),
            "categoryInterests" to categoryInterests.entries
                .mapNotNull { (k, v) ->
                    val cleanKey = k.trim().uppercase().take(32)
                    val cleanVal = v.coerceIn(0L, 10_000L)
                    if (cleanKey.isNotBlank() && cleanVal > 0L) cleanKey to cleanVal else null
                }
                .sortedByDescending { it.second }
                .take(20)
                .toMap(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!appSettings.isNullOrEmpty()) {
            base["appSettings"] = appSettings
        }
        return base
    }
}

fun com.example.data.model.VizmoAppSettings.toFirestoreMap(): Map<String, Any> = mapOf(
    "appearanceMode" to appearanceMode.take(40),
    "restrictedMode" to restrictedMode,
    "doubleTapSeekSeconds" to doubleTapSeekSeconds.coerceIn(5, 60),
    "zoomToFillScreen" to zoomToFillScreen,
    "supervisedExperienceEnabled" to supervisedExperienceEnabled,
    "contentAgeFilter" to contentAgeFilter.take(40),
    "appLanguage" to appLanguage.take(40),
    "preferredAudioLanguage" to preferredAudioLanguage.take(40),
    "preferredContentLanguage" to preferredContentLanguage.take(40),
    "remindBreakEnabled" to remindBreakEnabled,
    "breakReminderMinutes" to breakReminderMinutes.coerceIn(15, 240),
    "bedtimeReminderEnabled" to bedtimeReminderEnabled,
    "bedtimeWindowLabel" to bedtimeWindowLabel.take(40),
    "notifySubscriptions" to notifySubscriptions,
    "notifyRecommended" to notifyRecommended,
    "notifyCommentsReplies" to notifyCommentsReplies,
    "notifyLiveStreams" to notifyLiveStreams,
    "notifyDigestOnly" to notifyDigestOnly,
    "pauseWatchHistory" to pauseWatchHistory,
    "pauseSearchHistory" to pauseSearchHistory,
    "keepSubscriptionsPrivate" to keepSubscriptionsPrivate,
    "keepSavedPlaylistsPrivate" to keepSavedPlaylistsPrivate,
    "personalizedAdsEnabled" to personalizedAdsEnabled,
    "mobileVideoQuality" to mobileVideoQuality.take(40),
    "wifiVideoQuality" to wifiVideoQuality.take(40),
    "autoplayNextVideo" to autoplayNextVideo,
    "playbackInFeeds" to playbackInFeeds.take(40),
    "pictureInPicture" to pictureInPicture,
    "defaultPlaybackSpeed" to defaultPlaybackSpeed.take(40),
    "captionsEnabled" to captionsEnabled,
    "captionLanguage" to captionLanguage.take(40),
    "captionTextSize" to captionTextSize.take(40),
    "captionStyle" to captionStyle.take(60),
    "dataSavingMode" to dataSavingMode,
    "reduceVideoQualityOnMobile" to reduceVideoQualityOnMobile,
    "reduceDownloadQuality" to reduceDownloadQuality,
    "uploadOverWifiOnly" to uploadOverWifiOnly,
    "downloadQuality" to downloadQuality.take(40),
    "downloadOverWifiOnly" to downloadOverWifiOnly,
    "smartDownloadsEnabled" to smartDownloadsEnabled,
    "liveChatDefaultView" to liveChatDefaultView.take(40),
    "holdPotentiallyInappropriateChat" to holdPotentiallyInappropriateChat,
    "showLiveGiftAnimations" to showLiveGiftAnimations
)

@Keep
@IgnoreExtraProperties
data class FirestoreVideoRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val uid: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val creatorAvatarColorHex: Long = 0xFFFF6600,
    val title: String = "",
    val description: String = "",
    val videoUrl: String = "",
    val fallbackStreamUrl: String = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    val youtubeVideoId: String? = null,
    val thumbnailUrl: String? = null,
    val formatType: String = "LONG_FORMAT",
    val category: String = "ALL",
    val visibility: String = "PUBLIC",
    val viewCount: Long = 0L,
    val watchSeconds: Long = 0L,
    val baseLikesCount: Long = 0L,
    val durationLabel: String = "04:12",
    val liveStream: Boolean = false,
    val subtitleBadge: String? = null,
    val location: String? = null,
    val uploadCategory: String? = null,
    val originalFileName: String? = null,
    val originalUpload: Boolean? = null,
    val keywords: List<String>? = null,
    val tags: List<String>? = null,
    val titleLowercase: String? = null,
    val searchableText: String? = null,
    val videoHash: String? = null,
    val contentFingerprint: String? = null,
    val status: String = "public",
    @get:PropertyName("isPublic")
    @PropertyName("isPublic")
    val isPublic: Boolean = true,
    val moderationStatus: String = "CLEAN",
    val moderationReason: String? = null,
    val violationCategory: String? = null,
    val correctionDeadlineAt: Any? = null,
    val strikeLocked: Boolean = false,
    val appealNote: String? = null,
    val audioMutedTrimmed: Boolean = false,
    @get:PropertyName("isBoosted")
    @PropertyName("isBoosted")
    val isBoosted: Boolean = false,
    val boostExpiresAt: Any? = null,
    val boostPackageId: String? = null,
    val paidPartnership: Boolean = false,
    val sponsorBrandName: String? = null,
    @get:PropertyName("isLiveReplay")
    @PropertyName("isLiveReplay")
    val isLiveReplay: Boolean = false,
    val liveEndedAt: Any? = null,
    val expiresAt: Any? = null,
    val liveReplayExpired: Boolean = false,
    val storagePath: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedCorrectionDeadlineAtMillis(): Long = when (val raw = correctionDeadlineAt) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong().coerceAtLeast(0L)
        else -> 0L
    }

    fun resolvedBoostExpiresAtMillis(): Long = when (val raw = boostExpiresAt) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong().coerceAtLeast(0L)
        else -> 0L
    }

    fun resolvedLiveEndedAtMillis(): Long = when (val raw = liveEndedAt) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong().coerceAtLeast(0L)
        else -> 0L
    }

    fun resolvedExpiresAtMillis(): Long = when (val raw = expiresAt) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong().coerceAtLeast(0L)
        else -> 0L
    }

    fun isExpiredLiveReplay(nowMillis: Long = System.currentTimeMillis()): Boolean =
        VizmoSearchHelper.isLiveReplayExpired(
            isLiveReplay = isLiveReplay,
            expiresAtMillis = resolvedExpiresAtMillis(),
            liveReplayExpired = liveReplayExpired,
            nowMillis = nowMillis
        )

    fun isEffectivelyPublic(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return visibility.equals("PUBLIC", ignoreCase = true) &&
            isPublic &&
            !isExpiredLiveReplay(nowMillis) &&
            !status.equals("unlisted", ignoreCase = true) &&
            !moderationStatus.equals("FLAGGED", ignoreCase = true) &&
            !moderationStatus.equals("STRIKE_LOCKED", ignoreCase = true)
    }

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val cleanKeywords = keywords
            ?.map { VizmoSearchHelper.normalizeUnicode(it).take(VizmoSearchHelper.MAX_KEYWORD_LENGTH) }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(VizmoSearchHelper.MAX_FIRESTORE_KEYWORDS)
        val cleanTags = tags?.let { raw ->
            VizmoSearchHelper.sanitizeTagsWithinCharLimit(
                rawTags = raw,
                maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
                normalizeForStorage = true
            )
        }
        val safeTitle = title.take(200).ifBlank { "Untitled Vizmo Video" }
        val resolvedTitleLowercase = titleLowercase
            ?.let { VizmoSearchHelper.normalizeUnicode(it) }
            ?.take(200)
            ?.takeIf { it.isNotBlank() }
            ?: VizmoSearchHelper.normalizeUnicode(safeTitle).take(200)
        val resolvedSearchableText = searchableText
            ?.let { VizmoSearchHelper.normalizeUnicode(it) }
            ?.take(VizmoSearchHelper.MAX_SEARCHABLE_TEXT_LENGTH)
            ?.takeIf { it.isNotBlank() }
            ?: VizmoSearchHelper.buildKeywordsAndSearchableText(
                rawTags = (cleanTags.orEmpty() + cleanKeywords.orEmpty()).distinct(),
                title = safeTitle,
                description = description,
                categoryLabel = uploadCategory.orEmpty(),
                feedCategoryLabel = category,
                location = location,
                isShorts = formatType == "SHORTS",
                creatorName = creatorName,
                creatorHandle = creatorHandle
            ).searchableText.takeIf { it.isNotBlank() }
        val normalizedVisibility = when (visibility.uppercase()) {
            "PRIVATE" -> "PRIVATE"
            "UNLISTED" -> "UNLISTED"
            else -> "PUBLIC"
        }
        val normalizedStatus = if (normalizedVisibility == "UNLISTED" || status.equals("unlisted", ignoreCase = true)) {
            "unlisted"
        } else {
            "public"
        }
        val normalizedIsPublic = normalizedVisibility == "PUBLIC" && normalizedStatus == "public" && isPublic
        val normalizedModerationStatus = when (moderationStatus.uppercase()) {
            "FLAGGED", "UNDER_REVIEW", "STRIKE_LOCKED" -> moderationStatus.uppercase()
            else -> "CLEAN"
        }

        val resolvedUid = userId.ifBlank { uid }
        val resolvedDeadlineTs: Timestamp? = when (val raw = correctionDeadlineAt) {
            is Timestamp -> raw
            is Number -> raw.toLong().takeIf { it > 0L }?.let { Timestamp(Date(it)) }
            else -> null
        }
        val resolvedLiveEndedTs: Timestamp? = when (val raw = liveEndedAt) {
            is Timestamp -> raw
            is Number -> raw.toLong().takeIf { it > 0L }?.let { Timestamp(Date(it)) }
            else -> null
        }
        val resolvedExpiresTs: Timestamp? = when (val raw = expiresAt) {
            is Timestamp -> raw
            is Number -> raw.toLong().takeIf { it > 0L }?.let { Timestamp(Date(it)) }
            else -> null
        }

        return mapOf<String, Any?>(
            "userId" to resolvedUid,
            "uid" to resolvedUid,
            "creatorId" to creatorId.take(128).ifBlank { resolvedUid },
            "creatorName" to creatorName.take(80).ifBlank { "Vizmo Creator" },
            "creatorHandle" to creatorHandle.take(60).ifBlank { "@vizmo" },
            "creatorAvatarColorHex" to creatorAvatarColorHex,
            "title" to safeTitle,
            "titleLowercase" to resolvedTitleLowercase,
            "description" to description.take(2000),
            "videoUrl" to videoUrl.take(1000).ifBlank { fallbackStreamUrl },
            "fallbackStreamUrl" to fallbackStreamUrl.take(1000),
            "youtubeVideoId" to if (originalUpload == true) null else youtubeVideoId?.take(32)?.takeIf { it.isNotBlank() },
            "thumbnailUrl" to thumbnailUrl?.take(1000)?.takeIf { it.isNotBlank() },
            "formatType" to if (formatType == "SHORTS") "SHORTS" else "LONG_FORMAT",
            "category" to category.take(40).ifBlank { "ALL" },
            "visibility" to normalizedVisibility,
            "status" to normalizedStatus,
            "isPublic" to normalizedIsPublic,
            "viewCount" to viewCount.coerceAtLeast(0L),
            "watchSeconds" to watchSeconds.coerceAtLeast(0L),
            "baseLikesCount" to baseLikesCount.coerceAtLeast(0L),
            "durationLabel" to durationLabel.take(24).ifBlank { "04:12" },
            "liveStream" to liveStream,
            "subtitleBadge" to subtitleBadge?.take(40)?.takeIf { it.isNotBlank() },
            "location" to location?.trim()?.take(120)?.takeIf { it.isNotBlank() },
            "uploadCategory" to uploadCategory?.trim()?.take(60)?.takeIf { it.isNotBlank() },
            "originalFileName" to originalFileName?.trim()?.take(160)?.takeIf { it.isNotBlank() },
            "originalUpload" to originalUpload,
            "keywords" to cleanKeywords,
            "tags" to cleanTags,
            "searchableText" to resolvedSearchableText,
            "videoHash" to videoHash?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "contentFingerprint" to contentFingerprint?.trim()?.take(256)?.takeIf { it.isNotBlank() },
            "moderationStatus" to normalizedModerationStatus,
            "moderationReason" to moderationReason?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "violationCategory" to violationCategory?.trim()?.take(60)?.takeIf { it.isNotBlank() },
            "correctionDeadlineAt" to resolvedDeadlineTs,
            "strikeLocked" to strikeLocked,
            "appealNote" to appealNote?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "audioMutedTrimmed" to audioMutedTrimmed,
            "paidPartnership" to paidPartnership,
            "sponsorBrandName" to if (paidPartnership) sponsorBrandName?.trim()?.take(80)?.takeIf { it.isNotBlank() } else null,
            "isLiveReplay" to isLiveReplay,
            "liveEndedAt" to resolvedLiveEndedTs,
            "expiresAt" to resolvedExpiresTs,
            "liveReplayExpired" to liveReplayExpired,
            "storagePath" to storagePath?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreVideoEngagement(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val likesCount: Long = 0L,
    val dislikesCount: Long = 0L,
    val commentsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "videoId" to videoId,
        "likesCount" to likesCount.coerceAtLeast(0L),
        "dislikesCount" to dislikesCount.coerceAtLeast(0L),
        "commentsCount" to commentsCount.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreVideoComment(
    @DocumentId val id: String = "",
    val commentId: String = "",
    val videoId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorInitials: String = "",
    val authorColorHex: Long = 0xFFFF6600,
    val text: String = "",
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "commentId" to commentId.trim().take(128),
        "videoId" to videoId.trim().take(128),
        "userId" to userId.trim(),
        "authorName" to authorName.trim().take(80).ifBlank { "Vizmo Viewer" },
        "authorInitials" to authorInitials.trim().take(4).ifBlank { "VV" },
        "authorColorHex" to authorColorHex,
        "text" to text.trim().take(1000),
        "likesCount" to 0L,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreChannelStat(
    @DocumentId val id: String = "",
    val channelId: String = "",
    val subscriberCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "channelId" to channelId,
        "subscriberCount" to subscriberCount.coerceAtLeast(0L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreRevenueLedgerEntry(
    @DocumentId val id: String = "",
    val entryId: String = "",
    val videoId: String = "",
    val creatorId: String = "",
    val viewerUserId: String = "",
    val formatType: String = "LONG_FORMAT",
    val beneficiary: String = "PLATFORM_ADMOB",
    val creatorSharePercent: Int = 0,
    val platformSharePercent: Int = 100,
    val grossRevenueUsd: Double = 0.0,
    val creatorRevenueUsd: Double = 0.0,
    val platformRevenueUsd: Double = 0.0,
    val adUnitType: String = "BANNER",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "entryId" to entryId,
        "videoId" to videoId,
        "creatorId" to creatorId,
        "viewerUserId" to viewerUserId,
        "formatType" to if (formatType == "SHORTS") "SHORTS" else "LONG_FORMAT",
        "beneficiary" to if (beneficiary == "CREATOR_PARTNER") "CREATOR_PARTNER" else "PLATFORM_ADMOB",
        "creatorSharePercent" to creatorSharePercent,
        "platformSharePercent" to platformSharePercent,
        "grossRevenueUsd" to MonetizationEngine.roundMicroUsd(grossRevenueUsd.coerceIn(0.0, 5.0)),
        "creatorRevenueUsd" to MonetizationEngine.roundMicroUsd(creatorRevenueUsd.coerceIn(0.0, 5.0)),
        "platformRevenueUsd" to MonetizationEngine.roundMicroUsd(platformRevenueUsd.coerceIn(0.0, 5.0)),
        "adUnitType" to if (adUnitType == "INTERSTITIAL") "INTERSTITIAL" else "BANNER",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreCreatorPayout(
    @DocumentId val id: String = "",
    val payoutId: String = "",
    val userId: String = "",
    val payoutStream: String = "ad_revenue",
    val scheduleDay: Int = MonetizationEngine.AD_REVENUE_PAYOUT_DAY,
    val currency: String = "USD",
    val amountUsd: Double = 0.0,
    val amountInr: Double = 0.0,
    val billingCycle: String = "",
    val batchId: String = "",
    val paymentMethod: String = "GOOGLE_ADSENSE_ADMOB",
    val linkedEmail: String = "",
    val status: String = "AUTO_COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "payoutId" to payoutId,
        "userId" to userId,
        "amountUsd" to MonetizationEngine.roundMicroUsd(amountUsd.coerceAtLeast(MonetizationEngine.PAYOUT_THRESHOLD_USD)),
        "paymentMethod" to "GOOGLE_ADSENSE_ADMOB",
        "linkedEmail" to linkedEmail.trim().take(160).ifBlank { "adsense@vizmo.app" },
        "status" to "AUTO_COMPLETED",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserDevice(
    @DocumentId val id: String = "",
    val deviceId: String = "",
    val userId: String = "",
    val fcmToken: String = "",
    val platform: String = "ANDROID",
    val pushEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "deviceId" to deviceId,
        "userId" to userId,
        "fcmToken" to fcmToken.trim().take(512),
        "platform" to "ANDROID",
        "pushEnabled" to pushEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreUserNotification(
    @DocumentId val id: String = "",
    val notificationId: String = "",
    val recipientUserId: String = "",
    val actorUserId: String = "",
    val actorName: String = "",
    val actorColorHex: Long = 0xFFFF6600,
    val type: String = "UPLOAD",
    val title: String = "",
    val message: String = "",
    val videoId: String? = null,
    val channelId: String? = null,
    val unread: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val allowedTypes = setOf("UPLOAD", "LIKE", "COMMENT", "SUBSCRIBER", "MILESTONE", "CHEER", "MEMBERSHIP", "BOOST", "BRAND_COLLAB")
        val resolvedType = type.uppercase().takeIf { it in allowedTypes } ?: "UPLOAD"
        return mapOf<String, Any?>(
            "notificationId" to notificationId,
            "recipientUserId" to recipientUserId,
            "actorUserId" to actorUserId,
            "actorName" to actorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "actorColorHex" to actorColorHex,
            "type" to resolvedType,
            "title" to title.trim().take(200).ifBlank { "Vizmo Alert" },
            "message" to message.trim().take(400),
            "videoId" to videoId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "channelId" to channelId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "unread" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreCreatorFollowerLink(
    @DocumentId val id: String = "",
    val linkId: String = "",
    val creatorId: String = "",
    val followerUserId: String = "",
    val followerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "linkId" to linkId,
        "creatorId" to creatorId,
        "followerUserId" to followerUserId,
        "followerName" to followerName.trim().take(80).ifBlank { "Vizmo Viewer" },
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

/**
 * Authoritative Cloud Firestore root collection registry for Vizmo (vizmo-fa12f).
 */
object VizmoFirestoreCollections {
    const val USERS = "users"
    const val CREATORS = "creators"
    const val VIDEOS = "videos"
    const val SHORTS = "shorts"
    const val AD_REPORTS = "ad_reports"
    const val CREATOR_EARNINGS = "creator_earnings"
    const val REVENUE_LEDGER = "revenue_ledger"
    const val PAYOUT_REQUESTS = "payout_requests"
    const val PAYOUT_TRANSACTIONS = "payout_transactions"
    const val MONETIZATION_APPLICATIONS = "monetization_applications"
    const val KYC_REQUESTS = "kyc_requests"
    const val PAYOUT_SETTINGS_SUBCOLLECTION = "payoutSettings"
    const val PAYOUT_SETTINGS_DOC_ID = "default"
    const val ADMIN_USERS = "admin_users"
    const val ADMIN_NOTIFICATIONS = "admin_notifications"
    const val STRIKES = "strikes"
    const val SAFETY_REPORTS = "safety_reports"
    const val LIVE_CHEERS = "live_cheers"
    const val CHANNEL_MEMBERSHIPS = "channel_memberships"
    const val PLATFORM_SETTINGS = "platform_settings"
    const val PLATFORM_FUNDING_BANK_DOC_ID = "funding_bank"
    const val BOOST_REQUESTS = "boost_requests"
    const val NOTIFICATIONS = "notifications"
    const val FLAGGED_COMMENTS = "flagged_comments"
    const val BRAND_COLLABS = "brand_collabs"
    const val COMMUNITY_POSTS = "community_posts"
    const val POSTS = "posts"
    const val POST_COMMENTS_SUBCOLLECTION = "comments"
    const val SUPPORT_TICKETS = "support_tickets"
    const val PAYMENT_VOUCHERS = "payment_vouchers"
    const val PLATFORM_REVENUE = "platform_revenue"
    const val CREATOR_WALLETS = "creator_wallets"
}

@Keep
@IgnoreExtraProperties
data class FirestorePayoutSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val creatorId: String = "",
    val accountHolderName: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val ifscCode: String = "",
    val panNumber: String = "",
    val upiId: String? = null,
    val streetAddress: String = "",
    val cityDistrict: String = "",
    val state: String = "",
    val pinCode: String = "",
    val contactPhone: String = "",
    val fullAddress: String = "",
    val addressProofType: String? = null,
    val addressProofNumber: String? = null,
    val termsAccepted: Boolean = true,
    @ServerTimestamp val termsAcceptedAt: Timestamp? = null,
    val kycStatus: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf<String, Any?>(
        "userId" to userId,
        "creatorId" to creatorId.ifBlank { userId },
        "accountHolderName" to accountHolderName.trim().take(100),
        "bankName" to bankName.trim().take(100),
        "accountNumber" to accountNumber.trim().take(18),
        "ifscCode" to ifscCode.trim().uppercase().take(11),
        "panNumber" to panNumber.trim().uppercase().take(10),
        "upiId" to upiId?.trim()?.takeIf { VizmoSecurityGuard.isValidUpiId(it) },
        "streetAddress" to streetAddress.trim().take(200),
        "cityDistrict" to cityDistrict.trim().take(80),
        "state" to state.trim().take(80),
        "pinCode" to pinCode.trim().take(6),
        "contactPhone" to contactPhone.trim().take(10),
        "fullAddress" to fullAddress.trim().take(400),
        "addressProofType" to addressProofType?.trim()?.take(60)?.takeIf { it.length >= 2 },
        "addressProofNumber" to addressProofNumber?.trim()?.take(60)?.takeIf { it.length >= 4 },
        "termsAccepted" to true,
        "termsAcceptedAt" to FieldValue.serverTimestamp(),
        "kycStatus" to "PENDING",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>

    @Suppress("UNCHECKED_CAST")
    fun toUpdateMap(): Map<String, Any> = mapOf<String, Any?>(
        "accountHolderName" to accountHolderName.trim().take(100),
        "bankName" to bankName.trim().take(100),
        "accountNumber" to accountNumber.trim().take(18),
        "ifscCode" to ifscCode.trim().uppercase().take(11),
        "panNumber" to panNumber.trim().uppercase().take(10),
        "upiId" to upiId?.trim()?.takeIf { VizmoSecurityGuard.isValidUpiId(it) },
        "streetAddress" to streetAddress.trim().take(200),
        "cityDistrict" to cityDistrict.trim().take(80),
        "state" to state.trim().take(80),
        "pinCode" to pinCode.trim().take(6),
        "contactPhone" to contactPhone.trim().take(10),
        "fullAddress" to fullAddress.trim().take(400),
        "addressProofType" to addressProofType?.trim()?.take(60)?.takeIf { it.length >= 2 },
        "addressProofNumber" to addressProofNumber?.trim()?.take(60)?.takeIf { it.length >= 4 },
        "termsAccepted" to true,
        "termsAcceptedAt" to FieldValue.serverTimestamp(),
        "kycStatus" to "PENDING",
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class FirestoreMonetizationApplication(
    @DocumentId val id: String = "",
    val applicationId: String = "",
    val userId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val creatorEmail: String = "",
    val subscriberCount: Long = 0L,
    val totalViews: Long = 0L,
    val shortsViews: Long = 0L,
    val watchHours: Double = 0.0,
    val accountHolderName: String = "",
    val bankName: String = "",
    val maskedAccountNumber: String = "",
    val ifscCode: String = "",
    val panNumber: String = "",
    val streetAddress: String = "",
    val cityDistrict: String = "",
    val state: String = "",
    val pinCode: String = "",
    val contactPhone: String = "",
    val fullAddress: String = "",
    val addressProofType: String? = null,
    val addressProofNumber: String? = null,
    val termsAccepted: Boolean = true,
    @ServerTimestamp val termsAcceptedAt: Timestamp? = null,
    val status: String = "PENDING",
    val shortsSplitPercent: Int = MonetizationEngine.SHORTS_CREATOR_PERCENT,
    val longSplitPercent: Int = MonetizationEngine.LONG_CREATOR_PERCENT,
    val payoutThresholdUsd: Double = MonetizationEngine.PAYOUT_THRESHOLD_USD,
    val reviewNotes: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf<String, Any?>(
        "applicationId" to applicationId.ifBlank { userId },
        "userId" to userId,
        "creatorId" to creatorId.ifBlank { userId },
        "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
        "creatorHandle" to creatorHandle.trim().take(60).ifBlank { "@vizmo_creator" },
        "creatorEmail" to creatorEmail.trim().take(160).ifBlank { "creator@vizmo.app" },
        "subscriberCount" to subscriberCount.coerceAtLeast(0L),
        "totalViews" to totalViews.coerceAtLeast(0L),
        "shortsViews" to shortsViews.coerceAtLeast(0L),
        "watchHours" to watchHours.coerceAtLeast(0.0),
        "accountHolderName" to accountHolderName.trim().take(100),
        "bankName" to bankName.trim().take(100),
        "maskedAccountNumber" to maskedAccountNumber.trim().take(24),
        "ifscCode" to ifscCode.trim().uppercase().take(11),
        "panNumber" to panNumber.trim().uppercase().take(10),
        "streetAddress" to streetAddress.trim().take(200),
        "cityDistrict" to cityDistrict.trim().take(80),
        "state" to state.trim().take(80),
        "pinCode" to pinCode.trim().take(6),
        "contactPhone" to contactPhone.trim().take(10),
        "fullAddress" to fullAddress.trim().take(400),
        "addressProofType" to addressProofType?.trim()?.take(60)?.takeIf { it.length >= 2 },
        "addressProofNumber" to addressProofNumber?.trim()?.take(60)?.takeIf { it.length >= 4 },
        "termsAccepted" to true,
        "termsAcceptedAt" to FieldValue.serverTimestamp(),
        "status" to "PENDING",
        "shortsSplitPercent" to MonetizationEngine.SHORTS_CREATOR_PERCENT,
        "longSplitPercent" to MonetizationEngine.LONG_CREATOR_PERCENT,
        "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
}

@Keep
@IgnoreExtraProperties
data class FirestoreCreatorProfile(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val avatarInitials: String = "",
    val avatarColorHex: Long = 0xFFFF6600,
    val bio: String? = null,
    val avatarPhotoUri: String? = null,
    val coverPhotoUri: String? = null,
    val subscriberCount: Long = 0L,
    val totalViews: Long = 0L,
    val shortsViews: Long = 0L,
    val watchHours: Double = 0.0,
    val shortsMonetized: Boolean = false,
    val longFormatMonetized: Boolean = false,
    val publicCreator: Boolean = true,
    val monetizationSetupCompleted: Boolean = false,
    val monetizationSetupStatus: String = "NOT_SUBMITTED",
    val streetAddress: String? = null,
    val cityDistrict: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val contactPhone: String? = null,
    val fullAddress: String? = null,
    val strikeCount: Int = 0,
    val monetizationEnabled: Boolean = true,
    val accountSuspended: Boolean = false,
    val suspensionReason: String? = null,
    val lastStrikeReason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val safeSubs = subscriberCount.coerceAtLeast(0L)
        val safeTotal = totalViews.coerceAtLeast(shortsViews.coerceAtLeast(0L))
        val safeShorts = shortsViews.coerceAtLeast(0L)
        val safeHours = watchHours.coerceAtLeast(0.0)
        val safeStrikes = strikeCount.coerceIn(0, 10)
        val isSuspended = accountSuspended || safeStrikes >= 3
        val isMonetizationActive = monetizationEnabled && !isSuspended
        val setupStatusEnum = com.example.data.model.MonetizationSetupStatus.fromFirestoreValue(monetizationSetupStatus)
        val shortsEligible = isMonetizationActive && MonetizationEngine.isShortsMonetized(
            subscribers = safeSubs,
            shortsViews = safeShorts,
            totalViews = safeTotal,
            setupStatus = setupStatusEnum
        )
        val longEligible = isMonetizationActive && MonetizationEngine.isLongFormatMonetized(safeSubs, safeHours)
        return mapOf<String, Any?>(
            "creatorId" to creatorId.ifBlank { userId },
            "userId" to userId.ifBlank { creatorId },
            "displayName" to displayName.take(80).ifBlank { "Vizmo Creator" },
            "handle" to handle.take(60).ifBlank { "@vizmo_creator" },
            "avatarInitials" to avatarInitials.take(4).ifBlank { "VC" },
            "avatarColorHex" to avatarColorHex,
            "bio" to bio?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "avatarPhotoUri" to avatarPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "coverPhotoUri" to coverPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "subscriberCount" to safeSubs,
            "totalViews" to safeTotal,
            "shortsViews" to safeShorts,
            "watchHours" to safeHours,
            "shortsMonetized" to shortsEligible,
            "longFormatMonetized" to longEligible,
            "publicCreator" to publicCreator,
            "monetizationSetupCompleted" to monetizationSetupCompleted,
            "monetizationSetupStatus" to setupStatusEnum.name,
            "streetAddress" to streetAddress?.trim()?.take(200)?.takeIf { it.isNotBlank() },
            "cityDistrict" to cityDistrict?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "state" to state?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "pinCode" to pinCode?.trim()?.take(6)?.takeIf { it.isNotBlank() },
            "contactPhone" to contactPhone?.trim()?.take(15)?.takeIf { it.isNotBlank() },
            "fullAddress" to fullAddress?.trim()?.take(400)?.takeIf { it.isNotBlank() },
            "strikeCount" to safeStrikes,
            "monetizationEnabled" to isMonetizationActive,
            "accountSuspended" to isSuspended,
            "suspensionReason" to suspensionReason?.trim()?.take(300)?.takeIf { it.isNotBlank() },
            "lastStrikeReason" to lastStrikeReason?.trim()?.take(300)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    fun toUserCreator(): FirestoreUserCreator = FirestoreUserCreator(
        id = id.ifBlank { userId.ifBlank { creatorId } },
        userId = userId.ifBlank { creatorId },
        displayName = displayName,
        handle = handle,
        avatarInitials = avatarInitials,
        avatarColorHex = avatarColorHex,
        bio = bio,
        avatarPhotoUri = avatarPhotoUri,
        coverPhotoUri = coverPhotoUri,
        subscriberCount = subscriberCount,
        totalViews = totalViews,
        shortsViews = shortsViews,
        watchHours = watchHours,
        shortsMonetized = shortsMonetized,
        longFormatMonetized = longFormatMonetized,
        publicCreator = publicCreator,
        monetizationSetupCompleted = monetizationSetupCompleted,
        monetizationSetupStatus = monetizationSetupStatus,
        streetAddress = streetAddress,
        cityDistrict = cityDistrict,
        state = state,
        pinCode = pinCode,
        contactPhone = contactPhone,
        fullAddress = fullAddress,
        strikeCount = strikeCount,
        monetizationEnabled = monetizationEnabled,
        accountSuspended = accountSuspended,
        suspensionReason = suspensionReason,
        lastStrikeReason = lastStrikeReason,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreAdReport(
    @DocumentId val id: String = "",
    val reportId: String = "",
    val adUnitId: String = "",
    val adFormat: String = "INTERSTITIAL",
    val surface: String = "LONG_FORMAT_PLAYER",
    val videoId: String = "",
    val creatorId: String = "",
    val viewerUserId: String = "",
    val formatType: String = "LONG_FORMAT",
    val beneficiary: String = "PLATFORM_ADMOB",
    val grossRevenueUsd: Double = 0.0,
    val creatorRevenueUsd: Double = 0.0,
    val platformRevenueUsd: Double = 0.0,
    val impressionsCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "reportId" to reportId,
        "adUnitId" to adUnitId.trim().take(256).ifBlank { "ca-app-pub-8812356484715598/8757815549" },
        "adFormat" to adFormat.trim().take(64).ifBlank { "INTERSTITIAL" },
        "surface" to if (surface == "SHORTS_VERTICAL_FEED") "SHORTS_VERTICAL_FEED" else "LONG_FORMAT_PLAYER",
        "videoId" to videoId.take(128),
        "creatorId" to creatorId.take(128),
        "viewerUserId" to viewerUserId.take(128),
        "formatType" to if (formatType == "SHORTS") "SHORTS" else "LONG_FORMAT",
        "beneficiary" to if (beneficiary == "CREATOR_PARTNER") "CREATOR_PARTNER" else "PLATFORM_ADMOB",
        "grossRevenueUsd" to MonetizationEngine.roundMicroUsd(grossRevenueUsd.coerceIn(0.0, 5.0)),
        "creatorRevenueUsd" to MonetizationEngine.roundMicroUsd(creatorRevenueUsd.coerceIn(0.0, 5.0)),
        "platformRevenueUsd" to MonetizationEngine.roundMicroUsd(platformRevenueUsd.coerceIn(0.0, 5.0)),
        "impressionsCount" to impressionsCount.coerceIn(1L, 10L),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreCreatorEarnings(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val userId: String = "",
    val creatorWallet: Double = 0.0,
    val balanceUsd: Double = 0.0,
    val adRevenueBalance: Double = 0.0,
    val fanFundingBalance: Double = 0.0,
    val fanFundingBalanceUsd: Double = 0.0,
    val lifetimeEarningsUsd: Double = 0.0,
    val shortsEarningsUsd: Double = 0.0,
    val longFormatEarningsUsd: Double = 0.0,
    val liveCheerEarningsUsd: Double = 0.0,
    val membershipEarningsUsd: Double = 0.0,
    val totalPaidOutUsd: Double = 0.0,
    val totalPaidOutInr: Double = 0.0,
    val payoutThresholdUsd: Double = MonetizationEngine.PAYOUT_THRESHOLD_USD,
    val fanFundingThresholdInr: Double = MonetizationEngine.FAN_FUNDING_MIN_THRESHOLD_INR,
    val shortsMonetized: Boolean = false,
    val longFormatMonetized: Boolean = false,
    val monetizationSetupStatus: String = "NOT_SUBMITTED",
    val payoutStatus: String = "unverified",
    val readyForPayout: Boolean = false,
    val shortsSplitPercent: Int = MonetizationEngine.SHORTS_CREATOR_PERCENT,
    val longSplitPercent: Int = MonetizationEngine.LONG_CREATOR_PERCENT,
    val adSenseProfileStatus: String = "PLATFORM_ADMOB_PRE_ELIGIBILITY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val safeBalance = MonetizationEngine.roundMicroUsd(maxOf(balanceUsd, creatorWallet).coerceAtLeast(0.0))
        val safeAdBalance = MonetizationEngine.roundMicroUsd(adRevenueBalance.coerceAtLeast(0.0))
        val safeFanInr = kotlin.math.round(fanFundingBalance.coerceAtLeast(0.0) * 100.0) / 100.0
        val safeFanUsd = MonetizationEngine.roundMicroUsd(
            if (fanFundingBalanceUsd > 0.0) fanFundingBalanceUsd else MonetizationEngine.inrToUsd(safeFanInr)
        )
        val setupEnum = com.example.data.model.MonetizationSetupStatus.fromFirestoreValue(monetizationSetupStatus)
        return mapOf(
            "creatorId" to creatorId.ifBlank { userId },
            "userId" to userId.ifBlank { creatorId },
            "creatorWallet" to safeBalance,
            "balanceUsd" to safeBalance,
            "adRevenueBalance" to safeAdBalance,
            "fanFundingBalance" to safeFanInr,
            "fanFundingBalanceUsd" to safeFanUsd,
            "lifetimeEarningsUsd" to MonetizationEngine.roundMicroUsd(lifetimeEarningsUsd.coerceAtLeast(0.0)),
            "shortsEarningsUsd" to MonetizationEngine.roundMicroUsd(shortsEarningsUsd.coerceAtLeast(0.0)),
            "longFormatEarningsUsd" to MonetizationEngine.roundMicroUsd(longFormatEarningsUsd.coerceAtLeast(0.0)),
            "liveCheerEarningsUsd" to MonetizationEngine.roundMicroUsd(liveCheerEarningsUsd.coerceAtLeast(0.0)),
            "membershipEarningsUsd" to MonetizationEngine.roundMicroUsd(membershipEarningsUsd.coerceAtLeast(0.0)),
            "totalPaidOutUsd" to MonetizationEngine.roundMicroUsd(totalPaidOutUsd.coerceAtLeast(0.0)),
            "totalPaidOutInr" to (kotlin.math.round(totalPaidOutInr.coerceAtLeast(0.0) * 100.0) / 100.0),
            "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
            "fanFundingThresholdInr" to MonetizationEngine.FAN_FUNDING_MIN_THRESHOLD_INR,
            "shortsMonetized" to shortsMonetized,
            "longFormatMonetized" to longFormatMonetized,
            "monetizationSetupStatus" to setupEnum.name,
            "payoutStatus" to PayoutVerificationStatus.fromFirestoreValue(payoutStatus, setupEnum).firestoreValue,
            "readyForPayout" to (MonetizationEngine.isAdRevenueThresholdReached(safeAdBalance) || MonetizationEngine.isFanFundingThresholdReached(safeFanInr)),
            "shortsSplitPercent" to MonetizationEngine.SHORTS_CREATOR_PERCENT,
            "longSplitPercent" to MonetizationEngine.LONG_CREATOR_PERCENT,
            "adSenseProfileStatus" to adSenseProfileStatus.take(64).ifBlank { "PLATFORM_ADMOB_PRE_ELIGIBILITY" },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestorePayoutRequest(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val uid: String = "",
    val userId: String = "",
    val creatorId: String = "",
    val creatorName: String? = null,
    val creatorHandle: String? = null,
    val payoutStream: String = "ad_revenue",
    val scheduleDay: Int = MonetizationEngine.AD_REVENUE_PAYOUT_DAY,
    val currency: String = "USD",
    val amountUsd: Double = 0.0,
    val amountInr: Double = 0.0,
    val transferAmountUsd: Double = 0.0,
    val billingCycle: String? = null,
    val autoTriggered: Boolean = false,
    val payoutStatusSnapshot: String? = null,
    val batchId: String? = null,
    val transactionRef: String? = null,
    val processedBy: String? = null,
    val shortsSplitPercent: Int = MonetizationEngine.SHORTS_CREATOR_PERCENT,
    val longSplitPercent: Int = MonetizationEngine.LONG_CREATOR_PERCENT,
    val paymentMethod: String = "BANK_TRANSFER_NEFT_IMPS",
    val linkedEmail: String = "",
    val accountHolderName: String? = null,
    val bankName: String? = null,
    val ifscCode: String? = null,
    val maskedAccountNumber: String? = null,
    val panNumber: String? = null,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val resolvedUid = userId.ifBlank { uid }
        val streamEnum = PayoutStream.fromFirestoreValue(payoutStream)
        val resolvedStatus = when (status.trim().lowercase()) {
            "approved" -> "approved"
            "paid" -> "paid"
            "auto_completed" -> "AUTO_COMPLETED"
            "rejected" -> "rejected"
            else -> "pending"
        }
        val allowedMethods = setOf("GOOGLE_ADSENSE_ADMOB", "BANK_TRANSFER_NEFT_IMPS")
        val resolvedMethod = paymentMethod.uppercase().takeIf { it in allowedMethods } ?: "BANK_TRANSFER_NEFT_IMPS"
        val resolvedInr = if (streamEnum == PayoutStream.FAN_FUNDING) {
            (kotlin.math.round(amountInr.coerceAtLeast(MonetizationEngine.FAN_FUNDING_MIN_THRESHOLD_INR) * 100.0) / 100.0)
        } else {
            val baseUsd = amountUsd.coerceAtLeast(MonetizationEngine.AD_REVENUE_MIN_THRESHOLD_USD)
            if (amountInr > 0.0) (kotlin.math.round(amountInr * 100.0) / 100.0) else MonetizationEngine.usdToInr(baseUsd)
        }
        val minUsd = if (streamEnum == PayoutStream.FAN_FUNDING) {
            MonetizationEngine.inrToUsd(MonetizationEngine.FAN_FUNDING_MIN_THRESHOLD_INR)
        } else {
            MonetizationEngine.AD_REVENUE_MIN_THRESHOLD_USD
        }
        val resolvedAmountUsd = MonetizationEngine.roundMicroUsd(
            (if (streamEnum == PayoutStream.FAN_FUNDING && amountUsd <= 0.0) MonetizationEngine.inrToUsd(resolvedInr) else amountUsd)
                .coerceAtLeast(minUsd)
        )
        val resolvedTransferUsd = MonetizationEngine.roundMicroUsd(
            (if (transferAmountUsd > 0.0) transferAmountUsd else resolvedAmountUsd).coerceAtLeast(minUsd)
        )
        return mapOf<String, Any?>(
            "requestId" to requestId,
            "uid" to resolvedUid,
            "userId" to resolvedUid,
            "creatorId" to creatorId.ifBlank { resolvedUid },
            "creatorName" to creatorName?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "creatorHandle" to creatorHandle?.trim()?.take(60)?.takeIf { it.isNotBlank() },
            "payoutStream" to streamEnum.firestoreValue,
            "scheduleDay" to streamEnum.scheduleDay,
            "currency" to streamEnum.currency,
            "amountUsd" to resolvedAmountUsd,
            "amountInr" to resolvedInr,
            "transferAmountUsd" to resolvedTransferUsd,
            "billingCycle" to billingCycle?.trim()?.take(16)?.takeIf { it.isNotBlank() },
            "autoTriggered" to autoTriggered,
            "payoutStatusSnapshot" to payoutStatusSnapshot?.trim()?.lowercase()?.take(24)?.takeIf { it.isNotBlank() },
            "batchId" to batchId?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "shortsSplitPercent" to MonetizationEngine.SHORTS_CREATOR_PERCENT,
            "longSplitPercent" to MonetizationEngine.LONG_CREATOR_PERCENT,
            "paymentMethod" to resolvedMethod,
            "linkedEmail" to linkedEmail.trim().take(160).ifBlank { "adsense@vizmo.app" },
            "accountHolderName" to accountHolderName?.trim()?.take(100)?.takeIf { it.isNotBlank() },
            "bankName" to bankName?.trim()?.take(100)?.takeIf { it.isNotBlank() },
            "ifscCode" to ifscCode?.trim()?.uppercase()?.take(11)?.takeIf { it.isNotBlank() },
            "maskedAccountNumber" to maskedAccountNumber?.trim()?.take(24)?.takeIf { it.isNotBlank() },
            "panNumber" to panNumber?.trim()?.uppercase()?.take(10)?.takeIf { it.isNotBlank() },
            "status" to resolvedStatus,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestorePayoutTransaction(
    @DocumentId val id: String = "",
    val transactionId: String = "",
    val requestId: String = "",
    val userId: String = "",
    val creatorId: String = "",
    val payoutStream: String = "ad_revenue",
    val scheduleDay: Int = MonetizationEngine.AD_REVENUE_PAYOUT_DAY,
    val currency: String = "USD",
    val amountUsd: Double = 0.0,
    val amountInr: Double = 0.0,
    val transferAmountUsd: Double = 0.0,
    val billingCycle: String? = null,
    val batchId: String? = null,
    val paymentMethod: String = "BANK_TRANSFER_NEFT_IMPS",
    val linkedEmail: String = "",
    val utrReference: String? = null,
    val processedBy: String? = null,
    val status: String = "PAID",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val streamEnum = PayoutStream.fromFirestoreValue(payoutStream)
        val minUsd = if (streamEnum == PayoutStream.FAN_FUNDING) {
            MonetizationEngine.inrToUsd(MonetizationEngine.FAN_FUNDING_MIN_THRESHOLD_INR)
        } else {
            MonetizationEngine.AD_REVENUE_MIN_THRESHOLD_USD
        }
        val resolvedInr = if (streamEnum == PayoutStream.FAN_FUNDING) {
            kotlin.math.round(amountInr.coerceAtLeast(MonetizationEngine.FAN_FUNDING_MIN_THRESHOLD_INR) * 100.0) / 100.0
        } else {
            if (amountInr > 0.0) kotlin.math.round(amountInr * 100.0) / 100.0 else MonetizationEngine.usdToInr(amountUsd.coerceAtLeast(minUsd))
        }
        val resolvedUsd = MonetizationEngine.roundMicroUsd(amountUsd.coerceAtLeast(minUsd))
        val resolvedTransferUsd = MonetizationEngine.roundMicroUsd(
            (if (transferAmountUsd > 0.0) transferAmountUsd else resolvedUsd).coerceAtLeast(minUsd)
        )
        val allowedMethods = setOf("GOOGLE_ADSENSE_ADMOB", "BANK_TRANSFER_NEFT_IMPS")
        val resolvedMethod = paymentMethod.uppercase().takeIf { it in allowedMethods } ?: "BANK_TRANSFER_NEFT_IMPS"
        val resolvedStatus = if (status.equals("AUTO_COMPLETED", ignoreCase = true)) "AUTO_COMPLETED" else "PAID"
        return mapOf<String, Any?>(
            "transactionId" to transactionId,
            "requestId" to requestId,
            "userId" to userId,
            "creatorId" to creatorId.ifBlank { userId },
            "payoutStream" to streamEnum.firestoreValue,
            "scheduleDay" to streamEnum.scheduleDay,
            "currency" to streamEnum.currency,
            "amountUsd" to resolvedUsd,
            "amountInr" to resolvedInr,
            "transferAmountUsd" to resolvedTransferUsd,
            "billingCycle" to billingCycle?.trim()?.take(16)?.takeIf { it.isNotBlank() },
            "batchId" to batchId?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "paymentMethod" to resolvedMethod,
            "linkedEmail" to linkedEmail.trim().take(160).ifBlank { "adsense@vizmo.app" },
            "utrReference" to utrReference?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "processedBy" to processedBy?.trim()?.take(160)?.takeIf { it.isNotBlank() },
            "status" to resolvedStatus,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    fun toCreatorPayout(): FirestoreCreatorPayout = FirestoreCreatorPayout(
        id = id.ifBlank { transactionId },
        payoutId = transactionId,
        userId = userId,
        payoutStream = payoutStream.ifBlank { "ad_revenue" },
        scheduleDay = if (scheduleDay > 0) scheduleDay else MonetizationEngine.AD_REVENUE_PAYOUT_DAY,
        currency = currency.ifBlank { "USD" },
        amountUsd = amountUsd,
        amountInr = amountInr,
        billingCycle = billingCycle.orEmpty(),
        batchId = batchId.orEmpty(),
        paymentMethod = paymentMethod,
        linkedEmail = linkedEmail,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreLiveCheer(
    @DocumentId val id: String = "",
    val cheerId: String = "",
    val videoId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val senderUserId: String = "",
    val senderName: String = "",
    val senderColorHex: Long = 0xFFFF6600,
    val giftId: String = "SPARK_CHEER",
    val giftName: String = "Spark Cheer",
    val giftEmoji: String = "\u2728",
    val coinsAmount: Int = 100,
    val grossAmountUsd: Double = 0.99,
    val creatorSharePercent: Int = MonetizationEngine.LIVE_CHEER_CREATOR_PERCENT,
    val platformSharePercent: Int = MonetizationEngine.LIVE_CHEER_PLATFORM_PERCENT,
    val creatorShareUsd: Double = 0.693,
    val platformCommissionUsd: Double = 0.297,
    val message: String? = null,
    val paymentId: String? = null,
    val orderId: String? = null,
    val paymentGateway: String? = null,
    val paymentMethod: String? = null,
    val voucherNumber: String? = null,
    val paymentStatus: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val gift = com.example.data.model.VirtualGiftOption.fromGiftId(giftId)
        val split = MonetizationEngine.computeLiveCheerSplit(
            if (grossAmountUsd > 0.0) grossAmountUsd else gift.priceUsd
        )
        val cleanMessage = message?.trim()?.take(140)?.takeIf { it.isNotBlank() }
        return mapOf<String, Any?>(
            "cheerId" to cheerId.take(128),
            "videoId" to videoId.take(128),
            "creatorId" to creatorId.take(128),
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "senderUserId" to senderUserId.take(128),
            "senderName" to senderName.trim().take(80).ifBlank { "Vizmo Viewer" },
            "senderColorHex" to senderColorHex,
            "giftId" to gift.giftId,
            "giftName" to giftName.trim().take(60).ifBlank { gift.displayName },
            "giftEmoji" to giftEmoji.trim().take(12).ifBlank { gift.emoji },
            "coinsAmount" to coinsAmount.coerceIn(1, 50_000),
            "grossAmountUsd" to split.grossAmountUsd,
            "creatorSharePercent" to split.creatorSharePercent,
            "platformSharePercent" to split.platformSharePercent,
            "creatorShareUsd" to split.creatorShareUsd,
            "platformCommissionUsd" to split.platformCommissionUsd,
            "message" to cleanMessage,
            "paymentId" to paymentId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "orderId" to orderId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "paymentGateway" to paymentGateway?.trim()?.take(48)?.takeIf { it.isNotBlank() },
            "paymentMethod" to paymentMethod?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "voucherNumber" to voucherNumber?.trim()?.take(64)?.takeIf { it.isNotBlank() },
            "paymentStatus" to paymentStatus?.trim()?.take(32)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreChannelMembership(
    @DocumentId val id: String = "",
    val membershipId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val memberUserId: String = "",
    val memberName: String = "",
    val tierId: String = "SUPPORTER",
    val tierName: String = "Supporter",
    val monthlyPriceUsd: Double = 1.99,
    val creatorSharePercent: Int = MonetizationEngine.MEMBERSHIP_CREATOR_PERCENT,
    val platformSharePercent: Int = MonetizationEngine.MEMBERSHIP_PLATFORM_PERCENT,
    val creatorShareUsd: Double = 1.393,
    val platformCommissionUsd: Double = 0.597,
    val status: String = "ACTIVE",
    val paymentId: String? = null,
    val orderId: String? = null,
    val paymentGateway: String? = null,
    val paymentMethod: String? = null,
    val voucherNumber: String? = null,
    val paymentStatus: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val tier = com.example.data.model.ChannelMembershipTier.fromTierId(tierId)
            ?: com.example.data.model.ChannelMembershipTier.SUPPORTER
        val split = MonetizationEngine.computeChannelMembershipSplit(
            if (monthlyPriceUsd > 0.0) monthlyPriceUsd else tier.monthlyPriceUsd
        )
        return mapOf<String, Any?>(
            "membershipId" to membershipId.take(128),
            "creatorId" to creatorId.take(128),
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "creatorHandle" to creatorHandle.trim().take(60).ifBlank { "@vizmo_creator" },
            "memberUserId" to memberUserId.take(128),
            "memberName" to memberName.trim().take(80).ifBlank { "Vizmo Member" },
            "tierId" to tier.tierId,
            "tierName" to tierName.trim().take(40).ifBlank { tier.displayName },
            "monthlyPriceUsd" to split.grossAmountUsd,
            "creatorSharePercent" to split.creatorSharePercent,
            "platformSharePercent" to split.platformSharePercent,
            "creatorShareUsd" to split.creatorShareUsd,
            "platformCommissionUsd" to split.platformCommissionUsd,
            "status" to "ACTIVE",
            "paymentId" to paymentId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "orderId" to orderId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "paymentGateway" to paymentGateway?.trim()?.take(48)?.takeIf { it.isNotBlank() },
            "paymentMethod" to paymentMethod?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "voucherNumber" to voucherNumber?.trim()?.take(64)?.takeIf { it.isNotBlank() },
            "paymentStatus" to paymentStatus?.trim()?.take(32)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    @Suppress("UNCHECKED_CAST")
    fun toUpdateMap(): Map<String, Any> {
        val tier = com.example.data.model.ChannelMembershipTier.fromTierId(tierId)
            ?: com.example.data.model.ChannelMembershipTier.SUPPORTER
        val split = MonetizationEngine.computeChannelMembershipSplit(
            if (monthlyPriceUsd > 0.0) monthlyPriceUsd else tier.monthlyPriceUsd
        )
        val resolvedStatus = if (status.equals("CANCELLED", ignoreCase = true)) "CANCELLED" else "ACTIVE"
        return mapOf<String, Any?>(
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "creatorHandle" to creatorHandle.trim().take(60).ifBlank { "@vizmo_creator" },
            "memberName" to memberName.trim().take(80).ifBlank { "Vizmo Member" },
            "tierId" to tier.tierId,
            "tierName" to tierName.trim().take(40).ifBlank { tier.displayName },
            "monthlyPriceUsd" to split.grossAmountUsd,
            "creatorSharePercent" to split.creatorSharePercent,
            "platformSharePercent" to split.platformSharePercent,
            "creatorShareUsd" to split.creatorShareUsd,
            "platformCommissionUsd" to split.platformCommissionUsd,
            "status" to resolvedStatus,
            "paymentId" to paymentId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "orderId" to orderId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "paymentGateway" to paymentGateway?.trim()?.take(48)?.takeIf { it.isNotBlank() },
            "paymentMethod" to paymentMethod?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "voucherNumber" to voucherNumber?.trim()?.take(64)?.takeIf { it.isNotBlank() },
            "paymentStatus" to paymentStatus?.trim()?.take(32)?.takeIf { it.isNotBlank() },
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreBoostRequest(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val videoId: String = "",
    val mediaTitle: String = "",
    val formatType: String = "LONG_FORMAT",
    val creatorId: String = "",
    val userId: String = "",
    val uid: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val packageId: String = "GROWTH_3D",
    val packageName: String = "Growth Boost",
    val durationHours: Int = 72,
    val estimatedReachLabel: String = "8K - 18K views",
    val amountInr: Double = 299.0,
    val amountUsd: Double = 3.56,
    val utrNumber: String = "",
    val paymentId: String = "",
    val orderId: String = "",
    val paymentGateway: String = "razorpay",
    val paymentMethod: String = "UPI",
    val voucherNumber: String = "",
    val paymentStatus: String = "captured",
    val fundingBankName: String? = null,
    val fundingBankAccount: String? = null,
    val fundingIfscCode: String? = null,
    val status: String = "active",
    val reviewNotes: String? = null,
    val reviewedBy: String? = null,
    val boostExpiresAt: Any? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedBoostExpiresAtMillis(): Long = when (val raw = boostExpiresAt) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong().coerceAtLeast(0L)
        else -> 0L
    }

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val pkg = com.example.data.model.BoostPackageTier.fromPackageId(packageId)
        val cleanPaymentId = paymentId.trim().take(128).ifBlank {
            com.example.data.model.BoostValidator.normalizeUtr(utrNumber).take(64)
        }
        val cleanUid = uid.trim().ifBlank { userId.trim() }.take(128)
        val resolvedExpiryTs: Timestamp = when (val raw = boostExpiresAt) {
            is Timestamp -> raw
            is Number -> Timestamp(java.util.Date(raw.toLong().coerceAtLeast(System.currentTimeMillis() + 3600_000L)))
            else -> Timestamp(java.util.Date(System.currentTimeMillis() + durationHours.coerceIn(1, 720) * 3600_000L))
        }
        val resolvedInr = (if (amountInr > 0.0) amountInr else pkg.amountInr).coerceIn(1.0, 100000.0)
        val resolvedUsd = if (amountUsd > 0.0) {
            MonetizationEngine.roundMicroUsd(amountUsd)
        } else {
            com.example.data.model.AutomatedCheckoutRequest.inrToUsd(resolvedInr)
        }
        return mapOf<String, Any?>(
            "requestId" to requestId.take(128),
            "videoId" to videoId.take(128),
            "mediaTitle" to mediaTitle.trim().take(200).ifBlank { "Vizmo Upload" },
            "formatType" to if (formatType == "SHORTS") "SHORTS" else "LONG_FORMAT",
            "creatorId" to creatorId.ifBlank { cleanUid }.take(128),
            "userId" to cleanUid,
            "uid" to cleanUid,
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "creatorHandle" to creatorHandle.trim().take(60).ifBlank { "@vizmo_creator" },
            "packageId" to pkg.packageId,
            "packageName" to packageName.trim().take(60).ifBlank { pkg.displayName },
            "durationHours" to durationHours.coerceIn(1, 720),
            "estimatedReachLabel" to estimatedReachLabel.trim().take(60).ifBlank { pkg.estimatedReachLabel },
            "amountInr" to resolvedInr,
            "amountUsd" to resolvedUsd,
            "utrNumber" to cleanPaymentId,
            "paymentId" to cleanPaymentId,
            "orderId" to orderId.trim().take(128).takeIf { it.isNotBlank() },
            "paymentGateway" to paymentGateway.trim().take(48).ifBlank { "razorpay" },
            "paymentMethod" to paymentMethod.trim().take(80).ifBlank { "UPI" },
            "voucherNumber" to voucherNumber.trim().take(64).takeIf { it.isNotBlank() },
            "paymentStatus" to "captured",
            "boostExpiresAt" to resolvedExpiryTs,
            "status" to "active",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreFlaggedComment(
    @DocumentId val id: String = "",
    val flagId: String = "",
    val videoId: String = "",
    val mediaType: String = "LONG_VIDEO",
    val authorUserId: String = "",
    val authorName: String = "",
    val commentText: String = "",
    val violationCategory: String = "ABUSIVE_LANGUAGE",
    val severity: String = "HIGH",
    val reason: String = "",
    val status: String = "BLOCKED",
    val warningExpiresAt: Any? = null,
    val userActionStatus: String = "WARNING_ISSUED",
    val reviewNotes: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedWarningExpiresAtMillis(): Long = when (val raw = warningExpiresAt) {
        is Timestamp -> raw.toDate().time
        is Number -> raw.toLong().coerceAtLeast(0L)
        else -> 0L
    }

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val safeMediaType = when (mediaType.trim().uppercase()) {
            "SHORT" -> "SHORT"
            "LIVE_STREAM" -> "LIVE_STREAM"
            else -> "LONG_VIDEO"
        }
        val allowedCategories = setOf(
            "ABUSIVE_LANGUAGE",
            "HARASSMENT",
            "THREAT_VIOLENCE",
            "HATE_SPEECH",
            "SPAM",
            "POLICY_VIOLATION"
        )
        val safeCategory = violationCategory.trim().uppercase()
            .takeIf { it in allowedCategories } ?: "ABUSIVE_LANGUAGE"
        val allowedSeverities = setOf("LOW", "MEDIUM", "HIGH", "CRITICAL")
        val safeSeverity = severity.trim().uppercase()
            .takeIf { it in allowedSeverities } ?: "HIGH"
        val allowedActions = setOf("WARNING_ISSUED", "EDITED_RESUBMITTED", "DISCARDED", "STRIKE_APPLIED")
        val safeAction = userActionStatus.trim().uppercase()
            .takeIf { it in allowedActions } ?: "WARNING_ISSUED"
        val resolvedWarningTs: Timestamp? = when (val raw = warningExpiresAt) {
            is Timestamp -> raw
            is Number -> raw.toLong().takeIf { it > 0L }?.let { Timestamp(Date(it)) }
            else -> null
        }
        return mapOf<String, Any?>(
            "flagId" to flagId.take(128),
            "videoId" to videoId.take(128).ifBlank { "unknown_video" },
            "mediaType" to safeMediaType,
            "authorUserId" to authorUserId.take(128),
            "authorName" to authorName.trim().take(80).ifBlank { "Vizmo User" },
            "commentText" to commentText.trim().take(1000).ifBlank { "(redacted)" },
            "violationCategory" to safeCategory,
            "severity" to safeSeverity,
            "reason" to reason.trim().take(400)
                .ifBlank { "Blocked by Vizmo AI Safety Filter for abusive language, spam, or threats." },
            "status" to "BLOCKED",
            "warningExpiresAt" to resolvedWarningTs,
            "userActionStatus" to safeAction,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreBrandCollab(
    @DocumentId val id: String = "",
    val collabId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val senderUserId: String = "",
    val senderName: String = "",
    val brandName: String = "",
    val contactInfo: String = "",
    val campaignBrief: String = "",
    val offeredBudget: String = "",
    val status: String = "PENDING",
    val creatorResponseNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "collabId" to collabId.take(128),
        "creatorId" to creatorId.take(128),
        "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
        "creatorHandle" to creatorHandle.trim().take(60).ifBlank { "@vizmo_creator" },
        "senderUserId" to senderUserId.take(128),
        "senderName" to senderName.trim().take(80).ifBlank { "Vizmo Partner" },
        "brandName" to brandName.trim().take(100),
        "contactInfo" to contactInfo.trim().take(160),
        "campaignBrief" to campaignBrief.trim().take(1000),
        "offeredBudget" to offeredBudget.trim().take(80),
        "status" to "PENDING",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestorePhotoPost(
    @DocumentId val id: String = "",
    val postId: String = "",
    val type: String = "photo",
    val text: String = "",
    val imageUrl: String = "",
    val storagePath: String? = null,
    val imageAspectRatio: Double? = null,
    val caption: String = "",
    val keywords: List<String>? = null,
    val searchableText: String? = null,
    val linkedVideoId: String? = null,
    val linkedVideoTitle: String? = null,
    val linkedVideoThumbnailUrl: String? = null,
    val linkedVideoDuration: String? = null,
    val creatorId: String = "",
    val userId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val authorName: String? = null,
    val authorHandle: String? = null,
    val creatorAvatarColorHex: Long = 0xFFFF6B1A,
    val creatorAvatarPhotoUri: String? = null,
    val authorAvatarPhotoUri: String? = null,
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val status: String = "public",
    val moderationStatus: String = "CLEAN",
    val moderationReason: String? = null,
    val violationCategory: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun resolvedText(): String = text.trim().ifBlank { caption.trim() }

    fun resolvedAuthorName(): String = authorName?.trim()?.takeIf { it.isNotBlank() }
        ?: creatorName.trim().ifBlank { "Vizmo Creator" }

    fun resolvedAuthorHandle(): String = authorHandle?.trim()?.takeIf { it.isNotBlank() }
        ?: creatorHandle.trim().ifBlank { "@vizmo_creator" }

    fun resolvedAvatarPhotoUri(): String? = authorAvatarPhotoUri?.trim()?.takeIf { it.isNotBlank() }
        ?: creatorAvatarPhotoUri?.trim()?.takeIf { it.isNotBlank() }

    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val cleanText = resolvedText().take(2000)
        val cleanImageUrl = imageUrl.trim().take(1200)
        val resolvedType = if (cleanImageUrl.isNotBlank()) "photo" else "text"
        val cleanAuthorName = resolvedAuthorName().take(80)
        val cleanAuthorHandle = resolvedAuthorHandle().take(60)
        val cleanAvatarUri = resolvedAvatarPhotoUri()?.take(1000)
        val cleanAspectRatio = imageAspectRatio?.takeIf { it in 0.25..4.0 }
        val cleanKeywords = keywords
            ?.map { VizmoSearchHelper.normalizeUnicode(it.removePrefix("#")).take(VizmoSearchHelper.MAX_KEYWORD_LENGTH) }
            ?.filter { it.isNotBlank() }
            ?.distinct()
            ?.take(VizmoSearchHelper.MAX_FIRESTORE_KEYWORDS)
        val builtSearch = VizmoSearchHelper.buildKeywordsAndSearchableText(
            rawTags = cleanKeywords.orEmpty(),
            title = cleanText.take(200),
            description = linkedVideoTitle.orEmpty(),
            categoryLabel = if (resolvedType == "photo") "Photo Post" else "Community Post",
            feedCategoryLabel = "Community",
            location = null,
            isShorts = false,
            creatorName = cleanAuthorName,
            creatorHandle = cleanAuthorHandle
        )
        val resolvedSearchableText = searchableText
            ?.let { VizmoSearchHelper.normalizeUnicode(it) }
            ?.take(VizmoSearchHelper.MAX_SEARCHABLE_TEXT_LENGTH)
            ?.takeIf { it.isNotBlank() }
            ?: builtSearch.searchableText.takeIf { it.isNotBlank() }
        val safeStatus = if (status.equals("unlisted", ignoreCase = true)) "unlisted" else "public"
        val safeModerationStatus = when (moderationStatus.trim().uppercase()) {
            "FLAGGED" -> "FLAGGED"
            "UNDER_REVIEW" -> "UNDER_REVIEW"
            else -> "CLEAN"
        }
        val cleanLinkedVideoId = linkedVideoId?.trim()?.take(128)?.takeIf { it.isNotBlank() }
        return mapOf<String, Any?>(
            "postId" to postId.trim().take(128),
            "type" to resolvedType,
            "text" to cleanText,
            "caption" to cleanText,
            "imageUrl" to cleanImageUrl,
            "storagePath" to storagePath?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "imageAspectRatio" to cleanAspectRatio,
            "keywords" to cleanKeywords?.takeIf { it.isNotEmpty() },
            "searchableText" to resolvedSearchableText,
            "linkedVideoId" to cleanLinkedVideoId,
            "linkedVideoTitle" to if (cleanLinkedVideoId != null) linkedVideoTitle?.trim()?.take(200)?.takeIf { it.isNotBlank() } else null,
            "linkedVideoThumbnailUrl" to if (cleanLinkedVideoId != null) linkedVideoThumbnailUrl?.trim()?.take(1000)?.takeIf { it.isNotBlank() } else null,
            "linkedVideoDuration" to if (cleanLinkedVideoId != null) linkedVideoDuration?.trim()?.take(24)?.takeIf { it.isNotBlank() } else null,
            "creatorId" to creatorId.trim().take(128),
            "userId" to userId.trim().ifBlank { creatorId.trim() }.take(128),
            "creatorName" to cleanAuthorName,
            "creatorHandle" to cleanAuthorHandle,
            "authorName" to cleanAuthorName,
            "authorHandle" to cleanAuthorHandle,
            "creatorAvatarColorHex" to creatorAvatarColorHex,
            "creatorAvatarPhotoUri" to cleanAvatarUri,
            "authorAvatarPhotoUri" to cleanAvatarUri,
            "likesCount" to 0L,
            "commentsCount" to 0L,
            "status" to safeStatus,
            "moderationStatus" to safeModerationStatus,
            "moderationReason" to moderationReason?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "violationCategory" to violationCategory?.trim()?.take(60)?.takeIf { it.isNotBlank() },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestorePostComment(
    @DocumentId val id: String = "",
    val commentId: String = "",
    val postId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorInitials: String = "",
    val authorColorHex: Long = 0xFFFF6B1A,
    val text: String = "",
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "commentId" to commentId.trim().take(128),
        "postId" to postId.trim().take(128),
        "userId" to userId.trim().take(128),
        "authorName" to authorName.trim().take(80).ifBlank { "Vizmo Viewer" },
        "authorInitials" to authorInitials.trim().take(4).ifBlank { "VV" },
        "authorColorHex" to authorColorHex,
        "text" to text.trim().take(1000),
        "likesCount" to 0L,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreSupportTicket(
    @DocumentId val id: String = "",
    val ticketId: String = "",
    val uid: String = "",
    val userId: String = "",
    val userName: String = "",
    val userHandle: String = "",
    val userEmail: String = "",
    val category: String = com.example.data.model.SupportIssueCategory.OTHER.label,
    val description: String = "",
    val screenshotUrl: String = "",
    val screenshotBase64: String = "",
    val storagePath: String? = null,
    val deviceInfo: String = "",
    val status: String = com.example.data.model.SupportTicketStatus.OPEN.firestoreValue,
    val adminReply: String = "",
    val replies: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val resolvedUid = userId.trim().ifBlank { uid.trim() }.take(128)
        val cleanCategory = com.example.data.model.SupportIssueCategory.fromLabel(category).label
        val cleanHandle = userHandle.trim().let {
            if (it.isBlank()) "@vizmo" else if (it.startsWith("@")) it else "@$it"
        }.take(60)
        return mapOf<String, Any?>(
            "ticketId" to ticketId.trim().take(128),
            "uid" to resolvedUid,
            "userId" to resolvedUid,
            "userName" to userName.trim().take(80).ifBlank { "Vizmo Creator" },
            "userHandle" to cleanHandle,
            "userEmail" to userEmail.trim().take(160),
            "category" to cleanCategory,
            "description" to description.trim().take(com.example.data.model.SUPPORT_DESCRIPTION_MAX_CHARS),
            "screenshotBase64" to screenshotBase64.trim().take(300_000),
            "screenshotUrl" to screenshotUrl.trim().take(1200),
            "storagePath" to storagePath?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "deviceInfo" to deviceInfo.trim().take(200).ifBlank { "Vizmo Android" },
            "status" to com.example.data.model.SupportTicketStatus.OPEN.firestoreValue,
            "replies" to emptyList<Map<String, Any>>(),
            "adminReply" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }

    fun toSupportTicket(): com.example.data.model.SupportTicket {
        val resolvedId = ticketId.ifBlank { id }
        val resolvedUid = userId.ifBlank { uid }
        val createdMs = createdAt?.toDate()?.time ?: System.currentTimeMillis()
        val updatedMs = updatedAt?.toDate()?.time ?: createdMs
        val parsedReplies = replies.mapNotNull { entry ->
            val msg = (entry["message"] as? String)
                ?: (entry["text"] as? String)
                ?: (entry["reply"] as? String)
                ?: ""
            if (msg.isBlank()) return@mapNotNull null
            val sender = (entry["sender"] as? String)
                ?: (entry["author"] as? String)
                ?: (entry["senderName"] as? String)
                ?: "Vizmo Support"
            val ts = when (val rawTs = entry["createdAt"]) {
                is Timestamp -> rawTs.toDate().time
                is Number -> rawTs.toLong()
                else -> updatedMs
            }
            com.example.data.model.SupportTicketReply(
                sender = sender,
                message = msg.trim(),
                createdAtMillis = ts
            )
        }
        val effectiveAdminReply = adminReply.trim().ifBlank {
            parsedReplies.lastOrNull()?.message.orEmpty()
        }
        return com.example.data.model.SupportTicket(
            ticketId = resolvedId,
            userId = resolvedUid,
            userName = userName.ifBlank { "Vizmo Creator" },
            userHandle = userHandle.ifBlank { "@vizmo" },
            userEmail = userEmail,
            category = com.example.data.model.SupportIssueCategory.fromLabel(category),
            description = description,
            screenshotUrl = screenshotUrl,
            screenshotBase64 = screenshotBase64,
            storagePath = storagePath,
            deviceInfo = deviceInfo,
            status = com.example.data.model.SupportTicketStatus.fromValue(status),
            adminReply = effectiveAdminReply,
            replies = parsedReplies,
            createdAtMillis = createdMs,
            updatedAtMillis = updatedMs
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreAdminNotification(
    @DocumentId val id: String = "",
    val notificationId: String = "",
    val type: String = "new_user",
    val title: String = "",
    val message: String = "",
    val uid: String = "",
    val creatorName: String? = null,
    val contentType: String? = null,
    val contentId: String? = null,
    val ticketId: String? = null,
    val strikeId: String? = null,
    val reportId: String? = null,
    val requestId: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val allowedTypes = setOf(
            "new_user",
            "new_upload",
            "ai_strike",
            "support_ticket",
            "payout_request",
            "kyc_request",
            "automated_payment"
        )
        val safeType = type.trim().lowercase().takeIf { it in allowedTypes } ?: "new_user"
        return mapOf<String, Any?>(
            "notificationId" to notificationId.trim().take(128),
            "type" to safeType,
            "title" to title.trim().take(200).ifBlank { "Vizmo Activity Alert" },
            "message" to message.trim().take(600),
            "uid" to uid.trim().take(128),
            "creatorName" to creatorName?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "contentType" to contentType?.trim()?.take(40)?.takeIf { it.isNotBlank() },
            "contentId" to contentId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "ticketId" to ticketId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "strikeId" to strikeId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "reportId" to reportId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "requestId" to requestId?.trim()?.take(128)?.takeIf { it.isNotBlank() },
            "read" to false,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreStrikeRecord(
    @DocumentId val id: String = "",
    val strikeId: String = "",
    val uid: String = "",
    val userId: String = "",
    val creatorName: String = "",
    val contentId: String = "",
    val contentType: String = "video",
    val contentTitle: String = "",
    val violationCategory: String = "POLICY_VIOLATION",
    val reason: String = "",
    val status: String = "warning_window",
    val strikeLocked: Boolean = false,
    val strikeNumber: Int = 0,
    val correctionDeadlineAt: Timestamp = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L)),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val resolvedUid = uid.trim().ifBlank { userId.trim() }.take(128)
        return mapOf(
            "strikeId" to strikeId.trim().take(128),
            "uid" to resolvedUid,
            "userId" to resolvedUid,
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "contentId" to contentId.trim().take(128).ifBlank { "account_policy" },
            "contentType" to contentType.trim().lowercase().take(32).ifBlank { "video" },
            "contentTitle" to contentTitle.trim().take(200).ifBlank { "Vizmo Content" },
            "violationCategory" to violationCategory.trim().uppercase().take(60).ifBlank { "POLICY_VIOLATION" },
            "reason" to reason.trim().take(500).ifBlank { "Flagged by Vizmo AI Safety & Copyright Guard" },
            "status" to status.trim().lowercase().take(32).ifBlank { "warning_window" },
            "strikeLocked" to strikeLocked,
            "strikeNumber" to strikeNumber.coerceIn(0, 10),
            "correctionDeadlineAt" to correctionDeadlineAt,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreSafetyReport(
    @DocumentId val id: String = "",
    val reportId: String = "",
    val uid: String = "",
    val userId: String = "",
    val creatorName: String = "",
    val contentId: String = "",
    val contentType: String = "video",
    val contentTitle: String = "",
    val violationCategory: String = "POLICY_VIOLATION",
    val severity: String = "HIGH",
    val reason: String = "",
    val status: String = "flagged",
    val correctionDeadlineAt: Timestamp = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L)),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val resolvedUid = uid.trim().ifBlank { userId.trim() }.take(128)
        return mapOf(
            "reportId" to reportId.trim().take(128),
            "uid" to resolvedUid,
            "userId" to resolvedUid,
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "contentId" to contentId.trim().take(128).ifBlank { "account_policy" },
            "contentType" to contentType.trim().lowercase().take(32).ifBlank { "video" },
            "contentTitle" to contentTitle.trim().take(200).ifBlank { "Vizmo Content" },
            "violationCategory" to violationCategory.trim().uppercase().take(60).ifBlank { "POLICY_VIOLATION" },
            "severity" to severity.trim().uppercase().take(24).ifBlank { "HIGH" },
            "reason" to reason.trim().take(500).ifBlank { "Flagged by Vizmo AI Safety & Copyright Guard" },
            "status" to status.trim().lowercase().take(32).ifBlank { "flagged" },
            "correctionDeadlineAt" to correctionDeadlineAt,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestoreKycRequest(
    @DocumentId val id: String = "",
    val uid: String = "",
    val userId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val creatorEmail: String = "",
    val subscriberCount: Long = 0L,
    val totalViews: Long = 0L,
    val shortsViews: Long = 0L,
    val watchHours: Double = 0.0,
    val accountHolderName: String = "",
    val bankName: String = "",
    val maskedAccountNumber: String = "",
    val ifscCode: String = "",
    val panNumber: String = "",
    val streetAddress: String = "",
    val cityDistrict: String = "",
    val state: String = "",
    val pinCode: String = "",
    val contactPhone: String = "",
    val fullAddress: String = "",
    val addressProofType: String? = null,
    val addressProofNumber: String? = null,
    val termsAccepted: Boolean = true,
    val status: String = "pending",
    @ServerTimestamp val termsAcceptedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val resolvedUid = uid.trim().ifBlank { userId.trim() }.take(128)
        return mapOf<String, Any?>(
            "uid" to resolvedUid,
            "userId" to resolvedUid,
            "creatorId" to creatorId.ifBlank { resolvedUid },
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "creatorHandle" to creatorHandle.trim().take(60).ifBlank { "@vizmo_creator" },
            "creatorEmail" to creatorEmail.trim().take(160).ifBlank { "creator@vizmo.app" },
            "subscriberCount" to subscriberCount.coerceAtLeast(0L),
            "totalViews" to totalViews.coerceAtLeast(0L),
            "shortsViews" to shortsViews.coerceAtLeast(0L),
            "watchHours" to watchHours.coerceAtLeast(0.0),
            "accountHolderName" to accountHolderName.trim().take(100),
            "bankName" to bankName.trim().take(100),
            "maskedAccountNumber" to maskedAccountNumber.trim().take(24),
            "ifscCode" to ifscCode.trim().uppercase().take(11),
            "panNumber" to panNumber.trim().uppercase().take(10),
            "streetAddress" to streetAddress.trim().take(200),
            "cityDistrict" to cityDistrict.trim().take(80),
            "state" to state.trim().take(80),
            "pinCode" to pinCode.trim().take(6),
            "contactPhone" to contactPhone.trim().take(10),
            "fullAddress" to fullAddress.trim().take(400),
            "addressProofType" to addressProofType?.trim()?.take(60)?.takeIf { it.length >= 2 },
            "addressProofNumber" to addressProofNumber?.trim()?.take(60)?.takeIf { it.length >= 4 },
            "termsAccepted" to true,
            "termsAcceptedAt" to FieldValue.serverTimestamp(),
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FirestorePaymentVoucher(
    @DocumentId val id: String = "",
    val voucherId: String = "",
    val voucherNumber: String = "",
    val uid: String = "",
    val payerUserId: String = "",
    val payerName: String = "",
    val payerEmail: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val actionType: String = "live_cheer",
    val targetId: String = "",
    val itemTitle: String = "",
    val itemSubtitle: String = "",
    val grossAmountUsd: Double = 0.0,
    val grossAmountInr: Double = 0.0,
    val creatorShareUsd: Double = 0.0,
    val platformCommissionUsd: Double = 0.0,
    val paymentGateway: String = "razorpay",
    val paymentId: String = "",
    val orderId: String = "",
    val paymentMethod: String = "UPI",
    val paymentStatus: String = "captured",
    val fulfillmentStatus: String = "delivered",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val resolvedUid = uid.trim().ifBlank { payerUserId.trim() }.take(128)
        return mapOf(
            "voucherId" to voucherId.take(128),
            "voucherNumber" to voucherNumber.take(64),
            "uid" to resolvedUid,
            "payerUserId" to resolvedUid,
            "payerName" to payerName.trim().take(80).ifBlank { "Vizmo User" },
            "payerEmail" to payerEmail.trim().take(160),
            "creatorId" to creatorId.take(128).ifBlank { resolvedUid },
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "actionType" to actionType.trim().lowercase().take(32),
            "targetId" to targetId.take(128),
            "itemTitle" to itemTitle.trim().take(160).ifBlank { "Vizmo Digital Purchase" },
            "itemSubtitle" to itemSubtitle.trim().take(240),
            "grossAmountUsd" to MonetizationEngine.roundMicroUsd(grossAmountUsd.coerceAtLeast(0.01)),
            "grossAmountInr" to MonetizationEngine.roundMicroUsd(grossAmountInr.coerceAtLeast(1.0)),
            "creatorShareUsd" to MonetizationEngine.roundMicroUsd(creatorShareUsd.coerceAtLeast(0.0)),
            "platformCommissionUsd" to MonetizationEngine.roundMicroUsd(platformCommissionUsd.coerceAtLeast(0.0)),
            "paymentGateway" to paymentGateway.trim().take(48).ifBlank { "razorpay" },
            "paymentId" to paymentId.trim().take(128),
            "orderId" to orderId.trim().take(128),
            "paymentMethod" to paymentMethod.trim().take(80).ifBlank { "UPI" },
            "paymentStatus" to "captured",
            "fulfillmentStatus" to if (fulfillmentStatus == "active") "active" else "delivered",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class FirestorePlatformRevenueEntry(
    @DocumentId val id: String = "",
    val revenueId: String = "",
    val sourceType: String = "live_cheer",
    val payerUid: String = "",
    val payerName: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val targetId: String = "",
    val itemTitle: String = "",
    val grossAmountUsd: Double = 0.0,
    val grossAmountInr: Double = 0.0,
    val creatorShareUsd: Double = 0.0,
    val platformCommissionUsd: Double = 0.0,
    val paymentGateway: String = "razorpay",
    val paymentId: String = "",
    val orderId: String = "",
    val voucherNumber: String = "",
    val paymentMethod: String = "UPI",
    val status: String = "captured",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        return mapOf(
            "revenueId" to revenueId.take(128),
            "sourceType" to sourceType.trim().lowercase().take(32),
            "payerUid" to payerUid.trim().take(128),
            "payerName" to payerName.trim().take(80).ifBlank { "Vizmo User" },
            "creatorId" to creatorId.trim().take(128),
            "creatorName" to creatorName.trim().take(80).ifBlank { "Vizmo Creator" },
            "targetId" to targetId.trim().take(128),
            "itemTitle" to itemTitle.trim().take(160),
            "grossAmountUsd" to MonetizationEngine.roundMicroUsd(grossAmountUsd.coerceAtLeast(0.01)),
            "grossAmountInr" to MonetizationEngine.roundMicroUsd(grossAmountInr.coerceAtLeast(1.0)),
            "creatorShareUsd" to MonetizationEngine.roundMicroUsd(creatorShareUsd.coerceAtLeast(0.0)),
            "platformCommissionUsd" to MonetizationEngine.roundMicroUsd(platformCommissionUsd.coerceAtLeast(0.0)),
            "paymentGateway" to paymentGateway.trim().take(48).ifBlank { "razorpay" },
            "paymentId" to paymentId.trim().take(128),
            "orderId" to orderId.trim().take(128),
            "voucherNumber" to voucherNumber.trim().take(64),
            "paymentMethod" to paymentMethod.trim().take(80).ifBlank { "UPI" },
            "status" to "captured",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}


