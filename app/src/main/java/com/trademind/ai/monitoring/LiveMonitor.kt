package com.trademind.ai.monitoring

import com.trademind.ai.analysis.AnalysisResult
import com.trademind.ai.analysis.formatPrice
import com.trademind.ai.core.Engine
import com.trademind.ai.core.friendlyMessage
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

/**
 * Polls Binance public data while it runs: prices every few seconds (and checks price alerts),
 * full analysis of every watched coin once a minute (and checks RSI / signal-change alerts).
 * It is hosted by FloatingAssistantService, so the persistent notification is always visible.
 */
class LiveMonitor(
    private val engine: Engine,
    private val alertProvider: AlertProvider
) : MonitoringEngine {

    @Volatile
    override var isRunning: Boolean = false
        private set

    private var executor: ScheduledExecutorService? = null

    private val latest = ConcurrentHashMap<String, AnalysisResult>()
    private val confirmedBias = ConcurrentHashMap<String, String>()
    private val pendingBias = ConcurrentHashMap<String, String>()
    private val prices = ConcurrentHashMap<String, Double>()

    @Volatile
    private var lastUpdate: Long = 0L

    @Volatile
    private var lastError: String? = null

    @Synchronized
    override fun start() {
        if (isRunning) return
        isRunning = true
        val ex = Executors.newScheduledThreadPool(2)
        executor = ex
        ex.scheduleWithFixedDelay({ safely { priceTick() } }, 0, PRICE_SECONDS, TimeUnit.SECONDS)
        ex.scheduleWithFixedDelay({ safely { analysisTick() } }, 2, ANALYSIS_SECONDS, TimeUnit.SECONDS)
        publish()
    }

    @Synchronized
    override fun stop() {
        if (!isRunning) return
        isRunning = false
        executor?.shutdownNow()
        executor = null
        publish()
    }

    /** Pushes the current state to the dashboard (e.g. after the watchlist changed). */
    fun refreshSnapshot() {
        publish()
    }

    // ------------------------------------------------------------------ ticks

    private fun safely(block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            lastError = friendlyMessage(e)
            publish()
        }
    }

    private fun priceTick() {
        val watch = engine.watchlist.list()
        val rules = engine.alerts.list().filter { it.active && AlertTypes.isPrice(it.type) }
        val symbols = (watch.map { it.symbol } + rules.map { it.symbol }).distinct()
        if (symbols.isEmpty()) {
            publish()
            return
        }
        val got = engine.market.getPrices(symbols)
        prices.putAll(got)
        lastError = null
        lastUpdate = System.currentTimeMillis()
        for (rule in rules) {
            val p = got[rule.symbol] ?: continue
            val hit = if (rule.type == AlertTypes.PRICE_ABOVE) p >= rule.value else p <= rule.value
            if (hit) trigger(rule, rule.describe() + " (now " + formatPrice(p) + ")", true)
        }
        publish()
    }

    private fun analysisTick() {
        val watch = engine.watchlist.list()
        val rules = engine.alerts.list().filter { it.active && (AlertTypes.isRsi(it.type) || it.type == AlertTypes.SIGNAL_FLIP) }
        val keys = LinkedHashSet<Pair<String, String>>()
        for (w in watch) keys.add(w.symbol to w.interval)
        for (r in rules) keys.add(r.symbol to r.interval)

        for ((symbol, interval) in keys) {
            val result = try {
                engine.analyzer.analyze(symbol, interval, engine.market.getCandles(symbol, interval, 250))
            } catch (e: Exception) {
                lastError = friendlyMessage(e)
                continue
            }
            val key = "$symbol|$interval"
            latest[key] = result
            val watched = watch.any { it.symbol == symbol && it.interval == interval }
            val matching = rules.filter { it.symbol == symbol && it.interval == interval }
            handleBias(key, symbol, interval, result, watched, matching)
            for (rule in matching.filter { AlertTypes.isRsi(it.type) }) {
                val rsi = result.rsi ?: continue
                val hit = if (rule.type == AlertTypes.RSI_ABOVE) rsi >= rule.value else rsi <= rule.value
                if (hit) trigger(rule, rule.describe() + " (now " + String.format(java.util.Locale.US, "%.1f", rsi) + ")", true)
            }
        }
        lastUpdate = System.currentTimeMillis()
        publish()
    }

    /** A bias change must be seen on two checks in a row before it counts (avoids flicker). */
    private fun handleBias(
        key: String, symbol: String, interval: String, result: AnalysisResult,
        watched: Boolean, rules: List<AlertRule>
    ) {
        val confirmed = confirmedBias[key]
        if (confirmed == null) {
            confirmedBias[key] = result.bias
            return
        }
        if (result.bias == confirmed) {
            pendingBias.remove(key)
            return
        }
        if (pendingBias[key] != result.bias) {
            pendingBias[key] = result.bias
            return
        }
        confirmedBias[key] = result.bias
        pendingBias.remove(key)
        val message = "$symbol $interval signal changed: $confirmed -> ${result.bias} (score ${result.score})"
        if (watched && engine.settings.notifySignalChange) {
            alertProvider.send(Alert("Signal change", message, "monitor"))
        }
        for (rule in rules.filter { it.type == AlertTypes.SIGNAL_FLIP }) trigger(rule, message, false)
    }

    private fun trigger(rule: AlertRule, message: String, deactivate: Boolean) {
        alertProvider.send(Alert("TradeMind alert", message))
        engine.alerts.update(
            rule.copy(
                active = if (deactivate) false else rule.active,
                triggeredAt = System.currentTimeMillis(),
                lastMessage = message
            )
        )
    }

    // ------------------------------------------------------------------ snapshot

    private fun publish() {
        val items = JSONArray()
        for (w in engine.watchlist.list()) {
            val o = JSONObject()
            o.put("symbol", w.symbol)
            o.put("interval", w.interval)
            prices[w.symbol]?.let {
                o.put("price", it)
                o.put("priceText", formatPrice(it))
            }
            latest["${w.symbol}|${w.interval}"]?.let {
                o.put("bias", it.bias)
                o.put("score", it.score)
                o.put("rsi", it.rsi ?: JSONObject.NULL)
            }
            items.put(o)
        }
        val activeAlerts = engine.alerts.list().count { it.active }
        val snapshot = JSONObject()
        snapshot.put("running", isRunning)
        snapshot.put("items", items)
        snapshot.put("updatedAt", lastUpdate)
        snapshot.put("error", lastError ?: JSONObject.NULL)
        snapshot.put("activeAlerts", activeAlerts)
        MonitorHub.publish(snapshot)
    }

    companion object {
        private const val PRICE_SECONDS = 5L
        private const val ANALYSIS_SECONDS = 60L
    }
}
