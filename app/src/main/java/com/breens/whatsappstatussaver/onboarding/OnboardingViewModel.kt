package com.breens.whatsappstatussaver.onboarding

import androidx.lifecycle.ViewModel
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class OnboardingViewModel @Inject constructor(analytics: AnalyticsTracker) : ViewModel() {
    init {
        // Once per visit to the welcome screen, not on every recomposition or rotation.
        analytics.track(Events.onboardingStarted())
    }
}
