package com.trademind.ai.monitoring

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.trademind.ai.MainActivity
import com.trademind.ai.R
import com.trademind.ai.core.Notifications

/** Shows an alert as a normal Android notification. Tapping it opens the matching dashboard page. */
class NotificationAlertProvider(private val context: Context) : AlertProvider {

    override fun send(alert: Alert) {
        try {
            Notifications.ensureChannels(context)
            val manager = NotificationManagerCompat.from(context)
            if (!manager.areNotificationsEnabled()) return
            val id = Notifications.nextId()
            val open = PendingIntent.getActivity(
                context,
                id,
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra(MainActivity.EXTRA_PAGE, alert.page),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val notification = NotificationCompat.Builder(context, Notifications.CHANNEL_ALERTS)
                .setSmallIcon(R.drawable.ic_logo)
                .setContentTitle(alert.title)
                .setContentText(alert.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            manager.notify(id, notification)
        } catch (e: SecurityException) {
            // Notification permission was revoked while running: nothing else to do.
        }
    }
}
