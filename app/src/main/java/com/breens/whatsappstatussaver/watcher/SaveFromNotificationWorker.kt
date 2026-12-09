package com.breens.whatsappstatussaver.watcher

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.analytics.Surface
import com.breens.whatsappstatussaver.core.save.SaveRepository
import com.breens.whatsappstatussaver.core.save.SaveResult
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/** Saves the statuses from a notification's Save button without opening the app (spec 2.7 R2). */
@HiltWorker
class SaveFromNotificationWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val saveRepository: SaveRepository,
    private val notifier: StatusNotifier,
    private val analytics: AnalyticsTracker,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val id = inputData.getInt(KEY_NOTIFICATION_ID, 0)
        val statuses = inputData.getStringArray(
            KEY_STATUSES,
        )?.filterNotNull().orEmpty().mapNotNull(NotifiedStatus::decode)
        if (statuses.isEmpty()) {
            notifier.cancel(id)
            return Result.success()
        }

        val results = statuses.map { it to saveRepository.save(it.toStatusItem()) }
        val saved = results.mapNotNull { (_, result) -> (result as? SaveResult.Saved)?.uri }
        val failed = results.filter { (_, result) -> result is SaveResult.Failed }

        results.groupBy({ it.first.kind }, { it.second }).forEach { (kind, kindResults) ->
            val count = kindResults.count { it is SaveResult.Saved }
            if (count > 0) analytics.track(Events.mediaSaved(kind, Surface.Notification, count = count))
        }
        failed.forEach { (status, result) ->
            analytics.track(Events.mediaSaveFailed(status.kind, (result as SaveResult.Failed).reason))
        }

        val kinds = statuses.mapTo(mutableSetOf()) { it.kind }
        when {
            saved.isNotEmpty() -> notifier.showSaved(id, saved, kinds)
            failed.isNotEmpty() -> notifier.showSaveFailed(id)
            else -> notifier.showAlreadySaved(id, kinds)
        }
        return Result.success()
    }

    /** Only used below Android 12, where expedited work runs as a short foreground service. */
    override suspend fun getForegroundInfo(): ForegroundInfo =
        ForegroundInfo(StatusNotifier.SAVING_ID, notifier.savingNotification())

    companion object {
        private const val KEY_NOTIFICATION_ID = "notification_id"
        private const val KEY_STATUSES = "statuses"

        fun enqueue(context: Context, notificationId: Int, encodedStatuses: List<String>) {
            val request = OneTimeWorkRequestBuilder<SaveFromNotificationWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setInputData(
                    Data.Builder()
                        .putInt(KEY_NOTIFICATION_ID, notificationId)
                        .putStringArray(KEY_STATUSES, encodedStatuses.toTypedArray())
                        .build(),
                )
                .build()
            // A second tap on Save while the first runs is ignored.
            WorkManager.getInstance(context).enqueueUniqueWork("save_$notificationId", ExistingWorkPolicy.KEEP, request)
        }
    }
}
