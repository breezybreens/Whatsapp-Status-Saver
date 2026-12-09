package com.breens.whatsappstatussaver.apps

import android.net.Uri
import android.provider.DocumentsContract
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.access.AccessRequest
import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.access.GrantResult
import com.breens.whatsappstatussaver.core.access.StatusAccess
import com.breens.whatsappstatussaver.core.access.StatusFolders
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.design.UiText
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.statuses.StatusLoadResult
import com.breens.whatsappstatussaver.core.statuses.StatusRepository
import com.breens.whatsappstatussaver.navigation.AppsRoute
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AppRow(
    val app: WhatsAppApp,
    val installed: Boolean,
    val granted: Boolean,
    val selected: Boolean,
    /** Statuses in the folder, once access is granted. */
    val statusCount: Int? = null,
)

data class AppsUiState(
    val fromSettings: Boolean = false,
    val isLoading: Boolean = true,
    val rows: List<AppRow> = emptyList(),
    val working: Boolean = false,
    val showWhy: Boolean = false,
) {
    private val selected: List<AppRow> get() = rows.filter { it.installed && it.selected }
    val anyInstalled: Boolean get() = rows.any { it.installed }

    /** With an app installed, at least one must stay on, or there's nothing to show. */
    val canContinue: Boolean get() = !isLoading && !working && (!anyInstalled || selected.isNotEmpty())

    /** Whether the button still has a folder to ask for. */
    val needsGrant: Boolean get() = selected.any { !it.granted }
}

sealed interface AppsEffect {
    data class RequestAccess(val request: AccessRequest) : AppsEffect
    data class Message(val text: UiText) : AppsEffect
    data object Done : AppsEffect
}

/**
 * "Which WhatsApp do you use?" (prototype permission screen): the second onboarding step, and
 * Settings › WhatsApp apps. Asks for each chosen app's folder in turn; apps left unticked are
 * saved as disabled, so the Statuses tab never asks for them.
 */
