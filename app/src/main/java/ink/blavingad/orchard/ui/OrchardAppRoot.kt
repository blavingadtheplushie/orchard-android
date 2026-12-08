package ink.blavingad.orchard.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import ink.blavingad.orchard.data.AppPrefs
import ink.blavingad.orchard.ui.screens.ActivityScreen
import ink.blavingad.orchard.ui.screens.app.AppDetailScreen
import ink.blavingad.orchard.ui.screens.BuildLogScreen
import ink.blavingad.orchard.ui.screens.CreateDatabaseScreen
import ink.blavingad.orchard.ui.screens.CreateProjectScreen
import ink.blavingad.orchard.ui.screens.DatabaseScreen
import ink.blavingad.orchard.ui.screens.DeployNewScreen
import ink.blavingad.orchard.ui.screens.HomeScreen
import ink.blavingad.orchard.ui.screens.LoginScreen
import ink.blavingad.orchard.ui.screens.ProjectScreen
import ink.blavingad.orchard.ui.screens.SettingsScreen
import ink.blavingad.orchard.ui.screens.TemplateDeployScreen
import ink.blavingad.orchard.ui.screens.TemplateInstanceScreen
import ink.blavingad.orchard.ui.screens.TemplatesScreen
import ink.blavingad.orchard.ui.theme.OrchardTheme
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class RootState(val hasAccount: Boolean?, val accountKey: String?, val prefs: AppPrefs)

// Material 3 emphasized easing curves.
private val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

// Shared push/pop specs: the incoming screen slides in from the edge, the outgoing one
// slides only partway and fades — depth, not a full carousel.
private fun pushEnter() = slideInHorizontally(tween(350, easing = EmphasizedDecelerate)) { it } + fadeIn(tween(350, easing = EmphasizedDecelerate))
private fun pushExit() = slideOutHorizontally(tween(350, easing = EmphasizedAccelerate)) { -it / 4 } + fadeOut(tween(350, easing = EmphasizedAccelerate))
private fun popEnter() = slideInHorizontally(tween(350, easing = EmphasizedDecelerate)) { -it / 4 } + fadeIn(tween(350, easing = EmphasizedDecelerate))
private fun popExit() = slideOutHorizontally(tween(350, easing = EmphasizedAccelerate)) { it } + fadeOut(tween(350, easing = EmphasizedAccelerate))

// Predictive back: NavHost maps the finger position to the transition progress through
// the easing curve of these specs (SeekableTransitionState.seekTo), then continues the
// same tween from that fraction on release. Emphasized curves front-load ~90% of the
// travel into the first few millimetres, so the screen looked "stuck" near the end and
// the release only animated the last few percent — the weird jump. Linear easing keeps
// the preview glued to the finger 1:1 and the release continues at the same velocity.
private fun predictivePopEnter() = slideInHorizontally(tween(350, easing = LinearEasing)) { -it / 4 } + fadeIn(tween(350, easing = LinearEasing))
private fun predictivePopExit() = slideOutHorizontally(tween(350, easing = LinearEasing)) { it } + fadeOut(tween(350, easing = LinearEasing))

@HiltViewModel
class RootViewModel @Inject constructor(
    accountRepository: AccountRepository,
) : ViewModel() {
    val state = combine(
        accountRepository.accounts,
        accountRepository.activeAccount,
        accountRepository.prefs,
    ) { accounts, active, prefs ->
        RootState(accounts.isNotEmpty(), active?.let { "${it.id}@${it.baseUrl}" }, prefs)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, RootState(null, null, AppPrefs()))
}

@Composable
fun OrchardAppRoot(rootViewModel: RootViewModel = hiltViewModel()) {
    val state by rootViewModel.state.collectAsStateWithLifecycle()

    OrchardTheme(themeMode = state.prefs.themeMode, dynamicColor = state.prefs.dynamicColor) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            AnimatedContent(
                targetState = state.hasAccount,
                transitionSpec = { (fadeIn(tween(300)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(200)) },
                label = "root",
            ) { has ->
                when (has) {
                    null -> Unit
                    false -> LoginScreen()
                    // Re-key on the account so every screen reloads after a switch.
                    true -> androidx.compose.runtime.key(state.accountKey) { OrchardNavHost() }
                }
            }
        }
    }
}

object Routes {
    const val HOME = "home"
    const val ACTIVITY = "activity"
    const val SETTINGS = "settings"
    const val ADD_ACCOUNT = "add-account"
    const val CREATE_PROJECT = "create-project"
    const val PROJECT = "project/{projectId}"
    const val DEPLOY_NEW = "deploy-new/{projectId}"
    const val CREATE_DATABASE = "create-database/{projectId}"
    const val APP_DETAIL = "app/{deploymentId}"
    const val DATABASE = "database/{databaseId}"
    const val BUILD_LOG = "build-log/{deploymentId}/{runId}"
    const val TEMPLATES = "templates/{projectId}"
    const val TEMPLATE_DEPLOY = "template-deploy/{projectId}/{templateId}"
    const val TEMPLATE_INSTANCE = "template-instance/{instanceId}"

    fun project(id: String) = "project/$id"
    fun appDetail(id: String) = "app/$id"
    fun deployNew(projectId: String) = "deploy-new/$projectId"
    fun createDatabase(projectId: String) = "create-database/$projectId"
    fun database(id: String) = "database/$id"
    fun buildLog(deploymentId: String, runId: String) = "build-log/$deploymentId/$runId"
    fun templates(projectId: String) = "templates/$projectId"
    fun templateDeploy(projectId: String, templateId: String) = "template-deploy/$projectId/$templateId"
    fun templateInstance(id: String) = "template-instance/$id"

