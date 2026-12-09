package com.breens.whatsappstatussaver.core.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.breens.whatsappstatussaver.R
import io.github.joelkanyi.jenga.component.button.JengaButton
import io.github.joelkanyi.jenga.component.button.JengaButtonVariant
import io.github.joelkanyi.jenga.component.button.JengaIconButton
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme

/**
 * *n selected · Share · [primary]*, shown in place of the bottom navigation while selecting
 * (spec 2.1 R4). The primary action is Save all on Statuses and Delete on Saved.
 */
@Composable
fun SelectionBar(
    count: Int,
    onCancel: () -> Unit,
    onShare: () -> Unit,
    primaryLabel: String,
    onPrimary: () -> Unit,
    primaryVariant: JengaButtonVariant = JengaButtonVariant.Primary,
    primaryLoading: Boolean = false,
) {
    val spacing = JengaTheme.spacing
    val divider = JengaTheme.colors.border
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(JengaTheme.colors.surface)
            .drawBehind { drawLine(divider, Offset.Zero, Offset(size.width, 0f), strokeWidth = 1.dp.toPx()) }
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = spacing.md, vertical = spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(spacing.sm),
    ) {
        JengaIconButton(onClick = onCancel) {
            JengaIcon(Icons.Rounded.Close, contentDescription = stringResource(R.string.statuses_cancel_selection))
        }
        JengaText(
            text = pluralStringResource(R.plurals.statuses_selected_count, count, count),
            style = JengaTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        JengaButton(
            text = stringResource(R.string.statuses_share),
            onClick = onShare,
            variant = JengaButtonVariant.Outline,
        )
        JengaButton(text = primaryLabel, onClick = onPrimary, variant = primaryVariant, loading = primaryLoading)
    }
}
