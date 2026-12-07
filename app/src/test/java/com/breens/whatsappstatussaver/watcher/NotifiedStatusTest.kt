package com.breens.whatsappstatussaver.watcher

import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotifiedStatusTest {

    private val status = NotifiedStatus(
        uri = "content://com.android.externalstorage.documents/tree/primary%3AAndroid/document/primary%3Ax%2Fa.jpg",
        name = "a b (1).jpg",
        kind = MediaKind.Video,
        mimeType = "video/mp4",
        app = WhatsAppApp.Business,
        lastModified = 1_733_580_000_000,
    )

    @Test
    fun `encode and decode round-trip`() {
        assertEquals(status, NotifiedStatus.decode(status.encode()))
    }

    @Test
    fun `malformed input decodes to null`() {
        assertNull(NotifiedStatus.decode(""))
        assertNull(NotifiedStatus.decode("video\twab\tnot-a-number\tvideo/mp4\ta.jpg\tcontent://x"))
        assertNull(NotifiedStatus.decode("gif\twab\t1\timage/gif\ta.gif\tcontent://x"))
        assertNull(NotifiedStatus.decode("image\twa\t1\timage/jpeg\ta.jpg\t"))
    }

    @Test
    fun `keys are unique per app`() {
        assertEquals("wab/a.jpg", NotifiedStatus.keyOf(WhatsAppApp.Business, "a.jpg"))
        assertEquals("wa/a.jpg", NotifiedStatus.keyOf(WhatsAppApp.WhatsApp, "a.jpg"))
    }
}
