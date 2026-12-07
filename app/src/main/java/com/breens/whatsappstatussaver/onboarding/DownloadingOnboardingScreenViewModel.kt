package com.breens.whatsappstatussaver.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.navigation.Screen
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadingOnboardingScreenViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    /**
     * Route the app opens on, read once at start. Null until preferences load (the splash screen
     * stays up until then). Never changes afterwards: switching a NavHost's start destination
     * rebuilds the graph and drops in-flight activity results such as the folder picker's.
     */
    private val _startDestination = MutableStateFlow<String?>(null)
    val startDestination = _startDestination.asStateFlow()

    init {
        viewModelScope.launch {
            val onboarded = preferencesRepository.isOnBoardingCompleted().first()
            _startDestination.value = if (onboarded) Screen.StatusesScreen.route else Screen.OnboardingScreen.route
        }
    }

    fun onOnboardingShown() {
        analytics.track(Events.onboardingStarted())
    }

    fun setIsOnboardingCompleted(isOnBoardingCompleted: Boolean) {
        if (isOnBoardingCompleted) analytics.track(Events.onboardingCompleted())
        viewModelScope.launch {
            preferencesRepository.setIsOnboardingCompleted(isOnBoardingCompleted = isOnBoardingCompleted)
        }
    }

    fun trackAppOpened() {
        analytics.track(Events.appOpened())
    }
}
