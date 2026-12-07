package com.breens.whatsappstatussaver.viewer

import android.net.Uri
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.SavedItem
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import javax.inject.Inject
import javax.inject.Singleton

/** One page of the viewer: a status, or something we already saved. */
data class ViewerItem(
    val uri: Uri,
    val kind: MediaKind,
    val mimeType: String,
    val lastModified: Long,
    /** Which WhatsApp it came from; null for items on the Saved tab. */
    val app: WhatsAppApp?,
    /** Set for statuses, so the viewer can save them. Null on the Saved tab. */
    val status: StatusItem?,
    val isNew: Boolean,
) {
    val id: String get() = uri.toString()
    val isVideo: Boolean get() = kind == MediaKind.Video

    companion object {
        fun of(item: StatusItem, isNew: Boolean) = ViewerItem(
            uri = item.uri,
            kind = item.kind,
            mimeType = item.mimeType,
            lastModified = item.lastModified,
            app = item.app,
            status = item,
            isNew = isNew,
        )

        fun of(item: SavedItem) = ViewerItem(
            uri = item.uri,
            kind = item.kind,
            mimeType = item.mimeType,
            lastModified = item.dateMillis,
            app = null,
            status = null,
            isNew = false,
        )
    }
}

/**
 * The list the viewer pages through, in grid order (spec 2.2 R1). The grid fills it just before
 * navigating, so the viewer opens without reloading anything. It lives in memory only: after
 * process death the viewer finds it empty and closes, back to the reloaded grid.
 */
@Singleton
class ViewerQueue @Inject constructor() {
    @Volatile
    var items: List<ViewerItem> = emptyList()
        private set

    fun set(items: List<ViewerItem>) {
        this.items = items
    }
}
