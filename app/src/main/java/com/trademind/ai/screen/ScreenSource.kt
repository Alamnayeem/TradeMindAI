package com.trademind.ai.screen

import android.graphics.Bitmap

/**
 * Extension point (not implemented in Phase 1): supplies a screenshot for "Analyze Screen".
 * Phase 1 does no screen capture. A future implementation must use Android's MediaProjection
 * consent dialog on every session and may never capture in the background.
 */
interface ScreenSource {
    /** Returns one frame the user explicitly asked to analyze, or null if unavailable. */
    fun captureOnce(): Bitmap?
}
