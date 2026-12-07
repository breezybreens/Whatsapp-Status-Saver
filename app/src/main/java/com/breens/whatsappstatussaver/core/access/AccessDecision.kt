package com.breens.whatsappstatussaver.core.access

import android.os.Build

/** Pure decision behind [StatusAccess.check], kept free of Android types so it can be unit tested. */
internal sealed interface AccessDecision {
    data class UseTree(val treeUri: String) : AccessDecision
    data class UseDirectory(val path: String) : AccessDecision
    data object AskForFolder : AccessDecision
    data object AskForPermission : AccessDecision
    data object NotInstalled : AccessDecision
}

internal fun strategyFor(sdkInt: Int): AccessStrategy =
    if (sdkInt >= Build.VERSION_CODES.Q) AccessStrategy.FolderGrant else AccessStrategy.LegacyStorage

/**
 * @param persistedTree the tree we saved for this app, only if the system still holds its read grant.
 * @param existingDirectory the first legacy candidate directory that exists, if any.
 * @param fallbackDirectory where statuses will appear once the user views one (legacy only).
 */
internal fun decideAccess(
    sdkInt: Int,
    appInstalled: Boolean,
    persistedTree: String?,
    hasStoragePermission: Boolean,
    existingDirectory: String?,
    fallbackDirectory: String,
): AccessDecision = when (strategyFor(sdkInt)) {
    AccessStrategy.FolderGrant -> when {
        persistedTree != null -> AccessDecision.UseTree(persistedTree)
        appInstalled -> AccessDecision.AskForFolder
        else -> AccessDecision.NotInstalled
    }

    AccessStrategy.LegacyStorage -> when {
        !appInstalled && existingDirectory == null -> AccessDecision.NotInstalled
        !hasStoragePermission -> AccessDecision.AskForPermission
        else -> AccessDecision.UseDirectory(existingDirectory ?: fallbackDirectory)
    }
}
