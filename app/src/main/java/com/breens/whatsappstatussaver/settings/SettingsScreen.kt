package com.breens.whatsappstatussaver.settings

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breens.whatsappstatussaver.BuildConfig
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.locale.AppLanguage
import com.breens.whatsappstatussaver.core.model.MediaKind
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import com.breens.whatsappstatussaver.core.save.SaveNaming
import com.breens.whatsappstatussaver.preferences.domain.ThemeMode
import io.github.joelkanyi.jenga.component.card.JengaCard
import io.github.joelkanyi.jenga.component.card.JengaCardVariant
import io.github.joelkanyi.jenga.component.divider.JengaDivider
import io.github.joelkanyi.jenga.component.feedback.JengaBottomSheet
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.list.JengaListItem
import io.github.joelkanyi.jenga.component.list.JengaRadioListItem
import io.github.joelkanyi.jenga.component.selection.JengaToggle
import io.github.joelkanyi.jenga.component.tabs.JengaSegmentedControl
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme

private const val PRIVACY_POLICY_URL =
    "https://doc-hosting.flycricket.io/status-saver-privacy-policy/5be064ae-5023-4c71-8101-8c7afe18880d/privacy"
private const val SUPPORT_EMAIL = "mbakabreens@gmail.com"

@Composable
fun SettingsScreen(
    openApps: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val analyticsEnabled by viewModel.analyticsEnabled.collectAsStateWithLifecycle()
    val readApps by viewModel.readApps.collectAsStateWithLifecycle()
    val notifyEnabled by viewModel.notifyEnabled.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshApps() }

    val context = LocalContext.current
    val spacing = JengaTheme.spacing
    var choosingLanguage by rememberSaveable { mutableStateOf(false) }
    // Read on each composition: the activity is recreated when the language changes.
    val language = AppLanguage.current()

    if (choosingLanguage) {
        LanguageSheet(
            current = language,
            onPick = {
                choosingLanguage = false
                viewModel.setLanguage(it)
            },
            onDismiss = { choosingLanguage = false },
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(spacing.lg),
    ) {
        item {
            JengaText(
                text = stringResource(R.string.nav_settings),
                style = JengaTheme.typography.headingMedium,
                modifier = Modifier
                    .padding(horizontal = spacing.xs)
                    .semantics { heading() },
            )
        }

        item {
            SettingsGroup(title = stringResource(R.string.settings_appearance)) {
                Column(
                    modifier = Modifier.padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    JengaText(text = stringResource(R.string.settings_theme), style = JengaTheme.typography.titleMedium)
                    val modes = ThemeMode.entries
                    JengaSegmentedControl(
                        selectedIndex = modes.indexOf(themeMode),
                        segments = modes.map { stringResource(it.labelRes) },
                        onSelect = { viewModel.setThemeMode(modes[it]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (BuildConfig.FEATURE_STATUS_WATCHER) {
            item {
                SettingsGroup(title = stringResource(R.string.settings_new_statuses)) {
                    NotifyRow(enabled = notifyEnabled, onChange = viewModel::setNotifyEnabled)
                }
            }
        }

        item {
            SettingsGroup(title = stringResource(R.string.settings_storage)) {
                JengaListItem(
                    headline = stringResource(R.string.settings_language),
                    supporting = language.label(),
                    onClick = { choosingLanguage = true },
                    trailingContent = {
                        JengaIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    },
                )
                JengaDivider()
                JengaListItem(
                    headline = stringResource(R.string.settings_whatsapp_apps),
                    supporting = readApps?.let { appsSummary(context, it) },
                    onClick = openApps,
                    trailingContent = {
                        JengaIcon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    },
                )
                JengaDivider()
                // Where saves go. Not a choice: MediaStore decides the top-level folder.
                JengaListItem(
                    headline = stringResource(R.string.settings_save_to),
                    supporting = stringResource(
                        R.string.settings_save_to_value,
                        SaveNaming.relativePath(MediaKind.Image).trimEnd('/'),
                        SaveNaming.relativePath(MediaKind.Video).trimEnd('/'),
                    ),
                    supportingMaxLines = 2,
                )
            }
        }

        item {
            SettingsGroup(title = stringResource(R.string.settings_privacy)) {
                JengaListItem(
                    headline = stringResource(R.string.settings_usage_data),
                    supporting = stringResource(R.string.settings_usage_data_body),
                    supportingMaxLines = 3,
                    modifier = Modifier.toggleable(
                        value = analyticsEnabled,
                        role = Role.Switch,
                        onValueChange = viewModel::setAnalyticsEnabled,
                    ),
                    trailingContent = { JengaToggle(checked = analyticsEnabled, onCheckedChange = null) },
                )
                JengaDivider()
                JengaListItem(
                    headline = stringResource(R.string.settings_privacy_policy),
                    onClick = { openUrl(context, PRIVACY_POLICY_URL) },
                    trailingContent = {
                        JengaIcon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                    },
                )
            }
        }

        item {
            SettingsGroup(title = stringResource(R.string.settings_about)) {
                JengaListItem(
                    headline = stringResource(R.string.settings_rate),
                    onClick = { openPlayListing(context) },
                    trailingContent = {
                        JengaIcon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null)
                    },
                )
                JengaDivider()
                JengaListItem(
                    headline = stringResource(R.string.settings_send_feedback),
                    onClick = { sendSupportEmail(context) },
                )
            }
        }

        item {
            JengaText(
                text = stringResource(R.string.settings_version, BuildConfig.VERSION_NAME),
                style = JengaTheme.typography.bodySmall,
                color = JengaTheme.colors.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * "Notify me about new statuses". The switch shows whether notifications will actually appear:
 * it reads off while Android blocks them, even if the user turned the setting on.
 */
@Composable
private fun NotifyRow(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var allowed by remember { mutableStateOf(notificationsAllowed(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = notificationsAllowed(context) }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = notificationsAllowed(context)
        when {
            granted -> onChange(true)
            // Denied for good: the system won't ask again, so send the user to the app's settings.
            activity != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.POST_NOTIFICATIONS) ->
                openNotificationSettings(context)
        }
    }

    val checked = enabled && allowed
    JengaListItem(
        headline = stringResource(R.string.settings_notify),
        supporting = stringResource(
            if (enabled && !allowed) R.string.settings_notify_blocked else R.string.settings_notify_body,
        ),
        supportingMaxLines = 3,
        modifier = Modifier.toggleable(
            value = checked,
            role = Role.Switch,
            onValueChange = { on ->
                when {
                    !on -> onChange(false)
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                        PackageManager.PERMISSION_GRANTED ->
                        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    !allowed -> {
                        onChange(true)
                        openNotificationSettings(context)
                    }
                    else -> onChange(true)
                }
            },
        ),
        trailingContent = { JengaToggle(checked = checked, onCheckedChange = null) },
    )
}

private fun notificationsAllowed(context: Context): Boolean {
    val permitted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    return permitted && NotificationManagerCompat.from(context).areNotificationsEnabled()
}

private fun openNotificationSettings(context: Context) {
    val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    } else {
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
    }
    runCatching { context.startActivity(intent) }
}

@Composable
private fun AppLanguage.label(): String = endonym ?: stringResource(R.string.settings_language_system)

@Composable
private fun LanguageSheet(current: AppLanguage, onPick: (AppLanguage) -> Unit, onDismiss: () -> Unit) {
    JengaBottomSheet(onDismissRequest = onDismiss) {
        JengaText(
            text = stringResource(R.string.settings_language),
            style = JengaTheme.typography.titleLarge,
            modifier = Modifier
                .padding(horizontal = JengaTheme.spacing.md, vertical = JengaTheme.spacing.sm)
                .semantics { heading() },
        )
        AppLanguage.entries.forEach { language ->
            JengaRadioListItem(
                headline = language.label(),
                selected = language == current,
                onClick = { onPick(language) },
            )
        }
        Spacer(Modifier.navigationBarsPadding().padding(bottom = JengaTheme.spacing.md))
    }
}

/** An uppercase label above a card, as in the prototype's Settings screen. */
@Composable
private fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(JengaTheme.spacing.sm)) {
        JengaText(
            text = title.uppercase(),
            style = JengaTheme.typography.label,
            color = JengaTheme.colors.textMuted,
            modifier = Modifier
                .padding(horizontal = JengaTheme.spacing.xs)
                .semantics { heading() },
        )
        JengaCard(variant = JengaCardVariant.Outlined, contentPadding = PaddingValues()) {
            content()
        }
    }
}

private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.System -> R.string.theme_system
        ThemeMode.Light -> R.string.theme_light
        ThemeMode.Dark -> R.string.theme_dark
    }

private fun appsSummary(context: Context, apps: List<WhatsAppApp>): String = when {
    apps.isEmpty() -> context.getString(R.string.settings_apps_none)
    apps.size == WhatsAppApp.entries.size -> context.getString(R.string.settings_apps_both)
    apps.single() == WhatsAppApp.Business -> context.getString(R.string.app_whatsapp_business)
    else -> context.getString(R.string.app_whatsapp)
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        // No browser installed; nothing useful to do.
    }
}

/**
 * The Play listing, not the in-app review sheet: Play may silently skip that sheet (quota), which
 * would make this button look broken. The in-app review is asked for after saves (spec 2.5 R5).
 */
private fun openPlayListing(context: Context) {
    val id = context.packageName
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=$id".toUri()))
    } catch (_: ActivityNotFoundException) {
        openUrl(context, "https://play.google.com/store/apps/details?id=$id")
    }
}

private fun sendSupportEmail(context: Context) {
    // Device details help reproduce OEM-specific folder and permission bugs.
    val details = context.getString(
        R.string.settings_feedback_body,
        BuildConfig.VERSION_NAME,
        "${Build.MANUFACTURER} ${Build.MODEL}",
        "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
    )
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.settings_feedback_subject))
        putExtra(Intent.EXTRA_TEXT, details)
    }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        // No email app installed.
    }
}
