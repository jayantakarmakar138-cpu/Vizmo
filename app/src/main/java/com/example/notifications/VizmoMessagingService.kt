package com.example.notifications

import android.util.Log
import com.example.data.FirestoreUserNotification
import com.example.data.VizmoFirestoreRepository
import com.example.data.model.NotificationCategory
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.UUID

class VizmoMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) {
            Log.d(TAG, "FCM token refreshed while signed out; will sync after login")
            return
        }
        serviceScope.launch {
            runCatching {
                VizmoFirestoreRepository(applicationContext).registerFcmDeviceToken(
                    uid = uid,
                    token = token,
                    pushEnabled = true
                )
            }.onFailure { error ->
                Log.w(TAG, "FCM token sync deferred: ${error.message}")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        runCatching {
            val data = message.data
            val rawType = data["type"]?.uppercase() ?: "UPLOAD"
            val title = message.notification?.title
                ?: data["title"]
                ?: "Vizmo Update"
            val body = message.notification?.body
                ?: data["message"]
                ?: data["body"]
                ?: "New creator update on Vizmo"
            val videoId = data["videoId"]?.takeIf { it.isNotBlank() }
            val channelId = data["channelId"]?.takeIf { it.isNotBlank() }
            val actorName = data["actorName"]?.takeIf { it.isNotBlank() } ?: "Vizmo"
            val notifId = data["notificationId"]?.takeIf { it.isNotBlank() }
                ?: "fcm_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"

            val category = when (rawType) {
                "MILESTONE" -> NotificationCategory.MILESTONES
                "LIKE", "COMMENT", "SUBSCRIBER" -> NotificationCategory.ACTIVITY
                else -> NotificationCategory.UPLOADS
            }

            VizmoNotificationHelper.showSystemNotification(
                context = applicationContext,
                notificationId = notifId,
                title = title,
                body = body,
                category = category,
                videoId = videoId,
                channelId = channelId
            )

            val currentUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            if (!currentUid.isNullOrBlank()) {
                serviceScope.launch {
                    runCatching {
                        val repo = VizmoFirestoreRepository(applicationContext)
                        repo.createNotificationIfAbsent(
                            recipientUid = currentUid,
                            notification = FirestoreUserNotification(
                                notificationId = notifId,
                                recipientUserId = currentUid,
                                actorUserId = data["actorUserId"]?.takeIf { it.isNotBlank() } ?: currentUid,
                                actorName = actorName,
                                actorColorHex = 0xFFFF6600,
                                type = if (rawType in setOf("UPLOAD", "LIKE", "COMMENT", "SUBSCRIBER", "MILESTONE")) {
                                    rawType
                                } else {
                                    "UPLOAD"
                                },
                                title = title,
                                message = body,
                                videoId = videoId,
                                channelId = channelId,
                                unread = true
                            )
                        )
                    }.onFailure { error ->
                        Log.w(TAG, "FCM notification persistence skipped: ${error.message}")
                    }
                }
            }
        }.onFailure { error ->
            Log.w(TAG, "FCM message handling skipped: ${error.message}")
        }
    }

    companion object {
        private const val TAG = "VizmoMessagingService"
    }
}
