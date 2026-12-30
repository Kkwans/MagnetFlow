package com.magnetflow.core.designsystem

import com.magnetflow.core.designsystem.adaptive.MagnetSplitPaneMath
import com.magnetflow.core.designsystem.adaptive.MagnetSplitPaneSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MagnetSplitPaneMathTest {
    private val spec = MagnetSplitPaneSpec(
        defaultRatio = 0.42f,
        minLeftDp = 320f,
        minRightDp = 360f,
        collapseLeftDp = 160f,
        dividerDp = 12f,
    )

    @Test
    fun narrowWindowCannotSplit() {
        val result = MagnetSplitPaneMath.computeLayout(
            totalWidthDp = 640f,
            ratio = 0.42f,
            leftCollapsed = false,
            spec = spec,
        )
        assertFalse(result.canSplit)
        assertEquals(0f, result.rightWidthDp, 0.01f)
    }

    @Test
    fun expandedWindowSplitsRespectingMinimums() {
        val result = MagnetSplitPaneMath.computeLayout(
            totalWidthDp = 1058f,
            ratio = 0.42f,
            leftCollapsed = false,
            spec = spec,
        )
        assertTrue(result.canSplit)
        assertTrue(result.leftWidthDp >= spec.minLeftDp)
        assertTrue(result.rightWidthDp >= spec.minRightDp)
        assertEquals(1058f, result.leftWidthDp + result.dividerWidthDp + result.rightWidthDp, 0.1f)
    }

    @Test
    fun dragNearAnchorSnapsAndExtremeLeftCollapses() {
        val snapped = MagnetSplitPaneMath.applyDragDelta(
            currentRatio = 0.45f,
            rawLeftWidthDp = 490f,
            deltaDp = 10f,
            totalWidthDp = 1012f,
            spec = spec,
        )
        assertFalse(snapped.collapsed)
        assertEquals(0.50f, snapped.snappedAnchor ?: -1f, 0.001f)

        val collapsed = MagnetSplitPaneMath.applyDragDelta(
            currentRatio = 0.42f,
            rawLeftWidthDp = 200f,
            deltaDp = -80f,
            totalWidthDp = 1012f,
            spec = spec,
        )
        assertTrue(collapsed.collapsed)
        assertNull(collapsed.snappedAnchor)
    }
}
