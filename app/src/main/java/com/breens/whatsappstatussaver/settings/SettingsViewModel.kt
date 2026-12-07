package com.breens.whatsappstatussaver.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.access.StatusAccess
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.locale.AppLanguage
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import com.breens.whatsappstatussaver.preferences.domain.ThemeMode
import com.breens.whatsappstatussaver.watcher.StatusWatchService
import com.breens.whatsappstatussaver.watcher.StatusWatcher
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val preferencesRepository: PreferencesRepository,
    private val statusAccess: StatusAccess,
    private val analytics: AnalyticsTracker,
    private val statusWatcher: StatusWatcher,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {

    /** Settings › New statuses (spec 2.7). Only shown when the build has the feature. */
    val notifyEnabled: StateFlow<Boolean> = preferencesRepository.notifyEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeMode()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.System)

    val analyticsEnabled: StateFlow<Boolean> = preferencesRepository.analyticsEnabled()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** The apps we currently read, for the "WhatsApp apps" row. */
    private val _readApps = MutableStateFlow<List<WhatsAppApp>?>(null)
    val readApps = _readApps.asStateFlow()

    /** Called on resume: the grant can change in the apps screen or in system settings. */
    fun refreshApps() {
        viewModelScope.launch {
            val disabled = preferencesRepository.disabledApps().first()
            _readApps.update {
                WhatsAppApp.entries.filter { it !in disabled && statusAccess.check(it) is AccessState.Granted }
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        if (mode == themeMode.value) return
        analytics.track(Events.settingChanged(setting = "theme", value = mode.key))
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        if (language == AppLanguage.current()) return
        analytics.track(Events.settingChanged(setting = "language", value = language.analyticsKey))
        AppLanguage.apply(language)
    }

    /** Call with true only once notifications are allowed; the screen asks for the permission. */
    fun setNotifyEnabled(enabled: Boolean) {
        if (enabled == notifyEnabled.value) return
        analytics.track(Events.settingChanged(setting = "notify", value = enabled))
        viewModelScope.launch {
            // Start from what's in the folders now: only statuses viewed from here on are new.
            statusWatcher.reset()
            if (enabled) statusWatcher.check(source = "settings", notify = false)
            preferencesRepository.setNotifyEnabled(enabled)
            if (enabled) StatusWatchService.start(context)
        }
    }

    fun setAnalyticsEnabled(enabled: Boolean) {
        if (enabled == analyticsEnabled.value) return
        // Only the opt-out is tracked, while the tracker is still on. An opt-in can't be: the
        // tracker turns back on asynchronously, once the preference is written.
        if (!enabled) analytics.track(Events.settingChanged(setting = "analytics", value = false))
        viewModelScope.launch { preferencesRepository.setAnalyticsEnabled(enabled) }
    }
}
