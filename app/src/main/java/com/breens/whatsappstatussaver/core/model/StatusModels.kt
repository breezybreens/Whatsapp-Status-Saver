package com.breens.whatsappstatussaver.core.model

import android.net.Uri

/** The WhatsApp apps whose status folders we can read. */
enum class WhatsAppApp(
    val packageName: String,
    /** Name of the app's media folder on shared storage, e.g. `WhatsApp Business`. */
    val folderName: String,
    val analyticsKey: String,
) {
    WhatsApp(packageName = "com.whatsapp", folderName = "WhatsApp", analyticsKey = "wa"),
    Business(packageName = "com.whatsapp.w4b", folderName = "WhatsApp Business", analyticsKey = "wab"),
}

enum class MediaKind(val analyticsKey: String) {
    Image("image"),
    Video("video"),
}

/** One photo or video in a WhatsApp `.Statuses` folder. */
data class StatusItem(
    val uri: Uri,
    val name: String,
    val kind: MediaKind,
    val mimeType: String,
    val app: WhatsAppApp,
    val lastModified: Long,
    val sizeBytes: Long,
) {
    val isVideo: Boolean get() = kind == MediaKind.Video
}
