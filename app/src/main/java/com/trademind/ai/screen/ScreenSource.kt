package com.trademind.ai.screen

import android.graphics.Bitmap

/**
 * A source of one screenshot for "Analyze Screen". The implementation is [ScreenCaptureService]:
 * Android's own screen-capture consent dialog appears every time, one frame is taken, and the
 * capture stops immediately. There is no background or repeated capture.
 */
interface ScreenSource {
    /** Called with the one captured frame. */
    fun onFrame(bitmap: Bitmap)
}
