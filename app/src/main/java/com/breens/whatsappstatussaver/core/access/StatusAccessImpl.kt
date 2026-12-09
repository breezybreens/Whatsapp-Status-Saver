package com.breens.whatsappstatussaver.core.access

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class StatusAccessImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val preferences: PreferencesRepository,
) : StatusAccess {

    private val sdkInt = Build.VERSION.SDK_INT

    override val strategy: AccessStrategy = strategyFor(sdkInt)

    override suspend fun check(app: WhatsAppApp): AccessState = withContext(Dispatchers.IO) {
        migrateLegacyTree()
        val legacyDirs = legacyDirectories(app)
        val decision = decideAccess(
            sdkInt = sdkInt,
            appInstalled = isInstalled(app),
            persistedTree = preferences.treeUri(app)?.takeIf(::isStillGranted),
            hasStoragePermission = hasStoragePermission(),
            existingDirectory = legacyDirs.firstOrNull { it.isDirectory }?.absolutePath,
            fallbackDirectory = legacyDirs.first().absolutePath,
        )
        when (decision) {
            is AccessDecision.UseTree -> AccessState.Granted(app, StatusLocation.Tree(decision.treeUri.toUri()))

            is AccessDecision.UseDirectory -> AccessState.Granted(app, StatusLocation.Directory(decision.path))

            AccessDecision.AskForFolder -> AccessState.NeedsGrant(app, AccessRequest.FolderPicker(pickerUri(app)))

            AccessDecision.AskForPermission -> AccessState.NeedsGrant(
                app,
                AccessRequest.RuntimePermissions(storagePermissions),
            )

            AccessDecision.NotInstalled -> AccessState.AppNotInstalled(app)
        }
    }

    override suspend fun onFolderPicked(app: WhatsAppApp, treeUri: Uri?): GrantResult {
        if (treeUri == null) return GrantResult.Cancelled
        val treeId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return GrantResult.WrongFolder
        if (!StatusFolders.isStatusesTree(app, treeId)) return GrantResult.WrongFolder

        runCatching {
            context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }.onFailure { return GrantResult.Denied }
        preferences.setTreeUri(app, treeUri.toString())
        return GrantResult.Granted(AccessState.Granted(app, StatusLocation.Tree(treeUri)))
    }

    override suspend fun onPermissionsResult(app: WhatsAppApp, allGranted: Boolean): GrantResult {
        if (!allGranted) return GrantResult.Denied
        return when (val state = check(app)) {
            is AccessState.Granted -> GrantResult.Granted(state)
            else -> GrantResult.Denied
        }
    }

    override suspend fun forget(app: WhatsAppApp) {
        val saved = preferences.treeUri(app) ?: return
        runCatching {
            context.contentResolver.releasePersistableUriPermission(
                saved.toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        preferences.setTreeUri(app, null)
    }

    /** 1.x stored one tree URI under a shared key. Keep it if it is still a valid WhatsApp grant. */
    private suspend fun migrateLegacyTree() {
        val legacy = preferences.legacyTreeUri() ?: return
        val treeId = runCatching { DocumentsContract.getTreeDocumentId(legacy.toUri()) }.getOrNull()
        val app = treeId?.let(StatusFolders::appForTree)
        if (app != null && preferences.treeUri(app) == null && isStillGranted(legacy)) {
            preferences.setTreeUri(app, legacy)
        }
        preferences.clearLegacyTreeUri()
    }

    private fun isStillGranted(treeUri: String): Boolean =
        context.contentResolver.persistedUriPermissions.any { it.uri.toString() == treeUri && it.isReadPermission }

    private fun isInstalled(app: WhatsAppApp): Boolean = try {
        context.packageManager.getPackageInfo(app.packageName, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun hasStoragePermission(): Boolean = storagePermissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

    @Suppress("DEPRECATION") // Only used below Android 10, where it is the supported API.
    private fun legacyDirectories(app: WhatsAppApp): List<File> {
        val root = Environment.getExternalStorageDirectory()
        return StatusFolders.relativePaths(app).map { File(root, it) }
    }

    private fun pickerUri(app: WhatsAppApp): Uri = DocumentsContract.buildDocumentUri(
        StatusFolders.EXTERNAL_STORAGE_AUTHORITY,
        StatusFolders.pickerDocumentId(app),
    )

    private companion object {
        /** WRITE implies READ on these versions; we need WRITE to save into Pictures/Movies. */
        val storagePermissions = listOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        )
    }
}
