package com.breens.whatsappstatussaver.watcher

import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.os.FileObserver
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import com.breens.whatsappstatussaver.core.access.StatusLocation
import java.io.File

/**
 * Calls [onChange] when files are added to one status folder, until [close]d (spec 2.7 R1).
 */
sealed interface FolderWatch : AutoCloseable {

    companion object {
        /** Null if the folder can't be watched right now (access lost, folder missing). */
        fun start(context: Context, location: StatusLocation, onChange: () -> Unit): FolderWatch? = runCatching {
            when (location) {
                is StatusLocation.Tree -> TreeWatch(context, location, onChange)
                is StatusLocation.Directory -> DirectoryWatch(location, onChange)
            }
        }.getOrNull()
    }
}

/**
 * A folder granted through the storage access framework. The system's storage provider only
 * watches a folder while a query of its children is open, so we keep one open and listen to it.
 */
private class TreeWatch(context: Context, location: StatusLocation.Tree, private val onChange: () -> Unit) :
    FolderWatch {

    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = this@TreeWatch.onChange()
    }

    private val cursor: Cursor = run {
        val treeId = DocumentsContract.getTreeDocumentId(location.uri)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(location.uri, treeId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
        checkNotNull(context.contentResolver.query(children, projection, null, null, null)) { "No access" }
    }.also { it.registerContentObserver(observer) }

    override fun close() {
        runCatching { cursor.unregisterContentObserver(observer) }
        cursor.close()
    }
}

/** Android 7–9: a plain directory, read with the storage permission. */
private class DirectoryWatch(location: StatusLocation.Directory, onChange: () -> Unit) : FolderWatch {

    private val observer = fileObserver(File(location.path), FileObserver.CLOSE_WRITE or FileObserver.MOVED_TO) {
        onChange()
    }
        .also { it.startWatching() }

    override fun close() = observer.stopWatching()

    private companion object {
        @Suppress("DEPRECATION") // The File constructor needs API 29; this class only runs below 29.
        fun fileObserver(dir: File, mask: Int, onEvent: () -> Unit): FileObserver =
            object : FileObserver(dir.absolutePath, mask) {
                override fun onEvent(event: Int, path: String?) = onEvent()
            }
    }
}
