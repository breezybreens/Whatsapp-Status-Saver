package com.breens.whatsappstatussaver.core.access

import org.junit.Assert.assertEquals
import org.junit.Test

class AccessDecisionTest {

    private val tree = "content://com.android.externalstorage.documents/tree/primary%3AWhatsApp"
    private val dir = "/storage/emulated/0/WhatsApp/Media/.Statuses"
    private val fallback = "/storage/emulated/0/Android/media/com.whatsapp/WhatsApp/Media/.Statuses"

    private fun decide(
        sdk: Int,
        installed: Boolean = true,
        persistedTree: String? = null,
        permission: Boolean = false,
        existing: String? = null,
    ) = decideAccess(sdk, installed, persistedTree, permission, existing, fallback)

    @Test
    fun `android 10 and up use folder grants`() {
        listOf(29, 30, 33, 35).forEach { sdk ->
            assertEquals(AccessStrategy.FolderGrant, strategyFor(sdk))
            assertEquals(AccessDecision.AskForFolder, decide(sdk))
            assertEquals(AccessDecision.UseTree(tree), decide(sdk, persistedTree = tree))
        }
    }

    @Test
    fun `android 10 and up keep a working grant even if the app was uninstalled`() {
        assertEquals(AccessDecision.UseTree(tree), decide(34, installed = false, persistedTree = tree))
        assertEquals(AccessDecision.NotInstalled, decide(34, installed = false))
    }

    @Test
    fun `android 7 to 9 use the storage permission`() {
        listOf(24, 26, 28).forEach { sdk ->
            assertEquals(AccessStrategy.LegacyStorage, strategyFor(sdk))
            assertEquals(AccessDecision.AskForPermission, decide(sdk))
            assertEquals(AccessDecision.UseDirectory(dir), decide(sdk, permission = true, existing = dir))
        }
    }

    @Test
    fun `android 7 to 9 fall back to the newest folder layout before any status is viewed`() {
        assertEquals(AccessDecision.UseDirectory(fallback), decide(28, permission = true))
    }

    @Test
    fun `android 7 to 9 still read an existing folder after uninstall`() {
        assertEquals(AccessDecision.UseDirectory(dir), decide(26, installed = false, permission = true, existing = dir))
        assertEquals(AccessDecision.NotInstalled, decide(26, installed = false, permission = true))
    }
}
