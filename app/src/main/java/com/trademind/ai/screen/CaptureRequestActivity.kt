package com.trademind.ai.screen

import android.app.Activity
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import com.trademind.ai.overlay.FloatingAssistantService

/**
 * Invisible activity whose only job is to show Android's screen-capture permission dialog
 * and hand the result to [ScreenCaptureService]. The user approves every single capture.
 */
class CaptureRequestActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState != null) return // The dialog is already showing after a rotation.
        val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), REQUEST_CAPTURE)
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CAPTURE) {
            if (resultCode == RESULT_OK && data != null) {
                ScreenCaptureService.start(this, resultCode, data)
            } else {
                FloatingAssistantService.instance?.onCaptureCancelled()
            }
        }
        finish()
    }

    private companion object {
        const val REQUEST_CAPTURE = 5001
    }
}
