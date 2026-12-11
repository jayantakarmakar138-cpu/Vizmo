package com.example.ui

import kotlinx.coroutines.flow.first

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.CommentModerationResult
import com.example.ai.UploadModerationRequest
import com.example.ai.UploadModerationResult
import com.example.ai.VizmoSafetyModerationService
import com.example.data.DistributionTier
import com.example.data.FirestoreBoostRequest
import com.example.data.FirestoreBrandCollab
import com.example.data.FirestoreChannelMembership
import com.example.data.FirestoreCreatorEarnings
import com.example.data.FirestoreCreatorPayout
import com.example.data.FirestoreFlaggedComment
import com.example.data.FirestoreLiveCheer
import com.example.data.FirestoreMonetizationApplication
import com.example.data.FirestorePaymentVoucher
import com.example.data.FirestorePayoutRequest
import com.example.data.FirestorePayoutSettings
import com.example.data.FirestorePhotoPost
import com.example.data.FirestorePlatformRevenueEntry
import com.example.data.FirestorePostComment
import com.example.data.FirestoreRevenueLedgerEntry
import com.example.data.FirestoreSupportTicket
import com.example.data.FirestoreUserCreator
import com.example.data.FirestoreUserLibrary
import com.example.data.FirestoreUserNotification
import com.example.data.FirestoreVideoComment
import com.example.data.FirestoreVideoEngagement
import com.example.data.FirestoreVideoRecord
import com.example.data.LiveReplayStorageAndDownloadManager
import com.example.data.MonetizationEngine
import com.example.data.MonetizationFormValidator
import com.example.data.MonetizationSetupFormInput
import com.example.data.PersistedUserState
import com.example.data.PhotoPostStorageUploader
import com.example.data.RevenueBeneficiary
import com.example.data.SupportScreenshotStorageUploader
import com.example.data.VideoRankingEngine
import com.example.data.VizmoAdFormat
import com.example.data.VizmoAdSurface
import com.example.data.VizmoFirestoreRepository
import com.example.data.VizmoPreferencesRepository
import com.example.data.VizmoSampleCatalog
import com.example.data.VizmoSearchHelper
import com.example.data.YouTubeDynamicService
import com.google.firebase.firestore.DocumentSnapshot
import com.example.data.model.AutomatedCheckoutRequest
import com.example.data.model.AutomatedPaymentActionType
import com.example.data.model.AutomatedPaymentSuccessCallback
import com.example.data.model.BoostPackageTier
import com.example.data.model.BoostRequestRecord
import com.example.data.model.BoostTargetMedia
import com.example.data.model.BrandCollabRequest
import com.example.data.model.BrandCollabStatus
import com.example.data.model.BrandCollabValidator
import com.example.data.model.Channel
import com.example.data.model.ChannelMembershipRecord
import com.example.data.model.ChannelMembershipTier
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPayoutKycSummary
import com.example.data.model.CreatorPost
import com.example.data.model.LiveCheerEvent
import com.example.data.model.MonetizationSetupStatus
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationItem
import com.example.data.model.PaymentVoucherRecord
import com.example.data.model.PayoutRecord
import com.example.data.model.PlatformFundingBankConfig
import com.example.data.model.RevenueLedgerRecord
import com.example.data.model.SUPPORT_DESCRIPTION_MAX_CHARS
import com.example.data.model.ShortItem
import com.example.data.model.SubscriptionFilter
import com.example.data.model.SupportIssueCategory
import com.example.data.model.SupportTicket
import com.example.data.model.SupportTicketStatus
import com.example.data.model.UploadContentCategory
import com.example.data.model.UserProfile
import com.example.data.model.VideoCategory
import com.example.data.model.VideoComment
import com.example.data.model.VideoFormatType
import com.example.data.model.VideoItem
import com.example.data.model.VirtualGiftOption
import com.example.data.model.VizmoAppSettings
import com.example.data.model.VizmoTab
import com.example.data.model.buildCreatorTimeline
import com.example.data.model.buildSupportDeviceInfo
import com.example.data.model.formatRelativeUploadTime
import com.example.notifications.VizmoNotificationHelper
import com.example.ui.components.ActiveLiveBroadcastSession
import com.example.ui.components.ThumbnailEditTarget
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatPreviewMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

enum class CreateMode {
    MENU,
    UPLOAD_VIDEO,
    CREATE_SHORT,
    CREATE_POST,
    GO_LIVE
}

data class DeleteMediaTarget(
    val id: String,
    val title: String,
    val isShort: Boolean
)

data class FixFlaggedMediaTarget(
    val mediaId: String,
    val isShort: Boolean,
    val title: String,
    val description: String,
    val tags: List<String>,
    val moderationReason: String,
    val violationCategory: String,
    val correctionDeadlineAtMillis: Long,
    val strikeLocked: Boolean,
    val audioMutedTrimmed: Boolean
)

data class EditVideoSeoTarget(
    val mediaId: String,
    val isShort: Boolean,
    val title: String,
    val description: String,
    val tags: List<String>,
    val uploadCategoryLabel: String?
)

data class UploadModerationAlert(
    val decisionCode: String,
    val violationCategoryLabel: String,
    val reason: String,
    val strikeCount: Int,
    val accountSuspended: Boolean,
    val monetizationDisabled: Boolean,
    val isServiceError: Boolean = false,
    val removedMediaTitle: String? = null,
    val isPostUploadTakedown: Boolean = false,
    val mediaId: String = "",
    val isShort: Boolean = false,
    val isUnlistedForCorrection: Boolean = false,
    val correctionDeadlineAtMillis: Long = 0L,
    val strikeLocked: Boolean = false
)

data class CommentSafetyWarning(
    val categoryLabel: String,
    val reason: String,
    val isServiceError: Boolean = false,
    val flagId: String? = null,
    val mediaId: String = "",
    val isShort: Boolean = false,
    val originalCommentText: String = "",
    val warningExpiresAtMillis: Long = 0L
)

private data class FirestoreSnapshotBundle(
    val userCreatorResult: Result<FirestoreUserCreator?> = Result.success(null),
    val userLibraryResult: Result<FirestoreUserLibrary?> = Result.success(null),
    val publicCreatorsResult: Result<List<FirestoreUserCreator>> = Result.success(emptyList()),
    val publicVideosResult: Result<List<FirestoreVideoRecord>> = Result.success(emptyList()),
    val creatorVideosResult: Result<List<FirestoreVideoRecord>> = Result.success(emptyList()),
    val categoryVideosResult: Result<List<FirestoreVideoRecord>> = Result.success(emptyList()),
    val searchVideosResult: Result<List<FirestoreVideoRecord>> = Result.success(emptyList()),
    val videoEngagementResult: Result<Map<String, FirestoreVideoEngagement>> = Result.success(emptyMap()),
    val channelStatsResult: Result<Map<String, Long>> = Result.success(emptyMap()),
    val activeCommentsResult: Result<List<FirestoreVideoComment>> = Result.success(emptyList()),
    val activeShortCommentsResult: Result<List<FirestoreVideoComment>> = Result.success(emptyList()),
    val creatorEarningsResult: Result<FirestoreCreatorEarnings?> = Result.success(null),
    val creatorPayoutsResult: Result<List<FirestoreCreatorPayout>> = Result.success(emptyList()),
    val payoutRequestsResult: Result<List<FirestorePayoutRequest>> = Result.success(emptyList()),
    val payoutSettingsResult: Result<FirestorePayoutSettings?> = Result.success(null),
    val monetizationApplicationResult: Result<FirestoreMonetizationApplication?> = Result.success(null),
    val revenueLedgerResult: Result<List<FirestoreRevenueLedgerEntry>> = Result.success(emptyList()),
    val userNotificationsResult: Result<List<FirestoreUserNotification>> = Result.success(emptyList()),
    val activeLiveCheersResult: Result<List<FirestoreLiveCheer>> = Result.success(emptyList()),
    val userMembershipsResult: Result<List<FirestoreChannelMembership>> = Result.success(emptyList()),
    val platformFundingBankResult: Result<PlatformFundingBankConfig> = Result.success(PlatformFundingBankConfig()),
    val userBoostRequestsResult: Result<List<FirestoreBoostRequest>> = Result.success(emptyList()),
    val incomingBrandCollabsResult: Result<List<FirestoreBrandCollab>> = Result.success(emptyList()),
    val sentBrandCollabsResult: Result<List<FirestoreBrandCollab>> = Result.success(emptyList()),
    val publicPostsResult: Result<List<FirestorePhotoPost>> = Result.success(emptyList()),
    val creatorPostsResult: Result<List<FirestorePhotoPost>> = Result.success(emptyList()),
    val activePostCommentsResult: Result<List<FirestorePostComment>> = Result.success(emptyList()),
    val supportTicketsResult: Result<List<FirestoreSupportTicket>> = Result.success(emptyList()),
    val userPaymentVouchersResult: Result<List<FirestorePaymentVoucher>> = Result.success(emptyList())
)

private data class CreatorSupportSnapshot(
    val activeLiveCheersResult: Result<List<FirestoreLiveCheer>>,
    val userMembershipsResult: Result<List<FirestoreChannelMembership>>,
    val platformFundingBankResult: Result<PlatformFundingBankConfig>,
    val userBoostRequestsResult: Result<List<FirestoreBoostRequest>>,
    val incomingBrandCollabsResult: Result<List<FirestoreBrandCollab>>,
    val sentBrandCollabsResult: Result<List<FirestoreBrandCollab>>,
    val publicPostsResult: Result<List<FirestorePhotoPost>> = Result.success(emptyList()),
    val creatorPostsResult: Result<List<FirestorePhotoPost>> = Result.success(emptyList()),
    val activePostCommentsResult: Result<List<FirestorePostComment>> = Result.success(emptyList()),
    val supportTicketsResult: Result<List<FirestoreSupportTicket>> = Result.success(emptyList()),
    val userPaymentVouchersResult: Result<List<FirestorePaymentVoucher>> = Result.success(emptyList())
)

data class VizmoUiState(
    val activeTab: VizmoTab = VizmoTab.HOME,
    val selectedCategory: VideoCategory = VideoCategory.ALL,
    val selectedSubscriptionFilter: SubscriptionFilter = SubscriptionFilter.ALL,
    val selectedSubscriptionChannelId: String? = null,
    val selectedCreatorProfileId: String? = null,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchSuggestions: List<String> = emptyList(),
    val isHydratingRemoteFeed: Boolean = false,
    val isLoadingMoreVideos: Boolean = false,
    val hasMoreFeedVideos: Boolean = false,
    val firestoreErrorMessage: String? = null,
    val videos: List<VideoItem> = VizmoSampleCatalog.initialVideos,
    val shorts: List<ShortItem> = VizmoSampleCatalog.initialShorts,
    val channels: List<Channel> = VizmoSampleCatalog.channels,
    val notifications: List<NotificationItem> = VizmoSampleCatalog.initialNotifications,
    val userProfile: UserProfile = VizmoSampleCatalog.userProfile,
    val payoutHistory: List<PayoutRecord> = emptyList(),
    val pendingPayoutRequests: List<PayoutRecord> = emptyList(),
    val recentRevenueLedger: List<RevenueLedgerRecord> = emptyList(),
    val subscribedChannelIds: Set<String> = VizmoSampleCatalog.initialSubscribedChannelIds,
    val likedVideoIds: Set<String> = emptySet(),
    val dislikedVideoIds: Set<String> = emptySet(),
    val watchLaterIds: Set<String> = setOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ"),
    val likedShortIds: Set<String> = emptySet(),
    val historyVideoIds: List<String> = listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE"),
    val userCategoryInterests: Map<String, Int> = emptyMap(),
    val inlinePlayingVideoId: String? = null,
    val activeVideoId: String? = null,
    val isPlayerExpanded: Boolean = false,
    val isPlayerFullscreen: Boolean = false,
    val isCreateSheetOpen: Boolean = false,
    val isCreateChannelSheetOpen: Boolean = false,
    val isEditProfileSheetOpen: Boolean = false,
    val isExploreSheetOpen: Boolean = false,
    val isMonetizationSetupSheetOpen: Boolean = false,
    val isSubmittingMonetizationSetup: Boolean = false,
    val isSubmittingPayoutRequest: Boolean = false,
    val createMode: CreateMode = CreateMode.MENU,
    val isNotificationsSheetOpen: Boolean = false,
    val optionsMenuVideoId: String? = null,
    val activeShortCommentsId: String? = null,
    val activeShortComments: List<VideoComment> = emptyList(),
    val selectedShortId: String? = null,
    val activeLiveBroadcast: ActiveLiveBroadcastSession? = null,
    val activeLiveComments: List<VideoComment> = emptyList(),
    val activeLiveCheers: List<LiveCheerEvent> = emptyList(),
    val latestLiveCheerBanner: LiveCheerEvent? = null,
    val giftPickerVideoId: String? = null,
    val activeMembershipsByCreatorId: Map<String, ChannelMembershipRecord> = emptyMap(),
    val membershipSheetChannelId: String? = null,
    val platformFundingBank: PlatformFundingBankConfig = PlatformFundingBankConfig(),
    val isLoadingPlatformFundingBank: Boolean = false,
    val userBoostRequests: List<BoostRequestRecord> = emptyList(),
    val boostTargetMedia: BoostTargetMedia? = null,
    val isSubmittingBoostRequest: Boolean = false,
    val activeCheckoutRequest: AutomatedCheckoutRequest? = null,
    val isProcessingCheckout: Boolean = false,
    val checkoutErrorMessage: String? = null,
    val latestPaymentVoucher: PaymentVoucherRecord? = null,
    val paymentVouchers: List<PaymentVoucherRecord> = emptyList(),
    val editingThumbnailTarget: ThumbnailEditTarget? = null,
    val deleteTargetMedia: DeleteMediaTarget? = null,
    val isDeletingMedia: Boolean = false,
    val isRunningUploadSafetyCheck: Boolean = false,
    val uploadSafetyStatusMessage: String? = null,
    val uploadModerationAlert: UploadModerationAlert? = null,
    val fixFlaggedMediaTarget: FixFlaggedMediaTarget? = null,
    val isSubmittingMediaCorrection: Boolean = false,
    val editVideoSeoTarget: EditVideoSeoTarget? = null,
    val isSavingVideoSeo: Boolean = false,
    val isCheckingCommentSafety: Boolean = false,
    val commentSafetyWarning: CommentSafetyWarning? = null,
    val brandCollabTargetChannelId: String? = null,
    val incomingBrandCollabs: List<BrandCollabRequest> = emptyList(),
    val sentBrandCollabs: List<BrandCollabRequest> = emptyList(),
    val isSubmittingBrandCollab: Boolean = false,
    val updatingBrandCollabId: String? = null,
    val downloadingLiveReplayIds: Set<String> = emptySet(),
    val downloadedLiveReplayIds: Set<String> = emptySet(),
    val communityPosts: List<CreatorPost> = emptyList(),
    val likedPostIds: Set<String> = emptySet(),
    val activePostCommentsId: String? = null,
    val activePostComments: List<VideoComment> = emptyList(),
    val isPublishingPost: Boolean = false,
    val postUploadProgress: Float = 0f,
    val postUploadStatusMessage: String? = null,
    val supportTickets: List<SupportTicket> = emptyList(),
    val isSupportSheetOpen: Boolean = false,
    val isSubmittingSupportTicket: Boolean = false,
    val supportUploadProgress: Float = 0f,
    val supportUploadStatusMessage: String? = null,
    val isMasterAdmin: Boolean = false,
    val isMasterPayoutSheetOpen: Boolean = false,
    val masterAdPayoutQueue: List<PayoutRecord> = emptyList(),
    val masterFanPayoutQueue: List<PayoutRecord> = emptyList(),
    val masterPendingKycRequests: List<MasterKycPendingItem> = emptyList(),
    val isMasterBatchDisbursing: Boolean = false,
    val masterApprovingKycUid: String? = null,
    val appSettings: VizmoAppSettings = VizmoAppSettings(),
    val liveUpdateState: com.example.data.VizmoLiveUpdateUiState = com.example.data.VizmoLiveUpdateUiState(),
    val isPublishingLiveUpdate: Boolean = false,
    val snackbarMessage: String? = null
) {
    val unreadNotificationsCount: Int
        get() = notifications.count { it.isUnread }

    val openSupportTicketsCount: Int
        get() = supportTickets.count { it.status != SupportTicketStatus.RESOLVED }

    val activeVideo: VideoItem?
        get() = videos.firstOrNull { it.id == activeVideoId }

    val giftPickerVideo: VideoItem?
        get() = giftPickerVideoId?.let { id -> videos.firstOrNull { it.id == id } }

    val membershipSheetChannel: Channel?
        get() = membershipSheetChannelId?.let { id -> channels.firstOrNull { it.id == id } }

    val brandCollabTargetChannel: Channel?
        get() = brandCollabTargetChannelId?.let { id -> channels.firstOrNull { it.id == id } }

    val optionsMenuVideo: VideoItem?
        get() = videos.firstOrNull { it.id == optionsMenuVideoId }

    val activeShortForComments: ShortItem?
        get() = shorts.firstOrNull { it.id == activeShortCommentsId }

    val selectedCreatorChannel: Channel?
        get() = selectedCreatorProfileId?.let { id ->
            channels.firstOrNull { it.id == id }
        }

    val selectedCreatorVideos: List<VideoItem>
        get() = selectedCreatorProfileId?.let { id ->
            val isViewingOwnChannel = userProfile.uid.isNotBlank() && id == userProfile.uid
            videos.filter { video ->
                !video.isExpiredLiveReplay() &&
                    (video.channel.id == id || video.ownerUid == id) &&
                    (isViewingOwnChannel || video.isPubliclyDiscoverable)
            }.sortedByDescending { it.createdAtMillis }
        } ?: emptyList()

    val selectedCreatorShorts: List<ShortItem>
        get() = selectedCreatorProfileId?.let { id ->
            val isViewingOwnChannel = userProfile.uid.isNotBlank() && id == userProfile.uid
            shorts.filter { shortItem ->
                (shortItem.creator.id == id || shortItem.ownerUid == id) &&
                    (isViewingOwnChannel || shortItem.isPubliclyDiscoverable)
            }.sortedByDescending { it.createdAtMillis }
        } ?: emptyList()

    val selectedCreatorTimeline: List<CreatorMediaItem>
        get() = buildCreatorTimeline(
            videos = selectedCreatorVideos,
            shorts = selectedCreatorShorts,
            formatViewsLabel = { views -> "${formatCompactCount(views.toInt())} views" }
        )

    val activePostForComments: CreatorPost?
        get() = activePostCommentsId?.let { id -> communityPosts.firstOrNull { it.id == id } }

    val filteredCommunityPosts: List<CreatorPost>
        get() {
            val tokens = VizmoSearchHelper.extractSearchTokens(searchQuery)
            return communityPosts.filter { post ->
                if (!post.isPubliclyDiscoverable) return@filter false
                if (tokens.isEmpty()) {
                    true
                } else {
                    VizmoSearchHelper.matchesQuery(
                        rawQuery = searchQuery,
                        title = post.text,
                        description = post.badgeLabel.orEmpty(),
                        keywords = post.keywords,
                        creatorName = post.creatorName,
                        creatorHandle = post.creatorHandle,
                        categoryLabel = "Community",
                        uploadCategoryLabel = if (post.isPhotoPost) "Photo Post" else "Community Post"
                    )
                }
            }.sortedByDescending { it.createdAtMillis }
        }

    val selectedCreatorPosts: List<CreatorPost>
        get() {
            val creatorId = selectedCreatorProfileId ?: return emptyList()
            val isViewingOwnChannel = userProfile.uid.isNotBlank() && creatorId == userProfile.uid
            val fromFeed = communityPosts.filter { post ->
                post.creatorId == creatorId && (isViewingOwnChannel || post.isPubliclyDiscoverable)
            }
            val fromChannel = selectedCreatorChannel?.posts.orEmpty()
            return (fromFeed + fromChannel)
                .distinctBy { it.id }
                .sortedByDescending { it.createdAtMillis }
        }

    val filteredHomeVideos: List<VideoItem>
        get() {
            val tokens = VizmoSearchHelper.extractSearchTokens(searchQuery)

            val matched = videos.filter { video ->
                if (!video.isPubliclyDiscoverable) return@filter false
                val categoryMatches = selectedCategory.matchesVideo(video)
                val queryMatches = if (tokens.isEmpty()) {
                    true
                } else {
                    VizmoSearchHelper.matchesQuery(
                        rawQuery = searchQuery,
                        title = video.title,
                        description = video.description,
                        keywords = (video.tags + video.keywords).distinct(),
                        creatorName = video.channel.name,
                        creatorHandle = video.channel.handle,
                        categoryLabel = video.category.label,
                        uploadCategoryLabel = video.uploadCategoryLabel,
                        location = video.location,
                        extraText = video.titleLowercase.ifBlank { video.youtubeVideoId }
                    )
                }
                categoryMatches && queryMatches
            }

            return if (tokens.isEmpty()) {
                VideoRankingEngine.rankHomeOrCategoryFeed(
                    matchedVideos = matched,
                    selectedCategory = selectedCategory,
                    userCategoryInterests = userCategoryInterests
                )
            } else {
                VideoRankingEngine.rankSearchResults(
                    matchedVideos = matched,
                    tokens = tokens,
                    userCategoryInterests = userCategoryInterests
                )
            }
        }

    val filteredHomeShorts: List<ShortItem>
        get() {
            val tokens = VizmoSearchHelper.extractSearchTokens(searchQuery)

            val matched = shorts.filter { shortItem ->
                if (!shortItem.isPubliclyDiscoverable) return@filter false
                val catMatches = selectedCategory.matchesShort(shortItem)
                val queryMatches = if (tokens.isEmpty()) {
                    true
                } else {
                    VizmoSearchHelper.matchesQuery(
                        rawQuery = searchQuery,
                        title = shortItem.title,
                        description = shortItem.caption,
                        keywords = (shortItem.tags + shortItem.keywords).distinct(),
                        creatorName = shortItem.creator.name,
                        creatorHandle = shortItem.creator.handle,
                        categoryLabel = VideoCategory.SHORTS.label,
                        uploadCategoryLabel = shortItem.uploadCategoryLabel,
                        location = shortItem.location,
                        extraText = shortItem.titleLowercase.ifBlank { shortItem.musicTrackName }
                    )
                }
                catMatches && queryMatches
            }
            return if (tokens.isEmpty()) {
                VideoRankingEngine.rankShortsFeed(
                    shorts = matched,
                    userCategoryInterests = userCategoryInterests
                )
            } else {
                VideoRankingEngine.rankSearchShorts(
                    matchedShorts = matched,
                    tokens = tokens,
                    userCategoryInterests = userCategoryInterests
                )
            }
        }

    val matchingSearchChannels: List<Channel>
        get() {
            val rawTrimmed = searchQuery.trim()
            if (rawTrimmed.isEmpty()) return emptyList()
            val normalizedQuery = VizmoSearchHelper.normalizeUnicode(rawTrimmed)
            val cleanQuery = normalizedQuery.removePrefix("@").trim()
            if (cleanQuery.isEmpty()) return emptyList()
            val compactQuery = cleanQuery.replace(Regex("""[\s._\-]+"""), "")
            val tokens = VizmoSearchHelper.extractSearchTokens(cleanQuery)
            val isExplicitHandleQuery = rawTrimmed.startsWith("@")

            // Combine all public channels + any creator channels discovered on videos/Shorts
            val allChannelsMap = LinkedHashMap<String, Channel>()
            channels.forEach { ch ->
                if (ch.id.isNotBlank()) allChannelsMap[ch.id] = ch
            }
            videos.forEach { v ->
                if (v.channel.id.isNotBlank() && !allChannelsMap.containsKey(v.channel.id)) {
                    allChannelsMap[v.channel.id] = v.channel
                }
            }
            shorts.forEach { s ->
                if (s.creator.id.isNotBlank() && !allChannelsMap.containsKey(s.creator.id)) {
                    allChannelsMap[s.creator.id] = s.creator
                }
            }

            return allChannelsMap.values
                .mapNotNull { channel ->
                    val normName = VizmoSearchHelper.normalizeUnicode(channel.name)
                    val normHandleWithAt = VizmoSearchHelper.normalizeUnicode(channel.handle)
                    val normHandle = normHandleWithAt.removePrefix("@").trim()
                    val compactHandle = normHandle.replace(Regex("""[\s._\-]+"""), "")
                    val compactName = normName.replace(Regex("""[\s._\-]+"""), "")
                    val normBio = VizmoSearchHelper.normalizeUnicode(channel.bio)
                    val searchable = "$normName $normHandle $normHandleWithAt $normBio"

                    val score = when {
                        normHandle == cleanQuery || (compactQuery.isNotEmpty() && compactHandle == compactQuery) -> 200
                        normName == cleanQuery || (compactQuery.isNotEmpty() && compactName == compactQuery) -> 180
                        normHandle.startsWith(cleanQuery) || (compactQuery.length >= 2 && compactHandle.startsWith(compactQuery)) -> 150
                        normName.startsWith(cleanQuery) -> 130
                        normHandle.contains(cleanQuery) || (compactQuery.length >= 2 && compactHandle.contains(compactQuery)) -> 110
                        !isExplicitHandleQuery && normName.contains(cleanQuery) -> 95
                        !isExplicitHandleQuery && tokens.isNotEmpty() && tokens.all { token -> searchable.contains(token) } -> 75
                        !isExplicitHandleQuery && compactQuery.length >= 2 && compactName.contains(compactQuery) -> 65
                        else -> 0
                    }
                    if (score > 0) channel to score else null
                }
                .sortedWith(
                    compareByDescending<Pair<Channel, Int>> { it.second }
                        .thenByDescending { it.first.subscriberCount }
                )
                .map { it.first }
                .take(10)
        }

    val relatedSearchVideos: List<VideoItem>
        get() {
            if (!isSearchActive || searchQuery.isBlank()) return emptyList()
            val tokens = VizmoSearchHelper.extractSearchTokens(searchQuery)
            if (tokens.isEmpty()) return emptyList()
            return VideoRankingEngine.findRelatedSearchVideos(
                allVideos = videos,
                directMatches = filteredHomeVideos,
                queryTokens = tokens,
                matchedChannelIds = matchingSearchChannels.map { it.id }.toSet(),
                maxResults = 8
            )
        }

    val relatedSearchShorts: List<ShortItem>
        get() {
            if (!isSearchActive || searchQuery.isBlank()) return emptyList()
            val tokens = VizmoSearchHelper.extractSearchTokens(searchQuery)
            if (tokens.isEmpty()) return emptyList()
            return VideoRankingEngine.findRelatedSearchShorts(
                allShorts = shorts,
                directMatchShorts = filteredHomeShorts,
                directMatchVideos = filteredHomeVideos,
                queryTokens = tokens,
                matchedChannelIds = matchingSearchChannels.map { it.id }.toSet(),
                maxResults = 8
            )
        }

    val liveSearchSuggestions: List<String>
        get() {
            val rawTrimmed = searchQuery.trim()
            val q = VizmoSearchHelper.normalizeUnicode(rawTrimmed)
            val cleanQ = q.removePrefix("@").trim()
            if (cleanQ.isBlank()) return searchSuggestions
            val exactTagMatches = LinkedHashSet<String>()
            val handleAndCreatorMatches = LinkedHashSet<String>()
            val titleAndKeywordMatches = LinkedHashSet<String>()

            // 1. Exact/prefix creator keyword & tag matches first (e.g. "চিকেন বিরিয়ানি", "চিকেন রোস্ট")
            videos.forEach { vid ->
                if (!vid.isPubliclyDiscoverable) return@forEach
                (vid.tags + vid.keywords).forEach { kw ->
                    val normKw = VizmoSearchHelper.normalizeUnicode(kw)
                    if (normKw.isNotBlank() && normKw != "vizmo") {
                        when {
                            normKw == cleanQ || normKw.startsWith(cleanQ) -> exactTagMatches.add(kw.trim())
                            normKw.contains(cleanQ) -> titleAndKeywordMatches.add(kw.trim())
                        }
                    }
                }
                val normTitle = VizmoSearchHelper.normalizeUnicode(vid.title)
                if (normTitle.contains(cleanQ)) {
                    titleAndKeywordMatches.add(vid.title.trim().take(42))
                }
            }

            // 2. Shorts tags, keywords & titles
            shorts.forEach { sh ->
                if (!sh.isPubliclyDiscoverable) return@forEach
                (sh.tags + sh.keywords).forEach { kw ->
                    val normKw = VizmoSearchHelper.normalizeUnicode(kw)
                    if (normKw.isNotBlank() && normKw != "vizmo" && normKw != "shorts") {
                        when {
                            normKw == cleanQ || normKw.startsWith(cleanQ) -> exactTagMatches.add(kw.trim())
                            normKw.contains(cleanQ) -> titleAndKeywordMatches.add(kw.trim())
                        }
                    }
                }
                val normTitle = VizmoSearchHelper.normalizeUnicode(sh.title)
                if (normTitle.contains(cleanQ)) {
                    titleAndKeywordMatches.add(sh.title.trim().take(42))
                }
            }

            // 3. Matching user names & @handles
            matchingSearchChannels.take(4).forEach { ch ->
                if (rawTrimmed.startsWith("@") && ch.handle.isNotBlank()) {
                    handleAndCreatorMatches.add(ch.handle)
                } else {
                    if (ch.name.isNotBlank()) handleAndCreatorMatches.add(ch.name)
                    if (ch.handle.isNotBlank()) handleAndCreatorMatches.add(ch.handle)
                }
            }

            val merged = LinkedHashSet<String>()
            exactTagMatches.forEach { merged.add(it) }
            handleAndCreatorMatches.forEach { merged.add(it) }
            titleAndKeywordMatches.forEach { merged.add(it) }
            searchSuggestions.forEach { merged.add(it) }
            return merged.take(10)
        }

    val trendingVideos: List<VideoItem>
        get() = VideoRankingEngine.rankHomeOrCategoryFeed(
            matchedVideos = videos.filter { it.isPubliclyDiscoverable },
            selectedCategory = VideoCategory.TRENDING,
            userCategoryInterests = userCategoryInterests
        )

    val testingPoolVideos: List<VideoItem>
        get() = videos.filter { it.isPubliclyDiscoverable && it.distributionTier == DistributionTier.INITIAL_TESTING_POOL }

    val subscribedChannels: List<Channel>
        get() = channels.filter { subscribedChannelIds.contains(it.id) }

    val subscriptionFeedVideos: List<VideoItem>
        get() {
            val base = videos.filter { it.isPubliclyDiscoverable && subscribedChannelIds.contains(it.channel.id) }
            val byChannel = if (selectedSubscriptionChannelId != null) {
                base.filter { it.channel.id == selectedSubscriptionChannelId }
            } else {
                base
            }
            return when (selectedSubscriptionFilter) {
                SubscriptionFilter.ALL -> byChannel
                SubscriptionFilter.TODAY -> byChannel.filter { it.isToday }
                SubscriptionFilter.CONTINUE_WATCHING -> byChannel.filter { historyVideoIds.contains(it.id) }
                SubscriptionFilter.UNWATCHED -> byChannel.filter { !historyVideoIds.contains(it.id) }
                SubscriptionFilter.LIVE -> byChannel.filter { it.isLive }
            }
        }

    val historyVideos: List<VideoItem>
        get() = historyVideoIds.mapNotNull { id -> videos.firstOrNull { it.id == id && it.isPubliclyDiscoverable } }

    val watchLaterVideos: List<VideoItem>
        get() = videos.filter { watchLaterIds.contains(it.id) && it.isPubliclyDiscoverable }

    val likedVideos: List<VideoItem>
        get() = videos.filter { likedVideoIds.contains(it.id) && it.isPubliclyDiscoverable }

    val userUploadedVideos: List<VideoItem>
        get() = videos
            .filter {
                !it.isExpiredLiveReplay() &&
                    (it.isUserUploaded || (userProfile.uid.isNotBlank() && it.ownerUid == userProfile.uid))
            }
            .sortedByDescending { it.createdAtMillis }

    val userUploadedShorts: List<ShortItem>
        get() = shorts
            .filter { it.isUserUploaded || (userProfile.uid.isNotBlank() && it.ownerUid == userProfile.uid) }
            .sortedByDescending { it.createdAtMillis }

    val userUploadedTimeline: List<CreatorMediaItem>
        get() = buildCreatorTimeline(
            videos = userUploadedVideos,
            shorts = userUploadedShorts,
            formatViewsLabel = { views -> "${formatCompactCount(views.toInt())} views" }
        )

    val flaggedOwnerMedia: List<CreatorMediaItem>
        get() = userUploadedTimeline.filter { it.isFlaggedForCorrection }

    val activeOwnerLiveReplays: List<CreatorMediaItem>
        get() = userUploadedTimeline.filter { it.isLiveReplay && !it.isLive && !it.isExpiredLiveReplay() }

    val userOwnPosts: List<CreatorPost>
        get() {
            val uid = userProfile.uid.ifBlank { "guest_creator" }
            val fromFeed = communityPosts.filter { it.creatorId == uid }
            val fromChannel = channels.firstOrNull { it.id == uid }?.posts.orEmpty()
            return (fromFeed + fromChannel)
                .distinctBy { it.id }
                .sortedByDescending { it.createdAtMillis }
        }
}

private data class TransientUiState(
    val activeTab: VizmoTab = VizmoTab.HOME,
    val selectedCategory: VideoCategory = VideoCategory.ALL,
    val selectedSubscriptionFilter: SubscriptionFilter = SubscriptionFilter.ALL,
    val selectedSubscriptionChannelId: String? = null,
    val selectedCreatorProfileId: String? = null,
    val isSearchActive: Boolean = false,
    val searchQuery: String = "",
    val searchSuggestions: List<String> = emptyList(),
    val isHydratingRemoteFeed: Boolean = false,
    val isLoadingMoreVideos: Boolean = false,
    val hasMoreFeedVideos: Boolean = false,
    val videos: List<VideoItem> = VizmoSampleCatalog.initialVideos,
    val shorts: List<ShortItem> = VizmoSampleCatalog.initialShorts,
    val channels: List<Channel> = VizmoSampleCatalog.channels,
    val notifications: List<NotificationItem> = VizmoSampleCatalog.initialNotifications,
    val inlinePlayingVideoId: String? = null,
    val activeVideoId: String? = null,
    val isPlayerExpanded: Boolean = false,
    val isPlayerFullscreen: Boolean = false,
    val isCreateSheetOpen: Boolean = false,
    val isCreateChannelSheetOpen: Boolean = false,
    val isEditProfileSheetOpen: Boolean = false,
    val isExploreSheetOpen: Boolean = false,
    val isMonetizationSetupSheetOpen: Boolean = false,
    val isSubmittingMonetizationSetup: Boolean = false,
    val isSubmittingPayoutRequest: Boolean = false,
    val createMode: CreateMode = CreateMode.MENU,
    val pendingCreateModeAfterChannel: CreateMode? = null,
    val guestProfileOverride: UserProfile? = null,
    val isNotificationsSheetOpen: Boolean = false,
    val optionsMenuVideoId: String? = null,
    val activeShortCommentsId: String? = null,
    val selectedShortId: String? = null,
    val pendingSubDeltaByChannel: Map<String, Long> = emptyMap(),
    val pendingLikesDeltaByVideo: Map<String, Int> = emptyMap(),
    val pendingDislikesDeltaByVideo: Map<String, Int> = emptyMap(),
    val likedCommentIds: Set<String> = emptySet(),
    val localPayoutHistory: List<PayoutRecord> = emptyList(),
    val localRevenueLedger: List<RevenueLedgerRecord> = emptyList(),
    val impressionsByMediaId: Map<String, Long> = emptyMap(),
    val clicksByMediaId: Map<String, Long> = emptyMap(),
    val sharesByMediaId: Map<String, Int> = emptyMap(),
    val watchDeltaByMediaId: Map<String, Long> = emptyMap(),
    val sessionImpressedIds: Set<String> = emptySet(),
    val activeLiveBroadcast: ActiveLiveBroadcastSession? = null,
    val editingThumbnailTarget: ThumbnailEditTarget? = null,
    val pendingThumbnailByMediaId: Map<String, String> = emptyMap(),
    val endedLiveDurationByVideoId: Map<String, String> = emptyMap(),
    val endedLiveExpiresAtByVideoId: Map<String, Long> = emptyMap(),
    val endedLiveVideoUrlByVideoId: Map<String, String> = emptyMap(),
    val endedLiveStoragePathByVideoId: Map<String, String> = emptyMap(),
    val localCategoryInterestsOverride: Map<String, Int>? = null,
    val localLiveCheersByVideoId: Map<String, List<LiveCheerEvent>> = emptyMap(),
    val latestLiveCheerBanner: LiveCheerEvent? = null,
    val giftPickerVideoId: String? = null,
    val localMembershipOverrides: Map<String, ChannelMembershipRecord?> = emptyMap(),
    val membershipSheetChannelId: String? = null,
    val boostTargetMedia: BoostTargetMedia? = null,
    val localFundingBankOverride: PlatformFundingBankConfig? = null,
    val isLoadingPlatformFundingBank: Boolean = false,
    val localBoostRequests: List<BoostRequestRecord> = emptyList(),
    val isSubmittingBoostRequest: Boolean = false,
    val activeCheckoutRequest: AutomatedCheckoutRequest? = null,
    val isProcessingCheckout: Boolean = false,
    val checkoutErrorMessage: String? = null,
    val latestPaymentVoucher: PaymentVoucherRecord? = null,
    val localPaymentVouchers: List<PaymentVoucherRecord> = emptyList(),
    val localBoostedExpiresAtByMediaId: Map<String, Long> = emptyMap(),
    val localVideoCommentsByVideoId: Map<String, List<VideoComment>> = emptyMap(),
    val localShortCommentsByShortId: Map<String, List<VideoComment>> = emptyMap(),
    val deletedMediaIds: Set<String> = emptySet(),
    val deleteTargetMedia: DeleteMediaTarget? = null,
    val isDeletingMedia: Boolean = false,
    val isRunningUploadSafetyCheck: Boolean = false,
    val uploadSafetyStatusMessage: String? = null,
    val uploadModerationAlert: UploadModerationAlert? = null,
    val fixFlaggedMediaTarget: FixFlaggedMediaTarget? = null,
    val isSubmittingMediaCorrection: Boolean = false,
    val editVideoSeoTarget: EditVideoSeoTarget? = null,
    val isSavingVideoSeo: Boolean = false,
    val isCheckingCommentSafety: Boolean = false,
    val commentSafetyWarning: CommentSafetyWarning? = null,
    val localStrikeCountOverride: Int? = null,
    val localAccountSuspendedOverride: Boolean? = null,
    val localMonetizationEnabledOverride: Boolean? = null,
    val localLastStrikeReason: String? = null,
    val localSuspensionReason: String? = null,
    val brandCollabTargetChannelId: String? = null,
    val localSentBrandCollabs: List<BrandCollabRequest> = emptyList(),
    val localBrandCollabStatusOverrides: Map<String, BrandCollabStatus> = emptyMap(),
    val isSubmittingBrandCollab: Boolean = false,
    val updatingBrandCollabId: String? = null,
    val downloadingLiveReplayIds: Set<String> = emptySet(),
    val downloadedLiveReplayIds: Set<String> = emptySet(),
    val localCommunityPosts: List<CreatorPost> = emptyList(),
    val deletedPostIds: Set<String> = emptySet(),
    val likedPostIds: Set<String> = emptySet(),
    val pendingLikesDeltaByPost: Map<String, Int> = emptyMap(),
    val activePostCommentsId: String? = null,
    val localPostCommentsByPostId: Map<String, List<VideoComment>> = emptyMap(),
    val isPublishingPost: Boolean = false,
    val postUploadProgress: Float = 0f,
    val postUploadStatusMessage: String? = null,
    val isSupportSheetOpen: Boolean = false,
    val isSubmittingSupportTicket: Boolean = false,
    val supportUploadProgress: Float = 0f,
    val supportUploadStatusMessage: String? = null,
    val localSupportTickets: List<SupportTicket> = emptyList(),
    val isMasterPayoutSheetOpen: Boolean = false,
    val masterAllPayoutRequests: List<FirestorePayoutRequest> = emptyList(),
    val masterPendingKycRequests: List<MasterKycPendingItem> = emptyList(),
    val isMasterBatchDisbursing: Boolean = false,
    val masterApprovingKycUid: String? = null,
    val localAppSettingsOverride: VizmoAppSettings? = null,
    val localProfileEditOverride: PendingProfileEditOverride? = null,
    val localKycSummaryOverride: CreatorPayoutKycSummary? = null,
    val deletedCommentIds: Set<String> = emptySet(),
    val liveUpdateState: com.example.data.VizmoLiveUpdateUiState = com.example.data.VizmoLiveUpdateUiState(),
    val isPublishingLiveUpdate: Boolean = false,
    val localMonetizationStatusOverride: MonetizationSetupStatus? = null,
    val snackbarMessage: String? = null
)

data class PendingProfileEditOverride(
    val name: String,
    val handle: String,
    val avatarInitials: String,
    val bio: String,
    val avatarPhotoUri: String?,
    val coverPhotoUri: String?
)

data class MasterKycPendingItem(
    val uid: String,
    val creatorName: String,
    val creatorHandle: String,
    val creatorEmail: String,
    val accountHolderName: String,
    val bankName: String,
    val maskedAccountNumber: String,
    val ifscCode: String,
    val panNumber: String,
    val addressProofType: String,
    val timeAgoLabel: String
)

class VizmoViewModel(
    private val firestoreRepository: VizmoFirestoreRepository,
    private val preferencesRepository: VizmoPreferencesRepository,
    private val currentUserId: String,
    private val currentUserEmail: String = "",
    private val currentUserPhone: String = "",
    private val appContext: Context? = null
) : ViewModel() {

    private val safetyModerationService: VizmoSafetyModerationService by lazy {
        VizmoSafetyModerationService(appContext)
    }
    private val transientState = MutableStateFlow(TransientUiState())
    private val paginatedPublicVideosFlow = MutableStateFlow<Result<List<FirestoreVideoRecord>>>(Result.success(emptyList()))
    @Volatile
    private var lastPublicVideoCursor: DocumentSnapshot? = null
    private val isFetchingFeedPage = java.util.concurrent.atomic.AtomicBoolean(false)
    private val processedExpiredStrikeIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val processedExpiredLiveReplayIds = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val isRunningLiveReplayCleanup = java.util.concurrent.atomic.AtomicBoolean(false)
    private var suggestionJob: Job? = null
    private var interestSyncJob: Job? = null
    private var cheerBannerDismissJob: Job? = null
    private val payoutReadyNotified = java.util.concurrent.atomic.AtomicBoolean(false)
    private val autoQueuedCycleKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())
    private val isMasterAdminSession: Boolean = MonetizationEngine.isMasterAdminEmail(currentUserEmail)
    @Volatile
    private var latestPayoutSettings: FirestorePayoutSettings? = null
    private var previousSyncedTopicChannels: Set<String> = emptySet()

    private fun <T> Flow<Result<T>>.withImmediateDefault(defaultValue: T): Flow<Result<T>> =
        onStart { emit(Result.success(defaultValue)) }
            .catch { error ->
                if (error is kotlinx.coroutines.CancellationException) throw error
                emit(Result.failure(error))
            }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeVideoCommentsFlow = transientState
        .map { it.activeLiveBroadcast?.videoId ?: it.activeVideoId }
        .distinctUntilChanged()
        .flatMapLatest { videoId ->
            if (videoId.isNullOrBlank() || currentUserId.isBlank()) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.observeVideoComments(videoId)
                    .withImmediateDefault(emptyList())
            }
        }
        .withImmediateDefault(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeShortCommentsFlow = transientState
        .map { it.activeShortCommentsId }
        .distinctUntilChanged()
        .flatMapLatest { shortId ->
            if (shortId.isNullOrBlank() || currentUserId.isBlank()) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.observeVideoComments(shortId)
                    .withImmediateDefault(emptyList())
            }
        }
        .withImmediateDefault(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeLiveCheersFlow = transientState
        .map { it.activeLiveBroadcast?.videoId ?: it.giftPickerVideoId ?: it.activeVideoId }
        .distinctUntilChanged()
        .flatMapLatest { videoId ->
            if (videoId.isNullOrBlank() || currentUserId.isBlank()) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.observeLiveCheersForVideo(videoId)
                    .withImmediateDefault(emptyList())
            }
        }
        .withImmediateDefault(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activePostCommentsFlow = transientState
        .map { it.activePostCommentsId }
        .distinctUntilChanged()
        .flatMapLatest { postId ->
            if (postId.isNullOrBlank() || currentUserId.isBlank()) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.observePostComments(postId)
                    .withImmediateDefault(emptyList())
            }
        }
        .withImmediateDefault(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val categoryVideosFlow = transientState
        .map { it.selectedCategory }
        .distinctUntilChanged()
        .flatMapLatest { category ->
            if (currentUserId.isBlank() || category == VideoCategory.ALL || category == VideoCategory.TRENDING || category == VideoCategory.COMMUNITY) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.observeVideosByCategory(category)
                    .withImmediateDefault(emptyList())
            }
        }
        .withImmediateDefault(emptyList())

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val realtimeSearchVideosFlow = transientState
        .map { Triple(it.isSearchActive, it.searchQuery.trim(), it.selectedCategory) }
        .distinctUntilChanged()
        .debounce(150L)
        .flatMapLatest { (searchActive, query, category) ->
            if (currentUserId.isBlank() || query.isBlank()) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.searchVideosRealtime(query, category)
                    .withImmediateDefault(emptyList())
            }
        }
        .withImmediateDefault(emptyList())

    private val firestoreBundleFlow = if (currentUserId.isBlank()) {
        flowOf(FirestoreSnapshotBundle())
    } else runCatching {
        val coreFlow = combine(
            firestoreRepository.observeCurrentUser(currentUserId).withImmediateDefault(null),
            firestoreRepository.observeUserLibrary(currentUserId).withImmediateDefault(null),
            firestoreRepository.observePublicCreators().withImmediateDefault(emptyList()),
            paginatedPublicVideosFlow,
            firestoreRepository.observeCreatorVideos(currentUserId).withImmediateDefault(emptyList())
        ) { userRes, libraryRes, creatorsRes, videosRes, creatorVideosRes ->
            FirestoreSnapshotBundle(
                userCreatorResult = userRes,
                userLibraryResult = libraryRes,
                publicCreatorsResult = creatorsRes,
                publicVideosResult = videosRes,
                creatorVideosResult = creatorVideosRes
            )
        }
        val searchAndCategoryFlow = combine(
            categoryVideosFlow,
            realtimeSearchVideosFlow
        ) { catRes, searchRes ->
            catRes to searchRes
        }
        val kycAndPayoutReqFlow = combine(
            firestoreRepository.observePayoutSettings(currentUserId).withImmediateDefault(null),
            firestoreRepository.observeMonetizationApplication(currentUserId).withImmediateDefault(null),
            firestoreRepository.observeCreatorPayoutRequests(currentUserId).withImmediateDefault(emptyList())
        ) { settingsRes, appRes, reqRes ->
            Triple(settingsRes, appRes, reqRes)
        }
        val monetizationAndNotifsFlow = combine(
            firestoreRepository.observeCreatorEarnings(currentUserId).withImmediateDefault(null),
            firestoreRepository.observeCreatorPayouts(currentUserId).withImmediateDefault(emptyList()),
            firestoreRepository.observeCreatorRevenueLedger(currentUserId).withImmediateDefault(emptyList()),
            firestoreRepository.observeUserNotifications(currentUserId).withImmediateDefault(emptyList()),
            kycAndPayoutReqFlow
        ) { earningsRes, payoutsRes, ledgerRes, notifsRes, kycTriple ->
            Pair(
                Pair(earningsRes, kycTriple),
                Triple(payoutsRes, ledgerRes, notifsRes)
            )
        }
        val brandCollabsPairFlow = combine(
            firestoreRepository.observeIncomingBrandCollabs(currentUserId).withImmediateDefault(emptyList()),
            firestoreRepository.observeSentBrandCollabs(currentUserId).withImmediateDefault(emptyList())
        ) { incomingRes, sentRes ->
            incomingRes to sentRes
        }
        val communityPostsTripleFlow = combine(
            firestoreRepository.observePublicPosts(limitCount = 40L).withImmediateDefault(emptyList()),
            firestoreRepository.observeCreatorPosts(currentUserId).withImmediateDefault(emptyList()),
            activePostCommentsFlow
        ) { publicPostsRes, creatorPostsRes, postCommentsRes ->
            Triple(publicPostsRes, creatorPostsRes, postCommentsRes)
        }
        val supportAndVouchersFlow = combine(
            firestoreRepository.observeUserSupportTickets(currentUserId).withImmediateDefault(emptyList()),
            firestoreRepository.observeUserPaymentVouchers(currentUserId).withImmediateDefault(emptyList())
        ) { supportTicketsRes, vouchersRes ->
            supportTicketsRes to vouchersRes
        }
        val brandAndCommunityFlow = combine(
            brandCollabsPairFlow,
            communityPostsTripleFlow,
            supportAndVouchersFlow
        ) { brandCollabsPair, postsTriple, supportAndVouchers ->
            Triple(brandCollabsPair, postsTriple, supportAndVouchers)
        }
        val creatorSupportFlow = combine(
            activeLiveCheersFlow,
            firestoreRepository.observeUserChannelMemberships(currentUserId).withImmediateDefault(emptyList()),
            firestoreRepository.observePlatformFundingBankConfig().withImmediateDefault(com.example.data.model.PlatformFundingBankConfig()),
            firestoreRepository.observeUserBoostRequests(currentUserId).withImmediateDefault(emptyList()),
            brandAndCommunityFlow
        ) { cheersRes, membershipsRes, fundingBankRes, boostReqsRes, brandAndPosts ->
            val brandCollabsPair = brandAndPosts.first
            val postsTriple = brandAndPosts.second
            val supportAndVouchers = brandAndPosts.third
            CreatorSupportSnapshot(
                activeLiveCheersResult = cheersRes,
                userMembershipsResult = membershipsRes,
                platformFundingBankResult = fundingBankRes,
                userBoostRequestsResult = boostReqsRes,
                incomingBrandCollabsResult = brandCollabsPair.first,
                sentBrandCollabsResult = brandCollabsPair.second,
                publicPostsResult = postsTriple.first,
                creatorPostsResult = postsTriple.second,
                activePostCommentsResult = postsTriple.third,
                supportTicketsResult = supportAndVouchers.first,
                userPaymentVouchersResult = supportAndVouchers.second
            )
        }
        val commentsPairFlow = combine(
            activeVideoCommentsFlow,
            activeShortCommentsFlow
        ) { videoCommentsRes, shortCommentsRes ->
            videoCommentsRes to shortCommentsRes
        }
        combine(
            coreFlow,
            firestoreRepository.observeAllVideoEngagement().withImmediateDefault(emptyMap()),
            firestoreRepository.observeChannelStats().withImmediateDefault(emptyMap()),
            commentsPairFlow,
            combine(
                monetizationAndNotifsFlow,
                searchAndCategoryFlow,
                creatorSupportFlow
            ) { monPair, queryPair, supportSnap ->
                Triple(monPair, queryPair, supportSnap)
            }
        ) { core, engagementRes, channelStatsRes, commentsPair, extra ->
            val earningsRes = extra.first.first.first
            val kycTriple = extra.first.first.second
            val triple = extra.first.second
            val queryPair = extra.second
            val supportSnap = extra.third
            core.copy(
                categoryVideosResult = queryPair.first,
                searchVideosResult = queryPair.second,
                videoEngagementResult = engagementRes,
                channelStatsResult = channelStatsRes,
                activeCommentsResult = commentsPair.first,
                activeShortCommentsResult = commentsPair.second,
                creatorEarningsResult = earningsRes,
                creatorPayoutsResult = triple.first,
                payoutRequestsResult = kycTriple.third,
                payoutSettingsResult = kycTriple.first,
                monetizationApplicationResult = kycTriple.second,
                revenueLedgerResult = triple.second,
                userNotificationsResult = triple.third,
                activeLiveCheersResult = supportSnap.activeLiveCheersResult,
                userMembershipsResult = supportSnap.userMembershipsResult,
                platformFundingBankResult = supportSnap.platformFundingBankResult,
                userBoostRequestsResult = supportSnap.userBoostRequestsResult,
                incomingBrandCollabsResult = supportSnap.incomingBrandCollabsResult,
                sentBrandCollabsResult = supportSnap.sentBrandCollabsResult,
                publicPostsResult = supportSnap.publicPostsResult,
                creatorPostsResult = supportSnap.creatorPostsResult,
                activePostCommentsResult = supportSnap.activePostCommentsResult,
                supportTicketsResult = supportSnap.supportTicketsResult,
                userPaymentVouchersResult = supportSnap.userPaymentVouchersResult
            )
        }.onStart {
            emit(FirestoreSnapshotBundle())
        }.catch { error ->
            if (error is kotlinx.coroutines.CancellationException) throw error
            android.util.Log.w("VizmoViewModel", "Recovered from firestoreBundleFlow error: ${error.message}")
            emit(FirestoreSnapshotBundle())
        }
    }.getOrElse { error ->
        android.util.Log.w("VizmoViewModel", "Firestore streams unavailable; using local interactive fallback: ${error.message}")
        flowOf(FirestoreSnapshotBundle())
    }

    val uiState: StateFlow<VizmoUiState> = combine(
        transientState,
        preferencesRepository.userState.onStart { emit(PersistedUserState()) },
        firestoreBundleFlow
    ) { transient: TransientUiState, persisted: PersistedUserState, remote: FirestoreSnapshotBundle ->
        val remoteCreator = remote.userCreatorResult.getOrNull()
        val remoteLibrary = remote.userLibraryResult.getOrNull()
        val remoteCategoryInterests = remoteLibrary?.normalizedCategoryInterests().orEmpty()
        val effectiveCategoryInterests = transient.localCategoryInterestsOverride ?: buildMap {
            persisted.categoryInterests.forEach { (key, value) -> put(key, value) }
            remoteCategoryInterests.forEach { (key, value) ->
                put(key, maxOf(this[key] ?: 0, value))
            }
        }.entries
            .sortedByDescending { it.value }
            .take(VideoRankingEngine.MAX_TRACKED_INTEREST_CATEGORIES)
            .associate { it.key to it.value }
        val remoteCreators = remote.publicCreatorsResult.getOrNull().orEmpty()
        val remoteEngagement = remote.videoEngagementResult.getOrNull().orEmpty()
        val remoteChannelStats = remote.channelStatsResult.getOrNull().orEmpty()
        val remoteActiveComments = remote.activeCommentsResult.getOrNull().orEmpty()
        val remoteActiveShortComments = remote.activeShortCommentsResult.getOrNull().orEmpty()
        val combinedRemoteRecords = (
            remote.searchVideosResult.getOrNull().orEmpty() +
                remote.categoryVideosResult.getOrNull().orEmpty() +
                remote.creatorVideosResult.getOrNull().orEmpty() +
                remote.publicVideosResult.getOrNull().orEmpty()
            ).distinctBy { it.id }

        val firstError = listOfNotNull(
            remote.userCreatorResult.exceptionOrNull()?.localizedMessage,
            remote.publicVideosResult.exceptionOrNull()?.localizedMessage,
            remote.creatorVideosResult.exceptionOrNull()?.localizedMessage
        ).firstOrNull { msg ->
            val lower = msg.lowercase(Locale.US)
            !lower.contains("app check") && !lower.contains("appcheck") && !lower.contains("token is invalid")
        }

        val mergedChannels = mergeChannels(
            baseChannels = transient.channels,
            remoteCreators = remoteCreators,
            currentCreator = remoteCreator,
            remoteChannelStats = remoteChannelStats,
            pendingSubDelta = transient.pendingSubDeltaByChannel
        )

        val activeCommentsTargetVideoId = transient.activeLiveBroadcast?.videoId ?: transient.activeVideoId

        val enrichedVideos = VideoRankingEngine.enrichVideos(
            videos = mergeVideos(
                baseVideos = transient.videos,
                remoteRecords = combinedRemoteRecords.filter { it.formatType != VideoFormatType.SHORTS.name },
                channels = mergedChannels,
                remoteEngagement = remoteEngagement,
                pendingLikesDelta = transient.pendingLikesDeltaByVideo,
                pendingDislikesDelta = transient.pendingDislikesDeltaByVideo,
                activeVideoId = activeCommentsTargetVideoId,
                remoteActiveComments = remoteActiveComments,
                localVideoCommentsByVideoId = transient.localVideoCommentsByVideoId,
                likedCommentIds = transient.likedCommentIds,
                pendingThumbnailByMediaId = transient.pendingThumbnailByMediaId,
                endedLiveDurationByVideoId = transient.endedLiveDurationByVideoId,
                endedLiveExpiresAtByVideoId = transient.endedLiveExpiresAtByVideoId,
                endedLiveVideoUrlByVideoId = transient.endedLiveVideoUrlByVideoId,
                endedLiveStoragePathByVideoId = transient.endedLiveStoragePathByVideoId,
                deletedMediaIds = transient.deletedMediaIds,
                deletedCommentIds = transient.deletedCommentIds
            ),
            extraImpressions = transient.impressionsByMediaId,
            extraClicks = transient.clicksByMediaId,
            extraWatchSeconds = transient.watchDeltaByMediaId,
            extraShares = transient.sharesByMediaId
        ).map { video ->
            val localBoostExpiry = transient.localBoostedExpiresAtByMediaId[video.id]
            if (localBoostExpiry != null && localBoostExpiry > video.boostExpiresAtMillis) {
                video.copy(isBoosted = true, boostExpiresAtMillis = localBoostExpiry)
            } else video
        }

        val enrichedShorts = VideoRankingEngine.rankShortsFeed(
            shorts = VideoRankingEngine.enrichShorts(
                shorts = mergeShorts(
                    baseShorts = transient.shorts,
                    remoteRecords = combinedRemoteRecords.filter { it.formatType == VideoFormatType.SHORTS.name },
                    channels = mergedChannels,
                    remoteEngagement = remoteEngagement,
                    pendingLikesDelta = transient.pendingLikesDeltaByVideo,
                    pendingThumbnailByMediaId = transient.pendingThumbnailByMediaId,
                    deletedMediaIds = transient.deletedMediaIds,
                    localShortCommentsByShortId = transient.localShortCommentsByShortId
                ).map { shortItem ->
                    val localBoostExpiry = transient.localBoostedExpiresAtByMediaId[shortItem.id]
                    if (localBoostExpiry != null && localBoostExpiry > shortItem.boostExpiresAtMillis) {
                        shortItem.copy(isBoosted = true, boostExpiresAtMillis = localBoostExpiry)
                    } else shortItem
                },
                extraImpressions = transient.impressionsByMediaId,
                extraClicks = transient.clicksByMediaId,
                extraWatchSeconds = transient.watchDeltaByMediaId,
                extraShares = transient.sharesByMediaId
            ),
            userCategoryInterests = effectiveCategoryInterests
        )

        val activeShortId = transient.activeShortCommentsId
        val localShortComments = activeShortId?.let { transient.localShortCommentsByShortId[it] }.orEmpty()
            .map { c ->
                if (transient.likedCommentIds.contains(c.id) != c.isLiked) {
                    c.copy(isLiked = transient.likedCommentIds.contains(c.id))
                } else c
            }
        val localShortCommentsById = localShortComments.associateBy { it.id }
        val mappedRemoteShortComments = if (!activeShortId.isNullOrBlank()) {
            remoteActiveShortComments.map { rc ->
                val resolvedId = rc.commentId.ifBlank { rc.id }
                val fallbackLocalMillis = localShortCommentsById[resolvedId]?.createdAtMillis
                val createdMillis = rc.createdAt?.toDate()?.time ?: fallbackLocalMillis ?: System.currentTimeMillis()
                VideoComment(
                    id = resolvedId,
                    authorName = rc.authorName.ifBlank { "Vizmo Viewer" },
                    authorInitials = rc.authorInitials.ifBlank { "VV" },
                    authorColorHex = rc.authorColorHex,
                    text = rc.text,
                    timeAgo = formatRelativeUploadTime(createdMillis),
                    likesCount = rc.likesCount.toInt(),
                    isLiked = transient.likedCommentIds.contains(resolvedId),
                    userId = rc.userId,
                    createdAtMillis = createdMillis
                )
            }
        } else {
            emptyList()
        }
        val mergedActiveShortComments = (mappedRemoteShortComments + localShortComments)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAtMillis }

        val activeLiveId = transient.activeLiveBroadcast?.videoId
        val mergedActiveLiveComments = if (!activeLiveId.isNullOrBlank()) {
            val localLiveComments = transient.localVideoCommentsByVideoId[activeLiveId].orEmpty()
            val localLiveById = localLiveComments.associateBy { it.id }
            val mappedRemoteLiveComments = remoteActiveComments
                .filter { it.videoId.isBlank() || it.videoId == activeLiveId }
                .map { rc ->
                    val resolvedId = rc.commentId.ifBlank { rc.id }
                    val fallbackLocalMillis = localLiveById[resolvedId]?.createdAtMillis
                    val createdMillis = rc.createdAt?.toDate()?.time ?: fallbackLocalMillis ?: System.currentTimeMillis()
                    VideoComment(
                        id = resolvedId,
                        authorName = rc.authorName.ifBlank { "Vizmo Viewer" },
                        authorInitials = rc.authorInitials.ifBlank { "VV" },
                        authorColorHex = rc.authorColorHex,
                        text = rc.text,
                        timeAgo = formatRelativeUploadTime(createdMillis),
                        likesCount = rc.likesCount.toInt(),
                        isLiked = transient.likedCommentIds.contains(resolvedId),
                        userId = rc.userId,
                        createdAtMillis = createdMillis
                    )
                }
            (mappedRemoteLiveComments + localLiveComments)
                .distinctBy { it.id }
                .sortedBy { it.createdAtMillis }
                .takeLast(100)
        } else {
            emptyList()
        }

        val remoteEarnings = remote.creatorEarningsResult.getOrNull()
        val remotePayoutSettings = remote.payoutSettingsResult.getOrNull()
        val remoteMonetizationApp = remote.monetizationApplicationResult.getOrNull()
        latestPayoutSettings = remotePayoutSettings

        val rawBaseActiveProfile = remoteCreator?.toUserProfile(currentUserEmail, currentUserPhone)
            ?: transient.guestProfileOverride
            ?: VizmoSampleCatalog.userProfile.copy(
                uid = currentUserId,
                name = when {
                    currentUserId.isBlank() -> "Guest Viewer"
                    currentUserPhone.isNotBlank() -> "Vizmo User ${currentUserPhone.takeLast(4)}"
                    else -> "Vizmo Viewer"
                },
                handle = if (currentUserId.isBlank()) "@guest_preview" else "@vizmo_viewer",
                avatarInitials = if (currentUserId.isBlank()) "GV" else "VV",
                email = currentUserEmail,
                phoneNumber = currentUserPhone
            )
        val baseActiveProfile = transient.localProfileEditOverride?.let { edit ->
            rawBaseActiveProfile.copy(
                name = edit.name,
                handle = edit.handle,
                avatarInitials = edit.avatarInitials,
                bio = edit.bio,
                avatarPhotoUri = edit.avatarPhotoUri,
                coverPhotoUri = edit.coverPhotoUri
            )
        } ?: rawBaseActiveProfile

        val resolvedSetupStatus = when {
            remoteMonetizationApp != null -> MonetizationSetupStatus.fromFirestoreValue(remoteMonetizationApp.status)
            remoteCreator != null && remoteCreator.monetizationSetupStatus.isNotBlank() ->
                MonetizationSetupStatus.fromFirestoreValue(remoteCreator.monetizationSetupStatus)
            remotePayoutSettings != null -> MonetizationSetupStatus.fromFirestoreValue(remotePayoutSettings.kycStatus)
            transient.localMonetizationStatusOverride != null -> transient.localMonetizationStatusOverride
            else -> baseActiveProfile.monetizationSetupStatus
        }
        val resolvedSetupCompleted = remoteCreator?.monetizationSetupCompleted == true ||
            remoteMonetizationApp != null ||
            remotePayoutSettings != null ||
            transient.localKycSummaryOverride != null ||
            resolvedSetupStatus != MonetizationSetupStatus.NOT_SUBMITTED

        val kycSummary = when {
            remotePayoutSettings != null -> CreatorPayoutKycSummary(
                accountHolderName = remotePayoutSettings.accountHolderName,
                bankName = remotePayoutSettings.bankName,
                maskedAccountNumber = MonetizationFormValidator.maskAccountNumber(remotePayoutSettings.accountNumber),
                ifscCode = remotePayoutSettings.ifscCode,
                panNumber = remotePayoutSettings.panNumber,
                streetAddress = remotePayoutSettings.streetAddress,
                cityDistrict = remotePayoutSettings.cityDistrict,
                state = remotePayoutSettings.state,
                pinCode = remotePayoutSettings.pinCode,
                contactPhone = remotePayoutSettings.contactPhone,
                fullAddress = remotePayoutSettings.fullAddress,
                addressProofType = remotePayoutSettings.addressProofType
                    ?: remoteMonetizationApp?.addressProofType.orEmpty(),
                addressProofNumber = remotePayoutSettings.addressProofNumber
                    ?: remoteMonetizationApp?.addressProofNumber.orEmpty(),
                termsAccepted = remotePayoutSettings.termsAccepted || (remoteMonetizationApp?.termsAccepted == true),
                kycStatus = resolvedSetupStatus,
                reviewNotes = remoteMonetizationApp?.reviewNotes.orEmpty()
            )
            remoteMonetizationApp != null -> CreatorPayoutKycSummary(
                accountHolderName = remoteMonetizationApp.accountHolderName,
                bankName = remoteMonetizationApp.bankName,
                maskedAccountNumber = remoteMonetizationApp.maskedAccountNumber,
                ifscCode = remoteMonetizationApp.ifscCode,
                panNumber = remoteMonetizationApp.panNumber,
                streetAddress = remoteMonetizationApp.streetAddress,
                cityDistrict = remoteMonetizationApp.cityDistrict,
                state = remoteMonetizationApp.state,
                pinCode = remoteMonetizationApp.pinCode,
                contactPhone = remoteMonetizationApp.contactPhone,
                fullAddress = remoteMonetizationApp.fullAddress,
                addressProofType = remoteMonetizationApp.addressProofType.orEmpty(),
                addressProofNumber = remoteMonetizationApp.addressProofNumber.orEmpty(),
                termsAccepted = remoteMonetizationApp.termsAccepted,
                kycStatus = resolvedSetupStatus,
                reviewNotes = remoteMonetizationApp.reviewNotes.orEmpty()
            )
            transient.localKycSummaryOverride != null -> transient.localKycSummaryOverride
            else -> baseActiveProfile.payoutKycSummary
        }

        val liveOwnChannelSubs = if (currentUserId.isNotBlank()) {
            val remoteStatSubs = remoteChannelStats[currentUserId]
            val baseSubs = remoteCreator?.subscriberCount
                ?: remoteStatSubs
                ?: baseActiveProfile.subscriberCount
            val pendingDelta = transient.pendingSubDeltaByChannel[currentUserId] ?: 0L
            (baseSubs + pendingDelta).coerceAtLeast(0L)
        } else {
            baseActiveProfile.subscriberCount
        }
        val liveOwnSubsLabel = "${formatCompactCount(liveOwnChannelSubs.toInt())} subscribers"

        val resolvedStrikeCount = maxOf(
            remoteCreator?.strikeCount ?: 0,
            transient.localStrikeCountOverride ?: 0,
            baseActiveProfile.strikeCount
        ).coerceIn(0, 10)
        val resolvedAccountSuspended = (remoteCreator?.accountSuspended == true) ||
            (transient.localAccountSuspendedOverride == true) ||
            resolvedStrikeCount >= 3
        val resolvedMonetizationEnabled = !resolvedAccountSuspended &&
            (remoteCreator?.monetizationEnabled != false) &&
            (transient.localMonetizationEnabledOverride != false)
        val resolvedSuspensionReason = remoteCreator?.suspensionReason
            ?: transient.localSuspensionReason
            ?: if (resolvedAccountSuspended) {
                "Account suspended and monetization disabled after reaching 3 policy/copyright strikes."
            } else {
                ""
            }
        val resolvedLastStrikeReason = remoteCreator?.lastStrikeReason
            ?: transient.localLastStrikeReason
            ?: ""

        val resolvedShortsMonetized = resolvedMonetizationEnabled && (
            (remoteCreator?.shortsMonetized == true && liveOwnChannelSubs >= 500L) ||
                MonetizationEngine.isShortsMonetized(
                    subscribers = liveOwnChannelSubs,
                    shortsViews = baseActiveProfile.shortsViews,
                    totalViews = baseActiveProfile.totalViews,
                    setupStatus = resolvedSetupStatus
                )
            )
        val resolvedLongMonetized = resolvedMonetizationEnabled && (
            (remoteCreator?.longFormatMonetized == true && liveOwnChannelSubs >= 500L) ||
                MonetizationEngine.isLongFormatMonetized(
                    subscribers = liveOwnChannelSubs,
                    watchHours = baseActiveProfile.watchHours
                )
            )
        val resolvedRevenueLabel = when {
            resolvedAccountSuspended || !resolvedMonetizationEnabled -> "Suspended (3/3 Strikes)"
            resolvedShortsMonetized && resolvedLongMonetized -> "Shorts + Long Active"
            resolvedShortsMonetized -> "Shorts 70/30 Active"
            resolvedLongMonetized -> "Long 65/35 Active"
            resolvedSetupStatus == MonetizationSetupStatus.PENDING -> "Setup Under Review"
            else -> "Growing"
        }

        val resolvedPayoutStatus = com.example.data.PayoutVerificationStatus.fromFirestoreValue(
            raw = remoteCreator?.payoutStatus?.takeIf { it.isNotBlank() }
                ?: remoteEarnings?.payoutStatus?.takeIf { it.isNotBlank() },
            fallbackSetup = resolvedSetupStatus
        ).firestoreValue
        val resolvedFanFundingInr = maxOf(
            baseActiveProfile.fanFundingBalanceInr,
            remoteCreator?.fanFundingBalance ?: 0.0,
            remoteEarnings?.fanFundingBalance ?: 0.0,
            MonetizationEngine.usdToInr(
                (remoteEarnings?.liveCheerEarningsUsd ?: 0.0) +
                    (remoteEarnings?.membershipEarningsUsd ?: 0.0)
            )
        )
        val resolvedFanFundingUsd = maxOf(
            baseActiveProfile.fanFundingBalanceUsd,
            remoteCreator?.fanFundingBalanceUsd ?: 0.0,
            remoteEarnings?.fanFundingBalanceUsd ?: 0.0,
            MonetizationEngine.inrToUsd(resolvedFanFundingInr)
        )
        val combinedCreatorBalanceUsd = maxOf(
            baseActiveProfile.creatorBalanceUsd,
            remoteCreator?.creatorWallet ?: 0.0,
            remoteEarnings?.balanceUsd ?: 0.0,
            remoteEarnings?.creatorWallet ?: 0.0
        )
        val explicitAdBalance = maxOf(
            baseActiveProfile.adRevenueBalanceUsd,
            remoteCreator?.adRevenueBalance ?: 0.0,
            remoteEarnings?.adRevenueBalance ?: 0.0
        )
        val resolvedAdRevenueBalanceUsd = if (explicitAdBalance > 0.0) {
            explicitAdBalance
        } else {
            (combinedCreatorBalanceUsd - resolvedFanFundingUsd).coerceAtLeast(0.0)
        }
        val resolvedTotalPaidOutInr = maxOf(
            baseActiveProfile.totalPaidOutInr,
            remoteCreator?.totalPaidOutInr ?: 0.0,
            remoteEarnings?.totalPaidOutInr ?: 0.0
        )

        val activeProfile = baseActiveProfile.copy(
            subscriberCount = liveOwnChannelSubs,
            subscriberCountLabel = liveOwnSubsLabel,
            creatorBalanceUsd = combinedCreatorBalanceUsd,
            adRevenueBalanceUsd = resolvedAdRevenueBalanceUsd,
            fanFundingBalanceInr = resolvedFanFundingInr,
            fanFundingBalanceUsd = resolvedFanFundingUsd,
            lifetimeCreatorEarningsUsd = if (remoteEarnings != null) {
                maxOf(baseActiveProfile.lifetimeCreatorEarningsUsd, remoteEarnings.lifetimeEarningsUsd)
            } else {
                baseActiveProfile.lifetimeCreatorEarningsUsd
            },
            totalPaidOutUsd = if (remoteEarnings != null) {
                maxOf(baseActiveProfile.totalPaidOutUsd, remoteEarnings.totalPaidOutUsd)
            } else {
                baseActiveProfile.totalPaidOutUsd
            },
            totalPaidOutInr = resolvedTotalPaidOutInr,
            adSenseProfileStatus = remoteEarnings?.adSenseProfileStatus?.ifBlank {
                baseActiveProfile.adSenseProfileStatus
            } ?: baseActiveProfile.adSenseProfileStatus,
            monetizationSetupCompleted = resolvedSetupCompleted,
            monetizationSetupStatus = resolvedSetupStatus,
            payoutStatus = resolvedPayoutStatus,
            payoutKycSummary = kycSummary,
            shortsMonetized = resolvedShortsMonetized,
            longFormatMonetized = resolvedLongMonetized,
            revenueGrowthLabel = resolvedRevenueLabel,
            strikeCount = resolvedStrikeCount,
            monetizationEnabled = resolvedMonetizationEnabled,
            accountSuspended = resolvedAccountSuspended,
            suspensionReason = resolvedSuspensionReason,
            lastStrikeReason = resolvedLastStrikeReason
        )

        val effectiveSubscribed = remoteLibrary?.subscribedChannelIds?.toSet() ?: persisted.subscribedChannelIds
        val effectiveLikedVideos = remoteLibrary?.likedVideoIds?.toSet() ?: persisted.likedVideoIds
        val effectiveDislikedVideos = remoteLibrary?.dislikedVideoIds?.toSet() ?: persisted.dislikedVideoIds
        val effectiveWatchLater = remoteLibrary?.watchLaterIds?.toSet() ?: persisted.watchLaterIds
        val effectiveLikedShorts = remoteLibrary?.likedShortIds?.toSet() ?: persisted.likedShortIds
        val effectiveHistory = remoteLibrary?.historyVideoIds ?: persisted.historyVideoIds

        val remotePayouts = remote.creatorPayoutsResult.getOrNull().orEmpty().map { it.toPayoutRecord() }
        val mergedPayouts = (remotePayouts + transient.localPayoutHistory)
            .distinctBy { it.id }
            .take(15)
        val remotePayoutRequests = remote.payoutRequestsResult.getOrNull().orEmpty()
            .map { it.toPayoutRecord() }
            .take(10)
        val remoteLedger = remote.revenueLedgerResult.getOrNull().orEmpty().map { it.toRevenueLedgerRecord() }
        val mergedLedger = (remoteLedger + transient.localRevenueLedger)
            .distinctBy { it.id }
            .take(20)
        val remoteNotifications = remote.userNotificationsResult.getOrNull().orEmpty().map { it.toNotificationItem() }
        val mergedNotifications = (remoteNotifications + transient.notifications)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAtMillis }

        val activeCheerStreamId = transient.activeLiveBroadcast?.videoId
            ?: transient.giftPickerVideoId
            ?: transient.activeVideoId
        val remoteCheers = remote.activeLiveCheersResult.getOrNull().orEmpty()
            .filter { activeCheerStreamId == null || it.videoId.isBlank() || it.videoId == activeCheerStreamId }
            .map { it.toLiveCheerEvent() }
        val localCheers = activeCheerStreamId?.let { transient.localLiveCheersByVideoId[it] }.orEmpty()
        val mergedActiveCheers = (localCheers + remoteCheers)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAtMillis }
            .take(50)

        val channelLookup = mergedChannels.associateBy { it.id }
        val mergedMemberships = buildMap<String, ChannelMembershipRecord> {
            persisted.channelMembershipsByCreatorId.forEach { (creatorId, tierId) ->
                val tier = ChannelMembershipTier.fromTierId(tierId) ?: return@forEach
                val ch = channelLookup[creatorId]
                val split = MonetizationEngine.computeChannelMembershipSplit(tier.monthlyPriceUsd)
                put(
                    creatorId,
                    ChannelMembershipRecord(
                        id = "${creatorId}_${currentUserId.ifBlank { "guest" }}",
                        creatorId = creatorId,
                        creatorName = ch?.name ?: "Vizmo Creator",
                        creatorHandle = ch?.handle ?: "@vizmo_creator",
                        memberUserId = currentUserId.ifBlank { "guest" },
                        memberName = activeProfile.name,
                        tier = tier,
                        monthlyPriceUsd = split.grossAmountUsd,
                        creatorSharePercent = split.creatorSharePercent,
                        platformSharePercent = split.platformSharePercent,
                        creatorShareUsd = split.creatorShareUsd,
                        platformCommissionUsd = split.platformCommissionUsd,
                        isActive = true
                    )
                )
            }
            remote.userMembershipsResult.getOrNull().orEmpty().forEach { remoteMem ->
                val record = remoteMem.toChannelMembershipRecord()
                if (record.isActive) {
                    put(record.creatorId, record)
                } else {
                    remove(record.creatorId)
                }
            }
            transient.localMembershipOverrides.forEach { (creatorId, overrideRecord) ->
                if (overrideRecord == null || !overrideRecord.isActive) {
                    remove(creatorId)
                } else {
                    put(creatorId, overrideRecord)
                }
            }
        }

        val remoteFundingBank = remote.platformFundingBankResult.getOrNull()
        val effectiveFundingBank = when {
            remoteFundingBank != null && remoteFundingBank.isConfigured -> remoteFundingBank
            transient.localFundingBankOverride != null -> transient.localFundingBankOverride
            remoteFundingBank != null -> remoteFundingBank
            else -> PlatformFundingBankConfig()
        }
        val remoteBoostRequests = remote.userBoostRequestsResult.getOrNull().orEmpty()
            .map { it.toBoostRequestRecord() }
        val mergedBoostRequests = (remoteBoostRequests + transient.localBoostRequests)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAtMillis }
            .take(40)

        val remotePaymentVouchers = remote.userPaymentVouchersResult.getOrNull().orEmpty()
            .map { it.toPaymentVoucherRecord() }
        val mergedPaymentVouchers = (transient.localPaymentVouchers + remotePaymentVouchers)
            .distinctBy { it.voucherId }
            .sortedByDescending { it.createdAtMillis }
            .take(50)

        val mergedIncomingBrandCollabs = remote.incomingBrandCollabsResult.getOrNull().orEmpty()
            .map { remoteReq ->
                val mapped = remoteReq.toBrandCollabRequest()
                val overrideStatus = transient.localBrandCollabStatusOverrides[mapped.collabId]
                if (overrideStatus != null) mapped.copy(status = overrideStatus) else mapped
            }
            .sortedByDescending { it.createdAtMillis }
            .take(50)

        val remoteSentBrandCollabs = remote.sentBrandCollabsResult.getOrNull().orEmpty()
            .map { it.toBrandCollabRequest() }
        val mergedSentBrandCollabs = (remoteSentBrandCollabs + transient.localSentBrandCollabs)
            .distinctBy { it.collabId }
            .sortedByDescending { it.createdAtMillis }
            .take(50)

        val remoteCommunityPosts = (
            remote.creatorPostsResult.getOrNull().orEmpty() +
                remote.publicPostsResult.getOrNull().orEmpty()
            )
            .distinctBy { it.postId.ifBlank { it.id } }
            .map { it.toCreatorPost(channelLookup) }
        val sampleChannelPosts = mergedChannels.flatMap { ch ->
            ch.posts.map { post ->
                if (post.creatorName.isBlank()) {
                    post.copy(
                        creatorName = ch.name,
                        creatorHandle = ch.handle,
                        creatorAvatarColorHex = ch.avatarColorHex,
                        creatorAvatarPhotoUri = ch.avatarPhotoUri
                    )
                } else {
                    post
                }
            }
        }
        val mergedCommunityPosts = (
            transient.localCommunityPosts +
                remoteCommunityPosts +
                sampleChannelPosts
            )
            .filterNot { transient.deletedPostIds.contains(it.id) }
            .distinctBy { it.id }
            .map { post ->
                val likeDelta = transient.pendingLikesDeltaByPost[post.id] ?: 0
                val localCommentsCount = transient.localPostCommentsByPostId[post.id]?.size ?: 0
                post.copy(
                    likesCount = (post.likesCount + likeDelta).coerceAtLeast(0),
                    commentsCount = maxOf(post.commentsCount, localCommentsCount)
                )
            }
            .sortedByDescending { it.createdAtMillis }

        val activePostId = transient.activePostCommentsId
        val remotePostComments = remote.activePostCommentsResult.getOrNull().orEmpty()
            .filter { activePostId == null || it.postId.isBlank() || it.postId == activePostId }
            .map { it.toVideoComment(likedCommentIds = transient.likedCommentIds) }
        val localPostComments = activePostId?.let { transient.localPostCommentsByPostId[it] }.orEmpty()
        val mergedActivePostComments = (localPostComments + remotePostComments)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAtMillis }

        VizmoUiState(
            activeTab = transient.activeTab,
            selectedCategory = transient.selectedCategory,
            selectedSubscriptionFilter = transient.selectedSubscriptionFilter,
            selectedSubscriptionChannelId = transient.selectedSubscriptionChannelId,
            selectedCreatorProfileId = transient.selectedCreatorProfileId,
            isSearchActive = transient.isSearchActive,
            searchQuery = transient.searchQuery,
            searchSuggestions = transient.searchSuggestions,
            isHydratingRemoteFeed = transient.isHydratingRemoteFeed,
            isLoadingMoreVideos = transient.isLoadingMoreVideos,
            hasMoreFeedVideos = transient.hasMoreFeedVideos,
            firestoreErrorMessage = firstError,
            videos = enrichedVideos,
            shorts = enrichedShorts,
            channels = mergedChannels,
            notifications = mergedNotifications,
            userProfile = activeProfile,
            payoutHistory = mergedPayouts,
            pendingPayoutRequests = remotePayoutRequests,
            recentRevenueLedger = mergedLedger,
            subscribedChannelIds = effectiveSubscribed,
            likedVideoIds = effectiveLikedVideos,
            dislikedVideoIds = effectiveDislikedVideos,
            watchLaterIds = effectiveWatchLater,
            likedShortIds = effectiveLikedShorts,
            historyVideoIds = effectiveHistory,
            userCategoryInterests = effectiveCategoryInterests,
            inlinePlayingVideoId = transient.inlinePlayingVideoId,
            activeVideoId = transient.activeVideoId,
            isPlayerExpanded = transient.isPlayerExpanded,
            isPlayerFullscreen = transient.isPlayerFullscreen,
            isCreateSheetOpen = transient.isCreateSheetOpen,
            isCreateChannelSheetOpen = transient.isCreateChannelSheetOpen,
            isEditProfileSheetOpen = transient.isEditProfileSheetOpen,
            isExploreSheetOpen = transient.isExploreSheetOpen,
            isMonetizationSetupSheetOpen = transient.isMonetizationSetupSheetOpen,
            isSubmittingMonetizationSetup = transient.isSubmittingMonetizationSetup,
            isSubmittingPayoutRequest = transient.isSubmittingPayoutRequest,
            createMode = transient.createMode,
            isNotificationsSheetOpen = transient.isNotificationsSheetOpen,
            optionsMenuVideoId = transient.optionsMenuVideoId,
            activeShortCommentsId = transient.activeShortCommentsId,
            activeShortComments = mergedActiveShortComments,
            selectedShortId = transient.selectedShortId,
            activeLiveBroadcast = transient.activeLiveBroadcast,
            activeLiveComments = mergedActiveLiveComments,
            activeLiveCheers = mergedActiveCheers,
            latestLiveCheerBanner = transient.latestLiveCheerBanner,
            giftPickerVideoId = transient.giftPickerVideoId,
            activeMembershipsByCreatorId = mergedMemberships,
            membershipSheetChannelId = transient.membershipSheetChannelId,
            platformFundingBank = effectiveFundingBank,
            isLoadingPlatformFundingBank = transient.isLoadingPlatformFundingBank,
            userBoostRequests = mergedBoostRequests,
            boostTargetMedia = transient.boostTargetMedia,
            isSubmittingBoostRequest = transient.isSubmittingBoostRequest,
            activeCheckoutRequest = transient.activeCheckoutRequest,
            isProcessingCheckout = transient.isProcessingCheckout,
            checkoutErrorMessage = transient.checkoutErrorMessage,
            latestPaymentVoucher = transient.latestPaymentVoucher,
            paymentVouchers = mergedPaymentVouchers,
            editingThumbnailTarget = transient.editingThumbnailTarget,
            deleteTargetMedia = transient.deleteTargetMedia,
            isDeletingMedia = transient.isDeletingMedia,
            isRunningUploadSafetyCheck = transient.isRunningUploadSafetyCheck,
            uploadSafetyStatusMessage = transient.uploadSafetyStatusMessage,
            uploadModerationAlert = transient.uploadModerationAlert,
            fixFlaggedMediaTarget = transient.fixFlaggedMediaTarget,
            isSubmittingMediaCorrection = transient.isSubmittingMediaCorrection,
            editVideoSeoTarget = transient.editVideoSeoTarget,
            isSavingVideoSeo = transient.isSavingVideoSeo,
            isCheckingCommentSafety = transient.isCheckingCommentSafety,
            commentSafetyWarning = transient.commentSafetyWarning,
            brandCollabTargetChannelId = transient.brandCollabTargetChannelId,
            incomingBrandCollabs = mergedIncomingBrandCollabs,
            sentBrandCollabs = mergedSentBrandCollabs,
            isSubmittingBrandCollab = transient.isSubmittingBrandCollab,
            updatingBrandCollabId = transient.updatingBrandCollabId,
            downloadingLiveReplayIds = transient.downloadingLiveReplayIds,
            downloadedLiveReplayIds = transient.downloadedLiveReplayIds,
            communityPosts = mergedCommunityPosts,
            likedPostIds = transient.likedPostIds,
            activePostCommentsId = transient.activePostCommentsId,
            activePostComments = mergedActivePostComments,
            isPublishingPost = transient.isPublishingPost,
            postUploadProgress = transient.postUploadProgress,
            postUploadStatusMessage = transient.postUploadStatusMessage,
            supportTickets = (
                remote.supportTicketsResult.getOrNull().orEmpty().map { it.toSupportTicket() } +
                    transient.localSupportTickets
                )
                .distinctBy { it.ticketId }
                .sortedByDescending { it.createdAtMillis },
            isSupportSheetOpen = transient.isSupportSheetOpen,
            isSubmittingSupportTicket = transient.isSubmittingSupportTicket,
            supportUploadProgress = transient.supportUploadProgress,
            supportUploadStatusMessage = transient.supportUploadStatusMessage,
            isMasterAdmin = isMasterAdminSession,
            isMasterPayoutSheetOpen = transient.isMasterPayoutSheetOpen,
            appSettings = transient.localAppSettingsOverride
                ?: remote.userLibraryResult.getOrNull()?.parsedAppSettings()
                ?: persisted.appSettings,
            masterAdPayoutQueue = transient.masterAllPayoutRequests
                .filter { com.example.data.PayoutStream.fromFirestoreValue(it.payoutStream) == com.example.data.PayoutStream.AD_REVENUE }
                .map { it.toPayoutRecord() },
            masterFanPayoutQueue = transient.masterAllPayoutRequests
                .filter { com.example.data.PayoutStream.fromFirestoreValue(it.payoutStream) == com.example.data.PayoutStream.FAN_FUNDING }
                .map { it.toPayoutRecord() },
            masterPendingKycRequests = transient.masterPendingKycRequests,
            isMasterBatchDisbursing = transient.isMasterBatchDisbursing,
            masterApprovingKycUid = transient.masterApprovingKycUid,
            liveUpdateState = transient.liveUpdateState,
            isPublishingLiveUpdate = transient.isPublishingLiveUpdate,
            snackbarMessage = transient.snackbarMessage
        )
    }.catch { error ->
        if (error is kotlinx.coroutines.CancellationException) throw error
        android.util.Log.e("VizmoViewModel", "Recovered from uiState combine error: ${error.message}", error)
        emit(
            VizmoUiState(
                userProfile = VizmoSampleCatalog.userProfile.copy(
                    uid = currentUserId,
                    email = currentUserEmail,
                    phoneNumber = currentUserPhone
                ),
                firestoreErrorMessage = error.localizedMessage ?: "Temporary cloud sync issue"
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VizmoUiState(
            userProfile = VizmoSampleCatalog.userProfile.copy(
                uid = currentUserId,
                email = currentUserEmail,
                phoneNumber = currentUserPhone
            )
        )
    )

    init {
        loadInitialPublicFeedPage()
        hydrateYouTubeMetadata()
        observeAutoPayoutThreshold()
        observeMasterAdminPayoutQueuesIfAdmin()
        observePushTopicsAndRealTimeAlerts()
        observeExpiredCorrectionWindows()
        observeExpiredLiveReplays()
        runLiveReplayAutoCleanup()
        observeLiveOtaReleaseUpdates()
    }

    /**
     * Loads ONLY the initial batch of 10 public videos/Shorts via Firestore `limit(10)`
     * to conserve Firestore document reads and network bandwidth.
     */
    private fun loadInitialPublicFeedPage() {
        if (currentUserId.isBlank()) return
        runLiveReplayAutoCleanup()
        if (!isFetchingFeedPage.compareAndSet(false, true)) return
        transientState.update { it.copy(isHydratingRemoteFeed = true) }
        viewModelScope.launch {
            try {
                val res = firestoreRepository.fetchPublicVideosPage(
                    pageSize = VizmoSearchHelper.FEED_PAGE_SIZE,
                    startAfterSnapshot = null
                )
                if (res.isSuccess) {
                    val page = res.getOrThrow()
                    lastPublicVideoCursor = page.lastVisibleSnapshot
                    paginatedPublicVideosFlow.value = Result.success(page.items)
                    transientState.update {
                        it.copy(
                            isHydratingRemoteFeed = false,
                            hasMoreFeedVideos = page.hasMore
                        )
                    }
                } else {
                    paginatedPublicVideosFlow.value = Result.failure(
                        res.exceptionOrNull() ?: IllegalStateException("Failed to load feed page")
                    )
                    transientState.update {
                        it.copy(
                            isHydratingRemoteFeed = false,
                            hasMoreFeedVideos = false
                        )
                    }
                }
            } finally {
                isFetchingFeedPage.set(false)
            }
        }
    }

    /**
     * Loads the next batch of 10 videos/Shorts using Firestore `startAfter(lastPublicVideoCursor)` + `limit(10)`
     * when the user scrolls to the bottom of Home or Shorts feeds.
     */
    fun loadNextFeedPage() {
        if (currentUserId.isBlank()) return
        runLiveReplayAutoCleanup()
        val currentState = transientState.value
        if (!currentState.hasMoreFeedVideos || currentState.isLoadingMoreVideos) return
        val cursor = lastPublicVideoCursor ?: return
        if (!isFetchingFeedPage.compareAndSet(false, true)) return

        transientState.update { it.copy(isLoadingMoreVideos = true) }
        viewModelScope.launch {
            try {
                val res = firestoreRepository.fetchPublicVideosPage(
                    pageSize = VizmoSearchHelper.FEED_PAGE_SIZE,
                    startAfterSnapshot = cursor
                )
                if (res.isSuccess) {
                    val page = res.getOrThrow()
                    if (page.lastVisibleSnapshot != null) {
                        lastPublicVideoCursor = page.lastVisibleSnapshot
                    }
                    val existingItems = paginatedPublicVideosFlow.value.getOrNull().orEmpty()
                    val combinedItems = (existingItems + page.items).distinctBy { it.id }
                    paginatedPublicVideosFlow.value = Result.success(combinedItems)
                    transientState.update {
                        it.copy(
                            isLoadingMoreVideos = false,
                            hasMoreFeedVideos = page.hasMore && page.items.isNotEmpty()
                        )
                    }
                } else {
                    transientState.update { it.copy(isLoadingMoreVideos = false) }
                }
            } finally {
                isFetchingFeedPage.set(false)
            }
        }
    }

    private fun observePushTopicsAndRealTimeAlerts() {
        viewModelScope.launch {
            if (currentUserId.isNotBlank()) {
                runCatching {
                    VizmoNotificationHelper.syncDeviceTokenWithFirestore(currentUserId, firestoreRepository)
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    android.util.Log.d("VizmoViewModel", "Device token sync skipped: ${error.message}")
                }
            }
        }
        viewModelScope.launch {
            try {
                uiState
                    .map { it.subscribedChannelIds }
                    .distinctUntilChanged()
                    .collect { subscribedIds ->
                        runCatching {
                            VizmoNotificationHelper.syncFcmSubscriptions(
                                subscribedChannelIds = subscribedIds,
                                previousSubscribedChannelIds = previousSyncedTopicChannels,
                                ownCreatorUid = currentUserId.takeIf { it.isNotBlank() }
                            )
                        }
                        previousSyncedTopicChannels = subscribedIds
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.d("VizmoViewModel", "Topic subscription observer stopped safely: ${t.message}")
            }
        }
        if (currentUserId.isNotBlank() && appContext != null) {
            viewModelScope.launch {
                try {
                    var initialLoaded = false
                    val seenIds = HashSet<String>()
                    firestoreRepository.observeUserNotifications(currentUserId).collect { result ->
                        val items = result.getOrNull() ?: return@collect
                        if (!initialLoaded) {
                            items.forEach { seenIds.add(it.notificationId) }
                            initialLoaded = true
                        } else {
                            items.filter { it.unread && seenIds.add(it.notificationId) }
                                .take(3)
                                .forEach { doc ->
                                    runCatching {
                                        val item = doc.toNotificationItem()
                                        VizmoNotificationHelper.showSystemNotification(
                                            context = appContext,
                                            notificationId = item.id,
                                            title = item.title,
                                            body = item.message,
                                            category = item.category,
                                            videoId = item.videoId,
                                            channelId = item.channelId
                                        )
                                    }
                                }
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    android.util.Log.d("VizmoViewModel", "Notification observer stopped safely: ${t.message}")
                }
            }
        }
    }

    private fun observeAutoPayoutThreshold() {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            try {
                uiState
                    .map { it.userProfile }
                    .distinctUntilChanged()
                    .collect { profile ->
                        if (profile.uid != currentUserId) return@collect
                        val adReady = MonetizationEngine.isAdRevenueThresholdReached(profile.adRevenueBalanceUsd)
                        val fanReady = MonetizationEngine.isFanFundingThresholdReached(profile.fanFundingBalanceInr)
                        if (profile.isPayoutVerified && (adReady || fanReady)) {
                            val cycleKey = MonetizationEngine.currentBillingCycleKey()
                            val triggerKey = "${profile.uid}_${cycleKey}_${adReady}_${fanReady}"
                            if (autoQueuedCycleKeys.add(triggerKey)) {
                                val queuedRes = firestoreRepository.ensureAutomatedMonthlyPayoutQueued(
                                    uid = profile.uid,
                                    creatorName = profile.name,
                                    creatorHandle = profile.handle,
                                    linkedEmail = profile.email.ifBlank { currentUserEmail },
                                    isVerified = true,
                                    adRevenueBalanceUsd = profile.adRevenueBalanceUsd,
                                    fanFundingBalanceInr = profile.fanFundingBalanceInr,
                                    payoutSettings = latestPayoutSettings,
                                    forceScheduleWindow = false
                                )
                                val queuedStreams = queuedRes.getOrNull().orEmpty()
                                if (queuedStreams.isNotEmpty() && payoutReadyNotified.compareAndSet(false, true)) {
                                    val labels = queuedStreams.joinToString(" & ") {
                                        if (it == com.example.data.PayoutStream.FAN_FUNDING) "15th Gifts/Memberships" else "5th Ad Revenue"
                                    }
                                    showMessage("Auto-payout scheduled for $labels! No manual request needed.")
                                }
                            }
                        }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.d("VizmoViewModel", "Payout threshold observer stopped safely: ${t.message}")
            }
        }
    }

    private fun observeMasterAdminPayoutQueuesIfAdmin() {
        if (!isMasterAdminSession || currentUserId.isBlank()) return
        viewModelScope.launch {
            firestoreRepository.observeMasterPayoutRequests().collect { res ->
                res.getOrNull()?.let { requests ->
                    transientState.update { it.copy(masterAllPayoutRequests = requests) }
                }
            }
        }
        viewModelScope.launch {
            firestoreRepository.observeMasterPendingKycRequests().collect { res ->
                res.getOrNull()?.let { kycList ->
                    val mapped = kycList.map { kyc ->
                        val createdMs = kyc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        MasterKycPendingItem(
                            uid = kyc.uid.ifBlank { kyc.userId },
                            creatorName = kyc.creatorName.ifBlank { "Vizmo Creator" },
                            creatorHandle = kyc.creatorHandle.ifBlank { "@vizmo" },
                            creatorEmail = kyc.creatorEmail,
                            accountHolderName = kyc.accountHolderName,
                            bankName = kyc.bankName,
                            maskedAccountNumber = kyc.maskedAccountNumber,
                            ifscCode = kyc.ifscCode,
                            panNumber = kyc.panNumber,
                            addressProofType = kyc.addressProofType.orEmpty().ifBlank { "KYC ID" },
                            timeAgoLabel = formatRelativeUploadTime(createdMs)
                        )
                    }
                    transientState.update { it.copy(masterPendingKycRequests = mapped) }
                }
            }
        }
    }

    private fun hydrateYouTubeMetadata() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // Let the first UI frame and main feed settle before firing background metadata hydration
                delay(800L)
                val currentVideos = transientState.value.videos
                val showcaseIds = setOf("ch_rising_vibe", "ch_pulse_shorts", "ch_acoustic_hall")
                val hydratedVideos = currentVideos.map { video ->
                    async {
                        if (video.channel.id in showcaseIds) return@async video
                        val ytId = video.youtubeVideoId ?: return@async video
                        val info = runCatching { YouTubeDynamicService.fetchOEmbedMetadata(ytId) }.getOrNull()
                        if (info != null && info.title.isNotBlank()) {
                            video.copy(
                                title = info.title,
                                channel = if (info.authorName.isNotBlank()) {
                                    video.channel.copy(name = info.authorName)
                                } else {
                                    video.channel
                                }
                            )
                        } else {
                            video
                        }
                    }
                }.awaitAll()

                transientState.update {
                    it.copy(
                        videos = hydratedVideos,
                        isHydratingRemoteFeed = false
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.d("VizmoViewModel", "Background YouTube metadata hydration skipped: ${t.message}")
                transientState.update { it.copy(isHydratingRemoteFeed = false) }
            }
        }
    }

    fun selectTab(tab: VizmoTab) {
        if (tab == VizmoTab.CREATE) {
            openCreateSheet(CreateMode.MENU)
            return
        }
        transientState.update {
            it.copy(
                activeTab = tab,
                selectedCreatorProfileId = null,
                selectedShortId = null,
                inlinePlayingVideoId = null,
                activeVideoId = if (tab == VizmoTab.SHORTS) null else it.activeVideoId,
                isPlayerExpanded = if (tab == VizmoTab.SHORTS) false else it.isPlayerExpanded,
                isPlayerFullscreen = false
            )
        }
        if (tab == VizmoTab.YOU || tab == VizmoTab.HOME) {
            runLiveReplayAutoCleanup()
        }
    }

    fun openShort(shortId: String) {
        transientState.update {
            it.copy(
                activeTab = VizmoTab.SHORTS,
                selectedShortId = shortId,
                selectedCreatorProfileId = null,
                inlinePlayingVideoId = null,
                activeVideoId = null,
                isPlayerExpanded = false,
                isPlayerFullscreen = false
            )
        }
    }

    fun consumeSelectedShort() {
        transientState.update { it.copy(selectedShortId = null) }
    }

    fun openCreatorChannel(channelId: String) {
        transientState.update {
            it.copy(
                selectedCreatorProfileId = channelId,
                inlinePlayingVideoId = null,
                isPlayerExpanded = false,
                isPlayerFullscreen = false
            )
        }
        runLiveReplayAutoCleanup()
    }

    fun closeCreatorChannel() {
        transientState.update {
            it.copy(selectedCreatorProfileId = null)
        }
    }

    fun selectCategory(category: VideoCategory) {
        transientState.update {
            it.copy(
                selectedCategory = category,
                inlinePlayingVideoId = null
            )
        }
        if (category != VideoCategory.ALL && category != VideoCategory.TRENDING) {
            recordCategoryInterest(
                categories = listOf(category.name),
                delta = VideoRankingEngine.InterestSignalWeight.CATEGORY_BROWSE.delta
            )
        }
    }

    private fun recordCategoryInterest(
        categories: Collection<String>,
        delta: Int
    ) {
        if (categories.isEmpty() || delta == 0) return
        val baseInterests = transientState.value.localCategoryInterestsOverride
            ?: uiState.value.userCategoryInterests
        val updated = VideoRankingEngine.applyCategoryInterestSignal(
            current = baseInterests,
            categories = categories,
            delta = delta
        )
        if (updated == baseInterests) return
        transientState.update { it.copy(localCategoryInterestsOverride = updated) }
        viewModelScope.launch {
            preferencesRepository.saveCategoryInterests(updated)
        }
        if (currentUserId.isNotBlank()) {
            interestSyncJob?.cancel()
            interestSyncJob = viewModelScope.launch {
                delay(1200L)
                firestoreRepository.saveUserCategoryInterests(
                    uid = currentUserId,
                    categoryInterests = updated
                )
            }
        }
    }

    fun selectSubscriptionFilter(filter: SubscriptionFilter) {
        transientState.update {
            it.copy(
                selectedSubscriptionFilter = filter,
                inlinePlayingVideoId = null
            )
        }
    }

    fun selectSubscriptionChannel(channelId: String?) {
        transientState.update {
            val next = if (it.selectedSubscriptionChannelId == channelId) null else channelId
            it.copy(
                selectedSubscriptionChannelId = next,
                inlinePlayingVideoId = null
            )
        }
    }

    fun toggleSearch(active: Boolean) {
        if (!active) suggestionJob?.cancel()
        transientState.update {
            it.copy(
                isSearchActive = active,
                searchQuery = if (!active) "" else it.searchQuery,
                searchSuggestions = if (!active) emptyList() else it.searchSuggestions,
                inlinePlayingVideoId = null
            )
        }
    }

    fun updateSearchQuery(query: String) {
        transientState.update { it.copy(searchQuery = query) }
        suggestionJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            transientState.update { it.copy(searchSuggestions = emptyList()) }
            return
        }

        suggestionJob = viewModelScope.launch {
            delay(220L)
            val ytId = YouTubeDynamicService.extractYouTubeId(trimmed)
            if (ytId != null) {
                fetchAndInsertYouTubeVideo(ytId)
                return@launch
            }
            val suggestions = YouTubeDynamicService.fetchSearchSuggestions(trimmed)
            transientState.update { it.copy(searchSuggestions = suggestions) }
        }
    }

    private suspend fun fetchAndInsertYouTubeVideo(ytId: String) {
        val existing = transientState.value.videos.firstOrNull { it.youtubeVideoId == ytId }
        if (existing != null) return
        val info = YouTubeDynamicService.fetchOEmbedMetadata(ytId) ?: return
        val fetchedChannel = Channel(
            id = "ch_yt_${info.authorName.hashCode()}",
            name = info.authorName.ifBlank { "YouTube Creator" },
            handle = "@${info.authorName.lowercase().replace(" ", "")}",
            subscriberCountLabel = "Live Channel",
            avatarColorHex = 0xFFFF6600,
            isVerified = true
        )
        val fetchedVideo = VideoItem(
            id = "yt_$ytId",
            youtubeVideoId = ytId,
            title = info.title.ifBlank { "YouTube Stream ($ytId)" },
            channel = fetchedChannel,
            videoUrl = "https://www.youtube.com/watch?v=$ytId",
            durationLabel = "STREAM",
            viewsCountLabel = "Live fetch",
            timeAgoLabel = "Just fetched",
            category = VideoCategory.ALL,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 240L,
            description = "Dynamically fetched YouTube stream via oEmbed & IFrame API.",
            baseLikesCount = 1200,
            subtitleBadge = "YOUTUBE",
            keywords = listOf(ytId.lowercase(), info.title.lowercase(), info.authorName.lowercase())
        )
        transientState.update { state ->
            state.copy(
                videos = listOf(fetchedVideo) + state.videos,
                snackbarMessage = "Loaded \"${fetchedVideo.title}\""
            )
        }
    }

    fun recordThumbnailImpression(mediaId: String) {
        if (mediaId.isBlank()) return
        transientState.update { state ->
            if (state.sessionImpressedIds.contains(mediaId)) {
                state
            } else {
                val updatedImpressions = state.impressionsByMediaId.toMutableMap()
                updatedImpressions[mediaId] = (updatedImpressions[mediaId] ?: 0L) + 1L
                state.copy(
                    sessionImpressedIds = state.sessionImpressedIds + mediaId,
                    impressionsByMediaId = updatedImpressions
                )
            }
        }
    }

    fun recordShare(mediaId: String, isShort: Boolean = false) {
        if (mediaId.isBlank()) return
        val snapshot = uiState.value
        val shareCategories = if (isShort) {
            snapshot.shorts.firstOrNull { it.id == mediaId }
                ?.let { VideoRankingEngine.resolveShortInterestCategories(it) }
                .orEmpty()
        } else {
            snapshot.videos.firstOrNull { it.id == mediaId }
                ?.let { VideoRankingEngine.resolveVideoInterestCategories(it) }
                .orEmpty()
        }
        if (shareCategories.isNotEmpty()) {
            recordCategoryInterest(
                categories = shareCategories,
                delta = VideoRankingEngine.InterestSignalWeight.SHARE.delta
            )
        }
        transientState.update { state ->
            val updatedShares = state.sharesByMediaId.toMutableMap()
            updatedShares[mediaId] = (updatedShares[mediaId] ?: 0) + 1
            state.copy(
                sharesByMediaId = updatedShares,
                shorts = if (isShort) {
                    state.shorts.map { item ->
                        if (item.id == mediaId) item.copy(sharesCount = item.sharesCount + 1) else item
                    }
                } else state.shorts
            )
        }
    }

    fun recordWatchProgress(videoId: String, watchedDeltaSeconds: Long) {
        if (videoId.isBlank() || watchedDeltaSeconds <= 0L) return
        val beforeVideo = uiState.value.videos.firstOrNull { it.id == videoId }
        if (beforeVideo != null) {
            val interestDelta = VideoRankingEngine.watchProgressInterestDelta(watchedDeltaSeconds)
            if (interestDelta > 0) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveVideoInterestCategories(beforeVideo),
                    delta = interestDelta
                )
            }
        }
        transientState.update { state ->
            val updatedWatch = state.watchDeltaByMediaId.toMutableMap()
            updatedWatch[videoId] = (updatedWatch[videoId] ?: 0L) + watchedDeltaSeconds
            state.copy(watchDeltaByMediaId = updatedWatch)
        }
        if (beforeVideo != null && beforeVideo.distributionTier == DistributionTier.INITIAL_TESTING_POOL) {
            val stateSnap = transientState.value
            val snapshotAfter = VideoRankingEngine.buildVideoTelemetry(
                video = beforeVideo,
                extraImpressions = stateSnap.impressionsByMediaId[videoId] ?: 0L,
                extraClicks = stateSnap.clicksByMediaId[videoId] ?: 0L,
                extraWatchSeconds = stateSnap.watchDeltaByMediaId[videoId] ?: 0L,
                extraShares = stateSnap.sharesByMediaId[videoId] ?: 0
            )
            val evalAfter = VideoRankingEngine.evaluateTelemetry(snapshotAfter)
            if (evalAfter.distributionTier == DistributionTier.ALGORITHMIC_BOOST ||
                evalAfter.distributionTier == DistributionTier.TRENDING_VIRAL
            ) {
                showMessage("\"${beforeVideo.title}\" earned ${evalAfter.distributionTier.badgeLabel} status from strong retention!")
            }
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepository.recordViewAndWatchTime(videoId, watchedDeltaSeconds)
            }
        }
    }

    fun toggleInlinePlay(videoId: String) {
        val turningOn = transientState.value.inlinePlayingVideoId != videoId
        transientState.update { state ->
            val next = if (state.inlinePlayingVideoId == videoId) null else videoId
            val updatedClicks = if (turningOn) {
                state.clicksByMediaId.toMutableMap().apply {
                    this[videoId] = (this[videoId] ?: 0L) + 1L
                }
            } else state.clicksByMediaId
            state.copy(
                inlinePlayingVideoId = next,
                activeVideoId = null,
                isPlayerExpanded = false,
                clicksByMediaId = updatedClicks
            )
        }
        if (turningOn) {
            recordVideoPlaybackMetrics(
                videoId = videoId,
                watchDeltaSeconds = 15L,
                recordAdImpression = false
            )
        }
    }

    fun playVideo(videoId: String) {
        if (videoId.isBlank()) return
        cheerBannerDismissJob?.cancel()
        transientState.update { state ->
            val updatedClicks = state.clicksByMediaId.toMutableMap().apply {
                this[videoId] = (this[videoId] ?: 0L) + 1L
            }
            state.copy(
                inlinePlayingVideoId = null,
                activeVideoId = videoId,
                isPlayerExpanded = true,
                isPlayerFullscreen = false,
                isSearchActive = false,
                selectedCreatorProfileId = null,
                isNotificationsSheetOpen = false,
                isCreateSheetOpen = false,
                isExploreSheetOpen = false,
                optionsMenuVideoId = null,
                giftPickerVideoId = null,
                membershipSheetChannelId = null,
                latestLiveCheerBanner = null,
                clicksByMediaId = updatedClicks
            )
        }
        recordVideoPlaybackMetrics(
            videoId = videoId,
            watchDeltaSeconds = 45L,
            recordAdImpression = true
        )
    }

    fun recordShortView(shortId: String) {
        viewModelScope.launch {
            val snapshotBefore = uiState.value
            val targetShortBefore = snapshotBefore.shorts.firstOrNull { it.id == shortId }
            if (targetShortBefore != null) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveShortInterestCategories(targetShortBefore),
                    delta = VideoRankingEngine.InterestSignalWeight.SHORT_VIEW.delta
                )
            }
            val nextShortViewsAfter = (targetShortBefore?.viewCount ?: 0L) + 1L
            val creatorChannelBefore = targetShortBefore?.creator
            val creatorMonetizedAfter = creatorChannelBefore?.let { ch ->
                MonetizationEngine.isShortsMonetized(ch.subscriberCount, ch.shortsViews + 1L)
            } ?: false

            var unlockedShortsSnackbar: String? = null
            transientState.update { state ->
                val targetShort = state.shorts.firstOrNull { it.id == shortId }
                val ownerId = targetShort?.creator?.id
                var newlyUnlockedShorts = false

                val updatedChannels = if (ownerId != null) {
                    state.channels.map { ch ->
                        if (ch.id == ownerId) {
                            val nextShortsViews = ch.shortsViews + 1L
                            val wasMonetized = MonetizationEngine.isShortsMonetized(ch.subscriberCount, ch.shortsViews)
                            val nowMonetized = MonetizationEngine.isShortsMonetized(ch.subscriberCount, nextShortsViews)
                            if (!wasMonetized && nowMonetized) newlyUnlockedShorts = true
                            ch.copy(
                                totalViews = ch.totalViews + 1L,
                                shortsViews = nextShortsViews,
                                shortsMonetized = nowMonetized
                            )
                        } else {
                            ch
                        }
                    }
                } else {
                    state.channels
                }

                val channelMap = updatedChannels.associateBy { it.id }
                val grossUsd = MonetizationEngine.evaluateAdImpressionGrossUsd(VideoFormatType.SHORTS, isInterstitial = false)
                val localSplit = MonetizationEngine.resolveRevenueSplitForStatus(
                    isFormatMonetized = creatorMonetizedAfter,
                    formatType = VideoFormatType.SHORTS,
                    viewCount = nextShortViewsAfter,
                    grossRevenueUsd = grossUsd
                )
                val updatedLedger = if (ownerId == snapshotBefore.userProfile.uid &&
                    localSplit.beneficiary != RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD
                ) {
                    val entry = RevenueLedgerRecord(
                        id = "local_rev_${System.currentTimeMillis()}",
                        videoId = shortId,
                        formatType = VideoFormatType.SHORTS,
                        beneficiary = localSplit.beneficiary.name,
                        creatorSharePercent = localSplit.creatorSharePercent,
                        platformSharePercent = localSplit.platformSharePercent,
                        grossRevenueUsd = localSplit.grossRevenueUsd,
                        creatorRevenueUsd = localSplit.creatorRevenueUsd,
                        platformRevenueUsd = localSplit.platformRevenueUsd,
                        adUnitType = "BANNER",
                        timeAgoLabel = "Just now"
                    )
                    (listOf(entry) + state.localRevenueLedger).take(20)
                } else {
                    state.localRevenueLedger
                }

                var updatedLocalPayouts = state.localPayoutHistory
                val updatedGuest = state.guestProfileOverride?.let { gp ->
                    if (gp.uid == ownerId) {
                        val nextShortsViews = gp.shortsViews + 1L
                        val nextTotal = gp.totalViews + 1L
                        val nowShorts = MonetizationEngine.isShortsMonetized(gp.subscriberCount, nextShortsViews)
                        var nextBalance = MonetizationEngine.roundMicroUsd(gp.creatorBalanceUsd + localSplit.creatorRevenueUsd)
                        val nextLifetime = MonetizationEngine.roundMicroUsd(gp.lifetimeCreatorEarningsUsd + localSplit.creatorRevenueUsd)
                        var nextPaidOut = gp.totalPaidOutUsd
                        var adStatus = if (nowShorts || gp.longFormatMonetized) "ACTIVE_REVENUE_SPLIT" else "PLATFORM_ADMOB_PRE_ELIGIBILITY"
                        if (MonetizationEngine.isPayoutThresholdReached(nextBalance)) {
                            updatedLocalPayouts = listOf(
                                PayoutRecord(
                                    id = "local_payout_${System.currentTimeMillis()}",
                                    amountUsd = nextBalance,
                                    linkedEmail = gp.email,
                                    timeAgoLabel = "Just now"
                                )
                            ) + updatedLocalPayouts
                            nextPaidOut = MonetizationEngine.roundMicroUsd(nextPaidOut + nextBalance)
                            nextBalance = 0.0
                            adStatus = "AUTO_PAYOUT_COMPLETED"
                        }
                        gp.copy(
                            totalViews = nextTotal,
                            totalViewsLabel = formatCompactCount(nextTotal.toInt()),
                            shortsViews = nextShortsViews,
                            shortsMonetized = nowShorts,
                            creatorBalanceUsd = nextBalance,
                            lifetimeCreatorEarningsUsd = nextLifetime,
                            totalPaidOutUsd = nextPaidOut,
                            adSenseProfileStatus = adStatus
                        )
                    } else gp
                }

                if (newlyUnlockedShorts && ownerId == uiState.value.userProfile.uid) {
                    unlockedShortsSnackbar = "Shorts Monetization (70/30 split) enabled! Creator earnings active now."
                }

                state.copy(
                    channels = updatedChannels,
                    guestProfileOverride = updatedGuest,
                    localRevenueLedger = updatedLedger,
                    localPayoutHistory = updatedLocalPayouts,
                    videos = state.videos.map { v ->
                        val refreshed = channelMap[v.channel.id]
                        if (refreshed != null) v.copy(channel = refreshed) else v
                    },
                    shorts = state.shorts.map { item ->
                        val nextCreator = channelMap[item.creator.id] ?: item.creator
                        if (item.id == shortId) {
                            item.copy(viewCount = item.viewCount + 1L, creator = nextCreator)
                        } else {
                            item.copy(creator = nextCreator)
                        }
                    },
                    snackbarMessage = unlockedShortsSnackbar ?: state.snackbarMessage
                )
            }
            if (currentUserId.isNotBlank()) {
                val targetOwnerUid = targetShortBefore?.ownerUid?.ifBlank { targetShortBefore.creator.id }
                    ?: targetShortBefore?.creator?.id.orEmpty()
                firestoreRepository.recordMonetizedPlaybackEvent(
                    videoId = shortId,
                    creatorId = targetOwnerUid,
                    viewerUid = currentUserId,
                    formatType = VideoFormatType.SHORTS,
                    watchDeltaSeconds = 15L,
                    viewCountAfterIncrement = nextShortViewsAfter,
                    fallbackIsFormatMonetized = creatorMonetizedAfter,
                    isInterstitialAd = false,
                    surface = VizmoAdSurface.SHORTS_VERTICAL_FEED
                )
                if (targetOwnerUid == currentUserId) {
                    if (nextShortViewsAfter in listOf(100L, 1_000L, 10_000L, 100_000L)) {
                        dispatchMilestoneAlert(
                            recipientUid = targetOwnerUid,
                            milestoneKey = "short_views_${shortId}_${nextShortViewsAfter}",
                            title = "Milestone: ${formatCompactCount(nextShortViewsAfter.toInt())} Short Views!",
                            message = "\"${targetShortBefore?.title ?: "Your Short"}\" just reached ${formatCompactCount(nextShortViewsAfter.toInt())} views.",
                            videoId = shortId,
                            channelId = targetOwnerUid
                        )
                    }
                    if (unlockedShortsSnackbar != null) {
                        dispatchMilestoneAlert(
                            recipientUid = targetOwnerUid,
                            milestoneKey = "shorts_monetized",
                            title = "Shorts Monetization Unlocked!",
                            message = "500+ subscribers & 100K Shorts views reached — 70/30 creator split is now active.",
                            videoId = shortId,
                            channelId = targetOwnerUid
                        )
                    }
                }
            }
        }
    }

    private fun recordVideoPlaybackMetrics(
        videoId: String,
        watchDeltaSeconds: Long,
        recordAdImpression: Boolean
    ) {
        viewModelScope.launch {
            val snapshot = uiState.value
            val isHistoryPaused = snapshot.appSettings.pauseWatchHistory
            if (!isHistoryPaused) {
                preferencesRepository.recordWatchHistory(videoId)
            }
            val updatedHistory = if (isHistoryPaused) {
                snapshot.historyVideoIds
            } else {
                (listOf(videoId) + snapshot.historyVideoIds.filter { it != videoId }).take(20)
            }
            val watchHoursDelta = watchDeltaSeconds.toDouble() / 3600.0
            val targetVideoBefore = snapshot.videos.firstOrNull { it.id == videoId }
            if (targetVideoBefore != null) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveVideoInterestCategories(targetVideoBefore),
                    delta = VideoRankingEngine.InterestSignalWeight.VIDEO_PLAY.delta
                )
            }
            val nextVideoViewsAfter = (targetVideoBefore?.viewCount ?: 0L) + 1L
            val formatBefore = targetVideoBefore?.formatType ?: VideoFormatType.LONG_FORMAT
            val creatorMonetizedAfter = targetVideoBefore?.channel?.let { ch ->
                if (formatBefore == VideoFormatType.SHORTS) {
                    MonetizationEngine.isShortsMonetized(ch.subscriberCount, ch.shortsViews + 1L)
                } else {
                    MonetizationEngine.isLongFormatMonetized(ch.subscriberCount, ch.watchHours + watchHoursDelta)
                }
            } ?: false

            transientState.update { state ->
                val targetVideo = state.videos.firstOrNull { it.id == videoId }
                val ownerId = targetVideo?.channel?.id
                var newlyUnlockedLong = false

                val updatedChannels = if (ownerId != null) {
                    state.channels.map { ch ->
                        if (ch.id == ownerId) {
                            val nextHours = ch.watchHours + watchHoursDelta
                            val wasMonetized = MonetizationEngine.isLongFormatMonetized(ch.subscriberCount, ch.watchHours)
                            val nowMonetized = MonetizationEngine.isLongFormatMonetized(ch.subscriberCount, nextHours)
                            if (!wasMonetized && nowMonetized) newlyUnlockedLong = true
                            ch.copy(
                                totalViews = ch.totalViews + 1L,
                                watchHours = nextHours,
                                longFormatMonetized = nowMonetized
                            )
                        } else {
                            ch
                        }
                    }
                } else {
                    state.channels
                }

                val channelMap = updatedChannels.associateBy { it.id }
                val grossUsd = MonetizationEngine.evaluateAdImpressionGrossUsd(formatBefore, isInterstitial = false)
                val localSplit = MonetizationEngine.resolveRevenueSplitForStatus(
                    isFormatMonetized = creatorMonetizedAfter,
                    formatType = formatBefore,
                    viewCount = nextVideoViewsAfter,
                    grossRevenueUsd = grossUsd
                )
                val updatedLedger = if (recordAdImpression &&
                    ownerId == snapshot.userProfile.uid &&
                    localSplit.beneficiary != RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD
                ) {
                    val entry = RevenueLedgerRecord(
                        id = "local_rev_${System.currentTimeMillis()}",
                        videoId = videoId,
                        formatType = formatBefore,
                        beneficiary = localSplit.beneficiary.name,
                        creatorSharePercent = localSplit.creatorSharePercent,
                        platformSharePercent = localSplit.platformSharePercent,
                        grossRevenueUsd = localSplit.grossRevenueUsd,
                        creatorRevenueUsd = localSplit.creatorRevenueUsd,
                        platformRevenueUsd = localSplit.platformRevenueUsd,
                        adUnitType = "BANNER",
                        adFormatLabel = VizmoAdFormat.IN_PLAYER_BANNER.displayLabel,
                        timeAgoLabel = "Just now"
                    )
                    (listOf(entry) + state.localRevenueLedger).take(20)
                } else {
                    state.localRevenueLedger
                }

                var updatedLocalPayouts = state.localPayoutHistory
                val updatedGuest = state.guestProfileOverride?.let { gp ->
                    if (gp.uid == ownerId) {
                        val nextHours = gp.watchHours + watchHoursDelta
                        val nextTotal = gp.totalViews + 1L
                        val nowLong = MonetizationEngine.isLongFormatMonetized(gp.subscriberCount, nextHours)
                        val nf = NumberFormat.getNumberInstance(Locale.US)
                        val earnedDelta = if (recordAdImpression) localSplit.creatorRevenueUsd else 0.0
                        var nextBalance = MonetizationEngine.roundMicroUsd(gp.creatorBalanceUsd + earnedDelta)
                        val nextLifetime = MonetizationEngine.roundMicroUsd(gp.lifetimeCreatorEarningsUsd + earnedDelta)
                        var nextPaidOut = gp.totalPaidOutUsd
                        var adStatus = if (gp.shortsMonetized || nowLong) "ACTIVE_REVENUE_SPLIT" else "PLATFORM_ADMOB_PRE_ELIGIBILITY"
                        if (recordAdImpression && MonetizationEngine.isPayoutThresholdReached(nextBalance)) {
                            updatedLocalPayouts = listOf(
                                PayoutRecord(
                                    id = "local_payout_${System.currentTimeMillis()}",
                                    amountUsd = nextBalance,
                                    linkedEmail = gp.email,
                                    timeAgoLabel = "Just now"
                                )
                            ) + updatedLocalPayouts
                            nextPaidOut = MonetizationEngine.roundMicroUsd(nextPaidOut + nextBalance)
                            nextBalance = 0.0
                            adStatus = "AUTO_PAYOUT_COMPLETED"
                        }
                        gp.copy(
                            totalViews = nextTotal,
                            totalViewsLabel = formatCompactCount(nextTotal.toInt()),
                            watchHours = nextHours,
                            watchHoursLabel = "${nf.format(nextHours.toLong())} hrs",
                            longFormatMonetized = nowLong,
                            creatorBalanceUsd = nextBalance,
                            lifetimeCreatorEarningsUsd = nextLifetime,
                            totalPaidOutUsd = nextPaidOut,
                            adSenseProfileStatus = adStatus
                        )
                    } else gp
                }

                val activationMsg = if (newlyUnlockedLong && ownerId == snapshot.userProfile.uid) {
                    "Long-Format Monetization (65/35 split) enabled! Creator earnings active now."
                } else {
                    state.snackbarMessage
                }

                state.copy(
                    channels = updatedChannels,
                    guestProfileOverride = updatedGuest,
                    localRevenueLedger = updatedLedger,
                    localPayoutHistory = updatedLocalPayouts,
                    videos = state.videos.map { vid ->
                        val nextChannel = channelMap[vid.channel.id] ?: vid.channel
                        if (vid.id == videoId) {
                            val nextViews = vid.viewCount + 1L
                            vid.copy(
                                channel = nextChannel,
                                viewCount = nextViews,
                                watchSeconds = vid.watchSeconds + watchDeltaSeconds,
                                viewsCountLabel = if (vid.isLive) vid.viewsCountLabel else "${formatCompactCount(nextViews.toInt())} views"
                            )
                        } else {
                            vid.copy(channel = nextChannel)
                        }
                    },
                    shorts = state.shorts.map { item ->
                        val nextCreator = channelMap[item.creator.id] ?: item.creator
                        item.copy(creator = nextCreator)
                    },
                    snackbarMessage = activationMsg
                )
            }
            if (currentUserId.isNotBlank()) {
                syncLibraryToFirestore(historyOverride = updatedHistory)
                val targetOwnerUid = targetVideoBefore?.ownerUid?.ifBlank { targetVideoBefore.channel.id }
                    ?: targetVideoBefore?.channel?.id.orEmpty()
                if (recordAdImpression) {
                    firestoreRepository.recordMonetizedPlaybackEvent(
                        videoId = videoId,
                        creatorId = targetOwnerUid,
                        viewerUid = currentUserId,
                        formatType = formatBefore,
                        watchDeltaSeconds = watchDeltaSeconds,
                        viewCountAfterIncrement = nextVideoViewsAfter,
                        fallbackIsFormatMonetized = creatorMonetizedAfter,
                        isInterstitialAd = false,
                        adFormat = VizmoAdFormat.IN_PLAYER_BANNER,
                        surface = if (formatBefore == VideoFormatType.SHORTS) {
                            VizmoAdSurface.SHORTS_VERTICAL_FEED
                        } else {
                            VizmoAdSurface.LONG_FORMAT_PLAYER
                        }
                    )
                } else {
                    firestoreRepository.recordViewAndWatchTime(videoId, watchDeltaSeconds)
                }
                if (targetOwnerUid == currentUserId &&
                    nextVideoViewsAfter in listOf(100L, 1_000L, 10_000L, 100_000L)
                ) {
                    dispatchMilestoneAlert(
                        recipientUid = targetOwnerUid,
                        milestoneKey = "video_views_${videoId}_${nextVideoViewsAfter}",
                        title = "Milestone: ${formatCompactCount(nextVideoViewsAfter.toInt())} Video Views!",
                        message = "\"${targetVideoBefore?.title ?: "Your video"}\" crossed ${formatCompactCount(nextVideoViewsAfter.toInt())} views.",
                        videoId = videoId,
                        channelId = targetOwnerUid
                    )
                }
            }
        }
    }

    fun recordAdImpressionEvent(
        videoId: String,
        creator: Channel,
        formatType: VideoFormatType,
        viewCount: Long,
        surface: VizmoAdSurface,
        adFormat: VizmoAdFormat
    ) {
        if (!MonetizationEngine.isAdSurfaceAllowed(surface)) return
        viewModelScope.launch {
            val viewerUid = currentUserId.ifBlank { uiState.value.userProfile.uid }
            // Anti-tampering: creators cannot farm ad impressions on their own videos.
            if (viewerUid.isNotBlank() && viewerUid == creator.id) return@launch

            val isFormatEligible = MonetizationEngine.isFormatMonetized(creator, formatType)
            val grossUsd = MonetizationEngine.evaluateAdImpressionGrossUsd(
                formatType = formatType,
                adFormat = adFormat
            )
            val split = MonetizationEngine.resolveRevenueSplitForStatus(
                isFormatMonetized = isFormatEligible,
                formatType = formatType,
                viewCount = viewCount,
                grossRevenueUsd = grossUsd
            )
            if (split.beneficiary == RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD) return@launch

            val adCheck = com.example.data.VizmoSecurityGuard.validateAdImpressionEvent(
                viewerUserId = viewerUid.ifBlank { "guest_viewer" },
                creatorId = creator.id,
                videoId = videoId,
                formatType = formatType.name,
                beneficiary = split.beneficiary.name,
                grossRevenueUsd = split.grossRevenueUsd,
                creatorRevenueUsd = split.creatorRevenueUsd,
                platformRevenueUsd = split.platformRevenueUsd,
                impressionsCount = 1
            )
            if (adCheck is com.example.data.VizmoSecurityGuard.ValidationResult.Rejected) return@launch

            val snapshot = uiState.value
            transientState.update { state ->
                val updatedLedger = if (creator.id == snapshot.userProfile.uid) {
                    val entry = RevenueLedgerRecord(
                        id = "local_ad_${System.currentTimeMillis()}",
                        videoId = videoId,
                        formatType = formatType,
                        beneficiary = split.beneficiary.name,
                        creatorSharePercent = split.creatorSharePercent,
                        platformSharePercent = split.platformSharePercent,
                        grossRevenueUsd = split.grossRevenueUsd,
                        creatorRevenueUsd = split.creatorRevenueUsd,
                        platformRevenueUsd = split.platformRevenueUsd,
                        adUnitType = adFormat.firestoreAdUnitType,
                        adFormatLabel = adFormat.displayLabel,
                        timeAgoLabel = "Just now"
                    )
                    (listOf(entry) + state.localRevenueLedger).take(20)
                } else {
                    state.localRevenueLedger
                }
                var updatedLocalPayouts = state.localPayoutHistory
                val updatedGuest = state.guestProfileOverride?.let { gp ->
                    if (gp.uid == creator.id) {
                        var nextBalance = MonetizationEngine.roundMicroUsd(gp.creatorBalanceUsd + split.creatorRevenueUsd)
                        val nextLifetime = MonetizationEngine.roundMicroUsd(gp.lifetimeCreatorEarningsUsd + split.creatorRevenueUsd)
                        var nextPaidOut = gp.totalPaidOutUsd
                        var adStatus = if (gp.shortsMonetized || gp.longFormatMonetized) {
                            "ACTIVE_REVENUE_SPLIT"
                        } else {
                            "PLATFORM_ADMOB_PRE_ELIGIBILITY"
                        }
                        if (MonetizationEngine.isPayoutThresholdReached(nextBalance)) {
                            updatedLocalPayouts = listOf(
                                PayoutRecord(
                                    id = "local_payout_${System.currentTimeMillis()}",
                                    amountUsd = nextBalance,
                                    linkedEmail = gp.email,
                                    timeAgoLabel = "Just now"
                                )
                            ) + updatedLocalPayouts
                            nextPaidOut = MonetizationEngine.roundMicroUsd(nextPaidOut + nextBalance)
                            nextBalance = 0.0
                            adStatus = "AUTO_PAYOUT_COMPLETED"
                        }
                        gp.copy(
                            creatorBalanceUsd = nextBalance,
                            lifetimeCreatorEarningsUsd = nextLifetime,
                            totalPaidOutUsd = nextPaidOut,
                            adSenseProfileStatus = adStatus
                        )
                    } else gp
                }
                state.copy(
                    guestProfileOverride = updatedGuest,
                    localRevenueLedger = updatedLedger,
                    localPayoutHistory = updatedLocalPayouts
                )
            }

            if (currentUserId.isNotBlank()) {
                firestoreRepository.recordMonetizedPlaybackEvent(
                    videoId = videoId,
                    creatorId = creator.id,
                    viewerUid = currentUserId,
                    formatType = formatType,
                    watchDeltaSeconds = 0L,
                    viewCountAfterIncrement = viewCount,
                    fallbackIsFormatMonetized = isFormatEligible,
                    isInterstitialAd = adFormat != VizmoAdFormat.IN_PLAYER_BANNER,
                    adFormat = adFormat,
                    surface = surface
                )
            }
        }
    }

    fun minimizePlayer() {
        transientState.update {
            it.copy(isPlayerExpanded = false, isPlayerFullscreen = false)
        }
    }

    fun expandPlayer() {
        transientState.update { it.copy(isPlayerExpanded = true, inlinePlayingVideoId = null) }
    }

    fun toggleFullscreen() {
        transientState.update { it.copy(isPlayerFullscreen = !it.isPlayerFullscreen) }
    }

    fun closePlayer() {
        transientState.update {
            it.copy(
                activeVideoId = null,
                isPlayerExpanded = false,
                isPlayerFullscreen = false
            )
        }
    }

    fun toggleSubscribe(channelId: String) {
        viewModelScope.launch {
            val snapshot = uiState.value
            if (currentUserId.isNotBlank() && channelId == currentUserId) {
                showMessage("You cannot subscribe to your own channel.")
                return@launch
            }
            val before = snapshot.subscribedChannelIds
            val willSubscribe = !before.contains(channelId)
            val nextSet = if (willSubscribe) before + channelId else before - channelId
            val delta = if (willSubscribe) 1L else -1L
            val targetChannel = snapshot.channels.firstOrNull { it.id == channelId }
            val fallbackBaseSubs = targetChannel?.subscriberCount ?: 0L

            if (currentUserId.isBlank()) {
                applyLocalSubscriptionDelta(channelId, delta)
            } else {
                transientState.update { state ->
                    val updatedPending = state.pendingSubDeltaByChannel.toMutableMap()
                    updatedPending[channelId] = (updatedPending[channelId] ?: 0L) + delta
                    state.copy(pendingSubDeltaByChannel = updatedPending)
                }
            }

            preferencesRepository.toggleSubscribe(channelId)

            if (currentUserId.isNotBlank()) {
                syncLibraryToFirestore(subscribedOverride = nextSet)
                firestoreRepository.syncFollowerLink(
                    creatorId = channelId,
                    followerUid = currentUserId,
                    followerName = snapshot.userProfile.name,
                    isSubscribed = willSubscribe
                )
                val syncResult = firestoreRepository.toggleChannelSubscriptionStats(
                    channelId = channelId,
                    fallbackBaseSubscribers = fallbackBaseSubs,
                    increment = willSubscribe
                )
                if (syncResult.isFailure) {
                    applyLocalSubscriptionDelta(channelId, delta)
                }
                transientState.update { state ->
                    val updatedPending = state.pendingSubDeltaByChannel.toMutableMap()
                    val remaining = (updatedPending[channelId] ?: 0L) - delta
                    if (remaining == 0L) updatedPending.remove(channelId) else updatedPending[channelId] = remaining
                    state.copy(pendingSubDeltaByChannel = updatedPending)
                }
                if (willSubscribe && channelId != currentUserId && !channelId.startsWith("ch_")) {
                    val notifId = "sub_${channelId}_${currentUserId}_${System.currentTimeMillis() / 1000L}"
                    firestoreRepository.createNotificationIfAbsent(
                        recipientUid = channelId,
                        notification = FirestoreUserNotification(
                            notificationId = notifId,
                            recipientUserId = channelId,
                            actorUserId = currentUserId,
                            actorName = snapshot.userProfile.name,
                            actorColorHex = 0xFFFF6600,
                            type = "SUBSCRIBER",
                            title = "${snapshot.userProfile.name} subscribed to your channel",
                            message = "New follower joined your community on Vizmo.",
                            channelId = currentUserId,
                            unread = true
                        )
                    )
                }
                if (willSubscribe && targetChannel != null) {
                    val projectedSubs = syncResult.getOrNull() ?: (targetChannel.subscriberCount + 1L)
                    if (projectedSubs == 100L || projectedSubs == MonetizationEngine.MIN_SUBSCRIBERS_ELIGIBLE) {
                        val recipient = channelId.takeIf { !it.startsWith("ch_") }
                        if (recipient != null) {
                            val title = if (projectedSubs >= MonetizationEngine.MIN_SUBSCRIBERS_ELIGIBLE) {
                                "Milestone: 500 Subscribers Reached!"
                            } else {
                                "Milestone: 100 Subscribers!"
                            }
                            dispatchMilestoneAlert(
                                recipientUid = recipient,
                                milestoneKey = "subs_$projectedSubs",
                                title = title,
                                message = "Your channel ${targetChannel.name} just crossed $projectedSubs subscribers on Vizmo.",
                                channelId = recipient
                            )
                        }
                    }
                }
            }
            val labelName = targetChannel?.name ?: "channel"
            showMessage(
                if (willSubscribe) "Subscribed to $labelName" else "Unsubscribed from $labelName"
            )
        }
    }

    private fun applyLocalSubscriptionDelta(channelId: String, delta: Long) {
        transientState.update { state ->
            val updatedChannels = state.channels.map { ch ->
                if (ch.id == channelId) {
                    val nextSubs = (ch.subscriberCount + delta).coerceAtLeast(0L)
                    ch.copy(
                        subscriberCount = nextSubs,
                        subscriberCountLabel = "${formatCompactCount(nextSubs.toInt())} subscribers",
                        shortsMonetized = MonetizationEngine.isShortsMonetized(nextSubs, ch.shortsViews),
                        longFormatMonetized = MonetizationEngine.isLongFormatMonetized(nextSubs, ch.watchHours)
                    )
                } else {
                    ch
                }
            }
            val channelMap = updatedChannels.associateBy { it.id }
            state.copy(
                channels = updatedChannels,
                videos = state.videos.map { vid ->
                    val refreshed = channelMap[vid.channel.id]
                    if (refreshed != null) vid.copy(channel = refreshed) else vid
                },
                shorts = state.shorts.map { item ->
                    val refreshed = channelMap[item.creator.id]
                    if (refreshed != null) item.copy(creator = refreshed) else item
                }
            )
        }
    }

    fun toggleLikeVideo(videoId: String) {
        viewModelScope.launch {
            val snapshot = uiState.value
            val likes = snapshot.likedVideoIds.toMutableSet()
            val dislikes = snapshot.dislikedVideoIds.toMutableSet()
            val wasLiked = likes.contains(videoId)
            val wasDisliked = dislikes.contains(videoId)

            val likesDelta: Int
            val dislikesDelta: Int
            if (wasLiked) {
                likes.remove(videoId)
                likesDelta = -1
                dislikesDelta = 0
            } else {
                likes.add(videoId)
                likesDelta = 1
                dislikesDelta = if (wasDisliked) {
                    dislikes.remove(videoId)
                    -1
                } else 0
            }

            val videoBefore = snapshot.videos.firstOrNull { it.id == videoId }
            if (likesDelta > 0 && videoBefore != null) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveVideoInterestCategories(videoBefore),
                    delta = VideoRankingEngine.InterestSignalWeight.LIKE.delta
                )
            }
            val initialLikes = (videoBefore?.baseLikesCount ?: 0).toLong()
            val initialDislikes = (videoBefore?.dislikesCount ?: 0).toLong()
            val initialComments = (videoBefore?.comments?.size ?: 0).toLong()

            if (currentUserId.isBlank()) {
                applyLocalVideoReactionDelta(videoId, likesDelta, dislikesDelta)
            } else {
                transientState.update { state ->
                    val nextLikesPending = state.pendingLikesDeltaByVideo.toMutableMap()
                    val nextDislikesPending = state.pendingDislikesDeltaByVideo.toMutableMap()
                    nextLikesPending[videoId] = (nextLikesPending[videoId] ?: 0) + likesDelta
                    nextDislikesPending[videoId] = (nextDislikesPending[videoId] ?: 0) + dislikesDelta
                    state.copy(
                        pendingLikesDeltaByVideo = nextLikesPending,
                        pendingDislikesDeltaByVideo = nextDislikesPending
                    )
                }
            }

            preferencesRepository.toggleLikeVideo(videoId)

            if (currentUserId.isNotBlank()) {
                syncLibraryToFirestore(likedOverride = likes, dislikedOverride = dislikes)
                val syncResult = firestoreRepository.syncVideoReaction(
                    videoId = videoId,
                    initialLikes = initialLikes,
                    initialDislikes = initialDislikes,
                    initialComments = initialComments,
                    likesDelta = likesDelta.toLong(),
                    dislikesDelta = dislikesDelta.toLong()
                )
                if (syncResult.isSuccess) {
                    delay(250L)
                } else {
                    applyLocalVideoReactionDelta(videoId, likesDelta, dislikesDelta)
                }
                if (likesDelta > 0 && videoBefore != null) {
                    val targetOwner = videoBefore.ownerUid.ifBlank { videoBefore.channel.id }
                    if (targetOwner.isNotBlank() &&
                        targetOwner != "guest_creator" &&
                        !targetOwner.startsWith("ch_") &&
                        targetOwner != currentUserId
                    ) {
                        val uniqueStamp = System.currentTimeMillis() / 1000L
                        firestoreRepository.createNotificationIfAbsent(
                            recipientUid = targetOwner,
                            notification = FirestoreUserNotification(
                                notificationId = "like_${videoId}_${currentUserId}_${uniqueStamp}",
                                recipientUserId = targetOwner,
                                actorUserId = currentUserId,
                                actorName = snapshot.userProfile.name,
                                actorColorHex = 0xFFFF6600,
                                type = "LIKE",
                                title = "${snapshot.userProfile.name} liked your video",
                                message = videoBefore.title,
                                videoId = videoId,
                                channelId = targetOwner,
                                unread = true
                            )
                        )
                    }
                    val projectedLikes = initialLikes + 1L
                    if (projectedLikes in setOf(10L, 100L, 1000L)) {
                        val milestoneRecipient = targetOwner.takeIf { it.isNotBlank() && !it.startsWith("ch_") && it != "guest_creator" }
                        if (milestoneRecipient != null) {
                            dispatchMilestoneAlert(
                                recipientUid = milestoneRecipient,
                                milestoneKey = "likes_${videoId}_$projectedLikes",
                                title = "Milestone: $projectedLikes Likes!",
                                message = "\"${videoBefore.title}\" reached $projectedLikes likes.",
                                videoId = videoId,
                                channelId = milestoneRecipient
                            )
                        }
                    }
                }
                transientState.update { state ->
                    val nextLikesPending = state.pendingLikesDeltaByVideo.toMutableMap()
                    val nextDislikesPending = state.pendingDislikesDeltaByVideo.toMutableMap()
                    val remLikes = (nextLikesPending[videoId] ?: 0) - likesDelta
                    val remDislikes = (nextDislikesPending[videoId] ?: 0) - dislikesDelta
                    if (remLikes == 0) nextLikesPending.remove(videoId) else nextLikesPending[videoId] = remLikes
                    if (remDislikes == 0) nextDislikesPending.remove(videoId) else nextDislikesPending[videoId] = remDislikes
                    state.copy(
                        pendingLikesDeltaByVideo = nextLikesPending,
                        pendingDislikesDeltaByVideo = nextDislikesPending
                    )
                }
            }
        }
    }

    fun toggleDislikeVideo(videoId: String) {
        viewModelScope.launch {
            val snapshot = uiState.value
            val likes = snapshot.likedVideoIds.toMutableSet()
            val dislikes = snapshot.dislikedVideoIds.toMutableSet()
            val wasLiked = likes.contains(videoId)
            val wasDisliked = dislikes.contains(videoId)

            val likesDelta: Int
            val dislikesDelta: Int
            if (wasDisliked) {
                dislikes.remove(videoId)
                dislikesDelta = -1
                likesDelta = 0
            } else {
                dislikes.add(videoId)
                dislikesDelta = 1
                likesDelta = if (wasLiked) {
                    likes.remove(videoId)
                    -1
                } else 0
            }

            val videoBefore = snapshot.videos.firstOrNull { it.id == videoId }
            if (dislikesDelta > 0 && videoBefore != null) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveVideoInterestCategories(videoBefore),
                    delta = VideoRankingEngine.InterestSignalWeight.DISLIKE.delta
                )
            }
            val initialLikes = (videoBefore?.baseLikesCount ?: 0).toLong()
            val initialDislikes = (videoBefore?.dislikesCount ?: 0).toLong()
            val initialComments = (videoBefore?.comments?.size ?: 0).toLong()

            if (currentUserId.isBlank()) {
                applyLocalVideoReactionDelta(videoId, likesDelta, dislikesDelta)
            } else {
                transientState.update { state ->
                    val nextLikesPending = state.pendingLikesDeltaByVideo.toMutableMap()
                    val nextDislikesPending = state.pendingDislikesDeltaByVideo.toMutableMap()
                    nextLikesPending[videoId] = (nextLikesPending[videoId] ?: 0) + likesDelta
                    nextDislikesPending[videoId] = (nextDislikesPending[videoId] ?: 0) + dislikesDelta
                    state.copy(
                        pendingLikesDeltaByVideo = nextLikesPending,
                        pendingDislikesDeltaByVideo = nextDislikesPending
                    )
                }
            }

            preferencesRepository.toggleDislikeVideo(videoId)

            if (currentUserId.isNotBlank()) {
                syncLibraryToFirestore(likedOverride = likes, dislikedOverride = dislikes)
                val syncResult = firestoreRepository.syncVideoReaction(
                    videoId = videoId,
                    initialLikes = initialLikes,
                    initialDislikes = initialDislikes,
                    initialComments = initialComments,
                    likesDelta = likesDelta.toLong(),
                    dislikesDelta = dislikesDelta.toLong()
                )
                if (syncResult.isSuccess) {
                    delay(250L)
                } else {
                    applyLocalVideoReactionDelta(videoId, likesDelta, dislikesDelta)
                }
                transientState.update { state ->
                    val nextLikesPending = state.pendingLikesDeltaByVideo.toMutableMap()
                    val nextDislikesPending = state.pendingDislikesDeltaByVideo.toMutableMap()
                    val remLikes = (nextLikesPending[videoId] ?: 0) - likesDelta
                    val remDislikes = (nextDislikesPending[videoId] ?: 0) - dislikesDelta
                    if (remLikes == 0) nextLikesPending.remove(videoId) else nextLikesPending[videoId] = remLikes
                    if (remDislikes == 0) nextDislikesPending.remove(videoId) else nextDislikesPending[videoId] = remDislikes
                    state.copy(
                        pendingLikesDeltaByVideo = nextLikesPending,
                        pendingDislikesDeltaByVideo = nextDislikesPending
                    )
                }
            }
        }
    }

    private fun applyLocalVideoReactionDelta(videoId: String, likesDelta: Int, dislikesDelta: Int) {
        transientState.update { state ->
            state.copy(
                videos = state.videos.map { video ->
                    if (video.id == videoId) {
                        video.copy(
                            baseLikesCount = (video.baseLikesCount + likesDelta).coerceAtLeast(0),
                            dislikesCount = (video.dislikesCount + dislikesDelta).coerceAtLeast(0)
                        )
                    } else {
                        video
                    }
                }
            )
        }
    }

    fun toggleWatchLater(videoId: String) {
        val snapshot = uiState.value
        val current = snapshot.watchLaterIds
        val alreadySaved = current.contains(videoId)
        val next = if (alreadySaved) current - videoId else current + videoId
        if (!alreadySaved) {
            snapshot.videos.firstOrNull { it.id == videoId }?.let { targetVideo ->
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveVideoInterestCategories(targetVideo),
                    delta = VideoRankingEngine.InterestSignalWeight.WATCH_LATER.delta
                )
            }
        }
        viewModelScope.launch {
            preferencesRepository.toggleWatchLater(videoId)
            if (currentUserId.isNotBlank()) {
                syncLibraryToFirestore(watchLaterOverride = next)
            }
        }
        showMessage(if (alreadySaved) "Removed from Watch Later" else "Saved to Watch Later")
    }

    fun toggleLikeShort(shortId: String) {
        viewModelScope.launch {
            val snapshot = uiState.value
            val current = snapshot.likedShortIds
            val willLike = !current.contains(shortId)
            val next = if (willLike) current + shortId else current - shortId
            val delta = if (willLike) 1 else -1
            val shortBefore = snapshot.shorts.firstOrNull { it.id == shortId }
            if (willLike && shortBefore != null) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveShortInterestCategories(shortBefore),
                    delta = VideoRankingEngine.InterestSignalWeight.LIKE.delta
                )
            }

            if (currentUserId.isBlank()) {
                transientState.update { state ->
                    state.copy(
                        shorts = state.shorts.map { item ->
                            if (item.id == shortId) {
                                item.copy(baseLikesCount = (item.baseLikesCount + delta).coerceAtLeast(0))
                            } else item
                        }
                    )
                }
            } else {
                transientState.update { state ->
                    val updated = state.pendingLikesDeltaByVideo.toMutableMap()
                    updated[shortId] = (updated[shortId] ?: 0) + delta
                    state.copy(pendingLikesDeltaByVideo = updated)
                }
            }

            preferencesRepository.toggleLikeShort(shortId)
            if (currentUserId.isNotBlank()) {
                syncLibraryToFirestore(likedShortOverride = next)
                val syncResult = firestoreRepository.syncVideoReaction(
                    videoId = shortId,
                    initialLikes = (shortBefore?.baseLikesCount ?: 0).toLong(),
                    initialDislikes = 0L,
                    initialComments = (shortBefore?.commentsCount ?: 0).toLong(),
                    likesDelta = delta.toLong(),
                    dislikesDelta = 0L
                )
                if (syncResult.isSuccess) delay(250L)
                if (willLike && shortBefore != null) {
                    val targetOwner = shortBefore.ownerUid.ifBlank { shortBefore.creator.id }
                    if (targetOwner.isNotBlank() &&
                        targetOwner != "guest_creator" &&
                        !targetOwner.startsWith("ch_") &&
                        targetOwner != currentUserId
                    ) {
                        val uniqueStamp = System.currentTimeMillis() / 1000L
                        firestoreRepository.createNotificationIfAbsent(
                            recipientUid = targetOwner,
                            notification = FirestoreUserNotification(
                                notificationId = "slike_${shortId}_${currentUserId}_${uniqueStamp}",
                                recipientUserId = targetOwner,
                                actorUserId = currentUserId,
                                actorName = snapshot.userProfile.name,
                                actorColorHex = 0xFFFF6600,
                                type = "LIKE",
                                title = "${snapshot.userProfile.name} liked your Short",
                                message = shortBefore.title,
                                videoId = shortId,
                                channelId = targetOwner,
                                unread = true
                            )
                        )
                    }
                }
                transientState.update { state ->
                    val updated = state.pendingLikesDeltaByVideo.toMutableMap()
                    val rem = (updated[shortId] ?: 0) - delta
                    if (rem == 0) updated.remove(shortId) else updated[shortId] = rem
                    state.copy(pendingLikesDeltaByVideo = updated)
                }
            }
        }
    }

    private suspend fun syncLibraryToFirestore(
        subscribedOverride: Set<String>? = null,
        likedOverride: Set<String>? = null,
        dislikedOverride: Set<String>? = null,
        watchLaterOverride: Set<String>? = null,
        likedShortOverride: Set<String>? = null,
        historyOverride: List<String>? = null,
        categoryInterestsOverride: Map<String, Int>? = null
    ) {
        val snapshot = uiState.value
        firestoreRepository.saveUserLibraryState(
            uid = currentUserId,
            subscribedChannelIds = (subscribedOverride ?: snapshot.subscribedChannelIds).toList(),
            likedVideoIds = (likedOverride ?: snapshot.likedVideoIds).toList(),
            dislikedVideoIds = (dislikedOverride ?: snapshot.dislikedVideoIds).toList(),
            watchLaterIds = (watchLaterOverride ?: snapshot.watchLaterIds).toList(),
            likedShortIds = (likedShortOverride ?: snapshot.likedShortIds).toList(),
            historyVideoIds = historyOverride ?: snapshot.historyVideoIds,
            categoryInterests = categoryInterestsOverride ?: snapshot.userCategoryInterests
        )
    }

    fun dismissUploadModerationAlert() {
        transientState.update { it.copy(uploadModerationAlert = null) }
    }

    fun dismissCommentSafetyWarning() {
        transientState.update { it.copy(commentSafetyWarning = null) }
    }

    fun discardBlockedCommentFromWarning() {
        val warning = transientState.value.commentSafetyWarning
        transientState.update { it.copy(commentSafetyWarning = null) }
        val flagId = warning?.flagId
        if (!flagId.isNullOrBlank() && currentUserId.isNotBlank()) {
            viewModelScope.launch {
                runCatching {
                    firestoreRepository.updateFlaggedCommentUserAction(
                        flagId = flagId,
                        userActionStatus = "DISCARDED"
                    )
                }
            }
        }
        showMessage("Blocked comment discarded — no strike applied to your profile.")
    }

    fun resubmitEditedCommentFromWarning(editedCommentText: String) {
        val warning = transientState.value.commentSafetyWarning ?: return
        val trimmed = editedCommentText.trim().take(1000)
        if (trimmed.isEmpty()) {
            showMessage("Please write a respectful comment before resubmitting.")
            return
        }
        transientState.update { it.copy(commentSafetyWarning = null) }
        val flagId = warning.flagId
        if (!flagId.isNullOrBlank() && currentUserId.isNotBlank()) {
            viewModelScope.launch {
                runCatching {
                    firestoreRepository.updateFlaggedCommentUserAction(
                        flagId = flagId,
                        userActionStatus = "EDITED_RESUBMITTED"
                    )
                }
            }
        }
        if (warning.isShort) {
            addShortComment(warning.mediaId, trimmed)
        } else {
            addComment(warning.mediaId, trimmed)
        }
    }

    fun openFixFlaggedMediaSheet(mediaId: String, isShort: Boolean) {
        val snapshot = uiState.value
        val target = if (isShort) {
            val s = snapshot.shorts.firstOrNull { it.id == mediaId } ?: return
            FixFlaggedMediaTarget(
                mediaId = s.id,
                isShort = true,
                title = s.title,
                description = s.caption,
                tags = if (s.tags.isNotEmpty()) s.tags else s.keywords.filterNot { it.equals("vizmo", true) }.take(12),
                moderationReason = s.moderationReason?.takeIf { it.isNotBlank() }
                    ?: "Copyright or community safety flag detected during AI review.",
                violationCategory = s.violationCategory?.takeIf { it.isNotBlank() } ?: "COPYRIGHT",
                correctionDeadlineAtMillis = s.correctionDeadlineAtMillis,
                strikeLocked = s.strikeLocked,
                audioMutedTrimmed = s.audioMutedTrimmed
            )
        } else {
            val v = snapshot.videos.firstOrNull { it.id == mediaId } ?: return
            FixFlaggedMediaTarget(
                mediaId = v.id,
                isShort = false,
                title = v.title,
                description = v.description,
                tags = if (v.tags.isNotEmpty()) v.tags else v.keywords.filterNot { it.equals("vizmo", true) }.take(12),
                moderationReason = v.moderationReason?.takeIf { it.isNotBlank() }
                    ?: "Copyright or community safety flag detected during AI review.",
                violationCategory = v.violationCategory?.takeIf { it.isNotBlank() } ?: "COPYRIGHT",
                correctionDeadlineAtMillis = v.correctionDeadlineAtMillis,
                strikeLocked = v.strikeLocked,
                audioMutedTrimmed = v.audioMutedTrimmed
            )
        }
        transientState.update {
            it.copy(
                uploadModerationAlert = null,
                fixFlaggedMediaTarget = target
            )
        }
    }

    fun openFixFlaggedMediaSheet(item: CreatorMediaItem) {
        openFixFlaggedMediaSheet(mediaId = item.rawMediaId, isShort = item.isShort)
    }

    fun dismissFixFlaggedMediaSheet() {
        transientState.update {
            it.copy(
                fixFlaggedMediaTarget = null,
                isSubmittingMediaCorrection = false
            )
        }
    }

    fun deleteFlaggedMediaCleanly(mediaId: String, isShort: Boolean) {
        transientState.update {
            it.copy(
                fixFlaggedMediaTarget = null,
                uploadModerationAlert = null,
                isSubmittingMediaCorrection = false
            )
        }
        viewModelScope.launch {
            if (currentUserId.isNotBlank() && mediaId.isNotBlank()) {
                runCatching {
                    firestoreRepository.deleteUserVideo(videoId = mediaId, ownerUid = currentUserId)
                }
            }
            transientState.update { state ->
                state.copy(
                    deletedMediaIds = state.deletedMediaIds + mediaId,
                    videos = state.videos.filterNot { it.id == mediaId },
                    shorts = state.shorts.filterNot { it.id == mediaId },
                    activeVideoId = if (state.activeVideoId == mediaId) null else state.activeVideoId,
                    selectedShortId = if (state.selectedShortId == mediaId) null else state.selectedShortId
                )
            }
            showMessage("Flagged video deleted cleanly within correction window — 0 strikes applied.")
        }
    }

    fun submitFlaggedMediaCorrection(
        mediaId: String,
        isShort: Boolean,
        updatedTitle: String,
        updatedDescription: String,
        updatedTags: List<String>,
        replacementVideoUri: Uri?,
        replacementFileName: String?,
        muteOrTrimAudio: Boolean,
        appealNote: String
    ) {
        val snapshot = uiState.value
        val profile = snapshot.userProfile
        val creatorId = currentUserId.ifBlank { "guest_creator" }
        val cleanTitle = updatedTitle.trim().take(200).ifBlank { "Untitled Vizmo Video" }
        val cleanDesc = updatedDescription.trim().take(2000)
        val cleanAppeal = appealNote.trim().take(500).takeIf { it.isNotBlank() }
        val cleanTags = VizmoSearchHelper.sanitizeTagsWithinCharLimit(
            rawTags = updatedTags,
            maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
            normalizeForStorage = true,
            isDisallowed = ::containsExternalLink
        )

        transientState.update { it.copy(isSubmittingMediaCorrection = true) }

        viewModelScope.launch {
            val replacementUriStr = replacementVideoUri?.toString()
            val fingerprint = if (!replacementUriStr.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    VizmoSearchHelper.computeVideoFingerprint(
                        context = appContext,
                        videoUriString = replacementUriStr,
                        displayName = replacementFileName
                    )
                }
            } else {
                VizmoSearchHelper.VideoFingerprintResult()
            }

            val otherCreatorCatalog = VizmoSearchHelper.collectOtherCreatorCatalogForCopyrightCheck(
                uploadingCreatorUid = creatorId,
                videos = snapshot.videos.filterNot { it.id == mediaId },
                shorts = snapshot.shorts.filterNot { it.id == mediaId }
            )
            val remoteCrossMatch = if (currentUserId.isNotBlank() && !replacementUriStr.isNullOrBlank()) {
                firestoreRepository.findCrossCreatorCopyrightMatch(
                    uploaderUid = creatorId,
                    videoHash = fingerprint.videoHash,
                    contentFingerprint = fingerprint.contentFingerprint
                )
            } else null

            val combinedOtherHashes = buildSet {
                addAll(otherCreatorCatalog.videoHashes)
                remoteCrossMatch?.videoHash?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
            val combinedOtherFingerprints = buildSet {
                addAll(otherCreatorCatalog.contentFingerprints)
                remoteCrossMatch?.contentFingerprint?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }

            val existingVideo = snapshot.videos.firstOrNull { it.id == mediaId }
            val existingShort = snapshot.shorts.firstOrNull { it.id == mediaId }
            val categoryLabel = existingVideo?.uploadCategoryLabel ?: existingShort?.uploadCategoryLabel ?: "Original"
            val feedCategoryLabel = existingVideo?.category?.label ?: VideoCategory.SHORTS.label
            val existingLocation = existingVideo?.location ?: existingShort?.location
            val existingThumb = existingVideo?.thumbnailUri ?: existingShort?.coverUri
            val candidateFileName = replacementFileName?.trim()?.take(160)?.takeIf { it.isNotBlank() }
                ?: if (muteOrTrimAudio) "cleaned_original_audio.mp4" else existingVideo?.originalFileName ?: existingShort?.originalFileName

            val verifyRequest = UploadModerationRequest(
                title = cleanTitle,
                description = cleanDesc,
                categoryLabel = categoryLabel,
                tags = cleanTags,
                originalFileName = candidateFileName,
                isShort = isShort,
                thumbnailUri = existingThumb,
                uploaderUserId = creatorId,
                videoHash = fingerprint.videoHash,
                contentFingerprint = fingerprint.contentFingerprint,
                mediaMetadataHints = fingerprint.metadataHints,
                existingCatalogTitles = otherCreatorCatalog.titles,
                existingFileNames = otherCreatorCatalog.fileNames,
                existingOtherCreatorHashes = combinedOtherHashes,
                existingOtherCreatorFingerprints = combinedOtherFingerprints,
                audioMutedOrTrimmed = muteOrTrimAudio,
                correctionAppealNote = cleanAppeal
            )

            val verdict = safetyModerationService.moderateUpload(verifyRequest)
            when (verdict) {
                is UploadModerationResult.Blocked -> {
                    transientState.update { it.copy(isSubmittingMediaCorrection = false) }
                    showMessage("Still flagged: ${verdict.reason}")
                }
                is UploadModerationResult.Approved, is UploadModerationResult.Error -> {
                    val indexed = VizmoSearchHelper.buildKeywordsAndSearchableText(
                        rawTags = cleanTags,
                        title = cleanTitle,
                        description = cleanDesc,
                        categoryLabel = categoryLabel,
                        feedCategoryLabel = feedCategoryLabel,
                        location = existingLocation,
                        isShorts = isShort,
                        creatorName = profile.name,
                        creatorHandle = profile.handle,
                        isDisallowedUrl = ::containsExternalLink
                    )
                    val titleLower = VizmoSearchHelper.normalizeUnicode(cleanTitle).take(200)
                    if (currentUserId.isNotBlank()) {
                        firestoreRepository.restoreClearedVideoToPublic(
                            videoId = mediaId,
                            title = cleanTitle,
                            description = cleanDesc,
                            tags = cleanTags,
                            keywords = indexed.keywords,
                            searchableText = indexed.searchableText,
                            titleLowercase = titleLower,
                            replacementVideoUrl = replacementUriStr,
                            replacementFileName = candidateFileName,
                            replacementVideoHash = fingerprint.videoHash,
                            replacementContentFingerprint = fingerprint.contentFingerprint,
                            appealNote = cleanAppeal,
                            audioMutedTrimmed = muteOrTrimAudio
                        )
                    }
                    transientState.update { state ->
                        state.copy(
                            isSubmittingMediaCorrection = false,
                            fixFlaggedMediaTarget = null,
                            videos = state.videos.map { v ->
                                if (v.id == mediaId) {
                                    v.copy(
                                        title = cleanTitle,
                                        titleLowercase = titleLower,
                                        description = cleanDesc,
                                        tags = cleanTags,
                                        keywords = indexed.keywords,
                                        videoUrl = replacementUriStr ?: v.videoUrl,
                                        fallbackStreamUrl = replacementUriStr ?: v.fallbackStreamUrl,
                                        originalFileName = candidateFileName ?: v.originalFileName,
                                        videoHash = fingerprint.videoHash ?: v.videoHash,
                                        contentFingerprint = fingerprint.contentFingerprint ?: v.contentFingerprint,
                                        status = "public",
                                        isPublic = true,
                                        moderationStatus = "CLEAN",
                                        moderationReason = null,
                                        violationCategory = null,
                                        correctionDeadlineAtMillis = 0L,
                                        strikeLocked = false,
                                        appealNote = cleanAppeal,
                                        audioMutedTrimmed = muteOrTrimAudio
                                    )
                                } else v
                            },
                            shorts = state.shorts.map { s ->
                                if (s.id == mediaId) {
                                    s.copy(
                                        title = cleanTitle,
                                        titleLowercase = titleLower,
                                        caption = cleanDesc,
                                        tags = cleanTags,
                                        keywords = indexed.keywords,
                                        videoUrl = replacementUriStr ?: s.videoUrl,
                                        fallbackStreamUrl = replacementUriStr ?: s.fallbackStreamUrl,
                                        originalFileName = candidateFileName ?: s.originalFileName,
                                        videoHash = fingerprint.videoHash ?: s.videoHash,
                                        contentFingerprint = fingerprint.contentFingerprint ?: s.contentFingerprint,
                                        status = "public",
                                        isPublic = true,
                                        moderationStatus = "CLEAN",
                                        moderationReason = null,
                                        violationCategory = null,
                                        correctionDeadlineAtMillis = 0L,
                                        strikeLocked = false,
                                        appealNote = cleanAppeal,
                                        audioMutedTrimmed = muteOrTrimAudio
                                    )
                                } else s
                            }
                        )
                    }
                    showMessage("Verified clean! Your video is restored to public visibility with 0 strikes.")
                }
            }
        }
    }

    fun openEditVideoSeoSheet(item: CreatorMediaItem) {
        val currentTags = if (item.tags.isNotEmpty()) {
            item.tags
        } else {
            item.keywords.filterNot { it.equals("vizmo", ignoreCase = true) }.take(15)
        }
        transientState.update {
            it.copy(
                editVideoSeoTarget = EditVideoSeoTarget(
                    mediaId = item.rawMediaId,
                    isShort = item.isShort,
                    title = item.title,
                    description = item.description,
                    tags = currentTags,
                    uploadCategoryLabel = item.uploadCategoryLabel
                )
            )
        }
    }

    fun openEditVideoSeoSheet(video: VideoItem) {
        openEditVideoSeoSheet(CreatorMediaItem.LongVideo(video))
    }

    fun dismissEditVideoSeoSheet() {
        transientState.update {
            it.copy(
                editVideoSeoTarget = null,
                isSavingVideoSeo = false
            )
        }
    }

    fun saveVideoSeoKeywords(
        mediaId: String,
        isShort: Boolean,
        updatedTitle: String,
        updatedDescription: String,
        updatedTags: List<String>
    ) {
        val snapshot = uiState.value
        val profile = snapshot.userProfile
        val cleanTitle = updatedTitle.trim().take(200)
        if (cleanTitle.isEmpty()) {
            showMessage("Title cannot be empty.")
            return
        }
        val cleanDesc = updatedDescription.trim().take(2000)
        val cleanTags = VizmoSearchHelper.sanitizeTagsWithinCharLimit(
            rawTags = updatedTags,
            maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
            normalizeForStorage = true,
            isDisallowed = ::containsExternalLink
        )

        val existingVideo = snapshot.videos.firstOrNull { it.id == mediaId }
        val existingShort = snapshot.shorts.firstOrNull { it.id == mediaId }
        val categoryLabel = existingVideo?.uploadCategoryLabel ?: existingShort?.uploadCategoryLabel ?: "Original"
        val feedCategoryLabel = existingVideo?.category?.label ?: VideoCategory.SHORTS.label
        val location = existingVideo?.location ?: existingShort?.location

        val indexed = VizmoSearchHelper.buildKeywordsAndSearchableText(
            rawTags = cleanTags,
            title = cleanTitle,
            description = cleanDesc,
            categoryLabel = categoryLabel,
            feedCategoryLabel = feedCategoryLabel,
            location = location,
            isShorts = isShort,
            creatorName = profile.name,
            creatorHandle = profile.handle,
            isDisallowedUrl = ::containsExternalLink
        )
        val titleLower = VizmoSearchHelper.normalizeUnicode(cleanTitle).take(200)

        transientState.update { it.copy(isSavingVideoSeo = true) }
        viewModelScope.launch {
            if (currentUserId.isNotBlank()) {
                firestoreRepository.updateVideoSeoAndMetadata(
                    videoId = mediaId,
                    title = cleanTitle,
                    description = cleanDesc,
                    tags = cleanTags,
                    keywords = indexed.keywords,
                    searchableText = indexed.searchableText,
                    titleLowercase = titleLower
                )
            }
            transientState.update { state ->
                state.copy(
                    isSavingVideoSeo = false,
                    editVideoSeoTarget = null,
                    videos = state.videos.map { v ->
                        if (v.id == mediaId) {
                            v.copy(
                                title = cleanTitle,
                                titleLowercase = titleLower,
                                description = cleanDesc,
                                tags = cleanTags,
                                keywords = indexed.keywords
                            )
                        } else v
                    },
                    shorts = state.shorts.map { s ->
                        if (s.id == mediaId) {
                            s.copy(
                                title = cleanTitle,
                                titleLowercase = titleLower,
                                caption = cleanDesc,
                                tags = cleanTags,
                                keywords = indexed.keywords
                            )
                        } else s
                    }
                )
            }
            showMessage("Search keywords & SEO metadata saved! Ranking updated.")
        }
    }

    private fun observeExpiredCorrectionWindows() {
        viewModelScope.launch {
            uiState
                .map { it.flaggedOwnerMedia }
                .distinctUntilChanged()
                .collect { flaggedItems ->
                    val now = System.currentTimeMillis()
                    flaggedItems.forEach { item ->
                        if (item.moderationStatus.equals("FLAGGED", ignoreCase = true) &&
                            !item.strikeLocked &&
                            item.correctionDeadlineAtMillis > 0L &&
                            now > item.correctionDeadlineAtMillis &&
                            processedExpiredStrikeIds.add(item.rawMediaId)
                        ) {
                            lockExpiredCorrectionWindowStrike(item)
                        }
                    }
                }
        }
    }

    private suspend fun lockExpiredCorrectionWindowStrike(item: CreatorMediaItem) {
        val lockReason = "Correction window expired unfixed for \"${item.title.take(60)}\": ${item.moderationReason.orEmpty()}"
        if (currentUserId.isNotBlank()) {
            runCatching { firestoreRepository.lockExpiredVideoStrike(item.rawMediaId) }
            val strikeRes = firestoreRepository.recordCreatorPolicyStrike(
                uid = currentUserId,
                violationCode = if (item.violationCategory.equals("COPYRIGHT", true)) "copyright_violation" else "blocked_policy_violation",
                reason = lockReason
            ).getOrNull()
            if (strikeRes != null) {
                transientState.update { st ->
                    st.copy(
                        localStrikeCountOverride = strikeRes.strikeCount,
                        localAccountSuspendedOverride = strikeRes.accountSuspended,
                        localMonetizationEnabledOverride = strikeRes.monetizationEnabled,
                        localLastStrikeReason = lockReason.take(300),
                        localSuspensionReason = strikeRes.suspensionReason ?: st.localSuspensionReason
                    )
                }
            }
        }
        transientState.update { state ->
            state.copy(
                videos = state.videos.map { v ->
                    if (v.id == item.rawMediaId) v.copy(moderationStatus = "STRIKE_LOCKED", strikeLocked = true, isPublic = false, status = "unlisted") else v
                },
                shorts = state.shorts.map { s ->
                    if (s.id == item.rawMediaId) s.copy(moderationStatus = "STRIKE_LOCKED", strikeLocked = true, isPublic = false, status = "unlisted") else s
                }
            )
        }
    }

    private fun formatCommentViolationLabel(rawCategory: String): String = when (rawCategory.uppercase(Locale.US)) {
        "ABUSIVE_LANGUAGE" -> "Abusive / Vulgar Language"
        "HARASSMENT" -> "Harassment / Bullying"
        "THREAT_VIOLENCE" -> "Threat / Violence"
        "HATE_SPEECH" -> "Hate Speech"
        "SPAM" -> "Spam / Scam Promotion"
        else -> "Community Safety Violation"
    }

    private suspend fun handleBlockedComment(
        videoId: String,
        mediaType: String,
        authorProfile: UserProfile,
        commentText: String,
        blocked: CommentModerationResult.Blocked
    ) {
        val warningExpiresAt = System.currentTimeMillis() + VizmoSearchHelper.COMMENT_WARNING_WINDOW_MILLIS
        val loggedFlagId = if (currentUserId.isNotBlank()) {
            firestoreRepository.logFlaggedComment(
                FirestoreFlaggedComment(
                    videoId = videoId,
                    mediaType = mediaType,
                    authorUserId = currentUserId,
                    authorName = authorProfile.name,
                    commentText = commentText,
                    violationCategory = blocked.violationCategory,
                    severity = blocked.severity,
                    reason = blocked.reason,
                    status = "BLOCKED",
                    warningExpiresAt = com.google.firebase.Timestamp(java.util.Date(warningExpiresAt)),
                    userActionStatus = "WARNING_ISSUED"
                )
            ).getOrNull()
        } else null

        transientState.update {
            it.copy(
                isCheckingCommentSafety = false,
                commentSafetyWarning = CommentSafetyWarning(
                    categoryLabel = formatCommentViolationLabel(blocked.violationCategory),
                    reason = blocked.reason,
                    isServiceError = false,
                    flagId = loggedFlagId,
                    mediaId = videoId,
                    isShort = mediaType == "SHORT",
                    originalCommentText = commentText,
                    warningExpiresAtMillis = warningExpiresAt
                )
            )
        }
    }

    /**
     * Automatically unlists a flagged video (`visibility = "UNLISTED"`, `status = "unlisted"`, `isPublic = false`)
     * and opens a fair 48-hour Creator Correction Window WITHOUT permanently damaging or incrementing
     * the creator's 3-strike counter until the window expires unfixed.
     */
    private suspend fun enforcePostUploadTakedownAndStrike(
        mediaId: String,
        mediaTitle: String,
        isShort: Boolean,
        blocked: UploadModerationResult.Blocked
    ) {
        // Never interrupt or stop an active Go Live broadcast
        if (transientState.value.activeLiveBroadcast?.videoId == mediaId) {
            android.util.Log.d("VizmoSafety", "Skipping post-upload unlist for active live stream $mediaId")
            return
        }
        val correctionDeadlineMillis = System.currentTimeMillis() + VizmoSearchHelper.CORRECTION_WINDOW_MILLIS
        if (currentUserId.isNotBlank() && mediaId.isNotBlank()) {
            runCatching {
                firestoreRepository.unlistFlaggedVideo(
                    videoId = mediaId,
                    reason = blocked.reason,
                    violationCategory = blocked.violationCategory.name,
                    correctionDeadlineAtMillis = correctionDeadlineMillis,
                    uid = currentUserId,
                    creatorName = uiState.value.userProfile.name,
                    mediaTitle = mediaTitle,
                    isShort = isShort
                )
            }
            runCatching {
                firestoreRepository.createNotificationIfAbsent(
                    recipientUid = currentUserId,
                    notification = FirestoreUserNotification(
                        notificationId = "warn_${mediaId}_${System.currentTimeMillis() / 1000L}",
                        recipientUserId = currentUserId,
                        actorUserId = currentUserId,
                        actorName = "Vizmo Trust & Safety",
                        actorColorHex = 0xFFFF6B1A,
                        type = "POLICY_WARNING",
                        title = "Action Required (48h Window): Video Unlisted",
                        message = "\"${mediaTitle.take(60)}\" was unlisted (${blocked.violationCategory.displayLabel}). Fix or delete within 48h to avoid a strike.",
                        videoId = mediaId,
                        channelId = currentUserId,
                        unread = true
                    )
                )
            }
        }

        val currentProfile = uiState.value.userProfile
        transientState.update { state ->
            val closingActive = state.activeVideoId == mediaId
            state.copy(
                videos = state.videos.map { v ->
                    if (v.id == mediaId) {
                        v.copy(
                            status = "unlisted",
                            isPublic = false,
                            moderationStatus = "FLAGGED",
                            moderationReason = blocked.reason,
                            violationCategory = blocked.violationCategory.name,
                            correctionDeadlineAtMillis = correctionDeadlineMillis,
                            strikeLocked = false
                        )
                    } else v
                },
                shorts = state.shorts.map { s ->
                    if (s.id == mediaId) {
                        s.copy(
                            status = "unlisted",
                            isPublic = false,
                            moderationStatus = "FLAGGED",
                            moderationReason = blocked.reason,
                            violationCategory = blocked.violationCategory.name,
                            correctionDeadlineAtMillis = correctionDeadlineMillis,
                            strikeLocked = false
                        )
                    } else s
                },
                activeVideoId = if (closingActive) null else state.activeVideoId,
                isPlayerExpanded = if (closingActive) false else state.isPlayerExpanded,
                isPlayerFullscreen = if (closingActive) false else state.isPlayerFullscreen,
                inlinePlayingVideoId = if (state.inlinePlayingVideoId == mediaId) null else state.inlinePlayingVideoId,
                optionsMenuVideoId = if (state.optionsMenuVideoId == mediaId) null else state.optionsMenuVideoId,
                activeShortCommentsId = if (state.activeShortCommentsId == mediaId) null else state.activeShortCommentsId,
                selectedShortId = if (state.selectedShortId == mediaId) null else state.selectedShortId,
                isRunningUploadSafetyCheck = false,
                uploadSafetyStatusMessage = null,
                uploadModerationAlert = UploadModerationAlert(
                    decisionCode = blocked.decision.code,
                    violationCategoryLabel = blocked.violationCategory.displayLabel,
                    reason = blocked.reason,
                    strikeCount = currentProfile.strikeCount,
                    accountSuspended = currentProfile.accountSuspended,
                    monetizationDisabled = !currentProfile.monetizationEnabled,
                    isServiceError = false,
                    removedMediaTitle = mediaTitle,
                    isPostUploadTakedown = true,
                    mediaId = mediaId,
                    isShort = isShort,
                    isUnlistedForCorrection = true,
                    correctionDeadlineAtMillis = correctionDeadlineMillis,
                    strikeLocked = false
                )
            )
        }
    }

    private fun launchPostUploadSafetyAndCopyrightCheck(
        mediaId: String,
        mediaTitle: String,
        isShort: Boolean,
        request: UploadModerationRequest
    ) {
        viewModelScope.launch {
            when (val verdict = safetyModerationService.moderateUpload(request)) {
                is UploadModerationResult.Blocked -> {
                    enforcePostUploadTakedownAndStrike(
                        mediaId = mediaId,
                        mediaTitle = mediaTitle,
                        isShort = isShort,
                        blocked = verdict
                    )
                }
                is UploadModerationResult.Approved -> {
                    android.util.Log.d("VizmoSafety", "Post-upload check passed for $mediaId in ${verdict.durationMs}ms")
                }
                is UploadModerationResult.Error -> {
                    // Never block, remove, or interrupt an upload when App Check or AI service is unavailable
                    android.util.Log.w(
                        "VizmoSafety",
                        "Post-upload check skipped for $mediaId (serviceUnavailable=${verdict.isAppCheckOrServiceUnavailable}): ${verdict.message}"
                    )
                }
            }
        }
    }

    fun addComment(videoId: String, commentText: String) {
        val trimmed = commentText.trim().take(1000)
        if (trimmed.isEmpty() || videoId.isBlank()) return
        if (currentUserId.isBlank()) {
            showMessage("Please sign in with Google to post comments.")
            return
        }
        val snapshot = uiState.value
        val activeProfile = snapshot.userProfile
        val videoBefore = snapshot.videos.firstOrNull { it.id == videoId }
        val isLiveStream = videoBefore?.isLive == true || snapshot.activeLiveBroadcast?.videoId == videoId
        val mediaType = if (isLiveStream) "LIVE_STREAM" else "LONG_VIDEO"
        val mediaTypeLabel = if (isLiveStream) "Live Stream Chat" else "Long Video Comment"

        transientState.update { it.copy(isCheckingCommentSafety = true) }
        viewModelScope.launch {
            val verdict = try {
                safetyModerationService.moderateComment(trimmed, mediaTypeLabel)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                CommentModerationResult.Error(
                    message = e.localizedMessage ?: "Comment safety check skipped",
                    durationMs = 1L,
                    isAppCheckOrServiceUnavailable = true
                )
            } finally {
                transientState.update { it.copy(isCheckingCommentSafety = false) }
            }

            when (verdict) {
                is CommentModerationResult.Blocked -> {
                    handleBlockedComment(
                        videoId = videoId,
                        mediaType = mediaType,
                        authorProfile = activeProfile,
                        commentText = trimmed,
                        blocked = verdict
                    )
                    return@launch
                }
                is CommentModerationResult.Error -> {
                    if (!verdict.isAppCheckOrServiceUnavailable) {
                        android.util.Log.w("VizmoSafety", "Comment AI safety check returned error: ${verdict.message}")
                    }
                }
                is CommentModerationResult.Allowed -> Unit
            }

            if (videoBefore != null) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveVideoInterestCategories(videoBefore),
                    delta = VideoRankingEngine.InterestSignalWeight.COMMENT.delta
                )
            }
            val commentId = "c_${UUID.randomUUID()}"
            val nowMillis = System.currentTimeMillis()
            val safeAuthorName = activeProfile.name.trim().take(80).ifBlank { "Vizmo Viewer" }
            val safeAuthorInitials = activeProfile.avatarInitials.trim().take(4).ifBlank { "VV" }
            val newComment = VideoComment(
                id = commentId,
                authorName = safeAuthorName,
                authorInitials = safeAuthorInitials,
                authorColorHex = 0xFFFF6600,
                text = trimmed,
                timeAgo = "Just now",
                likesCount = 0,
                isLiked = false,
                userId = currentUserId,
                createdAtMillis = nowMillis
            )
            transientState.update { state ->
                val updatedByVideo = state.localVideoCommentsByVideoId.toMutableMap()
                val existingLocal = updatedByVideo[videoId].orEmpty()
                updatedByVideo[videoId] = listOf(newComment) + existingLocal
                state.copy(
                    localVideoCommentsByVideoId = updatedByVideo,
                    videos = state.videos.map { video ->
                        if (video.id == videoId) {
                            video.copy(comments = listOf(newComment) + video.comments)
                        } else {
                            video
                        }
                    }
                )
            }
            val res = firestoreRepository.postVideoComment(
                videoId = videoId,
                commentId = commentId,
                authorUid = currentUserId,
                authorName = safeAuthorName,
                authorInitials = safeAuthorInitials,
                authorColorHex = 0xFFFF6600,
                text = trimmed,
                initialLikes = (videoBefore?.baseLikesCount ?: 0).toLong(),
                initialDislikes = (videoBefore?.dislikesCount ?: 0).toLong(),
                initialComments = maxOf(
                    videoBefore?.comments?.size ?: 0,
                    videoBefore?.remoteCommentsCount ?: 0
                ).toLong()
            )
            if (res.isFailure) {
                showMessage("Comment saved locally — retrying cloud sync")
            } else if (videoBefore != null) {
                val targetOwner = videoBefore.ownerUid.ifBlank { videoBefore.channel.id }
                if (targetOwner.isNotBlank() &&
                    targetOwner != "guest_creator" &&
                    !targetOwner.startsWith("ch_") &&
                    targetOwner != currentUserId
                ) {
                    firestoreRepository.createNotificationIfAbsent(
                        recipientUid = targetOwner,
                        notification = FirestoreUserNotification(
                            notificationId = "cmt_${commentId}",
                            recipientUserId = targetOwner,
                            actorUserId = currentUserId,
                            actorName = safeAuthorName,
                            actorColorHex = 0xFFFF6600,
                            type = "COMMENT",
                            title = if (isLiveStream) {
                                "$safeAuthorName sent a live chat message on \"${videoBefore.title.take(36)}\""
                            } else {
                                "$safeAuthorName commented on \"${videoBefore.title.take(40)}\""
                            },
                            message = trimmed.take(180),
                            videoId = videoId,
                            channelId = targetOwner,
                            unread = true
                        )
                    )
                }
            }
        }
    }

    fun addShortComment(shortId: String, commentText: String) {
        val trimmed = commentText.trim().take(1000)
        if (trimmed.isEmpty() || shortId.isBlank()) return
        if (currentUserId.isBlank()) {
            showMessage("Please sign in with Google to post comments.")
            return
        }
        val snapshot = uiState.value
        val activeProfile = snapshot.userProfile
        val shortBefore = snapshot.shorts.firstOrNull { it.id == shortId }

        transientState.update { it.copy(isCheckingCommentSafety = true) }
        viewModelScope.launch {
            val verdict = try {
                safetyModerationService.moderateComment(trimmed, "Shorts Comment")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                CommentModerationResult.Error(
                    message = e.localizedMessage ?: "Comment safety check skipped",
                    durationMs = 1L,
                    isAppCheckOrServiceUnavailable = true
                )
            } finally {
                transientState.update { it.copy(isCheckingCommentSafety = false) }
            }

            when (verdict) {
                is CommentModerationResult.Blocked -> {
                    handleBlockedComment(
                        videoId = shortId,
                        mediaType = "SHORT",
                        authorProfile = activeProfile,
                        commentText = trimmed,
                        blocked = verdict
                    )
                    return@launch
                }
                is CommentModerationResult.Error -> {
                    if (!verdict.isAppCheckOrServiceUnavailable) {
                        android.util.Log.w("VizmoSafety", "Short comment AI safety check returned error: ${verdict.message}")
                    }
                }
                is CommentModerationResult.Allowed -> Unit
            }

            if (shortBefore != null) {
                recordCategoryInterest(
                    categories = VideoRankingEngine.resolveShortInterestCategories(shortBefore),
                    delta = VideoRankingEngine.InterestSignalWeight.COMMENT.delta
                )
            }
            val commentId = "sc_${UUID.randomUUID()}"
            val nowMillis = System.currentTimeMillis()
            val safeAuthorName = activeProfile.name.trim().take(80).ifBlank { "Vizmo Viewer" }
            val safeAuthorInitials = activeProfile.avatarInitials.trim().take(4).ifBlank { "VV" }
            val newComment = VideoComment(
                id = commentId,
                authorName = safeAuthorName,
                authorInitials = safeAuthorInitials,
                authorColorHex = 0xFFFF6600,
                text = trimmed,
                timeAgo = "Just now",
                likesCount = 0,
                isLiked = false,
                userId = currentUserId,
                createdAtMillis = nowMillis
            )
            transientState.update { state ->
                val updatedByShort = state.localShortCommentsByShortId.toMutableMap()
                val existing = updatedByShort[shortId].orEmpty()
                updatedByShort[shortId] = listOf(newComment) + existing
                state.copy(
                    localShortCommentsByShortId = updatedByShort,
                    shorts = state.shorts.map { item ->
                        if (item.id == shortId) {
                            item.copy(commentsCount = item.commentsCount + 1)
                        } else item
                    }
                )
            }
            val res = firestoreRepository.postVideoComment(
                videoId = shortId,
                commentId = commentId,
                authorUid = currentUserId,
                authorName = safeAuthorName,
                authorInitials = safeAuthorInitials,
                authorColorHex = 0xFFFF6600,
                text = trimmed,
                initialLikes = (shortBefore?.baseLikesCount ?: 0).toLong(),
                initialDislikes = 0L,
                initialComments = (shortBefore?.commentsCount ?: 0).toLong()
            )
            if (res.isFailure) {
                showMessage("Comment saved locally — retrying cloud sync")
            } else if (shortBefore != null) {
                val targetOwner = shortBefore.ownerUid.ifBlank { shortBefore.creator.id }
                if (targetOwner.isNotBlank() &&
                    targetOwner != "guest_creator" &&
                    !targetOwner.startsWith("ch_") &&
                    targetOwner != currentUserId
                ) {
                    firestoreRepository.createNotificationIfAbsent(
                        recipientUid = targetOwner,
                        notification = FirestoreUserNotification(
                            notificationId = "cmt_${commentId}",
                            recipientUserId = targetOwner,
                            actorUserId = currentUserId,
                            actorName = safeAuthorName,
                            actorColorHex = 0xFFFF6600,
                            type = "COMMENT",
                            title = "$safeAuthorName commented on your Short",
                            message = trimmed.take(180),
                            videoId = shortId,
                            channelId = targetOwner,
                            unread = true
                        )
                    )
                }
            }
        }
    }

    fun toggleShortCommentLike(shortId: String, commentId: String) {
        val willLike = !transientState.value.likedCommentIds.contains(commentId)
        val delta = if (willLike) 1 else -1
        transientState.update { state ->
            val nextLiked = if (willLike) state.likedCommentIds + commentId else state.likedCommentIds - commentId
            val updatedByShort = state.localShortCommentsByShortId.toMutableMap()
            val list = updatedByShort[shortId]
            if (list != null) {
                updatedByShort[shortId] = list.map { c ->
                    if (c.id == commentId) {
                        c.copy(
                            isLiked = willLike,
                            likesCount = (c.likesCount + delta).coerceAtLeast(0)
                        )
                    } else c
                }
            }
            state.copy(
                likedCommentIds = nextLiked,
                localShortCommentsByShortId = updatedByShort
            )
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepository.toggleCommentLike(
                    videoId = shortId,
                    commentId = commentId,
                    increment = willLike
                )
            }
        }
    }

    fun toggleCommentLike(videoId: String, commentId: String) {
        val willLike = !transientState.value.likedCommentIds.contains(commentId)
        val delta = if (willLike) 1 else -1
        transientState.update { state ->
            val nextLiked = if (willLike) {
                state.likedCommentIds + commentId
            } else {
                state.likedCommentIds - commentId
            }
            val updatedByVideo = state.localVideoCommentsByVideoId.toMutableMap()
            val localList = updatedByVideo[videoId]
            if (localList != null) {
                updatedByVideo[videoId] = localList.map { comment ->
                    if (comment.id == commentId) {
                        comment.copy(
                            isLiked = willLike,
                            likesCount = (comment.likesCount + delta).coerceAtLeast(0)
                        )
                    } else comment
                }
            }
            state.copy(
                likedCommentIds = nextLiked,
                localVideoCommentsByVideoId = updatedByVideo,
                videos = state.videos.map { video ->
                    if (video.id == videoId) {
                        video.copy(
                            comments = video.comments.map { comment ->
                                if (comment.id == commentId) {
                                    comment.copy(
                                        isLiked = willLike,
                                        likesCount = (comment.likesCount + delta).coerceAtLeast(0)
                                    )
                                } else comment
                            }
                        )
                    } else video
                }
            )
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepository.toggleCommentLike(
                    videoId = videoId,
                    commentId = commentId,
                    increment = willLike
                )
            }
        }
    }

    /**
     * Deletes a comment strictly owned by the signed-in user (or Vizmo Master Admin).
     * Enforced both client-side and server-side via Firestore security rules.
     */
    fun deleteComment(videoId: String, commentId: String) {
        val video = uiState.value.videos.firstOrNull { it.id == videoId }
        val targetComment = video?.comments?.firstOrNull { it.id == commentId }
        val isAllowed = uiState.value.isMasterAdmin ||
            (currentUserId.isNotBlank() && targetComment?.userId == currentUserId)
        if (!isAllowed) {
            showMessage("You can only delete your own comments.")
            return
        }
        transientState.update { state ->
            val updatedLocal = state.localVideoCommentsByVideoId.toMutableMap()
            updatedLocal[videoId] = updatedLocal[videoId].orEmpty().filterNot { it.id == commentId }
            state.copy(
                deletedCommentIds = state.deletedCommentIds + commentId,
                localVideoCommentsByVideoId = updatedLocal,
                videos = state.videos.map { v ->
                    if (v.id == videoId) {
                        v.copy(
                            comments = v.comments.filterNot { it.id == commentId },
                            remoteCommentsCount = (v.remoteCommentsCount - 1).coerceAtLeast(0)
                        )
                    } else v
                }
            )
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val res = firestoreRepository.deleteVideoComment(videoId = videoId, commentId = commentId)
                if (res.isSuccess) {
                    showMessage("Comment deleted")
                } else {
                    showMessage("Could not delete comment. Please try again.")
                }
            }
        } else {
            showMessage("Comment deleted")
        }
    }

    private fun observeLiveOtaReleaseUpdates() {
        viewModelScope.launch {
            var lastAppliedRefreshToken = 0L
            try {
                firestoreRepository.observeLiveAppRelease().collect { result ->
                    val remoteConfig = result.getOrNull() ?: return@collect
                    val persistedVersion = preferencesRepository.userState.first().lastSyncedBundleVersion
                    var effectiveConfig = remoteConfig

                    // Optional cache-busted HTTPS JSON manifest check when a web bundle host is configured
                    if (remoteConfig.webBundleUrl.isNotBlank()) {
                        val manifestConfig = com.example.data.VizmoLiveUpdateChecker
                            .fetchRemoteManifestConfig(remoteConfig.webBundleUrl)
                            .getOrNull()
                        if (manifestConfig != null &&
                            com.example.data.VizmoLiveUpdateChecker.isNewerVersion(
                                manifestConfig.bundleVersion,
                                effectiveConfig.bundleVersion
                            )
                        ) {
                            effectiveConfig = manifestConfig
                        }
                    }

                    val versionChanged = com.example.data.VizmoLiveUpdateChecker.isNewerVersion(
                        remoteVersion = effectiveConfig.bundleVersion,
                        localVersion = persistedVersion
                    )
                    val tokenChanged = effectiveConfig.forceRefreshToken > 0L &&
                        lastAppliedRefreshToken > 0L &&
                        effectiveConfig.forceRefreshToken != lastAppliedRefreshToken

                    if (effectiveConfig.forceRefreshToken > 0L) {
                        lastAppliedRefreshToken = effectiveConfig.forceRefreshToken
                    }

                    val nowMs = System.currentTimeMillis()
                    if (versionChanged || tokenChanged) {
                        preferencesRepository.saveLastSyncedBundleVersion(effectiveConfig.bundleVersion)
                        transientState.update { state ->
                            state.copy(
                                liveUpdateState = com.example.data.VizmoLiveUpdateUiState(
                                    activeConfig = effectiveConfig,
                                    localAppliedVersion = effectiveConfig.bundleVersion,
                                    hasFreshLiveUpdate = true,
                                    isSyncing = false,
                                    lastSyncedAtMillis = nowMs,
                                    statusMessage = "Vizmo updated to v${effectiveConfig.bundleVersion} · Live config synced"
                                )
                            )
                        }
                        // Quietly refresh the live catalog so UI & config reflect immediately without Play Store redownload
                        loadInitialPublicFeedPage()
                    } else {
                        transientState.update { state ->
                            state.copy(
                                liveUpdateState = state.liveUpdateState.copy(
                                    activeConfig = effectiveConfig,
                                    localAppliedVersion = persistedVersion,
                                    isSyncing = false,
                                    lastSyncedAtMillis = nowMs
                                )
                            )
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.d("VizmoViewModel", "Live OTA observer paused: ${t.message}")
            }
        }
    }

    fun applyLiveAppUpdateNow() {
        viewModelScope.launch {
            val active = transientState.value.liveUpdateState.activeConfig
            transientState.update { state ->
                state.copy(
                    liveUpdateState = state.liveUpdateState.copy(isSyncing = true)
                )
            }
            preferencesRepository.saveLastSyncedBundleVersion(active.bundleVersion)
            loadInitialPublicFeedPage()
            transientState.update { state ->
                state.copy(
                    liveUpdateState = state.liveUpdateState.copy(
                        localAppliedVersion = active.bundleVersion,
                        hasFreshLiveUpdate = false,
                        isSyncing = false,
                        lastSyncedAtMillis = System.currentTimeMillis(),
                        statusMessage = "Synced v${active.bundleVersion}"
                    )
                )
            }
            showMessage("Vizmo v${active.bundleVersion} is up to date!")
        }
    }

    fun dismissLiveUpdateBanner() {
        transientState.update { state ->
            state.copy(
                liveUpdateState = state.liveUpdateState.copy(hasFreshLiveUpdate = false)
            )
        }
    }

    fun publishLiveAppRelease(
        bundleVersion: String,
        releaseNotes: String,
        announcementBanner: String,
        webBundleUrl: String
    ) {
        if (!uiState.value.isMasterAdmin) {
            showMessage("Only Vizmo Master Admin can publish live updates.")
            return
        }
        viewModelScope.launch {
            transientState.update { it.copy(isPublishingLiveUpdate = true) }
            val result = firestoreRepository.publishLiveAppRelease(
                bundleVersion = bundleVersion,
                releaseNotes = releaseNotes,
                announcementBanner = announcementBanner,
                webBundleUrl = webBundleUrl,
                publishedByEmail = currentUserEmail.ifBlank { "karmakarsonali769@gmail.com" }
            )
            transientState.update { it.copy(isPublishingLiveUpdate = false) }
            if (result.isSuccess) {
                showMessage("Live update v${bundleVersion.trim()} published to all Vizmo apps!")
            } else {
                showMessage(result.exceptionOrNull()?.localizedMessage ?: "Failed to publish live update.")
            }
        }
    }

    fun openCreateSheet(mode: CreateMode = CreateMode.MENU) {
        val profile = uiState.value.userProfile
        if (profile.accountSuspended || profile.strikeCount >= 3) {
            transientState.update {
                it.copy(
                    isCreateSheetOpen = false,
                    uploadModerationAlert = UploadModerationAlert(
                        decisionCode = "blocked_policy_violation",
                        violationCategoryLabel = "Account Suspended (3/3 Strikes)",
                        reason = profile.suspensionReason.ifBlank {
                            "Your creator account has been suspended and monetization disabled after reaching 3 safety/copyright strikes."
                        },
                        strikeCount = profile.strikeCount.coerceAtLeast(3),
                        accountSuspended = true,
                        monetizationDisabled = true,
                        isServiceError = false
                    )
                )
            }
            return
        }
        if (mode != CreateMode.MENU && mode != CreateMode.CREATE_POST && !profile.isCreatorChannelCreated) {
            transientState.update {
                it.copy(
                    isCreateSheetOpen = false,
                    isCreateChannelSheetOpen = true,
                    pendingCreateModeAfterChannel = mode,
                    snackbarMessage = "Create your Vizmo channel to upload videos & Shorts"
                )
            }
            return
        }
        transientState.update {
            it.copy(
                isCreateChannelSheetOpen = false,
                isCreateSheetOpen = true,
                createMode = mode
            )
        }
    }

    fun openCreateChannelSheet() {
        transientState.update {
            it.copy(
                isCreateChannelSheetOpen = true,
                pendingCreateModeAfterChannel = null
            )
        }
    }

    fun closeCreateChannelSheet() {
        transientState.update {
            it.copy(
                isCreateChannelSheetOpen = false,
                pendingCreateModeAfterChannel = null
            )
        }
    }

    fun openEditProfileSheet() {
        transientState.update { it.copy(isEditProfileSheetOpen = true) }
    }

    fun closeEditProfileSheet() {
        transientState.update { it.copy(isEditProfileSheetOpen = false) }
    }

    fun openMonetizationSetupSheet() {
        val profile = uiState.value.userProfile
        if (MonetizationEngine.isMonetizationRevokedByStrikes(profile)) {
            showMessage("Monetization is disabled and your account is suspended after 3 safety/copyright strikes.")
            return
        }
        val effectiveViews = maxOf(profile.totalViews, profile.shortsViews)
        if (!MonetizationEngine.isMonetizationSetupUnlocked(profile.subscriberCount, effectiveViews)) {
            val remainingSubs = (MonetizationEngine.SETUP_MIN_SUBSCRIBERS_ELIGIBLE - profile.subscriberCount).coerceAtLeast(0L)
            val remainingViews = (MonetizationEngine.SETUP_MIN_TOTAL_VIEWS_ELIGIBLE - effectiveViews).coerceAtLeast(0L)
            showMessage("Reach 500 followers ($remainingSubs left) and 100K views ($remainingViews left) to unlock Monetization Setup.")
            return
        }
        if (profile.monetizationSetupStatus == MonetizationSetupStatus.PENDING ||
            profile.monetizationSetupStatus == MonetizationSetupStatus.APPROVED
        ) {
            showMessage("Your one-time Monetization & Bank details are already submitted.")
            return
        }
        transientState.update { it.copy(isMonetizationSetupSheetOpen = true) }
    }

    fun closeMonetizationSetupSheet() {
        transientState.update {
            it.copy(
                isMonetizationSetupSheetOpen = false,
                isSubmittingMonetizationSetup = false
            )
        }
    }

    fun submitMonetizationSetup(formInput: MonetizationSetupFormInput) {
        if (currentUserId.isBlank()) {
            showMessage("Please sign in with Google to submit your monetization setup.")
            return
        }
        val profile = uiState.value.userProfile
        if (MonetizationEngine.isMonetizationRevokedByStrikes(profile)) {
            showMessage("Monetization setup is unavailable because your account is suspended (3/3 strikes).")
            return
        }
        if (!formInput.termsAccepted) {
            showMessage("Please accept the Vizmo Guidelines & Terms and Conditions first.")
            return
        }
        transientState.update { it.copy(isSubmittingMonetizationSetup = true) }
        viewModelScope.launch {
            val result = firestoreRepository.submitMonetizationSetupAndKyc(
                uid = currentUserId,
                creatorName = profile.name,
                creatorHandle = profile.handle,
                creatorEmail = profile.email.ifBlank { currentUserEmail },
                subscriberCount = profile.subscriberCount,
                totalViews = profile.totalViews,
                shortsViews = profile.shortsViews,
                watchHours = profile.watchHours,
                formInput = formInput
            )
            if (result.isSuccess) {
                val composedAddress = listOf(
                    formInput.streetAddress.trim(),
                    formInput.cityDistrict.trim(),
                    formInput.state.trim(),
                    formInput.pinCode.trim()
                ).filter { it.isNotBlank() }.joinToString(", ")
                val immediateKyc = CreatorPayoutKycSummary(
                    accountHolderName = formInput.accountHolderName.trim(),
                    bankName = formInput.bankName.trim(),
                    maskedAccountNumber = MonetizationFormValidator.maskAccountNumber(formInput.accountNumber),
                    ifscCode = formInput.ifscCode.trim().uppercase(),
                    panNumber = formInput.panNumber.trim().uppercase(),
                    streetAddress = formInput.streetAddress.trim(),
                    cityDistrict = formInput.cityDistrict.trim(),
                    state = formInput.state.trim(),
                    pinCode = formInput.pinCode.trim(),
                    contactPhone = formInput.contactPhone.trim(),
                    fullAddress = composedAddress,
                    addressProofType = formInput.addressProofType.trim(),
                    addressProofNumber = formInput.addressProofNumber.trim(),
                    termsAccepted = formInput.termsAccepted,
                    kycStatus = MonetizationSetupStatus.PENDING,
                    reviewNotes = ""
                )
                transientState.update {
                    it.copy(
                        isMonetizationSetupSheetOpen = false,
                        isSubmittingMonetizationSetup = false,
                        localKycSummaryOverride = immediateKyc,
                        localMonetizationStatusOverride = MonetizationSetupStatus.PENDING,
                        snackbarMessage = "Terms accepted & Bank + Address Proof saved for monetization review!"
                    )
                }
            } else {
                val errMsg = result.exceptionOrNull()?.localizedMessage
                    ?: "Could not submit monetization setup. Please check your connection."
                transientState.update {
                    it.copy(
                        isSubmittingMonetizationSetup = false,
                        snackbarMessage = errMsg
                    )
                }
            }
        }
    }

    fun openMasterPayoutSheet() {
        if (!isMasterAdminSession) return
        transientState.update { it.copy(isMasterPayoutSheetOpen = true) }
    }

    fun closeMasterPayoutSheet() {
        transientState.update { it.copy(isMasterPayoutSheetOpen = false) }
    }

    fun approveMasterCreatorKyc(targetUid: String) {
        if (!isMasterAdminSession || targetUid.isBlank()) return
        transientState.update { it.copy(masterApprovingKycUid = targetUid) }
        viewModelScope.launch {
            val res = firestoreRepository.approveMasterCreatorKyc(
                targetUid = targetUid,
                adminEmail = currentUserEmail
            )
            transientState.update {
                it.copy(
                    masterApprovingKycUid = null,
                    snackbarMessage = if (res.isSuccess) {
                        "Creator Bank & KYC verified (one-time). Automatic 5th & 15th payouts enabled!"
                    } else {
                        res.exceptionOrNull()?.localizedMessage ?: "Failed to verify creator KYC."
                    }
                )
            }
        }
    }

    fun batchDisburseMasterPayoutStream(stream: com.example.data.PayoutStream) {
        if (!isMasterAdminSession) return
        val allRequests = transientState.value.masterAllPayoutRequests
        transientState.update { it.copy(isMasterBatchDisbursing = true) }
        viewModelScope.launch {
            val res = firestoreRepository.batchDisburseVerifiedPayouts(
                stream = stream,
                requests = allRequests,
                adminEmail = currentUserEmail
            )
            val count = res.getOrNull() ?: 0
            val streamLabel = if (stream == com.example.data.PayoutStream.FAN_FUNDING) {
                "15th Monthly Gift/Join Payouts (₹2,000+)"
            } else {
                "5th Monthly Ad Payouts ($50+)"
            }
            transientState.update {
                it.copy(
                    isMasterBatchDisbursing = false,
                    snackbarMessage = when {
                        res.isFailure -> res.exceptionOrNull()?.localizedMessage ?: "Batch disbursement failed."
                        count == 0 -> "No verified pending payouts ready in $streamLabel."
                        else -> "Batch disbursed $count verified creator payout(s) in $streamLabel!"
                    }
                )
            }
        }
    }

    fun requestCreatorPayout() {
        val profile = uiState.value.userProfile
        if (profile.isPayoutVerified) {
            showMessage(
                "Automatic monthly payouts are active! Ad Revenue pays on the 5th (Min $50) and Gifts & Memberships pay on the 15th (Min ₹2,000)."
            )
        } else {
            openMonetizationSetupSheet()
        }
    }

    fun updateCreatorProfile(
        channelName: String,
        handle: String,
        bio: String,
        avatarPhotoUri: String?,
        coverPhotoUri: String?
    ) {
        val cleanName = channelName.trim().take(80).ifBlank { "Vizmo Creator" }
        val strippedHandle = handle.trim().removePrefix("@")
            .lowercase()
            .replace(Regex("[^a-z0-9_.]"), "")
            .take(40)
            .ifBlank {
                cleanName.lowercase().replace(Regex("[^a-z0-9]"), "").take(20).ifBlank { "creator" }
            }
        val finalHandle = "@$strippedHandle".take(60)
        val initials = cleanName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercaseChar().toString() }
            .ifBlank { "VC" }
            .take(4)
        val cleanBio = bio.trim().take(500)
        val cleanAvatar = avatarPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }
        val cleanCover = coverPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }

        val activeUid = currentUserId.ifBlank { "guest_creator" }
        transientState.update { state ->
            val currentProf = uiState.value.userProfile
            val updatedChannels = state.channels.map { ch ->
                if (ch.id == activeUid) {
                    ch.copy(
                        name = cleanName,
                        handle = finalHandle,
                        bio = cleanBio,
                        avatarPhotoUri = cleanAvatar,
                        coverPhotoUri = cleanCover
                    )
                } else ch
            }
            val updatedGuest = if (currentUserId.isBlank()) {
                (state.guestProfileOverride ?: currentProf).copy(
                    uid = activeUid,
                    name = cleanName,
                    handle = finalHandle,
                    avatarInitials = initials,
                    bio = cleanBio,
                    avatarPhotoUri = cleanAvatar,
                    coverPhotoUri = cleanCover
                )
            } else state.guestProfileOverride

            state.copy(
                guestProfileOverride = updatedGuest,
                localProfileEditOverride = PendingProfileEditOverride(
                    name = cleanName,
                    handle = finalHandle,
                    avatarInitials = initials,
                    bio = cleanBio,
                    avatarPhotoUri = cleanAvatar,
                    coverPhotoUri = cleanCover
                ),
                channels = updatedChannels,
                videos = state.videos.map { v ->
                    if (v.channel.id == activeUid) {
                        v.copy(
                            channel = v.channel.copy(
                                name = cleanName,
                                handle = finalHandle,
                                bio = cleanBio,
                                avatarPhotoUri = cleanAvatar,
                                coverPhotoUri = cleanCover
                            )
                        )
                    } else v
                },
                shorts = state.shorts.map { s ->
                    if (s.creator.id == activeUid) {
                        s.copy(
                            creator = s.creator.copy(
                                name = cleanName,
                                handle = finalHandle,
                                bio = cleanBio,
                                avatarPhotoUri = cleanAvatar,
                                coverPhotoUri = cleanCover
                            )
                        )
                    } else s
                },
                isEditProfileSheetOpen = false,
                snackbarMessage = if (currentUserId.isBlank()) "Preview profile updated!" else "Saving profile changes..."
            )
        }

        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val res = firestoreRepository.updateCreatorProfile(
                    uid = currentUserId,
                    channelName = cleanName,
                    rawHandle = finalHandle,
                    bio = cleanBio,
                    avatarPhotoUri = cleanAvatar,
                    coverPhotoUri = cleanCover
                )
                if (res.isSuccess) {
                    showMessage("Profile updated & synced!")
                } else {
                    showMessage("Could not sync profile to cloud. Check connection.")
                }
            }
        }
    }

    fun createCreatorChannel(channelName: String, handle: String) {
        val resumeMode = transientState.value.pendingCreateModeAfterChannel
        if (currentUserId.isBlank()) {
            val cleanName = channelName.trim().take(80).ifBlank { "Guest Studio" }
            val strippedHandle = handle.trim().removePrefix("@")
                .lowercase()
                .replace(Regex("[^a-z0-9_.]"), "")
                .take(40)
                .ifBlank { "guest_studio" }
            val finalHandle = "@$strippedHandle"
            val initials = cleanName.split(" ")
                .filter { it.isNotBlank() }
                .take(2)
                .joinToString("") { it.first().uppercaseChar().toString() }
                .ifBlank { "GS" }
                .take(4)
            val guestChannelId = "guest_creator"
            val guestProfile = UserProfile(
                uid = guestChannelId,
                name = cleanName,
                email = "Guest Preview",
                handle = finalHandle,
                avatarInitials = initials,
                isCreatorChannelCreated = true
            )
            val guestChannel = Channel(
                id = guestChannelId,
                name = cleanName,
                handle = finalHandle,
                subscriberCountLabel = "0 subscribers",
                avatarColorHex = 0xFFFF6600,
                isVerified = false
            )
            transientState.update { state ->
                val updatedChannels = listOf(guestChannel) + state.channels.filterNot { it.id == guestChannelId }
                state.copy(
                    guestProfileOverride = guestProfile,
                    channels = updatedChannels,
                    isCreateChannelSheetOpen = false,
                    pendingCreateModeAfterChannel = null,
                    isCreateSheetOpen = resumeMode != null,
                    createMode = resumeMode ?: CreateMode.MENU,
                    snackbarMessage = "Preview creator channel created!"
                )
            }
            return
        }
        viewModelScope.launch {
            val res = firestoreRepository.activateCreatorChannel(
                uid = currentUserId,
                channelName = channelName,
                rawHandle = handle
            )
            if (res.isSuccess) {
                transientState.update {
                    it.copy(
                        isCreateChannelSheetOpen = false,
                        pendingCreateModeAfterChannel = null,
                        isCreateSheetOpen = resumeMode != null,
                        createMode = resumeMode ?: CreateMode.MENU,
                        snackbarMessage = "Creator channel activated! Ready to upload & track monetization."
                    )
                }
            } else {
                showMessage("Could not activate creator channel. Please check connection and retry.")
            }
        }
    }

    fun setCreateMode(mode: CreateMode) {
        if (mode != CreateMode.MENU && mode != CreateMode.CREATE_POST && !uiState.value.userProfile.isCreatorChannelCreated) {
            transientState.update {
                it.copy(
                    isCreateSheetOpen = false,
                    isCreateChannelSheetOpen = true,
                    pendingCreateModeAfterChannel = mode,
                    snackbarMessage = "Create your Vizmo channel to publish content"
                )
            }
            return
        }
        transientState.update { it.copy(createMode = mode) }
    }

    fun closeCreateSheet() {
        transientState.update {
            it.copy(
                isCreateSheetOpen = false,
                createMode = CreateMode.MENU,
                isPublishingPost = false,
                postUploadProgress = 0f,
                postUploadStatusMessage = null
            )
        }
    }

    fun publishCommunityPost(
        text: String,
        imageUri: Uri?,
        tags: List<String> = emptyList()
    ) {
        val cleanText = text.trim().take(2000)
        if (cleanText.isBlank() && imageUri == null) {
            showMessage("Add post text or pick a photo from your gallery before publishing.")
            return
        }
        val uid = currentUserId.trim()
        if (uid.isBlank()) {
            showMessage("Please sign in with Google to publish a community post.")
            return
        }
        val context = appContext
        if (imageUri != null && context == null) {
            showMessage("Unable to access device storage to prepare this photo.")
            return
        }
        if (transientState.value.isPublishingPost) return

        val profile = uiState.value.userProfile
        val postId = "cpost_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val cleanTags = tags
            .map { it.trim().removePrefix("#").take(60) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(40)

        transientState.update {
            it.copy(
                isPublishingPost = true,
                postUploadProgress = 0.08f,
                postUploadStatusMessage = if (imageUri != null) {
                    "Compressing & uploading photo..."
                } else {
                    "Publishing community post..."
                }
            )
        }

        viewModelScope.launch {
            val uploadedAsset = if (imageUri != null && context != null) {
                val uploadRes = PhotoPostStorageUploader.uploadPhotoPostImage(
                    context = context,
                    userId = uid,
                    postId = postId,
                    sourceUri = imageUri,
                    onProgress = { progress ->
                        transientState.update {
                            it.copy(
                                postUploadProgress = progress.coerceIn(0.08f, 0.95f),
                                postUploadStatusMessage = when {
                                    progress < 0.35f -> "Compressing photo for fast feed loading..."
                                    progress < 0.95f -> "Uploading photo to Firebase Storage..."
                                    else -> "Saving community post..."
                                }
                            )
                        }
                    }
                )
                if (uploadRes.isFailure) {
                    val errMsg = uploadRes.exceptionOrNull()?.localizedMessage
                        ?: "Could not prepare or upload the selected photo."
                    transientState.update {
                        it.copy(
                            isPublishingPost = false,
                            postUploadProgress = 0f,
                            postUploadStatusMessage = null,
                            snackbarMessage = errMsg
                        )
                    }
                    return@launch
                }
                uploadRes.getOrNull()
            } else {
                null
            }

            transientState.update {
                it.copy(
                    postUploadProgress = 0.96f,
                    postUploadStatusMessage = "Saving to Community feed..."
                )
            }

            val authorName = profile.name.trim().ifBlank { "Vizmo Creator" }.take(80)
            val authorHandle = profile.handle.trim().ifBlank { "@vizmo_creator" }.take(60)
            val avatarPhoto = profile.avatarPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }
            val imageUrl = uploadedAsset?.imageUrl.orEmpty()
            val storagePath = uploadedAsset?.storagePath
            val aspectRatio = uploadedAsset?.imageAspectRatio
            val postType = if (imageUrl.isNotBlank()) "photo" else "text"

            val authorColorHex = uiState.value.channels.firstOrNull { it.id == uid }?.avatarColorHex ?: 0xFFFF6B1A

            val record = FirestorePhotoPost(
                postId = postId,
                type = postType,
                text = cleanText,
                caption = cleanText,
                imageUrl = imageUrl,
                storagePath = storagePath,
                imageAspectRatio = aspectRatio?.toDouble(),
                keywords = cleanTags.takeIf { it.isNotEmpty() },
                creatorId = uid,
                userId = uid,
                creatorName = authorName,
                creatorHandle = authorHandle,
                authorName = authorName,
                authorHandle = authorHandle,
                creatorAvatarColorHex = authorColorHex,
                creatorAvatarPhotoUri = avatarPhoto,
                authorAvatarPhotoUri = avatarPhoto,
                likesCount = 0L,
                commentsCount = 0L,
                status = "public",
                moderationStatus = "CLEAN"
            )

            val createRes = firestoreRepository.createPhotoPost(postId, record)
            if (createRes.isFailure) {
                val errMsg = createRes.exceptionOrNull()?.localizedMessage
                    ?: "Failed to save post to Firestore. Please retry."
                transientState.update {
                    it.copy(
                        isPublishingPost = false,
                        postUploadProgress = 0f,
                        postUploadStatusMessage = null,
                        snackbarMessage = errMsg
                    )
                }
                return@launch
            }

            val optimisticPost = CreatorPost(
                id = postId,
                creatorId = uid,
                text = cleanText,
                timeAgo = "Just now",
                likesCount = 0,
                commentsCount = 0,
                badgeLabel = if (postType == "photo") "Photo Post" else "Community",
                type = postType,
                imageUrl = imageUrl.takeIf { it.isNotBlank() },
                storagePath = storagePath,
                imageAspectRatio = aspectRatio,
                keywords = cleanTags,
                status = "public",
                moderationStatus = "CLEAN",
                creatorName = authorName,
                creatorHandle = authorHandle,
                creatorAvatarColorHex = authorColorHex,
                creatorAvatarPhotoUri = avatarPhoto,
                createdAtMillis = System.currentTimeMillis()
            )

            val successMsg = when {
                uploadedAsset != null && uploadedAsset.uploadedToFirebaseStorage ->
                    "Community photo post published!"
                uploadedAsset != null ->
                    "Community photo post published (saved with local photo preview)."
                else ->
                    "Community post published!"
            }

            transientState.update { state ->
                val stayOnOwnChannel = state.selectedCreatorProfileId == uid
                state.copy(
                    localCommunityPosts = listOf(optimisticPost) + state.localCommunityPosts.filterNot { it.id == postId },
                    isCreateSheetOpen = false,
                    createMode = CreateMode.MENU,
                    isPublishingPost = false,
                    postUploadProgress = 0f,
                    postUploadStatusMessage = null,
                    activeTab = if (stayOnOwnChannel) state.activeTab else VizmoTab.HOME,
                    selectedCategory = if (stayOnOwnChannel) state.selectedCategory else VideoCategory.COMMUNITY,
                    snackbarMessage = successMsg
                )
            }
        }
    }

    fun toggleLikeCommunityPost(postId: String) {
        val cleanId = postId.trim()
        if (cleanId.isBlank()) return
        val currentlyLiked = transientState.value.likedPostIds.contains(cleanId)
        val nextLiked = !currentlyLiked
        transientState.update { state ->
            val nextSet = if (nextLiked) state.likedPostIds + cleanId else state.likedPostIds - cleanId
            val currentDelta = state.pendingLikesDeltaByPost[cleanId] ?: 0
            val nextDelta = currentDelta + if (nextLiked) 1 else -1
            state.copy(
                likedPostIds = nextSet,
                pendingLikesDeltaByPost = state.pendingLikesDeltaByPost + (cleanId to nextDelta)
            )
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val res = firestoreRepository.togglePhotoPostLike(cleanId, liked = nextLiked)
                if (res.isSuccess) {
                    transientState.update { state ->
                        state.copy(pendingLikesDeltaByPost = state.pendingLikesDeltaByPost - cleanId)
                    }
                }
            }
        }
    }

    fun openPostComments(postId: String) {
        transientState.update { it.copy(activePostCommentsId = postId) }
    }

    fun closePostComments() {
        transientState.update { it.copy(activePostCommentsId = null) }
    }

    fun addCommunityPostComment(postId: String, rawText: String) {
        val cleanText = rawText.trim().take(1000)
        if (cleanText.isBlank()) return
        val uid = currentUserId.trim()
        if (uid.isBlank()) {
            showMessage("Please sign in with Google to comment on posts.")
            return
        }
        val profile = uiState.value.userProfile
        val authorName = profile.name.trim().ifBlank { "Vizmo Viewer" }.take(80)
        val initials = profile.avatarInitials.trim().ifBlank { "VV" }.take(4)
        val authorColorHex = uiState.value.channels.firstOrNull { it.id == uid }?.avatarColorHex ?: 0xFFFF6B1A
        val commentId = "pcmt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val optimistic = VideoComment(
            id = commentId,
            authorName = authorName,
            authorInitials = initials,
            authorColorHex = authorColorHex,
            text = cleanText,
            timeAgo = "Just now",
            likesCount = 0,
            isLiked = false,
            userId = uid,
            createdAtMillis = System.currentTimeMillis()
        )
        transientState.update { state ->
            val existing = state.localPostCommentsByPostId[postId].orEmpty()
            state.copy(
                localPostCommentsByPostId = state.localPostCommentsByPostId +
                    (postId to (listOf(optimistic) + existing))
            )
        }
        viewModelScope.launch {
            val res = firestoreRepository.addPostComment(
                postId = postId,
                comment = FirestorePostComment(
                    commentId = commentId,
                    postId = postId,
                    userId = uid,
                    authorName = authorName,
                    authorInitials = initials,
                    authorColorHex = authorColorHex,
                    text = cleanText,
                    likesCount = 0L
                )
            )
            if (res.isFailure) {
                showMessage("Could not sync comment right now. Please try again.")
            }
        }
    }

    fun deleteCommunityPost(post: CreatorPost) {
        val uid = currentUserId.trim()
        if (uid.isBlank() || post.creatorId != uid) {
            showMessage("You can only delete your own community posts.")
            return
        }
        transientState.update { state ->
            state.copy(
                deletedPostIds = state.deletedPostIds + post.id,
                localCommunityPosts = state.localCommunityPosts.filterNot { it.id == post.id },
                activePostCommentsId = if (state.activePostCommentsId == post.id) null else state.activePostCommentsId
            )
        }
        viewModelScope.launch {
            val res = firestoreRepository.deletePhotoPost(
                postId = post.id,
                imageUrl = post.imageUrl,
                storagePath = post.storagePath
            )
            if (res.isSuccess) {
                showMessage("Community post deleted.")
            } else {
                transientState.update { it.copy(deletedPostIds = it.deletedPostIds - post.id) }
                showMessage("Failed to delete post. Please check your connection.")
            }
        }
    }

    fun openExploreSheet() {
        transientState.update { it.copy(isExploreSheetOpen = true) }
    }

    fun closeExploreSheet() {
        transientState.update { it.copy(isExploreSheetOpen = false) }
    }

    fun openNotificationsSheet() {
        transientState.update { state ->
            state.copy(isNotificationsSheetOpen = true)
        }
    }

    fun closeNotificationsSheet() {
        transientState.update { it.copy(isNotificationsSheetOpen = false) }
    }

    fun openSupportSheet() {
        transientState.update { it.copy(isSupportSheetOpen = true) }
    }

    fun closeSupportSheet() {
        transientState.update {
            it.copy(
                isSupportSheetOpen = false,
                supportUploadProgress = 0f,
                supportUploadStatusMessage = null
            )
        }
    }

    fun submitSupportTicket(
        category: SupportIssueCategory,
        description: String,
        screenshotUri: Uri?,
        onSuccessReset: () -> Unit = {}
    ) {
        val cleanDescription = description.trim().take(SUPPORT_DESCRIPTION_MAX_CHARS)
        if (cleanDescription.isEmpty()) {
            showMessage("Please describe your problem before submitting.")
            return
        }
        if (transientState.value.isSubmittingSupportTicket) return

        val profile = uiState.value.userProfile
        val uid = currentUserId.ifBlank { profile.uid }.ifBlank { "guest_creator" }
        val ticketId = "ticket_${java.util.UUID.randomUUID().toString().replace("-", "").take(16)}"
        val deviceInfo = buildSupportDeviceInfo()
        val nowMillis = System.currentTimeMillis()

        transientState.update {
            it.copy(
                isSubmittingSupportTicket = true,
                supportUploadProgress = 0.1f,
                supportUploadStatusMessage = if (screenshotUri != null) {
                    "Optimizing screenshot (max 720px · <200KB)..."
                } else {
                    "Sending report to Vizmo Support..."
                }
            )
        }

        viewModelScope.launch {
            try {
                var uploadedUrl = ""
                var uploadedBase64 = ""
                var uploadedStoragePath: String? = null

                if (screenshotUri != null) {
                    val ctx = appContext
                    if (ctx != null) {
                        val uploadRes = SupportScreenshotStorageUploader.uploadSupportScreenshot(
                            context = ctx,
                            userId = uid,
                            ticketId = ticketId,
                            sourceUri = screenshotUri,
                            onProgress = { progress ->
                                transientState.update { state ->
                                    state.copy(
                                        supportUploadProgress = (progress * 0.8f).coerceIn(0.12f, 0.82f),
                                        supportUploadStatusMessage = if (progress < 0.55f) {
                                            "Compressing screenshot (<200KB JPEG)..."
                                        } else {
                                            "Encoding screenshot for support..."
                                        }
                                    )
                                }
                            }
                        )
                        uploadRes.onSuccess { asset ->
                            uploadedUrl = asset.screenshotUrl
                            uploadedBase64 = asset.screenshotBase64
                            uploadedStoragePath = asset.storagePath
                        }.onFailure { err ->
                            transientState.update {
                                it.copy(
                                    isSubmittingSupportTicket = false,
                                    supportUploadProgress = 0f,
                                    supportUploadStatusMessage = null,
                                    snackbarMessage = err.message ?: "Failed to attach screenshot. Please retry."
                                )
                            }
                            return@launch
                        }
                    }
                }

                transientState.update {
                    it.copy(
                        supportUploadProgress = 0.9f,
                        supportUploadStatusMessage = "Saving ticket to Vizmo Support..."
                    )
                }

                val cleanHandle = profile.handle.trim().let {
                    if (it.isBlank()) "@vizmo" else if (it.startsWith("@")) it else "@$it"
                }
                val firestoreTicket = FirestoreSupportTicket(
                    ticketId = ticketId,
                    uid = uid,
                    userId = uid,
                    userName = profile.name.ifBlank { "Vizmo Creator" },
                    userHandle = cleanHandle,
                    userEmail = currentUserEmail.ifBlank { profile.email },
                    category = category.label,
                    description = cleanDescription,
                    screenshotUrl = uploadedUrl,
                    screenshotBase64 = uploadedBase64,
                    storagePath = uploadedStoragePath,
                    deviceInfo = deviceInfo,
                    status = SupportTicketStatus.OPEN.firestoreValue,
                    adminReply = "",
                    replies = emptyList()
                )

                val localTicket = SupportTicket(
                    ticketId = ticketId,
                    userId = uid,
                    userName = firestoreTicket.userName,
                    userHandle = firestoreTicket.userHandle,
                    userEmail = firestoreTicket.userEmail,
                    category = category,
                    description = cleanDescription,
                    screenshotUrl = uploadedUrl,
                    screenshotBase64 = uploadedBase64,
                    storagePath = uploadedStoragePath,
                    deviceInfo = deviceInfo,
                    status = SupportTicketStatus.OPEN,
                    adminReply = "",
                    replies = emptyList(),
                    createdAtMillis = nowMillis,
                    updatedAtMillis = nowMillis
                )

                val saveResult = if (currentUserId.isNotBlank()) {
                    firestoreRepository.createSupportTicket(firestoreTicket)
                } else {
                    Result.success(Unit)
                }

                if (saveResult.isSuccess) {
                    transientState.update { state ->
                        state.copy(
                            isSubmittingSupportTicket = false,
                            supportUploadProgress = 0f,
                            supportUploadStatusMessage = null,
                            localSupportTickets = (listOf(localTicket) + state.localSupportTickets)
                                .distinctBy { it.ticketId },
                            snackbarMessage = "Support ticket sent! Track Vizmo team replies below."
                        )
                    }
                    onSuccessReset()
                } else {
                    val errMsg = saveResult.exceptionOrNull()?.localizedMessage
                        ?: "Could not submit support ticket. Please check your connection."
                    transientState.update {
                        it.copy(
                            isSubmittingSupportTicket = false,
                            supportUploadProgress = 0f,
                            supportUploadStatusMessage = null,
                            snackbarMessage = errMsg
                        )
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                transientState.update {
                    it.copy(
                        isSubmittingSupportTicket = false,
                        supportUploadProgress = 0f,
                        supportUploadStatusMessage = null,
                        snackbarMessage = e.localizedMessage ?: "Failed to submit support ticket."
                    )
                }
            }
        }
    }

    fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        transientState.update { state ->
            state.copy(
                notifications = state.notifications.map { item ->
                    if (item.id == notificationId) item.copy(isUnread = false) else item
                }
            )
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepository.markNotificationRead(currentUserId, notificationId)
            }
        }
    }

    fun markAllNotificationsRead() {
        val unreadIds = uiState.value.notifications.filter { it.isUnread }.map { it.id }
        if (unreadIds.isEmpty()) return
        transientState.update { state ->
            state.copy(notifications = state.notifications.map { it.copy(isUnread = false) })
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepository.markAllNotificationsRead(currentUserId, unreadIds)
            }
        }
    }

    fun deleteNotification(notificationId: String) {
        transientState.update { state ->
            state.copy(notifications = state.notifications.filterNot { it.id == notificationId })
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                firestoreRepository.deleteNotification(currentUserId, notificationId)
            }
        }
    }

    private suspend fun dispatchMilestoneAlert(
        recipientUid: String,
        milestoneKey: String,
        title: String,
        message: String,
        videoId: String? = null,
        channelId: String? = null
    ) {
        if (recipientUid.isBlank() || recipientUid == "guest_creator") return
        val notifId = "ms_${milestoneKey}"
        firestoreRepository.createNotificationIfAbsent(
            recipientUid = recipientUid,
            notification = FirestoreUserNotification(
                notificationId = notifId,
                recipientUserId = recipientUid,
                actorUserId = currentUserId.ifBlank { recipientUid },
                actorName = "Vizmo Studio",
                actorColorHex = 0xFFFF6600,
                type = "MILESTONE",
                title = title,
                message = message,
                videoId = videoId,
                channelId = channelId,
                unread = true
            )
        )
    }

    fun openVideoOptions(videoId: String) {
        transientState.update { it.copy(optionsMenuVideoId = videoId) }
    }

    fun closeVideoOptions() {
        transientState.update { it.copy(optionsMenuVideoId = null) }
    }

    fun openShortComments(shortId: String) {
        transientState.update { it.copy(activeShortCommentsId = shortId) }
    }

    fun closeShortComments() {
        transientState.update { it.copy(activeShortCommentsId = null) }
    }

    fun requestDeleteMedia(item: CreatorMediaItem) {
        transientState.update {
            it.copy(
                optionsMenuVideoId = null,
                deleteTargetMedia = DeleteMediaTarget(
                    id = item.id,
                    title = item.title,
                    isShort = item.isShort
                )
            )
        }
    }

    fun requestDeleteVideo(video: VideoItem) {
        val isOwn = video.ownerUid.isNotBlank() &&
            (video.ownerUid == currentUserId || (currentUserId.isBlank() && video.ownerUid == "guest_creator"))
        if (!isOwn) {
            showMessage("You can only delete your own uploaded videos")
            return
        }
        transientState.update {
            it.copy(
                optionsMenuVideoId = null,
                deleteTargetMedia = DeleteMediaTarget(
                    id = video.id,
                    title = video.title,
                    isShort = false
                )
            )
        }
    }

    fun requestDeleteShort(shortItem: ShortItem) {
        val isOwn = shortItem.ownerUid.isNotBlank() &&
            (shortItem.ownerUid == currentUserId || (currentUserId.isBlank() && shortItem.ownerUid == "guest_creator"))
        if (!isOwn) {
            showMessage("You can only delete your own uploaded Shorts")
            return
        }
        transientState.update {
            it.copy(
                deleteTargetMedia = DeleteMediaTarget(
                    id = shortItem.id,
                    title = shortItem.title,
                    isShort = true
                )
            )
        }
    }

    fun dismissDeleteDialog() {
        transientState.update {
            it.copy(
                deleteTargetMedia = null,
                isDeletingMedia = false
            )
        }
    }

    fun confirmDeleteMedia() {
        val target = transientState.value.deleteTargetMedia ?: return
        if (transientState.value.isDeletingMedia) return
        transientState.update { it.copy(isDeletingMedia = true) }
        viewModelScope.launch {
            val remoteResult = if (currentUserId.isNotBlank()) {
                firestoreRepository.deleteUserVideo(videoId = target.id, ownerUid = currentUserId)
            } else {
                Result.success(Unit)
            }
            if (remoteResult.isSuccess) {
                val label = if (target.isShort) "Short" else "video"
                transientState.update { state ->
                    val nextDeleted = state.deletedMediaIds + target.id
                    val closingActive = state.activeVideoId == target.id
                    state.copy(
                        deletedMediaIds = nextDeleted,
                        videos = state.videos.filterNot { it.id == target.id },
                        shorts = state.shorts.filterNot { it.id == target.id },
                        activeVideoId = if (closingActive) null else state.activeVideoId,
                        isPlayerExpanded = if (closingActive) false else state.isPlayerExpanded,
                        isPlayerFullscreen = if (closingActive) false else state.isPlayerFullscreen,
                        inlinePlayingVideoId = if (state.inlinePlayingVideoId == target.id) null else state.inlinePlayingVideoId,
                        optionsMenuVideoId = if (state.optionsMenuVideoId == target.id) null else state.optionsMenuVideoId,
                        activeShortCommentsId = if (state.activeShortCommentsId == target.id) null else state.activeShortCommentsId,
                        selectedShortId = if (state.selectedShortId == target.id) null else state.selectedShortId,
                        deleteTargetMedia = null,
                        isDeletingMedia = false,
                        snackbarMessage = "Deleted $label \"${target.title.take(36)}\""
                    )
                }
            } else {
                val errMsg = remoteResult.exceptionOrNull()?.localizedMessage ?: "Permission denied or network issue"
                transientState.update {
                    it.copy(
                        deleteTargetMedia = null,
                        isDeletingMedia = false,
                        snackbarMessage = "Could not delete: $errMsg"
                    )
                }
            }
        }
    }

    fun publishUserVideo(
        title: String,
        description: String,
        uploadCategory: UploadContentCategory,
        location: String?,
        tags: List<String>,
        mediaUri: Uri?,
        mediaDisplayName: String? = null,
        isLive: Boolean = false,
        customThumbnailUri: String? = null,
        durationLabel: String? = null,
        isPaidPartnership: Boolean = false,
        sponsorBrandName: String? = null
    ) {
        val snapshot = uiState.value
        val profile = snapshot.userProfile
        if (profile.accountSuspended || profile.strikeCount >= 3) {
            transientState.update {
                it.copy(
                    isCreateSheetOpen = false,
                    uploadModerationAlert = UploadModerationAlert(
                        decisionCode = "blocked_policy_violation",
                        violationCategoryLabel = "Account Suspended (3/3 Strikes)",
                        reason = profile.suspensionReason.ifBlank {
                            "Uploads are disabled because your account has reached 3 policy/copyright strikes."
                        },
                        strikeCount = profile.strikeCount.coerceAtLeast(3),
                        accountSuspended = true,
                        monetizationDisabled = true,
                        isServiceError = false
                    )
                )
            }
            return
        }
        if (containsExternalLink(title) ||
            containsExternalLink(description) ||
            containsExternalLink(location.orEmpty()) ||
            tags.any { containsExternalLink(it) }
        ) {
            showMessage("External URLs are not permitted — upload original content only")
            return
        }

        if (!isLive && mediaUri == null) {
            showMessage("Please select an original video file from your device")
            return
        }

        if (!isLive && uploadCategory.isShortsCategory) {
            publishUserShort(
                title = title,
                caption = description,
                uploadCategory = uploadCategory,
                location = location,
                tags = tags,
                mediaUri = mediaUri,
                mediaDisplayName = mediaDisplayName,
                customThumbnailUri = customThumbnailUri,
                durationLabel = durationLabel,
                isPaidPartnership = isPaidPartnership,
                sponsorBrandName = sponsorBrandName
            )
            return
        }

        val creatorId = currentUserId.ifBlank { "guest_creator" }
        val cleanTitle = title.trim().take(200).ifEmpty {
            if (isLive) "Live Creator Studio Session" else "My Vizmo Creator Upload"
        }
        val cleanLocation = location?.trim()?.take(120)?.takeIf { it.isNotBlank() }
        val cleanDesc = description.trim().take(2000).ifBlank {
            "Original upload created in Vizmo Studio."
        }
        val fileLabel = mediaDisplayName?.trim()?.take(160)?.takeIf { it.isNotBlank() }
            ?: mediaUri?.lastPathSegment?.take(160)
        val directUriString = mediaUri?.toString()
        val resolvedThumbnailUrl = customThumbnailUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }
            ?: directUriString

        // Cross-creator-only copyright comparison: NEVER compare against the uploading creator's own videos or Shorts
        val otherCreatorCatalog = VizmoSearchHelper.collectOtherCreatorCatalogForCopyrightCheck(
            uploadingCreatorUid = creatorId,
            videos = snapshot.videos,
            shorts = snapshot.shorts
        )

        val indexedSearch = VizmoSearchHelper.buildKeywordsAndSearchableText(
            rawTags = tags,
            title = cleanTitle,
            description = cleanDesc,
            categoryLabel = uploadCategory.displayLabel,
            feedCategoryLabel = uploadCategory.feedCategory.label,
            location = cleanLocation,
            isShorts = false,
            creatorName = profile.name,
            creatorHandle = profile.handle,
            isDisallowedUrl = ::containsExternalLink
        )
        val cleanKeywords = indexedSearch.keywords

        val creatorChannel = Channel(
            id = creatorId,
            name = profile.name,
            handle = profile.handle,
            subscriberCountLabel = profile.subscriberCountLabel,
            avatarColorHex = 0xFFFF6600,
            isVerified = true,
            isLiveNow = isLive,
            hasNewContent = true,
            subscriberCount = profile.subscriberCount,
            totalViews = profile.totalViews,
            shortsViews = profile.shortsViews,
            watchHours = profile.watchHours,
            shortsMonetized = profile.shortsMonetized,
            longFormatMonetized = profile.longFormatMonetized
        )
        val nowMillis = System.currentTimeMillis()
        val docId = "vid_user_$nowMillis"
        val resolvedDuration = when {
            isLive -> "LIVE"
            !durationLabel.isNullOrBlank() -> durationLabel.trim().take(24)
            else -> "ORIGINAL"
        }
        val livePlaceholderUrl = "vizmo://live-stream/$docId"
        val fallbackUrl = when {
            !directUriString.isNullOrBlank() -> directUriString
            isLive -> livePlaceholderUrl
            else -> "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4"
        }
        val videoUrl = directUriString ?: fallbackUrl
        val resolvedCategory = if (isLive) VideoCategory.LIVE else uploadCategory.feedCategory

        val cleanTags = VizmoSearchHelper.sanitizeTagsWithinCharLimit(
            rawTags = tags,
            maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
            normalizeForStorage = true,
            isDisallowed = ::containsExternalLink
        )
        val titleLower = VizmoSearchHelper.normalizeUnicode(cleanTitle).take(200)

        val newVideo = VideoItem(
            id = docId,
            youtubeVideoId = null,
            title = cleanTitle,
            channel = creatorChannel,
            thumbnailUri = resolvedThumbnailUrl,
            videoUrl = videoUrl,
            fallbackStreamUrl = fallbackUrl,
            durationLabel = resolvedDuration,
            viewsCountLabel = if (isLive) "LIVE now" else "0 views",
            timeAgoLabel = if (isLive) "Streaming now" else "Just now",
            category = resolvedCategory,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 0L,
            watchSeconds = 0L,
            isLive = isLive,
            isToday = true,
            liveViewersLabel = if (isLive) "LIVE" else null,
            description = cleanDesc,
            baseLikesCount = 0,
            subtitleBadge = if (isLive) "LIVE" else "ORIGINAL",
            accentGradientColors = listOf(0xFF261206, 0xFFFF6600),
            keywords = cleanKeywords,
            location = cleanLocation,
            uploadCategoryLabel = uploadCategory.displayLabel,
            originalFileName = fileLabel,
            isUserUploaded = true,
            ownerUid = creatorId,
            createdAtMillis = nowMillis,
            isPaidPartnership = isPaidPartnership,
            sponsorBrandName = if (isPaidPartnership) BrandCollabValidator.sanitizeSponsorBrandName(sponsorBrandName) else null,
            tags = cleanTags,
            titleLowercase = titleLower,
            status = "public",
            isPublic = true,
            moderationStatus = "CLEAN"
        )

        val liveSession = if (isLive) {
            ActiveLiveBroadcastSession(
                videoId = docId,
                title = cleanTitle,
                categoryLabel = uploadCategory.displayLabel,
                location = cleanLocation,
                startedAtMillis = nowMillis,
                isSyncedToCloud = currentUserId.isBlank()
            )
        } else null

        transientState.update { state ->
            val updatedChannels = if (state.channels.any { it.id == creatorChannel.id }) {
                state.channels.map { existing ->
                    if (existing.id == creatorChannel.id && isLive) {
                        existing.copy(isLiveNow = true, hasNewContent = true)
                    } else existing
                }
            } else {
                listOf(creatorChannel) + state.channels
            }
            state.copy(
                videos = listOf(newVideo) + state.videos,
                channels = updatedChannels,
                isCreateSheetOpen = false,
                createMode = CreateMode.MENU,
                isRunningUploadSafetyCheck = false,
                uploadSafetyStatusMessage = null,
                activeVideoId = if (isLive) null else state.activeVideoId,
                isPlayerExpanded = if (isLive) false else state.isPlayerExpanded,
                activeLiveBroadcast = liveSession ?: state.activeLiveBroadcast,
                activeTab = VizmoTab.HOME,
                selectedCategory = VideoCategory.ALL,
                snackbarMessage = when {
                    isLive -> "You are LIVE on Vizmo!"
                    currentUserId.isBlank() -> "Video published to preview feed"
                    else -> "Uploading video to Vizmo feed..."
                }
            )
        }

        viewModelScope.launch {
            val fingerprint = if (!isLive && !directUriString.isNullOrBlank()) {
                withContext(Dispatchers.IO) {
                    VizmoSearchHelper.computeVideoFingerprint(
                        context = appContext,
                        videoUriString = directUriString,
                        displayName = fileLabel,
                        durationLabel = resolvedDuration
                    )
                }
            } else {
                VizmoSearchHelper.VideoFingerprintResult()
            }

            if (fingerprint.videoHash != null || fingerprint.contentFingerprint != null) {
                transientState.update { st ->
                    st.copy(
                        videos = st.videos.map { v ->
                            if (v.id == docId) {
                                v.copy(
                                    videoHash = fingerprint.videoHash,
                                    contentFingerprint = fingerprint.contentFingerprint
                                )
                            } else v
                        }
                    )
                }
            }

            // Cross-creator-only lookup against Firestore BEFORE saving (never matches uploader's own videos)
            val remoteCrossCreatorMatch = if (!isLive && currentUserId.isNotBlank()) {
                firestoreRepository.findCrossCreatorCopyrightMatch(
                    uploaderUid = currentUserId,
                    videoHash = fingerprint.videoHash,
                    contentFingerprint = fingerprint.contentFingerprint
                )
            } else null

            val combinedOtherHashes = buildSet {
                addAll(otherCreatorCatalog.videoHashes)
                remoteCrossCreatorMatch?.videoHash?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
            val combinedOtherFingerprints = buildSet {
                addAll(otherCreatorCatalog.contentFingerprints)
                remoteCrossCreatorMatch?.contentFingerprint?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }

            val postUploadModerationRequest = UploadModerationRequest(
                title = cleanTitle,
                description = cleanDesc,
                categoryLabel = uploadCategory.displayLabel,
                tags = cleanTags,
                originalFileName = fileLabel,
                isShort = false,
                thumbnailUri = customThumbnailUri?.trim()?.takeIf { it.isNotBlank() },
                uploaderUserId = creatorId,
                videoHash = fingerprint.videoHash,
                contentFingerprint = fingerprint.contentFingerprint,
                mediaMetadataHints = fingerprint.metadataHints,
                existingCatalogTitles = otherCreatorCatalog.titles,
                existingFileNames = otherCreatorCatalog.fileNames,
                existingOtherCreatorHashes = combinedOtherHashes,
                existingOtherCreatorFingerprints = combinedOtherFingerprints
            )

            if (currentUserId.isNotBlank()) {
                val cloudflareLiveInput = if (isLive && com.example.data.VizmoMediaCdnManager.isCloudflareLiveConfigured()) {
                    com.example.data.VizmoMediaCdnManager.createCloudflareLiveInput(
                        streamTitle = cleanTitle,
                        creatorId = creatorId
                    )
                } else null
                val publishedVideoUrl = cloudflareLiveInput?.hlsPlaybackUrl
                    ?.takeIf { it.isNotBlank() }
                    ?: videoUrl
                if (cloudflareLiveInput != null) {
                    transientState.update { st ->
                        st.copy(
                            videos = st.videos.map { v ->
                                if (v.id == docId) v.copy(videoUrl = publishedVideoUrl) else v
                            }
                        )
                    }
                }
                val record = FirestoreVideoRecord(
                    userId = currentUserId,
                    creatorId = creatorId,
                    creatorName = profile.name,
                    creatorHandle = profile.handle,
                    creatorAvatarColorHex = 0xFFFF6600,
                    title = cleanTitle,
                    titleLowercase = titleLower,
                    description = cleanDesc,
                    videoUrl = publishedVideoUrl,
                    fallbackStreamUrl = fallbackUrl,
                    youtubeVideoId = null,
                    thumbnailUrl = resolvedThumbnailUrl,
                    formatType = VideoFormatType.LONG_FORMAT.name,
                    category = resolvedCategory.name,
                    visibility = "PUBLIC",
                    status = "public",
                    isPublic = true,
                    viewCount = 0L,
                    watchSeconds = 0L,
                    baseLikesCount = 0L,
                    durationLabel = resolvedDuration,
                    liveStream = isLive,
                    subtitleBadge = if (isLive) "LIVE" else "ORIGINAL",
                    location = cleanLocation,
                    uploadCategory = uploadCategory.displayLabel,
                    originalFileName = fileLabel,
                    originalUpload = true,
                    keywords = cleanKeywords,
                    tags = cleanTags,
                    searchableText = indexedSearch.searchableText,
                    videoHash = fingerprint.videoHash,
                    contentFingerprint = fingerprint.contentFingerprint,
                    moderationStatus = "CLEAN",
                    paidPartnership = isPaidPartnership,
                    sponsorBrandName = if (isPaidPartnership) BrandCollabValidator.sanitizeSponsorBrandName(sponsorBrandName) else null
                )
                val res = firestoreRepository.publishVideoRecord(docId, record)
                if (res.isSuccess) {
                    if (isLive) {
                        transientState.update { st ->
                            val active = st.activeLiveBroadcast
                            if (active?.videoId == docId) {
                                st.copy(activeLiveBroadcast = active.copy(isSyncedToCloud = true, syncErrorMessage = null))
                            } else st
                        }
                    }
                    val sentCount = firestoreRepository.notifyFollowersOfNewUpload(
                        creatorUid = creatorId,
                        creatorName = profile.name,
                        creatorColorHex = 0xFFFF6600,
                        videoId = docId,
                        videoTitle = cleanTitle,
                        isShort = false
                    ).getOrNull() ?: 0
                    val uploadCount = uiState.value.userUploadedTimeline.size
                    if (uploadCount == 1 || uploadCount == 5 || uploadCount == 10) {
                        dispatchMilestoneAlert(
                            recipientUid = currentUserId,
                            milestoneKey = "uploads_$uploadCount",
                            title = if (uploadCount == 1) "Milestone: First Upload Published!" else "Milestone: $uploadCount Videos Published!",
                            message = "\"$cleanTitle\" is live in the Initial Testing Pool.",
                            videoId = docId,
                            channelId = currentUserId
                        )
                    }
                    showMessage(
                        when {
                            isLive -> "LIVE session synced — push alert sent to followers!"
                            sentCount > 0 -> "Video uploaded & synced — notified $sentCount followers!"
                            else -> "Original video uploaded to Vizmo feed!"
                        }
                    )
                } else {
                    val errMsg = res.exceptionOrNull()?.localizedMessage ?: "Cloud sync retry pending"
                    if (isLive) {
                        transientState.update { st ->
                            val active = st.activeLiveBroadcast
                            if (active?.videoId == docId) {
                                st.copy(activeLiveBroadcast = active.copy(isSyncedToCloud = false, syncErrorMessage = errMsg))
                            } else st
                        }
                    }
                    showMessage("Saved locally — cloud sync retry pending")
                }
            }

            // Do NOT run copyright/post-upload takedown checks during live camera broadcasts (Go Live)
            // so live sessions stream smoothly without false 2-3s copyright popups or interruptions.
            if (!isLive) {
                launchPostUploadSafetyAndCopyrightCheck(
                    mediaId = docId,
                    mediaTitle = cleanTitle,
                    isShort = false,
                    request = postUploadModerationRequest
                )
            }
        }
    }

    fun endLiveBroadcast(
        elapsedSeconds: Long,
        recordedVideoFilePath: String? = null,
        recordedThumbnailFilePath: String? = null
    ) {
        val activeSession = transientState.value.activeLiveBroadcast ?: return
        val elapsedLabel = formatPreviewMillis(elapsedSeconds.coerceAtLeast(1L) * 1000L)
        val videoId = activeSession.videoId
        val creatorId = currentUserId.ifBlank { "guest_creator" }
        val endedAtMillis = System.currentTimeMillis()
        val expiresAtMillis = VizmoSearchHelper.computeLiveReplayExpiresAtMillis(endedAtMillis)
        val recordedVideoFile = recordedVideoFilePath?.takeIf { it.isNotBlank() }?.let { java.io.File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
        val recordedThumbFile = recordedThumbnailFilePath?.takeIf { it.isNotBlank() }?.let { java.io.File(it) }
            ?.takeIf { it.exists() && it.length() > 0L }
        val localVideoUri = recordedVideoFile?.let { android.net.Uri.fromFile(it).toString() }
        val localThumbUri = recordedThumbFile?.let { android.net.Uri.fromFile(it).toString() }

        transientState.update { state ->
            state.copy(
                activeLiveBroadcast = null,
                endedLiveDurationByVideoId = state.endedLiveDurationByVideoId + (videoId to elapsedLabel),
                endedLiveExpiresAtByVideoId = state.endedLiveExpiresAtByVideoId + (videoId to expiresAtMillis),
                endedLiveVideoUrlByVideoId = if (localVideoUri != null) {
                    state.endedLiveVideoUrlByVideoId + (videoId to localVideoUri)
                } else state.endedLiveVideoUrlByVideoId,
                pendingThumbnailByMediaId = if (localThumbUri != null) {
                    state.pendingThumbnailByMediaId + (videoId to localThumbUri)
                } else state.pendingThumbnailByMediaId,
                videos = state.videos.map { video ->
                    if (video.id == videoId) {
                        video.copy(
                            videoUrl = localVideoUri ?: video.videoUrl,
                            fallbackStreamUrl = localVideoUri ?: video.fallbackStreamUrl,
                            thumbnailUri = localThumbUri ?: video.thumbnailUri,
                            isLive = false,
                            isLiveReplay = true,
                            liveEndedAtMillis = endedAtMillis,
                            expiresAtMillis = expiresAtMillis,
                            liveReplayExpired = false,
                            durationLabel = elapsedLabel,
                            subtitleBadge = "LIVE REPLAY",
                            timeAgoLabel = "Streamed just now",
                            liveViewersLabel = null
                        )
                    } else video
                },
                channels = state.channels.map { ch ->
                    if (ch.id == creatorId) ch.copy(isLiveNow = false) else ch
                },
                snackbarMessage = if (recordedVideoFile != null) {
                    "Live ended ($elapsedLabel) · Uploading replay to Firebase Storage (7-day retention)…"
                } else {
                    "Live broadcast ended ($elapsedLabel) · Replay saved for 7 days."
                }
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            var finalVideoUrl: String? = localVideoUri
            var finalThumbnailUrl: String? = localThumbUri
            var finalStoragePath: String? = null
            var uploadedToStorage = false

            val ctx = appContext
            if (ctx != null && recordedVideoFile != null) {
                val uploadRes = LiveReplayStorageAndDownloadManager.uploadLiveReplayRecording(
                    context = ctx,
                    userId = creatorId,
                    liveId = videoId,
                    recordedVideoFile = recordedVideoFile,
                    recordedThumbnailFile = recordedThumbFile
                )
                uploadRes.getOrNull()?.let { uploaded ->
                    finalVideoUrl = uploaded.videoUrl
                    finalThumbnailUrl = uploaded.thumbnailUrl ?: localThumbUri
                    finalStoragePath = uploaded.storagePath
                    uploadedToStorage = uploaded.uploadedToFirebaseStorage
                }
            }

            if (finalVideoUrl != null || finalThumbnailUrl != null || finalStoragePath != null) {
                transientState.update { state ->
                    state.copy(
                        endedLiveVideoUrlByVideoId = if (finalVideoUrl != null) {
                            state.endedLiveVideoUrlByVideoId + (videoId to finalVideoUrl!!)
                        } else state.endedLiveVideoUrlByVideoId,
                        endedLiveStoragePathByVideoId = if (finalStoragePath != null) {
                            state.endedLiveStoragePathByVideoId + (videoId to finalStoragePath!!)
                        } else state.endedLiveStoragePathByVideoId,
                        pendingThumbnailByMediaId = if (finalThumbnailUrl != null) {
                            state.pendingThumbnailByMediaId + (videoId to finalThumbnailUrl!!)
                        } else state.pendingThumbnailByMediaId,
                        videos = state.videos.map { video ->
                            if (video.id == videoId) {
                                video.copy(
                                    videoUrl = finalVideoUrl ?: video.videoUrl,
                                    fallbackStreamUrl = finalVideoUrl ?: video.fallbackStreamUrl,
                                    thumbnailUri = finalThumbnailUrl ?: video.thumbnailUri,
                                    storagePath = finalStoragePath ?: video.storagePath
                                )
                            } else video
                        }
                    )
                }
            }

            if (currentUserId.isNotBlank()) {
                val res = firestoreRepository.endLiveBroadcast(
                    videoId = videoId,
                    elapsedDurationLabel = elapsedLabel,
                    endedAtMillis = endedAtMillis,
                    expiresAtMillis = expiresAtMillis,
                    videoUrl = finalVideoUrl,
                    thumbnailUrl = finalThumbnailUrl,
                    storagePath = finalStoragePath
                )
                if (res.isSuccess) {
                    if (recordedVideoFile != null) {
                        showMessage(
                            if (uploadedToStorage) {
                                "Live replay uploaded ($elapsedLabel) · Available to play & download for 7 days."
                            } else {
                                "Live replay saved ($elapsedLabel) · Ready to play & download for 7 days."
                            }
                        )
                    }
                } else {
                    showMessage("Broadcast ended locally — cloud status update failed: ${res.exceptionOrNull()?.localizedMessage ?: "Network issue"}")
                }
            }
        }
    }

    /**
     * Automatically removes expired live replays (>= 7 days after stream end) from both
     * Firebase Storage and Firestore whenever the app loads, feeds are fetched, or a profile/studio is opened.
     * NEVER touches creator financial records, live gift earnings, or payout history.
     */
    fun runLiveReplayAutoCleanup() {
        val nowMillis = System.currentTimeMillis()
        // 1. Immediately prune any expired live replays from local in-memory state so they disappear instantly.
        val locallyExpiredIds = transientState.value.videos
            .filter { it.isExpiredLiveReplay(nowMillis) }
            .map { it.id }
            .toSet()
        if (locallyExpiredIds.isNotEmpty()) {
            transientState.update { state ->
                state.copy(
                    deletedMediaIds = state.deletedMediaIds + locallyExpiredIds,
                    videos = state.videos.filterNot { locallyExpiredIds.contains(it.id) },
                    activeVideoId = state.activeVideoId?.takeUnless { locallyExpiredIds.contains(it) },
                    isPlayerExpanded = if (state.activeVideoId != null && locallyExpiredIds.contains(state.activeVideoId)) false else state.isPlayerExpanded
                )
            }
        }

        if (currentUserId.isBlank()) return
        if (!isRunningLiveReplayCleanup.compareAndSet(false, true)) return

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val cleanupRes = firestoreRepository.cleanupExpiredLiveReplaysForOwner(
                    ownerUid = currentUserId,
                    nowMillis = nowMillis
                )
                val cleanedIds = cleanupRes.getOrNull().orEmpty()
                if (cleanedIds.isNotEmpty()) {
                    processedExpiredLiveReplayIds.addAll(cleanedIds)
                    transientState.update { state ->
                        state.copy(
                            deletedMediaIds = state.deletedMediaIds + cleanedIds,
                            videos = state.videos.filterNot { cleanedIds.contains(it.id) },
                            activeVideoId = state.activeVideoId?.takeUnless { cleanedIds.contains(it) },
                            isPlayerExpanded = if (state.activeVideoId != null && cleanedIds.contains(state.activeVideoId)) false else state.isPlayerExpanded
                        )
                    }
                    android.util.Log.d(
                        "VizmoViewModel",
                        "Auto-deleted ${cleanedIds.size} expired 7-day live replay(s); financial/gift/payout records preserved."
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.d("VizmoViewModel", "Live replay cleanup skipped safely: ${t.message}")
            } finally {
                isRunningLiveReplayCleanup.set(false)
            }
        }
    }

    /**
     * Continuously watches live replay records owned by the current creator and triggers automatic
     * cleanup the moment any replay reaches its 7-day expiration timestamp.
     */
    private fun observeExpiredLiveReplays() {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            try {
                firestoreRepository.observeCreatorVideos(currentUserId).collect { result ->
                    val records = result.getOrNull().orEmpty()
                    val nowMillis = System.currentTimeMillis()
                    val expiredOwnerReplays = records.filter { rec ->
                        rec.isExpiredLiveReplay(nowMillis) &&
                            rec.id.isNotBlank() &&
                            !(rec.liveReplayExpired &&
                                rec.storagePath.isNullOrBlank() &&
                                !LiveReplayStorageAndDownloadManager.isFirebaseStorageUrl(rec.videoUrl) &&
                                !LiveReplayStorageAndDownloadManager.isFirebaseStorageUrl(rec.thumbnailUrl)) &&
                            processedExpiredLiveReplayIds.add(rec.id)
                    }
                    expiredOwnerReplays.forEach { rec ->
                        launch(Dispatchers.IO) {
                            runCatching {
                                firestoreRepository.cleanupExpiredLiveReplayDocument(
                                    videoId = rec.id,
                                    ownerUid = currentUserId,
                                    videoUrl = rec.videoUrl,
                                    storagePath = rec.storagePath,
                                    thumbnailUrl = rec.thumbnailUrl
                                )
                            }
                            transientState.update { state ->
                                state.copy(
                                    deletedMediaIds = state.deletedMediaIds + rec.id,
                                    videos = state.videos.filterNot { it.id == rec.id },
                                    activeVideoId = state.activeVideoId?.takeUnless { it == rec.id }
                                )
                            }
                        }
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.d("VizmoViewModel", "Live replay expiry observer stopped safely: ${t.message}")
            }
        }
    }

    fun downloadLiveReplay(item: CreatorMediaItem) {
        when (item) {
            is CreatorMediaItem.LongVideo -> downloadLiveReplay(item.video)
            is CreatorMediaItem.ShortClip -> showMessage("Shorts are stored permanently and do not expire.")
        }
    }

    /**
     * Downloads the creator's own live replay video directly to device storage (Movies/Vizmo Live Replays)
     * within the 7-day retention window so they can edit and re-post permanently with zero copyright flags.
     */
    fun downloadLiveReplay(video: VideoItem) {
        val context = appContext
        if (context == null) {
            showMessage("Unable to access device storage on this screen.")
            return
        }
        val isOwnReplay = video.isUserUploaded ||
            (currentUserId.isNotBlank() && (video.ownerUid == currentUserId || video.channel.id == currentUserId))
        if (!isOwnReplay) {
            showMessage("Only the creator who hosted this live stream can download the live replay.")
            return
        }
        if (video.isExpiredLiveReplay()) {
            runLiveReplayAutoCleanup()
            showMessage("This live replay has passed its 7-day retention window and has been removed.")
            return
        }
        if (transientState.value.downloadingLiveReplayIds.contains(video.id)) {
            showMessage("Download already in progress…")
            return
        }

        transientState.update { state ->
            state.copy(
                downloadingLiveReplayIds = state.downloadingLiveReplayIds + video.id,
                snackbarMessage = "Downloading live replay to device storage…"
            )
        }

        viewModelScope.launch(Dispatchers.IO) {
            val result = LiveReplayStorageAndDownloadManager.downloadLiveReplayToDevice(
                context = context,
                videoId = video.id,
                title = video.title,
                videoUrl = video.videoUrl,
                fallbackStreamUrl = video.fallbackStreamUrl
            )
            transientState.update { state ->
                val remainingDownloading = state.downloadingLiveReplayIds - video.id
                if (result.isSuccess) {
                    val saved = result.getOrThrow()
                    state.copy(
                        downloadingLiveReplayIds = remainingDownloading,
                        downloadedLiveReplayIds = state.downloadedLiveReplayIds + video.id,
                        snackbarMessage = "Saved ${saved.displayName} to ${saved.savedFolderLabel} · Edit & re-post anytime with 0 copyright flags."
                    )
                } else {
                    state.copy(
                        downloadingLiveReplayIds = remainingDownloading,
                        snackbarMessage = "Download failed: ${result.exceptionOrNull()?.localizedMessage ?: "Please check your connection and retry."}"
                    )
                }
            }
        }
    }

    fun openEditThumbnailForVideo(video: VideoItem) {
        transientState.update {
            it.copy(
                editingThumbnailTarget = ThumbnailEditTarget(
                    mediaId = video.id,
                    title = video.title,
                    isShort = false,
                    currentThumbnailUri = video.thumbnailUri,
                    accentGradientColors = video.accentGradientColors
                )
            )
        }
    }

    fun openEditThumbnailForShort(shortItem: ShortItem) {
        transientState.update {
            it.copy(
                editingThumbnailTarget = ThumbnailEditTarget(
                    mediaId = shortItem.id,
                    title = shortItem.title,
                    isShort = true,
                    currentThumbnailUri = shortItem.coverUri ?: shortItem.resolvedCoverUrl,
                    accentGradientColors = shortItem.coverGradient
                )
            )
        }
    }

    fun openEditThumbnail(item: CreatorMediaItem) {
        when (item) {
            is CreatorMediaItem.LongVideo -> openEditThumbnailForVideo(item.video)
            is CreatorMediaItem.ShortClip -> openEditThumbnailForShort(item.short)
        }
    }

    fun closeEditThumbnail() {
        transientState.update { it.copy(editingThumbnailTarget = null) }
    }

    fun openLiveGiftPicker(videoId: String) {
        if (videoId.isBlank()) return
        transientState.update { it.copy(giftPickerVideoId = videoId) }
    }

    fun closeLiveGiftPicker() {
        transientState.update { it.copy(giftPickerVideoId = null) }
    }

    fun initiateLiveCheerCheckout(
        videoId: String,
        gift: VirtualGiftOption,
        message: String = ""
    ) {
        val snapshot = uiState.value
        val targetVideo = snapshot.videos.firstOrNull { it.id == videoId }
        val activeBroadcast = snapshot.activeLiveBroadcast?.takeIf { it.videoId == videoId }
        val profile = snapshot.userProfile
        val senderUid = currentUserId.ifBlank { profile.uid.ifBlank { "guest_creator" } }
        val senderName = profile.name.ifBlank { "Vizmo Viewer" }
        val creatorId = targetVideo?.channel?.id
            ?: if (activeBroadcast != null) senderUid else "guest_creator"
        val creatorName = targetVideo?.channel?.name
            ?: if (activeBroadcast != null) senderName else "Vizmo Creator"
        val streamTitle = targetVideo?.title ?: activeBroadcast?.title ?: "Live Stream"
        val cleanMessage = message.trim().take(140)

        viewModelScope.launch {
            if (cleanMessage.isNotBlank()) {
                transientState.update { it.copy(isCheckingCommentSafety = true) }
                when (val verdict = safetyModerationService.moderateComment(cleanMessage, "Live Stream Cheer Message")) {
                    is CommentModerationResult.Blocked -> {
                        handleBlockedComment(
                            videoId = videoId,
                            mediaType = "LIVE_STREAM",
                            authorProfile = profile,
                            commentText = cleanMessage,
                            blocked = verdict
                        )
                        return@launch
                    }
                    is CommentModerationResult.Error -> {
                        transientState.update { it.copy(isCheckingCommentSafety = false) }
                        if (!verdict.isAppCheckOrServiceUnavailable) {
                            android.util.Log.w("VizmoSafety", "Live cheer message safety check returned error: ${verdict.message}")
                        }
                    }
                    is CommentModerationResult.Allowed -> {
                        transientState.update { it.copy(isCheckingCommentSafety = false) }
                    }
                }
            }

            transientState.update { state ->
                state.copy(
                    giftPickerVideoId = null,
                    checkoutErrorMessage = null,
                    isProcessingCheckout = false,
                    activeCheckoutRequest = AutomatedCheckoutRequest.LiveCheerCheckout(
                        videoId = videoId,
                        streamTitle = streamTitle,
                        creatorId = creatorId,
                        creatorName = creatorName,
                        gift = gift,
                        shoutoutMessage = cleanMessage
                    )
                )
            }
        }
    }

    fun openChannelMembershipSheet(channelId: String) {
        if (channelId.isBlank()) return
        transientState.update { it.copy(membershipSheetChannelId = channelId) }
    }

    fun closeChannelMembershipSheet() {
        transientState.update { it.copy(membershipSheetChannelId = null) }
    }

    fun initiateMembershipCheckout(
        channelId: String,
        tier: ChannelMembershipTier
    ) {
        val snapshot = uiState.value
        val targetChannel = snapshot.channels.firstOrNull { it.id == channelId }
            ?: snapshot.videos.firstOrNull { it.channel.id == channelId }?.channel
            ?: return
        transientState.update { state ->
            state.copy(
                membershipSheetChannelId = null,
                checkoutErrorMessage = null,
                isProcessingCheckout = false,
                activeCheckoutRequest = AutomatedCheckoutRequest.ChannelMembershipCheckout(
                    channelId = targetChannel.id,
                    channelHandle = targetChannel.handle,
                    creatorId = targetChannel.id,
                    creatorName = targetChannel.name,
                    tier = tier
                )
            )
        }
    }

    fun cancelChannelMembership(channelId: String) {
        if (channelId.isBlank()) return
        val channelName = uiState.value.channels.firstOrNull { it.id == channelId }?.name ?: "Creator"
        transientState.update { state ->
            state.copy(
                membershipSheetChannelId = null,
                localMembershipOverrides = state.localMembershipOverrides + (channelId to null),
                snackbarMessage = "Cancelled $channelName channel membership"
            )
        }
        viewModelScope.launch {
            preferencesRepository.saveChannelMembership(channelId, null)
            if (currentUserId.isNotBlank()) {
                val res = firestoreRepository.cancelChannelMembership(channelId, currentUserId)
                if (res.isFailure) {
                    showMessage("Membership cancelled locally · Cloud sync note: ${res.exceptionOrNull()?.localizedMessage ?: "Retry later"}")
                }
            }
        }
    }

    fun openBoostForVideo(video: VideoItem) {
        transientState.update {
            it.copy(
                boostTargetMedia = BoostTargetMedia(
                    mediaId = video.id,
                    title = video.title,
                    isShort = false,
                    thumbnailUri = video.thumbnailUri,
                    accentGradientColors = video.accentGradientColors,
                    isCurrentlyBoosted = video.isActivelyBoosted(),
                    boostExpiresAtMillis = video.boostExpiresAtMillis
                )
            )
        }
    }

    fun openBoostForShort(shortItem: ShortItem) {
        transientState.update {
            it.copy(
                boostTargetMedia = BoostTargetMedia(
                    mediaId = shortItem.id,
                    title = shortItem.title,
                    isShort = true,
                    thumbnailUri = shortItem.coverUri,
                    accentGradientColors = shortItem.coverGradient,
                    isCurrentlyBoosted = shortItem.isActivelyBoosted(),
                    boostExpiresAtMillis = shortItem.boostExpiresAtMillis
                )
            )
        }
    }

    fun openBoostForMedia(item: CreatorMediaItem) {
        when (item) {
            is CreatorMediaItem.LongVideo -> openBoostForVideo(item.video)
            is CreatorMediaItem.ShortClip -> openBoostForShort(item.short)
        }
    }

    fun closeBoostSheet() {
        transientState.update { it.copy(boostTargetMedia = null) }
    }

    fun initiateBoostCheckout(
        target: BoostTargetMedia,
        packageTier: BoostPackageTier
    ) {
        if (currentUserId.isBlank()) {
            showMessage("Sign in with Google to boost your video or short.")
            return
        }
        val profile = uiState.value.userProfile
        transientState.update { state ->
            state.copy(
                boostTargetMedia = null,
                checkoutErrorMessage = null,
                isProcessingCheckout = false,
                activeCheckoutRequest = AutomatedCheckoutRequest.VideoBoostCheckout(
                    target = target,
                    packageTier = packageTier,
                    creatorId = currentUserId,
                    creatorName = profile.name.ifBlank { "Vizmo Creator" }
                )
            )
        }
    }

    fun closeCheckoutSheet() {
        transientState.update {
            it.copy(
                activeCheckoutRequest = null,
                isProcessingCheckout = false,
                checkoutErrorMessage = null
            )
        }
    }

    fun setCheckoutProcessing(processing: Boolean) {
        transientState.update {
            it.copy(
                isProcessingCheckout = processing,
                checkoutErrorMessage = if (processing) null else it.checkoutErrorMessage
            )
        }
    }

    fun onAutomatedPaymentFailed(message: String) {
        transientState.update {
            it.copy(
                isProcessingCheckout = false,
                checkoutErrorMessage = message.ifBlank { "Payment could not be completed. Please try again." }
            )
        }
    }

    fun dismissPaymentVoucher() {
        transientState.update { it.copy(latestPaymentVoucher = null) }
    }

    fun openPaymentVoucher(voucher: PaymentVoucherRecord) {
        transientState.update { it.copy(latestPaymentVoucher = voucher) }
    }

    /**
     * Strictly triggered upon receiving the automated `payment_success` callback from Razorpay Checkout
     * or Google Play Billing. Immediately fulfills the purchased item, splits revenue (70% creatorWallet /
     * 30% platform commission for Cheers & Memberships; 100% platform revenue + instant `active` campaign
     * for Video/Short Boosts), writes the immutable digital payment voucher, and syncs live revenue logs
     * to Vizmo Master with ZERO manual admin approval.
     */
    fun handleAutomatedPaymentSuccess(callback: AutomatedPaymentSuccessCallback) {
        val snapshot = uiState.value
        val profile = snapshot.userProfile
        val payerUid = currentUserId.ifBlank { profile.uid.ifBlank { "guest_creator" } }
        val payerName = profile.name.ifBlank { "Vizmo Viewer" }
        val payerEmail = profile.email.ifBlank { currentUserEmail }
        val voucherId = "vch_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val revenueId = "rev_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        when (val req = callback.request) {
            is AutomatedCheckoutRequest.LiveCheerCheckout -> {
                val split = MonetizationEngine.computeLiveCheerSplit(req.gift.priceUsd)
                val cheerId = "cheer_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val event = LiveCheerEvent(
                    id = cheerId,
                    videoId = req.videoId,
                    creatorId = req.creatorId,
                    creatorName = req.creatorName,
                    senderUserId = payerUid,
                    senderName = payerName,
                    senderColorHex = 0xFFFF6600,
                    gift = req.gift,
                    coinsAmount = req.gift.coinsAmount,
                    grossAmountUsd = split.grossAmountUsd,
                    creatorSharePercent = split.creatorSharePercent,
                    platformSharePercent = split.platformSharePercent,
                    creatorShareUsd = split.creatorShareUsd,
                    platformCommissionUsd = split.platformCommissionUsd,
                    message = req.shoutoutMessage,
                    createdAtMillis = callback.paidAtMillis
                )
                val voucherRecord = PaymentVoucherRecord(
                    voucherId = voucherId,
                    voucherNumber = callback.voucherNumber,
                    uid = payerUid,
                    payerName = payerName,
                    creatorId = req.creatorId,
                    creatorName = req.creatorName,
                    actionType = AutomatedPaymentActionType.LIVE_CHEER,
                    itemTitle = req.title,
                    itemSubtitle = req.subtitle,
                    grossAmountUsd = split.grossAmountUsd,
                    grossAmountInr = req.amountInr,
                    creatorShareUsd = split.creatorShareUsd,
                    platformCommissionUsd = split.platformCommissionUsd,
                    paymentGateway = callback.paymentGateway,
                    paymentId = callback.paymentId,
                    orderId = callback.orderId,
                    paymentMethodLabel = callback.paymentMethodSummary,
                    paymentStatus = "captured",
                    fulfillmentStatus = "delivered",
                    createdAtMillis = callback.paidAtMillis
                )

                transientState.update { state ->
                    val updatedList = (listOf(event) + state.localLiveCheersByVideoId[req.videoId].orEmpty())
                        .distinctBy { it.id }
                        .take(30)
                    state.copy(
                        activeCheckoutRequest = null,
                        isProcessingCheckout = false,
                        checkoutErrorMessage = null,
                        giftPickerVideoId = null,
                        localLiveCheersByVideoId = state.localLiveCheersByVideoId + (req.videoId to updatedList),
                        latestLiveCheerBanner = event,
                        latestPaymentVoucher = voucherRecord,
                        localPaymentVouchers = (listOf(voucherRecord) + state.localPaymentVouchers)
                            .distinctBy { it.voucherId }
                            .take(50),
                        snackbarMessage = "${req.gift.emoji} Live Cheer delivered! 70% (${MonetizationEngine.formatUsd(split.creatorShareUsd)}) credited to ${req.creatorName}'s wallet."
                    )
                }

                recordCategoryInterest(listOf("LIVE"), delta = 2)

                cheerBannerDismissJob?.cancel()
                cheerBannerDismissJob = viewModelScope.launch {
                    delay(4800L)
                    transientState.update { state ->
                        if (state.latestLiveCheerBanner?.id == cheerId) {
                            state.copy(latestLiveCheerBanner = null)
                        } else state
                    }
                }

                viewModelScope.launch {
                    if (currentUserId.isNotBlank()) {
                        val firestoreCheer = FirestoreLiveCheer(
                            id = cheerId,
                            cheerId = cheerId,
                            videoId = req.videoId,
                            creatorId = req.creatorId,
                            creatorName = req.creatorName,
                            senderUserId = currentUserId,
                            senderName = payerName,
                            senderColorHex = 0xFFFF6600,
                            giftId = req.gift.giftId,
                            giftName = req.gift.displayName,
                            giftEmoji = req.gift.emoji,
                            coinsAmount = req.gift.coinsAmount,
                            grossAmountUsd = split.grossAmountUsd,
                            creatorSharePercent = split.creatorSharePercent,
                            platformSharePercent = split.platformSharePercent,
                            creatorShareUsd = split.creatorShareUsd,
                            platformCommissionUsd = split.platformCommissionUsd,
                            message = req.shoutoutMessage.takeIf { it.isNotBlank() },
                            paymentId = callback.paymentId,
                            orderId = callback.orderId,
                            paymentGateway = callback.paymentGateway,
                            paymentMethod = callback.paymentMethodSummary,
                            voucherNumber = callback.voucherNumber,
                            paymentStatus = "captured"
                        )
                        firestoreRepository.sendLiveCheer(firestoreCheer)

                        firestoreRepository.recordAutomatedPaymentVoucherAndRevenue(
                            voucher = FirestorePaymentVoucher(
                                voucherId = voucherId,
                                voucherNumber = callback.voucherNumber,
                                uid = currentUserId,
                                payerUserId = currentUserId,
                                payerName = payerName,
                                payerEmail = payerEmail,
                                creatorId = req.creatorId,
                                creatorName = req.creatorName,
                                actionType = AutomatedPaymentActionType.LIVE_CHEER.wireValue,
                                targetId = req.videoId,
                                itemTitle = req.title,
                                itemSubtitle = req.subtitle,
                                grossAmountUsd = split.grossAmountUsd,
                                grossAmountInr = req.amountInr,
                                creatorShareUsd = split.creatorShareUsd,
                                platformCommissionUsd = split.platformCommissionUsd,
                                paymentGateway = callback.paymentGateway,
                                paymentId = callback.paymentId,
                                orderId = callback.orderId,
                                paymentMethod = callback.paymentMethodSummary,
                                paymentStatus = "captured",
                                fulfillmentStatus = "delivered"
                            ),
                            revenue = FirestorePlatformRevenueEntry(
                                revenueId = revenueId,
                                sourceType = AutomatedPaymentActionType.LIVE_CHEER.wireValue,
                                payerUid = currentUserId,
                                payerName = payerName,
                                creatorId = req.creatorId,
                                creatorName = req.creatorName,
                                targetId = req.videoId,
                                itemTitle = req.title,
                                grossAmountUsd = split.grossAmountUsd,
                                grossAmountInr = req.amountInr,
                                creatorShareUsd = split.creatorShareUsd,
                                platformCommissionUsd = split.platformCommissionUsd,
                                paymentGateway = callback.paymentGateway,
                                paymentId = callback.paymentId,
                                orderId = callback.orderId,
                                voucherNumber = callback.voucherNumber,
                                paymentMethod = callback.paymentMethodSummary,
                                status = "captured"
                            )
                        )

                        if (req.creatorId.isNotBlank() &&
                            req.creatorId != "guest_creator" &&
                            req.creatorId != currentUserId &&
                            !req.creatorId.startsWith("ch_")
                        ) {
                            firestoreRepository.createNotificationIfAbsent(
                                recipientUid = req.creatorId,
                                notification = FirestoreUserNotification(
                                    notificationId = "cheer_$cheerId",
                                    recipientUserId = req.creatorId,
                                    actorUserId = currentUserId,
                                    actorName = payerName,
                                    actorColorHex = 0xFFFF6600,
                                    type = "CHEER",
                                    title = "$payerName sent ${req.gift.emoji} ${req.gift.displayName}!",
                                    message = if (req.shoutoutMessage.isNotBlank()) {
                                        "\"${req.shoutoutMessage}\" · 70% (${MonetizationEngine.formatUsd(split.creatorShareUsd)}) auto-credited to your creatorWallet"
                                    } else {
                                        "Live Cheer ${MonetizationEngine.formatUsd(split.grossAmountUsd)} · 70% (${MonetizationEngine.formatUsd(split.creatorShareUsd)}) auto-credited to your creatorWallet"
                                    },
                                    videoId = req.videoId,
                                    channelId = currentUserId,
                                    unread = true
                                )
                            )
                        }
                    }
                }
            }

            is AutomatedCheckoutRequest.ChannelMembershipCheckout -> {
                val split = MonetizationEngine.computeChannelMembershipSplit(req.tier.monthlyPriceUsd)
                val membershipId = "${req.channelId}_${payerUid}"
                val record = ChannelMembershipRecord(
                    id = membershipId,
                    creatorId = req.channelId,
                    creatorName = req.creatorName,
                    creatorHandle = req.channelHandle,
                    memberUserId = payerUid,
                    memberName = payerName,
                    tier = req.tier,
                    monthlyPriceUsd = split.grossAmountUsd,
                    creatorSharePercent = split.creatorSharePercent,
                    platformSharePercent = split.platformSharePercent,
                    creatorShareUsd = split.creatorShareUsd,
                    platformCommissionUsd = split.platformCommissionUsd,
                    isActive = true,
                    updatedAtMillis = callback.paidAtMillis
                )
                val voucherRecord = PaymentVoucherRecord(
                    voucherId = voucherId,
                    voucherNumber = callback.voucherNumber,
                    uid = payerUid,
                    payerName = payerName,
                    creatorId = req.channelId,
                    creatorName = req.creatorName,
                    actionType = AutomatedPaymentActionType.CHANNEL_MEMBERSHIP,
                    itemTitle = req.title,
                    itemSubtitle = req.subtitle,
                    grossAmountUsd = split.grossAmountUsd,
                    grossAmountInr = req.amountInr,
                    creatorShareUsd = split.creatorShareUsd,
                    platformCommissionUsd = split.platformCommissionUsd,
                    paymentGateway = callback.paymentGateway,
                    paymentId = callback.paymentId,
                    orderId = callback.orderId,
                    paymentMethodLabel = callback.paymentMethodSummary,
                    paymentStatus = "captured",
                    fulfillmentStatus = "active",
                    createdAtMillis = callback.paidAtMillis
                )

                transientState.update { state ->
                    state.copy(
                        activeCheckoutRequest = null,
                        isProcessingCheckout = false,
                        checkoutErrorMessage = null,
                        membershipSheetChannelId = null,
                        localMembershipOverrides = state.localMembershipOverrides + (req.channelId to record),
                        latestPaymentVoucher = voucherRecord,
                        localPaymentVouchers = (listOf(voucherRecord) + state.localPaymentVouchers)
                            .distinctBy { it.voucherId }
                            .take(50),
                        snackbarMessage = "Membership Active! ${req.tier.displayName} badge unlocked on ${req.creatorName} · Voucher ${callback.voucherNumber}"
                    )
                }

                viewModelScope.launch {
                    preferencesRepository.saveChannelMembership(req.channelId, req.tier.tierId)
                    if (currentUserId.isNotBlank()) {
                        val firestoreMembership = FirestoreChannelMembership(
                            id = membershipId,
                            membershipId = membershipId,
                            creatorId = req.channelId,
                            creatorName = req.creatorName,
                            creatorHandle = req.channelHandle,
                            memberUserId = currentUserId,
                            memberName = payerName,
                            tierId = req.tier.tierId,
                            tierName = req.tier.displayName,
                            monthlyPriceUsd = split.grossAmountUsd,
                            creatorSharePercent = split.creatorSharePercent,
                            platformSharePercent = split.platformSharePercent,
                            creatorShareUsd = split.creatorShareUsd,
                            platformCommissionUsd = split.platformCommissionUsd,
                            status = "ACTIVE",
                            paymentId = callback.paymentId,
                            orderId = callback.orderId,
                            paymentGateway = callback.paymentGateway,
                            paymentMethod = callback.paymentMethodSummary,
                            voucherNumber = callback.voucherNumber,
                            paymentStatus = "captured"
                        )
                        firestoreRepository.upsertChannelMembership(firestoreMembership)

                        firestoreRepository.recordAutomatedPaymentVoucherAndRevenue(
                            voucher = FirestorePaymentVoucher(
                                voucherId = voucherId,
                                voucherNumber = callback.voucherNumber,
                                uid = currentUserId,
                                payerUserId = currentUserId,
                                payerName = payerName,
                                payerEmail = payerEmail,
                                creatorId = req.channelId,
                                creatorName = req.creatorName,
                                actionType = AutomatedPaymentActionType.CHANNEL_MEMBERSHIP.wireValue,
                                targetId = req.channelId,
                                itemTitle = req.title,
                                itemSubtitle = req.subtitle,
                                grossAmountUsd = split.grossAmountUsd,
                                grossAmountInr = req.amountInr,
                                creatorShareUsd = split.creatorShareUsd,
                                platformCommissionUsd = split.platformCommissionUsd,
                                paymentGateway = callback.paymentGateway,
                                paymentId = callback.paymentId,
                                orderId = callback.orderId,
                                paymentMethod = callback.paymentMethodSummary,
                                paymentStatus = "captured",
                                fulfillmentStatus = "active"
                            ),
                            revenue = FirestorePlatformRevenueEntry(
                                revenueId = revenueId,
                                sourceType = AutomatedPaymentActionType.CHANNEL_MEMBERSHIP.wireValue,
                                payerUid = currentUserId,
                                payerName = payerName,
                                creatorId = req.channelId,
                                creatorName = req.creatorName,
                                targetId = req.channelId,
                                itemTitle = req.title,
                                grossAmountUsd = split.grossAmountUsd,
                                grossAmountInr = req.amountInr,
                                creatorShareUsd = split.creatorShareUsd,
                                platformCommissionUsd = split.platformCommissionUsd,
                                paymentGateway = callback.paymentGateway,
                                paymentId = callback.paymentId,
                                orderId = callback.orderId,
                                voucherNumber = callback.voucherNumber,
                                paymentMethod = callback.paymentMethodSummary,
                                status = "captured"
                            )
                        )

                        if (req.channelId.isNotBlank() &&
                            req.channelId != "guest_creator" &&
                            req.channelId != currentUserId &&
                            !req.channelId.startsWith("ch_")
                        ) {
                            firestoreRepository.createNotificationIfAbsent(
                                recipientUid = req.channelId,
                                notification = FirestoreUserNotification(
                                    notificationId = "member_${req.channelId}_${currentUserId}_${req.tier.tierId}",
                                    recipientUserId = req.channelId,
                                    actorUserId = currentUserId,
                                    actorName = payerName,
                                    actorColorHex = 0xFFFF6600,
                                    type = "MEMBERSHIP",
                                    title = "$payerName joined ${req.tier.displayName} Membership!",
                                    message = "${MonetizationEngine.formatUsd(split.grossAmountUsd)}/mo · 70% (${MonetizationEngine.formatUsd(split.creatorShareUsd)}) auto-credited to your creatorWallet.",
                                    channelId = currentUserId,
                                    unread = true
                                )
                            )
                        }
                    }
                }
            }

            is AutomatedCheckoutRequest.VideoBoostCheckout -> {
                val requestId = "boost_${UUID.randomUUID().toString().replace("-", "").take(16)}"
                val formatType = if (req.target.isShort) VideoFormatType.SHORTS.name else VideoFormatType.LONG_FORMAT.name
                val expiresAtMillis = callback.paidAtMillis + req.packageTier.durationHours * 3_600_000L
                val localBoostRecord = BoostRequestRecord(
                    id = requestId,
                    videoId = req.target.mediaId,
                    mediaTitle = req.target.title,
                    formatType = formatType,
                    packageId = req.packageTier.packageId,
                    packageName = req.packageTier.displayName,
                    durationHours = req.packageTier.durationHours,
                    estimatedReachLabel = req.packageTier.estimatedReachLabel,
                    amountInr = req.packageTier.amountInr,
                    utrNumber = callback.paymentId,
                    paymentId = callback.paymentId,
                    paymentGateway = callback.paymentGateway,
                    paymentMethod = callback.paymentMethodSummary,
                    voucherNumber = callback.voucherNumber,
                    paymentStatus = "captured",
                    status = "ACTIVE",
                    boostExpiresAtMillis = expiresAtMillis,
                    createdAtMillis = callback.paidAtMillis
                )
                val voucherRecord = PaymentVoucherRecord(
                    voucherId = voucherId,
                    voucherNumber = callback.voucherNumber,
                    uid = payerUid,
                    payerName = payerName,
                    creatorId = payerUid,
                    creatorName = req.creatorName,
                    actionType = AutomatedPaymentActionType.VIDEO_BOOST,
                    itemTitle = req.title,
                    itemSubtitle = req.subtitle,
                    grossAmountUsd = req.amountUsd,
                    grossAmountInr = req.amountInr,
                    creatorShareUsd = 0.0,
                    platformCommissionUsd = req.amountUsd,
                    paymentGateway = callback.paymentGateway,
                    paymentId = callback.paymentId,
                    orderId = callback.orderId,
                    paymentMethodLabel = callback.paymentMethodSummary,
                    paymentStatus = "captured",
                    fulfillmentStatus = "active",
                    createdAtMillis = callback.paidAtMillis
                )

                transientState.update { state ->
                    state.copy(
                        activeCheckoutRequest = null,
                        isProcessingCheckout = false,
                        checkoutErrorMessage = null,
                        boostTargetMedia = null,
                        isSubmittingBoostRequest = false,
                        localBoostedExpiresAtByMediaId = state.localBoostedExpiresAtByMediaId + (req.target.mediaId to expiresAtMillis),
                        localBoostRequests = (listOf(localBoostRecord) + state.localBoostRequests)
                            .distinctBy { it.id }
                            .take(40),
                        latestPaymentVoucher = voucherRecord,
                        localPaymentVouchers = (listOf(voucherRecord) + state.localPaymentVouchers)
                            .distinctBy { it.voucherId }
                            .take(50),
                        snackbarMessage = "Boost ACTIVE immediately! ${req.packageTier.displayName} (${req.packageTier.estimatedReachLabel}) live now."
                    )
                }

                viewModelScope.launch {
                    if (currentUserId.isNotBlank()) {
                        val firestoreBoost = FirestoreBoostRequest(
                            requestId = requestId,
                            videoId = req.target.mediaId,
                            mediaTitle = req.target.title.take(200),
                            formatType = formatType,
                            creatorId = currentUserId,
                            userId = currentUserId,
                            uid = currentUserId,
                            creatorName = profile.name,
                            creatorHandle = profile.handle,
                            packageId = req.packageTier.packageId,
                            packageName = req.packageTier.displayName,
                            durationHours = req.packageTier.durationHours,
                            estimatedReachLabel = req.packageTier.estimatedReachLabel,
                            amountInr = req.packageTier.amountInr,
                            amountUsd = req.amountUsd,
                            utrNumber = callback.paymentId,
                            paymentId = callback.paymentId,
                            orderId = callback.orderId,
                            paymentGateway = callback.paymentGateway,
                            paymentMethod = callback.paymentMethodSummary,
                            voucherNumber = callback.voucherNumber,
                            paymentStatus = "captured",
                            status = "active"
                        )
                        firestoreRepository.activateBoostInstantly(
                            request = firestoreBoost,
                            isShort = req.target.isShort
                        )

                        firestoreRepository.recordAutomatedPaymentVoucherAndRevenue(
                            voucher = FirestorePaymentVoucher(
                                voucherId = voucherId,
                                voucherNumber = callback.voucherNumber,
                                uid = currentUserId,
                                payerUserId = currentUserId,
                                payerName = payerName,
                                payerEmail = payerEmail,
                                creatorId = currentUserId,
                                creatorName = req.creatorName,
                                actionType = AutomatedPaymentActionType.VIDEO_BOOST.wireValue,
                                targetId = req.target.mediaId,
                                itemTitle = req.title,
                                itemSubtitle = req.subtitle,
                                grossAmountUsd = req.amountUsd,
                                grossAmountInr = req.amountInr,
                                creatorShareUsd = 0.0,
                                platformCommissionUsd = req.amountUsd,
                                paymentGateway = callback.paymentGateway,
                                paymentId = callback.paymentId,
                                orderId = callback.orderId,
                                paymentMethod = callback.paymentMethodSummary,
                                paymentStatus = "captured",
                                fulfillmentStatus = "active"
                            ),
                            revenue = FirestorePlatformRevenueEntry(
                                revenueId = revenueId,
                                sourceType = AutomatedPaymentActionType.VIDEO_BOOST.wireValue,
                                payerUid = currentUserId,
                                payerName = payerName,
                                creatorId = currentUserId,
                                creatorName = req.creatorName,
                                targetId = req.target.mediaId,
                                itemTitle = req.title,
                                grossAmountUsd = req.amountUsd,
                                grossAmountInr = req.amountInr,
                                creatorShareUsd = 0.0,
                                platformCommissionUsd = req.amountUsd,
                                paymentGateway = callback.paymentGateway,
                                paymentId = callback.paymentId,
                                orderId = callback.orderId,
                                voucherNumber = callback.voucherNumber,
                                paymentMethod = callback.paymentMethodSummary,
                                status = "captured"
                            )
                        )
                    }
                }
            }
        }
    }

    fun openBrandCollabSheet(channelId: String) {
        if (channelId.isBlank()) return
        val ownUid = currentUserId.ifBlank { "guest_creator" }
        if (channelId == ownUid) {
            showMessage("Review your incoming brand collaboration requests in Creator Studio.")
            return
        }
        transientState.update { it.copy(brandCollabTargetChannelId = channelId) }
    }

    fun closeBrandCollabSheet() {
        transientState.update { it.copy(brandCollabTargetChannelId = null) }
    }

    fun submitBrandCollabRequest(
        channel: Channel,
        brandName: String,
        contactInfo: String,
        campaignBrief: String,
        offeredBudget: String
    ) {
        val validationError = BrandCollabValidator.validateSubmission(
            brandName = brandName,
            contactInfo = contactInfo,
            campaignBrief = campaignBrief,
            offeredBudget = offeredBudget
        )
        if (validationError != null) {
            showMessage(validationError)
            return
        }
        if (currentUserId.isBlank()) {
            showMessage("Sign in with Google to send a brand collaboration request.")
            return
        }
        val cleanBrand = brandName.trim().take(BrandCollabValidator.MAX_BRAND_NAME_LENGTH)
        val cleanContact = contactInfo.trim().take(BrandCollabValidator.MAX_CONTACT_INFO_LENGTH)
        val cleanBrief = campaignBrief.trim().take(BrandCollabValidator.MAX_CAMPAIGN_BRIEF_LENGTH)
        val cleanBudget = offeredBudget.trim().take(BrandCollabValidator.MAX_OFFERED_BUDGET_LENGTH)
        val profile = uiState.value.userProfile
        val collabId = "collab_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val firestoreRequest = FirestoreBrandCollab(
            collabId = collabId,
            creatorId = channel.id,
            creatorName = channel.name,
            creatorHandle = channel.handle,
            senderUserId = currentUserId,
            senderName = profile.name,
            brandName = cleanBrand,
            contactInfo = cleanContact,
            campaignBrief = cleanBrief,
            offeredBudget = cleanBudget,
            status = "PENDING"
        )
        transientState.update { it.copy(isSubmittingBrandCollab = true) }
        viewModelScope.launch {
            val result = firestoreRepository.submitBrandCollabRequest(firestoreRequest)
            if (result.isSuccess) {
                val localRecord = BrandCollabRequest(
                    collabId = collabId,
                    creatorId = channel.id,
                    creatorName = channel.name,
                    creatorHandle = channel.handle,
                    senderUserId = currentUserId,
                    senderName = profile.name,
                    brandName = cleanBrand,
                    contactInfo = cleanContact,
                    campaignBrief = cleanBrief,
                    offeredBudget = cleanBudget,
                    status = BrandCollabStatus.PENDING,
                    createdAtLabel = "Just now",
                    createdAtMillis = System.currentTimeMillis()
                )
                transientState.update { state ->
                    state.copy(
                        isSubmittingBrandCollab = false,
                        brandCollabTargetChannelId = null,
                        localSentBrandCollabs = (listOf(localRecord) + state.localSentBrandCollabs)
                            .distinctBy { it.collabId }
                            .take(50),
                        snackbarMessage = "Brand collaboration request sent to ${channel.name}!"
                    )
                }
                if (channel.id.isNotBlank() &&
                    channel.id != "guest_creator" &&
                    channel.id != currentUserId &&
                    !channel.id.startsWith("ch_")
                ) {
                    firestoreRepository.createNotificationIfAbsent(
                        recipientUid = channel.id,
                        notification = FirestoreUserNotification(
                            notificationId = "collab_${collabId}",
                            recipientUserId = channel.id,
                            actorUserId = currentUserId,
                            actorName = cleanBrand,
                            actorColorHex = 0xFFFF6B1A,
                            type = "BRAND_COLLAB",
                            title = "New Brand Collab Request from $cleanBrand",
                            message = "Offered budget: $cleanBudget · Review and accept or decline in your Creator Studio.",
                            channelId = currentUserId,
                            unread = true
                        )
                    )
                }
            } else {
                transientState.update { state ->
                    state.copy(
                        isSubmittingBrandCollab = false,
                        snackbarMessage = "Could not send collaboration request: ${result.exceptionOrNull()?.localizedMessage ?: "Please try again"}"
                    )
                }
            }
        }
    }

    fun respondToBrandCollab(
        collabId: String,
        accept: Boolean,
        responseNote: String? = null
    ) {
        if (collabId.isBlank()) return
        if (currentUserId.isBlank()) {
            showMessage("Sign in with Google to respond to brand requests.")
            return
        }
        val targetStatus = if (accept) BrandCollabStatus.ACCEPTED else BrandCollabStatus.DECLINED
        transientState.update { it.copy(updatingBrandCollabId = collabId) }
        viewModelScope.launch {
            val result = firestoreRepository.respondToBrandCollabRequest(
                collabId = collabId,
                accept = accept,
                responseNote = responseNote
            )
            if (result.isSuccess) {
                transientState.update { state ->
                    state.copy(
                        updatingBrandCollabId = null,
                        localBrandCollabStatusOverrides = state.localBrandCollabStatusOverrides + (collabId to targetStatus),
                        snackbarMessage = if (accept) {
                            "Brand collaboration accepted! You can now reach out via the brand's provided contact info."
                        } else {
                            "Brand collaboration request declined."
                        }
                    )
                }
            } else {
                transientState.update { state ->
                    state.copy(
                        updatingBrandCollabId = null,
                        snackbarMessage = "Could not update request: ${result.exceptionOrNull()?.localizedMessage ?: "Please try again"}"
                    )
                }
            }
        }
    }

    fun saveEditedThumbnail(
        mediaId: String,
        isShort: Boolean,
        newThumbnailUri: String
    ) {
        val cleanUri = newThumbnailUri.trim().take(1000)
        if (mediaId.isBlank() || cleanUri.isBlank()) {
            showMessage("Please choose a valid thumbnail image")
            return
        }

        transientState.update { state ->
            state.copy(
                editingThumbnailTarget = null,
                pendingThumbnailByMediaId = state.pendingThumbnailByMediaId + (mediaId to cleanUri),
                videos = if (!isShort) {
                    state.videos.map { v -> if (v.id == mediaId) v.copy(thumbnailUri = cleanUri) else v }
                } else state.videos,
                shorts = if (isShort) {
                    state.shorts.map { s -> if (s.id == mediaId) s.copy(coverUri = cleanUri) else s }
                } else state.shorts,
                snackbarMessage = if (isShort) "Updating 9:16 Short thumbnail..." else "Updating 16:9 video thumbnail..."
            )
        }

        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val res = firestoreRepository.updateVideoThumbnail(mediaId, cleanUri)
                if (res.isSuccess) {
                    showMessage(if (isShort) "Short thumbnail updated!" else "Video thumbnail updated!")
                } else {
                    showMessage(
                        "Thumbnail updated on device · Cloud sync note: ${res.exceptionOrNull()?.localizedMessage ?: "Retry later"}"
                    )
                }
            }
        } else {
            showMessage(if (isShort) "Short thumbnail updated!" else "Video thumbnail updated!")
        }
    }

    fun publishUserShort(
        title: String,
        caption: String,
        uploadCategory: UploadContentCategory = UploadContentCategory.SHORTS_REELS,
        location: String? = null,
        tags: List<String> = emptyList(),
        mediaUri: Uri?,
        mediaDisplayName: String? = null,
        customThumbnailUri: String? = null,
        durationLabel: String? = null,
        isPaidPartnership: Boolean = false,
        sponsorBrandName: String? = null
    ) {
        val snapshot = uiState.value
        val profile = snapshot.userProfile
        if (profile.accountSuspended || profile.strikeCount >= 3) {
            transientState.update {
                it.copy(
                    isCreateSheetOpen = false,
                    uploadModerationAlert = UploadModerationAlert(
                        decisionCode = "blocked_policy_violation",
                        violationCategoryLabel = "Account Suspended (3/3 Strikes)",
                        reason = profile.suspensionReason.ifBlank {
                            "Uploads are disabled because your account has reached 3 policy/copyright strikes."
                        },
                        strikeCount = profile.strikeCount.coerceAtLeast(3),
                        accountSuspended = true,
                        monetizationDisabled = true,
                        isServiceError = false
                    )
                )
            }
            return
        }
        if (containsExternalLink(title) ||
            containsExternalLink(caption) ||
            containsExternalLink(location.orEmpty()) ||
            tags.any { containsExternalLink(it) }
        ) {
            showMessage("External URLs are not permitted — upload original clips only")
            return
        }

        if (mediaUri == null) {
            showMessage("Please pick an original vertical video file from your device")
            return
        }

        val creatorId = currentUserId.ifBlank { "guest_creator" }
        val cleanTitle = title.trim().take(200).ifEmpty { "My New Vizmo Short" }
        val cleanCaption = caption.trim().take(2000).ifBlank { "#vizmo #shorts #original" }
        val cleanLocation = location?.trim()?.take(120)?.takeIf { it.isNotBlank() }
        val fileLabel = mediaDisplayName?.trim()?.take(160)?.takeIf { it.isNotBlank() }
            ?: mediaUri.lastPathSegment?.take(160)
        val directUriString = mediaUri.toString()
        val resolvedThumbnailUrl = customThumbnailUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }
            ?: directUriString

        // Cross-creator-only copyright comparison: NEVER compare against the uploading creator's own videos or Shorts
        val otherCreatorCatalog = VizmoSearchHelper.collectOtherCreatorCatalogForCopyrightCheck(
            uploadingCreatorUid = creatorId,
            videos = snapshot.videos,
            shorts = snapshot.shorts
        )

        val indexedSearch = VizmoSearchHelper.buildKeywordsAndSearchableText(
            rawTags = tags,
            title = cleanTitle,
            description = cleanCaption,
            categoryLabel = uploadCategory.displayLabel,
            feedCategoryLabel = uploadCategory.feedCategory.label,
            location = cleanLocation,
            isShorts = true,
            creatorName = profile.name,
            creatorHandle = profile.handle,
            isDisallowedUrl = ::containsExternalLink
        )
        val cleanKeywords = indexedSearch.keywords

        val creatorChannel = Channel(
            id = creatorId,
            name = profile.name,
            handle = profile.handle,
            subscriberCountLabel = profile.subscriberCountLabel,
            avatarColorHex = 0xFFFF6600,
            isVerified = true,
            isLiveNow = false,
            hasNewContent = true,
            subscriberCount = profile.subscriberCount,
            totalViews = profile.totalViews,
            shortsViews = profile.shortsViews,
            watchHours = profile.watchHours,
            shortsMonetized = profile.shortsMonetized,
            longFormatMonetized = profile.longFormatMonetized
        )
        val nowMillis = System.currentTimeMillis()
        val docId = "short_user_$nowMillis"
        val resolvedDuration = durationLabel?.trim()?.take(24)?.takeIf { it.isNotBlank() } ?: "0:45"

        val cleanTags = VizmoSearchHelper.sanitizeTagsWithinCharLimit(
            rawTags = tags,
            maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
            normalizeForStorage = true,
            isDisallowed = ::containsExternalLink
        )
        val titleLower = VizmoSearchHelper.normalizeUnicode(cleanTitle).take(200)

        val newShort = ShortItem(
            id = docId,
            youtubeVideoId = null,
            title = cleanTitle,
            caption = cleanCaption,
            creator = creatorChannel,
            musicTrackName = "Original Audio — ${profile.name}",
            videoUrl = directUriString,
            fallbackStreamUrl = directUriString,
            coverUri = resolvedThumbnailUrl,
            coverGradient = listOf(0xFF1F1006, 0xFFFF6600),
            viewCount = 0L,
            timeAgoLabel = "Just now",
            formatType = VideoFormatType.SHORTS,
            baseLikesCount = 0,
            commentsCount = 0,
            sharesCount = 0,
            location = cleanLocation,
            uploadCategoryLabel = uploadCategory.displayLabel,
            keywords = cleanKeywords,
            originalFileName = fileLabel,
            isUserUploaded = true,
            ownerUid = creatorId,
            createdAtMillis = nowMillis,
            isPaidPartnership = isPaidPartnership,
            sponsorBrandName = if (isPaidPartnership) BrandCollabValidator.sanitizeSponsorBrandName(sponsorBrandName) else null,
            tags = cleanTags,
            titleLowercase = titleLower,
            status = "public",
            isPublic = true,
            moderationStatus = "CLEAN"
        )
        transientState.update { state ->
            val updatedChannels = if (state.channels.any { it.id == creatorChannel.id }) {
                state.channels
            } else {
                listOf(creatorChannel) + state.channels
            }
            state.copy(
                shorts = listOf(newShort) + state.shorts,
                channels = updatedChannels,
                selectedShortId = docId,
                isCreateSheetOpen = false,
                createMode = CreateMode.MENU,
                isRunningUploadSafetyCheck = false,
                uploadSafetyStatusMessage = null,
                activeTab = VizmoTab.SHORTS,
                snackbarMessage = if (currentUserId.isBlank()) {
                    "Short published to preview feed"
                } else {
                    "Publishing Short to Vizmo feed..."
                }
            )
        }

        viewModelScope.launch {
            val fingerprint = withContext(Dispatchers.IO) {
                VizmoSearchHelper.computeVideoFingerprint(
                    context = appContext,
                    videoUriString = directUriString,
                    displayName = fileLabel,
                    durationLabel = resolvedDuration
                )
            }

            if (fingerprint.videoHash != null || fingerprint.contentFingerprint != null) {
                transientState.update { st ->
                    st.copy(
                        shorts = st.shorts.map { s ->
                            if (s.id == docId) {
                                s.copy(
                                    videoHash = fingerprint.videoHash,
                                    contentFingerprint = fingerprint.contentFingerprint
                                )
                            } else s
                        }
                    )
                }
            }

            // Cross-creator-only lookup against Firestore BEFORE saving (never matches uploader's own Shorts)
            val remoteCrossCreatorMatch = if (currentUserId.isNotBlank()) {
                firestoreRepository.findCrossCreatorCopyrightMatch(
                    uploaderUid = currentUserId,
                    videoHash = fingerprint.videoHash,
                    contentFingerprint = fingerprint.contentFingerprint
                )
            } else null

            val combinedOtherHashes = buildSet {
                addAll(otherCreatorCatalog.videoHashes)
                remoteCrossCreatorMatch?.videoHash?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
            val combinedOtherFingerprints = buildSet {
                addAll(otherCreatorCatalog.contentFingerprints)
                remoteCrossCreatorMatch?.contentFingerprint?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() }?.let { add(it) }
            }

            val postUploadModerationRequest = UploadModerationRequest(
                title = cleanTitle,
                description = cleanCaption,
                categoryLabel = uploadCategory.displayLabel,
                tags = cleanTags,
                originalFileName = fileLabel,
                isShort = true,
                thumbnailUri = customThumbnailUri?.trim()?.takeIf { it.isNotBlank() },
                uploaderUserId = creatorId,
                videoHash = fingerprint.videoHash,
                contentFingerprint = fingerprint.contentFingerprint,
                mediaMetadataHints = fingerprint.metadataHints,
                existingCatalogTitles = otherCreatorCatalog.titles,
                existingFileNames = otherCreatorCatalog.fileNames,
                existingOtherCreatorHashes = combinedOtherHashes,
                existingOtherCreatorFingerprints = combinedOtherFingerprints
            )

            if (currentUserId.isNotBlank()) {
                val record = FirestoreVideoRecord(
                    userId = currentUserId,
                    creatorId = creatorId,
                    creatorName = profile.name,
                    creatorHandle = profile.handle,
                    creatorAvatarColorHex = 0xFFFF6600,
                    title = cleanTitle,
                    titleLowercase = titleLower,
                    description = cleanCaption,
                    videoUrl = directUriString,
                    fallbackStreamUrl = directUriString,
                    youtubeVideoId = null,
                    thumbnailUrl = resolvedThumbnailUrl,
                    formatType = VideoFormatType.SHORTS.name,
                    category = uploadCategory.feedCategory.name,
                    visibility = "PUBLIC",
                    status = "public",
                    isPublic = true,
                    viewCount = 0L,
                    watchSeconds = 0L,
                    baseLikesCount = 0L,
                    durationLabel = resolvedDuration,
                    liveStream = false,
                    subtitleBadge = "ORIGINAL",
                    location = cleanLocation,
                    uploadCategory = uploadCategory.displayLabel,
                    originalFileName = fileLabel,
                    originalUpload = true,
                    keywords = cleanKeywords,
                    tags = cleanTags,
                    searchableText = indexedSearch.searchableText,
                    videoHash = fingerprint.videoHash,
                    contentFingerprint = fingerprint.contentFingerprint,
                    moderationStatus = "CLEAN",
                    paidPartnership = isPaidPartnership,
                    sponsorBrandName = if (isPaidPartnership) BrandCollabValidator.sanitizeSponsorBrandName(sponsorBrandName) else null
                )
                val res = firestoreRepository.publishVideoRecord(docId, record)
                if (res.isSuccess) {
                    val sentCount = firestoreRepository.notifyFollowersOfNewUpload(
                        creatorUid = creatorId,
                        creatorName = profile.name,
                        creatorColorHex = 0xFFFF6600,
                        videoId = docId,
                        videoTitle = cleanTitle,
                        isShort = true
                    ).getOrNull() ?: 0
                    val uploadCount = uiState.value.userUploadedTimeline.size
                    if (uploadCount == 1 || uploadCount == 5 || uploadCount == 10) {
                        dispatchMilestoneAlert(
                            recipientUid = currentUserId,
                            milestoneKey = "uploads_$uploadCount",
                            title = if (uploadCount == 1) "Milestone: First Short Published!" else "Milestone: $uploadCount Uploads Published!",
                            message = "\"$cleanTitle\" is live in the Shorts Testing Feed.",
                            videoId = docId,
                            channelId = currentUserId
                        )
                    }
                    showMessage(
                        if (sentCount > 0) "Short uploaded & synced — notified $sentCount followers!"
                        else "Original Short uploaded to Vizmo Shorts feed!"
                    )
                } else {
                    showMessage("Short saved locally — cloud sync retry pending")
                }
            }

            // Run automated safety & copyright check AFTER upload submission; unlists with 48h correction window on violation
            launchPostUploadSafetyAndCopyrightCheck(
                mediaId = docId,
                mediaTitle = cleanTitle,
                isShort = true,
                request = postUploadModerationRequest
            )
        }
    }

    private fun containsExternalLink(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("http://") ||
            lower.contains("https://") ||
            lower.contains("youtu.be") ||
            lower.contains("youtube.com") ||
            lower.contains("vimeo.com") ||
            lower.contains("www.")
    }

    private fun buildSearchKeywords(
        rawTags: List<String>,
        categoryLabel: String,
        feedCategoryLabel: String,
        location: String?,
        isShorts: Boolean,
        title: String = "",
        description: String = "",
        creatorName: String = "",
        creatorHandle: String = ""
    ): List<String> = VizmoSearchHelper.buildKeywordsAndSearchableText(
        rawTags = rawTags,
        title = title,
        description = description,
        categoryLabel = categoryLabel,
        feedCategoryLabel = feedCategoryLabel,
        location = location,
        isShorts = isShorts,
        creatorName = creatorName,
        creatorHandle = creatorHandle,
        isDisallowedUrl = ::containsExternalLink
    ).keywords

    fun showMessage(message: String) {
        transientState.update { it.copy(snackbarMessage = message) }
    }

    fun consumeMessage() {
        transientState.update { it.copy(snackbarMessage = null) }
    }

    private fun mergeChannels(
        baseChannels: List<Channel>,
        remoteCreators: List<FirestoreUserCreator>,
        currentCreator: FirestoreUserCreator?,
        remoteChannelStats: Map<String, Long>,
        pendingSubDelta: Map<String, Long>
    ): List<Channel> {
        val byId = LinkedHashMap<String, Channel>()
        baseChannels.forEach { byId[it.id] = it }
        (remoteCreators + listOfNotNull(currentCreator)).forEach { creator ->
            val resolvedId = creator.userId.ifBlank { creator.id }
            if (resolvedId.isNotBlank()) {
                val existing = byId[resolvedId]
                byId[resolvedId] = creator.toChannel(existing?.posts ?: emptyList())
            }
        }
        return byId.values.map { ch ->
            val remoteSubs = remoteChannelStats[ch.id]
            val delta = pendingSubDelta[ch.id] ?: 0L
            val baseSubs = remoteSubs ?: ch.subscriberCount
            val effectiveSubs = (baseSubs + delta).coerceAtLeast(0L)
            if (effectiveSubs != ch.subscriberCount || remoteSubs != null) {
                ch.copy(
                    subscriberCount = effectiveSubs,
                    subscriberCountLabel = "${formatCompactCount(effectiveSubs.toInt())} subscribers",
                    shortsMonetized = MonetizationEngine.isShortsMonetized(effectiveSubs, ch.shortsViews),
                    longFormatMonetized = MonetizationEngine.isLongFormatMonetized(effectiveSubs, ch.watchHours)
                )
            } else {
                ch
            }
        }
    }

    private fun mergeVideos(
        baseVideos: List<VideoItem>,
        remoteRecords: List<FirestoreVideoRecord>,
        channels: List<Channel>,
        remoteEngagement: Map<String, FirestoreVideoEngagement>,
        pendingLikesDelta: Map<String, Int>,
        pendingDislikesDelta: Map<String, Int>,
        activeVideoId: String?,
        remoteActiveComments: List<FirestoreVideoComment>,
        localVideoCommentsByVideoId: Map<String, List<VideoComment>> = emptyMap(),
        likedCommentIds: Set<String>,
        pendingThumbnailByMediaId: Map<String, String> = emptyMap(),
        endedLiveDurationByVideoId: Map<String, String> = emptyMap(),
        endedLiveExpiresAtByVideoId: Map<String, Long> = emptyMap(),
        endedLiveVideoUrlByVideoId: Map<String, String> = emptyMap(),
        endedLiveStoragePathByVideoId: Map<String, String> = emptyMap(),
        deletedMediaIds: Set<String> = emptySet(),
        deletedCommentIds: Set<String> = emptySet()
    ): List<VideoItem> {
        val channelMap = channels.associateBy { it.id }
        val result = ArrayList<VideoItem>(remoteRecords.size + baseVideos.size)
        val seenIds = HashSet<String>()

        fun applyEngagement(video: VideoItem): VideoItem {
            val eng = remoteEngagement[video.id]
            val likeDelta = pendingLikesDelta[video.id] ?: 0
            val dislikeDelta = pendingDislikesDelta[video.id] ?: 0
            val effectiveLikes = ((eng?.likesCount?.toInt() ?: video.baseLikesCount) + likeDelta).coerceAtLeast(0)
            val effectiveDislikes = ((eng?.dislikesCount?.toInt() ?: video.dislikesCount) + dislikeDelta).coerceAtLeast(0)

            val localForVideo = localVideoCommentsByVideoId[video.id].orEmpty()
            val localById = localForVideo.associateBy { it.id }
            val mappedRemote = if (video.id == activeVideoId && remoteActiveComments.isNotEmpty()) {
                remoteActiveComments
                    .filter { it.videoId.isBlank() || it.videoId == video.id }
                    .map { rc ->
                        val resolvedId = rc.commentId.ifBlank { rc.id }
                        val fallbackLocalMillis = localById[resolvedId]?.createdAtMillis
                        val createdMillis = rc.createdAt?.toDate()?.time ?: fallbackLocalMillis ?: System.currentTimeMillis()
                        VideoComment(
                            id = resolvedId,
                            authorName = rc.authorName.ifBlank { "Vizmo Viewer" },
                            authorInitials = rc.authorInitials.ifBlank { "VV" },
                            authorColorHex = rc.authorColorHex,
                            text = rc.text,
                            timeAgo = formatRelativeUploadTime(createdMillis),
                            likesCount = rc.likesCount.toInt(),
                            isLiked = likedCommentIds.contains(resolvedId),
                            userId = rc.userId,
                            createdAtMillis = createdMillis
                        )
                    }
            } else {
                emptyList()
            }

            val mergedComments = (mappedRemote + localForVideo + video.comments)
                .distinctBy { it.id }
                .filterNot { deletedCommentIds.contains(it.id) }
                .map { c ->
                    if (likedCommentIds.contains(c.id) != c.isLiked) {
                        c.copy(isLiked = likedCommentIds.contains(c.id))
                    } else c
                }
                .sortedByDescending { it.createdAtMillis }

            val remoteCommentsTotal = maxOf(eng?.commentsCount?.toInt() ?: 0, mergedComments.size)
            val overriddenThumb = pendingThumbnailByMediaId[video.id] ?: video.thumbnailUri
            val endedDuration = endedLiveDurationByVideoId[video.id]
            val endedExpiresAt = endedLiveExpiresAtByVideoId[video.id]
            val endedVideoUrl = endedLiveVideoUrlByVideoId[video.id]
            val endedStoragePath = endedLiveStoragePathByVideoId[video.id]
            val resolvedVideoUrl = when {
                !endedVideoUrl.isNullOrBlank() &&
                    (!LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(video.videoUrl) ||
                        LiveReplayStorageAndDownloadManager.isFirebaseStorageUrl(endedVideoUrl)) -> endedVideoUrl
                else -> video.videoUrl
            }
            val resolvedFallbackUrl = when {
                !endedVideoUrl.isNullOrBlank() &&
                    (!LiveReplayStorageAndDownloadManager.isPlayableLiveReplayUrl(video.fallbackStreamUrl) ||
                        LiveReplayStorageAndDownloadManager.isFirebaseStorageUrl(endedVideoUrl)) -> endedVideoUrl
                else -> video.fallbackStreamUrl
            }
            return video.copy(
                thumbnailUri = overriddenThumb,
                videoUrl = resolvedVideoUrl,
                fallbackStreamUrl = resolvedFallbackUrl,
                storagePath = endedStoragePath ?: video.storagePath,
                isLive = if (endedDuration != null) false else video.isLive,
                isLiveReplay = if (endedExpiresAt != null || endedDuration != null) true else video.isLiveReplay,
                expiresAtMillis = endedExpiresAt ?: video.expiresAtMillis,
                liveReplayExpired = if (endedExpiresAt != null) false else video.liveReplayExpired,
                durationLabel = endedDuration ?: video.durationLabel,
                subtitleBadge = if (endedDuration != null) "LIVE REPLAY" else video.subtitleBadge,
                liveViewersLabel = if (endedDuration != null) null else video.liveViewersLabel,
                baseLikesCount = effectiveLikes,
                dislikesCount = effectiveDislikes,
                remoteCommentsCount = remoteCommentsTotal,
                comments = mergedComments
            )
        }

        val nowMillis = System.currentTimeMillis()
        remoteRecords.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.forEach { record ->
            val id = record.id.ifBlank { return@forEach }
            if (deletedMediaIds.contains(id)) return@forEach
            if (record.isExpiredLiveReplay(nowMillis)) return@forEach
            if (seenIds.add(id)) {
                val channel = channelMap[record.creatorId] ?: Channel(
                    id = record.creatorId.ifBlank { record.userId },
                    name = record.creatorName.ifBlank { "Vizmo Creator" },
                    handle = record.creatorHandle.ifBlank { "@vizmo" },
                    subscriberCountLabel = "Vizmo Creator",
                    avatarColorHex = record.creatorAvatarColorHex
                )
                result.add(applyEngagement(record.toVideoItem(channel)))
            }
        }

        baseVideos.forEach { local ->
            if (deletedMediaIds.contains(local.id)) return@forEach
            if (local.isExpiredLiveReplay(nowMillis)) return@forEach
            if (seenIds.add(local.id)) {
                val refreshedChannel = channelMap[local.channel.id] ?: local.channel
                result.add(applyEngagement(local.copy(channel = refreshedChannel)))
            }
        }
        return result
    }

    private fun mergeShorts(
        baseShorts: List<ShortItem>,
        remoteRecords: List<FirestoreVideoRecord>,
        channels: List<Channel>,
        remoteEngagement: Map<String, FirestoreVideoEngagement>,
        pendingLikesDelta: Map<String, Int>,
        pendingThumbnailByMediaId: Map<String, String> = emptyMap(),
        deletedMediaIds: Set<String> = emptySet(),
        localShortCommentsByShortId: Map<String, List<VideoComment>> = emptyMap()
    ): List<ShortItem> {
        val channelMap = channels.associateBy { it.id }
        val result = ArrayList<ShortItem>(remoteRecords.size + baseShorts.size)
        val seenIds = HashSet<String>()

        fun applyShortEngagement(short: ShortItem): ShortItem {
            val eng = remoteEngagement[short.id]
            val likeDelta = pendingLikesDelta[short.id] ?: 0
            val effectiveLikes = ((eng?.likesCount?.toInt() ?: short.baseLikesCount) + likeDelta).coerceAtLeast(0)
            val localCommentsSize = localShortCommentsByShortId[short.id]?.size ?: 0
            val effectiveComments = maxOf(eng?.commentsCount?.toInt() ?: 0, short.commentsCount, localCommentsSize)
            val overriddenThumb = pendingThumbnailByMediaId[short.id] ?: short.coverUri
            return short.copy(
                coverUri = overriddenThumb,
                baseLikesCount = effectiveLikes,
                commentsCount = effectiveComments
            )
        }

        remoteRecords.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.forEach { record ->
            val id = record.id.ifBlank { return@forEach }
            if (deletedMediaIds.contains(id)) return@forEach
            if (seenIds.add(id)) {
                val channel = channelMap[record.creatorId] ?: Channel(
                    id = record.creatorId.ifBlank { record.userId },
                    name = record.creatorName.ifBlank { "Vizmo Creator" },
                    handle = record.creatorHandle.ifBlank { "@vizmo" },
                    subscriberCountLabel = "Vizmo Creator",
                    avatarColorHex = record.creatorAvatarColorHex
                )
                result.add(applyShortEngagement(record.toShortItem(channel)))
            }
        }

        baseShorts.forEach { local ->
            if (deletedMediaIds.contains(local.id)) return@forEach
            if (seenIds.add(local.id)) {
                val refreshedChannel = channelMap[local.creator.id] ?: local.creator
                result.add(applyShortEngagement(local.copy(creator = refreshedChannel)))
            }
        }
        return result
    }

    fun updateAppSettings(transform: (VizmoAppSettings) -> VizmoAppSettings) {
        val current = transientState.value.localAppSettingsOverride ?: uiState.value.appSettings
        val updated = transform(current)
        transientState.update { it.copy(localAppSettingsOverride = updated) }
        viewModelScope.launch {
            preferencesRepository.saveAppSettings(updated)
            if (currentUserId.isNotBlank() && currentUserId != "guest_creator") {
                val res = firestoreRepository.saveUserAppSettings(currentUserId, updated)
                if (res.isFailure) {
                    showMessage("Saved on device — cloud sync will retry automatically")
                }
            }
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            preferencesRepository.clearWatchHistory()
            if (currentUserId.isNotBlank() && currentUserId != "guest_creator") {
                syncLibraryToFirestore(historyOverride = emptyList())
            }
            showMessage("Watch history cleared")
        }
    }

    companion object {
        fun factory(
            appContext: Context,
            currentUserId: String,
            currentUserEmail: String = "",
            currentUserPhone: String = ""
        ): ViewModelProvider.Factory {
            val safeContext = appContext.applicationContext
            return viewModelFactory {
                initializer {
                    VizmoViewModel(
                        firestoreRepository = VizmoFirestoreRepository(safeContext),
                        preferencesRepository = VizmoPreferencesRepository(safeContext),
                        currentUserId = currentUserId,
                        currentUserEmail = currentUserEmail,
                        currentUserPhone = currentUserPhone,
                        appContext = safeContext
                    )
                }
            }
        }
    }
}

private fun FirestoreUserCreator.toUserProfile(email: String, phone: String): UserProfile {
    val nf = NumberFormat.getNumberInstance(Locale.US)
    val subsFormatted = "${formatCompactCount(subscriberCount.toInt())} subscribers"
    val viewsFormatted = formatCompactCount(totalViews.toInt())
    val hoursFormatted = "${nf.format(watchHours.toLong())} hrs"
    val setupStatus = MonetizationSetupStatus.fromFirestoreValue(monetizationSetupStatus)
    val shortsEligible = shortsMonetized || MonetizationEngine.isShortsMonetized(
        subscribers = subscriberCount,
        shortsViews = shortsViews,
        totalViews = totalViews,
        setupStatus = setupStatus
    )
    val longEligible = longFormatMonetized || MonetizationEngine.isLongFormatMonetized(
        subscribers = subscriberCount,
        watchHours = watchHours
    )
    val revenueStatus = when {
        shortsEligible && longEligible -> "Shorts + Long Active"
        shortsEligible -> "Shorts 70/30 Active"
        longEligible -> "Long 65/35 Active"
        setupStatus == MonetizationSetupStatus.PENDING -> "Setup Under Review"
        else -> "Growing"
    }
    return UserProfile(
        uid = userId,
        name = displayName.ifBlank { "Vizmo Viewer" },
        email = email,
        phoneNumber = phone,
        handle = handle.ifBlank { "@vizmo_viewer" },
        avatarInitials = avatarInitials.ifBlank { "VV" },
        bio = bio.orEmpty(),
        avatarPhotoUri = avatarPhotoUri?.takeIf { it.isNotBlank() },
        coverPhotoUri = coverPhotoUri?.takeIf { it.isNotBlank() },
        isCreatorChannelCreated = publicCreator,
        subscriberCount = subscriberCount,
        subscriberCountLabel = subsFormatted,
        totalViews = totalViews,
        totalViewsLabel = viewsFormatted,
        shortsViews = shortsViews,
        watchHours = watchHours,
        watchHoursLabel = hoursFormatted,
        shortsMonetized = shortsEligible,
        longFormatMonetized = longEligible,
        monetizationSetupCompleted = monetizationSetupCompleted,
        monetizationSetupStatus = setupStatus,
        payoutStatus = com.example.data.PayoutVerificationStatus.fromFirestoreValue(payoutStatus, setupStatus).firestoreValue,
        revenueGrowthLabel = revenueStatus,
        creatorBalanceUsd = creatorBalanceUsd,
        adRevenueBalanceUsd = adRevenueBalance,
        fanFundingBalanceInr = fanFundingBalance,
        fanFundingBalanceUsd = fanFundingBalanceUsd,
        lifetimeCreatorEarningsUsd = lifetimeCreatorEarningsUsd,
        totalPaidOutUsd = totalPaidOutUsd,
        totalPaidOutInr = totalPaidOutInr,
        adSenseProfileStatus = adSenseProfileStatus
    )
}

private fun FirestoreCreatorPayout.toPayoutRecord(): PayoutRecord {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val streamEnum = com.example.data.PayoutStream.fromFirestoreValue(payoutStream)
    return PayoutRecord(
        id = payoutId.ifBlank { id },
        amountUsd = amountUsd,
        amountInr = if (amountInr > 0.0) amountInr else MonetizationEngine.usdToInr(amountUsd),
        currency = currency.ifBlank { streamEnum.currency },
        payoutStream = streamEnum.firestoreValue,
        scheduleDay = if (scheduleDay > 0) scheduleDay else streamEnum.scheduleDay,
        billingCycle = billingCycle,
        batchId = batchId,
        paymentMethod = paymentMethod,
        linkedEmail = linkedEmail,
        status = status,
        timeAgoLabel = formatRelativeUploadTime(createdMillis)
    )
}

private fun FirestorePayoutRequest.toPayoutRecord(): PayoutRecord {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val streamEnum = com.example.data.PayoutStream.fromFirestoreValue(payoutStream)
    val effectiveUsd = if (transferAmountUsd > 0.0) transferAmountUsd else amountUsd
    return PayoutRecord(
        id = requestId.ifBlank { id },
        amountUsd = effectiveUsd,
        amountInr = if (amountInr > 0.0) amountInr else MonetizationEngine.usdToInr(effectiveUsd),
        currency = currency.ifBlank { streamEnum.currency },
        payoutStream = streamEnum.firestoreValue,
        scheduleDay = if (scheduleDay > 0) scheduleDay else streamEnum.scheduleDay,
        billingCycle = billingCycle.orEmpty(),
        autoTriggered = autoTriggered,
        batchId = batchId.orEmpty(),
        creatorId = creatorId.ifBlank { userId.ifBlank { uid } },
        creatorName = creatorName.orEmpty().ifBlank { "Vizmo Creator" },
        creatorHandle = creatorHandle.orEmpty().ifBlank { "@vizmo" },
        accountHolderName = accountHolderName.orEmpty(),
        bankName = bankName.orEmpty(),
        maskedAccountNumber = maskedAccountNumber.orEmpty(),
        ifscCode = ifscCode.orEmpty(),
        panNumber = panNumber.orEmpty(),
        payoutStatusSnapshot = payoutStatusSnapshot.orEmpty().ifBlank { "verified" },
        paymentMethod = paymentMethod,
        linkedEmail = linkedEmail,
        status = status,
        timeAgoLabel = formatRelativeUploadTime(createdMillis)
    )
}

private fun FirestoreRevenueLedgerEntry.toRevenueLedgerRecord(): RevenueLedgerRecord {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    return RevenueLedgerRecord(
        id = entryId.ifBlank { id },
        videoId = videoId,
        formatType = if (formatType == VideoFormatType.SHORTS.name) VideoFormatType.SHORTS else VideoFormatType.LONG_FORMAT,
        beneficiary = beneficiary,
        creatorSharePercent = creatorSharePercent,
        platformSharePercent = platformSharePercent,
        grossRevenueUsd = grossRevenueUsd,
        creatorRevenueUsd = creatorRevenueUsd,
        platformRevenueUsd = platformRevenueUsd,
        adUnitType = adUnitType,
        timeAgoLabel = formatRelativeUploadTime(createdMillis)
    )
}

private fun FirestoreUserCreator.toChannel(existingPosts: List<CreatorPost>): Channel {
    val setupStatus = MonetizationSetupStatus.fromFirestoreValue(monetizationSetupStatus)
    return Channel(
        id = userId,
        name = displayName.ifBlank { "Vizmo Creator" },
        handle = handle.ifBlank { "@vizmo" },
        subscriberCountLabel = "${formatCompactCount(subscriberCount.toInt())} subscribers",
        avatarColorHex = avatarColorHex,
        isVerified = subscriberCount >= 500L,
        isLiveNow = false,
        hasNewContent = true,
        subscriberCount = subscriberCount,
        totalViews = totalViews,
        shortsViews = shortsViews,
        watchHours = watchHours,
        shortsMonetized = shortsMonetized || MonetizationEngine.isShortsMonetized(
            subscribers = subscriberCount,
            shortsViews = shortsViews,
            totalViews = totalViews,
            setupStatus = setupStatus
        ),
        longFormatMonetized = longFormatMonetized || MonetizationEngine.isLongFormatMonetized(
            subscribers = subscriberCount,
            watchHours = watchHours
        ),
        monetizationSetupStatus = setupStatus,
        bio = bio.orEmpty(),
        avatarPhotoUri = avatarPhotoUri?.takeIf { it.isNotBlank() },
        coverPhotoUri = coverPhotoUri?.takeIf { it.isNotBlank() },
        posts = existingPosts
    )
}

private fun FirestoreVideoRecord.toVideoItem(channel: Channel): VideoItem {
    val parsedCategory = VideoCategory.entries.firstOrNull {
        it.name.equals(category, ignoreCase = true)
    } ?: VideoCategory.ALL
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val relativeUploadLabel = if (liveStream) "Streaming now" else formatRelativeUploadTime(createdMillis)
    return VideoItem(
        id = id,
        title = title,
        channel = channel,
        youtubeVideoId = youtubeVideoId,
        thumbnailUri = thumbnailUrl,
        videoUrl = videoUrl,
        fallbackStreamUrl = fallbackStreamUrl,
        durationLabel = durationLabel,
        viewsCountLabel = if (liveStream) "${formatCompactCount(viewCount.toInt())} watching" else "${formatCompactCount(viewCount.toInt())} views",
        timeAgoLabel = relativeUploadLabel,
        category = parsedCategory,
        formatType = VideoFormatType.LONG_FORMAT,
        viewCount = viewCount,
        watchSeconds = watchSeconds,
        isLive = liveStream,
        isToday = true,
        liveViewersLabel = if (liveStream) "${formatCompactCount(viewCount.toInt())} watching" else null,
        description = description,
        baseLikesCount = baseLikesCount.toInt(),
        subtitleBadge = subtitleBadge,
        keywords = keywords ?: emptyList(),
        location = location,
        uploadCategoryLabel = uploadCategory,
        originalFileName = originalFileName,
        isUserUploaded = true,
        ownerUid = userId,
        createdAtMillis = createdMillis,
        isBoosted = isBoosted,
        boostExpiresAtMillis = resolvedBoostExpiresAtMillis(),
        boostPackageId = boostPackageId,
        isPaidPartnership = paidPartnership,
        sponsorBrandName = sponsorBrandName?.takeIf { it.isNotBlank() },
        tags = tags ?: emptyList(),
        titleLowercase = titleLowercase?.takeIf { it.isNotBlank() } ?: VizmoSearchHelper.normalizeUnicode(title),
        videoHash = videoHash?.takeIf { it.isNotBlank() },
        contentFingerprint = contentFingerprint?.takeIf { it.isNotBlank() },
        status = if (visibility.equals("UNLISTED", ignoreCase = true) || status.equals("unlisted", ignoreCase = true)) "unlisted" else "public",
        isPublic = isEffectivelyPublic(),
        moderationStatus = moderationStatus.ifBlank { "CLEAN" },
        moderationReason = moderationReason?.takeIf { it.isNotBlank() },
        violationCategory = violationCategory?.takeIf { it.isNotBlank() },
        correctionDeadlineAtMillis = resolvedCorrectionDeadlineAtMillis(),
        strikeLocked = strikeLocked,
        appealNote = appealNote?.takeIf { it.isNotBlank() },
        audioMutedTrimmed = audioMutedTrimmed,
        isLiveReplay = isLiveReplay || (!liveStream && subtitleBadge.equals("LIVE REPLAY", ignoreCase = true)),
        liveEndedAtMillis = resolvedLiveEndedAtMillis(),
        expiresAtMillis = resolvedExpiresAtMillis(),
        liveReplayExpired = liveReplayExpired,
        storagePath = storagePath?.takeIf { it.isNotBlank() }
    )
}

private fun FirestoreVideoRecord.toShortItem(channel: Channel): ShortItem {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    return ShortItem(
        id = id,
        title = title,
        caption = description,
        creator = channel,
        musicTrackName = "Original Audio — ${channel.name}",
        youtubeVideoId = youtubeVideoId,
        videoUrl = videoUrl,
        fallbackStreamUrl = fallbackStreamUrl,
        coverUri = thumbnailUrl,
        viewCount = viewCount,
        timeAgoLabel = formatRelativeUploadTime(createdMillis),
        formatType = VideoFormatType.SHORTS,
        baseLikesCount = baseLikesCount.toInt(),
        commentsCount = 0,
        sharesCount = 0,
        location = location,
        uploadCategoryLabel = uploadCategory,
        keywords = keywords ?: emptyList(),
        originalFileName = originalFileName,
        isUserUploaded = true,
        ownerUid = userId,
        createdAtMillis = createdMillis,
        isBoosted = isBoosted,
        boostExpiresAtMillis = resolvedBoostExpiresAtMillis(),
        boostPackageId = boostPackageId,
        isPaidPartnership = paidPartnership,
        sponsorBrandName = sponsorBrandName?.takeIf { it.isNotBlank() },
        tags = tags ?: emptyList(),
        titleLowercase = titleLowercase?.takeIf { it.isNotBlank() } ?: VizmoSearchHelper.normalizeUnicode(title),
        videoHash = videoHash?.takeIf { it.isNotBlank() },
        contentFingerprint = contentFingerprint?.takeIf { it.isNotBlank() },
        status = if (visibility.equals("UNLISTED", ignoreCase = true) || status.equals("unlisted", ignoreCase = true)) "unlisted" else "public",
        isPublic = isEffectivelyPublic(),
        moderationStatus = moderationStatus.ifBlank { "CLEAN" },
        moderationReason = moderationReason?.takeIf { it.isNotBlank() },
        violationCategory = violationCategory?.takeIf { it.isNotBlank() },
        correctionDeadlineAtMillis = resolvedCorrectionDeadlineAtMillis(),
        strikeLocked = strikeLocked,
        appealNote = appealNote?.takeIf { it.isNotBlank() },
        audioMutedTrimmed = audioMutedTrimmed
    )
}

private fun FirestoreUserNotification.toNotificationItem(): NotificationItem {
    val millis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val parsedCategory = when (type.uppercase()) {
        "MILESTONE" -> NotificationCategory.MILESTONES
        "LIKE", "COMMENT", "SUBSCRIBER", "CHEER", "MEMBERSHIP", "BOOST", "BRAND_COLLAB" -> NotificationCategory.ACTIVITY
        else -> NotificationCategory.UPLOADS
    }
    return NotificationItem(
        id = notificationId.ifBlank { id },
        title = title,
        message = message,
        channelName = actorName.ifBlank { "Vizmo" },
        channelColorHex = actorColorHex,
        timeAgo = formatRelativeUploadTime(millis),
        isUnread = unread,
        videoId = videoId,
        channelId = channelId,
        category = parsedCategory,
        createdAtMillis = millis
    )
}

private fun FirestoreLiveCheer.toLiveCheerEvent(): LiveCheerEvent {
    val giftOption = VirtualGiftOption.fromGiftId(giftId)
    val split = MonetizationEngine.computeLiveCheerSplit(
        if (grossAmountUsd > 0.0) grossAmountUsd else giftOption.priceUsd
    )
    return LiveCheerEvent(
        id = cheerId.ifBlank { id },
        videoId = videoId,
        creatorId = creatorId,
        creatorName = creatorName.ifBlank { "Vizmo Creator" },
        senderUserId = senderUserId,
        senderName = senderName.ifBlank { "Vizmo Viewer" },
        senderColorHex = senderColorHex,
        gift = giftOption,
        coinsAmount = if (coinsAmount > 0) coinsAmount else giftOption.coinsAmount,
        grossAmountUsd = split.grossAmountUsd,
        creatorSharePercent = if (creatorSharePercent > 0) creatorSharePercent else split.creatorSharePercent,
        platformSharePercent = if (platformSharePercent > 0) platformSharePercent else split.platformSharePercent,
        creatorShareUsd = if (creatorShareUsd > 0.0) creatorShareUsd else split.creatorShareUsd,
        platformCommissionUsd = if (platformCommissionUsd > 0.0) platformCommissionUsd else split.platformCommissionUsd,
        message = message.orEmpty(),
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

private fun FirestoreChannelMembership.toChannelMembershipRecord(): ChannelMembershipRecord {
    val parsedTier = ChannelMembershipTier.fromTierId(tierId) ?: ChannelMembershipTier.SUPPORTER
    val split = MonetizationEngine.computeChannelMembershipSplit(
        if (monthlyPriceUsd > 0.0) monthlyPriceUsd else parsedTier.monthlyPriceUsd
    )
    return ChannelMembershipRecord(
        id = membershipId.ifBlank { id },
        creatorId = creatorId,
        creatorName = creatorName.ifBlank { "Vizmo Creator" },
        creatorHandle = creatorHandle.ifBlank { "@vizmo_creator" },
        memberUserId = memberUserId,
        memberName = memberName.ifBlank { "Vizmo Member" },
        tier = parsedTier,
        monthlyPriceUsd = split.grossAmountUsd,
        creatorSharePercent = if (creatorSharePercent > 0) creatorSharePercent else split.creatorSharePercent,
        platformSharePercent = if (platformSharePercent > 0) platformSharePercent else split.platformSharePercent,
        creatorShareUsd = if (creatorShareUsd > 0.0) creatorShareUsd else split.creatorShareUsd,
        platformCommissionUsd = if (platformCommissionUsd > 0.0) platformCommissionUsd else split.platformCommissionUsd,
        isActive = status.equals("ACTIVE", ignoreCase = true),
        updatedAtMillis = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

private fun FirestoreBoostRequest.toBoostRequestRecord(): BoostRequestRecord {
    val pkg = BoostPackageTier.fromPackageId(packageId)
    val resolvedPaymentId = paymentId.ifBlank { utrNumber }
    return BoostRequestRecord(
        id = requestId.ifBlank { id },
        videoId = videoId,
        mediaTitle = mediaTitle.ifBlank { "Vizmo Upload" },
        formatType = formatType.ifBlank { VideoFormatType.LONG_FORMAT.name },
        packageId = pkg.packageId,
        packageName = packageName.ifBlank { pkg.displayName },
        durationHours = if (durationHours > 0) durationHours else pkg.durationHours,
        estimatedReachLabel = estimatedReachLabel.ifBlank { pkg.estimatedReachLabel },
        amountInr = if (amountInr > 0.0) amountInr else pkg.amountInr,
        utrNumber = resolvedPaymentId,
        paymentId = resolvedPaymentId,
        paymentGateway = paymentGateway.ifBlank { "razorpay" },
        paymentMethod = paymentMethod.ifBlank { "UPI" },
        voucherNumber = voucherNumber,
        paymentStatus = paymentStatus.ifBlank { "captured" },
        status = status.ifBlank { "ACTIVE" }.uppercase(),
        reviewNotes = reviewNotes,
        boostExpiresAtMillis = resolvedBoostExpiresAtMillis(),
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

private fun FirestorePaymentVoucher.toPaymentVoucherRecord(): PaymentVoucherRecord {
    return PaymentVoucherRecord(
        voucherId = voucherId.ifBlank { id },
        voucherNumber = voucherNumber.ifBlank { voucherId.ifBlank { id } },
        uid = uid.ifBlank { payerUserId },
        payerName = payerName.ifBlank { "Vizmo User" },
        creatorId = creatorId,
        creatorName = creatorName.ifBlank { "Vizmo Creator" },
        actionType = AutomatedPaymentActionType.fromWireValue(actionType),
        itemTitle = itemTitle.ifBlank { "Vizmo Purchase" },
        itemSubtitle = itemSubtitle,
        grossAmountUsd = grossAmountUsd,
        grossAmountInr = grossAmountInr,
        creatorShareUsd = creatorShareUsd,
        platformCommissionUsd = platformCommissionUsd,
        paymentGateway = paymentGateway.ifBlank { "razorpay" },
        paymentId = paymentId,
        orderId = orderId,
        paymentMethodLabel = paymentMethod.ifBlank { "UPI" },
        paymentStatus = paymentStatus.ifBlank { "captured" },
        fulfillmentStatus = fulfillmentStatus.ifBlank { "delivered" },
        createdAtMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

private fun FirestoreBrandCollab.toBrandCollabRequest(): BrandCollabRequest {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    return BrandCollabRequest(
        collabId = collabId.ifBlank { id },
        creatorId = creatorId,
        creatorName = creatorName.ifBlank { "Vizmo Creator" },
        creatorHandle = creatorHandle.ifBlank { "@vizmo_creator" },
        senderUserId = senderUserId,
        senderName = senderName.ifBlank { "Vizmo Partner" },
        brandName = brandName.ifBlank { "Brand Partner" },
        contactInfo = contactInfo,
        campaignBrief = campaignBrief,
        offeredBudget = offeredBudget,
        status = BrandCollabStatus.fromFirestoreValue(status),
        creatorResponseNote = creatorResponseNote?.takeIf { it.isNotBlank() },
        createdAtLabel = formatRelativeUploadTime(createdMillis),
        createdAtMillis = createdMillis
    )
}

private fun FirestorePhotoPost.toCreatorPost(channelLookup: Map<String, Channel>): CreatorPost {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val resolvedId = postId.ifBlank { id }
    val resolvedCreatorId = creatorId.ifBlank { userId }
    val matchedChannel = channelLookup[resolvedCreatorId]
    val resolvedImageUrl = imageUrl.trim().takeIf { it.isNotBlank() }
    val resolvedType = if (!resolvedImageUrl.isNullOrBlank()) "photo" else type.ifBlank { "text" }
    val resolvedAspect = imageAspectRatio?.toFloat()?.takeIf { it in 0.25f..4.0f }
    return CreatorPost(
        id = resolvedId,
        creatorId = resolvedCreatorId,
        text = resolvedText(),
        timeAgo = formatRelativeUploadTime(createdMillis),
        likesCount = likesCount.toInt().coerceAtLeast(0),
        commentsCount = commentsCount.toInt().coerceAtLeast(0),
        badgeLabel = if (resolvedType.equals("photo", ignoreCase = true)) "Photo Post" else "Community",
        type = resolvedType,
        imageUrl = resolvedImageUrl,
        storagePath = storagePath?.takeIf { it.isNotBlank() },
        imageAspectRatio = resolvedAspect,
        keywords = keywords ?: emptyList(),
        linkedVideoId = linkedVideoId?.takeIf { it.isNotBlank() },
        linkedVideoTitle = linkedVideoTitle?.takeIf { it.isNotBlank() },
        linkedVideoThumbnailUrl = linkedVideoThumbnailUrl?.takeIf { it.isNotBlank() },
        linkedVideoDuration = linkedVideoDuration?.takeIf { it.isNotBlank() },
        status = status.ifBlank { "public" },
        moderationStatus = moderationStatus.ifBlank { "CLEAN" },
        moderationReason = moderationReason?.takeIf { it.isNotBlank() },
        violationCategory = violationCategory?.takeIf { it.isNotBlank() },
        creatorName = matchedChannel?.name?.takeIf { it.isNotBlank() } ?: resolvedAuthorName(),
        creatorHandle = matchedChannel?.handle?.takeIf { it.isNotBlank() } ?: resolvedAuthorHandle(),
        creatorAvatarColorHex = matchedChannel?.avatarColorHex ?: creatorAvatarColorHex,
        creatorAvatarPhotoUri = matchedChannel?.avatarPhotoUri ?: resolvedAvatarPhotoUri(),
        createdAtMillis = createdMillis
    )
}

private fun FirestorePostComment.toVideoComment(likedCommentIds: Set<String>): VideoComment {
    val resolvedId = commentId.ifBlank { id }
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    return VideoComment(
        id = resolvedId,
        authorName = authorName.ifBlank { "Vizmo Viewer" },
        authorInitials = authorInitials.ifBlank { "VV" },
        authorColorHex = authorColorHex,
        text = text,
        timeAgo = formatRelativeUploadTime(createdMillis),
        likesCount = likesCount.toInt().coerceAtLeast(0),
        isLiked = likedCommentIds.contains(resolvedId),
        userId = userId,
        createdAtMillis = createdMillis
    )
}