@HiltViewModel
class AppsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val statusAccess: StatusAccess,
    private val statusRepository: StatusRepository,
    private val preferences: PreferencesRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    private val fromSettings = savedStateHandle.toRoute<AppsRoute>().fromSettings

    private val _state = MutableStateFlow(AppsUiState(fromSettings = fromSettings))
    val state = _state.asStateFlow()

    private val _effects = Channel<AppsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    /** Apps still to ask for in the current run of "Allow folder access", in order. */
    private val queue = ArrayDeque<WhatsAppApp>()
    private var pendingApp: WhatsAppApp? = null

    init {
        viewModelScope.launch { load() }
    }

    fun toggle(app: WhatsAppApp) = _state.update { state ->
        state.copy(
            rows = state.rows.map {
                if (it.app == app &&
                    it.installed
                ) {
                    it.copy(selected = !it.selected)
                } else {
                    it
                }
            },
        )
    }

    fun showWhy(show: Boolean) = _state.update { it.copy(showWhy = show) }

    fun allow() {
        val state = _state.value
        if (!state.canContinue) return
        queue.clear()
        queue += state.rows.filter { it.installed && it.selected && !it.granted }.map { it.app }
        _state.update { it.copy(working = true) }
        next()
    }

    fun onFolderPicked(treeUri: Uri?) = onGrant(fallbackApp = appForTree(treeUri)) {
        statusAccess.onFolderPicked(it, treeUri)
    }

    fun onPermissionsResult(allGranted: Boolean) = onGrant { statusAccess.onPermissionsResult(it, allGranted) }

    private suspend fun load() {
        val disabled = preferences.disabledApps().first()
        val rows = WhatsAppApp.entries.map { app ->
            when (val access = statusAccess.check(app)) {
                is AccessState.AppNotInstalled -> AppRow(app, installed = false, granted = false, selected = false)

                is AccessState.NeedsGrant -> AppRow(app, installed = true, granted = false, selected = app !in disabled)

                is AccessState.Granted -> AppRow(
                    app = app,
                    installed = true,
                    granted = true,
                    selected = app !in disabled,
                    statusCount = (statusRepository.load(access) as? StatusLoadResult.Loaded)?.items?.size,
                )
            }
        }
        _state.update { state ->
            // Keep what the user ticked while a folder picker was open.
            val ticked = state.rows.associate { it.app to it.selected }
            state.copy(
                isLoading = false,
                rows = rows.map { row ->
                    ticked[row.app]?.takeIf { row.installed }?.let { row.copy(selected = it) }
                        ?: row
                },
            )
        }
    }

    private fun next() {
        val app = queue.removeFirstOrNull()
        if (app == null) {
            finish()
            return
        }
        viewModelScope.launch {
            when (val access = statusAccess.check(app)) {
                is AccessState.NeedsGrant -> {
                    pendingApp = app
                    analytics.track(Events.permissionRequested(app, statusAccess.strategy.analyticsKey))
                    _effects.send(AppsEffect.RequestAccess(access.request))
                }

                else -> next() // Granted meanwhile (or uninstalled): nothing to ask.
            }
        }
    }

    /** [fallbackApp] covers a result that arrives after process death, when [pendingApp] is gone. */
    private fun onGrant(fallbackApp: WhatsAppApp? = null, handle: suspend (WhatsAppApp) -> GrantResult) {
        val app = pendingApp ?: fallbackApp ?: return
        pendingApp = null
        viewModelScope.launch {
            when (val result = handle(app)) {
                is GrantResult.Granted -> analytics.track(Events.permissionResult(app, granted = true))

                GrantResult.WrongFolder -> {
                    analytics.track(Events.permissionResult(app, granted = false, reason = "wrong_folder"))
                    _effects.send(
                        AppsEffect.Message(UiText.Res(R.string.statuses_wrong_folder, listOf(app.folderName))),
                    )
                }

                GrantResult.Cancelled -> analytics.track(
                    Events.permissionResult(app, granted = false, reason = "cancelled"),
                )

                GrantResult.Denied -> {
                    analytics.track(Events.permissionResult(app, granted = false, reason = "denied"))
                    _effects.send(AppsEffect.Message(UiText.Res(R.string.statuses_permission_denied)))
                }
            }
            load()
            next()
        }
    }

    /**
     * Saves the choice once every chosen app has been asked. Apps left without access, unticked
     * or not granted, are switched off, so the Statuses tab doesn't open the picker again right
     * away; they can be turned back on here. Unticked apps' grants are released.
     */
    private fun finish() {
        viewModelScope.launch {
            val rows = _state.value.rows
            val granted = rows.filter { it.selected && it.granted }
            if (rows.any { it.installed } && granted.isEmpty()) {
                // Nothing to show yet: stay here so they can try again.
                _state.update { it.copy(working = false) }
                _effects.send(AppsEffect.Message(UiText.Res(R.string.apps_need_one)))
                return@launch
            }
            rows.filter { it.installed && !it.selected && it.granted }.forEach { statusAccess.forget(it.app) }
            val off = rows.filter { it.installed && !(it.selected && it.granted) }.map { it.app }.toSet()
            if (off != preferences.disabledApps().first()) {
                analytics.track(Events.settingChanged("apps", appsKey(granted)))
                preferences.setDisabledApps(off)
            }
            if (!fromSettings) {
                analytics.track(Events.onboardingCompleted())
                preferences.setIsOnboardingCompleted(true)
            }
            _state.update { it.copy(working = false) }
            _effects.send(AppsEffect.Done)
        }
    }

    private fun appsKey(rows: List<AppRow>): String = when (rows.size) {
        0 -> "none"
        1 -> rows.single().app.analyticsKey
        else -> "both"
    }

    private fun appForTree(treeUri: Uri?): WhatsAppApp? = treeUri
        ?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() }
        ?.let(StatusFolders::appForTree)
}
