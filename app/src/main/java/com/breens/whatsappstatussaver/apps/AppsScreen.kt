package com.breens.whatsappstatussaver.apps

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.access.rememberAccessRequester
import com.breens.whatsappstatussaver.core.model.WhatsAppApp
import io.github.joelkanyi.jenga.component.button.JengaButton
import io.github.joelkanyi.jenga.component.button.JengaButtonSize
import io.github.joelkanyi.jenga.component.button.JengaButtonVariant
import io.github.joelkanyi.jenga.component.button.JengaIconButton
import io.github.joelkanyi.jenga.component.feedback.JengaDialog
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarHost
import io.github.joelkanyi.jenga.component.feedback.JengaSnackbarTone
import io.github.joelkanyi.jenga.component.feedback.rememberJengaSnackbarHostState
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.selection.JengaCheckbox
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme
import kotlinx.coroutines.launch

/** "Which WhatsApp do you use?": onboarding step two, and Settings › WhatsApp apps. */
@Composable
fun AppsScreen(onBack: () -> Unit, onDone: () -> Unit, viewModel: AppsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val snackbarHostState = rememberJengaSnackbarHostState()
    val currentOnDone by rememberUpdatedState(onDone)
    val requestAccess = rememberAccessRequester(
        onFolderPicked = viewModel::onFolderPicked,
        onPermissionsResult = viewModel::onPermissionsResult,
    )

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is AppsEffect.RequestAccess -> requestAccess(effect.request)

                is AppsEffect.Message -> launch {
                    snackbarHostState.showSnackbar(
                        message = effect.text.asString(resources),
                        tone = JengaSnackbarTone.Error,
                    )
                }

                AppsEffect.Done -> currentOnDone()
            }
        }
    }

    if (state.showWhy) {
        JengaDialog(
            onDismissRequest = { viewModel.showWhy(false) },
            title = stringResource(R.string.apps_why_title),
            text = stringResource(R.string.apps_why_body),
            confirmButton = {
                JengaButton(text = stringResource(R.string.action_got_it), onClick = { viewModel.showWhy(false) })
            },
        )
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(JengaTheme.colors.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                JengaIconButton(onClick = onBack, modifier = Modifier.padding(start = 0.dp)) {
                    JengaIcon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                    )
                }
                JengaText(
                    text = stringResource(R.string.apps_title),
                    style = JengaTheme.typography.headingMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Instructions()
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.rows.forEach { row -> AppCard(row = row, onToggle = { viewModel.toggle(row.app) }) }
                }
                Hint(stringResource(R.string.statuses_empty_none_body))
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                JengaButton(
                    text = stringResource(
                        when {
                            state.anyInstalled && state.needsGrant -> R.string.apps_allow
                            state.fromSettings -> R.string.apps_done
                            else -> R.string.apps_continue
                        },
                    ),
                    onClick = viewModel::allow,
                    enabled = state.canContinue,
                    loading = state.working,
                    size = JengaButtonSize.Large,
                    modifier = Modifier.fillMaxWidth(),
                )
                JengaButton(
                    text = stringResource(R.string.apps_why),
                    onClick = { viewModel.showWhy(true) },
                    variant = JengaButtonVariant.Ghost,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        JengaSnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .safeDrawingPadding()
                .padding(bottom = 120.dp),
        )
    }
}

@Composable
private fun Instructions() {
    val useFolder = stringResource(R.string.apps_use_this_folder)
    val allow = stringResource(R.string.apps_allow_button)
    val text = stringResource(R.string.apps_body, useFolder, allow)
    // Bold the two button names the user has to look for in the system picker.
    val styled = buildAnnotatedString {
        append(text)
        listOf(useFolder, allow).forEach { word ->
            val start = text.indexOf(word)
            if (start >=
                0
            ) {
                addStyle(
                    SpanStyle(fontWeight = FontWeight.SemiBold, color = JengaTheme.colors.textPrimary),
                    start,
                    start + word.length,
                )
            }
        }
    }
    JengaText(text = styled, style = JengaTheme.typography.bodyLarge, color = JengaTheme.colors.textMuted)
}

/** The prototype's tinted note. JengaInfoBar keeps to one line, which cuts this text off. */
@Composable
private fun Hint(text: String) {
    val colors = JengaTheme.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.brandSubtle)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        JengaIcon(Icons.Outlined.Info, contentDescription = null, tint = colors.onBrandSubtle, size = 20.dp)
        JengaText(text = text, style = JengaTheme.typography.bodyMedium, color = colors.onBrandSubtle)
    }
}

@Composable
private fun AppCard(row: AppRow, onToggle: () -> Unit) {
    val colors = JengaTheme.colors
    val name = stringResource(
        if (row.app ==
            WhatsAppApp.Business
        ) {
            R.string.app_whatsapp_business
        } else {
            R.string.app_whatsapp
        },
    )
    val status = when {
        !row.installed -> stringResource(R.string.apps_not_installed)

        row.granted && row.statusCount != null ->
            pluralStringResource(R.plurals.apps_statuses_found, row.statusCount, row.statusCount)

        row.granted -> stringResource(R.string.apps_access_granted)

        else -> stringResource(R.string.apps_installed)
    }
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(if (row.selected) 2.dp else 1.dp, if (row.selected) colors.brand else colors.border, shape)
            .toggleable(value = row.selected, enabled = row.installed, role = Role.Checkbox, onValueChange = {
                onToggle()
            })
            .alpha(if (row.installed) 1f else 0.55f)
            .padding(16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(colors.brandSubtle),
        ) {
            JengaText(
                text = stringResource(
                    if (row.app ==
                        WhatsAppApp.Business
                    ) {
                        R.string.app_business
                    } else {
                        R.string.app_whatsapp
                    },
                ).take(1),
                style = JengaTheme.typography.titleMedium,
                color = colors.onBrandSubtle,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            JengaText(text = name, style = JengaTheme.typography.titleMedium)
            JengaText(text = status, style = JengaTheme.typography.bodySmall, color = colors.textMuted)
        }
        // The whole card toggles; the checkbox only shows the state.
        JengaCheckbox(checked = row.selected, onCheckedChange = null, enabled = row.installed)
        Spacer(Modifier.size(0.dp))
    }
}
