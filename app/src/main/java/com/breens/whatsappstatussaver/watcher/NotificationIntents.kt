package com.breens.whatsappstatussaver.watcher

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.breens.whatsappstatussaver.navigation.MainActivity

/** Intents behind the notification's buttons, and the extras that describe them. */
object NotificationIntents {
    const val ACTION_SAVE = "com.breens.whatsappstatussaver.action.SAVE"
    const val ACTION_UNDO = "com.breens.whatsappstatussaver.action.UNDO"
    const val ACTION_SHARED = "com.breens.whatsappstatussaver.action.SHARED"
    const val ACTION_STOP_WATCH = "com.breens.whatsappstatussaver.action.STOP_WATCH"

    const val EXTRA_NOTIFICATION_ID = "notification_id"
    const val EXTRA_STATUSES = "statuses"
    const val EXTRA_SAVED_URIS = "saved_uris"

    /** `notification_action` value: save, save_all, open or view. */
    const val EXTRA_ANALYTICS_ACTION = "analytics_action"

    /** Which tab MainActivity opens on: [TARGET_STATUSES] or [TARGET_SAVED]. */
    const val EXTRA_TARGET = "target"
    const val TARGET_STATUSES = "statuses"
    const val TARGET_SAVED = "saved"

    fun broadcast(context: Context, action: String, requestCode: Int, extras: Intent.() -> Unit): PendingIntent {
        // Explicit: the receiver isn't exported and has no intent filter.
        val intent = Intent(context, NotificationActionReceiver::class.java).setAction(action).apply(extras)
        return PendingIntent.getBroadcast(context, requestCode, intent, FLAGS)
    }

    /** Brings the app forward on [target]; [analyticsAction] is tracked as `notification_action`. */
    fun openApp(
        context: Context,
        notificationId: Int,
        requestCode: Int,
        target: String,
        analyticsAction: String,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            // Reuse the running activity (onNewIntent) instead of stacking a second one.
            .addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            )
            .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            .putExtra(EXTRA_TARGET, target)
            .putExtra(EXTRA_ANALYTICS_ACTION, analyticsAction)
        return PendingIntent.getActivity(context, requestCode, intent, FLAGS)
    }

    private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
}
