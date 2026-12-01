package com.example.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

data class DownloadedLiveReplayInfo(
    val videoId: String,
    val displayName: String,
    val savedUri: String,
    val savedFolderLabel: String,
    val bytesWritten: Long
)

/**
 * Handles 7-day Live Replay cleanup (Firebase Storage + app-local recording cache)
 * and Play-Policy compliant Scoped Storage downloads (MediaStore.Video.Media on Android 10+,
 * app-scoped Movies directory on older devices) with ZERO broad storage permissions.
 *
 * Financial records (live_cheers, creator_earnings, revenue_ledger, payout_requests,
 * payout_transactions, ad_reports) are NEVER touched or deleted by this manager.
 */
object LiveReplayStorageAndDownloadManager {

    private const val TAG = "VizmoLiveReplayMgr"
    private const val RELATIVE_MOVIES_SUBDIR = "Vizmo Live Replays"

    fun buildDownloadFileName(title: String, nowMillis: Long = System.currentTimeMillis()): String {
        val cleanTitle = title
            .replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF\\s_-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(40)
            .ifBlank { "Live_Replay" }
        return "Vizmo_Live_Replay_${cleanTitle}_${nowMillis}.mp4"
    }

    fun isFirebaseStorageUrl(url: String?): Boolean {
        val clean = url?.trim().orEmpty().lowercase()
        if (clean.isEmpty()) return false
        return clean.startsWith("gs://") ||
            clean.contains("firebasestorage.googleapis.com") ||
            clean.contains("firebasestorage.app")
    }

    /**
     * Deletes the live replay media object from Firebase Storage (when stored there)
     * and any app-private local cached recording file. Never throws on missing objects
     * or unprovisioned storage so Firestore expiry cleanup always completes cleanly.
     */
    suspend fun deleteLiveReplayStorageFileIfPresent(
        context: Context?,
        videoUrl: String?,
        storagePath: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        var deletedAny = false

        // 1. Delete from Firebase Storage if storagePath or Firebase Storage URL is present
        val cleanStoragePath = storagePath?.trim().orEmpty()
        val cleanUrl = videoUrl?.trim().orEmpty()
        if (cleanStoragePath.isNotEmpty() || isFirebaseStorageUrl(cleanUrl)) {
            try {
                val storage = FirebaseStorage.getInstance()
                val ref = when {
                    cleanStoragePath.isNotEmpty() -> storage.reference.child(cleanStoragePath.trimStart('/'))
                    else -> storage.getReferenceFromUrl(cleanUrl)
                }
                ref.delete().await()
                deletedAny = true
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                // Object may already be removed or Firebase Storage bucket not yet enabled; do not fail cleanup
                Log.w(TAG, "Skipped Firebase Storage delete for expired live replay: ${t.message}")
            }
        }

        // 2. Delete app-owned local recording file if stored inside app filesDir/cacheDir
        if (context != null && cleanUrl.startsWith("file://")) {
            runCatching {
                val localPath = Uri.parse(cleanUrl).path ?: return@runCatching
                val file = File(localPath)
                val canonical = file.canonicalPath
                val filesRoot = context.filesDir.canonicalPath
                val cacheRoot = context.cacheDir.canonicalPath
                if ((canonical.startsWith(filesRoot) || canonical.startsWith(cacheRoot)) && file.exists()) {
                    if (file.delete()) {
                        deletedAny = true
                    }
                }
            }
        }

        deletedAny
    }

    /**
     * Downloads a creator's own live replay directly to device storage via Scoped Storage
     * (MediaStore.Video.Media -> Movies/Vizmo Live Replays on Android 10+, zero runtime permissions).
     */
    suspend fun downloadLiveReplayToDevice(
        context: Context,
        videoId: String,
        title: String,
        videoUrl: String,
        fallbackStreamUrl: String
    ): Result<DownloadedLiveReplayInfo> = withContext(Dispatchers.IO) {
        val candidates = listOf(videoUrl.trim(), fallbackStreamUrl.trim())
            .filter { it.isNotBlank() }
            .distinct()
        if (candidates.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("No downloadable live replay video source available."))
        }

