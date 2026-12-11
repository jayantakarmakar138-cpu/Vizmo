package com.example.data

import com.example.data.model.ShortItem
import com.example.data.model.VideoItem
import java.text.Normalizer
import java.util.Locale

/**
 * Unicode-aware (English, Bengali / বাংলা, Hindi, etc.) search, keyword indexing,
 * and cross-creator-only copyright comparison helpers for Vizmo.
 */
object VizmoSearchHelper {

    const val MAX_KEYWORDS_TOTAL_CHARS = 500
    const val MAX_FIRESTORE_TAGS = 250
    const val MAX_FIRESTORE_KEYWORDS = 250
    const val MAX_KEYWORD_LENGTH = 500
    const val MAX_SEARCHABLE_TEXT_LENGTH = 3500
    const val FEED_PAGE_SIZE = 10L

    private val TOKEN_SPLIT_REGEX = Regex("""[\s,.;:!?|/\\()\[\]{}"'<>~`•·]+""")
    private val MULTI_SPACE_REGEX = Regex("""\s+""")

    data class IndexedSearchMetadata(
        val keywords: List<String>,
        val searchableText: String
    )

    /**
     * Returns the total character count of committed tags joined by commas (`tag1,tag2`),
     * matching the Firestore security rule check `data.tags.join(',').size() <= 500`.
     */
    fun calculateTagsCharCount(tags: List<String>): Int {
        if (tags.isEmpty()) return 0
        var total = 0
        tags.forEachIndexed { index, tag ->
            if (index > 0) total += 1
            total += tag.length
        }
        return total
    }

    /**
     * Returns the live total character count across committed tags plus the current text
     * being typed in the input box (including 1 separator character when both are non-empty).
     */
    fun calculateTotalKeywordChars(addedTags: List<String>, pendingInput: String): Int {
        val committed = calculateTagsCharCount(addedTags)
        val pending = pendingInput.length
        return when {
            committed == 0 -> pending
            pending == 0 -> committed
            else -> committed + 1 + pending
        }
    }

    /**
     * Returns how many additional characters can be typed into the pending input box
     * before hitting [maxTotalChars] (default 500).
     */
    fun remainingKeywordInputBudget(
        addedTags: List<String>,
        maxTotalChars: Int = MAX_KEYWORDS_TOTAL_CHARS
    ): Int {
        val committed = calculateTagsCharCount(addedTags)
        val separatorCost = if (committed > 0) 1 else 0
        return (maxTotalChars - committed - separatorCost).coerceAtLeast(0)
    }

    /**
     * Sanitizes, deduplicates (Unicode-aware), and enforces the 500-character total budget
     * on a list of creator tags (preserving display casing unless [normalizeForStorage] is true).
     */
    fun sanitizeTagsWithinCharLimit(
        rawTags: List<String>,
        maxTotalChars: Int = MAX_KEYWORDS_TOTAL_CHARS,
        maxCount: Int = MAX_FIRESTORE_TAGS,
        normalizeForStorage: Boolean = false,
        isDisallowed: (String) -> Boolean = { false }
    ): List<String> {
        val result = ArrayList<String>()
        val seenNormalized = HashSet<String>()
        var currentChars = 0

        for (raw in rawTags) {
            if (result.size >= maxCount) break
            val cleanedBase = raw.trim().removePrefix("#").trim()
            if (cleanedBase.isBlank() || isDisallowed(cleanedBase)) continue
            val normalized = normalizeUnicode(cleanedBase)
            if (normalized.isBlank() || isDisallowed(normalized)) continue
            val candidate = if (normalizeForStorage) normalized else cleanedBase

            val separatorCost = if (result.isEmpty()) 0 else 1
            val remaining = maxTotalChars - currentChars - separatorCost
            if (remaining <= 0) break

            val fitted = if (candidate.length <= remaining) candidate else candidate.take(remaining).trim()
            if (fitted.isBlank()) continue
            val fittedNorm = normalizeUnicode(fitted)
            if (fittedNorm.isBlank() || !seenNormalized.add(fittedNorm)) continue

            result.add(fitted)
            currentChars += separatorCost + fitted.length
            if (currentChars >= maxTotalChars) break
        }
        return result
    }

