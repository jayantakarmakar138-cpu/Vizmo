package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.vizmoDataStore by preferencesDataStore(name = "vizmo_user_prefs")

data class PersistedUserState(
    val subscribedChannelIds: Set<String> = VizmoSampleCatalog.initialSubscribedChannelIds,
    val likedVideoIds: Set<String> = emptySet(),
    val dislikedVideoIds: Set<String> = emptySet(),
    val watchLaterIds: Set<String> = setOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ"),
    val likedShortIds: Set<String> = emptySet(),
    val historyVideoIds: List<String> = listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE"),
    val categoryInterests: Map<String, Int> = emptyMap(),
    val channelMembershipsByCreatorId: Map<String, String> = emptyMap()
)

class VizmoPreferencesRepository(private val context: Context) {

    private object Keys {
        val SUBSCRIBED_CHANNELS = stringSetPreferencesKey("subscribed_channels")
        val LIKED_VIDEOS = stringSetPreferencesKey("liked_videos")
        val DISLIKED_VIDEOS = stringSetPreferencesKey("disliked_videos")
        val WATCH_LATER = stringSetPreferencesKey("watch_later")
        val LIKED_SHORTS = stringSetPreferencesKey("liked_shorts")
        val WATCH_HISTORY = stringPreferencesKey("watch_history_csv")
        val CATEGORY_INTERESTS = stringPreferencesKey("category_interests_csv")
        val CHANNEL_MEMBERSHIPS = stringPreferencesKey("channel_memberships_csv")
    }

    val userState: Flow<PersistedUserState> = context.vizmoDataStore.data
        .map { prefs ->
            val historyCsv = prefs[Keys.WATCH_HISTORY]
            val historyList = if (historyCsv == null) {
                listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE")
            } else if (historyCsv.isBlank()) {
                emptyList()
            } else {
                historyCsv.split(",").filter { it.isNotBlank() }
            }
            val parsedInterests = parseCategoryInterestsCsv(prefs[Keys.CATEGORY_INTERESTS])
            val parsedMemberships = parseChannelMembershipsCsv(prefs[Keys.CHANNEL_MEMBERSHIPS])
            PersistedUserState(
                subscribedChannelIds = prefs[Keys.SUBSCRIBED_CHANNELS]
                    ?: VizmoSampleCatalog.initialSubscribedChannelIds,
                likedVideoIds = prefs[Keys.LIKED_VIDEOS] ?: emptySet(),
                dislikedVideoIds = prefs[Keys.DISLIKED_VIDEOS] ?: emptySet(),
                watchLaterIds = prefs[Keys.WATCH_LATER] ?: setOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ"),
                likedShortIds = prefs[Keys.LIKED_SHORTS] ?: emptySet(),
                historyVideoIds = historyList,
                categoryInterests = parsedInterests,
                channelMembershipsByCreatorId = parsedMemberships
            )
        }
        .catch { error ->
            if (error is CancellationException) throw error
            emit(PersistedUserState())
        }

    suspend fun toggleSubscribe(channelId: String) {
        context.vizmoDataStore.edit { prefs ->
            val current = (prefs[Keys.SUBSCRIBED_CHANNELS]
                ?: VizmoSampleCatalog.initialSubscribedChannelIds).toMutableSet()
            if (!current.add(channelId)) {
                current.remove(channelId)
            }
            prefs[Keys.SUBSCRIBED_CHANNELS] = current
        }
    }

