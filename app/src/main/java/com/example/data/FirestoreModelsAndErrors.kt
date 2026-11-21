package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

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
    val publicCreator: Boolean = false,
    val monetizationSetupCompleted: Boolean = false,
    val monetizationSetupStatus: String = "NOT_SUBMITTED",
    val streetAddress: String? = null,
    val cityDistrict: String? = null,
    val state: String? = null,
    val pinCode: String? = null,
    val contactPhone: String? = null,
    val fullAddress: String? = null,
    val creatorBalanceUsd: Double = 0.0,
    val lifetimeCreatorEarningsUsd: Double = 0.0,
    val totalPaidOutUsd: Double = 0.0,
    val adSenseProfileStatus: String = "LINKED_GOOGLE_PROFILE",
    val payoutThresholdUsd: Double = MonetizationEngine.PAYOUT_THRESHOLD_USD,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val setupStatusEnum = com.example.data.model.MonetizationSetupStatus.fromFirestoreValue(monetizationSetupStatus)
        val shortsEligible = MonetizationEngine.isShortsMonetized(
            subscribers = subscriberCount,
            shortsViews = shortsViews,
            totalViews = totalViews,
            setupStatus = setupStatusEnum
        )
        val longEligible = MonetizationEngine.isLongFormatMonetized(subscriberCount, watchHours)
        val resolvedStatus = adSenseProfileStatus.take(64).ifBlank {
            if (shortsEligible || longEligible) "ACTIVE_REVENUE_SPLIT" else "PLATFORM_ADMOB_PRE_ELIGIBILITY"
        }
        return mapOf<String, Any?>(
            "userId" to userId,
            "displayName" to displayName.take(80).ifBlank { "Vizmo Creator" },
            "handle" to handle.take(60).ifBlank { "@vizmo_creator" },
            "avatarInitials" to avatarInitials.take(4).ifBlank { "VC" },
            "avatarColorHex" to avatarColorHex,
            "bio" to bio?.trim()?.take(500)?.takeIf { it.isNotBlank() },
            "avatarPhotoUri" to avatarPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "coverPhotoUri" to coverPhotoUri?.trim()?.take(1000)?.takeIf { it.isNotBlank() },
            "subscriberCount" to subscriberCount.coerceAtLeast(0L),
            "totalViews" to totalViews.coerceAtLeast(0L),
            "shortsViews" to shortsViews.coerceAtLeast(0L),
            "watchHours" to watchHours.coerceAtLeast(0.0),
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
            "creatorBalanceUsd" to creatorBalanceUsd.coerceAtLeast(0.0),
            "lifetimeCreatorEarningsUsd" to lifetimeCreatorEarningsUsd.coerceAtLeast(0.0),
            "totalPaidOutUsd" to totalPaidOutUsd.coerceAtLeast(0.0),
            "adSenseProfileStatus" to resolvedStatus,
            "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "subscribedChannelIds" to subscribedChannelIds.take(250),
        "likedVideoIds" to likedVideoIds.take(250),
        "dislikedVideoIds" to dislikedVideoIds.take(250),
        "watchLaterIds" to watchLaterIds.take(250),
        "likedShortIds" to likedShortIds.take(250),
        "historyVideoIds" to historyVideoIds.take(250),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FirestoreVideoRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> = mapOf<String, Any?>(
        "userId" to userId,
        "creatorId" to creatorId.take(128).ifBlank { userId },
        "creatorName" to creatorName.take(80).ifBlank { "Vizmo Creator" },
        "creatorHandle" to creatorHandle.take(60).ifBlank { "@vizmo" },
        "creatorAvatarColorHex" to creatorAvatarColorHex,
        "title" to title.take(200).ifBlank { "Untitled Vizmo Video" },
        "description" to description.take(2000),
        "videoUrl" to videoUrl.take(1000).ifBlank { fallbackStreamUrl },
        "fallbackStreamUrl" to fallbackStreamUrl.take(1000),
        "youtubeVideoId" to if (originalUpload == true) null else youtubeVideoId?.take(32)?.takeIf { it.isNotBlank() },
        "thumbnailUrl" to thumbnailUrl?.take(1000)?.takeIf { it.isNotBlank() },
        "formatType" to if (formatType == "SHORTS") "SHORTS" else "LONG_FORMAT",
        "category" to category.take(40).ifBlank { "ALL" },
        "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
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
        "keywords" to keywords?.map { it.trim() }?.filter { it.isNotBlank() }?.distinct()?.take(25),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    ).filterValues { it != null } as Map<String, Any>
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
        "commentId" to commentId,
        "videoId" to videoId,
        "userId" to userId,
        "authorName" to authorName.take(80).ifBlank { "Vizmo Viewer" },
        "authorInitials" to authorInitials.take(4).ifBlank { "VV" },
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
    val amountUsd: Double = 0.0,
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
        val allowedTypes = setOf("UPLOAD", "LIKE", "COMMENT", "SUBSCRIBER", "MILESTONE")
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
    const val AD_REPORTS = "ad_reports"
    const val CREATOR_EARNINGS = "creator_earnings"
    const val REVENUE_LEDGER = "revenue_ledger"
    const val PAYOUT_REQUESTS = "payout_requests"
    const val PAYOUT_TRANSACTIONS = "payout_transactions"
    const val MONETIZATION_APPLICATIONS = "monetization_applications"
    const val PAYOUT_SETTINGS_SUBCOLLECTION = "payoutSettings"
    const val PAYOUT_SETTINGS_DOC_ID = "default"
    const val ADMIN_USERS = "admin_users"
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
    val streetAddress: String = "",
    val cityDistrict: String = "",
    val state: String = "",
    val pinCode: String = "",
    val contactPhone: String = "",
    val fullAddress: String = "",
    val kycStatus: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "creatorId" to creatorId.ifBlank { userId },
        "accountHolderName" to accountHolderName.trim().take(100),
        "bankName" to bankName.trim().take(100),
        "accountNumber" to accountNumber.trim().take(18),
        "ifscCode" to ifscCode.trim().uppercase().take(11),
        "panNumber" to panNumber.trim().uppercase().take(10),
        "streetAddress" to streetAddress.trim().take(200),
        "cityDistrict" to cityDistrict.trim().take(80),
        "state" to state.trim().take(80),
        "pinCode" to pinCode.trim().take(6),
        "contactPhone" to contactPhone.trim().take(10),
        "fullAddress" to fullAddress.trim().take(400),
        "kycStatus" to "PENDING",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "accountHolderName" to accountHolderName.trim().take(100),
        "bankName" to bankName.trim().take(100),
        "accountNumber" to accountNumber.trim().take(18),
        "ifscCode" to ifscCode.trim().uppercase().take(11),
        "panNumber" to panNumber.trim().uppercase().take(10),
        "streetAddress" to streetAddress.trim().take(200),
        "cityDistrict" to cityDistrict.trim().take(80),
        "state" to state.trim().take(80),
        "pinCode" to pinCode.trim().take(6),
        "contactPhone" to contactPhone.trim().take(10),
        "fullAddress" to fullAddress.trim().take(400),
        "kycStatus" to "PENDING",
        "updatedAt" to FieldValue.serverTimestamp()
    )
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
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val safeSubs = subscriberCount.coerceAtLeast(0L)
        val safeTotal = totalViews.coerceAtLeast(shortsViews.coerceAtLeast(0L))
        val safeShorts = shortsViews.coerceAtLeast(0L)
        val safeHours = watchHours.coerceAtLeast(0.0)
        val setupStatusEnum = com.example.data.model.MonetizationSetupStatus.fromFirestoreValue(monetizationSetupStatus)
        val shortsEligible = MonetizationEngine.isShortsMonetized(
            subscribers = safeSubs,
            shortsViews = safeShorts,
            totalViews = safeTotal,
            setupStatus = setupStatusEnum
        )
        val longEligible = MonetizationEngine.isLongFormatMonetized(safeSubs, safeHours)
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
    val balanceUsd: Double = 0.0,
    val lifetimeEarningsUsd: Double = 0.0,
    val shortsEarningsUsd: Double = 0.0,
    val longFormatEarningsUsd: Double = 0.0,
    val totalPaidOutUsd: Double = 0.0,
    val payoutThresholdUsd: Double = MonetizationEngine.PAYOUT_THRESHOLD_USD,
    val shortsMonetized: Boolean = false,
    val longFormatMonetized: Boolean = false,
    val monetizationSetupStatus: String = "NOT_SUBMITTED",
    val readyForPayout: Boolean = false,
    val shortsSplitPercent: Int = MonetizationEngine.SHORTS_CREATOR_PERCENT,
    val longSplitPercent: Int = MonetizationEngine.LONG_CREATOR_PERCENT,
    val adSenseProfileStatus: String = "PLATFORM_ADMOB_PRE_ELIGIBILITY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> {
        val safeBalance = MonetizationEngine.roundMicroUsd(balanceUsd.coerceAtLeast(0.0))
        return mapOf(
            "creatorId" to creatorId.ifBlank { userId },
            "userId" to userId.ifBlank { creatorId },
            "balanceUsd" to safeBalance,
            "lifetimeEarningsUsd" to MonetizationEngine.roundMicroUsd(lifetimeEarningsUsd.coerceAtLeast(0.0)),
            "shortsEarningsUsd" to MonetizationEngine.roundMicroUsd(shortsEarningsUsd.coerceAtLeast(0.0)),
            "longFormatEarningsUsd" to MonetizationEngine.roundMicroUsd(longFormatEarningsUsd.coerceAtLeast(0.0)),
            "totalPaidOutUsd" to MonetizationEngine.roundMicroUsd(totalPaidOutUsd.coerceAtLeast(0.0)),
            "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
            "shortsMonetized" to shortsMonetized,
            "longFormatMonetized" to longFormatMonetized,
            "monetizationSetupStatus" to monetizationSetupStatus.ifBlank { "NOT_SUBMITTED" },
            "readyForPayout" to MonetizationEngine.isPayoutThresholdReached(safeBalance),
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
    val userId: String = "",
    val creatorId: String = "",
    val creatorName: String? = null,
    val creatorHandle: String? = null,
    val amountUsd: Double = 0.0,
    val transferAmountUsd: Double = 0.0,
    val shortsSplitPercent: Int = MonetizationEngine.SHORTS_CREATOR_PERCENT,
    val longSplitPercent: Int = MonetizationEngine.LONG_CREATOR_PERCENT,
    val paymentMethod: String = "BANK_TRANSFER_NEFT_IMPS",
    val linkedEmail: String = "",
    val accountHolderName: String? = null,
    val bankName: String? = null,
    val ifscCode: String? = null,
    val maskedAccountNumber: String? = null,
    val panNumber: String? = null,
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @Suppress("UNCHECKED_CAST")
    fun toCreateMap(): Map<String, Any> {
        val allowedStatuses = setOf("PENDING", "APPROVED", "PAID", "AUTO_COMPLETED", "REJECTED")
        val resolvedStatus = status.uppercase().takeIf { it in allowedStatuses } ?: "PENDING"
        val allowedMethods = setOf("GOOGLE_ADSENSE_ADMOB", "BANK_TRANSFER_NEFT_IMPS")
        val resolvedMethod = paymentMethod.uppercase().takeIf { it in allowedMethods } ?: "BANK_TRANSFER_NEFT_IMPS"
        val resolvedAmount = MonetizationEngine.roundMicroUsd(amountUsd.coerceAtLeast(MonetizationEngine.PAYOUT_THRESHOLD_USD))
        val resolvedTransfer = MonetizationEngine.roundMicroUsd(
            (if (transferAmountUsd > 0.0) transferAmountUsd else resolvedAmount)
                .coerceAtLeast(MonetizationEngine.PAYOUT_THRESHOLD_USD)
        )
        return mapOf<String, Any?>(
            "requestId" to requestId,
            "userId" to userId,
            "creatorId" to creatorId.ifBlank { userId },
            "creatorName" to creatorName?.trim()?.take(80)?.takeIf { it.isNotBlank() },
            "creatorHandle" to creatorHandle?.trim()?.take(60)?.takeIf { it.isNotBlank() },
            "amountUsd" to resolvedAmount,
            "transferAmountUsd" to resolvedTransfer,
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
    val amountUsd: Double = 0.0,
    val paymentMethod: String = "GOOGLE_ADSENSE_ADMOB",
    val linkedEmail: String = "",
    val status: String = "AUTO_COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "transactionId" to transactionId,
        "requestId" to requestId,
        "userId" to userId,
        "creatorId" to creatorId.ifBlank { userId },
        "amountUsd" to MonetizationEngine.roundMicroUsd(amountUsd.coerceAtLeast(MonetizationEngine.PAYOUT_THRESHOLD_USD)),
        "paymentMethod" to "GOOGLE_ADSENSE_ADMOB",
        "linkedEmail" to linkedEmail.trim().take(160).ifBlank { "adsense@vizmo.app" },
        "status" to "AUTO_COMPLETED",
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toCreatorPayout(): FirestoreCreatorPayout = FirestoreCreatorPayout(
        id = id.ifBlank { transactionId },
        payoutId = transactionId,
        userId = userId,
        amountUsd = amountUsd,
        paymentMethod = paymentMethod,
        linkedEmail = linkedEmail,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}



