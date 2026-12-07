package com.breens.whatsappstatussaver.core.analytics

interface AnalyticsTracker {
    fun track(event: AnalyticsEvent)

    fun setSuperProperties(properties: Map<String, Any>)

    /** Turns collection on or off (the user's "Share anonymous usage data" setting). */
    fun setEnabled(enabled: Boolean)
}

/** Sends every call to all [trackers]; drops events while the user has opted out. */
class CompositeTracker(private val trackers: List<AnalyticsTracker>) : AnalyticsTracker {

    @Volatile
    private var enabled: Boolean? = null

    override fun track(event: AnalyticsEvent) {
        if (enabled == false) return
        trackers.forEach { it.track(event) }
    }

    override fun setSuperProperties(properties: Map<String, Any>) {
        trackers.forEach { it.setSuperProperties(properties) }
    }

    override fun setEnabled(enabled: Boolean) {
        if (this.enabled == enabled) return
        this.enabled = enabled
        trackers.forEach { it.setEnabled(enabled) }
    }
}
