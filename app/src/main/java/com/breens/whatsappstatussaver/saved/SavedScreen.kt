package com.breens.whatsappstatussaver.saved

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Download
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.design.MediaTile
import com.breens.whatsappstatussaver.core.design.SelectionBar
import com.breens.whatsappstatussaver.statuses.presentation.components.FulImageDialog
import io.github.joelkanyi.jenga.component.button.JengaButtonVariant
import io.github.joelkanyi.jenga.component.button.JengaIconButton
import io.github.joelkanyi.jenga.component.button.JengaIconButtonVariant
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarDuration
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarHost
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarResult
import io.github.joelkanyi.jenga.component.feedback.rememberJengaSnackbarHostState
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.progress.jengaShimmer
import io.github.joelkanyi.jenga.component.refresh.JengaPullToRefresh
import io.github.joelkanyi.jenga.component.scaffold.JengaScaffold
import io.github.joelkanyi.jenga.component.state.JengaEmptyState
import io.github.joelkanyi.jenga.component.tabs.JengaSegmentedControl
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme
import kotlinx.coroutines.launch

/** The Saved tab (spec 2.1 R2): everything the app has saved, with All / Photos / Videos. */
@Composable
fun SavedScreen(
    playVideo: (Uri) -> Unit,
    onSelectionModeChange: (Boolean) -> Unit,
    viewModel: SavedViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = rememberJengaSnackbarHostState()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.send(SavedEvent.Resume) }

    val currentPlayVideo by rememberUpdatedState(playVideo)
    val resources = context.resources
    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SavedEffect.ShowDeleted -> launch {
                    var undone = false
                    try {
                        val result = snackbarHostState.showSnackbar(
                            message = resources.getQuantityString(R.plurals.saved_deleted, effect.count, effect.count),
                            actionLabel = resources.getString(R.string.action_undo),
                            duration = JengaSnackbarDuration.Long,
                        )
                        undone = result == JengaSnackbarResult.ActionPerformed
                    } finally {
                        // Also runs when the screen goes away mid-snackbar: the delete still happens.
                        viewModel.send(if (undone) SavedEvent.UndoDelete(effect.ids) else SavedEvent.CommitDelete(effect.ids))
                    }
                }
                is SavedEffect.StartShare -> context.startActivity(effect.intent)
                is SavedEffect.PlayVideo -> currentPlayVideo(effect.uri)
            }
        }
    }

    val currentOnSelectionModeChange by rememberUpdatedState(onSelectionModeChange)
    LaunchedEffect(state.selecting) { currentOnSelectionModeChange(state.selecting) }
    DisposableEffect(Unit) { onDispose { currentOnSelectionModeChange(false) } }
    BackHandler(enabled = state.selecting) { viewModel.send(SavedEvent.ExitSelection) }

    state.fullImage?.let { uri ->
        FulImageDialog(imageUri = uri, closeDialog = { viewModel.send(SavedEvent.CloseFullImage) })
    }

    JengaScaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { JengaSnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (state.selecting) {
                SelectionBar(
                    count = state.selectedIds.size,
                    onCancel = { viewModel.send(SavedEvent.ExitSelection) },
                    onShare = { viewModel.send(SavedEvent.ShareSelected) },
                    primaryLabel = stringResource(R.string.saved_delete),
                    onPrimary = { viewModel.send(SavedEvent.DeleteSelected) },
                    primaryVariant = JengaButtonVariant.Danger,
                )
            }
        },
    ) { padding ->
        SavedContent(state = state, send = viewModel::send, modifier = Modifier.padding(padding))
    }
}

@Composable
private fun SavedContent(state: SavedUiState, send: (SavedEvent) -> Unit, modifier: Modifier = Modifier) {
    val spacing = JengaTheme.spacing
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = spacing.lg, end = spacing.sm, top = spacing.md, bottom = spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            JengaText(
                text = stringResource(R.string.nav_saved),
                style = JengaTheme.typography.headingMedium,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
            if (state.visible.isNotEmpty() || state.selecting) {
                JengaIconButton(
                    onClick = { send(SavedEvent.ToggleSelectionMode) },
                    variant = if (state.selecting) JengaIconButtonVariant.Tonal else JengaIconButtonVariant.Standard,
                ) {
                    JengaIcon(Icons.Outlined.CheckBox, contentDescription = stringResource(R.string.statuses_select))
                }
            }
        }

        JengaSegmentedControl(
            selectedIndex = state.filter.ordinal,
            segments = listOf(
                stringResource(R.string.saved_filter_all),
                stringResource(R.string.saved_filter_photos),
                stringResource(R.string.saved_filter_videos),
            ),
            onSelect = { send(SavedEvent.ChangeFilter(SavedFilter.entries[it])) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.md)
                .padding(bottom = spacing.sm),
        )

        JengaPullToRefresh(
            isRefreshing = state.isRefreshing,
            onRefresh = { send(SavedEvent.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoading -> LoadingGrid()
                state.visible.isEmpty() -> EmptySaved(state.filter)
                else -> SavedGrid(state = state, send = send)
            }
        }
    }
}

@Composable
private fun SavedGrid(state: SavedUiState, send: (SavedEvent) -> Unit) {
    val spacing = JengaTheme.spacing
    val now = System.currentTimeMillis()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing.md, end = spacing.md, bottom = spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = spacing.sm, bottom = spacing.xxs)
                    .semantics(mergeDescendants = true) { heading() },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val style = JengaTheme.typography.label
                val color = JengaTheme.colors.textMuted
                JengaText(text = stringResource(R.string.statuses_group_saved).uppercase(), style = style, color = color)
                JengaText(
                    text = pluralStringResource(R.plurals.statuses_item_count, state.visible.size, state.visible.size),
                    style = style,
                    color = color,
                )
            }
        }
        items(state.visible, key = { it.uri.toString() }) { item ->
            MediaTile(
                uri = item.uri,
                isVideo = item.isVideo,
                lastModified = item.dateMillis,
                isNew = false,
                // Everything here is saved; a tick on every tile would only add noise.
                isSaved = false,
                selecting = state.selecting,
                selected = item.uri.toString() in state.selectedIds,
                now = now,
                onClick = { send(SavedEvent.TileClicked(item)) },
                onLongClick = { send(SavedEvent.TileLongPressed(item)) },
                modifier = Modifier.animateItem(),
            )
        }
    }
}

@Composable
private fun LoadingGrid() {
    val spacing = JengaTheme.spacing
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        userScrollEnabled = false,
    ) {
        items(9) {
            Box(
                modifier = Modifier
                    .aspectRatio(0.76f)
                    .clip(RoundedCornerShape(14.dp))
                    .jengaShimmer(),
            )
        }
    }
}

@Composable
private fun EmptySaved(filter: SavedFilter) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(JengaTheme.spacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        JengaEmptyState(
            title = stringResource(
                when (filter) {
                    SavedFilter.All -> R.string.saved_empty_title
                    SavedFilter.Photos -> R.string.saved_empty_photos
                    SavedFilter.Videos -> R.string.saved_empty_videos
                },
            ),
            description = stringResource(R.string.saved_empty_body),
            icon = { JengaIcon(Icons.Outlined.Download, contentDescription = null) },
        )
    }
}
