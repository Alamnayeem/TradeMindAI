package com.trademind.ai.monitoring

import com.trademind.ai.analysis.formatPrice
import org.json.JSONObject
import java.util.Locale

object AlertTypes {
    const val PRICE_ABOVE = "price_above"
    const val PRICE_BELOW = "price_below"
    const val RSI_ABOVE = "rsi_above"
    const val RSI_BELOW = "rsi_below"
    const val SIGNAL_FLIP = "signal_flip"

    val ALL: List<String> = listOf(PRICE_ABOVE, PRICE_BELOW, RSI_ABOVE, RSI_BELOW, SIGNAL_FLIP)

    fun isPrice(type: String): Boolean = type == PRICE_ABOVE || type == PRICE_BELOW
    fun isRsi(type: String): Boolean = type == RSI_ABOVE || type == RSI_BELOW
}

/** A user-created alert rule. Price and RSI rules fire once; signal-change rules keep watching. */
data class AlertRule(
    val id: String,
    val symbol: String,
    val type: String,
    val value: Double,
    val interval: String,
    val active: Boolean,
    val triggeredAt: Long,
    val lastMessage: String
) {
    fun describe(): String = when (type) {
        AlertTypes.PRICE_ABOVE -> "$symbol price above ${formatPrice(value)}"
        AlertTypes.PRICE_BELOW -> "$symbol price below ${formatPrice(value)}"
        AlertTypes.RSI_ABOVE -> "$symbol RSI($interval) above " + String.format(Locale.US, "%.0f", value)
        AlertTypes.RSI_BELOW -> "$symbol RSI($interval) below " + String.format(Locale.US, "%.0f", value)
        else -> "$symbol signal change ($interval)"
    }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("symbol", symbol)
        .put("type", type)
        .put("value", value)
        .put("interval", interval)
        .put("active", active)
        .put("triggeredAt", triggeredAt)
        .put("lastMessage", lastMessage)
        .put("text", describe())

    companion object {
        fun fromJson(o: JSONObject): AlertRule = AlertRule(
            id = o.getString("id"),
            symbol = o.getString("symbol"),
            type = o.getString("type"),
            value = o.optDouble("value", 0.0),
            interval = o.optString("interval", "15m"),
            active = o.optBoolean("active", true),
            triggeredAt = o.optLong("triggeredAt", 0L),
            lastMessage = o.optString("lastMessage", "")
        )
    }
}
