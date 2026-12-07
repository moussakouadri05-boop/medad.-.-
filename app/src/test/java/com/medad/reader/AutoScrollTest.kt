package com.medad.reader

import com.medad.reader.domain.AutoScroll
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoScrollTest {
    @Test fun unitIsSumOfFivePagesPlusSpacing() {
        val unit = AutoScroll.calibrationUnitPx(0, 100, pageHeightPx = { 1000f }, spacingPx = 10f)
        assertEquals(5 * 1010f, unit, 0.001f)
    }

    @Test fun handlesMixedPageSizes() {
        val heights = floatArrayOf(800f, 1000f, 1200f, 600f, 900f, 5000f)
        val unit = AutoScroll.calibrationUnitPx(0, 6, pageHeightPx = { heights[it] }, spacingPx = 0f)
        assertEquals(4500f, unit, 0.001f)
    }

    @Test fun nearEndScalesRemainingPagesToFullUnit() {
        val unit = AutoScroll.calibrationUnitPx(8, 10, pageHeightPx = { 1000f }, spacingPx = 0f)
        assertEquals(5000f, unit, 0.001f)
    }

    @Test fun neverStopsAtFiveInternallyDocumentLongerThanUnit() {
        // The unit only sets speed; velocity is the same for page 0 and page 500 when pages are equal.
        val a = AutoScroll.calibrationUnitPx(0, 1000, pageHeightPx = { 1000f }, spacingPx = 0f)
        val b = AutoScroll.calibrationUnitPx(500, 1000, pageHeightPx = { 1000f }, spacingPx = 0f)
        assertEquals(a, b, 0.001f)
    }

    @Test fun velocityIsDistanceOverTime() {
        assertEquals(100f, AutoScroll.targetVelocity(6000f, 60), 0.001f)
        assertEquals(50f, AutoScroll.targetVelocity(6000f, 120), 0.001f)
    }

    @Test fun secondsAreClamped() {
        assertEquals(AutoScroll.MIN_SECONDS, AutoScroll.clampSeconds(-3))
        assertEquals(AutoScroll.MAX_SECONDS, AutoScroll.clampSeconds(999_999))
        assertEquals(30, AutoScroll.clampSeconds(30))
    }

    @Test fun zeroUnitGivesZeroVelocity() {
        assertEquals(0f, AutoScroll.targetVelocity(0f, 60), 0f)
        assertEquals(0f, AutoScroll.calibrationUnitPx(0, 0, pageHeightPx = { 1f }, spacingPx = 0f), 0f)
    }

    @Test fun smoothingApproachesTargetWithoutOvershootOrJump() {
        var v = 0f
        val target = 200f
        var previous = v
        repeat(60) {
            v = AutoScroll.smooth(v, target, 1f / 60f)
            assertTrue(v >= previous && v <= target)
            previous = v
        }
        assertTrue("first frames must be gentle", AutoScroll.smooth(0f, target, 1f / 60f) < target * 0.1f)
        assertTrue(v > target * 0.9f)
    }
}
