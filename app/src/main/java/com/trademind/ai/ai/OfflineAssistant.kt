package com.trademind.ai.ai

import com.trademind.ai.analysis.AnalysisResult
import com.trademind.ai.analysis.MultiTimeframeEngine
import com.trademind.ai.analysis.formatPrice
import com.trademind.ai.core.Engine
import com.trademind.ai.database.HistoryEntry
import com.trademind.ai.database.WatchItem
import com.trademind.ai.market.MarketDataException
import com.trademind.ai.market.Symbols
import com.trademind.ai.monitoring.AlertFactory
import com.trademind.ai.monitoring.AlertTypes
import java.util.Locale

/**
 * Answers without any AI service: it understands a set of question types (price, analysis,
 * levels, indicators, top gainers, "alert BTC above 70000", "watch ETH") and builds the reply
 * from live Binance data and the on-device analyzer.
 */
class OfflineAssistant(private val engine: Engine) : AIProvider {

    override val name: String = "offline"

    override fun ask(prompt: String): String = respond(IntentParser.parse(prompt))

    /** First candidate word that is a real Binance USDT pair. Network errors are passed on. */
    fun resolveSymbol(q: ParsedQuery): String? {
        for (c in q.candidates.take(4)) {
            val pair = Symbols.toPair(c) ?: continue
            try {
                engine.market.getPrice(pair)
                return pair
            } catch (e: MarketDataException) {
                if (e.httpCode != 400) throw e
            }
        }
        return null
    }

    fun respond(q: ParsedQuery): String {
        when (q.intent) {
            Intents.HELP -> return HELP_TEXT
            Intents.GAINERS -> return gainers()
            Intents.ALERT -> return createAlert(q)
            Intents.WATCH -> return addWatch(q)
        }
        val symbol = resolveSymbol(q)
            ?: return "Which coin? Try for example:\n- BTC analysis\n- ETH price\n- SOL support and resistance\n- top gainers"
        return when (q.intent) {
            Intents.PRICE -> price(symbol)
            Intents.INDICATOR -> indicators(symbol, q.interval ?: "1h")
            Intents.LEVELS -> levels(symbol, q.interval ?: "1h")
            else -> analysis(symbol, q.interval)
        }
    }

    // ------------------------------------------------------------------ answers

    private fun price(symbol: String): String {
        val t = engine.market.getTicker24h(symbol)
        return symbol + " " + formatPrice(t.price) + "\n24h change " + signed(t.changePercent) + "%" +
            "\n24h high " + formatPrice(t.high) + "  |  low " + formatPrice(t.low) +
            "\n24h volume " + millions(t.quoteVolume) + " USDT"
    }

    private fun gainers(): String {
        val list = engine.market.getTopGainers(5, 10_000_000.0)
        if (list.isEmpty()) return "No coins matched (24h volume above 10M USDT)."
        val sb = StringBuilder("Top 24h gainers on Binance spot (volume above 10M USDT):\n")
        for ((i, t) in list.withIndex()) {
            sb.append(i + 1).append(". ").append(t.symbol).append("  ").append(signed(t.changePercent)).append("%  ")
                .append(formatPrice(t.price)).append('\n')
        }
        sb.append("Fast risers are risky. Check the analysis before acting.")
        return sb.toString()
    }

    private fun analysis(symbol: String, interval: String?): String {
        if (interval != null) {
            val r = analyze(symbol, interval)
            return r.summary() + "\nInformation only, not financial advice."
        }
        val mtf = engine.mtf.run(symbol, MultiTimeframeEngine.DEFAULT_INTERVALS)
        val ref = mtf.result("1h") ?: mtf.results.first()
        engine.history.save(HistoryEntry(symbol, "multi", mtf.bias, mtf.summary(), System.currentTimeMillis()))
        return mtf.summary() + "\n\nAsk for a single timeframe, e.g. \"" + Symbols.base(symbol) + " 15m analysis\" (" + ref.interval + " shown above)."
    }

