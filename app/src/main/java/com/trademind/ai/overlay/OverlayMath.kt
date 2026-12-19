package com.trademind.ai.overlay

/** Usable screen rectangle (system bars already excluded), in pixels. */
data class ScreenBounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/** Pure functions for overlay positioning, kept free of Android classes so they can be unit-tested. */
object OverlayMath {

    fun clamp(value: Int, min: Int, max: Int): Int =
        if (max < min) min else value.coerceIn(min, max)

    /** True once the finger moved farther than [slop] pixels, i.e. the gesture is a drag, not a tap. */
    fun exceedsSlop(dx: Float, dy: Float, slop: Float): Boolean = dx * dx + dy * dy > slop * slop

    /** Top-left window position for a named default position. Unknown names fall back to middle_right. */
    fun defaultPosition(
        key: String,
        bounds: ScreenBounds,
        viewWidth: Int,
        viewHeight: Int,
        margin: Int
    ): Pair<Int, Int> {
        val leftX = bounds.left + margin
        val rightX = bounds.right - viewWidth - margin
        val topY = bounds.top + margin
        val bottomY = bounds.bottom - viewHeight - margin
        val midY = bounds.top + (bounds.height - viewHeight) / 2
        val raw = when (key) {
            "top_left" -> leftX to topY
            "top_right" -> rightX to topY
            "middle_left" -> leftX to midY
            "bottom_left" -> leftX to bottomY
            "bottom_right" -> rightX to bottomY
            else -> rightX to midY
        }
        return clamp(raw.first, bounds.left, bounds.right - viewWidth) to
            clamp(raw.second, bounds.top, bounds.bottom - viewHeight)
    }
}
