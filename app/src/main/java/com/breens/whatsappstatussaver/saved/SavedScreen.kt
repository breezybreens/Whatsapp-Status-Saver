package com.breens.whatsappstatussaver.saved

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.breens.whatsappstatussaver.R
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.state.JengaEmptyState

/** Saved tab (spec 2.1 R2). Placeholder until the MediaStore-backed list lands later in M2. */
@Composable
fun SavedScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        JengaEmptyState(
            title = stringResource(R.string.saved_empty_title),
            description = stringResource(R.string.saved_empty_body),
            icon = { JengaIcon(Icons.Outlined.Download, contentDescription = null) },
        )
    }
}
