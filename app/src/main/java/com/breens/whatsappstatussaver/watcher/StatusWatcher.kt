package com.breens.whatsappstatussaver.watcher

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.access.StatusAccess
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.flags.FeatureFlags
import com.breens.whatsappstatussaver.core.model.StatusItem
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.save.SaveNaming
import com.breens.whatsappstatussaver.core.save.SaveRepository
import com.breens.whatsappstatussaver.core.statuses.StatusLoadResult
import com.breens.whatsappstatussaver.core.statuses.StatusRepository
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Checks the granted status folders for files that weren't there last time and posts the
 * "new status" notification for them (spec 2.7). Called by the periodic check, the live watch
 * and when the app comes to the foreground.
 */
@Singleton
class StatusWatcher @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val statusAccess: StatusAccess,
    private val statusRepository: StatusRepository,
    private val saveRepository: SaveRepository,
    private val preferences: PreferencesRepository,
    private val notifier: StatusNotifier,
    private val analytics: AnalyticsTracker,
    private val flags: FeatureFlags,
) {
    // Checks from the worker, the live watch and the app can overlap; each reads and writes the snapshot.
    private val mutex = Mutex()

    /** Whether the feature is offered (Remote Config) and the user turned it on. */
    suspend fun isOn(): Boolean = flags.statusWatcherEnabled() && preferences.notifyEnabled().first()

    /**
     * Compares the folders with the last snapshot and notifies about new statuses.
     * [source] goes into `notification_shown`. With [notify] false, or while our app is on screen
     * (the grid already shows them), it only records what's there.
     */
    suspend fun check(source: String, notify: Boolean = true) = mutex.withLock {
        val loaded = loadGranted()
        if (loaded.isEmpty()) return@withLock
        val current = loaded.values.flatten().sortedByDescending { it.lastModified }
        val snapshot = preferences.watcherSnapshot()
        // An app that failed to load this time keeps its old keys, or its statuses would all look new next time.
        val kept = snapshot.orEmpty().filter { key ->
            loaded.keys.none { key.startsWith(NotifiedStatus.keyOf(it, "")) }
        }
        preferences.setWatcherSnapshot(NewStatuses.snapshotOf(current, ::keyOf) + kept)
        if (snapshot == null || !notify || appInForeground() || !isOn()) return@withLock

        val saved = saveRepository.savedNames()
        val fresh = NewStatuses.find(snapshot, current, ::keyOf).filter { SaveNaming.displayName(it.name) !in saved }
        if (fresh.isEmpty()) return@withLock
        if (notifier.showNew(fresh.map(NotifiedStatus::of))) {
            // WhatsApp writes the file when the status is viewed, so this approximates detection delay.
            val newest = fresh.maxOf { it.lastModified }
            val latency = if (newest > 0) ((System.currentTimeMillis() - newest) / 1000).coerceAtLeast(0) else null
            analytics.track(Events.notificationShown(count = fresh.size, source = source, latencyS = latency))
        }
    }

    /**
     * Turns new-status notifications on or off. Call with true only once notifications are
     * allowed (see rememberTurnOnNotifications); the app must be on screen to start the live watch.
     */
    suspend fun setEnabled(enabled: Boolean) {
        // Start from what's in the folders now: only statuses viewed from here on are new.
        mutex.withLock { preferences.setWatcherSnapshot(null) }
        if (enabled) check(source = "settings", notify = false)
        preferences.setNotifyEnabled(enabled)
        if (enabled) StatusWatchService.start(context)
    }

    /** Statuses from each app we could read just now. Apps that failed are left out. */
    private suspend fun loadGranted(): Map<WhatsAppApp, List<StatusItem>> {
        val disabled = preferences.disabledApps().first()
        val granted = WhatsAppApp.entries
            .filter { it !in disabled }
            .map { statusAccess.check(it) }
            .filterIsInstance<AccessState.Granted>()

        val loaded = mutableMapOf<WhatsAppApp, List<StatusItem>>()
        for (access in granted) {
            val result = try {
                statusRepository.load(access)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                continue
            }
            if (result is StatusLoadResult.Loaded) loaded[access.app] = result.items
        }
        return loaded
    }

    private fun keyOf(item: StatusItem): String = NotifiedStatus.keyOf(item.app, item.name)

    private suspend fun appInForeground(): Boolean = withContext(Dispatchers.Main.immediate) {
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    }
}
