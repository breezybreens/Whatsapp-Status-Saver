package com.breens.whatsappstatussaver.core.flags

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

/**
 * Features switched on and off remotely, without a release. Values are fixed for the life of the
 * process, so a screen never changes under the user: new values apply from the next launch.
 */
interface FeatureFlags {
    /**
     * Whether new-status notifications are offered (spec 2.7): the Settings row, the Statuses
     * banner and the background checks. Emits once, when the value is known.
     */
    val statusWatcher: Flow<Boolean>

    suspend fun statusWatcherEnabled(): Boolean = statusWatcher.first()
}

/** Remote Config keys and their in-app defaults, used before the first fetch or without Firebase. */
object FlagDefaults {
    const val STATUS_WATCHER = "status_watcher_enabled"

    /** On in debug builds so it can be tested without a console change; off in release. */
    fun statusWatcher(debug: Boolean): Boolean = debug
}
