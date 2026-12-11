package com.example.data

import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

enum class MediaDeliveryTier {
    BUNNY_CDN,
    CLOUDFLARE_STREAM,
    FIREBASE_STORAGE_FALLBACK
}

data class BunnyStreamUploadResult(
    val videoGuid: String,
    val hlsPlaylistUrl: String,
    val mp4FallbackUrl: String,
    val thumbnailUrl: String,
    val provider: MediaDeliveryTier = MediaDeliveryTier.BUNNY_CDN
)

data class BunnyStorageUploadResult(
    val publicCdnUrl: String,
    val remotePath: String,
    val provider: MediaDeliveryTier = MediaDeliveryTier.BUNNY_CDN
)

data class CloudflareLiveInputResult(
    val liveInputUid: String,
    val rtmpsIngestUrl: String,
    val streamKey: String,
    val hlsPlaybackUrl: String,
    val provider: MediaDeliveryTier = MediaDeliveryTier.CLOUDFLARE_STREAM
)

/**
 * Low-Cost Media Delivery & Live Streaming Manager for Vizmo (Hardened Zero-Client-Secret Edition).
 *
 * Security architecture:
 * - ZERO private third-party API keys (Bunny Stream/Storage keys, Cloudflare Stream tokens,
 *   or Razorpay secrets) are bundled in the Android APK or read via BuildConfig.
 * - All privileged media uploads, live-input creation, and CDN deletions are delegated to
 *   the authenticated HTTPS server-side backend endpoint (`VIZMO_MEDIA_BACKEND_URL`) using
 *   the signed-in user's short-lived Firebase ID token (`Authorization: Bearer <idToken>`).
 * - Whenever `VIZMO_MEDIA_BACKEND_URL` is not configured, operations cleanly return null/false
 *   and transparently fall back to Firebase Storage with zero errors.
 */
object VizmoMediaCdnManager {
    private const val TAG = "VizmoMediaCdnManager"
    private const val CONNECT_TIMEOUT_MS = 15_000
    private const val READ_TIMEOUT_MS = 60_000
    private const val MAX_IMAGE_UPLOAD_BYTES = 10L * 1024L * 1024L
    private const val MAX_VIDEO_UPLOAD_BYTES = 500L * 1024L * 1024L

    fun isConfiguredValue(raw: String?): Boolean {
        val v = raw?.trim().orEmpty()
        return v.isNotBlank() &&
            !v.endsWith("_DEFAULT_VALUE", ignoreCase = true) &&
            !v.equals("null", ignoreCase = true)
    }

