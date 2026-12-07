package com.breens.whatsappstatussaver.statuses.presentation

import android.content.Intent
import android.net.Uri
import com.breens.whatsappstatussaver.core.access.AccessRequest
import com.breens.whatsappstatussaver.core.model.StatusItem

/** Actions from the UI to the ViewModel. */
sealed interface StatusesScreenUiEvents {
    data object Refresh : StatusesScreenUiEvents
    data object RetryAccess : StatusesScreenUiEvents
    data class FolderPicked(val treeUri: Uri?) : StatusesScreenUiEvents
    data class PermissionsResult(val allGranted: Boolean) : StatusesScreenUiEvents
    data class SaveMediaFile(val item: StatusItem) : StatusesScreenUiEvents
    data class ShareMediaFile(val item: StatusItem) : StatusesScreenUiEvents
    data class ChangeTab(val tab: Int) : StatusesScreenUiEvents
    data class OpenItem(val item: StatusItem) : StatusesScreenUiEvents
    data object CloseFullImage : StatusesScreenUiEvents
    data class ShowHelpInstructions(val show: Boolean) : StatusesScreenUiEvents
}

/** One-off effects from the ViewModel to the UI. */
sealed interface StatusesScreenEffect {
    data class ShowSnackBar(val message: String) : StatusesScreenEffect
    data class RequestAccess(val request: AccessRequest) : StatusesScreenEffect
    data class StartShare(val intent: Intent) : StatusesScreenEffect
    data class PlayVideo(val videoUri: Uri) : StatusesScreenEffect
}
