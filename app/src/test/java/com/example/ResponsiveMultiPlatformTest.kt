package com.example

import com.example.ui.components.VizmoFormFactor
import com.example.ui.components.resolveVizmoLayoutMetrics
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResponsiveMultiPlatformTest {

    private fun workspaceFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("..", relativePath)
        )
        return candidates.firstOrNull { it.exists() } ?: File(relativePath)
    }

    @Test
    fun mobileBreakpointUsesSingleColumnAndBottomBar() {
        val phone = resolveVizmoLayoutMetrics(widthDp = 412, isSidebarExpanded = false)
        assertEquals(VizmoFormFactor.MOBILE, phone.formFactor)
        assertEquals(1, phone.gridColumns)
        assertFalse(phone.useSidebar)
        assertFalse(phone.isTvHighContrast)
        assertFalse(phone.useTheaterWatchMode)

        val upperMobileEdge = resolveVizmoLayoutMetrics(widthDp = 767, isSidebarExpanded = true)
        assertEquals(VizmoFormFactor.MOBILE, upperMobileEdge.formFactor)
        assertEquals(1, upperMobileEdge.gridColumns)
        assertFalse(upperMobileEdge.useSidebar)
    }

    @Test
    fun tabletAndDesktopBreakpointsUseCollapsibleSidebarAnd3To4Columns() {
        val tabletCollapsed = resolveVizmoLayoutMetrics(widthDp = 768, isSidebarExpanded = false)
        assertEquals(VizmoFormFactor.TABLET_DESKTOP, tabletCollapsed.formFactor)
        assertEquals(3, tabletCollapsed.gridColumns)
        assertTrue(tabletCollapsed.useSidebar)
        assertEquals(76, tabletCollapsed.sidebarWidthDp)
        assertTrue(tabletCollapsed.useTheaterWatchMode)
        assertFalse(tabletCollapsed.isTvHighContrast)

        val desktopExpanded = resolveVizmoLayoutMetrics(widthDp = 1280, isSidebarExpanded = true)
        assertEquals(VizmoFormFactor.TABLET_DESKTOP, desktopExpanded.formFactor)
        assertEquals(4, desktopExpanded.gridColumns)
        assertTrue(desktopExpanded.useSidebar)
        assertEquals(224, desktopExpanded.sidebarWidthDp)
        assertTrue(desktopExpanded.useTheaterWatchMode)

        val upperDesktopEdge = resolveVizmoLayoutMetrics(widthDp = 1440, isSidebarExpanded = false)
        assertEquals(VizmoFormFactor.TABLET_DESKTOP, upperDesktopEdge.formFactor)
        assertEquals(4, upperDesktopEdge.gridColumns)
        assertFalse(upperDesktopEdge.isTvHighContrast)
    }

    @Test
    fun smartTvBreakpointUsesHighContrastLarge4ColumnGrid() {
        val tv = resolveVizmoLayoutMetrics(widthDp = 1920, isSidebarExpanded = true)
        assertEquals(VizmoFormFactor.SMART_TV, tv.formFactor)
        assertEquals(4, tv.gridColumns)
        assertTrue(tv.useSidebar)
        assertTrue(tv.isTvHighContrast)
        assertTrue(tv.useTheaterWatchMode)
        assertEquals(248, tv.sidebarWidthDp)
        assertTrue(tv.horizontalPaddingDp >= 32)
        assertTrue(tv.cardSpacingDp >= 24)
        assertTrue(tv.maxContentWidthDp >= 1800)
    }

    @Test
    fun crossPlatformPwaAndTvArtifactsArePresentAndConfigured() {
        val manifest = workspaceFile("public/manifest.json")
        assertTrue("public/manifest.json should exist", manifest.exists())
        val manifestText = manifest.readText()
        assertTrue(manifestText.contains("\"display\": \"standalone\""))
        assertTrue(manifestText.contains("apple-touch-icon.png"))
        assertTrue(manifestText.contains("icon-192.png"))
        assertTrue(manifestText.contains("icon-512.png"))

        val indexHtml = workspaceFile("public/index.html")
        assertTrue("public/index.html should exist", indexHtml.exists())
        val htmlText = indexHtml.readText()
        assertTrue(htmlText.contains("apple-touch-icon"))
        assertTrue(htmlText.contains("apple-mobile-web-app-capable"))
        assertTrue(htmlText.contains("viewport-fit=cover"))
        assertTrue(htmlText.contains("rel=\"manifest\""))

        val swJs = workspaceFile("public/sw.js")
        assertTrue("public/sw.js should exist", swJs.exists())
        assertTrue(swJs.readText().contains("caches.open"))

        val appJs = workspaceFile("public/app.js")
        assertTrue("public/app.js should exist", appJs.exists())
        val appText = appJs.readText()
        assertTrue(appText.contains("ArrowUp"))
        assertTrue(appText.contains("ArrowDown"))
        assertTrue(appText.contains("ArrowLeft"))
        assertTrue(appText.contains("ArrowRight"))
        assertTrue(appText.contains("Enter"))
        assertTrue(appText.contains("Escape"))

        assertTrue(workspaceFile("public/icons/apple-touch-icon.png").exists())
        assertTrue(workspaceFile("public/icons/icon-192.png").exists())
        assertTrue(workspaceFile("public/icons/icon-512.png").exists())

        val androidManifest = workspaceFile("app/src/main/AndroidManifest.xml")
        assertTrue("AndroidManifest.xml should exist", androidManifest.exists())
        val androidManifestText = androidManifest.readText()
        assertTrue(androidManifestText.contains("android.software.leanback"))
        assertTrue(androidManifestText.contains("LEANBACK_LAUNCHER"))
    }
}
