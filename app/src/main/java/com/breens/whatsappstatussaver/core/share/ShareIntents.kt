package com.breens.whatsappstatussaver.core.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.breens.whatsappstatussaver.core.model.StatusItem
import java.io.File

object ShareIntents {

    /**
     * Share sheet for [item]. Pass [targetPackage] (e.g. a WhatsApp package) to send it
     * straight to that app instead of showing the chooser.
     */
    fun share(context: Context, item: StatusItem, targetPackage: String? = null): Intent {
        val uri = shareableUri(context, item.uri)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            // ClipData carries the read grant through the chooser to the receiving app.
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            targetPackage?.let(::setPackage)
        }
        return if (targetPackage == null) Intent.createChooser(send, null) else send
    }

    /** Send [uri] straight to [targetPackage], e.g. WhatsApp's "post to status" flow. */
    fun send(context: Context, uri: Uri, mimeType: String, targetPackage: String): Intent {
        val shareable = shareableUri(context, uri)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, shareable)
            clipData = ClipData.newRawUri(null, shareable)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setPackage(targetPackage)
        }
    }

    /** Share sheet for several statuses at once (multi-select). */
    fun shareAll(context: Context, items: List<StatusItem>): Intent =
        shareMedia(context, items.map { it.uri to it.mimeType })

    /** Share sheet for any of our media, as (uri, mime type) pairs. */
    fun shareMedia(context: Context, media: List<Pair<Uri, String>>): Intent {
        val uris = ArrayList(media.map { (uri, _) -> shareableUri(context, uri) })
        val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = commonMimeType(media.map { it.second })
            if (uris.size ==
                1
            ) {
                putExtra(Intent.EXTRA_STREAM, uris.single())
            } else {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            }
            clipData = ClipData.newRawUri(null, uris.first()).apply {
                uris.drop(1).forEach { addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, null)
    }

    // image/jpeg + image/png share as image/*; photos + videos as */*.
    fun commonMimeType(types: List<String>): String {
        val distinct = types.distinct()
        if (distinct.size == 1) return distinct.single()
        val families = distinct.map { it.substringBefore('/') }.distinct()
        return if (families.size == 1) "${families.single()}/*" else "*/*"
    }

    /** file:// URIs crash other apps on Android 7+ (FileUriExposedException); wrap them in our FileProvider. */
    fun shareableUri(context: Context, uri: Uri): Uri {
        if (uri.scheme != "file") return uri
        val path = uri.path ?: return uri
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
    }
}
