package com.trademind.ai.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayMathTest {

    private val bounds = ScreenBounds(left = 0, top = 80, right = 1080, bottom = 2300)

    @Test
    fun clamp_keepsValueInsideRange() {
        assertEquals(10, OverlayMath.clamp(-5, 10, 100))
        assertEquals(100, OverlayMath.clamp(500, 10, 100))
        assertEquals(50, OverlayMath.clamp(50, 10, 100))
    }

    @Test
    fun clamp_whenViewLargerThanScreen_returnsMin() {
        assertEquals(10, OverlayMath.clamp(50, 10, 5))
    }

    @Test
    fun slop_distinguishesTapFromDrag() {
        assertFalse(OverlayMath.exceedsSlop(2f, 2f, 8f))
        assertTrue(OverlayMath.exceedsSlop(10f, 0f, 8f))
        assertTrue(OverlayMath.exceedsSlop(6f, 6f, 8f))
    }

    @Test
    fun defaultPosition_topLeft() {
        val p = OverlayMath.defaultPosition("top_left", bounds, 150, 150, 20)
        assertEquals(20 to 100, p)
    }

    @Test
    fun defaultPosition_bottomRight() {
        val p = OverlayMath.defaultPosition("bottom_right", bounds, 150, 150, 20)
        assertEquals(1080 - 150 - 20 to 2300 - 150 - 20, p)
    }

    @Test
    fun defaultPosition_unknownFallsBackToMiddleRight() {
        val p = OverlayMath.defaultPosition("nonsense", bounds, 150, 150, 20)
        assertEquals(1080 - 150 - 20, p.first)
        assertEquals(80 + (2220 - 150) / 2, p.second)
    }

    @Test
    fun defaultPosition_isAlwaysInsideBounds() {
        for (key in listOf("top_left", "top_right", "middle_left", "middle_right", "bottom_left", "bottom_right")) {
            val p = OverlayMath.defaultPosition(key, bounds, 216, 216, 24)
            assertTrue(p.first >= bounds.left && p.first <= bounds.right - 216)
            assertTrue(p.second >= bounds.top && p.second <= bounds.bottom - 216)
        }
    }
}
