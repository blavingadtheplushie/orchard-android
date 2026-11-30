package ink.blavingad.orchard.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import dagger.hilt.android.lifecycle.HiltViewModel
import ink.blavingad.orchard.data.AccountRepository
import ink.blavingad.orchard.ui.screens.ActivityScreen
import ink.blavingad.orchard.ui.screens.AppDetailScreen
import ink.blavingad.orchard.ui.screens.CreateProjectScreen
import ink.blavingad.orchard.ui.screens.DeployNewScreen
import ink.blavingad.orchard.ui.screens.LoginScreen
import ink.blavingad.orchard.ui.screens.ProjectsScreen
import ink.blavingad.orchard.ui.screens.SettingsScreen
import ink.blavingad.orchard.ui.theme.OrchardTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class RootViewModel @Inject constructor(
    accountRepository: AccountRepository,
) : ViewModel() {
    val hasAccount = accountRepository.accounts
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

@Composable
fun OrchardAppRoot(rootViewModel: RootViewModel = hiltViewModel()) {
    val hasAccount by rootViewModel.hasAccount.collectAsState()

    OrchardTheme {
        when (hasAccount) {
            null -> { /* splash: brief null state while datastore loads */ }
            false -> LoginScreen()
            true -> OrchardNavHost()
        }
    }
}

object Routes {
    const val PROJECTS = "projects"
    const val ACTIVITY = "activity"
    const val SETTINGS = "settings"
    const val ADD_ACCOUNT = "add-account"
    const val CREATE_PROJECT = "create-project"
    const val DEPLOY_NEW = "deploy-new/{projectId}"
    const val APP_DETAIL = "app/{deploymentId}"

    fun appDetail(deploymentId: String) = "app/$deploymentId"
    fun deployNew(projectId: String) = "deploy-new/$projectId"
}

@Composable
fun OrchardNavHost(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = currentRoute in setOf(Routes.PROJECTS, Routes.ACTIVITY, Routes.SETTINGS)

    androidx.compose.material3.Scaffold(
        // screens own their TopAppBar, which already applies the status bar inset;
        // zeroing this avoids the double inset that pushed the title bar too low
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBottomBar) {
                OrchardBottomBar(
                    currentRoute = currentRoute,
                    onProjects = { navController.navigate(Routes.PROJECTS) {
                        popUpTo(Routes.PROJECTS) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    } },
                    onActivity = { navController.navigate(Routes.ACTIVITY) {
                        popUpTo(Routes.PROJECTS) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    } },
                    onSettings = { navController.navigate(Routes.SETTINGS) {
                        popUpTo(Routes.PROJECTS) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    } },
                )
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.PROJECTS,
            modifier = androidx.compose.ui.Modifier.padding(padding),
            enterTransition = {
                slideInHorizontally(tween(280)) { it / 4 } + fadeIn(tween(280))
            },
            exitTransition = {
                slideOutHorizontally(tween(240)) { -it / 4 } + fadeOut(tween(240))
            },
            popEnterTransition = {
                slideInHorizontally(tween(280)) { -it / 4 } + fadeIn(tween(280))
            },
            popExitTransition = {
                slideOutHorizontally(tween(240)) { it / 4 } + fadeOut(tween(240))
            },
        ) {
            composable(Routes.PROJECTS) {
                ProjectsScreen(
                    onCreateProject = { navController.navigate(Routes.CREATE_PROJECT) },
                    onOpenApp = { navController.navigate(Routes.appDetail(it)) },
                    onDeployNew = { navController.navigate(Routes.deployNew(it)) },
                )
            }
            composable(Routes.ACTIVITY) {
                ActivityScreen(
                    onOpenApp = { navController.navigate(Routes.appDetail(it)) },
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    onAddAccount = { navController.navigate(Routes.ADD_ACCOUNT) },
                )
            }
            composable(Routes.ADD_ACCOUNT) {
                LoginScreen(
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(Routes.CREATE_PROJECT) {
                CreateProjectScreen(
                    onDone = { navController.popBackStack() },
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(
                Routes.DEPLOY_NEW,
                arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
            ) {
                DeployNewScreen(
                    onDone = { navController.popBackStack() },
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(
                Routes.APP_DETAIL,
                arguments = listOf(navArgument("deploymentId") { type = NavType.StringType }),
            ) {
                AppDetailScreen(
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}
