package com.breens.whatsappstatussaver.statuses.presentation

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.access.GrantResult
import com.breens.whatsappstatussaver.core.access.StatusAccess
import com.breens.whatsappstatussaver.core.access.StatusFolders
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.analytics.SuperProperties
import com.breens.whatsappstatussaver.core.analytics.Surface
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.save.SaveRepository
import com.breens.whatsappstatussaver.core.save.SaveResult
import com.breens.whatsappstatussaver.core.save.SaveNaming
import com.breens.whatsappstatussaver.core.share.ShareIntents
import com.breens.whatsappstatussaver.core.statuses.StatusLoadResult
import com.breens.whatsappstatussaver.core.statuses.StatusRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class StatusesViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val statusAccess: StatusAccess,
    private val statusRepository: StatusRepository,
    private val saveRepository: SaveRepository,
    private val analytics: AnalyticsTracker,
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

    fun sendEvent(event: StatusesScreenUiEvents) {
        when (event) {
            StatusesScreenUiEvents.Refresh -> refresh()
            StatusesScreenUiEvents.RetryAccess -> {
                // The user asked explicitly: drop a request whose result never came back.
                pendingApp = null
                skippedApps.clear()
                refresh()
            }

            is StatusesScreenUiEvents.FolderPicked -> onGrant(fallbackApp = appForTree(event.treeUri)) { app ->
                statusAccess.onFolderPicked(app, event.treeUri)
            }
            is StatusesScreenUiEvents.PermissionsResult -> onGrant { app -> statusAccess.onPermissionsResult(app, event.allGranted) }
            is StatusesScreenUiEvents.SaveMediaFile -> save(event.item)
            is StatusesScreenUiEvents.ShareMediaFile -> share(event.item)
            is StatusesScreenUiEvents.ChangeTab -> changeTab(event.tab)
            is StatusesScreenUiEvents.OpenItem -> open(event.item)
            StatusesScreenUiEvents.CloseFullImage ->
                _statusesScreenUiState.update { it.copy(showFullImageDialog = false, imageUriClicked = null) }

            is StatusesScreenUiEvents.ShowHelpInstructions ->
                _statusesScreenUiState.update { it.copy(helpInstructionsIsDialogOpen = event.show) }
        }
    }

    /**
     * Checks access for every WhatsApp app, loads statuses from the granted ones, and asks for
     * access to the next installed app that still needs it (one system prompt at a time).
     */
    private fun refresh() {
        if (pendingApp != null) return
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _statusesScreenUiState.update { it.copy(isLoading = true) }
            val started = SystemClock.elapsedRealtime()

            val states = WhatsAppApp.entries.map { statusAccess.check(it) }
            val granted = states.filterIsInstance<AccessState.Granted>()

            val items = mutableListOf<StatusItem>()
            val loadedApps = mutableListOf<WhatsAppApp>()
            for (access in granted) {
                when (val result = statusRepository.load(access)) {
                    is StatusLoadResult.Loaded -> {
                        items += result.items
                        loadedApps += access.app
                    }
                    // Grant stopped working; forget it so the next refresh asks again.
                    StatusLoadResult.AccessLost -> statusAccess.forget(access.app)
                }
            }
            items.sortByDescending { it.lastModified }

            val needsGrant = states.filterIsInstance<AccessState.NeedsGrant>()
            val emptyReason = when {
                loadedApps.isNotEmpty() -> EmptyReason.NoStatusesYet
                needsGrant.isNotEmpty() -> EmptyReason.NeedsAccess
                else -> EmptyReason.WhatsAppNotInstalled
            }
            _statusesScreenUiState.update { it.copy(isLoading = false, items = items, emptyReason = emptyReason) }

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
                    snackbar("That isn't the status folder. Tap \"Allow access\" and choose ${app.folderName} › Media › .Statuses.")
                }
                GrantResult.Cancelled -> {
                    analytics.track(Events.permissionResult(app, granted = false, reason = "cancelled"))
                    skippedApps += app
                }
                GrantResult.Denied -> {
                    analytics.track(Events.permissionResult(app, granted = false, reason = "denied"))
                    skippedApps += app
                    snackbar("Permission denied")
                }
            }
            refresh()
        }
    }

    private fun changeTab(tab: Int) {
        _statusesScreenUiState.update { it.copy(selectedTab = tab) }
        analytics.track(Events.tabChanged(if (tab == 0) "images" else "videos"))
    }

    private fun open(item: StatusItem) {
        analytics.track(Events.mediaOpened(item.kind))
        if (item.isVideo) {
            _effects.trySend(StatusesScreenEffect.PlayVideo(item.uri))
        } else {
            _statusesScreenUiState.update { it.copy(showFullImageDialog = true, imageUriClicked = item.uri) }
        }
    }

    private fun save(item: StatusItem) {
        viewModelScope.launch {
            _statusesScreenUiState.update { it.copy(savingImage = true) }
            val result = saveRepository.save(item)
            val kindLabel = if (item.isVideo) "Video" else "Photo"
            val (success, message) = when (result) {
                is SaveResult.Saved -> {
                    analytics.track(Events.mediaSaved(item.kind, Surface.Grid))
                    true to "$kindLabel saved to ${SaveNaming.topLevelDirectory(item.kind)}/${SaveNaming.FOLDER}"
                }
                is SaveResult.AlreadySaved -> {
                    analytics.track(Events.mediaSaved(item.kind, Surface.Grid, alreadySaved = true))
                    true to "$kindLabel already saved"
                }
                is SaveResult.Failed -> {
                    analytics.track(Events.mediaSaveFailed(item.kind, result.reason))
                    false to "Couldn't save the ${kindLabel.lowercase()}. Try again."
                }
            }
            _statusesScreenUiState.update { it.copy(savingImage = false, imageSavedSuccessfully = success) }
            snackbar(message)
        }
    }

    private fun share(item: StatusItem) {
        analytics.track(Events.mediaShared(item.kind, Surface.Grid))
        _effects.trySend(StatusesScreenEffect.StartShare(ShareIntents.share(context, item)))
    }

    private fun snackbar(message: String) {
        _effects.trySend(StatusesScreenEffect.ShowSnackBar(message))
    }

    private fun appForTree(treeUri: Uri?): WhatsAppApp? = treeUri
        ?.let { runCatching { DocumentsContract.getTreeDocumentId(it) }.getOrNull() }
        ?.let(StatusFolders::appForTree)

    private fun sourcesKey(apps: List<WhatsAppApp>): String =
        if (apps.size > 1) "both" else apps.single().analyticsKey
}
