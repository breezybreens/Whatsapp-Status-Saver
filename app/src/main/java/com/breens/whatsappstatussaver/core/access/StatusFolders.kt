package com.breens.whatsappstatussaver.core.access

import com.breens.whatsappstatussaver.core.model.WhatsAppApp

/** Where WhatsApp keeps viewed statuses, relative to the root of primary shared storage. */
object StatusFolders {
    const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"
    private const val PRIMARY_VOLUME = "primary"

    /** Candidate folders, newest WhatsApp layout first. */
    fun relativePaths(app: WhatsAppApp): List<String> = listOf(
        "Android/media/${app.packageName}/${app.folderName}/Media/.Statuses",
        "${app.folderName}/Media/.Statuses",
    )

    /** Document id of the folder the system picker should open on (scoped-storage layout). */
    fun pickerDocumentId(app: WhatsAppApp): String = "$PRIMARY_VOLUME:${relativePaths(app).first()}"

    /**
     * True when a tree the user picked is [app]'s `.Statuses` folder.
     * [treeDocumentId] looks like `primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses`.
     */
    fun isStatusesTree(app: WhatsAppApp, treeDocumentId: String): Boolean {
        if (!treeDocumentId.contains(':')) return false
        val path = treeDocumentId.substringAfter(':').trim('/')
        return relativePaths(app).any { it.equals(path, ignoreCase = true) }
    }

    /** Which app a picked tree belongs to, if any. */
    fun appForTree(treeDocumentId: String): WhatsAppApp? =
        WhatsAppApp.entries.firstOrNull { isStatusesTree(it, treeDocumentId) }
}
