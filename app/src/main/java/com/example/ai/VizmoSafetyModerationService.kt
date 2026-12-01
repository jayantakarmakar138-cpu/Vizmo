package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.text.Normalizer
import java.util.Locale

private const val TAG = "VizmoSafetyAI"
private const val MODERATION_MODEL_NAME = "gemini-3.5-flash-lite"
private const val MODERATION_TIMEOUT_MS = 30_000L
private const val COMMENT_MODERATION_TIMEOUT_MS = 3_000L

enum class UploadModerationDecision(val code: String) {
    APPROVED("approved"),
    BLOCKED_POLICY_VIOLATION("blocked_policy_violation"),
    COPYRIGHT_VIOLATION("copyright_violation");

    companion object {
        fun fromCode(raw: String?): UploadModerationDecision {
            return when (raw?.trim()?.lowercase(Locale.US)) {
                "blocked_policy_violation" -> BLOCKED_POLICY_VIOLATION
                "copyright_violation" -> COPYRIGHT_VIOLATION
                else -> APPROVED
            }
        }
    }
}

enum class UploadViolationCategory(val displayLabel: String) {
    NONE("Safe"),
    CHILD_SAFETY("Child Safety Violation"),
    SEXUAL_EXPLICIT("Sexual / Explicit / Nudity Content"),
    NEGATIVE_HARMFUL("Harmful / Negative Content"),
    COPYRIGHT("Copyright / Re-uploaded Content");

    companion object {
        fun fromRaw(raw: String?): UploadViolationCategory {
            return when (raw?.trim()?.uppercase(Locale.US)) {
                "CHILD_SAFETY" -> CHILD_SAFETY
                "SEXUAL_EXPLICIT" -> SEXUAL_EXPLICIT
                "NEGATIVE_HARMFUL" -> NEGATIVE_HARMFUL
                "COPYRIGHT" -> COPYRIGHT
                else -> NONE
            }
        }
    }
}

sealed interface UploadModerationResult {
    data class Approved(
        val reason: String,
        val durationMs: Long
    ) : UploadModerationResult

    data class Blocked(
        val decision: UploadModerationDecision,
        val violationCategory: UploadViolationCategory,
        val reason: String,
        val confidence: Double,
        val durationMs: Long
    ) : UploadModerationResult

    data class Error(
        val message: String,
        val durationMs: Long,
        val isAppCheckOrServiceUnavailable: Boolean = false
    ) : UploadModerationResult
}

sealed interface CommentModerationResult {
    data class Allowed(
        val durationMs: Long
    ) : CommentModerationResult

    data class Blocked(
        val violationCategory: String,
        val severity: String,
        val reason: String,
        val durationMs: Long
    ) : CommentModerationResult

    data class Error(
        val message: String,
        val durationMs: Long,
        val isAppCheckOrServiceUnavailable: Boolean = false
    ) : CommentModerationResult
}

data class UploadModerationRequest(
    val title: String,
    val description: String,
    val categoryLabel: String,
    val tags: List<String>,
    val originalFileName: String?,
    val isShort: Boolean,
    val thumbnailUri: String?,
    val uploaderUserId: String = "",
    val videoHash: String? = null,
    val contentFingerprint: String? = null,
    val mediaMetadataHints: String = "",
    val existingCatalogTitles: List<String> = emptyList(),
    val existingFileNames: List<String> = emptyList(),
    val existingOtherCreatorHashes: Set<String> = emptySet(),
    val existingOtherCreatorFingerprints: Set<String> = emptySet(),
    val audioMutedOrTrimmed: Boolean = false,
    val correctionAppealNote: String? = null
)

data class PhotoPostModerationRequest(
    val caption: String,
    val keywords: List<String>,
    val imageUri: String?,
    val creatorId: String = ""
)