    private fun indicators(symbol: String, interval: String): String {
        val r = analyze(symbol, interval)
        val sb = StringBuilder(symbol + " indicators (" + interval + ")\n")
        sb.append("Price ").append(formatPrice(r.price)).append('\n')
        r.rsi?.let { sb.append("RSI(14) ").append(one(it)).append(rsiNote(it)).append('\n') }
        r.macdHistogram?.let { sb.append("MACD histogram ").append(String.format(Locale.US, "%+.4f", it)).append(if (it >= 0) " (positive momentum)" else " (negative momentum)").append('\n') }
        r.ema20?.let { sb.append("EMA20 ").append(formatPrice(it)).append('\n') }
        r.ema50?.let { sb.append("EMA50 ").append(formatPrice(it)).append('\n') }
        r.ema200?.let { sb.append("EMA200 ").append(formatPrice(it)).append('\n') }
        r.atr?.let { sb.append("ATR(14) ").append(formatPrice(it)).append('\n') }
        sb.append("Bias: ").append(r.bias).append(" (score ").append(r.score).append(")")
        return sb.toString()
    }

    private fun levels(symbol: String, interval: String): String {
        val r = analyze(symbol, interval)
        val sb = StringBuilder(symbol + " levels (" + interval + ")\n")
        sb.append("Price ").append(formatPrice(r.price)).append('\n')
        sb.append("Resistance: ").append(if (r.resistances.isEmpty()) "none found" else r.resistances.joinToString(" / ") { formatPrice(it) }).append('\n')
        sb.append("Support: ").append(if (r.supports.isEmpty()) "none found" else r.supports.joinToString(" / ") { formatPrice(it) })
        if (r.invalidation != null && r.targets.isNotEmpty()) {
            sb.append("\nATR reference levels (").append(r.bias).append("): invalidation ").append(formatPrice(r.invalidation))
                .append(", targets ").append(r.targets.joinToString(" / ") { formatPrice(it) })
        }
        return sb.toString()
    }

    private fun createAlert(q: ParsedQuery): String {
        val symbol = resolveSymbol(q) ?: return "Which coin is the alert for? Example: alert BTC above 70000"
        val type: String
        var value: Double? = q.number
        if (q.text.contains("rsi")) {
            type = if (q.direction == "below") AlertTypes.RSI_BELOW else AlertTypes.RSI_ABOVE
        } else if (q.number == null) {
            type = AlertTypes.SIGNAL_FLIP
            value = null
        } else {
            type = if (q.direction == "below") AlertTypes.PRICE_BELOW else AlertTypes.PRICE_ABOVE
            if (q.direction == null) return "Say above or below, for example: alert " + Symbols.base(symbol) + " above " + q.number.toLong()
        }
        val rule = AlertFactory.create(engine, symbol, type, value, q.interval)
        engine.alerts.add(rule)
        val note = if (engine.settings.monitorEnabled) "" else "\nTurn on Live Monitor (Monitor tab) so alerts are checked."
        return "Alert created: " + rule.describe() + note
    }

    private fun addWatch(q: ParsedQuery): String {
        val symbol = resolveSymbol(q) ?: return "Which coin should I watch? Example: watch ETH"
        val interval = q.interval ?: "15m"
        val added = engine.watchlist.add(WatchItem(symbol, interval))
        val note = if (engine.settings.monitorEnabled) "" else "\nTurn on Live Monitor (Monitor tab) to see live updates."
        return (if (added) "Added $symbol ($interval) to the watchlist." else "$symbol ($interval) is already on the watchlist.") + note
    }

    // ------------------------------------------------------------------ helpers

    private fun analyze(symbol: String, interval: String): AnalysisResult =
        engine.analyzer.analyze(symbol, interval, engine.market.getCandles(symbol, interval, 250))

    private fun rsiNote(v: Double): String = when {
        v >= 70 -> " (overbought)"
        v <= 30 -> " (oversold)"
        else -> " (normal range)"
    }

    private fun one(v: Double): String = String.format(Locale.US, "%.1f", v)
    private fun signed(v: Double): String = String.format(Locale.US, "%+.2f", v)
    private fun millions(v: Double): String = String.format(Locale.US, "%.1fM", v / 1_000_000.0)

    companion object {
        const val HELP_TEXT = "I can answer with live Binance data, even without an AI key:\n" +
            "- BTC analysis (multi-timeframe)\n" +
            "- ETH 15m analysis\n" +
            "- SOL price\n" +
            "- BTC support and resistance\n" +
            "- BTC RSI / MACD / EMA\n" +
            "- top gainers\n" +
            "- alert BTC above 70000\n" +
            "- alert ETH RSI below 30 on 1h\n" +
            "- watch SOL\n" +
            "With a Gemini key (Settings) I can also explain things in more detail."
    }
}
