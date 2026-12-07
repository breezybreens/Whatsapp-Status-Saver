package com.breens.whatsappstatussaver.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.breens.whatsappstatussaver.R
import io.github.joelkanyi.jenga.component.button.JengaButton
import io.github.joelkanyi.jenga.component.button.JengaButtonSize
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.theme.JengaTheme

/** Welcome, the first onboarding step (prototype "onboarding" screen). */
@Composable
fun OnboardingScreen(
    onGetStarted: () -> Unit,
    @Suppress("UNUSED_PARAMETER") viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val spacing = JengaTheme.spacing
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JengaTheme.colors.background)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = spacing.lg),
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Illustration()
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            JengaText(
                text = stringResource(R.string.onboarding_title),
                style = JengaTheme.typography.headingLarge,
                modifier = Modifier.semantics { heading() },
            )
            JengaText(
                text = stringResource(R.string.onboarding_body),
                style = JengaTheme.typography.bodyLarge,
                color = JengaTheme.colors.textMuted,
            )
        }
        JengaButton(
            text = stringResource(R.string.onboarding_get_started),
            onClick = onGetStarted,
            size = JengaButtonSize.Large,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** Three status cards fanned out, as in the prototype. Decorative. */
@Composable
private fun Illustration() {
    val colors = JengaTheme.colors
    // The prototype's tile tints t0 and t2, in the matching theme.
    val dark = colors.background.luminance() < 0.5f
    val left = if (dark) Color(0xFF22322D) else Color(0xFFD3E5DD)
    val right = if (dark) Color(0xFF212A38) else Color(0xFFD3DBEA)
    Box(Modifier.size(250.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Card(color = left, modifier = Modifier.offset(x = (-42).dp, y = 8.dp).rotate(-8f))
        Card(color = right, modifier = Modifier.offset(x = 42.dp, y = 8.dp).rotate(8f))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(width = 130.dp, height = 196.dp)
                .shadow(8.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(colors.surface),
        ) {
            JengaIcon(Icons.Outlined.DonutLarge, contentDescription = null, tint = colors.brand, size = 56.dp)
        }
    }
}

@Composable
private fun Card(color: Color, modifier: Modifier) {
    Box(
        modifier
            .size(width = 130.dp, height = 180.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(color),
    )
}
