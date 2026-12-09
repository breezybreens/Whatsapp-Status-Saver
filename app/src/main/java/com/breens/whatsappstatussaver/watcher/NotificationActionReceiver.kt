package com.breens.whatsappstatussaver.watcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.breens.whatsappstatussaver.core.analytics.AnalyticsTracker
import com.breens.whatsappstatussaver.core.analytics.Events
import com.breens.whatsappstatussaver.core.analytics.Surface
import com.breens.whatsappstatussaver.core.save.SaveRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Save, Undo and the share-sheet callback from the "new status" notifications. Not exported. */
@AndroidEntryPoint
class NotificationActionReceiver : BroadcastReceiver() {

    @Inject lateinit var notifier: StatusNotifier

    @Inject lateinit var saveRepository: SaveRepository

    @Inject lateinit var analytics: AnalyticsTracker

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(NotificationIntents.EXTRA_NOTIFICATION_ID, 0)
        when (intent.action) {
            NotificationIntents.ACTION_SAVE -> {
                val statuses = intent.getStringArrayExtra(NotificationIntents.EXTRA_STATUSES)?.filterNotNull().orEmpty()
                analytics.track(
                    Events.notificationAction(
                        intent.getStringExtra(NotificationIntents.EXTRA_ANALYTICS_ACTION) ?: "save",
                    ),
                )
                SaveFromNotificationWorker.enqueue(context, id, statuses)
            }

            NotificationIntents.ACTION_UNDO -> {
                val uris = intent.getStringArrayExtra(
                    NotificationIntents.EXTRA_SAVED_URIS,
                )?.filterNotNull().orEmpty().map(Uri::parse)
                analytics.track(Events.notificationAction("undo"))
                notifier.cancel(id)
                val pending = goAsync()
                scope.launch {
                    try {
                        saveRepository.delete(uris)
                    } finally {
                        pending.finish()
                    }
                }
            }

            NotificationIntents.ACTION_STOP_WATCH -> StatusWatchService.stop(context, reason = "user")

            NotificationIntents.ACTION_SHARED -> {
                analytics.track(Events.notificationAction("share"))
                intent.getStringArrayExtra(NotificationIntents.EXTRA_STATUSES)?.filterNotNull().orEmpty()
                    .mapNotNull(NotifiedStatus::decode)
                    .forEach { analytics.track(Events.mediaShared(it.kind, Surface.Notification)) }
            }
        }
    }

    private companion object {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
