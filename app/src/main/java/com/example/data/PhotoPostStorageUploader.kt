package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class UploadedPhotoPostAsset(
    val imageUrl: String,
    val storagePath: String,
    val localCacheUri: String,
    val mimeType: String,
    val uploadedToFirebaseStorage: Boolean
)

/**
 * Validates JPEG/PNG/WebP images chosen through the zero-permission Android Photo Picker,
 * copies them into an app-private cache file, and uploads them to Firebase Storage at
 * `posts/{userId}/{postId}` so creators can publish high-resolution Photo Posts seamlessly.
 */
object PhotoPostStorageUploader {

    private const val TAG = "VizmoPhotoPostStorage"
    private const val MAX_UPLOAD_DIMENSION = 1920
    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp"
    )

    fun buildStoragePath(userId: String, postId: String, extension: String = "jpg"): String {
        val cleanUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "creator" }
        val cleanPost = postId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "post" }
        val cleanExt = extension.lowercase().takeIf { it in setOf("jpg", "jpeg", "png", "webp") } ?: "jpg"
        return "posts/$cleanUser/$cleanPost.$cleanExt"
    }

    fun isSupportedImageMimeType(mimeType: String?): Boolean {
        val normalized = mimeType?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank()) return true // Allow unknown content URI MIME if decodable as Bitmap
        return normalized in ALLOWED_MIME_TYPES
    }

    suspend fun uploadPhotoPostImage(
        context: Context,
        userId: String,
        postId: String,
        sourceUri: Uri
    ): Result<UploadedPhotoPostAsset> = withContext(Dispatchers.IO) {
        try {
            val rawMime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull()
            if (!isSupportedImageMimeType(rawMime)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please choose a JPEG, PNG, or WebP image.")
                )
            }

            // Decode with bounded size and persist a clean local copy (ensures <= 1920px & fast uploads)
            val cachedFile = prepareCachedImageFile(context, postId, sourceUri, rawMime)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Unable to read the selected image. Please pick another JPEG, PNG, or WebP photo.")
                )

            val extension = cachedFile.extension.ifBlank { "jpg" }
            val resolvedMime = when (extension.lowercase()) {
                "png" -> "image/png"
                "webp" -> "image/webp"
                else -> "image/jpeg"
            }
            val storagePath = buildStoragePath(userId, postId, extension)
            val localFileUri = Uri.fromFile(cachedFile).toString()

            // Upload to Firebase Storage at posts/{userId}/{postId}.{ext}
            val downloadUrl = try {
                val storageRef = FirebaseStorage.getInstance().reference.child(storagePath)
                val metadata = StorageMetadata.Builder()
                    .setContentType(resolvedMime)
                    .setCustomMetadata("creatorId", userId)
                    .setCustomMetadata("postId", postId)
                    .build()
                storageRef.putFile(Uri.fromFile(cachedFile), metadata).await()
                storageRef.downloadUrl.await().toString()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // If Firebase Storage bucket isn't yet initialized or offline, fall back cleanly
                // to the persisted app-local file URI so the Photo Post never dead-ends.
                Log.w(TAG, "Firebase Storage upload skipped/fallback for $storagePath: ${e.message}")
                null
            }

            Result.success(
                UploadedPhotoPostAsset(
                    imageUrl = downloadUrl ?: localFileUri,
                    storagePath = storagePath,
                    localCacheUri = localFileUri,
                    mimeType = resolvedMime,
                    uploadedToFirebaseStorage = downloadUrl != null
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Photo post image preparation failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun deletePhotoPostStorageAssetIfPresent(
        context: Context?,
        imageUrl: String?,
        storagePath: String?
    ) = withContext(Dispatchers.IO) {
        val cleanPath = storagePath?.trim().orEmpty()
        if (cleanPath.isNotBlank()) {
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

        // Remove app-private cache file if present
        if (context != null && !imageUrl.isNullOrBlank() && imageUrl.startsWith("file://")) {
            runCatching {
                val file = File(Uri.parse(imageUrl).path ?: return@runCatching)
                if (file.exists() && file.absolutePath.startsWith(context.filesDir.absolutePath)) {
                    file.delete()
                }
            }
        }
    }

    private fun prepareCachedImageFile(
        context: Context,
        postId: String,
        sourceUri: Uri,
        rawMime: String?
    ): File? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var inSampleSize = 1
        while ((origW / inSampleSize) > MAX_UPLOAD_DIMENSION || (origH / inSampleSize) > MAX_UPLOAD_DIMENSION) {
            inSampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
        val bitmap = context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val dir = File(context.filesDir, "photo_posts").apply { if (!exists()) mkdirs() }
        val formatAndExt = when (rawMime?.lowercase()) {
            "image/png" -> Bitmap.CompressFormat.PNG to "png"
            "image/webp" -> {
                val webpFormat = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                webpFormat to "webp"
            }
            else -> Bitmap.CompressFormat.JPEG to "jpg"
        }
        val safeName = postId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "post_${System.currentTimeMillis()}" }
        val outFile = File(dir, "$safeName.${formatAndExt.second}")
        return try {
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(formatAndExt.first, 88, fos)
                fos.flush()
            }
            outFile
        } finally {
            runCatching { bitmap.recycle() }
        }
    }
}
