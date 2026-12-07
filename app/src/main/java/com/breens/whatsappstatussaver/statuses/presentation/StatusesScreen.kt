package com.breens.whatsappstatussaver.statuses.presentation

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.HideImage
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.access.AccessRequest
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.statuses.presentation.components.FulImageDialog
import com.breens.whatsappstatussaver.statuses.presentation.components.StatusTileView
import io.github.joelkanyi.jenga.component.button.JengaButton
import io.github.joelkanyi.jenga.component.button.JengaButtonVariant
import io.github.joelkanyi.jenga.component.button.JengaIconButton
import io.github.joelkanyi.jenga.component.button.JengaIconButtonVariant
import io.github.joelkanyi.jenga.component.chip.JengaChip
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarDuration
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarHost
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarResult
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarTone
import io.github.joelkanyi.jenga.component.feedback.rememberJengaSnackbarHostState
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.menu.JengaDropdownMenu
import io.github.joelkanyi.jenga.component.menu.JengaDropdownMenuItem
import io.github.joelkanyi.jenga.component.progress.jengaShimmer
import io.github.joelkanyi.jenga.component.refresh.JengaPullToRefresh
import io.github.joelkanyi.jenga.component.scaffold.JengaScaffold
import io.github.joelkanyi.jenga.component.state.JengaEmptyState
import io.github.joelkanyi.jenga.component.state.JengaErrorState
import io.github.joelkanyi.jenga.component.tabs.JengaSegmentedControl
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme
import kotlinx.coroutines.launch

/**
 * The Statuses tab (spec 2.1 R2–R6).
 *
 * @param onSelectionModeChange tells the app shell to hide the bottom navigation while the
 *   selection bar is showing.
 */
