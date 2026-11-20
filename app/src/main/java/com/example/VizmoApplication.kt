package com.example

import android.app.Application
import com.example.ads.VizmoAdConfig
import com.example.analytics.VizmoAnalyticsManager
import com.example.notifications.VizmoNotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point that initializes Firebase (Auth, Firestore, Messaging, Analytics),
 * Notification channels, and Google Mobile Ads (AdMob) asynchronously off the main thread
 * so Vizmo renders its first UI frame immediately without cold-start jank.
 */
class VizmoApplication : Application() {
    private val appInitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val appContext = applicationContext
        appInitScope.launch {
            VizmoAnalyticsManager.ensureInitialized(appContext)
            VizmoNotificationHelper.ensureNotificationChannel(appContext)
            VizmoAdConfig.ensureInitialized(appContext)
        }
    }
}
