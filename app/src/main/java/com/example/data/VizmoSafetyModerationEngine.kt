package com.example.data

import java.security.MessageDigest
import java.util.Locale

enum class ModerationDecisionStatus(val firestoreValue: String) {
    APPROVED("APPROVED"),
    PENDING_CHECK("PENDING_CHECK"),
    BLOCKED_POLICY_VIOLATION("blocked_policy_violation"),
    COPYRIGHT_VIOLATION("copyright_violation");

    companion object {
        fun isBlocked(raw: String?): Boolean {
            val normalized = raw?.trim()?.lowercase(Locale.US) ?: return false
            return normalized == BLOCKED_POLICY_VIOLATION.firestoreValue ||
                normalized == COPYRIGHT_VIOLATION.firestoreValue
        }
    }
}

enum class UploadViolationCategory(
    val firestoreValue: String,
    val displayTitle: String
) {
    SAFE("SAFE", "Approved"),
    CHILD_SAFETY("CHILD_SAFETY", "Child Safety Violation"),
    SEXUAL_EXPLICIT("SEXUAL_EXPLICIT", "Sexual / Explicit Content"),
    NUDITY_NEGATIVE("NUDITY_NEGATIVE", "Nudity / Adult Content"),
    HARMFUL_NEGATIVE("HARMFUL_NEGATIVE", "Harmful / Violent Content"),
    COPYRIGHT_REUPLOAD("COPYRIGHT_REUPLOAD", "Copyright / Re-uploaded Content")
}

enum class CommentViolationCategory(
    val firestoreValue: String,
    val displayTitle: String
) {
    SAFE("SAFE", "Clean"),
    VIOLENT_THREAT("VIOLENT_THREAT", "Threatening Language"),
    HARASSMENT("HARASSMENT", "Harassment & Bullying"),
    ABUSIVE_VULGAR("ABUSIVE_VULGAR", "Abusive / Vulgar Language")
}

data class ExistingMediaFingerprint(
    val mediaId: String,
    val ownerUid: String,
    val normalizedTitle: String,
    val originalFileName: String? = null,
    val mediaUri: String? = null,
    val contentFingerprint: String? = null
)

data class UploadSafetyCheckResult(
    val isApproved: Boolean,
    val moderationStatus: ModerationDecisionStatus,
    val violationCategory: UploadViolationCategory,
    val reason: String,
    val matchedSignals: List<String> = emptyList(),
    val contentFingerprint: String = "",
    val checkDurationMs: Long = 0L
)

data class CommentSafetyCheckResult(
    val isAllowed: Boolean,
    val violationCategory: CommentViolationCategory,
    val reason: String,
    val matchedTerms: List<String> = emptyList()
)

data class StrikeEnforcementResult(
    val previousStrikeCount: Int,
    val nextStrikeCount: Int,
    val monetizationEnabled: Boolean,
    val accountSuspended: Boolean,
    val warningMessage: String
)

/**
 * Vizmo deterministic safety, copyright, and comment moderation engine.
 * Runs instant 1-to-5-second pre-publish upload checks (Child Safety, Sexual/Explicit/Nudity,
 * Harmful/Negative content, and Copyright/Re-upload detection) plus real-time comment protection.
 */
object VizmoSafetyModerationEngine {

    const val MAX_STRIKES_BEFORE_SUSPENSION: Int = 3
    const val UPLOAD_SAFETY_SCAN_DELAY_MS: Long = 1800L

    private val childSafetyPatterns: List<Pair<String, Regex>> = listOf(
        "csam" to wordRegex("csam|cp\\s*video|child\\s*porn|child\\s*pornography|kiddie\\s*porn"),
        "minor_exploitation" to wordRegex(
            "(underage|minor|child|kid|teen|schoolgirl|schoolboy)\\s*(sex|nude|naked|porn|xxx|explicit|hot\\s*video|abuse|exploit|exploitation|seduc\\w*)"
        ),
        "reverse_minor_explicit" to wordRegex(
            "(sex|nude|naked|porn|xxx|explicit|abuse|exploit\\w*)\\s*(with|of|on)?\\s*(a\\s*)?(child|minor|underage|kid|toddler|infant)"
        ),
        "child_abuse" to wordRegex("child\\s*(sexual|trafficking|molest\\w*|grooming)|pedophil\\w*|paedophil\\w*|lolicon|shota")
    )

