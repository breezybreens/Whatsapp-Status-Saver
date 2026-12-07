package com.breens.whatsappstatussaver.core.share

import org.junit.Assert.assertEquals
import org.junit.Test

class ShareIntentsTest {

    @Test
    fun `common mime type widens only as far as needed`() {
        assertEquals("image/jpeg", ShareIntents.commonMimeType(listOf("image/jpeg", "image/jpeg")))
        assertEquals("image/*", ShareIntents.commonMimeType(listOf("image/jpeg", "image/png")))
        assertEquals("*/*", ShareIntents.commonMimeType(listOf("image/jpeg", "video/mp4")))
    }
}
