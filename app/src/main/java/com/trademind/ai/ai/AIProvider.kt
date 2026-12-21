package com.trademind.ai.ai

/** Answers a user question. Implementations: [OfflineAssistant] (no network AI) and [GeminiProvider]. */
interface AIProvider {
    val name: String

    /** Blocking call; run it off the main thread. */
    fun ask(prompt: String): String
}

/** A reply shown in the chat. [source] is "offline" or "gemini". */
data class AssistantReply(val text: String, val source: String)
