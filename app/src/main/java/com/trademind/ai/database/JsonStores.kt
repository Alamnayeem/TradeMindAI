package com.trademind.ai.database

import android.content.Context
import android.content.SharedPreferences
import com.trademind.ai.monitoring.AlertRule
import org.json.JSONArray
import org.json.JSONObject

private const val DATA_PREFS = "trademind_data"

private fun prefsOf(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(DATA_PREFS, Context.MODE_PRIVATE)

private fun readArray(prefs: SharedPreferences, key: String): JSONArray =
    try {
        JSONArray(prefs.getString(key, "[]") ?: "[]")
    } catch (e: Exception) {
        JSONArray()
    }

/** A coin the Live Monitor watches, with the timeframe used for its signal. */
data class WatchItem(val symbol: String, val interval: String) {
    fun toJson(): JSONObject = JSONObject().put("symbol", symbol).put("interval", interval)
}

/** Watchlist stored as JSON in private app storage. */
class WatchlistRepository(context: Context) {
    private val prefs = prefsOf(context)

    @Synchronized
    fun list(): List<WatchItem> {
        val arr = readArray(prefs, KEY)
        val out = ArrayList<WatchItem>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            out.add(WatchItem(o.optString("symbol"), o.optString("interval", "15m")))
        }
        return out
    }

    /** Returns false when the item already exists. Throws when the list is full. */
    @Synchronized
    fun add(item: WatchItem): Boolean {
        val current = list()
        if (current.any { it == item }) return false
        check(current.size < MAX_ITEMS) { "Watchlist is full ($MAX_ITEMS coins). Remove one first." }
        save(current + item)
        return true
    }

    @Synchronized
    fun remove(symbol: String, interval: String) {
        save(list().filterNot { it.symbol == symbol && it.interval == interval })
    }

    private fun save(items: List<WatchItem>) {
        val arr = JSONArray()
        for (i in items) arr.put(i.toJson())
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val KEY = "watchlist"
        const val MAX_ITEMS = 10
    }
}

/** Alert rules stored as JSON in private app storage. */
class AlertRepository(context: Context) {
    private val prefs = prefsOf(context)

    @Synchronized
    fun list(): List<AlertRule> {
        val arr = readArray(prefs, KEY)
        val out = ArrayList<AlertRule>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            try {
                out.add(AlertRule.fromJson(o))
            } catch (e: Exception) {
                // Skip a damaged entry instead of losing the whole list.
            }
        }
        return out
    }

    @Synchronized
    fun add(rule: AlertRule) {
        val current = list()
        check(current.size < MAX_ITEMS) { "Too many alerts ($MAX_ITEMS). Delete one first." }
        save(current + rule)
    }

    @Synchronized
    fun update(rule: AlertRule) {
        save(list().map { if (it.id == rule.id) rule else it })
    }

    @Synchronized
    fun get(id: String): AlertRule? = list().firstOrNull { it.id == id }

    @Synchronized
    fun remove(id: String) {
        save(list().filterNot { it.id == id })
    }

    private fun save(rules: List<AlertRule>) {
        val arr = JSONArray()
        for (r in rules) arr.put(r.toJson())
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val KEY = "alerts"
        const val MAX_ITEMS = 20
    }
}

/** Keeps the last 20 analyses so the Market page can show "Recent". */
class AnalysisHistory(context: Context) : AnalysisHistoryStore {
    private val prefs = prefsOf(context)

    @Synchronized
    override fun save(entry: HistoryEntry) {
        val o = JSONObject()
            .put("symbol", entry.symbol)
            .put("interval", entry.interval)
            .put("bias", entry.bias)
            .put("summary", entry.summary.take(2000))
            .put("time", entry.createdAtMs)
        val arr = JSONArray()
        arr.put(o)
        val old = readArray(prefs, KEY)
        var i = 0
        while (i < old.length() && arr.length() < MAX_ITEMS) {
            arr.put(old.get(i))
            i++
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    @Synchronized
    override fun recent(limit: Int): List<HistoryEntry> {
        val arr = readArray(prefs, KEY)
        val out = ArrayList<HistoryEntry>()
        var i = 0
        while (i < arr.length() && out.size < limit) {
            val o = arr.optJSONObject(i)
            if (o != null) {
                out.add(
                    HistoryEntry(
                        o.optString("symbol"), o.optString("interval"), o.optString("bias"),
                        o.optString("summary"), o.optLong("time")
                    )
                )
            }
            i++
        }
        return out
    }

    companion object {
        private const val KEY = "history"
        const val MAX_ITEMS = 20
    }
}
