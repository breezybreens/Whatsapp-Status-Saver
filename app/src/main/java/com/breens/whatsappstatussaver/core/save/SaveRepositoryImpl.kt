package com.breens.whatsappstatussaver.core.save

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.StatusItem
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileNotFoundException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SaveRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : SaveRepository {

    override suspend fun save(item: StatusItem): SaveResult = withContext(Dispatchers.IO) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveToMediaStore(item) else saveToPublicDirectory(item)
        } catch (e: Exception) {
            SaveResult.Failed(e::class.simpleName ?: "Exception")
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(item: StatusItem): SaveResult {
        val resolver = context.contentResolver
        val collection = when (item.kind) {
            MediaKind.Image -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            MediaKind.Video -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val name = SaveNaming.displayName(item.name)
        val relativePath = SaveNaming.relativePath(item.kind)

        findExisting(collection, name, relativePath)?.let { return SaveResult.AlreadySaved(it) }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
            if (item.lastModified > 0) put(MediaStore.MediaColumns.DATE_TAKEN, item.lastModified)
        }
        val target = resolver.insert(collection, values) ?: return SaveResult.Failed("insert")
        try {
            val output = resolver.openOutputStream(target) ?: throw FileNotFoundException("output")
            output.use { out ->
                val input = resolver.openInputStream(item.uri) ?: throw FileNotFoundException("input")
                input.use { it.copyTo(out) }
            }
            resolver.update(target, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            resolver.delete(target, null, null)
            throw e
        }
        return SaveResult.Saved(target)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun findExisting(collection: Uri, name: String, relativePath: String): Uri? {
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?"
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID),
            selection,
            arrayOf(name, relativePath),
            null,
        )?.use { cursor ->
            if (cursor.moveToFirst()) return ContentUris.withAppendedId(collection, cursor.getLong(0))
        }
        return null
    }

    /** Android 7–9: copy into Pictures/ or Movies/ (needs WRITE_EXTERNAL_STORAGE) and index it. */
    @Suppress("DEPRECATION")
    private fun saveToPublicDirectory(item: StatusItem): SaveResult {
        val base = Environment.getExternalStoragePublicDirectory(
            if (item.kind == MediaKind.Image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_MOVIES,
        )
        val dir = File(base, SaveNaming.FOLDER).apply { mkdirs() }
        val target = File(dir, SaveNaming.displayName(item.name))
        if (target.exists()) return SaveResult.AlreadySaved(Uri.fromFile(target))

        val input = context.contentResolver.openInputStream(item.uri) ?: return SaveResult.Failed("input")
        input.use { source -> target.outputStream().use { source.copyTo(it) } }
        MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf(item.mimeType), null)
        return SaveResult.Saved(Uri.fromFile(target))
    }
}
