package com.breens.whatsappstatussaver.spike

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import io.github.joelkanyi.jenga.component.button.JengaButton
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.image.JengaImage
import io.github.joelkanyi.jenga.component.layout.JengaGrid
import io.github.joelkanyi.jenga.component.navigation.JengaNavigationBar
import io.github.joelkanyi.jenga.component.navigation.JengaNavigationBarItem
import io.github.joelkanyi.jenga.component.scaffold.JengaScaffold
import io.github.joelkanyi.jenga.component.scaffold.JengaTopAppBar
import io.github.joelkanyi.jenga.component.selection.JengaToggle
import io.github.joelkanyi.jenga.component.state.JengaEmptyState
import io.github.joelkanyi.jenga.component.tabs.JengaSegmentedControl
import io.github.joelkanyi.jenga.component.text.JengaText
import io.github.joelkanyi.jenga.foundation.brand.JengaCornerStyle
import io.github.joelkanyi.jenga.foundation.brand.jengaBrand
import io.github.joelkanyi.jenga.theme.JengaTheme

/**
 * M0 spike: proves Jenga compiles against our toolchain and can express the 2.0 Statuses
 * screen (see docs/SPEC-2.0.md §2.1). Debug source set only; not shipped. Replaced in M2.
 */
private val StatusesBrand = jengaBrand(
    seed = Color(0xFF0B7A5C),
    corner = JengaCornerStyle.Rounded,
)

@Composable
fun JengaSpikeStatusesScreen(showEmpty: Boolean = false) {
    JengaTheme(brand = StatusesBrand) {
        var tab by remember { mutableIntStateOf(0) }
        var nav by remember { mutableIntStateOf(0) }
        var notify by remember { mutableStateOf(false) }

        JengaScaffold(
            topBar = { JengaTopAppBar(title = "Statuses", subtitle = "All apps") },
            bottomBar = {
                JengaNavigationBar {
                    JengaNavigationBarItem(
                        selected = nav == 0,
                        onClick = { nav = 0 },
                        icon = { JengaIcon(Icons.Outlined.Tune, contentDescription = null) },
                        label = "Statuses",
                    )
                    JengaNavigationBarItem(
                        selected = nav == 1,
                        onClick = { nav = 1 },
                        icon = { JengaIcon(Icons.Outlined.Download, contentDescription = null) },
                        label = "Saved",
                    )
                    JengaNavigationBarItem(
                        selected = nav == 2,
                        onClick = { nav = 2 },
                        icon = { JengaIcon(Icons.Outlined.Settings, contentDescription = null) },
                        label = "Settings",
                    )
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .padding(JengaTheme.spacing.md),
                verticalArrangement = Arrangement.spacedBy(JengaTheme.spacing.md),
            ) {
                JengaSegmentedControl(
                    selectedIndex = tab,
                    segments = listOf("Photos 8", "Videos 4", "Saved"),
                    onSelect = { tab = it },
                    modifier = Modifier.fillMaxWidth(),
                )

                Column(verticalArrangement = Arrangement.spacedBy(JengaTheme.spacing.xs)) {
                    JengaText(text = "Notify me about new statuses", style = JengaTheme.typography.titleSmall)
                    JengaToggle(checked = notify, onCheckedChange = { notify = it })
                }

                if (showEmpty) {
                    JengaEmptyState(
                        title = "No statuses yet",
                        description = "Open a status in WhatsApp, then come back here to save it.",
                        icon = { JengaIcon(Icons.Outlined.Notifications, contentDescription = null) },
                        actionLabel = "Open WhatsApp",
                        onAction = {},
                    )
                } else {
                    JengaGrid(
                        columns = 3,
                        horizontalSpace = JengaTheme.spacing.xs,
                        verticalSpace = JengaTheme.spacing.xs,
                    ) {
                        repeat(6) {
                            // In the app this is uri.toString(): Jenga passes the string straight to Coil 3,
                            // which resolves content:// and file:// URIs.
                            JengaImage(
                                url = null,
                                contentDescription = "Photo status",
                                modifier = Modifier.aspectRatio(0.75f),
                            )
                        }
                    }
                    JengaButton(text = "Save all", onClick = {}, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Preview(name = "Light", showSystemUi = true)
@Preview(name = "Dark", showSystemUi = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun JengaSpikeStatusesPreview() = JengaSpikeStatusesScreen()

@Preview(name = "Empty", showSystemUi = true)
@Composable
private fun JengaSpikeEmptyPreview() = JengaSpikeStatusesScreen(showEmpty = true)
