package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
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
import java.nio.ByteBuffer

data class DownloadedLiveReplayInfo(
    val videoId: String,
    val displayName: String,
    val savedUri: String,
    val savedFolderLabel: String,
    val bytesWritten: Long
)

data class UploadedLiveReplayMedia(
    val videoUrl: String,
    val storagePath: String,
    val thumbnailUrl: String?,
    val thumbnailStoragePath: String?,
    val localVideoUri: String,
    val mimeType: String,
    val uploadedToFirebaseStorage: Boolean
)

/**
 * Handles real Live Stream recording finalization, Firebase Storage uploads
 * (`live_replays/{userId}/{liveId}.mp4` / `.webm` + thumbnail), 7-day Live Replay cleanup
 * (Firebase Storage video + thumbnail files + app-local recording cache), and Play-Policy
 * compliant Scoped Storage downloads (MediaStore.Video.Media on Android 10+, app-scoped Movies
 * directory on older devices) with ZERO broad storage permissions.
 *
 * Financial records (live_cheers, creator_earnings, revenue_ledger, payout_requests,
 * payout_transactions, ad_reports) are NEVER touched or deleted by this manager.
 */
object LiveReplayStorageAndDownloadManager {

    private const val TAG = "VizmoLiveReplayMgr"
    private const val RELATIVE_MOVIES_SUBDIR = "Vizmo Live Replays"
    private const val LOCAL_REPLAYS_DIR = "live_replays"
    private const val LEGACY_DEMO_FALLBACK_TOKEN = "BigBuckBunny_320x180.mp4"

    fun getLocalLiveReplaysDir(context: Context): File {
        return File(context.filesDir, LOCAL_REPLAYS_DIR).apply {
            if (!exists()) mkdirs()
        }
    }

