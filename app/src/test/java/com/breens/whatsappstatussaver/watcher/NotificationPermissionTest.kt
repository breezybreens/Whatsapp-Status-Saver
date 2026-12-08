package com.breens.whatsappstatussaver.watcher

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationPermissionTest {

    @Test
    fun `first refusal stays in the app`() {
        assertEquals(AfterRefusal.StayInApp, afterRefusal(rationaleBefore = false, rationaleAfter = true))
    }

    @Test
    fun `second refusal stays in the app even though Android stops asking`() {
        assertEquals(AfterRefusal.StayInApp, afterRefusal(rationaleBefore = true, rationaleAfter = false))
    }

    @Test
    fun `refusal after dismissing a later prompt stays in the app`() {
        assertEquals(AfterRefusal.StayInApp, afterRefusal(rationaleBefore = true, rationaleAfter = true))
    }

    @Test
    fun `refusal without a prompt opens settings`() {
        assertEquals(AfterRefusal.OpenSettings, afterRefusal(rationaleBefore = false, rationaleAfter = false))
    }
}
