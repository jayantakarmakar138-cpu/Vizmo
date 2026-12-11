package com.example

import android.app.Application
import android.util.Log
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.ads.VizmoAdConfig
import com.example.analytics.VizmoAnalyticsManager
import com.example.data.VizmoMediaCdnManager
import com.example.notifications.VizmoNotificationHelper
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Application entry point that ensures FirebaseApp is available safely on process start,
 * configures aggressive Firestore + Coil disk caching to drastically reduce cloud bandwidth
 * and read costs at scale, then initializes Analytics, Notification channels, and AdMob off
 * the main thread so Vizmo renders its first UI frame immediately without cold-start crashes.
 */
class VizmoApplication : Application(), ImageLoaderFactory {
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

        // Configure 100MB Firestore persistent disk cache so repeat feed/channel/profile views
        // serve from local storage instead of billing repeated Firestore document reads.
        runCatching {
            val firestore = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
            val cacheSettings = PersistentCacheSettings.newBuilder()
                .setSizeBytes(FIRESTORE_DISK_CACHE_BYTES)
                .build()
            firestore.firestoreSettings = FirebaseFirestoreSettings.Builder()
                .setLocalCacheSettings(cacheSettings)
                .build()
        }.onFailure { error ->
            Log.d(TAG, "Firestore cache settings already initialized or skipped: ${error.message}")
        }

        appInitScope.launch {
            Log.i(TAG, "Vizmo Media Delivery Stack: ${VizmoMediaCdnManager.activeDeliverySummary()}")
            runCatching { VizmoAnalyticsManager.ensureInitialized(appContext) }
                .onFailure { Log.w(TAG, "Analytics init skipped: ${it.message}") }
            runCatching { VizmoNotificationHelper.ensureNotificationChannel(appContext) }
                .onFailure { Log.w(TAG, "Notification channel init skipped: ${it.message}") }
            runCatching { VizmoAdConfig.ensureInitialized(appContext) }
                .onFailure { Log.w(TAG, "AdMob init skipped: ${it.message}") }
        }
    }

    /**
     * Global Coil ImageLoader with 150MB disk cache + 25% memory cache so thumbnails, avatars,
     * and community photos are cached on-device and never re-fetched on repeat scrolling.
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("vizmo_image_cache"))
                    .maxSizeBytes(COIL_DISK_CACHE_BYTES)
                    .build()
            }
            .respectCacheHeaders(false)
            .crossfade(true)
            .build()
    }

    companion object {
        private const val TAG = "VizmoApplication"
        private const val FIRESTORE_DISK_CACHE_BYTES = 100L * 1024L * 1024L // 100 MB
        private const val COIL_DISK_CACHE_BYTES = 150L * 1024L * 1024L // 150 MB
    }
}
