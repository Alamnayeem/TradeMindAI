package com.trademind.ai.settings

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Local-only settings (SharedPreferences in the app's private storage, backups disabled).
 * The optional Gemini API key is the user's own key; it is never sent anywhere except to
 * Google's Gemini endpoint and is never returned to the dashboard (only "is set").
 */
class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    val buttonSize: String
        get() = normalizeSize(prefs.getString(KEY_SIZE, null))

    val buttonOpacity: Int
        get() = normalizeOpacity(prefs.getInt(KEY_OPACITY, DEFAULT_OPACITY))

    val defaultPosition: String
        get() = normalizePosition(prefs.getString(KEY_POSITION, null))

    /** Only the dark theme exists. */
    val theme: String
        get() = THEME_DARK

    val geminiKey: String
        get() = prefs.getString(KEY_GEMINI_KEY, "") ?: ""

    val hasGeminiKey: Boolean
        get() = geminiKey.isNotBlank()

    val geminiModel: String
        get() = normalizeModel(prefs.getString(KEY_GEMINI_MODEL, null))

    val aiMode: String
        get() = normalizeAiMode(prefs.getString(KEY_AI_MODE, null))

    /** Screenshots go to Gemini only when the user switched this on. Default: off. */
    val uploadScreenshots: Boolean
        get() = prefs.getBoolean(KEY_UPLOAD, false)

    val notifySignalChange: Boolean
        get() = prefs.getBoolean(KEY_NOTIFY_SIGNAL, true)

    var monitorEnabled: Boolean
        get() = prefs.getBoolean(KEY_MONITOR, false)
        set(value) {
            prefs.edit().putBoolean(KEY_MONITOR, value).apply()
        }

    /** True when the user chose "auto" and saved a key. */
    fun geminiEnabled(): Boolean = aiMode == AI_AUTO && hasGeminiKey

    fun buttonSizeDp(): Int = sizeToDp(buttonSize)

    /** Applies only the known keys of [json], after validating each value. */
    fun update(json: JSONObject) {
        val editor = prefs.edit()
        if (json.has("buttonSize")) {
            editor.putString(KEY_SIZE, normalizeSize(json.optString("buttonSize")))
        }
        if (json.has("buttonOpacity")) {
            editor.putInt(KEY_OPACITY, normalizeOpacity(json.optInt("buttonOpacity", DEFAULT_OPACITY)))
        }
        if (json.has("defaultPosition")) {
            editor.putString(KEY_POSITION, normalizePosition(json.optString("defaultPosition")))
        }
        if (json.has("geminiKey")) {
            val key = normalizeKey(json.optString("geminiKey"))
            if (key != null) editor.putString(KEY_GEMINI_KEY, key)
        }
        if (json.has("geminiModel")) {
            editor.putString(KEY_GEMINI_MODEL, normalizeModel(json.optString("geminiModel")))
        }
        if (json.has("aiMode")) {
            editor.putString(KEY_AI_MODE, normalizeAiMode(json.optString("aiMode")))
        }
        if (json.has("uploadScreenshots")) {
            editor.putBoolean(KEY_UPLOAD, json.optBoolean("uploadScreenshots", false))
        }
        if (json.has("notifySignalChange")) {
            editor.putBoolean(KEY_NOTIFY_SIGNAL, json.optBoolean("notifySignalChange", true))
        }
        editor.apply()
    }

    /** Safe to send to the dashboard: never contains the API key itself. */
    fun toJson(): JSONObject = JSONObject()
        .put("buttonSize", buttonSize)
        .put("buttonOpacity", buttonOpacity)
        .put("defaultPosition", defaultPosition)
        .put("theme", theme)
        .put("geminiKeySet", hasGeminiKey)
        .put("geminiModel", geminiModel)
        .put("aiMode", aiMode)
        .put("uploadScreenshots", uploadScreenshots)
        .put("notifySignalChange", notifySignalChange)
        .put("monitorEnabled", monitorEnabled)

    companion object {
        private const val PREFS_NAME = "trademind_settings"
        private const val KEY_SIZE = "button_size"
        private const val KEY_OPACITY = "button_opacity"
        private const val KEY_POSITION = "default_position"
        private const val KEY_GEMINI_KEY = "gemini_key"
        private const val KEY_GEMINI_MODEL = "gemini_model"
        private const val KEY_AI_MODE = "ai_mode"
        private const val KEY_UPLOAD = "upload_screenshots"
        private const val KEY_NOTIFY_SIGNAL = "notify_signal_change"
        private const val KEY_MONITOR = "monitor_enabled"

        const val THEME_DARK = "dark"
        const val DEFAULT_SIZE = "medium"
        const val DEFAULT_POSITION = "middle_right"
        const val DEFAULT_OPACITY = 100
        const val MIN_OPACITY = 30
        const val MAX_OPACITY = 100

        const val AI_AUTO = "auto"
        const val AI_OFFLINE = "offline"

        /** Google renames Gemini models often; this default can be changed in Settings. */
        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"

        private val SIZES = setOf("small", "medium", "large")
        private val POSITIONS = setOf(
            "top_left", "top_right", "middle_left", "middle_right", "bottom_left", "bottom_right"
        )
        private val MODEL_REGEX = Regex("^[A-Za-z0-9._-]{3,60}$")
        private val KEY_REGEX = Regex("^[A-Za-z0-9_-]{0,200}$")

        fun normalizeSize(value: String?): String =
            if (value != null && value in SIZES) value else DEFAULT_SIZE

        fun normalizePosition(value: String?): String =
            if (value != null && value in POSITIONS) value else DEFAULT_POSITION

        fun normalizeOpacity(value: Int): Int = value.coerceIn(MIN_OPACITY, MAX_OPACITY)

        fun normalizeModel(value: String?): String {
            val v = value?.trim() ?: return DEFAULT_GEMINI_MODEL
            return if (MODEL_REGEX.matches(v)) v else DEFAULT_GEMINI_MODEL
        }

        fun normalizeAiMode(value: String?): String = if (value == AI_OFFLINE) AI_OFFLINE else AI_AUTO

        /** Returns the cleaned key ("" clears it) or null when the text is not a plausible key. */
        fun normalizeKey(value: String?): String? {
            val v = value?.trim() ?: return null
            return if (KEY_REGEX.matches(v)) v else null
        }

        fun sizeToDp(size: String): Int = when (size) {
            "small" -> 48
            "large" -> 72
            else -> 60
        }
    }
}
