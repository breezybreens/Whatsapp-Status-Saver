package com.breens.whatsappstatussaver.watcher

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.breens.whatsappstatussaver.core.access.AccessState
import com.breens.whatsappstatussaver.core.access.StatusAccess
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The live watch (spec 2.7 R1): a low-importance foreground service that listens to the granted
 * status folders, so a status viewed in WhatsApp gets its notification within seconds instead of
 * at the next 15-minute check. Started from the app (Android won't let us start it from the
 * background); it runs until the setting is turned off, the user stops it, or Android's
 * time limit for this kind of service runs out.
 */
@AndroidEntryPoint
class StatusWatchService : Service() {

    @Inject lateinit var watcher: StatusWatcher

    @Inject lateinit var statusAccess: StatusAccess

    @Inject lateinit var preferences: PreferencesRepository

    @Inject lateinit var notifier: StatusNotifier

    @Inject lateinit var analytics: AnalyticsTracker

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // Guarded by synchronized(watches); folder callbacks arrive on the main or a FileObserver thread.
    private val watches = mutableListOf<FolderWatch>()
    private var pendingCheck: Job? = null
    private var destroyed = false

    private var started = false
    private var startedAt = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Must be called within a few seconds of startForegroundService(), every time.
        ServiceCompat.startForeground(
            this,
            StatusNotifier.WATCHING_ID,
            notifier.watchingNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0,
        )
        if (!started) {
            started = true
            startedAt = SystemClock.elapsedRealtime()
            scope.launch { watchFolders() }
        }
        return START_NOT_STICKY
    }

    /** Android 15+: data-sync services get 6 hours a day. The periodic check carries on after. */
    override fun onTimeout(startId: Int, fgsType: Int) = stop("timeout")

    override fun onDestroy() {
        scope.cancel()
        synchronized(watches) {
            destroyed = true
            watches.forEach { runCatching { it.close() } }
            watches.clear()
        }
        if (started) {
            val minutes = (SystemClock.elapsedRealtime() - startedAt) / 60_000
            analytics.track(Events.watcherStopped(reason = stopReason ?: "system", minutes = minutes))
        }
        stopReason = null
        super.onDestroy()
    }

    private suspend fun watchFolders() {
        if (!watcher.isOn()) return stop("off")
        val disabled = preferences.disabledApps().first()
        val granted = WhatsAppApp.entries
            .filter { it !in disabled }
            .map { statusAccess.check(it) }
            .filterIsInstance<AccessState.Granted>()
        val count = synchronized(watches) {
            if (destroyed) return
            granted.mapNotNullTo(watches) { FolderWatch.start(this, it.location, ::onFolderChanged) }
            watches.size
        }
        if (count == 0) return stop("no_access")
        analytics.track(Events.watcherStarted(folders = count))
    }

    /**
     * Files that arrive within [GROUP_WINDOW_MS] of the first share one notification ("3 new
     * statuses"). Can be called on any thread.
     */
    private fun onFolderChanged() = synchronized(watches) {
        if (destroyed || pendingCheck?.isActive == true) return
        pendingCheck = scope.launch {
            delay(GROUP_WINDOW_MS)
            watcher.check(source = SOURCE)
        }
    }

    private fun stop(reason: String) {
        stopReason = reason
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        const val SOURCE = "observer"
        private const val GROUP_WINDOW_MS = 5_000L

        /** Why the next stop happens, for `watcher_stopped`; null means Android stopped it. */
        @Volatile
        private var stopReason: String? = null

        /** Call only while the app is on screen: Android blocks starting it from the background. */
        fun start(context: Context) {
            stopReason = null
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, StatusWatchService::class.java))
            }
        }

        /** [reason]: off (setting turned off), user (the notification's Stop button) or flag_off (Remote Config). */
        fun stop(context: Context, reason: String) {
            stopReason = reason
            context.stopService(Intent(context, StatusWatchService::class.java))
        }
    }
}