    fun buildLiveReplayStoragePath(
        userId: String,
        liveId: String,
        extension: String = "mp4"
    ): String {
        val cleanUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "creator" }
        val cleanLive = liveId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "live_${System.currentTimeMillis()}" }
        val cleanExt = extension.lowercase().takeIf { it in setOf("mp4", "webm") } ?: "mp4"
        return "live_replays/$cleanUser/$cleanLive.$cleanExt"
    }

    fun buildLiveReplayThumbnailStoragePath(
        userId: String,
        liveId: String
    ): String {
        val cleanUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "creator" }
        val cleanLive = liveId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "live_${System.currentTimeMillis()}" }
        return "live_replays/$cleanUser/${cleanLive}_thumb.jpg"
    }

    fun deriveThumbnailStoragePathFromVideoPath(videoStoragePath: String?): String? {
        val clean = videoStoragePath?.trim()?.trimStart('/').orEmpty()
        if (clean.isBlank() || !clean.startsWith("live_replays/")) return null
        val dotIdx = clean.lastIndexOf('.')
        val stem = if (dotIdx > clean.lastIndexOf('/')) clean.substring(0, dotIdx) else clean
        return "${stem}_thumb.jpg"
    }

    fun buildDownloadFileName(
        title: String,
        nowMillis: Long = System.currentTimeMillis(),
        extension: String = "mp4"
    ): String {
        val cleanTitle = title
            .replace(Regex("[^a-zA-Z0-9\\u0980-\\u09FF\\s_-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(40)
            .ifBlank { "Live_Replay" }
        val cleanExt = extension.lowercase().takeIf { it in setOf("mp4", "webm") } ?: "mp4"
        return "Vizmo_Live_Replay_${cleanTitle}_${nowMillis}.$cleanExt"
    }

    fun isFirebaseStorageUrl(url: String?): Boolean {
        val clean = url?.trim().orEmpty().lowercase()
        if (clean.isEmpty()) return false
        return clean.startsWith("gs://") ||
            clean.contains("firebasestorage.googleapis.com") ||
            clean.contains("firebasestorage.app")
    }

    fun isPlayableLiveReplayUrl(url: String?): Boolean {
        val clean = url?.trim().orEmpty()
        if (clean.isBlank()) return false
        if (clean.startsWith("vizmo://", ignoreCase = true)) return false
        if (clean.contains(LEGACY_DEMO_FALLBACK_TOKEN, ignoreCase = true)) return false
        return clean.startsWith("https://", ignoreCase = true) ||
            clean.startsWith("http://", ignoreCase = true) ||
            clean.startsWith("file://", ignoreCase = true) ||
            clean.startsWith("content://", ignoreCase = true)
    }

    /**
     * Combines one or more recorded live camera/audio segment files into a single finalized MP4 file.
     * Single-segment streams are moved directly with zero re-encoding; multi-segment streams (e.g.
     * after flipping front/back camera mid-broadcast) are cleanly muxed with MediaExtractor + MediaMuxer.
     */
    suspend fun combineRecordedSegments(
        context: Context,
        liveId: String,
        segmentFiles: List<File>
    ): File? = withContext(Dispatchers.IO) {
        val validSegments = segmentFiles.filter { it.exists() && it.length() > 1024L }
        if (validSegments.isEmpty()) return@withContext null

        val cleanId = liveId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "live_${System.currentTimeMillis()}" }
        val outFile = File(getLocalLiveReplaysDir(context), "live_${cleanId}.mp4")
        if (outFile.exists()) {
            runCatching { outFile.delete() }
        }

        if (validSegments.size == 1) {
            val single = validSegments.first()
            return@withContext try {
                if (single.absolutePath == outFile.absolutePath) {
                    single
                } else if (single.renameTo(outFile)) {
                    outFile
                } else {
                    single.copyTo(outFile, overwrite = true)
                    runCatching { single.delete() }
                    outFile
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Failed moving single live segment, keeping original: ${t.message}")
                single
            }
        }

        // Multiple segments (e.g. front/back camera flip): concatenate via MediaExtractor + MediaMuxer
        val muxed = runCatching {
            muxMp4Segments(validSegments, outFile)
        }.getOrDefault(false)

        if (muxed && outFile.exists() && outFile.length() > 1024L) {
            validSegments.forEach { seg ->
                if (seg.absolutePath != outFile.absolutePath) {
                    runCatching { seg.delete() }
                }
            }
            return@withContext outFile
        }

        // Safe fallback if front/back camera sensors produced incompatible track formats: keep the longest valid segment
        val largest = validSegments.maxByOrNull { it.length() } ?: return@withContext null
        runCatching {
            if (outFile.exists()) outFile.delete()
            largest.copyTo(outFile, overwrite = true)
        }
        validSegments.forEach { seg ->
            if (seg.absolutePath != outFile.absolutePath) {
                runCatching { seg.delete() }
            }
        }
        if (outFile.exists() && outFile.length() > 1024L) outFile else null
    }

    private fun muxMp4Segments(segments: List<File>, outputFile: File): Boolean {
        var muxer: MediaMuxer? = null
        try {
            val firstExtractor = MediaExtractor()
            var muxerVideoTrack = -1
            var muxerAudioTrack = -1
            var expectedVideoMime: String? = null
            var expectedAudioMime: String? = null
            var orientationDegrees = 0

            runCatching {
                val retriever = MediaMetadataRetriever()
                retriever.setDataSource(segments.first().absolutePath)
                orientationDegrees = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION
                )?.toIntOrNull() ?: 0
                retriever.release()
            }

            try {
                firstExtractor.setDataSource(segments.first().absolutePath)
                muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                if (orientationDegrees in setOf(0, 90, 180, 270)) {
                    muxer.setOrientationHint(orientationDegrees)
                }
                for (i in 0 until firstExtractor.trackCount) {
                    val fmt = firstExtractor.getTrackFormat(i)
                    val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                    if (mime.startsWith("video/") && muxerVideoTrack < 0) {
                        muxerVideoTrack = muxer.addTrack(fmt)
                        expectedVideoMime = mime
                    } else if (mime.startsWith("audio/") && muxerAudioTrack < 0) {
                        muxerAudioTrack = muxer.addTrack(fmt)
                        expectedAudioMime = mime
                    }
                }
            } finally {
                firstExtractor.release()
            }

            if (muxer == null || (muxerVideoTrack < 0 && muxerAudioTrack < 0)) {
                return false
            }

            muxer.start()
            val buffer = ByteBuffer.allocate(512 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            var videoOffsetUs = 0L
            var audioOffsetUs = 0L

            for (segment in segments) {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(segment.absolutePath)
                    var segVideoTrack = -1
                    var segAudioTrack = -1
                    for (i in 0 until extractor.trackCount) {
                        val fmt = extractor.getTrackFormat(i)
                        val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                        if (mime == expectedVideoMime && segVideoTrack < 0) {
                            segVideoTrack = i
                        } else if (mime == expectedAudioMime && segAudioTrack < 0) {
                            segAudioTrack = i
                        }
                    }

                    var maxVideoPtsInSeg = 0L
                    var maxAudioPtsInSeg = 0L

                    if (segVideoTrack >= 0 && muxerVideoTrack >= 0) {
                        extractor.selectTrack(segVideoTrack)
                        while (true) {
                            bufferInfo.offset = 0
                            bufferInfo.size = extractor.readSampleData(buffer, 0)
                            if (bufferInfo.size < 0) break
                            val sampleTime = extractor.sampleTime.coerceAtLeast(0L)
                            bufferInfo.presentationTimeUs = videoOffsetUs + sampleTime
                            bufferInfo.flags = extractor.sampleFlags
                            muxer.writeSampleData(muxerVideoTrack, buffer, bufferInfo)
                            if (sampleTime > maxVideoPtsInSeg) maxVideoPtsInSeg = sampleTime
                            extractor.advance()
                        }
                        extractor.unselectTrack(segVideoTrack)
                    }

                    if (segAudioTrack >= 0 && muxerAudioTrack >= 0) {
                        extractor.selectTrack(segAudioTrack)
                        while (true) {
                            bufferInfo.offset = 0
                            bufferInfo.size = extractor.readSampleData(buffer, 0)
                            if (bufferInfo.size < 0) break
                            val sampleTime = extractor.sampleTime.coerceAtLeast(0L)
                            bufferInfo.presentationTimeUs = audioOffsetUs + sampleTime
                            bufferInfo.flags = extractor.sampleFlags
                            muxer.writeSampleData(muxerAudioTrack, buffer, bufferInfo)
                            if (sampleTime > maxAudioPtsInSeg) maxAudioPtsInSeg = sampleTime
                            extractor.advance()
                        }
                        extractor.unselectTrack(segAudioTrack)
                    }

                    val segStepUs = maxOf(maxVideoPtsInSeg, maxAudioPtsInSeg) + 33_333L
                    videoOffsetUs += segStepUs
                    audioOffsetUs += segStepUs
                } finally {
                    extractor.release()
                }
            }

            muxer.stop()
            return true
        } catch (t: Throwable) {
            Log.w(TAG, "MP4 segment muxing fallback triggered: ${t.message}")
            runCatching { if (outputFile.exists()) outputFile.delete() }
            return false
        } finally {
            runCatching { muxer?.release() }
        }
    }

    /**
     * Extracts a real JPEG thumbnail frame from the recorded live video so the Live Replay
     * card displays an authentic frame from the creator's stream.
     */
    suspend fun extractThumbnailFrameFromVideo(
        context: Context,
        liveId: String,
        videoFile: File
    ): File? = withContext(Dispatchers.IO) {
        if (!videoFile.exists() || videoFile.length() <= 0L) return@withContext null
        val retriever = MediaMetadataRetriever()
        var bitmap: Bitmap? = null
        try {
            retriever.setDataSource(videoFile.absolutePath)
            bitmap = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            val frame = bitmap ?: return@withContext null
            val cleanId = liveId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "live_${System.currentTimeMillis()}" }
            val thumbFile = File(getLocalLiveReplaysDir(context), "live_${cleanId}_thumb.jpg")
            FileOutputStream(thumbFile).use { fos ->
                frame.compress(Bitmap.CompressFormat.JPEG, 85, fos)
                fos.flush()
            }
            if (thumbFile.exists() && thumbFile.length() > 0L) thumbFile else null
        } catch (t: Throwable) {
            Log.w(TAG, "Unable to extract live replay thumbnail frame: ${t.message}")
            null
        } finally {
            runCatching { bitmap?.recycle() }
            runCatching { retriever.release() }
        }
    }

    /**
     * Uploads the finalized live recording to Firebase Storage at `live_replays/{userId}/{liveId}.mp4`
     * (or `.webm`) along with its extracted thumbnail frame (`live_replays/{userId}/{liveId}_thumb.jpg`).
     * Returns the exact Firebase Storage `downloadURL` (or local `file://` URI if Storage is unreachable).
     */
    suspend fun uploadLiveReplayRecording(
        context: Context,
        userId: String,
        liveId: String,
        recordedVideoFile: File,
        recordedThumbnailFile: File? = null
    ): Result<UploadedLiveReplayMedia> = withContext(Dispatchers.IO) {
        if (!recordedVideoFile.exists() || recordedVideoFile.length() <= 0L) {
            return@withContext Result.failure(IllegalArgumentException("Recorded live video file is missing or empty."))
        }
        val extension = recordedVideoFile.extension.lowercase().takeIf { it in setOf("mp4", "webm") } ?: "mp4"
        val mimeType = if (extension == "webm") "video/webm" else "video/mp4"
        val videoStoragePath = buildLiveReplayStoragePath(userId = userId, liveId = liveId, extension = extension)
        val thumbStoragePath = buildLiveReplayThumbnailStoragePath(userId = userId, liveId = liveId)
        val localVideoUri = Uri.fromFile(recordedVideoFile).toString()
        val localThumbUri = recordedThumbnailFile?.takeIf { it.exists() && it.length() > 0L }?.let {
            Uri.fromFile(it).toString()
        }

        var remoteVideoDownloadUrl: String? = null
        var remoteThumbDownloadUrl: String? = null

        // 1. Try low-cost Bunny Stream CDN first (~10x cheaper video egress than Firebase Storage)
        val bunnyVideo = VizmoMediaCdnManager.uploadVideoToBunnyStream(
            title = "vizmo_live_$liveId",
            videoFile = recordedVideoFile
        )
        if (bunnyVideo != null) {
            remoteVideoDownloadUrl = bunnyVideo.hlsPlaylistUrl
            remoteThumbDownloadUrl = bunnyVideo.thumbnailUrl
        }

        // Upload custom extracted thumbnail to Bunny Edge Storage if configured
        if (recordedThumbnailFile != null &&
            recordedThumbnailFile.exists() &&
            recordedThumbnailFile.length() > 0L &&
            VizmoMediaCdnManager.isBunnyStorageConfigured()
        ) {
            val bunnyThumb = VizmoMediaCdnManager.uploadImageToBunnyStorage(
                remotePath = thumbStoragePath,
                imageFile = recordedThumbnailFile,
                contentType = "image/jpeg"
            )
            if (bunnyThumb != null) {
                remoteThumbDownloadUrl = bunnyThumb.publicCdnUrl
            }
        }

        // 2. Graceful fallback to Firebase Storage when Bunny CDN keys are not configured yet
        if (remoteVideoDownloadUrl == null) {
            try {
                val storage = FirebaseStorage.getInstance()
                val videoRef = storage.reference.child(videoStoragePath)
                val videoMetadata = StorageMetadata.Builder()
                    .setContentType(mimeType)
                    .setCustomMetadata("creatorId", userId)
                    .setCustomMetadata("liveId", liveId)
                    .setCustomMetadata("isLiveReplay", "true")
                    .build()
                videoRef.putFile(Uri.fromFile(recordedVideoFile), videoMetadata).await()
                remoteVideoDownloadUrl = videoRef.downloadUrl.await().toString()

                if (remoteThumbDownloadUrl == null &&
                    recordedThumbnailFile != null &&
                    recordedThumbnailFile.exists() &&
                    recordedThumbnailFile.length() > 0L
                ) {
                    runCatching {
                        val thumbRef = storage.reference.child(thumbStoragePath)
                        val thumbMeta = StorageMetadata.Builder()
                            .setContentType("image/jpeg")
                            .setCustomMetadata("creatorId", userId)
                            .setCustomMetadata("liveId", liveId)
                            .build()
                        thumbRef.putFile(Uri.fromFile(recordedThumbnailFile), thumbMeta).await()
                        remoteThumbDownloadUrl = thumbRef.downloadUrl.await().toString()
                    }.onFailure { err ->
                        if (err is CancellationException) throw err
                        Log.w(TAG, "Live replay thumbnail upload skipped: ${err.message}")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Firebase Storage upload fallback to local live replay file ($videoStoragePath): ${t.message}")
            }
        }

        val resolvedVideoUrl = remoteVideoDownloadUrl ?: localVideoUri
        val resolvedThumbUrl = remoteThumbDownloadUrl ?: localThumbUri

        Result.success(
            UploadedLiveReplayMedia(
                videoUrl = resolvedVideoUrl,
                storagePath = videoStoragePath,
                thumbnailUrl = resolvedThumbUrl,
                thumbnailStoragePath = if (remoteThumbDownloadUrl != null) thumbStoragePath else null,
                localVideoUri = localVideoUri,
                mimeType = mimeType,
                uploadedToFirebaseStorage = remoteVideoDownloadUrl != null
            )
        )
    }

    /**
     * Deletes ONLY the live replay video file and thumbnail file from Firebase Storage (when stored there)
     * plus any app-private local cached recording/thumbnail files. Never throws on missing objects
     * or unprovisioned storage so Firestore expiry cleanup always completes cleanly.
     *
     * CRITICAL: Never touches gift transactions, coins, earnings, or analytics documents.
     */
    suspend fun deleteLiveReplayStorageFileIfPresent(
        context: Context?,
        videoUrl: String?,
        storagePath: String? = null,
        thumbnailUrl: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        var deletedAny = false

        // 1. Delete video object from Firebase Storage if storagePath or Firebase Storage URL is present
        val cleanStoragePath = storagePath?.trim()?.trimStart('/').orEmpty()
        val cleanUrl = videoUrl?.trim().orEmpty()
        val cleanThumbUrl = thumbnailUrl?.trim().orEmpty()
        val derivedThumbPath = deriveThumbnailStoragePathFromVideoPath(cleanStoragePath)

        suspend fun deleteStoragePathSafe(path: String) {
            if (path.isBlank()) return
            try {
                FirebaseStorage.getInstance().reference.child(path).delete().await()
                deletedAny = true
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Skipped Firebase Storage delete for $path: ${t.message}")
            }
        }

        suspend fun deleteStorageUrlSafe(url: String) {
            if (!isFirebaseStorageUrl(url)) return
            try {
                FirebaseStorage.getInstance().getReferenceFromUrl(url).delete().await()
                deletedAny = true
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "Skipped Firebase Storage URL delete: ${t.message}")
            }
        }

        if (VizmoMediaCdnManager.isBunnyCdnUrl(cleanUrl)) {
            if (VizmoMediaCdnManager.deleteBunnyVideoIfApplicable(cleanUrl)) {
                deletedAny = true
            }
        } else if (cleanStoragePath.isNotEmpty()) {
            deleteStoragePathSafe(cleanStoragePath)
        } else if (isFirebaseStorageUrl(cleanUrl)) {
            deleteStorageUrlSafe(cleanUrl)
        }

        // 2. Delete replay thumbnail object from Bunny CDN or Firebase Storage
        if (VizmoMediaCdnManager.isBunnyCdnUrl(cleanThumbUrl) && !derivedThumbPath.isNullOrBlank()) {
            if (VizmoMediaCdnManager.deleteBunnyStorageFileIfApplicable(derivedThumbPath)) {
                deletedAny = true
            }
        } else {
            if (isFirebaseStorageUrl(cleanThumbUrl)) {
                deleteStorageUrlSafe(cleanThumbUrl)
            }
            if (!derivedThumbPath.isNullOrBlank()) {
                deleteStoragePathSafe(derivedThumbPath)
            }
        }

        // 3. Delete app-owned local recording & thumbnail files if stored inside app filesDir/cacheDir
        if (context != null) {
            listOf(cleanUrl, cleanThumbUrl)
                .filter { it.startsWith("file://", ignoreCase = true) }
                .forEach { fileUri ->
                    runCatching {
                        val localPath = Uri.parse(fileUri).path ?: return@runCatching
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
        }

        deletedAny
    }

    /**
     * Downloads a creator's own live replay directly to device storage via Scoped Storage
     * (MediaStore.Video.Media -> Movies/Vizmo Live Replays on Android 10+, zero runtime permissions).
     * Never downloads random fallback/demo videos.
     */
    suspend fun downloadLiveReplayToDevice(
        context: Context,
        videoId: String,
        title: String,
        videoUrl: String,
        fallbackStreamUrl: String
    ): Result<DownloadedLiveReplayInfo> = withContext(Dispatchers.IO) {
        val candidates = listOf(videoUrl.trim(), fallbackStreamUrl.trim())
            .filter { isPlayableLiveReplayUrl(it) }
            .distinct()
        if (candidates.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Live replay recording is still uploading or unavailable to download.")
            )
        }

        var lastError: Throwable? = null

        for (sourceUrl in candidates) {
            val isWebm = sourceUrl.substringBefore('?').endsWith(".webm", ignoreCase = true)
            val extension = if (isWebm) "webm" else "mp4"
            val mimeType = if (isWebm) "video/webm" else "video/mp4"
            val fileName = buildDownloadFileName(title = title, extension = extension)
            try {
                val downloaded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    saveViaMediaStore(context, videoId, fileName, mimeType, sourceUrl)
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
        mimeType: String,
        sourceUrl: String
    ): DownloadedLiveReplayInfo {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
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
