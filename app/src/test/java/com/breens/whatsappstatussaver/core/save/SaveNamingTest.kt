package com.breens.whatsappstatussaver.core.save

import com.breens.whatsappstatussaver.core.model.MediaKind
import org.junit.Assert.assertEquals
import org.junit.Test

class SaveNamingTest {

    @Test
    fun `keeps WhatsApp file names so duplicates can be detected`() {
        assertEquals("A1B2C3D4E5F6.jpg", SaveNaming.displayName("A1B2C3D4E5F6.jpg"))
    }

    @Test
    fun `replaces unsafe characters`() {
        assertEquals("my_status__1_.mp4", SaveNaming.displayName("my status (1).mp4"))
        assertEquals("status", SaveNaming.displayName("..."))
        assertEquals("nomedia", SaveNaming.displayName(".nomedia"))
    }

    @Test
    fun `photos go to Pictures and videos to Movies`() {
        assertEquals("Pictures/Statuses Saver/", SaveNaming.relativePath(MediaKind.Image))
        assertEquals("Movies/Statuses Saver/", SaveNaming.relativePath(MediaKind.Video))
    }

    @Test
    fun `base name drops the suffix MediaStore adds to clashing names`() {
        assertEquals("abc.jpg", SaveNaming.baseName("abc (2).jpg"))
        assertEquals("abc.jpg", SaveNaming.baseName("abc.jpg"))
        assertEquals("a (b).mp4", SaveNaming.baseName("a (b).mp4"))
        assertEquals("abc", SaveNaming.baseName("abc (1)"))
        assertEquals("x (1) y.png", SaveNaming.baseName("x (1) y.png"))
    }
}
