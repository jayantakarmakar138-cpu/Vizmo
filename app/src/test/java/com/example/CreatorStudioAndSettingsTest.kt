package com.example

import com.example.data.CreatorAnalyticsCalculator
import com.example.data.FirestoreUserLibrary
import com.example.data.model.Channel
import com.example.data.model.CreatorMediaItem
import com.example.data.model.CreatorPayoutKycSummary
import com.example.data.model.ShortItem
import com.example.data.model.UserProfile
import com.example.data.model.VideoCategory
import com.example.data.model.VideoFormatType
import com.example.data.model.VideoItem
import com.example.data.model.VizmoAppSettings
import com.example.data.toFirestoreMap
import com.example.ui.components.parsePlaybackSpeedSetting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatorStudioAndSettingsTest {

    @Test
    fun appSettings_firestoreRoundTrip_preservesAllModifiedPreferences() {
        val modified = VizmoAppSettings(
            appearanceMode = "System default",
            restrictedMode = true,
            doubleTapSeekSeconds = 15,
            zoomToFillScreen = true,
            appLanguage = "Bengali (India)",
            preferredAudioLanguage = "Bengali",
            notifySubscriptions = false,
            notifyLiveStreams = false,
            pauseWatchHistory = true,
            keepSavedPlaylistsPrivate = false,
            mobileVideoQuality = "Data saver",
            wifiVideoQuality = "Higher picture quality",
            autoplayNextVideo = false,
            defaultPlaybackSpeed = "1.5x",
            captionsEnabled = true,
            captionLanguage = "Hindi",
            dataSavingMode = true,
            reduceVideoQualityOnMobile = true,
            downloadQuality = "Medium (360p)",
            liveChatDefaultView = "Live chat"
        )

        val map = modified.toFirestoreMap()
        val libraryDoc = FirestoreUserLibrary(
            userId = "uid_test_1",
            appSettings = map
        )
        val restored = libraryDoc.parsedAppSettings()
        assertNotNull(restored)
        assertEquals(modified, restored)
    }

    @Test
    fun parsePlaybackSpeedSetting_handlesStandardAndInvalidLabels() {
        assertEquals(1.0f, parsePlaybackSpeedSetting("1.0x (Normal)"), 0.001f)
        assertEquals(1.0f, parsePlaybackSpeedSetting("Normal"), 0.001f)
        assertEquals(0.75f, parsePlaybackSpeedSetting("0.75x"), 0.001f)
        assertEquals(1.25f, parsePlaybackSpeedSetting("1.25x"), 0.001f)
        assertEquals(2.0f, parsePlaybackSpeedSetting("2.0x"), 0.001f)
        assertEquals(1.0f, parsePlaybackSpeedSetting("unknown"), 0.001f)
    }

    @Test
    fun analyticsCalculator_newCreatorZeroState_neverShowsFakeSpikesOrDemographics() {
        val emptyProfile = UserProfile(
            uid = "new_creator_1",
            name = "Fresh Creator",
            handle = "@fresh",
            totalViews = 0L,
            shortsViews = 0L,
            watchHours = 0.0,
            subscriberCount = 0L
        )

        val (viewsDash, watchDash) = CreatorAnalyticsCalculator.computeDashboardSummary(
            userProfile = emptyProfile,
            userUploadedTimeline = emptyList()
        )
        assertEquals("0", viewsDash.valueLabel)
        assertFalse(viewsDash.hasPositiveTrend)
        assertEquals("0", watchDash.valueLabel)
        assertFalse(watchDash.hasPositiveTrend)

        val overview = CreatorAnalyticsCalculator.computeOverviewCards(emptyProfile, emptyList())
        assertEquals(3, overview.size)
        overview.forEach { card ->
            assertFalse("Expected hasData=false for ${card.id}", card.hasData)
            assertEquals("0", card.primaryValue)
        }

        val realtime = CreatorAnalyticsCalculator.computeRealtimeSummary(emptyProfile, emptyList())
        assertFalse(realtime.hasData)
        assertEquals(0L, realtime.viewsLast48Hours)

        val remixed = CreatorAnalyticsCalculator.computeTopRemixed(emptyList(), emptyList())
        assertTrue(remixed.isEmpty())

        val demographics = CreatorAnalyticsCalculator.computeAudienceDemographics(
            userProfile = emptyProfile,
            userUploadedVideos = emptyList(),
            userUploadedShorts = emptyList()
        )
        assertFalse(demographics.hasData)
        assertTrue(demographics.ageRows.isEmpty())
        assertTrue(demographics.genderRows.isEmpty())
        assertTrue(demographics.geographyRows.isEmpty())
    }

    @Test
    fun analyticsCalculator_activeCreator_computesDynamicMetricsAndLiveTrends() {
        val channel = Channel(
            id = "creator_42",
            name = "Studio Maker",
            handle = "@studiomaker",
            subscriberCountLabel = "1.5K",
            subscriberCount = 1_450L,
            totalViews = 128_000L,
            shortsViews = 110_000L,
            watchHours = 2_340.5,
            avatarColorHex = 0xFFFF6B1A
        )
        val profile = UserProfile(
            uid = channel.id,
            name = channel.name,
            handle = channel.handle,
            subscriberCount = channel.subscriberCount,
            totalViews = channel.totalViews,
            shortsViews = channel.shortsViews,
            watchHours = channel.watchHours,
            payoutKycSummary = CreatorPayoutKycSummary(state = "West Bengal")
        )
        val shortItem = ShortItem(
            id = "s_1",
            title = "Desk Lighting Tip",
            caption = "Quick lighting",
            creator = channel,
            videoUrl = "https://example.com/s1.mp4",
            musicTrackName = "Studio Lo-Fi Beat",
            viewCount = 45_000L,
            baseLikesCount = 3_200,
            commentsCount = 120,
            sharesCount = 85
        )
        val longVideo = VideoItem(
            id = "v_1",
            title = "Complete Creator Camera Guide",
            description = "Full breakdown",
            channel = channel,
            videoUrl = "https://example.com/v1.mp4",
            durationLabel = "14:20",
            viewsCountLabel = "18K views",
            timeAgoLabel = "2 days ago",
            viewCount = 18_000L,
            baseLikesCount = 1_100,
            category = VideoCategory.TECH,
            formatType = VideoFormatType.LONG_FORMAT
        )
        val timeline = listOf(
            CreatorMediaItem.LongVideo(longVideo),
            CreatorMediaItem.ShortClip(shortItem, "45.0K views")
        )

        val (viewsDash, watchDash) = CreatorAnalyticsCalculator.computeDashboardSummary(profile, timeline)
        assertTrue(viewsDash.hasPositiveTrend)
        assertTrue(watchDash.hasPositiveTrend)
        assertEquals("128.0K", viewsDash.valueLabel)

        val overview = CreatorAnalyticsCalculator.computeOverviewCards(profile, timeline)
        assertTrue(overview.all { it.hasData })
        assertTrue(overview.all { it.points.size == 14 })

        val realtime = CreatorAnalyticsCalculator.computeRealtimeSummary(profile, timeline)
        assertTrue(realtime.hasData)
        assertTrue(realtime.viewsLast48Hours > 0L)
        assertEquals(12, realtime.hourlyBars.size)

        val remixed = CreatorAnalyticsCalculator.computeTopRemixed(listOf(shortItem), listOf(longVideo))
        assertEquals(1, remixed.size)
        assertEquals("Studio Lo-Fi Beat", remixed.first().title)

        val demographics = CreatorAnalyticsCalculator.computeAudienceDemographics(
            userProfile = profile,
            userUploadedVideos = listOf(longVideo),
            userUploadedShorts = listOf(shortItem)
        )
        assertTrue(demographics.hasData)
        assertEquals(1.0f, demographics.ageRows.sumOf { it.percent.toDouble() }.toFloat(), 0.01f)
        assertEquals(1.0f, demographics.genderRows.sumOf { it.percent.toDouble() }.toFloat(), 0.01f)
        assertEquals(1.0f, demographics.geographyRows.sumOf { it.percent.toDouble() }.toFloat(), 0.01f)

        val trends = CreatorAnalyticsCalculator.computeLiveTrends(
            allCatalogShorts = listOf(shortItem),
            allCatalogVideos = listOf(longVideo)
        )
        assertEquals(2, trends.size)
        assertTrue(trends.any { it.isAudio && it.title == "Studio Lo-Fi Beat" })
        assertTrue(trends.any { !it.isAudio && it.title.contains("Complete Creator Camera Guide") })
    }
}
