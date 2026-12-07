package com.breens.whatsappstatussaver.di

import android.app.Application
import android.os.Build
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.video.VideoFrameDecoder
import com.breens.whatsappstatussaver.BuildConfig
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.SuperProperties
import com.breens.whatsappstatussaver.preferences.domain.PreferencesRepository
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

@HiltAndroidApp
class WhatsappStatusSaver : Application(), SingletonImageLoader.Factory {

    @Inject lateinit var analytics: AnalyticsTracker

    @Inject lateinit var preferences: PreferencesRepository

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
    }

    /** Video statuses get their thumbnail from the first frame; Jenga's images use this loader too. */
    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(VideoFrameDecoder.Factory()) }
            .build()
}
