package com.dripclient.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.dripclient.app.AppContainer
import com.dripclient.app.data.license.LicenseState
import com.dripclient.app.data.settings.Settings
import com.dripclient.app.ui.nav.Routes
import com.dripclient.app.ui.screens.ActivationScreen
import com.dripclient.app.ui.screens.CrosshairScreen
import com.dripclient.app.ui.screens.DisplayScreen
import com.dripclient.app.ui.screens.GuideDetailScreen
import com.dripclient.app.ui.screens.GuideScreen
import com.dripclient.app.ui.screens.HelpScreen
import com.dripclient.app.ui.screens.HomeScreen
import com.dripclient.app.ui.screens.HudScreen
import com.dripclient.app.ui.screens.MatchEditScreen
import com.dripclient.app.ui.screens.MatchesScreen
import com.dripclient.app.ui.screens.PresetDetailScreen
import com.dripclient.app.ui.screens.PresetsScreen
import com.dripclient.app.ui.screens.ProfileScreen
import com.dripclient.app.ui.screens.ProgressScreen
import com.dripclient.app.ui.screens.SafetyScreen
import com.dripclient.app.ui.screens.SettingsScreen
import com.dripclient.app.ui.screens.TrainingScreen
import com.dripclient.app.ui.theme.DripColors
import com.dripclient.app.ui.theme.DripTheme

/**
 * Root composable: theme from settings, navigation, and the license gate
 * (docs/PRODUCT_SPEC.md 6: not allowed -> activation screen only).
 */
@Composable
fun DripAppRoot(
    container: AppContainer,
    requestedRoute: String?,
    onRouteConsumed: () -> Unit,
) {
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(Settings.DEFAULT)
    val license by container.licenseRepository.state.collectAsStateWithLifecycle(LicenseState.Unlicensed())
    val licenseReady by container.licenseRepository.ready.collectAsStateWithLifecycle(false)

    DripTheme(
        accent = Color(settings.accent.argb),
        reduceMotion = settings.reduceMotion,
        fontScale = settings.fontScale,
    ) {
        // One blank frame instead of flashing the activation screen on every cold start.
        if (!licenseReady) {
            Box(Modifier.fillMaxSize().background(DripColors.Black))
            return@DripTheme
        }
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = backStackEntry?.destination?.route
        val startDestination = remember {
            if (license.allowsOverlay) Routes.HOME else Routes.ACTIVATION
        }

        LaunchedEffect(license.allowsOverlay) {
            if (!license.allowsOverlay && currentRoute != null && currentRoute != Routes.ACTIVATION) {
                navController.navigate(Routes.ACTIVATION) {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    launchSingleTop = true
                }
            } else if (license.allowsOverlay && currentRoute == Routes.ACTIVATION) {
                navController.navigate(Routes.HOME) {
                    popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    launchSingleTop = true
                }
            }
        }

        LaunchedEffect(requestedRoute) {
            val route = Routes.sanitize(requestedRoute) ?: return@LaunchedEffect
            onRouteConsumed()
            if (license.allowsOverlay) {
                navController.navigate(route) { launchSingleTop = true }
            }
        }

        NavHost(navController = navController, startDestination = startDestination) {
            composable(Routes.ACTIVATION) {
                ActivationScreen(
                    container = container,
                    onActivated = {
                        navController.navigate(Routes.HOME) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                            launchSingleTop = true
                        }
                    },
                )
            }
            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } },
                )
            }
            composable(Routes.PRESETS) {
                PresetsScreen(
                    container = container,
                    onOpen = { id -> navController.navigate(Routes.presetDetail(id)) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.PRESET_DETAIL,
                arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.LongType }),
            ) { entry ->
                PresetDetailScreen(
                    container = container,
                    presetId = entry.arguments?.getLong(Routes.ARG_ID) ?: 0L,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.TRAINING) {
                TrainingScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable(Routes.GUIDE) {
                GuideScreen(
                    container = container,
                    onOpen = { lessonId -> navController.navigate(Routes.guideDetail(lessonId)) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.GUIDE_DETAIL,
                arguments = listOf(navArgument(Routes.ARG_LESSON_ID) { type = NavType.StringType }),
            ) { entry ->
                GuideDetailScreen(
                    container = container,
                    lessonId = entry.arguments?.getString(Routes.ARG_LESSON_ID).orEmpty(),
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.HUD) {
                HudScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable(Routes.CROSSHAIR) {
                CrosshairScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable(Routes.DISPLAY) {
                DisplayScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable(Routes.PROFILE) {
                ProfileScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable(Routes.MATCHES) {
                MatchesScreen(
                    container = container,
                    onOpen = { id -> navController.navigate(Routes.matchEdit(id)) },
                    onBack = { navController.popBackStack() },
                )
            }
            composable(
                route = Routes.MATCH_EDIT,
                arguments = listOf(navArgument(Routes.ARG_ID) { type = NavType.LongType }),
            ) { entry ->
                MatchEditScreen(
                    container = container,
                    matchId = entry.arguments?.getLong(Routes.ARG_ID) ?: 0L,
                    onBack = { navController.popBackStack() },
                )
            }
            composable(Routes.PROGRESS) {
                ProgressScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable(Routes.SAFETY) {
                SafetyScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    container = container,
                    onBack = { navController.popBackStack() },
                    onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } },
                )
            }
            composable(Routes.HELP) {
                HelpScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