@Composable
fun StatusesScreen(
    viewModel: StatusesViewModel,
    playVideo: (Uri) -> Unit,
    onSelectionModeChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val snackbarHostState = rememberJengaSnackbarHostState()
    val state by viewModel.statusesScreenUiState.collectAsStateWithLifecycle()

    // Android 10+: system folder picker, opened on the app's .Statuses folder.
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        viewModel.sendEvent(StatusesScreenUiEvents.FolderPicked(treeUri))
    }

    // Android 7–9: storage permission.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.sendEvent(StatusesScreenUiEvents.PermissionsResult(allGranted = results.isNotEmpty() && results.values.all { it }))
    }

    // First show, and every return from WhatsApp (spec 2.1 R6).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.sendEvent(StatusesScreenUiEvents.Resume)
    }

    val currentPlayVideo by rememberUpdatedState(playVideo)
    // Resolve effect copy against the current configuration (language).
    val resources = context.resources
    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                // showSnackbar suspends until dismissed; don't let it hold up later effects.
                is StatusesScreenEffect.ShowMessage -> launch {
                    snackbarHostState.showSnackbar(
                        message = effect.message.asString(resources),
                        tone = if (effect.isError) JengaSnackbarTone.Error else JengaSnackbarTone.Neutral,
                    )
                }
                is StatusesScreenEffect.ShowSaved -> launch {
                    val result = snackbarHostState.showSnackbar(
                        message = effect.message.asString(resources),
                        tone = JengaSnackbarTone.Success,
                        actionLabel = resources.getString(R.string.action_undo),
                        duration = JengaSnackbarDuration.Long,
                    )
                    if (result == JengaSnackbarResult.ActionPerformed) {
                        viewModel.sendEvent(StatusesScreenUiEvents.UndoSave(effect.savedUris))
                    }
                }
                is StatusesScreenEffect.RequestAccess -> when (val request = effect.request) {
                    is AccessRequest.FolderPicker -> try {
                        folderPicker.launch(request.initialUri)
                    } catch (_: ActivityNotFoundException) {
                        // Some trimmed-down ROMs ship without the system file picker.
                        viewModel.sendEvent(StatusesScreenUiEvents.FolderPicked(null))
                    }
                    is AccessRequest.RuntimePermissions -> permissionLauncher.launch(request.permissions.toTypedArray())
                }
                is StatusesScreenEffect.StartShare -> context.startActivity(effect.intent)
                is StatusesScreenEffect.PlayVideo -> currentPlayVideo(effect.videoUri)
            }
        }
    }

    val currentOnSelectionModeChange by rememberUpdatedState(onSelectionModeChange)
    LaunchedEffect(state.selecting) { currentOnSelectionModeChange(state.selecting) }
    DisposableEffect(Unit) { onDispose { currentOnSelectionModeChange(false) } }
    BackHandler(enabled = state.selecting) { viewModel.sendEvent(StatusesScreenUiEvents.ExitSelection) }

    state.fullImage?.let { uri ->
        FulImageDialog(imageUri = uri, closeDialog = { viewModel.sendEvent(StatusesScreenUiEvents.CloseFullImage) })
    }

    JengaScaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { JengaSnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (state.selecting) {
                SelectionBar(
                    count = state.selectedIds.size,
                    saving = state.isSaving,
                    onCancel = { viewModel.sendEvent(StatusesScreenUiEvents.ExitSelection) },
                    onShare = { viewModel.sendEvent(StatusesScreenUiEvents.ShareSelected) },
                    onSave = { viewModel.sendEvent(StatusesScreenUiEvents.SaveSelected) },
                )
            }
        },
    ) { padding ->
        StatusesContent(
            state = state,
            sendEvent = viewModel::sendEvent,
            openWhatsApp = { openWhatsApp(context, state.loadedApps) },
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
private fun StatusesContent(
    state: StatusesScreenUiState,
    sendEvent: (StatusesScreenUiEvents) -> Unit,
    openWhatsApp: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val spacing = JengaTheme.spacing
    Column(modifier = modifier.fillMaxSize()) {
        Header(state = state, sendEvent = sendEvent)

        val showTabs = !state.isLoading && state.items.isNotEmpty()
        if (showTabs) {
            JengaSegmentedControl(
                selectedIndex = state.tab.ordinal,
                segments = listOf(
                    stringResource(R.string.statuses_tab_photos, state.photoCount),
                    stringResource(R.string.statuses_tab_videos, state.videoCount),
                    stringResource(R.string.statuses_tab_saved),
                ),
                onSelect = { sendEvent(StatusesScreenUiEvents.ChangeTab(StatusTab.entries[it])) },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.md)
                    .padding(bottom = spacing.sm),
            )
        }

        JengaPullToRefresh(
            isRefreshing = state.isRefreshing,
            onRefresh = { sendEvent(StatusesScreenUiEvents.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            when {
                state.isLoading -> ShimmerGrid()
                state.loadFailed -> CenteredScrollable {
                    JengaErrorState(
                        title = stringResource(R.string.statuses_error_title),
                        description = stringResource(R.string.statuses_error_body),
                        icon = { JengaIcon(Icons.Outlined.CloudOff, contentDescription = null) },
                        actionLabel = stringResource(R.string.action_retry),
                        onAction = { sendEvent(StatusesScreenUiEvents.Refresh) },
                    )
                }
                state.items.isEmpty() -> CenteredScrollable {
                    NoStatusesState(reason = state.emptyReason, sendEvent = sendEvent, openWhatsApp = openWhatsApp)
                }
                state.tiles.isEmpty() -> CenteredScrollable { EmptyTabState(tab = state.tab) }
                else -> StatusesGrid(state = state, sendEvent = sendEvent)
            }
        }
    }
}

@Composable
private fun Header(state: StatusesScreenUiState, sendEvent: (StatusesScreenUiEvents) -> Unit) {
    val spacing = JengaTheme.spacing
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = spacing.lg, end = spacing.sm, top = spacing.md, bottom = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.xs),
    ) {
        JengaText(
            text = stringResource(R.string.nav_statuses),
            style = JengaTheme.typography.headingMedium,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        if (state.showAppFilter) AppFilter(selected = state.appFilter, sendEvent = sendEvent)
        if (state.tiles.isNotEmpty() || state.selecting) {
            JengaIconButton(
                onClick = { sendEvent(StatusesScreenUiEvents.ToggleSelectionMode) },
                variant = if (state.selecting) JengaIconButtonVariant.Tonal else JengaIconButtonVariant.Standard,
            ) {
                JengaIcon(Icons.Outlined.CheckBox, contentDescription = stringResource(R.string.statuses_select))
            }
        }
    }
}

@Composable
private fun AppFilter(selected: WhatsAppApp?, sendEvent: (StatusesScreenUiEvents) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val options = listOf(null) + WhatsAppApp.entries
    val label = appLabel(selected)
    Box {
        JengaChip(
            label = label,
            selected = false,
            onClick = { expanded = true },
            trailingContent = { JengaIcon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, size = 16.dp) },
            modifier = Modifier.semantics(mergeDescendants = true) {},
        )
        JengaDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { app ->
                JengaDropdownMenuItem(
                    text = appLabel(app),
                    onClick = {
                        expanded = false
                        sendEvent(StatusesScreenUiEvents.ChangeAppFilter(app))
                    },
                )
            }
        }
    }
}

@Composable
private fun appLabel(app: WhatsAppApp?): String = stringResource(
    when (app) {
        null -> R.string.statuses_filter_all
        WhatsAppApp.WhatsApp -> R.string.statuses_filter_whatsapp
        WhatsAppApp.Business -> R.string.statuses_filter_business
    },
)

