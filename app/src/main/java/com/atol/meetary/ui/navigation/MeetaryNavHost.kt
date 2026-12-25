package com.atol.meetary.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.atol.meetary.AppContainer
import com.atol.meetary.ui.detail.DetailScreen
import com.atol.meetary.ui.detail.DetailViewModel
import com.atol.meetary.ui.home.HomeScreen
import com.atol.meetary.ui.home.HomeViewModel
import com.atol.meetary.ui.record.RecordScreen
import com.atol.meetary.ui.record.RecordViewModel
import com.atol.meetary.ui.settings.SettingsScreen
import com.atol.meetary.ui.settings.SettingsViewModel
import com.atol.meetary.ui.tasks.OpenTasksScreen
import com.atol.meetary.ui.tasks.OpenTasksViewModel

private object Routes {
    const val HOME = "home"
    const val RECORD = "record"
    const val TASKS = "tasks"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{meetingId}"

    fun detail(meetingId: String): String = "detail/$meetingId"
}

@Composable
fun MeetaryNavHost(container: AppContainer) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME
    ) {
        composable(Routes.HOME) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
            HomeScreen(
                viewModel = vm,
                onStartRecording = { navController.navigate(Routes.RECORD) },
                onOpenMeeting = { id -> navController.navigate(Routes.detail(id)) },
                onOpenTasks = { navController.navigate(Routes.TASKS) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) }
            )
        }

        composable(Routes.TASKS) {
            val vm: OpenTasksViewModel = viewModel(factory = OpenTasksViewModel.Factory(container))
            OpenTasksScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenMeeting = { id -> navController.navigate(Routes.detail(id)) }
            )
        }

        composable(Routes.RECORD) {
            val vm: RecordViewModel = viewModel(factory = RecordViewModel.Factory(container))
            RecordScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onMeetingFinished = { meetingId ->
                    navController.navigate(Routes.detail(meetingId)) {
                        popUpTo(Routes.RECORD) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument("meetingId") { type = NavType.StringType })
        ) { entry ->
            val meetingId = entry.arguments?.getString("meetingId").orEmpty()
            val vm: DetailViewModel = viewModel(
                factory = DetailViewModel.Factory(meetingId, container)
            )
            DetailScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))
            SettingsScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
