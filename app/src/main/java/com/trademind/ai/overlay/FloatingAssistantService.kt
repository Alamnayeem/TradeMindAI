package com.trademind.ai.overlay

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.trademind.ai.MainActivity
import com.trademind.ai.R
import com.trademind.ai.core.Engine
import com.trademind.ai.core.Notifications
import com.trademind.ai.core.friendlyMessage
import com.trademind.ai.monitoring.LiveMonitor
import com.trademind.ai.monitoring.NotificationAlertProvider
import com.trademind.ai.screen.CaptureRequestActivity
import com.trademind.ai.screen.ScreenAnalyzer
import com.trademind.ai.settings.SettingsRepository

/**
 * Foreground service that owns the floating overlay and the Live Monitor. Started only by an
 * explicit user action. Not sticky, so Android never restarts it on its own.
 */
class FloatingAssistantService : Service() {

    private lateinit var settings: SettingsRepository
    private lateinit var engine: Engine
    private var floating: FloatingWindowManager? = null
    private var card: ResultCard? = null
    private var monitor: LiveMonitor? = null
    private var captureInProgress = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val menuListener = object : FloatingMenuController.Listener {
        override fun onAnalyzeScreen() {
            startScreenAnalysis()
        }

        override fun onOpenPage(page: String) {
            val intent = Intent(applicationContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_PAGE, page)
            startActivity(intent)
        }

        override fun onCollapse() = Unit

        override fun onStopAssistant() {
            stopAssistant()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        engine = Engine.get(this)
        settings = engine.settings
        Notifications.ensureChannels(this)
        card = ResultCard(this)
        monitor = LiveMonitor(engine, NotificationAlertProvider(applicationContext))
        instance = this
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopAssistant()
            return START_NOT_STICKY
        }

        // Must happen right away after startForegroundService().
        try {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            stopAssistant()
            return START_NOT_STICKY
        }

        val window = floating ?: FloatingWindowManager(this, settings, menuListener).also { floating = it }
        if (!window.show()) {
            stopAssistant()
            return START_NOT_STICKY
        }

        if (settings.monitorEnabled) monitor?.start()
        isRunning = true
        refreshNotification()
        stateListener?.invoke(true)
        return START_NOT_STICKY
    }

    // ------------------------------------------------------------------ public controls

    /** Re-applies size/opacity/position after the user changed settings. */
    fun applySettings() {
        floating?.applySettings()
    }

    /** Starts or stops the Live Monitor (it runs inside this service). */
    fun setMonitor(enabled: Boolean) {
        settings.monitorEnabled = enabled
        if (enabled) monitor?.start() else monitor?.stop()
        refreshNotification()
    }

    val monitorRunning: Boolean
        get() = monitor?.isRunning == true

    fun refreshMonitor() {
        monitor?.refreshSnapshot()
    }

    // ------------------------------------------------------------------ screen analysis

    private fun startScreenAnalysis() {
        if (captureInProgress) return
        captureInProgress = true
        card?.dismiss()
        floating?.setVisible(false)
        val intent = Intent(this, CaptureRequestActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        try {
            startActivity(intent)
        } catch (e: Exception) {
            onCaptureFailed("Could not open the screen capture dialog.")
        }
    }

    /** Called when the user declined Android's capture dialog. */
    fun onCaptureCancelled() {
        captureInProgress = false
        floating?.setVisible(true)
        Toast.makeText(applicationContext, "Screen capture cancelled", Toast.LENGTH_SHORT).show()
    }

    fun onCaptureFailed(message: String) {
        captureInProgress = false
        floating?.setVisible(true)
        card?.show("Analyze Screen", message)
    }

    /** Receives the one screenshot (main thread) and analyzes it on a background thread. */
    fun onScreenshot(bitmap: Bitmap) {
        floating?.setVisible(true)
        card?.show("Analyze Screen", "Reading the chart on your device...")
        engine.executor.execute {
            val report = try {
                ScreenAnalyzer(engine).analyze(bitmap)
            } catch (e: Exception) {
                "Analysis failed: " + friendlyMessage(e)
            }
            bitmap.recycle()
            mainHandler.post {
                captureInProgress = false
                if (instance === this) card?.show("Screen analysis", report)
            }
        }
    }

    // ------------------------------------------------------------------ lifecycle

    private fun stopAssistant() {
        monitor?.stop()
        card?.dismiss()
        floating?.destroy()
        floating = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        monitor?.stop()
        card?.dismiss()
        floating?.destroy()
        floating = null
        isRunning = false
        instance = null
        stateListener?.invoke(false)
        super.onDestroy()
    }

    private fun refreshNotification() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        try {
            manager.notify(NOTIFICATION_ID, buildNotification())
        } catch (e: Exception) {
            // Ignore: the notification is informational only.
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingAssistantService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val text = if (monitor?.isRunning == true) {
            "Floating assistant on. Live Monitor is running."
        } else {
            "Floating assistant is on. Tap to open the app."
        }
        return NotificationCompat.Builder(this, Notifications.CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("TradeMind AI is active")
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, "Stop Assistant", stopIntent)
            .build()
    }

    companion object {
        const val ACTION_START = "com.trademind.ai.action.START_ASSISTANT"
        const val ACTION_STOP = "com.trademind.ai.action.STOP_ASSISTANT"
        private const val NOTIFICATION_ID = 1001

        @Volatile
        var isRunning: Boolean = false
            private set

        @Volatile
        var instance: FloatingAssistantService? = null
            private set

        /** Set by the visible Activity so the dashboard refreshes when the service starts/stops. */
        @Volatile
        var stateListener: ((Boolean) -> Unit)? = null

        fun start(context: Context) {
            val intent = Intent(context, FloatingAssistantService::class.java).setAction(ACTION_START)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, FloatingAssistantService::class.java))
        }
    }
}
