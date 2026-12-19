package com.trademind.ai.settings

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Lightweight, local-only settings storage (SharedPreferences).
 * Nothing sensitive is stored here: only floating-button appearance options.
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

    /** Only the dark theme exists in Phase 1. */
    val theme: String
        get() = THEME_DARK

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
        editor.apply()
    }

    fun toJson(): JSONObject = JSONObject()
        .put("buttonSize", buttonSize)
        .put("buttonOpacity", buttonOpacity)
        .put("defaultPosition", defaultPosition)
        .put("theme", theme)

    companion object {
        private const val PREFS_NAME = "trademind_settings"
        private const val KEY_SIZE = "button_size"
        private const val KEY_OPACITY = "button_opacity"
        private const val KEY_POSITION = "default_position"

        const val THEME_DARK = "dark"
        const val DEFAULT_SIZE = "medium"
        const val DEFAULT_POSITION = "middle_right"
        const val DEFAULT_OPACITY = 100
        const val MIN_OPACITY = 30
        const val MAX_OPACITY = 100

        private val SIZES = setOf("small", "medium", "large")
        private val POSITIONS = setOf(
            "top_left", "top_right", "middle_left", "middle_right", "bottom_left", "bottom_right"
        )

        fun normalizeSize(value: String?): String =
            if (value != null && value in SIZES) value else DEFAULT_SIZE

        fun normalizePosition(value: String?): String =
            if (value != null && value in POSITIONS) value else DEFAULT_POSITION

        fun normalizeOpacity(value: Int): Int = value.coerceIn(MIN_OPACITY, MAX_OPACITY)

        fun sizeToDp(size: String): Int = when (size) {
            "small" -> 48
            "large" -> 72
            else -> 60
        }
    }
}
