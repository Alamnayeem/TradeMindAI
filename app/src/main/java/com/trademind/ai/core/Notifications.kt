package com.trademind.ai.core

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import java.util.concurrent.atomic.AtomicInteger

/** Notification channels used by the app. Safe to call repeatedly. */
object Notifications {
    const val CHANNEL_STATUS = "assistant_status"
    const val CHANNEL_ALERTS = "price_alerts"
    const val CHANNEL_CAPTURE = "screen_capture"

    private val counter = AtomicInteger(2000)

    fun nextId(): Int = counter.incrementAndGet()

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return

        val status = NotificationChannel(CHANNEL_STATUS, "Floating assistant status", NotificationManager.IMPORTANCE_LOW)
        status.description = "Shown while the TradeMind AI floating assistant is active."
        status.setShowBadge(false)
        nm.createNotificationChannel(status)

        val alerts = NotificationChannel(CHANNEL_ALERTS, "Alerts", NotificationManager.IMPORTANCE_HIGH)
        alerts.description = "Price, RSI and signal-change alerts you created."
        nm.createNotificationChannel(alerts)

        val capture = NotificationChannel(CHANNEL_CAPTURE, "Screen capture", NotificationManager.IMPORTANCE_LOW)
        capture.description = "Shown for the few seconds while one screenshot you approved is taken."
        capture.setShowBadge(false)
        nm.createNotificationChannel(capture)
    }
}
