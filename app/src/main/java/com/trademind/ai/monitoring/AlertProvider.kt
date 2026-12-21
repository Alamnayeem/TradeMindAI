package com.trademind.ai.monitoring

/** A user-facing alert message. [page] is the dashboard page opened when the notification is tapped. */
data class Alert(val title: String, val message: String, val page: String = "alerts")

/** Delivers an [Alert] to the user (a notification in the default implementation). */
interface AlertProvider {
    fun send(alert: Alert)
}
