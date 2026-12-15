package ink.blavingad.orchard.ui.screens.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ink.blavingad.orchard.data.model.Deployment
import ink.blavingad.orchard.ui.CollectMessages
import ink.blavingad.orchard.ui.ConfirmDialog
import ink.blavingad.orchard.ui.EntityGlyph
import ink.blavingad.orchard.ui.ErrorState
import ink.blavingad.orchard.ui.LoadingState
import ink.blavingad.orchard.ui.StatusBadge
import ink.blavingad.orchard.ui.StatusKind
import ink.blavingad.orchard.ui.statusKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val TABS = listOf("Overview", "Logs", "Builds", "Files", "Releases", "Metrics", "Settings")
const val TAB_OVERVIEW = 0
const val TAB_LOGS = 1
const val TAB_BUILDS = 2
const val TAB_FILES = 3
const val TAB_RELEASES = 4
const val TAB_METRICS = 5
const val TAB_SETTINGS = 6

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppDetailScreen(
    onBack: () -> Unit,
    onOpenBuild: (deploymentId: String, runId: String) -> Unit,
    viewModel: AppDetailViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val webBase by viewModel.webBase.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    CollectMessages(viewModel, snackbar)
    val uri = LocalUriHandler.current
    val scope = rememberCoroutineScope()

    val pager = rememberPagerState { TABS.size }
    var menu by remember { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf<String?>(null) }

    // Poll while visible: every 4s while a build or rollout moves, else every 12s.
    LaunchedEffect(Unit) {
        var n = 0
        while (true) {
            delay(if (viewModel.isMoving) 4_000 else 12_000)
            viewModel.refreshQuietly()
            if (++n % 3 == 0 && pager.currentPage == TAB_OVERVIEW) viewModel.loadStats()
        }
    }

    val dep = state.deployment
    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Text(dep?.label ?: "", maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                },
                actions = {
                    if (busy != null) LoadingIndicator(Modifier.size(32.dp))
                    IconButton(onClick = viewModel::load) { Icon(Icons.Outlined.Refresh, "Refresh") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, "More") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            val org = dep?.project?.organization?.slug
                            if (webBase != null && org != null && dep != null) {
                                DropdownMenuItem(
                                    text = { Text("Open in Orchard web") },
                                    leadingIcon = { Icon(Icons.Outlined.Language, null) },
                                    onClick = { menu = false; runCatching { uri.openUri("$webBase/$org/deployments/${dep.id}") } },
                                )
                            }
                            if (dep?.isBuilding == true) {
                                DropdownMenuItem(
                                    text = { Text("Cancel build") },
                                    leadingIcon = { Icon(Icons.Outlined.Block, null) },
                                    onClick = { menu = false; viewModel.cancelBuild() },
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Delete app", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; confirm = "delete" },
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                state.loading -> LoadingState(Modifier.fillMaxSize())
                state.error != null -> ErrorState(state.error.orEmpty(), viewModel::load, Modifier.fillMaxSize())
                dep != null -> Column(Modifier.fillMaxSize()) {
                    Hero(
                        dep = dep,
                        busy = busy,
                        onOpen = { url -> runCatching { uri.openUri(url) } },
                        onRestart = { confirm = "restart" },
                        onRebuild = viewModel::rebuild,
                        onStop = { confirm = "stop" },
                        onStart = viewModel::start,
                    )
                    PrimaryScrollableTabRow(
                        selectedTabIndex = pager.currentPage,
                        edgePadding = 12.dp,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        TABS.forEachIndexed { i, title ->
                            Tab(
                                selected = pager.currentPage == i,
                                onClick = { scope.launch { pager.animateScrollToPage(i) } },
                                text = { Text(title) },
                            )
                        }
                    }
                    HorizontalPager(
                        state = pager,
                        modifier = Modifier.fillMaxSize(),
                        beyondViewportPageCount = 0,
                    ) { page ->
                        when (page) {
                            TAB_OVERVIEW -> OverviewTab(viewModel, onGoTo = { scope.launch { pager.animateScrollToPage(it) } }, onOpen = { runCatching { uri.openUri(it) } })
                            TAB_LOGS -> LogsTab(viewModel, active = pager.currentPage == TAB_LOGS)
                            TAB_BUILDS -> BuildsTab(viewModel, active = pager.currentPage == TAB_BUILDS, onOpenBuild = { onOpenBuild(dep.id, it) })
                            TAB_FILES -> FilesTab()
                            TAB_RELEASES -> ReleasesTab(viewModel)
                            TAB_METRICS -> MetricsTab(viewModel, active = pager.currentPage == TAB_METRICS)
                            TAB_SETTINGS -> SettingsTab(viewModel, onDelete = { confirm = "delete" })
                        }
                    }
                }
            }
        }
    }

    when (confirm) {
        "delete" -> ConfirmDialog(
            title = "Delete ${dep?.label}?",
            text = "This removes the app, its pods, domains and history. It can't be undone.",
            confirmLabel = "Delete",
            destructive = true,
            requireText = dep?.label,
            icon = Icons.Outlined.Delete,
            onConfirm = { confirm = null; viewModel.delete(onBack) },
            onDismiss = { confirm = null },
        )
        "stop" -> ConfirmDialog(
            title = "Stop ${dep?.label}?",
            text = "All pods shut down and the app stops serving traffic. It keeps its ${dep?.replicas} replica setting for when you start it again.",
            confirmLabel = "Stop",
            destructive = true,
            icon = Icons.Outlined.Stop,
            onConfirm = { confirm = null; viewModel.stop() },
            onDismiss = { confirm = null },
        )
        "restart" -> ConfirmDialog(
            title = "Restart ${dep?.label}?",
            text = "Pods are replaced one at a time, so the app stays up.",
            confirmLabel = "Restart",
            icon = Icons.Outlined.RestartAlt,
            onConfirm = { confirm = null; viewModel.restart() },
            onDismiss = { confirm = null },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Hero(
    dep: Deployment,
    busy: String?,
    onOpen: (String) -> Unit,
    onRestart: () -> Unit,
    onRebuild: () -> Unit,
    onStop: () -> Unit,
    onStart: () -> Unit,
) {
    val kind = statusKind(dep.status)
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            EntityGlyph(dep.label, size = 60.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    dep.project?.name ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusBadge(dep.status)
                    if (dep.isBuilding) StatusBadge("building", label = "Building")
                    val ready = dep.readyReplicas ?: dep.availableReplicas
                    if (!dep.stopped && ready != null) {
                        Text(
                            "$ready/${dep.replicas} ready",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.horizontalScroll(rememberScrollState()),
        ) {
            val url = dep.ingresses.firstOrNull()?.publicUrl
            if (url != null) {
                Button(onClick = { onOpen(url) }, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Visit")
                }
            }
            if (dep.stopped || kind == StatusKind.STOPPED) {
                FilledTonalButton(onClick = onStart, enabled = busy == null, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Outlined.PlayArrow, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start")
                }
            } else {
                FilledTonalButton(onClick = onRestart, enabled = busy == null, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Outlined.RestartAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Restart")
                }
            }
            if (dep.isGit) {
                FilledTonalButton(onClick = onRebuild, enabled = busy == null && !dep.isBuilding, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Outlined.RocketLaunch, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Redeploy")
                }
            }
            if (!dep.stopped && kind != StatusKind.STOPPED) {
                OutlinedButton(onClick = onStop, enabled = busy == null, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.Outlined.Stop, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Stop")
                }
            }
        }
    }
}