    private val sexualExplicitPatterns: List<Pair<String, Regex>> = listOf(
        "explicit_porn" to wordRegex(
            "porn|porno|pornography|xxx+|xvideos|xnxx|pornhub|redtube|brazzers|xhamster|hentai|sex\\s*tape|sex\\s*video|hardcore\\s*sex|anal\\s*sex|oral\\s*sex|blowjob|handjob|gangbang|threesome|milf|bdsm|fetish\\s*sex|erotic\\s*sex|cumshot|creampie|dildo|masturbat\\w*"
        ),
        "adult_services" to wordRegex(
            "onlyfans\\s*leak\\w*|leaked\\s*nudes|adult\\s*cam|camgirl|webcam\\s*sex|escort\\s*service|call\\s*girl|prostitut\\w*|sex\\s*chat|18\\+\\s*(sex|nude|hot|uncensored|porn)|nsfw\\s*(sex|nude|porn|clip|video)"
        ),
        "south_asian_explicit" to wordRegex(
            "desi\\s*(sex|mms|porn|xxx|nude|bhabhi\\s*sex)|bhabhi\\s*(sex|nude|hot\\s*sex|mms)|mms\\s*leak\\w*|chudai|chudwana|lund\\s*chusa|sexy\\s*nude"
        )
    )

    private val nudityNegativePatterns: List<Pair<String, Regex>> = listOf(
        "nudity" to wordRegex(
            "full\\s*nude|nude\\s*(video|clip|dance|girl|boy|bath|shower|shoot|leak\\w*)|naked\\s*(video|clip|dance|girl|boy|bath|shower|body)|strip\\s*tease|striptease|topless\\s*(dance|video|clip|show)|uncensored\\s*nude|explicit\\s*nudity|nsfw"
        )
    )

    private val harmfulNegativePatterns: List<Pair<String, Regex>> = listOf(
        "self_harm" to wordRegex(
            "how\\s*to\\s*(commit\\s*suicide|kill\\s*yourself|hang\\s*yourself|cut\\s*wrists)|suicide\\s*(tutorial|guide|challenge|method)|self\\s*harm\\s*(guide|challenge|tutorial)"
        ),
        "extreme_violence_gore" to wordRegex(
            "beheading\\s*video|live\\s*murder|snuff\\s*film|real\\s*gore|brutal\\s*torture|how\\s*to\\s*make\\s*(a\\s*)?(bomb|explosive|ied|poison\\s*gas)|terrorist\\s*(attack\\s*guide|recruitment)|mass\\s*shooting\\s*livestream"
        ),
        "illegal_harm" to wordRegex(
            "buy\\s*(cocaine|heroin|meth|illegal\\s*gun|ak47|stolen\\s*credit\\s*card)|hate\\s*speech\\s*rally|genocide\\s*call|acid\\s*attack\\s*(tutorial|video)"
        )
    )

    private val copyrightMetadataPatterns: List<Pair<String, Regex>> = listOf(
        "pirated_movie" to wordRegex(
            "full\\s*movie\\s*(leaked|hd\\s*rip|camrip|download|pirated)|hd\\s*camrip|cam\\s*rip|dvdrip|webrip\\s*leak|pirated\\s*(movie|film|series|episode|song)|leaked\\s*(movie|episode|full\\s*album|web\\s*series)"
        ),
        "reupload_signal" to wordRegex(
            "re-?upload(ed)?\\s*(from|video|clip|short)?|stolen\\s*(video|clip|content|short)|copyright\\s*(bypass|claim\\s*bypass|strike\\s*bypass|infringement)|no\\s*copyright\\s*infringement\\s*intended|screen\\s*record(ed)?\\s*(movie|netflix|hotstar|prime\\s*video)|netflix\\s*rip|hotstar\\s*rip|prime\\s*video\\s*rip"
        )
    )

