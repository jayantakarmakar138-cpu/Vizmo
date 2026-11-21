package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.VizmoFirestoreRepository
import com.example.data.model.NotificationCategory
import com.google.firebase.Firebase
import com.google.firebase.messaging.messaging
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

object VizmoNotificationHelper {
    const val CHANNEL_ID_ALERTS = "vizmo_alerts_channel"
    const val EXTRA_VIDEO_ID = "vizmo_extra_video_id"
    const val EXTRA_CHANNEL_ID = "vizmo_extra_channel_id"
    private const val TAG = "VizmoNotifications"

    fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                    ?: return
                val channel = NotificationChannel(
                    CHANNEL_ID_ALERTS,
                    "Vizmo Creator & Subscription Alerts",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Real-time alerts when creators you follow upload Videos or Shorts, plus creator likes, comments, and milestone alerts."
                    enableLights(true)
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }.onFailure { error ->
                Log.w(TAG, "Unable to create notification channel: ${error.message}")
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }.getOrDefault(false)
    }

    fun sanitizeTopicName(rawTopic: String): String {
        return rawTopic.replace(Regex("[^a-zA-Z0-9\\-_.~%]"), "_")
            .take(120)
            .ifBlank { "general" }
    }

    fun topicForCreatorUploads(creatorId: String): String {
        return "vizmo_creator_${sanitizeTopicName(creatorId)}"
    }

    fun topicForCreatorActivity(uid: String): String {
        return "vizmo_activity_${sanitizeTopicName(uid)}"
    }

    fun syncFcmSubscriptions(
        subscribedChannelIds: Set<String>,
        previousSubscribedChannelIds: Set<String>,
        ownCreatorUid: String?
    ) {
        val added = subscribedChannelIds - previousSubscribedChannelIds
        val removed = previousSubscribedChannelIds - subscribedChannelIds
        val messaging = runCatching { Firebase.messaging }.getOrNull() ?: return

        added.forEach { channelId ->
            val topic = topicForCreatorUploads(channelId)
            runCatching {
                messaging.subscribeToTopic(topic)
                    .addOnFailureListener { e ->
                        Log.d(TAG, "FCM topic subscribe deferred ($topic): ${e.message}")
                    }
            }.onFailure { e ->
                Log.d(TAG, "FCM topic subscribe skipped ($topic): ${e.message}")
            }
        }
        removed.forEach { channelId ->
            val topic = topicForCreatorUploads(channelId)
            runCatching {
                messaging.unsubscribeFromTopic(topic)
                    .addOnFailureListener { e ->
                        Log.d(TAG, "FCM topic unsubscribe deferred ($topic): ${e.message}")
                    }
            }.onFailure { e ->
                Log.d(TAG, "FCM topic unsubscribe skipped ($topic): ${e.message}")
            }
        }
        if (!ownCreatorUid.isNullOrBlank()) {
            val creatorTopic = topicForCreatorActivity(ownCreatorUid)
            runCatching {
                messaging.subscribeToTopic(creatorTopic)
                    .addOnFailureListener { e ->
                        Log.d(TAG, "FCM creator activity topic deferred ($creatorTopic): ${e.message}")
                    }
            }.onFailure { e ->
                Log.d(TAG, "FCM creator activity topic skipped ($creatorTopic): ${e.message}")
            }
        }
    }

    suspend fun syncDeviceTokenWithFirestore(
        uid: String,
        repository: VizmoFirestoreRepository
    ) {
        if (uid.isBlank()) return
        try {
            val token = Firebase.messaging.token.await()
            if (!token.isNullOrBlank()) {
                repository.registerFcmDeviceToken(uid = uid, token = token, pushEnabled = true)
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.d(TAG, "FCM token retrieval skipped/unavailable on device: ${t.message}")
        }
    }

    fun showSystemNotification(
        context: Context,
        notificationId: String,
        title: String,
        body: String,
        category: NotificationCategory,
        videoId: String? = null,
        channelId: String? = null
    ) {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!videoId.isNullOrBlank()) {
                putExtra(EXTRA_VIDEO_ID, videoId)
            }
            if (!channelId.isNullOrBlank()) {
                putExtra(EXTRA_CHANNEL_ID, channelId)
            }
        }
        val requestCode = abs(notificationId.hashCode())
        val pendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val categoryLabel = when (category) {
            NotificationCategory.UPLOADS -> "New Upload"
            NotificationCategory.ACTIVITY -> "Creator Activity"
            NotificationCategory.MILESTONES -> "Milestone Unlocked"
            NotificationCategory.ALL -> "Vizmo Alert"
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID_ALERTS)
            .setSmallIcon(R.drawable.ic_vizmo_notification)
            .setColor(0xFFFF6600.toInt())
            .setContentTitle(title)
            .setContentText(body.ifBlank { categoryLabel })
            .setStyle(NotificationCompat.BigTextStyle().bigText(body.ifBlank { title }))
            .setSubText(categoryLabel)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(requestCode, notification)
        } catch (se: SecurityException) {
            Log.w(TAG, "Missing notification permission when posting OS alert", se)
        }
    }
}
