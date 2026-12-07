package com.breens.whatsappstatussaver.core.analytics

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics

class FirebaseTracker(private val firebase: FirebaseAnalytics) : AnalyticsTracker {

    override fun track(event: AnalyticsEvent) {
        firebase.logEvent(event.name, event.properties.toBundle())
    }

    override fun setSuperProperties(properties: Map<String, Any>) {
        // Firebase has no super properties; user properties are the closest match.
        properties.forEach { (key, value) -> firebase.setUserProperty(key, value.toString()) }
    }

    override fun setEnabled(enabled: Boolean) {
        firebase.setAnalyticsCollectionEnabled(enabled)
    }

    private fun Map<String, Any>.toBundle() = Bundle().apply {
        forEach { (key, value) ->
            when (value) {
                is Int -> putLong(key, value.toLong())
                is Long -> putLong(key, value)
                is Float -> putDouble(key, value.toDouble())
                is Double -> putDouble(key, value)
                // Firebase drops booleans; send them as strings so they show up in reports.
                else -> putString(key, value.toString())
            }
        }
    }
}
