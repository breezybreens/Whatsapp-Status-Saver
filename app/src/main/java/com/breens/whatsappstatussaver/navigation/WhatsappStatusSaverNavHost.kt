package com.breens.whatsappstatussaver.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.breens.whatsappstatussaver.onboarding.OnboardingScreen
import com.breens.whatsappstatussaver.player.presentation.PreviewVideoScreen
import com.breens.whatsappstatussaver.saved.SavedScreen
import com.breens.whatsappstatussaver.settings.SettingsScreen
import com.breens.whatsappstatussaver.statuses.presentation.StatusesScreen
import com.breens.whatsappstatussaver.statuses.presentation.StatusesViewModel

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
            OnboardingScreen(
                navigateToStatusScreen = {
                    navHostController.navigate(StatusesRoute) {
                        // Back from Statuses should leave the app, not return to onboarding.
                        popUpTo<OnboardingRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<StatusesRoute> {
            StatusesScreen(
                viewModel = statusesViewModel,
                playVideo = { uri -> navHostController.navigate(VideoRoute(uri = uri.toString())) },
                onSelectionModeChange = onSelectionModeChange,
            )
        }

        composable<SavedRoute> {
            SavedScreen(
                playVideo = { uri -> navHostController.navigate(VideoRoute(uri = uri.toString())) },
                onSelectionModeChange = onSelectionModeChange,
            )
        }

        composable<SettingsRoute> {
            SettingsScreen()
        }

        composable<VideoRoute> { backStackEntry ->
            PreviewVideoScreen(
                videoUri = backStackEntry.toRoute<VideoRoute>().uri,
                navigateBack = { navHostController.popBackStack() },
            )
        }
    }
}
