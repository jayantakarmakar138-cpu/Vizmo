package com.example.data

import android.content.Context
import android.util.Log
import com.example.ads.VizmoAdConfig
import com.example.data.model.PlatformFundingBankConfig
import com.example.data.model.VideoCategory
import com.example.data.model.VideoFormatType
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

data class PaginatedVideosPage(
    val items: List<FirestoreVideoRecord>,
    val lastVisibleSnapshot: DocumentSnapshot?,
    val hasMore: Boolean
)

class VizmoFirestoreRepository(private val appContext: Context) {

    /**
     * Single shared Cloud Firestore connection explicitly targeting ONLY the `(default)` database
     * in Firebase project `vizmo-fa12f` (no secondary database ID) so Vizmo Main and Vizmo Master
     * remain 100% unified in real time.
     */
    private val db: FirebaseFirestore by lazy {
        val app = runCatching {
            FirebaseApp.getApps(appContext).firstOrNull() ?: FirebaseApp.initializeApp(appContext)
        }.getOrNull() ?: FirebaseApp.getInstance()
        val instance = FirebaseFirestore.getInstance(app)
        if (firestoreSettingsConfigured.compareAndSet(false, true)) {
            runCatching {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(persistentCacheSettings {})
                }
            }.onFailure { error ->
                Log.d("VizmoFirestore", "Firestore settings already initialized: ${error.message}")
            }
        }
        instance
    }

    private suspend fun logAdminNotification(
        type: String,
        title: String,
        message: String,
        uid: String,
        creatorName: String? = null,
        contentType: String? = null,
        contentId: String? = null,
        ticketId: String? = null,
        strikeId: String? = null,
        reportId: String? = null,
        requestId: String? = null
    ) {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) return
        val notifId = sanitizeId(
            "adm_${type}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
        )
        val path = "${VizmoFirestoreCollections.ADMIN_NOTIFICATIONS}/$notifId"
        val notification = FirestoreAdminNotification(
            notificationId = notifId,
            type = type,
            title = title,
            message = message,
            uid = cleanUid,
            creatorName = creatorName,
            contentType = contentType,
            contentId = contentId,
            ticketId = ticketId,
            strikeId = strikeId,
            reportId = reportId,
            requestId = requestId,
            read = false
        )
        try {
            db.collection(VizmoFirestoreCollections.ADMIN_NOTIFICATIONS)
                .document(notifId)
                .set(notification.toCreateMap())
                .await()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            handleFirestoreError(t, OperationType.CREATE, path)
        }
    }

    suspend fun ensureUserCreatorInitialized(user: FirebaseUser): Result<Unit> {
        val uid = user.uid.trim()
        if (uid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated FirebaseUser has blank uid"))
        }
        val userDocPath = "users/$uid"
        val libraryDocPath = "users/$uid/library/state"
        var primaryError: Throwable? = null

        val userRef = try {
            db.collection("users").document(uid)
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            handleFirestoreError(t, OperationType.WRITE, userDocPath)
            return Result.failure(t)
        }

        // 1. Auto-create public user profile document on first Google sign-in
        try {
            val existingUser = userRef.get().await()
            if (!existingUser.exists()) {
                val emailFallbackName = user.email
                    ?.substringBefore('@')
                    ?.replace(Regex("[._\\-]+"), " ")
                    ?.trim()
                    ?.takeIf { it.isNotBlank() }
                val cleanName = user.displayName?.trim()?.takeIf { it.isNotBlank() }
                    ?: emailFallbackName
                    ?: user.phoneNumber?.takeLast(4)?.let { "Vizmo User $it" }
                    ?: "Vizmo Creator"
                val handleBase = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "creator" }
                val initials = cleanName.split(" ")
                    .filter { it.isNotBlank() }
                    .take(2)
                    .joinToString("") { it.first().uppercaseChar().toString() }
                    .ifBlank { "VC" }
                val handleValue = "@${handleBase.take(20)}_vizmo"
                val cleanEmail = user.email?.trim().orEmpty().take(160)
                val cleanAvatar = user.photoUrl?.toString()?.trim()?.take(1000).orEmpty()
                val initialCreator = FirestoreUserCreator(
                    userId = uid,
                    uid = uid,
                    displayName = cleanName.take(80),
                    name = cleanName.take(80),
                    handle = handleValue,
                    email = cleanEmail,
                    avatar = cleanAvatar,
                    avatarInitials = initials.take(4),
                    avatarColorHex = 0xFFFF6600,
                    bio = "",
                    avatarPhotoUri = cleanAvatar.takeIf { it.isNotBlank() },
                    coverPhotoUri = null,
                    subscriberCount = 0L,
                    subscribersCount = 0L,
                    totalViews = 0L,
                    shortsViews = 0L,
                    watchHours = 0.0,
                    shortsMonetized = false,
                    longFormatMonetized = false,
                    publicCreator = false,
                    monetizationStatus = "not_monetized"
                )
                userRef.set(initialCreator.toCreateMap()).await()
                logAdminNotification(
                    type = "new_user",
                    title = "New User Signed Up",
                    message = "${cleanName.take(80)} ($handleValue) signed up on Vizmo.",
                    uid = uid,
                    creatorName = cleanName.take(80)
                )
            } else {
                // Backfill standardized Vizmo Master fields if missing on an existing user doc
                val missingStandardFields = mutableMapOf<String, Any>()
                if (existingUser.getString("uid").isNullOrBlank()) missingStandardFields["uid"] = uid
                if (existingUser.getString("name").isNullOrBlank()) {
                    missingStandardFields["name"] = existingUser.getString("displayName")
                        ?.takeIf { it.isNotBlank() } ?: user.displayName?.take(80) ?: "Vizmo Creator"
                }
                if (existingUser.getString("email").isNullOrBlank() && !user.email.isNullOrBlank()) {
                    missingStandardFields["email"] = user.email!!.trim().take(160)
                }
                if (existingUser.get("avatar") == null) {
                    missingStandardFields["avatar"] = existingUser.getString("avatarPhotoUri")
                        ?: user.photoUrl?.toString()?.take(1000).orEmpty()
                }
                if (missingStandardFields.isNotEmpty()) {
                    missingStandardFields["updatedAt"] = FieldValue.serverTimestamp()
                    runCatching { userRef.update(missingStandardFields).await() }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            primaryError = t
            handleFirestoreError(t, OperationType.WRITE, userDocPath)
        }

        // 2. Auto-create personal library state independently
        try {
            val libraryRef = userRef.collection("library").document("state")
            val existingLibrary = libraryRef.get().await()
            if (!existingLibrary.exists()) {
                val initialLibrary = FirestoreUserLibrary(
                    userId = uid,
                    subscribedChannelIds = VizmoSampleCatalog.initialSubscribedChannelIds.toList(),
                    likedVideoIds = emptyList(),
                    dislikedVideoIds = emptyList(),
                    watchLaterIds = listOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ"),
                    likedShortIds = emptyList(),
                    historyVideoIds = listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE")
                )
                libraryRef.set(initialLibrary.toCreateMap()).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            if (primaryError == null) primaryError = t
            handleFirestoreError(t, OperationType.WRITE, libraryDocPath)
        }

        // 3. Auto-create creator_earnings ledger document independently
        try {
            val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(uid)
            val existingEarnings = runCatching { earningsRef.get().await() }.getOrNull()
            if (existingEarnings == null || !existingEarnings.exists()) {
                val initialEarnings = FirestoreCreatorEarnings(
                    creatorId = uid,
                    userId = uid,
                    balanceUsd = 0.0,
                    lifetimeEarningsUsd = 0.0,
                    shortsEarningsUsd = 0.0,
                    longFormatEarningsUsd = 0.0,
                    totalPaidOutUsd = 0.0,
                    payoutThresholdUsd = MonetizationEngine.PAYOUT_THRESHOLD_USD,
                    shortsMonetized = false,
                    longFormatMonetized = false,
                    adSenseProfileStatus = "PLATFORM_ADMOB_PRE_ELIGIBILITY"
                )
                earningsRef.set(initialEarnings.toCreateMap()).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w("VizmoFirestore", "Deferred creator_earnings bootstrap: ${t.message}")
        }

        return if (primaryError == null) Result.success(Unit) else Result.failure(primaryError)
    }

    fun observeCurrentUser(uid: String): Flow<Result<FirestoreUserCreator?>> {
        val path = "users/$uid"
        return db.collection("users").document(uid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val data = snapshot.toObject(
                    FirestoreUserCreator::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(data)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.GET, path)
                emit(Result.failure(exception))
            }
    }

    fun observeUserLibrary(uid: String): Flow<Result<FirestoreUserLibrary?>> {
        val path = "users/$uid/library/state"
        return db.collection("users").document(uid)
            .collection("library").document("state")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val data = snapshot.toObject(
                    FirestoreUserLibrary::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(data)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.GET, path)
                emit(Result.failure(exception))
            }
    }

    fun observePublicCreators(): Flow<Result<List<FirestoreUserCreator>>> {
        val creatorsFlow = db.collection(VizmoFirestoreCollections.CREATORS)
            .whereEqualTo("publicCreator", true)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreCreatorProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toUserCreator()
                }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, VizmoFirestoreCollections.CREATORS)
                emit(Result.success(emptyList()))
            }

        val usersFlow = db.collection(VizmoFirestoreCollections.USERS)
            .whereEqualTo("publicCreator", true)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreUserCreator::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, VizmoFirestoreCollections.USERS)
                emit(Result.failure(exception))
            }

        return combine(
            creatorsFlow.onStart { emit(Result.success(emptyList())) },
            usersFlow.onStart { emit(Result.success(emptyList())) }
        ) { creatorsRes, usersRes ->
            val fromCreators = creatorsRes.getOrNull().orEmpty()
            val fromUsers = usersRes.getOrNull().orEmpty()
            if (fromCreators.isEmpty() && usersRes.isFailure) {
                usersRes
            } else {
                Result.success((fromCreators + fromUsers).distinctBy { it.userId.ifBlank { it.id } })
            }
        }
    }

    fun observeCreatorEarnings(uid: String): Flow<Result<FirestoreCreatorEarnings?>> {
        val cleanUid = sanitizeId(uid)
        val path = "${VizmoFirestoreCollections.CREATOR_EARNINGS}/$cleanUid"
        return db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(cleanUid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val data = snapshot.toObject(
                    FirestoreCreatorEarnings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(data)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.GET, path)
                emit(Result.failure(exception))
            }
    }

    fun observeCreatorAdReports(uid: String): Flow<Result<List<FirestoreAdReport>>> {
        val cleanUid = sanitizeId(uid)
        val path = VizmoFirestoreCollections.AD_REPORTS
        return db.collection(VizmoFirestoreCollections.AD_REPORTS)
            .whereEqualTo("creatorId", cleanUid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val reports = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreAdReport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(reports)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    fun observePayoutSettings(uid: String): Flow<Result<FirestorePayoutSettings?>> {
        val cleanUid = sanitizeId(uid)
        val path = "${VizmoFirestoreCollections.USERS}/$cleanUid/${VizmoFirestoreCollections.PAYOUT_SETTINGS_SUBCOLLECTION}/${VizmoFirestoreCollections.PAYOUT_SETTINGS_DOC_ID}"
        return db.collection(VizmoFirestoreCollections.USERS).document(cleanUid)
            .collection(VizmoFirestoreCollections.PAYOUT_SETTINGS_SUBCOLLECTION)
            .document(VizmoFirestoreCollections.PAYOUT_SETTINGS_DOC_ID)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val data = snapshot.toObject(
                    FirestorePayoutSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(data)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.GET, path)
                emit(Result.failure(exception))
            }
    }

    fun observeMonetizationApplication(uid: String): Flow<Result<FirestoreMonetizationApplication?>> {
        val cleanUid = sanitizeId(uid)
        val path = "${VizmoFirestoreCollections.MONETIZATION_APPLICATIONS}/$cleanUid"
        return db.collection(VizmoFirestoreCollections.MONETIZATION_APPLICATIONS).document(cleanUid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val data = snapshot.toObject(
                    FirestoreMonetizationApplication::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                Result.success(data)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.GET, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun submitMonetizationSetupAndKyc(
        uid: String,
        creatorName: String,
        creatorHandle: String,
        creatorEmail: String,
        subscriberCount: Long,
        totalViews: Long,
        shortsViews: Long,
        watchHours: Double,
        formInput: MonetizationSetupFormInput
    ): Result<Unit> {
        val cleanUid = sanitizeId(uid)
        val kycRateCheck = VizmoSecurityGuard.checkKycSubmissionRateLimit(cleanUid)
        if (kycRateCheck is VizmoSecurityGuard.ValidationResult.Rejected) {
            return Result.failure(IllegalStateException(kycRateCheck.reason))
        }
        val validation = MonetizationFormValidator.validate(formInput)
        if (!validation.isValid) {
            return Result.failure(IllegalArgumentException("Please fix all highlighted Bank, PAN, and Address fields before submitting."))
        }
        val guardValidation = VizmoSecurityGuard.validatePayoutDetails(
            accountHolderName = formInput.accountHolderName,
            bankName = formInput.bankName,
            accountNumber = formInput.accountNumber,
            ifscCode = formInput.ifscCode,
            panNumber = formInput.panNumber,
            pinCode = formInput.pinCode,
            contactPhone = formInput.contactPhone
        )
        if (guardValidation is VizmoSecurityGuard.ValidationResult.Rejected) {
            return Result.failure(IllegalArgumentException(guardValidation.reason))
        }
        val effectiveTotalViews = maxOf(totalViews, shortsViews)
        if (!MonetizationEngine.isMonetizationSetupUnlocked(subscriberCount, effectiveTotalViews)) {
            return Result.failure(
                IllegalStateException("Monetization setup unlocks at 500 followers and 100,000 total views.")
            )
        }
        if (!formInput.termsAccepted) {
            return Result.failure(
                IllegalArgumentException("You must accept the Vizmo Guidelines & Terms and Conditions before submitting.")
            )
        }
        val normalizedIfsc = MonetizationFormValidator.normalizeIfsc(formInput.ifscCode)
        val normalizedPan = MonetizationFormValidator.normalizePan(formInput.panNumber)
        val normalizedAcc = MonetizationFormValidator.normalizeDigits(formInput.accountNumber, 18)
        val normalizedPin = MonetizationFormValidator.normalizeDigits(formInput.pinCode, 6)
        val normalizedPhone = MonetizationFormValidator.normalizeDigits(formInput.contactPhone, 10)
        val cleanAddressProofType = formInput.addressProofType.trim().take(60)
        val cleanAddressProofNumber = formInput.addressProofNumber.trim().take(60)
        val fullAddress = MonetizationFormValidator.formatFullAddress(
            streetAddress = formInput.streetAddress,
            cityDistrict = formInput.cityDistrict,
            state = formInput.state,
            pinCode = normalizedPin
        )
        val maskedAcc = MonetizationFormValidator.maskAccountNumber(normalizedAcc)

        val payoutSettingsPath =
            "${VizmoFirestoreCollections.USERS}/$cleanUid/${VizmoFirestoreCollections.PAYOUT_SETTINGS_SUBCOLLECTION}/${VizmoFirestoreCollections.PAYOUT_SETTINGS_DOC_ID}"
        val appPath = "${VizmoFirestoreCollections.MONETIZATION_APPLICATIONS}/$cleanUid"

        return try {
            val userRef = db.collection(VizmoFirestoreCollections.USERS).document(cleanUid)
            val existingUserSnap = runCatching { userRef.get().await() }.getOrNull()
            val existingPayoutStatus = existingUserSnap?.getString("payoutStatus")?.trim()?.lowercase()
            val existingSetupStatus = existingUserSnap?.getString("monetizationSetupStatus")?.trim()?.uppercase()
            if (existingPayoutStatus == "verified" || existingSetupStatus == "APPROVED") {
                return Result.failure(
                    IllegalStateException("Your Bank & KYC details are already verified (one-time). Monthly payouts on the 5th & 15th run automatically.")
                )
            }
            val payoutSettingsRef = userRef
                .collection(VizmoFirestoreCollections.PAYOUT_SETTINGS_SUBCOLLECTION)
                .document(VizmoFirestoreCollections.PAYOUT_SETTINGS_DOC_ID)
            val appRef = db.collection(VizmoFirestoreCollections.MONETIZATION_APPLICATIONS).document(cleanUid)
            val creatorRef = db.collection(VizmoFirestoreCollections.CREATORS).document(cleanUid)
            val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(cleanUid)

            val payoutSettingsModel = FirestorePayoutSettings(
                userId = cleanUid,
                creatorId = cleanUid,
                accountHolderName = formInput.accountHolderName.trim(),
                bankName = formInput.bankName.trim(),
                accountNumber = normalizedAcc,
                ifscCode = normalizedIfsc,
                panNumber = normalizedPan,
                streetAddress = formInput.streetAddress.trim(),
                cityDistrict = formInput.cityDistrict.trim(),
                state = formInput.state.trim(),
                pinCode = normalizedPin,
                contactPhone = normalizedPhone,
                fullAddress = fullAddress,
                addressProofType = cleanAddressProofType,
                addressProofNumber = cleanAddressProofNumber,
                termsAccepted = true,
                kycStatus = "PENDING"
            )
            val existingSettings = runCatching { payoutSettingsRef.get().await() }.getOrNull()
            if (existingSettings != null && existingSettings.exists()) {
                payoutSettingsRef.update(payoutSettingsModel.toUpdateMap()).await()
            } else {
                payoutSettingsRef.set(payoutSettingsModel.toCreateMap()).await()
            }

            val applicationModel = FirestoreMonetizationApplication(
                applicationId = cleanUid,
                userId = cleanUid,
                creatorId = cleanUid,
                creatorName = creatorName,
                creatorHandle = creatorHandle,
                creatorEmail = creatorEmail,
                subscriberCount = subscriberCount,
                totalViews = effectiveTotalViews,
                shortsViews = shortsViews,
                watchHours = watchHours,
                accountHolderName = formInput.accountHolderName.trim(),
                bankName = formInput.bankName.trim(),
                maskedAccountNumber = maskedAcc,
                ifscCode = normalizedIfsc,
                panNumber = normalizedPan,
                streetAddress = formInput.streetAddress.trim(),
                cityDistrict = formInput.cityDistrict.trim(),
                state = formInput.state.trim(),
                pinCode = normalizedPin,
                contactPhone = normalizedPhone,
                fullAddress = fullAddress,
                addressProofType = cleanAddressProofType,
                addressProofNumber = cleanAddressProofNumber,
                termsAccepted = true,
                status = "PENDING"
            )
            val existingApp = runCatching { appRef.get().await() }.getOrNull()
            if (existingApp != null && existingApp.exists()) {
                val resubmissionUpdates = mapOf(
                    "creatorName" to applicationModel.creatorName.take(80).ifBlank { "Vizmo Creator" },
                    "creatorHandle" to applicationModel.creatorHandle.take(60).ifBlank { "@vizmo_creator" },
                    "creatorEmail" to applicationModel.creatorEmail.take(160).ifBlank { "creator@vizmo.app" },
                    "subscriberCount" to subscriberCount.coerceAtLeast(0L),
                    "totalViews" to effectiveTotalViews.coerceAtLeast(0L),
                    "shortsViews" to shortsViews.coerceAtLeast(0L),
                    "watchHours" to watchHours.coerceAtLeast(0.0),
                    "accountHolderName" to applicationModel.accountHolderName.take(100),
                    "bankName" to applicationModel.bankName.take(100),
                    "maskedAccountNumber" to maskedAcc,
                    "ifscCode" to normalizedIfsc,
                    "panNumber" to normalizedPan,
                    "streetAddress" to applicationModel.streetAddress.take(200),
                    "cityDistrict" to applicationModel.cityDistrict.take(80),
                    "state" to applicationModel.state.take(80),
                    "pinCode" to normalizedPin,
                    "contactPhone" to normalizedPhone,
                    "fullAddress" to fullAddress.take(400),
                    "addressProofType" to cleanAddressProofType,
                    "addressProofNumber" to cleanAddressProofNumber,
                    "termsAccepted" to true,
                    "termsAcceptedAt" to FieldValue.serverTimestamp(),
                    "status" to "PENDING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                appRef.update(resubmissionUpdates).await()
            } else {
                appRef.set(applicationModel.toCreateMap()).await()
            }

            val kycRef = db.collection(VizmoFirestoreCollections.KYC_REQUESTS).document(cleanUid)
            val kycModel = FirestoreKycRequest(
                uid = cleanUid,
                userId = cleanUid,
                creatorId = cleanUid,
                creatorName = creatorName,
                creatorHandle = creatorHandle,
                creatorEmail = creatorEmail,
                subscriberCount = subscriberCount,
                totalViews = effectiveTotalViews,
                shortsViews = shortsViews,
                watchHours = watchHours,
                accountHolderName = formInput.accountHolderName.trim(),
                bankName = formInput.bankName.trim(),
                maskedAccountNumber = maskedAcc,
                ifscCode = normalizedIfsc,
                panNumber = normalizedPan,
                streetAddress = formInput.streetAddress.trim(),
                cityDistrict = formInput.cityDistrict.trim(),
                state = formInput.state.trim(),
                pinCode = normalizedPin,
                contactPhone = normalizedPhone,
                fullAddress = fullAddress,
                addressProofType = cleanAddressProofType,
                addressProofNumber = cleanAddressProofNumber,
                termsAccepted = true,
                status = "pending"
            )
            val existingKyc = runCatching { kycRef.get().await() }.getOrNull()
            if (existingKyc != null && existingKyc.exists()) {
                val kycUpdates = kycModel.toCreateMap().toMutableMap().apply { remove("createdAt") }
                runCatching { kycRef.update(kycUpdates).await() }
            } else {
                kycRef.set(kycModel.toCreateMap()).await()
            }

            val profileSyncUpdates = mapOf(
                "monetizationSetupCompleted" to true,
                "monetizationSetupStatus" to "PENDING",
                "monetizationStatus" to "pending",
                "payoutStatus" to "pending",
                "streetAddress" to formInput.streetAddress.trim().take(200),
                "cityDistrict" to formInput.cityDistrict.trim().take(80),
                "state" to formInput.state.trim().take(80),
                "pinCode" to normalizedPin,
                "contactPhone" to normalizedPhone,
                "fullAddress" to fullAddress.take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching { userRef.update(profileSyncUpdates).await() }

            val existingCreator = runCatching { creatorRef.get().await() }.getOrNull()
            if (existingCreator != null && existingCreator.exists()) {
                val creatorUpdates = profileSyncUpdates.toMutableMap().apply {
                    remove("monetizationStatus")
                    remove("payoutStatus")
                }
                runCatching { creatorRef.update(creatorUpdates).await() }
            }

            val existingEarnings = runCatching { earningsRef.get().await() }.getOrNull()
            if (existingEarnings != null && existingEarnings.exists()) {
                runCatching {
                    earningsRef.update(
                        mapOf(
                            "monetizationSetupStatus" to "PENDING",
                            "payoutStatus" to "pending",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            logAdminNotification(
                type = "kyc_request",
                title = "New Monetization & KYC Application",
                message = "${creatorName.take(80)} (${creatorHandle.take(60)}) submitted Bank, PAN & Address KYC for review.",
                uid = cleanUid,
                creatorName = creatorName.take(80),
                requestId = cleanUid
            )

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$payoutSettingsPath | $appPath")
            Result.failure(e)
        }
    }

    suspend fun submitCreatorPayoutRequest(
        uid: String,
        creatorName: String,
        creatorHandle: String,
        linkedEmail: String,
        amountUsd: Double,
        payoutSettings: FirestorePayoutSettings?
    ): Result<String> {
        val cleanUid = sanitizeId(uid)
        val withdrawalRateCheck = VizmoSecurityGuard.checkWithdrawalRateLimit(cleanUid)
        if (withdrawalRateCheck is VizmoSecurityGuard.ValidationResult.Rejected) {
            return Result.failure(IllegalStateException(withdrawalRateCheck.reason))
        }
        if (!MonetizationEngine.isPayoutThresholdReached(amountUsd)) {
            return Result.failure(IllegalStateException("Minimum payout threshold is $50.00 USD."))
        }
        val suffix = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val requestId = sanitizeId("preq_$suffix")
        val path = "${VizmoFirestoreCollections.PAYOUT_REQUESTS}/$requestId"
        return try {
            // Anti-tampering: verify requested withdrawal against authoritative Firestore balance & KYC status.
            val earningsSnap = runCatching {
                db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(cleanUid).get().await()
            }.getOrNull()
            val userSnap = runCatching {
                db.collection(VizmoFirestoreCollections.USERS).document(cleanUid).get().await()
            }.getOrNull()
            val serverBalanceUsd = earningsSnap?.getDouble("balanceUsd")
                ?: userSnap?.getDouble("creatorBalanceUsd")
                ?: 0.0
            val serverPayoutStatus = earningsSnap?.getString("payoutStatus")
                ?: userSnap?.getString("payoutStatus")
                ?: "unverified"
            val withdrawalValidation = VizmoSecurityGuard.validateWithdrawalRequest(
                requestedAmountUsd = amountUsd,
                requestedAmountInr = null,
                payoutStream = "ad_revenue",
                verifiedServerBalanceUsd = serverBalanceUsd,
                verifiedServerBalanceInr = null,
                verifiedPayoutStatus = serverPayoutStatus
            )
            if (withdrawalValidation is VizmoSecurityGuard.ValidationResult.Rejected) {
                return Result.failure(SecurityException(withdrawalValidation.reason))
            }
            val safeAmount = MonetizationEngine.roundMicroUsd(amountUsd)
                .coerceAtLeast(MonetizationEngine.PAYOUT_THRESHOLD_USD)
                .coerceAtMost(serverBalanceUsd)
            val requestModel = FirestorePayoutRequest(
                requestId = requestId,
                uid = cleanUid,
                userId = cleanUid,
                creatorId = cleanUid,
                creatorName = creatorName,
                creatorHandle = creatorHandle,
                amountUsd = safeAmount,
                transferAmountUsd = safeAmount,
                shortsSplitPercent = MonetizationEngine.SHORTS_CREATOR_PERCENT,
                longSplitPercent = MonetizationEngine.LONG_CREATOR_PERCENT,
                paymentMethod = if (payoutSettings != null) "BANK_TRANSFER_NEFT_IMPS" else "GOOGLE_ADSENSE_ADMOB",
                linkedEmail = linkedEmail,
                accountHolderName = payoutSettings?.accountHolderName,
                bankName = payoutSettings?.bankName,
                ifscCode = payoutSettings?.ifscCode,
                maskedAccountNumber = payoutSettings?.accountNumber?.let {
                    MonetizationFormValidator.maskAccountNumber(it)
                },
                panNumber = payoutSettings?.panNumber,
                status = "pending"
            )
            db.collection(VizmoFirestoreCollections.PAYOUT_REQUESTS).document(requestId)
                .set(requestModel.toCreateMap())
                .await()
            val formattedUsd = String.format(Locale.US, "$%.2f", safeAmount)
            logAdminNotification(
                type = "payout_request",
                title = "New Payout Request ($formattedUsd)",
                message = "${creatorName.take(80)} (${creatorHandle.take(60)}) requested a creator payout of $formattedUsd.",
                uid = cleanUid,
                creatorName = creatorName.take(80),
                requestId = requestId
            )
            Result.success(requestId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Automated Dual-Schedule Payout Trigger (5th & 15th of Every Month):
     * - Stream A (Ad Revenue): 5th of each month, min $50 USD (`adRevenueBalance`). Rolls over if < $50.
     * - Stream B (Gifts & Memberships): 15th of each month, min ₹2,000 INR (`fanFundingBalance`). Rolls over if < ₹2,000.
     * Only triggers for verified creators (`payoutStatus == "verified"`). Idempotent per `(uid, stream, YYYY-MM)`.
     */
    suspend fun ensureAutomatedMonthlyPayoutQueued(
        uid: String,
        creatorName: String,
        creatorHandle: String,
        linkedEmail: String,
        isVerified: Boolean,
        adRevenueBalanceUsd: Double,
        fanFundingBalanceInr: Double,
        payoutSettings: FirestorePayoutSettings?,
        forceScheduleWindow: Boolean = false
    ): Result<List<PayoutStream>> {
        if (!isVerified || uid.isBlank()) return Result.success(emptyList())
        val cleanUid = sanitizeId(uid)
        val billingCycle = MonetizationEngine.currentBillingCycleKey()
        val queuedStreams = mutableListOf<PayoutStream>()

        val streamsToCheck = buildList {
            if ((forceScheduleWindow || MonetizationEngine.isTodayScheduleDay(MonetizationEngine.AD_REVENUE_PAYOUT_DAY)) &&
                MonetizationEngine.isAdRevenueThresholdReached(adRevenueBalanceUsd)
            ) {
                add(PayoutStream.AD_REVENUE)
            }
            if ((forceScheduleWindow || MonetizationEngine.isTodayScheduleDay(MonetizationEngine.FAN_FUNDING_PAYOUT_DAY)) &&
                MonetizationEngine.isFanFundingThresholdReached(fanFundingBalanceInr)
            ) {
                add(PayoutStream.FAN_FUNDING)
            }
        }
        if (streamsToCheck.isEmpty()) return Result.success(emptyList())

        return try {
            for (stream in streamsToCheck) {
                val requestId = MonetizationEngine.automatedPayoutRequestId(cleanUid, stream, billingCycle)
                val reqRef = db.collection(VizmoFirestoreCollections.PAYOUT_REQUESTS).document(requestId)
                val existing = runCatching { reqRef.get().await() }.getOrNull()
                if (existing != null && existing.exists()) {
                    continue
                }
                val isFan = stream == PayoutStream.FAN_FUNDING
                val amountInr = if (isFan) {
                    kotlin.math.round(fanFundingBalanceInr * 100.0) / 100.0
                } else {
                    MonetizationEngine.usdToInr(adRevenueBalanceUsd)
                }
                val amountUsd = if (isFan) {
                    MonetizationEngine.inrToUsd(amountInr)
                } else {
                    MonetizationEngine.roundMicroUsd(adRevenueBalanceUsd)
                }
                val requestModel = FirestorePayoutRequest(
                    requestId = requestId,
                    uid = cleanUid,
                    userId = cleanUid,
                    creatorId = cleanUid,
                    creatorName = creatorName,
                    creatorHandle = creatorHandle,
                    payoutStream = stream.firestoreValue,
                    scheduleDay = stream.scheduleDay,
                    currency = stream.currency,
                    amountUsd = amountUsd,
                    amountInr = amountInr,
                    transferAmountUsd = amountUsd,
                    billingCycle = billingCycle,
                    autoTriggered = true,
                    payoutStatusSnapshot = "verified",
                    shortsSplitPercent = MonetizationEngine.SHORTS_CREATOR_PERCENT,
                    longSplitPercent = MonetizationEngine.LONG_CREATOR_PERCENT,
                    paymentMethod = if (payoutSettings != null) "BANK_TRANSFER_NEFT_IMPS" else "GOOGLE_ADSENSE_ADMOB",
                    linkedEmail = linkedEmail,
                    accountHolderName = payoutSettings?.accountHolderName,
                    bankName = payoutSettings?.bankName,
                    ifscCode = payoutSettings?.ifscCode,
                    maskedAccountNumber = payoutSettings?.accountNumber?.let {
                        MonetizationFormValidator.maskAccountNumber(it)
                    },
                    panNumber = payoutSettings?.panNumber,
                    status = "pending"
                )
                reqRef.set(requestModel.toCreateMap()).await()
                queuedStreams += stream

                val amountLabel = if (isFan) MonetizationEngine.formatInr(amountInr) else MonetizationEngine.formatUsd(amountUsd)
                val scheduleLabel = if (isFan) "15th Monthly Gift/Join Payout" else "5th Monthly Ad Revenue Payout"
                logAdminNotification(
                    type = "payout_request",
                    title = "Auto-Queued $scheduleLabel ($amountLabel)",
                    message = "${creatorName.take(80)} (${creatorHandle.take(60)}) verified account auto-queued for $billingCycle ($amountLabel).",
                    uid = cleanUid,
                    creatorName = creatorName.take(80),
                    requestId = requestId
                )
            }
            Result.success(queuedStreams)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, VizmoFirestoreCollections.PAYOUT_REQUESTS)
            Result.failure(e)
        }
    }

    fun observeMasterPayoutRequests(): Flow<Result<List<FirestorePayoutRequest>>> {
        val path = VizmoFirestoreCollections.PAYOUT_REQUESTS
        return db.collection(VizmoFirestoreCollections.PAYOUT_REQUESTS)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val requests = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestorePayoutRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(requests)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    fun observeMasterPendingKycRequests(): Flow<Result<List<FirestoreKycRequest>>> {
        val path = VizmoFirestoreCollections.KYC_REQUESTS
        return db.collection(VizmoFirestoreCollections.KYC_REQUESTS)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val pending = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreKycRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.filter {
                    it.status.equals("pending", ignoreCase = true)
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(pending)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun approveMasterCreatorKyc(
        targetUid: String,
        adminEmail: String
    ): Result<Unit> {
        val cleanUid = sanitizeId(targetUid)
        val path = "${VizmoFirestoreCollections.KYC_REQUESTS}/$cleanUid"
        return try {
            val userRef = db.collection(VizmoFirestoreCollections.USERS).document(cleanUid)
            val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(cleanUid)
            val kycRef = db.collection(VizmoFirestoreCollections.KYC_REQUESTS).document(cleanUid)
            val appRef = db.collection(VizmoFirestoreCollections.MONETIZATION_APPLICATIONS).document(cleanUid)
            val settingsRef = userRef
                .collection(VizmoFirestoreCollections.PAYOUT_SETTINGS_SUBCOLLECTION)
                .document(VizmoFirestoreCollections.PAYOUT_SETTINGS_DOC_ID)

            runCatching {
                userRef.update(
                    mapOf(
                        "payoutStatus" to "verified",
                        "monetizationSetupCompleted" to true,
                        "monetizationSetupStatus" to "APPROVED",
                        "monetizationStatus" to "approved",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching {
                earningsRef.update(
                    mapOf(
                        "payoutStatus" to "verified",
                        "monetizationSetupStatus" to "APPROVED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching {
                kycRef.update(
                    mapOf(
                        "status" to "approved",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching {
                appRef.update(
                    mapOf(
                        "status" to "APPROVED",
                        "reviewedBy" to adminEmail.take(160),
                        "reviewNotes" to "One-time Bank & KYC verified. Automated 5th & 15th payouts enabled.",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            runCatching {
                settingsRef.update(
                    mapOf(
                        "kycStatus" to "APPROVED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun batchDisburseVerifiedPayouts(
        stream: PayoutStream,
        requests: List<FirestorePayoutRequest>,
        adminEmail: String
    ): Result<Int> {
        val eligible = requests.filter { req ->
            val reqStream = PayoutStream.fromFirestoreValue(req.payoutStream)
            val isPending = req.status.equals("pending", ignoreCase = true) ||
                req.status.equals("approved", ignoreCase = true)
            val isVerified = req.payoutStatusSnapshot.isNullOrBlank() ||
                req.payoutStatusSnapshot.equals("verified", ignoreCase = true)
            val meetsMin = if (stream == PayoutStream.FAN_FUNDING) {
                MonetizationEngine.isFanFundingThresholdReached(req.amountInr)
            } else {
                MonetizationEngine.isAdRevenueThresholdReached(req.amountUsd)
            }
            reqStream == stream && isPending && isVerified && meetsMin
        }
        if (eligible.isEmpty()) return Result.success(0)

        val batchId = sanitizeId("batch_${stream.firestoreValue}_${System.currentTimeMillis()}")
        var disbursedCount = 0
        return try {
            for (req in eligible) {
                val reqId = req.requestId.ifBlank { req.id }
                val targetUid = req.userId.ifBlank { req.uid }
                if (reqId.isBlank() || targetUid.isBlank()) continue
                val txId = sanitizeId("ptx_${batchId.take(24)}_${UUID.randomUUID().toString().take(6)}")
                val utrRef = "UTR_${batchId.takeLast(8).uppercase()}_${UUID.randomUUID().toString().take(4).uppercase()}"

                val reqRef = db.collection(VizmoFirestoreCollections.PAYOUT_REQUESTS).document(reqId)
                reqRef.update(
                    mapOf(
                        "status" to "paid",
                        "batchId" to batchId,
                        "transactionRef" to utrRef,
                        "processedBy" to adminEmail.take(160),
                        "reviewNotes" to "Batch disbursed via Vizmo Master (${stream.displayTitle} · ${stream.scheduleDay}th schedule)",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val payoutTx = FirestorePayoutTransaction(
                    transactionId = txId,
                    requestId = reqId,
                    userId = targetUid,
                    creatorId = targetUid,
                    payoutStream = stream.firestoreValue,
                    scheduleDay = stream.scheduleDay,
                    currency = stream.currency,
                    amountUsd = req.amountUsd,
                    amountInr = req.amountInr,
                    transferAmountUsd = if (req.transferAmountUsd > 0.0) req.transferAmountUsd else req.amountUsd,
                    billingCycle = req.billingCycle ?: MonetizationEngine.currentBillingCycleKey(),
                    batchId = batchId,
                    paymentMethod = req.paymentMethod.ifBlank { "BANK_TRANSFER_NEFT_IMPS" },
                    linkedEmail = req.linkedEmail.ifBlank { "creator@vizmo.app" },
                    utrReference = utrRef,
                    processedBy = adminEmail.take(160),
                    status = "PAID"
                )
                db.collection(VizmoFirestoreCollections.PAYOUT_TRANSACTIONS).document(txId)
                    .set(payoutTx.toCreateMap())
                    .await()

                // Deduct corresponding stream balance & update cumulative paid-out metrics
                val userRef = db.collection(VizmoFirestoreCollections.USERS).document(targetUid)
                val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(targetUid)
                runCatching {
                    val userSnap = userRef.get().await()
                    if (userSnap.exists()) {
                        val curAd = userSnap.getDouble("adRevenueBalance") ?: 0.0
                        val curFanInr = userSnap.getDouble("fanFundingBalance") ?: 0.0
                        val curFanUsd = userSnap.getDouble("fanFundingBalanceUsd") ?: MonetizationEngine.inrToUsd(curFanInr)
                        val curPaidUsd = userSnap.getDouble("totalPaidOutUsd") ?: 0.0
                        val curPaidInr = userSnap.getDouble("totalPaidOutInr") ?: 0.0
                        val nextAd = if (stream == PayoutStream.AD_REVENUE) (curAd - req.amountUsd).coerceAtLeast(0.0) else curAd
                        val nextFanInr = if (stream == PayoutStream.FAN_FUNDING) (curFanInr - req.amountInr).coerceAtLeast(0.0) else curFanInr
                        val nextFanUsd = if (stream == PayoutStream.FAN_FUNDING) (curFanUsd - req.amountUsd).coerceAtLeast(0.0) else curFanUsd
                        val nextCombinedUsd = MonetizationEngine.roundMicroUsd(nextAd + nextFanUsd)
                        val nextPaidUsd = MonetizationEngine.roundMicroUsd(curPaidUsd + req.amountUsd)
                        val nextPaidInr = kotlin.math.round((curPaidInr + if (stream == PayoutStream.FAN_FUNDING) req.amountInr else 0.0) * 100.0) / 100.0

                        userRef.update(
                            mapOf(
                                "adRevenueBalance" to MonetizationEngine.roundMicroUsd(nextAd),
                                "fanFundingBalance" to (kotlin.math.round(nextFanInr * 100.0) / 100.0),
                                "fanFundingBalanceUsd" to MonetizationEngine.roundMicroUsd(nextFanUsd),
                                "creatorBalanceUsd" to nextCombinedUsd,
                                "creatorWallet" to nextCombinedUsd,
                                "totalPaidOutUsd" to nextPaidUsd,
                                "totalPaidOutInr" to nextPaidInr,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()

                        val earnSnap = runCatching { earningsRef.get().await() }.getOrNull()
                        if (earnSnap != null && earnSnap.exists()) {
                            earningsRef.update(
                                mapOf(
                                    "adRevenueBalance" to MonetizationEngine.roundMicroUsd(nextAd),
                                    "fanFundingBalance" to (kotlin.math.round(nextFanInr * 100.0) / 100.0),
                                    "fanFundingBalanceUsd" to MonetizationEngine.roundMicroUsd(nextFanUsd),
                                    "balanceUsd" to nextCombinedUsd,
                                    "creatorWallet" to nextCombinedUsd,
                                    "totalPaidOutUsd" to nextPaidUsd,
                                    "totalPaidOutInr" to nextPaidInr,
                                    "readyForPayout" to (MonetizationEngine.isAdRevenueThresholdReached(nextAd) || MonetizationEngine.isFanFundingThresholdReached(nextFanInr)),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                        }
                    }
                }
                disbursedCount++
            }
            Result.success(disbursedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, VizmoFirestoreCollections.PAYOUT_REQUESTS)
            Result.failure(e)
        }
    }

    fun observeCreatorPayoutRequests(uid: String): Flow<Result<List<FirestorePayoutRequest>>> {
        val cleanUid = sanitizeId(uid)
        val path = VizmoFirestoreCollections.PAYOUT_REQUESTS
        return db.collection(VizmoFirestoreCollections.PAYOUT_REQUESTS)
            .whereEqualTo("userId", cleanUid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val requests = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestorePayoutRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(requests)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    /**
     * Cursor-paginated fetch of public videos & Shorts using Firestore `limit(10)` and `startAfter(...)`
     * to conserve Firestore document reads and bandwidth.
     */
    suspend fun fetchPublicVideosPage(
        pageSize: Long = VizmoSearchHelper.FEED_PAGE_SIZE,
        startAfterSnapshot: DocumentSnapshot? = null
    ): Result<PaginatedVideosPage> {
        val path = "videos"
        val clampedLimit = pageSize.coerceIn(1L, 25L)
        return try {
            var query = db.collection("videos")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(clampedLimit)
            if (startAfterSnapshot != null) {
                query = query.startAfter(startAfterSnapshot)
            }
            val snapshot = query.get().await()
            val items = snapshot.documents.mapNotNull { doc ->
                doc.toObject(
                    FirestoreVideoRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }.filter { it.isEffectivelyPublic() }
            Result.success(
                PaginatedVideosPage(
                    items = items,
                    lastVisibleSnapshot = snapshot.documents.lastOrNull(),
                    hasMore = snapshot.documents.size.toLong() >= clampedLimit
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    fun observePublicVideos(limitCount: Long = VizmoSearchHelper.FEED_PAGE_SIZE): Flow<Result<List<FirestoreVideoRecord>>> {
        val path = "videos"
        return db.collection("videos")
            .whereEqualTo("visibility", "PUBLIC")
            .limit(limitCount.coerceIn(1L, 25L))
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreVideoRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.filter { it.isEffectivelyPublic() }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    fun observeCreatorVideos(uid: String): Flow<Result<List<FirestoreVideoRecord>>> {
        val path = "videos"
        return db.collection("videos")
            .whereEqualTo("userId", uid)
            .limit(20)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreVideoRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun publishVideoRecord(
        videoId: String,
        record: FirestoreVideoRecord
    ): Result<Unit> {
        val cleanId = videoId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "videos/$cleanId"
        val payload = record.toCreateMap()
        return try {
            db.collection(VizmoFirestoreCollections.VIDEOS).document(cleanId)
                .set(payload)
                .await()
            val isShort = record.formatType.equals("SHORTS", ignoreCase = true)
            if (isShort) {
                runCatching {
                    db.collection(VizmoFirestoreCollections.SHORTS).document(cleanId)
                        .set(payload)
                        .await()
                }
            }
            val contentType = when {
                isShort -> "short"
                record.liveStream -> "live"
                else -> "video"
            }
            logAdminNotification(
                type = "new_upload",
                title = record.title.trim().take(200).ifBlank { "New Vizmo Upload" },
                message = "${record.creatorName.take(80)} uploaded a new $contentType: \"${record.title.trim().take(120)}\".",
                uid = record.userId.ifBlank { record.uid },
                creatorName = record.creatorName.take(80),
                contentType = contentType,
                contentId = cleanId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVideoThumbnail(
        videoId: String,
        thumbnailUrl: String
    ): Result<Unit> {
        val cleanId = videoId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val cleanThumb = thumbnailUrl.trim().take(1000)
        if (cleanId.isBlank() || cleanThumb.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid video ID or thumbnail URL"))
        }
        val path = "videos/$cleanId"
        return try {
            db.collection("videos").document(cleanId)
                .update(
                    mapOf(
                        "thumbnailUrl" to cleanThumb,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Checks Firestore public catalog for a matching `videoHash` or `contentFingerprint`
     * belonging STRICTLY to a DIFFERENT creator (`userId != uploaderUid`).
     * Same-creator uploads are NEVER returned so self-copyright never occurs.
     */
    suspend fun findCrossCreatorCopyrightMatch(
        uploaderUid: String,
        videoHash: String?,
        contentFingerprint: String?
    ): FirestoreVideoRecord? {
        val cleanUid = uploaderUid.trim()
        val cleanHash = videoHash?.trim()?.take(128).orEmpty()
        val cleanFp = contentFingerprint?.trim()?.take(256).orEmpty()
        if (cleanUid.isBlank() || (cleanHash.isBlank() && cleanFp.isBlank())) return null

        if (cleanHash.isNotBlank()) {
            val hashMatch = runCatching {
                db.collection("videos")
                    .whereEqualTo("visibility", "PUBLIC")
                    .whereEqualTo("videoHash", cleanHash)
                    .limit(5)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(FirestoreVideoRecord::class.java)
                    }
                    .firstOrNull { record ->
                        record.userId.isNotBlank() &&
                            record.userId != cleanUid &&
                            record.creatorId != cleanUid
                    }
            }.getOrNull()
            if (hashMatch != null) return hashMatch
        }

        if (cleanFp.isNotBlank()) {
            val fpMatch = runCatching {
                db.collection("videos")
                    .whereEqualTo("visibility", "PUBLIC")
                    .whereEqualTo("contentFingerprint", cleanFp)
                    .limit(5)
                    .get()
                    .await()
                    .documents
                    .mapNotNull { doc ->
                        doc.toObject(FirestoreVideoRecord::class.java)
                    }
                    .firstOrNull { record ->
                        record.userId.isNotBlank() &&
                            record.userId != cleanUid &&
                            record.creatorId != cleanUid
                    }
            }.getOrNull()
            if (fpMatch != null) return fpMatch
        }
        return null
    }

    /**
     * Automatically unlists a flagged video (`visibility = "UNLISTED"`, `status = "unlisted"`,
     * `isPublic = false`) and opens the 48-hour creator correction window without permanently
     * locking a strike on the creator's 3-strike record yet.
     */
    suspend fun unlistFlaggedVideo(
        videoId: String,
        reason: String,
        violationCategory: String,
        correctionDeadlineAtMillis: Long,
        uid: String = "",
        creatorName: String = "",
        mediaTitle: String = "",
        isShort: Boolean = false
    ): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid video ID"))
        val path = "videos/$cleanId"
        val effectiveDeadlineMillis = if (correctionDeadlineAtMillis > 0L) {
            correctionDeadlineAtMillis
        } else {
            System.currentTimeMillis() + 24L * 60L * 60L * 1000L
        }
        val deadlineTimestamp = Timestamp(Date(effectiveDeadlineMillis))
        val updates = mapOf(
            "visibility" to "UNLISTED",
            "status" to "unlisted",
            "isPublic" to false,
            "moderationStatus" to "FLAGGED",
            "moderationReason" to reason.trim().take(500),
            "violationCategory" to violationCategory.trim().take(60),
            "correctionDeadlineAt" to deadlineTimestamp,
            "strikeLocked" to false,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(VizmoFirestoreCollections.VIDEOS).document(cleanId)
                .update(updates)
                .await()
            val shortRef = db.collection(VizmoFirestoreCollections.SHORTS).document(cleanId)
            val shortSnap = runCatching { shortRef.get().await() }.getOrNull()
            if (shortSnap != null && shortSnap.exists()) {
                runCatching { shortRef.update(updates).await() }
            }

            // Always sync standardized strikes/{strikeId}, safety_reports/{reportId}, and admin_notifications
            val resolvedUid = uid.trim().ifBlank {
                runCatching { db.collection(VizmoFirestoreCollections.VIDEOS).document(cleanId).get().await().getString("userId") }
                    .getOrNull().orEmpty()
            }
            if (resolvedUid.isNotBlank()) {
                val suffix = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
                val strikeId = sanitizeId("strike_$suffix")
                val reportId = sanitizeId("safety_$suffix")
                val contentType = if (isShort) "short" else "video"
                val safeTitle = mediaTitle.trim().take(200).ifBlank { "Flagged $contentType ($cleanId)" }
                val safeCreator = creatorName.trim().take(80).ifBlank { "Vizmo Creator" }

                val strikeRecord = FirestoreStrikeRecord(
                    strikeId = strikeId,
                    uid = resolvedUid,
                    userId = resolvedUid,
                    creatorName = safeCreator,
                    contentId = cleanId,
                    contentType = contentType,
                    contentTitle = safeTitle,
                    violationCategory = violationCategory,
                    reason = reason,
                    status = "warning_window",
                    strikeLocked = false,
                    strikeNumber = 0,
                    correctionDeadlineAt = deadlineTimestamp
                )
                runCatching {
                    db.collection(VizmoFirestoreCollections.STRIKES).document(strikeId)
                        .set(strikeRecord.toCreateMap())
                        .await()
                }.onFailure { handleFirestoreError(it, OperationType.CREATE, "${VizmoFirestoreCollections.STRIKES}/$strikeId") }

                val safetyReport = FirestoreSafetyReport(
                    reportId = reportId,
                    uid = resolvedUid,
                    userId = resolvedUid,
                    creatorName = safeCreator,
                    contentId = cleanId,
                    contentType = contentType,
                    contentTitle = safeTitle,
                    violationCategory = violationCategory,
                    severity = "HIGH",
                    reason = reason,
                    status = "flagged",
                    correctionDeadlineAt = deadlineTimestamp
                )
                runCatching {
                    db.collection(VizmoFirestoreCollections.SAFETY_REPORTS).document(reportId)
                        .set(safetyReport.toCreateMap())
                        .await()
                }.onFailure { handleFirestoreError(it, OperationType.CREATE, "${VizmoFirestoreCollections.SAFETY_REPORTS}/$reportId") }

                logAdminNotification(
                    type = "ai_strike",
                    title = "AI Safety / Copyright Flag: ${violationCategory.trim().take(60)}",
                    message = "\"$safeTitle\" flagged (${violationCategory.trim()}): ${reason.trim().take(240)}",
                    uid = resolvedUid,
                    creatorName = safeCreator,
                    contentType = contentType,
                    contentId = cleanId,
                    strikeId = strikeId,
                    reportId = reportId
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Restores a corrected and AI-verified clean video back to public visibility
     * (`visibility = "PUBLIC"`, `status = "public"`, `isPublic = true`, `moderationStatus = "CLEAN"`).
     */
    suspend fun restoreClearedVideoToPublic(
        videoId: String,
        title: String,
        description: String,
        tags: List<String>,
        keywords: List<String>,
        searchableText: String,
        titleLowercase: String,
        replacementVideoUrl: String? = null,
        replacementFileName: String? = null,
        replacementVideoHash: String? = null,
        replacementContentFingerprint: String? = null,
        appealNote: String? = null,
        audioMutedTrimmed: Boolean = false
    ): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid video ID"))
        val path = "videos/$cleanId"
        val cleanTags = VizmoSearchHelper.sanitizeTagsWithinCharLimit(
            rawTags = tags,
            maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
            normalizeForStorage = true
        )
        val cleanKeywords = keywords.map { VizmoSearchHelper.normalizeUnicode(it).take(VizmoSearchHelper.MAX_KEYWORD_LENGTH) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(VizmoSearchHelper.MAX_FIRESTORE_KEYWORDS)
        val updates = mutableMapOf<String, Any>(
            "title" to title.trim().take(200).ifBlank { "Untitled Vizmo Video" },
            "titleLowercase" to titleLowercase.trim().take(200),
            "description" to description.trim().take(2000),
            "tags" to cleanTags,
            "keywords" to cleanKeywords,
            "searchableText" to searchableText.trim().take(VizmoSearchHelper.MAX_SEARCHABLE_TEXT_LENGTH),
            "visibility" to "PUBLIC",
            "status" to "public",
            "isPublic" to true,
            "moderationStatus" to "CLEAN",
            "moderationReason" to "",
            "violationCategory" to "",
            "correctionDeadlineAt" to FieldValue.delete(),
            "strikeLocked" to false,
            "audioMutedTrimmed" to audioMutedTrimmed,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (!replacementVideoUrl.isNullOrBlank()) {
            updates["videoUrl"] = replacementVideoUrl.trim().take(1000)
            updates["fallbackStreamUrl"] = replacementVideoUrl.trim().take(1000)
        }
        if (!replacementFileName.isNullOrBlank()) {
            updates["originalFileName"] = replacementFileName.trim().take(160)
        }
        if (!replacementVideoHash.isNullOrBlank()) {
            updates["videoHash"] = replacementVideoHash.trim().take(128)
        }
        if (!replacementContentFingerprint.isNullOrBlank()) {
            updates["contentFingerprint"] = replacementContentFingerprint.trim().take(256)
        }
        if (!appealNote.isNullOrBlank()) {
            updates["appealNote"] = appealNote.trim().take(500)
        }
        return try {
            db.collection(VizmoFirestoreCollections.VIDEOS).document(cleanId).update(updates).await()
            val shortRef = db.collection(VizmoFirestoreCollections.SHORTS).document(cleanId)
            val shortSnap = runCatching { shortRef.get().await() }.getOrNull()
            if (shortSnap != null && shortSnap.exists()) {
                runCatching { shortRef.update(updates).await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently locks a strike on a video whose correction window expired unfixed.
     */
    suspend fun lockExpiredVideoStrike(videoId: String): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid video ID"))
        val path = "videos/$cleanId"
        val updates = mapOf(
            "visibility" to "UNLISTED",
            "status" to "unlisted",
            "isPublic" to false,
            "moderationStatus" to "STRIKE_LOCKED",
            "strikeLocked" to true,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(VizmoFirestoreCollections.VIDEOS).document(cleanId)
                .update(updates)
                .await()
            val shortRef = db.collection(VizmoFirestoreCollections.SHORTS).document(cleanId)
            val shortSnap = runCatching { shortRef.get().await() }.getOrNull()
            if (shortSnap != null && shortSnap.exists()) {
                runCatching { shortRef.update(updates).await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Updates a video or Short's Title, Description, and Search Keywords / Tags (`tags`,
     * `keywords`, `titleLowercase`, `searchableText`) directly in Firestore for search ranking.
     */
    suspend fun updateVideoSeoAndMetadata(
        videoId: String,
        title: String,
        description: String,
        tags: List<String>,
        keywords: List<String>,
        searchableText: String,
        titleLowercase: String
    ): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid video ID"))
        val path = "videos/$cleanId"
        val cleanTags = VizmoSearchHelper.sanitizeTagsWithinCharLimit(
            rawTags = tags,
            maxTotalChars = VizmoSearchHelper.MAX_KEYWORDS_TOTAL_CHARS,
            normalizeForStorage = true
        )
        val cleanKeywords = keywords.map { VizmoSearchHelper.normalizeUnicode(it).take(VizmoSearchHelper.MAX_KEYWORD_LENGTH) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(VizmoSearchHelper.MAX_FIRESTORE_KEYWORDS)
        return try {
            db.collection("videos").document(cleanId)
                .update(
                    mapOf(
                        "title" to title.trim().take(200).ifBlank { "Untitled Vizmo Video" },
                        "titleLowercase" to titleLowercase.trim().take(200),
                        "description" to description.trim().take(2000),
                        "tags" to cleanTags,
                        "keywords" to cleanKeywords,
                        "searchableText" to searchableText.trim().take(VizmoSearchHelper.MAX_SEARCHABLE_TEXT_LENGTH),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endLiveBroadcast(
        videoId: String,
        elapsedDurationLabel: String,
        endedAtMillis: Long = System.currentTimeMillis(),
        expiresAtMillis: Long = VizmoSearchHelper.computeLiveReplayExpiresAtMillis(endedAtMillis),
        videoUrl: String? = null,
        thumbnailUrl: String? = null,
        storagePath: String? = null
    ): Result<Unit> {
        val cleanId = videoId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val cleanDuration = elapsedDurationLabel.trim().take(24).ifBlank { "00:01" }
        if (cleanId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid live broadcast ID"))
        }
        val path = "videos/$cleanId"
        return try {
            val updates = mutableMapOf<String, Any>(
                "liveStream" to false,
                "isLiveReplay" to true,
                "liveEndedAt" to Timestamp(Date(endedAtMillis)),
                "expiresAt" to Timestamp(Date(expiresAtMillis)),
                "liveReplayExpired" to false,
                "durationLabel" to cleanDuration,
                "subtitleBadge" to "LIVE REPLAY",
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanVideoUrl = videoUrl?.trim()?.take(1000).orEmpty()
            if (cleanVideoUrl.isNotBlank()) {
                updates["videoUrl"] = cleanVideoUrl
                updates["fallbackStreamUrl"] = cleanVideoUrl
            }
            val cleanThumbUrl = thumbnailUrl?.trim()?.take(1000).orEmpty()
            if (cleanThumbUrl.isNotBlank()) {
                updates["thumbnailUrl"] = cleanThumbUrl
            }
            val cleanStoragePath = storagePath?.trim()?.take(500).orEmpty()
            if (cleanStoragePath.isNotBlank()) {
                updates["storagePath"] = cleanStoragePath
            }
            db.collection("videos").document(cleanId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Cleans up a single expired 7-day live replay: deletes ONLY its Firebase Storage video file
     * and thumbnail file (plus any app-private local cached files) and marks the replay document
     * expired/unlisted in /videos so it disappears from all feeds.
     *
     * CRITICAL: NEVER deletes the live stream's gift transactions, coins, earnings, payout history,
     * or analytics documents (live_cheers, creator_earnings, revenue_ledger, ad_reports,
     * payout_requests, payout_transactions, payoutSettings, videoEngagement, or view/watch counts).
     */
    suspend fun cleanupExpiredLiveReplayDocument(
        videoId: String,
        ownerUid: String,
        videoUrl: String? = null,
        storagePath: String? = null,
        thumbnailUrl: String? = null
    ): Result<Unit> {
        val cleanVideoId = sanitizeId(videoId)
        if (cleanVideoId.isBlank() || ownerUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing videoId or ownerUid for live replay cleanup"))
        }
        val path = "${VizmoFirestoreCollections.VIDEOS}/$cleanVideoId"
        return try {
            LiveReplayStorageAndDownloadManager.deleteLiveReplayStorageFileIfPresent(
                context = appContext,
                videoUrl = videoUrl,
                storagePath = storagePath,
                thumbnailUrl = thumbnailUrl
            )
            val expiredPlaceholder = "vizmo://live-replay-expired/$cleanVideoId"
            val docRef = db.collection(VizmoFirestoreCollections.VIDEOS).document(cleanVideoId)
            docRef.update(
                mapOf(
                    "visibility" to "PRIVATE",
                    "status" to "unlisted",
                    "isPublic" to false,
                    "liveReplayExpired" to true,
                    "videoUrl" to expiredPlaceholder,
                    "fallbackStreamUrl" to expiredPlaceholder,
                    "thumbnailUrl" to "",
                    "storagePath" to "",
                    "subtitleBadge" to "EXPIRED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Scans the signed-in creator's live replays and automatically deletes ONLY the Firebase Storage
     * video & thumbnail files for any replay where `currentTime >= expiresAt`, then marks the replay
     * expired in Firestore /videos. Gift transactions, coins, earnings, and analytics are preserved permanently.
     */
    suspend fun cleanupExpiredLiveReplaysForOwner(
        ownerUid: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Result<List<String>> {
        val cleanOwner = sanitizeId(ownerUid)
        if (cleanOwner.isBlank()) return Result.success(emptyList())
        return try {
            val snap = db.collection(VizmoFirestoreCollections.VIDEOS)
                .whereEqualTo("userId", cleanOwner)
                .whereEqualTo("isLiveReplay", true)
                .limit(50)
                .get()
                .await()

            val cleanedIds = mutableListOf<String>()
            for (doc in snap.documents) {
                val record = doc.toObject(
                    FirestoreVideoRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: continue
                if (!record.isExpiredLiveReplay(nowMillis)) continue

                val alreadyCleaned = record.liveReplayExpired &&
                    record.storagePath.isNullOrBlank() &&
                    !LiveReplayStorageAndDownloadManager.isFirebaseStorageUrl(record.videoUrl) &&
                    !LiveReplayStorageAndDownloadManager.isFirebaseStorageUrl(record.thumbnailUrl)
                if (alreadyCleaned) {
                    cleanedIds.add(doc.id)
                    continue
                }

                val res = cleanupExpiredLiveReplayDocument(
                    videoId = doc.id,
                    ownerUid = cleanOwner,
                    videoUrl = record.videoUrl,
                    storagePath = record.storagePath,
                    thumbnailUrl = record.thumbnailUrl
                )
                if (res.isSuccess) {
                    cleanedIds.add(doc.id)
                }
            }
            Result.success(cleanedIds)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("VizmoFirestoreRepo", "Live replay cleanup scan skipped: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun recordViewAndWatchTime(
        videoId: String,
        watchDeltaSeconds: Long = 30L
    ): Result<Unit> {
        val cleanId = videoId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "videos/$cleanId"
        return try {
            val docRef = db.collection("videos").document(cleanId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) return@runTransaction null
                val currentViews = snap.getLong("viewCount") ?: 0L
                val currentWatchSec = snap.getLong("watchSeconds") ?: 0L
                val clampedDelta = watchDeltaSeconds.coerceIn(0L, 3600L)
                tx.update(
                    docRef,
                    mapOf(
                        "viewCount" to (currentViews + 1L),
                        "watchSeconds" to (currentWatchSec + clampedDelta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserLibraryState(
        uid: String,
        subscribedChannelIds: List<String>,
        likedVideoIds: List<String>,
        dislikedVideoIds: List<String>,
        watchLaterIds: List<String>,
        likedShortIds: List<String>,
        historyVideoIds: List<String>,
        categoryInterests: Map<String, Int>? = null
    ): Result<Unit> {
        val path = "users/$uid/library/state"
        return try {
            val ref = db.collection("users").document(uid)
                .collection("library").document("state")
            val snap = ref.get().await()
            if (snap.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "subscribedChannelIds" to subscribedChannelIds.take(250),
                    "likedVideoIds" to likedVideoIds.take(250),
                    "dislikedVideoIds" to dislikedVideoIds.take(250),
                    "watchLaterIds" to watchLaterIds.take(250),
                    "likedShortIds" to likedShortIds.take(250),
                    "historyVideoIds" to historyVideoIds.take(250),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (categoryInterests != null) {
                    payload["categoryInterests"] = sanitizeCategoryInterestsForFirestore(categoryInterests)
                }
                ref.update(payload).await()
            } else {
                val initial = FirestoreUserLibrary(
                    userId = uid,
                    subscribedChannelIds = subscribedChannelIds.take(250),
                    likedVideoIds = likedVideoIds.take(250),
                    dislikedVideoIds = dislikedVideoIds.take(250),
                    watchLaterIds = watchLaterIds.take(250),
                    likedShortIds = likedShortIds.take(250),
                    historyVideoIds = historyVideoIds.take(250),
                    categoryInterests = categoryInterests?.let(::sanitizeCategoryInterestsForFirestore) ?: emptyMap()
                )
                ref.set(initial.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserCategoryInterests(
        uid: String,
        categoryInterests: Map<String, Int>
    ): Result<Unit> {
        if (uid.isBlank()) return Result.failure(IllegalArgumentException("User ID must not be blank"))
        val path = "users/$uid/library/state"
        return try {
            val ref = db.collection("users").document(uid)
                .collection("library").document("state")
            val sanitized = sanitizeCategoryInterestsForFirestore(categoryInterests)
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "categoryInterests" to sanitized,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val initial = FirestoreUserLibrary(
                    userId = uid,
                    categoryInterests = sanitized
                )
                ref.set(initial.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserAppSettings(
        uid: String,
        settings: com.example.data.model.VizmoAppSettings
    ): Result<Unit> {
        if (uid.isBlank() || uid == "guest_creator") {
            return Result.success(Unit)
        }
        val path = "users/$uid/library/state"
        return try {
            val ref = db.collection("users").document(uid)
                .collection("library").document("state")
            val settingsMap = settings.toFirestoreMap()
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "appSettings" to settingsMap,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val initial = FirestoreUserLibrary(
                    userId = uid,
                    appSettings = settingsMap
                )
                ref.set(initial.toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeCategoryInterestsForFirestore(
        interests: Map<String, Int>
    ): Map<String, Long> = interests.entries
        .mapNotNull { (key, value) ->
            val cleanKey = key.trim().uppercase().replace(Regex("[^A-Z0-9_]"), "").take(32)
            val cleanVal = value.coerceIn(0, 10_000).toLong()
            if (cleanKey.isNotBlank() && cleanVal > 0L) cleanKey to cleanVal else null
        }
        .sortedByDescending { it.second }
        .take(20)
        .toMap()

    suspend fun activateCreatorChannel(
        uid: String,
        channelName: String,
        rawHandle: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(uid.isNotBlank()) { "User ID must not be blank" }
            val cleanName = channelName.trim().take(80).ifBlank { "Vizmo Creator" }
            val strippedHandle = rawHandle.trim().removePrefix("@")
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

            val userRef = db.collection(VizmoFirestoreCollections.USERS).document(uid)
            userRef.update(
                mapOf(
                    "uid" to uid,
                    "displayName" to cleanName,
                    "name" to cleanName,
                    "handle" to finalHandle,
                    "avatarInitials" to initials,
                    "publicCreator" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val userSnap = runCatching { userRef.get().await() }.getOrNull()
            val creatorRef = db.collection(VizmoFirestoreCollections.CREATORS).document(uid)
            val existingCreator = runCatching { creatorRef.get().await() }.getOrNull()
            if (existingCreator != null && existingCreator.exists()) {
                runCatching {
                    creatorRef.update(
                        mapOf(
                            "displayName" to cleanName,
                            "handle" to finalHandle,
                            "avatarInitials" to initials,
                            "publicCreator" to true,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val creatorProfile = FirestoreCreatorProfile(
                    creatorId = uid,
                    userId = uid,
                    displayName = cleanName,
                    handle = finalHandle,
                    avatarInitials = initials,
                    avatarColorHex = userSnap?.getLong("avatarColorHex") ?: 0xFFFF6600,
                    bio = userSnap?.getString("bio"),
                    avatarPhotoUri = userSnap?.getString("avatarPhotoUri"),
                    coverPhotoUri = userSnap?.getString("coverPhotoUri"),
                    subscriberCount = userSnap?.getLong("subscriberCount") ?: 0L,
                    totalViews = userSnap?.getLong("totalViews") ?: 0L,
                    shortsViews = userSnap?.getLong("shortsViews") ?: 0L,
                    watchHours = userSnap?.getDouble("watchHours") ?: 0.0,
                    publicCreator = true
                )
                runCatching { creatorRef.set(creatorProfile.toCreateMap()).await() }
            }

            val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(uid)
            val existingEarnings = runCatching { earningsRef.get().await() }.getOrNull()
            if (existingEarnings == null || !existingEarnings.exists()) {
                val initialEarnings = FirestoreCreatorEarnings(
                    creatorId = uid,
                    userId = uid,
                    balanceUsd = userSnap?.getDouble("creatorBalanceUsd") ?: 0.0,
                    lifetimeEarningsUsd = userSnap?.getDouble("lifetimeCreatorEarningsUsd") ?: 0.0,
                    shortsEarningsUsd = 0.0,
                    longFormatEarningsUsd = 0.0,
                    totalPaidOutUsd = userSnap?.getDouble("totalPaidOutUsd") ?: 0.0,
                    payoutThresholdUsd = MonetizationEngine.PAYOUT_THRESHOLD_USD,
                    shortsMonetized = userSnap?.getBoolean("shortsMonetized") == true,
                    longFormatMonetized = userSnap?.getBoolean("longFormatMonetized") == true,
                    adSenseProfileStatus = userSnap?.getString("adSenseProfileStatus") ?: "PLATFORM_ADMOB_PRE_ELIGIBILITY"
                )
                runCatching { earningsRef.set(initialEarnings.toCreateMap()).await() }
            }
            logAdminNotification(
                type = "new_user",
                title = "Creator Channel Activated",
                message = "$cleanName ($finalHandle) activated their creator channel on Vizmo.",
                uid = uid,
                creatorName = cleanName
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCreatorProfile(
        uid: String,
        channelName: String,
        rawHandle: String,
        bio: String,
        avatarPhotoUri: String?,
        coverPhotoUri: String?
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(uid.isNotBlank()) { "User ID must not be blank" }
            val cleanName = channelName.trim().take(80).ifBlank { "Vizmo Creator" }
            val strippedHandle = rawHandle.trim().removePrefix("@")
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

            val cleanAvatar = avatarPhotoUri?.trim()?.take(1000).orEmpty()
            val userUpdates = mutableMapOf<String, Any>(
                "uid" to uid,
                "displayName" to cleanName,
                "name" to cleanName,
                "handle" to finalHandle,
                "avatarInitials" to initials,
                "bio" to bio.trim().take(500),
                "avatarPhotoUri" to cleanAvatar,
                "avatar" to cleanAvatar,
                "coverPhotoUri" to coverPhotoUri?.trim()?.take(1000).orEmpty(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection(VizmoFirestoreCollections.USERS).document(uid).update(userUpdates).await()

            val creatorRef = db.collection(VizmoFirestoreCollections.CREATORS).document(uid)
            val existingCreator = runCatching { creatorRef.get().await() }.getOrNull()
            if (existingCreator != null && existingCreator.exists()) {
                val creatorUpdates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "handle" to finalHandle,
                    "avatarInitials" to initials,
                    "bio" to bio.trim().take(500),
                    "avatarPhotoUri" to cleanAvatar,
                    "coverPhotoUri" to coverPhotoUri?.trim()?.take(1000).orEmpty(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                runCatching { creatorRef.update(creatorUpdates).await() }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun boostOrSyncCreatorMetrics(
        uid: String,
        subscribers: Long,
        shortsViews: Long,
        watchHours: Double,
        totalViews: Long
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val safeSubs = subscribers.coerceAtLeast(0L)
            val safeShorts = shortsViews.coerceAtLeast(0L)
            val safeHours = ((watchHours * 10.0).roundToInt() / 10.0).coerceAtLeast(0.0)
            val safeTotal = totalViews.coerceAtLeast(safeShorts)
            val userSnap = runCatching {
                db.collection(VizmoFirestoreCollections.USERS).document(uid).get().await()
            }.getOrNull()
            val setupStatus = com.example.data.model.MonetizationSetupStatus.fromFirestoreValue(
                userSnap?.getString("monetizationSetupStatus")
            )
            val shortsMonetized = MonetizationEngine.isShortsMonetized(
                subscribers = safeSubs,
                shortsViews = safeShorts,
                totalViews = safeTotal,
                setupStatus = setupStatus
            )
            val longMonetized = MonetizationEngine.isLongFormatMonetized(safeSubs, safeHours)
            val adStatus = if (shortsMonetized || longMonetized) {
                "ACTIVE_REVENUE_SPLIT"
            } else {
                "PLATFORM_ADMOB_PRE_ELIGIBILITY"
            }
            val monetizationStatus = when {
                shortsMonetized || longMonetized || setupStatus == com.example.data.model.MonetizationSetupStatus.APPROVED -> "approved"
                setupStatus == com.example.data.model.MonetizationSetupStatus.PENDING -> "pending"
                setupStatus == com.example.data.model.MonetizationSetupStatus.REJECTED -> "rejected"
                else -> "not_monetized"
            }
            db.collection(VizmoFirestoreCollections.USERS).document(uid).update(
                mapOf(
                    "subscriberCount" to safeSubs,
                    "subscribersCount" to safeSubs,
                    "shortsViews" to safeShorts,
                    "watchHours" to safeHours,
                    "totalViews" to safeTotal,
                    "shortsMonetized" to shortsMonetized,
                    "longFormatMonetized" to longMonetized,
                    "monetizationStatus" to monetizationStatus,
                    "adSenseProfileStatus" to adStatus,
                    "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val creatorRef = db.collection(VizmoFirestoreCollections.CREATORS).document(uid)
            val existingCreator = runCatching { creatorRef.get().await() }.getOrNull()
            if (existingCreator != null && existingCreator.exists()) {
                runCatching {
                    creatorRef.update(
                        mapOf(
                            "subscriberCount" to safeSubs,
                            "shortsViews" to safeShorts,
                            "watchHours" to safeHours,
                            "totalViews" to safeTotal,
                            "shortsMonetized" to shortsMonetized,
                            "longFormatMonetized" to longMonetized,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(uid)
            val existingEarnings = runCatching { earningsRef.get().await() }.getOrNull()
            if (existingEarnings != null && existingEarnings.exists()) {
                runCatching {
                    earningsRef.update(
                        mapOf(
                            "shortsMonetized" to shortsMonetized,
                            "longFormatMonetized" to longMonetized,
                            "monetizationSetupStatus" to setupStatus.name,
                            "adSenseProfileStatus" to adStatus,
                            "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeCreatorPayouts(uid: String): Flow<Result<List<FirestoreCreatorPayout>>> {
        val cleanUid = sanitizeId(uid)
        val transactionsFlow = db.collection(VizmoFirestoreCollections.PAYOUT_TRANSACTIONS)
            .whereEqualTo("userId", cleanUid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val payouts = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestorePayoutTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toCreatorPayout()
                }
                Result.success(payouts)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, VizmoFirestoreCollections.PAYOUT_TRANSACTIONS)
                emit(Result.success(emptyList()))
            }

        val legacyPayoutsPath = "users/$cleanUid/payouts"
        val legacyFlow = db.collection(VizmoFirestoreCollections.USERS).document(cleanUid)
            .collection("payouts")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val payouts = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreCreatorPayout::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                Result.success(payouts)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, legacyPayoutsPath)
                emit(Result.failure(exception))
            }

        return combine(
            transactionsFlow.onStart { emit(Result.success(emptyList())) },
            legacyFlow.onStart { emit(Result.success(emptyList())) }
        ) { txRes, legacyRes ->
            val fromTx = txRes.getOrNull().orEmpty()
            val fromLegacy = legacyRes.getOrNull().orEmpty()
            if (fromTx.isEmpty() && legacyRes.isFailure) {
                legacyRes
            } else {
                val merged = (fromTx + fromLegacy)
                    .distinctBy { it.payoutId.ifBlank { it.id } }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(merged)
            }
        }
    }

    fun observeCreatorRevenueLedger(uid: String): Flow<Result<List<FirestoreRevenueLedgerEntry>>> {
        val cleanUid = sanitizeId(uid)
        val path = VizmoFirestoreCollections.REVENUE_LEDGER
        return db.collection(VizmoFirestoreCollections.REVENUE_LEDGER)
            .whereEqualTo("creatorId", cleanUid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val entries = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreRevenueLedgerEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(entries)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun recordMonetizedPlaybackEvent(
        videoId: String,
        creatorId: String,
        viewerUid: String,
        formatType: VideoFormatType,
        watchDeltaSeconds: Long,
        viewCountAfterIncrement: Long,
        fallbackIsFormatMonetized: Boolean = false,
        isInterstitialAd: Boolean = false,
        adFormat: VizmoAdFormat? = null,
        surface: VizmoAdSurface? = null
    ): Result<RevenueSplitAllocation?> {
        if (viewerUid.isBlank()) return Result.success(null)
        val cleanVideoId = sanitizeId(videoId)
        val cleanCreatorId = creatorId.trim()
        recordViewAndWatchTime(cleanVideoId, watchDeltaSeconds)

        val resolvedFormat = adFormat ?: when {
            isInterstitialAd && formatType == VideoFormatType.SHORTS -> VizmoAdFormat.SHORTS_VERTICAL_INTERSTITIAL
            isInterstitialAd -> VizmoAdFormat.LONG_FORMAT_VIDEO_INTERSTITIAL
            else -> VizmoAdFormat.IN_PLAYER_BANNER
        }
        val resolvedSurface = surface ?: if (formatType == VideoFormatType.SHORTS) {
            VizmoAdSurface.SHORTS_VERTICAL_FEED
        } else {
            VizmoAdSurface.LONG_FORMAT_PLAYER
        }
        val grossUsd = MonetizationEngine.evaluateAdImpressionGrossUsd(
            formatType = formatType,
            adFormat = resolvedFormat
        )
        var resolvedAllocation: RevenueSplitAllocation? = null

        if (cleanCreatorId.isNotBlank() && !cleanCreatorId.startsWith("ch_") && cleanCreatorId != "guest_creator") {
            val safeCreatorId = sanitizeId(cleanCreatorId)
            val userPath = "${VizmoFirestoreCollections.USERS}/$safeCreatorId"
            try {
                val userRef = db.collection(VizmoFirestoreCollections.USERS).document(safeCreatorId)
                val creatorRef = db.collection(VizmoFirestoreCollections.CREATORS).document(safeCreatorId)
                val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(safeCreatorId)
                val isOwnerViewing = safeCreatorId == viewerUid
                resolvedAllocation = db.runTransaction { tx ->
                    val snap = tx.get(userRef)
                    if (!snap.exists()) return@runTransaction null
                    val creatorSnap = tx.get(creatorRef)
                    val earningsSnap = if (isOwnerViewing) tx.get(earningsRef) else null
                    val isPublicCreator = snap.getBoolean("publicCreator") == true
                    if (!isOwnerViewing && !isPublicCreator) return@runTransaction null

                    val subs = snap.getLong("subscriberCount") ?: 0L
                    val currentTotal = snap.getLong("totalViews") ?: 0L
                    val currentShorts = snap.getLong("shortsViews") ?: 0L
                    val currentHours = snap.getDouble("watchHours") ?: 0.0
                    val currentBalance = snap.getDouble("creatorBalanceUsd") ?: 0.0
                    val currentAdBalance = snap.getDouble("adRevenueBalance") ?: currentBalance
                    val currentLifetime = snap.getDouble("lifetimeCreatorEarningsUsd") ?: 0.0

                    val clampedSec = watchDeltaSeconds.coerceIn(0L, 3600L)
                    val watchDeltaHours = (clampedSec.toDouble() / 3600.0).coerceIn(0.0, 1.0)
                    val nextTotal = currentTotal + 1L
                    val nextShorts = if (formatType == VideoFormatType.SHORTS) currentShorts + 1L else currentShorts
                    val nextHours = if (formatType == VideoFormatType.LONG_FORMAT) {
                        MonetizationEngine.roundMicroUsd(currentHours + watchDeltaHours)
                            .coerceAtLeast(currentHours)
                            .coerceAtMost(currentHours + 1.0)
                    } else {
                        currentHours
                    }

                    val setupStatus = com.example.data.model.MonetizationSetupStatus.fromFirestoreValue(
                        snap.getString("monetizationSetupStatus")
                    )
                    val nowShortsMonetized = snap.getBoolean("shortsMonetized") == true ||
                        MonetizationEngine.isShortsMonetized(
                            subscribers = subs,
                            shortsViews = nextShorts,
                            totalViews = nextTotal,
                            setupStatus = setupStatus
                        )
                    val nowLongMonetized = MonetizationEngine.isLongFormatMonetized(subs, nextHours)
                    val formatActive = if (formatType == VideoFormatType.SHORTS) {
                        nowShortsMonetized
                    } else {
                        nowLongMonetized
                    }

                    val split = MonetizationEngine.resolveRevenueSplitForStatus(
                        isFormatMonetized = formatActive,
                        formatType = formatType,
                        viewCount = viewCountAfterIncrement,
                        grossRevenueUsd = grossUsd
                    )

                    // Only non-owner viewers increment public creator view/watch-hour counters.
                    // Payment balances and monetization approvals are strictly read-only on client
                    // devices and managed exclusively by Vizmo Master / backend rules.
                    if (!isOwnerViewing) {
                        tx.update(
                            userRef,
                            mapOf(
                                "totalViews" to nextTotal,
                                "shortsViews" to nextShorts,
                                "watchHours" to nextHours,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        if (creatorSnap.exists()) {
                            tx.update(
                                creatorRef,
                                mapOf(
                                    "totalViews" to nextTotal,
                                    "shortsViews" to nextShorts,
                                    "watchHours" to nextHours,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                    split
                }.await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("VizmoFirestore", "Optional remote creator revenue sync skipped for $userPath: ${e.message}")
            }
        }

        val finalAllocation = resolvedAllocation ?: MonetizationEngine.resolveRevenueSplitForStatus(
            isFormatMonetized = fallbackIsFormatMonetized,
            formatType = formatType,
            viewCount = viewCountAfterIncrement,
            grossRevenueUsd = grossUsd
        )

        if (finalAllocation.beneficiary != RevenueBeneficiary.AD_FREE_BELOW_THRESHOLD) {
            val resolvedCreatorId = cleanCreatorId.ifBlank { viewerUid }
            val adValidation = VizmoSecurityGuard.validateAdImpressionEvent(
                viewerUserId = viewerUid,
                creatorId = resolvedCreatorId,
                videoId = cleanVideoId,
                formatType = formatType.name,
                beneficiary = finalAllocation.beneficiary.name,
                grossRevenueUsd = finalAllocation.grossRevenueUsd,
                creatorRevenueUsd = finalAllocation.creatorRevenueUsd,
                platformRevenueUsd = finalAllocation.platformRevenueUsd,
                impressionsCount = 1
            )
            if (adValidation is VizmoSecurityGuard.ValidationResult.Rejected) {
                Log.w("VizmoFirestore", "Blocked ad impression ledger write: ${adValidation.reason}")
                return Result.success(finalAllocation)
            }
            val adRateCheck = VizmoSecurityGuard.checkAdImpressionRateLimit(
                userId = viewerUid,
                videoId = cleanVideoId
            )
            if (adRateCheck is VizmoSecurityGuard.ValidationResult.Rejected) {
                Log.w("VizmoFirestore", "Rate-limited ad impression write: ${adRateCheck.reason}")
                return Result.success(finalAllocation)
            }
            val entryId = sanitizeId("rev_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
            val ledgerPath = "${VizmoFirestoreCollections.REVENUE_LEDGER}/$entryId"
            try {
                val entry = FirestoreRevenueLedgerEntry(
                    entryId = entryId,
                    videoId = cleanVideoId,
                    creatorId = resolvedCreatorId,
                    viewerUserId = viewerUid,
                    formatType = formatType.name,
                    beneficiary = finalAllocation.beneficiary.name,
                    creatorSharePercent = finalAllocation.creatorSharePercent,
                    platformSharePercent = finalAllocation.platformSharePercent,
                    grossRevenueUsd = finalAllocation.grossRevenueUsd,
                    creatorRevenueUsd = finalAllocation.creatorRevenueUsd,
                    platformRevenueUsd = finalAllocation.platformRevenueUsd,
                    adUnitType = resolvedFormat.firestoreAdUnitType
                )
                db.collection(VizmoFirestoreCollections.REVENUE_LEDGER).document(entryId)
                    .set(entry.toCreateMap())
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, ledgerPath)
                return Result.failure(e)
            }

            val reportId = sanitizeId("adr_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}")
            val adReportPath = "${VizmoFirestoreCollections.AD_REPORTS}/$reportId"
            try {
                val adReport = FirestoreAdReport(
                    reportId = reportId,
                    adUnitId = VizmoAdConfig.resolveAdUnitId(resolvedFormat),
                    adFormat = resolvedFormat.name,
                    surface = resolvedSurface.name,
                    videoId = cleanVideoId,
                    creatorId = resolvedCreatorId,
                    viewerUserId = viewerUid,
                    formatType = formatType.name,
                    beneficiary = finalAllocation.beneficiary.name,
                    grossRevenueUsd = finalAllocation.grossRevenueUsd,
                    creatorRevenueUsd = finalAllocation.creatorRevenueUsd,
                    platformRevenueUsd = finalAllocation.platformRevenueUsd,
                    impressionsCount = 1L
                )
                db.collection(VizmoFirestoreCollections.AD_REPORTS).document(reportId)
                    .set(adReport.toCreateMap())
                    .await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, adReportPath)
            }
        }

        return Result.success(finalAllocation)
    }

    suspend fun processAutomatedAdSensePayoutIfEligible(
        uid: String,
        linkedEmail: String
    ): Result<Double> {
        if (uid.isBlank()) return Result.success(0.0)
        val cleanUid = sanitizeId(uid)
        val suffix = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        val payoutId = sanitizeId("payout_$suffix")
        val requestId = sanitizeId("preq_$suffix")
        val transactionId = sanitizeId("ptx_$suffix")
        val userPath = "${VizmoFirestoreCollections.USERS}/$cleanUid"
        return try {
            val userRef = db.collection(VizmoFirestoreCollections.USERS).document(cleanUid)
            val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(cleanUid)
            val payoutRef = userRef.collection("payouts").document(payoutId)
            val payoutRequestRef = db.collection(VizmoFirestoreCollections.PAYOUT_REQUESTS).document(requestId)
            val payoutTxRef = db.collection(VizmoFirestoreCollections.PAYOUT_TRANSACTIONS).document(transactionId)
            val paidAmount = db.runTransaction { tx ->
                val snap = tx.get(userRef)
                if (!snap.exists()) return@runTransaction 0.0
                val earningsSnap = tx.get(earningsRef)
                val userBalance = snap.getDouble("creatorBalanceUsd") ?: 0.0
                val earningsBalance = earningsSnap.getDouble("balanceUsd") ?: 0.0
                val effectiveBalance = maxOf(userBalance, earningsBalance)
                if (!MonetizationEngine.isPayoutThresholdReached(effectiveBalance)) {
                    return@runTransaction 0.0
                }
                val settledAmount = MonetizationEngine.roundMicroUsd(effectiveBalance)
                    .coerceAtLeast(MonetizationEngine.PAYOUT_THRESHOLD_USD)
                val currentPaidOut = maxOf(
                    snap.getDouble("totalPaidOutUsd") ?: 0.0,
                    earningsSnap.getDouble("totalPaidOutUsd") ?: 0.0
                )
                val nextPaidOut = MonetizationEngine.roundMicroUsd(currentPaidOut + settledAmount)

                tx.update(
                    userRef,
                    mapOf(
                        "creatorBalanceUsd" to 0.0,
                        "totalPaidOutUsd" to nextPaidOut,
                        "adSenseProfileStatus" to "AUTO_PAYOUT_COMPLETED",
                        "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (earningsSnap.exists()) {
                    tx.update(
                        earningsRef,
                        mapOf(
                            "balanceUsd" to 0.0,
                            "totalPaidOutUsd" to nextPaidOut,
                            "adSenseProfileStatus" to "AUTO_PAYOUT_COMPLETED",
                            "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                val payoutModel = FirestoreCreatorPayout(
                    payoutId = payoutId,
                    userId = cleanUid,
                    amountUsd = settledAmount,
                    paymentMethod = "GOOGLE_ADSENSE_ADMOB",
                    linkedEmail = linkedEmail,
                    status = "AUTO_COMPLETED"
                )
                val payoutRequest = FirestorePayoutRequest(
                    requestId = requestId,
                    userId = cleanUid,
                    creatorId = cleanUid,
                    amountUsd = settledAmount,
                    paymentMethod = "GOOGLE_ADSENSE_ADMOB",
                    linkedEmail = linkedEmail,
                    status = "AUTO_COMPLETED"
                )
                val payoutTransaction = FirestorePayoutTransaction(
                    transactionId = transactionId,
                    requestId = requestId,
                    userId = cleanUid,
                    creatorId = cleanUid,
                    amountUsd = settledAmount,
                    paymentMethod = "GOOGLE_ADSENSE_ADMOB",
                    linkedEmail = linkedEmail,
                    status = "AUTO_COMPLETED"
                )
                tx.set(payoutRef, payoutModel.toCreateMap())
                tx.set(payoutRequestRef, payoutRequest.toCreateMap())
                tx.set(payoutTxRef, payoutTransaction.toCreateMap())
                settledAmount
            }.await()
            Result.success(paidAmount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath | ${VizmoFirestoreCollections.PAYOUT_TRANSACTIONS}/$transactionId")
            Result.failure(e)
        }
    }

    suspend fun togglePublicCreatorSubscriptionCount(
        creatorUid: String,
        increment: Boolean
    ): Result<Long?> {
        return try {
            val docRef = db.collection(VizmoFirestoreCollections.USERS).document(creatorUid)
            val creatorRef = db.collection(VizmoFirestoreCollections.CREATORS).document(creatorUid)
            val updatedCount = db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists() || snap.getBoolean("publicCreator") != true) return@runTransaction null
                val creatorSnap = tx.get(creatorRef)
                val currentSubs = snap.getLong("subscriberCount") ?: 0L
                val nextSubs = if (increment) currentSubs + 1L else (currentSubs - 1L).coerceAtLeast(0L)
                // Atomic +1 / -1 subscriber counter update only; monetization approval flags remain
                // strictly locked to Vizmo Master admin control.
                val userSubUpdates = mapOf(
                    "subscriberCount" to nextSubs,
                    "subscribersCount" to nextSubs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                val creatorSubUpdates = mapOf(
                    "subscriberCount" to nextSubs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                tx.update(docRef, userSubUpdates)
                if (creatorSnap.exists() && creatorSnap.getBoolean("publicCreator") == true) {
                    tx.update(creatorRef, creatorSubUpdates)
                }
                nextSubs
            }.await()
            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d("VizmoFirestore", "Optional remote sub sync skipped for $creatorUid: ${e.message}")
            Result.failure(e)
        }
    }

    fun observeAllVideoEngagement(): Flow<Result<Map<String, FirestoreVideoEngagement>>> {
        val path = "videoEngagement"
        return db.collection("videoEngagement")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val byVideo = LinkedHashMap<String, FirestoreVideoEngagement>()
                snapshot.documents.forEach { doc ->
                    val parsed = doc.toObject(
                        FirestoreVideoEngagement::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (parsed != null) {
                        val key = parsed.videoId.ifBlank { doc.id }
                        byVideo[key] = parsed
                    }
                }
                Result.success(byVideo)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    fun observeVideoComments(videoId: String): Flow<Result<List<FirestoreVideoComment>>> {
        val cleanId = sanitizeId(videoId)
        if (cleanId.isBlank()) return flowOf(Result.success(emptyList()))
        val path = "videoEngagement/$cleanId/comments"
        return db.collection("videoEngagement").document(cleanId)
            .collection("comments")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val nowMillis = System.currentTimeMillis()
                val comments = snapshot.documents.mapNotNull { doc ->
                    val parsed = doc.toObject(
                        FirestoreVideoComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ) ?: return@mapNotNull null
                    val resolved = parsed.copy(
                        commentId = parsed.commentId.ifBlank { doc.id },
                        videoId = parsed.videoId.ifBlank { cleanId }
                    )
                    val sortKey = resolved.createdAt?.toDate()?.time
                        ?: if (doc.metadata.hasPendingWrites()) nowMillis else 0L
                    resolved to sortKey
                }
                    .sortedByDescending { it.second }
                    .map { it.first }
                Result.success(comments)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    fun observeChannelStats(): Flow<Result<Map<String, Long>>> {
        val path = "channelStats"
        return db.collection("channelStats")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val byChannel = LinkedHashMap<String, Long>()
                snapshot.documents.forEach { doc ->
                    val parsed = doc.toObject(
                        FirestoreChannelStat::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    if (parsed != null) {
                        val key = parsed.channelId.ifBlank { doc.id }
                        byChannel[key] = parsed.subscriberCount
                    }
                }
                Result.success(byChannel)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun syncVideoReaction(
        videoId: String,
        initialLikes: Long,
        initialDislikes: Long,
        initialComments: Long,
        likesDelta: Long,
        dislikesDelta: Long
    ): Result<Unit> {
        val cleanId = sanitizeId(videoId)
        val path = "videoEngagement/$cleanId"
        return try {
            val docRef = db.collection("videoEngagement").document(cleanId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) {
                    val createModel = FirestoreVideoEngagement(
                        videoId = cleanId,
                        likesCount = (initialLikes + likesDelta).coerceAtLeast(0L),
                        dislikesCount = (initialDislikes + dislikesDelta).coerceAtLeast(0L),
                        commentsCount = initialComments.coerceAtLeast(0L)
                    )
                    tx.set(docRef, createModel.toCreateMap())
                } else {
                    val currentLikes = snap.getLong("likesCount") ?: initialLikes
                    val currentDislikes = snap.getLong("dislikesCount") ?: initialDislikes
                    val boundedLikesDelta = likesDelta.coerceIn(-1L, 1L)
                    val boundedDislikesDelta = dislikesDelta.coerceIn(-1L, 1L)
                    tx.update(
                        docRef,
                        mapOf(
                            "likesCount" to (currentLikes + boundedLikesDelta).coerceAtLeast(0L),
                            "dislikesCount" to (currentDislikes + boundedDislikesDelta).coerceAtLeast(0L),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun postVideoComment(
        videoId: String,
        commentId: String,
        authorUid: String,
        authorName: String,
        authorInitials: String,
        authorColorHex: Long,
        text: String,
        initialLikes: Long,
        initialDislikes: Long,
        initialComments: Long
    ): Result<Unit> {
        val cleanVideoId = sanitizeId(videoId)
        val cleanCommentId = sanitizeId(commentId)
        val cleanAuthorUid = authorUid.trim()
        val trimmedText = text.trim().take(1000)
        if (cleanVideoId.isBlank() || cleanCommentId.isBlank() || cleanAuthorUid.isBlank() || trimmedText.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid comment payload"))
        }
        val cleanAuthorName = authorName.trim().take(80).ifBlank { "Vizmo Viewer" }
        val cleanInitials = authorInitials.trim().take(4).ifBlank { "VV" }
        val path = "videoEngagement/$cleanVideoId/comments/$cleanCommentId"
        return try {
            val engagementRef = db.collection("videoEngagement").document(cleanVideoId)
            val commentRef = engagementRef.collection("comments").document(cleanCommentId)
            val commentModel = FirestoreVideoComment(
                commentId = cleanCommentId,
                videoId = cleanVideoId,
                userId = cleanAuthorUid,
                authorName = cleanAuthorName,
                authorInitials = cleanInitials,
                authorColorHex = authorColorHex,
                text = trimmedText,
                likesCount = 0L
            )
            // Write comment document directly first so real-time listeners update immediately
            // and parent engagement counter contention never blocks posting a comment.
            commentRef.set(commentModel.toCreateMap()).await()

            // Best-effort engagement counter increment in Firestore.
            runCatching {
                db.runTransaction { tx ->
                    val engSnap = tx.get(engagementRef)
                    if (!engSnap.exists()) {
                        tx.set(
                            engagementRef,
                            FirestoreVideoEngagement(
                                videoId = cleanVideoId,
                                likesCount = initialLikes.coerceAtLeast(0L),
                                dislikesCount = initialDislikes.coerceAtLeast(0L),
                                commentsCount = (initialComments + 1L).coerceAtLeast(1L)
                            ).toCreateMap()
                        )
                    } else {
                        val currentComments = engSnap.getLong("commentsCount") ?: initialComments
                        tx.update(
                            engagementRef,
                            mapOf(
                                "commentsCount" to (currentComments + 1L).coerceAtLeast(1L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            }.onFailure { engErr ->
                if (engErr is CancellationException) throw engErr
                Log.w("VizmoFirestore", "Comment saved, engagement counter sync skipped for $cleanVideoId: ${engErr.message}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCommentLike(
        videoId: String,
        commentId: String,
        increment: Boolean
    ): Result<Unit> {
        val cleanVideoId = sanitizeId(videoId)
        val cleanCommentId = sanitizeId(commentId)
        val path = "videoEngagement/$cleanVideoId/comments/$cleanCommentId"
        return try {
            val commentRef = db.collection("videoEngagement")
                .document(cleanVideoId)
                .collection("comments")
                .document(cleanCommentId)
            db.runTransaction { tx ->
                val snap = tx.get(commentRef)
                if (!snap.exists()) return@runTransaction null
                val currentLikes = snap.getLong("likesCount") ?: 0L
                val nextLikes = if (increment) currentLikes + 1L else (currentLikes - 1L).coerceAtLeast(0L)
                tx.update(
                    commentRef,
                    mapOf(
                        "likesCount" to nextLikes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Deletes a video comment authored by the signed-in user (enforced server-side by
     * Firestore security rules: existing().userId == request.auth.uid || isMasterAdmin())
     * and atomically decrements the parent videoEngagement commentsCount by 1.
     */
    suspend fun deleteVideoComment(
        videoId: String,
        commentId: String
    ): Result<Unit> {
        val cleanVideoId = sanitizeId(videoId)
        val cleanCommentId = sanitizeId(commentId)
        if (cleanVideoId.isBlank() || cleanCommentId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid comment identifier"))
        }
        val path = "videoEngagement/$cleanVideoId/comments/$cleanCommentId"
        return try {
            val engagementRef = db.collection("videoEngagement").document(cleanVideoId)
            val commentRef = engagementRef.collection("comments").document(cleanCommentId)
            commentRef.delete().await()
            runCatching {
                db.runTransaction { tx ->
                    val engSnap = tx.get(engagementRef)
                    if (engSnap.exists()) {
                        val currentComments = engSnap.getLong("commentsCount") ?: 0L
                        tx.update(
                            engagementRef,
                            mapOf(
                                "commentsCount" to (currentComments - 1L).coerceAtLeast(0L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    null
                }.await()
            }.onFailure { engErr ->
                if (engErr is CancellationException) throw engErr
                Log.w("VizmoFirestore", "Comment deleted, counter decrement skipped: ${engErr.message}")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleChannelSubscriptionStats(
        channelId: String,
        fallbackBaseSubscribers: Long,
        increment: Boolean
    ): Result<Long> {
        // First attempt public Firestore creator document update (/users + /creators)
        val creatorUpdate = togglePublicCreatorSubscriptionCount(channelId, increment)
        val authoritativeCreatorSubs = creatorUpdate.getOrNull()
        val cleanChannelId = sanitizeId(channelId)
        val path = "channelStats/$cleanChannelId"
        return try {
            val statRef = db.collection("channelStats").document(cleanChannelId)
            val resolvedCount = db.runTransaction { tx ->
                val snap = tx.get(statRef)
                if (!snap.exists()) {
                    val delta = if (increment) 1L else -1L
                    val nextCount = authoritativeCreatorSubs
                        ?: (fallbackBaseSubscribers + delta).coerceAtLeast(0L)
                    tx.set(
                        statRef,
                        FirestoreChannelStat(
                            channelId = cleanChannelId,
                            subscriberCount = nextCount
                        ).toCreateMap()
                    )
                    nextCount
                } else {
                    val currentCount = snap.getLong("subscriberCount") ?: fallbackBaseSubscribers
                    val nextCount = if (increment) currentCount + 1L else (currentCount - 1L).coerceAtLeast(0L)
                    tx.update(
                        statRef,
                        mapOf(
                            "subscriberCount" to nextCount,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    nextCount
                }
            }.await()
            Result.success(authoritativeCreatorSubs ?: resolvedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (authoritativeCreatorSubs != null) {
                Result.success(authoritativeCreatorSubs)
            } else {
                handleFirestoreError(e, OperationType.WRITE, path)
                Result.failure(e)
            }
        }
    }

    suspend fun registerFcmDeviceToken(
        uid: String,
        token: String,
        pushEnabled: Boolean = true
    ): Result<Unit> {
        if (uid.isBlank() || token.trim().length < 10) return Result.success(Unit)
        val cleanUid = sanitizeId(uid)
        val cleanDeviceId = sanitizeId("fcm_${token.hashCode().toUInt()}")
        val path = "users/$cleanUid/devices/$cleanDeviceId"
        return try {
            val deviceRef = db.collection("users").document(cleanUid)
                .collection("devices").document(cleanDeviceId)
            val snap = deviceRef.get().await()
            if (!snap.exists()) {
                val model = FirestoreUserDevice(
                    deviceId = cleanDeviceId,
                    userId = cleanUid,
                    fcmToken = token,
                    pushEnabled = pushEnabled
                )
                deviceRef.set(model.toCreateMap()).await()
            } else {
                deviceRef.update(
                    mapOf(
                        "fcmToken" to token.trim().take(512),
                        "pushEnabled" to pushEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncFollowerLink(
        creatorId: String,
        followerUid: String,
        followerName: String,
        isSubscribed: Boolean
    ): Result<Unit> {
        if (creatorId.isBlank() || followerUid.isBlank()) return Result.success(Unit)
        val cleanCreatorId = sanitizeId(creatorId)
        val cleanFollowerId = sanitizeId(followerUid)
        val cleanLinkId = sanitizeId("${cleanCreatorId}_${cleanFollowerId}")
        val path = "creatorFollowerLinks/$cleanLinkId"
        return try {
            val ref = db.collection("creatorFollowerLinks").document(cleanLinkId)
            if (isSubscribed) {
                val snap = ref.get().await()
                if (!snap.exists()) {
                    val model = FirestoreCreatorFollowerLink(
                        linkId = cleanLinkId,
                        creatorId = cleanCreatorId,
                        followerUserId = cleanFollowerId,
                        followerName = followerName
                    )
                    ref.set(model.toCreateMap()).await()
                }
            } else {
                ref.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserNotifications(uid: String): Flow<Result<List<FirestoreUserNotification>>> {
        val cleanUid = sanitizeId(uid)
        val rootPath = VizmoFirestoreCollections.NOTIFICATIONS
        val subPath = "users/$cleanUid/notifications"

        val topLevelFlow = db.collection(rootPath)
            .whereEqualTo("recipientUserId", cleanUid)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreUserNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                Result.success(list)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, rootPath)
                emit(Result.failure(exception))
            }

        val userSubFlow = db.collection("users").document(cleanUid)
            .collection("notifications")
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreUserNotification::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                Result.success(list)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, subPath)
                emit(Result.failure(exception))
            }

        return combine(
            topLevelFlow.onStart { emit(Result.success(emptyList())) },
            userSubFlow.onStart { emit(Result.success(emptyList())) }
        ) { topRes, subRes ->
            if (topRes.isFailure && subRes.isFailure) {
                Result.failure(topRes.exceptionOrNull() ?: subRes.exceptionOrNull() ?: IllegalStateException("Notification stream failed"))
            } else {
                val mergedById = LinkedHashMap<String, FirestoreUserNotification>()
                val combined = (topRes.getOrNull().orEmpty() + subRes.getOrNull().orEmpty())
                combined.forEach { item ->
                    val key = item.notificationId.ifBlank { item.id }
                    val existing = mergedById[key]
                    if (existing == null) {
                        mergedById[key] = item.copy(notificationId = key)
                    } else {
                        // Prefer read=false if either copy was marked read, and newest timestamp
                        val existingTime = existing.createdAt?.toDate()?.time ?: 0L
                        val incomingTime = item.createdAt?.toDate()?.time ?: 0L
                        val preferred = if (incomingTime >= existingTime) item else existing
                        mergedById[key] = preferred.copy(
                            notificationId = key,
                            unread = existing.unread && item.unread
                        )
                    }
                }
                val sorted = mergedById.values.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(sorted)
            }
        }
    }

    suspend fun createNotificationIfAbsent(
        recipientUid: String,
        notification: FirestoreUserNotification
    ): Result<Unit> {
        if (recipientUid.isBlank()) return Result.success(Unit)
        val cleanRecipient = sanitizeId(recipientUid)
        val cleanNotifId = sanitizeId(notification.notificationId.ifBlank {
            "notif_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        })
        val model = notification.copy(
            notificationId = cleanNotifId,
            recipientUserId = cleanRecipient,
            unread = true
        )
        val payload = model.toCreateMap()
        val rootPath = "${VizmoFirestoreCollections.NOTIFICATIONS}/$cleanNotifId"
        val subPath = "users/$cleanRecipient/notifications/$cleanNotifId"

        var rootSucceeded = false
        var subSucceeded = false
        var lastError: Throwable? = null

        // Direct set() without pre-get() so cross-user writes never trigger PERMISSION_DENIED on private read rules.
        try {
            db.collection(VizmoFirestoreCollections.NOTIFICATIONS)
                .document(cleanNotifId)
                .set(payload)
                .await()
            rootSucceeded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
            Log.d("VizmoFirestore", "Root notification write skipped/duplicate at $rootPath: ${e.message}")
        }

        try {
            db.collection("users").document(cleanRecipient)
                .collection("notifications").document(cleanNotifId)
                .set(payload)
                .await()
            subSucceeded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (lastError == null) lastError = e
            Log.d("VizmoFirestore", "Subcollection notification write skipped/duplicate at $subPath: ${e.message}")
        }

        return if (rootSucceeded || subSucceeded) {
            Result.success(Unit)
        } else {
            val err = lastError ?: IllegalStateException("Notification write failed")
            handleFirestoreError(err, OperationType.CREATE, rootPath)
            Result.failure(err)
        }
    }

    suspend fun notifyFollowersOfNewUpload(
        creatorUid: String,
        creatorName: String,
        creatorColorHex: Long,
        videoId: String,
        videoTitle: String,
        isShort: Boolean
    ): Result<Int> {
        if (creatorUid.isBlank()) return Result.success(0)
        val cleanCreatorUid = sanitizeId(creatorUid)
        val linksPath = "creatorFollowerLinks"
        return try {
            val linksSnap = db.collection(linksPath)
                .whereEqualTo("creatorId", cleanCreatorUid)
                .get()
                .await()
            val followerUids = linksSnap.documents.mapNotNull { doc ->
                doc.getString("followerUserId")?.takeIf { it.isNotBlank() && it != cleanCreatorUid }
            }.distinct()

            var dispatchedCount = 0
            val label = if (isShort) "new Short" else "new video"
            followerUids.forEach { followerUid ->
                val notifId = sanitizeId("up_${videoId}_${followerUid}")
                val notif = FirestoreUserNotification(
                    notificationId = notifId,
                    recipientUserId = followerUid,
                    actorUserId = cleanCreatorUid,
                    actorName = creatorName,
                    actorColorHex = creatorColorHex,
                    type = "UPLOAD",
                    title = "$creatorName uploaded a $label",
                    message = videoTitle,
                    videoId = videoId,
                    channelId = cleanCreatorUid,
                    unread = true
                )
                val res = createNotificationIfAbsent(followerUid, notif)
                if (res.isSuccess) dispatchedCount++
            }
            Result.success(dispatchedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, linksPath)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> {
        if (uid.isBlank() || notificationId.isBlank()) return Result.success(Unit)
        val cleanUid = sanitizeId(uid)
        val cleanNotifId = sanitizeId(notificationId)
        val payload = mapOf(
            "unread" to false,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        var anySuccess = false
        var lastError: Throwable? = null
        try {
            db.collection(VizmoFirestoreCollections.NOTIFICATIONS)
                .document(cleanNotifId)
                .update(payload)
                .await()
            anySuccess = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
        }
        try {
            db.collection("users").document(cleanUid)
                .collection("notifications").document(cleanNotifId)
                .update(payload)
                .await()
            anySuccess = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (lastError == null) lastError = e
        }
        return if (anySuccess) {
            Result.success(Unit)
        } else {
            val err = lastError ?: IllegalStateException("Mark read failed")
            handleFirestoreError(err, OperationType.UPDATE, "${VizmoFirestoreCollections.NOTIFICATIONS}/$cleanNotifId")
            Result.failure(err)
        }
    }

    suspend fun markAllNotificationsRead(uid: String, notificationIds: List<String>): Result<Unit> {
        if (uid.isBlank() || notificationIds.isEmpty()) return Result.success(Unit)
        val cleanUid = sanitizeId(uid)
        val payload = mapOf(
            "unread" to false,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        var anySuccess = false
        var lastError: Throwable? = null
        notificationIds.take(100).forEach { rawId ->
            val cleanId = sanitizeId(rawId)
            try {
                db.collection(VizmoFirestoreCollections.NOTIFICATIONS)
                    .document(cleanId)
                    .update(payload)
                    .await()
                anySuccess = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
            try {
                db.collection("users").document(cleanUid)
                    .collection("notifications").document(cleanId)
                    .update(payload)
                    .await()
                anySuccess = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (lastError == null) lastError = e
            }
        }
        return if (anySuccess) {
            Result.success(Unit)
        } else {
            val err = lastError ?: IllegalStateException("Mark all read failed")
            handleFirestoreError(err, OperationType.UPDATE, VizmoFirestoreCollections.NOTIFICATIONS)
            Result.failure(err)
        }
    }

    suspend fun deleteNotification(uid: String, notificationId: String): Result<Unit> {
        if (uid.isBlank() || notificationId.isBlank()) return Result.success(Unit)
        val cleanUid = sanitizeId(uid)
        val cleanNotifId = sanitizeId(notificationId)
        var anySuccess = false
        var lastError: Throwable? = null
        try {
            db.collection(VizmoFirestoreCollections.NOTIFICATIONS)
                .document(cleanNotifId)
                .delete()
                .await()
            anySuccess = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            lastError = e
        }
        try {
            db.collection("users").document(cleanUid)
                .collection("notifications").document(cleanNotifId)
                .delete()
                .await()
            anySuccess = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (lastError == null) lastError = e
        }
        return if (anySuccess) {
            Result.success(Unit)
        } else {
            val err = lastError ?: IllegalStateException("Delete notification failed")
            handleFirestoreError(err, OperationType.DELETE, "${VizmoFirestoreCollections.NOTIFICATIONS}/$cleanNotifId")
            Result.failure(err)
        }
    }

    suspend fun deleteUserVideo(videoId: String, ownerUid: String): Result<Unit> {
        if (videoId.isBlank() || ownerUid.isBlank()) {
            return Result.failure(IllegalArgumentException("Missing videoId or ownerUid"))
        }
        val cleanVideoId = sanitizeId(videoId)
        val path = "${VizmoFirestoreCollections.VIDEOS}/$cleanVideoId"
        return try {
            db.collection(VizmoFirestoreCollections.VIDEOS)
                .document(cleanVideoId)
                .delete()
                .await()
            runCatching {
                db.collection(VizmoFirestoreCollections.SHORTS)
                    .document(cleanVideoId)
                    .delete()
                    .await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Real-time Firestore category filter query connected directly to /videos.
     * Supports ALL, TRENDING, SHORTS, LIVE, ENTERTAINMENT (including COMEDY), and specific categories.
     */
    fun observeVideosByCategory(category: VideoCategory): Flow<Result<List<FirestoreVideoRecord>>> {
        val path = "videos"
        val baseQuery = db.collection("videos")
            .whereEqualTo("visibility", "PUBLIC")
        val scopedQuery = when (category) {
            VideoCategory.ALL, VideoCategory.TRENDING -> baseQuery
            VideoCategory.SHORTS -> baseQuery.whereEqualTo("formatType", VideoFormatType.SHORTS.name)
            VideoCategory.LIVE -> baseQuery.whereEqualTo("liveStream", true)
            VideoCategory.ENTERTAINMENT -> baseQuery.whereIn(
                "category",
                listOf(VideoCategory.ENTERTAINMENT.name, VideoCategory.COMEDY.name)
            )
            else -> baseQuery.whereEqualTo("category", category.name)
        }
        return scopedQuery
            .limit(VizmoSearchHelper.FEED_PAGE_SIZE)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreVideoRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                    .filter { it.isEffectivelyPublic() }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    /**
     * Unicode-safe (English & Bengali / বাংলা) Firestore search across all creators'
     * public videos and Shorts checking normalized title, description, keywords/tags,
     * and searchableText without failing on missing composite indexes.
     */
    fun searchVideosRealtime(
        rawQuery: String,
        category: VideoCategory
    ): Flow<Result<List<FirestoreVideoRecord>>> {
        val path = "videos"
        val queryTokens = VizmoSearchHelper.buildFirestoreQueryTokens(rawQuery)

        if (queryTokens.isEmpty()) {
            return observeVideosByCategory(category)
        }

        return flow {
            val merged = LinkedHashMap<String, FirestoreVideoRecord>()

            // 1. Fast server-side keyword match (best-effort; never crashes if composite index is absent)
            try {
                val keywordSnap = db.collection("videos")
                    .whereEqualTo("visibility", "PUBLIC")
                    .whereArrayContainsAny("keywords", queryTokens)
                    .limit(30)
                    .get()
                    .await()
                keywordSnap.documents.forEach { doc ->
                    doc.toObject(
                        FirestoreVideoRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.takeIf { it.isEffectivelyPublic() }?.let { record ->
                        merged[record.id] = record
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("VizmoSearch", "Keyword array query fallback: ${e.message}")
            }

            // 2. Guaranteed index-free public catalog scan matching normalized title, description,
            // keywords/tags, and searchableText (supports English, Bengali, partial terms & legacy docs)
            try {
                val publicSnap = db.collection("videos")
                    .whereEqualTo("visibility", "PUBLIC")
                    .limit(100)
                    .get()
                    .await()
                publicSnap.documents.forEach { doc ->
                    doc.toObject(
                        FirestoreVideoRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.takeIf { it.isEffectivelyPublic() }?.let { record ->
                        val combinedKeywords = (record.tags.orEmpty() + record.keywords.orEmpty()).distinct()
                        if (VizmoSearchHelper.matchesQuery(
                                rawQuery = rawQuery,
                                title = record.title,
                                description = record.description,
                                keywords = combinedKeywords,
                                searchableText = record.searchableText,
                                creatorName = record.creatorName,
                                creatorHandle = record.creatorHandle,
                                categoryLabel = record.category,
                                uploadCategoryLabel = record.uploadCategory,
                                location = record.location,
                                extraText = record.titleLowercase ?: record.youtubeVideoId
                            )
                        ) {
                            merged[record.id] = record
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, path)
                if (merged.isEmpty()) {
                    emit(Result.failure(e))
                    return@flow
                }
            }

            val filtered = merged.values.filter { record ->
                when (category) {
                    VideoCategory.ALL, VideoCategory.TRENDING -> true
                    VideoCategory.SHORTS -> record.formatType == VideoFormatType.SHORTS.name
                    VideoCategory.LIVE -> record.liveStream
                    VideoCategory.ENTERTAINMENT -> record.category == VideoCategory.ENTERTAINMENT.name ||
                        record.category == VideoCategory.COMEDY.name ||
                        (record.uploadCategory?.contains("entertainment", ignoreCase = true) == true)
                    else -> record.category == category.name
                }
            }.filter { record ->
                val combinedKeywords = (record.tags.orEmpty() + record.keywords.orEmpty()).distinct()
                VizmoSearchHelper.matchesQuery(
                    rawQuery = rawQuery,
                    title = record.title,
                    description = record.description,
                    keywords = combinedKeywords,
                    searchableText = record.searchableText,
                    creatorName = record.creatorName,
                    creatorHandle = record.creatorHandle,
                    categoryLabel = record.category,
                    uploadCategoryLabel = record.uploadCategory,
                    location = record.location,
                    extraText = record.titleLowercase ?: record.youtubeVideoId
                )
            }

            emit(Result.success(filtered))
        }
    }

    fun observeLiveCheersForVideo(videoId: String): Flow<Result<List<FirestoreLiveCheer>>> {
        val cleanVideoId = sanitizeId(videoId)
        val path = VizmoFirestoreCollections.LIVE_CHEERS
        return db.collection(VizmoFirestoreCollections.LIVE_CHEERS)
            .whereEqualTo("videoId", cleanVideoId)
            .limit(50)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreLiveCheer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun sendLiveCheer(cheer: FirestoreLiveCheer): Result<Unit> {
        val cleanSenderUid = cheer.senderUserId.trim()
        if (cleanSenderUid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user required to send a Live Cheer"))
        }
        val cleanCheerId = sanitizeId(cheer.cheerId.ifBlank { "cheer_${UUID.randomUUID()}" })
        val cleanVideoId = sanitizeId(cheer.videoId)
        val cleanCreatorId = sanitizeId(cheer.creatorId)
        val path = "${VizmoFirestoreCollections.LIVE_CHEERS}/$cleanCheerId"
        val normalized = cheer.copy(
            cheerId = cleanCheerId,
            videoId = cleanVideoId,
            creatorId = cleanCreatorId,
            senderUserId = cleanSenderUid
        )
        return try {
            db.collection(VizmoFirestoreCollections.LIVE_CHEERS)
                .document(cleanCheerId)
                .set(normalized.toCreateMap())
                .await()
            if (normalized.creatorShareUsd > 0.0 && cleanCreatorId.isNotBlank() && !cleanCreatorId.startsWith("ch_") && cleanCreatorId != "guest_creator") {
                creditCreatorWalletSplit(
                    creatorId = cleanCreatorId,
                    creatorShareUsd = normalized.creatorShareUsd,
                    sourceType = "live_cheer"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserChannelMemberships(uid: String): Flow<Result<List<FirestoreChannelMembership>>> {
        val cleanUid = uid.trim()
        val path = VizmoFirestoreCollections.CHANNEL_MEMBERSHIPS
        return db.collection(VizmoFirestoreCollections.CHANNEL_MEMBERSHIPS)
            .whereEqualTo("memberUserId", cleanUid)
            .limit(100)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(
                        FirestoreChannelMembership::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun upsertChannelMembership(membership: FirestoreChannelMembership): Result<Unit> {
        val cleanMemberUid = membership.memberUserId.trim()
        if (cleanMemberUid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user required for channel membership"))
        }
        val cleanCreatorId = sanitizeId(membership.creatorId)
        val membershipId = sanitizeId(
            membership.membershipId.ifBlank { "${cleanCreatorId}_${cleanMemberUid}" }
        )
        val path = "${VizmoFirestoreCollections.CHANNEL_MEMBERSHIPS}/$membershipId"
        val normalized = membership.copy(
            membershipId = membershipId,
            creatorId = cleanCreatorId,
            memberUserId = cleanMemberUid,
            status = "ACTIVE"
        )
        return try {
            val docRef = db.collection(VizmoFirestoreCollections.CHANNEL_MEMBERSHIPS).document(membershipId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(normalized.toUpdateMap()).await()
            } else {
                docRef.set(normalized.toCreateMap()).await()
            }
            if (normalized.creatorShareUsd > 0.0 && cleanCreatorId.isNotBlank() && !cleanCreatorId.startsWith("ch_") && cleanCreatorId != "guest_creator") {
                creditCreatorWalletSplit(
                    creatorId = cleanCreatorId,
                    creatorShareUsd = normalized.creatorShareUsd,
                    sourceType = "channel_membership"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelChannelMembership(creatorId: String, memberUid: String): Result<Unit> {
        val cleanMemberUid = memberUid.trim()
        if (cleanMemberUid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user required to cancel membership"))
        }
        val cleanCreatorId = sanitizeId(creatorId)
        val membershipId = sanitizeId("${cleanCreatorId}_${cleanMemberUid}")
        val path = "${VizmoFirestoreCollections.CHANNEL_MEMBERSHIPS}/$membershipId"
        return try {
            val docRef = db.collection(VizmoFirestoreCollections.CHANNEL_MEMBERSHIPS).document(membershipId)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "status" to "CANCELLED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePlatformFundingBankConfig(): Flow<Result<PlatformFundingBankConfig>> {
        val path = "${VizmoFirestoreCollections.PLATFORM_SETTINGS}/${VizmoFirestoreCollections.PLATFORM_FUNDING_BANK_DOC_ID}"
        return db.collection(VizmoFirestoreCollections.PLATFORM_SETTINGS)
            .document(VizmoFirestoreCollections.PLATFORM_FUNDING_BANK_DOC_ID)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                Result.success(snapshot.toPlatformFundingBankConfig())
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, path)
                emit(Result.failure(error))
            }
    }

    suspend fun fetchPlatformFundingBankConfig(): Result<PlatformFundingBankConfig> {
        val primaryPath = "${VizmoFirestoreCollections.PLATFORM_SETTINGS}/${VizmoFirestoreCollections.PLATFORM_FUNDING_BANK_DOC_ID}"
        return try {
            val primarySnap = db.collection(VizmoFirestoreCollections.PLATFORM_SETTINGS)
                .document(VizmoFirestoreCollections.PLATFORM_FUNDING_BANK_DOC_ID)
                .get()
                .await()
            val primaryConfig = primarySnap.toPlatformFundingBankConfig()
            if (primaryConfig.isConfigured) {
                return Result.success(primaryConfig)
            }
            val fallbackSnap = runCatching {
                db.collection(VizmoFirestoreCollections.PLATFORM_SETTINGS)
                    .document("boost_funding")
                    .get()
                    .await()
            }.getOrNull()
            val fallbackConfig = fallbackSnap?.toPlatformFundingBankConfig()
            if (fallbackConfig != null && fallbackConfig.isConfigured) {
                Result.success(fallbackConfig)
            } else {
                Result.success(primaryConfig)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, primaryPath)
            Result.failure(e)
        }
    }

    fun observeUserBoostRequests(uid: String): Flow<Result<List<FirestoreBoostRequest>>> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(Result.success(emptyList()))
        }
        val path = VizmoFirestoreCollections.BOOST_REQUESTS
        return db.collection(VizmoFirestoreCollections.BOOST_REQUESTS)
            .whereEqualTo("userId", cleanUid)
            .limit(40)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    runCatching { doc.toObject(FirestoreBoostRequest::class.java) }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(list)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                emit(Result.failure(error))
            }
    }

    suspend fun activateBoostInstantly(
        request: FirestoreBoostRequest,
        isShort: Boolean
    ): Result<Long> {
        val cleanUid = request.userId.trim().ifBlank { request.uid.trim() }
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user required to activate boost"))
        }
        val requestId = sanitizeId(
            request.requestId.ifBlank { "boost_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        )
        val cleanVideoId = sanitizeId(request.videoId)
        val path = "${VizmoFirestoreCollections.BOOST_REQUESTS}/$requestId"
        val expiresAtMillis = System.currentTimeMillis() + request.durationHours.coerceIn(1, 720) * 3_600_000L
        val expiresAtTimestamp = Timestamp(Date(expiresAtMillis))
        val normalized = request.copy(
            requestId = requestId,
            videoId = cleanVideoId,
            userId = cleanUid,
            uid = cleanUid,
            creatorId = request.creatorId.ifBlank { cleanUid },
            status = "active",
            paymentStatus = "captured",
            boostExpiresAt = expiresAtTimestamp
        )
        return try {
            db.collection(VizmoFirestoreCollections.BOOST_REQUESTS)
                .document(requestId)
                .set(normalized.toCreateMap())
                .await()

            val boostUpdateFields = mapOf<String, Any>(
                "isBoosted" to true,
                "boostExpiresAt" to expiresAtTimestamp,
                "boostPackageId" to normalized.packageId,
                "boostPaymentId" to normalized.paymentId.ifBlank { requestId }.take(128),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching {
                db.collection(VizmoFirestoreCollections.VIDEOS)
                    .document(cleanVideoId)
                    .update(boostUpdateFields)
                    .await()
            }
            if (isShort) {
                runCatching {
                    db.collection(VizmoFirestoreCollections.SHORTS)
                        .document(cleanVideoId)
                        .update(boostUpdateFields)
                        .await()
                }
            }
            Result.success(expiresAtMillis)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /**
     * Automatically credits 70% of Live Cheer Gifts and Channel Memberships to the creator's
     * Firestore earnings balance (`creatorWallet`) across `creator_wallets`, `creator_earnings`,
     * and `users` so both Vizmo Main and Vizmo Master see live wallet totals immediately.
     */
    suspend fun creditCreatorWalletSplit(
        creatorId: String,
        creatorShareUsd: Double,
        sourceType: String
    ) {
        val cleanCreatorId = sanitizeId(creatorId)
        val safeDelta = MonetizationEngine.roundMicroUsd(creatorShareUsd.coerceIn(0.0, 36.0))
        val safeInrDelta = MonetizationEngine.usdToInr(safeDelta)
        if (cleanCreatorId.isBlank() || safeDelta <= 0.0) return

        // 1. Update or initialize standardized creator_wallets/{creatorId} (Stream B fanFundingBalance in INR + USD mirror)
        runCatching {
            val walletRef = db.collection(VizmoFirestoreCollections.CREATOR_WALLETS).document(cleanCreatorId)
            val cheerDelta = if (sourceType == "live_cheer") safeDelta else 0.0
            val memberDelta = if (sourceType == "channel_membership") safeDelta else 0.0
            val updates = mutableMapOf<String, Any>(
                "creatorWallet" to FieldValue.increment(safeDelta),
                "balanceUsd" to FieldValue.increment(safeDelta),
                "fanFundingBalance" to FieldValue.increment(safeInrDelta),
                "fanFundingBalanceUsd" to FieldValue.increment(safeDelta),
                "lifetimeEarningsUsd" to FieldValue.increment(safeDelta),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cheerDelta > 0.0) updates["liveCheerEarningsUsd"] = FieldValue.increment(cheerDelta)
            if (memberDelta > 0.0) updates["membershipEarningsUsd"] = FieldValue.increment(memberDelta)
            try {
                walletRef.update(updates).await()
            } catch (e: com.google.firebase.firestore.FirebaseFirestoreException) {
                if (e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.NOT_FOUND) {
                    walletRef.set(
                        mapOf(
                            "uid" to cleanCreatorId,
                            "creatorId" to cleanCreatorId,
                            "creatorWallet" to safeDelta,
                            "balanceUsd" to safeDelta,
                            "fanFundingBalance" to safeInrDelta,
                            "fanFundingBalanceUsd" to safeDelta,
                            "lifetimeEarningsUsd" to safeDelta,
                            "liveCheerEarningsUsd" to cheerDelta,
                            "membershipEarningsUsd" to memberDelta,
                            "totalPaidOutUsd" to 0.0,
                            "payoutThresholdUsd" to MonetizationEngine.PAYOUT_THRESHOLD_USD,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    throw e
                }
            }
        }.onFailure {
            Log.w("VizmoFirestore", "creator_wallets credit skipped for $cleanCreatorId: ${it.message}")
        }

        // 2. Credit creator_earnings/{creatorId} Stream B fanFundingBalance (INR) & USD totals
        runCatching {
            val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(cleanCreatorId)
            val updates = mutableMapOf<String, Any>(
                "creatorWallet" to FieldValue.increment(safeDelta),
                "balanceUsd" to FieldValue.increment(safeDelta),
                "fanFundingBalance" to FieldValue.increment(safeInrDelta),
                "fanFundingBalanceUsd" to FieldValue.increment(safeDelta),
                "lifetimeEarningsUsd" to FieldValue.increment(safeDelta),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (sourceType == "live_cheer") {
                updates["liveCheerEarningsUsd"] = FieldValue.increment(safeDelta)
            } else if (sourceType == "channel_membership") {
                updates["membershipEarningsUsd"] = FieldValue.increment(safeDelta)
            }
            earningsRef.update(updates).await()
        }.onFailure {
            Log.w("VizmoFirestore", "creator_earnings wallet credit skipped for $cleanCreatorId: ${it.message}")
        }

        // 3. Mirror into users/{creatorId} fanFundingBalance (INR), fanFundingBalanceUsd, creatorWallet & creatorBalanceUsd
        runCatching {
            db.collection(VizmoFirestoreCollections.USERS)
                .document(cleanCreatorId)
                .update(
                    mapOf(
                        "creatorWallet" to FieldValue.increment(safeDelta),
                        "creatorBalanceUsd" to FieldValue.increment(safeDelta),
                        "fanFundingBalance" to FieldValue.increment(safeInrDelta),
                        "fanFundingBalanceUsd" to FieldValue.increment(safeDelta),
                        "lifetimeCreatorEarningsUsd" to FieldValue.increment(safeDelta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }.onFailure {
            Log.w("VizmoFirestore", "users creatorWallet credit skipped for $cleanCreatorId: ${it.message}")
        }
    }

    /**
     * Records an auto-generated digital payment voucher (`payment_vouchers/{voucherId}`),
     * logs automated platform revenue (`platform_revenue/{revenueId}`) for Vizmo Master's live
     * revenue counters, and dispatches a real-time `admin_notifications` log.
     */
    suspend fun recordAutomatedPaymentVoucherAndRevenue(
        voucher: FirestorePaymentVoucher,
        revenue: FirestorePlatformRevenueEntry
    ): Result<Unit> {
        val cleanUid = voucher.uid.trim().ifBlank { voucher.payerUserId.trim() }
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user required to record payment voucher"))
        }
        val cleanVoucherId = sanitizeId(voucher.voucherId.ifBlank { "vch_${UUID.randomUUID().toString().replace("-", "").take(16)}" })
        val cleanRevenueId = sanitizeId(revenue.revenueId.ifBlank { "rev_${UUID.randomUUID().toString().replace("-", "").take(16)}" })
        val path = "${VizmoFirestoreCollections.PAYMENT_VOUCHERS}/$cleanVoucherId"
        return try {
            db.collection(VizmoFirestoreCollections.PAYMENT_VOUCHERS)
                .document(cleanVoucherId)
                .set(voucher.copy(voucherId = cleanVoucherId, uid = cleanUid, payerUserId = cleanUid).toCreateMap())
                .await()

            runCatching {
                db.collection(VizmoFirestoreCollections.PLATFORM_REVENUE)
                    .document(cleanRevenueId)
                    .set(revenue.copy(revenueId = cleanRevenueId, payerUid = cleanUid).toCreateMap())
                    .await()
            }.onFailure {
                handleFirestoreError(it as? Exception ?: Exception(it), OperationType.CREATE, "${VizmoFirestoreCollections.PLATFORM_REVENUE}/$cleanRevenueId")
            }

            logAdminNotification(
                type = "automated_payment",
                title = "Auto-Captured: ${voucher.itemTitle}",
                message = "${voucher.payerName} paid ${com.example.data.model.BoostPackageTier.formatInr(voucher.grossAmountInr)} (${MonetizationEngine.formatUsd(voucher.grossAmountUsd)}) via ${voucher.paymentMethod} · Platform: ${MonetizationEngine.formatUsd(voucher.platformCommissionUsd)} · Voucher ${voucher.voucherNumber}",
                uid = cleanUid,
                creatorName = voucher.creatorName,
                contentType = voucher.actionType,
                contentId = voucher.targetId.takeIf { it.isNotBlank() },
                requestId = cleanVoucherId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeUserPaymentVouchers(uid: String): Flow<Result<List<FirestorePaymentVoucher>>> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(Result.success(emptyList()))
        }
        val path = VizmoFirestoreCollections.PAYMENT_VOUCHERS
        return db.collection(VizmoFirestoreCollections.PAYMENT_VOUCHERS)
            .whereEqualTo("uid", cleanUid)
            .limit(40)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                val list = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FirestorePaymentVoucher::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(list)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                emit(Result.failure(error))
            }
    }

    data class CreatorStrikeOutcome(
        val strikeCount: Int,
        val monetizationEnabled: Boolean,
        val accountSuspended: Boolean,
        val suspensionReason: String?
    )

    suspend fun recordCreatorPolicyStrike(
        uid: String,
        violationCode: String,
        reason: String
    ): Result<CreatorStrikeOutcome> {
        val cleanUid = sanitizeId(uid)
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated creator required to record strike"))
        }
        val userPath = "${VizmoFirestoreCollections.USERS}/$cleanUid"
        val creatorPath = "${VizmoFirestoreCollections.CREATORS}/$cleanUid"
        val cleanReason = "[$violationCode] ${reason.trim()}".take(300)
        return try {
            val userRef = db.collection(VizmoFirestoreCollections.USERS).document(cleanUid)
            val creatorRef = db.collection(VizmoFirestoreCollections.CREATORS).document(cleanUid)
            val userSnap = userRef.get().await()
            val existingStrikes = (userSnap.getLong("strikeCount") ?: 0L).toInt().coerceIn(0, 10)
            val nextStrikeCount = (existingStrikes + 1).coerceIn(1, 10)
            val shouldSuspend = nextStrikeCount >= 3
            val suspensionReason = if (shouldSuspend) {
                "Account suspended and monetization disabled after reaching 3 policy/copyright strikes."
            } else {
                null
            }

            val updates = mutableMapOf<String, Any>(
                "strikeCount" to nextStrikeCount,
                "lastStrikeReason" to cleanReason,
                "monetizationEnabled" to !shouldSuspend,
                "accountSuspended" to shouldSuspend,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (shouldSuspend) {
                updates["shortsMonetized"] = false
                updates["longFormatMonetized"] = false
                updates["suspensionReason"] = suspensionReason!!
            }

            if (userSnap.exists()) {
                val userUpdates = updates.toMutableMap().apply {
                    if (shouldSuspend) put("monetizationStatus", "suspended")
                }
                userRef.update(userUpdates).await()
            }

            val creatorSnap = runCatching { creatorRef.get().await() }.getOrNull()
            if (creatorSnap != null && creatorSnap.exists()) {
                runCatching { creatorRef.update(updates).await() }
            }

            if (shouldSuspend) {
                val earningsRef = db.collection(VizmoFirestoreCollections.CREATOR_EARNINGS).document(cleanUid)
                val earningsSnap = runCatching { earningsRef.get().await() }.getOrNull()
                if (earningsSnap != null && earningsSnap.exists()) {
                    runCatching {
                        earningsRef.update(
                            mapOf(
                                "shortsMonetized" to false,
                                "longFormatMonetized" to false,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }

            // Write permanent strike record & safety report with valid Firestore Timestamps + admin alert
            val creatorDisplayName = userSnap.getString("displayName")
                ?.takeIf { it.isNotBlank() } ?: "Vizmo Creator"
            val suffix = "${System.currentTimeMillis()}_${UUID.randomUUID().toString().replace("-", "").take(6)}"
            val strikeId = sanitizeId("strike_$suffix")
            val reportId = sanitizeId("safety_$suffix")
            val deadlineTimestamp = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))

            val strikeDoc = FirestoreStrikeRecord(
                strikeId = strikeId,
                uid = cleanUid,
                userId = cleanUid,
                creatorName = creatorDisplayName,
                contentId = "strike_${nextStrikeCount}_$cleanUid",
                contentType = "account",
                contentTitle = "Policy Strike #$nextStrikeCount",
                violationCategory = violationCode.uppercase(),
                reason = cleanReason,
                status = if (shouldSuspend) "account_suspended" else "active",
                strikeLocked = true,
                strikeNumber = nextStrikeCount,
                correctionDeadlineAt = deadlineTimestamp
            )
            runCatching {
                db.collection(VizmoFirestoreCollections.STRIKES).document(strikeId)
                    .set(strikeDoc.toCreateMap())
                    .await()
            }.onFailure { handleFirestoreError(it, OperationType.CREATE, "${VizmoFirestoreCollections.STRIKES}/$strikeId") }

            val safetyReport = FirestoreSafetyReport(
                reportId = reportId,
                uid = cleanUid,
                userId = cleanUid,
                creatorName = creatorDisplayName,
                contentId = "strike_${nextStrikeCount}_$cleanUid",
                contentType = "account",
                contentTitle = "Policy Strike #$nextStrikeCount",
                violationCategory = violationCode.uppercase(),
                severity = if (shouldSuspend) "CRITICAL" else "HIGH",
                reason = cleanReason,
                status = "strike_applied",
                correctionDeadlineAt = deadlineTimestamp
            )
            runCatching {
                db.collection(VizmoFirestoreCollections.SAFETY_REPORTS).document(reportId)
                    .set(safetyReport.toCreateMap())
                    .await()
            }.onFailure { handleFirestoreError(it, OperationType.CREATE, "${VizmoFirestoreCollections.SAFETY_REPORTS}/$reportId") }

            logAdminNotification(
                type = "ai_strike",
                title = "Strike #$nextStrikeCount Applied (${violationCode.uppercase()})",
                message = "$creatorDisplayName received Strike #$nextStrikeCount: $cleanReason",
                uid = cleanUid,
                creatorName = creatorDisplayName,
                strikeId = strikeId,
                reportId = reportId
            )

            Result.success(
                CreatorStrikeOutcome(
                    strikeCount = nextStrikeCount,
                    monetizationEnabled = !shouldSuspend,
                    accountSuspended = shouldSuspend,
                    suspensionReason = suspensionReason
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$userPath | $creatorPath")
            Result.failure(e)
        }
    }

    suspend fun logFlaggedComment(flagged: FirestoreFlaggedComment): Result<String> {
        val cleanUid = flagged.authorUserId.trim()
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user required to log flagged comment"))
        }
        val flagId = sanitizeId(
            flagged.flagId.ifBlank { "flag_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        )
        val path = "${VizmoFirestoreCollections.FLAGGED_COMMENTS}/$flagId"
        val normalized = flagged.copy(
            flagId = flagId,
            authorUserId = cleanUid,
            status = "BLOCKED"
        )
        return try {
            db.collection(VizmoFirestoreCollections.FLAGGED_COMMENTS)
                .document(flagId)
                .set(normalized.toCreateMap())
                .await()

            val reportId = sanitizeId("safety_cmt_$flagId")
            val deadlineMillis = normalized.resolvedWarningExpiresAtMillis().takeIf { it > 0L }
                ?: (System.currentTimeMillis() + 24L * 60L * 60L * 1000L)
            val safetyReport = FirestoreSafetyReport(
                reportId = reportId,
                uid = cleanUid,
                userId = cleanUid,
                creatorName = normalized.authorName,
                contentId = normalized.videoId,
                contentType = "comment",
                contentTitle = normalized.commentText.take(160),
                violationCategory = normalized.violationCategory,
                severity = normalized.severity,
                reason = normalized.reason,
                status = "blocked",
                correctionDeadlineAt = Timestamp(Date(deadlineMillis))
            )
            runCatching {
                db.collection(VizmoFirestoreCollections.SAFETY_REPORTS)
                    .document(reportId)
                    .set(safetyReport.toCreateMap())
                    .await()
            }.onFailure { handleFirestoreError(it, OperationType.CREATE, "${VizmoFirestoreCollections.SAFETY_REPORTS}/$reportId") }

            logAdminNotification(
                type = "ai_strike",
                title = "AI Safety Blocked Comment (${normalized.violationCategory})",
                message = "${normalized.authorName}: ${normalized.reason.take(200)}",
                uid = cleanUid,
                creatorName = normalized.authorName,
                contentType = "comment",
                contentId = normalized.videoId,
                reportId = reportId
            )

            Result.success(flagId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFlaggedCommentUserAction(
        flagId: String,
        userActionStatus: String
    ): Result<Unit> {
        val cleanId = sanitizeId(flagId)
        if (cleanId.isBlank()) return Result.failure(IllegalArgumentException("Invalid flagId"))
        val safeAction = when (userActionStatus.trim().uppercase()) {
            "EDITED_RESUBMITTED", "DISCARDED", "STRIKE_APPLIED" -> userActionStatus.trim().uppercase()
            else -> "WARNING_ISSUED"
        }
        val path = "${VizmoFirestoreCollections.FLAGGED_COMMENTS}/$cleanId"
        return try {
            db.collection(VizmoFirestoreCollections.FLAGGED_COMMENTS)
                .document(cleanId)
                .update(
                    mapOf(
                        "userActionStatus" to safeAction,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeIncomingBrandCollabs(creatorUid: String): Flow<Result<List<FirestoreBrandCollab>>> {
        val cleanUid = creatorUid.trim()
        if (cleanUid.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(Result.success(emptyList()))
        }
        val path = "${VizmoFirestoreCollections.BRAND_COLLABS}?creatorId=$cleanUid"
        return db.collection(VizmoFirestoreCollections.BRAND_COLLABS)
            .whereEqualTo("creatorId", cleanUid)
            .limit(50)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(FirestoreBrandCollab::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                emit(Result.failure(error))
            }
    }

    fun observeSentBrandCollabs(senderUid: String): Flow<Result<List<FirestoreBrandCollab>>> {
        val cleanUid = senderUid.trim()
        if (cleanUid.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(Result.success(emptyList()))
        }
        val path = "${VizmoFirestoreCollections.BRAND_COLLABS}?senderUserId=$cleanUid"
        return db.collection(VizmoFirestoreCollections.BRAND_COLLABS)
            .whereEqualTo("senderUserId", cleanUid)
            .limit(50)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(FirestoreBrandCollab::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.copy(id = doc.id)
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                emit(Result.failure(error))
            }
    }

    suspend fun submitBrandCollabRequest(request: FirestoreBrandCollab): Result<Unit> {
        val cleanSenderUid = request.senderUserId.trim()
        val cleanCreatorId = request.creatorId.trim()
        if (cleanSenderUid.isBlank() || cleanCreatorId.isBlank()) {
            return Result.failure(IllegalStateException("Authenticated user and target creator required."))
        }
        val collabId = sanitizeId(
            request.collabId.ifBlank { "collab_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        )
        val path = "${VizmoFirestoreCollections.BRAND_COLLABS}/$collabId"
        val normalized = request.copy(
            collabId = collabId,
            creatorId = cleanCreatorId,
            senderUserId = cleanSenderUid,
            status = "PENDING"
        )
        return try {
            db.collection(VizmoFirestoreCollections.BRAND_COLLABS)
                .document(collabId)
                .set(normalized.toCreateMap())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun respondToBrandCollabRequest(
        collabId: String,
        accept: Boolean,
        responseNote: String? = null
    ): Result<Unit> {
        val cleanId = sanitizeId(collabId)
        if (cleanId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid collaboration ID"))
        }
        val path = "${VizmoFirestoreCollections.BRAND_COLLABS}/$cleanId"
        val nextStatus = if (accept) "ACCEPTED" else "DECLINED"
        val updates = mutableMapOf<String, Any>(
            "status" to nextStatus,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        val cleanNote = responseNote?.trim()?.take(400)?.takeIf { it.isNotBlank() }
        if (cleanNote != null) {
            updates["creatorResponseNote"] = cleanNote
        }
        return try {
            db.collection(VizmoFirestoreCollections.BRAND_COLLABS)
                .document(cleanId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // -------------------------------------------------------------------------
    // Creator Community Photo & Text Posts (`community_posts/{postId}`)
    // -------------------------------------------------------------------------

    fun observePublicPosts(limitCount: Long = 40L): Flow<Result<List<FirestorePhotoPost>>> {
        val path = VizmoFirestoreCollections.COMMUNITY_POSTS
        return db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS)
            .whereEqualTo("status", "public")
            .limit(limitCount.coerceIn(1L, 50L))
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FirestorePhotoPost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }
                    .filter { it.status.equals("public", ignoreCase = true) && !it.moderationStatus.equals("FLAGGED", ignoreCase = true) }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    fun observeCreatorPosts(uid: String): Flow<Result<List<FirestorePhotoPost>>> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            return flowOf(Result.success(emptyList()))
        }
        val path = "${VizmoFirestoreCollections.COMMUNITY_POSTS}?creatorId=$cleanUid"
        return db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS)
            .whereEqualTo("creatorId", cleanUid)
            .limit(40)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FirestorePhotoPost::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun createPhotoPost(
        postId: String,
        record: FirestorePhotoPost
    ): Result<Unit> {
        val cleanId = sanitizeId(postId)
        val path = "${VizmoFirestoreCollections.COMMUNITY_POSTS}/$cleanId"
        val normalized = record.copy(postId = cleanId)
        val payload = normalized.toCreateMap()
        return try {
            db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS)
                .document(cleanId)
                .set(payload)
                .await()
            // Also sync standardized posts/{postId} collection for Vizmo Master
            runCatching {
                db.collection(VizmoFirestoreCollections.POSTS)
                    .document(cleanId)
                    .set(payload)
                    .await()
            }.onFailure { handleFirestoreError(it, OperationType.CREATE, "${VizmoFirestoreCollections.POSTS}/$cleanId") }

            val postTitle = normalized.resolvedText().take(160).ifBlank {
                if (normalized.imageUrl.isNotBlank()) "Community Photo Post" else "Community Update"
            }
            logAdminNotification(
                type = "new_upload",
                title = postTitle,
                message = "${normalized.resolvedAuthorName()} published a new community post.",
                uid = normalized.userId.ifBlank { normalized.creatorId },
                creatorName = normalized.resolvedAuthorName(),
                contentType = "post",
                contentId = cleanId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePhotoPost(
        postId: String,
        imageUrl: String? = null,
        storagePath: String? = null
    ): Result<Unit> {
        val cleanId = sanitizeId(postId)
        val path = "${VizmoFirestoreCollections.COMMUNITY_POSTS}/$cleanId"
        return try {
            db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS)
                .document(cleanId)
                .delete()
                .await()
            runCatching {
                db.collection(VizmoFirestoreCollections.POSTS)
                    .document(cleanId)
                    .delete()
                    .await()
            }
            runCatching {
                PhotoPostStorageUploader.deletePhotoPostStorageAssetIfPresent(
                    context = appContext,
                    imageUrl = imageUrl,
                    storagePath = storagePath
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePhotoPostLike(
        postId: String,
        liked: Boolean
    ): Result<Unit> {
        val cleanId = sanitizeId(postId)
        val path = "${VizmoFirestoreCollections.COMMUNITY_POSTS}/$cleanId"
        val postRef = db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS).document(cleanId)
        return try {
            db.runTransaction { transaction ->
                val snap = transaction.get(postRef)
                if (!snap.exists()) return@runTransaction null
                val currentLikes = (snap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                val nextLikes = if (liked) currentLikes + 1L else (currentLikes - 1L).coerceAtLeast(0L)
                if (nextLikes != currentLikes) {
                    transaction.update(
                        postRef,
                        mapOf(
                            "likesCount" to nextLikes,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observePostComments(postId: String): Flow<Result<List<FirestorePostComment>>> {
        val cleanId = sanitizeId(postId)
        val path = "${VizmoFirestoreCollections.COMMUNITY_POSTS}/$cleanId/${VizmoFirestoreCollections.POST_COMMENTS_SUBCOLLECTION}"
        return db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS)
            .document(cleanId)
            .collection(VizmoFirestoreCollections.POST_COMMENTS_SUBCOLLECTION)
            .limit(100)
            .snapshots(MetadataChanges.INCLUDE)
            .map { snapshot ->
                val items = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FirestorePostComment::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )?.copy(id = doc.id)
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(items)
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.LIST, path)
                emit(Result.failure(exception))
            }
    }

    suspend fun addPostComment(
        postId: String,
        comment: FirestorePostComment
    ): Result<Unit> {
        val cleanPostId = sanitizeId(postId)
        val cleanCommentId = sanitizeId(
            comment.commentId.ifBlank { "pcmt_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        )
        val path = "${VizmoFirestoreCollections.COMMUNITY_POSTS}/$cleanPostId/${VizmoFirestoreCollections.POST_COMMENTS_SUBCOLLECTION}/$cleanCommentId"
        return try {
            val postRef = db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS).document(cleanPostId)
            val commentRef = postRef
                .collection(VizmoFirestoreCollections.POST_COMMENTS_SUBCOLLECTION)
                .document(cleanCommentId)
            val normalized = comment.copy(
                commentId = cleanCommentId,
                postId = cleanPostId
            )
            commentRef.set(normalized.toCreateMap()).await()
            runCatching {
                db.runTransaction { transaction ->
                    val snap = transaction.get(postRef)
                    if (!snap.exists()) return@runTransaction null
                    val currentCount = (snap.getLong("commentsCount") ?: 0L).coerceAtLeast(0L)
                    transaction.update(
                        postRef,
                        mapOf(
                            "commentsCount" to currentCount + 1L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    null
                }.await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePostCommentLike(
        postId: String,
        commentId: String,
        liked: Boolean
    ): Result<Unit> {
        val cleanPostId = sanitizeId(postId)
        val cleanCommentId = sanitizeId(commentId)
        val path = "${VizmoFirestoreCollections.COMMUNITY_POSTS}/$cleanPostId/${VizmoFirestoreCollections.POST_COMMENTS_SUBCOLLECTION}/$cleanCommentId"
        val commentRef = db.collection(VizmoFirestoreCollections.COMMUNITY_POSTS)
            .document(cleanPostId)
            .collection(VizmoFirestoreCollections.POST_COMMENTS_SUBCOLLECTION)
            .document(cleanCommentId)
        return try {
            db.runTransaction { transaction ->
                val snap = transaction.get(commentRef)
                if (!snap.exists()) return@runTransaction null
                val currentLikes = (snap.getLong("likesCount") ?: 0L).coerceAtLeast(0L)
                val nextLikes = if (liked) currentLikes + 1L else (currentLikes - 1L).coerceAtLeast(0L)
                if (nextLikes != currentLikes) {
                    transaction.update(
                        commentRef,
                        mapOf(
                            "likesCount" to nextLikes,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                null
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeUserSupportTickets(uid: String): Flow<Result<List<FirestoreSupportTicket>>> {
        val cleanUid = uid.trim()
        if (cleanUid.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(Result.success(emptyList()))
        }
        val path = VizmoFirestoreCollections.SUPPORT_TICKETS
        return db.collection(VizmoFirestoreCollections.SUPPORT_TICKETS)
            .whereEqualTo("userId", cleanUid)
            .limit(50)
            .snapshots(MetadataChanges.EXCLUDE)
            .map { snapshot ->
                val tickets = snapshot.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(
                            FirestoreSupportTicket::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                Result.success(tickets)
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, path)
                emit(Result.failure(error))
            }
    }

    suspend fun createSupportTicket(ticket: FirestoreSupportTicket): Result<Unit> {
        val cleanUid = ticket.userId.trim().ifBlank { ticket.uid.trim() }
        if (cleanUid.isBlank()) {
            return Result.failure(IllegalStateException("Sign in to submit a support ticket"))
        }
        val cleanTicketId = sanitizeId(
            ticket.ticketId.ifBlank { "ticket_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
        )
        val path = "${VizmoFirestoreCollections.SUPPORT_TICKETS}/$cleanTicketId"
        val normalized = ticket.copy(
            ticketId = cleanTicketId,
            uid = cleanUid,
            userId = cleanUid,
            status = com.example.data.model.SupportTicketStatus.OPEN.firestoreValue,
            adminReply = "",
            replies = emptyList()
        )
        return try {
            db.collection(VizmoFirestoreCollections.SUPPORT_TICKETS)
                .document(cleanTicketId)
                .set(normalized.toCreateMap())
                .await()
            logAdminNotification(
                type = "support_ticket",
                title = "New Support Ticket: ${normalized.category}",
                message = "${normalized.userName.ifBlank { "Vizmo User" }}: ${normalized.description.take(200)}",
                uid = cleanUid,
                creatorName = normalized.userName.ifBlank { "Vizmo User" },
                ticketId = cleanTicketId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun DocumentSnapshot.toPlatformFundingBankConfig(): PlatformFundingBankConfig {
        if (!exists()) {
            return PlatformFundingBankConfig(isLoadedFromCloud = true)
        }
        fun firstString(vararg keys: String): String {
            for (k in keys) {
                val value = getString(k)?.trim()
                if (!value.isNullOrBlank()) return value
            }
            return ""
        }
        return PlatformFundingBankConfig(
            accountHolderName = firstString("accountHolderName", "beneficiaryName", "accountName", "holderName"),
            bankName = firstString("bankName", "bank"),
            accountNumber = firstString("accountNumber", "bankAccountNumber", "accountNo", "acNumber"),
            ifscCode = firstString("ifscCode", "ifsc", "bankIfsc").uppercase(),
            branchName = firstString("branchName", "branch"),
            upiId = firstString("upiId", "upi", "vpa"),
            paymentInstructions = firstString("paymentInstructions", "instructions", "notes"),
            isActive = getBoolean("isActive") ?: true,
            isLoadedFromCloud = true
        )
    }

    /**
     * Real-time Firestore listener (`onSnapshot`) on `app_config/live_release` for
     * Play-Policy-compliant Over-The-Air (OTA) version, feature-flag, and config updates.
     */
    fun observeLiveAppRelease(): Flow<Result<VizmoLiveReleaseConfig>> {
        val path = "app_config/${VizmoLiveReleaseConfig.LIVE_RELEASE_DOC_ID}"
        return db.collection("app_config")
            .document(VizmoLiveReleaseConfig.LIVE_RELEASE_DOC_ID)
            .snapshots(MetadataChanges.INCLUDE)
            .map { doc ->
                if (!doc.exists()) {
                    Result.success(VizmoLiveReleaseConfig(isLoadedFromCloud = true))
                } else {
                    val rawFlags = doc.get("featureFlags") as? Map<*, *>
                    val parsedFlags = LinkedHashMap<String, Boolean>()
                    rawFlags?.forEach { (k, v) ->
                        val key = k?.toString()?.trim().orEmpty()
                        if (key.isNotBlank() && v is Boolean) {
                            parsedFlags[key] = v
                        }
                    }
                    val updatedTs = doc.getTimestamp("updatedAt")?.toDate()?.time
                        ?: doc.getLong("updatedAtMillis")
                        ?: 0L
                    Result.success(
                        VizmoLiveReleaseConfig(
                            bundleVersion = doc.getString("bundleVersion")?.trim()
                                ?.takeIf { it.isNotBlank() }
                                ?: VizmoLiveReleaseConfig.DEFAULT_BUNDLE_VERSION,
                            releaseTag = doc.getString("releaseTag")?.trim()
                                ?.takeIf { it.isNotBlank() } ?: "live",
                            releaseNotes = doc.getString("releaseNotes")?.trim().orEmpty().take(300),
                            announcementBanner = doc.getString("announcementBanner")?.trim().orEmpty().take(240),
                            webBundleUrl = doc.getString("webBundleUrl")?.trim().orEmpty().take(512),
                            forceRefreshToken = doc.getLong("forceRefreshToken") ?: 0L,
                            featureFlags = parsedFlags,
                            updatedAtMillis = updatedTs,
                            isLoadedFromCloud = true
                        )
                    )
                }
            }
            .catch { exception ->
                if (exception is CancellationException) throw exception
                handleFirestoreError(exception, OperationType.GET, path)
                emit(Result.failure(exception))
            }
    }

    /**
     * Master Admin only: publishes a new live OTA release version / announcement / feature flag
     * configuration to `app_config/live_release` so installed Vizmo apps auto-sync immediately.
     */
    suspend fun publishLiveAppRelease(
        bundleVersion: String,
        releaseNotes: String,
        announcementBanner: String,
        webBundleUrl: String,
        publishedByEmail: String
    ): Result<Unit> {
        val cleanVersion = bundleVersion.trim().take(32)
        if (cleanVersion.isBlank()) {
            return Result.failure(IllegalArgumentException("Release version cannot be empty"))
        }
        val cleanWebUrl = webBundleUrl.trim().take(512).let { url ->
            if (url.isBlank() || VizmoLiveUpdateChecker.isSafeManifestUrl(url)) url else ""
        }
        val path = "app_config/${VizmoLiveReleaseConfig.LIVE_RELEASE_DOC_ID}"
        return try {
            val nowMs = System.currentTimeMillis()
            val payload = mapOf(
                "bundleVersion" to cleanVersion,
                "releaseTag" to "live",
                "releaseNotes" to releaseNotes.trim().take(300),
                "announcementBanner" to announcementBanner.trim().take(240),
                "webBundleUrl" to cleanWebUrl,
                "forceRefreshToken" to nowMs,
                "updatedBy" to publishedByEmail.trim().take(120),
                "updatedAtMillis" to nowMs,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("app_config")
                .document(VizmoLiveReleaseConfig.LIVE_RELEASE_DOC_ID)
                .set(payload, com.google.firebase.firestore.SetOptions.merge())
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private fun sanitizeId(rawId: String): String {
        return rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .take(128)
            .ifBlank { "default_id" }
    }

    companion object {
        private val firestoreSettingsConfigured = AtomicBoolean(false)
    }
}
