package com.example

import android.app.Application
import android.util.Log
import com.example.ads.VizmoAdConfig
import com.example.analytics.VizmoAnalyticsManager
import com.example.notifications.VizmoNotificationHelper
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point that ensures FirebaseApp is available safely on process start,
 * then initializes Analytics, Notification channels, and Google Mobile Ads (AdMob) asynchronously
 * off the main thread so Vizmo renders its first UI frame immediately without cold-start crashes.
 */
class VizmoApplication : Application() {
    private val initExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Non-fatal startup initialization issue: ${throwable.message}", throwable)
    }
    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + initExceptionHandler)

    override fun onCreate() {
        super.onCreate()
        val appContext = applicationContext

        // Synchronously guarantee default FirebaseApp exists before MainActivity accesses Auth/Firestore
        runCatching {
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
        }.onFailure { error ->
            Log.w(TAG, "FirebaseApp bootstrap deferred: ${error.message}")
        }

        appInitScope.launch {
            runCatching { VizmoAnalyticsManager.ensureInitialized(appContext) }
                .onFailure { Log.w(TAG, "Analytics init skipped: ${it.message}") }
            runCatching { VizmoNotificationHelper.ensureNotificationChannel(appContext) }
                .onFailure { Log.w(TAG, "Notification channel init skipped: ${it.message}") }
            runCatching { VizmoAdConfig.ensureInitialized(appContext) }
                .onFailure { Log.w(TAG, "AdMob init skipped: ${it.message}") }
        }
    }

    companion object {
        private const val TAG = "VizmoApplication"
    }
}
