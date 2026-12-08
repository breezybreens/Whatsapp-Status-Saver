package com.breens.whatsappstatussaver.navigation

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.core.app.NotificationManagerCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.breens.whatsappstatussaver.R
import com.breens.whatsappstatussaver.core.design.StatusesSaverTheme
import com.breens.whatsappstatussaver.core.design.isDark
import com.breens.whatsappstatussaver.watcher.NotificationIntents
import dagger.hilt.android.AndroidEntryPoint
import io.github.joelkanyi.jenga.component.icon.JengaIcon
import io.github.joelkanyi.jenga.component.navigation.JengaNavIndicator
import io.github.joelkanyi.jenga.component.navigation.JengaNavigationBar
import io.github.joelkanyi.jenga.component.navigation.JengaNavigationBarItem
import io.github.joelkanyi.jenga.component.scaffold.JengaScaffold
import kotlin.reflect.KClass

/** Length of the animated splash icon (res/drawable/splash_icon_animated.xml). */
private const val SPLASH_ICON_MS = 800L
private const val SPLASH_EXIT_MS = 200L

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private val mainViewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate() (required since core-splashscreen 1.2).
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        val coldStart = savedInstanceState == null
        splashScreen.setKeepOnScreenCondition {
            mainViewModel.startState.value == null || (coldStart && splashIconAnimating())
        }
        // Fade out instead of cutting from the icon to the app. The icon gets its own fade: on
        // Android 12+ it draws on a separate surface that ignores the splash view's alpha.
        splashScreen.setOnExitAnimationListener { provider ->
            provider.iconView.animate()
                .alpha(0f)
                .scaleX(0.9f)
                .scaleY(0.9f)
                .setDuration(SPLASH_EXIT_MS)
                .start()
            provider.view.animate()
                .alpha(0f)
                .setDuration(SPLASH_EXIT_MS)
                .withEndAction { provider.remove() }
                .start()
        }
        if (savedInstanceState == null) {
            val fromNotification = handleNotificationIntent(intent)
            mainViewModel.trackAppOpened(source = if (fromNotification) "notification" else "launcher")
        }

        setContent {
            val startState = mainViewModel.startState.collectAsStateWithLifecycle().value ?: return@setContent
            val dark = startState.themeMode.isDark()

            // Transparent system bars whose icons follow the app theme, not the phone's.
            DisposableEffect(dark) {
                val style = if (dark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                onDispose {}
            }

            StatusesSaverTheme(mode = startState.themeMode) {
                StatusesSaverApp(
                    startDestination = startState.startDestination,
                    openTab = notificationTarget,
                    onTabOpened = { notificationTarget = null },
                )
            }
        }
    }

    /** Tab a notification asked for (see [NotificationIntents]), until the app has shown it. */
    private var notificationTarget by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (handleNotificationIntent(intent)) mainViewModel.trackAppOpened(source = "notification")
    }

    /** Returns true if [intent] came from a new-status notification's Open or View button. */
    /**
     * True while the animated splash icon (Android 12+) may still be playing on a cold start, so a
     * quick launch doesn't cut it off halfway. Counts from process start, when the system shows the
     * splash; on a warm start the process is older and this is false straight away.
     */
    private fun splashIconAnimating(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            SystemClock.uptimeMillis() - Process.getStartUptimeMillis() < SPLASH_ICON_MS

    private fun handleNotificationIntent(intent: Intent): Boolean {
        val target = intent.getStringExtra(NotificationIntents.EXTRA_TARGET) ?: return false
        intent.getStringExtra(NotificationIntents.EXTRA_ANALYTICS_ACTION)?.let(mainViewModel::trackNotificationAction)
        NotificationManagerCompat.from(this).cancel(intent.getIntExtra(NotificationIntents.EXTRA_NOTIFICATION_ID, 0))
        // Handle it once: a recreated activity gets the same intent back.
        intent.removeExtra(NotificationIntents.EXTRA_TARGET)
        notificationTarget = target
        return true
    }
}

private enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    val labelRes: Int,
    val icon: ImageVector,
) {
    Statuses(StatusesRoute, StatusesRoute::class, R.string.nav_statuses, Icons.Outlined.DonutLarge),
    Saved(SavedRoute, SavedRoute::class, R.string.nav_saved, Icons.Outlined.Download),
    Settings(SettingsRoute, SettingsRoute::class, R.string.nav_settings, Icons.Outlined.Tune),
}

@Composable
private fun StatusesSaverApp(startDestination: Any, openTab: String?, onTabOpened: () -> Unit) {
    val navController = rememberNavController()
    LaunchedEffect(openTab) {
        val tab = when (openTab) {
            NotificationIntents.TARGET_SAVED -> TopLevelDestination.Saved
            NotificationIntents.TARGET_STATUSES -> TopLevelDestination.Statuses
            else -> return@LaunchedEffect
        }
        // Only once the app is past onboarding; a notification can't exist before that.
        if (startDestination == StatusesRoute) navController.navigateToTab(tab)
        onTabOpened()
    }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // The Statuses tab swaps the bottom navigation for its own bar while selecting.
    var selecting by remember { mutableStateOf(false) }
    val showBottomBar = !selecting && TopLevelDestination.entries.any { destination.isOn(it.routeClass) }
    // The viewer draws behind the system bars and handles their insets itself.
    val fullBleed = destination.isOn(ViewerRoute::class)

    JengaScaffold(
        bottomBar = {
            if (showBottomBar) {
                BottomBar(destination = destination, navController = navController)
            }
        },
    ) { padding ->
        WhatsappStatusSaverNavHost(
            navHostController = navController,
            startDestination = startDestination,
            onSelectionModeChange = { selecting = it },
            modifier = if (fullBleed) {
                Modifier.fillMaxSize()
            } else {
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .consumeWindowInsets(padding)
            },
        )
    }
}

@Composable
private fun BottomBar(destination: NavDestination?, navController: NavHostController) {
    JengaNavigationBar {
        TopLevelDestination.entries.forEach { item ->
            val label = stringResource(item.labelRes)
            JengaNavigationBarItem(
                selected = destination.isOn(item.routeClass),
                onClick = { navController.navigateToTab(item) },
                // The label already names the tab; TalkBack would read it twice.
                icon = { JengaIcon(item.icon, contentDescription = null) },
                label = label,
                indicator = JengaNavIndicator.Pill,
            )
        }
    }
}

private fun NavHostController.navigateToTab(tab: TopLevelDestination) {
    navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

private fun NavDestination?.isOn(route: KClass<*>): Boolean =
    this?.hierarchy?.any { it.hasRoute(route) } == true
