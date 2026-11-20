package com.example.analytics

import android.content.Context
import android.os.Bundle
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.analytics
import com.google.firebase.analytics.logEvent
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Centralized Firebase initialization and Firebase Analytics telemetry helper for Vizmo.
 * Uses Firebase BoM 34.x top-level Kotlin APIs (no deprecated -ktx artifacts) and guards
 * against uninitialized or headless test environments so crashes never occur.
 */
object VizmoAnalyticsManager {
    private const val TAG = "VizmoAnalytics"
    private val initialized = AtomicBoolean(false)

    @Volatile
    private var firebaseAnalytics: FirebaseAnalytics? = null

    /**
     * Ensures [FirebaseApp] is initialized from google-services.json and activates
     * [FirebaseAnalytics] event collection once per application process.
     */
    fun ensureInitialized(context: Context): Boolean {
        val appContext = context.applicationContext ?: context
        val app = runCatching {
            FirebaseApp.getApps(appContext).firstOrNull() ?: FirebaseApp.initializeApp(appContext)
        }.onFailure { error ->
            Log.w(TAG, "FirebaseApp initialization skipped: ${error.message}")
        }.getOrNull() ?: return false

        if (initialized.compareAndSet(false, true)) {
            runCatching {
                val analyticsInstance = Firebase.analytics
                analyticsInstance.setAnalyticsCollectionEnabled(true)
                firebaseAnalytics = analyticsInstance
                analyticsInstance.logEvent(FirebaseAnalytics.Event.APP_OPEN) {
                    param("vizmo_project_id", app.options.projectId.orEmpty().take(100))
                }
                Log.d(
                    TAG,
                    "Firebase & Analytics initialized (project=${app.options.projectId}, appId=${app.options.applicationId})"
                )
            }.onFailure { error ->
                initialized.set(false)
                Log.w(TAG, "FirebaseAnalytics setup skipped: ${error.message}")
            }
        }
        return firebaseAnalytics != null
    }

    fun setUserId(uid: String?) {
        runCatching {
            analyticsOrNull()?.setUserId(uid?.takeIf { it.isNotBlank() })
        }.onFailure { error ->
            Log.w(TAG, "Failed to set analytics userId: ${error.message}")
        }
    }

    fun logScreenView(screenName: String, screenClass: String = "MainActivity") {
        runCatching {
            analyticsOrNull()?.logEvent(FirebaseAnalytics.Event.SCREEN_VIEW) {
                param(FirebaseAnalytics.Param.SCREEN_NAME, screenName.take(100))
                param(FirebaseAnalytics.Param.SCREEN_CLASS, screenClass.take(100))
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to log screen_view ($screenName): ${error.message}")
        }
    }

    fun logVideoPlay(videoId: String, title: String, category: String, format: String) {
        runCatching {
            analyticsOrNull()?.logEvent("vizmo_video_play") {
                param(FirebaseAnalytics.Param.ITEM_ID, videoId.take(100))
                param(FirebaseAnalytics.Param.ITEM_NAME, title.take(100))
                param(FirebaseAnalytics.Param.ITEM_CATEGORY, category.take(100))
                param("video_format", format.take(40))
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to log vizmo_video_play: ${error.message}")
        }
    }

    fun logShortView(shortId: String, title: String, creatorName: String) {
        runCatching {
            analyticsOrNull()?.logEvent("vizmo_short_view") {
                param(FirebaseAnalytics.Param.ITEM_ID, shortId.take(100))
                param(FirebaseAnalytics.Param.ITEM_NAME, title.take(100))
                param("creator_name", creatorName.take(100))
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to log vizmo_short_view: ${error.message}")
        }
    }

    fun logSearch(query: String, category: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        runCatching {
            analyticsOrNull()?.logEvent(FirebaseAnalytics.Event.SEARCH) {
                param(FirebaseAnalytics.Param.SEARCH_TERM, trimmed.take(100))
                param("category_filter", category.take(60))
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to log search: ${error.message}")
        }
    }

    fun logAdImpression(adUnitId: String, adFormat: String, surface: String) {
        runCatching {
            val bundle = Bundle().apply {
                putString(FirebaseAnalytics.Param.AD_PLATFORM, "admob")
                putString(FirebaseAnalytics.Param.AD_SOURCE, "google_admob")
                putString(FirebaseAnalytics.Param.AD_FORMAT, adFormat.take(40))
                putString(FirebaseAnalytics.Param.AD_UNIT_NAME, adUnitId.take(100))
                putString("vizmo_ad_surface", surface.take(60))
            }
            analyticsOrNull()?.logEvent(FirebaseAnalytics.Event.AD_IMPRESSION, bundle)
        }.onFailure { error ->
            Log.w(TAG, "Failed to log ad_impression: ${error.message}")
        }
    }

    fun logAdLoadFailed(adUnitId: String, errorCode: Int, errorMessage: String) {
        runCatching {
            analyticsOrNull()?.logEvent("vizmo_ad_load_failed") {
                param("ad_unit_id", adUnitId.take(100))
                param("error_code", errorCode.toLong())
                param("error_message", errorMessage.take(100))
            }
        }.onFailure { error ->
            Log.w(TAG, "Failed to log vizmo_ad_load_failed: ${error.message}")
        }
    }

    private fun analyticsOrNull(): FirebaseAnalytics? {
        return firebaseAnalytics ?: runCatching { Firebase.analytics }.getOrNull()?.also {
            firebaseAnalytics = it
        }
    }
}
