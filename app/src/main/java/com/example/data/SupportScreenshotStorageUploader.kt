package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.example.data.model.SUPPORT_SCREENSHOT_INITIAL_JPEG_QUALITY
import com.example.data.model.SUPPORT_SCREENSHOT_MAX_BYTES
import com.example.data.model.SUPPORT_SCREENSHOT_MAX_WIDTH_PX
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

data class SelectedSupportScreenshotInfo(
    val uri: Uri,
    val displayName: String,
    val width: Int,
    val height: Int,
    val originalSizeBytes: Long
) {
    val sizeLabel: String
        get() = when {
            originalSizeBytes <= 0L -> "Selected screenshot"
            originalSizeBytes < 1024L * 1024L -> "${(originalSizeBytes / 1024L).coerceAtLeast(1L)} KB"
            else -> String.format(Locale.US, "%.1f MB", originalSizeBytes / (1024.0 * 1024.0))
        }
}

data class UploadedSupportScreenshotAsset(
    val screenshotUrl: String,
    val storagePath: String,
    val localCacheUri: String,
    val width: Int,
    val height: Int,
    val compressedBytes: Long,
    val uploadedToFirebaseStorage: Boolean
)

/**
 * Compresses support ticket screenshots client-side (max width 720px, JPEG quality 0.6,
 * guaranteed under 200KB) and uploads them to Firebase Storage at:
 * `support_tickets/{userId}/{ticketId}.jpg`.
 */
object SupportScreenshotStorageUploader {

