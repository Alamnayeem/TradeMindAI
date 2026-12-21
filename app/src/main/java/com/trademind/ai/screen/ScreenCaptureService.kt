package com.trademind.ai.screen

import android.app.Activity
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.IntentCompat
import com.trademind.ai.R
import com.trademind.ai.core.Notifications
import com.trademind.ai.overlay.FloatingAssistantService

/**
 * Takes exactly one screenshot after the user approved Android's capture dialog, hands it to the
 * floating assistant and stops. Android requires a foreground service of type mediaProjection for this.
 */
class ScreenCaptureService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var attempts = 0
    private var released = false

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            handler.post { release() }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        Notifications.ensureChannels(this)
        val notification = NotificationCompat.Builder(this, Notifications.CHANNEL_CAPTURE)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("Taking one screenshot")
            .setContentText("TradeMind AI is analyzing one screenshot that you approved.")
            .setOngoing(true)
            .build()
        try {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } catch (e: Exception) {
            fail("Android did not allow screen capture to start.")
            return START_NOT_STICKY
        }

        val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
        val data = IntentCompat.getParcelableExtra(intent, EXTRA_RESULT_DATA, Intent::class.java)
        if (resultCode != Activity.RESULT_OK || data == null) {
            fail("Screen capture was not approved.")
            return START_NOT_STICKY
        }

        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val proj = manager.getMediaProjection(resultCode, data)
            projection = proj
            proj.registerCallback(projectionCallback, handler)

            val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val bounds = windowManager.currentWindowMetrics.bounds
            val width = bounds.width()
            val height = bounds.height()
            val dpi = resources.displayMetrics.densityDpi
            val imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            reader = imageReader
            display = proj.createVirtualDisplay(
                "trademind-capture", width, height, dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, imageReader.surface, null, handler
            )
            // Give the permission dialog a moment to disappear before the frame is taken.
            handler.postDelayed({ grab() }, 700)
        } catch (e: Exception) {
            fail("Could not start screen capture.")
        }
        return START_NOT_STICKY
    }

    private fun grab() {
        if (released) return
        var image: Image? = null
        try {
            image = reader?.acquireLatestImage()
            if (image == null) {
                attempts++
                if (attempts < MAX_ATTEMPTS) {
                    handler.postDelayed({ grab() }, 200)
                } else {
                    fail("No screen frame was received.")
                }
                return
            }
            val bitmap = toBitmap(image)
            image.close()
            image = null
            release()
            val service = FloatingAssistantService.instance
            if (service != null) service.onScreenshot(bitmap) else bitmap.recycle()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } catch (e: Exception) {
            fail("Could not read the screenshot.")
        } finally {
            image?.close()
        }
    }

    private fun toBitmap(image: Image): Bitmap {
        val plane = image.planes[0]
        val pixelStride = plane.pixelStride
        val rowPadding = plane.rowStride - pixelStride * image.width
        val wide = Bitmap.createBitmap(image.width + rowPadding / pixelStride, image.height, Bitmap.Config.ARGB_8888)
        wide.copyPixelsFromBuffer(plane.buffer)
        if (wide.width == image.width) return wide
        val cropped = Bitmap.createBitmap(wide, 0, 0, image.width, image.height)
        wide.recycle()
        return cropped
    }

    private fun fail(message: String) {
        release()
        FloatingAssistantService.instance?.onCaptureFailed(message)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun release() {
        if (released) return
        released = true
        handler.removeCallbacksAndMessages(null)
        display?.release()
        display = null
        reader?.close()
        reader = null
        projection?.unregisterCallback(projectionCallback)
        projection?.stop()
        projection = null
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    companion object {
        private const val NOTIFICATION_ID = 1002
        private const val MAX_ATTEMPTS = 10
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_RESULT_DATA = "result_data"

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenCaptureService::class.java)
                .putExtra(EXTRA_RESULT_CODE, resultCode)
                .putExtra(EXTRA_RESULT_DATA, data)
            context.startForegroundService(intent)
        }
    }
}
