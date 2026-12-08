package com.breens.whatsappstatussaver.watcher

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Starts and stops the background checks to match the setting. */
@Singleton
class WatcherScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val workManager get() = WorkManager.getInstance(context)

    fun sync(on: Boolean) {
        if (on) {
            val request = PeriodicWorkRequestBuilder<StatusCheckWorker>(15, TimeUnit.MINUTES).build()
            workManager.enqueueUniquePeriodicWork(PERIODIC_CHECK, ExistingPeriodicWorkPolicy.KEEP, request)
        } else {
            workManager.cancelUniqueWork(PERIODIC_CHECK)
        }
    }

    private companion object {
        const val PERIODIC_CHECK = "status_check"
    }
}
