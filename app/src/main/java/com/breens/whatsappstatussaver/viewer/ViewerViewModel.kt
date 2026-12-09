package com.breens.whatsappstatussaver.viewer

import android.content.Context
import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.toRoute
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.analytics.Surface
import com.breens.whatsappstatussaver.core.design.UiText
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.save.SaveNaming
import com.breens.whatsappstatussaver.core.save.SaveRepository
import com.breens.whatsappstatussaver.core.save.SaveResult
import com.breens.whatsappstatussaver.core.share.ShareIntents
import com.breens.whatsappstatussaver.navigation.ViewerRoute
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ViewerUiState(
    val items: List<ViewerItem> = emptyList(),
    val page: Int = 0,
    val chromeVisible: Boolean = true,
    val savedNames: Set<String> = emptySet(),
    val saving: Boolean = false,
    val muted: Boolean = false,
) {
    val current: ViewerItem? get() = items.getOrNull(page)

    fun isSaved(item: ViewerItem): Boolean =
        item.status == null || SaveNaming.displayName(item.status.name) in savedNames
}

sealed interface ViewerEffect {
    data class Message(val text: UiText, val isError: Boolean = false) : ViewerEffect
    data class Launch(val intent: Intent) : ViewerEffect
    data object Close : ViewerEffect
}

/**
 * The full-screen viewer (spec 2.2). Owns the one ExoPlayer: created here, released in
 * [onCleared], so rotation and backgrounding never rebuild it (R2).
 */
@HiltViewModel
class ViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    queue: ViewerQueue,
    @param:ApplicationContext private val context: Context,
    private val saveRepository: SaveRepository,
    private val preferences: PreferencesRepository,
    private val analytics: AnalyticsTracker,
) : ViewModel() {

    private val route = savedStateHandle.toRoute<ViewerRoute>()

    private val _state = MutableStateFlow(
        ViewerUiState(
            items = queue.items,
            page = route.startIndex.coerceIn(0, (queue.items.size - 1).coerceAtLeast(0)),
        ),
    )
    val state = _state.asStateFlow()

    private val _effects = Channel<ViewerEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val player: ExoPlayer = ExoPlayer.Builder(context).build().apply {
        repeatMode = Player.REPEAT_MODE_ONE
    }

    /** Where each video was when the user paged away, so paging back resumes there. */
    private val positions = mutableMapOf<String, Long>()
    private var playingId: String? = null

    init {
        if (_state.value.items.isEmpty()) {
            _effects.trySend(ViewerEffect.Close)
        } else {
            _state.value.current?.let { item ->
                analytics.track(Events.mediaOpened(item.kind, position = _state.value.page, isNew = item.isNew))
            }
            viewModelScope.launch {
                val names = saveRepository.savedNames()
                _state.update { it.copy(savedNames = names) }
            }
        }
    }

    fun onPageShown(page: Int) {
        val item = _state.value.items.getOrNull(page) ?: return
        _state.update { it.copy(page = page) }
        viewModelScope.launch { preferences.markSeen(listOf(item.id)) }
        if (item.isVideo) play(item) else pauseCurrent()
    }

    fun toggleChrome() = _state.update { it.copy(chromeVisible = !it.chromeVisible) }

    fun toggleMute() {
        val muted = !_state.value.muted
        player.volume = if (muted) 0f else 1f
        _state.update { it.copy(muted = muted) }
    }

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(positionMs: Long) = player.seekTo(positionMs)

    /** The screen went to the background. */
    fun onStop() = player.pause()

    /** Back in the foreground on a video page. */
    fun onStart() {
        if (_state.value.current?.isVideo == true) player.play()
    }

    fun save() {
        val state = _state.value
        val item = state.current ?: return
        val status = item.status ?: return
        if (state.isSaved(item) || state.saving) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }
            val result = saveRepository.save(status)
            val names = saveRepository.savedNames()
            _state.update { it.copy(saving = false, savedNames = names) }
            when (result) {
                is SaveResult.Saved, is SaveResult.AlreadySaved -> {
                    analytics.track(
                        Events.mediaSaved(item.kind, Surface.Viewer, alreadySaved = result is SaveResult.AlreadySaved),
                    )
                    message(
                        UiText.Res(if (item.isVideo) R.string.statuses_saved_video else R.string.statuses_saved_photo),
                    )
                }

                is SaveResult.Failed -> {
                    analytics.track(Events.mediaSaveFailed(item.kind, result.reason))
                    message(UiText.Plural(R.plurals.statuses_save_failed, 1), isError = true)
                }
            }
        }
    }

    fun share() {
        val item = _state.value.current ?: return
        analytics.track(Events.mediaShared(item.kind, Surface.Viewer))
        _effects.trySend(ViewerEffect.Launch(ShareIntents.shareMedia(context, listOf(item.uri to item.mimeType))))
    }

    /** Post it as your own status (spec 2.2 R4): straight to the WhatsApp it came from. */
    fun repost() {
        val item = _state.value.current ?: return
        val target = (listOfNotNull(item.app) + WhatsAppApp.entries)
            .firstOrNull { context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
        if (target == null) {
            message(UiText.Res(R.string.statuses_empty_missing_title), isError = true)
            return
        }
        analytics.track(Events.mediaReposted(item.kind, Surface.Viewer))
        _effects.trySend(ViewerEffect.Launch(ShareIntents.send(context, item.uri, item.mimeType, target.packageName)))
    }

    private fun play(item: ViewerItem) {
        if (playingId == item.id) {
            player.play()
            return
        }
        playingId?.let { positions[it] = player.currentPosition }
        playingId = item.id
        player.setMediaItem(MediaItem.fromUri(item.uri), positions[item.id] ?: 0L)
        player.prepare()
        player.play()
    }

    private fun pauseCurrent() {
        playingId?.let { positions[it] = player.currentPosition }
        player.pause()
    }

    private fun message(text: UiText, isError: Boolean = false) {
        _effects.trySend(ViewerEffect.Message(text, isError))
    }

    override fun onCleared() {
        player.release()
    }
}
