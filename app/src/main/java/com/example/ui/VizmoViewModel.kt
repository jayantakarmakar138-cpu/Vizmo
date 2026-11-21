package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DistributionTier
import com.example.data.FirestoreCreatorEarnings
import com.example.data.FirestoreCreatorPayout
import com.example.data.FirestoreMonetizationApplication
import com.example.data.FirestorePayoutRequest
import com.example.data.FirestorePayoutSettings
import com.example.data.FirestoreRevenueLedgerEntry
import com.example.data.FirestoreUserCreator
import com.example.data.FirestoreUserLibrary
import com.example.data.FirestoreUserNotification
import com.example.data.FirestoreVideoComment
import com.example.data.FirestoreVideoEngagement
import com.example.data.FirestoreVideoRecord
import com.example.data.MonetizationEngine
import com.example.data.MonetizationFormValidator
import com.example.data.MonetizationSetupFormInput
import com.example.data.PersistedUserState
import com.example.data.RevenueBeneficiary
import com.example.data.VideoRankingEngine
import com.example.data.VizmoAdFormat
import com.example.data.VizmoAdSurface
import com.example.data.VizmoFirestoreRepository
import com.example.data.VizmoPreferencesRepository
import com.example.data.VizmoSampleCatalog
import com.example.data.YouTubeDynamicService
import com.example.data.model.Channel
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPayoutKycSummary
import com.example.data.model.CreatorPost
import com.example.data.model.MonetizationSetupStatus
import com.example.data.model.NotificationCategory
import com.example.data.model.NotificationItem
import com.example.data.model.PayoutRecord
import com.example.data.model.RevenueLedgerRecord
import com.example.data.model.ShortItem
import com.example.data.model.SubscriptionFilter
import com.example.data.model.UploadContentCategory
import com.example.data.model.UserProfile
import com.example.data.model.VideoCategory
import com.example.data.model.VideoComment
import com.example.data.model.VideoFormatType
import com.example.data.model.VideoItem
import com.example.data.model.VizmoTab
import com.example.data.model.buildCreatorTimeline
import com.example.data.model.formatRelativeUploadTime
import com.example.notifications.VizmoNotificationHelper
import com.example.ui.components.formatCompactCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID

