package com.breens.whatsappstatussaver.core.flags

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlagDefaultsTest {

    @Test
    fun `status watcher is on by default in debug builds`() {
        assertTrue(FlagDefaults.statusWatcher(debug = true))
    }

    @Test
    fun `status watcher is off by default in release builds`() {
        assertFalse(FlagDefaults.statusWatcher(debug = false))
    }

    @Test
    fun `builds without Firebase use the defaults`() = runBlocking {
        assertTrue(DefaultFlags(debug = true).statusWatcherEnabled())
        assertFalse(DefaultFlags(debug = false).statusWatcherEnabled())
    }

    @Test
    fun `the Remote Config key matches the console parameter`() {
        assertEquals("status_watcher_enabled", FlagDefaults.STATUS_WATCHER)
    }
}
