package com.breens.whatsappstatussaver.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadingOnboardingScreenViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    fun onOnboardingShown() {
        analytics.track(Events.onboardingStarted())
    }

    fun setIsOnboardingCompleted(isOnBoardingCompleted: Boolean) {
        if (isOnBoardingCompleted) analytics.track(Events.onboardingCompleted())
        viewModelScope.launch {
            preferencesRepository.setIsOnboardingCompleted(isOnBoardingCompleted = isOnBoardingCompleted)
        }
    }
}
