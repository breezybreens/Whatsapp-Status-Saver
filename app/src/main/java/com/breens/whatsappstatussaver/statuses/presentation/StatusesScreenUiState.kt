package com.breens.whatsappstatussaver.statuses.presentation

import android.net.Uri
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.save.SaveNaming

/** The segmented control on the Statuses tab: *Photos n · Videos n · Saved*. */
enum class StatusTab(val analyticsKey: String) {
    Photos("images"),
    Videos("videos"),
    Saved("saved"),
}

/** One grid tile. */
data class StatusTile(
    val item: StatusItem,
    val isNew: Boolean,
    val isSaved: Boolean,
) {
    val id: String get() = item.uri.toString()
}

/** A titled run of tiles: Today / Yesterday / Older, or one flat section for Saved. */
data class TileSection(val group: DateGroup?, val tiles: List<StatusTile>)

data class StatusesScreenUiState(
    /** First load; shows the shimmer grid. */
    val isLoading: Boolean = true,
    /** Pull-to-refresh in progress; keeps the current grid on screen. */
    val isRefreshing: Boolean = false,
    /** Every status from every granted app, newest first. */
    val items: List<StatusItem> = emptyList(),
    /** Apps whose statuses were loaded; the app filter shows when there's more than one. */
    val loadedApps: Set<WhatsAppApp> = emptySet(),
    /** Null shows all apps. */
    val appFilter: WhatsAppApp? = null,
    val savedNames: Set<String> = emptySet(),
    val seenIds: Set<String> = emptySet(),
    val tab: StatusTab = StatusTab.Photos,
    val emptyReason: EmptyReason = EmptyReason.NoStatusesYet,
    /** Every granted folder failed to load; shows the error state with Retry. */
    val loadFailed: Boolean = false,
    val selecting: Boolean = false,
    val selectedIds: Set<String> = emptySet(),
    val isSaving: Boolean = false,
    /** The "Turn on" banner for new-status notifications (spec 2.7). */
    val showNotifyBanner: Boolean = false,
    /** Photo open in the temporary full-screen dialog, until the viewer lands (spec 2.2). */
) {
    private val inApp: List<StatusItem> = items.filter { appFilter == null || it.app == appFilter }

    val photoCount: Int get() = inApp.count { it.kind == MediaKind.Image }
    val videoCount: Int get() = inApp.count { it.kind == MediaKind.Video }
    val showAppFilter: Boolean get() = loadedApps.size > 1

    fun isSaved(item: StatusItem): Boolean = SaveNaming.displayName(item.name) in savedNames

    /** What the current tab shows, in grid order. */
    val tiles: List<StatusTile> = inApp
        .filter {
            when (tab) {
                StatusTab.Photos -> it.kind == MediaKind.Image
                StatusTab.Videos -> it.kind == MediaKind.Video
                StatusTab.Saved -> isSaved(it)
            }
        }
        .map { item ->
            val saved = isSaved(item)
            StatusTile(item = item, isNew = !saved && item.uri.toString() !in seenIds, isSaved = saved)
        }

    fun sections(now: Long): List<TileSection> =
        if (tab == StatusTab.Saved) {
            listOf(TileSection(group = null, tiles = tiles)).filter { it.tiles.isNotEmpty() }
        } else {
            tiles.groupBy { DateGroup.of(it.item.lastModified, now) }
                .toSortedMap()
                .map { (group, tiles) -> TileSection(group, tiles) }
        }

    val selectedItems: List<StatusItem> get() = items.filter { it.uri.toString() in selectedIds }
}

enum class EmptyReason {
    /** Access granted, but nothing viewed yet (or statuses expired). */
    NoStatusesYet,

    /** At least one WhatsApp app is installed, but the user hasn't granted folder access. */
    NeedsAccess,

    /** Neither WhatsApp nor WhatsApp Business is installed. */
    WhatsAppNotInstalled,
}
