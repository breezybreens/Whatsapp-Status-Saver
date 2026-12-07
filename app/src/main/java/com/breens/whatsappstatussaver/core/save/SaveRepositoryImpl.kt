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

    override suspend fun savedNames(): Set<String> = withContext(Dispatchers.IO) {
        try {
            val names = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaKind.entries.flatMap { kind -> mediaStoreFiles(kind).map { it.second } }
            } else {
                MediaKind.entries.flatMap { kind -> publicDirectory(kind).list()?.toList().orEmpty() }
            }
            names.mapTo(mutableSetOf(), SaveNaming::baseName)
        } catch (_: Exception) {
            emptySet()
        }
    }

    override suspend fun delete(uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        uris.count { uri ->
            try {
                if (uri.scheme == "file") {
                    val path = uri.path ?: return@count false
                    File(path).delete().also { deleted ->
                        if (deleted) MediaScannerConnection.scanFile(context, arrayOf(path), null, null)
                    }
                } else {
                    // We own these MediaStore rows, so no user consent is needed to delete them.
                    context.contentResolver.delete(uri, null, null) > 0
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    /**
     * Our saved files of [kind] as (uri, display name). Without a media read permission
     * MediaStore only returns rows this install created, so files saved before a reinstall
     * are missing here.
     */
    @RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaStoreFiles(kind: MediaKind): List<Pair<Uri, String>> {
        val collection = collection(kind)
        val files = mutableListOf<Pair<Uri, String>>()
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=?",
            arrayOf(SaveNaming.relativePath(kind)),
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val name = cursor.getString(1) ?: continue
                files += ContentUris.withAppendedId(collection, cursor.getLong(0)) to name
            }
        }
        return files
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun collection(kind: MediaKind): Uri = when (kind) {
        MediaKind.Image -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        MediaKind.Video -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    }

    @Suppress("DEPRECATION")
    private fun publicDirectory(kind: MediaKind): File = File(
        Environment.getExternalStoragePublicDirectory(
            if (kind == MediaKind.Image) Environment.DIRECTORY_PICTURES else Environment.DIRECTORY_MOVIES,
        ),
        SaveNaming.FOLDER,
    )

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(item: StatusItem): SaveResult {
        val resolver = context.contentResolver
        val collection = collection(item.kind)
        val name = SaveNaming.displayName(item.name)
        val relativePath = SaveNaming.relativePath(item.kind)

        findExisting(item.kind, name)?.let { return SaveResult.AlreadySaved(it) }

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
    private fun findExisting(kind: MediaKind, name: String): Uri? =
        mediaStoreFiles(kind).firstOrNull { (_, savedName) -> SaveNaming.baseName(savedName) == name }?.first

    /** Android 7–9: copy into Pictures/ or Movies/ (needs WRITE_EXTERNAL_STORAGE) and index it. */
    private fun saveToPublicDirectory(item: StatusItem): SaveResult {
        val dir = publicDirectory(item.kind).apply { mkdirs() }
        val target = File(dir, SaveNaming.displayName(item.name))
        if (target.exists()) return SaveResult.AlreadySaved(Uri.fromFile(target))

        val input = context.contentResolver.openInputStream(item.uri) ?: return SaveResult.Failed("input")
        input.use { source -> target.outputStream().use { source.copyTo(it) } }
        MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf(item.mimeType), null)
        return SaveResult.Saved(Uri.fromFile(target))
    }
}