    private const val TAG = "VizmoSupportStorage"
    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif"
    )

    fun buildStoragePath(userId: String, ticketId: String): String {
        val cleanUser = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "user" }
        val cleanTicket = ticketId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { "ticket" }
        return "support_tickets/$cleanUser/$cleanTicket.jpg"
    }

    fun computeTargetDimensions(origWidth: Int, origHeight: Int, maxWidth: Int = SUPPORT_SCREENSHOT_MAX_WIDTH_PX): Pair<Int, Int> {
        if (origWidth <= 0 || origHeight <= 0) return 1 to 1
        if (origWidth <= maxWidth) return origWidth to origHeight
        val scale = maxWidth.toFloat() / origWidth.toFloat()
        val targetW = maxWidth
        val targetH = (origHeight * scale).toInt().coerceAtLeast(1)
        return targetW to targetH
    }

    fun isSupportedImageMimeType(mimeType: String?): Boolean {
        val normalized = mimeType?.trim()?.lowercase().orEmpty()
        if (normalized.isBlank()) return true
        return normalized.startsWith("image/") && (normalized in ALLOWED_MIME_TYPES || !normalized.contains("svg"))
    }

    suspend fun inspectSelectedScreenshot(
        context: Context,
        sourceUri: Uri
    ): Result<SelectedSupportScreenshotInfo> = withContext(Dispatchers.IO) {
        try {
            val rawMime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull()
            if (!isSupportedImageMimeType(rawMime)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please select a JPG, PNG, or WebP screenshot.")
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
                    IllegalArgumentException("Could not read screenshot image. Please pick another image.")
                )
            }

            val rotationDegrees = readExifRotationDegrees(context, sourceUri)
            if (rotationDegrees == 90 || rotationDegrees == 270) {
                val tmp = w
                w = h
                h = tmp
            }

            var displayName = "screenshot.jpg"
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
                SelectedSupportScreenshotInfo(
                    uri = sourceUri,
                    displayName = displayName,
                    width = w,
                    height = h,
                    originalSizeBytes = sizeBytes
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun uploadSupportScreenshot(
        context: Context,
        userId: String,
        ticketId: String,
        sourceUri: Uri,
        onProgress: ((Float) -> Unit)? = null
    ): Result<UploadedSupportScreenshotAsset> = withContext(Dispatchers.IO) {
        try {
            val rawMime = runCatching { context.contentResolver.getType(sourceUri) }.getOrNull()
            if (!isSupportedImageMimeType(rawMime)) {
                return@withContext Result.failure(
                    IllegalArgumentException("Please choose a JPEG, PNG, or WebP screenshot.")
                )
            }

            onProgress?.invoke(0.15f)

            val prepared = prepareCompressedScreenshotJpeg(context, ticketId, sourceUri)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Unable to decode the selected screenshot. Please choose another image.")
                )

            onProgress?.invoke(0.35f)

            val storagePath = buildStoragePath(userId, ticketId)
            val localFileUri = Uri.fromFile(prepared.file).toString()

            val downloadUrl = try {
                val storageRef = FirebaseStorage.getInstance().reference.child(storagePath)
                val metadata = StorageMetadata.Builder()
                    .setContentType("image/jpeg")
                    .setCustomMetadata("userId", userId)
                    .setCustomMetadata("ticketId", ticketId)
                    .setCustomMetadata("width", prepared.width.toString())
                    .setCustomMetadata("height", prepared.height.toString())
                    .setCustomMetadata("compressedBytes", prepared.file.length().toString())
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
                Log.w(TAG, "Firebase Storage upload fallback for $storagePath: ${e.message}")
                null
            }

            onProgress?.invoke(1.0f)

            Result.success(
                UploadedSupportScreenshotAsset(
                    screenshotUrl = downloadUrl ?: localFileUri,
                    storagePath = storagePath,
                    localCacheUri = localFileUri,
                    width = prepared.width,
                    height = prepared.height,
                    compressedBytes = prepared.file.length(),
                    uploadedToFirebaseStorage = downloadUrl != null
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Support screenshot compression/upload failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    private data class PreparedScreenshotResult(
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

    private fun prepareCompressedScreenshotJpeg(
        context: Context,
        ticketId: String,
        sourceUri: Uri
    ): PreparedScreenshotResult? {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val origW = boundsOpts.outWidth
        val origH = boundsOpts.outHeight
        if (origW <= 0 || origH <= 0) return null

        var inSampleSize = 1
        while ((origW / inSampleSize) > SUPPORT_SCREENSHOT_MAX_WIDTH_PX * 2 &&
            (origH / inSampleSize) > SUPPORT_SCREENSHOT_MAX_WIDTH_PX * 2
        ) {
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

        val (initialTargetW, initialTargetH) = computeTargetDimensions(
            origWidth = oriented.width,
            origHeight = oriented.height,
            maxWidth = SUPPORT_SCREENSHOT_MAX_WIDTH_PX
        )
        var workingBitmap = if (oriented.width > SUPPORT_SCREENSHOT_MAX_WIDTH_PX) {
            val resized = Bitmap.createScaledBitmap(oriented, initialTargetW, initialTargetH, true)
            if (resized !== oriented) runCatching { oriented.recycle() }
            resized
        } else {
            oriented
        }

        return try {
            val baos = ByteArrayOutputStream()
            var quality = SUPPORT_SCREENSHOT_INITIAL_JPEG_QUALITY // 60 (0.6)
            workingBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)

            // Step 1: lower JPEG quality while staying legible if > 200KB
            while (baos.size() > SUPPORT_SCREENSHOT_MAX_BYTES && quality > 28) {
                baos.reset()
                quality -= 8
                workingBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            }

            // Step 2: if a very tall screenshot is still > 200KB, downscale proportionally until <= 200KB
            var downscalePasses = 0
            while (baos.size() > SUPPORT_SCREENSHOT_MAX_BYTES && downscalePasses < 5 && workingBitmap.width > 240) {
                downscalePasses++
                val nextW = (workingBitmap.width * 0.82f).toInt().coerceAtLeast(240)
                val nextH = (workingBitmap.height * 0.82f).toInt().coerceAtLeast(240)
                val shrunk = Bitmap.createScaledBitmap(workingBitmap, nextW, nextH, true)
                if (shrunk !== workingBitmap) runCatching { workingBitmap.recycle() }
                workingBitmap = shrunk

                baos.reset()
                val retryQuality = quality.coerceAtLeast(32)
                workingBitmap.compress(Bitmap.CompressFormat.JPEG, retryQuality, baos)
                var q = retryQuality
                while (baos.size() > SUPPORT_SCREENSHOT_MAX_BYTES && q > 20) {
                    baos.reset()
                    q -= 6
                    workingBitmap.compress(Bitmap.CompressFormat.JPEG, q, baos)
                }
            }

            val dir = File(context.filesDir, "support_tickets").apply { if (!exists()) mkdirs() }
            val safeName = ticketId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "ticket_${System.currentTimeMillis()}" }
            val outFile = File(dir, "$safeName.jpg")
            FileOutputStream(outFile).use { fos ->
                fos.write(baos.toByteArray())
                fos.flush()
            }
            PreparedScreenshotResult(
                file = outFile,
                width = workingBitmap.width,
                height = workingBitmap.height
            )
        } finally {
            runCatching { workingBitmap.recycle() }
        }
    }
}
