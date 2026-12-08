package com.breens.whatsappstatussaver.di

import android.app.Application
import android.os.Build
import androidx.hilt.work.HiltWorkerFactory
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import com.breens.whatsappstatussaver.BuildConfig
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.SuperProperties
import com.breens.whatsappstatussaver.core.flags.FeatureFlags
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import com.breens.whatsappstatussaver.watcher.StatusNotifier
import com.breens.whatsappstatussaver.watcher.StatusWatchService
import com.breens.whatsappstatussaver.watcher.StatusWatcher
import com.breens.whatsappstatussaver.watcher.WatcherScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@HiltAndroidApp
class WhatsappStatusSaver : Application(), SingletonImageLoader.Factory, Configuration.Provider {

    @Inject lateinit var analytics: AnalyticsTracker

    @Inject lateinit var preferences: PreferencesRepository

    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var notifier: StatusNotifier

    @Inject lateinit var watcher: StatusWatcher

    @Inject lateinit var watcherScheduler: WatcherScheduler

    @Inject lateinit var flags: FeatureFlags

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        analytics.setSuperProperties(
            mapOf(
                SuperProperties.APP_VERSION to BuildConfig.VERSION_NAME,
                SuperProperties.ANDROID_API to Build.VERSION.SDK_INT,
            ),
        )
        appScope.launch {
            preferences.analyticsEnabled().distinctUntilChanged().collect { analytics.setEnabled(it) }
        }
        startStatusWatcher()
    }

    /**
     * New-status notifications (spec 2.7): keep the background checks in step with the setting.
     * Remote Config decides whether the feature is offered at all. When it isn't, the background
     * checks stop but the user's setting is kept, so turning the flag back on restores it.
     */
    private fun startStatusWatcher() {
        appScope.launch {
            val offered = flags.statusWatcherEnabled()
            analytics.setSuperProperties(mapOf(SuperProperties.WATCHER_OFFERED to offered))
            if (!offered) {
                watcherScheduler.sync(false)
                StatusWatchService.stop(this@WhatsappStatusSaver, reason = "flag_off")
                return@launch
            }
            notifier.createChannels()
            preferences.notifyEnabled().distinctUntilChanged().collect { on ->
                analytics.setSuperProperties(mapOf(SuperProperties.NOTIFY_ENABLED to on))
                watcherScheduler.sync(on)
                if (!on) StatusWatchService.stop(this@WhatsappStatusSaver, reason = "off")
            }
        }
        // Statuses already in the folders when the app opens show up in the grid; record them so
        // they don't trigger a notification later. Not on leaving the app: a status viewed in
        // WhatsApp right after could be recorded before we notify about it. Both checks below
        // include the flag (StatusWatcher.isOn).
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    recordWithoutNotifying()
                    // The live watch can only be started while the app is on screen.
                    appScope.launch { if (watcher.isOn()) StatusWatchService.start(this@WhatsappStatusSaver) }
                }
            },
        )
    }

    private fun recordWithoutNotifying() {
        appScope.launch { if (watcher.isOn()) watcher.check(source = "app", notify = false) }
    }

    /** Video statuses get their thumbnail from the first frame; Jenga's images use this loader too. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
}
