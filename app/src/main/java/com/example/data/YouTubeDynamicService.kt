package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class YouTubeOEmbedInfo(
    val videoId: String,
    val title: String,
    val authorName: String,
    val thumbnailUrl: String
)

object YouTubeDynamicService {

    private val ytIdRegex = Regex(
        """(?:youtube\.com/(?:watch\?.*v=|embed/|shorts/|live/)|youtu\.be/)([A-Za-z0-9_-]{11})"""
    )
    private val rawIdRegex = Regex("""^[A-Za-z0-9_-]{11}$""")

    fun extractYouTubeId(input: String): String? {
        val trimmed = input.trim()
        if (rawIdRegex.matches(trimmed)) return trimmed
        return ytIdRegex.find(trimmed)?.groupValues?.getOrNull(1)
    }

    suspend fun fetchOEmbedMetadata(videoId: String): YouTubeOEmbedInfo? =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetUrl = URLEncoder.encode(
                    "https://www.youtube.com/watch?v=$videoId",
                    "UTF-8"
                )
                val endpoint = "https://www.youtube.com/oembed?url=$targetUrl&format=json"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Accept", "application/json")
                }
                val oembed = try {
                    if (conn.responseCode in 200..299) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val json = JSONObject(body)
                        YouTubeOEmbedInfo(
                            videoId = videoId,
                            title = json.optString("title"),
                            authorName = json.optString("author_name"),
                            thumbnailUrl = json.optString(
                                "thumbnail_url",
                                "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
                            )
                        )
                    } else {
                        null
                    }
                } finally {
                    conn.disconnect()
                }
                if (oembed == null || !isEmbedAvailable(videoId)) {
                    null
                } else {
                    oembed
                }
            }.getOrNull()
        }

    private fun isEmbedAvailable(videoId: String): Boolean = runCatching {
        val embedConn = (URL("https://www.youtube.com/embed/$videoId").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Referer", "https://com.aistudio.vizmo.qxrktm/")
            setRequestProperty(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
            )
        }
        try {
            if (embedConn.responseCode !in 200..299) return@runCatching false
            val html = embedConn.inputStream.bufferedReader().use { it.readText() }
            val blocked = html.contains("UNPLAYABLE") ||
                html.contains("Video unavailable") ||
                html.contains("disabled by the video owner") ||
                html.contains("LOGIN_REQUIRED")
            !blocked
        } finally {
            embedConn.disconnect()
        }
    }.getOrDefault(true)

    suspend fun fetchSearchSuggestions(query: String): List<String> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.length < 2) return@withContext emptyList()
            runCatching {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val endpoint =
                    "https://suggestqueries.google.com/complete/search?client=firefox&ds=yt&q=$encoded"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        val root = JSONArray(body)
                        val suggestions = root.optJSONArray(1) ?: return@withContext emptyList()
                        buildList {
                            for (i in 0 until suggestions.length().coerceAtMost(8)) {
                                val text = suggestions.optString(i)
                                if (text.isNotBlank()) add(text)
                            }
                        }
                    } else {
                        emptyList()
                    }
                } finally {
                    conn.disconnect()
                }
            }.getOrDefault(emptyList())
        }
}
