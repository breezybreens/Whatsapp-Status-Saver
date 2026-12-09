package com.breens.whatsappstatussaver.core.analytics

import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AnalyticsTest {

    private class RecordingTracker : AnalyticsTracker {
        val events = mutableListOf<AnalyticsEvent>()
        val enabledCalls = mutableListOf<Boolean>()
        override fun track(event: AnalyticsEvent) {
            events += event
        }
        override fun setSuperProperties(properties: Map<String, Any>) = Unit
        override fun setEnabled(enabled: Boolean) {
            enabledCalls += enabled
        }
    }

    @Test
    fun `events drop missing properties`() {
        val granted = Events.permissionResult(WhatsAppApp.Business, granted = true)
        assertEquals("permission_result", granted.name)
        assertEquals(mapOf("app" to "wab", "granted" to true), granted.properties)

        val denied = Events.permissionResult(WhatsAppApp.WhatsApp, granted = false, reason = "cancelled")
        assertEquals("cancelled", denied.properties["reason"])
    }

    @Test
    fun `media saved carries kind and surface`() {
        val event = Events.mediaSaved(MediaKind.Video, Surface.Grid)
        assertEquals("media_saved", event.name)
        assertEquals("video", event.properties["kind"])
        assertEquals("grid", event.properties["surface"])
        assertEquals(1, event.properties["count"])
    }

    @Test
    fun `setting changed names the setting and value`() {
        val event = Events.settingChanged("theme", "dark")
        assertEquals("setting_changed", event.name)
        assertEquals(mapOf("setting" to "theme", "value" to "dark"), event.properties)
    }

    @Test
    fun `composite forwards to every tracker`() {
        val a = RecordingTracker()
        val b = RecordingTracker()
        CompositeTracker(listOf(a, b)).track(Events.appOpened())
        assertEquals(1, a.events.size)
        assertEquals(1, b.events.size)
    }

    @Test
    fun `opting out stops events until opted back in`() {
        val tracker = RecordingTracker()
        val composite = CompositeTracker(listOf(tracker))

        composite.setEnabled(false)
        composite.track(Events.appOpened())
        assertTrue(tracker.events.isEmpty())

        composite.setEnabled(true)
        composite.track(Events.appOpened())
        assertEquals(1, tracker.events.size)
        assertEquals(listOf(false, true), tracker.enabledCalls)
    }

    @Test
    fun `repeating the same consent value does not re-notify trackers`() {
        val tracker = RecordingTracker()
        val composite = CompositeTracker(listOf(tracker))
        composite.setEnabled(true)
        composite.setEnabled(true)
        assertEquals(listOf(true), tracker.enabledCalls)
        assertFalse(tracker.enabledCalls.contains(false))
    }
}
