package com.asmitghosh.gym

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.asmitghosh.gym.plans.PlansScreen
import com.asmitghosh.gym.profile.ProfileCatalog
import com.asmitghosh.gym.profile.ProfileScreen
import com.asmitghosh.gym.profile.fallbackProfileCatalog
import com.asmitghosh.gym.timeline.TimelineScreen
import com.asmitghosh.gym.health.HealthConnectScreen
import com.asmitghosh.gym.health.HealthConnectViewModel
import com.asmitghosh.gym.workout.ActiveWorkoutScreen
import com.asmitghosh.gym.workout.WorkoutDetailScreen

object Routes {
    const val SPLASH = "splash"
    const val DASHBOARD = "dashboard"
    const val TIMELINE = "timeline"
    const val LOG_ENTRY = "log_entry"
    const val PLANS = "plans"
    const val PROFILE = "profile"
    const val RESULT = "result"
    const val ACTIVE_WORKOUT = "active_workout"
    const val WORKOUT_DETAIL = "workout_detail"
    const val HEALTH = "health"
}

@Composable
fun GymNavHost(
    bootstrapViewModel: BootstrapViewModel,
    logEntryViewModel: LogEntryViewModel,
    appViewModel: AppViewModel,
    healthConnectViewModel: HealthConnectViewModel,
    profileCatalog: ProfileCatalog = fallbackProfileCatalog,
    navController: NavHostController = rememberNavController(),
) {
    val appState by appViewModel.uiState.collectAsState()
    var selectedWorkout by remember { mutableStateOf<com.asmitghosh.gym.data.TimelineEntry.Workout?>(null) }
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
                    onOpenWorkout = { entry ->
                        selectedWorkout = entry
                        navController.navigate(Routes.WORKOUT_DETAIL)
                    },
                    onEdit = { entry ->
                        logEntryViewModel.editSavedEntry(entry)
                        navController.navigate(Routes.RESULT)
                    },
                    onEnrich = { activity ->
                        logEntryViewModel.enrichActivity(activity)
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
        composable(Routes.PLANS) {
            AppScaffold(Routes.PLANS, ::navigateMain) { padding ->
                PlansScreen(
                    viewModel = appViewModel,
                    onStartRoutine = { routine ->
                        logEntryViewModel.startRoutine(routine)
                        navController.navigate(Routes.ACTIVE_WORKOUT)
                    },
                    modifier = Modifier.padding(padding),
                )
            }
        }
        composable(Routes.PROFILE) {
            AppScaffold(Routes.PROFILE, ::navigateMain) { padding ->
                ProfileScreen(
                    viewModel = appViewModel,
                    profileCatalog = profileCatalog,
                    modifier = Modifier.padding(padding),
                )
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
        composable(Routes.ACTIVE_WORKOUT) {
            ActiveWorkoutScreen(
                viewModel = logEntryViewModel,
                previousWorkouts = appState.snapshot.workouts,
                activitySessions = appState.snapshot.activitySessions,
                onCancel = { navController.popBackStack() },
                onFinished = {
                    appViewModel.refresh()
                    navController.navigate(Routes.TIMELINE) {
                        popUpTo(Routes.ACTIVE_WORKOUT) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable(Routes.WORKOUT_DETAIL) {
            val workout = selectedWorkout?.let { selected ->
                appState.snapshot.timeline()
                    .filterIsInstance<com.asmitghosh.gym.data.TimelineEntry.Workout>()
                    .firstOrNull { it.id == selected.id } ?: selected
            }
            val routine = workout?.value?.routineTemplateId?.let { routineId ->
                appState.snapshot.routines.firstOrNull { it.id == routineId }
            }
            WorkoutDetailScreen(
                workoutEntry = workout,
                routine = routine,
                enabled = !appState.isMutating,
                onBack = { navController.popBackStack() },
                onEdit = { entry ->
                    logEntryViewModel.editSavedEntry(entry)
                    navController.navigate(Routes.RESULT)
                },
                onRepeat = { entry ->
                    logEntryViewModel.repeatWorkout(entry.value)
                    navController.navigate(Routes.ACTIVE_WORKOUT)
                },
                onStartRoutine = { workoutRoutine ->
                    logEntryViewModel.startRoutine(workoutRoutine)
                    navController.navigate(Routes.ACTIVE_WORKOUT)
                },
                onUnlinkActivity = appViewModel::unlinkWorkoutActivity,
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