enum class CreateMode {
    MENU,
    UPLOAD_VIDEO,
    CREATE_SHORT,
    GO_LIVE
}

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
    val creatorEarningsResult: Result<FirestoreCreatorEarnings?> = Result.success(null),
    val creatorPayoutsResult: Result<List<FirestoreCreatorPayout>> = Result.success(emptyList()),
    val payoutRequestsResult: Result<List<FirestorePayoutRequest>> = Result.success(emptyList()),
    val payoutSettingsResult: Result<FirestorePayoutSettings?> = Result.success(null),
    val monetizationApplicationResult: Result<FirestoreMonetizationApplication?> = Result.success(null),
    val revenueLedgerResult: Result<List<FirestoreRevenueLedgerEntry>> = Result.success(emptyList()),
    val userNotificationsResult: Result<List<FirestoreUserNotification>> = Result.success(emptyList())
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
    val selectedShortId: String? = null,
    val snackbarMessage: String? = null
) {
    val unreadNotificationsCount: Int
        get() = notifications.count { it.isUnread }

    val activeVideo: VideoItem?
        get() = videos.firstOrNull { it.id == activeVideoId }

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
            videos.filter { it.channel.id == id || it.ownerUid == id }
                .sortedByDescending { it.createdAtMillis }
        } ?: emptyList()

    val selectedCreatorShorts: List<ShortItem>
        get() = selectedCreatorProfileId?.let { id ->
            shorts.filter { it.creator.id == id || it.ownerUid == id }
                .sortedByDescending { it.createdAtMillis }
        } ?: emptyList()

    val selectedCreatorTimeline: List<CreatorMediaItem>
        get() = buildCreatorTimeline(
            videos = selectedCreatorVideos,
            shorts = selectedCreatorShorts,
            formatViewsLabel = { views -> "${formatCompactCount(views.toInt())} views" }
        )

    val selectedCreatorPosts: List<CreatorPost>
        get() = selectedCreatorChannel?.posts ?: emptyList()

    val filteredHomeVideos: List<VideoItem>
        get() {
            val tokens = searchQuery.trim().lowercase()
                .removePrefix("#")
                .removePrefix("@")
                .split(Regex("[\\s,]+"))
                .map { it.trim().removePrefix("#").removePrefix("@") }
                .filter { it.isNotBlank() }

            val matched = videos.filter { video ->
                val categoryMatches = selectedCategory.matchesVideo(video)
                val queryMatches = if (tokens.isEmpty()) {
                    true
                } else {
                    val searchable = buildString {
                        append(video.title.lowercase()).append(' ')
                        append(video.channel.name.lowercase()).append(' ')
                        append(video.channel.handle.lowercase()).append(' ')
                        append(video.category.label.lowercase()).append(' ')
                        append(video.uploadCategoryLabel?.lowercase().orEmpty()).append(' ')
                        append(video.location?.lowercase().orEmpty()).append(' ')
                        append(video.description.lowercase()).append(' ')
                        append(video.keywords.joinToString(" ").lowercase()).append(' ')
                        append(video.youtubeVideoId?.lowercase().orEmpty())
                    }
                    tokens.all { token -> searchable.contains(token) }
                }
                categoryMatches && queryMatches
            }

            return if (tokens.isEmpty()) {
                VideoRankingEngine.rankHomeOrCategoryFeed(
                    matchedVideos = matched,
                    selectedCategory = selectedCategory
                )
            } else {
                VideoRankingEngine.rankSearchResults(
                    matchedVideos = matched,
                    tokens = tokens
                )
            }
        }

    val filteredHomeShorts: List<ShortItem>
        get() {
            val tokens = searchQuery.trim().lowercase()
                .removePrefix("#")
                .removePrefix("@")
                .split(Regex("[\\s,]+"))
                .map { it.trim().removePrefix("#").removePrefix("@") }
                .filter { it.isNotBlank() }

            return shorts.filter { shortItem ->
                val catMatches = selectedCategory.matchesShort(shortItem)
                val queryMatches = if (tokens.isEmpty()) {
                    true
                } else {
                    val searchable = buildString {
                        append(shortItem.title.lowercase()).append(' ')
                        append(shortItem.caption.lowercase()).append(' ')
                        append(shortItem.creator.name.lowercase()).append(' ')
                        append(shortItem.creator.handle.lowercase()).append(' ')
                        append(shortItem.musicTrackName.lowercase()).append(' ')
                        append(shortItem.uploadCategoryLabel?.lowercase().orEmpty()).append(' ')
                        append(shortItem.location?.lowercase().orEmpty()).append(' ')
                        append(shortItem.keywords.joinToString(" ").lowercase())
                    }
                    tokens.all { token -> searchable.contains(token) }
                }
                catMatches && queryMatches
            }
        }

    val matchingSearchChannels: List<Channel>
        get() {
            val query = searchQuery.trim().lowercase().removePrefix("@")
            if (query.isBlank()) return emptyList()
            val tokens = query.split(Regex("[\\s,]+")).filter { it.isNotBlank() }
            if (tokens.isEmpty()) return emptyList()
            return channels.filter { channel ->
                val searchable = "${channel.name.lowercase()} ${channel.handle.lowercase()} ${channel.bio.lowercase()}"
                tokens.all { token -> searchable.contains(token) }
            }.sortedWith(
                compareByDescending<Channel> { it.name.lowercase().startsWith(query) }
                    .thenByDescending { it.subscriberCount }
            ).take(8)
        }

    val liveSearchSuggestions: List<String>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isBlank()) return searchSuggestions
            val localMatches = LinkedHashSet<String>()
            channels.forEach { ch ->
                if (ch.name.lowercase().contains(q) || ch.handle.lowercase().contains(q)) {
                    localMatches.add(ch.name)
                }
            }
            videos.forEach { vid ->
                if (vid.title.lowercase().contains(q)) {
                    localMatches.add(vid.title.take(36))
                }
                vid.keywords.forEach { kw ->
                    if (kw.lowercase().contains(q)) {
                        localMatches.add(kw)
                    }
                }
            }
            searchSuggestions.forEach { localMatches.add(it) }
            return localMatches.take(10)
        }

    val trendingVideos: List<VideoItem>
        get() = VideoRankingEngine.rankHomeOrCategoryFeed(videos, VideoCategory.TRENDING)

    val testingPoolVideos: List<VideoItem>
        get() = videos.filter { it.distributionTier == DistributionTier.INITIAL_TESTING_POOL }

    val subscribedChannels: List<Channel>
        get() = channels.filter { subscribedChannelIds.contains(it.id) }

    val subscriptionFeedVideos: List<VideoItem>
        get() {
            val base = videos.filter { subscribedChannelIds.contains(it.channel.id) }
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
        get() = historyVideoIds.mapNotNull { id -> videos.firstOrNull { it.id == id } }

    val watchLaterVideos: List<VideoItem>
        get() = videos.filter { watchLaterIds.contains(it.id) }

    val likedVideos: List<VideoItem>
        get() = videos.filter { likedVideoIds.contains(it.id) }

    val userUploadedVideos: List<VideoItem>
        get() = videos
            .filter { it.isUserUploaded || (userProfile.uid.isNotBlank() && it.ownerUid == userProfile.uid) }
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
    val snackbarMessage: String? = null
)

