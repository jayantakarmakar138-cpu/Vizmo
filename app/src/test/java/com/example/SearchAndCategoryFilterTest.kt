package com.example

import com.example.data.VizmoSampleCatalog
import com.example.data.model.VideoCategory
import com.example.ui.VizmoUiState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchAndCategoryFilterTest {

    @Test
    fun `category filter tabs include required discovery categories and filter videos accurately`() {
        val labels = VideoCategory.entries.map { it.label }
        assertTrue(labels.containsAll(listOf("All", "Music", "Vlogs", "Entertainment", "Shorts", "Tech", "Gaming")))

        val musicState = VizmoUiState(selectedCategory = VideoCategory.MUSIC)
        assertTrue(musicState.filteredHomeVideos.isNotEmpty())
        assertTrue(musicState.filteredHomeVideos.all { it.category == VideoCategory.MUSIC })

        val vlogsState = VizmoUiState(selectedCategory = VideoCategory.VLOGS)
        assertTrue(vlogsState.filteredHomeVideos.isNotEmpty())
        assertTrue(vlogsState.filteredHomeVideos.all { it.category == VideoCategory.VLOGS })

        val entertainmentState = VizmoUiState(selectedCategory = VideoCategory.ENTERTAINMENT)
        assertTrue(entertainmentState.filteredHomeVideos.isNotEmpty())
        assertTrue(
            entertainmentState.filteredHomeVideos.all {
                it.category == VideoCategory.ENTERTAINMENT ||
                    it.category == VideoCategory.COMEDY ||
                    it.keywords.contains("entertainment")
            }
        )
    }

    @Test
    fun `real-time search matches video titles keywords topics and creator channel names`() {
        // Match by creator channel name
        val channelSearch = VizmoUiState(
            isSearchActive = true,
            searchQuery = "Lofi Girl"
        )
        assertTrue(channelSearch.matchingSearchChannels.any { it.name.contains("Lofi Girl") })
        assertTrue(channelSearch.filteredHomeVideos.any { it.channel.name.contains("Lofi Girl") })

        // Match by topic/keyword
        val keywordSearch = VizmoUiState(
            isSearchActive = true,
            searchQuery = "meditation"
        )
        assertTrue(keywordSearch.filteredHomeVideos.isNotEmpty())

        // Match by Shorts tag/topic
        val shortsSearch = VizmoUiState(
            isSearchActive = true,
            searchQuery = "hyperlapse"
        )
        assertTrue(shortsSearch.filteredHomeShorts.any { it.title.contains("Hyperlapse", ignoreCase = true) })

        // Category + Search combination narrows results cleanly
        val narrowSearch = VizmoUiState(
            isSearchActive = true,
            selectedCategory = VideoCategory.TECH,
            searchQuery = "meditation"
        )
        assertFalse(narrowSearch.filteredHomeVideos.any { it.category == VideoCategory.DEVOTIONAL })
    }

    @Test
    fun `Shorts category filters matching Shorts and Shorts keyword content`() {
        val shortsCategory = VizmoUiState(selectedCategory = VideoCategory.SHORTS)
        assertEqualsOrGreaterThan(1, shortsCategory.filteredHomeShorts.size)
        assertTrue(
            VizmoSampleCatalog.initialShorts.all { VideoCategory.SHORTS.matchesShort(it) }
        )
    }

    private fun assertEqualsOrGreaterThan(minExpected: Int, actual: Int) {
        assertTrue("Expected at least $minExpected but was $actual", actual >= minExpected)
    }
}
