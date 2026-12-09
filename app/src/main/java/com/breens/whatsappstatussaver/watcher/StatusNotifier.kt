package com.breens.whatsappstatussaver.watcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.save.SaveNaming
import com.breens.whatsappstatussaver.core.share.ShareIntents
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Posts and updates the "new status" notifications (spec 2.7 R2). */
@Singleton
class StatusNotifier @Inject constructor(@param:ApplicationContext private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)

    // Each batch gets its own notification, so an unanswered one isn't replaced by the next.
    private val nextId = AtomicInteger((System.currentTimeMillis() / 1000 % 100_000).toInt() + FIRST_BATCH_ID)

    /** False when the user blocked our notifications (or hasn't allowed them on Android 13+). */
    fun canNotify(): Boolean {
        val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return permitted && manager.areNotificationsEnabled()
    }

    fun createChannels() {
        manager.createNotificationChannelsCompat(
            listOf(
                NotificationChannelCompat.Builder(CHANNEL_NEW, NotificationManagerCompat.IMPORTANCE_DEFAULT)
                    .setName(context.getString(R.string.notify_channel_new))
                    .setDescription(context.getString(R.string.notify_channel_new_body))
                    .setSound(null, null)
                    .build(),
                NotificationChannelCompat.Builder(CHANNEL_WATCH, NotificationManagerCompat.IMPORTANCE_LOW)
                    .setName(context.getString(R.string.notify_channel_watch))
                    .setShowBadge(false)
                    .build(),
            ),
        )
    }

    /** "New status viewed" or "3 new statuses". Returns false if it couldn't be shown. */
    suspend fun showNew(statuses: List<NotifiedStatus>): Boolean {
        if (statuses.isEmpty() || !canNotify()) return false
        val id = nextId.getAndIncrement()
        val first = statuses.first()
        val thumbnail = withContext(Dispatchers.IO) { thumbnail(first) }
        val encoded = statuses.map(NotifiedStatus::encode).toTypedArray()
        val single = statuses.size == 1

        val builder = baseBuilder(CHANNEL_NEW, R.drawable.ic_stat_status)
            .setContentIntent(
                NotificationIntents.openApp(context, id, id * 10, NotificationIntents.TARGET_STATUSES, "open"),
            )
            .setAutoCancel(true)
            .setLargeIcon(thumbnail)
            .addAction(
                0,
                context.getString(if (single) R.string.notify_action_save else R.string.notify_action_save_all),
                NotificationIntents.broadcast(context, NotificationIntents.ACTION_SAVE, id * 10 + 1) {
                    putExtra(NotificationIntents.EXTRA_NOTIFICATION_ID, id)
                    putExtra(NotificationIntents.EXTRA_STATUSES, encoded)
                    putExtra(NotificationIntents.EXTRA_ANALYTICS_ACTION, if (single) "save" else "save_all")
                },
            )

        if (single) {
            builder
                .setContentTitle(context.getString(R.string.notify_new_one))
                .setContentText(singleBody(first))
                .addAction(0, context.getString(R.string.notify_action_share), sharePendingIntent(id, first))
            if (first.kind == MediaKind.Image && thumbnail != null) {
                builder.setStyle(
                    NotificationCompat.BigPictureStyle().bigPicture(thumbnail).bigLargeIcon(null as Bitmap?),
                )
            }
        } else {
            builder
                .setContentTitle(
                    context.resources.getQuantityString(R.plurals.notify_new_many, statuses.size, statuses.size),
                )
                .setContentText(manyBody(statuses))
        }
        builder.addAction(
            0,
            context.getString(R.string.notify_action_open),
            NotificationIntents.openApp(context, id, id * 10 + 2, NotificationIntents.TARGET_STATUSES, "open"),
        )
        return post(id, builder.build())
    }

    /** The live watch's own notification, which Android requires while it runs. */
    fun watchingNotification(): Notification = baseBuilder(CHANNEL_WATCH, R.drawable.ic_stat_status)
        .setContentTitle(context.getString(R.string.notify_watching_title))
        .setContentText(context.getString(R.string.notify_watching_body))
        .setContentIntent(
            NotificationIntents.openApp(context, WATCHING_ID, WATCHING_ID, NotificationIntents.TARGET_STATUSES, "open"),
        )
        .setOngoing(true)
        .setSilent(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_DEFERRED)
        .addAction(
            0,
            context.getString(R.string.notify_action_stop),
            NotificationIntents.broadcast(context, NotificationIntents.ACTION_STOP_WATCH, WATCHING_ID) {},
        )
        .build()

    /** Replaces notification [id] while the save runs. */
    fun savingNotification(): Notification = baseBuilder(CHANNEL_WATCH, R.drawable.ic_stat_status)
        .setContentTitle(context.getString(R.string.notify_saving))
        .setProgress(0, 0, true)
        .setOngoing(true)
        .build()

    /** "Saved to Gallery" with View and Undo (spec 2.7 R2). [savedUris] are deleted by Undo. */
    fun showSaved(id: Int, savedUris: List<Uri>, kinds: Set<MediaKind>) {
        val title = if (savedUris.size == 1) {
            context.getString(R.string.notify_saved_one)
        } else {
            context.resources.getQuantityString(R.plurals.notify_saved_many, savedUris.size, savedUris.size)
        }
        val notification = baseBuilder(CHANNEL_WATCH, R.drawable.ic_stat_saved)
            .setContentTitle(title)
            .setContentText(folders(kinds))
            .setContentIntent(
                NotificationIntents.openApp(context, id, id * 10 + 3, NotificationIntents.TARGET_SAVED, "view"),
            )
            .setAutoCancel(true)
            .setTimeoutAfter(SAVED_TIMEOUT_MS)
            .addAction(
                0,
                context.getString(R.string.notify_action_view),
                NotificationIntents.openApp(context, id, id * 10 + 4, NotificationIntents.TARGET_SAVED, "view"),
            )
            .addAction(
                0,
                context.getString(R.string.notify_action_undo),
                NotificationIntents.broadcast(context, NotificationIntents.ACTION_UNDO, id * 10 + 5) {
                    putExtra(NotificationIntents.EXTRA_NOTIFICATION_ID, id)
                    putExtra(NotificationIntents.EXTRA_SAVED_URIS, savedUris.map(Uri::toString).toTypedArray())
                },
            )
            .build()
        post(id, notification)
    }

    /** Everything in the batch was already saved. */
    fun showAlreadySaved(id: Int, kinds: Set<MediaKind>) {
        val notification = baseBuilder(CHANNEL_WATCH, R.drawable.ic_stat_saved)
            .setContentTitle(context.getString(R.string.notify_already_saved))
            .setContentText(folders(kinds))
            .setContentIntent(
                NotificationIntents.openApp(context, id, id * 10 + 3, NotificationIntents.TARGET_SAVED, "view"),
            )
            .setAutoCancel(true)
            .setTimeoutAfter(SAVED_TIMEOUT_MS)
            .build()
        post(id, notification)
    }

    fun showSaveFailed(id: Int) {
        val notification = baseBuilder(CHANNEL_NEW, R.drawable.ic_stat_status)
            .setContentTitle(context.getString(R.string.notify_save_failed))
            .setContentText(context.getString(R.string.notify_save_failed_body))
            .setContentIntent(
                NotificationIntents.openApp(context, id, id * 10, NotificationIntents.TARGET_STATUSES, "open"),
            )
            .setAutoCancel(true)
            .build()
        post(id, notification)
    }

    fun cancel(id: Int) = manager.cancel(id)

    private fun baseBuilder(channel: String, icon: Int) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(icon)
        .setColor(BRAND_COLOR)
        .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
        .setOnlyAlertOnce(true)

    @SuppressLint("MissingPermission") // canNotify() checks it; the user can revoke it at any moment, hence the catch.
    private fun post(id: Int, notification: Notification): Boolean {
        if (!canNotify()) return false
        return try {
            manager.notify(id, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun singleBody(status: NotifiedStatus): String = context.getString(
        if (status.kind == MediaKind.Video) R.string.notify_new_video_body else R.string.notify_new_photo_body,
        appName(status.app),
    )

    /** "2 photos, 1 video · WhatsApp, Business" */
    private fun manyBody(statuses: List<NotifiedStatus>): String {
        val res = context.resources
        val photos = statuses.count { it.kind == MediaKind.Image }
        val videos = statuses.size - photos
        val counts = listOfNotNull(
            photos.takeIf { it > 0 }?.let { res.getQuantityString(R.plurals.notify_photos, it, it) },
            videos.takeIf { it > 0 }?.let { res.getQuantityString(R.plurals.notify_videos, it, it) },
        ).reduce { a, b -> context.getString(R.string.notify_list_join, a, b) }
        val apps = statuses.map { it.app }.distinct().sorted().map {
            if (it == WhatsAppApp.Business && statuses.any { s -> s.app == WhatsAppApp.WhatsApp }) {
                context.getString(R.string.app_business)
            } else {
                appName(it)
            }
        }.reduce { a, b -> context.getString(R.string.notify_list_join, a, b) }
        return context.getString(R.string.notify_body_with_apps, counts, apps)
    }

    private fun appName(app: WhatsAppApp): String = context.getString(
        if (app == WhatsAppApp.Business) R.string.app_whatsapp_business else R.string.app_whatsapp,
    )

    private fun folders(kinds: Set<MediaKind>): String =
        MediaKind.entries.filter { it in kinds }.joinToString("\n") { SaveNaming.relativePath(it).trimEnd('/') }

    /** Share sheet straight from the notification; the chooser reports back so we can count it. */
    private fun sharePendingIntent(id: Int, status: NotifiedStatus) = run {
        val uri = ShareIntents.shareableUri(context, status.uri.toUri())
        val send = Intent(Intent.ACTION_SEND).apply {
            type = status.mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chosen = NotificationIntents.broadcast(context, NotificationIntents.ACTION_SHARED, id * 10 + 6) {
            putExtra(NotificationIntents.EXTRA_NOTIFICATION_ID, id)
            putExtra(NotificationIntents.EXTRA_STATUSES, arrayOf(status.encode()))
        }
        val chooser = Intent.createChooser(send, null, chosen.intentSender).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        PendingIntent.getActivity(
            context,
            id * 10 + 7,
            chooser,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** A small preview: the photo itself or a video's first frame. Null if it can't be read. */
    private fun thumbnail(status: NotifiedStatus): Bitmap? = runCatching {
        val uri = status.uri.toUri()
        if (status.kind == MediaKind.Video) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                retriever.getFrameAtTime(0)?.let(::scaled)
            } finally {
                retriever.release()
            }
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= THUMBNAIL_PX) sample *= 2
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            }?.let(::scaled)
        }
    }.getOrNull()

    private fun scaled(bitmap: Bitmap): Bitmap {
        val longest = maxOf(bitmap.width, bitmap.height)
        if (longest <= THUMBNAIL_PX) return bitmap
        val ratio = THUMBNAIL_PX.toFloat() / longest
        return bitmap.scale((bitmap.width * ratio).toInt(), (bitmap.height * ratio).toInt())
    }

    companion object {
        const val CHANNEL_NEW = "new_statuses"
        const val CHANNEL_WATCH = "status_watch"

        /** Id of the "Saving…" notification a pre-Android 12 expedited save shows. */
        const val SAVING_ID = 1

        /** Id of the live watch's ongoing notification. */
        const val WATCHING_ID = 2

        private const val FIRST_BATCH_ID = 1_000
        private const val THUMBNAIL_PX = 512
        private const val SAVED_TIMEOUT_MS = 2L * 60 * 60 * 1000
        private const val BRAND_COLOR = 0xFF0B7A5C.toInt()
    }
}
