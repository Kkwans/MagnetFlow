package com.magnetflow.core.designsystem

import com.magnetflow.core.designsystem.adaptive.MagnetHeightClass
import com.magnetflow.core.designsystem.adaptive.MagnetWindowClass
import com.magnetflow.core.designsystem.adaptive.MagnetWindowLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MagnetWindowLayoutTest {
    @Test
    fun phonePortraitIsCompact() {
        val layout = MagnetWindowLayout.from(widthDp = 412, heightDp = 915, smallestScreenWidthDp = 412)
        assertEquals(MagnetWindowClass.COMPACT, layout.windowClass)
        assertEquals(MagnetHeightClass.EXPANDED, layout.heightClass)
        assertFalse(layout.useNavigationRail)
        assertFalse(layout.useDualPane)
        assertFalse(layout.useBoundedModalSheet)
    }

    @Test
    fun phoneLandscapeStaysCompact() {
        val layout = MagnetWindowLayout.from(widthDp = 915, heightDp = 412, smallestScreenWidthDp = 412)
        assertEquals(MagnetWindowClass.COMPACT, layout.windowClass)
        assertFalse(layout.useNavigationRail)
        assertFalse(layout.useDualPane)
    }

    @Test
    fun oppoPadPortraitIsMediumWithRail() {
        // 1600x2560 @ 360dpi -> 711x1138dp
        val layout = MagnetWindowLayout.from(widthDp = 711, heightDp = 1138, smallestScreenWidthDp = 711)
        assertEquals(MagnetWindowClass.MEDIUM, layout.windowClass)
        assertTrue(layout.useNavigationRail)
        assertFalse(layout.useDualPane)
        assertTrue(layout.useBoundedModalSheet)
    }

    @Test
    fun oppoPadLandscapeIsExpandedWithDualPane() {
        val layout = MagnetWindowLayout.from(widthDp = 1138, heightDp = 711, smallestScreenWidthDp = 711)
        assertEquals(MagnetWindowClass.EXPANDED, layout.windowClass)
        assertTrue(layout.useNavigationRail)
        assertTrue(layout.useDualPane)
        assertFalse(layout.useExpandedSidebarDefault)
    }

    @Test
    fun largeTabletDefaultsToExpandedSidebar() {
        val layout = MagnetWindowLayout.from(widthDp = 1280, heightDp = 800, smallestScreenWidthDp = 800)
        assertEquals(MagnetWindowClass.LARGE, layout.windowClass)
        assertTrue(layout.useExpandedSidebarDefault)
        assertTrue(layout.useDualPane)
    }
}
