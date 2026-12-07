package com.breens.whatsappstatussaver.statuses

import com.breens.whatsappstatussaver.statuses.presentation.DateGroup
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Test

class DateGroupTest {

    private val zone = TimeZone.getTimeZone("Africa/Nairobi")

    private fun at(day: Int, hour: Int, minute: Int = 0): Long = Calendar.getInstance(zone).apply {
        clear()
        set(2026, Calendar.DECEMBER, day, hour, minute)
    }.timeInMillis

    @Test
    fun `groups by calendar day, not 24 hour windows`() {
        val now = at(day = 7, hour = 0, minute = 30)
        assertEquals(DateGroup.Today, DateGroup.of(at(day = 7, hour = 0, minute = 5), now, zone))
        assertEquals(DateGroup.Yesterday, DateGroup.of(at(day = 6, hour = 23, minute = 50), now, zone))
        assertEquals(DateGroup.Yesterday, DateGroup.of(at(day = 6, hour = 0), now, zone))
        assertEquals(DateGroup.Older, DateGroup.of(at(day = 5, hour = 23, minute = 59), now, zone))
    }
}