class VizmoViewModel(
    private val firestoreRepository: VizmoFirestoreRepository,
    private val preferencesRepository: VizmoPreferencesRepository,
    private val currentUserId: String,
    private val currentUserEmail: String = "",
    private val currentUserPhone: String = "",
    private val appContext: Context? = null
) : ViewModel() {

    private val transientState = MutableStateFlow(TransientUiState())
    private var suggestionJob: Job? = null
    private val payoutReadyNotified = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile
    private var latestPayoutSettings: FirestorePayoutSettings? = null
    private var previousSyncedTopicChannels: Set<String> = emptySet()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val activeVideoCommentsFlow = transientState
        .map { it.activeVideoId }
        .distinctUntilChanged()
        .flatMapLatest { videoId ->
            if (videoId.isNullOrBlank() || currentUserId.isBlank()) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.observeVideoComments(videoId)
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val categoryVideosFlow = transientState
        .map { it.selectedCategory }
        .distinctUntilChanged()
        .flatMapLatest { category ->
            if (currentUserId.isBlank() || category == VideoCategory.ALL || category == VideoCategory.TRENDING) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.observeVideosByCategory(category)
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    private val realtimeSearchVideosFlow = transientState
        .map { Triple(it.isSearchActive, it.searchQuery.trim(), it.selectedCategory) }
        .distinctUntilChanged()
        .debounce(120L)
        .flatMapLatest { (searchActive, query, category) ->
            if (currentUserId.isBlank() || !searchActive || query.isBlank()) {
                flowOf(Result.success(emptyList()))
            } else {
                firestoreRepository.searchVideosRealtime(query, category)
            }
        }

    private val firestoreBundleFlow = if (currentUserId.isBlank()) {
        flowOf(FirestoreSnapshotBundle())
    } else {
        val coreFlow = combine(
            firestoreRepository.observeCurrentUser(currentUserId),
            firestoreRepository.observeUserLibrary(currentUserId),
            firestoreRepository.observePublicCreators(),
            firestoreRepository.observePublicVideos(),
            firestoreRepository.observeCreatorVideos(currentUserId)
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
            firestoreRepository.observePayoutSettings(currentUserId),
            firestoreRepository.observeMonetizationApplication(currentUserId),
            firestoreRepository.observeCreatorPayoutRequests(currentUserId)
        ) { settingsRes, appRes, reqRes ->
            Triple(settingsRes, appRes, reqRes)
        }
        val monetizationAndNotifsFlow = combine(
            firestoreRepository.observeCreatorEarnings(currentUserId),
            firestoreRepository.observeCreatorPayouts(currentUserId),
            firestoreRepository.observeCreatorRevenueLedger(currentUserId),
            firestoreRepository.observeUserNotifications(currentUserId),
            kycAndPayoutReqFlow
        ) { earningsRes, payoutsRes, ledgerRes, notifsRes, kycTriple ->
            Pair(
                Pair(earningsRes, kycTriple),
                Triple(payoutsRes, ledgerRes, notifsRes)
            )
        }
        combine(
            coreFlow,
            firestoreRepository.observeAllVideoEngagement(),
            firestoreRepository.observeChannelStats(),
            activeVideoCommentsFlow,
            combine(monetizationAndNotifsFlow, searchAndCategoryFlow) { monPair, queryPair -> monPair to queryPair }
        ) { core, engagementRes, channelStatsRes, activeCommentsRes, extra ->
            val earningsRes = extra.first.first.first
            val kycTriple = extra.first.first.second
            val triple = extra.first.second
            val queryPair = extra.second
            core.copy(
                categoryVideosResult = queryPair.first,
                searchVideosResult = queryPair.second,
                videoEngagementResult = engagementRes,
                channelStatsResult = channelStatsRes,
                activeCommentsResult = activeCommentsRes,
                creatorEarningsResult = earningsRes,
                creatorPayoutsResult = triple.first,
                payoutRequestsResult = kycTriple.third,
                payoutSettingsResult = kycTriple.first,
                monetizationApplicationResult = kycTriple.second,
                revenueLedgerResult = triple.second,
                userNotificationsResult = triple.third
            )
        }
    }

    val uiState: StateFlow<VizmoUiState> = combine(
        transientState,
        preferencesRepository.userState,
        firestoreBundleFlow
    ) { transient: TransientUiState, persisted: PersistedUserState, remote: FirestoreSnapshotBundle ->
        val remoteCreator = remote.userCreatorResult.getOrNull()
        val remoteLibrary = remote.userLibraryResult.getOrNull()
        val remoteCreators = remote.publicCreatorsResult.getOrNull().orEmpty()
        val remoteEngagement = remote.videoEngagementResult.getOrNull().orEmpty()
        val remoteChannelStats = remote.channelStatsResult.getOrNull().orEmpty()
        val remoteActiveComments = remote.activeCommentsResult.getOrNull().orEmpty()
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
        ).firstOrNull()

        val mergedChannels = mergeChannels(
            baseChannels = transient.channels,
            remoteCreators = remoteCreators,
            currentCreator = remoteCreator,
            remoteChannelStats = remoteChannelStats,
            pendingSubDelta = transient.pendingSubDeltaByChannel
        )

        val enrichedVideos = VideoRankingEngine.enrichVideos(
            videos = mergeVideos(
                baseVideos = transient.videos,
                remoteRecords = combinedRemoteRecords.filter { it.formatType != VideoFormatType.SHORTS.name },
                channels = mergedChannels,
                remoteEngagement = remoteEngagement,
                pendingLikesDelta = transient.pendingLikesDeltaByVideo,
                pendingDislikesDelta = transient.pendingDislikesDeltaByVideo,
                activeVideoId = transient.activeVideoId,
                remoteActiveComments = remoteActiveComments,
                likedCommentIds = transient.likedCommentIds
            ),
            extraImpressions = transient.impressionsByMediaId,
            extraClicks = transient.clicksByMediaId,
            extraWatchSeconds = transient.watchDeltaByMediaId,
            extraShares = transient.sharesByMediaId
        )

        val enrichedShorts = VideoRankingEngine.rankShortsFeed(
            VideoRankingEngine.enrichShorts(
                shorts = mergeShorts(
                    baseShorts = transient.shorts,
                    remoteRecords = combinedRemoteRecords.filter { it.formatType == VideoFormatType.SHORTS.name },
                    channels = mergedChannels,
                    remoteEngagement = remoteEngagement,
                    pendingLikesDelta = transient.pendingLikesDeltaByVideo
                ),
                extraImpressions = transient.impressionsByMediaId,
                extraClicks = transient.clicksByMediaId,
                extraWatchSeconds = transient.watchDeltaByMediaId,
                extraShares = transient.sharesByMediaId
            )
        )

        val remoteEarnings = remote.creatorEarningsResult.getOrNull()
        val remotePayoutSettings = remote.payoutSettingsResult.getOrNull()
        val remoteMonetizationApp = remote.monetizationApplicationResult.getOrNull()
        latestPayoutSettings = remotePayoutSettings

        val baseActiveProfile = remoteCreator?.toUserProfile(currentUserEmail, currentUserPhone)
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

        val resolvedSetupStatus = when {
            remoteMonetizationApp != null -> MonetizationSetupStatus.fromFirestoreValue(remoteMonetizationApp.status)
            remoteCreator != null && remoteCreator.monetizationSetupStatus.isNotBlank() ->
                MonetizationSetupStatus.fromFirestoreValue(remoteCreator.monetizationSetupStatus)
            remotePayoutSettings != null -> MonetizationSetupStatus.fromFirestoreValue(remotePayoutSettings.kycStatus)
            else -> baseActiveProfile.monetizationSetupStatus
        }
        val resolvedSetupCompleted = remoteCreator?.monetizationSetupCompleted == true ||
            remoteMonetizationApp != null ||
            remotePayoutSettings != null ||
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
                kycStatus = resolvedSetupStatus,
                reviewNotes = remoteMonetizationApp.reviewNotes.orEmpty()
            )
            else -> baseActiveProfile.payoutKycSummary
        }

        val resolvedShortsMonetized = (remoteCreator?.shortsMonetized == true) ||
            MonetizationEngine.isShortsMonetized(
                subscribers = baseActiveProfile.subscriberCount,
                shortsViews = baseActiveProfile.shortsViews,
                totalViews = baseActiveProfile.totalViews,
                setupStatus = resolvedSetupStatus
            )
        val resolvedLongMonetized = (remoteCreator?.longFormatMonetized == true) ||
            MonetizationEngine.isLongFormatMonetized(
                subscribers = baseActiveProfile.subscriberCount,
                watchHours = baseActiveProfile.watchHours
            )
        val resolvedRevenueLabel = when {
            resolvedShortsMonetized && resolvedLongMonetized -> "Shorts + Long Active"
            resolvedShortsMonetized -> "Shorts 70/30 Active"
            resolvedLongMonetized -> "Long 65/35 Active"
            resolvedSetupStatus == MonetizationSetupStatus.PENDING -> "Setup Under Review"
            else -> "Growing"
        }

        val activeProfile = baseActiveProfile.copy(
            creatorBalanceUsd = if (remoteEarnings != null) {
                maxOf(baseActiveProfile.creatorBalanceUsd, remoteEarnings.balanceUsd)
            } else {
                baseActiveProfile.creatorBalanceUsd
            },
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
            adSenseProfileStatus = remoteEarnings?.adSenseProfileStatus?.ifBlank {
                baseActiveProfile.adSenseProfileStatus
            } ?: baseActiveProfile.adSenseProfileStatus,
            monetizationSetupCompleted = resolvedSetupCompleted,
            monetizationSetupStatus = resolvedSetupStatus,
            payoutKycSummary = kycSummary,
            shortsMonetized = resolvedShortsMonetized,
            longFormatMonetized = resolvedLongMonetized,
            revenueGrowthLabel = resolvedRevenueLabel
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
            selectedShortId = transient.selectedShortId,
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
        hydrateYouTubeMetadata()
        observeAutoPayoutThreshold()
        observePushTopicsAndRealTimeAlerts()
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
                        if (profile.uid == currentUserId &&
                            MonetizationEngine.isPayoutThresholdReached(profile.creatorBalanceUsd) &&
                            payoutReadyNotified.compareAndSet(false, true)
                        ) {
                            showMessage(
                                "Payout threshold reached (${MonetizationEngine.formatUsd(profile.creatorBalanceUsd)})! Request your payout in Earnings & Analytics."
                            )
                        }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (t: Throwable) {
                android.util.Log.d("VizmoViewModel", "Payout threshold observer stopped safely: ${t.message}")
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
        transientState.update { state ->
            val updatedClicks = state.clicksByMediaId.toMutableMap().apply {
                this[videoId] = (this[videoId] ?: 0L) + 1L
            }
            state.copy(
                inlinePlayingVideoId = null,
                activeVideoId = videoId,
                isPlayerExpanded = true,
                isPlayerFullscreen = false,
                isNotificationsSheetOpen = false,
                isCreateSheetOpen = false,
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
            preferencesRepository.recordWatchHistory(videoId)
            val snapshot = uiState.value
            val updatedHistory = (listOf(videoId) + snapshot.historyVideoIds.filter { it != videoId }).take(20)
            val watchHoursDelta = watchDeltaSeconds.toDouble() / 3600.0
            val targetVideoBefore = snapshot.videos.firstOrNull { it.id == videoId }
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
                if (syncResult.isSuccess) {
                    delay(250L)
                } else {
                    applyLocalSubscriptionDelta(channelId, delta)
                }
                if (willSubscribe && channelId != currentUserId && !channelId.startsWith("ch_")) {
                    val notifId = "sub_${channelId}_${currentUserId}"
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
                    val projectedSubs = targetChannel.subscriberCount + 1L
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
                transientState.update { state ->
                    val updatedPending = state.pendingSubDeltaByChannel.toMutableMap()
                    val remaining = (updatedPending[channelId] ?: 0L) - delta
                    if (remaining == 0L) updatedPending.remove(channelId) else updatedPending[channelId] = remaining
                    state.copy(pendingSubDeltaByChannel = updatedPending)
                }
            }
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
                    val targetOwner = videoBefore.ownerUid
                    if (targetOwner.isNotBlank() &&
                        targetOwner != "guest_creator" &&
                        !targetOwner.startsWith("ch_") &&
                        targetOwner != currentUserId
                    ) {
                        firestoreRepository.createNotificationIfAbsent(
                            recipientUid = targetOwner,
                            notification = FirestoreUserNotification(
                                notificationId = "like_${videoId}_${currentUserId}",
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
        val current = uiState.value.watchLaterIds
        val alreadySaved = current.contains(videoId)
        val next = if (alreadySaved) current - videoId else current + videoId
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
                    val targetOwner = shortBefore.ownerUid
                    if (targetOwner.isNotBlank() &&
                        targetOwner != "guest_creator" &&
                        !targetOwner.startsWith("ch_") &&
                        targetOwner != currentUserId
                    ) {
                        firestoreRepository.createNotificationIfAbsent(
                            recipientUid = targetOwner,
                            notification = FirestoreUserNotification(
                                notificationId = "slike_${shortId}_${currentUserId}",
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
        historyOverride: List<String>? = null
    ) {
        val snapshot = uiState.value
        firestoreRepository.saveUserLibraryState(
            uid = currentUserId,
            subscribedChannelIds = (subscribedOverride ?: snapshot.subscribedChannelIds).toList(),
            likedVideoIds = (likedOverride ?: snapshot.likedVideoIds).toList(),
            dislikedVideoIds = (dislikedOverride ?: snapshot.dislikedVideoIds).toList(),
            watchLaterIds = (watchLaterOverride ?: snapshot.watchLaterIds).toList(),
            likedShortIds = (likedShortOverride ?: snapshot.likedShortIds).toList(),
            historyVideoIds = historyOverride ?: snapshot.historyVideoIds
        )
    }

    fun addComment(videoId: String, commentText: String) {
        val trimmed = commentText.trim().take(1000)
        if (trimmed.isEmpty()) return
        val snapshot = uiState.value
        val activeProfile = snapshot.userProfile
        val videoBefore = snapshot.videos.firstOrNull { it.id == videoId }
        val commentId = "c_${UUID.randomUUID()}"
        val nowMillis = System.currentTimeMillis()
        val newComment = VideoComment(
            id = commentId,
            authorName = activeProfile.name,
            authorInitials = activeProfile.avatarInitials,
            authorColorHex = 0xFFFF6600,
            text = trimmed,
            timeAgo = "Just now",
            likesCount = 0,
            isLiked = false,
            userId = currentUserId.ifBlank { "guest" },
            createdAtMillis = nowMillis
        )
        transientState.update { state ->
            state.copy(
                videos = state.videos.map { video ->
                    if (video.id == videoId) {
                        video.copy(comments = listOf(newComment) + video.comments)
                    } else {
                        video
                    }
                }
            )
        }
        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val res = firestoreRepository.postVideoComment(
                    videoId = videoId,
                    commentId = commentId,
                    authorUid = currentUserId,
                    authorName = activeProfile.name,
                    authorInitials = activeProfile.avatarInitials,
                    authorColorHex = 0xFFFF6600,
                    text = trimmed,
                    initialLikes = (videoBefore?.baseLikesCount ?: 0).toLong(),
                    initialDislikes = (videoBefore?.dislikesCount ?: 0).toLong(),
                    initialComments = (videoBefore?.comments?.size ?: 0).toLong()
                )
                if (res.isFailure) {
                    showMessage("Comment saved locally — cloud sync pending")
                } else if (videoBefore != null) {
                    val targetOwner = videoBefore.ownerUid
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
                                actorName = activeProfile.name,
                                actorColorHex = 0xFFFF6600,
                                type = "COMMENT",
                                title = "${activeProfile.name} commented on \"${videoBefore.title.take(40)}\"",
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
            state.copy(
                likedCommentIds = nextLiked,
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

    fun openCreateSheet(mode: CreateMode = CreateMode.MENU) {
        if (mode != CreateMode.MENU && !uiState.value.userProfile.isCreatorChannelCreated) {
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
                transientState.update {
                    it.copy(
                        isMonetizationSetupSheetOpen = false,
                        isSubmittingMonetizationSetup = false,
                        snackbarMessage = "Monetization & Bank details submitted for review! You only need to fill this once."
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

    fun requestCreatorPayout() {
        if (currentUserId.isBlank()) {
            showMessage("Please sign in with Google to request a payout.")
            return
        }
        val profile = uiState.value.userProfile
        if (!MonetizationEngine.isPayoutThresholdReached(profile.creatorBalanceUsd)) {
            val remaining = MonetizationEngine.remainingUntilPayoutUsd(profile.creatorBalanceUsd)
            showMessage("Minimum payout is $50.00 USD (${MonetizationEngine.formatUsd(remaining)} remaining).")
            return
        }
        val hasActivePending = uiState.value.pendingPayoutRequests.any {
            it.status.equals("PENDING", ignoreCase = true)
        }
        if (hasActivePending) {
            showMessage("You already have a pending payout request under review.")
            return
        }
        transientState.update { it.copy(isSubmittingPayoutRequest = true) }
        viewModelScope.launch {
            val result = firestoreRepository.submitCreatorPayoutRequest(
                uid = currentUserId,
                creatorName = profile.name,
                creatorHandle = profile.handle,
                linkedEmail = profile.email.ifBlank { currentUserEmail },
                amountUsd = profile.creatorBalanceUsd,
                payoutSettings = latestPayoutSettings
            )
            if (result.isSuccess) {
                transientState.update {
                    it.copy(
                        isSubmittingPayoutRequest = false,
                        snackbarMessage = "Payout request of ${MonetizationEngine.formatUsd(profile.creatorBalanceUsd)} submitted!"
                    )
                }
            } else {
                val errMsg = result.exceptionOrNull()?.localizedMessage
                    ?: "Could not submit payout request. Please retry."
                transientState.update {
                    it.copy(
                        isSubmittingPayoutRequest = false,
                        snackbarMessage = errMsg
                    )
                }
            }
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
        if (mode != CreateMode.MENU && !uiState.value.userProfile.isCreatorChannelCreated) {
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
        transientState.update { it.copy(isCreateSheetOpen = false, createMode = CreateMode.MENU) }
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
        durationLabel: String? = null
    ) {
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
                durationLabel = durationLabel
            )
            return
        }

        val profile = uiState.value.userProfile
        val creatorId = currentUserId.ifBlank { "guest_creator" }
        val cleanTitle = title.trim().take(200).ifEmpty {
            if (isLive) "Live Creator Studio Session" else "My Vizmo Creator Upload"
        }
        val cleanLocation = location?.trim()?.take(120)?.takeIf { it.isNotBlank() }
        val cleanDesc = description.trim().take(2000).ifBlank {
            "Original upload created in Vizmo Studio."
        }
        val cleanKeywords = buildSearchKeywords(
            rawTags = tags,
            categoryLabel = uploadCategory.displayLabel,
            feedCategoryLabel = uploadCategory.feedCategory.label,
            location = cleanLocation,
            isShorts = false,
            title = cleanTitle,
            creatorName = profile.name,
            creatorHandle = profile.handle
        )
        val fileLabel = mediaDisplayName?.trim()?.take(160)?.takeIf { it.isNotBlank() }
            ?: mediaUri?.lastPathSegment?.take(160)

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
        val directUriString = mediaUri?.toString()
        val resolvedThumbnailUrl = customThumbnailUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }
            ?: directUriString
        val resolvedDuration = when {
            isLive -> "LIVE"
            !durationLabel.isNullOrBlank() -> durationLabel.trim().take(24)
            else -> "ORIGINAL"
        }
        val videoUrl = directUriString ?: "vizmo://live/$docId"
        val fallbackUrl = directUriString
            ?: "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4"
        val resolvedCategory = if (isLive) VideoCategory.LIVE else uploadCategory.feedCategory

        val newVideo = VideoItem(
            id = docId,
            youtubeVideoId = null,
            title = cleanTitle,
            channel = creatorChannel,
            thumbnailUri = resolvedThumbnailUrl,
            videoUrl = videoUrl,
            fallbackStreamUrl = fallbackUrl,
            durationLabel = resolvedDuration,
            viewsCountLabel = if (isLive) "128 watching" else "1 view",
            timeAgoLabel = if (isLive) "Streaming now" else "Just now",
            category = resolvedCategory,
            formatType = VideoFormatType.LONG_FORMAT,
            viewCount = 1L,
            watchSeconds = 60L,
            isLive = isLive,
            isToday = true,
            liveViewersLabel = if (isLive) "128 watching" else null,
            description = cleanDesc,
            baseLikesCount = 1,
            subtitleBadge = if (isLive) "LIVE" else "ORIGINAL",
            accentGradientColors = listOf(0xFF261206, 0xFFFF6600),
            keywords = cleanKeywords,
            location = cleanLocation,
            uploadCategoryLabel = uploadCategory.displayLabel,
            originalFileName = fileLabel,
            isUserUploaded = true,
            ownerUid = creatorId,
            createdAtMillis = nowMillis
        )

        transientState.update { state ->
            val updatedChannels = if (state.channels.any { it.id == creatorChannel.id }) {
                state.channels
            } else {
                listOf(creatorChannel) + state.channels
            }
            state.copy(
                videos = listOf(newVideo) + state.videos,
                channels = updatedChannels,
                isCreateSheetOpen = false,
                createMode = CreateMode.MENU,
                activeTab = VizmoTab.HOME,
                selectedCategory = VideoCategory.ALL,
                snackbarMessage = when {
                    isLive -> "You are LIVE on Vizmo!"
                    currentUserId.isBlank() -> "Original video published to preview feed"
                    else -> "Uploading original video metadata to Firestore..."
                }
            )
        }

        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val record = FirestoreVideoRecord(
                    userId = currentUserId,
                    creatorId = creatorId,
                    creatorName = profile.name,
                    creatorHandle = profile.handle,
                    creatorAvatarColorHex = 0xFFFF6600,
                    title = cleanTitle,
                    description = cleanDesc,
                    videoUrl = videoUrl,
                    fallbackStreamUrl = fallbackUrl,
                    youtubeVideoId = null,
                    thumbnailUrl = resolvedThumbnailUrl,
                    formatType = VideoFormatType.LONG_FORMAT.name,
                    category = resolvedCategory.name,
                    visibility = "PUBLIC",
                    viewCount = 1L,
                    watchSeconds = 60L,
                    baseLikesCount = 1L,
                    durationLabel = resolvedDuration,
                    liveStream = isLive,
                    subtitleBadge = if (isLive) "LIVE" else "ORIGINAL",
                    location = cleanLocation,
                    uploadCategory = uploadCategory.displayLabel,
                    originalFileName = fileLabel,
                    originalUpload = true,
                    keywords = cleanKeywords
                )
                val res = firestoreRepository.publishVideoRecord(docId, record)
                if (res.isSuccess) {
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
                            sentCount > 0 -> "Video synced — notified $sentCount followers!"
                            else -> "Original video synced to Vizmo feed"
                        }
                    )
                } else {
                    showMessage("Saved locally — cloud sync retry pending")
                }
            }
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
        durationLabel: String? = null
    ) {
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

        val profile = uiState.value.userProfile
        val creatorId = currentUserId.ifBlank { "guest_creator" }
        val cleanTitle = title.trim().take(200).ifEmpty { "My New Vizmo Short" }
        val cleanCaption = caption.trim().take(2000).ifBlank { "#vizmo #shorts #original" }
        val cleanLocation = location?.trim()?.take(120)?.takeIf { it.isNotBlank() }
        val cleanKeywords = buildSearchKeywords(
            rawTags = tags,
            categoryLabel = uploadCategory.displayLabel,
            feedCategoryLabel = uploadCategory.feedCategory.label,
            location = cleanLocation,
            isShorts = true,
            title = cleanTitle,
            creatorName = profile.name,
            creatorHandle = profile.handle
        )
        val fileLabel = mediaDisplayName?.trim()?.take(160)?.takeIf { it.isNotBlank() }
            ?: mediaUri.lastPathSegment?.take(160)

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
        val directUriString = mediaUri.toString()
        val resolvedThumbnailUrl = customThumbnailUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() }
            ?: directUriString
        val resolvedDuration = durationLabel?.trim()?.take(24)?.takeIf { it.isNotBlank() } ?: "0:45"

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
            viewCount = 1L,
            timeAgoLabel = "Just now",
            formatType = VideoFormatType.SHORTS,
            baseLikesCount = 1,
            commentsCount = 0,
            sharesCount = 0,
            location = cleanLocation,
            uploadCategoryLabel = uploadCategory.displayLabel,
            keywords = cleanKeywords,
            originalFileName = fileLabel,
            isUserUploaded = true,
            ownerUid = creatorId,
            createdAtMillis = nowMillis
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
                activeTab = VizmoTab.SHORTS,
                snackbarMessage = if (currentUserId.isBlank()) {
                    "Original Short pushed to Testing Feed & Shorts preview"
                } else {
                    "Publishing original Short to Initial Testing Pool..."
                }
            )
        }

        if (currentUserId.isNotBlank()) {
            viewModelScope.launch {
                val record = FirestoreVideoRecord(
                    userId = currentUserId,
                    creatorId = creatorId,
                    creatorName = profile.name,
                    creatorHandle = profile.handle,
                    creatorAvatarColorHex = 0xFFFF6600,
                    title = cleanTitle,
                    description = cleanCaption,
                    videoUrl = directUriString,
                    fallbackStreamUrl = directUriString,
                    youtubeVideoId = null,
                    thumbnailUrl = resolvedThumbnailUrl,
                    formatType = VideoFormatType.SHORTS.name,
                    category = uploadCategory.feedCategory.name,
                    visibility = "PUBLIC",
                    viewCount = 1L,
                    watchSeconds = 15L,
                    baseLikesCount = 1L,
                    durationLabel = resolvedDuration,
                    liveStream = false,
                    subtitleBadge = "ORIGINAL",
                    location = cleanLocation,
                    uploadCategory = uploadCategory.displayLabel,
                    originalFileName = fileLabel,
                    originalUpload = true,
                    keywords = cleanKeywords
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
                        if (sentCount > 0) "Short synced — notified $sentCount followers!"
                        else "Original Short synced to Firestore Shorts feed"
                    )
                } else {
                    showMessage("Short saved locally — cloud sync retry pending")
                }
            }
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
        creatorName: String = "",
        creatorHandle: String = ""
    ): List<String> {
        val out = LinkedHashSet<String>()
        rawTags.forEach { tag ->
            val cleaned = tag.trim().removePrefix("#").lowercase()
            if (cleaned.isNotBlank() && !containsExternalLink(cleaned)) {
                out.add(cleaned.take(40))
            }
        }
        out.add(categoryLabel.lowercase())
        if (!feedCategoryLabel.equals("All", ignoreCase = true)) {
            out.add(feedCategoryLabel.lowercase())
        }
        if (isShorts) out.add("shorts")
        title.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }.forEach { word ->
            out.add(word.take(40))
        }
        creatorName.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 2 }.forEach { word ->
            out.add(word.take(40))
        }
        creatorHandle.trim().removePrefix("@").lowercase().takeIf { it.length >= 2 }?.let {
            out.add(it.take(40))
        }
        location?.split(",")?.firstOrNull()?.trim()?.takeIf { it.isNotBlank() }?.let {
            out.add(it.lowercase().take(40))
        }
        out.add("vizmo")
        return out.take(25)
    }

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
            if (creator.userId.isNotBlank()) {
                val existing = byId[creator.userId]
                byId[creator.userId] = creator.toChannel(existing?.posts ?: emptyList())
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
        likedCommentIds: Set<String>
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

            val mergedComments = if (video.id == activeVideoId && remoteActiveComments.isNotEmpty()) {
                val mappedRemote = remoteActiveComments.map { rc ->
                    val createdMillis = rc.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                    VideoComment(
                        id = rc.commentId,
                        authorName = rc.authorName.ifBlank { "Vizmo Viewer" },
                        authorInitials = rc.authorInitials.ifBlank { "VV" },
                        authorColorHex = rc.authorColorHex,
                        text = rc.text,
                        timeAgo = formatRelativeUploadTime(createdMillis),
                        likesCount = rc.likesCount.toInt(),
                        isLiked = likedCommentIds.contains(rc.commentId),
                        userId = rc.userId,
                        createdAtMillis = createdMillis
                    )
                }
                (mappedRemote + video.comments).distinctBy { it.id }
            } else {
                video.comments.map { c ->
                    if (likedCommentIds.contains(c.id) != c.isLiked) {
                        c.copy(isLiked = likedCommentIds.contains(c.id))
                    } else c
                }
            }

            val remoteCommentsTotal = maxOf(eng?.commentsCount?.toInt() ?: 0, mergedComments.size)
            return video.copy(
                baseLikesCount = effectiveLikes,
                dislikesCount = effectiveDislikes,
                remoteCommentsCount = remoteCommentsTotal,
                comments = mergedComments
            )
        }

        remoteRecords.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.forEach { record ->
            val id = record.id.ifBlank { return@forEach }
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
        pendingLikesDelta: Map<String, Int>
    ): List<ShortItem> {
        val channelMap = channels.associateBy { it.id }
        val result = ArrayList<ShortItem>(remoteRecords.size + baseShorts.size)
        val seenIds = HashSet<String>()

        fun applyShortEngagement(short: ShortItem): ShortItem {
            val eng = remoteEngagement[short.id]
            val likeDelta = pendingLikesDelta[short.id] ?: 0
            val effectiveLikes = ((eng?.likesCount?.toInt() ?: short.baseLikesCount) + likeDelta).coerceAtLeast(0)
            val effectiveComments = maxOf(eng?.commentsCount?.toInt() ?: 0, short.commentsCount)
            return short.copy(
                baseLikesCount = effectiveLikes,
                commentsCount = effectiveComments
            )
        }

        remoteRecords.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }.forEach { record ->
            val id = record.id.ifBlank { return@forEach }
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
            if (seenIds.add(local.id)) {
                val refreshedChannel = channelMap[local.creator.id] ?: local.creator
                result.add(applyShortEngagement(local.copy(creator = refreshedChannel)))
            }
        }
        return result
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
        revenueGrowthLabel = revenueStatus,
        creatorBalanceUsd = creatorBalanceUsd,
        lifetimeCreatorEarningsUsd = lifetimeCreatorEarningsUsd,
        totalPaidOutUsd = totalPaidOutUsd,
        adSenseProfileStatus = adSenseProfileStatus
    )
}

private fun FirestoreCreatorPayout.toPayoutRecord(): PayoutRecord {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    return PayoutRecord(
        id = payoutId.ifBlank { id },
        amountUsd = amountUsd,
        paymentMethod = paymentMethod,
        linkedEmail = linkedEmail,
        status = status,
        timeAgoLabel = formatRelativeUploadTime(createdMillis)
    )
}

private fun FirestorePayoutRequest.toPayoutRecord(): PayoutRecord {
    val createdMillis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    return PayoutRecord(
        id = requestId.ifBlank { id },
        amountUsd = if (transferAmountUsd > 0.0) transferAmountUsd else amountUsd,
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
        createdAtMillis = createdMillis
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
        createdAtMillis = createdMillis
    )
}

private fun FirestoreUserNotification.toNotificationItem(): NotificationItem {
    val millis = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    val parsedCategory = when (type.uppercase()) {
        "MILESTONE" -> NotificationCategory.MILESTONES
        "LIKE", "COMMENT", "SUBSCRIBER" -> NotificationCategory.ACTIVITY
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

