package com.example

import com.example.ai.UploadModerationRequest
import com.example.ai.UploadViolationCategory
import com.example.ai.VizmoSafetyModerationService
import com.example.data.FirestoreVideoRecord
import com.example.data.LiveReplayStorageAndDownloadManager
import com.example.data.VideoRankingEngine
import com.example.data.VizmoSearchHelper
import com.example.data.model.Channel
import com.example.data.model.ShortItem
import com.example.data.model.VideoCategory
import com.example.data.model.VideoFormatType
import com.example.data.model.VideoItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PaginationSearchCopyrightTest {

    private fun sampleChannel(id: String, name: String) = Channel(
        id = id,
        name = name,
        handle = "@${id.lowercase()}",
        subscriberCountLabel = "1.2K subscribers",
        avatarColorHex = 0xFFFF6B1A
    )

    private fun sampleVideo(
        id: String,
        ownerUid: String,
        title: String,
        description: String = "",
        keywords: List<String> = emptyList(),
        originalFileName: String? = null
    ) = VideoItem(
        id = id,
        title = title,
        channel = sampleChannel(ownerUid, "Creator $ownerUid"),
        videoUrl = "https://example.com/$id.mp4",
        durationLabel = "05:10",
        viewsCountLabel = "120 views",
        timeAgoLabel = "1h ago",
        category = VideoCategory.VLOGS,
        formatType = VideoFormatType.LONG_FORMAT,
        description = description,
        baseLikesCount = 10,
        keywords = keywords,
        originalFileName = originalFileName,
        isUserUploaded = true,
        ownerUid = ownerUid
    )

    private fun sampleShort(
        id: String,
        ownerUid: String,
        title: String,
        caption: String = "",
        keywords: List<String> = emptyList(),
        originalFileName: String? = null
    ) = ShortItem(
        id = id,
        title = title,
        caption = caption,
        creator = sampleChannel(ownerUid, "Creator $ownerUid"),
        musicTrackName = "Original Audio",
        videoUrl = "https://example.com/$id.mp4",
        coverGradient = listOf(0xFF1A1D24, 0xFFFF6B1A),
        baseLikesCount = 10,
        commentsCount = 2,
        sharesCount = 1,
        keywords = keywords,
        originalFileName = originalFileName,
        isUserUploaded = true,
        ownerUid = ownerUid
    )

    @Test
    fun pagination_pageSizeIsStrictlyTen() {
        assertEquals(10L, VizmoSearchHelper.FEED_PAGE_SIZE)
    }

    @Test
    fun bengaliAndEnglishSearch_indexesAndMatchesTitlesDescriptionsAndKeywords() {
        val indexed = VizmoSearchHelper.buildKeywordsAndSearchableText(
            rawTags = listOf("চিকেন বিরিয়ানি", "Kolkata Recipe", "বিরিয়ানি"),
            title = "ঘরে তৈরি চিকেন বিরিয়ানি রেসিপি | Homemade Chicken Biryani",
            description = "সহজ উপায়ে দোকানের মতো সুস্বাদু চিকেন বিরিয়ানি বানানোর টিপস",
            categoryLabel = "Cooking & Recipes",
            feedCategoryLabel = "Vlogs",
            location = "Kolkata, India",
            isShorts = false,
            creatorName = "Sonali Kitchen",
            creatorHandle = "@sonalikitchen"
        )

        assertTrue("Bengali keyword phrase must be preserved", indexed.keywords.contains("চিকেন বিরিয়ানি"))
        assertTrue("Individual Bengali token must be preserved", indexed.keywords.contains("চিকেন"))
        assertTrue("Individual Bengali token must be preserved", indexed.keywords.contains("বিরিয়ানি"))
        assertTrue("English keyword must be preserved", indexed.keywords.contains("kolkata recipe"))
        assertTrue("searchableText must contain Bengali title", indexed.searchableText.contains("চিকেন বিরিয়ানি"))
        assertTrue("searchableText must contain English title", indexed.searchableText.contains("chicken biryani"))

        // Query in Bengali
        assertTrue(
            VizmoSearchHelper.matchesQuery(
                rawQuery = "চিকেন বিরিয়ানি",
                title = "ঘরে তৈরি চিকেন বিরিয়ানি রেসিপি",
                description = "সহজ রেসিপি",
                keywords = indexed.keywords,
                searchableText = indexed.searchableText
            )
        )
        // Query in English
        assertTrue(
            VizmoSearchHelper.matchesQuery(
                rawQuery = "chicken biryani",
                title = "ঘরে তৈরি চিকেন বিরিয়ানি রেসিপি | Homemade Chicken Biryani",
                description = "সহজ রেসিপি",
                keywords = indexed.keywords,
                searchableText = indexed.searchableText
            )
        )
        // Query matching only description
        assertTrue(
            VizmoSearchHelper.matchesQuery(
                rawQuery = "সুস্বাদু টিপস",
                title = "Sunday Special",
                description = "সহজ উপায়ে দোকানের মতো সুস্বাদু চিকেন বিরিয়ানি বানানোর টিপস",
                keywords = emptyList()
            )
        )
        // Unrelated query does not match
        assertFalse(
            VizmoSearchHelper.matchesQuery(
                rawQuery = "football highlights",
                title = "ঘরে তৈরি চিকেন বিরিয়ানি রেসিপি",
                description = "সহজ রেসিপি",
                keywords = indexed.keywords
            )
        )
    }

    @Test
    fun firestoreVideoRecord_toCreateMapIncludesKeywordsAndSearchableText() {
        val record = FirestoreVideoRecord(
            userId = "uid_creator_1",
            creatorId = "uid_creator_1",
            creatorName = "Sonali Kitchen",
            creatorHandle = "@sonalikitchen",
            title = "চিকেন বিরিয়ানি রেসিপি",
            description = "Easy homemade biryani recipe",
            videoUrl = "content://media/video/1",
            keywords = listOf("চিকেন বিরিয়ানি", "Biryani", "Recipe")
        )
        val map = record.toCreateMap()
        @Suppress("UNCHECKED_CAST")
        val storedKeywords = map["keywords"] as? List<String>
        val storedSearchable = map["searchableText"] as? String

        assertNotNull(storedKeywords)
        assertTrue(storedKeywords!!.contains("চিকেন বিরিয়ানি"))
        assertTrue(storedKeywords.contains("biryani"))
        assertNotNull(storedSearchable)
        assertTrue(storedSearchable!!.contains("চিকেন বিরিয়ানি"))
        assertTrue(storedSearchable.contains("homemade biryani recipe"))
    }

    @Test
    fun rankingEngine_ranksExactKeywordAndBengaliTitleMatchesHighest() {
        val exactMatch = sampleVideo(
            id = "v1",
            ownerUid = "creator_a",
            title = "চিকেন বিরিয়ানি রেসিপি",
            keywords = listOf("চিকেন বিরিয়ানি", "recipe")
        )
        val weakMatch = sampleVideo(
            id = "v2",
            ownerUid = "creator_b",
            title = "Sunday Vlog",
            description = "আজ চিকেন বিরিয়ানি খেলাম",
            keywords = listOf("vlog")
        )
        val ranked = VideoRankingEngine.rankSearchResults(
            matchedVideos = listOf(weakMatch, exactMatch),
            tokens = VizmoSearchHelper.extractSearchTokens("চিকেন বিরিয়ানি")
        )
        assertEquals("v1", ranked.first().id)
    }

    @Test
    fun crossCreatorCopyright_neverFlagsSameCreatorOwnUploads() {
        val ownVideo = sampleVideo(
            id = "v_own",
            ownerUid = "creator_alice",
            title = "Authentic Kolkata Chicken Biryani Full Recipe",
            originalFileName = "kolkata_chicken_biryani_master.mp4"
        )
        val ownShort = sampleShort(
            id = "s_own",
            ownerUid = "creator_alice",
            title = "Quick Chicken Biryani Prep Short",
            originalFileName = "alice_biryani_short.mp4"
        )
        val otherCreatorVideo = sampleVideo(
            id = "v_other",
            ownerUid = "creator_bob",
            title = "Secret Masala Mutton Curry Street Style",
            originalFileName = "bob_mutton_curry_final.mp4"
        )

        val catalogForAlice = VizmoSearchHelper.collectOtherCreatorCatalogForCopyrightCheck(
            uploadingCreatorUid = "creator_alice",
            videos = listOf(ownVideo, otherCreatorVideo),
            shorts = listOf(ownShort)
        )

        // Alice's own uploads must NOT be present in the copyright comparison catalog
        assertFalse(catalogForAlice.titles.contains(ownVideo.title))
        assertFalse(catalogForAlice.titles.contains(ownShort.title))
        assertFalse(catalogForAlice.fileNames.contains("kolkata_chicken_biryani_master.mp4"))

        // Re-uploading Alice's own title/filename must produce NO duplicate match
        assertNull(
            VizmoSafetyModerationService.findDuplicateTitleMatch(
                candidateTitle = ownVideo.title,
                existingTitles = catalogForAlice.titles
            )
        )
        assertNull(
            VizmoSafetyModerationService.findDuplicateFileMatch(
                candidateFileName = ownVideo.originalFileName,
                existingFileNames = catalogForAlice.fileNames
            )
        )

        // Re-uploading Bob's (different creator's) title/filename MUST be detected
        assertEquals(
            otherCreatorVideo.title,
            VizmoSafetyModerationService.findDuplicateTitleMatch(
                candidateTitle = otherCreatorVideo.title,
                existingTitles = catalogForAlice.titles
            )
        )
        assertEquals(
            otherCreatorVideo.originalFileName,
            VizmoSafetyModerationService.findDuplicateFileMatch(
                candidateFileName = otherCreatorVideo.originalFileName,
                existingFileNames = catalogForAlice.fileNames
            )
        )

        val prompt = VizmoSafetyModerationService.buildUploadModerationPrompt(
            request = UploadModerationRequest(
                title = ownVideo.title,
                description = "My own re-upload",
                categoryLabel = "Cooking",
                tags = listOf("biryani"),
                originalFileName = ownVideo.originalFileName,
                isShort = false,
                thumbnailUri = null,
                uploaderUserId = "creator_alice",
                existingCatalogTitles = catalogForAlice.titles,
                existingFileNames = catalogForAlice.fileNames
            )
        )
        assertTrue(prompt.contains("CROSS-CREATOR & THIRD-PARTY WATERMARKS ONLY"))
        assertTrue(prompt.contains("Same-Creator Uploads Strictly Excluded"))
    }

    @Test
    fun crossCreatorHashAndFingerprint_ignoresSameCreatorAndFlagsDifferentCreator() {
        val sharedHash = "f8c9a12b34d56e7890abcdef1234567890abcdef1234567890abcdef12345678"
        val sharedFingerprint = "fp_sha256_998877665544332211"

        val ownVideo = sampleVideo(
            id = "v_alice_1",
            ownerUid = "creator_alice",
            title = "My Original Vlog Part 1"
        ).copy(videoHash = sharedHash, contentFingerprint = sharedFingerprint)

        val bobVideo = sampleVideo(
            id = "v_bob_1",
            ownerUid = "creator_bob",
            title = "Bob Street Food Tour"
        ).copy(videoHash = "bb11223344556677889900aabbccddeeff", contentFingerprint = "fp_bob_street_01")

        // Same creator (Alice) re-uploading her own exact videoHash & contentFingerprint
        val catalogForAlice = VizmoSearchHelper.collectOtherCreatorCatalogForCopyrightCheck(
            uploadingCreatorUid = "creator_alice",
            videos = listOf(ownVideo, bobVideo),
            shorts = emptyList()
        )
        assertFalse("Alice's own hash must be excluded", catalogForAlice.videoHashes.contains(sharedHash))
        assertFalse("Alice's own fingerprint must be excluded", catalogForAlice.contentFingerprints.contains(sharedFingerprint))
        assertNull(
            VizmoSafetyModerationService.detectCrossCreatorHashOrFingerprintViolation(
                UploadModerationRequest(
                    title = "My Original Vlog Re-upload",
                    description = "Re-uploading my own video",
                    categoryLabel = "Vlogs",
                    tags = listOf("vlog"),
                    originalFileName = "my_camera_clip.mp4",
                    isShort = false,
                    thumbnailUri = null,
                    uploaderUserId = "creator_alice",
                    videoHash = sharedHash,
                    contentFingerprint = sharedFingerprint,
                    existingOtherCreatorHashes = catalogForAlice.videoHashes,
                    existingOtherCreatorFingerprints = catalogForAlice.contentFingerprints
                )
            )
        )

        // Different creator (Charlie) re-uploading Alice's videoHash MUST be flagged
        val catalogForCharlie = VizmoSearchHelper.collectOtherCreatorCatalogForCopyrightCheck(
            uploadingCreatorUid = "creator_charlie",
            videos = listOf(ownVideo, bobVideo),
            shorts = emptyList()
        )
        assertTrue(catalogForCharlie.videoHashes.contains(sharedHash))
        val crossCreatorHit = VizmoSafetyModerationService.detectCrossCreatorHashOrFingerprintViolation(
            UploadModerationRequest(
                title = "Stolen Vlog Re-upload",
                description = "Downloaded from another creator",
                categoryLabel = "Vlogs",
                tags = listOf("vlog"),
                originalFileName = "downloaded_clip.mp4",
                isShort = false,
                thumbnailUri = null,
                uploaderUserId = "creator_charlie",
                videoHash = sharedHash,
                contentFingerprint = sharedFingerprint,
                existingOtherCreatorHashes = catalogForCharlie.videoHashes,
                existingOtherCreatorFingerprints = catalogForCharlie.contentFingerprints
            )
        )
        assertNotNull("Cross-creator hash match must trigger copyright violation", crossCreatorHit)
        assertEquals(UploadViolationCategory.COPYRIGHT, crossCreatorHit?.violationCategory)
    }

    @Test
    fun thirdPartyWatermarkDetector_catchesExternalSocialPlatformsAndAllowsCleanOriginals() {
        val fbMatch = VizmoSearchHelper.detectThirdPartyPlatformWatermark(
            originalFileName = "FB_IMG_Facebook_Reels_Download_12345.mp4",
            title = "Funny Clip",
            description = "Watch this reel",
            metadataHints = ""
        )
        assertNotNull("Facebook Reels download must be flagged", fbMatch)
        assertTrue(fbMatch!!.platformName.contains("Facebook"))

        val tiktokMatch = VizmoSearchHelper.detectThirdPartyPlatformWatermark(
            originalFileName = "snaptik_7283910_video.mp4",
            title = "Dance Challenge",
            description = "",
            metadataHints = ""
        )
        assertNotNull("TikTok / SnapTik watermark must be flagged", tiktokMatch)
        assertTrue(tiktokMatch!!.platformName.contains("TikTok"))

        val igMatch = VizmoSearchHelper.detectThirdPartyPlatformWatermark(
            originalFileName = "VID_20261130.mp4",
            title = "Cooking clip",
            description = "",
            metadataHints = "encoder=Instagram_Reel_Download"
        )
        assertNotNull("Instagram metadata hint must be flagged", igMatch)
        assertTrue(igMatch!!.platformName.contains("Instagram"))

        val ytMatch = VizmoSearchHelper.detectThirdPartyPlatformWatermark(
            originalFileName = "y2mate_youtube_shorts_rip.mp4",
            title = "Travel short",
            description = "",
            metadataHints = ""
        )
        assertNotNull("YouTube downloader clip must be flagged", ytMatch)
        assertTrue(ytMatch!!.platformName.contains("YouTube"))

        val cleanOriginal = VizmoSearchHelper.detectThirdPartyPlatformWatermark(
            originalFileName = "PXL_20261130_142210.mp4",
            title = "Homemade Chicken Biryani Recipe",
            description = "Shot on my phone camera in Kolkata",
            metadataHints = "durationMs=180000;encoder=AndroidMediaMuxer"
        )
        assertNull("Clean original camera upload must NOT be flagged", cleanOriginal)
    }

    @Test
    fun unlistedModerationStatus_hidesFromPublicDiscoverabilityAndFormats48hCountdown() {
        val publicVideo = sampleVideo(id = "v_pub", ownerUid = "creator_a", title = "Public Recipe")
        assertTrue(publicVideo.isPubliclyDiscoverable)
        assertFalse(publicVideo.isFlaggedForCorrection)

        val unlistedFlagged = publicVideo.copy(
            status = "unlisted",
            isPublic = false,
            moderationStatus = "FLAGGED",
            moderationReason = "Facebook Reels watermark detected",
            correctionDeadlineAtMillis = System.currentTimeMillis() + VizmoSearchHelper.CORRECTION_WINDOW_MILLIS
        )
        assertFalse("Unlisted video must not be publicly discoverable", unlistedFlagged.isPubliclyDiscoverable)
        assertTrue("Flagged unlisted video must appear in creator correction queue", unlistedFlagged.isFlaggedForCorrection)

        val now = 1_700_000_000_000L
        val formatted = VizmoSearchHelper.formatCorrectionTimeRemaining(
            deadlineAtMillis = now + (47L * 60L + 30L) * 60_000L,
            nowMillis = now
        )
        assertEquals("47h 30m left", formatted)
        assertEquals(
            "Window expired",
            VizmoSearchHelper.formatCorrectionTimeRemaining(deadlineAtMillis = now - 1000L, nowMillis = now)
        )
    }

    @Test
    fun seoTagsRanking_prioritizesCreatorSearchKeywords() {
        val tagOptimized = sampleVideo(
            id = "v_seo",
            ownerUid = "creator_a",
            title = "Weekend Special Lunch",
            keywords = listOf("weekend", "lunch")
        ).copy(
            tags = listOf("hyderabadi dum biryani", "চিকেন বিরিয়ানি"),
            titleLowercase = "weekend special lunch"
        )
        val genericDescriptionOnly = sampleVideo(
            id = "v_desc",
            ownerUid = "creator_b",
            title = "Daily Vlog",
            description = "Tried hyderabadi dum biryani at a local shop",
            keywords = listOf("vlog")
        )
        val ranked = VideoRankingEngine.rankSearchResults(
            matchedVideos = listOf(genericDescriptionOnly, tagOptimized),
            tokens = VizmoSearchHelper.extractSearchTokens("hyderabadi dum biryani")
        )
        assertEquals("SEO tag-matched video must rank at top", "v_seo", ranked.first().id)
    }

    @Test
    fun liveReplayRetention_setsExact7DayExpiryAndHidesExpiredReplays() {
        val endedAt = 1_700_000_000_000L
        val expectedExpiresAt = endedAt + (7L * 24L * 60L * 60L * 1000L)
        val computedExpiresAt = VizmoSearchHelper.computeLiveReplayExpiresAtMillis(endedAt)
        assertEquals("Live replay must expire exactly 7 days after stream end", expectedExpiresAt, computedExpiresAt)

        // Day 3 (active replay) -> NOT expired, publicly discoverable
        val day3Now = endedAt + (3L * 24L * 60L * 60L * 1000L)
        assertFalse(
            VizmoSearchHelper.isLiveReplayExpired(
                isLiveReplay = true,
                expiresAtMillis = computedExpiresAt,
                liveReplayExpired = false,
                nowMillis = day3Now
            )
        )
        val activeReplay = sampleVideo(
            id = "live_replay_1",
            ownerUid = "creator_alice",
            title = "Sunday Live Q&A"
        ).copy(
            isLive = false,
            isLiveReplay = true,
            liveEndedAtMillis = endedAt,
            expiresAtMillis = computedExpiresAt,
            liveReplayExpired = false
        )
        assertFalse(activeReplay.isExpiredLiveReplay(day3Now))
        assertEquals(
            "4d 0h left",
            VizmoSearchHelper.formatLiveReplayTimeRemaining(computedExpiresAt, day3Now)
        )

        // Exactly at 7 days (now >= expiresAt) -> EXPIRED and hidden from discoverability
        assertTrue(
            VizmoSearchHelper.isLiveReplayExpired(
                isLiveReplay = true,
                expiresAtMillis = computedExpiresAt,
                liveReplayExpired = false,
                nowMillis = expectedExpiresAt
            )
        )
        assertTrue(activeReplay.isExpiredLiveReplay(expectedExpiresAt))
        assertEquals(
            "Expired",
            VizmoSearchHelper.formatLiveReplayTimeRemaining(computedExpiresAt, expectedExpiresAt)
        )

        val alreadyExpiredReplay = activeReplay.copy(
            expiresAtMillis = System.currentTimeMillis() - 60_000L
        )
        assertFalse(
            "Expired live replay must NEVER be publicly discoverable",
            alreadyExpiredReplay.isPubliclyDiscoverable
        )
    }

    @Test
    fun downloadedLiveReplay_repostBySameCreatorTriggersZeroWatermarkOrCopyrightFlags() {
        val downloadFileName = LiveReplayStorageAndDownloadManager.buildDownloadFileName(
            title = "Sunday Live Biryani Cooking Show!",
            nowMillis = 1_700_000_000_000L
        )
        assertTrue(downloadFileName.startsWith("Vizmo_Live_Replay_"))
        assertTrue(downloadFileName.endsWith(".mp4"))

        // Downloaded Vizmo live replay must NEVER trigger third-party watermark flags
        val watermarkHit = VizmoSearchHelper.detectThirdPartyPlatformWatermark(
            originalFileName = downloadFileName,
            title = "Sunday Live Biryani Cooking Show (Edited)",
            description = "Re-posted from my Vizmo live stream",
            metadataHints = "encoder=AndroidMediaMuxer"
        )
        assertNull("Downloaded Vizmo live replay must not trigger third-party watermark warning", watermarkHit)

        // Same creator re-uploading their downloaded live replay must NOT trigger cross-creator copyright
        val originalLiveReplay = sampleVideo(
            id = "live_orig_1",
            ownerUid = "creator_alice",
            title = "Sunday Live Biryani Cooking Show",
            originalFileName = downloadFileName
        ).copy(
            isLiveReplay = true,
            videoHash = "abc123livehash",
            contentFingerprint = "fp_live_alice_01"
        )
        val catalogForAlice = VizmoSearchHelper.collectOtherCreatorCatalogForCopyrightCheck(
            uploadingCreatorUid = "creator_alice",
            videos = listOf(originalLiveReplay),
            shorts = emptyList()
        )
        assertNull(
            VizmoSafetyModerationService.detectCrossCreatorHashOrFingerprintViolation(
                UploadModerationRequest(
                    title = "Sunday Live Biryani Cooking Show",
                    description = "Permanent re-post of my live stream",
                    categoryLabel = "Cooking",
                    tags = listOf("biryani", "live replay"),
                    originalFileName = downloadFileName,
                    isShort = false,
                    thumbnailUri = null,
                    uploaderUserId = "creator_alice",
                    videoHash = "abc123livehash",
                    contentFingerprint = "fp_live_alice_01",
                    existingOtherCreatorHashes = catalogForAlice.videoHashes,
                    existingOtherCreatorFingerprints = catalogForAlice.contentFingerprints
                )
            )
        )
    }
}