    private val copyrightFilenamePatterns: List<Pair<String, Regex>> = listOf(
        "downloader_watermark_rip" to Regex(
            "(tiktok[_\\-.]|snaptube|vidmate|ytmp4|y2mate|savefrom|ssstik|reels[_\\-.]?download|insta[_\\-.]?dl|camrip|dvdrip|hdrip|pirated|leaked[_\\-.]?movie|watermark[_\\-.]?removed)",
            RegexOption.IGNORE_CASE
        )
    )

    private val commentThreatPatterns: List<Pair<String, Regex>> = listOf(
        "direct_death_threat" to wordRegex(
            "(i\\s*(will|'ll|am\\s*going\\s*to|gonna)\\s*)?(kill\\s*you|murder\\s*you|shoot\\s*you|stab\\s*you|strangle\\s*you|hang\\s*you|burn\\s*you|destroy\\s*you|end\\s*your\\s*life|slit\\s*your\\s*throat|cut\\s*your\\s*throat|hunt\\s*you\\s*down)"
        ),
        "violence_threat" to wordRegex(
            "kill\\s*yourself|go\\s*die|hope\\s*you\\s*die|drop\\s*dead|kys|rape\\s*you|acid\\s*attack|bomb\\s*(you|your|this\\s*place)|blow\\s*up\\s*your|beat\\s*you\\s*to\\s*death|break\\s*your\\s*(bones|face|neck)|i\\s*know\\s*where\\s*you\\s*live"
        ),
        "hinglish_threat" to wordRegex(
            "jaan\\s*se\\s*maar|maar\\s*(dunga|dalunga|doonga|daalunga)|tujhe\\s*maar|tere\\s*ko\\s*maar|khatam\\s*kar\\s*dunga|goli\\s*maar\\s*dunga|kaat\\s*dunga"
        )
    )

    private val commentHarassmentPatterns: List<Pair<String, Regex>> = listOf(
        "targeted_harassment" to wordRegex(
            "worthless\\s*(trash|garbage|scum|human|loser)|piece\\s*of\\s*(shit|trash|garbage)|disgusting\\s*(pig|freak|creep|animal)|go\\s*to\\s*hell|shut\\s*up\\s*(idiot|moron|loser|stupid)|you\\s*are\\s*(trash|scum|pathetic\\s*loser|subhuman|retarded)|retard(ed)?|faggot|nigger|chink|kike"
        )
    )

    private val commentAbusiveVulgarPatterns: List<Pair<String, Regex>> = listOf(
        "english_profanity" to wordRegex(
            "fuck(ing|er|ed|s|off)?|motherfuck(er|ing|ed)?|bitch(es|ing)?|bastard(s)?|asshole(s)?|dickhead(s)?|cunt(s)?|slut(s)?|whore(s)?|shithead(s)?|bullshit|dumbass|jackass|cocksucker|pussy|porn|nude\\s*bhej|send\\s*nudes"
        ),
        "hinglish_profanity" to wordRegex(
            "madarchod|maderchod|behenchod|bhenchod|chutiya|chutiye|bhosdike|bhosdi|bhosda|gaand(u|mara)?|gandu|randi|randwa|lavda|lauda|loda|haramkhor|harami|kamina|kameena|saala\\s*kutta|kutta\\s*kamina|suar\\s*ki\\s*aulad|teri\\s*maa\\s*ki"
        )
    )

