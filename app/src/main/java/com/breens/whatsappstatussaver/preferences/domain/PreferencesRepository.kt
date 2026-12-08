package com.breens.whatsappstatussaver.preferences.domain

import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    /** The `.Statuses` tree the user granted for [app], as a URI string. */
    suspend fun treeUri(app: WhatsAppApp): String?

    suspend fun setTreeUri(app: WhatsAppApp, uri: String?)

    /** Tree URI saved by 1.x under a single key, before per-app grants existed. */
    suspend fun legacyTreeUri(): String?

    suspend fun clearLegacyTreeUri()

    fun isOnBoardingCompleted(): Flow<Boolean>

    suspend fun setIsOnboardingCompleted(isOnBoardingCompleted: Boolean)

    fun analyticsEnabled(): Flow<Boolean>

    suspend fun setAnalyticsEnabled(enabled: Boolean)

    /** Ids of statuses opened in the app during the last 48 hours (spec 2.1 R3). */
    fun seenIds(): Flow<Set<String>>

    suspend fun markSeen(ids: Collection<String>)

    fun themeMode(): Flow<ThemeMode>

    suspend fun setThemeMode(mode: ThemeMode)

    /**
     * Installed WhatsApp apps the user chose not to read (Settings › WhatsApp apps). We never ask
     * for their folder. Empty by default, so a newly installed app is picked up.
     */
    fun disabledApps(): Flow<Set<WhatsAppApp>>

    suspend fun setDisabledApps(apps: Set<WhatsAppApp>)

    /** Settings › New statuses: notify after a status is viewed in WhatsApp (spec 2.7). Off by default. */
    fun notifyEnabled(): Flow<Boolean>

    suspend fun setNotifyEnabled(enabled: Boolean)

    /** The user closed the "Turn on" banner on the Statuses tab; don't show it again. */
    fun notifyBannerDismissed(): Flow<Boolean>

    suspend fun setNotifyBannerDismissed()

    /**
     * Keys of the statuses the watcher saw on its last check (see `NewStatuses`), or null before
     * its first check. Null means "take a baseline": nothing is new on the first check.
     */
    suspend fun watcherSnapshot(): Set<String>?

    suspend fun setWatcherSnapshot(keys: Set<String>?)
}

/** Settings › Appearance › Theme. [System] follows the phone's dark mode setting. */
enum class ThemeMode(val key: String) {
    System("system"),
    Light("light"),
    Dark("dark"),
    ;

    companion object {
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: System
    }
}
