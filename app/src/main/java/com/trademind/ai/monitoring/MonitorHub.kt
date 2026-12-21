package com.trademind.ai.monitoring

import org.json.JSONObject

/** Latest Live Monitor snapshot plus an optional listener (the visible dashboard). */
object MonitorHub {
    @Volatile
    var snapshot: String = JSONObject().put("running", false).put("items", org.json.JSONArray()).toString()
        private set

    @Volatile
    var listener: ((String) -> Unit)? = null

    fun publish(json: JSONObject) {
        val text = json.toString()
        snapshot = text
        listener?.invoke(text)
    }
}
