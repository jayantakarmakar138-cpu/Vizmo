package com.example.data.model

import android.os.Build
import com.example.BuildConfig

const val SUPPORT_DESCRIPTION_MAX_CHARS = 1000
const val SUPPORT_SCREENSHOT_MAX_WIDTH_PX = 720
const val SUPPORT_SCREENSHOT_INITIAL_JPEG_QUALITY = 60
const val SUPPORT_SCREENSHOT_MAX_BYTES = 200 * 1024 // 200 KB

enum class SupportIssueCategory(val label: String) {
    APP_BUG_CRASH("App Bug / Crash"),
    UPLOAD_ISSUE("Video or Short Upload Issue"),
    MONETIZATION_PAYOUTS("Monetization & Payouts"),
    LIVE_STREAM_ISSUE("Live Stream Issue"),
    ACCOUNT_PROFILE_ISSUE("Account / Profile Issue"),
    OTHER("Other");

    companion object {
        val allowedLabels: Set<String> = entries.map { it.label }.toSet()

        fun fromLabel(raw: String?): SupportIssueCategory {
            val clean = raw?.trim().orEmpty()
            return entries.firstOrNull { it.label.equals(clean, ignoreCase = true) } ?: OTHER
        }
    }
}

enum class SupportTicketStatus(
    val firestoreValue: String,
    val displayLabel: String
) {
    OPEN("Open", "Open"),
    IN_PROGRESS("In Progress", "In Progress"),
    RESOLVED("Resolved", "Resolved");

    companion object {
        fun fromValue(raw: String?): SupportTicketStatus {
            val clean = raw?.trim()?.lowercase().orEmpty()
            return when (clean) {
                "in_progress", "in progress", "in-progress" -> IN_PROGRESS
                "resolved", "closed", "fixed" -> RESOLVED
                else -> OPEN
            }
        }
    }
}

data class SupportTicketReply(
    val sender: String = "Vizmo Support",
    val message: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

data class SupportTicket(
    val ticketId: String,
    val userId: String,
    val userName: String,
    val userHandle: String,
    val userEmail: String,
    val category: SupportIssueCategory,
    val description: String,
    val screenshotUrl: String = "",
    val screenshotBase64: String = "",
    val storagePath: String? = null,
    val deviceInfo: String = "",
    val status: SupportTicketStatus = SupportTicketStatus.OPEN,
    val adminReply: String = "",
    val replies: List<SupportTicketReply> = emptyList(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = createdAtMillis
) {
    val effectiveReplyText: String
        get() = adminReply.trim().ifBlank {
            replies.lastOrNull { it.message.isNotBlank() }?.message.orEmpty()
        }

    val hasAdminReply: Boolean
        get() = effectiveReplyText.isNotBlank()

    val hasScreenshot: Boolean
        get() = screenshotBase64.isNotBlank() || screenshotUrl.isNotBlank()
}

fun buildSupportDeviceInfo(): String {
    val appVersion = runCatching {
        "Vizmo v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"
    }.getOrDefault("Vizmo Android")
    val androidVersion = runCatching {
        "Android ${Build.VERSION.RELEASE ?: "?"} (API ${Build.VERSION.SDK_INT})"
    }.getOrDefault("Android")
    val deviceModel = runCatching {
        val mfr = Build.MANUFACTURER?.trim().orEmpty()
        val model = Build.MODEL?.trim().orEmpty()
        when {
            mfr.isNotBlank() && model.isNotBlank() && model.startsWith(mfr, ignoreCase = true) -> model
            mfr.isNotBlank() && model.isNotBlank() -> "$mfr $model"
            model.isNotBlank() -> model
            else -> "Android Device"
        }
    }.getOrDefault("Android Device")

    return "$appVersion • $androidVersion • $deviceModel".take(200)
}

fun formatSupportTicketRelativeTime(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    if (timestampMillis <= 0L) return "Just now"
    val diffMs = (nowMillis - timestampMillis).coerceAtLeast(0L)
    val minutes = diffMs / 60_000L
    val hours = minutes / 60L
    val days = hours / 24L
    return when {
        minutes < 1L -> "Just now"
        minutes < 60L -> "${minutes}m ago"
        hours < 24L -> "${hours}h ago"
        days < 7L -> "${days}d ago"
        else -> "${days / 7L}w ago"
    }
}
