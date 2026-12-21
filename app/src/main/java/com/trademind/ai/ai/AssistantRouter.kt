package com.trademind.ai.ai

import com.trademind.ai.analysis.MultiTimeframeEngine
import com.trademind.ai.core.Engine
import com.trademind.ai.core.friendlyMessage

/**
 * Chooses between the offline assistant and Gemini.
 * Commands, prices and top gainers are always answered offline (exact data, no AI needed).
 * Analysis style questions go to Gemini when a key is saved and the mode is "auto";
 * Gemini then receives the live Binance analysis as context. If Gemini fails, the offline
 * answer is used and the reason is shown.
 */
class AssistantRouter(private val engine: Engine) {

    fun ask(text: String): AssistantReply {
        val q = IntentParser.parse(text)
        val offline = engine.offline

        val deterministic = q.intent == Intents.HELP || q.intent == Intents.GAINERS ||
            q.intent == Intents.ALERT || q.intent == Intents.WATCH || q.intent == Intents.PRICE
        if (deterministic || !engine.settings.geminiEnabled()) {
            return AssistantReply(offline.respond(q), "offline")
        }

        val symbol = offline.resolveSymbol(q)
        val context = if (symbol != null) engine.mtf.run(symbol, MultiTimeframeEngine.DEFAULT_INTERVALS).summary() else ""
        val prompt = if (context.isEmpty()) {
            text
        } else {
            "User question: $text\n\nLive Binance data and indicator analysis computed on the phone:\n$context"
        }
        return try {
            AssistantReply(engine.gemini.askWith(GeminiProvider.DEFAULT_SYSTEM, prompt, null), "gemini")
        } catch (e: Exception) {
            val fallback = if (context.isNotEmpty()) context else offline.respond(q)
            AssistantReply(fallback + "\n\n(Gemini unavailable: " + friendlyMessage(e) + ")", "offline")
        }
    }
}
