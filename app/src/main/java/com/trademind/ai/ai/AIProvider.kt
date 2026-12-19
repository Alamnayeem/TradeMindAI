package com.trademind.ai.ai

/**
 * Extension point (not implemented in Phase 1): answers a user question.
 * Any future implementation must be opt-in and must say clearly which data leaves the device.
 */
interface AIProvider {
    /** Blocking call; run it off the main thread. */
    fun ask(prompt: String): String
}
