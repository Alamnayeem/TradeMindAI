package com.trademind.ai.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader
import org.json.JSONException
import org.json.JSONObject

/**
 * Hosts the local dashboard (assets/web) in a locked-down WebView.
 *
 * Security model:
 * - Content is served from the APK through WebViewAssetLoader (no file:// access).
 * - Only that one origin may be loaded; every other navigation is blocked.
 * - The app has no INTERNET permission and network loads are blocked as well.
 * - JavaScript -> Kotlin goes through ONE method, [Bridge.post], which only accepts a fixed
 *   list of action names. Kotlin -> JavaScript goes through [pushState] / [navigate] / [askBack].
 */
class WebViewController(
    private val activity: Activity,
    private val webView: WebView,
    private val loading: View,
    private val errorPanel: View,
    retryButton: View,
    private val onAction: (String, JSONObject) -> Unit
) {

    var isReady: Boolean = false
        private set

    private var hadError = false

    private val assetLoader: WebViewAssetLoader = WebViewAssetLoader.Builder()
        .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(activity))
        .build()

    init {
        retryButton.setOnClickListener { load() }
        configure()
    }

    @SuppressLint("SetJavaScriptEnabled", "JavascriptInterface")
    private fun configure() {
        webView.setBackgroundColor(Color.parseColor("#0A0F1E"))
        val s = webView.settings
        s.javaScriptEnabled = true // Local, trusted dashboard only.
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.domStorageEnabled = false
        s.blockNetworkLoads = true
        s.javaScriptCanOpenWindowsAutomatically = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.displayZoomControls = false

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest
            ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                !isTrusted(request.url)

            override fun onPageFinished(view: WebView, url: String) {
                if (!hadError) loading.visibility = View.GONE
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError
            ) {
                if (request.isForMainFrame) showError()
            }
        }
        webView.addJavascriptInterface(Bridge(), BRIDGE_NAME)
    }

    fun load() {
        isReady = false
        hadError = false
        errorPanel.visibility = View.GONE
        webView.visibility = View.VISIBLE
        loading.visibility = View.VISIBLE
        webView.loadUrl(START_URL)
    }

    private fun showError() {
        hadError = true
        isReady = false
        loading.visibility = View.GONE
        webView.visibility = View.INVISIBLE
        errorPanel.visibility = View.VISIBLE
    }

    /** Called when the dashboard reports that its scripts have started. */
    fun markReady() {
        isReady = true
    }

    /** Sends the current native state (permissions, service status, settings) to the dashboard. */
    fun pushState(state: JSONObject) {
        if (!isReady) return
        webView.evaluateJavascript("window.TradeMind && window.TradeMind.setState($state);", null)
    }

    /** Answers a dashboard request. The JSON is passed as a quoted string and parsed by JavaScript. */
    fun resolve(id: String, ok: Boolean, json: JSONObject) {
        if (!isReady || !ID_REGEX.matches(id)) return
        val literal = JSONObject.quote(json.toString())
        webView.evaluateJavascript("window.TradeMind && window.TradeMind.onResult('$id', $ok, JSON.parse($literal));", null)
    }

    /** Sends the latest Live Monitor snapshot (a JSON text) to the dashboard. */
    fun pushMonitor(jsonText: String) {
        if (!isReady) return
        webView.evaluateJavascript(
            "window.TradeMind && window.TradeMind.onMonitor(JSON.parse(" + JSONObject.quote(jsonText) + "));", null
        )
    }

    fun navigate(page: String) {
        if (!isReady || page !in PAGES) return
        webView.evaluateJavascript("window.TradeMind && window.TradeMind.navigate('$page');", null)
    }

    /** Asks the dashboard to handle Back itself. Callback receives true if it did. */
    fun askBack(callback: (Boolean) -> Unit) {
        if (!isReady) {
            callback(false)
            return
        }
        webView.evaluateJavascript("window.TradeMind ? window.TradeMind.back() : false") { result ->
            callback(result == "true")
        }
    }

    fun destroy() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.removeJavascriptInterface(BRIDGE_NAME)
        webView.destroy()
    }

    private fun isTrusted(uri: Uri): Boolean = uri.scheme == "https" && uri.host == ASSET_HOST

    /** The only object exposed to JavaScript. */
    inner class Bridge {
        @JavascriptInterface
        fun post(action: String?, payload: String?) {
            if (action == null || action !in ALLOWED_ACTIONS) return
            val json = try {
                if (payload.isNullOrBlank()) JSONObject() else JSONObject(payload)
            } catch (e: JSONException) {
                JSONObject()
            }
            activity.runOnUiThread { onAction(action, json) }
        }
    }

    companion object {
        private const val ASSET_HOST = WebViewAssetLoader.DEFAULT_DOMAIN
        private const val START_URL = "https://$ASSET_HOST/assets/web/index.html"
        private const val BRIDGE_NAME = "TradeMindNative"
        private val PAGES = setOf("home", "market", "ask", "monitor", "alerts", "settings")
        private val ID_REGEX = Regex("^[A-Za-z0-9_]{1,40}$")
        private val ALLOWED_ACTIONS = setOf(
            "ready",
            "refresh",
            "start_assistant",
            "stop_assistant",
            "request_overlay_permission",
            "request_notification_permission",
            "save_settings",
            "analyze", "mtf", "ask", "top_gainers", "history",
            "watch_list", "watch_add", "watch_remove",
            "alert_list", "alert_add", "alert_remove", "alert_rearm",
            "monitor_set", "monitor_snapshot"
        )
    }
}
