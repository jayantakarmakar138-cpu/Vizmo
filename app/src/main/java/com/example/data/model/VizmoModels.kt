package com.example.data.model

import androidx.annotation.DrawableRes
import com.example.data.DistributionTier

enum class VizmoTab(val label: String) {
    HOME("Home"),
    SHORTS("Shorts"),
    CREATE("Create"),
    SUBSCRIPTIONS("Subscriptions"),
    YOU("You")
}

enum class VideoFormatType(val label: String) {
    LONG_FORMAT("Long-format"),
    SHORTS("Shorts")
}

enum class VideoCategory(val label: String) {
    ALL("All"),
    TRENDING("Trending"),
    COMMUNITY("Community"),
    MUSIC("Music"),
    VLOGS("Vlogs"),
    ENTERTAINMENT("Entertainment"),
    SHORTS("Shorts"),
    TECH("Tech"),
    GAMING("Gaming"),
    COMEDY("Comedy"),
    MIXES("Mixes"),
    DEVOTIONAL("Devotional"),
    LIVE("Live"),
    PODCASTS("Podcasts"),
    NATURE("4K Nature");

    fun matchesVideo(video: VideoItem): Boolean = when (this) {
        ALL, TRENDING -> true
        SHORTS -> video.formatType == VideoFormatType.SHORTS ||
            video.keywords.any { it.equals("shorts", ignoreCase = true) }
        LIVE -> video.isLive || video.category == LIVE
        ENTERTAINMENT -> video.category == ENTERTAINMENT ||
            video.category == COMEDY ||
            video.uploadCategoryLabel?.contains("entertainment", ignoreCase = true) == true ||
            video.keywords.any { it.equals("entertainment", ignoreCase = true) }
        else -> video.category == this
    }

    fun matchesShort(shortItem: ShortItem): Boolean = when (this) {
        ALL, TRENDING, SHORTS -> true
        ENTERTAINMENT -> shortItem.uploadCategoryLabel?.contains("entertainment", ignoreCase = true) == true ||
            shortItem.uploadCategoryLabel?.contains("comedy", ignoreCase = true) == true ||
            shortItem.keywords.any { it.equals("entertainment", ignoreCase = true) || it.equals("comedy", ignoreCase = true) }
        else -> {
            val needle = label.lowercase()
            shortItem.uploadCategoryLabel?.lowercase()?.contains(needle) == true ||
                shortItem.keywords.any { it.lowercase().contains(needle) } ||
                shortItem.caption.lowercase().contains(needle) ||
                shortItem.title.lowercase().contains(needle)
        }
    }
}

enum class UploadContentCategory(
    val displayLabel: String,
    val feedCategory: VideoCategory,
    val isShortsCategory: Boolean = false
) {
    MUSIC_SONGS("Music & Songs", VideoCategory.MUSIC),
    VLOGS_DAILY_LIFE("Vlogs & Daily Life", VideoCategory.VLOGS),
    COMEDY_ENTERTAINMENT("Comedy & Entertainment", VideoCategory.COMEDY),
    GAMING("Gaming", VideoCategory.GAMING),
    EDUCATION_TECH("Education & Tech", VideoCategory.TECH),
    DEVOTIONAL_SPIRITUAL("Devotional & Spiritual", VideoCategory.DEVOTIONAL),
    SHORTS_REELS("Shorts/Reels", VideoCategory.ALL, isShortsCategory = true)
}

enum class SubscriptionFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    CONTINUE_WATCHING("Continue watching"),
    UNWATCHED("Unwatched"),
    LIVE("Live")
}

