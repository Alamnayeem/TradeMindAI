package com.trademind.ai.ai

import java.util.Locale

object Intents {
    const val HELP = "help"
    const val GAINERS = "gainers"
    const val PRICE = "price"
    const val LEVELS = "levels"
    const val INDICATOR = "indicator"
    const val ALERT = "alert"
    const val WATCH = "watch"
    const val ANALYSIS = "analysis"
    const val UNKNOWN = "unknown"
}

/** What the user asked, extracted with plain rules (no network, no AI). */
data class ParsedQuery(
    val intent: String,
    val text: String,
    val candidates: List<String>,
    val interval: String?,
    val number: Double?,
    val direction: String?
)

object IntentParser {

    private val STOP = setOf(
        "THE", "A", "AN", "IS", "ARE", "WAS", "WHAT", "WHATS", "HOW", "ABOUT", "NOW", "TODAY", "ON", "FOR", "OF",
        "TO", "IN", "AT", "ME", "MY", "TELL", "SHOW", "GIVE", "PLEASE", "PRICE", "TREND", "ANALYSIS", "ANALYZE",
        "ANALYSE", "SIGNAL", "SIGNALS", "BUY", "SELL", "LONG", "SHORT", "SUPPORT", "RESISTANCE", "LEVEL", "LEVELS",
        "RSI", "MACD", "EMA", "ATR", "ALERT", "NOTIFY", "ALARM", "ABOVE", "BELOW", "OVER", "UNDER", "WATCH",
        "WATCHLIST", "TRACK", "MONITOR", "ADD", "REMOVE", "TOP", "GAINERS", "GAINER", "HELP", "AND", "OR", "IT",
        "THIS", "THAT", "SHOULD", "I", "YOU", "CAN", "DO", "DOES", "KEMON", "KI", "KOTO", "DAM", "HOBE", "ACHE",
        "CHART", "MARKET", "COIN", "USDT", "WHEN", "IF", "CROSSES", "CROSS", "BREAKS", "DROPS", "FALLS", "CHANGE",
        "FLIP", "WITH", "FROM", "NEXT", "GOOD", "BAD", "WILL", "GO", "UP", "DOWN", "BULLISH", "BEARISH", "OUTLOOK",
        "SETUP", "ENTRY", "MIN", "MINUTE", "MINUTES", "HOUR", "HOURS", "HOURLY", "DAILY", "WEEKLY", "DAY", "WEEK",
        "TIMEFRAME", "TF", "ME", "COMMANDS", "COMMAND", "MOVERS", "PUMP", "WORTH", "COST", "CURRENT"
    )

    private val INTERVAL_PATTERNS: List<Pair<Regex, (MatchResult) -> String>> = listOf(
        Regex("(?<![a-z0-9])(1|3|5|15|30)\\s?m(?:in(?:ute)?s?)?(?![a-z0-9])") to { m -> m.groupValues[1] + "m" },
        Regex("(?<![a-z0-9])(1|2|4|6|8|12)\\s?h(?:(?:ou)?rs?)?(?![a-z0-9])") to { m -> m.groupValues[1] + "h" },
        Regex("(?<![a-z0-9])hourly(?![a-z0-9])") to { _ -> "1h" },
        Regex("(?<![a-z0-9])(?:1\\s?d(?:ay)?|daily)(?![a-z0-9])") to { _ -> "1d" },
        Regex("(?<![a-z0-9])(?:1\\s?w(?:eek)?|weekly)(?![a-z0-9])") to { _ -> "1w" }
    )

    private val TOKEN = Regex("[A-Za-z][A-Za-z0-9]{1,11}|[0-9]+[A-Za-z][A-Za-z0-9]*")
    private val INTERVAL_TOKEN = Regex("^\\d+[MHDW]$")
    private val NUMBER = Regex("(?<![A-Za-z0-9])(\\d+(?:\\.\\d+)?)(?![A-Za-z0-9])")

    /** Returns a Binance interval such as "15m" or "4h" found in the text, or null. */
    fun parseInterval(text: String): String? {
        val lower = text.lowercase(Locale.US)
        for ((regex, map) in INTERVAL_PATTERNS) {
            val m = regex.find(lower)
            if (m != null) return map(m)
        }
        return null
    }

    private fun removeIntervals(lower: String): String {
        var s = lower
        for ((regex, _) in INTERVAL_PATTERNS) s = regex.replace(s, " ")
        return s
    }

    fun parse(raw: String): ParsedQuery {
        val text = raw.trim()
        val lower = text.lowercase(Locale.US)
        val interval = parseInterval(lower)
        val direction = when {
            Regex("\\b(above|over|cross(es)? up|breaks? out|rises? to)\\b").containsMatchIn(lower) -> "above"
            Regex("\\b(below|under|drops?|falls?)\\b").containsMatchIn(lower) -> "below"
            else -> null
        }
        val number = NUMBER.find(removeIntervals(lower))?.groupValues?.get(1)?.toDoubleOrNull()

        val candidates = ArrayList<String>()
        for (m in TOKEN.findAll(text)) {
            val t = m.value.uppercase(Locale.US)
            if (t in STOP || INTERVAL_TOKEN.matches(t)) continue
            if (t !in candidates) candidates.add(t)
        }

        val alertWord = Regex("\\b(alert|notify|alarm)\\b").containsMatchIn(lower)
        val intent = when {
            Regex("\\b(help|commands?|what can you do)\\b").containsMatchIn(lower) -> Intents.HELP
            alertWord && (number != null || Regex("signal|flip|change").containsMatchIn(lower)) -> Intents.ALERT
            Regex("\\b(watch|watchlist|track|monitor)\\b").containsMatchIn(lower) && candidates.isNotEmpty() -> Intents.WATCH
            Regex("gainers?|top movers?|\\bpump").containsMatchIn(lower) -> Intents.GAINERS
            Regex("\\b(price|dam|koto|worth|cost)\\b").containsMatchIn(lower) -> Intents.PRICE
            Regex("support|resistance|\\blevels?\\b").containsMatchIn(lower) -> Intents.LEVELS
            Regex("\\b(rsi|macd|ema|atr|indicators?)\\b").containsMatchIn(lower) -> Intents.INDICATOR
            Regex("analy|trend|signal|\\b(buy|sell|long|short)\\b|bullish|bearish|chart|kemon|outlook|forecast|setup|entry")
                .containsMatchIn(lower) -> Intents.ANALYSIS
            else -> Intents.UNKNOWN
        }
        return ParsedQuery(intent, lower, candidates, interval, number, direction)
    }
}