    /**
     * Validates that a configured server-side media proxy URL is strictly HTTPS and does not
     * point to loopback, link-local metadata, or private RFC-1918 networks (SSRF protection).
     */
    fun isSafeBackendProxyUrl(rawUrl: String?): Boolean {
        val trimmed = rawUrl?.trim().orEmpty()
        if (!isConfiguredValue(trimmed)) return false
        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (!uri.userInfo.isNullOrBlank()) return false
        val host = uri.host?.trim()?.lowercase().orEmpty()
        if (host.isBlank() || !host.contains('.')) return false
        if (
            host == "localhost" ||
            host.endsWith(".localhost") ||
            host.endsWith(".local") ||
            host == "127.0.0.1" ||
            host == "::1" ||
            host == "0.0.0.0" ||
            host.startsWith("127.") ||
            host.startsWith("10.") ||
            host.startsWith("192.168.") ||
            host.startsWith("169.254.") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[0-1])\\.").containsMatchIn(host)
        ) {
            return false
        }
        return true
    }

    fun isMediaBackendConfigured(
        backendUrl: String = BuildConfig.VIZMO_MEDIA_BACKEND_URL
    ): Boolean = isSafeBackendProxyUrl(backendUrl)

    fun isBunnyStreamConfigured(
        backendUrl: String = BuildConfig.VIZMO_MEDIA_BACKEND_URL,
        cdnHostname: String = BuildConfig.BUNNY_STREAM_CDN_HOSTNAME
    ): Boolean = isSafeBackendProxyUrl(backendUrl) && isConfiguredValue(cdnHostname)

    fun isBunnyStorageConfigured(
        backendUrl: String = BuildConfig.VIZMO_MEDIA_BACKEND_URL,
        cdnUrl: String = BuildConfig.BUNNY_STORAGE_CDN_URL
    ): Boolean = isSafeBackendProxyUrl(backendUrl) && isConfiguredValue(cdnUrl)

    fun isCloudflareLiveConfigured(
        backendUrl: String = BuildConfig.VIZMO_MEDIA_BACKEND_URL
    ): Boolean = isSafeBackendProxyUrl(backendUrl)

    fun buildBunnyStreamPlaybackUrls(
        cdnHostname: String,
        videoGuid: String
    ): Triple<String, String, String> {
        val cleanHost = cdnHostname.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .trimEnd('/')
        val cleanGuid = videoGuid.trim()
        val hlsUrl = "https://$cleanHost/$cleanGuid/playlist.m3u8"
        val mp4Url = "https://$cleanHost/$cleanGuid/play_720p.mp4"
        val thumbUrl = "https://$cleanHost/$cleanGuid/thumbnail.jpg"
        return Triple(hlsUrl, mp4Url, thumbUrl)
    }

    fun buildBunnyStoragePublicUrl(
        cdnBaseUrl: String,
        remotePath: String
    ): String {
        val cleanBase = cdnBaseUrl.trim().trimEnd('/').let { base ->
            if (base.startsWith("http://") || base.startsWith("https://")) base else "https://$base"
        }
        val cleanPath = sanitizeRemotePath(remotePath)
        return "$cleanBase/$cleanPath"
    }

    fun sanitizeRemotePath(remotePath: String): String {
        return remotePath.trim()
            .replace('\\', '/')
            .split('/')
            .filter { segment -> segment.isNotBlank() && segment != "." && segment != ".." }
            .joinToString("/")
    }

    fun isBunnyCdnUrl(url: String?): Boolean {
        val clean = url?.trim()?.lowercase().orEmpty()
        if (clean.isBlank()) return false
        if (clean.contains(".b-cdn.net/")) return true
        val streamHost = BuildConfig.BUNNY_STREAM_CDN_HOSTNAME.trim().lowercase()
        if (isConfiguredValue(streamHost) && clean.contains(streamHost)) return true
        val storageBase = BuildConfig.BUNNY_STORAGE_CDN_URL.trim().lowercase()
        if (isConfiguredValue(storageBase) && clean.startsWith(storageBase)) return true
        return false
    }

    fun extractBunnyVideoGuid(url: String?): String? {
        val clean = url?.trim().orEmpty()
        if (!isBunnyCdnUrl(clean)) return null
        val match = Regex("/([0-9a-fA-F\\-]{32,40})/(playlist\\.m3u8|play_\\d+p\\.mp4|thumbnail\\.jpg)").find(clean)
        return match?.groupValues?.getOrNull(1)
    }

    fun activeDeliverySummary(): String {
        val videoTier = if (isBunnyStreamConfigured()) "Bunny Stream (Server Proxy)" else "Firebase Storage (Fallback)"
        val photoTier = if (isBunnyStorageConfigured()) "Bunny Edge (Server Proxy)" else "Firebase Storage (Fallback)"
        val liveTier = if (isCloudflareLiveConfigured()) "Cloudflare Live (Server Proxy)" else "Standard Live Relay"
        return "Video: $videoTier · Photos: $photoTier · Live: $liveTier"
    }

    private suspend fun fetchFirebaseIdToken(): String? {
        return runCatching {
            Firebase.auth.currentUser?.getIdToken(false)?.await()?.token?.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun normalizedBackendBase(): String? {
        val base = BuildConfig.VIZMO_MEDIA_BACKEND_URL.trim().trimEnd('/')
        return if (isSafeBackendProxyUrl(base)) base else null
    }

    /**
     * Uploads an MP4/WebM video file via the authenticated server-side media proxy endpoint.
     * The backend server holds the private Bunny Stream key and signs/proxies the upload.
     * Returns null cleanly if backend proxy is not configured or unauthenticated so caller falls back.
     */
    suspend fun uploadVideoToBunnyStream(
        title: String,
        videoFile: File
    ): BunnyStreamUploadResult? = withContext(Dispatchers.IO) {
        val backendBase = normalizedBackendBase() ?: return@withContext null
        if (!isBunnyStreamConfigured()) return@withContext null
        if (!videoFile.exists() || videoFile.length() <= 0L || videoFile.length() > MAX_VIDEO_UPLOAD_BYTES) {
            return@withContext null
        }
        val idToken = fetchFirebaseIdToken() ?: return@withContext null
        val cdnHostname = BuildConfig.BUNNY_STREAM_CDN_HOSTNAME.trim()
        val encodedTitle = URLEncoder.encode(title.trim().ifBlank { "Vizmo Video" }.take(120), "UTF-8")

        try {
            val conn = (URL("$backendBase/api/media/bunny-stream/upload?title=$encodedTitle")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS * 2
                doOutput = true
                setFixedLengthStreamingMode(videoFile.length())
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/octet-stream")
            }

            BufferedInputStream(FileInputStream(videoFile)).use { input ->
                conn.outputStream.use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            val statusCode = conn.responseCode
            val body = runCatching {
                (if (statusCode in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            conn.disconnect()

            if (statusCode !in 200..299) {
                Log.w(TAG, "Server-side Bunny Stream proxy upload failed ($statusCode)")
                return@withContext null
            }

            val json = JSONObject(body)
            val guid = json.optString("videoGuid").ifBlank { json.optString("guid") }.trim()
            if (guid.isBlank()) return@withContext null
            val (defaultHls, defaultMp4, defaultThumb) = buildBunnyStreamPlaybackUrls(cdnHostname, guid)
            BunnyStreamUploadResult(
                videoGuid = guid,
                hlsPlaylistUrl = json.optString("hlsPlaylistUrl").trim().ifBlank { defaultHls },
                mp4FallbackUrl = json.optString("mp4FallbackUrl").trim().ifBlank { defaultMp4 },
                thumbnailUrl = json.optString("thumbnailUrl").trim().ifBlank { defaultThumb }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Bunny Stream server proxy fallback triggered: ${t.message}")
            null
        }
    }

    /**
     * Uploads a compressed image or thumbnail via the authenticated server-side media proxy endpoint.
     * Private Bunny Storage credentials remain strictly server-side.
     */
    suspend fun uploadImageToBunnyStorage(
        remotePath: String,
        imageFile: File,
        contentType: String = "image/jpeg"
    ): BunnyStorageUploadResult? = withContext(Dispatchers.IO) {
        val backendBase = normalizedBackendBase() ?: return@withContext null
        if (!isBunnyStorageConfigured()) return@withContext null
        if (!imageFile.exists() || imageFile.length() <= 0L || imageFile.length() > MAX_IMAGE_UPLOAD_BYTES) {
            return@withContext null
        }
        val cleanPath = sanitizeRemotePath(remotePath)
        if (cleanPath.isBlank()) return@withContext null
        val idToken = fetchFirebaseIdToken() ?: return@withContext null
        val cdnBaseUrl = BuildConfig.BUNNY_STORAGE_CDN_URL.trim()
        val encodedPath = URLEncoder.encode(cleanPath, "UTF-8")

        try {
            val conn = (URL("$backendBase/api/media/bunny-storage/upload?path=$encodedPath")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setFixedLengthStreamingMode(imageFile.length())
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", contentType)
                setRequestProperty("Accept", "application/json")
            }

            BufferedInputStream(FileInputStream(imageFile)).use { input ->
                conn.outputStream.use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            val status = conn.responseCode
            val body = runCatching {
                (if (status in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            conn.disconnect()
            if (status !in 200..299) {
                Log.w(TAG, "Server-side Bunny Storage proxy upload failed ($status)")
                return@withContext null
            }

            val publicUrl = runCatching {
                JSONObject(body).optString("publicCdnUrl").trim()
            }.getOrDefault("").ifBlank { buildBunnyStoragePublicUrl(cdnBaseUrl, cleanPath) }

            BunnyStorageUploadResult(
                publicCdnUrl = publicUrl,
                remotePath = cleanPath
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Bunny Storage server proxy fallback triggered: ${t.message}")
            null
        }
    }

    /**
     * Requests a Cloudflare Stream Live Input from the authenticated server-side backend.
     * Private Cloudflare API tokens remain strictly on the server.
     */
    suspend fun createCloudflareLiveInput(
        streamTitle: String,
        creatorId: String
    ): CloudflareLiveInputResult? = withContext(Dispatchers.IO) {
        val backendBase = normalizedBackendBase() ?: return@withContext null
        val idToken = fetchFirebaseIdToken() ?: return@withContext null

        try {
            val conn = (URL("$backendBase/api/media/cloudflare-live/create")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                doOutput = true
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
            }

            val body = JSONObject().apply {
                put("title", streamTitle.trim().ifBlank { "Vizmo Live" }.take(120))
                put("creatorId", creatorId.trim().take(128))
            }.toString()

            conn.outputStream.use { os ->
                os.write(body.toByteArray(Charsets.UTF_8))
                os.flush()
            }

            val code = conn.responseCode
            val respText = runCatching {
                (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
            conn.disconnect()

            if (code !in 200..299) {
                Log.w(TAG, "Server-side Cloudflare Live proxy creation failed ($code)")
                return@withContext null
            }

            val root = JSONObject(respText)
            val uid = root.optString("liveInputUid").ifBlank { root.optString("uid") }.trim()
            if (uid.isBlank()) return@withContext null

            CloudflareLiveInputResult(
                liveInputUid = uid,
                rtmpsIngestUrl = root.optString("rtmpsIngestUrl").trim(),
                streamKey = root.optString("streamKey").trim(),
                hlsPlaybackUrl = root.optString("hlsPlaybackUrl").trim()
                    .ifBlank { "https://videodelivery.net/$uid/manifest/video.m3u8" }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.w(TAG, "Cloudflare Live server proxy fallback triggered: ${t.message}")
            null
        }
    }

    suspend fun deleteBunnyVideoIfApplicable(videoUrl: String?): Boolean = withContext(Dispatchers.IO) {
        val backendBase = normalizedBackendBase() ?: return@withContext false
        val guid = extractBunnyVideoGuid(videoUrl) ?: return@withContext false
        val idToken = fetchFirebaseIdToken() ?: return@withContext false
        runCatching {
            val encodedGuid = URLEncoder.encode(guid, "UTF-8")
            val conn = (URL("$backendBase/api/media/bunny-stream/delete?guid=$encodedGuid")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        }.getOrDefault(false)
    }

    suspend fun deleteBunnyStorageFileIfApplicable(remotePath: String?): Boolean = withContext(Dispatchers.IO) {
        val backendBase = normalizedBackendBase() ?: return@withContext false
        val cleanPath = sanitizeRemotePath(remotePath.orEmpty())
        if (cleanPath.isBlank()) return@withContext false
        val idToken = fetchFirebaseIdToken() ?: return@withContext false
        runCatching {
            val encodedPath = URLEncoder.encode(cleanPath, "UTF-8")
            val conn = (URL("$backendBase/api/media/bunny-storage/delete?path=$encodedPath")
                .openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Authorization", "Bearer $idToken")
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        }.getOrDefault(false)
    }
}
