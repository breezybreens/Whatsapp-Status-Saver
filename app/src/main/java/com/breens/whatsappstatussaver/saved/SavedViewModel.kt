package com.breens.whatsappstatussaver.saved

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.analytics.Surface
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.SavedItem
import com.breens.whatsappstatussaver.core.saved.SavedRepository
import com.breens.whatsappstatussaver.core.share.ShareIntents
import com.breens.whatsappstatussaver.di.ApplicationScope
import com.breens.whatsappstatussaver.viewer.ViewerItem
import com.breens.whatsappstatussaver.viewer.ViewerQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SavedFilter { All, Photos, Videos }

data class SavedUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** Newest first. */
    val items: List<SavedItem> = emptyList(),
    val filter: SavedFilter = SavedFilter.All,
    val selecting: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    /** Deleted but still undoable: hidden now, removed from disk once the snackbar goes. */
    val pendingDeleteIds: Set<String> = emptySet(),
) {
    val visible: List<SavedItem> = items.filter { item ->
        item.uri.toString() !in pendingDeleteIds && when (filter) {
            SavedFilter.All -> true
            SavedFilter.Photos -> item.kind == MediaKind.Image
            SavedFilter.Videos -> item.kind == MediaKind.Video
        }
    }

    val selectedItems: List<SavedItem> get() = items.filter { it.uri.toString() in selectedIds }
}

sealed interface SavedEvent {
    data object Resume : SavedEvent
    data object Refresh : SavedEvent
    data class ChangeFilter(val filter: SavedFilter) : SavedEvent
    data class TileClicked(val item: SavedItem) : SavedEvent
    data class TileLongPressed(val item: SavedItem) : SavedEvent
    data object ToggleSelectionMode : SavedEvent
    data object ExitSelection : SavedEvent
    data object ShareSelected : SavedEvent
    data object DeleteSelected : SavedEvent
    data class UndoDelete(val ids: Set<String>) : SavedEvent
    data class CommitDelete(val ids: Set<String>) : SavedEvent
}

sealed interface SavedEffect {
    /** Offer Undo; send [SavedEvent.UndoDelete] or [SavedEvent.CommitDelete] with [ids] after. */
    data class ShowDeleted(val count: Int, val ids: Set<String>) : SavedEffect
    data class StartShare(val intent: Intent) : SavedEffect
    data class OpenViewer(val index: Int) : SavedEffect
}

@HiltViewModel
class SavedViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val savedRepository: SavedRepository,
    private val analytics: AnalyticsTracker,
    private val viewerQueue: ViewerQueue,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : ViewModel() {

    private val _state = MutableStateFlow(SavedUiState())
    val state = _state.asStateFlow()

    private val _effects = Channel<SavedEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    private var loadJob: Job? = null

    fun send(event: SavedEvent) {
        when (event) {
            SavedEvent.Resume -> load(pull = false)

            SavedEvent.Refresh -> load(pull = true)

            is SavedEvent.ChangeFilter -> _state.update {
                it.copy(filter = event.filter, selecting = false, selectedIds = emptySet())
            }

            is SavedEvent.TileClicked -> onTileClicked(event.item)

            is SavedEvent.TileLongPressed -> _state.update {
                it.copy(selecting = true, selectedIds = it.selectedIds + event.item.uri.toString())
            }

            SavedEvent.ToggleSelectionMode -> _state.update {
                it.copy(selecting = !it.selecting, selectedIds = emptySet())
            }

            SavedEvent.ExitSelection -> exitSelection()

            SavedEvent.ShareSelected -> shareSelected()

            SavedEvent.DeleteSelected -> deleteSelected()

            is SavedEvent.UndoDelete -> _state.update { it.copy(pendingDeleteIds = it.pendingDeleteIds - event.ids) }

            is SavedEvent.CommitDelete -> commitDelete(event.ids)
        }
    }

    private fun load(pull: Boolean) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isRefreshing = pull) }
            val items = savedRepository.list()
            _state.update { state ->
                val ids = items.mapTo(mutableSetOf()) { it.uri.toString() }
                state.copy(
                    isLoading = false,
                    isRefreshing = false,
                    items = items,
                    selectedIds = state.selectedIds intersect ids,
                    pendingDeleteIds = state.pendingDeleteIds intersect ids,
                )
            }
        }
    }

    private fun onTileClicked(item: SavedItem) {
        val state = _state.value
        if (state.selecting) {
            val id = item.uri.toString()
            _state.update {
                it.copy(
                    selectedIds = if (id in
                        it.selectedIds
                    ) {
                        it.selectedIds - id
                    } else {
                        it.selectedIds + id
                    },
                )
            }
            return
        }
        val visible = state.visible
        viewerQueue.set(visible.map(ViewerItem::of))
        _effects.trySend(SavedEffect.OpenViewer(visible.indexOf(item).coerceAtLeast(0)))
    }

    private fun exitSelection() {
        _state.update { it.copy(selecting = false, selectedIds = emptySet()) }
    }

    private fun shareSelected() {
        val items = _state.value.selectedItems
        if (items.isEmpty()) return
        analytics.track(Events.multiselectUsed(action = "share", count = items.size))
        items.map { it.kind }.distinct().forEach { analytics.track(Events.mediaShared(it, Surface.Grid)) }
        _effects.trySend(SavedEffect.StartShare(ShareIntents.shareMedia(context, items.map { it.uri to it.mimeType })))
        exitSelection()
    }

    private fun deleteSelected() {
        val ids = _state.value.selectedIds
        if (ids.isEmpty()) return
        analytics.track(Events.multiselectUsed(action = "delete", count = ids.size))
        _state.update {
            it.copy(pendingDeleteIds = it.pendingDeleteIds + ids, selecting = false, selectedIds = emptySet())
        }
        _effects.trySend(SavedEffect.ShowDeleted(count = ids.size, ids = ids))
    }

    private fun commitDelete(ids: Set<String>) {
        val uris = _state.value.items.filter { it.uri.toString() in ids }.map { it.uri }
        viewModelScope.launch {
            savedRepository.delete(uris)
            _state.update { state ->
                state.copy(
                    items = state.items.filterNot { it.uri.toString() in ids },
                    pendingDeleteIds = state.pendingDeleteIds - ids,
                )
            }
        }
    }

    override fun onCleared() {
        // Leaving with an undo still on offer: finish the delete the user asked for.
        val pending = _state.value.pendingDeleteIds
        if (pending.isNotEmpty()) {
            val uris = _state.value.items.filter { it.uri.toString() in pending }.map { it.uri }
            appScope.launch { savedRepository.delete(uris) }
        }
    }
}