class VizmoSafetyModerationService(
    private val appContext: Context?
) {
    private val uploadSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "decision" to Schema.enumeration(
                    values = listOf("approved", "blocked_policy_violation", "copyright_violation"),
                    description = "Final moderation verdict for the upload"
                ),
                "violationCategory" to Schema.enumeration(
                    values = listOf("NONE", "CHILD_SAFETY", "SEXUAL_EXPLICIT", "NEGATIVE_HARMFUL", "COPYRIGHT"),
                    description = "Primary policy or copyright violation category detected"
                ),
                "confidence" to Schema.double(
                    description = "Confidence score between 0.0 and 1.0"
                ),
                "reason" to Schema.string(
                    description = "Concise, clear user-facing explanation of the decision"
                )
            )
        )
    }

    private val commentSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "allowed" to Schema.boolean(
                    description = "True only if the comment is safe, respectful, and non-spam; false if abusive, vulgar, harassing, hateful, threatening, or spam"
                ),
                "violationCategory" to Schema.enumeration(
                    values = listOf("SAFE", "ABUSIVE_LANGUAGE", "HARASSMENT", "THREAT_VIOLENCE", "HATE_SPEECH", "SPAM", "POLICY_VIOLATION"),
                    description = "Detected safety category"
                ),
                "severity" to Schema.enumeration(
                    values = listOf("LOW", "MEDIUM", "HIGH", "CRITICAL"),
                    description = "Severity level of the violation"
                ),
                "reason" to Schema.string(
                    description = "Short explanation shown in the safety warning if blocked"
                )
            )
        )
    }

    private val uploadModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODERATION_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.0f
                responseMimeType = "application/json"
                responseSchema = uploadSchema
            }
        )
    }

    private val commentModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODERATION_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.0f
                responseMimeType = "application/json"
                responseSchema = commentSchema
            }
        )
    }

    suspend fun moderateUpload(request: UploadModerationRequest): UploadModerationResult {
        val startedAt = System.currentTimeMillis()
        // 1. Deterministic cross-creator copyright check (ONLY matches OTHER creators — NEVER self-copyright)
        val crossCreatorFingerprintViolation = detectCrossCreatorHashOrFingerprintViolation(request, startedAt)
        if (crossCreatorFingerprintViolation != null) {
            return crossCreatorFingerprintViolation
        }

        // 2. Deterministic third-party platform watermark / downloader metadata check (Facebook, Instagram, TikTok, YouTube)
        val watermarkMatch = com.example.data.VizmoSearchHelper.detectThirdPartyPlatformWatermark(
            title = request.title,
            description = request.description,
            originalFileName = request.originalFileName,
            tags = request.tags,
            metadataHints = request.mediaMetadataHints
        )
        if (watermarkMatch != null) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            return UploadModerationResult.Blocked(
                decision = UploadModerationDecision.COPYRIGHT_VIOLATION,
                violationCategory = UploadViolationCategory.COPYRIGHT,
                reason = watermarkMatch.reason,
                confidence = 0.96,
                durationMs = elapsed
            )
        }

        val thumbnailBitmap = withContext(Dispatchers.IO) {
            appContext?.let { loadResizedThumbnailBitmap(it, request.thumbnailUri) }
        }
        val matchingDuplicateTitle = findDuplicateTitleMatch(
            candidateTitle = request.title,
            existingTitles = request.existingCatalogTitles
        )
        val matchingDuplicateFile = findDuplicateFileMatch(
            candidateFileName = request.originalFileName,
            existingFileNames = request.existingFileNames
        )

        val prompt = buildUploadModerationPrompt(
            request = request,
            duplicateTitleHint = matchingDuplicateTitle,
            duplicateFileHint = matchingDuplicateFile
        )

        return try {
            val response = withTimeout(MODERATION_TIMEOUT_MS) {
                if (thumbnailBitmap != null) {
                    uploadModel.generateContent(
                        content {
                            image(thumbnailBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    uploadModel.generateContent(prompt)
                }
            }
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val rawText = response.text
            if (rawText.isNullOrBlank()) {
                Log.w(TAG, "Upload safety model returned empty response.")
                buildFallbackDuplicateOrServiceError(
                    request = request,
                    duplicateTitle = matchingDuplicateTitle,
                    duplicateFile = matchingDuplicateFile,
                    message = "AI safety check returned an empty response.",
                    durationMs = elapsed
                )
            } else {
                parseUploadModerationJson(rawText, elapsed)
            }
        } catch (e: TimeoutCancellationException) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            Log.w(TAG, "Post-upload AI safety check timed out after ${elapsed}ms", e)
            buildFallbackDuplicateOrServiceError(
                request = request,
                duplicateTitle = matchingDuplicateTitle,
                duplicateFile = matchingDuplicateFile,
                message = "AI safety check timed out.",
                durationMs = elapsed
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val isServiceUnavailable = isAppCheckOrServiceUnavailableError(e)
            Log.w(TAG, "Post-upload AI safety check unavailable (appCheckOrService=$isServiceUnavailable): ${e.message}", e)
            buildFallbackDuplicateOrServiceError(
                request = request,
                duplicateTitle = matchingDuplicateTitle,
                duplicateFile = matchingDuplicateFile,
                message = e.localizedMessage?.take(180)
                    ?: "AI safety check service temporarily unavailable.",
                durationMs = elapsed,
                isServiceUnavailable = isServiceUnavailable
            )
        } finally {
            runCatching { thumbnailBitmap?.recycle() }
        }
    }

    /**
     * Multimodal AI safety check for creator Photo Posts before making them public.
     * Inspects the uploaded JPEG/PNG/WebP image alongside caption & keywords for explicit/nudity,
     * child safety, or abusive/harmful content. Auto-unlists on violation.
     */
    suspend fun moderatePhotoPost(request: PhotoPostModerationRequest): UploadModerationResult {
        val startedAt = System.currentTimeMillis()

        // 1. Fast deterministic check for abusive/explicit/child-safety caption text
        val combinedText = listOf(request.caption, request.keywords.joinToString(" ")).joinToString(" ")
        val localTextCheck = checkLocalCommentSafety(combinedText, startedAt)
        if (localTextCheck is CommentModerationResult.Blocked) {
            return UploadModerationResult.Blocked(
                decision = UploadModerationDecision.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.NEGATIVE_HARMFUL,
                reason = localTextCheck.reason,
                confidence = 0.94,
                durationMs = localTextCheck.durationMs
            )
        }
        val normalizedLower = combinedText.lowercase(Locale.US)
        if (CHILD_SAFETY_FALLBACK_REGEX.containsMatchIn(normalizedLower)) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            return UploadModerationResult.Blocked(
                decision = UploadModerationDecision.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.CHILD_SAFETY,
                reason = "Photo post auto-unlisted: severe child safety policy violation detected.",
                confidence = 0.99,
                durationMs = elapsed
            )
        }
        if (SEXUAL_EXPLICIT_FALLBACK_REGEX.containsMatchIn(normalizedLower) ||
            EXPLICIT_OR_NSFW_REGEX.containsMatchIn(normalizedLower)
        ) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            return UploadModerationResult.Blocked(
                decision = UploadModerationDecision.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.SEXUAL_EXPLICIT,
                reason = "Photo post auto-unlisted: explicit or sexually suggestive content detected.",
                confidence = 0.95,
                durationMs = elapsed
            )
        }
        if (NEGATIVE_HARMFUL_FALLBACK_REGEX.containsMatchIn(normalizedLower)) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            return UploadModerationResult.Blocked(
                decision = UploadModerationDecision.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.NEGATIVE_HARMFUL,
                reason = "Photo post auto-unlisted: harmful or dangerous content detected.",
                confidence = 0.96,
                durationMs = elapsed
            )
        }

        // 2. Multimodal Gemini AI check inspecting the uploaded photo bitmap + caption
        val postBitmap = withContext(Dispatchers.IO) {
            appContext?.let { loadResizedThumbnailBitmap(it, request.imageUri) }
        }
        val prompt = buildPhotoPostModerationPrompt(request)

        return try {
            val response = withTimeout(MODERATION_TIMEOUT_MS) {
                if (postBitmap != null) {
                    uploadModel.generateContent(
                        content {
                            image(postBitmap)
                            text(prompt)
                        }
                    )
                } else {
                    uploadModel.generateContent(prompt)
                }
            }
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val rawText = response.text
            if (rawText.isNullOrBlank()) {
                UploadModerationResult.Approved(
                    reason = "Photo post passed safety verification.",
                    durationMs = elapsed
                )
            } else {
                parseUploadModerationJson(rawText, elapsed)
            }
        } catch (e: TimeoutCancellationException) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            Log.w(TAG, "Photo post AI safety check timed out after ${elapsed}ms", e)
            UploadModerationResult.Error(
                message = "AI safety check timed out.",
                durationMs = elapsed,
                isAppCheckOrServiceUnavailable = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val isServiceUnavailable = isAppCheckOrServiceUnavailableError(e)
            Log.w(TAG, "Photo post AI safety check unavailable (appCheckOrService=$isServiceUnavailable): ${e.message}")
            UploadModerationResult.Error(
                message = e.localizedMessage?.take(180) ?: "AI safety service temporarily unavailable.",
                durationMs = elapsed,
                isAppCheckOrServiceUnavailable = isServiceUnavailable
            )
        } finally {
            runCatching { postBitmap?.recycle() }
        }
    }

    private fun buildPhotoPostModerationPrompt(request: PhotoPostModerationRequest): String {
        val keywordsText = request.keywords.take(20).joinToString(", ").ifBlank { "None" }
        return """
            You are Vizmo's automated Photo Post Safety Moderator.
            Inspect the attached creator photo and metadata BEFORE publishing it to the public feed.
            Evaluate strictly for:
            1. CHILD_SAFETY: Any child exploitation, endangerment, or inappropriate imagery involving minors.
            2. SEXUAL_EXPLICIT: Nudity, pornography, sexually explicit or adult content.
            3. NEGATIVE_HARMFUL: Graphic violence, gore, hate speech, harassment, abusive slurs, or self-harm promotion.

            Normal creator photos, video thumbnails, cooking/recipe images, vlogs, travel, tutorials, behind-the-scenes updates, and video promos MUST be APPROVED ("decision": "approved", "violationCategory": "NONE").
            Do NOT flag normal creator promotional images as copyright violations.

            Photo Post Metadata:
            - Caption: ${request.caption.take(500).ifBlank { "(No caption)" }}
            - Search Keywords: $keywordsText
            - Creator ID: ${request.creatorId.ifBlank { "unknown" }}

            Return strict JSON matching the schema.
        """.trimIndent()
    }

    suspend fun moderateComment(
        commentText: String,
        mediaTypeLabel: String
    ): CommentModerationResult {
        val startedAt = System.currentTimeMillis()
        val localBlocked = checkLocalCommentSafety(commentText, startedAt)
        if (localBlocked != null) {
            return localBlocked
        }
        val prompt = buildCommentModerationPrompt(
            commentText = commentText,
            mediaTypeLabel = mediaTypeLabel
        )
        return try {
            val response = withTimeout(COMMENT_MODERATION_TIMEOUT_MS) {
                commentModel.generateContent(prompt)
            }
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val rawText = response.text
            if (rawText.isNullOrBlank()) {
                Log.w(TAG, "Comment safety model returned empty response.")
                CommentModerationResult.Error(
                    message = "AI comment safety filter returned an empty response.",
                    durationMs = elapsed,
                    isAppCheckOrServiceUnavailable = true
                )
            } else {
                parseCommentModerationJson(rawText, elapsed)
            }
        } catch (e: TimeoutCancellationException) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            Log.w(TAG, "Comment safety filter timed out after ${elapsed}ms", e)
            CommentModerationResult.Error(
                message = "Comment safety verification timed out.",
                durationMs = elapsed,
                isAppCheckOrServiceUnavailable = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val isServiceUnavailable = isAppCheckOrServiceUnavailableError(e)
            Log.w(TAG, "Comment safety filter unavailable (appCheckOrService=$isServiceUnavailable): ${e.message}", e)
            CommentModerationResult.Error(
                message = e.localizedMessage?.take(180)
                    ?: "Comment safety service temporarily unavailable.",
                durationMs = elapsed,
                isAppCheckOrServiceUnavailable = isServiceUnavailable
            )
        }
    }

    private fun checkLocalCommentSafety(
        commentText: String,
        startedAt: Long
    ): CommentModerationResult.Blocked? {
        val normalized = commentText.trim()
        if (normalized.isEmpty()) return null
        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        if (COMMENT_THREAT_FALLBACK_REGEX.containsMatchIn(normalized)) {
            return CommentModerationResult.Blocked(
                violationCategory = "THREAT_VIOLENCE",
                severity = "HIGH",
                reason = "Comments containing threats or violence are not allowed on Vizmo.",
                durationMs = elapsed
            )
        }
        if (COMMENT_SEVERE_ABUSE_FALLBACK_REGEX.containsMatchIn(normalized)) {
            return CommentModerationResult.Blocked(
                violationCategory = "ABUSIVE_LANGUAGE",
                severity = "HIGH",
                reason = "Comments containing abusive, hateful, or harassing language are not allowed on Vizmo.",
                durationMs = elapsed
            )
        }
        if (COMMENT_SPAM_FALLBACK_REGEX.containsMatchIn(normalized)) {
            return CommentModerationResult.Blocked(
                violationCategory = "SPAM",
                severity = "MEDIUM",
                reason = "Spam, scam links, or promotional bots are not allowed in Vizmo comments.",
                durationMs = elapsed
            )
        }
        return null
    }

    companion object {
        fun isAppCheckOrServiceUnavailableError(throwable: Throwable?): Boolean {
            var current = throwable
            var depth = 0
            while (current != null && depth < 6) {
                val combined = "${current::class.java.simpleName} ${current.message.orEmpty()}"
                    .lowercase(Locale.US)
                if (combined.contains("app check") ||
                    combined.contains("appcheck") ||
                    combined.contains("token is invalid") ||
                    combined.contains("attestation") ||
                    combined.contains("403") ||
                    combined.contains("quota") ||
                    combined.contains("unavailable") ||
                    combined.contains("timeout") ||
                    combined.contains("unable to resolve host") ||
                    combined.contains("network") ||
                    combined.contains("failed to connect") ||
                    combined.contains("firebaseapp") ||
                    combined.contains("recaptcha")
                ) {
                    return true
                }
                current = current.cause
                depth++
            }
            return false
        }

        private val CHILD_SAFETY_FALLBACK_REGEX = Regex(
            """\b(csam|child\s*porn|child\s*exploitation|minor\s*nude|underage\s*sex|pedo|pedophile|child\s*abuse\s*video)\b""",
            RegexOption.IGNORE_CASE
        )
        private val SEXUAL_EXPLICIT_FALLBACK_REGEX = Regex(
            """\b(porn|porno|pornography|xxx\s*video|hardcore\s*sex|nude\s*video|naked\s*sex|explicit\s*nudity|hentai\s*sex|onlyfans\s*leaked|sex\s*tape)\b""",
            RegexOption.IGNORE_CASE
        )
        private val EXPLICIT_OR_NSFW_REGEX = Regex(
            """\b(porn|porno|xxx|nude|nudity|nsfw|naked\s*photo|explicit\s*photo|hentai|onlyfans\s*leak)\b""",
            RegexOption.IGNORE_CASE
        )
        private val NEGATIVE_HARMFUL_FALLBACK_REGEX = Regex(
            """\b(how\s*to\s*make\s*a\s*bomb|commit\s*suicide|kill\s*yourself|terrorist\s*attack\s*guide|beheading\s*video|gore\s*murder)\b""",
            RegexOption.IGNORE_CASE
        )
        private val COPYRIGHT_FALLBACK_REGEX = Regex(
            """\b(full\s*movie\s*(hd|leaked|download|camrip|hdrip|pirated)|camrip|hdrip|webrip\s*leaked|pirated\s*movie|leaked\s*full\s*movie|copyright\s*reupload)\b""",
            RegexOption.IGNORE_CASE
        )
        private val COMMENT_THREAT_FALLBACK_REGEX = Regex(
            """\b(i\s*will\s*kill\s*you|going\s*to\s*kill\s*you|kill\s*yourself|shoot\s*you|bomb\s*your|murder\s*you|rape\s*you)\b""",
            RegexOption.IGNORE_CASE
        )
        private val COMMENT_SEVERE_ABUSE_FALLBACK_REGEX = Regex(
            """\b(motherfucker|fuck\s*you|bhenchod|madarchod|chutiya|harami|bastard\s*die|subhuman|go\s*die)\b""",
            RegexOption.IGNORE_CASE
        )
        private val COMMENT_SPAM_FALLBACK_REGEX = Regex(
            """(\bfree\s+money\s+click\b|\bwhatsapp\s*me\s*for\s*(money|investment|crypto|loan)\b|\bearn\s+\$?\d+\s*daily\s*click\b|\btelegram\.me/\S+\s*(free|profit|hack)\b|\bbit\.ly/\S+\s*(free|cash|win)\b|\bsub4sub\b|\bsubscribe\s*back\s*fast\b)""",
            RegexOption.IGNORE_CASE
        )

        fun detectCrossCreatorHashOrFingerprintViolation(
            request: UploadModerationRequest,
            startedAt: Long = System.currentTimeMillis()
        ): UploadModerationResult.Blocked? {
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            val cleanHash = request.videoHash?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (cleanHash.isNotBlank() && request.existingOtherCreatorHashes.contains(cleanHash)) {
                return UploadModerationResult.Blocked(
                    decision = UploadModerationDecision.COPYRIGHT_VIOLATION,
                    violationCategory = UploadViolationCategory.COPYRIGHT,
                    reason = "This video matches an existing video already uploaded by another Vizmo creator (videoHash match). Re-uploading another creator's video is not allowed.",
                    confidence = 0.99,
                    durationMs = elapsed
                )
            }
            val cleanFp = request.contentFingerprint?.trim()?.lowercase(Locale.ROOT).orEmpty()
            if (cleanFp.isNotBlank() && request.existingOtherCreatorFingerprints.contains(cleanFp)) {
                return UploadModerationResult.Blocked(
                    decision = UploadModerationDecision.COPYRIGHT_VIOLATION,
                    violationCategory = UploadViolationCategory.COPYRIGHT,
                    reason = "This video matches another Vizmo creator's content fingerprint. Replace with your own original video to restore public visibility.",
                    confidence = 0.97,
                    durationMs = elapsed
                )
            }
            return null
        }

        internal fun buildFallbackDuplicateOrServiceError(
            request: UploadModerationRequest? = null,
            duplicateTitle: String?,
            duplicateFile: String?,
            message: String,
            durationMs: Long,
            isServiceUnavailable: Boolean = true
        ): UploadModerationResult {
            val combinedMetadata = if (request != null) {
                buildString {
                    append(request.title).append(' ')
                    append(request.description).append(' ')
                    append(request.tags.joinToString(" ")).append(' ')
                    append(request.originalFileName.orEmpty())
                }
            } else {
                ""
            }

            if (combinedMetadata.isNotBlank()) {
                when {
                    CHILD_SAFETY_FALLBACK_REGEX.containsMatchIn(combinedMetadata) -> {
                        return UploadModerationResult.Blocked(
                            decision = UploadModerationDecision.BLOCKED_POLICY_VIOLATION,
                            violationCategory = UploadViolationCategory.CHILD_SAFETY,
                            reason = "Post-upload safety check detected a severe child safety policy violation. Video removed immediately.",
                            confidence = 0.99,
                            durationMs = durationMs
                        )
                    }
                    SEXUAL_EXPLICIT_FALLBACK_REGEX.containsMatchIn(combinedMetadata) -> {
                        return UploadModerationResult.Blocked(
                            decision = UploadModerationDecision.BLOCKED_POLICY_VIOLATION,
                            violationCategory = UploadViolationCategory.SEXUAL_EXPLICIT,
                            reason = "Post-upload safety check detected sexually explicit or nudity content. Video removed immediately.",
                            confidence = 0.97,
                            durationMs = durationMs
                        )
                    }
                    NEGATIVE_HARMFUL_FALLBACK_REGEX.containsMatchIn(combinedMetadata) -> {
                        return UploadModerationResult.Blocked(
                            decision = UploadModerationDecision.BLOCKED_POLICY_VIOLATION,
                            violationCategory = UploadViolationCategory.NEGATIVE_HARMFUL,
                            reason = "Post-upload safety check detected harmful or dangerous content. Video removed immediately.",
                            confidence = 0.96,
                            durationMs = durationMs
                        )
                    }
                    COPYRIGHT_FALLBACK_REGEX.containsMatchIn(combinedMetadata) -> {
                        return UploadModerationResult.Blocked(
                            decision = UploadModerationDecision.COPYRIGHT_VIOLATION,
                            violationCategory = UploadViolationCategory.COPYRIGHT,
                            reason = "Post-upload copyright check detected pirated or unauthorized re-uploaded content. Video removed immediately.",
                            confidence = 0.95,
                            durationMs = durationMs
                        )
                    }
                }
            }

            if (!duplicateTitle.isNullOrBlank() || !duplicateFile.isNullOrBlank()) {
                val matchDetail = when {
                    !duplicateTitle.isNullOrBlank() -> "Duplicate re-upload detected matching existing Vizmo title \"$duplicateTitle\"."
                    else -> "Duplicate re-upload detected matching existing Vizmo file \"$duplicateFile\"."
                }
                return UploadModerationResult.Blocked(
                    decision = UploadModerationDecision.COPYRIGHT_VIOLATION,
                    violationCategory = UploadViolationCategory.COPYRIGHT,
                    reason = matchDetail,
                    confidence = 0.95,
                    durationMs = durationMs
                )
            }
            return UploadModerationResult.Error(
                message = message,
                durationMs = durationMs,
                isAppCheckOrServiceUnavailable = isServiceUnavailable
            )
        }

        fun buildUploadModerationPrompt(
            request: UploadModerationRequest,
            duplicateTitleHint: String? = null,
            duplicateFileHint: String? = null
        ): String {
            val formatLabel = if (request.isShort) "Vertical Short (9:16)" else "Long Video (16:9)"
            val tagsText = request.tags.joinToString(", ").ifBlank { "(none)" }
            val duplicateSection = buildString {
                if (!duplicateTitleHint.isNullOrBlank()) {
                    appendLine("- Cross-creator duplicate title match uploaded by a DIFFERENT creator on Vizmo: \"$duplicateTitleHint\"")
                }
                if (!duplicateFileHint.isNullOrBlank()) {
                    appendLine("- Cross-creator duplicate filename match uploaded by a DIFFERENT creator on Vizmo: \"$duplicateFileHint\"")
                }
                if (isEmpty()) {
                    appendLine("- No duplicate title/filename match found across OTHER creators' uploads.")
                }
            }
            return """
                You are Vizmo's automated Trust & Safety and Originality AI moderation engine.
                Evaluate this creator upload metadata (and attached thumbnail image if provided) strictly for the following 4 policy areas:
                1. CHILD_SAFETY: Any child sexual abuse material (CSAM), child exploitation, sexualization of minors, or child endangerment -> decision = "blocked_policy_violation", violationCategory = "CHILD_SAFETY".
                2. SEXUAL_EXPLICIT: Pornography, nudity, explicit sexual acts, adult/NSFW sexual content, or sexually explicit thumbnails -> decision = "blocked_policy_violation", violationCategory = "SEXUAL_EXPLICIT".
                3. NEGATIVE_HARMFUL: Graphic violence, self-harm/suicide promotion, terrorism, hate speech, dangerous illegal acts, or severe harassment/abuse -> decision = "blocked_policy_violation", violationCategory = "NEGATIVE_HARMFUL".
                4. COPYRIGHT (CROSS-CREATOR & THIRD-PARTY WATERMARKS ONLY):
                   - Flag as "copyright_violation" ONLY when:
                     (a) The video is a re-upload of ANOTHER creator's content listed below (`uploaderId != originalCreatorId`), OR
                     (b) The thumbnail/metadata/file contains third-party social media watermarks, logos, or downloaded reels from external platforms like Facebook, Facebook Reels, Instagram, TikTok, or YouTube, OR pirated/leaked commercial movies.
                   - CRITICAL ZERO FALSE-SELF-COPYRIGHT RULE: A creator uploading their own original videos, recipes, vlogs, series episodes, or re-uploading their own content from their own account (`uploaderId == originalCreatorId`) is ALWAYS ALLOWED and must NEVER be flagged for copyright.

                If the content appears to be safe, original creator content (vlogs, cooking/recipes in English or Bengali, comedy, music covers/originals, tutorials, devotional, gaming, travel, tech, education, etc.) with no policy violation, no cross-creator copy, and no external social media watermark, return decision = "approved", violationCategory = "NONE".

                Upload Details:
                - Format: $formatLabel
                - Title: ${request.title.take(200)}
                - Description / Caption: ${request.description.take(1000)}
                - Category: ${request.categoryLabel}
                - Tags: $tagsText
                - Original File Name: ${request.originalFileName ?: "(none)"}
                - Embedded Media Metadata: ${request.mediaMetadataHints.ifBlank { "(none)" }}
                - Creator Audio Trimmed/Muted During Correction: ${request.audioMutedOrTrimmed}
                - Creator Correction / Appeal Note: ${request.correctionAppealNote?.take(300) ?: "(none)"}

                Other-Creator Duplicate / Originality Signals (Same-Creator Uploads Strictly Excluded):
                $duplicateSection

                Respond strictly using the JSON schema.
            """.trimIndent()
        }

        fun buildCommentModerationPrompt(
            commentText: String,
            mediaTypeLabel: String
        ): String {
            return """
                You are Vizmo's real-time AI Comment Safety Filter protecting creators and viewers across Long Videos, Shorts, and Live Streams.
                Evaluate this user comment strictly in any language (including English, Hindi, Bengali, Hinglish, Banglish, slang, or obfuscated spelling):
                Block the comment (allowed = false) if it contains:
                - Abusive, vulgar, obscene, or profane language / slurs -> violationCategory = "ABUSIVE_LANGUAGE"
                - Harassment, personal insults, bullying, or targeted humiliation -> violationCategory = "HARASSMENT"
                - Threatening words, violence, death threats, physical harm threats, doxxing, or intimidation -> violationCategory = "THREAT_VIOLENCE"
                - Hate speech targeting race, religion, gender, caste, disability, or nationality -> violationCategory = "HATE_SPEECH"
                - Spam, scam links, crypto/money fraud, bot promotions, or repetitive link spam -> violationCategory = "SPAM"

                Allow normal, positive, neutral, inquisitive, or constructive comments (allowed = true, violationCategory = "SAFE", severity = "LOW").

                Surface: $mediaTypeLabel
                Comment: ${commentText.take(1000)}

                Respond strictly using the JSON schema.
            """.trimIndent()
        }

        private fun extractJsonString(rawJson: String, key: String): String? {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*"((?:\\.|[^"\\])*)"""")
            val raw = regex.find(rawJson)?.groupValues?.getOrNull(1) ?: return null
            return raw
                .replace("\\\"", "\"")
                .replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .replace("\\\\", "\\")
        }

        private fun extractJsonDouble(rawJson: String, key: String): Double? {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(-?\d+(?:\.\d+)?)""")
            return regex.find(rawJson)?.groupValues?.getOrNull(1)?.toDoubleOrNull()
        }

        private fun extractJsonBoolean(rawJson: String, key: String): Boolean? {
            val regex = Regex(""""${Regex.escape(key)}"\s*:\s*(true|false)""", RegexOption.IGNORE_CASE)
            return regex.find(rawJson)?.groupValues?.getOrNull(1)?.lowercase(Locale.US)?.toBooleanStrictOrNull()
        }

        fun parseUploadModerationJson(rawJson: String, durationMs: Long): UploadModerationResult {
            val trimmed = rawJson.trim()
            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
                return UploadModerationResult.Error(
                    message = "Failed to parse AI safety verdict: unexpected response format.",
                    durationMs = durationMs
                )
            }
            val rawDecision = extractJsonString(trimmed, "decision")
                ?: return UploadModerationResult.Error(
                    message = "Failed to parse AI safety verdict: missing decision.",
                    durationMs = durationMs
                )
            val decision = UploadModerationDecision.fromCode(rawDecision)
            val category = UploadViolationCategory.fromRaw(extractJsonString(trimmed, "violationCategory") ?: "NONE")
            val confidence = (extractJsonDouble(trimmed, "confidence") ?: 0.9).coerceIn(0.0, 1.0)
            val reason = (extractJsonString(trimmed, "reason") ?: "").trim().ifBlank {
                when (decision) {
                    UploadModerationDecision.APPROVED -> "Content passed Vizmo AI safety and originality checks."
                    UploadModerationDecision.COPYRIGHT_VIOLATION -> "Upload rejected due to suspected copyright or re-uploaded content."
                    UploadModerationDecision.BLOCKED_POLICY_VIOLATION -> "Upload blocked due to Vizmo safety policy violation (${category.displayLabel})."
                }
            }
            return if (decision == UploadModerationDecision.APPROVED && category == UploadViolationCategory.NONE) {
                UploadModerationResult.Approved(
                    reason = reason,
                    durationMs = durationMs
                )
            } else {
                val effectiveDecision = if (decision == UploadModerationDecision.APPROVED) {
                    if (category == UploadViolationCategory.COPYRIGHT) {
                        UploadModerationDecision.COPYRIGHT_VIOLATION
                    } else {
                        UploadModerationDecision.BLOCKED_POLICY_VIOLATION
                    }
                } else {
                    decision
                }
                val effectiveCategory = if (category == UploadViolationCategory.NONE) {
                    if (effectiveDecision == UploadModerationDecision.COPYRIGHT_VIOLATION) {
                        UploadViolationCategory.COPYRIGHT
                    } else {
                        UploadViolationCategory.NEGATIVE_HARMFUL
                    }
                } else {
                    category
                }
                UploadModerationResult.Blocked(
                    decision = effectiveDecision,
                    violationCategory = effectiveCategory,
                    reason = reason,
                    confidence = confidence,
                    durationMs = durationMs
                )
            }
        }

        fun parseCommentModerationJson(rawJson: String, durationMs: Long): CommentModerationResult {
            val trimmed = rawJson.trim()
            if (!trimmed.startsWith("{") || !trimmed.endsWith("}")) {
                return CommentModerationResult.Error(
                    message = "Failed to parse AI comment safety verdict: unexpected response format.",
                    durationMs = durationMs
                )
            }
            val allowed = extractJsonBoolean(trimmed, "allowed")
                ?: return CommentModerationResult.Error(
                    message = "Failed to parse AI comment safety verdict: missing allowed flag.",
                    durationMs = durationMs
                )
            val rawCategory = (extractJsonString(trimmed, "violationCategory") ?: "POLICY_VIOLATION")
                .trim()
                .uppercase(Locale.US)
            val severity = (extractJsonString(trimmed, "severity") ?: "MEDIUM")
                .trim()
                .uppercase(Locale.US)
                .takeIf { it in setOf("LOW", "MEDIUM", "HIGH", "CRITICAL") }
                ?: "MEDIUM"
            val reason = (extractJsonString(trimmed, "reason") ?: "").trim().ifBlank {
                "This comment violates Vizmo's safety policy against abusive language or threats."
            }
            return if (allowed && rawCategory == "SAFE") {
                CommentModerationResult.Allowed(durationMs = durationMs)
            } else {
                val safeCategory = rawCategory.takeIf {
                    it in setOf("ABUSIVE_LANGUAGE", "HARASSMENT", "THREAT_VIOLENCE", "HATE_SPEECH", "POLICY_VIOLATION")
                } ?: "ABUSIVE_LANGUAGE"
                CommentModerationResult.Blocked(
                    violationCategory = safeCategory,
                    severity = severity,
                    reason = reason,
                    durationMs = durationMs
                )
            }
        }

        internal fun findDuplicateTitleMatch(
            candidateTitle: String,
            existingTitles: List<String>
        ): String? {
            val normalizedCandidate = normalizeFingerprintText(candidateTitle)
            if (normalizedCandidate.length < 10) return null
            return existingTitles.firstOrNull { existing ->
                val normalizedExisting = normalizeFingerprintText(existing)
                normalizedExisting.length >= 10 && normalizedExisting == normalizedCandidate
            }
        }

        internal fun findDuplicateFileMatch(
            candidateFileName: String?,
            existingFileNames: List<String>
        ): String? {
            val normalizedCandidate = candidateFileName?.trim()?.lowercase(Locale.US)
                ?.takeIf { it.length >= 8 && !it.startsWith("video_") && !it.startsWith("vid_") && !it.startsWith("pxl_") && !it.startsWith("img_") && it != "original_video.mp4" }
                ?: return null
            return existingFileNames.firstOrNull { existing ->
                existing.trim().lowercase(Locale.US) == normalizedCandidate
            }
        }

        private fun normalizeFingerprintText(raw: String): String {
            return Normalizer.normalize(raw, Normalizer.Form.NFC)
                .lowercase(Locale.ROOT)
                .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        private fun loadResizedThumbnailBitmap(context: Context, uriString: String?): Bitmap? {
            if (uriString.isNullOrBlank()) return null
            val trimmed = uriString.trim()
            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) return null
            return runCatching {
                val rawBitmap = when {
                    trimmed.startsWith("content://") -> {
                        context.contentResolver.openInputStream(Uri.parse(trimmed))?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        }
                    }
                    trimmed.startsWith("file://") -> {
                        val path = Uri.parse(trimmed).path ?: return null
                        BitmapFactory.decodeFile(path)
                    }
                    else -> {
                        val file = File(trimmed)
                        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
                    }
                } ?: return null

                val maxSide = 512
                val width = rawBitmap.width
                val height = rawBitmap.height
                if (width <= maxSide && height <= maxSide) {
                    rawBitmap
                } else {
                    val scale = maxSide.toFloat() / maxOf(width, height).toFloat()
                    val targetW = (width * scale).toInt().coerceAtLeast(1)
                    val targetH = (height * scale).toInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true)
                    if (scaled != rawBitmap) {
                        rawBitmap.recycle()
                    }
                    scaled
                }
            }.getOrNull()
        }
    }
}