    val topLevel = setOf(HOME, ACTIVITY, SETTINGS)
}

@Composable
fun OrchardNavHost(navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    fun tab(route: String) = navController.navigate(route) {
        popUpTo(Routes.HOME) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (currentRoute in Routes.topLevel) {
                OrchardBottomBar(currentRoute = currentRoute, onNavigate = ::tab)
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            modifier = Modifier.padding(padding),
            // Same specs for predictive back: while the finger drags, the previous screen
            // is already visible underneath and both follow the gesture; on release these
            // tweens take over seamlessly.
            enterTransition = { pushEnter() },
            exitTransition = { pushExit() },
            popEnterTransition = { popEnter() },
            popExitTransition = { popExit() },
            predictivePopEnterTransition = { predictivePopEnter() },
            predictivePopExitTransition = { predictivePopExit() },
        ) {
            composable(Routes.HOME, enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(180)) }) {
                HomeScreen(
                    onOpenApp = { navController.navigate(Routes.appDetail(it)) },
                    onOpenProject = { navController.navigate(Routes.project(it)) },
                    onOpenDatabase = { navController.navigate(Routes.database(it)) },
                    onCreateProject = { navController.navigate(Routes.CREATE_PROJECT) },
                    onDeployNew = { navController.navigate(Routes.deployNew(it)) },
                )
            }
            composable(Routes.ACTIVITY, enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(180)) }) {
                ActivityScreen(onOpenApp = { navController.navigate(Routes.appDetail(it)) })
            }
            composable(Routes.SETTINGS, enterTransition = { fadeIn(tween(220)) }, exitTransition = { fadeOut(tween(180)) }) {
                SettingsScreen(onAddAccount = { navController.navigate(Routes.ADD_ACCOUNT) })
            }
            composable(Routes.ADD_ACCOUNT) {
                LoginScreen(onCancel = { navController.popBackStack() })
            }
            composable(Routes.CREATE_PROJECT) {
                CreateProjectScreen(
                    onCreated = { id ->
                        navController.navigate(Routes.project(id)) {
                            popUpTo(Routes.CREATE_PROJECT) { inclusive = true }
                        }
                    },
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(Routes.PROJECT, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) {
                ProjectScreen(
                    onBack = { navController.popBackStack() },
                    onOpenApp = { navController.navigate(Routes.appDetail(it)) },
                    onOpenDatabase = { navController.navigate(Routes.database(it)) },
                    onDeployNew = { navController.navigate(Routes.deployNew(it)) },
                    onCreateDatabase = { navController.navigate(Routes.createDatabase(it)) },
                    onOpenTemplates = { navController.navigate(Routes.templates(it)) },
                )
            }
            composable(Routes.TEMPLATES, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) { entry ->
                val projectId = entry.arguments?.getString("projectId").orEmpty()
                TemplatesScreen(
                    onBack = { navController.popBackStack() },
                    onOpenTemplate = { tpl -> navController.navigate(Routes.templateDeploy(projectId, tpl)) },
                )
            }
            composable(
                Routes.TEMPLATE_DEPLOY,
                arguments = listOf(
                    navArgument("projectId") { type = NavType.StringType },
                    navArgument("templateId") { type = NavType.StringType },
                ),
            ) {
                TemplateDeployScreen(
                    onDeployed = { id ->
                        navController.navigate(Routes.templateInstance(id)) {
                            popUpTo(Routes.TEMPLATES) { inclusive = true }
                        }
                    },
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(Routes.TEMPLATE_INSTANCE, arguments = listOf(navArgument("instanceId") { type = NavType.StringType })) {
                TemplateInstanceScreen(
                    onBack = { navController.popBackStack() },
                    onOpenApp = { navController.navigate(Routes.appDetail(it)) },
                    onOpenDatabase = { navController.navigate(Routes.database(it)) },
                )
            }
            composable(Routes.DEPLOY_NEW, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) {
                DeployNewScreen(
                    onDeployed = { id ->
                        navController.navigate(Routes.appDetail(id)) {
                            popUpTo(Routes.DEPLOY_NEW) { inclusive = true }
                        }
                    },
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(Routes.CREATE_DATABASE, arguments = listOf(navArgument("projectId") { type = NavType.StringType })) {
                CreateDatabaseScreen(
                    onCreated = { id ->
                        navController.navigate(Routes.database(id)) {
                            popUpTo(Routes.CREATE_DATABASE) { inclusive = true }
                        }
                    },
                    onCancel = { navController.popBackStack() },
                )
            }
            composable(Routes.APP_DETAIL, arguments = listOf(navArgument("deploymentId") { type = NavType.StringType })) {
                AppDetailScreen(
                    onBack = { navController.popBackStack() },
                    onOpenBuild = { dep, run -> navController.navigate(Routes.buildLog(dep, run)) },
                )
            }
            composable(Routes.DATABASE, arguments = listOf(navArgument("databaseId") { type = NavType.StringType })) {
                DatabaseScreen(onBack = { navController.popBackStack() })
            }
            composable(
                Routes.BUILD_LOG,
                arguments = listOf(
                    navArgument("deploymentId") { type = NavType.StringType },
                    navArgument("runId") { type = NavType.StringType },
                ),
            ) {
                BuildLogScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
