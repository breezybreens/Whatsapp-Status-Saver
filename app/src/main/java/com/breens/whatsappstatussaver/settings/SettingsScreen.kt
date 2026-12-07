package com.breens.whatsappstatussaver.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breens.whatsappstatussaver.BuildConfig
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.preferences.domain.ThemeMode
import io.github.joelkanyi.jenga.component.card.JengaCard
import io.github.joelkanyi.jenga.component.card.JengaCardVariant
import io.github.joelkanyi.jenga.component.divider.JengaDivider
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.list.JengaListItem
import io.github.joelkanyi.jenga.component.tabs.JengaSegmentedControl
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme

private const val PRIVACY_POLICY_URL =
    "https://doc-hosting.flycricket.io/status-saver-privacy-policy/5be064ae-5023-4c71-8101-8c7afe18880d/privacy"
private const val SUPPORT_EMAIL = "mbakabreens@gmail.com"

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    SettingsContent(themeMode = themeMode, onThemeModeChange = viewModel::setThemeMode)
}

@Composable
private fun SettingsContent(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    val context = LocalContext.current
    val spacing = JengaTheme.spacing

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
                        onSelect = { onThemeModeChange(modes[it]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        item {
            SettingsGroup(title = stringResource(R.string.settings_about)) {
                JengaListItem(
                    headline = stringResource(R.string.settings_send_feedback),
                    onClick = { sendSupportEmail(context) },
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

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        // No browser installed; nothing useful to do.
    }
}

private fun sendSupportEmail(context: Context) {
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri()).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.settings_feedback_subject))
    }
    try {
        context.startActivity(Intent.createChooser(intent, null))
    } catch (_: ActivityNotFoundException) {
        // No email app installed.
    }
}
