package com.example

import com.example.data.VizmoMediaCdnManager
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CostOptimizedMediaCdnTest {

    private fun workspaceFile(relativePath: String): File {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Test
    fun placeholderValuesAreNotTreatedAsConfigured() {
        assertFalse(VizmoMediaCdnManager.isConfiguredValue(""))
        assertFalse(VizmoMediaCdnManager.isConfiguredValue("   "))
        assertFalse(VizmoMediaCdnManager.isConfiguredValue("VIZMO_MEDIA_BACKEND_URL_DEFAULT_VALUE"))
        assertFalse(VizmoMediaCdnManager.isConfiguredValue("BUNNY_STREAM_CDN_HOSTNAME_DEFAULT_VALUE"))
        assertTrue(VizmoMediaCdnManager.isConfiguredValue("vz-9a8b7c6d.b-cdn.net"))
        assertTrue(VizmoMediaCdnManager.isConfiguredValue("https://api.vizmo.app"))
    }

    @Test
    fun serverProxyUrlValidationBlocksSsrfAndInsecureSchemes() {
        assertTrue(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://api.vizmo.app"))
        assertTrue(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://media-proxy.vizmo.example.com"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("http://api.vizmo.app"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://localhost:8443"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://127.0.0.1/api"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://169.254.169.254/latest/meta-data/"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://10.0.0.5/internal"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://192.168.1.10/admin"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("https://172.16.0.1/internal"))
        assertFalse(VizmoMediaCdnManager.isSafeBackendProxyUrl("javascript:alert(1)"))
    }

    @Test
    fun remotePathSanitizationBlocksPathTraversal() {
        assertEquals(
            "community_posts/user1/photo.jpg",
            VizmoMediaCdnManager.sanitizeRemotePath("../../community_posts/./user1/photo.jpg")
        )
    }

    @Test
    fun bunnyStreamPlaybackAndStorageUrlsFormatCleanly() {
        val (hls, mp4, thumb) = VizmoMediaCdnManager.buildBunnyStreamPlaybackUrls(
            cdnHostname = "https://vz-abc123.b-cdn.net/",
            videoGuid = "11112222-3333-4444-5555-666677778888"
        )
        assertEquals("https://vz-abc123.b-cdn.net/11112222-3333-4444-5555-666677778888/playlist.m3u8", hls)
        assertEquals("https://vz-abc123.b-cdn.net/11112222-3333-4444-5555-666677778888/play_720p.mp4", mp4)
        assertEquals("https://vz-abc123.b-cdn.net/11112222-3333-4444-5555-666677778888/thumbnail.jpg", thumb)

        assertTrue(VizmoMediaCdnManager.isBunnyCdnUrl(hls))
        assertEquals("11112222-3333-4444-5555-666677778888", VizmoMediaCdnManager.extractBunnyVideoGuid(hls))

        val photoUrl = VizmoMediaCdnManager.buildBunnyStoragePublicUrl(
            cdnBaseUrl = "vizmo-media.b-cdn.net/",
            remotePath = "/community_posts/user1/post1.jpg"
        )
        assertEquals("https://vizmo-media.b-cdn.net/community_posts/user1/post1.jpg", photoUrl)
        assertTrue(VizmoMediaCdnManager.isBunnyCdnUrl(photoUrl))
    }

    @Test
    fun envExampleAndClientCodeNeverExposePrivateServerSecrets() {
        val envExample = workspaceFile(".env.example")
        assertTrue(".env.example should exist", envExample.exists())
        val content = envExample.readText()
        assertTrue(content.contains("VIZMO_MEDIA_BACKEND_URL="))
        assertTrue(content.contains("BUNNY_STREAM_CDN_HOSTNAME="))
        assertTrue(content.contains("BUNNY_STORAGE_CDN_URL="))
        assertFalse("RAZORPAY_KEY_SECRET must never be in client .env.example", content.contains("\nRAZORPAY_KEY_SECRET="))
        assertFalse("BUNNY_STREAM_API_KEY must never be in client .env.example", content.contains("\nBUNNY_STREAM_API_KEY="))
        assertFalse("BUNNY_STORAGE_API_KEY must never be in client .env.example", content.contains("\nBUNNY_STORAGE_API_KEY="))
        assertFalse("CLOUDFLARE_STREAM_API_TOKEN must never be in client .env.example", content.contains("\nCLOUDFLARE_STREAM_API_TOKEN="))
        assertFalse("Should not declare GEMINI_API_KEY in Firebase AI Logic app", content.contains("\nGEMINI_API_KEY="))

        val managerFile = workspaceFile("app/src/main/java/com/example/data/VizmoMediaCdnManager.kt")
        assertTrue(managerFile.exists())
        val managerCode = managerFile.readText()
        assertFalse(managerCode.contains("BuildConfig.BUNNY_STREAM_API_KEY"))
        assertFalse(managerCode.contains("BuildConfig.BUNNY_STORAGE_API_KEY"))
        assertFalse(managerCode.contains("BuildConfig.CLOUDFLARE_STREAM_API_TOKEN"))
        assertFalse(managerCode.contains("BuildConfig.RAZORPAY_KEY_SECRET"))
    }
}
