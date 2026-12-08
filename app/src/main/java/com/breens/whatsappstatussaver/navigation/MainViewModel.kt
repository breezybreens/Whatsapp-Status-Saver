package com.breens.whatsappstatussaver.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.analytics.SuperProperties
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import com.breens.whatsappstatussaver.preferences.domain.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn

/** What [MainActivity] needs before it can draw its first frame. */
data class AppStartState(
    /** The route the app opens on. Read once: see [MainViewModel.startState]. */
    val startDestination: Any,
    val themeMode: ThemeMode,
)

@HiltViewModel
class MainViewModel @Inject constructor(
    preferencesRepository: PreferencesRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    /**
     * Null until preferences load; the splash screen stays up until then, so returning users
     * never see onboarding or the wrong theme flash by (spec 2.3 R2).
     *
     * The start destination is read once and never changes afterwards: switching a NavHost's
     * start destination rebuilds the graph and drops in-flight activity results such as the
     * folder picker's. The theme keeps following the preference, so changes apply instantly.
     */
    val startState: StateFlow<AppStartState?> = combine(
        flow { emit(preferencesRepository.isOnBoardingCompleted().first()) },
        preferencesRepository.themeMode(),
    ) { onboarded, themeMode ->
        AppStartState(
            startDestination = if (onboarded) StatusesRoute else OnboardingRoute,
            themeMode = themeMode,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

    init {
        preferencesRepository.themeMode()
            .onEach { analytics.setSuperProperties(mapOf(SuperProperties.THEME to it.key)) }
            .launchIn(viewModelScope)
    }

    fun trackAppOpened(source: String = "launcher") {
        analytics.track(Events.appOpened(source))
    }

    /** A notification's Open or View button brought the app forward. */
    fun trackNotificationAction(action: String) {
        analytics.track(Events.notificationAction(action))
    }
}
