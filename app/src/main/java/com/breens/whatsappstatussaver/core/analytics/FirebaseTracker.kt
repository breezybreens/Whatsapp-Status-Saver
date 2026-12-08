package com.breens.whatsappstatussaver.core.analytics

import android.os.Bundle
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics

class FirebaseTracker(
    private val firebase: FirebaseAnalytics,
    private val crashlytics: FirebaseCrashlytics,
) : AnalyticsTracker {

    override fun track(event: AnalyticsEvent) {
        firebase.logEvent(event.name, event.properties.toBundle())
    }

    override fun setSuperProperties(properties: Map<String, Any>) {
        // Firebase has no super properties; user properties are the closest match.
        properties.forEach { (key, value) -> firebase.setUserProperty(key, value.toString()) }
    }

    /** The "Share anonymous usage data" switch covers crash reports too. */
    override fun setEnabled(enabled: Boolean) {
        firebase.setAnalyticsCollectionEnabled(enabled)
        crashlytics.isCrashlyticsCollectionEnabled = enabled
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