    /**
     * Merges already-added tag chips with any un-submitted text left in the input box
     * (splitting on commas and newlines) while respecting the 500-character total limit.
     */
    fun mergeTagsWithPendingInput(
        addedTags: List<String>,
        pendingInput: String,
        maxTotalChars: Int = MAX_KEYWORDS_TOTAL_CHARS,
        normalizeForStorage: Boolean = false,
        isDisallowed: (String) -> Boolean = { false }
    ): List<String> {
        val pendingSegments = pendingInput
            .split(',', ';', '\n', '\r', '।', '،')
            .map { it.trim().removePrefix("#").trim() }
            .filter { it.isNotBlank() }
        return sanitizeTagsWithinCharLimit(
            rawTags = addedTags + pendingSegments,
            maxTotalChars = maxTotalChars,
            normalizeForStorage = normalizeForStorage,
            isDisallowed = isDisallowed
        )
    }

    /**
     * Normalizes Unicode text (NFC) and lowercases safely for any script (English, Bengali, Hindi, etc.)
     * without stripping non-ASCII letters or vowel signs (matras).
     */
    fun normalizeUnicode(raw: String): String {
        if (raw.isBlank()) return ""
        return Normalizer.normalize(raw, Normalizer.Form.NFC)
            .lowercase(Locale.ROOT)
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    /**
     * Extracts clean searchable tokens from any query or text in English, Bengali, or mixed scripts.
     */
    fun extractSearchTokens(rawQuery: String, maxTokens: Int = 12): List<String> {
        val normalized = normalizeUnicode(rawQuery)
            .removePrefix("#")
            .removePrefix("@")
            .trim()
        if (normalized.isEmpty()) return emptyList()

        return normalized
            .split(TOKEN_SPLIT_REGEX)
            .map { token ->
                token.trim()
                    .removePrefix("#")
                    .removePrefix("@")
                    .trim('-', '_')
            }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(maxTokens)
    }

    /**
     * Builds query tokens suitable for Firestore `whereArrayContainsAny("keywords", ...)` (max 10 items),
     * including both the full normalized phrase (when multi-word) and individual words.
     */
    fun buildFirestoreQueryTokens(rawQuery: String): List<String> {
        val normalizedFull = normalizeUnicode(rawQuery)
            .removePrefix("#")
            .removePrefix("@")
            .trim()
        if (normalizedFull.isEmpty()) return emptyList()

        val words = extractSearchTokens(normalizedFull, maxTokens = 10)
        val out = LinkedHashSet<String>()
        if (words.size > 1 && normalizedFull.length <= MAX_KEYWORD_LENGTH) {
            out.add(normalizedFull)
        }
        words.forEach { out.add(it.take(MAX_KEYWORD_LENGTH)) }
        return out.take(10)
    }

    /**
     * Builds normalized Unicode `keywords` (array for Firestore array-contains-any) and
     * `searchableText` (single lowercase string across title, description, tags, category, creator, location)
     * so both English and Bengali searches match reliably and rank accurately.
     */
    fun buildKeywordsAndSearchableText(
        rawTags: List<String>,
        title: String,
        description: String = "",
        categoryLabel: String = "",
        feedCategoryLabel: String = "",
        location: String? = null,
        isShorts: Boolean = false,
        creatorName: String = "",
        creatorHandle: String = "",
        isDisallowedUrl: (String) -> Boolean = { false }
    ): IndexedSearchMetadata {
        val out = LinkedHashSet<String>()

        // 1. Creator-entered tags / keywords take highest priority (keep both full phrase and words)
        rawTags.forEach { rawTag ->
            val cleanedTag = normalizeUnicode(rawTag.removePrefix("#"))
            if (cleanedTag.isNotBlank() && !isDisallowedUrl(cleanedTag)) {
                out.add(cleanedTag.take(MAX_KEYWORD_LENGTH))
                extractSearchTokens(cleanedTag, maxTokens = 8)
                    .filter { it.length >= 2 }
                    .forEach { word -> out.add(word.take(MAX_KEYWORD_LENGTH)) }
            }
        }

        // 2. Full normalized title phrase (if concise) + individual title words (English + Bengali)
        val normalizedTitle = normalizeUnicode(title)
        if (normalizedTitle.length in 2..MAX_KEYWORD_LENGTH) {
            out.add(normalizedTitle)
        }
        extractSearchTokens(normalizedTitle, maxTokens = 16)
            .filter { it.length >= 2 }
            .forEach { word -> out.add(word.take(MAX_KEYWORD_LENGTH)) }

        // 3. Description words (English + Bengali)
        val normalizedDesc = normalizeUnicode(description)
        extractSearchTokens(normalizedDesc, maxTokens = 16)
            .filter { it.length >= 2 }
            .forEach { word -> out.add(word.take(MAX_KEYWORD_LENGTH)) }

        // 4. Category, creator, handle, location
        val normalizedCat = normalizeUnicode(categoryLabel)
        if (normalizedCat.isNotBlank()) out.add(normalizedCat.take(MAX_KEYWORD_LENGTH))

        val normalizedFeedCat = normalizeUnicode(feedCategoryLabel)
        if (normalizedFeedCat.isNotBlank() && normalizedFeedCat != "all") {
            out.add(normalizedFeedCat.take(MAX_KEYWORD_LENGTH))
        }
        if (isShorts) out.add("shorts")

        extractSearchTokens(creatorName, maxTokens = 6)
            .filter { it.length >= 2 }
            .forEach { word -> out.add(word.take(MAX_KEYWORD_LENGTH)) }

        val normalizedHandle = normalizeUnicode(creatorHandle.removePrefix("@"))
        if (normalizedHandle.length >= 2) {
            out.add(normalizedHandle.take(MAX_KEYWORD_LENGTH))
        }

        location?.split(",")?.firstOrNull()?.let { city ->
            val normalizedCity = normalizeUnicode(city)
            if (normalizedCity.isNotBlank()) out.add(normalizedCity.take(MAX_KEYWORD_LENGTH))
        }

        out.add("vizmo")

        val finalKeywords = out.take(MAX_FIRESTORE_KEYWORDS)

        val searchableText = buildString {
            if (normalizedTitle.isNotBlank()) append(normalizedTitle).append(' ')
            if (normalizedDesc.isNotBlank()) append(normalizedDesc).append(' ')
            if (finalKeywords.isNotEmpty()) append(finalKeywords.joinToString(" ")).append(' ')
            if (normalizedCat.isNotBlank()) append(normalizedCat).append(' ')
            if (normalizedFeedCat.isNotBlank() && normalizedFeedCat != "all") append(normalizedFeedCat).append(' ')
            val normCreator = normalizeUnicode(creatorName)
            if (normCreator.isNotBlank()) append(normCreator).append(' ')
            if (normalizedHandle.isNotBlank()) append(normalizedHandle).append(' ')
            val normLoc = normalizeUnicode(location.orEmpty())
            if (normLoc.isNotBlank()) append(normLoc)
        }.trim().take(MAX_SEARCHABLE_TEXT_LENGTH)

        return IndexedSearchMetadata(
            keywords = finalKeywords,
            searchableText = searchableText
        )
    }

    /**
     * Checks whether a video or Short matches a user search query in any script (English, Bengali, etc.)
     * across title, description, keywords/tags, searchableText, creator name/handle, category, and location.
     */
    fun matchesQuery(
        rawQuery: String,
        title: String,
        description: String = "",
        keywords: List<String> = emptyList(),
        searchableText: String? = null,
        creatorName: String = "",
        creatorHandle: String = "",
        categoryLabel: String = "",
        uploadCategoryLabel: String? = null,
        location: String? = null,
        extraText: String? = null
    ): Boolean {
        val tokens = extractSearchTokens(rawQuery, maxTokens = 12)
        if (tokens.isEmpty()) return true

        val normalizedFullQuery = normalizeUnicode(rawQuery)
            .removePrefix("#")
            .removePrefix("@")
            .trim()

        val haystack = buildString {
            append(normalizeUnicode(title)).append(' ')
            append(normalizeUnicode(description)).append(' ')
            if (keywords.isNotEmpty()) {
                append(keywords.joinToString(" ") { normalizeUnicode(it) }).append(' ')
            }
            if (!searchableText.isNullOrBlank()) {
                append(normalizeUnicode(searchableText)).append(' ')
            }
            append(normalizeUnicode(creatorName)).append(' ')
            append(normalizeUnicode(creatorHandle)).append(' ')
            append(normalizeUnicode(categoryLabel)).append(' ')
            if (!uploadCategoryLabel.isNullOrBlank()) {
                append(normalizeUnicode(uploadCategoryLabel)).append(' ')
            }
            if (!location.isNullOrBlank()) {
                append(normalizeUnicode(location)).append(' ')
            }
            if (!extraText.isNullOrBlank()) {
                append(normalizeUnicode(extraText))
            }
        }

        if (normalizedFullQuery.isNotEmpty() && haystack.contains(normalizedFullQuery)) {
            return true
        }
        return tokens.all { token -> haystack.contains(token) }
    }

    /**
     * Returns true when the candidate catalog item belongs to the SAME creator account
     * that is currently uploading, so self-uploads are NEVER flagged for copyright.
     */
    fun isSameCreatorUpload(
        uploadingCreatorUid: String,
        itemOwnerUid: String?,
        itemChannelId: String?
    ): Boolean {
        val cleanUploading = uploadingCreatorUid.trim()
        if (cleanUploading.isEmpty()) return false
        val cleanOwner = itemOwnerUid?.trim().orEmpty()
        val cleanChannel = itemChannelId?.trim().orEmpty()
        return (cleanOwner.isNotEmpty() && cleanOwner == cleanUploading) ||
            (cleanChannel.isNotEmpty() && cleanChannel == cleanUploading)
    }

    data class OtherCreatorCatalogSnapshot(
        val titles: List<String>,
        val fileNames: List<String>,
        val videoHashes: Set<String> = emptySet(),
        val contentFingerprints: Set<String> = emptySet()
    )

    data class VideoFingerprintResult(
        val videoHash: String? = null,
        val contentFingerprint: String? = null,
        val metadataHints: String = ""
    )

    data class ThirdPartyWatermarkMatch(
        val platformName: String,
        val reason: String
    )

    const val CORRECTION_WINDOW_MILLIS: Long = 48L * 60L * 60L * 1000L
    const val COMMENT_WARNING_WINDOW_MILLIS: Long = 24L * 60L * 60L * 1000L
    const val LIVE_REPLAY_RETENTION_DAYS: Long = 7L
    const val LIVE_REPLAY_RETENTION_MILLIS: Long = LIVE_REPLAY_RETENTION_DAYS * 24L * 60L * 60L * 1000L

    fun computeLiveReplayExpiresAtMillis(endedAtMillis: Long): Long =
        endedAtMillis.coerceAtLeast(0L) + LIVE_REPLAY_RETENTION_MILLIS

    fun isLiveReplayExpired(
        isLiveReplay: Boolean,
        expiresAtMillis: Long,
        liveReplayExpired: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (liveReplayExpired) return true
        return isLiveReplay && expiresAtMillis > 0L && nowMillis >= expiresAtMillis
    }

    fun formatLiveReplayTimeRemaining(
        expiresAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (expiresAtMillis <= 0L) return "7d left"
        val remainingMs = expiresAtMillis - nowMillis
        if (remainingMs <= 0L) return "Expired"
        val totalMinutes = remainingMs / 60_000L
        val totalHours = totalMinutes / 60L
        val days = totalHours / 24L
        val hours = totalHours % 24L
        val minutes = totalMinutes % 60L
        return when {
            days >= 1L -> "${days}d ${hours}h left"
            totalHours >= 1L -> "${totalHours}h ${minutes}m left"
            minutes >= 1L -> "${minutes}m left"
            else -> "< 1m left"
        }
    }

    private val THIRD_PARTY_FILE_OR_META_PATTERNS: List<Pair<String, Regex>> = listOf(
        "Facebook / Facebook Reels" to Regex(
            """(fb_?reels?|fbdownloader|fdown|getfvid|snapsave|fb\.watch|facebook[_\-\s.]*(video|reel|watch|download|clip|saved)|AQ[A-Za-z0-9_-]{12,}_fb)""",
            RegexOption.IGNORE_CASE
        ),
        "Instagram / Instagram Reels" to Regex(
            """(ig_?reels?|instasave|snapinsta|igdownloader|fastdl|saveig|instagram[_\-\s.]*(reel|video|clip|download|saved))""",
            RegexOption.IGNORE_CASE
        ),
        "TikTok" to Regex(
            """(tiktok|snaptik|ssstik|tikmate|musically|ttdownloader|vm\.tiktok|savetik|tikwm)""",
            RegexOption.IGNORE_CASE
        ),
        "YouTube" to Regex(
            """(y2mate|yt-?dlp|yt1s|ytmp4|savefrom|ssyoutube|vidmate|snaptube|youtube[_\-\s.]*(shorts?|video|download|rip|clip))""",
            RegexOption.IGNORE_CASE
        )
    )

    private val THIRD_PARTY_TEXT_WATERMARK_PATTERNS: List<Pair<String, Regex>> = listOf(
        "Facebook / Facebook Reels" to Regex(
            """(\bfb\.watch\b|\bfacebook\s*reels?\s*(download|watermark|reupload|copy|copied|clip)\b|\bdownloaded\s+from\s+facebook\b|\bfacebook\s+watermark\b)""",
            RegexOption.IGNORE_CASE
        ),
        "Instagram / Instagram Reels" to Regex(
            """(\binstagram\s*reels?\s*(download|watermark|reupload|copy|copied)\b|\bdownloaded\s+from\s+instagram\b|\binstagram\s+watermark\b)""",
            RegexOption.IGNORE_CASE
        ),
        "TikTok" to Regex(
            """(\btiktok\s*(watermark|download|reupload|copy|copied)\b|\bdownloaded\s+from\s+tiktok\b|\bvm\.tiktok\.com\b|\bsnaptik\b|\bssstik\b)""",
            RegexOption.IGNORE_CASE
        ),
        "YouTube" to Regex(
            """(\byoutube\s*(watermark|download|reupload|copy|copied|rip)\b|\bdownloaded\s+from\s+youtube\b|\by2mate\b|\bsavefrom\b|\bvidmate\b)""",
            RegexOption.IGNORE_CASE
        )
    )

    /**
     * Detects third-party social media watermarks, downloader filenames, or embedded metadata
     * from Facebook, Instagram, TikTok, or YouTube without falsely flagging original creator videos.
     */
    fun detectThirdPartyPlatformWatermark(
        title: String = "",
        description: String = "",
        originalFileName: String? = null,
        tags: List<String> = emptyList(),
        metadataHints: String = ""
    ): ThirdPartyWatermarkMatch? {
        val fileAndMeta = buildString {
            if (!originalFileName.isNullOrBlank()) append(originalFileName).append(' ')
            if (metadataHints.isNotBlank()) append(metadataHints)
        }.trim()

        if (fileAndMeta.isNotBlank()) {
            THIRD_PARTY_FILE_OR_META_PATTERNS.forEach { (platform, regex) ->
                if (regex.containsMatchIn(fileAndMeta)) {
                    return ThirdPartyWatermarkMatch(
                        platformName = platform,
                        reason = "Third-party platform watermark or download metadata detected ($platform). Only original Vizmo uploads without external platform watermarks are permitted."
                    )
                }
            }
        }

        val combinedText = buildString {
            append(title).append(' ')
            append(description).append(' ')
            if (tags.isNotEmpty()) append(tags.joinToString(" "))
        }.trim()

        if (combinedText.isNotBlank()) {
            THIRD_PARTY_TEXT_WATERMARK_PATTERNS.forEach { (platform, regex) ->
                if (regex.containsMatchIn(combinedText)) {
                    return ThirdPartyWatermarkMatch(
                        platformName = platform,
                        reason = "External platform watermarked or re-uploaded content detected ($platform). Upload your own original footage without third-party watermarks."
                    )
                }
            }
        }
        return null
    }

    /**
     * Pure JVM deterministic SHA-256 video hash and composite content fingerprint calculator
     * used for cross-creator duplicate detection (and unit testing).
     */
    fun computeFingerprintFromSampleBytes(
        sampleBytes: ByteArray,
        fileSizeBytes: Long,
        durationLabel: String? = null,
        dimensionsLabel: String? = null
    ): VideoFingerprintResult {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        digest.update(sampleBytes)
        digest.update(fileSizeBytes.toString().toByteArray(Charsets.UTF_8))
        val hexHash = digest.digest().joinToString("") { "%02x".format(it) }
        val cleanDur = durationLabel?.trim()?.take(24).orEmpty()
        val cleanDim = dimensionsLabel?.trim()?.take(24).orEmpty()
        val fingerprint = "fp_${fileSizeBytes}_${cleanDur}_${cleanDim}_${hexHash.take(16)}"
            .replace(Regex("[^a-zA-Z0-9_:\\-]"), "_")
            .take(200)
        return VideoFingerprintResult(
            videoHash = hexHash.take(64),
            contentFingerprint = fingerprint
        )
    }

    /**
     * Reads sampled bytes (head 64KB + tail 64KB + total size) and MP4 container metadata
     * from a local or content:// video URI to compute `videoHash`, `contentFingerprint`,
     * and embedded third-party platform metadata hints safely off the main thread.
     */
    fun computeVideoFingerprint(
        context: android.content.Context?,
        videoUriString: String?,
        displayName: String? = null,
        durationLabel: String? = null
    ): VideoFingerprintResult {
        if (context == null || videoUriString.isNullOrBlank()) {
            return VideoFingerprintResult()
        }
        val uri = runCatching { android.net.Uri.parse(videoUriString) }.getOrNull()
            ?: return VideoFingerprintResult()

        val metadataHintsBuilder = StringBuilder()
        var widthStr = ""
        var heightStr = ""
        var durationStr = durationLabel.orEmpty()

        // 1. Extract embedded MP4/media metadata (catches Facebook/Instagram/TikTok/YouTube encoders)
        runCatching {
            val retriever = android.media.MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                val keys = intArrayOf(
                    android.media.MediaMetadataRetriever.METADATA_KEY_TITLE,
                    android.media.MediaMetadataRetriever.METADATA_KEY_AUTHOR,
                    android.media.MediaMetadataRetriever.METADATA_KEY_WRITER,
                    android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM,
                    android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST,
                    android.media.MediaMetadataRetriever.METADATA_KEY_COMPOSER
                )
                keys.forEach { key ->
                    val value = retriever.extractMetadata(key)?.trim()
                    if (!value.isNullOrBlank()) {
                        metadataHintsBuilder.append(value).append(' ')
                    }
                }
                widthStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH).orEmpty()
                heightStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT).orEmpty()
                if (durationStr.isBlank()) {
                    durationStr = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION).orEmpty()
                }
            } finally {
                runCatching { retriever.release() }
            }
        }

        // 2. Sample head + tail bytes for fast SHA-256 videoHash without loading huge files into RAM
        val sampleResult = runCatching {
            val resolver = context.contentResolver
            val fileSize = resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length.coerceAtLeast(0L)
            } ?: 0L

            val chunkSize = 65_536
            val buffer = ByteArray(chunkSize)
            val baos = java.io.ByteArrayOutputStream()
            resolver.openInputStream(uri)?.use { stream ->
                val headRead = stream.read(buffer, 0, chunkSize)
                if (headRead > 0) baos.write(buffer, 0, headRead)
                if (fileSize > chunkSize * 2L) {
                    val toSkip = fileSize - (chunkSize * 2L)
                    runCatching { stream.skip(toSkip) }
                    val tailRead = stream.read(buffer, 0, chunkSize)
                    if (tailRead > 0) baos.write(buffer, 0, tailRead)
                }
            }
            val bytes = baos.toByteArray()
            if (bytes.isNotEmpty()) {
                val dims = if (widthStr.isNotBlank() && heightStr.isNotBlank()) "${widthStr}x${heightStr}" else null
                computeFingerprintFromSampleBytes(
                    sampleBytes = bytes,
                    fileSizeBytes = if (fileSize > 0L) fileSize else bytes.size.toLong(),
                    durationLabel = durationStr,
                    dimensionsLabel = dims
                )
            } else {
                VideoFingerprintResult()
            }
        }.getOrDefault(VideoFingerprintResult())

        return sampleResult.copy(
            metadataHints = metadataHintsBuilder.toString().trim().take(400)
        )
    }

    /**
     * Formats the remaining limited-time correction window (e.g., "47h 52m left") or "Expired".
     */
    fun formatCorrectionTimeRemaining(
        deadlineAtMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (deadlineAtMillis <= 0L) return "48h window active"
        val remainingMs = deadlineAtMillis - nowMillis
        if (remainingMs <= 0L) return "Window expired"
        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            hours >= 1L -> "${hours}h ${minutes}m left"
            minutes >= 1L -> "${minutes}m left"
            else -> "< 1m left"
        }
    }

    /**
     * Filters existing feed videos & shorts to include ONLY items uploaded by OTHER creators.
     * Ensures cross-creator-only copyright detection (a creator is never flagged against their own uploads).
     */
    fun collectOtherCreatorCatalogForCopyrightCheck(
        uploadingCreatorUid: String,
        videos: List<VideoItem>,
        shorts: List<ShortItem>
    ): OtherCreatorCatalogSnapshot {
        val otherVideos = videos.filterNot { video ->
            isSameCreatorUpload(
                uploadingCreatorUid = uploadingCreatorUid,
                itemOwnerUid = video.ownerUid,
                itemChannelId = video.channel.id
            )
        }
        val otherShorts = shorts.filterNot { shortItem ->
            isSameCreatorUpload(
                uploadingCreatorUid = uploadingCreatorUid,
                itemOwnerUid = shortItem.ownerUid,
                itemChannelId = shortItem.creator.id
            )
        }
        return OtherCreatorCatalogSnapshot(
            titles = (otherVideos.map { it.title } + otherShorts.map { it.title })
                .filter { it.isNotBlank() }
                .distinct(),
            fileNames = (otherVideos.mapNotNull { it.originalFileName } + otherShorts.mapNotNull { it.originalFileName })
                .filter { it.isNotBlank() }
                .distinct(),
            videoHashes = (otherVideos.mapNotNull { it.videoHash } + otherShorts.mapNotNull { it.videoHash })
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotBlank() }
                .toSet(),
            contentFingerprints = (otherVideos.mapNotNull { it.contentFingerprint } + otherShorts.mapNotNull { it.contentFingerprint })
                .map { it.trim().lowercase(Locale.ROOT) }
                .filter { it.isNotBlank() }
                .toSet()
        )
    }
}
