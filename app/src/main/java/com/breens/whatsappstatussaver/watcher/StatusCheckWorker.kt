package com.breens.whatsappstatussaver.watcher

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** The every-15-minutes check (spec 2.7 R1 fallback). Scheduled by [WatcherScheduler]. */
@HiltWorker
class StatusCheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val watcher: StatusWatcher,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (watcher.isOn()) watcher.check(source = SOURCE)
        return Result.success()
    }

    companion object {
        const val SOURCE = "worker"
    }
}
