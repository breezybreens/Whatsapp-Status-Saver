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

    /** file:// URIs crash other apps on Android 7+ (FileUriExposedException); wrap them in our FileProvider. */
    fun shareableUri(context: Context, uri: Uri): Uri {
        if (uri.scheme != "file") return uri
        val path = uri.path ?: return uri
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
    }
}
