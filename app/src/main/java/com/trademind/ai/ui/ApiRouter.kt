package com.trademind.ai.ui

import com.trademind.ai.core.Engine
import com.trademind.ai.core.friendlyMessage
import com.trademind.ai.database.HistoryEntry
import com.trademind.ai.database.WatchItem
import com.trademind.ai.market.Symbols
import com.trademind.ai.monitoring.AlertFactory
import com.trademind.ai.monitoring.MonitorHub
import com.trademind.ai.overlay.FloatingAssistantService
import com.trademind.ai.analysis.formatPrice
import org.json.JSONArray
import org.json.JSONObject

/**
 * Handles the dashboard's data requests (analysis, chat, watchlist, alerts, monitor).
 * Every request runs on the engine's background executor and answers through [reply].
 * Only the actions in [ACTIONS] exist; everything is validated before it is used.
 */
class ApiRouter(private val engine: Engine) {

    fun handles(action: String): Boolean = action in ACTIONS

    fun handle(action: String, payload: JSONObject, reply: (Boolean, JSONObject) -> Unit) {
        engine.executor.execute {
            try {
                reply(true, run(action, payload))
            } catch (e: Exception) {
                reply(false, JSONObject().put("error", friendlyMessage(e)))
            }
        }
    }

    private fun run(action: String, p: JSONObject): JSONObject = when (action) {
        "analyze" -> analyze(p)
        "mtf" -> mtf(p)
        "ask" -> ask(p)
        "top_gainers" -> topGainers()
        "history" -> history()
        "watch_list" -> watchList()
        "watch_add" -> watchAdd(p)
        "watch_remove" -> watchRemove(p)
        "alert_list" -> alertList()
        "alert_add" -> alertAdd(p)
        "alert_remove" -> alertRemove(p)
        "alert_rearm" -> alertRearm(p)
        "monitor_set" -> monitorSet(p)
        "monitor_snapshot" -> JSONObject(MonitorHub.snapshot)
        else -> throw IllegalArgumentException("Unknown request")
    }

    // ------------------------------------------------------------------ analysis

    private fun symbolOf(p: JSONObject): String =
        Symbols.toPair(p.optString("symbol")) ?: throw IllegalArgumentException("Enter a coin symbol like BTC")

    private fun intervalOf(p: JSONObject): String {
        val v = p.optString("interval", "15m")
        return if (Symbols.isInterval(v)) v else "15m"
    }

    private fun analyze(p: JSONObject): JSONObject {
        val symbol = symbolOf(p)
        val interval = intervalOf(p)
        val result = engine.analyzer.analyze(symbol, interval, engine.market.getCandles(symbol, interval, 250))
        engine.history.save(HistoryEntry(symbol, interval, result.bias, result.summary(), System.currentTimeMillis()))
        return result.toJson().put("summary", result.summary())
    }

    private fun mtf(p: JSONObject): JSONObject {
        val symbol = symbolOf(p)
        val result = engine.mtf.run(symbol)
        engine.history.save(HistoryEntry(symbol, "multi", result.bias, result.summary(), System.currentTimeMillis()))
        return result.toJson()
    }

    private fun ask(p: JSONObject): JSONObject {
        val text = p.optString("text").trim()
        require(text.isNotEmpty()) { "Type a question first" }
        require(text.length <= 500) { "Question is too long (max 500 characters)" }
        val reply = engine.assistant.ask(text)
        return JSONObject().put("text", reply.text).put("source", reply.source)
    }

    private fun topGainers(): JSONObject {
        val arr = JSONArray()
        for (t in engine.market.getTopGainers(10, 10_000_000.0)) {
            arr.put(
                JSONObject()
                    .put("symbol", t.symbol)
                    .put("changePercent", t.changePercent)
                    .put("priceText", formatPrice(t.price))
                    .put("quoteVolume", t.quoteVolume)
            )
        }
        return JSONObject().put("items", arr)
    }

    private fun history(): JSONObject {
        val arr = JSONArray()
        for (h in engine.history.recent(15)) {
            arr.put(
                JSONObject()
                    .put("symbol", h.symbol)
                    .put("interval", h.interval)
                    .put("bias", h.bias)
                    .put("summary", h.summary)
                    .put("time", h.createdAtMs)
            )
        }
        return JSONObject().put("items", arr)
    }

    // ------------------------------------------------------------------ watchlist

    private fun watchList(): JSONObject {
        val arr = JSONArray()
        for (w in engine.watchlist.list()) arr.put(w.toJson())
        return JSONObject().put("items", arr)
    }

    private fun watchAdd(p: JSONObject): JSONObject {
        val symbol = symbolOf(p)
        val interval = intervalOf(p)
        try {
            engine.market.getPrice(symbol)
        } catch (e: com.trademind.ai.market.MarketDataException) {
            if (e.httpCode == 400) throw IllegalArgumentException("$symbol was not found on Binance spot")
            throw e
        }
        engine.watchlist.add(WatchItem(symbol, interval))
        FloatingAssistantService.instance?.refreshMonitor()
        return watchList()
    }

    private fun watchRemove(p: JSONObject): JSONObject {
        engine.watchlist.remove(p.optString("symbol"), p.optString("interval"))
        FloatingAssistantService.instance?.refreshMonitor()
        return watchList()
    }

    // ------------------------------------------------------------------ alerts

    private fun alertList(): JSONObject {
        val arr = JSONArray()
        for (r in engine.alerts.list()) arr.put(r.toJson())
        return JSONObject()
            .put("items", arr)
            .put("monitorRunning", FloatingAssistantService.instance?.monitorRunning == true)
    }

    private fun alertAdd(p: JSONObject): JSONObject {
        val value = if (p.has("value") && !p.isNull("value")) p.optDouble("value", Double.NaN) else null
        val rule = AlertFactory.create(engine, p.optString("symbol"), p.optString("type"), value, p.optString("interval"))
        engine.alerts.add(rule)
        FloatingAssistantService.instance?.refreshMonitor()
        return alertList()
    }

    private fun alertRemove(p: JSONObject): JSONObject {
        engine.alerts.remove(p.optString("id"))
        FloatingAssistantService.instance?.refreshMonitor()
        return alertList()
    }

    private fun alertRearm(p: JSONObject): JSONObject {
        val rule = engine.alerts.get(p.optString("id")) ?: throw IllegalArgumentException("Alert not found")
        engine.alerts.update(rule.copy(active = true, triggeredAt = 0L, lastMessage = ""))
        FloatingAssistantService.instance?.refreshMonitor()
        return alertList()
    }

    // ------------------------------------------------------------------ monitor

    private fun monitorSet(p: JSONObject): JSONObject {
        val enabled = p.optBoolean("enabled", false)
        val service = FloatingAssistantService.instance
        if (enabled && service == null) {
            throw IllegalStateException("Start the floating assistant first (Home tab). The Live Monitor runs inside it.")
        }
        if (service != null) service.setMonitor(enabled) else engine.settings.monitorEnabled = false
        return JSONObject().put("running", service?.monitorRunning == true)
    }

    companion object {
        val ACTIONS = setOf(
            "analyze", "mtf", "ask", "top_gainers", "history",
            "watch_list", "watch_add", "watch_remove",
            "alert_list", "alert_add", "alert_remove", "alert_rearm",
            "monitor_set", "monitor_snapshot"
        )
    }
}
