package com.breens.whatsappstatussaver.core.statuses

import com.breens.whatsappstatussaver.core.model.MediaKind

data class Classification(val kind: MediaKind, val mimeType: String)

/** Decides which files in a `.Statuses` folder are photos or videos we can show. */
object MediaClassifier {
    private val imageTypes = mapOf(
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
    )
    private val videoTypes = mapOf(
        "mp4" to "video/mp4",
        "3gp" to "video/3gpp",
        "mkv" to "video/x-matroska",
        "webm" to "video/webm",
    )

    fun extension(fileName: String): String = fileName.substringAfterLast('.', missingDelimiterValue = "").lowercase()

    fun classify(fileName: String, reportedMimeType: String?): Classification? {
        // Hidden files, including WhatsApp's `.nomedia` marker.
        if (fileName.isBlank() || fileName.startsWith(".")) return null
        val ext = extension(fileName)
        imageTypes[ext]?.let { return Classification(MediaKind.Image, it) }
        videoTypes[ext]?.let { return Classification(MediaKind.Video, it) }
        return when {
            reportedMimeType == null -> null
            reportedMimeType.startsWith("image/") -> Classification(MediaKind.Image, reportedMimeType)
            reportedMimeType.startsWith("video/") -> Classification(MediaKind.Video, reportedMimeType)
            else -> null
        }
    }

    /** Keeps the media entries and orders them newest first. */
    fun <T> classifyAll(
        entries: List<T>,
        name: (T) -> String,
        mimeType: (T) -> String?,
        lastModified: (T) -> Long,
    ): List<Pair<T, Classification>> = entries
        .mapNotNull { entry -> classify(name(entry), mimeType(entry))?.let { entry to it } }
        .sortedByDescending { (entry, _) -> lastModified(entry) }
}
