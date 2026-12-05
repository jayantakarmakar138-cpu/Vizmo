package com.example

import com.example.data.VizmoSearchHelper
import com.example.ui.components.processKeywordInputChange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchKeywordsLimitTest {

    @Test
    fun `character counter tracks committed tags and live typing smoothly without jumps`() {
        assertEquals(0, VizmoSearchHelper.calculateTotalKeywordChars(emptyList(), ""))
        assertEquals(7, VizmoSearchHelper.calculateTotalKeywordChars(emptyList(), "biryani"))
        assertEquals(7, VizmoSearchHelper.calculateTotalKeywordChars(listOf("biryani"), ""))
        // 7 ("biryani") + 1 (comma) + 6 ("recipe") = 14
        assertEquals(14, VizmoSearchHelper.calculateTotalKeywordChars(listOf("biryani"), "recipe"))
        assertEquals(14, VizmoSearchHelper.calculateTotalKeywordChars(listOf("biryani", "recipe"), ""))
    }

    @Test
    fun `comma and enter input add tags and enforce 500-character total limit`() {
        val step1 = processKeywordInputChange(
            currentTags = emptyList(),
            incoming = "chicken biryani, চিকেন বিরিয়ানি, recipe"
        )
        assertEquals(listOf("chicken biryani", "চিকেন বিরিয়ানি"), step1.updatedTags)
        assertEquals("recipe", step1.updatedInput)
        assertFalse(step1.disallowedUrlDetected)

        // Submitting remaining text on Upload auto-commits "recipe"
        val merged = VizmoSearchHelper.mergeTagsWithPendingInput(
            addedTags = step1.updatedTags,
            pendingInput = step1.updatedInput
        )
        assertEquals(listOf("chicken biryani", "চিকেন বিরিয়ানি", "recipe"), merged)
    }

    @Test
    fun `more than 40 tags succeed as long as total characters stay within 500`() {
        val fiftyFiveTags = (1..55).map { "tag$it" }
        val sanitized = VizmoSearchHelper.sanitizeTagsWithinCharLimit(fiftyFiveTags)
        assertEquals(55, sanitized.size)
        assertTrue(VizmoSearchHelper.calculateTagsCharCount(sanitized) <= 500)
    }

    @Test
    fun `input and sanitization strictly prevent exceeding 500 characters`() {
        val existing = listOf("a".repeat(495))
        // Remaining budget is 500 - 495 - 1(comma) = 4
        assertEquals(4, VizmoSearchHelper.remainingKeywordInputBudget(existing))

        val typed = processKeywordInputChange(
            currentTags = existing,
            incoming = "123456789"
        )
        assertEquals("1234", typed.updatedInput)
        assertEquals(500, VizmoSearchHelper.calculateTotalKeywordChars(typed.updatedTags, typed.updatedInput))

        val overLimitList = listOf("a".repeat(250), "b".repeat(250), "extra")
        val sanitized = VizmoSearchHelper.sanitizeTagsWithinCharLimit(overLimitList)
        assertEquals(500, VizmoSearchHelper.calculateTagsCharCount(sanitized))
        assertEquals(2, sanitized.size)
        assertEquals(249, sanitized[1].length)
    }

    @Test
    fun `newline triggers chip creation just like comma`() {
        val update = processKeywordInputChange(
            currentTags = listOf("vizmo"),
            incoming = "bengali vlog\n"
        )
        assertEquals(listOf("vizmo", "bengali vlog"), update.updatedTags)
        assertEquals("", update.updatedInput)
    }
}