data class CreatorPost(
    val id: String,
    val creatorId: String,
    val text: String,
    val timeAgo: String,
    val likesCount: Int,
    val commentsCount: Int,
    val badgeLabel: String? = null,
    val type: String = "text",
    val imageUrl: String? = null,
    val storagePath: String? = null,
    val imageAspectRatio: Float? = null,
    val keywords: List<String> = emptyList(),
    val linkedVideoId: String? = null,
    val linkedVideoTitle: String? = null,
    val linkedVideoThumbnailUrl: String? = null,
    val linkedVideoDuration: String? = null,
    val status: String = "public",
    val moderationStatus: String = "CLEAN",
    val moderationReason: String? = null,
    val violationCategory: String? = null,
    val creatorName: String = "",
    val creatorHandle: String = "",
    val creatorAvatarColorHex: Long = 0xFFFF6B1A,
    val creatorAvatarPhotoUri: String? = null,
    val createdAtMillis: Long = 0L
) {
    val isPhotoPost: Boolean
        get() = type.equals("photo", ignoreCase = true) && !imageUrl.isNullOrBlank()

    val isPubliclyDiscoverable: Boolean
        get() = status.equals("public", ignoreCase = true) &&
            !moderationStatus.equals("FLAGGED", ignoreCase = true)

    val isFlaggedUnlisted: Boolean
        get() = status.equals("unlisted", ignoreCase = true) ||
            moderationStatus.equals("FLAGGED", ignoreCase = true)
}

data class Channel(
    val id: String,
    val name: String,
    val handle: String,
    val subscriberCountLabel: String,
    val avatarColorHex: Long,
    val isVerified: Boolean = true,
    val isLiveNow: Boolean = false,
    val hasNewContent: Boolean = false,
    val subscriberCount: Long = 1000L,
    val totalViews: Long = 150000L,
    val shortsViews: Long = 120000L,
    val watchHours: Double = 2400.0,
    val shortsMonetized: Boolean = false,
    val longFormatMonetized: Boolean = false,
    val monetizationSetupStatus: MonetizationSetupStatus = MonetizationSetupStatus.APPROVED,
    val bio: String = "",
    val avatarPhotoUri: String? = null,
    val coverPhotoUri: String? = null,
    val posts: List<CreatorPost> = emptyList()
)

data class VideoComment(
    val id: String,
    val authorName: String,
    val authorInitials: String,
    val authorColorHex: Long,
    val text: String,
    val timeAgo: String,
    val likesCount: Int,
    val isLiked: Boolean = false,
    val userId: String = "",
    val createdAtMillis: Long = 0L
)

