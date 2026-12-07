package com.breens.whatsappstatussaver.core.saved

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.annotation.RequiresApi
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.SavedItem
import com.breens.whatsappstatussaver.core.save.SaveLocations
import com.breens.whatsappstatussaver.core.save.SaveNaming
import com.breens.whatsappstatussaver.core.save.SaveRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SavedRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val saveRepository: SaveRepository,
) : SavedRepository {

    override suspend fun list(): List<SavedItem> = withContext(Dispatchers.IO) {
        val items = MediaKind.entries.flatMap { kind ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) queryMediaStore(kind) else listDirectory(kind)
            } catch (_: Exception) {
                emptyList()
            }
        }
        items.sortedByDescending { it.dateMillis }
    }

    override suspend fun delete(uris: List<Uri>): Int = saveRepository.delete(uris)

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun queryMediaStore(kind: MediaKind): List<SavedItem> {
        val collection = SaveLocations.collection(kind)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATE_ADDED,
        )
        val items = mutableListOf<SavedItem>()
        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.IS_PENDING}=0",
            arrayOf(SaveNaming.relativePath(kind)),
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                items += SavedItem(
                    uri = ContentUris.withAppendedId(collection, cursor.getLong(0)),
                    name = name,
                    kind = kind,
                    mimeType = cursor.getString(2) ?: fallbackMime(kind),
                    // DATE_ADDED is in seconds.
                    dateMillis = cursor.getLong(3) * 1000,
                )
            }
        }
        return items
    }

    private fun listDirectory(kind: MediaKind): List<SavedItem> =
        SaveLocations.publicDirectory(kind).listFiles().orEmpty()
            .filter { it.isFile && !it.name.startsWith(".") }
            .map { file ->
                SavedItem(
                    uri = Uri.fromFile(file),
                    name = file.name,
                    kind = kind,
                    mimeType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase())
                        ?: fallbackMime(kind),
                    dateMillis = file.lastModified(),
                )
            }

    private fun fallbackMime(kind: MediaKind) = if (kind == MediaKind.Image) "image/*" else "video/*"
}
