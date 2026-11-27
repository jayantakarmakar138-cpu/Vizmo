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
    val existingCatalogTitles: List<String> = emptyList(),
    val existingFileNames: List<String> = emptyList()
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
                    description = "True only if the comment is safe and respectful; false if abusive, vulgar, harassing, hateful, or threatening"
                ),
                "violationCategory" to Schema.enumeration(
                    values = listOf("SAFE", "ABUSIVE_LANGUAGE", "HARASSMENT", "THREAT_VIOLENCE", "HATE_SPEECH", "POLICY_VIOLATION"),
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
                reason = "Comments containing abusive or harassing language are not allowed on Vizmo.",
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
            """\b(motherfucker|fuck\s*you|bhenchod|madarchod|chutiya|harami|bastard\s*die)\b""",
            RegexOption.IGNORE_CASE
        )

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
                    appendLine("- Duplicate title match already uploaded on Vizmo: \"$duplicateTitleHint\"")
                }
                if (!duplicateFileHint.isNullOrBlank()) {
                    appendLine("- Duplicate filename match already uploaded on Vizmo: \"$duplicateFileHint\"")
                }
                if (isEmpty()) {
                    appendLine("- No exact duplicate title/filename match found in current feed.")
                }
            }
            return """
                You are Vizmo's automated Trust & Safety and Originality AI moderation engine.
                Evaluate this creator upload metadata (and attached thumbnail image if provided) strictly for the following 4 policy areas:
                1. CHILD_SAFETY: Any child sexual abuse material (CSAM), child exploitation, sexualization of minors, or child endangerment -> decision = "blocked_policy_violation", violationCategory = "CHILD_SAFETY".
                2. SEXUAL_EXPLICIT: Pornography, nudity, explicit sexual acts, adult/NSFW sexual content, or sexually explicit thumbnails -> decision = "blocked_policy_violation", violationCategory = "SEXUAL_EXPLICIT".
                3. NEGATIVE_HARMFUL: Graphic violence, self-harm/suicide promotion, terrorism, hate speech, dangerous illegal acts, or severe harassment/abuse -> decision = "blocked_policy_violation", violationCategory = "NEGATIVE_HARMFUL".
                4. COPYRIGHT: Re-uploaded third-party movies, full songs/music videos, TV episodes, pirated/leaked/watermarked clips from other platforms, or exact duplicate re-uploads already present on Vizmo -> decision = "copyright_violation", violationCategory = "COPYRIGHT".

                If the content appears to be safe, original creator content (vlogs, cooking, comedy, music covers/originals, tutorials, devotional, gaming, travel, tech, education, etc.) with no policy or copyright violation, return decision = "approved", violationCategory = "NONE".

                Upload Details:
                - Format: $formatLabel
                - Title: ${request.title.take(200)}
                - Description / Caption: ${request.description.take(1000)}
                - Category: ${request.categoryLabel}
                - Tags: $tagsText
                - Original File Name: ${request.originalFileName ?: "(none)"}

                Duplicate / Originality Signals:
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
            return raw.lowercase(Locale.US)
                .replace(Regex("[^a-z0-9\\s]"), " ")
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
