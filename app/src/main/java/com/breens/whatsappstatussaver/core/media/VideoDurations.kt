package com.breens.whatsappstatussaver.core.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Video lengths for the grid's duration pill (spec 2.1 R3), read lazily per tile and cached
 * by URI + last-modified so scrolling back doesn't reopen the file.
 */
object VideoDurations {
    private val cache = LruCache<String, Long>(256)

    suspend fun durationMs(context: Context, uri: Uri, lastModified: Long): Long? {
        val key = "$uri@$lastModified"
        cache.get(key)?.let { return it }
        return withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
            } catch (_: Exception) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }?.also { cache.put(key, it) }
    }

    /** 0:24, 1:05, 12:00. */
    fun format(durationMs: Long): String {
        val totalSeconds = (durationMs + 500) / 1000
        return "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)
    }
}
