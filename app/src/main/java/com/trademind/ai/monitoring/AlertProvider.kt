package com.trademind.ai.monitoring

/** A user-facing alert. */
data class Alert(val title: String, val message: String)

/** Extension point (not implemented in Phase 1): delivers an [Alert] to the user (notification, overlay, ...). */
interface AlertProvider {
    fun send(alert: Alert)
}