data class VideoItem(
    val id: String,
    val title: String,
    val channel: Channel,
    val youtubeVideoId: String? = null,
    @DrawableRes val thumbnailRes: Int? = null,
    val thumbnailUri: String? = null,
    val videoUrl: String,
    val fallbackStreamUrl: String = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4",
    val durationLabel: String,
    val viewsCountLabel: String,
    val timeAgoLabel: String,
    val category: VideoCategory,
    val formatType: VideoFormatType = VideoFormatType.LONG_FORMAT,
    val viewCount: Long = 250L,
    val watchSeconds: Long = 1200L,
    val isLive: Boolean = false,
    val isToday: Boolean = true,
    val liveViewersLabel: String? = null,
    val description: String,
    val baseLikesCount: Int,
    val dislikesCount: Int = 0,
    val remoteCommentsCount: Int = 0,
    val comments: List<VideoComment> = emptyList(),
    val accentGradientColors: List<Long> = listOf(0xFF1F1612, 0xFFFF6600),
    val subtitleBadge: String? = null,
    val keywords: List<String> = emptyList(),
    val location: String? = null,
    val uploadCategoryLabel: String? = null,
    val originalFileName: String? = null,
    val isUserUploaded: Boolean = false,
    val ownerUid: String = "",
    val createdAtMillis: Long = 0L,
    val impressionsCount: Long = 0L,
    val thumbnailClicksCount: Long = 0L,
    val sharesCount: Int = 0,
    val rankingScore: Double = 0.0,
    val retentionPercent: Int = 0,
    val ctrPercent: Double = 0.0,
    val distributionTier: DistributionTier = DistributionTier.STANDARD_FEED,
    val testingAudienceProgress: Float = 0f,
    val isBoosted: Boolean = false,
    val boostExpiresAtMillis: Long = 0L,
    val boostPackageId: String? = null,
    val isPaidPartnership: Boolean = false,
    val sponsorBrandName: String? = null,
    val tags: List<String> = emptyList(),
    val titleLowercase: String = "",
    val videoHash: String? = null,
    val contentFingerprint: String? = null,
    val status: String = "public",
    val isPublic: Boolean = true,
    val moderationStatus: String = "CLEAN",
    val moderationReason: String? = null,
    val violationCategory: String? = null,
    val correctionDeadlineAtMillis: Long = 0L,
    val strikeLocked: Boolean = false,
    val appealNote: String? = null,
    val audioMutedTrimmed: Boolean = false,
    val isLiveReplay: Boolean = false,
    val liveEndedAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    val liveReplayExpired: Boolean = false,
    val storagePath: String? = null
) {
    val resolvedThumbnailUrl: String?
        get() = thumbnailUri
            ?: youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    fun isExpiredLiveReplay(nowMillis: Long = System.currentTimeMillis()): Boolean =
        com.example.data.VizmoSearchHelper.isLiveReplayExpired(
            isLiveReplay = isLiveReplay,
            expiresAtMillis = expiresAtMillis,
            liveReplayExpired = liveReplayExpired,
            nowMillis = nowMillis
        )

    val isPubliclyDiscoverable: Boolean
        get() = isPublic &&
            !isExpiredLiveReplay() &&
            !status.equals("unlisted", ignoreCase = true) &&
            !moderationStatus.equals("FLAGGED", ignoreCase = true) &&
            !moderationStatus.equals("STRIKE_LOCKED", ignoreCase = true)

    val isFlaggedForCorrection: Boolean
        get() = moderationStatus.equals("FLAGGED", ignoreCase = true) ||
            moderationStatus.equals("STRIKE_LOCKED", ignoreCase = true) ||
            status.equals("unlisted", ignoreCase = true)

    fun isActivelyBoosted(nowMillis: Long = System.currentTimeMillis()): Boolean =
        isBoosted && boostExpiresAtMillis > nowMillis
}

data class ShortItem(
    val id: String,
    val title: String,
    val caption: String,
    val creator: Channel,
    val musicTrackName: String,
    val youtubeVideoId: String? = null,
    val videoUrl: String,
    val fallbackStreamUrl: String = "https://storage.googleapis.com/exoplayer-test-media-0/shortform_1.mp4",
    @DrawableRes val coverRes: Int? = null,
    val coverUri: String? = null,
    val coverGradient: List<Long> = listOf(0xFF1A100A, 0xFFFF6600),
    val viewCount: Long = 650L,
    val timeAgoLabel: String = "1 day ago",
    val formatType: VideoFormatType = VideoFormatType.SHORTS,
    val baseLikesCount: Int,
    val commentsCount: Int,
    val sharesCount: Int,
    val location: String? = null,
    val uploadCategoryLabel: String? = null,
    val keywords: List<String> = emptyList(),
    val originalFileName: String? = null,
    val isUserUploaded: Boolean = false,
    val ownerUid: String = "",
    val createdAtMillis: Long = 0L,
    val impressionsCount: Long = 0L,
    val thumbnailClicksCount: Long = 0L,
    val rankingScore: Double = 0.0,
    val retentionPercent: Int = 0,
    val ctrPercent: Double = 0.0,
    val distributionTier: DistributionTier = DistributionTier.STANDARD_FEED,
    val testingAudienceProgress: Float = 0f,
    val isBoosted: Boolean = false,
    val boostExpiresAtMillis: Long = 0L,
    val boostPackageId: String? = null,
    val isPaidPartnership: Boolean = false,
    val sponsorBrandName: String? = null,
    val tags: List<String> = emptyList(),
    val titleLowercase: String = "",
    val videoHash: String? = null,
    val contentFingerprint: String? = null,
    val status: String = "public",
    val isPublic: Boolean = true,
    val moderationStatus: String = "CLEAN",
    val moderationReason: String? = null,
    val violationCategory: String? = null,
    val correctionDeadlineAtMillis: Long = 0L,
    val strikeLocked: Boolean = false,
    val appealNote: String? = null,
    val audioMutedTrimmed: Boolean = false
) {
    val resolvedCoverUrl: String?
        get() = coverUri
            ?: youtubeVideoId?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }

    val isPubliclyDiscoverable: Boolean
        get() = isPublic &&
            !status.equals("unlisted", ignoreCase = true) &&
            !moderationStatus.equals("FLAGGED", ignoreCase = true) &&
            !moderationStatus.equals("STRIKE_LOCKED", ignoreCase = true)

    val isFlaggedForCorrection: Boolean
        get() = moderationStatus.equals("FLAGGED", ignoreCase = true) ||
            moderationStatus.equals("STRIKE_LOCKED", ignoreCase = true) ||
            status.equals("unlisted", ignoreCase = true)

    fun isActivelyBoosted(nowMillis: Long = System.currentTimeMillis()): Boolean =
        isBoosted && boostExpiresAtMillis > nowMillis
}

