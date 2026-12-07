package com.breens.whatsappstatussaver.core.design

import android.content.res.Resources
import android.text.format.DateUtils
import com.breens.whatsappstatussaver.R

/** "Just now" for the last minute (DateUtils would say "0 minutes ago"), then "12 minutes ago" etc. */
fun timeAgo(resources: Resources, time: Long, now: Long): String =
    if (now - time in 0 until DateUtils.MINUTE_IN_MILLIS) {
        resources.getString(R.string.time_just_now)
    } else {
        DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS).toString()
    }
