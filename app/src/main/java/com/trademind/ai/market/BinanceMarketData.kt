package com.trademind.ai.market

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Binance spot public market data (no API key, no login). Tries the main host first and the
 * public market-data mirror second.
 */
class BinanceMarketData : MarketDataProvider {

    private val hosts = listOf("https://api.binance.com", "https://data-api.binance.vision")

    override fun getCandles(symbol: String, interval: String, limit: Int): List<Candle> {
        val pair = requirePair(symbol)
        require(Symbols.isInterval(interval)) { "Unsupported interval: $interval" }
        val body = fetch("/api/v3/klines?symbol=$pair&interval=$interval&limit=${limit.coerceIn(30, 1000)}")
        val rows = JSONArray(body)
        val out = ArrayList<Candle>(rows.length())
        for (i in 0 until rows.length()) {
            val r = rows.getJSONArray(i)
            out.add(
                Candle(
                    openTimeMs = r.getLong(0),
                    open = r.getString(1).toDouble(),
                    high = r.getString(2).toDouble(),
                    low = r.getString(3).toDouble(),
                    close = r.getString(4).toDouble(),
                    volume = r.getString(5).toDouble()
                )
            )
        }
        return out
    }

    override fun getPrice(symbol: String): Double {
        val pair = requirePair(symbol)
        return JSONObject(fetch("/api/v3/ticker/price?symbol=$pair")).getString("price").toDouble()
    }

    override fun getPrices(symbols: List<String>): Map<String, Double> {
        val pairs = symbols.mapNotNull { Symbols.toPair(it) }.distinct()
        if (pairs.isEmpty()) return emptyMap()
        return try {
            val encoded = URLEncoder.encode(JSONArray(pairs).toString(), "UTF-8")
            parsePrices(fetch("/api/v3/ticker/price?symbols=$encoded"))
        } catch (e: MarketDataException) {
            if (e.httpCode != 400) throw e
            // One invalid symbol breaks the batch call: fall back to one call per symbol.
            val out = HashMap<String, Double>()
            for (p in pairs) {
                try {
                    out[p] = getPrice(p)
                } catch (inner: MarketDataException) {
                    // Skip invalid symbols.
                }
            }
            out
        }
    }

    override fun getTicker24h(symbol: String): Ticker24h {
        val pair = requirePair(symbol)
        return parseTicker(JSONObject(fetch("/api/v3/ticker/24hr?symbol=$pair")))
    }

    override fun getTopGainers(limit: Int, minQuoteVolume: Double): List<Ticker24h> {
        val rows = JSONArray(fetch("/api/v3/ticker/24hr"))
        val list = ArrayList<Ticker24h>()
        for (i in 0 until rows.length()) {
            val o = rows.getJSONObject(i)
            val s = o.optString("symbol")
            if (!s.endsWith("USDT")) continue
            val t = parseTicker(o)
            if (t.quoteVolume >= minQuoteVolume) list.add(t)
        }
        return list.sortedByDescending { it.changePercent }.take(limit)
    }

    // ------------------------------------------------------------------ internals

    private fun requirePair(symbol: String): String =
        Symbols.toPair(symbol) ?: throw MarketDataException("\"$symbol\" is not a valid coin symbol")

    private fun parsePrices(body: String): Map<String, Double> {
        val rows = JSONArray(body)
        val out = HashMap<String, Double>()
        for (i in 0 until rows.length()) {
            val o = rows.getJSONObject(i)
            out[o.getString("symbol")] = o.getString("price").toDouble()
        }
        return out
    }

    private fun parseTicker(o: JSONObject): Ticker24h = Ticker24h(
        symbol = o.getString("symbol"),
        price = o.optString("lastPrice", "0").toDouble(),
        changePercent = o.optString("priceChangePercent", "0").toDouble(),
        high = o.optString("highPrice", "0").toDouble(),
        low = o.optString("lowPrice", "0").toDouble(),
        quoteVolume = o.optString("quoteVolume", "0").toDouble()
    )

    private fun fetch(path: String): String {
        var lastError: Exception? = null
        for (host in hosts) {
            try {
                return httpGet(host + path)
            } catch (e: MarketDataException) {
                // A real client error (bad symbol etc.) will not get better on another host.
                if (e.httpCode in 400..499 && e.httpCode != 403) throw e
                lastError = e
            } catch (e: IOException) {
                lastError = e
            }
        }
        throw lastError ?: MarketDataException("Binance is not reachable")
    }

    private fun httpGet(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 10000
        conn.requestMethod = "GET"
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("User-Agent", "TradeMindAI/2.0")
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw MarketDataException(errorMessage(text, code), code)
            return text
        } finally {
            conn.disconnect()
        }
    }

    private fun errorMessage(body: String, code: Int): String {
        val msg = try {
            JSONObject(body).optString("msg")
        } catch (e: Exception) {
            ""
        }
        return if (msg.isNotBlank()) "Binance: $msg" else "Binance returned HTTP $code"
    }
}
