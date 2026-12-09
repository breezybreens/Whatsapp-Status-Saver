package com.breens.whatsappstatussaver.core.statuses

import com.breens.whatsappstatussaver.core.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaClassifierTest {

    @Test
    fun `classifies by extension, case insensitive`() {
        assertEquals(Classification(MediaKind.Image, "image/jpeg"), MediaClassifier.classify("abc.JPG", null))
        assertEquals(
            Classification(MediaKind.Image, "image/png"),
            MediaClassifier.classify("abc.png", "application/octet-stream"),
        )
        assertEquals(Classification(MediaKind.Image, "image/webp"), MediaClassifier.classify("abc.webp", null))
        assertEquals(Classification(MediaKind.Video, "video/mp4"), MediaClassifier.classify("abc.mp4", null))
    }

    @Test
    fun `falls back to the reported mime type`() {
        assertEquals(Classification(MediaKind.Image, "image/heic"), MediaClassifier.classify("abc", "image/heic"))
        assertEquals(
            Classification(MediaKind.Video, "video/quicktime"),
            MediaClassifier.classify("abc.mov", "video/quicktime"),
        )
    }

    @Test
    fun `skips hidden and unknown files`() {
        assertNull(MediaClassifier.classify(".nomedia", null))
        assertNull(MediaClassifier.classify(".hidden.jpg", null))
        assertNull(MediaClassifier.classify("notes.txt", "text/plain"))
        assertNull(MediaClassifier.classify("", null))
    }

    @Test
    fun `keeps media only and sorts newest first`() {
        data class F(val name: String, val modified: Long)
        val files = listOf(F("old.jpg", 1), F(".nomedia", 9), F("new.mp4", 3), F("mid.png", 2), F("x.txt", 5))
        val result = MediaClassifier.classifyAll(files, F::name, { null }, F::modified).map { it.first.name }
        assertEquals(listOf("new.mp4", "mid.png", "old.jpg"), result)
    }
}
