package com.medad.reader.domain

import kotlin.math.exp

/** Pure calculations for continuous auto-scroll. */
object AutoScroll {
    /** Internal calibration unit: not user-configurable and never a stopping boundary. */
    const val UNIT_PAGES = 5
    const val MIN_SECONDS = 5
    const val MAX_SECONDS = 7200
    const val DEFAULT_SECONDS = 60

    /** Rate (1/s) at which the real velocity converges to the target velocity. */
    private const val SMOOTHING_RATE = 3f

    fun clampSeconds(seconds: Int): Int = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS)

    /**
     * Measured vertical distance (px) of the [unitPages] pages starting at [startIndex].
     * Near the end of the document fewer pages remain; the average height fills the rest so
     * the speed stays consistent. Pages are measured individually, so mixed page sizes are handled.
     */
    fun calibrationUnitPx(
        startIndex: Int,
        pageCount: Int,
        unitPages: Int = UNIT_PAGES,
        pageHeightPx: (Int) -> Float,
        spacingPx: Float,
    ): Float {
        if (pageCount <= 0) return 0f
        val first = startIndex.coerceIn(0, pageCount - 1)
        val last = minOf(first + unitPages, pageCount) - 1
        var sum = 0f
        for (i in first..last) sum += pageHeightPx(i) + spacingPx
        val n = last - first + 1
        return if (n >= unitPages) sum else sum / n * unitPages
    }

    /** Pixels per second needed to cross [unitPx] in [seconds]. */
    fun targetVelocity(unitPx: Float, seconds: Int): Float {
        if (unitPx <= 0f) return 0f
        return unitPx / clampSeconds(seconds)
    }

    /** Exponential approach to the target: no sudden jumps when time or page size changes. */
    fun smooth(current: Float, target: Float, dtSeconds: Float): Float {
        val k = 1f - exp(-SMOOTHING_RATE * dtSeconds.coerceAtLeast(0f))
        return current + (target - current) * k
    }
}