sealed interface CreatorMediaItem {
    val id: String
    val rawMediaId: String
    val title: String
    val description: String
    val createdAtMillis: Long
    val timeAgoLabel: String
    val viewCount: Long
    val viewsCountLabel: String
    val durationLabel: String
    val isShort: Boolean
    val isLive: Boolean
    val uploadCategoryLabel: String?
    val keywords: List<String>
    val tags: List<String>
    val location: String?
    val isBoosted: Boolean
    val boostExpiresAtMillis: Long
    val isPaidPartnership: Boolean
    val sponsorBrandName: String?
    val isPublic: Boolean
    val status: String
    val moderationStatus: String
    val moderationReason: String?
    val violationCategory: String?
    val correctionDeadlineAtMillis: Long
    val strikeLocked: Boolean
    val appealNote: String?
    val audioMutedTrimmed: Boolean
    val isLiveReplay: Boolean
    val liveEndedAtMillis: Long
    val expiresAtMillis: Long
    val liveReplayExpired: Boolean
    val videoUrl: String
    val fallbackStreamUrl: String

    val isFlaggedForCorrection: Boolean
        get() = moderationStatus.equals("FLAGGED", ignoreCase = true) ||
            moderationStatus.equals("STRIKE_LOCKED", ignoreCase = true) ||
            status.equals("unlisted", ignoreCase = true)

    fun isExpiredLiveReplay(nowMillis: Long = System.currentTimeMillis()): Boolean =
        com.example.data.VizmoSearchHelper.isLiveReplayExpired(
            isLiveReplay = isLiveReplay,
            expiresAtMillis = expiresAtMillis,
            liveReplayExpired = liveReplayExpired,
            nowMillis = nowMillis
        )

    fun isActivelyBoosted(nowMillis: Long = System.currentTimeMillis()): Boolean =
        isBoosted && boostExpiresAtMillis > nowMillis

    data class LongVideo(val video: VideoItem) : CreatorMediaItem {
        override val id: String = "long_${video.id}"
        override val rawMediaId: String = video.id
        override val title: String = video.title
        override val description: String = video.description
        override val createdAtMillis: Long = video.createdAtMillis
        override val timeAgoLabel: String = video.timeAgoLabel
        override val viewCount: Long = video.viewCount
        override val viewsCountLabel: String = video.viewsCountLabel
        override val durationLabel: String = video.durationLabel
        override val isShort: Boolean = false
        override val isLive: Boolean = video.isLive
        override val uploadCategoryLabel: String? = video.uploadCategoryLabel
        override val keywords: List<String> = video.keywords
        override val tags: List<String> = video.tags
        override val location: String? = video.location
        override val isBoosted: Boolean = video.isBoosted
        override val boostExpiresAtMillis: Long = video.boostExpiresAtMillis
        override val isPaidPartnership: Boolean = video.isPaidPartnership
        override val sponsorBrandName: String? = video.sponsorBrandName
        override val isPublic: Boolean = video.isPublic
        override val status: String = video.status
        override val moderationStatus: String = video.moderationStatus
        override val moderationReason: String? = video.moderationReason
        override val violationCategory: String? = video.violationCategory
        override val correctionDeadlineAtMillis: Long = video.correctionDeadlineAtMillis
        override val strikeLocked: Boolean = video.strikeLocked
        override val appealNote: String? = video.appealNote
        override val audioMutedTrimmed: Boolean = video.audioMutedTrimmed
        override val isLiveReplay: Boolean = video.isLiveReplay
        override val liveEndedAtMillis: Long = video.liveEndedAtMillis
        override val expiresAtMillis: Long = video.expiresAtMillis
        override val liveReplayExpired: Boolean = video.liveReplayExpired
        override val videoUrl: String = video.videoUrl
        override val fallbackStreamUrl: String = video.fallbackStreamUrl
    }

