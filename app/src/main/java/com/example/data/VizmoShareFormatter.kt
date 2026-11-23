package com.example.data

/**
 * Builds clean, platform-agnostic share text & deep links for WhatsApp, Telegram,
 * SMS, social apps, and clipboard copy across Vizmo videos, Shorts, and creator profiles.
 */
object VizmoShareFormatter {

    private const val BASE_WEB_URL = "https://vizmo.app"

    fun buildMediaUrl(mediaId: String?, isShort: Boolean): String {
        val cleanId = mediaId?.trim()?.takeIf { it.isNotBlank() } ?: return BASE_WEB_URL
        val segment = if (isShort) "shorts" else "watch"
        return "$BASE_WEB_URL/$segment/$cleanId"
    }

    fun buildChannelUrl(channelId: String?, handle: String? = null): String {
        val cleanId = channelId?.trim()?.takeIf { it.isNotBlank() }
        if (cleanId != null) {
            return "$BASE_WEB_URL/channel/$cleanId"
        }
        val cleanHandle = handle?.trim()?.removePrefix("@")?.takeIf { it.isNotBlank() }
        return if (cleanHandle != null) "$BASE_WEB_URL/@$cleanHandle" else BASE_WEB_URL
    }

    fun buildMediaSharePayload(
        title: String,
        mediaId: String?,
        isShort: Boolean,
        creatorName: String? = null
    ): Pair<String, String> {
        val safeTitle = title.trim().ifBlank { if (isShort) "Vizmo Short" else "Vizmo Video" }
        val kindLabel = if (isShort) "Vizmo Short" else "Vizmo"
        val url = buildMediaUrl(mediaId, isShort)
        val bySuffix = creatorName?.trim()?.takeIf { it.isNotBlank() }?.let { " by $it" }.orEmpty()
        val subject = "$safeTitle — $kindLabel"
        val body = "Watch \"$safeTitle\"$bySuffix on $kindLabel!\n$url"
        return subject to body
    }

    fun buildChannelSharePayload(
        channelName: String,
        handle: String,
        channelId: String?
    ): Pair<String, String> {
        val safeName = channelName.trim().ifBlank { "Vizmo Creator" }
        val normalizedHandle = handle.trim().let {
            when {
                it.isBlank() -> ""
                it.startsWith("@") -> " ($it)"
                else -> " (@$it)"
            }
        }
        val url = buildChannelUrl(channelId, handle)
        val subject = "$safeName on Vizmo"
        val body = "Check out $safeName$normalizedHandle on Vizmo!\n$url"
        return subject to body
    }
}
