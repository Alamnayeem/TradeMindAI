package com.trademind.ai

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowInsets
import android.webkit.WebView
import android.widget.Toast
import com.trademind.ai.core.Engine
import com.trademind.ai.monitoring.MonitorHub
import com.trademind.ai.overlay.FloatingAssistantService
import com.trademind.ai.permissions.PermissionManager
import com.trademind.ai.settings.SettingsRepository
import com.trademind.ai.ui.ApiRouter
import com.trademind.ai.ui.WebViewController
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var permissions: PermissionManager
    private lateinit var settings: SettingsRepository
    private lateinit var webController: WebViewController
    private lateinit var api: ApiRouter

    private var pendingPage: String? = null
    private var resumeStartFlow = false
    private var startAfterNotificationPrompt = false
    private var notificationPromptShown = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        permissions = PermissionManager(this)
        settings = SettingsRepository(this)
        api = ApiRouter(Engine.get(this))

        // Android 15+ draws edge-to-edge for targetSdk 35; keep content clear of system bars.
        val rootView = findViewById<View>(R.id.root)
        rootView.setOnApplyWindowInsetsListener { view, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsets.CONSUMED
        }

        webController = WebViewController(
            this,
            findViewById<WebView>(R.id.webview),
            findViewById(R.id.loading),
            findViewById(R.id.error_panel),
            findViewById(R.id.retry_button)
        ) { action, payload -> handleAction(action, payload) }
        webController.load()

        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        FloatingAssistantService.stateListener = { runOnUiThread { pushState() } }
        MonitorHub.listener = { json -> runOnUiThread { webController.pushMonitor(json) } }
    }

    override fun onResume() {
        super.onResume()
        // Returning from Android Settings: always re-read permissions.
        pushState()
        if (resumeStartFlow) {
            resumeStartFlow = false
            if (permissions.canDrawOverlays()) startAssistantFlow()
        }
    }

    override fun onStop() {
        FloatingAssistantService.stateListener = null
        MonitorHub.listener = null
        super.onStop()
    }

    override fun onDestroy() {
        webController.destroy()
        super.onDestroy()
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        webController.askBack { consumed -> if (!consumed) finish() }
    }

    // ------------------------------------------------------------------ intents

    private fun handleIntent(intent: Intent?) {
        val page = intent?.getStringExtra(EXTRA_PAGE) ?: return
        intent.removeExtra(EXTRA_PAGE)
        if (webController.isReady) webController.navigate(page) else pendingPage = page
    }

    // ------------------------------------------------------------------ dashboard actions

    private fun handleAction(action: String, payload: JSONObject) {
        when (action) {
            "ready" -> {
                webController.markReady()
                pushState()
                webController.pushMonitor(MonitorHub.snapshot)
                pendingPage?.let { webController.navigate(it) }
                pendingPage = null
            }
            "refresh" -> pushState()
            "start_assistant" -> startAssistantFlow()
            "stop_assistant" -> {
                FloatingAssistantService.stop(this)
                pushState()
            }
            "request_overlay_permission" -> showOverlayExplanation(startAfter = false)
            "request_notification_permission" -> requestNotifications(startAfter = false)
            "save_settings" -> {
                settings.update(payload)
                FloatingAssistantService.instance?.applySettings()
                pushState()
            }
            else -> if (api.handles(action)) {
                val id = payload.optString("_id")
                api.handle(action, payload) { ok, json -> runOnUiThread { webController.resolve(id, ok, json) } }
            }
        }
    }

    private fun pushState() {
        val state = JSONObject()
            .put("version", BuildConfig.VERSION_NAME)
            .put("sdk", Build.VERSION.SDK_INT)
            .put("overlayGranted", permissions.canDrawOverlays())
            .put("notificationsEnabled", permissions.areNotificationsEnabled())
            .put("serviceRunning", FloatingAssistantService.isRunning)
            .put("monitorRunning", FloatingAssistantService.instance?.monitorRunning == true)
            .put("settings", settings.toJson())
        webController.pushState(state)
    }

    // ------------------------------------------------------------------ start flow

    private fun startAssistantFlow() {
        if (!permissions.canDrawOverlays()) {
            showOverlayExplanation(startAfter = true)
            return
        }
        if (permissions.needsNotificationRuntimePermission() &&
            !permissions.isNotificationPermissionGranted() &&
            !notificationPromptShown
        ) {
            requestNotifications(startAfter = true)
            return
        }
        FloatingAssistantService.start(this)
    }

    private fun showOverlayExplanation(startAfter: Boolean) {
        if (permissions.canDrawOverlays()) {
            pushState()
            if (startAfter) startAssistantFlow()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Allow display over other apps")
            .setMessage(
                "TradeMind AI needs the \"Display over other apps\" permission to show its floating " +
                    "button on top of other apps. It is only used to draw that button and menu. " +
                    "It does not read your screen.\n\nAndroid will open a settings page where you can turn it on."
            )
            .setPositiveButton("Open settings") { _, _ ->
                resumeStartFlow = startAfter
                openOverlaySettings()
            }
            .setNegativeButton("Not now", null)
            .show()
    }

    private fun openOverlaySettings() {
        try {
            startActivity(permissions.overlaySettingsIntent())
        } catch (e: ActivityNotFoundException) {
            try {
                startActivity(permissions.overlaySettingsFallbackIntent())
            } catch (e2: ActivityNotFoundException) {
                Toast.makeText(this, "Open Android Settings > Apps > Special access > Display over other apps.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun requestNotifications(startAfter: Boolean) {
        if (permissions.areNotificationsEnabled()) {
            pushState()
            if (startAfter) startAssistantFlow()
            return
        }
        notificationPromptShown = true
        AlertDialog.Builder(this)
            .setTitle("Show the assistant notification")
            .setMessage(
                "While the floating assistant is on, Android shows a notification so you always " +
                    "know it is active and can stop it with one tap."
            )
            .setPositiveButton("Continue") { _, _ ->
                if (permissions.needsNotificationRuntimePermission() &&
                    !permissions.isNotificationPermissionGranted()
                ) {
                    startAfterNotificationPrompt = startAfter
                    requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIFICATIONS)
                } else {
                    // Permission granted but notifications blocked in system settings.
                    startAfterNotificationPrompt = false
                    openNotificationSettings()
                    if (startAfter) startAssistantFlow()
                }
            }
            .setNegativeButton("Not now") { _, _ ->
                if (startAfter) startAssistantFlow()
            }
            .show()
    }

    private fun openNotificationSettings() {
        try {
            startActivity(permissions.notificationSettingsIntent())
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, "Open Android Settings > Apps > TradeMind AI > Notifications.", Toast.LENGTH_LONG).show()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQ_NOTIFICATIONS) return
        val granted = grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED
        val continueStart = startAfterNotificationPrompt
        startAfterNotificationPrompt = false
        pushState()
        if (!granted) {
            Toast.makeText(
                this,
                "Notifications are off. The assistant still works, but its status notification may be hidden.",
                Toast.LENGTH_LONG
            ).show()
        }
        if (continueStart) startAssistantFlow()
    }

    companion object {
        const val EXTRA_PAGE = "com.trademind.ai.extra.PAGE"
        private const val REQ_NOTIFICATIONS = 4001
    }
}
