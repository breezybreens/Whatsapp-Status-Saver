package com.breens.whatsappstatussaver.watcher

import androidx.core.net.toUri
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp

/**
 * A status carried by a notification action. Notification intents and WorkManager input can only
 * hold simple values, so each one travels as a single string (see [encode] / [decode]).
 */
data class NotifiedStatus(
    val uri: String,
    val name: String,
    val kind: MediaKind,
    val mimeType: String,
    val app: WhatsAppApp,
    val lastModified: Long,
) {
    /** Key used in the watcher snapshot. File names are unique within one app's folder. */
    val key: String get() = keyOf(app, name)

    fun toStatusItem(): StatusItem = StatusItem(
        uri = uri.toUri(),
        name = name,
        kind = kind,
        mimeType = mimeType,
        app = app,
        lastModified = lastModified,
        sizeBytes = 0,
    )

    /** Tab-separated, URI last: file names and MIME types never contain tabs, a URI might in theory. */
    fun encode(): String = listOf(kind.analyticsKey, app.analyticsKey, lastModified, mimeType, name, uri)
        .joinToString(SEPARATOR)

    companion object {
        private const val SEPARATOR = "\t"

        fun keyOf(app: WhatsAppApp, name: String): String = "${app.analyticsKey}/$name"

        fun of(item: StatusItem) = NotifiedStatus(
            uri = item.uri.toString(),
            name = item.name,
            kind = item.kind,
            mimeType = item.mimeType,
            app = item.app,
            lastModified = item.lastModified,
        )

        /** Null for anything [encode] didn't produce, e.g. a notification from an older version. */
        fun decode(encoded: String): NotifiedStatus? {
            val parts = encoded.split(SEPARATOR, limit = 6)
            if (parts.size != 6) return null
            val kind = MediaKind.entries.firstOrNull { it.analyticsKey == parts[0] } ?: return null
            val app = WhatsAppApp.entries.firstOrNull { it.analyticsKey == parts[1] } ?: return null
            val lastModified = parts[2].toLongOrNull() ?: return null
            if (parts[5].isEmpty()) return null
            return NotifiedStatus(parts[5], parts[4], kind, parts[3], app, lastModified)
        }
    }
}
