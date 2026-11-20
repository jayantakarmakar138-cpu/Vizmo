package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MINUTE_MS = 60_000L
private const val HOUR_MS = 60 * MINUTE_MS
private const val DAY_MS = 24 * HOUR_MS
private const val WEEK_MS = 7 * DAY_MS
private const val MONTH_MS = 30 * DAY_MS

/**
 * Formats an epoch-millisecond timestamp into YouTube-style relative upload time
 * (e.g., "Just now", "15 mins ago", "23 hours ago", "3 days ago", or "Nov 18, 2026").
 */
fun formatRelativeUploadTime(
    createdAtMillis: Long,
    nowMillis: Long = System.currentTimeMillis()
): String {
    if (createdAtMillis <= 0L) return "Just now"
    val diff = (nowMillis - createdAtMillis).coerceAtLeast(0L)
    return when {
        diff < MINUTE_MS -> "Just now"
        diff < HOUR_MS -> {
            val mins = diff / MINUTE_MS
            if (mins == 1L) "1 min ago" else "$mins mins ago"
        }
        diff < DAY_MS -> {
            val hours = diff / HOUR_MS
            if (hours == 1L) "1 hour ago" else "$hours hours ago"
        }
        diff < WEEK_MS -> {
            val days = diff / DAY_MS
            if (days == 1L) "1 day ago" else "$days days ago"
        }
        diff < MONTH_MS -> {
            val weeks = diff / WEEK_MS
            if (weeks == 1L) "1 week ago" else "$weeks weeks ago"
        }
        else -> {
            SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(createdAtMillis))
        }
    }
}

/**
 * Derives an approximate epoch timestamp from human-readable labels such as
 * "23 hours ago" or "2 weeks ago" for curated catalog ordering.
 */
fun parseRelativeAgeMillis(
    timeAgoLabel: String,
    nowMillis: Long = System.currentTimeMillis()
): Long {
    val lower = timeAgoLabel.trim().lowercase(Locale.US)
    if (lower.contains("live") || lower.contains("streaming") || lower.contains("just now")) {
        return nowMillis
    }
    val value = Regex("(\\d+)").find(lower)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 1L
    val offset = when {
        lower.contains("min") -> value * MINUTE_MS
        lower.contains("hour") -> value * HOUR_MS
        lower.contains("day") -> value * DAY_MS
        lower.contains("week") -> value * WEEK_MS
        lower.contains("month") -> value * MONTH_MS
        lower.contains("year") -> value * 365L * DAY_MS
        else -> HOUR_MS
    }
    return (nowMillis - offset).coerceAtLeast(1L)
}
