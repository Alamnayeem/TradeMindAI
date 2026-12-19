package com.trademind.ai.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.trademind.ai.MainActivity
import com.trademind.ai.R
import com.trademind.ai.settings.SettingsRepository

/**
 * Foreground service that owns the floating overlay. Started only by an explicit user action
 * (Start button in the app). Not sticky, so Android never restarts it on its own.
 */
class FloatingAssistantService : Service() {

    private lateinit var settings: SettingsRepository
    private var floating: FloatingWindowManager? = null

    private val menuListener = object : FloatingMenuController.Listener {
        override fun onComingSoon(featureName: String) {
            Toast.makeText(
                applicationContext,
                "$featureName - Coming Soon",
                Toast.LENGTH_SHORT
            ).show()
        }

        override fun onOpenSettings() {
            val intent = Intent(applicationContext, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_PAGE, "settings")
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
        settings = SettingsRepository(this)
        createNotificationChannel()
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

        isRunning = true
        stateListener?.invoke(true)
        return START_NOT_STICKY
    }

    /** Re-applies size/opacity/position after the user changed settings. */
    fun applySettings() {
        floating?.applySettings()
    }

    private fun stopAssistant() {
        floating?.destroy()
        floating = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        floating?.destroy()
        floating = null
        isRunning = false
        instance = null
        stateListener?.invoke(false)
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Floating assistant status",
            NotificationManager.IMPORTANCE_LOW
        )
        channel.description = "Shown while the TradeMind AI floating assistant is active."
        channel.setShowBadge(false)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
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
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_logo)
            .setContentTitle("TradeMind AI is active")
            .setContentText("Floating assistant is on. Tap to open the app.")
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
        private const val CHANNEL_ID = "assistant_status"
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