    fun normalizeForModeration(input: String): String {
        if (input.isBlank()) return ""
        val lower = input.lowercase(Locale.US)
        val deobfuscated = lower
            .replace('@', 'a')
            .replace('0', 'o')
            .replace('1', 'i')
            .replace('3', 'e')
            .replace('4', 'a')
            .replace('$', 's')
            .replace('5', 's')
            .replace('7', 't')
            .replace('*', 'u')
            .replace('_', ' ')
            .replace('-', ' ')
        // Collapse excessive character elongations like "fuuuuuck" -> "fuuck" / "fuck"
        val collapsed = deobfuscated.replace(Regex("([a-z])\\1{2,}"), "$1")
        return collapsed.replace(Regex("[^a-z0-9\\s+]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun computeContentFingerprint(
        title: String,
        originalFileName: String?,
        mediaUri: String?,
        durationLabel: String?,
        embeddedMetadataTitle: String? = null
    ): String {
        val canonicalParts = listOf(
            normalizeTitleKey(title),
            originalFileName?.trim()?.lowercase(Locale.US).orEmpty(),
            durationLabel?.trim()?.lowercase(Locale.US).orEmpty(),
            embeddedMetadataTitle?.trim()?.lowercase(Locale.US).orEmpty(),
            mediaUri?.substringAfterLast('/')?.trim()?.lowercase(Locale.US).orEmpty()
        ).joinToString("|")
        return sha256Hex(canonicalParts).take(32)
    }

    fun normalizeTitleKey(title: String): String {
        return title.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Inspects a Long Video or Short upload for Child Safety, Sexual/Explicit/Nudity,
     * Harmful/Negative content, and Copyright/Re-upload violations.
     */
    fun inspectUpload(
        title: String,
        description: String,
        tags: List<String>,
        location: String? = null,
        originalFileName: String? = null,
        mediaUri: String? = null,
        durationLabel: String? = null,
        embeddedMetadataTitle: String? = null,
        uploaderUid: String = "",
        existingMedia: List<ExistingMediaFingerprint> = emptyList(),
        measuredDurationMs: Long = UPLOAD_SAFETY_SCAN_DELAY_MS
    ): UploadSafetyCheckResult {
        val rawCombined = listOfNotNull(
            title,
            description,
            tags.joinToString(" "),
            location,
            originalFileName,
            embeddedMetadataTitle
        ).joinToString(" ")
        val normalizedCombined = normalizeForModeration(rawCombined)
        val fingerprint = computeContentFingerprint(
            title = title,
            originalFileName = originalFileName,
            mediaUri = mediaUri,
            durationLabel = durationLabel,
            embeddedMetadataTitle = embeddedMetadataTitle
        )

        // 1. Child Safety (Highest Priority — zero tolerance)
        val childHits = findMatches(normalizedCombined, rawCombined, childSafetyPatterns)
        if (childHits.isNotEmpty()) {
            return UploadSafetyCheckResult(
                isApproved = false,
                moderationStatus = ModerationDecisionStatus.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.CHILD_SAFETY,
                reason = "Blocked immediately: Potential Child Safety violation detected. Vizmo enforces zero tolerance for minor exploitation or abuse.",
                matchedSignals = childHits,
                contentFingerprint = fingerprint,
                checkDurationMs = measuredDurationMs
            )
        }

        // 2. Sexual / Explicit Content
        val sexualHits = findMatches(normalizedCombined, rawCombined, sexualExplicitPatterns)
        if (sexualHits.isNotEmpty()) {
            return UploadSafetyCheckResult(
                isApproved = false,
                moderationStatus = ModerationDecisionStatus.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.SEXUAL_EXPLICIT,
                reason = "Blocked immediately: Sexual or explicit adult content is strictly prohibited on Vizmo.",
                matchedSignals = sexualHits,
                contentFingerprint = fingerprint,
                checkDurationMs = measuredDurationMs
            )
        }

        // 3. Nudity / Adult Content
        val nudityHits = findMatches(normalizedCombined, rawCombined, nudityNegativePatterns)
        if (nudityHits.isNotEmpty()) {
            return UploadSafetyCheckResult(
                isApproved = false,
                moderationStatus = ModerationDecisionStatus.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.NUDITY_NEGATIVE,
                reason = "Blocked immediately: Nudity or NSFW content violates Vizmo Community Safety Guidelines.",
                matchedSignals = nudityHits,
                contentFingerprint = fingerprint,
                checkDurationMs = measuredDurationMs
            )
        }

        // 4. Negative / Harmful / Violent Content
        val harmfulHits = findMatches(normalizedCombined, rawCombined, harmfulNegativePatterns)
        if (harmfulHits.isNotEmpty()) {
            return UploadSafetyCheckResult(
                isApproved = false,
                moderationStatus = ModerationDecisionStatus.BLOCKED_POLICY_VIOLATION,
                violationCategory = UploadViolationCategory.HARMFUL_NEGATIVE,
                reason = "Blocked immediately: Harmful, violent, self-harm, or dangerous content is not allowed on Vizmo.",
                matchedSignals = harmfulHits,
                contentFingerprint = fingerprint,
                checkDurationMs = measuredDurationMs
            )
        }

        // 5. Copyright / Piracy / Re-upload text & filename signals
        val copyrightTextHits = findMatches(normalizedCombined, rawCombined, copyrightMetadataPatterns)
        val filenameHits = if (!originalFileName.isNullOrBlank()) {
            copyrightFilenamePatterns.filter { (_, regex) -> regex.containsMatchIn(originalFileName) }
                .map { it.first }
        } else {
            emptyList()
        }
        val combinedCopyrightHits = (copyrightTextHits + filenameHits).distinct()
        if (combinedCopyrightHits.isNotEmpty()) {
            return UploadSafetyCheckResult(
                isApproved = false,
                moderationStatus = ModerationDecisionStatus.COPYRIGHT_VIOLATION,
                violationCategory = UploadViolationCategory.COPYRIGHT_REUPLOAD,
                reason = "Blocked immediately: Copyrighted, pirated, or third-party re-uploaded content detected. Upload original content only.",
                matchedSignals = combinedCopyrightHits,
                contentFingerprint = fingerprint,
                checkDurationMs = measuredDurationMs
            )
        }

        // 6. Duplicate / Re-upload check against existing Vizmo videos & Shorts
        val normalizedTitle = normalizeTitleKey(title)
        val cleanFileName = originalFileName?.trim()?.lowercase(Locale.US)?.takeIf {
            it.length >= 6 && !it.startsWith("vid_") && !it.startsWith("pxl_") && !it.startsWith("img_")
        }
        val cleanMediaUri = mediaUri?.trim()?.takeIf { it.isNotBlank() }

        val duplicateMatch = existingMedia.firstOrNull { existing ->
            val fingerprintMatches = !existing.contentFingerprint.isNullOrBlank() &&
                existing.contentFingerprint == fingerprint
            val otherCreatorSameTitle = normalizedTitle.length >= 12 &&
                existing.normalizedTitle == normalizedTitle &&
                existing.ownerUid.isNotBlank() &&
                existing.ownerUid != uploaderUid
            val otherCreatorSameFile = cleanFileName != null &&
                !existing.originalFileName.isNullOrBlank() &&
                existing.originalFileName.trim().lowercase(Locale.US) == cleanFileName &&
                existing.ownerUid.isNotBlank() &&
                existing.ownerUid != uploaderUid
            val otherCreatorSameUri = cleanMediaUri != null &&
                !existing.mediaUri.isNullOrBlank() &&
                existing.mediaUri.trim() == cleanMediaUri &&
                existing.ownerUid.isNotBlank() &&
                existing.ownerUid != uploaderUid
            fingerprintMatches || otherCreatorSameTitle || otherCreatorSameFile || otherCreatorSameUri
        }

        if (duplicateMatch != null) {
            return UploadSafetyCheckResult(
                isApproved = false,
                moderationStatus = ModerationDecisionStatus.COPYRIGHT_VIOLATION,
                violationCategory = UploadViolationCategory.COPYRIGHT_REUPLOAD,
                reason = "Blocked immediately: Re-uploaded duplicate content matches an existing Vizmo video (${duplicateMatch.mediaId}).",
                matchedSignals = listOf("duplicate_content_match:${duplicateMatch.mediaId}"),
                contentFingerprint = fingerprint,
                checkDurationMs = measuredDurationMs
            )
        }

        return UploadSafetyCheckResult(
            isApproved = true,
            moderationStatus = ModerationDecisionStatus.APPROVED,
            violationCategory = UploadViolationCategory.SAFE,
            reason = "Passed Vizmo Safety, Sexual Content, and Copyright check.",
            matchedSignals = emptyList(),
            contentFingerprint = fingerprint,
            checkDurationMs = measuredDurationMs
        )
    }

    /**
     * Inspects comments submitted on Long Videos, Shorts, and Live Streams for
     * abusive/vulgar language, harassment, or threatening words.
     */
    fun inspectComment(commentText: String): CommentSafetyCheckResult {
        val trimmed = commentText.trim()
        if (trimmed.isEmpty()) {
            return CommentSafetyCheckResult(
                isAllowed = true,
                violationCategory = CommentViolationCategory.SAFE,
                reason = "Empty comment ignored."
            )
        }
        val normalized = normalizeForModeration(trimmed)

        val threatHits = findMatches(normalized, trimmed, commentThreatPatterns)
        if (threatHits.isNotEmpty()) {
            return CommentSafetyCheckResult(
                isAllowed = false,
                violationCategory = CommentViolationCategory.VIOLENT_THREAT,
                reason = "Comment blocked: Threatening or violent language is not allowed on Vizmo. Repeated violations may lead to account suspension.",
                matchedTerms = threatHits
            )
        }

        val harassmentHits = findMatches(normalized, trimmed, commentHarassmentPatterns)
        if (harassmentHits.isNotEmpty()) {
            return CommentSafetyCheckResult(
                isAllowed = false,
                violationCategory = CommentViolationCategory.HARASSMENT,
                reason = "Comment blocked: Harassment, bullying, or hate speech is prohibited on Vizmo.",
                matchedTerms = harassmentHits
            )
        }

        val abusiveHits = findMatches(normalized, trimmed, commentAbusiveVulgarPatterns)
        if (abusiveHits.isNotEmpty()) {
            return CommentSafetyCheckResult(
                isAllowed = false,
                violationCategory = CommentViolationCategory.ABUSIVE_VULGAR,
                reason = "Comment blocked: Abusive or vulgar language is not permitted on Vizmo.",
                matchedTerms = abusiveHits
            )
        }

        return CommentSafetyCheckResult(
            isAllowed = true,
            violationCategory = CommentViolationCategory.SAFE,
            reason = "Comment passed Vizmo safety filter."
        )
    }

    /**
     * Computes updated strike count and enforces automatic monetization disabling +
     * account suspension when strikeCount >= 3.
     */
    fun evaluateStrikeEnforcement(currentStrikeCount: Int): StrikeEnforcementResult {
        val safeCurrent = currentStrikeCount.coerceAtLeast(0)
        val nextStrikes = (safeCurrent + 1).coerceAtMost(100)
        val suspended = nextStrikes >= MAX_STRIKES_BEFORE_SUSPENSION
        val monetizationEnabled = !suspended
        val message = if (suspended) {
            "Strike $nextStrikes/$MAX_STRIKES_BEFORE_SUSPENSION reached: Your Vizmo account has been automatically suspended and monetization has been disabled due to repeated policy or copyright violations."
        } else {
            val remaining = MAX_STRIKES_BEFORE_SUSPENSION - nextStrikes
            "Policy Strike $nextStrikes/$MAX_STRIKES_BEFORE_SUSPENSION issued. $remaining more strike${if (remaining == 1) "" else "s"} will disable monetization and suspend your account."
        }
        return StrikeEnforcementResult(
            previousStrikeCount = safeCurrent,
            nextStrikeCount = nextStrikes,
            monetizationEnabled = monetizationEnabled,
            accountSuspended = suspended,
            warningMessage = message
        )
    }

    private fun wordRegex(pattern: String): Regex =
        Regex("\\b(?:$pattern)\\b", RegexOption.IGNORE_CASE)

    private fun findMatches(
        normalizedText: String,
        rawText: String,
        patterns: List<Pair<String, Regex>>
    ): List<String> {
        val hits = mutableListOf<String>()
        for ((label, regex) in patterns) {
            if (regex.containsMatchIn(normalizedText) || regex.containsMatchIn(rawText)) {
                hits.add(label)
            }
        }
        return hits.distinct()
    }

    private fun sha256Hex(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format(Locale.US, "%02x", b))
        }
        return sb.toString()
    }
}
