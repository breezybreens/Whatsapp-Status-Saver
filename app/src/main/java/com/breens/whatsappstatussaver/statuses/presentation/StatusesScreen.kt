package com.breens.whatsappstatussaver.statuses.presentation

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.breens.whatsappstatussaver.core.access.AccessRequest
import com.breens.whatsappstatussaver.statuses.presentation.components.EmptyComponent
import com.breens.whatsappstatussaver.statuses.presentation.components.FulImageDialog
import com.breens.whatsappstatussaver.statuses.presentation.components.HelpInstructionsDialog
import com.breens.whatsappstatussaver.statuses.presentation.components.LoadingAnimation
import com.breens.whatsappstatussaver.statuses.presentation.components.StatusesGrid
import kotlinx.coroutines.launch

@Composable
fun StatusesScreen(
    viewModel: StatusesViewModel,
    playVideo: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val snackBarHostState = remember { SnackbarHostState() }

    // Android 10+: system folder picker, opened on the app's .Statuses folder.
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        viewModel.sendEvent(StatusesScreenUiEvents.FolderPicked(treeUri))
    }

    // Android 7–9: storage permission.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        viewModel.sendEvent(StatusesScreenUiEvents.PermissionsResult(allGranted = results.isNotEmpty() && results.values.all { it }))
    }

    LaunchedEffect(Unit) {
        viewModel.sendEvent(StatusesScreenUiEvents.Refresh)
        viewModel.effects.collect { effect ->
            when (effect) {
                // showSnackbar suspends until dismissed; don't let it hold up later effects.
                is StatusesScreenEffect.ShowSnackBar -> launch {
                    snackBarHostState.currentSnackbarData?.dismiss()
                    snackBarHostState.showSnackbar(effect.message)
                }
                is StatusesScreenEffect.RequestAccess -> when (val request = effect.request) {
                    is AccessRequest.FolderPicker -> try {
                        folderPicker.launch(request.initialUri)
                    } catch (_: ActivityNotFoundException) {
                        // Some trimmed-down ROMs ship without the system file picker.
                        viewModel.sendEvent(StatusesScreenUiEvents.FolderPicked(null))
                    }
                    is AccessRequest.RuntimePermissions -> permissionLauncher.launch(request.permissions.toTypedArray())
                }
                is StatusesScreenEffect.StartShare -> context.startActivity(effect.intent)
                is StatusesScreenEffect.PlayVideo -> playVideo(effect.videoUri)
            }
        }
    }

    val statusesScreenUiState by viewModel.statusesScreenUiState.collectAsState()

    StatusesScreenContent(
        statusesScreenUiState = statusesScreenUiState,
        snackBarHostState = snackBarHostState,
        sendEvent = viewModel::sendEvent,
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun StatusesScreenContent(
    statusesScreenUiState: StatusesScreenUiState,
    snackBarHostState: SnackbarHostState,
    sendEvent: (StatusesScreenUiEvents) -> Unit,
) {
    Scaffold(
        snackbarHost = {
            SnackbarHost(
                hostState = snackBarHostState,
                snackbar = {
                    Snackbar(
                        modifier = Modifier.padding(16.dp),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (statusesScreenUiState.imageSavedSuccessfully) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                                contentDescription = null,
                                tint = if (statusesScreenUiState.imageSavedSuccessfully) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            )

                            Text(
                                text = it.visuals.message,
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.W500),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            )
        },
    ) { paddingValues ->
        if (statusesScreenUiState.showFullImageDialog) {
            FulImageDialog(
                imageUri = statusesScreenUiState.imageUriClicked,
                closeDialog = { sendEvent(StatusesScreenUiEvents.CloseFullImage) },
            )
        }

        if (statusesScreenUiState.helpInstructionsIsDialogOpen) {
            HelpInstructionsDialog(
                closeDialog = { sendEvent(StatusesScreenUiEvents.ShowHelpInstructions(show = false)) },
            )
        }

        if (statusesScreenUiState.isLoading) {
            LoadingAnimation()
        }

        if (!statusesScreenUiState.isLoading && statusesScreenUiState.items.isEmpty()) {
            EmptyComponent(
                reason = statusesScreenUiState.emptyReason,
                allowAccess = { sendEvent(StatusesScreenUiEvents.RetryAccess) },
                showHelpInstructions = { sendEvent(StatusesScreenUiEvents.ShowHelpInstructions(show = true)) },
            )
        }

        if (!statusesScreenUiState.isLoading && statusesScreenUiState.items.isNotEmpty()) {
            Column(
                modifier = Modifier.padding(paddingValues),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                TabRow(selectedTabIndex = statusesScreenUiState.selectedTab) {
                    statusesScreenUiState.tabs.forEach { tabItem ->
                        Tab(
                            modifier = Modifier.padding(14.dp),
                            selected = statusesScreenUiState.selectedTab == tabItem.index,
                            onClick = { sendEvent(StatusesScreenUiEvents.ChangeTab(tab = tabItem.index)) },
                        ) {
                            Text(
                                text = tabItem.title,
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                }

                if (statusesScreenUiState.media.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = if (statusesScreenUiState.selectedTab == 0) "No photo statuses yet" else "No video statuses yet",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    StatusesGrid(
                        media = statusesScreenUiState.media,
                        saveMediaFile = { sendEvent(StatusesScreenUiEvents.SaveMediaFile(it)) },
                        shareMediaFile = { sendEvent(StatusesScreenUiEvents.ShareMediaFile(it)) },
                        openItem = { sendEvent(StatusesScreenUiEvents.OpenItem(it)) },
                    )
                }
            }
        }
    }
}
