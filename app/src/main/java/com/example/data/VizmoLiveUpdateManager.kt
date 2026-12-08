package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/**
 * Play-Policy-compliant Over-The-Air (OTA) live release & feature configuration state.
 * Syncs purely declarative JSON/Firestore metadata, feature flags, UI notices, and
 * hosted web-manifest version markers—never downloads or executes .dex, .jar, or .so binaries.
 */
data class VizmoLiveReleaseConfig(
    val bundleVersion: String = DEFAULT_BUNDLE_VERSION,
    val releaseTag: String = "live",
    val releaseNotes: String = "",
    val announcementBanner: String = "",
    val webBundleUrl: String = "",
    val forceRefreshToken: Long = 0L,
    val featureFlags: Map<String, Boolean> = emptyMap(),
    val updatedAtMillis: Long = 0L,
    val isLoadedFromCloud: Boolean = false
) {
    companion object {
        const val DEFAULT_BUNDLE_VERSION = "1.0.0"
        const val LIVE_RELEASE_DOC_ID = "live_release"
    }
}

data class VizmoLiveUpdateUiState(
    val activeConfig: VizmoLiveReleaseConfig = VizmoLiveReleaseConfig(),
    val localAppliedVersion: String = VizmoLiveReleaseConfig.DEFAULT_BUNDLE_VERSION,
    val hasFreshLiveUpdate: Boolean = false,
    val isSyncing: Boolean = false,
    val lastSyncedAtMillis: Long = 0L,
    val statusMessage: String = ""
)

object VizmoLiveUpdateChecker {

    /**
     * Compares a remote OTA bundle/config version string against the locally applied version.
     * Supports dotted numeric versions (e.g. "1.2.4" > "1.2.3") and falls back to inequality
     * for non-empty custom release identifiers when a new server config is deployed.
     */
    fun isNewerVersion(remoteVersion: String, localVersion: String): Boolean {
        val cleanRemote = remoteVersion.trim().removePrefix("v").removePrefix("V")
        val cleanLocal = localVersion.trim().removePrefix("v").removePrefix("V")
        if (cleanRemote.isBlank()) return false
        if (cleanLocal.isBlank()) return true
        if (cleanRemote == cleanLocal) return false

        val remoteParts = cleanRemote.split(".")
        val localParts = cleanLocal.split(".")
        val maxLen = maxOf(remoteParts.size, localParts.size)
        var allNumeric = true
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrNull(i)?.toIntOrNull()
            val l = localParts.getOrNull(i)?.toIntOrNull()
            if (r == null || l == null) {
                allNumeric = false
                break
            }
            if (r != l) return r > l
        }
        return if (allNumeric) false else cleanRemote != cleanLocal
    }

    /**
     * Validates that an optional hosted web manifest URL uses HTTPS and a non-blank public host.
     */
    fun isSafeManifestUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank() || trimmed.length > 512) return false
        return runCatching {
            val uri = URI(trimmed)
            val scheme = uri.scheme?.lowercase().orEmpty()
            val host = uri.host?.lowercase().orEmpty()
            scheme == "https" &&
                host.isNotBlank() &&
                host != "localhost" &&
                host != "127.0.0.1" &&
                !host.startsWith("10.") &&
                !host.startsWith("192.168.")
        }.getOrDefault(false)
    }

    /**
     * Optional lightweight JSON version manifest check against a configured HTTPS web host
     * (e.g., `https://host/version.json`) with cache-busting query string so web/config updates
     * propagate immediately on launch without Play Store re-downloads.
     */
    suspend fun fetchRemoteManifestConfig(rawManifestUrl: String): Result<VizmoLiveReleaseConfig?> =
        withContext(Dispatchers.IO) {
            if (!isSafeManifestUrl(rawManifestUrl)) {
                return@withContext Result.success(null)
            }
            runCatching {
                val base = rawManifestUrl.trim().trimEnd('/')
                val targetUrl = if (base.endsWith(".json", ignoreCase = true)) {
                    "$base?ts=${System.currentTimeMillis()}"
                } else {
                    "$base/version.json?ts=${System.currentTimeMillis()}"
                }
                val conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4500
                    readTimeout = 4500
                    useCaches = false
                    setRequestProperty("Cache-Control", "no-cache, no-store, must-revalidate")
                    setRequestProperty("Pragma", "no-cache")
                    setRequestProperty("Accept", "application/json")
                }
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val body = conn.inputStream.bufferedReader().use { it.readText() }.take(16_384)
                    val json = JSONObject(body)
                    val version = json.optString("bundleVersion", "").trim()
                        .ifBlank { json.optString("version", "").trim() }
                    if (version.isBlank()) return@runCatching null
                    val flagsObj = json.optJSONObject("featureFlags")
                    val flags = LinkedHashMap<String, Boolean>()
                    if (flagsObj != null) {
                        val keys = flagsObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            flags[k] = flagsObj.optBoolean(k, false)
                        }
                    }
                    VizmoLiveReleaseConfig(
                        bundleVersion = version.take(32),
                        releaseTag = json.optString("releaseTag", "live").trim().take(24).ifBlank { "live" },
                        releaseNotes = json.optString("releaseNotes", "").trim().take(300),
                        announcementBanner = json.optString("announcementBanner", "").trim().take(240),
                        webBundleUrl = rawManifestUrl.trim(),
                        forceRefreshToken = json.optLong("forceRefreshToken", 0L),
                        featureFlags = flags,
                        updatedAtMillis = json.optLong("updatedAtMillis", System.currentTimeMillis()),
                        isLoadedFromCloud = true
                    )
                } finally {
                    conn.disconnect()
                }
            }
        }
}
