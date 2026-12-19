package com.trademind.ai.permissions

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Single place that answers "what is granted right now?" and builds the Intents that
 * send the user to the matching Android Settings screens. Never caches results:
 * permissions can change while the app is in the background.
 */
class PermissionManager(private val context: Context) {

    /** "Display over other apps". */
    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    /** True on Android 13+ where POST_NOTIFICATIONS is a runtime permission. */
    fun needsNotificationRuntimePermission(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    fun isNotificationPermissionGranted(): Boolean =
        !needsNotificationRuntimePermission() ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** Notifications are effectively usable (permission granted and not blocked in settings). */
    fun areNotificationsEnabled(): Boolean =
        isNotificationPermissionGranted() && NotificationManagerCompat.from(context).areNotificationsEnabled()

    fun overlaySettingsIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    /** Fallback for devices that cannot open the per-app overlay screen. */
    fun overlaySettingsFallbackIntent(): Intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)

    fun notificationSettingsIntent(): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}
