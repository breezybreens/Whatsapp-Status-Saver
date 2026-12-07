package com.breens.whatsappstatussaver.statuses.presentation

import android.net.Uri
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.StatusItem

data class StatusesScreenUiState(
    val isLoading: Boolean = true,
    /** Every status from every granted app, newest first. */
    val items: List<StatusItem> = emptyList(),
    val emptyReason: EmptyReason = EmptyReason.NoStatusesYet,
    val savingImage: Boolean = false,
    val imageSavedSuccessfully: Boolean = false,
    val selectedTab: Int = 0,
    val tabs: List<TabItem> = tabList,
    val showFullImageDialog: Boolean = false,
    val imageUriClicked: Uri? = null,
    val helpInstructionsIsDialogOpen: Boolean = false,
) {
    val selectedKind: MediaKind get() = if (selectedTab == 0) MediaKind.Image else MediaKind.Video

    /** What the current tab shows. */
    val media: List<StatusItem> get() = items.filter { it.kind == selectedKind }
}

enum class EmptyReason {
    /** Access granted, but nothing viewed yet (or statuses expired). */
    NoStatusesYet,

    /** At least one WhatsApp app is installed, but the user hasn't granted folder access. */
    NeedsAccess,

    /** Neither WhatsApp nor WhatsApp Business is installed. */
    WhatsAppNotInstalled,
}

val tabList = listOf(
    TabItem(0, "Images"),
    TabItem(1, "Videos"),
)

data class TabItem(
    val index: Int,
    val title: String,
)
