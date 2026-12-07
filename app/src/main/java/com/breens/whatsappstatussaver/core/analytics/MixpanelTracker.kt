package com.breens.whatsappstatussaver.core.analytics

import android.content.Context
import com.mixpanel.android.mpmetrics.MixpanelAPI
import org.json.JSONObject

/** Does nothing when [token] is blank, e.g. local builds without a Mixpanel token configured. */
class MixpanelTracker(context: Context, token: String) : AnalyticsTracker {

    private val mixpanel: MixpanelAPI? =
        token.takeIf { it.isNotBlank() }?.let { MixpanelAPI.getInstance(context, it, false) }

    override fun track(event: AnalyticsEvent) {
        mixpanel?.track(event.name, JSONObject(event.properties))
    }

    override fun setSuperProperties(properties: Map<String, Any>) {
        mixpanel?.registerSuperProperties(JSONObject(properties))
    }

    override fun setEnabled(enabled: Boolean) {
        val api = mixpanel ?: return
        when {
            enabled && api.hasOptedOutTracking() -> api.optInTracking()
            !enabled && !api.hasOptedOutTracking() -> api.optOutTracking()
        }
    }
}
