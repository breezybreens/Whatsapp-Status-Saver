package com.breens.whatsappstatussaver.statuses.presentation

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.provider.DocumentsContract
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.access.GrantResult
import com.breens.whatsappstatussaver.core.access.StatusAccess
import com.breens.whatsappstatussaver.core.access.StatusFolders
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.analytics.SuperProperties
import com.breens.whatsappstatussaver.core.analytics.Surface
import com.breens.whatsappstatussaver.core.design.UiText
import com.breens.whatsappstatussaver.core.flags.FeatureFlags
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.save.SaveRepository
import com.breens.whatsappstatussaver.core.save.SaveResult
import com.breens.whatsappstatussaver.core.share.ShareIntents
import com.breens.whatsappstatussaver.core.statuses.StatusLoadResult
import com.breens.whatsappstatussaver.core.statuses.StatusRepository
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import com.breens.whatsappstatussaver.viewer.ViewerItem
import com.breens.whatsappstatussaver.viewer.ViewerQueue
import com.breens.whatsappstatussaver.watcher.StatusWatcher
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class StatusesViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val statusAccess: StatusAccess,
    private val statusRepository: StatusRepository,
    private val saveRepository: SaveRepository,
    private val preferences: PreferencesRepository,
    private val analytics: AnalyticsTracker,
    private val viewerQueue: ViewerQueue,
    private val statusWatcher: StatusWatcher,
    private val flags: FeatureFlags,
) : ViewModel() {

    private val _statusesScreenUiState = MutableStateFlow(StatusesScreenUiState())
    val statusesScreenUiState = _statusesScreenUiState.asStateFlow()

    private val _effects = Channel<StatusesScreenEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    /** The app whose access request is on screen right now. */
    private var pendingApp: WhatsAppApp? = null

    /** Apps the user declined this session; we don't ask again until they tap "Allow access". */
    private val skippedApps = mutableSetOf<WhatsAppApp>()

    private var refreshJob: Job? = null

    private var bannerTracked = false

    init {
        preferences.seenIds()
            .onEach { seen -> _statusesScreenUiState.update { it.copy(seenIds = seen) } }
            .launchIn(viewModelScope)
        combine(
            flags.statusWatcher,
            preferences.notifyEnabled(),
            preferences.notifyBannerDismissed(),
        ) { offered, on, dismissed -> offered && !on && !dismissed }
            .onEach { show -> _statusesScreenUiState.update { it.copy(showNotifyBanner = show) } }
            .launchIn(viewModelScope)
    }

    fun sendEvent(event: StatusesScreenUiEvents) {
        when (event) {
            StatusesScreenUiEvents.Resume -> refresh(pull = false)

            StatusesScreenUiEvents.Refresh -> refresh(pull = true)

            StatusesScreenUiEvents.RetryAccess -> {
                // The user asked explicitly: drop a request whose result never came back.
                pendingApp = null
                skippedApps.clear()
                refresh(pull = false)
            }

            is StatusesScreenUiEvents.FolderPicked -> onGrant(fallbackApp = appForTree(event.treeUri)) { app ->
                statusAccess.onFolderPicked(app, event.treeUri)
            }

            is StatusesScreenUiEvents.PermissionsResult -> onGrant { app ->
                statusAccess.onPermissionsResult(app, event.allGranted)
            }

            is StatusesScreenUiEvents.ChangeTab -> changeTab(event.tab)

            is StatusesScreenUiEvents.ChangeAppFilter -> _statusesScreenUiState.update {
                it.copy(appFilter = event.app, selectedIds = emptySet(), selecting = false)
            }

            is StatusesScreenUiEvents.TileClicked -> onTileClicked(event.item)

            is StatusesScreenUiEvents.TileLongPressed -> _statusesScreenUiState.update {
                it.copy(selecting = true, selectedIds = it.selectedIds + event.item.uri.toString())
            }

            StatusesScreenUiEvents.ToggleSelectionMode -> _statusesScreenUiState.update {
                it.copy(selecting = !it.selecting, selectedIds = emptySet())
            }

            StatusesScreenUiEvents.ExitSelection -> exitSelection()

            StatusesScreenUiEvents.SaveSelected -> saveSelected()

            StatusesScreenUiEvents.ShareSelected -> shareSelected()

            is StatusesScreenUiEvents.UndoSave -> undo(event.uris)

            StatusesScreenUiEvents.NotifyBannerShown -> if (!bannerTracked) {
                bannerTracked = true
                analytics.track(Events.notifyBanner("shown"))
            }

            StatusesScreenUiEvents.TurnOnNotifications -> {
                analytics.track(Events.notifyBanner("turn_on"))
                analytics.track(Events.settingChanged(setting = "notify", value = true))
                // Hide it now: the setting is saved only after the first folder check.
                _statusesScreenUiState.update { it.copy(showNotifyBanner = false) }
                viewModelScope.launch { statusWatcher.setEnabled(true) }
                message(UiText.Res(R.string.statuses_notify_turned_on))
            }

            StatusesScreenUiEvents.DismissNotifyBanner -> {
                analytics.track(Events.notifyBanner("dismiss"))
                viewModelScope.launch { preferences.setNotifyBannerDismissed() }
            }
        }
    }

    /**
     * Checks access for every WhatsApp app, loads statuses from the granted ones, and asks for
     * access to the next installed app that still needs it (one system prompt at a time).
     */
    private fun refresh(pull: Boolean) {
        if (pendingApp != null) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            // Only the very first load shows the shimmer; later ones keep the grid on screen.
            _statusesScreenUiState.update { it.copy(isRefreshing = pull) }
            val started = SystemClock.elapsedRealtime()

            // Apps switched off in Settings › WhatsApp apps are neither read nor asked about.
            val disabled = preferences.disabledApps().first()
            val states = WhatsAppApp.entries.filter { it !in disabled }.map { statusAccess.check(it) }
            val granted = states.filterIsInstance<AccessState.Granted>()

            val items = mutableListOf<StatusItem>()
            val loadedApps = mutableListOf<WhatsAppApp>()
            var failures = 0
            for (access in granted) {
                val result = try {
                    statusRepository.load(access)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failures++
                    continue
                }
                when (result) {
                    is StatusLoadResult.Loaded -> {
                        items += result.items
                        loadedApps += access.app
                    }

                    // Grant stopped working; forget it so the next refresh asks again.
                    StatusLoadResult.AccessLost -> statusAccess.forget(access.app)
                }
            }
            items.sortByDescending { it.lastModified }
            val savedNames = saveRepository.savedNames()

            val needsGrant = states.filterIsInstance<AccessState.NeedsGrant>()
            val emptyReason = when {
                loadedApps.isNotEmpty() -> EmptyReason.NoStatusesYet
                needsGrant.isNotEmpty() -> EmptyReason.NeedsAccess
                else -> EmptyReason.WhatsAppNotInstalled
            }
            _statusesScreenUiState.update { state ->
                val ids = items.mapTo(mutableSetOf()) { it.uri.toString() }
                state.copy(
                    isLoading = false,
                    isRefreshing = false,
                    items = items,
                    loadedApps = loadedApps.toSet(),
                    // Drop a filter for an app that's gone, and selections for expired statuses.
                    appFilter = state.appFilter?.takeIf { it in loadedApps },
                    savedNames = savedNames,
                    emptyReason = emptyReason,
                    loadFailed = failures > 0 && loadedApps.isEmpty(),
                    selectedIds = state.selectedIds intersect ids,
                )
            }

            if (loadedApps.isNotEmpty()) {
                analytics.setSuperProperties(mapOf(SuperProperties.SOURCES to sourcesKey(loadedApps)))
                analytics.track(
                    Events.statusesLoaded(
                        images = items.count { it.kind == MediaKind.Image },
                        videos = items.count { it.kind == MediaKind.Video },
                        loadMs = SystemClock.elapsedRealtime() - started,
                        apps = sourcesKey(loadedApps),
                    ),
                )
            }

            needsGrant.firstOrNull { it.app !in skippedApps }?.let(::requestAccess)
        }
    }

    private fun requestAccess(state: AccessState.NeedsGrant) {
        pendingApp = state.app
        analytics.track(Events.permissionRequested(state.app, statusAccess.strategy.analyticsKey))
        _effects.trySend(StatusesScreenEffect.RequestAccess(state.request))
    }

    /** [fallbackApp] covers a result that arrives after process death, when [pendingApp] is gone. */
    private fun onGrant(fallbackApp: WhatsAppApp? = null, handle: suspend (WhatsAppApp) -> GrantResult) {
        val app = pendingApp ?: fallbackApp ?: return
        viewModelScope.launch {
            val result = handle(app)
            pendingApp = null
            when (result) {
                is GrantResult.Granted -> analytics.track(Events.permissionResult(app, granted = true))

                GrantResult.WrongFolder -> {
                    analytics.track(Events.permissionResult(app, granted = false, reason = "wrong_folder"))
                    skippedApps += app
                    message(UiText.Res(R.string.statuses_wrong_folder, listOf(app.folderName)), isError = true)
                }

                GrantResult.Cancelled -> {
                    analytics.track(Events.permissionResult(app, granted = false, reason = "cancelled"))
                    skippedApps += app
                }

                GrantResult.Denied -> {
                    analytics.track(Events.permissionResult(app, granted = false, reason = "denied"))
                    skippedApps += app
                    message(UiText.Res(R.string.statuses_permission_denied), isError = true)
                }
            }
            refresh(pull = false)
        }
    }

    private fun changeTab(tab: StatusTab) {
        if (tab == _statusesScreenUiState.value.tab) return
        _statusesScreenUiState.update { it.copy(tab = tab, selecting = false, selectedIds = emptySet()) }
        analytics.track(Events.tabChanged(tab.analyticsKey))
    }

    private fun onTileClicked(item: StatusItem) {
        val state = _statusesScreenUiState.value
        if (state.selecting) {
            val id = item.uri.toString()
            val selected = if (id in state.selectedIds) state.selectedIds - id else state.selectedIds + id
            _statusesScreenUiState.update { it.copy(selectedIds = selected) }
            return
        }
        // The viewer pages through what this tab shows, in grid order (spec 2.2 R1).
        val tiles = state.sections(System.currentTimeMillis()).flatMap { it.tiles }
        val index = tiles.indexOfFirst { it.item.uri == item.uri }.coerceAtLeast(0)
        viewerQueue.set(tiles.map { ViewerItem.of(it.item, isNew = it.isNew) })
        _effects.trySend(StatusesScreenEffect.OpenViewer(index))
    }

    private fun exitSelection() {
        _statusesScreenUiState.update { it.copy(selecting = false, selectedIds = emptySet()) }
    }

    private fun saveSelected() {
        val items = _statusesScreenUiState.value.selectedItems
        if (items.isEmpty()) {
            message(UiText.Res(R.string.statuses_select_hint))
            return
        }
        if (_statusesScreenUiState.value.isSaving) return
        analytics.track(Events.multiselectUsed(action = "save", count = items.size))
        viewModelScope.launch {
            _statusesScreenUiState.update { it.copy(isSaving = true) }
            val results = items.map { it to saveRepository.save(it) }
            val savedItems = results.filter { (_, result) -> result is SaveResult.Saved }.map { it.first }
            val saved = results.mapNotNull { (_, result) -> (result as? SaveResult.Saved)?.uri }
            val already = results.count { (_, result) -> result is SaveResult.AlreadySaved }
            val failed = results.filter { (_, result) -> result is SaveResult.Failed }

            results.groupBy({ it.first.kind }, { it.second }).forEach { (kind, kindResults) ->
                val count = kindResults.count { it is SaveResult.Saved }
                if (count > 0) analytics.track(Events.mediaSaved(kind, Surface.Grid, count = count))
            }
            failed.forEach { (item, result) ->
                analytics.track(Events.mediaSaveFailed(item.kind, (result as SaveResult.Failed).reason))
            }

            _statusesScreenUiState.update {
                it.copy(
                    isSaving = false,
                    savedNames = saveRepository.savedNames(),
                    selecting = false,
                    selectedIds = emptySet(),
                )
            }
            when {
                failed.isNotEmpty() ->
                    message(UiText.Plural(R.plurals.statuses_save_failed, failed.size), isError = true)

                saved.isNotEmpty() -> _effects.trySend(
                    StatusesScreenEffect.ShowSaved(
                        message = savedMessage(savedItems),
                        savedUris = saved,
                    ),
                )

                already > 0 -> message(UiText.Plural(R.plurals.statuses_already_saved, already))
            }
        }
    }

    private fun savedMessage(saved: List<StatusItem>): UiText = when {
        saved.size == 1 && saved.single().isVideo -> UiText.Res(R.string.statuses_saved_video)
        saved.size == 1 -> UiText.Res(R.string.statuses_saved_photo)
        else -> UiText.Plural(R.plurals.statuses_saved_items, saved.size)
    }

    private fun undo(uris: List<Uri>) {
        viewModelScope.launch {
            saveRepository.delete(uris)
            _statusesScreenUiState.update { it.copy(savedNames = saveRepository.savedNames()) }
        }
    }

    private fun shareSelected() {
        val items = _statusesScreenUiState.value.selectedItems
        if (items.isEmpty()) {
            message(UiText.Res(R.string.statuses_select_hint))
            return
        }
        analytics.track(Events.multiselectUsed(action = "share", count = items.size))
        items.groupBy { it.kind }.forEach { (kind, _) -> analytics.track(Events.mediaShared(kind, Surface.Grid)) }
        _effects.trySend(StatusesScreenEffect.StartShare(ShareIntents.shareAll(context, items)))
        exitSelection()
    }

    private fun message(text: UiText, isError: Boolean = false) {
        _effects.trySend(StatusesScreenEffect.ShowMessage(text, isError))
    }

    private fun appForTree(treeUri: Uri?): WhatsAppApp? = treeUri
        ?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() }
        ?.let(StatusFolders::appForTree)

    private fun sourcesKey(apps: List<WhatsAppApp>): String = if (apps.size > 1) "both" else apps.single().analyticsKey
}