    suspend fun toggleLikeVideo(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val likes = (prefs[Keys.LIKED_VIDEOS] ?: emptySet()).toMutableSet()
            val dislikes = (prefs[Keys.DISLIKED_VIDEOS] ?: emptySet()).toMutableSet()
            if (likes.contains(videoId)) {
                likes.remove(videoId)
            } else {
                likes.add(videoId)
                dislikes.remove(videoId)
            }
            prefs[Keys.LIKED_VIDEOS] = likes
            prefs[Keys.DISLIKED_VIDEOS] = dislikes
        }
    }

    suspend fun toggleDislikeVideo(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val likes = (prefs[Keys.LIKED_VIDEOS] ?: emptySet()).toMutableSet()
            val dislikes = (prefs[Keys.DISLIKED_VIDEOS] ?: emptySet()).toMutableSet()
            if (dislikes.contains(videoId)) {
                dislikes.remove(videoId)
            } else {
                dislikes.add(videoId)
                likes.remove(videoId)
            }
            prefs[Keys.LIKED_VIDEOS] = likes
            prefs[Keys.DISLIKED_VIDEOS] = dislikes
        }
    }

    suspend fun toggleWatchLater(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val current = (prefs[Keys.WATCH_LATER] ?: setOf("yt_1ZYbU82GVz4", "yt_LXb3EKWsInQ")).toMutableSet()
            if (!current.add(videoId)) {
                current.remove(videoId)
            }
            prefs[Keys.WATCH_LATER] = current
        }
    }

    suspend fun toggleLikeShort(shortId: String) {
        context.vizmoDataStore.edit { prefs ->
            val current = (prefs[Keys.LIKED_SHORTS] ?: emptySet()).toMutableSet()
            if (!current.add(shortId)) {
                current.remove(shortId)
            }
            prefs[Keys.LIKED_SHORTS] = current
        }
    }

    suspend fun recordWatchHistory(videoId: String) {
        context.vizmoDataStore.edit { prefs ->
            val existing = prefs[Keys.WATCH_HISTORY]
                ?.split(",")
                ?.filter { it.isNotBlank() }
                ?: listOf("yt_4xDzrJKXOOY", "yt_n61ULEU7CO0", "yt_M7lc1UVf-VE")
            val updated = (listOf(videoId) + existing.filter { it != videoId }).take(20)
            prefs[Keys.WATCH_HISTORY] = updated.joinToString(",")
        }
    }

    suspend fun saveCategoryInterests(interests: Map<String, Int>) {
        context.vizmoDataStore.edit { prefs ->
            val encoded = interests.entries
                .mapNotNull { (key, value) ->
                    val cleanKey = key.trim().uppercase().replace(Regex("[^A-Z0-9_]"), "").take(32)
                    val cleanVal = value.coerceIn(0, 10_000)
                    if (cleanKey.isNotBlank() && cleanVal > 0) cleanKey to cleanVal else null
                }
                .sortedByDescending { it.second }
                .take(20)
                .joinToString(",") { "${it.first}:${it.second}" }
            prefs[Keys.CATEGORY_INTERESTS] = encoded
        }
    }

    private fun parseCategoryInterestsCsv(csv: String?): Map<String, Int> {
        if (csv.isNullOrBlank()) return emptyMap()
        return csv.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size != 2) return@mapNotNull null
                val key = parts[0].trim().uppercase().take(32)
                val score = parts[1].trim().toIntOrNull()?.coerceIn(0, 10_000) ?: return@mapNotNull null
                if (key.isNotBlank() && score > 0) key to score else null
            }
            .take(20)
            .toMap()
    }

    suspend fun saveChannelMembership(creatorId: String, tierId: String?) {
        val cleanCreatorId = creatorId.trim().replace(",", "_").replace(":", "_").take(128)
        if (cleanCreatorId.isBlank()) return
        context.vizmoDataStore.edit { prefs ->
            val current = parseChannelMembershipsCsv(prefs[Keys.CHANNEL_MEMBERSHIPS]).toMutableMap()
            val cleanTier = tierId?.trim()?.uppercase()?.take(32)?.takeIf { it.isNotBlank() }
            if (cleanTier == null) {
                current.remove(cleanCreatorId)
            } else {
                current[cleanCreatorId] = cleanTier
            }
            prefs[Keys.CHANNEL_MEMBERSHIPS] = current.entries
                .take(100)
                .joinToString(",") { "${it.key}:${it.value}" }
        }
    }

    private fun parseChannelMembershipsCsv(csv: String?): Map<String, String> {
        if (csv.isNullOrBlank()) return emptyMap()
        return csv.split(",")
            .mapNotNull { entry ->
                val parts = entry.split(":")
                if (parts.size != 2) return@mapNotNull null
                val creatorId = parts[0].trim().take(128)
                val tierId = parts[1].trim().uppercase().take(32)
                if (creatorId.isNotBlank() && tierId.isNotBlank()) creatorId to tierId else null
            }
            .take(100)
            .toMap()
    }
}
