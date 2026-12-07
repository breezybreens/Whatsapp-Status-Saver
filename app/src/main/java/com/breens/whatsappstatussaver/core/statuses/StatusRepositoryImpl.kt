package com.breens.whatsappstatussaver.core.statuses

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.util.Log
import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.access.StatusLocation
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class StatusRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : StatusRepository {

    private data class Entry(
        val uri: Uri,
        val name: String,
        val mimeType: String?,
        val lastModified: Long,
        val size: Long,
    )

    override suspend fun load(access: AccessState.Granted): StatusLoadResult = withContext(Dispatchers.IO) {
        val entries = try {
            when (val location = access.location) {
                is StatusLocation.Tree -> listTree(location.uri)
                is StatusLocation.Directory -> listDirectory(location.path)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Lost access to ${access.app} statuses", e)
            return@withContext StatusLoadResult.AccessLost
        } catch (e: IllegalArgumentException) {
            // Thrown by DocumentsProvider when the granted folder no longer exists.
            Log.w(TAG, "${access.app} statuses folder is gone", e)
            return@withContext StatusLoadResult.AccessLost
        }
        StatusLoadResult.Loaded(entries.toItems(access.app))
    }

    /** Queries the tree's children in one call, much faster than DocumentFile.listFiles(). */
    private fun listTree(treeUri: Uri): List<Entry> {
        val treeId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, treeId)
        val projection = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_SIZE,
        )
        val cursor = context.contentResolver.query(childrenUri, projection, null, null, null)
            ?: throw SecurityException("No access to $treeUri")
        return cursor.use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Entry(
                            uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, c.getString(0)),
                            name = c.getStringOrNull(1).orEmpty(),
                            mimeType = c.getStringOrNull(2),
                            lastModified = c.getLongOrZero(3),
                            size = c.getLongOrZero(4),
                        ),
                    )
                }
            }
        }
    }

    private fun listDirectory(path: String): List<Entry> {
        val dir = File(path)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles().orEmpty().filter { it.isFile }.map { file ->
            Entry(Uri.fromFile(file), file.name, mimeType = null, file.lastModified(), file.length())
        }
    }

    private fun List<Entry>.toItems(app: WhatsAppApp): List<StatusItem> =
        MediaClassifier.classifyAll(this, Entry::name, Entry::mimeType, Entry::lastModified)
            .map { (entry, classification) ->
                StatusItem(
                    uri = entry.uri,
                    name = entry.name,
                    kind = classification.kind,
                    mimeType = classification.mimeType,
                    app = app,
                    lastModified = entry.lastModified,
                    sizeBytes = entry.size,
                )
            }

    private companion object {
        const val TAG = "StatusRepository"
    }

    private fun Cursor.getStringOrNull(index: Int): String? = if (isNull(index)) null else getString(index)
    private fun Cursor.getLongOrZero(index: Int): Long = if (isNull(index)) 0L else getLong(index)
}
