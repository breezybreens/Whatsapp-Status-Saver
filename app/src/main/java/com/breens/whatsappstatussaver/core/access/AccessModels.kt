package com.breens.whatsappstatussaver.core.access

import android.net.Uri
import com.breens.whatsappstatussaver.core.model.WhatsAppApp

/** How the app reads a status folder. */
sealed interface StatusLocation {
    /** A storage-access-framework tree the user granted (Android 10+). */
    data class Tree(val uri: Uri) : StatusLocation

    /** A plain directory, read with the storage permission (Android 7–9). */
    data class Directory(val path: String) : StatusLocation
}

/** What we need the user to do before we can read an app's statuses. */
sealed interface AccessRequest {
    data class RuntimePermissions(val permissions: List<String>) : AccessRequest

    /** Open the system folder picker on [initialUri] and let the user tap "Use this folder". */
    data class FolderPicker(val initialUri: Uri) : AccessRequest
}

sealed interface AccessState {
    val app: WhatsAppApp

    data class Granted(override val app: WhatsAppApp, val location: StatusLocation) : AccessState
    data class NeedsGrant(override val app: WhatsAppApp, val request: AccessRequest) : AccessState
    data class AppNotInstalled(override val app: WhatsAppApp) : AccessState
}

sealed interface GrantResult {
    data class Granted(val state: AccessState.Granted) : GrantResult

    /** The user picked a folder, but not this app's `.Statuses` folder. */
    data object WrongFolder : GrantResult
    data object Cancelled : GrantResult
    data object Denied : GrantResult
}

enum class AccessStrategy(val analyticsKey: String) {
    /** Storage access framework folder grant, Android 10+. */
    FolderGrant("saf"),

    /** READ/WRITE_EXTERNAL_STORAGE and direct file access, Android 7–9. */
    LegacyStorage("legacy"),
}

interface StatusAccess {
    val strategy: AccessStrategy

    suspend fun check(app: WhatsAppApp): AccessState

    /** Handle the tree returned by the system folder picker (null when cancelled). */
    suspend fun onFolderPicked(app: WhatsAppApp, treeUri: Uri?): GrantResult

    /** Handle the runtime permission dialog result (Android 7–9). */
    suspend fun onPermissionsResult(app: WhatsAppApp, allGranted: Boolean): GrantResult

    /** Forget a folder grant that stopped working (WhatsApp reinstalled, user revoked it). */
    suspend fun forget(app: WhatsAppApp)
}
