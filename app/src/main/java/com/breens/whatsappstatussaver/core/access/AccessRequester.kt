package com.breens.whatsappstatussaver.core.access

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState

/**
 * Launches whatever an [AccessRequest] needs: the system folder picker (Android 10+) or the
 * storage permission dialog (Android 7–9), and reports the result back.
 */
@Composable
fun rememberAccessRequester(
    onFolderPicked: (Uri?) -> Unit,
    onPermissionsResult: (allGranted: Boolean) -> Unit,
): (AccessRequest) -> Unit {
    val currentOnFolderPicked by rememberUpdatedState(onFolderPicked)
    val currentOnPermissionsResult by rememberUpdatedState(onPermissionsResult)
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) {
        currentOnFolderPicked(it)
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        currentOnPermissionsResult(results.isNotEmpty() && results.values.all { it })
    }
    return remember(folderPicker, permissionLauncher) {
        { request ->
            when (request) {
                is AccessRequest.FolderPicker -> try {
                    folderPicker.launch(request.initialUri)
                } catch (_: ActivityNotFoundException) {
                    // Some trimmed-down ROMs ship without the system file picker.
                    currentOnFolderPicked(null)
                }

                is AccessRequest.RuntimePermissions -> permissionLauncher.launch(request.permissions.toTypedArray())
            }
        }
    }
}
