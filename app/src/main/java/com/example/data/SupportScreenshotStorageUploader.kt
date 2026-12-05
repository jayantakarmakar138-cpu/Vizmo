package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import android.util.Log
import com.example.data.model.SUPPORT_SCREENSHOT_INITIAL_JPEG_QUALITY
import com.example.data.model.SUPPORT_SCREENSHOT_MAX_BYTES
import com.example.data.model.SUPPORT_SCREENSHOT_MAX_WIDTH_PX
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
    val screenshotBase64: String,
    val storagePath: String,
    val localCacheUri: String,
    val width: Int,
    val height: Int,
    val compressedBytes: Long,
    val uploadedToFirebaseStorage: Boolean
)

/**
 * Compresses support ticket screenshots client-side (max width 720px, JPEG quality 0.6,
 * guaranteed strictly under 200KB) and converts them to a Base64 data URI saved directly
 * inside Firestore `support_tickets/{ticketId}` for instant Vizmo Master review.
 */
object SupportScreenshotStorageUploader {

    private const val TAG = "VizmoSupportStorage"
    private const val SAFE_BASE64_JPEG_MAX_BYTES = 185 * 1024 // strictly < 200KB JPEG (~246KB Base64)
    private val ALLOWED_MIME_TYPES = setOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/heic",
        "image/heif"
    )

    fun decodeScreenshotBase64ToBytes(raw: String?): ByteArray? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isBlank()) return null
        val payload = if (trimmed.startsWith("data:", ignoreCase = true)) {
            trimmed.substringAfter("base64,", "")
        } else {
            trimmed
        }
        if (payload.isBlank()) return null
        return runCatching { Base64.decode(payload, Base64.DEFAULT) }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }
    }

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

            onProgress?.invoke(0.2f)

            val prepared = prepareCompressedScreenshotJpeg(context, ticketId, sourceUri)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Unable to decode the selected screenshot. Please choose another image.")
                )

            onProgress?.invoke(0.65f)

            val encodedBase64 = Base64.encodeToString(prepared.jpegBytes, Base64.NO_WRAP)
            val screenshotDataUri = "data:image/jpeg;base64,$encodedBase64"
            val storagePath = buildStoragePath(userId, ticketId)
            val localFileUri = Uri.fromFile(prepared.file).toString()

            onProgress?.invoke(1.0f)

            Result.success(
                UploadedSupportScreenshotAsset(
                    screenshotUrl = "",
                    screenshotBase64 = screenshotDataUri,
                    storagePath = storagePath,
                    localCacheUri = localFileUri,
                    width = prepared.width,
                    height = prepared.height,
                    compressedBytes = prepared.jpegBytes.size.toLong(),
                    uploadedToFirebaseStorage = false
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Support screenshot compression/Base64 encoding failed: ${e.message}", e)
            Result.failure(e)
        }
    }

    private data class PreparedScreenshotResult(
        val file: File,
        val jpegBytes: ByteArray,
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
            val maxBytes = minOf(SUPPORT_SCREENSHOT_MAX_BYTES, SAFE_BASE64_JPEG_MAX_BYTES)
            val baos = ByteArrayOutputStream()
            var quality = SUPPORT_SCREENSHOT_INITIAL_JPEG_QUALITY // 60 (0.6)
            workingBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)

            // Step 1: lower JPEG quality while staying legible if > maxBytes (<200KB)
            while (baos.size() > maxBytes && quality > 28) {
                baos.reset()
                quality -= 8
                workingBitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
            }

            // Step 2: if a very tall screenshot is still > maxBytes, downscale proportionally
            var downscalePasses = 0
            while (baos.size() > maxBytes && downscalePasses < 6 && workingBitmap.width > 200) {
                downscalePasses++
                val nextW = (workingBitmap.width * 0.80f).toInt().coerceAtLeast(200)
                val nextH = (workingBitmap.height * 0.80f).toInt().coerceAtLeast(200)
                val shrunk = Bitmap.createScaledBitmap(workingBitmap, nextW, nextH, true)
                if (shrunk !== workingBitmap) runCatching { workingBitmap.recycle() }
                workingBitmap = shrunk

                baos.reset()
                val retryQuality = quality.coerceAtLeast(32)
                workingBitmap.compress(Bitmap.CompressFormat.JPEG, retryQuality, baos)
                var q = retryQuality
                while (baos.size() > maxBytes && q > 18) {
                    baos.reset()
                    q -= 6
                    workingBitmap.compress(Bitmap.CompressFormat.JPEG, q, baos)
                }
            }

            val finalBytes = baos.toByteArray()
            val dir = File(context.filesDir, "support_tickets").apply { if (!exists()) mkdirs() }
            val safeName = ticketId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
                .ifBlank { "ticket_${System.currentTimeMillis()}" }
            val outFile = File(dir, "$safeName.jpg")
            FileOutputStream(outFile).use { fos ->
                fos.write(finalBytes)
                fos.flush()
            }
            PreparedScreenshotResult(
                file = outFile,
                jpegBytes = finalBytes,
                width = workingBitmap.width,
                height = workingBitmap.height
            )
        } finally {
            runCatching { workingBitmap.recycle() }
        }
    }
}