@Composable
private fun StatusesGrid(state: StatusesScreenUiState, sendEvent: (StatusesScreenUiEvents) -> Unit) {
    val spacing = JengaTheme.spacing
    // Re-read on every recomposition (each refresh), so "12 minutes ago" stays roughly current.
    val now = System.currentTimeMillis()
    val sections = state.sections(now)
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = spacing.md, end = spacing.md, bottom = spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        sections.forEach { section ->
            item(key = "header-${section.group}", span = { GridItemSpan(maxLineSpan) }) {
                SectionHeader(section)
            }
            items(section.tiles, key = { it.id }) { tile ->
                StatusTileView(
                    tile = tile,
                    selecting = state.selecting,
                    selected = tile.id in state.selectedIds,
                    now = now,
                    onClick = { sendEvent(StatusesScreenUiEvents.TileClicked(tile.item)) },
                    onLongClick = { sendEvent(StatusesScreenUiEvents.TileLongPressed(tile.item)) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(section: TileSection) {
    val title = stringResource(
        when (section.group) {
            DateGroup.Today -> R.string.statuses_group_today
            DateGroup.Yesterday -> R.string.statuses_group_yesterday
            DateGroup.Older -> R.string.statuses_group_older
            null -> R.string.statuses_group_saved
        },
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = JengaTheme.spacing.sm, bottom = JengaTheme.spacing.xxs)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val style = JengaTheme.typography.label
        val color = JengaTheme.colors.textMuted
        JengaText(text = title.uppercase(), style = style, color = color)
        JengaText(
            text = pluralStringResource(R.plurals.statuses_item_count, section.tiles.size, section.tiles.size),
            style = style,
            color = color,
        )
    }
}

@Composable
private fun ShimmerGrid() {
    val spacing = JengaTheme.spacing
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 104.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        userScrollEnabled = false,
    ) {
        items(12) {
            Box(
                modifier = Modifier
                    .aspectRatio(0.76f)
                    .clip(RoundedCornerShape(14.dp))
                    .jengaShimmer(),
            )
        }
    }
}

/** Pull-to-refresh needs a scrollable child, even for an empty state. */
@Composable
private fun CenteredScrollable(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(JengaTheme.spacing.lg),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun NoStatusesState(reason: EmptyReason, sendEvent: (StatusesScreenUiEvents) -> Unit, openWhatsApp: () -> Unit) {
    when (reason) {
        EmptyReason.NoStatusesYet -> JengaEmptyState(
            title = stringResource(R.string.statuses_empty_none_title),
            description = stringResource(R.string.statuses_empty_none_body),
            icon = { JengaIcon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
            actionLabel = stringResource(R.string.statuses_open_whatsapp),
            onAction = openWhatsApp,
        )
        EmptyReason.NeedsAccess -> JengaEmptyState(
            title = stringResource(R.string.statuses_empty_access_title),
            description = stringResource(R.string.statuses_empty_access_body),
            icon = { JengaIcon(Icons.Outlined.FolderOpen, contentDescription = null) },
            actionLabel = stringResource(R.string.statuses_allow_access),
            onAction = { sendEvent(StatusesScreenUiEvents.RetryAccess) },
            actionVariant = JengaButtonVariant.Primary,
        )
        EmptyReason.WhatsAppNotInstalled -> JengaEmptyState(
            title = stringResource(R.string.statuses_empty_missing_title),
            description = stringResource(R.string.statuses_empty_missing_body),
            icon = { JengaIcon(Icons.Outlined.HideImage, contentDescription = null) },
        )
    }
}

@Composable
private fun EmptyTabState(tab: StatusTab) {
    when (tab) {
        StatusTab.Photos -> JengaEmptyState(
            title = stringResource(R.string.statuses_empty_photos),
            description = stringResource(R.string.statuses_empty_none_body),
            icon = { JengaIcon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
        )
        StatusTab.Videos -> JengaEmptyState(
            title = stringResource(R.string.statuses_empty_videos),
            description = stringResource(R.string.statuses_empty_none_body),
            icon = { JengaIcon(Icons.Outlined.PhotoLibrary, contentDescription = null) },
        )
        StatusTab.Saved -> JengaEmptyState(
            title = stringResource(R.string.saved_empty_title),
            description = stringResource(R.string.statuses_empty_saved_body),
            icon = { JengaIcon(Icons.Outlined.Download, contentDescription = null) },
        )
    }
}

/** Replaces the bottom navigation while selecting (spec 2.1 R4). */
@Composable
private fun SelectionBar(count: Int, saving: Boolean, onCancel: () -> Unit, onShare: () -> Unit, onSave: () -> Unit) {
    val spacing = JengaTheme.spacing
    val divider = JengaTheme.colors.border
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(JengaTheme.colors.surface)
            .drawBehind { drawLine(divider, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        JengaIconButton(onClick = onCancel) {
            JengaIcon(Icons.Rounded.Close, contentDescription = stringResource(R.string.statuses_cancel_selection))
        }
        JengaText(
            text = pluralStringResource(R.plurals.statuses_selected_count, count, count),
            style = JengaTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        JengaButton(text = stringResource(R.string.statuses_share), onClick = onShare, variant = JengaButtonVariant.Outline)
        JengaButton(text = stringResource(R.string.statuses_save_all), onClick = onSave, loading = saving)
    }
}

private fun openWhatsApp(context: Context, loaded: Set<WhatsAppApp>) {
    val candidates = loaded.ifEmpty { WhatsAppApp.entries.toSet() }
    val intent = candidates.firstNotNullOfOrNull { context.packageManager.getLaunchIntentForPackage(it.packageName) }
        ?: return
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // Uninstalled between the lookup and the launch.
    }
}
