package com.example

import com.example.data.FirestoreVideoRecord
import com.example.data.model.UploadContentCategory
import com.example.data.model.VideoCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadMetadataValidationTest {

    @Test
    fun uploadContentCategories_includeAllRequiredCreatorCategories() {
        val labels = UploadContentCategory.entries.map { it.displayLabel }
        assertTrue(labels.contains("Music & Songs"))
        assertTrue(labels.contains("Vlogs & Daily Life"))
        assertTrue(labels.contains("Comedy & Entertainment"))
        assertTrue(labels.contains("Gaming"))
        assertTrue(labels.contains("Education & Tech"))
        assertTrue(labels.contains("Devotional & Spiritual"))
        assertTrue(labels.contains("Shorts/Reels"))

        assertTrue(UploadContentCategory.SHORTS_REELS.isShortsCategory)
        assertEquals(VideoCategory.VLOGS, UploadContentCategory.VLOGS_DAILY_LIFE.feedCategory)
        assertEquals(VideoCategory.COMEDY, UploadContentCategory.COMEDY_ENTERTAINMENT.feedCategory)
    }

    @Test
    fun originalUploadCreateMap_stripsYoutubeEmbedAndRetainsMetadata() {
        val record = FirestoreVideoRecord(
            userId = "creator_1",
            creatorId = "creator_1",
            creatorName = "Vizmo Studio",
            creatorHandle = "@vizmostudio",
            title = "Kolkata Morning Vlog",
            description = "Recorded originally on Android",
            videoUrl = "content://media/picker/0/media/901",
            fallbackStreamUrl = "content://media/picker/0/media/901",
            youtubeVideoId = "should_be_stripped",
            formatType = "LONG_FORMAT",
            category = "VLOGS",
            location = "  Kolkata, India  ",
            uploadCategory = "Vlogs & Daily Life",
            originalFileName = "kolkata_vlog.mp4",
            originalUpload = true,
            keywords = (1..30).map { "tag_$it" } + listOf("tag_1", "  ")
        )

        val map = record.toCreateMap()
        assertFalse(map.containsKey("youtubeVideoId"))
        assertEquals(true, map["originalUpload"])
        assertEquals("Kolkata, India", map["location"])
        assertEquals("Vlogs & Daily Life", map["uploadCategory"])
        assertEquals("kolkata_vlog.mp4", map["originalFileName"])

        @Suppress("UNCHECKED_CAST")
        val savedKeywords = map["keywords"] as List<String>
        assertEquals(25, savedKeywords.size)
        assertEquals("tag_1", savedKeywords.first())
    }
}
