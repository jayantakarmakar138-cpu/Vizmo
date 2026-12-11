package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

data class SelectedPostImageInfo(
    val uri: Uri,
    val displayName: String,
    val width: Int,
    val height: Int,
    val sizeBytes: Long
) {
    val aspectRatio: Float
        get() = if (width > 0 && height > 0) {
            (width.toFloat() / height.toFloat()).coerceIn(0.45f, 2.5f)
        } else {
            4f / 3f
        }

    val resolutionLabel: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else "Gallery Photo"

    val sizeLabel: String
        get() = when {
            sizeBytes <= 0L -> ""
            sizeBytes < 1024L * 1024L -> "${(sizeBytes / 1024L).coerceAtLeast(1L)} KB"
            else -> String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0))
        }
}

data class UploadedPhotoPostAsset(
    val imageUrl: String,
    val storagePath: String,
    val localCacheUri: String,
    val mimeType: String,
    val width: Int,
    val height: Int,
    val imageAspectRatio: Float,
    val compressedBytes: Long,
    val uploadedToFirebaseStorage: Boolean
)

/**
 * Validates and compresses gallery images chosen through the zero-permission Android Photo Picker,
 * fixes EXIF orientation, writes a compressed JPEG copy, and uploads it to Firebase Storage at
 * `community_posts/{userId}/{postId}.jpg`.
 */
object PhotoPostStorageUploader {