        val fileName = buildDownloadFileName(title)
        var lastError: Throwable? = null

        for (sourceUrl in candidates) {
            try {
                val downloaded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    saveViaMediaStore(context, videoId, fileName, sourceUrl)
                } else {
                    saveViaAppExternalMovies(context, videoId, fileName, sourceUrl)
                }
                return@withContext Result.success(downloaded)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                lastError = t
                Log.w(TAG, "Live replay download attempt failed for source ($sourceUrl): ${t.message}")
            }
        }

        Result.failure(
            lastError ?: IllegalStateException("Unable to download live replay video. Check your connection and try again.")
        )
    }

    private fun saveViaMediaStore(
        context: Context,
        videoId: String,
        fileName: String,
        sourceUrl: String
    ): DownloadedLiveReplayInfo {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Video.Media.RELATIVE_PATH,
                    "${Environment.DIRECTORY_MOVIES}/$RELATIVE_MOVIES_SUBDIR"
                )
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val targetUri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Could not create video entry in device Movies gallery.")

        var bytesCopied = 0L
        try {
            openSourceInputStream(context, sourceUrl).use { input ->
                resolver.openOutputStream(targetUri)?.use { output ->
                    bytesCopied = input.copyTo(output, bufferSize = 32 * 1024)
                    output.flush()
                } ?: throw IllegalStateException("Could not open output stream for downloaded replay.")
            }
            if (bytesCopied <= 0L) {
                throw IllegalStateException("Downloaded live replay file was empty.")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val publishValues = ContentValues().apply {
                    put(MediaStore.Video.Media.IS_PENDING, 0)
                }
                resolver.update(targetUri, publishValues, null, null)
            }
        } catch (t: Throwable) {
            runCatching { resolver.delete(targetUri, null, null) }
            throw t
        }

        return DownloadedLiveReplayInfo(
            videoId = videoId,
            displayName = fileName,
            savedUri = targetUri.toString(),
            savedFolderLabel = "Movies/$RELATIVE_MOVIES_SUBDIR",
            bytesWritten = bytesCopied
        )
    }

    private fun saveViaAppExternalMovies(
        context: Context,
        videoId: String,
        fileName: String,
        sourceUrl: String
    ): DownloadedLiveReplayInfo {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
        val folder = File(baseDir, RELATIVE_MOVIES_SUBDIR).apply { mkdirs() }
        val targetFile = File(folder, fileName)
        var bytesCopied = 0L
        try {
            openSourceInputStream(context, sourceUrl).use { input ->
                FileOutputStream(targetFile).use { output ->
                    bytesCopied = input.copyTo(output, bufferSize = 32 * 1024)
                    output.flush()
                }
            }
            if (bytesCopied <= 0L) {
                throw IllegalStateException("Downloaded live replay file was empty.")
            }
        } catch (t: Throwable) {
            runCatching { if (targetFile.exists()) targetFile.delete() }
            throw t
        }

        return DownloadedLiveReplayInfo(
            videoId = videoId,
            displayName = fileName,
            savedUri = Uri.fromFile(targetFile).toString(),
            savedFolderLabel = "Movies/$RELATIVE_MOVIES_SUBDIR",
            bytesWritten = bytesCopied
        )
    }

    private fun openSourceInputStream(context: Context, sourceUrl: String): InputStream {
        return when {
            sourceUrl.startsWith("content://", ignoreCase = true) -> {
                context.contentResolver.openInputStream(Uri.parse(sourceUrl))
                    ?: throw IllegalStateException("Cannot read local content URI.")
            }
            sourceUrl.startsWith("file://", ignoreCase = true) -> {
                val path = Uri.parse(sourceUrl).path
                    ?: throw IllegalStateException("Invalid local file path.")
                FileInputStream(File(path))
            }
            sourceUrl.startsWith("http://", ignoreCase = true) ||
                sourceUrl.startsWith("https://", ignoreCase = true) -> {
                val conn = (URL(sourceUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IllegalStateException("HTTP $code while downloading live replay.")
                }
                conn.inputStream
            }
            else -> throw IllegalStateException("Unsupported live replay source URL.")
        }
    }
}
