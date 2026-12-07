package com.breens.whatsappstatussaver.core.save

import com.breens.whatsappstatussaver.core.model.MediaKind

/** Where saved statuses go and what they are called. */
object SaveNaming {
    const val FOLDER = "Statuses Saver"

    /**
     * WhatsApp names status files with unique ids, so keeping the source name lets us spot
     * a status that was already saved. Anything unsafe for a file name becomes `_`.
     */
    fun displayName(sourceName: String): String {
        val cleaned = sourceName.trim().replace(Regex("[^A-Za-z0-9._-]"), "_").trimStart('.')
        return cleaned.ifEmpty { "status" }
    }

    /**
     * The name a saved file had before MediaStore made it unique: `abc (2).jpg` → `abc.jpg`.
     * MediaStore appends ` (n)` when a file of that name already exists, including one we can't
     * see (saved before a reinstall), so compare names through this.
     */
    fun baseName(savedName: String): String = savedName.replace(Regex(""" \(\d+\)(?=\.[^.]*$|$)"""), "")

    /** MediaStore RELATIVE_PATH for Android 10+ (MediaStore stores it with a trailing slash). */
    fun relativePath(kind: MediaKind): String = "${topLevelDirectory(kind)}/$FOLDER/"

    /** Pictures or Movies, matching Environment.DIRECTORY_PICTURES / DIRECTORY_MOVIES. */
    fun topLevelDirectory(kind: MediaKind): String = when (kind) {
        MediaKind.Image -> "Pictures"
        MediaKind.Video -> "Movies"
    }
}
