package com.trademind.ai.core

import com.trademind.ai.ai.GeminiException
import com.trademind.ai.market.MarketDataException
import org.json.JSONException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/** Turns any exception into one short sentence that is safe and useful to show to the user. */
fun friendlyMessage(e: Throwable): String = when (e) {
    is UnknownHostException, is ConnectException -> "No internet connection (or Binance is blocked on this network)."
    is SocketTimeoutException -> "The server did not answer in time. Try again."
    is MarketDataException -> e.message ?: "Market data error"
    is GeminiException -> e.message ?: "Gemini error"
    is JSONException -> "Unexpected response from the server."
    is IllegalArgumentException -> e.message ?: "Invalid input"
    is IllegalStateException -> e.message ?: "Something went wrong"
    else -> e.message?.take(160) ?: e.javaClass.simpleName
}