    data class ShortClip(
        val short: ShortItem,
        val formattedViewsLabel: String
    ) : CreatorMediaItem {
        override val id: String = "short_${short.id}"
        override val rawMediaId: String = short.id
        override val title: String = short.title
        override val description: String = short.caption
        override val createdAtMillis: Long = short.createdAtMillis
        override val timeAgoLabel: String = short.timeAgoLabel
        override val viewCount: Long = short.viewCount
        override val viewsCountLabel: String = formattedViewsLabel
        override val durationLabel: String = "SHORTS"
        override val isShort: Boolean = true
        override val isLive: Boolean = false
        override val uploadCategoryLabel: String? = short.uploadCategoryLabel
        override val keywords: List<String> = short.keywords
        override val tags: List<String> = short.tags
        override val location: String? = short.location
        override val isBoosted: Boolean = short.isBoosted
        override val boostExpiresAtMillis: Long = short.boostExpiresAtMillis
        override val isPaidPartnership: Boolean = short.isPaidPartnership
        override val sponsorBrandName: String? = short.sponsorBrandName
        override val isPublic: Boolean = short.isPublic
        override val status: String = short.status
        override val moderationStatus: String = short.moderationStatus
        override val moderationReason: String? = short.moderationReason
        override val violationCategory: String? = short.violationCategory
        override val correctionDeadlineAtMillis: Long = short.correctionDeadlineAtMillis
        override val strikeLocked: Boolean = short.strikeLocked
        override val appealNote: String? = short.appealNote
        override val audioMutedTrimmed: Boolean = short.audioMutedTrimmed
        override val isLiveReplay: Boolean = false
        override val liveEndedAtMillis: Long = 0L
        override val expiresAtMillis: Long = 0L
        override val liveReplayExpired: Boolean = false
        override val videoUrl: String = short.videoUrl
        override val fallbackStreamUrl: String = short.fallbackStreamUrl
    }
}

fun buildCreatorTimeline(
    videos: List<VideoItem>,
    shorts: List<ShortItem>,
    formatViewsLabel: (Long) -> String
): List<CreatorMediaItem> {
    val items = ArrayList<CreatorMediaItem>(videos.size + shorts.size)
    videos.forEach { items.add(CreatorMediaItem.LongVideo(it)) }
    shorts.forEach { shortItem ->
        items.add(
            CreatorMediaItem.ShortClip(
                short = shortItem,
                formattedViewsLabel = formatViewsLabel(shortItem.viewCount)
            )
        )
    }
    return items.sortedWith(
        compareByDescending<CreatorMediaItem> { it.createdAtMillis }
            .thenBy { it.id }
    )
}

enum class NotificationCategory(val label: String) {
    ALL("All"),
    UPLOADS("Subscriptions"),
    ACTIVITY("Activity"),
    MILESTONES("Milestones")
}

data class NotificationItem(
    val id: String,
    val title: String,
    val message: String = "",
    val channelName: String,
    val channelColorHex: Long,
    val timeAgo: String,
    val isUnread: Boolean,
    val videoId: String? = null,
    val channelId: String? = null,
    val category: NotificationCategory = NotificationCategory.UPLOADS,
    val createdAtMillis: Long = 0L
)

