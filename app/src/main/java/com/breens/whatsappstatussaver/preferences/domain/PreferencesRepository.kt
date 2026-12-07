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
