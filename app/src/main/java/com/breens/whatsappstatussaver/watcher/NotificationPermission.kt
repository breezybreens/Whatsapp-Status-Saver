package com.breens.whatsappstatussaver.watcher

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/** True if our notifications can appear: allowed on Android 13+ and not blocked in system settings. */
fun notificationsAllowed(context: Context): Boolean {
    val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
}

fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }
    runCatching { context.startActivity(intent) }
}

/** What to do when the notification prompt comes back refused (Android 13+). */
internal enum class AfterRefusal { StayInApp, OpenSettings }

/**
 * [rationaleBefore] and [rationaleAfter] are `shouldShowRequestPermissionRationale` before and
 * after asking. If Android couldn't explain either time, it no longer shows the prompt, so the
 * refusal came without one: send the user to settings, where they can allow notifications.
 * Otherwise they saw the prompt and said no (the second "Don't allow" turns rationale off): stay.
 */
internal fun afterRefusal(rationaleBefore: Boolean, rationaleAfter: Boolean): AfterRefusal =
    if (!rationaleBefore && !rationaleAfter) AfterRefusal.OpenSettings else AfterRefusal.StayInApp

/**
 * Returns an action that turns on new-status notifications: it asks for POST_NOTIFICATIONS on
 * Android 13+ and calls [onAllowed] once granted. [onRefused] runs when they decline the prompt;
 * they stay in the app, even after the refusal that stops Android from asking again. When Android
 * no longer shows the prompt, or notifications are off in system settings, it calls [onAllowed]
 * and opens the app's notification settings so they can allow them there.
 */
@Composable
fun rememberTurnOnNotifications(onAllowed: () -> Unit, onRefused: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val currentOnAllowed by rememberUpdatedState(onAllowed)
    val currentOnRefused by rememberUpdatedState(onRefused)
    var rationaleBefore by rememberSaveable { mutableStateOf(false) }

    fun canShowRationale() = activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS)

    fun allowInSettings() {
        currentOnAllowed()
        openNotificationSettings(context)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        when {
            granted -> currentOnAllowed()
            afterRefusal(rationaleBefore, canShowRationale()) == AfterRefusal.OpenSettings -> allowInSettings()
            else -> currentOnRefused()
        }
    }

    return {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED -> {
                rationaleBefore = canShowRationale()
                permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }

            !notificationsAllowed(context) -> allowInSettings()

            else -> currentOnAllowed()
        }
    }
}
