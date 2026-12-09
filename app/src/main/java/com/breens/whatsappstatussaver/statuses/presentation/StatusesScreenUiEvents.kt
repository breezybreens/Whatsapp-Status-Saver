package com.breens.whatsappstatussaver.statuses.presentation

import android.content.Intent
import android.net.Uri
import com.breens.whatsappstatussaver.core.access.AccessRequest
import com.breens.whatsappstatussaver.core.design.UiText
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp

/** Actions from the UI to the ViewModel. */
sealed interface StatusesScreenUiEvents {
    /** Screen resumed (first show, or back from WhatsApp): reload quietly. */
    data object Resume : StatusesScreenUiEvents

    /** Pull-to-refresh or Retry. */
    data object Refresh : StatusesScreenUiEvents
    data object RetryAccess : StatusesScreenUiEvents
    data class FolderPicked(val treeUri: Uri?) : StatusesScreenUiEvents
    data class PermissionsResult(val allGranted: Boolean) : StatusesScreenUiEvents
    data class ChangeTab(val tab: StatusTab) : StatusesScreenUiEvents
    data class ChangeAppFilter(val app: WhatsAppApp?) : StatusesScreenUiEvents
    data class TileClicked(val item: StatusItem) : StatusesScreenUiEvents
    data class TileLongPressed(val item: StatusItem) : StatusesScreenUiEvents
    data object ToggleSelectionMode : StatusesScreenUiEvents
    data object ExitSelection : StatusesScreenUiEvents
    data object SaveSelected : StatusesScreenUiEvents
    data object ShareSelected : StatusesScreenUiEvents
    data class UndoSave(val uris: List<Uri>) : StatusesScreenUiEvents

    /** The notify banner is on screen; tracked once per screen. */
    data object NotifyBannerShown : StatusesScreenUiEvents

    /** Notifications are allowed (the screen asked for the permission): turn the feature on. */
    data object TurnOnNotifications : StatusesScreenUiEvents
    data object DismissNotifyBanner : StatusesScreenUiEvents
}

/** One-off effects from the ViewModel to the UI. */
sealed interface StatusesScreenEffect {
    data class ShowMessage(val message: UiText, val isError: Boolean = false) : StatusesScreenEffect

    /** Items were saved; offer Undo, which deletes [savedUris]. */
    data class ShowSaved(val message: UiText, val savedUris: List<Uri>) : StatusesScreenEffect
    data class RequestAccess(val request: AccessRequest) : StatusesScreenEffect
    data class StartShare(val intent: Intent) : StatusesScreenEffect

    /** Open the viewer on [index] of the queue the ViewModel just filled. */
    data class OpenViewer(val index: Int) : StatusesScreenEffect
}