data class PayoutRecord(
    val id: String,
    val amountUsd: Double,
    val amountInr: Double = 0.0,
    val currency: String = "USD",
    val payoutStream: String = "ad_revenue",
    val scheduleDay: Int = 5,
    val billingCycle: String = "",
    val autoTriggered: Boolean = false,
    val batchId: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val accountHolderName: String = "",
    val bankName: String = "",
    val maskedAccountNumber: String = "",
    val ifscCode: String = "",
    val panNumber: String = "",
    val payoutStatusSnapshot: String = "verified",
    val paymentMethod: String = "BANK_TRANSFER_NEFT_IMPS",
    val linkedEmail: String = "",
    val status: String = "pending",
    val timeAgoLabel: String = "Just now"
)

data class RevenueLedgerRecord(
    val id: String,
    val videoId: String,
    val formatType: VideoFormatType,
    val beneficiary: String,
    val creatorSharePercent: Int,
    val platformSharePercent: Int,
    val grossRevenueUsd: Double,
    val creatorRevenueUsd: Double,
    val platformRevenueUsd: Double,
    val adUnitType: String = "BANNER",
    val adFormatLabel: String = "",
    val timeAgoLabel: String = "Just now"
)

enum class MonetizationSetupStatus(val displayLabel: String) {
    NOT_SUBMITTED("Not Submitted"),
    PENDING("Pending Review"),
    APPROVED("Approved"),
    REJECTED("Action Needed");

    companion object {
        fun fromFirestoreValue(raw: String?): MonetizationSetupStatus {
            return when (raw?.trim()?.uppercase()) {
                "PENDING" -> PENDING
                "APPROVED" -> APPROVED
                "REJECTED" -> REJECTED
                else -> NOT_SUBMITTED
            }
        }
    }
}

data class CreatorPayoutKycSummary(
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
    val addressProofType: String = "",
    val addressProofNumber: String = "",
    val termsAccepted: Boolean = false,
    val kycStatus: MonetizationSetupStatus = MonetizationSetupStatus.NOT_SUBMITTED,
    val reviewNotes: String = ""
)

data class UserProfile(
    val uid: String = "",
    val name: String = "Vizmo Viewer",
    val email: String = "",
    val phoneNumber: String = "",
    val handle: String = "@vizmo_viewer",
    val avatarInitials: String = "VV",
    val bio: String = "",
    val avatarPhotoUri: String? = null,
    val coverPhotoUri: String? = null,
    val isCreatorChannelCreated: Boolean = false,
    val subscriberCount: Long = 0L,
    val subscriberCountLabel: String = "0 subscribers",
    val totalViews: Long = 0L,
    val totalViewsLabel: String = "0",
    val shortsViews: Long = 0L,
    val watchHours: Double = 0.0,
    val watchHoursLabel: String = "0 hrs",
    val shortsMonetized: Boolean = false,
    val longFormatMonetized: Boolean = false,
    val monetizationSetupCompleted: Boolean = false,
    val monetizationSetupStatus: MonetizationSetupStatus = MonetizationSetupStatus.NOT_SUBMITTED,
    val payoutStatus: String = "unverified",
    val payoutKycSummary: CreatorPayoutKycSummary? = null,
    val revenueGrowthLabel: String = "Ready",
    val creatorBalanceUsd: Double = 0.0,
    val adRevenueBalanceUsd: Double = 0.0,
    val fanFundingBalanceInr: Double = 0.0,
    val fanFundingBalanceUsd: Double = 0.0,
    val lifetimeCreatorEarningsUsd: Double = 0.0,
    val totalPaidOutUsd: Double = 0.0,
    val totalPaidOutInr: Double = 0.0,
    val adSenseProfileStatus: String = "LINKED_GOOGLE_PROFILE",
    val strikeCount: Int = 0,
    val monetizationEnabled: Boolean = true,
    val accountSuspended: Boolean = false,
    val suspensionReason: String = "",
    val lastStrikeReason: String = ""
) {
    val isPayoutVerified: Boolean
        get() = payoutStatus.equals("verified", ignoreCase = true) ||
            monetizationSetupStatus == MonetizationSetupStatus.APPROVED
}


