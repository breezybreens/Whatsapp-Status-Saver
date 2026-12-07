package com.breens.whatsappstatussaver.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.breens.whatsappstatussaver.apps.AppsScreen
import com.breens.whatsappstatussaver.onboarding.OnboardingScreen
import com.breens.whatsappstatussaver.saved.SavedScreen
import com.breens.whatsappstatussaver.settings.SettingsScreen
import com.breens.whatsappstatussaver.statuses.presentation.StatusesScreen
import com.breens.whatsappstatussaver.statuses.presentation.StatusesViewModel
import com.breens.whatsappstatussaver.viewer.ViewerScreen

@Composable
fun WhatsappStatusSaverNavHost(
    navHostController: NavHostController,
    startDestination: Any,
    onSelectionModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    statusesViewModel: StatusesViewModel = hiltViewModel(),
) {
    NavHost(
        navController = navHostController,
        startDestination = startDestination,
        modifier = modifier,
        enterTransition = { fadeIn() },
        exitTransition = { fadeOut() },
    ) {
        composable<OnboardingRoute> {
            OnboardingScreen(onGetStarted = { navHostController.navigate(AppsRoute()) })
        }

        composable<AppsRoute> { entry ->
            val fromSettings = entry.toRoute<AppsRoute>().fromSettings
            AppsScreen(
                onBack = { navHostController.popBackStack() },
                onDone = {
                    if (fromSettings) {
                        navHostController.popBackStack()
                    } else {
                        navHostController.navigate(StatusesRoute) {
                            // Back from Statuses should leave the app, not return to onboarding.
                            popUpTo<OnboardingRoute> { inclusive = true }
                        }
                    }
                },
            )
        }

        composable<StatusesRoute> {
            StatusesScreen(
                viewModel = statusesViewModel,
                openViewer = { index -> navHostController.navigate(ViewerRoute(startIndex = index)) },
                onSelectionModeChange = onSelectionModeChange,
            )
        }

        composable<SavedRoute> {
            SavedScreen(
                openViewer = { index -> navHostController.navigate(ViewerRoute(startIndex = index)) },
                onSelectionModeChange = onSelectionModeChange,
            )
        }

        composable<SettingsRoute> {
            SettingsScreen(openApps = { navHostController.navigate(AppsRoute(fromSettings = true)) })
        }

        composable<ViewerRoute> {
            ViewerScreen(onClose = { navHostController.popBackStack() })
        }
    }
}
