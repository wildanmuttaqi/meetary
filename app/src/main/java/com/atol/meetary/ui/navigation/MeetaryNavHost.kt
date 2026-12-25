package com.atol.meetary.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.atol.meetary.data.repository.SharedImportEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.atol.meetary.AppContainer
import com.atol.meetary.ui.detail.DetailScreen
import com.atol.meetary.ui.detail.DetailViewModel
import com.atol.meetary.ui.documents.DocumentBreakdownScreen
import com.atol.meetary.ui.documents.DocumentBreakdownViewModel
import com.atol.meetary.ui.home.HomeScreen
import com.atol.meetary.ui.home.HomeViewModel
import com.atol.meetary.ui.projects.ProjectDetailScreen
import com.atol.meetary.ui.projects.ProjectDetailViewModel
import com.atol.meetary.ui.record.RecordScreen
import com.atol.meetary.ui.record.RecordViewModel
import com.atol.meetary.ui.settings.SettingsScreen
import com.atol.meetary.ui.settings.SettingsViewModel
import com.atol.meetary.ui.tasks.OpenTasksScreen
import com.atol.meetary.ui.tasks.OpenTasksViewModel
import com.atol.meetary.ui.theme.MeetaryThemeTokens

private object Routes {
    const val HOME = "home"
    const val RECORD = "record?projectId={projectId}"
    const val TASKS = "tasks"
    const val SETTINGS = "settings"
    const val DETAIL = "detail/{meetingId}"
    const val DOCUMENT = "document/{docId}"
    const val PROJECT = "project/{projectId}"

    fun record(projectId: String? = null): String =
        if (projectId.isNullOrBlank()) "record" else "record?projectId=$projectId"

    fun detail(meetingId: String): String = "detail/$meetingId"

    fun document(docId: String): String = "document/$docId"

    fun project(projectId: String): String = "project/$projectId"
}

@Composable
fun MeetaryNavHost(container: AppContainer) {
    val navController = rememberNavController()
    val reducedMotion = MeetaryThemeTokens.reducedMotion

    val colors = MeetaryThemeTokens.colors
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        withContext(Dispatchers.Main.immediate) {
            container.sharedImportController.events.collect { event ->
                when (event) {
                    is SharedImportEvent.OpenMeeting -> {
                        navController.navigate(Routes.detail(event.meetingId))
                    }
                    is SharedImportEvent.Error -> {
                        Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = Modifier
            .fillMaxSize()
            .background(colors.paper),
        enterTransition = {
            if (reducedMotion) {
                EnterTransition.None
            } else {
                slideInHorizontally(
                    animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() }
                ) + fadeIn(animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing))
            }
        },
        exitTransition = {
            if (reducedMotion) {
                ExitTransition.None
            } else {
                slideOutHorizontally(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
                ) + fadeOut(animationSpec = tween(durationMillis = 220), targetAlpha = 0.88f)
            }
        },
        popEnterTransition = {
            if (reducedMotion) {
                EnterTransition.None
            } else {
                slideInHorizontally(
                    animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
                    initialOffsetX = { fullWidth -> -(fullWidth * 0.08f).toInt() }
                ) + fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing))
            }
        },
        popExitTransition = {
            if (reducedMotion) {
                ExitTransition.None
            } else {
                slideOutHorizontally(
                    animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing),
                    targetOffsetX = { fullWidth -> (fullWidth * 0.16f).toInt() }
                ) + fadeOut(animationSpec = tween(durationMillis = 180))
            }
        }
    ) {
        composable(Routes.HOME) {
            val vm: HomeViewModel = viewModel(factory = HomeViewModel.Factory(container))
            HomeScreen(
                viewModel = vm,
                onStartRecording = { navController.navigate(Routes.record()) },
                onOpenMeeting = { id -> navController.navigate(Routes.detail(id)) },
                onOpenDocument = { id -> navController.navigate(Routes.document(id)) },
                onOpenProject = { id -> navController.navigate(Routes.project(id)) },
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

        composable(
            route = Routes.RECORD,
            arguments = listOf(
                navArgument("projectId") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId")
            val vm: RecordViewModel = viewModel(
                factory = RecordViewModel.Factory(container, initialProjectId = projectId)
            )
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

        composable(
            route = Routes.DOCUMENT,
            arguments = listOf(navArgument("docId") { type = NavType.StringType })
        ) { entry ->
            val docId = entry.arguments?.getString("docId").orEmpty()
            val vm: DocumentBreakdownViewModel = viewModel(
                factory = DocumentBreakdownViewModel.Factory(docId, container)
            )
            DocumentBreakdownScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.PROJECT,
            arguments = listOf(navArgument("projectId") { type = NavType.StringType })
        ) { entry ->
            val projectId = entry.arguments?.getString("projectId").orEmpty()
            val vm: ProjectDetailViewModel = viewModel(
                factory = ProjectDetailViewModel.Factory(projectId, container)
            )
            ProjectDetailScreen(
                viewModel = vm,
                onBack = { navController.popBackStack() },
                onStartRecordingInProject = { pid -> navController.navigate(Routes.record(pid)) },
                onOpenMeeting = { id -> navController.navigate(Routes.detail(id)) },
                onOpenDocument = { id -> navController.navigate(Routes.document(id)) }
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
