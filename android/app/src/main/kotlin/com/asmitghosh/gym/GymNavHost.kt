package com.asmitghosh.gym

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.asmitghosh.gym.auth.BootstrapViewModel
import com.asmitghosh.gym.auth.SplashScreen
import com.asmitghosh.gym.dashboard.DashboardScreen
import com.asmitghosh.gym.parselog.LogEntryScreen
import com.asmitghosh.gym.parselog.LogEntryViewModel
import com.asmitghosh.gym.parselog.ResultScreen
import com.asmitghosh.gym.profile.ProfileScreen
import com.asmitghosh.gym.timeline.TimelineScreen
import com.asmitghosh.gym.health.HealthConnectScreen
import com.asmitghosh.gym.health.HealthConnectViewModel

object Routes {
    const val SPLASH = "splash"
    const val DASHBOARD = "dashboard"
    const val TIMELINE = "timeline"
    const val LOG_ENTRY = "log_entry"
    const val PROFILE = "profile"
    const val RESULT = "result"
    const val HEALTH = "health"
}

@Composable
fun GymNavHost(
    bootstrapViewModel: BootstrapViewModel,
    logEntryViewModel: LogEntryViewModel,
    appViewModel: AppViewModel,
    healthConnectViewModel: HealthConnectViewModel,
    navController: NavHostController = rememberNavController(),
) {
    val appState by appViewModel.uiState.collectAsState()
    fun navigateMain(route: String) {
        navController.navigate(route) {
            popUpTo(Routes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(navController = navController, startDestination = Routes.SPLASH) {
        composable(Routes.SPLASH) {
            SplashScreen(
                viewModel = bootstrapViewModel,
                onReady = {
                    appViewModel.refresh()
                    navController.navigate(Routes.DASHBOARD) {
                        popUpTo(Routes.SPLASH) { inclusive = true }
                    }
                },
            )
        }
        composable(Routes.DASHBOARD) {
            AppScaffold(Routes.DASHBOARD, ::navigateMain) { padding ->
                DashboardScreen(
                    viewModel = appViewModel,
                    onHealthData = { navController.navigate(Routes.HEALTH) },
                    modifier = Modifier.padding(padding),
                )
            }
        }
        composable(Routes.TIMELINE) {
            AppScaffold(Routes.TIMELINE, ::navigateMain) { padding ->
                TimelineScreen(
                    viewModel = appViewModel,
                    onEdit = { entry ->
                        logEntryViewModel.editSavedEntry(entry)
                        navController.navigate(Routes.RESULT)
                    },
                    modifier = Modifier.padding(padding),
                )
            }
        }
        composable(Routes.LOG_ENTRY) {
            AppScaffold(Routes.LOG_ENTRY, ::navigateMain) { padding ->
                LogEntryScreen(
                    viewModel = logEntryViewModel,
                    onParsed = { navController.navigate(Routes.RESULT) { launchSingleTop = true } },
                    modifier = Modifier.padding(padding),
                )
            }
        }
        composable(Routes.PROFILE) {
            AppScaffold(Routes.PROFILE, ::navigateMain) { padding ->
                ProfileScreen(appViewModel, Modifier.padding(padding))
            }
        }
        composable(Routes.RESULT) {
            ResultScreen(
                viewModel = logEntryViewModel,
                gymEquipment = appState.snapshot.gymEquipment,
                onDiscarded = { navController.popBackStack() },
                onConfirmed = {
                    appViewModel.refresh()
                    navController.navigate(Routes.TIMELINE) {
                        popUpTo(Routes.RESULT) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.HEALTH) {
            HealthConnectScreen(
                viewModel = healthConnectViewModel,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