    private const val TAG = "VizmoCommunityPostStorage"
    private const val MAX_UPLOAD_DIMENSION = 1600
    private const val TARGET_MAX_BYTES = 900 * 1024 // ~900 KB for fast mobile feed rendering
    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif"
    )

    fun buildStoragePath(userId: String, postId: String): String {
        val cleanUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "creator" }
        val cleanPost = postId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "post" }
        return "community_posts/$cleanUser/$cleanPost.jpg"
    }

    fun isSupportedImageMimeType(mimeType: String?): Boolean {
        val normalized = mimeType?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank()) return true
        return normalized.startsWith("image/") && (normalized in ALLOWED_MIME_TYPES || !normalized.contains("svg"))
    }

    suspend fun inspectSelectedPostImage(
        context: Context,
        sourceUri: Uri
    ): Result<SelectedPostImageInfo> = withContext(Dispatchers.IO) {
        try {
            val rawMime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull()
            if (!isSupportedImageMimeType(rawMime)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please select a JPG, PNG, or WebP photo from your gallery.")
                )
            }

            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            var w = boundsOpts.outWidth
            var h = boundsOpts.outHeight
            if (w <= 0 || h <= 0) {
                return@withContext Result.failure(
                    IllegalArgumentException("Could not read image dimensions. Please choose another photo.")
                )
            }

            val rotationDegrees = readExifRotationDegrees(context, sourceUri)
            if (rotationDegrees == 90 || rotationDegrees == 270) {
                val tmp = w
                w = h
                h = tmp
            }

            var displayName = "gallery_photo.jpg"
            var sizeBytes = 0L
            runCatching {
                context.contentResolver.query(
                    sourceUri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        }
                    }
                }
            }

            Result.success(
                SelectedPostImageInfo(
                    uri = sourceUri,
                    displayName = displayName,
                    width = w,
                    height = h,
                    sizeBytes = sizeBytes
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadPhotoPostImage(
        context: Context,
        userId: String,
        postId: String,
        sourceUri: Uri,
        onProgress: ((Float) -> Unit)? = null
    ): Result<UploadedPhotoPostAsset> = withContext(Dispatchers.IO) {
        try {
            val rawMime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull()
            if (!isSupportedImageMimeType(rawMime)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please choose a JPEG, PNG, or WebP image.")
                )
            }

            onProgress?.invoke(0.15f)

            val prepared = prepareCompressedJpegFile(context, postId, sourceUri)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Unable to decode the selected image. Please pick another photo.")
                )

            onProgress?.invoke(0.35f)

            val storagePath = buildStoragePath(userId, postId)
            val localFileUri = Uri.fromFile(prepared.file).toString()

            // 1. Try low-cost Bunny Edge Storage CDN first (~10x cheaper bandwidth than Firebase Storage)
            val bunnyUploaded = VizmoMediaCdnManager.uploadImageToBunnyStorage(
                remotePath = storagePath,
                imageFile = prepared.file,
                contentType = "image/jpeg"
            )
            if (bunnyUploaded != null) {
                onProgress?.invoke(0.95f)
            }

            // 2. Fallback to Firebase Storage when CDN keys are not configured yet
            val downloadUrl = bunnyUploaded?.publicCdnUrl ?: try {
                val storageRef = FirebaseStorage.getInstance().reference.child(storagePath)
                val metadata = StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .setCustomMetadata("creatorId", userId)
                    .setCustomMetadata("postId", postId)
                    .setCustomMetadata("width", prepared.width.toString())
                    .setCustomMetadata("height", prepared.height.toString())
                    .build()
                val uploadTask = storageRef.putFile(Uri.fromFile(prepared.file), metadata)
                uploadTask.addOnProgressListener { snap ->
                    if (snap.totalByteCount > 0L) {
                        val frac = snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                        onProgress?.invoke(0.35f + (frac.coerceIn(0f, 1f) * 0.55f))
                    }
                }
                uploadTask.await()
                onProgress?.invoke(0.95f)
                storageRef.downloadUrl.await().toString()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Firebase Storage upload skipped/fallback for $storagePath: ${e.message}")
                null
            }

            onProgress?.invoke(1.0f)

            val aspectRatio = if (prepared.width > 0 && prepared.height > 0) {
                (prepared.width.toFloat() / prepared.height.toFloat()).coerceIn(0.4f, 3.0f)
            } else {
                4f / 3f
            }

            Result.success(
                UploadedPhotoPostAsset(
                    imageUrl = downloadUrl ?: localFileUri,
                    storagePath = storagePath,
                    localCacheUri = localFileUri,
                    mimeType = "image/jpeg",
                    width = prepared.width,
                    height = prepared.height,
                    imageAspectRatio = aspectRatio,
                    compressedBytes = prepared.file.length(),
                    uploadedToFirebaseStorage = downloadUrl != null
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Community post image compression/upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun deletePhotoPostStorageAssetIfPresent(
        context: Context?,
        imageUrl: String?,
        storagePath: String?
    ) = withContext(Dispatchers.IO) {
        val cleanPath = storagePath?.trim().orEmpty()
        if (cleanPath.isNotBlank() && VizmoMediaCdnManager.isBunnyCdnUrl(imageUrl)) {
            runCatching {
                VizmoMediaCdnManager.deleteBunnyStorageFileIfApplicable(cleanPath)
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.d(TAG, "Bunny CDN delete skipped for $cleanPath: ${err.message}")
            }
        } else if (cleanPath.isNotBlank()) {
            runCatching {
                FirebaseStorage.getInstance().reference.child(cleanPath).delete().await()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.d(TAG, "Storage delete skipped for $cleanPath: ${err.message}")
            }
        } else if (LiveReplayStorageAndDownloadManager.isFirebaseStorageUrl(imageUrl)) {
            runCatching {
                FirebaseStorage.getInstance().getReferenceFromUrl(imageUrl!!).delete().await()
            }.onFailure { err ->
                if (err is CancellationException) throw err
                Log.d(TAG, "Storage URL delete skipped: ${err.message}")
            }
        }

        if (context != null && !imageUrl.isNullOrBlank() && imageUrl.startsWith("file://")) {
            runCatching {
                val file = File(Uri.parse(imageUrl).path ?: return@runCatching)
                if (file.exists() && file.absolutePath.startsWith(context.filesDir.absolutePath)) {
                    file.delete()
                }
            }
        }
    }

    private data class PreparedJpegResult(
        val file: File,
        val width: Int,
        val height: Int
    )

    private fun readExifRotationDegrees(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val exif = ExifInterface(input)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)
    }

    private fun prepareCompressedJpegFile(
        context: Context,
        postId: String,
        sourceUri: Uri
    ): PreparedJpegResult? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var inSampleSize = 1
        while ((origW / inSampleSize) > MAX_UPLOAD_DIMENSION * 2 || (origH / inSampleSize) > MAX_UPLOAD_DIMENSION * 2) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val decoded = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotationDegrees = readExifRotationDegrees(context, sourceUri)
        val oriented = if (rotationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
            val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            if (rotated !== decoded) runCatching { decoded.recycle() }
            rotated
        } else {
            decoded
        }

        val maxSide = maxOf(oriented.width, oriented.height)
        val scaled = if (maxSide > MAX_UPLOAD_DIMENSION) {
            val scale = MAX_UPLOAD_DIMENSION.toFloat() / maxSide.toFloat()
            val targetW = (oriented.width * scale).toInt().coerceAtLeast(1)
            val targetH = (oriented.height * scale).toInt().coerceAtLeast(1)
            val resized = Bitmap.createScaledBitmap(oriented, targetW, targetH, true)
            if (resized !== oriented) runCatching { oriented.recycle() }
            resized
        } else {
            oriented
        }

        val finalWidth = scaled.width
        val finalHeight = scaled.height

        return try {
            val baos = ByteArrayOutputStream()
            var quality = 78
            scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            while (baos.size() > TARGET_MAX_BYTES && quality > 58) {
                baos.reset()
                quality -= 8
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            }

            val dir = File(context.filesDir, "community_posts").apply { if (!exists()) mkdirs() }
            val safeName = postId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "post_${System.currentTimeMillis()}" }
            val outFile = File(dir, "$safeName.jpg")
            FileOutputStream(outFile).use { fos ->
                fos.write(baos.toByteArray())
                fos.flush()
            }
            PreparedJpegResult(file = outFile, width = finalWidth, height = finalHeight)
        } finally {
            runCatching { scaled.recycle() }
        }
    }
}
