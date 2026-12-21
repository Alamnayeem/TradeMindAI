package com.trademind.ai.screen

import com.trademind.ai.ai.IntentParser
import java.util.Locale

/** What could be read from the text of a chart screenshot. */
data class DetectedChart(val baseCandidates: List<String>, val interval: String?)

/** Finds the trading pair and timeframe in OCR text such as "BTC/USDT 15m" or "BINANCE:ETHUSDT". */
object ChartTextParser {

    private val PAIR = Regex("([A-Z0-9]{2,12})\\s?[/\\-]?\\s?USDT")

    fun parse(text: String): DetectedChart {
        val upper = text.uppercase(Locale.US)
        val counts = LinkedHashMap<String, Int>()
        for (m in PAIR.findAll(upper)) {
            val base = m.groupValues[1]
            if (base == "USDT") continue
            counts[base] = (counts[base] ?: 0) + 1
        }
        // Most frequent first; ties keep the order of appearance (sortedByDescending is stable).
        val ordered = counts.entries.sortedByDescending { it.value }.map { it.key }
        return DetectedChart(ordered, IntentParser.parseInterval(text))
    }
}
