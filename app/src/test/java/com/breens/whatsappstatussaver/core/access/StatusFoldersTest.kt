package com.breens.whatsappstatussaver.core.access

import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusFoldersTest {

    @Test
    fun `picker opens on the scoped storage folder of each app`() {
        assertEquals(
            "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
            StatusFolders.pickerDocumentId(WhatsAppApp.WhatsApp),
        )
        assertEquals(
            "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses",
            StatusFolders.pickerDocumentId(WhatsAppApp.Business),
        )
    }

    @Test
    fun `accepts the scoped and legacy statuses folders`() {
        assertTrue(
            StatusFolders.isStatusesTree(
                WhatsAppApp.WhatsApp,
                "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses",
            ),
        )
        assertTrue(StatusFolders.isStatusesTree(WhatsAppApp.WhatsApp, "primary:WhatsApp/Media/.Statuses"))
        assertTrue(
            StatusFolders.isStatusesTree(
                WhatsAppApp.WhatsApp,
                "primary:Android/media/com.whatsapp/WhatsApp/Media/.Statuses/",
            ),
        )
    }

    @Test
    fun `rejects other folders`() {
        assertFalse(
            StatusFolders.isStatusesTree(WhatsAppApp.WhatsApp, "primary:Android/media/com.whatsapp/WhatsApp/Media"),
        )
        assertFalse(StatusFolders.isStatusesTree(WhatsAppApp.WhatsApp, "primary:Download"))
        assertFalse(StatusFolders.isStatusesTree(WhatsAppApp.WhatsApp, "primary:"))
        assertFalse(StatusFolders.isStatusesTree(WhatsAppApp.WhatsApp, "not-a-document-id"))
    }

    @Test
    fun `does not confuse WhatsApp with WhatsApp Business`() {
        val business = "primary:Android/media/com.whatsapp.w4b/WhatsApp Business/Media/.Statuses"
        assertFalse(StatusFolders.isStatusesTree(WhatsAppApp.WhatsApp, business))
        assertTrue(StatusFolders.isStatusesTree(WhatsAppApp.Business, business))
        assertEquals(WhatsAppApp.Business, StatusFolders.appForTree(business))
        assertEquals(WhatsAppApp.WhatsApp, StatusFolders.appForTree("primary:WhatsApp/Media/.Statuses"))
        assertNull(StatusFolders.appForTree("primary:DCIM"))
    }
}
