package com.breens.whatsappstatussaver.preferences.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.seen.SeenIds
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import com.breens.whatsappstatussaver.preferences.domain.ThemeMode
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class PreferenceRepositoryImpl @Inject constructor(private val dataStore: DataStore<Preferences>) :
    PreferencesRepository {

    override suspend fun treeUri(app: WhatsAppApp): String? = dataStore.data.first()[PreferencesKeys.treeUri(app)]

    override suspend fun setTreeUri(app: WhatsAppApp, uri: String?) {
        dataStore.edit { prefs ->
            if (uri == null) prefs.remove(PreferencesKeys.treeUri(app)) else prefs[PreferencesKeys.treeUri(app)] = uri
        }
    }

    override suspend fun legacyTreeUri(): String? =
        dataStore.data.first()[PreferencesKeys.LEGACY_URI]?.takeUnless { it.isBlank() || it == "null" }

    override suspend fun clearLegacyTreeUri() {
        dataStore.edit { it.remove(PreferencesKeys.LEGACY_URI) }
    }

    override fun isOnBoardingCompleted(): Flow<Boolean> =
        dataStore.data.map { it[PreferencesKeys.IS_ONBOARDED_COMPLETED] ?: false }

    override suspend fun setIsOnboardingCompleted(isOnBoardingCompleted: Boolean) {
        dataStore.edit { it[PreferencesKeys.IS_ONBOARDED_COMPLETED] = isOnBoardingCompleted }
    }

    override fun analyticsEnabled(): Flow<Boolean> =
        dataStore.data.map { it[PreferencesKeys.ANALYTICS_ENABLED] ?: true }

    override suspend fun setAnalyticsEnabled(enabled: Boolean) {
        dataStore.edit { it[PreferencesKeys.ANALYTICS_ENABLED] = enabled }
    }

    override fun seenIds(): Flow<Set<String>> =
        dataStore.data.map { SeenIds.decode(it[PreferencesKeys.SEEN_IDS].orEmpty(), System.currentTimeMillis()) }

    override suspend fun markSeen(ids: Collection<String>) {
        if (ids.isEmpty()) return
        dataStore.edit {
            it[PreferencesKeys.SEEN_IDS] =
                SeenIds.add(it[PreferencesKeys.SEEN_IDS].orEmpty(), ids, System.currentTimeMillis())
        }
    }

    override fun themeMode(): Flow<ThemeMode> = dataStore.data.map { ThemeMode.fromKey(it[PreferencesKeys.THEME_MODE]) }

    override suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[PreferencesKeys.THEME_MODE] = mode.key }
    }

    override fun disabledApps(): Flow<Set<WhatsAppApp>> = dataStore.data.map { prefs ->
        val keys = prefs[PreferencesKeys.DISABLED_APPS].orEmpty()
        WhatsAppApp.entries.filterTo(mutableSetOf()) { it.analyticsKey in keys }
    }

    override suspend fun setDisabledApps(apps: Set<WhatsAppApp>) {
        dataStore.edit { it[PreferencesKeys.DISABLED_APPS] = apps.mapTo(mutableSetOf()) { app -> app.analyticsKey } }
    }

    override fun notifyEnabled(): Flow<Boolean> = dataStore.data.map { it[PreferencesKeys.NOTIFY_ENABLED] ?: false }

    override suspend fun setNotifyEnabled(enabled: Boolean) {
        dataStore.edit { it[PreferencesKeys.NOTIFY_ENABLED] = enabled }
    }

    override fun notifyBannerDismissed(): Flow<Boolean> =
        dataStore.data.map { it[PreferencesKeys.NOTIFY_BANNER_DISMISSED] ?: false }

    override suspend fun setNotifyBannerDismissed() {
        dataStore.edit { it[PreferencesKeys.NOTIFY_BANNER_DISMISSED] = true }
    }

    override suspend fun watcherSnapshot(): Set<String>? = dataStore.data.first()[PreferencesKeys.WATCHER_SNAPSHOT]

    override suspend fun setWatcherSnapshot(keys: Set<String>?) {
        dataStore.edit { prefs ->
            if (keys ==
                null
            ) {
                prefs.remove(PreferencesKeys.WATCHER_SNAPSHOT)
            } else {
                prefs[PreferencesKeys.WATCHER_SNAPSHOT] = keys
            }
        }
    }
}

object PreferencesKeys {
    /** 1.x key: a single tree URI (always regular WhatsApp). Migrated on first check. */
    val LEGACY_URI = stringPreferencesKey("uri")
    val IS_ONBOARDED_COMPLETED = booleanPreferencesKey("is_onboarded")
    val ANALYTICS_ENABLED = booleanPreferencesKey("analytics_enabled")
    val THEME_MODE = stringPreferencesKey("theme_mode")
    val SEEN_IDS = stringSetPreferencesKey("seen_ids")
    val DISABLED_APPS = stringSetPreferencesKey("disabled_apps")
    val NOTIFY_ENABLED = booleanPreferencesKey("notify_enabled")
    val WATCHER_SNAPSHOT = stringSetPreferencesKey("watcher_snapshot")
    val NOTIFY_BANNER_DISMISSED = booleanPreferencesKey("notify_banner_dismissed")

    fun treeUri(app: WhatsAppApp) = stringPreferencesKey("tree_uri_${app.analyticsKey}")
}
