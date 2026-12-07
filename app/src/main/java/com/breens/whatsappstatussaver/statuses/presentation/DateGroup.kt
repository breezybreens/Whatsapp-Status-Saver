package com.breens.whatsappstatussaver.statuses.presentation

import java.util.Calendar
import java.util.TimeZone

/** Grid sections on the Statuses tab (spec 2.1 R2), by the file's last-modified time. */
enum class DateGroup {
    Today,
    Yesterday,
    Older,
    ;

    companion object {
        fun of(lastModified: Long, now: Long, timeZone: TimeZone = TimeZone.getDefault()): DateGroup {
            val startOfToday = Calendar.getInstance(timeZone).apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            if (lastModified >= startOfToday.timeInMillis) return Today
            val startOfYesterday = startOfToday.apply { add(Calendar.DAY_OF_YEAR, -1) }
            return if (lastModified >= startOfYesterday.timeInMillis) Yesterday else Older
        }
    }
}
